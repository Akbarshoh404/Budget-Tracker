package uz.angrykitten.pulchi.ui.screens.capture

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.capture.CapturePreferences
import uz.angrykitten.pulchi.capture.CaptureRepository
import uz.angrykitten.pulchi.capture.CaptureSettings
import uz.angrykitten.pulchi.capture.PulchiCaptureService
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject

data class CaptureSettingsState(
    val settings: CaptureSettings = CaptureSettings(),
    val accessGranted: Boolean = false,
    val pendingCount: Int = 0,
    val wallets: List<Wallet> = emptyList(),
    /** Card last-4s seen in the inbox or already mapped. */
    val knownCards: List<String> = emptyList()
)

@HiltViewModel
class CaptureSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: CapturePreferences,
    private val repository: CaptureRepository,
    walletDao: WalletDao
) : ViewModel() {

    private val access = MutableStateFlow(PulchiCaptureService.isAccessGranted(context))

    val state: StateFlow<CaptureSettingsState> = combine(
        prefs.settings, access, repository.observePending(), walletDao.getActive()
    ) { s, granted, pending, wallets ->
        CaptureSettingsState(
            settings = s,
            accessGranted = granted,
            pendingCount = pending.size,
            wallets = wallets,
            knownCards = (s.cardWallets.keys + pending.mapNotNull { it.cardLast4 }).distinct().sorted()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CaptureSettingsState(accessGranted = access.value))


    /** Call on resume: the user may have just come back from Android settings. */
    fun refreshAccess() { access.value = PulchiCaptureService.isAccessGranted(context) }

    fun setEnabled(on: Boolean) = viewModelScope.launch { prefs.setEnabled(on) }
    fun setNotify(on: Boolean) = viewModelScope.launch { prefs.setNotify(on) }
    fun setPackageEnabled(pkg: String, on: Boolean) = viewModelScope.launch { prefs.setPackageEnabled(pkg, on) }
    fun addCustomPackage(pkg: String) = viewModelScope.launch { prefs.addCustomPackage(pkg) }
    fun removeCustomPackage(pkg: String) = viewModelScope.launch { prefs.removeCustomPackage(pkg) }
    fun mapCard(last4: String, walletId: Long?) = viewModelScope.launch { prefs.mapCard(last4, walletId) }

    fun deleteAll(onDone: () -> Unit) = viewModelScope.launch {
        repository.deleteAll()
        prefs.clearCards()
        onDone()
    }
}
