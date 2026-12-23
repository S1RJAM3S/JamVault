package com.sirjames.jamvault.security

import android.os.Handler
import android.os.Looper
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class VaultLockState @Inject constructor() {

    private val handler = Handler(Looper.getMainLooper())
    private val mutableIsLocked = MutableStateFlow(true)
    val isLocked = mutableIsLocked.asStateFlow()

    private var timeoutTask: Runnable? = null

    @Synchronized
    fun unlock(timeoutMillis: Long = DEFAULT_LOCK_TIMEOUT_MILLIS) {
        timeoutTask?.let(handler::removeCallbacks)
        mutableIsLocked.value = false
        timeoutTask = Runnable { lock() }.also {
            handler.postDelayed(it, timeoutMillis)
        }
    }

    @Synchronized
    fun lock() {
        timeoutTask?.let(handler::removeCallbacks)
        timeoutTask = null
        mutableIsLocked.value = true
    }

    private companion object {
        const val DEFAULT_LOCK_TIMEOUT_MILLIS = 60_000L
    }
}