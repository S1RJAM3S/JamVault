package com.sirjames.jamvault.crypto

import android.content.Context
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

class TinkCryptoManager(
    context: Context,
    keysetName: String = KEYSET_NAME,
    prefFile: String = PREF_FILE,
    masterKeyUri: String = MASTER_KEY_URI
) : CryptoManager, KeyRotation {
    private val keysetManager: AndroidKeysetManager

    private val m = Mutex()
    // An Aead is a snapshot of the keyset when it was built,
    // so it must be rebuilt after every keyset change
    // @Volatile lets encrypt/decrypt read it without locking
    @Volatile
    private var aead: Aead

    init {
        AeadConfig.register()
        keysetManager = AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, keysetName, prefFile)
            .withKeyTemplate(KeyTemplates.get(KEY_TEMPLATE))
            .withMasterKeyUri(masterKeyUri)
            .build()
        aead = buildAead()
    }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray = aead.encrypt(plaintext, associatedData)

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = aead.decrypt(ciphertext, associatedData)

    override suspend fun rotate(store: EncryptedStore) = m.withLock {
        withContext(Dispatchers.IO) {
            promoteFreshKey()
            retireStaleKey(store)
            Unit
        }
    }

    override suspend fun resumeRotation(store: EncryptedStore): Boolean = m.withLock {
        withContext(Dispatchers.IO) { retireStaleKey(store) }
    }

    private fun promoteFreshKey() {
        val prevIds = getAllKeyIds()
        keysetManager.add(KeyTemplates.get(KEY_TEMPLATE))
        val newKeyId = (getAllKeyIds() - prevIds).single()
        keysetManager.setPrimary(newKeyId)
        aead = buildAead()
    }

    private suspend fun retireStaleKey(store: EncryptedStore): Boolean {
        val stale = getStaleKeyIds()
        if (stale.isEmpty()) return false

        // Ensure every stale key can still decrypt
        // A crash earlier may have left some disabled but not destroyed
        stale.forEach { id ->
            if (statusOf(id) == KeyStatus.DISABLED) keysetManager.enable(id)
        }
        aead = buildAead()

        // Re-encrypt everything under the primary key
        store.reEncryptAll(this)

        // Disable stale keys, ensure that nothing needs them, then destroy
        stale.forEach { id -> keysetManager.disable(id) }
        aead = buildAead()

        try {
            store.verifyAll(this)
        } catch (t: Throwable) {
            stale.forEach { id -> keysetManager.enable(id) }
            aead = buildAead()
            throw t
        }

        stale.forEach { id -> keysetManager.destroy(id) }

        aead = buildAead()
        return true
    }

    private fun statusOf(keyId: Int): KeyStatus = getEntries().first { it.id == keyId }.status

    private fun getStaleKeyIds(): Set<Int> = getEntries().filter { !it.isPrimary && it.status != KeyStatus.DESTROYED }.map { it.id }.toSet()

    private fun getAllKeyIds(): Set<Int> = getEntries().map { it.id }.toSet()

    private fun getEntries(): List<KeysetHandle.Entry> {
        val handle = keysetManager.keysetHandle
        return (0 until handle.size()).map { handle.getAt(it) }
    }

    private fun buildAead(): Aead = keysetManager.keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)

    private companion object {
        const val KEYSET_NAME = "vault_keyset"
        const val PREF_FILE = "vault_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://vault_master_key"
        const val KEY_TEMPLATE = "AES256_GCM"
    }
}