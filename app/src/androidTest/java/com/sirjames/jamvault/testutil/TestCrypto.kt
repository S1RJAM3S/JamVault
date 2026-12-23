package com.sirjames.jamvault.testutil

import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.sirjames.jamvault.crypto.CryptoManager

class TestCryptoManager : CryptoManager {

    private val aead: Aead = run {
        AeadConfig.register()
        KeysetHandle.generateNew(KeyTemplates.get("AES256_GCM"))
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override val isSessionOpen: Boolean = true

    override suspend fun prepareForAuthentication() = Unit

    override suspend fun openSession() = Unit

    override fun closeSession() = Unit

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        aead.encrypt(plaintext, associatedData)

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray =
        aead.decrypt(ciphertext, associatedData)
}

fun ByteArray.withLastbitFlipped(): ByteArray = copyOf().also {
    it[it.lastIndex] = (it[it.lastIndex].toInt() xor 1).toByte()
}

fun ByteArray.asLatin1(): String = String(this, Charsets.ISO_8859_1)