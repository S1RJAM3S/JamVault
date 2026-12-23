package com.sirjames.jamvault.crypto

interface CryptoManager {
    val isSessionOpen: Boolean

    /** Creates and validates the authentication-bound Keystore key without using it. */
    suspend fun prepareForAuthentication()

    /** Loads the Tink keyset. Must only be called after a successful system authentication prompt. */
    suspend fun openSession()

    /** Drops all live Tink keyset and primitive references. */
    fun closeSession()

    fun encrypt(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray
    fun decrypt(ciphertext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray
}

class VaultLockedException : IllegalStateException(
    "The vault cryptographic session is locked. Authenticate before accessing credentials >:c!"
)

class CryptoSessionException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)