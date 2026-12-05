package uz.angrykitten.pulchi.security

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Runs the PBKDF2 check (100k iterations) off the main thread. */
class PinVerifier(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val check: (pin: String, hash: String, salt: String) -> Boolean = PinCrypto::verifyPin
) {
    suspend fun verify(pin: String, hash: String, salt: String): Boolean =
        withContext(dispatcher) { check(pin, hash, salt) }
}

sealed interface PinCheckResult {
    data object Success : PinCheckResult
    /** Wrong passcode. [lockoutRemainingMs] > 0 when this failure started a lockout. */
    data class Wrong(val attemptsBeforeLockout: Int, val lockoutRemainingMs: Long) : PinCheckResult
    /** Rejected without checking: still locked out. */
    data class LockedOut(val remainingMs: Long) : PinCheckResult
}

/**
 * Single entry point for every passcode check (lock screen and the "enter current passcode"
 * step in settings), so both share the persisted brute-force counter.
 *
 * Counting is pessimistic: the failure is written BEFORE the slow hash runs and cleared on
 * success, so killing the app mid-check can't be used to get free guesses.
 */
@Singleton
class PinAttemptGuard internal constructor(
    private val store: PinAttemptStore,
    private val verifier: PinVerifier,
    private val clock: () -> Long
) {
    @Inject
    constructor(store: PinAttemptStore) : this(store, PinVerifier(), System::currentTimeMillis)

    private val mutex = Mutex()

    val attempts: Flow<PinAttemptState> = store.attempts

    /** Remaining lockout right now (re-anchoring it if the clock was moved back). */
    suspend fun lockoutRemainingMs(): Long = mutex.withLock {
        val now = clock()
        val state = store.read()
        val normalized = PinLockoutPolicy.normalize(state, now)
        if (normalized != state) store.write(normalized)
        PinLockoutPolicy.remainingLockoutMs(normalized, now)
    }

    suspend fun check(pin: String, hash: String, salt: String): PinCheckResult = mutex.withLock {
        val now = clock()
        val before = PinLockoutPolicy.normalize(store.read(), now)
        val waiting = PinLockoutPolicy.remainingLockoutMs(before, now)
        if (waiting > 0L) {
            if (before != store.read()) store.write(before)
            return@withLock PinCheckResult.LockedOut(waiting)
        }
        val pessimistic = PinLockoutPolicy.registerFailure(before, now)
        store.write(pessimistic)
        if (verifier.verify(pin, hash, salt)) {
            store.write(PinAttemptState())
            PinCheckResult.Success
        } else {
            PinCheckResult.Wrong(
                attemptsBeforeLockout = PinLockoutPolicy.attemptsBeforeLockout(pessimistic),
                lockoutRemainingMs = PinLockoutPolicy.remainingLockoutMs(pessimistic, now)
            )
        }
    }

    /** Clears the counter (e.g. after the passcode was removed or replaced). */
    suspend fun reset() = mutex.withLock { store.write(PinAttemptState()) }
}
