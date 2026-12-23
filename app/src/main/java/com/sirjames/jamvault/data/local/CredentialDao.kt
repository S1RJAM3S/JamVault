package com.sirjames.jamvault.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CredentialDao {
    @Query("SELECT id, name, user, updatedAt FROM credentials ORDER BY name COLLATE NOCASE ASC")
    fun observeAllHeaders(): Flow<List<CredentialHeaderRow>>

    @Query("SELECT id, name, user, updatedAt FROM credentials " +
    "WHERE name LIKE '%' || :pattern || '%' ESCAPE '\\' " +
    "OR user LIKE '%' || :pattern || '%' ESCAPE '\\ '" +
    "ORDER BY name COLLATE NOCASE ASC")
    fun searchHeader(pattern: String): Flow<List<CredentialHeaderRow>>

    @Query("SELECT id, name, user, updatedAt FROM credentials WHERE id = :id")
    fun observeHeader(id: String): Flow<CredentialHeaderRow?>

    @Query("SELECT * FROM credentials WHERE id = :id")
    suspend fun getById(id: String): CredentialEntity?

    @Query("SELECT createdAt FROM credentials WHERE id = :id")
    suspend fun getCreatedAt(id: String): Long?

    @Query("SELECT * FROM credentials")
    suspend fun getAll(): List<CredentialEntity>

    @Upsert
    suspend fun upsert(entity: CredentialEntity)

    @Upsert
    suspend fun upsertAll(entities: List<CredentialEntity>)

    @Query("DELETE FROM credentials WHERE id = :id")
    suspend fun deleteById(id: String)
}