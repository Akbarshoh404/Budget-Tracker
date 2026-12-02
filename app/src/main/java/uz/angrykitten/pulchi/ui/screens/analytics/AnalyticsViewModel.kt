package uz.angrykitten.pulchi.ui.screens.analytics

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
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.components.BarData
import uz.angrykitten.pulchi.ui.components.DonutSegment
import uz.angrykitten.pulchi.ui.components.DualLinePoint
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.daysElapsedInMonth
import uz.angrykitten.pulchi.ui.util.daysInMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.shortMonthName
import androidx.compose.ui.graphics.Color
import java.util.Calendar
import javax.inject.Inject

data class CategoryBreakdown(
    val category: Category,
    val spent: Double,
    val limit: BudgetLimit?,
    val color: Color
)

data class AnalyticsUiState(
    val currencySymbol: String = "$",
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val donutSegments: List<DonutSegment> = emptyList(),
    val totalSpent: Double = 0.0,
    val barData: List<BarData> = emptyList(),
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val projectedMonthlySpend: Double = 0.0,
    val totalIncome: Double = 0.0,
    val dualLineData: List<DualLinePoint> = emptyList(),
    val savingsRate: Float = 0f,
    val calendarSpend: Map<Int, Double> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    private val _selectedYear = MutableStateFlow(initYear)
    private val _selectedMonth = MutableStateFlow(initMonth)

    val uiState: StateFlow<AnalyticsUiState> = combine(
        prefs.currencySymbol,
        prefs.monthStartDay,
        _selectedYear,
        _selectedMonth
    ) { currency, startDay, year, month -> Pair(Pair(year, month), Pair(currency, startDay)) }
        .flatMapLatest { (yearMonth, params) ->
            val (year, month) = yearMonth
            val (currency, startDay) = params

            // Current month range
            val (start, end) = getMonthRange(year, month, startDay)

            // Last 6 months ranges for bar chart
            val sixMonthsAgo = Calendar.getInstance().apply {
                set(Calendar.YEAR, year); set(Calendar.MONTH, month - 1)
                add(Calendar.MONTH, -5)
            }
            val sixMonthsAgoMillis = sixMonthsAgo.timeInMillis

            // Last 12 months for dual line chart
            val twelveMonthsAgo = Calendar.getInstance().apply {
                set(Calendar.YEAR, year); set(Calendar.MONTH, month - 1)
                add(Calendar.MONTH, -11)
            }
            val twelveMonthsAgoMillis = twelveMonthsAgo.timeInMillis

            combine(
                repository.getTransactionsByMonth(start, end),
                repository.getTransactionsSince(sixMonthsAgoMillis),
                repository.getTransactionsSince(twelveMonthsAgoMillis),
                repository.getAllCategories(),
                repository.getAllLimits()
            ) { currentMonthTx, allRecentTx, allTwelveMonthTx, categories, limits ->
                val expenses = currentMonthTx.filter { it.type == TransactionType.EXPENSE }
                val income = currentMonthTx.filter { it.type == TransactionType.INCOME }
                val totalExpenses = expenses.sumOf { it.amountMinor } / 100.0
                val totalIncome = income.sumOf { it.amountMinor } / 100.0

                // Donut segments
                val expensesByCategory = expenses.groupBy { it.categoryId }
                val donutSegments = expensesByCategory.mapNotNull { (catId, txList) ->
                    val cat = categories.find { it.id == catId } ?: return@mapNotNull null
                    val amount = txList.sumOf { it.amountMinor } / 100.0
                    val pct = if (totalExpenses > 0) (amount / totalExpenses * 100).toFloat() else 0f
                    val color = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }
                        .getOrDefault(Color.Gray)
                    DonutSegment(cat.name, amount, pct, color)
                }.sortedByDescending { it.amount }

                // Category breakdowns
                val breakdowns = categories.filter { it.type == TransactionType.EXPENSE }.mapNotNull { cat ->
                    val spent = expenses.filter { it.categoryId == cat.id }.sumOf { it.amountMinor } / 100.0
                    if (spent == 0.0 && limits.none { it.categoryId == cat.id }) return@mapNotNull null
                    val limit = limits.find { it.categoryId == cat.id }
                    val color = runCatching { Color(android.graphics.Color.parseColor(cat.colorHex)) }
                        .getOrDefault(Color.Gray)
                    CategoryBreakdown(cat, spent, limit, color)
                }.sortedByDescending { it.spent }

                // Bar chart: last 6 months
                val barData = buildBarData(allRecentTx, year, month, startDay)

                // Spend velocity
                val daysElapsed = daysElapsedInMonth(year, month, startDay)
                val daysInMonth = daysInMonth(year, month)
                val projected = if (daysElapsed > 0) (totalExpenses / daysElapsed) * daysInMonth else 0.0

                // Dual line chart: last 12 months
                val dualLineData = buildDualLineData(allTwelveMonthTx, year, month, startDay)

                // Savings rate: (income - expense) / income, clamped to 0..1
                val savingsRate = if (totalIncome > 0.0) {
                    ((totalIncome - totalExpenses) / totalIncome).toFloat().coerceIn(0f, 1f)
                } else 0f

                // Calendar spend: group expense transactions by day-of-month for selected month
                val calendarSpend = buildCalendarSpend(expenses)

                AnalyticsUiState(
                    currencySymbol = currency,
                    selectedYear = year,
                    selectedMonth = month,
                    donutSegments = donutSegments,
                    totalSpent = totalExpenses,
                    barData = barData,
                    categoryBreakdowns = breakdowns,
                    projectedMonthlySpend = projected,
                    totalIncome = totalIncome,
                    dualLineData = dualLineData,
                    savingsRate = savingsRate,
                    calendarSpend = calendarSpend
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsUiState(
            selectedYear = initYear, selectedMonth = initMonth
        ))

    private fun buildBarData(
        transactions: List<Transaction>,
        currentYear: Int,
        currentMonth: Int,
        startDay: Int
    ): List<BarData> {
        return (5 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.set(currentYear, currentMonth - 1, 1)
            cal.add(Calendar.MONTH, -offset)
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val (start, end) = getMonthRange(y, m, startDay)
            val amount = transactions
                .filter { it.date >= start && it.date < end && it.type == TransactionType.EXPENSE }
                .sumOf { it.amountMinor } / 100.0
            BarData(
                label = shortMonthName(m),
                amount = amount,
                isCurrent = (y == currentYear && m == currentMonth)
            )
        }
    }

    private fun buildDualLineData(
        transactions: List<Transaction>,
        currentYear: Int,
        currentMonth: Int,
        startDay: Int
    ): List<DualLinePoint> {
        return (11 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.set(currentYear, currentMonth - 1, 1)
            cal.add(Calendar.MONTH, -offset)
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val (start, end) = getMonthRange(y, m, startDay)
            val monthTxs = transactions.filter { it.date >= start && it.date < end }
            val incomeTotal = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } / 100.0
            val expenseTotal = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } / 100.0
            DualLinePoint(
                label = shortMonthName(m),
                income = incomeTotal,
                expense = expenseTotal
            )
        }
    }

    private fun buildCalendarSpend(expenses: List<Transaction>): Map<Int, Double> {
        val result = mutableMapOf<Int, Double>()
        expenses.forEach { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.date }
            val day = cal.get(Calendar.DAY_OF_MONTH)
            result[day] = (result[day] ?: 0.0) + tx.money.toMajorDouble()
        }
        return result
    }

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
}
