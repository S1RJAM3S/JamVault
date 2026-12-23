package com.sirjames.jamvault.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClipboardGuard @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())

    fun isAutoClearEnabled(): Boolean = preferences.getBoolean(KEY_AUTO_CLEAR, true)

    fun setAutoClearEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_AUTO_CLEAR, enabled) }
    }

    fun copySecret(value: String) {
        val label = "$CLIP_LABEL:${UUID.randomUUID()}"
        val clip = ClipData.newPlainText(label, value).apply {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)

        if (isAutoClearEnabled()) {
            handler.postDelayed({
                if (clipboard.primaryClipDescription?.label?.toString() == label) {
                    clipboard.clearPrimaryClip()
                }
            }, AUTO_CLEAR_DELAY_MILLIS)
        }
    }

    /** Clears only clipboard contents created by JamVault; never deletes another app's copy. */
    fun clearIfOwned() {
        val label = clipboard.primaryClipDescription?.label?.toString() ?: return
        if (label.startsWith("$CLIP_LABEL:")) {
            clipboard.clearPrimaryClip()
        }
    }

    private companion object {
        const val PREFERENCES = "jamvault_security"
        const val KEY_AUTO_CLEAR = "clipboard_auto_clear"
        const val CLIP_LABEL = "JamVault"
        const val AUTO_CLEAR_DELAY_MILLIS = 30_000L
    }
}