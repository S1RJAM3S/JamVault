package com.sirjames.jamvault.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sirjames.jamvault.crypto.CryptoManager
import com.sirjames.jamvault.domain.usecase.ResumeRotationUseCase
import com.sirjames.jamvault.security.VaultLockState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class VaultSessionViewModel @Inject constructor(
    private val vaultLockState: VaultLockState,
    private val cryptoManager: CryptoManager,
    private val resumeRotation: ResumeRotationUseCase
) : ViewModel() {

    val isLocked = vaultLockState.isLocked

    private val mutableUiState = MutableStateFlow<UiState>(UiState.Preparing)
    val uiState = mutableUiState.asStateFlow()

    init {
        prepareForAuthentication()
    }

    fun retryPreparation() {
        if (mutableUiState.value is UiState.Preparing || mutableUiState.value.isUnlocking) return
        prepareForAuthentication()
    }

    private fun prepareForAuthentication() {
        mutableUiState.value = UiState.Preparing
        viewModelScope.launch {
            try {
                cryptoManager.prepareForAuthentication()
                mutableUiState.value = UiState.Idle
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = UiState.PreparationError(DEFAULT_ERROR_MESSAGE)
            }
        }
    }

    fun onAuthenticated() {
        if (mutableUiState.value.isUnlocking || !mutableUiState.value.canAuthenticate || !vaultLockState.isLocked.value) return

        val generation = vaultLockState.generation()
        if (!vaultLockState.beginUnlockAttempt(generation)) return

        viewModelScope.launch {
            mutableUiState.value = UiState.Unlocking
            try {
                cryptoManager.openSession()
                resumeRotation()
                if (!vaultLockState.unlock(generation)) {
                    cryptoManager.closeSession()
                    mutableUiState.value = UiState.Idle
                    return@launch
                }
                mutableUiState.value = UiState.Idle
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                cryptoManager.closeSession()
                mutableUiState.value = UiState.Error(DEFAULT_ERROR_MESSAGE)
            }
        }
    }

    private companion object {
        const val DEFAULT_ERROR_MESSAGE =
            "Something went wrong. Please check your device security settings and try again :<"
    }

    sealed interface UiState {
        val isPreparing: Boolean
        val isUnlocking: Boolean
        val canAuthenticate: Boolean
        val error: String?

        data object Preparing : UiState {
            override val isPreparing = true
            override val isUnlocking = false
            override val canAuthenticate = false
            override val error: String? = null
        }

        data object Idle : UiState {
            override val isPreparing = false
            override val isUnlocking = false
            override val canAuthenticate = true
            override val error: String? = null
        }

        data object Unlocking : UiState {
            override val isPreparing = false
            override val isUnlocking = true
            override val canAuthenticate = false
            override val error: String? = null
        }

        data class Error(override val error: String) : UiState {
            override val isPreparing = false
            override val isUnlocking = false
            override val canAuthenticate = true
        }

        data class PreparationError(override val error: String) : UiState {
            override val isPreparing = false
            override val isUnlocking = false
            override val canAuthenticate = false
        }
    }
}