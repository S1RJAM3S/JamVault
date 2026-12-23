package com.sirjames.jamvault.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import androidx.core.content.edit
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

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

    @OptIn(ExperimentalUuidApi::class)
    fun copySecret(value: String) {
        val token = Uuid.random().toString()
        val label = "$CLIP_LABEL:$token"
        val clip = ClipData.newPlainText(label, value).apply {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)

        if (isAutoClearEnabled()) {
            handler.postDelayed({
                val currentLabel = clipboard.primaryClipDescription?.label?.toString()
                if (currentLabel == label) {
                    clipboard.clearPrimaryClip()
                }
            }, AUTO_CLEAR_DELAY_MILIS)
        }

    }

    private companion object {
        const val PREFERENCES = "jamvault_security"
        const val KEY_AUTO_CLEAR = "clipboard_auto_clear"
        const val CLIP_LABEL = "JamVault"
        const val AUTO_CLEAR_DELAY_MILIS = 30_000L
    }
}