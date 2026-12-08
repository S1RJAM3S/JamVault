package com.sirjames.jamvault.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "credentials")
data class CredentialEntity(
    @PrimaryKey val id: String,
    val name: String,
    val user: String,
    val passwordCt: ByteArray,
    val notesCt: ByteArray,
    val createdAt: Long,
    val updatedAt: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CredentialEntity) return false
        return id == other.id &&
                name == other.name &&
                user == other.user &&
                passwordCt.contentEquals(other.passwordCt) &&
                notesCt.contentEquals(other.notesCt) &&
                createdAt == other.createdAt &&
                updatedAt == other.updatedAt
    }

    override fun hashCode(): Int {
        var res = id.hashCode()
        res = 31 * res + name.hashCode()
        res = 31 * res + user.hashCode()
        res = 31 * res + passwordCt.contentHashCode()
        res = 31 * res + notesCt.contentHashCode()
        res = 31 * res + createdAt.hashCode()
        res = 31 * res + updatedAt.hashCode()
        return res
    }

    // No secrets for you >:c
    override fun toString(): String = "CredentialEntity(id=$id, name=$name)"
}
