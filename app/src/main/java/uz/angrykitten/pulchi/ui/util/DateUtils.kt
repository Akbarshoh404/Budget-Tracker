package uz.angrykitten.pulchi.ui.util

import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun getMonthRange(year: Int, month: Int, monthStartDay: Int): Pair<Long, Long> {
    // month is 1-based here
    val cal = Calendar.getInstance()
    // Cap startDay to actual days in this month to avoid auto-advancing (e.g. Feb 31 → Mar 3)
    cal.set(year, month - 1, 1, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val clampedStart = monthStartDay.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    cal.set(Calendar.DAY_OF_MONTH, clampedStart)
    val start = cal.timeInMillis

    cal.add(Calendar.MONTH, 1)
    val clampedEnd = monthStartDay.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    cal.set(Calendar.DAY_OF_MONTH, clampedEnd)
    val end = cal.timeInMillis
    return Pair(start, end)
}

fun formatCurrency(amount: Double, symbol: String): String {
    return MoneyFormatter.format(Money.fromMajor(amount), symbol)
}

fun formatMoney(money: Money, symbol: String): String = MoneyFormatter.format(money, symbol)

fun formatTransactionDate(epochMillis: Long): String {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val txDate = Calendar.getInstance().apply {
        timeInMillis = epochMillis
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    return when {
        txDate.timeInMillis == today.timeInMillis -> "Today"
        txDate.timeInMillis == yesterday.timeInMillis -> "Yesterday"
        // Use the normalized local-midnight time so timezone offsets don't bleed into neighbouring months
        else -> SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(txDate.timeInMillis))
    }
}

fun formatShortDate(epochMillis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))

fun daysElapsedInMonth(year: Int, month: Int, monthStartDay: Int): Int {
    val cal = Calendar.getInstance()
    val now = cal.timeInMillis
    cal.set(year, month - 1, 1, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val clamped = monthStartDay.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    cal.set(Calendar.DAY_OF_MONTH, clamped)
    val start = cal.timeInMillis
    return ((now - start) / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(1)
}

fun daysInMonth(year: Int, month: Int): Int {
    val cal = Calendar.getInstance()
    cal.set(year, month - 1, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun daysRemainingInCycle(
    year: Int,
    month: Int,
    monthStartDay: Int,
    nowMillis: Long = System.currentTimeMillis()
): Int {
    val (_, end) = getMonthRange(year, month, monthStartDay)
    val diffDays = ((end - nowMillis) / (1000L * 60 * 60 * 24)).toInt()
    return diffDays.coerceAtLeast(1)
}

fun currentYearMonth(): Pair<Int, Int> {
    val cal = Calendar.getInstance()
    return Pair(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

fun monthName(month: Int): String =
    SimpleDateFormat("MMMM", Locale.getDefault()).format(
        Calendar.getInstance().apply { set(Calendar.MONTH, month - 1) }.time
    )

fun shortMonthName(month: Int): String =
    SimpleDateFormat("MMM", Locale.getDefault()).format(
        Calendar.getInstance().apply { set(Calendar.MONTH, month - 1) }.time
    )

/** Convert a UTC-midnight epoch (from DatePickerDialog) to local-noon epoch.
 *  This prevents timezone drift from placing the chosen date in the wrong month. */
fun utcMidnightToLocalNoon(utcMs: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMs }
    return Calendar.getInstance().apply {
        set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            12, 0, 0
        )
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
