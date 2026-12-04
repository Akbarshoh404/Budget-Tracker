package uz.angrykitten.pulchi.ui.screens.analytics

import androidx.compose.runtime.Immutable
import java.util.Calendar

/** What the Stats page is looking at: the period kind plus its anchor. */
@Immutable
data class PeriodSelection(
    val period: AnalyticsPeriod,
    val year: Int,
    /** 1-based month. For WEEK it tracks the month the week mostly falls in. */
    val month: Int,
    /** Local midnight of the first day of the selected week (locale's first weekday). */
    val weekStart: Long
)

/** Local midnight of the first day (per locale) of the week containing [ms]. */
fun startOfWeek(ms: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val back = (cal.get(Calendar.DAY_OF_WEEK) - cal.firstDayOfWeek + 7) % 7
    cal.add(Calendar.DAY_OF_YEAR, -back)
    return cal.timeInMillis
}

/** [weekStart] shifted by [weeks] whole weeks (DST-safe). */
fun addWeeks(weekStart: Long, weeks: Int): Long =
    Calendar.getInstance().apply { timeInMillis = weekStart; add(Calendar.WEEK_OF_YEAR, weeks) }.timeInMillis

/** Year/month (1-based) a week "belongs" to: the month of its 4th day (ISO-style). */
fun weekYearMonth(weekStart: Long): Pair<Int, Int> {
    val cal = Calendar.getInstance().apply { timeInMillis = weekStart; add(Calendar.DAY_OF_YEAR, 3) }
    return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH) + 1
}

/** Year/month (1-based) whose budget cycle (starting on [startDay]) contains [ms]. */
fun cycleYearMonth(ms: Long, startDay: Int): Pair<Int, Int> {
    val cal = Calendar.getInstance().apply { timeInMillis = ms }
    val clamped = startDay.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    if (cal.get(Calendar.DAY_OF_MONTH) < clamped) cal.add(Calendar.MONTH, -1)
    return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH) + 1
}

/** Local noon of the last day of [year]/[month] (1-based). */
fun lastDayOfMonthMs(year: Int, month: Int): Long =
    Calendar.getInstance().apply {
        clear()
        set(year, month - 1, 1, 12, 0, 0)
        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
    }.timeInMillis

/** The selection [delta] periods away from [s]. */
fun PeriodSelection.stepped(delta: Int): PeriodSelection = when (period) {
    AnalyticsPeriod.WEEK -> {
        val ws = addWeeks(weekStart, delta)
        val (y, m) = weekYearMonth(ws)
        copy(year = y, month = m, weekStart = ws)
    }
    AnalyticsPeriod.YEAR -> {
        val y = year + delta
        val now = Calendar.getInstance()
        val cy = now.get(Calendar.YEAR)
        // Keep the month inside the year: today's month for this year, Dec for past ones.
        val m = when {
            y == cy -> now.get(Calendar.MONTH) + 1
            y < cy -> 12
            else -> 1
        }
        copy(year = y, month = m)
    }
    else -> {
        val cal = Calendar.getInstance().apply { clear(); set(year, month - 1, 1); add(Calendar.MONTH, delta) }
        copy(year = cal.get(Calendar.YEAR), month = cal.get(Calendar.MONTH) + 1)
    }
}

/** Switches the period kind while keeping the user roughly at the same point in time. */
fun PeriodSelection.withPeriod(newPeriod: AnalyticsPeriod, nowMs: Long = System.currentTimeMillis()): PeriodSelection {
    if (newPeriod == period) return this
    if (newPeriod != AnalyticsPeriod.WEEK) return copy(period = newPeriod)
    val now = Calendar.getInstance().apply { timeInMillis = nowMs }
    val nowKey = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)
    val selKey = year * 12 + (month - 1)
    // Current (or future) month → this week; past month → that month's last week.
    val anchor = if (selKey >= nowKey) nowMs else lastDayOfMonthMs(year, month)
    val ws = startOfWeek(anchor)
    val (y, m) = weekYearMonth(ws)
    return copy(period = newPeriod, year = y, month = m, weekStart = ws)
}

/** The selection for "now" in the current period kind. */
fun PeriodSelection.current(startDay: Int, nowMs: Long = System.currentTimeMillis()): PeriodSelection {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val cy = cal.get(Calendar.YEAR); val cm = cal.get(Calendar.MONTH) + 1
    return when (period) {
        AnalyticsPeriod.WEEK -> startOfWeek(nowMs).let { ws -> weekYearMonth(ws).let { (y, m) -> copy(year = y, month = m, weekStart = ws) } }
        AnalyticsPeriod.CYCLE -> cycleYearMonth(nowMs, startDay).let { (y, m) -> copy(year = y, month = m) }
        else -> copy(year = cy, month = cm)
    }
}
