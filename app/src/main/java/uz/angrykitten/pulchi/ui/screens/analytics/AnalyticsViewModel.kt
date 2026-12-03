package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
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
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.usecase.CalculateNetWorthUseCase
import uz.angrykitten.pulchi.domain.usecase.FinancialInsight
import uz.angrykitten.pulchi.domain.usecase.ForecastSpendingUseCase
import uz.angrykitten.pulchi.domain.usecase.GenerateInsightsUseCase
import uz.angrykitten.pulchi.domain.usecase.NetWorthResult
import uz.angrykitten.pulchi.domain.usecase.SpendingForecast
import uz.angrykitten.pulchi.ui.components.BarData
import uz.angrykitten.pulchi.ui.components.DonutSegment
import uz.angrykitten.pulchi.ui.components.DualLinePoint
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.daysElapsedInMonth
import uz.angrykitten.pulchi.ui.util.daysInMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.shortMonthName
import java.util.Calendar
import javax.inject.Inject

enum class AnalyticsPeriod(val label: String) {
    WEEK("Week"),
    CYCLE("Cycle"),
    MONTH("Month"),
    YEAR("Year")
}

@Immutable
data class CategoryBreakdown(
    val category: Category,
    val spentMinor: Long,
    val limit: BudgetLimit?,
    val color: Color
)

@Immutable
data class PayeeSummary(
    val name: String,
    val count: Int,
    val totalMinor: Long
)

