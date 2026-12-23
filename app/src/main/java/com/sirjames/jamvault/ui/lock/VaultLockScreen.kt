package com.sirjames.jamvault.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

@Composable
fun VaultLockScreen(
    isPreparing: Boolean,
    isUnlocking: Boolean,
    canAuthenticate: Boolean,
    sessionError: String?,
    onAuthenticated: () -> Unit,
    onRetryPreparation: () -> Unit
) {
    val context = LocalContext.current
    val promptError = remember { mutableStateOf<String?>(null) }
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Text("JamVault", style = MaterialTheme.typography.headlineMedium)
        Text("Authenticate to unlock your Credentials!", modifier = Modifier.padding(top = 8.dp))

        val errorMessage = promptError.value ?: sessionError
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        if (isPreparing || isUnlocking) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 24.dp))
            Text(
                if (isPreparing) "Preparing secure storage..." else "Unlocking vault...",
                modifier = Modifier.padding(top = 8.dp)
            )
        } else if (!canAuthenticate) {
            Button(
                modifier = Modifier.padding(top = 24.dp),
                onClick = {
                    promptError.value = null
                    onRetryPreparation()
                }
            ) {
                Text("Retry Setup :<")
            }
        } else {
            Button(
                modifier = Modifier.padding(top = 24.dp),
                onClick = {
                    promptError.value = null
                    val activity = context as? FragmentActivity
                    if (activity == null) {
                        promptError.value = "Biometric authentication is unavailable in this activity :<"
                        return@Button
                    }

                    val manager = BiometricManager.from(activity)
                    if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
                        promptError.value = "Set up a strong biometric or device screen lock to use JamVault :<"
                        return@Button
                    }

                    val callback = object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            promptError.value = errString.toString()
                        }

                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            promptError.value = null
                            onAuthenticated()
                        }

                        override fun onAuthenticationFailed() {
                            promptError.value = "Authentication failed. Try again!"
                        }
                    }

                    val prompt = BiometricPrompt(
                        activity,
                        ContextCompat.getMainExecutor(activity),
                        callback
                    )
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock JamVault")
                        .setSubtitle("Verify your identity to access your vault :D")
                        .setAllowedAuthenticators(authenticators)
                        .build()

                    // This is intentionally a time-based Keystore authorization flow, not a
                    // CryptoObject flow, because DEVICE_CREDENTIAL fallback is also supported.
                    prompt.authenticate(promptInfo)
                }
            ) {
                Text("Unlock")
            }
        }
    }
}