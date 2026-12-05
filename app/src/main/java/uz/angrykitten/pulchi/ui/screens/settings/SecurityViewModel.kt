package uz.angrykitten.pulchi.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.security.PinAttemptGuard
import uz.angrykitten.pulchi.security.PinAttemptState
import uz.angrykitten.pulchi.security.PinCheckResult
import uz.angrykitten.pulchi.security.PinCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SecurityUiState(
    val biometricEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Null for legacy PINs (4 or 6 digits). */
    val pinLength: Int? = null,
    val autoLockMinutes: Int = 0,
    val flagSecureEnabled: Boolean = false
)

@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val guard: PinAttemptGuard
) : ViewModel() {

    /** Persisted passcode attempts, shared with the lock screen. */
    val attempts: StateFlow<PinAttemptState> =
        guard.attempts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PinAttemptState())

    suspend fun lockoutRemainingMs(): Long = guard.lockoutRemainingMs()

    /** "Enter current passcode" step: same brute-force guard as the lock screen, off the main thread. */
    suspend fun verifyCurrentPin(pin: String): PinCheckResult {
        val state = uiState.value
        val hash = state.pinHash ?: return PinCheckResult.LockedOut(0L)
        val salt = state.pinSalt ?: return PinCheckResult.LockedOut(0L)
        return guard.check(pin, hash, salt)
    }

    val uiState: StateFlow<SecurityUiState> = combine(
        prefs.biometricEnabled,
        combine(prefs.pinHash, prefs.pinSalt, prefs.pinLength) { h, s, l -> Triple(h, s, l) },
        prefs.autoLockMinutes,
        prefs.flagSecureEnabled
    ) { biometric, (hash, salt, length), autoLock, flagSecure ->
        SecurityUiState(
            pinLength = length,
            biometricEnabled = biometric,
            hasPin = !hash.isNullOrBlank() && !salt.isNullOrBlank(),
            pinHash = hash,
            pinSalt = salt,
            autoLockMinutes = autoLock,
            flagSecureEnabled = flagSecure
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityUiState())

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setBiometricEnabled(enabled)
    }

    fun setPin(pin: String) = viewModelScope.launch {
        val (hash, salt) = withContext(Dispatchers.Default) {
            val salt = PinCrypto.generateSalt()
            PinCrypto.hashPin(pin, salt) to salt
        }
        prefs.setPin(hash, salt, pin.length)
        guard.reset()
    }

    fun clearPin() = viewModelScope.launch {
        prefs.setPin(null, null)
        guard.reset()
    }

    fun setAutoLockMinutes(minutes: Int) = viewModelScope.launch {
        prefs.setAutoLockMinutes(minutes)
    }

    fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setFlagSecureEnabled(enabled)
    }
}
