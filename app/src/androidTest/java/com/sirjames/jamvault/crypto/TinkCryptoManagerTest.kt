package com.sirjames.jamvault.crypto

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@RunWith(AndroidJUnit4::class)
class TinkCryptoManagerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    @OptIn(ExperimentalUuidApi::class)
    private val suffix = Uuid.random().toString().replace("-", "").take(12)
    private val keysetName = "test_keyset_$suffix"
    private val prefFile = "test_keyset_prefs_$suffix"
    private val masterKey = "test_master_key_$suffix"

    private val data = "Here's a secret message 143".toByteArray()
    private val ad = "row-1|password".toByteArray()

    private fun newManager() = TinkCryptoManager(
        context,
        keysetName = keysetName,
        prefFile = prefFile,
        masterKeyUri = "android-keystore://$masterKey"
    )

    @After
    fun clean() {
        context.deleteSharedPreferences(prefFile)
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(masterKey)
        }
    }

}