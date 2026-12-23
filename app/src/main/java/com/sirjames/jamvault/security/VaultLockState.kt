package com.sirjames.jamvault.security

import android.os.Handler
import android.os.Looper
import com.sirjames.jamvault.crypto.CryptoManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class VaultLockState @Inject constructor(
    private val cryptoManager: CryptoManager,
    private val clipboardGuard: ClipboardGuard
) {

    private val handler = Handler(Looper.getMainLooper())
    private val mutableIsLocked = MutableStateFlow(true)
    val isLocked = mutableIsLocked.asStateFlow()

    private var timeoutTask: Runnable? = null
    private var lockGeneration: Long = 0L

    @Synchronized
    fun generation(): Long = lockGeneration

    /** Starts the session deadline as soon as the system authentication prompt succeeds. */
    @Synchronized
    fun beginUnlockAttempt(
        expectedGeneration: Long,
        timeoutMillis: Long = DEFAULT_LOCK_TIMEOUT_MILLIS
    ): Boolean {
        if (expectedGeneration != lockGeneration || !mutableIsLocked.value) return false

        timeoutTask?.let(handler::removeCallbacks)
        timeoutTask = Runnable { lock() }.also {
            handler.postDelayed(it, timeoutMillis)
        }
        return true
    }

    @Synchronized
    fun unlock(expectedGeneration: Long): Boolean {
        if (expectedGeneration != lockGeneration || !cryptoManager.isSessionOpen) return false
        if (timeoutTask == null) {
            timeoutTask = Runnable { lock() }.also {
                handler.postDelayed(it, DEFAULT_LOCK_TIMEOUT_MILLIS)
            }
        }
        mutableIsLocked.value = false
        return true
    }

    @Synchronized
    fun lock() {
        lockGeneration += 1
        timeoutTask?.let(handler::removeCallbacks)
        timeoutTask = null
        cryptoManager.closeSession()
        clipboardGuard.clearIfOwned()
        mutableIsLocked.value = true
    }

    private companion object {
        const val DEFAULT_LOCK_TIMEOUT_MILLIS = 600_000L
    }
}