package com.sirjames.jamvault

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import com.sirjames.jamvault.ui.navigation.VaultNavHost
import com.sirjames.jamvault.ui.theme.JamVaultTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        setContent {
            JamVaultTheme {
                VaultNavHost()
            }
        }
    }
}