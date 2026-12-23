package com.sirjames.jamvault.data.mapper

import com.google.common.truth.Truth.assertThat
import com.sirjames.jamvault.data.local.CredentialHeaderRow
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import com.sirjames.jamvault.testutil.TestCryptoManager
import com.sirjames.jamvault.testutil.asLatin1
import com.sirjames.jamvault.testutil.withLastbitFlipped
import org.junit.Test
import java.security.GeneralSecurityException
import kotlin.test.assertFailsWith
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class CredentialMapperTest {

    private val mapper = CredentialMapper(TestCryptoManager())
    private val id = CredentialId("11111111-1111-1111-1111-111111111111")

    private fun payload(
        password: String = "S1RJAM3S!",
        notes: String = "Here's a secret hehe 143"
    ) = CredentialPayload(id, "example.com", "SirJames", CredentialSecret(password, notes))

    @Test
    fun toEntity_validPayload_copyPlaintextFieldAndTimestamp() {
        val entity = mapper.toEntity(payload(), createdAt = 10L, updatedAt = 20L)

        assertThat(entity.id).isEqualTo(id.value)
        assertThat(entity.name).isEqualTo("example.com")
        assertThat(entity.user).isEqualTo("SirJames")
        assertThat(entity.createdAt).isEqualTo(10L)
        assertThat(entity.updatedAt).isEqualTo(20L)
    }

    @Test
    fun toEntity_validPayload_doesNotStoresPlaintextSecret() {
        val entity = mapper.toEntity(payload(), 1L, 1L)

        assertThat(entity.passwordCt.asLatin1()).doesNotContain("S1RJAM3S!")
        assertThat(entity.notesCt.asLatin1()).doesNotContain("Here's a secret hehe 143")
    }

    @Test
    fun toEntity_equalPayload_resultDifferentCiphertext() {
        val first = mapper.toEntity(payload(), 1L, 1L)
        val second = mapper.toEntity(payload(), 1L, 1L)

        assertThat(first.passwordCt).isNotEqualTo(second.passwordCt)
        assertThat(first.notesCt).isNotEqualTo(second.notesCt)
    }

    @Test
    fun toSecret_afterToEntity_returnPlaintext() {
        val entity = mapper.toEntity(payload(), 1L, 1L)

        assertThat(mapper.toSecret(entity))
            .isEqualTo(CredentialSecret("S1RJAM3S!", "Here's a secret hehe 143"))
    }

    @Test
    fun toSecret_emptyNotes_roundTrip() {
        val entity = mapper.toEntity(payload(notes = ""), 1L, 1L)

        assertThat(mapper.toSecret(entity).notes).isEmpty()
    }

    @Test
    fun toSecret_unicodeSecret_roundTrip() {
        val secret = CredentialSecret(password = "mật khẩu 🔐", notes = "ghi chú ✓")
        val entity = mapper.toEntity(payload().copy(secret = secret), 1L, 1L)

        assertThat(mapper.toSecret(entity)).isEqualTo(secret)
    }

    @Test
    fun toSecret_passwordAndNotesSwapped_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val swapped = entity.copy(passwordCt = entity.notesCt, notesCt = entity.passwordCt)

        assertFailsWith<GeneralSecurityException> { mapper.toSecret(swapped) }
    }

    @Test
    fun toSecret_ciphertextMovedToDifferentRow_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val moved = entity.copy(id = "Hehe")

        assertFailsWith<GeneralSecurityException> { mapper.toSecret(moved) }
    }

    @Test
    fun toSecret_tamperedCiphertext_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val tampered = entity.copy(passwordCt = entity.passwordCt.withLastbitFlipped())

        assertFailsWith<GeneralSecurityException> { mapper.toSecret(tampered) }
    }

    @Test
    fun toSecret_encryptedWithDifferentKey_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val otherMapper = CredentialMapper(TestCryptoManager())

        assertFailsWith<GeneralSecurityException> { otherMapper.toSecret(entity) }
    }

    @Test
    fun reEncrypt_validRow_changeCiphertextButKeepSecretAndTimestamp() {
        val entity = mapper.toEntity(payload(), 10L, 20L)

        val reEntity = mapper.reEncrypt(entity)

        assertThat(reEntity.passwordCt).isNotEqualTo(entity.passwordCt)
        assertThat(reEntity.notesCt).isNotEqualTo(entity.notesCt)
        assertThat(mapper.toSecret(reEntity)).isEqualTo(mapper.toSecret(entity))
        assertThat(reEntity.id).isEqualTo(entity.id)
        assertThat(reEntity.name).isEqualTo(entity.name)
        assertThat(reEntity.user).isEqualTo(entity.user)
        assertThat(reEntity.createdAt).isEqualTo(10L)
        assertThat(reEntity.updatedAt).isEqualTo(20L)
    }

    @Test
    fun reEncrypt_tamperedRow_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val tampered = entity.copy(passwordCt = entity.passwordCt.withLastbitFlipped())

        assertFailsWith<GeneralSecurityException> { mapper.reEncrypt(tampered) }
    }

    @Test
    fun verify_validRow_success() {
        val entity = mapper.toEntity(payload(), 1L, 1L)

        mapper.verify(entity)
    }

    @Test
    fun verify_tamperedRow_throws() {
        val entity = mapper.toEntity(payload(), 1L, 1L)
        val tampered = entity.copy(passwordCt = entity.passwordCt.withLastbitFlipped())

        assertFailsWith<GeneralSecurityException> { mapper.verify(tampered) }
    }

    @OptIn(ExperimentalTime::class)
    @Test
    fun toDomain_headerRow_mapAllField() {
        val row = CredentialHeaderRow(id.value, "example.com", "SirJames", updatedAt = 1_700_000_000L)

        val header = row.toDomain()

        assertThat(header.id).isEqualTo(id)
        assertThat(header.name).isEqualTo("example.com")
        assertThat(header.user).isEqualTo("SirJames")
        assertThat(header.updatedAt).isEqualTo(Instant.fromEpochMilliseconds(1_700_000_000L))
    }

    @Test
    fun toString_entityPayloadAndSecret_notLeakSecret() {
        val entity = mapper.toEntity(payload(), 1L, 1L)

        assertThat(payload().secret.toString()).doesNotContain("S1RJAM3S!")
        assertThat(payload().secret.toString()).doesNotContain("Here's a secret hehe 143")
        assertThat(payload().toString()).doesNotContain("S1RJAM3S!")
        assertThat(entity.toString()).contains(id.value)
        assertThat(entity.toString()).doesNotContain("Cipher")
    }
}