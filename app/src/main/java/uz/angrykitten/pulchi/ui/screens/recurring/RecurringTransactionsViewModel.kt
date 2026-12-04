package uz.angrykitten.pulchi.ui.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import javax.inject.Inject

data class RecurringUiState(
    val recurring: List<RecurringTransaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val currencySymbol: String = "$",
    val wallets: List<Wallet> = emptyList(),
    val privacyMasked: Boolean = false
)

@HiltViewModel
class RecurringTransactionsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences,
    private val walletRepository: WalletRepository
) : ViewModel() {

    val uiState: StateFlow<RecurringUiState> = combine(
        repository.getAllRecurring(),
        repository.getAllCategories(),
        prefs.currencySymbol,
        walletRepository.getActiveWallets(),
        prefs.privacyModeEnabled
    ) { recurring, categories, currency, wallets, privacy ->
        RecurringUiState(
            recurring = recurring,
            categories = categories,
            currencySymbol = currency,
            wallets = wallets,
            privacyMasked = privacy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecurringUiState())

    fun insertRecurring(r: RecurringTransaction) = viewModelScope.launch {
        repository.insertRecurring(r)
    }

    fun updateRecurring(r: RecurringTransaction) = viewModelScope.launch {
        repository.updateRecurring(r)
    }

    fun deleteRecurring(r: RecurringTransaction) = viewModelScope.launch {
        repository.deleteRecurring(r)
    }

    fun deleteRecurring(r: RecurringTransaction, onDeleted: () -> Unit) = viewModelScope.launch {
        repository.deleteRecurring(r)
        onDeleted()
    }

    /** Undo: re-inserts with the same id. */
    fun restoreRecurring(r: RecurringTransaction) = viewModelScope.launch {
        repository.insertRecurring(r)
    }

    fun togglePause(r: RecurringTransaction) = viewModelScope.launch {
        repository.updateRecurring(r.copy(isPaused = !r.isPaused))
    }

    fun skipNextOccurrence(r: RecurringTransaction) = viewModelScope.launch {
        val next = uz.angrykitten.pulchi.ui.screens.goals.GoalsViewModel.advanceDate(r.nextDue, r.frequency)
        repository.updateRecurring(r.copy(nextDue = next))
    }
}
