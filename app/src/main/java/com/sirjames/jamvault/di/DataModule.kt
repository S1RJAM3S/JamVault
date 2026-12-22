package com.sirjames.jamvault.di

import android.content.Context
import androidx.room3.Room
import com.sirjames.jamvault.data.local.CredentialDao
import com.sirjames.jamvault.data.local.RoomWriteTransactionRunner
import com.sirjames.jamvault.data.local.TransactionRunner
import com.sirjames.jamvault.data.local.VaultDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindWriteTransactionRunner(impl: RoomWriteTransactionRunner): TransactionRunner

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): VaultDatabase = Room.databaseBuilder(context,
            VaultDatabase::class.java, "vault.db").build()

        @Provides
        fun provideCredentialDao(database: VaultDatabase): CredentialDao = database.credentialDao()
    }
}