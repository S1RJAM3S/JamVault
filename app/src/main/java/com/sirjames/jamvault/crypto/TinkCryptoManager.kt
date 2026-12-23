package com.sirjames.jamvault.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyStatus
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

class TinkCryptoManager(
    context: Context,
    private val keysetName: String = KEYSET_NAME,
    private val prefFile: String = PREF_FILE,
    private val masterKeyAlias: String = MASTER_KEY_ALIAS
) : CryptoManager, KeyRotation {

    private val appContext = context.applicationContext
    private val masterKeyUri: String
        get() = "$KEYSTORE_URI_PREFIX$masterKeyAlias"

    private val sessionLock = Any()
    private val openMutex = Mutex()
    private val rotationMutex = Mutex()

    @Volatile
    private var activeAead: Aead? = null

    @Volatile
    private var activeKeysetManager: AndroidKeysetManager? = null

    private var sessionGeneration: Long = 0L

    override val isSessionOpen: Boolean
        get() = activeAead != null && activeKeysetManager != null

    override suspend fun prepareForAuthentication() = withContext(Dispatchers.IO) {
        ensureAuthenticationBoundMasterKey()
    }

    override suspend fun openSession() = openMutex.withLock {
        if (isSessionOpen) return@withLock

        val generation = synchronized(sessionLock) { sessionGeneration }
        val manager = withContext(Dispatchers.IO) {
            try {
                AeadConfig.register()
                val built = AndroidKeysetManager.Builder()
                    .withSharedPref(appContext, keysetName, prefFile)
                    .withKeyTemplate(KeyTemplates.get(KEY_TEMPLATE))
                    .withMasterKeyUri(masterKeyUri)
                    .build()

                // AndroidKeysetManager intentionally supports a plaintext fallback. A vault
                // must never accept that fallback, even if the device Keystore is unavailable.
                if (!built.isUsingKeystore()) {
                    val preferences = appContext.getSharedPreferences(prefFile, Context.MODE_PRIVATE)
                    val removed = preferences.edit().remove(keysetName).commit()
                    if (!removed || preferences.contains(keysetName)) {
                        throw CryptoSessionException("Unable to remove an unprotected Tink keyset from preferences :<")
                    }
                    throw CryptoSessionException(
                        "Android Keystore protection is unavailable. JamVault refused to load an unprotected keyset >:c!!!"
                    )
                }
                built
            } catch (error: CryptoSessionException) {
                throw error
            } catch (error: Exception) {
                throw CryptoSessionException(
                    "Unable to open the protected encryption keyset. Authenticate again and retry!",
                    error
                )
            }
        }

        val primitive = try {
            manager.keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        } catch (error: GeneralSecurityException) {
            throw CryptoSessionException("Unable to initialize the vault encryption primitive :<", error)
        }

        synchronized(sessionLock) {
            if (generation != sessionGeneration) {
                throw VaultLockedException()
            }
            activeKeysetManager = manager
            activeAead = primitive
        }
    }

    override fun closeSession() {
        synchronized(sessionLock) {
            sessionGeneration += 1
            // AndroidKeysetManager holds its master AEAD and keyset handle. Dropping both
            // references prevents normal application code from using the loaded keyset.
            activeAead = null
            activeKeysetManager = null
        }
    }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        synchronized(sessionLock) {
            val current = activeAead ?: throw VaultLockedException()
            current.encrypt(plaintext, associatedData)
        }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray =
        synchronized(sessionLock) {
            val current = activeAead ?: throw VaultLockedException()
            current.decrypt(ciphertext, associatedData)
        }

    override suspend fun rotate(store: EncryptedStore) {
        rotationMutex.withLock {
            withContext(Dispatchers.IO) {
                val manager = requireActiveManager()
                promoteFreshKey(manager)
                retireStaleKeys(manager, store)
            }
        }
    }

    override suspend fun resumeRotation(store: EncryptedStore): Boolean = rotationMutex.withLock {
        withContext(Dispatchers.IO) {
            retireStaleKeys(requireActiveManager(), store)
        }
    }

    private fun ensureAuthenticationBoundMasterKey() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(masterKeyAlias)) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                masterKeyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(MASTER_KEY_SIZE_BITS)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(AUTH_VALIDITY_SECONDS, AUTHENTICATORS)
                .build()
            generator.init(spec)
            generator.generateKey()
        }

        val key = keyStore.getKey(masterKeyAlias, null) as? SecretKey
            ?: throw GeneralSecurityException("Authentication-bound master key was not created.")
        val keyInfo = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            .getKeySpec(key, KeyInfo::class.java) as KeyInfo

        check(keyInfo.isUserAuthenticationRequired) {
            "The existing master key is not authentication-bound. Refusing to use it >:c"
        }
        check(keyInfo.userAuthenticationType == AUTHENTICATORS) {
            "The existing master key does not support the configured authentication methods >:c"
        }
        check(keyInfo.userAuthenticationValidityDurationSeconds == AUTH_VALIDITY_SECONDS) {
            "The existing master key has an unexpected authentication validity period?!"
        }
    }

    private fun requireActiveManager(): AndroidKeysetManager = synchronized(sessionLock) {
        activeKeysetManager ?: throw VaultLockedException()
    }

    private fun assertActiveManager(manager: AndroidKeysetManager) {
        check(activeKeysetManager === manager && activeAead != null) { "Vault session closed during key rotation :<" }
    }

    private fun promoteFreshKey(manager: AndroidKeysetManager) {
        synchronized(sessionLock) {
            assertActiveManager(manager)
            val previousIds = getAllKeyIds(manager)
            manager.add(KeyTemplates.get(KEY_TEMPLATE))
            val newKeyId = (getAllKeyIds(manager) - previousIds).single()
            manager.setPrimary(newKeyId)
            activeAead = buildAead(manager)
        }
    }

    private suspend fun retireStaleKeys(
        manager: AndroidKeysetManager,
        store: EncryptedStore
    ): Boolean {
        val staleIds = synchronized(sessionLock) {
            assertActiveManager(manager)
            val stale = getStaleKeyIds(manager)
            stale.forEach { id ->
                if (statusOf(manager, id) == KeyStatus.DISABLED) manager.enable(id)
            }
            if (stale.isNotEmpty()) activeAead = buildAead(manager)
            stale
        }

        if (staleIds.isEmpty()) return false

        // The repository serializes reveal/save/delete with this rewrite. Old keys remain
        // enabled until every record has been committed under the new primary key.
        store.reEncryptAll(this)

        synchronized(sessionLock) {
            assertActiveManager(manager)
            staleIds.forEach { id ->
                if (statusOf(manager, id) != KeyStatus.DISABLED) manager.disable(id)
            }
            activeAead = buildAead(manager)
        }

        try {
            store.verifyAll(this)
        } catch (error: Throwable) {
            // If the session was locked during verification, leave disabled keys in the
            // persisted keyset. resumeRotation() re-enables them after the next unlock.
            synchronized(sessionLock) {
                if (activeKeysetManager === manager && activeAead != null) {
                    staleIds.forEach { id ->
                        runCatching {
                            if (statusOf(manager, id) == KeyStatus.DISABLED) manager.enable(id)
                        }
                    }
                    activeAead = buildAead(manager)
                }
            }
            throw error
        }

        synchronized(sessionLock) {
            assertActiveManager(manager)
            staleIds.forEach { id -> manager.destroy(id) }
            activeAead = buildAead(manager)
        }
        return true
    }

    private fun statusOf(manager: AndroidKeysetManager, keyId: Int): KeyStatus =
        getEntries(manager).first { it.id == keyId }.status

    private fun getStaleKeyIds(manager: AndroidKeysetManager): Set<Int> =
        getEntries(manager)
            .filter { !it.isPrimary && it.status != KeyStatus.DESTROYED }
            .map { it.id }
            .toSet()

    private fun getAllKeyIds(manager: AndroidKeysetManager): Set<Int> =
        getEntries(manager).map { it.id }.toSet()

    private fun getEntries(manager: AndroidKeysetManager): List<KeysetHandle.Entry> {
        val handle = manager.keysetHandle
        return (0 until handle.size()).map { handle.getAt(it) }
    }

    private fun buildAead(manager: AndroidKeysetManager): Aead =
        manager.keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_URI_PREFIX = "android-keystore://"
        const val KEYSET_NAME = "vault_keyset_auth_v1"
        const val PREF_FILE = "vault_keyset_auth_prefs_v1"
        const val MASTER_KEY_ALIAS = "jamvault_master_key_auth_v1"
        const val KEY_TEMPLATE = "AES256_GCM"
        const val MASTER_KEY_SIZE_BITS = 256

        const val AUTH_VALIDITY_SECONDS = 65
        val AUTHENTICATORS =
            KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL
    }
}