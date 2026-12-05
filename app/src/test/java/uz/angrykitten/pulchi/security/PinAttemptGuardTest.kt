package uz.angrykitten.pulchi.security

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAttemptGuardTest {

    private class MemoryStore : PinAttemptStore {
        val flow = MutableStateFlow(PinAttemptState())
        override val attempts: Flow<PinAttemptState> = flow
        override suspend fun read() = flow.value
        override suspend fun write(state: PinAttemptState) { flow.value = state }
    }

    private var now = 1_000_000L

    private fun guard(store: PinAttemptStore, onCheck: (String) -> Unit = {}) = PinAttemptGuard(
        store,
        PinVerifier(check = { pin, _, _ -> onCheck(pin); pin == "1234" }),
        clock = { now }
    )

    @Test
    fun `pin verification runs off the calling thread on the default dispatcher`() = runBlocking {
        val caller = Thread.currentThread()
        var checkedOn: Thread? = null
        val verifier = PinVerifier(check = { _, _, _ -> checkedOn = Thread.currentThread(); true })
        assertTrue(verifier.verify("1234", "h", "s"))
        assertNotSame(caller, checkedOn)
        assertTrue(checkedOn!!.name.startsWith("DefaultDispatcher"))
    }

    @Test
    fun `real PBKDF2 verify works through the verifier`() = runBlocking {
        val salt = PinCrypto.generateSalt()
        val hash = PinCrypto.hashPin("2580", salt)
        assertTrue(PinVerifier().verify("2580", hash, salt))
        assertFalse(PinVerifier().verify("0000", hash, salt))
    }

    @Test
    fun `five wrong tries lock out, then rejected without checking, success resets`() = runBlocking {
        val store = MemoryStore()
        var checks = 0
        val g = guard(store) { checks++ }
        repeat(4) { i ->
            val r = g.check("0000", "h", "s") as PinCheckResult.Wrong
            assertEquals(4 - i, r.attemptsBeforeLockout)
            assertEquals(0L, r.lockoutRemainingMs)
        }
        val fifth = g.check("0000", "h", "s") as PinCheckResult.Wrong
        assertEquals(30_000L, fifth.lockoutRemainingMs)
        assertEquals(5, checks)

        // During the lockout even the right PIN isn't checked.
        now += 10_000L
        val blocked = g.check("1234", "h", "s") as PinCheckResult.LockedOut
        assertEquals(20_000L, blocked.remainingMs)
        assertEquals(5, checks)

        now += 20_000L
        assertEquals(PinCheckResult.Success, g.check("1234", "h", "s"))
        assertEquals(PinAttemptState(), store.flow.value)
    }

    @Test
    fun `sixth failure doubles the lockout`() = runBlocking {
        val store = MemoryStore()
        val g = guard(store)
        repeat(5) { g.check("0000", "h", "s") }
        now += 30_000L
        val sixth = g.check("0000", "h", "s") as PinCheckResult.Wrong
        assertEquals(60_000L, sixth.lockoutRemainingMs)
    }

    @Test
    fun `failure is persisted before the slow check runs`() = runBlocking {
        val store = MemoryStore()
        var countDuringCheck = -1
        val g = guard(store) { countDuringCheck = store.flow.value.failedAttempts }
        g.check("1234", "h", "s")
        // Killing the app mid-check would leave the attempt counted.
        assertEquals(1, countDuringCheck)
        assertEquals(0, store.flow.value.failedAttempts)
    }

    @Test
    fun `lockout survives a new guard instance (process restart)`() = runBlocking {
        val store = MemoryStore()
        repeat(5) { guard(store).check("0000", "h", "s") }
        assertEquals(30_000L, guard(store).lockoutRemainingMs())
    }
}
