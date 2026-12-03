package com.sirjames.jamvault.crypto

interface KeyRotation {
    suspend fun rotate(store: EncryptedStore)
    suspend fun resumeRotation(store: EncryptedStore): Boolean
}