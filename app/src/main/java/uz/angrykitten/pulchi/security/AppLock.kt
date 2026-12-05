package uz.angrykitten.pulchi.security

/** Everything the lock needs, read together so it is never half-loaded. */
data class LockConfig(
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Null for legacy PINs (4 or 6 digits). */
    val pinLength: Int? = null,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 0,
    /** The user's explicit "Block screenshots" switch. */
    val flagSecure: Boolean = false
) {
    val hasPin: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
    val hasLock: Boolean get() = biometricEnabled || hasPin
}

sealed interface AppLockState {
    /** Config not read yet: render nothing but an opaque surface (fail closed). */
    data object Loading : AppLockState
    data class Locked(val config: LockConfig) : AppLockState
    data class Unlocked(val config: LockConfig) : AppLockState
}

/**
 * Pure lock state machine. Times passed to [onBackground]/[onForeground] must come from a
 * monotonic clock (SystemClock.elapsedRealtime) so changing the wall clock can't skip auto-lock.
 */
class AppLockMachine {
    var state: AppLockState = AppLockState.Loading
        private set

    /** Elapsed-realtime when the app went to the background while unlocked; null otherwise. */
    private var backgroundAt: Long? = null

    /** Each fresh config read. The first one decides the cold-start state: locked if any lock exists. */
    fun onConfig(config: LockConfig): AppLockState {
        state = when (val s = state) {
            AppLockState.Loading -> if (config.hasLock) AppLockState.Locked(config) else AppLockState.Unlocked(config)
            is AppLockState.Locked -> if (config.hasLock) AppLockState.Locked(config) else AppLockState.Unlocked(config)
            // Adding a lock while using the app doesn't lock you out on the spot.
            is AppLockState.Unlocked -> AppLockState.Unlocked(config)
        }
        return state
    }

    fun onBackground(nowElapsed: Long): AppLockState {
        val s = state
        if (s is AppLockState.Unlocked && s.config.hasLock) {
            if (s.config.autoLockMinutes <= 0) {
                // "Instant": lock before the app is even out of sight, so returning never flashes data.
                state = AppLockState.Locked(s.config)
                backgroundAt = null
            } else {
                backgroundAt = nowElapsed
            }
        } else {
            backgroundAt = null
        }
        return state
    }

    fun onForeground(nowElapsed: Long): AppLockState {
        val s = state
        val since = backgroundAt
        backgroundAt = null
        if (s is AppLockState.Unlocked && s.config.hasLock && since != null) {
            if (shouldLock(s.config.autoLockMinutes, since, nowElapsed)) state = AppLockState.Locked(s.config)
        }
        return state
    }

    fun onUnlocked(): AppLockState {
        val s = state
        if (s is AppLockState.Locked) state = AppLockState.Unlocked(s.config)
        return state
    }

    companion object {
        fun shouldLock(autoLockMinutes: Int, backgroundAt: Long, nowElapsed: Long): Boolean {
            val elapsed = nowElapsed - backgroundAt
            // Negative elapsed = clock reset (reboot implies process death anyway): lock.
            return elapsed < 0 || elapsed >= autoLockMinutes.coerceAtLeast(0) * 60_000L
        }

        /**
         * Recents thumbnail must never show balances when a lock exists. Returns
         * (alwaysSecure = FLAG_SECURE all the time, hideRecents = no task snapshot).
         */
        fun windowSecurity(state: AppLockState): Pair<Boolean, Boolean> {
            val config = when (state) {
                AppLockState.Loading -> return true to true
                is AppLockState.Locked -> state.config
                is AppLockState.Unlocked -> state.config
            }
            return config.flagSecure to (config.flagSecure || config.hasLock)
        }
    }
}
