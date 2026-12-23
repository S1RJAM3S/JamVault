package com.sirjames.jamvault.di

import com.sirjames.jamvault.crypto.EncryptedStore
import com.sirjames.jamvault.data.repository.CredentialRepositoryImpl
import com.sirjames.jamvault.domain.repository.CredentialRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindCredentialRepository(impl: CredentialRepositoryImpl): CredentialRepository

    @Binds
    abstract fun bindEncryptedStore(impl: CredentialRepositoryImpl): EncryptedStore
}