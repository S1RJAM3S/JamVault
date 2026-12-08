package com.sirjames.jamvault.data.local

/**
 * Projection used by queries, no ciphertexts here
 * so queries never read them from disk
 */
data class CredentialHeaderRow(
    val id: String,
    val name: String,
    val user: String,
    val updatedAt: Long,
)
