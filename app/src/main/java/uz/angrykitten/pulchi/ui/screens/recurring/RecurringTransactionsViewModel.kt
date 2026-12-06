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
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.ui.screens.goals.recurringCurrency
import uz.angrykitten.pulchi.ui.screens.goals.recurringOutflowBaseMinor
import javax.inject.Inject

data class RecurringUiState(
    val recurring: List<RecurringTransaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val currencySymbol: String = "$",
    val wallets: List<Wallet> = emptyList(),
    val privacyMasked: Boolean = false,
    /** Live rates/wallets; each item's amount is in its own currency (see [currencyOf]). */
    val fx: CurrencySnapshot? = null,
    /** Active recurring expenses converted to the base currency. */
    val outflowBaseMinor: Long = 0L,
    val activeCount: Int = 0
) {
    /** Currency an item's amount is in: its own, else its wallet's (no wallet = base). */
    fun currencyOf(r: RecurringTransaction): String = fx?.let { recurringCurrency(r, it) } ?: r.currency ?: currencySymbol
}

@HiltViewModel
class RecurringTransactionsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences,
    private val walletRepository: WalletRepository,
    private val baseConverter: BaseCurrencyConverter,
    private val reminderSettings: uz.angrykitten.pulchi.worker.ReminderSettings
) : ViewModel() {

    /** "Ask before posting" switches (global + per rule); not stored in the DB. */
    val reminderConfig: StateFlow<uz.angrykitten.pulchi.worker.ReminderConfig> = reminderSettings.config

    /** Inserts or updates [r] and stores its "ask before posting" switch under the rule id. */
    fun saveRecurring(r: RecurringTransaction, askFirst: Boolean) = viewModelScope.launch {
        val id = if (r.id == 0L) repository.insertRecurring(r) else { repository.updateRecurring(r); r.id }
        reminderSettings.setAskBeforePosting(id, askFirst)
    }

    val uiState: StateFlow<RecurringUiState> = combine(
        repository.getAllRecurring(),
        repository.getAllCategories(),
        baseConverter.snapshot,
        walletRepository.getActiveWallets(),
        prefs.privacyModeEnabled
    ) { recurring, categories, fx, wallets, privacy ->
        RecurringUiState(
            recurring = recurring,
            categories = categories,
            currencySymbol = fx.baseCurrency,
            wallets = wallets,
            privacyMasked = privacy,
            fx = fx,
            outflowBaseMinor = recurringOutflowBaseMinor(recurring, fx),
            activeCount = recurring.count { !it.isPaused }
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
