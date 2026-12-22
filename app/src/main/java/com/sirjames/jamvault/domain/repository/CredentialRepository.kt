package com.sirjames.jamvault.domain.repository

import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import kotlinx.coroutines.flow.Flow

/**
 * Interface for the UI and domain layers to reach stored credentials
 *
 * Observations never decrypt, only [revealSecret]
 */
interface CredentialRepository {

    /** Query headers. A blank [query] returns everything */
    fun observeHeaders(query: String = ""): Flow<List<CredentialHeader>>

    /** Query header for one credential; emits null if it does not exist or is deleted */
    fun observeHeader(id: CredentialId): Flow<CredentialHeader?>

    /**
     * Decrypts the secret of one credential; or return null if not exist
     *
     * @throws CredentialUnreadableException if decryption fails (tampering or lost key :<)
     */
    suspend fun revealSecret(id: CredentialId): CredentialSecret?

    /** CRUD */
    suspend fun save(payload: CredentialPayload)
    suspend fun delete(id: CredentialId)
}

class CredentialUnreadableException(
    val id: CredentialId,
    cause: Throwable
) : Exception("Credential $id could not be decrypted", cause)