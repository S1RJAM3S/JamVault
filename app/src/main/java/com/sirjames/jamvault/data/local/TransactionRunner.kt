package com.sirjames.jamvault.data.local

import androidx.room3.useWriterConnection
import androidx.room3.withWriteTransaction
import javax.inject.Inject

/**
 * Run a block atomically, repositories do not depend on Room directly
 * Tests can substitute a fake
 */
interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}

class RoomWriteTransactionRunner @Inject constructor(
    private val database: VaultDatabase,
) : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = database.withWriteTransaction { block() }
}