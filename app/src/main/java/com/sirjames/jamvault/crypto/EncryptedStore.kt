package com.sirjames.jamvault.crypto

interface EncryptedStore {
    suspend fun reEncryptAll(crypto: CryptoManager)
    suspend fun verifyAll(crypto: CryptoManager)
}