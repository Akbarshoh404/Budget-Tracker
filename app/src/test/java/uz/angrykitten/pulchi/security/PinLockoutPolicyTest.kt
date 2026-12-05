package uz.angrykitten.pulchi.security

import org.junit.Assert.assertEquals
import org.junit.Test

class PinLockoutPolicyTest {

    private fun failTimes(n: Int, now: Long): PinAttemptState =
        (1..n).fold(PinAttemptState()) { s, _ -> PinLockoutPolicy.registerFailure(s, now) }

    @Test
    fun `first four failures are free`() {
        for (n in 0..4) {
            assertEquals(0L, PinLockoutPolicy.lockoutDurationMs(n))
            assertEquals(0L, PinLockoutPolicy.remainingLockoutMs(failTimes(n, 1_000L), 1_000L))
        }
    }

    @Test
    fun `fifth failure locks 30s then doubles up to 15 minutes`() {
        assertEquals(30_000L, PinLockoutPolicy.lockoutDurationMs(5))
        assertEquals(60_000L, PinLockoutPolicy.lockoutDurationMs(6))
        assertEquals(120_000L, PinLockoutPolicy.lockoutDurationMs(7))
        assertEquals(240_000L, PinLockoutPolicy.lockoutDurationMs(8))
        assertEquals(480_000L, PinLockoutPolicy.lockoutDurationMs(9))
        assertEquals(900_000L, PinLockoutPolicy.lockoutDurationMs(10))
        assertEquals(900_000L, PinLockoutPolicy.lockoutDurationMs(11))
        assertEquals(900_000L, PinLockoutPolicy.lockoutDurationMs(500))
    }

    @Test
    fun `remaining counts down and expires`() {
        val s = failTimes(5, now = 10_000L)
        assertEquals(40_000L, s.lockoutUntilMs)
        assertEquals(30_000L, PinLockoutPolicy.remainingLockoutMs(s, 10_000L))
        assertEquals(1L, PinLockoutPolicy.remainingLockoutMs(s, 39_999L))
        assertEquals(0L, PinLockoutPolicy.remainingLockoutMs(s, 40_000L))
        assertEquals(0L, PinLockoutPolicy.remainingLockoutMs(s, 99_000L))
    }

    @Test
    fun `clock moved back does not skip the wait and is re-anchored`() {
        val s = failTimes(6, now = 1_000_000L) // 60 s lockout
        val rolledBack = 1_000_000L - 3_600_000L // user sets the clock back an hour
        assertEquals(60_000L, PinLockoutPolicy.remainingLockoutMs(s, rolledBack))
        val normalized = PinLockoutPolicy.normalize(s, rolledBack)
        assertEquals(rolledBack + 60_000L, normalized.lockoutUntilMs)
        assertEquals(30_000L, PinLockoutPolicy.remainingLockoutMs(normalized, rolledBack + 30_000L))
        assertEquals(0L, PinLockoutPolicy.remainingLockoutMs(normalized, Long.MAX_VALUE / 2))
    }

    @Test
    fun `attempts before lockout`() {
        assertEquals(5, PinLockoutPolicy.attemptsBeforeLockout(PinAttemptState()))
        assertEquals(1, PinLockoutPolicy.attemptsBeforeLockout(failTimes(4, 0L)))
        assertEquals(0, PinLockoutPolicy.attemptsBeforeLockout(failTimes(7, 0L)))
    }

    @Test
    fun `countdown text rounds up`() {
        assertEquals("0:30", uz.angrykitten.pulchi.ui.screens.security.formatLockout(29_001L))
        assertEquals("15:00", uz.angrykitten.pulchi.ui.screens.security.formatLockout(900_000L))
        assertEquals("0:00", uz.angrykitten.pulchi.ui.screens.security.formatLockout(0L))
    }
}
