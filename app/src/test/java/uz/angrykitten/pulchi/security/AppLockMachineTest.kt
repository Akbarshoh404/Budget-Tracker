package uz.angrykitten.pulchi.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockMachineTest {

    private val pin = LockConfig(pinHash = "h", pinSalt = "s", pinLength = 4, autoLockMinutes = 5)

    @Test
    fun `starts loading and fails closed on first config`() {
        assertEquals(AppLockState.Loading, AppLockMachine().state)
        assertTrue(AppLockMachine().onConfig(pin) is AppLockState.Locked)
        assertTrue(AppLockMachine().onConfig(LockConfig()) is AppLockState.Unlocked)
        assertTrue(AppLockMachine().onConfig(LockConfig(biometricEnabled = true)) is AppLockState.Locked)
    }

    @Test
    fun `auto lock only after the configured minutes`() {
        val m = AppLockMachine()
        m.onConfig(pin); m.onUnlocked()
        m.onBackground(nowElapsed = 0L)
        assertTrue(m.onForeground(nowElapsed = 4 * 60_000L) is AppLockState.Unlocked)
        m.onBackground(nowElapsed = 10L)
        assertTrue(m.onForeground(nowElapsed = 10L + 5 * 60_000L) is AppLockState.Locked)
    }

    @Test
    fun `instant lock happens on leaving, before coming back`() {
        val m = AppLockMachine()
        m.onConfig(pin.copy(autoLockMinutes = 0)); m.onUnlocked()
        assertTrue(m.onBackground(100L) is AppLockState.Locked)
    }

    @Test
    fun `leaving while locked (credential screen) does not relock after success`() {
        val m = AppLockMachine()
        m.onConfig(pin.copy(autoLockMinutes = 0))
        m.onBackground(0L) // device-credential activity covers us while locked
        m.onUnlocked()     // success callback
        assertTrue(m.onForeground(1L) is AppLockState.Unlocked)
    }

    @Test
    fun `setting a lock while unlocked does not lock at once, removing it unlocks`() {
        val m = AppLockMachine()
        m.onConfig(LockConfig())
        assertTrue(m.onConfig(pin) is AppLockState.Unlocked)
        val locked = AppLockMachine().apply { onConfig(pin) }
        assertTrue(locked.onConfig(LockConfig()) is AppLockState.Unlocked)
    }

    @Test
    fun `recents hidden whenever a lock exists, flag secure only when asked`() {
        assertEquals(true to true, AppLockMachine.windowSecurity(AppLockState.Loading))
        assertEquals(false to true, AppLockMachine.windowSecurity(AppLockState.Unlocked(pin)))
        assertEquals(false to false, AppLockMachine.windowSecurity(AppLockState.Unlocked(LockConfig())))
        assertEquals(true to true, AppLockMachine.windowSecurity(AppLockState.Unlocked(LockConfig(flagSecure = true))))
    }
}
