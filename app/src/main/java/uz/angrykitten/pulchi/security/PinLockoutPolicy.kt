package uz.angrykitten.pulchi.security

/**
 * Persisted passcode attempt bookkeeping. Wall-clock times (ms since epoch) so the lockout
 * survives reboots; see [PinLockoutPolicy.remainingLockoutMs] for clock-rollback handling.
 */
data class PinAttemptState(
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L,
    val lastFailureAtMs: Long = 0L
)

/**
 * Brute-force policy for the app passcode: the first [FREE_ATTEMPTS] wrong tries are free, then each
 * further wrong try locks entry for 30 s, doubling every time, capped at 15 minutes.
 * A correct passcode resets everything.
 */
object PinLockoutPolicy {
    const val FREE_ATTEMPTS = 4
    const val LOCKOUT_AFTER = FREE_ATTEMPTS + 1 // the 5th wrong try starts the first lockout
    const val BASE_LOCKOUT_MS = 30_000L
    const val MAX_LOCKOUT_MS = 15 * 60_000L

    /** Lockout that follows the [failedAttempts]-th consecutive failure (0 when none). */
    fun lockoutDurationMs(failedAttempts: Int): Long {
        if (failedAttempts < LOCKOUT_AFTER) return 0L
        val doublings = (failedAttempts - LOCKOUT_AFTER).coerceAtMost(30)
        return (BASE_LOCKOUT_MS shl doublings).coerceAtMost(MAX_LOCKOUT_MS)
    }

    /** Records one more wrong passcode at [nowMs]. */
    fun registerFailure(state: PinAttemptState, nowMs: Long): PinAttemptState {
        val failed = state.failedAttempts + 1
        val duration = lockoutDurationMs(failed)
        return PinAttemptState(
            failedAttempts = failed,
            lockoutUntilMs = if (duration > 0) nowMs + duration else 0L,
            lastFailureAtMs = nowMs
        )
    }

    /**
     * Milliseconds the user still has to wait at [nowMs]. If the clock moved backwards since the
     * last failure (manual time change to skip the wait) the full lockout applies again from now.
     */
    fun remainingLockoutMs(state: PinAttemptState, nowMs: Long): Long {
        val duration = lockoutDurationMs(state.failedAttempts)
        if (duration == 0L || state.lockoutUntilMs == 0L) return 0L
        if (nowMs < state.lastFailureAtMs) return duration
        return (state.lockoutUntilMs - nowMs).coerceIn(0L, duration)
    }

    /**
     * Re-anchors an active lockout to [nowMs] when the clock moved backwards, so a corrected clock
     * never strands the user for hours while a rolled-back clock still can't skip the wait.
     */
    fun normalize(state: PinAttemptState, nowMs: Long): PinAttemptState {
        val duration = lockoutDurationMs(state.failedAttempts)
        if (duration == 0L || state.lockoutUntilMs == 0L || nowMs >= state.lastFailureAtMs) return state
        return state.copy(lockoutUntilMs = nowMs + duration, lastFailureAtMs = nowMs)
    }

    /** Wrong tries left before the next lockout kicks in (0 once lockouts have started). */
    fun attemptsBeforeLockout(state: PinAttemptState): Int =
        (LOCKOUT_AFTER - state.failedAttempts).coerceAtLeast(0)
}
