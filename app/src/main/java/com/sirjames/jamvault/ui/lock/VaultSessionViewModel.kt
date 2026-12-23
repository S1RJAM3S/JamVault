package com.sirjames.jamvault.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private val resumeRotation: ResumeRotationUseCase
) : ViewModel() {

    val isLocked = vaultLockState.isLocked

    private val mutableUiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState = mutableUiState.asStateFlow()

    fun onAuthenticated() {
        if (mutableUiState.value.isUnlocking || !vaultLockState.isLocked.value) return

        viewModelScope.launch {
            mutableUiState.value = UiState.Unlocking
            try {
                resumeRotation()
                vaultLockState.unlock()
                mutableUiState.value = UiState.Idle
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = UiState.Error(error.message ?: "Unable to resume key rotation.")
            }
        }
    }

    sealed interface UiState {
        val isUnlocking: Boolean
        val error: String?

        data object Idle : UiState {
            override val isUnlocking = false
            override val error: String? = null
        }

        data object Unlocking : UiState {
            override val isUnlocking = true
            override val error: String? = null
        }

        data class Error(override val error: String) : UiState {
            override val isUnlocking = false
        }
    }
}