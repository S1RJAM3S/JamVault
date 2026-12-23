package com.sirjames.jamvault.crypto

import android.content.Context
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

@RunWith(AndroidJUnit4::class)
class TinkCryptoManagerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val suffix = java.util.UUID.randomUUID().toString().replace("-", "").take(12)
    private val keysetName = "test_keyset_auth_$suffix"
    private val prefFile = "test_keyset_auth_prefs_$suffix"
    private val masterKeyAlias = "test_master_key_auth_$suffix"

    private fun newManager() = TinkCryptoManager(
        context = context,
        keysetName = keysetName,
        prefFile = prefFile,
        masterKeyAlias = masterKeyAlias
    )

    @Test
    fun prepareForAuthentication_createsMasterKeyWithRequiredAuthenticationPolicy() = runBlocking {
        newManager().prepareForAuthentication()

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey(masterKeyAlias, null) as? SecretKey
        assertNotNull(key)

        val info = SecretKeyFactory.getInstance(key!!.algorithm, "AndroidKeyStore")
            .getKeySpec(key, KeyInfo::class.java) as KeyInfo
        val expectedAuthenticators = KeyProperties.AUTH_BIOMETRIC_STRONG or
                KeyProperties.AUTH_DEVICE_CREDENTIAL

        assertTrue(info.isUserAuthenticationRequired)
        assertEquals(expectedAuthenticators, info.userAuthenticationType)
        assertEquals(65, info.userAuthenticationValidityDurationSeconds)
    }

    @Test(expected = VaultLockedException::class)
    fun encrypt_whileSessionClosed_throws() {
        newManager().encrypt("secret".toByteArray())
    }

    @After
    fun clean() {
        context.deleteSharedPreferences(prefFile)
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                .deleteEntry(masterKeyAlias)
        }
    }
}