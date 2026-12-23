package com.sirjames.jamvault.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.repository.CredentialRepository
import com.sirjames.jamvault.domain.repository.CredentialUnreadableException
import com.sirjames.jamvault.security.ClipboardGuard
import com.sirjames.jamvault.ui.settings.SettingsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class CredentialDetailViewModel @Inject constructor(
    private val repository: CredentialRepository,
    private val clipboardGuard: ClipboardGuard,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val credentialId = CredentialId(checkNotNull(savedStateHandle.get<String>(ARG_CREDENTIAL_ID)))
    private val mutableUiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = mutableUiState.asStateFlow()

    private var isDeleted = false

    init {
        viewModelScope.launch {
            repository.observeHeader(credentialId).collect { header ->
                if (!isDeleted) {
                    mutableUiState.value = if (header == null) UiState.Missing else UiState.Ready(header)
                }
            }
        }
    }

    fun revealPassword() {
        val current = mutableUiState.value as? UiState.Ready ?: return
        if (current.password != null || current.isRevealing) return

        mutableUiState.value = current.copy(isRevealing = true)
        viewModelScope.launch {
            try {
                val secret = repository.revealSecret(credentialId)
                val latest = mutableUiState.value as? UiState.Ready ?: return@launch
                if (secret == null) {
                    mutableUiState.value = UiState.Missing
                } else {
                    mutableUiState.value = latest.copy(
                        password = secret.password,
                        notes = secret.notes,
                        isRevealing = false
                    )
                }
            } catch (_: CredentialUnreadableException) {
                mutableUiState.value = UiState.Unreadable(current.header)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = UiState.Failure(error.message ?: "Unable to reveal this credential.")
            }
        }
    }

    fun hidePassword() {
        val current = mutableUiState.value as? UiState.Ready ?: return
        mutableUiState.value = current.copy(password = null, notes = null, copied = false)
    }

    fun copyPassword() {
        val current = mutableUiState.value as? UiState.Ready ?: return
        val password = current.password ?: return
        try {
            clipboardGuard.copySecret(password)
            mutableUiState.value = current.copy(copied = true)
        } catch (error: Exception) {
            mutableUiState.value = UiState.Failure(error.message ?: "Unable to copy the password.")
        }
    }

    fun delete() {
        viewModelScope.launch {
            try {
                repository.delete(credentialId)
                isDeleted = true
                mutableUiState.value = UiState.Deleted
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = UiState.Failure(error.message ?: "Unable to delete this credential.")
            }
        }
    }

    sealed interface UiState {
        data object Loading : UiState
        data object Missing : UiState
        data object Deleted : UiState
        data class Ready(
            val header: CredentialHeader,
            val password: String? = null,
            val notes: String? = null,
            val isRevealing: Boolean = false,
            val copied: Boolean = false
        ) : UiState {
            override fun toString(): String = "Ready(id=${header.id}, revealed=${password != null})"
        }
        data class Unreadable(val header: CredentialHeader) : UiState
        data class Failure(val message: String) : UiState
    }

    private companion object {
        const val ARG_CREDENTIAL_ID = "credentialId"
    }
}