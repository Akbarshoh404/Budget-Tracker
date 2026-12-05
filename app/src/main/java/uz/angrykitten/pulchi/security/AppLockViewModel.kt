package uz.angrykitten.pulchi.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import javax.inject.Inject

/** All lock settings as one flow: emits only once every value has been read. */
fun UserPreferences.lockConfigFlow(): Flow<LockConfig> = combine(
    combine(pinHash, pinSalt, pinLength) { h, s, l -> Triple(h, s, l) },
    biometricEnabled,
    autoLockMinutes,
    flagSecureEnabled
) { (hash, salt, length), biometric, autoLock, flagSecure ->
    LockConfig(
        pinHash = hash,
        pinSalt = salt,
        pinLength = length,
        biometricEnabled = biometric,
        autoLockMinutes = autoLock,
        flagSecure = flagSecure
    )
}.distinctUntilChanged()

/**
 * Activity-scoped lock state. Survives rotation; a new process (incl. process death) starts in
 * [AppLockState.Loading] and goes straight to Locked when any lock is configured.
 */
@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val guard: PinAttemptGuard
) : ViewModel() {

    private val machine = AppLockMachine()
    private val _state = MutableStateFlow(machine.state)
    val state: StateFlow<AppLockState> = _state.asStateFlow()

    val attempts: Flow<PinAttemptState> = guard.attempts

    init {
        viewModelScope.launch {
            prefs.lockConfigFlow().collect { config -> _state.value = machine.onConfig(config) }
        }
    }

    fun onBackground(nowElapsed: Long) { _state.value = machine.onBackground(nowElapsed) }
    fun onForeground(nowElapsed: Long) { _state.value = machine.onForeground(nowElapsed) }
    fun onUnlocked() { _state.value = machine.onUnlocked() }

    suspend fun lockoutRemainingMs(): Long = guard.lockoutRemainingMs()

    /** Verifies off the main thread; unlocks on success and remembers a legacy PIN's length. */
    suspend fun submitPin(pin: String): PinCheckResult {
        val config = (state.value as? AppLockState.Locked)?.config ?: return PinCheckResult.Success
        val hash = config.pinHash ?: return PinCheckResult.LockedOut(0L)
        val salt = config.pinSalt ?: return PinCheckResult.LockedOut(0L)
        val result = guard.check(pin, hash, salt)
        if (result is PinCheckResult.Success) {
            if (config.pinLength == null) prefs.setPin(hash, salt, pin.length)
            onUnlocked()
        }
        return result
    }

    /** Biometric success also clears the passcode counter. */
    fun onBiometricSuccess() {
        viewModelScope.launch { guard.reset() }
        onUnlocked()
    }
}
