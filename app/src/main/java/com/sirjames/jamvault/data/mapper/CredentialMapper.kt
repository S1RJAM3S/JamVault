package com.sirjames.jamvault.data.mapper

import com.sirjames.jamvault.crypto.CryptoManager
import com.sirjames.jamvault.data.local.CredentialEntity
import com.sirjames.jamvault.data.local.CredentialHeaderRow
import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
fun CredentialHeaderRow.toDomain(): CredentialHeader = CredentialHeader(
    id = CredentialId(id),
    name = name,
    user = user,
    updatedAt = Instant.fromEpochMilliseconds(updatedAt)
)

class CredentialMapper(private val crypto: CryptoManager) {
    fun toEntity(payload: CredentialPayload, createdAt: Long, updatedAt: Long): CredentialEntity {
        val id = payload.id.value
        return CredentialEntity(
            id = id,
            name = payload.name,
            user = payload.user,
            passwordCt = encrypt(id, Field.PASSWORD, payload.secret.password),
            notesCt = encrypt(id, Field.NOTES, payload.secret.password),
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    /** @throws java.security.GeneralSecurityException if any field fails to decrypt. */
    fun toSecret(entity: CredentialEntity): CredentialSecret = CredentialSecret(
        password = decrypt(entity.id, Field.PASSWORD, entity.passwordCt),
        notes = decrypt(entity.id, Field.NOTES, entity.notesCt),
    )

    fun reEncrypt(entity: CredentialEntity): CredentialEntity = entity.copy(
        passwordCt = reEncryptField(entity.id, Field.PASSWORD, entity.passwordCt),
        notesCt = reEncryptField(entity.id, Field.NOTES, entity.notesCt),
    )

    /** Proves every field decrypts, without building Strings. */
    fun verify(entity: CredentialEntity) {
        decryptBytes(entity.id, Field.PASSWORD, entity.passwordCt).fill(0)
        decryptBytes(entity.id, Field.NOTES, entity.notesCt).fill(0)
    }

    private fun encrypt(id: String, field: Field, pt: String): ByteArray {
        val ptBytes = pt.toByteArray(Charsets.UTF_8)
        try {
            return crypto.encrypt(ptBytes, associatedData(id, field))
        } finally {
            ptBytes.fill(0)
        }
    }

    private fun decrypt(id: String, field: Field, ct: ByteArray): String {
        val ptBytes = decryptBytes(id, field, ct)
        try {
            return String(ptBytes, Charsets.UTF_8)
        } finally {
            ptBytes.fill(0)
        }
    }

    private fun decryptBytes(id: String, field: Field, ct: ByteArray): ByteArray = crypto.decrypt(ct, associatedData(id, field))

    private fun reEncryptField(id: String, field: Field, ct: ByteArray): ByteArray {
        val associatedData = associatedData(id, field)
        val pt = crypto.decrypt(ct, associatedData)
        try {
            return crypto.encrypt(pt, associatedData)
        } finally {
            pt.fill(0)
        }
    }

    private enum class Field(val tag: String) {
        PASSWORD("password"),
        NOTES("notes"),
    }

    private fun associatedData(id: String, field: Field): ByteArray ="$AAD_PREFIX|$id|${field.tag}".toByteArray(Charsets.UTF_8)

    private companion object {
        // Versioning let future releases be told apart -> Forward security!
        const val AAD_PREFIX = "jamvault.credential.v1"
    }
}