package com.sirjames.jamvault.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsContent(
        state = state,
        onBack = onBack,
        onAutoClearClipboardChanged = viewModel::setAutoClearClipboard,
        onRotateKey = viewModel::rotateKey
    )
}

@Composable
fun SettingsContent(
    state: SettingsViewModel.UiState,
    onBack: () -> Unit,
    onAutoClearClipboardChanged: (Boolean) -> Unit,
    onRotateKey: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            ClipboardSection(
                autoClearClipboard = state.autoClearClipboard,
                onAutoClearClipboardChanged = onAutoClearClipboardChanged
            )

            EncryptionSection(
                isRotating = state.isRotating,
                completed = state.completed,
                error = state.error,
                onRotateKey = onRotateKey
            )
        }
    }
}

@Composable
private fun ClipboardSection(
    autoClearClipboard: Boolean,
    onAutoClearClipboardChanged: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Clipboard auto-clear", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Clear copied passwords after 30 seconds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = autoClearClipboard,
                onCheckedChange = onAutoClearClipboardChanged
            )
        }
    }
}

@Composable
private fun EncryptionSection(
    isRotating: Boolean,
    completed: Boolean,
    error: String?,
    onRotateKey: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Encryption", style = MaterialTheme.typography.titleMedium)
        Text(
            "Rotate the vault encryption key and re-encrypt stored credentials. Use with caution >:c!",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = onRotateKey,
            enabled = !isRotating,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isRotating) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                Text(" Rotating key...")
            } else {
                Text("Rotate key")
            }
        }
        if (completed) {
            Text("Key rotation completed!", color = MaterialTheme.colorScheme.primary)
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
    }
}