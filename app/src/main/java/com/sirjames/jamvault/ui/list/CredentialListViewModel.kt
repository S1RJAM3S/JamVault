package com.sirjames.jamvault.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.repository.CredentialRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class CredentialListViewModel @Inject constructor(
    repository: CredentialRepository
) : ViewModel() {

    private val mutableSearchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = mutableSearchQuery.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val uiState = mutableSearchQuery
        .debounce(200.milliseconds)
        .distinctUntilChanged()
        .flatMapLatest { query ->
            repository.observeHeaders(query)
                .map<List<CredentialHeader>, UiState> { headers -> UiState.Content(headers) }
                .catch { error -> emit(UiState.Error(error.message ?: "Unable to load credentials :<")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)


    fun onSearchQueryChanged(query: String) {
        mutableSearchQuery.value = query
    }

    sealed interface UiState {
        data object Loading : UiState
        data class Content(val credentials: List<CredentialHeader>) : UiState
        data class Error(val message: String) : UiState
    }
}