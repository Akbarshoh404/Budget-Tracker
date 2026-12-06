package uz.angrykitten.pulchi.ui.screens.budgets

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.ui.screens.goals.recurringBaseMinor
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.usecase.BudgetHealthResult
import uz.angrykitten.pulchi.domain.usecase.BudgetHealthTier
import uz.angrykitten.pulchi.domain.usecase.CalculateBudgetHealthUseCase
import uz.angrykitten.pulchi.domain.usecase.DetectSubscriptionsUseCase
import uz.angrykitten.pulchi.domain.usecase.DetectedSubscription
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.daysElapsedInMonth
import uz.angrykitten.pulchi.ui.util.daysInMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import java.util.Calendar
import javax.inject.Inject

@Immutable
data class CategoryBudgetItem(
    val category: Category,
    val spentMinor: Long,
    val effectiveLimitMinor: Long,
    val baseLimitMinor: Long,
    val rolloverAddedMinor: Long,
    val rolloverEnabled: Boolean,
    val hasLimit: Boolean
)

@Immutable
data class BudgetsUiState(
    val currencySymbol: String = "$",
    val privacyMasked: Boolean = false,
    /** Overall budget when set, otherwise the sum of category limits (see [OverallBudget]). */
    val totalBudgetMinor: Long = 0L,
    val totalSpentMinor: Long = 0L,
    /** The user's overall monthly budget; 0 = not set. */
    val overallBudgetMinor: Long = 0L,
    /** Sum of the (rollover-adjusted) category limits. */
    val categoryLimitsMinor: Long = 0L,
    val health: BudgetHealthResult = BudgetHealthResult(70, BudgetHealthTier.ON_TRACK, "no_budget_configured"),
    val items: List<CategoryBudgetItem> = emptyList(),
    val detectedSubscriptions: List<DetectedSubscription> = emptyList(),
    val activeRecurring: List<RecurringTransaction> = emptyList(),
    /** Detected subscriptions (base currency) with whether a recurring rule already covers them. */
    val subscriptions: List<SubscriptionItem> = emptyList()
) {
    /** Monthly cost of all detected subscriptions, base currency. */
    val subscriptionsMonthlyMinor: Long get() = subscriptions.sumOf { it.sub.monthlyCostMinor }
}

