package com.sirjames.jamvault.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.domain.model.CredentialPayload
import com.sirjames.jamvault.domain.model.CredentialSecret
import com.sirjames.jamvault.domain.repository.CredentialRepository
import com.sirjames.jamvault.ui.settings.SettingsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class EditCredentialViewModel @Inject constructor(
    private val repository: CredentialRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val isEditing = savedStateHandle.get<Boolean>(KEY_IS_EDITING)
        ?: (savedStateHandle.get<String>(ARG_CREDENTIAL_ID) != null)
    val credentialId = CredentialId(
        savedStateHandle.get<String>(KEY_STABLE_ID)
            ?: savedStateHandle.get<String>(ARG_CREDENTIAL_ID)
            ?: CredentialId.generate().value
    )

    private val mutableUiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = mutableUiState.asStateFlow()

    init {
        savedStateHandle[KEY_STABLE_ID] = credentialId.value
        savedStateHandle[KEY_IS_EDITING] = isEditing
        if (isEditing) loadCredential() else {
            mutableUiState.value = UiState.Ready(isEditing = false)
        }
    }

    fun onNameChanged(value: String) = updateForm { copy(name = value, error = null) }
    fun onUserChanged(value: String) = updateForm { copy(user = value, error = null) }
    fun onPasswordChanged(value: String) = updateForm { copy(password = value, error = null) }
    fun onNotesChanged(value: String) = updateForm { copy(notes = value, error = null) }

    fun save() {
        val current = mutableUiState.value as? UiState.Ready ?: return
        val name = current.name.trim()
        val user = current.user.trim()

        if (name.isEmpty()) {
            mutableUiState.value = current.copy(error = "Enter a name for this credential.")
            return
        }
        if (current.password.isEmpty()) {
            mutableUiState.value = current.copy(error = "Enter a password.")
            return
        }

        viewModelScope.launch {
            mutableUiState.value = current.copy(isSaving = true, error = null)
            try {
                repository.save(
                    CredentialPayload(
                        id = credentialId,
                        name = name,
                        user = user,
                        secret = CredentialSecret(current.password, current.notes)
                    )
                )
                mutableUiState.value = UiState.Saved
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = current.copy(
                    isSaving = false,
                    error = error.message ?: "Unable to save this credential."
                )
            }
        }
    }

    private fun loadCredential() {
        viewModelScope.launch {
            try {
                val header = repository.observeHeader(credentialId).first()
                    ?: run {
                        mutableUiState.value = UiState.Failure("Credential not found.")
                        return@launch
                    }
                val secret = repository.revealSecret(credentialId)
                    ?: run {
                        mutableUiState.value = UiState.Failure("Credential not found.")
                        return@launch
                    }
                mutableUiState.value = UiState.Ready(
                    name = header.name,
                    user = header.user,
                    password = secret.password,
                    notes = secret.notes,
                    isEditing = true
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableUiState.value = UiState.Failure(
                    error.message ?: "This credential could not be opened."
                )
            }
        }
    }

    private inline fun updateForm(transform: UiState.Ready.() -> UiState.Ready) {
        val current = mutableUiState.value as? UiState.Ready ?: return
        mutableUiState.value = current.transform()
    }

    sealed interface UiState {
        data object Loading : UiState
        data class Ready(
            val name: String = "",
            val user: String = "",
            val password: String = "",
            val notes: String = "",
            val isEditing: Boolean,
            val isSaving: Boolean = false,
            val error: String? = null
        ) : UiState {
            override fun toString(): String = "Ready(isEditing=$isEditing, isSaving=$isSaving, hasPassword=${password.isNotEmpty()})"
        }
        data object Saved : UiState
        data class Failure(val message: String) : UiState
    }

    private companion object {
        const val ARG_CREDENTIAL_ID = "credentialId"
        const val KEY_STABLE_ID = "stableCredentialId"
        const val KEY_IS_EDITING = "isEditingCredential"
    }
}