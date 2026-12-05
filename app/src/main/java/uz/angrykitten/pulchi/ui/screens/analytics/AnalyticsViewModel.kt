package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.core.graphics.toColorInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.flow.stateIn
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.local.BucketWalletTypeSum
import uz.angrykitten.pulchi.data.local.WalletBalanceInputs
import uz.angrykitten.pulchi.data.local.WalletTypeSum
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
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
    /** Spend (major units) per day, keyed by local-day offset from [periodStartMs] (see [heatmapLayout]). */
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
    private val generateInsights: GenerateInsightsUseCase,
    private val baseConverter: BaseCurrencyConverter,
    private val aggregates: TransactionAggregateRepository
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
        val trend = trendBuckets(p.year, p.month, p.startDay)

        // Only the selected + previous period are loaded as rows (bounded); the 12-month trend
        // and wallet balances (net worth) come from SQL aggregates instead of every transaction.
        val lists = combine(
            transactionRepository.getByMonth(periodStart, periodEnd),
            transactionRepository.getByMonth(prevStart, prevEnd),
            categoryTagRepository.getAllCategories(),
            budgetRepository.getAllLimits()
        ) { currTx, prevTx, cats, limits -> AnalyticsLists(currTx, prevTx, cats, limits) }
        val aggregatesFlow = combine(
            aggregates.bucketSums(trend.bounds),
            aggregates.balanceInputs
        ) { buckets, balances -> buckets to balances }
        val others = combine(
            walletRepository.getAllWallets(),
            goalsRepository.getAllSavingsGoals(),
            goalsRepository.getAllDebts(),
            goalsRepository.getAllRecurring()
        ) { wallets, goals, debts, recurring -> AnalyticsOthers(wallets, goals, debts, recurring) }

        combine(lists, aggregatesFlow, others, baseConverter.snapshot) { l, (buckets, balances), o, fx ->
            computeAnalyticsState(
                p = p,
                periodStart = periodStart,
                periodEnd = periodEnd,
                prevLabel = prevLabel,
                lists = l,
                trend = trend,
                buckets = buckets,
                balances = balances,
                others = o,
                fx = fx,
                forecastSpending = forecastSpending,
                generateInsights = generateInsights
            )
        }
    }
        // Grouping, conversion and insights run off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AnalyticsUiState(selectedYear = initYear, selectedMonth = initMonth)
        )

    // ── Period navigation ────────────────────────────────────────────────────

    init {
        // Open on the budget cycle that contains today. The start day loads asynchronously, so
        // re-anchor once it arrives — unless the user has already moved to another period.
        viewModelScope.launch {
            val startDay = prefs.monthStartDay.first()
            val initial = PeriodSelection(AnalyticsPeriod.CYCLE, initYear, initMonth, startOfWeek(System.currentTimeMillis()))
            if (_selection.value == initial) {
                val (y, m) = uz.angrykitten.pulchi.ui.util.currentCycleYearMonth(startDay)
                _selection.value = initial.copy(year = y, month = m)
            }
        }
    }

    fun setPeriod(period: AnalyticsPeriod) {
        val startDay = uiState.value.monthStartDay
        val sel = _selection.value
        // On the running period, the new kind opens on its running one too. (The current cycle
        // 25 Nov – 24 Dec is labelled November, so withPeriod alone took it for a past month
        // and opened November's last week instead of this week.)
        if (sel.period != period && sel == sel.current(startDay)) {
            _selection.value = sel.copy(period = period).current(startDay)
            return
        }
        val next = sel.withPeriod(period)
        // Month Dec → Cycle with a start day after today (e.g. the 25th on 5 Dec) would land on the
        // Dec 25 – Jan 24 cycle that hasn't begun (all zeros); open the running one instead.
        val (start, _) = computePeriodRange(next.year, next.month, startDay, next.period, next.weekStart)
        _selection.value = if (start > System.currentTimeMillis()) next.current(startDay) else next
    }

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
}

internal data class AnalyticsParams(
    val currency: String,
    val privacyMasked: Boolean,
    val startDay: Int,
    val year: Int,
    val month: Int,
    val period: AnalyticsPeriod,
    val weekStart: Long = 0L
)

/** Rows of the selected and previous period (raw wallet amounts) + categories and limits. */
internal data class AnalyticsLists(
    val currTx: List<Transaction>,
    val prevTx: List<Transaction>,
    val cats: List<Category>,
    val limits: List<BudgetLimit>
)

internal data class AnalyticsOthers(
    val wallets: List<Wallet>,
    val goals: List<SavingsGoal>,
    val debts: List<Debt>,
    val recurring: List<RecurringTransaction>
)