@Immutable
data class AnalyticsUiState(
    val currencySymbol: String = "$",
    val privacyMasked: Boolean = false,
    val period: AnalyticsPeriod = AnalyticsPeriod.CYCLE,
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val donutSegments: List<DonutSegment> = emptyList(),
    val totalSpentMinor: Long = 0L,
    val totalIncomeMinor: Long = 0L,
    val barData: List<BarData> = emptyList(),
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val forecast: SpendingForecast = SpendingForecast(0L, 0L, 0L, 0L),
    val dualLineData: List<DualLinePoint> = emptyList(),
    val savingsRate: Float = 0f,
    val calendarSpend: Map<Int, Double> = emptyMap(),
    val netWorth: NetWorthResult = NetWorthResult(0L, 0L, 0L),
    val netWorthHistoryMinor: List<Long> = emptyList(),
    val insights: List<FinancialInsight> = emptyList(),
    val topPayees: List<PayeeSummary> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val budgetRepository: BudgetRepository,
    private val walletRepository: WalletRepository,
    private val goalsRepository: GoalsRepository,
    private val prefs: UserPreferences,
    private val forecastSpending: ForecastSpendingUseCase,
    private val calculateNetWorth: CalculateNetWorthUseCase,
    private val generateInsights: GenerateInsightsUseCase
) : ViewModel() {

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    private val _selectedYear = MutableStateFlow(initYear)
    private val _selectedMonth = MutableStateFlow(initMonth)
    private val _period = MutableStateFlow(AnalyticsPeriod.CYCLE)

    val uiState: StateFlow<AnalyticsUiState> = combine(
        combine(prefs.currencySymbol, prefs.privacyModeEnabled, prefs.monthStartDay) { c, p, d -> Triple(c, p, d) },
        combine(_selectedYear, _selectedMonth, _period) { y, m, per -> Triple(y, m, per) }
    ) { (currency, privacy, startDay), (year, month, period) ->
        AnalyticsParams(currency, privacy, startDay, year, month, period)
    }.flatMapLatest { p ->
        val (periodStart, periodEnd) = computePeriodRange(p.year, p.month, p.startDay, p.period)
        val prevCal = Calendar.getInstance().apply {
            set(p.year, p.month - 1, 1)
            add(Calendar.MONTH, -1)
        }
        val (prevStart, prevEnd) = getMonthRange(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH) + 1, p.startDay)

        val coreStreams = combine(
            transactionRepository.getByMonth(periodStart, periodEnd),
            transactionRepository.getByMonth(prevStart, prevEnd),
            transactionRepository.getAll(),
            categoryTagRepository.getAllCategories(),
            budgetRepository.getAllLimits()
        ) { currTx, prevTx, allTx, cats, limits ->
            CoreAnalyticsData(currTx, prevTx, allTx, cats, limits)
        }

        combine(
            coreStreams,
            walletRepository.getAllWallets(),
            goalsRepository.getAllSavingsGoals(),
            goalsRepository.getAllDebts(),
            goalsRepository.getAllRecurring()
        ) { core, wallets, goals, debts, recurring ->
            val expenses = core.currTx.filter { it.type == TransactionType.EXPENSE }
            val income = core.currTx.filter { it.type == TransactionType.INCOME }
            val totalSpentMinor = expenses.sumOf { it.amountMinor }
            val totalIncomeMinor = income.sumOf { it.amountMinor }

            val donutSegments = expenses.groupBy { it.categoryId }.mapNotNull { (catId, list) ->
                val cat = core.cats.find { it.id == catId } ?: return@mapNotNull null
                val amtMinor = list.sumOf { it.amountMinor }
                val pct = if (totalSpentMinor > 0L) (amtMinor.toFloat() / totalSpentMinor.toFloat()) * 100f else 0f
                val color = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }.getOrDefault(Color.Gray)
                DonutSegment(cat.name, amtMinor / 100.0, pct, color)
            }.sortedByDescending { it.amount }

            val breakdowns = core.cats.filter { it.type == TransactionType.EXPENSE }.mapNotNull { cat ->
                val spent = expenses.filter { it.categoryId == cat.id }.sumOf { it.amountMinor }
                val limit = core.limits.find { it.categoryId == cat.id }
                if (spent == 0L && limit == null) return@mapNotNull null
                val color = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }.getOrDefault(Color.Gray)
                CategoryBreakdown(cat, spent, limit, color)
            }.sortedByDescending { it.spentMinor }

            val dailyMap = expenses.groupBy {
                Calendar.getInstance().apply { timeInMillis = it.date }.get(Calendar.DAY_OF_MONTH)
            }.mapValues { entry -> entry.value.sumOf { it.amountMinor } }

            val forecast = forecastSpending(
                dailyExpensesMinor = dailyMap.values.toList(),
                daysElapsed = daysElapsedInMonth(p.year, p.month, p.startDay),
                totalDaysInCycle = daysInMonth(p.year, p.month)
            )

            val barData = buildBarData(core.allTx, p.year, p.month, p.startDay)
            val dualLineData = buildDualLineData(core.allTx, p.year, p.month, p.startDay)

            val savingsRate = if (totalIncomeMinor > 0L) {
                ((totalIncomeMinor - totalSpentMinor).toFloat() / totalIncomeMinor.toFloat()).coerceIn(0f, 1f)
            } else 0f

            val calendarSpend = dailyMap.mapValues { it.value / 100.0 }

            val netWorth = calculateNetWorth(wallets, core.allTx, goals, debts)
            val nwTrend = dualLineData.takeLast(6).runningFold(netWorth.netWorthBaseMinor) { acc, pt ->
                acc + ((pt.income - pt.expense) * 100.0).toLong()
            }.drop(1).ifEmpty { listOf(netWorth.netWorthBaseMinor, netWorth.netWorthBaseMinor) }

            val insights = generateInsights(
                currentCycleTx = core.currTx,
                previousCycleTx = core.prevTx,
                categories = core.cats,
                activeRecurringCount = recurring.count { !it.isPaused }
            )

            val topPayees = expenses
                .mapNotNull { tx ->
                    val label = tx.payee.ifBlank { tx.note }.trim()
                    if (label.isBlank()) null else label to tx.amountMinor
                }
                .groupBy({ it.first }, { it.second })
                .map { (name, amounts) -> PayeeSummary(name, amounts.size, amounts.sum()) }
                .sortedByDescending { it.totalMinor }
                .take(5)

            AnalyticsUiState(
                currencySymbol = p.currency,
                privacyMasked = p.privacyMasked,
                period = p.period,
                selectedYear = p.year,
                selectedMonth = p.month,
                donutSegments = donutSegments,
                totalSpentMinor = totalSpentMinor,
                totalIncomeMinor = totalIncomeMinor,
                barData = barData,
                categoryBreakdowns = breakdowns,
                forecast = forecast,
                dualLineData = dualLineData,
                savingsRate = savingsRate,
                calendarSpend = calendarSpend,
                netWorth = netWorth,
                netWorthHistoryMinor = nwTrend,
                insights = insights,
                topPayees = topPayees
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsUiState(selectedYear = initYear, selectedMonth = initMonth)
    )

    fun setPeriod(period: AnalyticsPeriod) { _period.value = period }

    fun prevMonth() {
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 1) { _selectedMonth.value = 12; _selectedYear.value = y - 1 }
        else _selectedMonth.value = m - 1
    }

    fun nextMonth() {
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 12) { _selectedMonth.value = 1; _selectedYear.value = y + 1 }
        else _selectedMonth.value = m + 1
    }

    private fun computePeriodRange(year: Int, month: Int, startDay: Int, period: AnalyticsPeriod): Pair<Long, Long> {
        return when (period) {
            AnalyticsPeriod.WEEK -> {
                val end = System.currentTimeMillis() + 86_400_000L
                val start = end - 7L * 86_400_000L
                start to end
            }
            AnalyticsPeriod.CYCLE -> getMonthRange(year, month, startDay)
            AnalyticsPeriod.MONTH -> getMonthRange(year, month, 1)
            AnalyticsPeriod.YEAR -> {
                val cal = Calendar.getInstance().apply { set(year, Calendar.JANUARY, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
                val start = cal.timeInMillis
                cal.add(Calendar.YEAR, 1)
                start to cal.timeInMillis
            }
        }
    }

    private fun buildBarData(transactions: List<Transaction>, year: Int, month: Int, startDay: Int): List<BarData> {
        return (5 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { set(year, month - 1, 1); add(Calendar.MONTH, -offset) }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val (start, end) = getMonthRange(y, m, startDay)
            val amount = transactions
                .filter { it.date >= start && it.date < end && it.type == TransactionType.EXPENSE }
                .sumOf { it.amountMinor } / 100.0
            BarData(label = shortMonthName(m), amount = amount, isCurrent = (y == year && m == month))
        }
    }

    private fun buildDualLineData(transactions: List<Transaction>, year: Int, month: Int, startDay: Int): List<DualLinePoint> {
        return (11 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { set(year, month - 1, 1); add(Calendar.MONTH, -offset) }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val (start, end) = getMonthRange(y, m, startDay)
            val monthTxs = transactions.filter { it.date >= start && it.date < end }
            DualLinePoint(
                label = shortMonthName(m),
                income = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } / 100.0,
                expense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } / 100.0
            )
        }
    }
}

private data class AnalyticsParams(
    val currency: String,
    val privacyMasked: Boolean,
    val startDay: Int,
    val year: Int,
    val month: Int,
    val period: AnalyticsPeriod
)

private data class CoreAnalyticsData(
    val currTx: List<Transaction>,
    val prevTx: List<Transaction>,
    val allTx: List<Transaction>,
    val cats: List<Category>,
    val limits: List<BudgetLimit>
)
