package com.sirjames.jamvault.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.test.assertFailsWith

class CredentialModelsTest {

    @Test
    fun credentialId_blank_throws() {
        assertFailsWith<IllegalArgumentException> { CredentialId(" ") }
        assertFailsWith<IllegalArgumentException> { CredentialId("") }
    }

    @Test
    fun credentialId_toString_returnsRawValue() {
        assertThat(CredentialId("SirJames").toString()).isEqualTo("SirJames")
    }

    @Test
    fun credentialId_generate_returnsDistinctNonBlankIds() {
        val ids = List(100) { CredentialId.generate() }

        assertThat(ids.map { it.value }.toSet()).hasSize(100)
        assertThat(ids.all { it.value.isNotBlank() }).isTrue()
    }

    @Test
    fun credentialSecret_toString_maskAllValue() {
        val secret = CredentialSecret(password = "S1RJAM3S!", notes = "Note here!")

        assertThat(secret.toString()).doesNotContain("S1RJAM3S!")
        assertThat(secret.toString()).doesNotContain("Note here!")
    }

    @Test
    fun credentialSecret_defaultNotes_isEmpty() {
        assertThat(CredentialSecret(password = "Hehe").notes).isEmpty()
    }
}