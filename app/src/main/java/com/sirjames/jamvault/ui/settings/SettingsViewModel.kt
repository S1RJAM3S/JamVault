package com.sirjames.jamvault.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sirjames.jamvault.domain.usecase.RotateKeyUseCase
import com.sirjames.jamvault.security.ClipboardGuard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val rotateKeyUseCase: RotateKeyUseCase,
    private val clipboardGuard: ClipboardGuard
) : ViewModel() {

    private val mutableUiState = MutableStateFlow<UiState>(
        UiState.Content(autoClearClipboard = clipboardGuard.isAutoClearEnabled())
    )
    val uiState: StateFlow<UiState> = mutableUiState.asStateFlow()

    fun setAutoClearClipboard(enabled: Boolean) {
        clipboardGuard.setAutoClearEnabled(enabled)
        val current = mutableUiState.value as? UiState.Content ?: return
        mutableUiState.value = current.copy(autoClearClipboard = enabled)
    }

    fun rotateKey() {
        val current = mutableUiState.value as? UiState.Content ?: return
        if (current.isRotating) return
        viewModelScope.launch {
            mutableUiState.value = current.copy(
                isRotating = true,
                completed = false,
                error = null
            )
            try {
                rotateKeyUseCase()
                val latest = mutableUiState.value as? UiState.Content ?: return@launch
                mutableUiState.value = latest.copy(
                    isRotating = false,
                    completed = true
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                val latest = mutableUiState.value as? UiState.Content ?: return@launch
                mutableUiState.value = latest.copy(
                    isRotating = false,
                    error = error.message ?: "Key rotation failed :<"
                )
            }
        }
    }

    sealed interface UiState {
        val autoClearClipboard: Boolean
        val isRotating: Boolean
        val completed: Boolean
        val error: String?

        data class Content(
            override val autoClearClipboard: Boolean,
            override val isRotating: Boolean = false,
            override val completed: Boolean = false,
            override val error: String? = null
        ) : UiState
    }
}