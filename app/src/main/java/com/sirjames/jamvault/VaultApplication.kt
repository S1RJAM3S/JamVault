package com.sirjames.jamvault

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.sirjames.jamvault.security.VaultLockState
import dagger.hilt.android.HiltAndroidApp
import java.security.KeyStore
import javax.inject.Inject

@HiltAndroidApp
class VaultApplication : Application(), DefaultLifecycleObserver {

    @Inject
    lateinit var vaultLockState: VaultLockState

    override fun onCreate() {
        super<Application>.onCreate()
        resetLegacyTestVaultOnce()
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        vaultLockState.lock()
    }

    private fun resetLegacyTestVaultOnce() {
        val marker = getSharedPreferences(RESET_PREFS, Context.MODE_PRIVATE)
        if (marker.getBoolean(RESET_COMPLETE, false)) return

        deleteDatabase(LEGACY_DATABASE)
        deleteSharedPreferences(LEGACY_KEYSET_PREFS)
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                .deleteEntry(LEGACY_MASTER_KEY_ALIAS)
        }

        marker.edit { putBoolean(RESET_COMPLETE, true) }
    }

    private companion object {
        const val RESET_PREFS = "jamvault_security_migration"
        const val RESET_COMPLETE = "auth_bound_key_hierarchy_v1_reset"
        const val LEGACY_DATABASE = "vault.db"
        const val LEGACY_KEYSET_PREFS = "vault_keyset_prefs"
        const val LEGACY_MASTER_KEY_ALIAS = "vault_master_key"
    }
}