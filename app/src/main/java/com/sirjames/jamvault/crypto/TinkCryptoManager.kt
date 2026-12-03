package com.sirjames.jamvault.crypto

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager

class TinkCryptoManager(context: Context) : CryptoManager {
    private val keysetManager: AndroidKeysetManager
    private val aead: Aead

    init {
        AeadConfig.register()
        keysetManager = AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, KEYSET_NAME, PREF_FILE)
            .withKeyTemplate(KeyTemplates.get(KEY_TEMPLATE))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
        aead = buildAead()
    }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray = aead.encrypt(plaintext, associatedData)

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = aead.decrypt(ciphertext, associatedData)

    private fun buildAead(): Aead = keysetManager.keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)

    private companion object {
        const val KEYSET_NAME = "vault_keyset"
        const val PREF_FILE = "vault_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://vault_master_key"
        const val KEY_TEMPLATE = "AES256_GCM"
    }
}