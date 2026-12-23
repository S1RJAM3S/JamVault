package com.sirjames.jamvault.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sirjames.jamvault.domain.model.CredentialHeader
import com.sirjames.jamvault.domain.model.CredentialId
import com.sirjames.jamvault.ui.theme.JamVaultTheme
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@Composable
fun CredentialListScreen(
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit,
    viewModel: CredentialListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()

    CredentialListContent(
        uiState = uiState,
        query = query,
        onQueryChange = viewModel::onSearchQueryChanged,
        onAdd = onAdd,
        onSettings = onSettings,
        onOpen = onOpen
    )
}

@Composable
fun CredentialListContent(
    uiState: CredentialListViewModel.UiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("JamVault") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add Credential")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                label = { Text("Search Credentials") },
                singleLine = true
            )

            when (uiState) {
                CredentialListViewModel.UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is CredentialListViewModel.UiState.Error -> Text(
                    text = uiState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )

                is CredentialListViewModel.UiState.Content -> {
                    if (uiState.credentials.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (query.isBlank()) "Your Vault is empty :<" else "No Credentials Found :<")
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.credentials, key = { it.id.value }) { credential ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        onOpen(credential.id.value)
                                    }
                                ) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text(credential.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            credential.user,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
@Preview(showBackground = true, name = "Credential List")
@Composable
private fun CredentialListScreenPreview() {
    val credentials = listOf(
        CredentialHeader(
            id = CredentialId("1"),
            name = "GitHub",
            user = "S1RJAM3S",
            updatedAt = Instant.fromEpochMilliseconds(1L)
        ),
        CredentialHeader(
            id = CredentialId("143"),
            name = "GitHub",
            user = "Vamp",
            updatedAt = Instant.fromEpochMilliseconds(143L)
        )
    )

    JamVaultTheme {
        CredentialListContent(
            uiState = CredentialListViewModel.UiState.Content(credentials),
            query = "",
            onQueryChange = {},
            onAdd = {},
            onSettings = {},
            onOpen = {}
        )
    }
}