package uz.angrykitten.pulchi.ui.screens.home

import uz.angrykitten.pulchi.data.repository.DeletedTransactions
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.local.WalletTypeSum
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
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
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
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
    private val generateInsights: GenerateInsightsUseCase,
    private val baseConverter: BaseCurrencyConverter,
    private val aggregates: TransactionAggregateRepository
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
        // The cycle containing today (start day 25 on 5 Dec → the cycle from 25 Nov).
        val (year, month) = currentCycleYearMonth(startDay)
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

        // Bounded lists (this + previous cycle) only feed the insights; totals, balances and
        // recent rows come from SQL aggregates / LIMIT queries instead of every transaction.
        val coreData = combine(
            transactionRepository.getByMonth(start, end),
            transactionRepository.getByMonth(prevStart, prevEnd),
            categoryTagRepository.getAllCategories(),
            // [nav] limits paired with the overall monthly budget pref (0 = not set).
            combine(budgetRepository.getAllLimits(), prefs.overallBudgetMinor) { l, o -> l to o },
            goalsRepository.getAllRecurring()
        ) { monthTx, prevTx, cats, (limits, overallMinor), recurring ->
            CoreHomeData(monthTx, prevTx, cats, limits, recurring, overallMinor)
        }
        val selection = _selectedWalletId.flatMapLatest { walletId ->
            aggregates.latest(RECENT_ROWS, walletId).map { walletId to it }
        }

        combine(
            coreData,
            aggregates.periodSums(start, end),
            aggregates.balanceInputs,
            combine(walletRepository.getActiveWallets(), selection) { w, s -> w to s },
            baseConverter.snapshot
        ) { core, monthSums, balances, (wallets, sel), fx ->
            val (selectedWalletId, recent) = sel
            val (incomeMinor, expensesMinor) = homeCycleTotals(monthSums, fx, selectedWalletId)
            // [nav] Overall monthly budget wins when set; otherwise the sum of category limits.
            val totalLimitMinor = uz.angrykitten.pulchi.ui.screens.budgets.OverallBudget.effectiveTotal(
                core.overallBudgetMinor, core.limits.sumOf { it.monthlyLimitMinor }
            )
            val daysLeft = daysRemainingInCycle(year, month, startDay)

            val safeToSpend = calculateSafeToSpend(
                totalBudgetMinor = totalLimitMinor,
                cycleIncomeMinor = incomeMinor,
                cycleExpensesMinor = expensesMinor,
                daysRemaining = daysLeft
            )

            val walletSummaries = wallets.map { wallet ->
                WalletCardSummary(wallet = wallet, currentBalanceMinor = fx.walletBalanceMinor(wallet, balances))
            }

            val activeRecurring = core.recurring.filter { !it.isPaused }
            val insights = generateInsights(
                currentCycleTx = fx.toBase(core.monthTx),
                previousCycleTx = fx.toBase(core.prevTx),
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
                recentTransactions = recent,
                categories = core.categories,
                limits = core.limits,
                walletSummaries = walletSummaries,
                selectedWalletId = selectedWalletId,
                insights = insights,
                upcomingBills = activeRecurring.take(3)
            )
        }
    }
        // All of the above (aggregation, conversion, insights) runs off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun selectWallet(walletId: Long?) {
        _selectedWalletId.value = if (_selectedWalletId.value == walletId) null else walletId
    }

    fun togglePrivacyMode() {
        viewModelScope.launch { prefs.togglePrivacyMode() }
    }

    /** Deletes with tags + receipts kept for Undo; pass the snapshot to [restoreDeleted]. */
    fun deleteTransaction(transaction: Transaction, onDeleted: (DeletedTransactions) -> Unit) {
        viewModelScope.launch { onDeleted(transactionRepository.deleteUndoable(transaction)) }
    }

    /** Undo for [deleteTransaction]: puts the row, its tags and its receipts back. */
    fun restoreDeleted(deleted: DeletedTransactions) {
        viewModelScope.launch { transactionRepository.restore(deleted) }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private data class CoreHomeData(
    val monthTx: List<Transaction>,
    val prevTx: List<Transaction>,
    val categories: List<Category>,
    val limits: List<BudgetLimit>,
    val recurring: List<RecurringTransaction>,
    /** [nav] Overall monthly budget (base minor units); 0 = not set. */
    val overallBudgetMinor: Long = 0L
)

/** Rows in the Home "recent" list (the screen shows up to the user's chosen count). */
private const val RECENT_ROWS = 6

/**
 * Cycle income / expenses in the base currency from per-wallet SQL sums (each wallet's sum is
 * converted once). [walletId] limits the totals to one source wallet.
 */
internal fun homeCycleTotals(sums: List<WalletTypeSum>, fx: CurrencySnapshot, walletId: Long?): Pair<Long, Long> =
    fx.sumBaseMinor(sums, TransactionType.INCOME, walletId) to fx.sumBaseMinor(sums, TransactionType.EXPENSE, walletId)