@Immutable
data class SubscriptionItem(
    val sub: DetectedSubscription,
    /** Already has a matching recurring rule → no "Make recurring" action. */
    val hasRule: Boolean,
    /** Latest charge in its wallet's currency (what a new rule would post). */
    val walletAmountMinor: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val goalsRepository: GoalsRepository,
    private val prefs: UserPreferences,
    private val calculateBudgetHealth: CalculateBudgetHealthUseCase,
    private val detectSubscriptions: DetectSubscriptionsUseCase,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    private val year = currentYearMonth().first
    private val month = currentYearMonth().second

    val uiState: StateFlow<BudgetsUiState> = combine(
        prefs.currencySymbol,
        prefs.privacyModeEnabled,
        prefs.monthStartDay,
        prefs.overallBudgetMinor
    ) { c, p, d, o -> BudgetPrefs(c, p, d, o) }.flatMapLatest { (currency, privacy, startDay, overallMinor) ->
        // The cycle containing today (start day 25 on 5 Dec → the cycle from 25 Nov).
        val (year, month) = currentCycleYearMonth(startDay)
        val (start, end) = getMonthRange(year, month, startDay)
        val prevCal = Calendar.getInstance().apply {
            set(year, month - 1, 1)
            add(Calendar.MONTH, -1)
        }
        val (prevStart, prevEnd) = getMonthRange(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH) + 1, startDay)

        combine(
            transactionRepository.getByMonth(start, end),
            transactionRepository.getByMonth(prevStart, prevEnd),
            transactionRepository.getAll(),
            categoryTagRepository.getCategoriesByType(TransactionType.EXPENSE),
            combine(budgetRepository.getAllLimits(), goalsRepository.getAllRecurring(), baseConverter.snapshot) { l, r, fx -> Triple(l, r, fx) }
        ) { rawCurrentTx, rawPrevTx, rawAllTx, cats, (limits, recurring, fx) ->
            // Budgets are in the base currency: convert each tx from its wallet's currency.
            val currentTx = fx.toBase(rawCurrentTx)
            val prevTx = fx.toBase(rawPrevTx)
            val allTx = fx.toBase(rawAllTx)
            val currentExpenses = currentTx.filter { it.type == TransactionType.EXPENSE }
            val currentIncomeMinor = currentTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
            val prevExpenses = prevTx.filter { it.type == TransactionType.EXPENSE }

            val items = cats.map { cat ->
                val limit = limits.find { it.categoryId == cat.id }
                val spent = currentExpenses.filter { it.categoryId == cat.id }.sumOf { it.amountMinor }
                val baseLimit = limit?.monthlyLimitMinor ?: 0L
                val rolloverAdded = if (limit?.rolloverEnabled == true && baseLimit > 0L) {
                    val prevSpent = prevExpenses.filter { it.categoryId == cat.id }.sumOf { it.amountMinor }
                    (baseLimit - prevSpent).coerceAtLeast(0L)
                } else 0L

                CategoryBudgetItem(
                    category = cat,
                    spentMinor = spent,
                    effectiveLimitMinor = baseLimit + rolloverAdded,
                    baseLimitMinor = baseLimit,
                    rolloverAddedMinor = rolloverAdded,
                    rolloverEnabled = limit?.rolloverEnabled ?: false,
                    hasLimit = limit != null
                )
            }.sortedWith(
                // Limited categories first, then by spend (two chained sorts let spend override).
                compareByDescending<CategoryBudgetItem> { it.hasLimit }.thenByDescending { it.spentMinor }
            )

            val categoryLimitsMinor = items.filter { it.hasLimit }.sumOf { it.effectiveLimitMinor }
            val totalBudgetMinor = OverallBudget.effectiveTotal(overallMinor, categoryLimitsMinor)
            val totalSpentMinor = currentExpenses.sumOf { it.amountMinor }
            val savingsRate = if (currentIncomeMinor > 0L) {
                ((currentIncomeMinor - totalSpentMinor).toFloat() / currentIncomeMinor.toFloat()).coerceIn(0f, 1f)
            } else 0f

            val health = calculateBudgetHealth(
                totalBudgetMinor = totalBudgetMinor,
                spentMinor = totalSpentMinor,
                daysElapsed = daysElapsedInMonth(year, month, startDay),
                totalDaysInCycle = daysInMonth(year, month),
                savingsRate = savingsRate
            )

            val detected = detectSubscriptions(allTx)
            val rawById = rawAllTx.associateBy { it.id }
            val subscriptionItems = detected.map { sub ->
                SubscriptionItem(
                    sub = sub,
                    hasRule = DetectSubscriptionsUseCase.isCoveredBy(sub, recurring) { recurringBaseMinor(it, fx) },
                    walletAmountMinor = rawById[sub.lastTransactionId]?.amountMinor ?: sub.amountMinor
                )
            }

            BudgetsUiState(
                currencySymbol = currency,
                privacyMasked = privacy,
                totalBudgetMinor = totalBudgetMinor,
                totalSpentMinor = totalSpentMinor,
                overallBudgetMinor = overallMinor,
                categoryLimitsMinor = categoryLimitsMinor,
                health = health,
                items = items,
                detectedSubscriptions = detected,
                subscriptions = subscriptionItems,
                activeRecurring = recurring.filter { !it.isPaused && it.type == TransactionType.EXPENSE }
                    // Shown/summed with the base symbol, so convert from the rule's own currency.
                    .map { it.copy(amountMinor = recurringBaseMinor(it, fx), currency = fx.baseCurrency) }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetsUiState())

    fun setLimit(categoryId: Long, amountMajor: Double, rollover: Boolean) {
        viewModelScope.launch {
            budgetRepository.setLimit(
                BudgetLimit(
                    categoryId = categoryId,
                    monthlyLimitMinor = Money.fromMajor(amountMajor).minorUnits,
                    rolloverEnabled = rollover
                )
            )
        }
    }

    /** Sets (> 0) or clears (0) the overall monthly budget. */
    fun setOverallBudgetMinor(minor: Long) {
        viewModelScope.launch { prefs.setOverallBudgetMinor(minor.coerceAtLeast(0L)) }
    }

    /** "Make recurring": a monthly/weekly/yearly rule for a detected subscription (user-initiated only). */
    fun makeRecurring(item: SubscriptionItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            budgetRepository.insertRecurring(
                DetectSubscriptionsUseCase.toRecurringRule(item.sub, item.walletAmountMinor, System.currentTimeMillis())
            )
            onDone()
        }
    }

    fun removeLimit(categoryId: Long) {
        viewModelScope.launch { budgetRepository.deleteLimit(categoryId) }
    }

    fun setLimitMinor(categoryId: Long, limitMinor: Long, rollover: Boolean) {
        if (limitMinor <= 0L) return
        viewModelScope.launch {
            budgetRepository.setLimit(BudgetLimit(categoryId = categoryId, monthlyLimitMinor = limitMinor, rolloverEnabled = rollover))
        }
    }

    /** Removes a limit; [onRemoved] can put it back with [setLimitMinor]. */
    fun removeLimit(item: CategoryBudgetItem, onRemoved: () -> Unit) {
        viewModelScope.launch {
            budgetRepository.deleteLimit(item.category.id)
            onRemoved()
        }
    }

    fun apply503020Preset(monthlyIncomeMajor: Double, categories: List<Category>) {
        if (monthlyIncomeMajor <= 0.0) return
        viewModelScope.launch {
            val needsCats = categories.filter { it.name in listOf("Bills", "Food", "Transport", "Health") }
            val wantsCats = categories.filter { it.name in listOf("Shopping", "Entertainment", "Travel", "Fitness", "Education") }
            val needsEach = if (needsCats.isNotEmpty()) (monthlyIncomeMajor * 0.50) / needsCats.size else 0.0
            val wantsEach = if (wantsCats.isNotEmpty()) (monthlyIncomeMajor * 0.30) / wantsCats.size else 0.0

            needsCats.forEach { cat ->
                budgetRepository.setLimit(BudgetLimit(cat.id, Money.fromMajor(needsEach).minorUnits, rolloverEnabled = false))
            }
            wantsCats.forEach { cat ->
                budgetRepository.setLimit(BudgetLimit(cat.id, Money.fromMajor(wantsEach).minorUnits, rolloverEnabled = true))
            }
        }
    }
}

private data class BudgetPrefs(
    val currency: String,
    val privacy: Boolean,
    val startDay: Int,
    val overallMinor: Long
)
