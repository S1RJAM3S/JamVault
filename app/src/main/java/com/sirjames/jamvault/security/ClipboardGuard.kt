package com.sirjames.jamvault.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClipboardGuard @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val clipboard =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val preferences =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val stateLock = Any()

    /** Label for the exact JamVault clip that may still be on the system clipboard. */
    private var ownedLabel: String? = null

    private var autoClearTask: Runnable? = null

    private var pendingClearLabel: String? = null
    private var pendingClearIsLock: Boolean = false

    private val processLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            schedulePendingClearChecks()
        }
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(processLifecycleObserver)
    }

    fun isAutoClearEnabled(): Boolean =
        preferences.getBoolean(KEY_AUTO_CLEAR, true)

    fun setAutoClearEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_AUTO_CLEAR, enabled) }

        if (!enabled) {
            synchronized(stateLock) {
                cancelAutoClearLocked()
                // Disabling the setting cancels only an automatic clear. A clear requested by
                // clearIfOwned() remains pending because it is part of the vault-lock behavior.
                if (!pendingClearIsLock) {
                    pendingClearLabel = null
                }
            }
        }
    }

    /** Copies a password and schedules a best-effort clear after 30 seconds when enabled. */
    fun copySecret(value: String) {
        val label = "$CLIP_LABEL:${UUID.randomUUID()}"
        val clip = ClipData.newPlainText(label, value).apply {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }

        synchronized(stateLock) {
            cancelAutoClearLocked()
            ownedLabel = label
            pendingClearLabel = null
            pendingClearIsLock = false

            try {
                clipboard.setPrimaryClip(clip)
            } catch (error: Exception) {
                if (ownedLabel == label) ownedLabel = null
                pendingClearLabel = null
                pendingClearIsLock = false
                throw error
            }

            if (isAutoClearEnabled()) {
                lateinit var task: Runnable
                task = Runnable {
                    synchronized(stateLock) {
                        if (autoClearTask !== task || ownedLabel != label) {
                            return@synchronized
                        }
                        autoClearTask = null
                        attemptClearLocked(label, isLockRequest = false)
                    }
                }
                autoClearTask = task
                handler.postDelayed(task, AUTO_CLEAR_DELAY_MILLIS)
            }
        }
    }

    fun clearIfOwned() {
        synchronized(stateLock) {
            val label = ownedLabel ?: readVisibleJamVaultLabelLocked() ?: return
            attemptClearLocked(label, isLockRequest = true)
        }
    }

    /** Must be called while holding stateLock. */
    private fun attemptClearLocked(label: String, isLockRequest: Boolean) {
        if (ownedLabel != null && ownedLabel != label) return

        val currentLabel = readCurrentLabelLocked()
        when {
            currentLabel == label -> {
                // We can prove this is still the exact clip JamVault wrote.
                ownedLabel = null
                pendingClearLabel = null
                pendingClearIsLock = false
                cancelAutoClearLocked()
                clipboard.clearPrimaryClip()
            }

            currentLabel == null -> {
                // null means either no clipboard item or that Android is withholding clipboard
                // metadata while we are backgrounded
                val isNewPendingClear = pendingClearLabel != label
                pendingClearLabel = label
                pendingClearIsLock = pendingClearIsLock || isLockRequest
                cancelAutoClearLocked()
                if (isNewPendingClear) {
                    schedulePendingClearChecksLocked()
                }
            }

            else -> {
                // A different, visible label belongs to another app (or another copy operation).
                ownedLabel = null
                pendingClearLabel = null
                pendingClearIsLock = false
                cancelAutoClearLocked()
            }
        }
    }

    /** Must be called while holding stateLock. */
    private fun readCurrentLabelLocked(): String? = try {
        clipboard.primaryClipDescription?.label?.toString()
    } catch (_: SecurityException) {
        null
    }

    /** Must be called while holding stateLock. */
    private fun readVisibleJamVaultLabelLocked(): String? =
        readCurrentLabelLocked()?.takeIf { it.startsWith(CLIP_LABEL_PREFIX) }

    /** Must be called while holding stateLock. */
    private fun cancelAutoClearLocked() {
        autoClearTask?.let(handler::removeCallbacks)
        autoClearTask = null
    }

    private fun schedulePendingClearChecks() {
        synchronized(stateLock) {
            schedulePendingClearChecksLocked()
        }
    }

    /** Must be called while holding stateLock. */
    private fun schedulePendingClearChecksLocked() {
        val label = pendingClearLabel ?: return
        handler.postDelayed(
            { retryPendingClear(label) },
            RESUME_CLEAR_RETRY_DELAY_MILLIS
        )
        handler.postDelayed(
            { retryPendingClear(label) },
            RESUME_CLEAR_SECOND_RETRY_DELAY_MILLIS
        )
    }

    private fun retryPendingClear(label: String) {
        synchronized(stateLock) {
            if (pendingClearLabel != label || ownedLabel != label) return
            attemptClearLocked(label, isLockRequest = pendingClearIsLock)
        }
    }

    private companion object {
        const val PREFERENCES = "jamvault_security"
        const val KEY_AUTO_CLEAR = "clipboard_auto_clear"
        const val CLIP_LABEL = "JamVault"
        const val CLIP_LABEL_PREFIX = "$CLIP_LABEL:"
        const val AUTO_CLEAR_DELAY_MILLIS = 30_000L
        const val RESUME_CLEAR_RETRY_DELAY_MILLIS = 300L
        const val RESUME_CLEAR_SECOND_RETRY_DELAY_MILLIS = 900L
    }
}