/** The 12 budget cycles ending with the selected one: [bounds] has 13 ascending instants. */
internal data class TrendBuckets(val bounds: List<Long>, val months: List<Pair<Int, Int>>)

/** 12 contiguous cycles (start day [startDay]) ending with [year]/[month]; cycle i = [bounds[i], bounds[i+1]). */
internal fun trendBuckets(year: Int, month: Int, startDay: Int): TrendBuckets {
    val cal = Calendar.getInstance()
    val bounds = ArrayList<Long>(13)
    val months = ArrayList<Pair<Int, Int>>(12)
    var lastEnd = 0L
    for (offset in 11 downTo 0) {
        cal.clear()
        cal.set(year, month - 1, 1)
        cal.add(Calendar.MONTH, -offset)
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val (start, end) = getMonthRange(y, m, startDay)
        bounds += start
        months += y to m
        lastEnd = end
    }
    bounds += lastEnd
    return TrendBuckets(bounds, months)
}

/** Per-(walletId, type) raw sums of [txs] — same shape and values as the SQL aggregate. */
internal fun walletTypeSumsOf(txs: List<Transaction>): List<WalletTypeSum> {
    val acc = HashMap<Pair<Long?, TransactionType>, LongArray>()
    for (tx in txs) {
        val a = acc.getOrPut(tx.walletId to tx.type) { LongArray(3) }
        a[0] += tx.amountMinor
        a[1] += tx.transferFeeMinor
        a[2]++
    }
    return acc.map { (k, a) -> WalletTypeSum(k.first, k.second, a[0], a[1], a[2].toInt()) }
}

/** Base-currency (income, expense) per trend bucket from the SQL bucket sums. */
internal fun trendTotals(buckets: List<BucketWalletTypeSum>, size: Int, fx: CurrencySnapshot): Pair<LongArray, LongArray> {
    val income = LongArray(size)
    val expense = LongArray(size)
    for (b in buckets) {
        if (b.bucket !in 0 until size) continue
        when (b.type) {
            TransactionType.INCOME -> income[b.bucket] += fx.toBaseMinor(b.totalMinor, b.walletId)
            TransactionType.EXPENSE -> expense[b.bucket] += fx.toBaseMinor(b.totalMinor, b.walletId)
            TransactionType.TRANSFER -> Unit
        }
    }
    return income to expense
}

/**
 * Net worth from SQL balance aggregates — same rules as `CalculateNetWorthUseCase` with a
 * snapshot: active wallets' balances + unlinked goals' savings + owed-to-me − I-owe, in base currency.
 */
internal fun netWorthFromAggregates(
    wallets: List<Wallet>,
    balances: WalletBalanceInputs,
    goals: List<SavingsGoal>,
    debts: List<Debt>,
    fx: CurrencySnapshot
): NetWorthResult {
    val walletAssets = wallets.filter { !it.isArchived }.sumOf { fx.walletBalanceBaseMinor(it, balances) }
    val goalsSaved = goals.filter { !fx.isGoalLinked(it) }.sumOf { fx.goalSavedBaseMinor(it, balances) }
    val owedToMe = debts.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { fx.debtRemainingBaseMinor(it) }
    val iOwe = debts.filter { it.direction == DebtDirection.I_OWE }.sumOf { fx.debtRemainingBaseMinor(it) }
    val totalAssets = walletAssets + goalsSaved + owedToMe
    return NetWorthResult(netWorthBaseMinor = totalAssets - iOwe, totalAssetsMinor = totalAssets, totalLiabilitiesMinor = iOwe)
}

private fun parseCategoryColor(hex: String): Color =
    runCatching { Color(hex.toColorInt()) }.getOrDefault(Color.Gray)

/**
 * One Stats emission. Totals (spent / income / previous / trend) = Σ per wallet of the raw sum,
 * converted once — identical whether the sums come from SQL or from the loaded rows, and equal
 * to Home's totals. Category, calendar, pace, weekday and payee views convert the (bounded)
 * period rows one by one, as before.
 */
