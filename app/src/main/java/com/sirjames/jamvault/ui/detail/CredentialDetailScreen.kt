package com.sirjames.jamvault.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: CredentialDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        if (uiState is CredentialDetailViewModel.UiState.Deleted) onBack()
    }

    if (showDeleteConfirmation) {
        DeleteCredentialDialog(
            onDismiss = { showDeleteConfirmation = false },
            onConfirm = {
                showDeleteConfirmation = false
                viewModel.delete()
            }
        )
    }

    CredentialDetailContent(
        uiState = uiState,
        onBack = onBack,
        onEdit = onEdit,
        onRequestDelete = { showDeleteConfirmation = true },
        onRevealPassword = viewModel::revealPassword,
        onHidePassword = viewModel::hidePassword,
        onCopyPassword = viewModel::copyPassword
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialDetailContent(
    uiState: CredentialDetailViewModel.UiState,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onRequestDelete: () -> Unit,
    onRevealPassword: () -> Unit,
    onHidePassword: () -> Unit,
    onCopyPassword: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Credential") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    val ready = uiState as? CredentialDetailViewModel.UiState.Ready
                    if (ready != null) {
                        IconButton(onClick = { onEdit(ready.header.id.value) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = onRequestDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when (uiState) {
            CredentialDetailViewModel.UiState.Loading -> Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center
            ) { CircularProgressIndicator() }

            CredentialDetailViewModel.UiState.Missing -> Text(
                "Credential not found :<",
                modifier = Modifier.padding(padding).padding(16.dp)
            )

            CredentialDetailViewModel.UiState.Deleted -> Unit

            is CredentialDetailViewModel.UiState.Failure -> Text(
                uiState.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(padding).padding(16.dp)
            )

            is CredentialDetailViewModel.UiState.Unreadable -> Column(
                modifier = Modifier.padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(uiState.header.name, style = MaterialTheme.typography.headlineSmall)
                Text(uiState.header.user)
                Text(
                    "This credential could not be decrypted. What happened :<?",
                    color = MaterialTheme.colorScheme.error
                )
            }

            is CredentialDetailViewModel.UiState.Ready -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(uiState.header.name, style = MaterialTheme.typography.headlineSmall)
                Text(uiState.header.user, style = MaterialTheme.typography.bodyLarge)

                PasswordCard(
                    password = uiState.password,
                    isRevealing = uiState.isRevealing,
                    copied = uiState.copied,
                    onReveal = onRevealPassword,
                    onHide = onHidePassword,
                    onCopy = onCopyPassword
                )

                if (uiState.notes != null) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Notes", style = MaterialTheme.typography.titleMedium)
                            Text(uiState.notes)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordCard(
    password: String?,
    isRevealing: Boolean,
    copied: Boolean,
    onReveal: () -> Unit,
    onHide: () -> Unit,
    onCopy: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Password", style = MaterialTheme.typography.titleMedium)
            if (password == null) {
                Button(onClick = onReveal, enabled = !isRevealing) {
                    if (isRevealing) {
                        CircularProgressIndicator()
                    } else {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Text(" Reveal")
                    }
                }
            } else {
                Text(password, style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onCopy) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                        Text(" Copy")
                    }
                    TextButton(onClick = onHide) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null)
                        Text(" Hide")
                    }
                }
                if (copied) {
                    Text(
                        "Copied! Be quick :>!",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteCredentialDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Credential?") },
        text = { Text("This permanently deletes the saved Credential!!!") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}