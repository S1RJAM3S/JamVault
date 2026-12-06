package com.sirjames.jamvault.domain.repository

import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import kotlinx.coroutines.flow.Flow

interface CredentialRepository {
    fun observeHeaders(query: String = ""): Flow<List<CredentialHeader>>
    fun observeHeader(id: CredentialId): Flow<CredentialHeader>
    suspend fun revealSecret(id: CredentialId): CredentialSecret
    suspend fun save(payload: CredentialPayload)
    suspend fun delete(id: CredentialId)
}

class CredentialUnreadableException(
    val id: CredentialId,
    cause: Throwable
) : Exception("Credential $id could not be decrypted", cause)