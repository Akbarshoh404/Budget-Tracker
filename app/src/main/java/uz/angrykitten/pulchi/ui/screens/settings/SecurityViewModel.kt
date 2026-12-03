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
import uz.angrykitten.pulchi.security.PinCrypto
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
    private val prefs: UserPreferences
) : ViewModel() {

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
        val salt = PinCrypto.generateSalt()
        val hash = PinCrypto.hashPin(pin, salt)
        prefs.setPin(hash, salt, pin.length)
    }

    fun clearPin() = viewModelScope.launch {
        prefs.setPin(null, null)
    }

    fun setAutoLockMinutes(minutes: Int) = viewModelScope.launch {
        prefs.setAutoLockMinutes(minutes)
    }

    fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setFlagSecureEnabled(enabled)
    }
}
