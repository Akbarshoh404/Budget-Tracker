package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.runtime.Immutable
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
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.usecase.CalculateSafeToSpendUseCase
import uz.angrykitten.pulchi.domain.usecase.FinancialInsight
import uz.angrykitten.pulchi.domain.usecase.GenerateInsightsUseCase
import uz.angrykitten.pulchi.domain.usecase.SafeToSpendResult
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.daysRemainingInCycle
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar
import javax.inject.Inject

@Immutable
data class WalletCardSummary(
    val wallet: Wallet,
    val currentBalanceMinor: Long
)

@Immutable
data class HomeUiState(
    val currencySymbol: String = "$",
    val monthStartDay: Int = 1,
    val heroMode: String = "safe_to_spend",
    val privacyMasked: Boolean = false,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyExpensesMinor: Long = 0L,
    val totalBudgetLimitMinor: Long = 0L,
    val safeToSpend: SafeToSpendResult = SafeToSpendResult(0L, 0L, 1, false),
    val recentTransactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val limits: List<BudgetLimit> = emptyList(),
    val walletSummaries: List<WalletCardSummary> = emptyList(),
    val selectedWalletId: Long? = null,
    val insights: List<FinancialInsight> = emptyList(),
    val upcomingBills: List<RecurringTransaction> = emptyList()
) {
    val balanceMoney: Money get() = Money(monthlyIncomeMinor - monthlyExpensesMinor)
    val incomeMoney: Money get() = Money(monthlyIncomeMinor)
    val expensesMoney: Money get() = Money(monthlyExpensesMinor)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val walletRepository: WalletRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val goalsRepository: GoalsRepository,
    private val prefs: UserPreferences,
    private val calculateSafeToSpend: CalculateSafeToSpendUseCase,
    private val generateInsights: GenerateInsightsUseCase
) : ViewModel() {

    private val year = currentYearMonth().first
    private val month = currentYearMonth().second
    private val _selectedWalletId = MutableStateFlow<Long?>(null)

    /** Personalisation: show the wallet strip, and how many recent items. */
    val homeLayout: StateFlow<Pair<Boolean, Int>> = combine(prefs.homeShowWallets, prefs.homeRecentCount) { w, n -> w to n }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true to 4)

    private val prefFlow = combine(
        prefs.currencySymbol,
        prefs.monthStartDay,
        prefs.homeHeroMode,
        prefs.privacyModeEnabled
    ) { currency, startDay, heroMode, privacy ->
        Quad(currency, startDay, heroMode, privacy)
    }

    val uiState: StateFlow<HomeUiState> = prefFlow.flatMapLatest { (currency, startDay, heroMode, privacy) ->
        val (start, end) = getMonthRange(year, month, startDay)
        val prevCal = Calendar.getInstance().apply {
            set(year, month - 1, 1)
            add(Calendar.MONTH, -1)
        }
        val (prevStart, prevEnd) = getMonthRange(
            prevCal.get(Calendar.YEAR),
            prevCal.get(Calendar.MONTH) + 1,
            startDay
        )

        val coreData = combine(
            transactionRepository.getByMonth(start, end),
            transactionRepository.getByMonth(prevStart, prevEnd),
            transactionRepository.getAll(),
            categoryTagRepository.getAllCategories(),
            budgetRepository.getAllLimits()
        ) { monthTx, prevTx, allTx, cats, limits ->
            CoreHomeData(monthTx, prevTx, allTx, cats, limits)
        }

        combine(
            coreData,
            walletRepository.getActiveWallets(),
            goalsRepository.getAllRecurring(),
            _selectedWalletId
        ) { core, wallets, recurring, selectedWalletId ->
            val filteredMonthTx = if (selectedWalletId != null) {
                core.monthTx.filter { it.walletId == selectedWalletId }
            } else core.monthTx

            val filteredRecent = if (selectedWalletId != null) {
                core.allTx.filter { it.walletId == selectedWalletId }.take(6)
            } else core.allTx.take(6)

            val incomeMinor = filteredMonthTx
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountMinor }
            val expensesMinor = filteredMonthTx
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountMinor }
            val totalLimitMinor = core.limits.sumOf { it.monthlyLimitMinor }
            val daysLeft = daysRemainingInCycle(year, month, startDay)

            val safeToSpend = calculateSafeToSpend(
                totalBudgetMinor = totalLimitMinor,
                cycleIncomeMinor = incomeMinor,
                cycleExpensesMinor = expensesMinor,
                daysRemaining = daysLeft
            )

            val walletSummaries = wallets.map { wallet ->
                var bal = wallet.startingBalanceMinor
                core.allTx.forEach { tx ->
                    when (tx.type) {
                        TransactionType.INCOME -> if (tx.walletId == wallet.id) bal += tx.amountMinor
                        TransactionType.EXPENSE -> if (tx.walletId == wallet.id) bal -= tx.amountMinor
                        TransactionType.TRANSFER -> {
                            if (tx.walletId == wallet.id) bal -= (tx.amountMinor + tx.transferFeeMinor)
                            if (tx.transferTargetWalletId == wallet.id) bal += tx.amountMinor
                        }
                    }
                }
                WalletCardSummary(wallet = wallet, currentBalanceMinor = bal)
            }

            val activeRecurring = recurring.filter { !it.isPaused }
            val insights = generateInsights(
                currentCycleTx = core.monthTx,
                previousCycleTx = core.prevTx,
                categories = core.categories,
                activeRecurringCount = activeRecurring.size
            )

            HomeUiState(
                currencySymbol = currency,
                monthStartDay = startDay,
                heroMode = heroMode,
                privacyMasked = privacy,
                monthlyIncomeMinor = incomeMinor,
                monthlyExpensesMinor = expensesMinor,
                totalBudgetLimitMinor = totalLimitMinor,
                safeToSpend = safeToSpend,
                recentTransactions = filteredRecent,
                categories = core.categories,
                limits = core.limits,
                walletSummaries = walletSummaries,
                selectedWalletId = selectedWalletId,
                insights = insights,
                upcomingBills = activeRecurring.take(3)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun selectWallet(walletId: Long?) {
        _selectedWalletId.value = if (_selectedWalletId.value == walletId) null else walletId
    }

    fun togglePrivacyMode() {
        viewModelScope.launch { prefs.togglePrivacyMode() }
    }

    fun deleteTransaction(transaction: Transaction, onDeleted: () -> Unit) {
        viewModelScope.launch {
            transactionRepository.delete(transaction)
            onDeleted()
        }
    }

    fun restoreTransaction(transaction: Transaction) {
        viewModelScope.launch { transactionRepository.insert(transaction) }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private data class CoreHomeData(
    val monthTx: List<Transaction>,
    val prevTx: List<Transaction>,
    val allTx: List<Transaction>,
    val categories: List<Category>,
    val limits: List<BudgetLimit>
)
