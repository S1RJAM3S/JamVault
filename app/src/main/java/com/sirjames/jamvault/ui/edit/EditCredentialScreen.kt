package com.sirjames.jamvault.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun EditCredentialScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: EditCredentialViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        if (uiState is EditCredentialViewModel.UiState.Saved) onSaved()
    }

    EditCredentialContent(
        uiState = uiState,
        onBack = onBack,
        onNameChanged = viewModel::onNameChanged,
        onUserChanged = viewModel::onUserChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onNotesChanged = viewModel::onNotesChanged,
        onSave = viewModel::save
    )
}

@Composable
fun EditCredentialContent(
    uiState: EditCredentialViewModel.UiState,
    onBack: () -> Unit,
    onNameChanged: (String) -> Unit,
    onUserChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit
) {
    val title = if ((uiState as? EditCredentialViewModel.UiState.Ready)?.isEditing == true) {
        "Edit credential"
    } else {
        "Add credential"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        when (val state = uiState) {
            EditCredentialViewModel.UiState.Loading -> Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center
            ) { CircularProgressIndicator() }

            EditCredentialViewModel.UiState.Saved -> Unit

            is EditCredentialViewModel.UiState.Failure -> Text(
                state.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(padding).padding(16.dp)
            )

            is EditCredentialViewModel.UiState.Ready -> CredentialForm(
                state = state,
                onNameChanged = onNameChanged,
                onUserChanged = onUserChanged,
                onPasswordChanged = onPasswordChanged,
                onNotesChanged = onNotesChanged,
                onSave = onSave,
                modifier = Modifier.padding(padding)
            )
        }
    }
}

@Composable
private fun CredentialForm(
    state: EditCredentialViewModel.UiState.Ready,
    onNameChanged: (String) -> Unit,
    onUserChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val passwordState: TextFieldState = rememberTextFieldState(initialText = state.password)

    LaunchedEffect(state.password) {
        if (passwordState.text.toString() != state.password) {
            passwordState.edit {
                replace(0, length, state.password)
            }
        }
    }

    LaunchedEffect(passwordState) {
        snapshotFlow { passwordState.text.toString() }.collect { updated ->
            if (updated != state.password) {
                onPasswordChanged(updated)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = state.name,
            onValueChange = onNameChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Name") },
            singleLine = true
        )
        OutlinedTextField(
            value = state.user,
            onValueChange = onUserChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Username / email") },
            singleLine = true
        )
        OutlinedSecureTextField(
            state = passwordState,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") },
            textObfuscationMode = TextObfuscationMode.RevealLastTyped
        )
        OutlinedTextField(
            value = state.notes,
            onValueChange = onNotesChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Notes") },
            minLines = 3
        )
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = onSave,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Text("Save")
            }
        }
    }
}