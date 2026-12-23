package com.sirjames.jamvault.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sirjames.jamvault.ui.detail.CredentialDetailScreen
import com.sirjames.jamvault.ui.edit.EditCredentialScreen
import com.sirjames.jamvault.ui.list.CredentialListScreen
import com.sirjames.jamvault.ui.lock.VaultLockScreen
import com.sirjames.jamvault.ui.lock.VaultSessionViewModel
import com.sirjames.jamvault.ui.settings.SettingsScreen

@Composable
fun VaultNavHost(
    sessionViewModel: VaultSessionViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val isLocked by sessionViewModel.isLocked.collectAsStateWithLifecycle()
    val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()
    var hasUnlockedOnce by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isLocked) {
        if (isLocked) {
            if (hasUnlockedOnce) {
                // Pop detail/edit/settings destinations so their ViewModels release any
                // revealed secret state before the next authenticated session.
                navController.popBackStack(LIST_ROUTE, inclusive = false)
            }
        } else {
            hasUnlockedOnce = true
        }
    }

    if (isLocked) {
        VaultLockScreen(
            isPreparing = sessionState.isPreparing,
            isUnlocking = sessionState.isUnlocking,
            canAuthenticate = sessionState.canAuthenticate,
            sessionError = sessionState.error,
            onAuthenticated = sessionViewModel::onAuthenticated,
            onRetryPreparation = sessionViewModel::retryPreparation
        )
    } else {
        NavHost(navController = navController, startDestination = LIST_ROUTE) {
            composable(LIST_ROUTE) {
                CredentialListScreen(
                    onAdd = { navController.navigate("edit") },
                    onSettings = { navController.navigate(SETTINGS_ROUTE) },
                    onOpen = { id -> navController.navigate("$DETAIL_ROUTE/$id") }
                )
            }
            composable(
                route = DETAIL_ROUTE_WITH_ID,
                arguments = listOf(navArgument(ARG_CREDENTIAL_ID) { type = NavType.StringType })
            ) {
                CredentialDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("edit?credentialId=$id") }
                )
            }
            composable(
                route = EDIT_ROUTE,
                arguments = listOf(
                    navArgument(ARG_CREDENTIAL_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) {
                EditCredentialScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(SETTINGS_ROUTE) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private const val ARG_CREDENTIAL_ID = "credentialId"
private const val LIST_ROUTE = "credentials"
private const val DETAIL_ROUTE = "detail"
private const val DETAIL_ROUTE_WITH_ID = "$DETAIL_ROUTE/{$ARG_CREDENTIAL_ID}"
private const val EDIT_ROUTE = "edit?credentialId={$ARG_CREDENTIAL_ID}"
private const val SETTINGS_ROUTE = "settings"