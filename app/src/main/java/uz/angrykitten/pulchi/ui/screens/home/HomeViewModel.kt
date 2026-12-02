package uz.angrykitten.pulchi.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import javax.inject.Inject

data class HomeUiState(
    val currencySymbol: String = "$",
    val monthlyIncome: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val totalBudgetLimit: Double = 0.0,
    val recentTransactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val limits: List<BudgetLimit> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long? = null
) {
    val balance get() = monthlyIncome - monthlyExpenses
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    private val year = currentYearMonth().first
    private val month = currentYearMonth().second

    private val _selectedWalletId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        prefs.currencySymbol,
        prefs.monthStartDay
    ) { currency, startDay -> Pair(currency, startDay) }
        .flatMapLatest { (currency, startDay) ->
            val (start, end) = getMonthRange(year, month, startDay)
            combine(
                repository.getTransactionsByMonth(start, end),
                repository.getRecentTransactions(),
                repository.getAllCategories(),
                repository.getAllLimits(),
                combine(repository.getAllWallets(), _selectedWalletId) { wallets, selectedId ->
                    Pair(wallets, selectedId)
                }
            ) { monthTx, recent, cats, limits, (wallets, selectedWalletId) ->
                val filteredMonthTx = if (selectedWalletId != null) {
                    monthTx.filter { it.walletId == selectedWalletId }
                } else {
                    monthTx
                }
                val filteredRecent = if (selectedWalletId != null) {
                    recent.filter { it.walletId == selectedWalletId }
                } else {
                    recent
                }
                val income = filteredMonthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } / 100.0
                val expenses = filteredMonthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } / 100.0
                val totalLimit = limits.sumOf { it.monthlyLimitMinor } / 100.0
                HomeUiState(
                    currencySymbol = currency,
                    monthlyIncome = income,
                    monthlyExpenses = expenses,
                    totalBudgetLimit = totalLimit,
                    recentTransactions = filteredRecent,
                    categories = cats,
                    limits = limits,
                    wallets = wallets,
                    selectedWalletId = selectedWalletId
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun selectWallet(walletId: Long?) {
        _selectedWalletId.value = walletId
    }

    fun deleteTransaction(transaction: Transaction, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
            onDeleted()
        }
    }

    fun restoreTransaction(transaction: Transaction) {
        viewModelScope.launch { repository.insertTransaction(transaction) }
    }
}
