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
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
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

enum class AnalyticsPeriod(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    WEEK("Week", uz.angrykitten.pulchi.R.string.st_period_week),
    CYCLE("Cycle", uz.angrykitten.pulchi.R.string.st_period_cycle),
    MONTH("Month", uz.angrykitten.pulchi.R.string.st_period_month),
    YEAR("Year", uz.angrykitten.pulchi.R.string.st_period_year)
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
    val topPayees: List<PayeeSummary> = emptyList(),
    /** Total spent in the comparable previous period (prev week / cycle / month / year). */
    val prevSpentMinor: Long = 0L,
    /** Short label for the comparison period, e.g. "Nov", "last week", "2025". */
    val prevLabel: String = "",
    /** Cumulative spend per bucket (days, or months for YEAR) up to now. */
    val paceCumulativeMinor: List<Long> = emptyList(),
    /** Number of buckets in the whole period. */
    val paceTotalBuckets: Int = 0,
    /** Spend totals Monday..Sunday within the period. */
    val weekdaySpendMinor: List<Long> = List(7) { 0L },
    /** Start of the selected period (for labelling pace-chart points). */
    val periodStartMs: Long = 0L,
    /** Exclusive end of the selected period. */
    val periodEndMs: Long = 0L,
    /** Budget-cycle start day (1 = cycles equal calendar months). */
    val monthStartDay: Int = 1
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
    private val generateInsights: GenerateInsightsUseCase,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    // One flow for the whole selection so a step (e.g. Dec 2026 → Jan 2027) is a single emission.
    private val _selection = MutableStateFlow(
        PeriodSelection(AnalyticsPeriod.CYCLE, initYear, initMonth, startOfWeek(System.currentTimeMillis()))
    )

    val uiState: StateFlow<AnalyticsUiState> = combine(
        combine(prefs.currencySymbol, prefs.privacyModeEnabled, prefs.monthStartDay) { c, p, d -> Triple(c, p, d) },
        _selection
    ) { (currency, privacy, startDay), sel ->
        AnalyticsParams(currency, privacy, startDay, sel.year, sel.month, sel.period, sel.weekStart)
    }.flatMapLatest { p ->
        val (periodStart, periodEnd) = computePeriodRange(p.year, p.month, p.startDay, p.period, p.weekStart)
        val (prevStart, prevEnd, prevLabel) = computePrevRange(p.year, p.month, p.startDay, p.period, periodStart)

        val coreStreams = combine(
            transactionRepository.getByMonth(periodStart, periodEnd),
            transactionRepository.getByMonth(prevStart, prevEnd),
            transactionRepository.getAll(),
            categoryTagRepository.getAllCategories(),
            budgetRepository.getAllLimits()
        ) { currTx, prevTx, allTx, cats, limits ->
            CoreAnalyticsData(currTx, prevTx, allTx, cats, limits)
        }.let { raw ->
            // Every chart/total below works in the base currency: convert each transaction
            // from its wallet's currency once here. Raw amounts are kept for net worth,
            // which does its own per-wallet balance math.
            combine(raw, baseConverter.snapshot) { core, fx ->
                core.copy(
                    currTx = fx.toBase(core.currTx),
                    prevTx = fx.toBase(core.prevTx),
                    allTx = fx.toBase(core.allTx),
                    rawAllTx = core.allTx,
                    fx = fx
                )
            }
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

            val netWorth = calculateNetWorth(wallets, core.rawAllTx, goals, debts, core.fx)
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

            val prevSpentMinor = core.prevTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
            val pace = buildPace(expenses, periodStart, periodEnd, p.period)
            val weekday = LongArray(7)
            val wCal = Calendar.getInstance()
            expenses.forEach { tx ->
                wCal.timeInMillis = tx.date
                weekday[(wCal.get(Calendar.DAY_OF_WEEK) + 5) % 7] += tx.amountMinor
            }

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
                topPayees = topPayees,
                prevSpentMinor = prevSpentMinor,
                prevLabel = prevLabel,
                paceCumulativeMinor = pace.first,
                paceTotalBuckets = pace.second,
                weekdaySpendMinor = weekday.toList(),
                periodStartMs = periodStart,
                periodEndMs = periodEnd,
                monthStartDay = p.startDay
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsUiState(selectedYear = initYear, selectedMonth = initMonth)
    )

    // ── Period navigation ────────────────────────────────────────────────────

    fun setPeriod(period: AnalyticsPeriod) { _selection.value = _selection.value.withPeriod(period) }

    /** Moves [delta] periods (weeks / cycles / months / years); never past the current period. */
    fun stepPeriod(delta: Int) {
        val next = _selection.value.stepped(delta)
        if (delta > 0) {
            val (start, _) = computePeriodRange(next.year, next.month, uiState.value.monthStartDay, next.period, next.weekStart)
            if (start > System.currentTimeMillis()) return
        }
        _selection.value = next
    }

    fun prevMonth() = stepPeriod(-1)

    fun nextMonth() = stepPeriod(1)

    /** Jumps to [year]/[month] (1-based) keeping the period kind (Month / Cycle). */
    fun jumpToMonth(year: Int, month: Int) { _selection.value = _selection.value.copy(year = year, month = month) }

    /** Jumps to [year] in Year view. */
    fun jumpToYear(year: Int) { _selection.value = _selection.value.copy(year = year, month = 12).stepped(0) }

    /** Jumps to the week containing [dateMs]. */
    fun jumpToWeekOf(dateMs: Long) {
        val ws = startOfWeek(dateMs)
        val (y, m) = weekYearMonth(ws)
        _selection.value = _selection.value.copy(year = y, month = m, weekStart = ws)
    }

    /** Back to this week / cycle / month / year. */
    fun goToCurrent() { _selection.value = _selection.value.current(uiState.value.monthStartDay) }

    private fun computePeriodRange(
        year: Int, month: Int, startDay: Int, period: AnalyticsPeriod, weekStart: Long = 0L
    ): Pair<Long, Long> {
        return when (period) {
            AnalyticsPeriod.WEEK -> weekStart to addWeeks(weekStart, 1)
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

    private fun computePrevRange(
        year: Int, month: Int, startDay: Int, period: AnalyticsPeriod, periodStart: Long
    ): Triple<Long, Long, String> = when (period) {
        AnalyticsPeriod.WEEK -> Triple(addWeeks(periodStart, -1), periodStart, "last week")
        AnalyticsPeriod.YEAR -> {
            val cal = Calendar.getInstance().apply { set(year - 1, Calendar.JANUARY, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
            Triple(cal.timeInMillis, periodStart, (year - 1).toString())
        }
        else -> {
            val prevCal = Calendar.getInstance().apply { set(year, month - 1, 1); add(Calendar.MONTH, -1) }
            val pm = prevCal.get(Calendar.MONTH) + 1
            val (s, e) = getMonthRange(prevCal.get(Calendar.YEAR), pm, if (period == AnalyticsPeriod.MONTH) 1 else startDay)
            Triple(s, e, shortMonthName(pm))
        }
    }

    /** Cumulative spend per day (per month for YEAR) from period start up to now or period end. */
    private fun buildPace(
        expenses: List<Transaction>, start: Long, end: Long, period: AnalyticsPeriod
    ): Pair<List<Long>, Int> {
        val now = System.currentTimeMillis()
        if (period == AnalyticsPeriod.YEAR) {
            val cal = Calendar.getInstance()
            val buckets = LongArray(12)
            expenses.forEach { cal.timeInMillis = it.date; buckets[cal.get(Calendar.MONTH)] += it.amountMinor }
            cal.timeInMillis = start
            val startYear = cal.get(Calendar.YEAR)
            cal.timeInMillis = now
            val elapsed = when {
                now >= end -> 12
                now < start -> 0
                else -> if (cal.get(Calendar.YEAR) == startYear) cal.get(Calendar.MONTH) + 1 else 12
            }
            return buckets.take(elapsed).runningReduceOrEmpty() to 12
        }
        val day = 86_400_000L
        val total = ((end - start + day - 1) / day).toInt().coerceAtLeast(1)
        val buckets = LongArray(total)
        expenses.forEach {
            val idx = ((it.date - start) / day).toInt()
            if (idx in 0 until total) buckets[idx] += it.amountMinor
        }
        val elapsed = when {
            now >= end -> total
            now < start -> 0
            else -> (((now - start) / day).toInt() + 1).coerceIn(1, total)
        }
        return buckets.take(elapsed).runningReduceOrEmpty() to total
    }

    private fun List<Long>.runningReduceOrEmpty(): List<Long> =
        if (isEmpty()) emptyList() else runningReduce { acc, v -> acc + v }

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
    val period: AnalyticsPeriod,
    val weekStart: Long = 0L
)

private data class CoreAnalyticsData(
    val currTx: List<Transaction>,
    val prevTx: List<Transaction>,
    val allTx: List<Transaction>,
    val cats: List<Category>,
    val limits: List<BudgetLimit>,
    /** Unconverted (wallet-currency) transactions, for per-wallet balance math. */
    val rawAllTx: List<Transaction> = allTx,
    val fx: uz.angrykitten.pulchi.data.fx.CurrencySnapshot? = null
)
