package com.sirjames.jamvault.data.repository

import com.sirjames.jamvault.crypto.CryptoManager
import com.sirjames.jamvault.crypto.EncryptedStore
import com.sirjames.jamvault.data.local.CredentialDao
import com.sirjames.jamvault.data.local.TransactionRunner
import com.sirjames.jamvault.data.mapper.CredentialMapper
import com.sirjames.jamvault.data.mapper.toDomain
import com.sirjames.jamvault.di.DefaultDispatcher
import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import com.sirjames.jamvault.domain.repository.CredentialRepository
import com.sirjames.jamvault.domain.repository.CredentialUnreadableException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@Singleton
class CredentialRepositoryImpl @OptIn(ExperimentalTime::class)
@Inject constructor(
    private val dao: CredentialDao,
    crypto: CryptoManager,
    private val transactions: TransactionRunner,
    private val clock: Clock,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : CredentialRepository, EncryptedStore {

    private val mapper = CredentialMapper(crypto)

    private val cryptoOperations = Mutex()

    override fun observeHeaders(query: String): Flow<List<CredentialHeader>> {
        val trimmed = query.trim()
        val rows = if (trimmed.isEmpty()) {
            dao.observeAllHeaders()
        } else {
            dao.searchHeader(escapeLike(trimmed))
        }
        return rows.map { list -> list.map { it.toDomain() } }
    }

    override fun observeHeader(id: CredentialId): Flow<CredentialHeader?> =
        dao.observeHeader(id.value).map { it?.toDomain() }

    @OptIn(ExperimentalTime::class)
    override suspend fun revealSecret(id: CredentialId): CredentialSecret? = cryptoOperations.withLock {
        withContext(dispatcher) {
            val entity = dao.getById(id.value) ?: return@withContext null
            try {
                mapper.toSecret(entity)
            } catch (error: GeneralSecurityException) {
                throw CredentialUnreadableException(id, error)
            }
        }
    }

    @OptIn(ExperimentalTime::class)
    override suspend fun save(payload: CredentialPayload) = cryptoOperations.withLock {
        withContext(dispatcher) {
            transactions.run {
                val now = clock.now().toEpochMilliseconds()
                val createdAt = dao.getCreatedAt(payload.id.value) ?: now
                dao.upsert(mapper.toEntity(payload, createdAt = createdAt, updatedAt = now))
            }
        }
    }

    override suspend fun delete(id: CredentialId) = cryptoOperations.withLock {
        dao.deleteById(id.value)
    }

    override suspend fun reEncryptAll(crypto: CryptoManager) = cryptoOperations.withLock {
        val rotationMapper = CredentialMapper(crypto)
        withContext(dispatcher) {
            transactions.run {
                dao.upsertAll(dao.getAll().map(rotationMapper::reEncrypt))
            }
        }
    }

    override suspend fun verifyAll(crypto: CryptoManager) = cryptoOperations.withLock {
        val verificationMapper = CredentialMapper(crypto)
        withContext(dispatcher) {
            dao.getAll().forEach(verificationMapper::verify)
        }
    }

    private fun escapeLike(raw: String): String =
        raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}