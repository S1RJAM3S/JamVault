package com.sirjames.jamvault.domain.usecase

import com.sirjames.jamvault.crypto.EncryptedStore
import com.sirjames.jamvault.crypto.KeyRotation
import javax.inject.Inject

class RotateKeyUseCase @Inject constructor(
    private val keyRotation: KeyRotation,
    private val encryptedStore: EncryptedStore
) {
    suspend operator fun invoke() {
        keyRotation.rotate(encryptedStore)
    }
}