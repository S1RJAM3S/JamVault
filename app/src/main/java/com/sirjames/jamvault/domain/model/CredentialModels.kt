package com.sirjames.jamvault.domain.model

import java.util.UUID
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@JvmInline
value class CredentialId(val value: String) {
    init {
        require(value.isNotBlank()) { "CredentialId not found! :<" }
    }

    override fun toString(): String = value

    companion object {
        fun generate(): CredentialId = CredentialId((UUID.randomUUID()).toString())
    }
}

data class CredentialHeader @OptIn(ExperimentalTime::class) constructor(
    val id: CredentialId,
    val name: String,
    val user: String,
    val updatedAt: Instant
)

data class CredentialSecret(
    val password: String,
    val notes: String = "",
) {
    // No secrets here >:c
    override fun toString(): String = "CredentialSecrets(SirJames143)"
}

/** Input for creating or updating a credential */
data class CredentialPayload(
    val id: CredentialId,
    val name: String,
    val user: String,
    val secret: CredentialSecret
)