internal fun computeAnalyticsState(
    p: AnalyticsParams,
    periodStart: Long,
    periodEnd: Long,
    prevLabel: String,
    lists: AnalyticsLists,
    trend: TrendBuckets,
    buckets: List<BucketWalletTypeSum>,
    balances: WalletBalanceInputs,
    others: AnalyticsOthers,
    fx: CurrencySnapshot,
    forecastSpending: ForecastSpendingUseCase,
    generateInsights: GenerateInsightsUseCase,
    nowMs: Long = System.currentTimeMillis()
): AnalyticsUiState {
    val currTx = fx.toBase(lists.currTx)
    val prevTx = fx.toBase(lists.prevTx)
    val expenses = currTx.filter { it.type == TransactionType.EXPENSE }

    val currSums = walletTypeSumsOf(lists.currTx)
    val totalSpentMinor = fx.sumBaseMinor(currSums, TransactionType.EXPENSE)
    val totalIncomeMinor = fx.sumBaseMinor(currSums, TransactionType.INCOME)
    val prevSpentMinor = fx.sumBaseMinor(walletTypeSumsOf(lists.prevTx), TransactionType.EXPENSE)

    val catsById = lists.cats.associateBy { it.id }
    val spentByCat = LinkedHashMap<Long, Long>()
    expenses.forEach { spentByCat[it.categoryId] = (spentByCat[it.categoryId] ?: 0L) + it.amountMinor }

    val donutSegments = spentByCat.mapNotNull { (catId, amtMinor) ->
        val cat = catsById[catId] ?: return@mapNotNull null
        val pct = if (totalSpentMinor > 0L) (amtMinor.toFloat() / totalSpentMinor.toFloat()) * 100f else 0f
        DonutSegment(cat.name, amtMinor / 100.0, pct, parseCategoryColor(cat.colorHex))
    }.sortedByDescending { it.amount }

    val limitsByCat = HashMap<Long, BudgetLimit>()
    lists.limits.forEach { if (it.categoryId !in limitsByCat) limitsByCat[it.categoryId] = it }
    val breakdowns = lists.cats.filter { it.type == TransactionType.EXPENSE }.mapNotNull { cat ->
        val spent = spentByCat[cat.id] ?: 0L
        val limit = limitsByCat[cat.id]
        if (spent == 0L && limit == null) return@mapNotNull null
        CategoryBreakdown(cat, spent, limit, parseCategoryColor(cat.colorHex))
    }.sortedByDescending { it.spentMinor }

    // One Calendar for every row (no Calendar.getInstance() per transaction).
    val cal = Calendar.getInstance()
    val dailyMap = LinkedHashMap<Int, Long>()
    val weekday = LongArray(7)
    expenses.forEach { tx ->
        cal.timeInMillis = tx.date
        // Keyed by day offset from the period start, not day-of-month: a 25 Nov – 24 Dec
        // cycle would otherwise fold Dec 1–24 onto Nov 1–24.
        val day = heatmapDayOffset(periodStart, tx.date)
        dailyMap[day] = (dailyMap[day] ?: 0L) + tx.amountMinor
        weekday[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7] += tx.amountMinor
    }

    val forecast = forecastSpending(
        dailyExpensesMinor = dailyMap.values.toList(),
        daysElapsed = daysElapsedInMonth(p.year, p.month, p.startDay),
        totalDaysInCycle = daysInMonth(p.year, p.month)
    )

    val (trendIncome, trendExpense) = trendTotals(buckets, trend.months.size, fx)
    val barData = (trend.months.size - 6 until trend.months.size).map { i ->
        val (y, m) = trend.months[i]
        BarData(label = shortMonthName(m), amount = trendExpense[i] / 100.0, isCurrent = (y == p.year && m == p.month))
    }
    val dualLineData = trend.months.mapIndexed { i, (_, m) ->
        DualLinePoint(label = shortMonthName(m), income = trendIncome[i] / 100.0, expense = trendExpense[i] / 100.0)
    }

    val savingsRate = if (totalIncomeMinor > 0L) {
        ((totalIncomeMinor - totalSpentMinor).toFloat() / totalIncomeMinor.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val calendarSpend = dailyMap.mapValues { it.value / 100.0 }

    val netWorth = netWorthFromAggregates(others.wallets, balances, others.goals, others.debts, fx)
    val nwTrend = dualLineData.takeLast(6).runningFold(netWorth.netWorthBaseMinor) { acc, pt ->
        acc + ((pt.income - pt.expense) * 100.0).toLong()
    }.drop(1).ifEmpty { listOf(netWorth.netWorthBaseMinor, netWorth.netWorthBaseMinor) }

    val insights = generateInsights(
        currentCycleTx = currTx,
        previousCycleTx = prevTx,
        categories = lists.cats,
        activeRecurringCount = others.recurring.count { !it.isPaused }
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

    val pace = buildPace(expenses, periodStart, periodEnd, p.period, nowMs, cal)

    return AnalyticsUiState(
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

/** Cumulative spend per day (per month for YEAR) from period start up to now or period end. */
internal fun buildPace(
    expenses: List<Transaction>,
    start: Long,
    end: Long,
    period: AnalyticsPeriod,
    now: Long = System.currentTimeMillis(),
    cal: Calendar = Calendar.getInstance()
): Pair<List<Long>, Int> {
    if (period == AnalyticsPeriod.YEAR) {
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
