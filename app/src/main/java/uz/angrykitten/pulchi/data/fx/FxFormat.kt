package uz.angrykitten.pulchi.data.fx

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Display helpers for exchange rates. */
object FxFormat {

    /** "12,700", "1.08", "0.0000787" — enough precision for any magnitude, commas for thousands. */
    fun rate(value: Double): String {
        val pattern = when {
            value >= 100.0 -> "#,##0.##"
            value >= 1.0 -> "#,##0.####"
            else -> "0.########"
        }
        return DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(value)
    }

    /** Plain editable form of a rate ("12700", "0.0000787"), never scientific notation. */
    fun rateInput(value: Double): String =
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    /** "14:05" today, "3 Dec, 14:05" otherwise (respects the locale's 12/24h skeleton). */
    fun fetchedAt(millis: Long, locale: Locale = Locale.getDefault()): String {
        val then = Calendar.getInstance().apply { timeInMillis = millis }
        val now = Calendar.getInstance()
        val sameDay = then.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            then.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        val skeleton = if (sameDay) "jmm" else "dMMMjmm"
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
        return SimpleDateFormat(pattern, locale).format(Date(millis))
    }
}
