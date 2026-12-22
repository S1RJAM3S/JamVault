package com.sirjames.jamvault.di

import android.content.Context
import com.sirjames.jamvault.crypto.CryptoManager
import com.sirjames.jamvault.crypto.KeyRotation
import com.sirjames.jamvault.crypto.TinkCryptoManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CryptoModule {

    @Binds
    abstract fun bindCryptoManager(impl: TinkCryptoManager): CryptoManager

    @Binds
    abstract fun bindKeyRotation(impl: TinkCryptoManager): KeyRotation

    companion object {
        @Provides
        @Singleton
        fun provideTinkCryptoManager(@ApplicationContext context: Context): TinkCryptoManager =
            TinkCryptoManager(context)
    }
}