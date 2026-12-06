package uz.angrykitten.pulchi.widget

import uz.angrykitten.pulchi.data.fx.FxCurrencies
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Pure (JVM-testable) formatting helpers shared by the Glance widgets. */
internal object WidgetFormat {

    /**
     * Glance can't auto-size text, so long amounts ("1 234 567 UZS") would be ellipsized.
     * Estimates a bold-digit glyph at ~0.6em and shrinks [maxSp] until [text] fits
     * [availableWidthDp] (never below [minSp]).
     */
    fun fitTextSp(text: String, maxSp: Float, availableWidthDp: Float, minSp: Float = 13f): Float {
        if (text.isEmpty() || availableWidthDp <= 0f) return maxSp
        val fitted = availableWidthDp / (text.length * GLYPH_EM)
        return max(minSp, min(maxSp, fitted))
    }

    private const val GLYPH_EM = 0.6f

    /**
     * Currencies the rates widget prefers, in order; the base currency itself is skipped.
     * UZS leads: with a USD base the som is the rate Pulchi users care about most (it used to
     * come 4th and fall off a 2-row widget).
     */
    val KEY_RATE_SYMBOLS: List<String> = listOf("UZS", "$", "€", "₽", "₸", "£")

    /** The first [count] key currencies that aren't [base] (compared by ISO, so "USD" == "$"). */
    fun pickRateSymbols(base: String, count: Int): List<String> {
        val baseIso = FxCurrencies.isoFor(base) ?: base.trim().uppercase(Locale.ROOT)
        return KEY_RATE_SYMBOLS
            .filter { (FxCurrencies.isoFor(it) ?: it) != baseIso }
            .take(count.coerceAtLeast(0))
    }

    /**
     * A rate scaled so it reads well: "1 $ = 12,700 UZS" but "10,000 UZS = 0.787 $" instead of
     * "1 UZS = 0.0000787 $". [units] is how many of the quoted currency the [value] buys.
     */
    data class RateQuote(val units: Long, val value: Double)

    fun quote(rate: Double): RateQuote {
        if (rate <= 0.0 || rate.isNaN() || rate.isInfinite()) return RateQuote(1, rate)
        var units = 1L
        while (rate * units < MIN_QUOTED && units < MAX_UNITS) units *= 10
        return RateQuote(units, rate * units)
    }

    // Scale until the value is at least 1: "100 ₽ = 1.21 $", not "10 ₽ = 0.12074206".
    private const val MIN_QUOTED = 1.0
    private const val MAX_UNITS = 1_000_000L

    /** Rate value with sensible precision: 12,700 · 82.82 · 1.21 · 0.787. */
    fun value(v: Double): String {
        val pattern = when {
            v >= 1_000 -> "#,##0"
            v >= 1 -> "#,##0.00"
            else -> "0.000"
        }
        return DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(v)
    }

    /** "1", "1,000", "10,000". */
    fun units(units: Long): String = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(units)

    /** What the rates widget's status line should say. */
    enum class RatesStatus { UPDATING, BUILT_IN, OFFLINE, UPDATED }

    fun ratesStatus(refreshing: Boolean, isBundled: Boolean, online: Boolean, lastAttemptFailed: Boolean): RatesStatus =
        when {
            refreshing -> RatesStatus.UPDATING
            isBundled -> RatesStatus.BUILT_IN
            !online || lastAttemptFailed -> RatesStatus.OFFLINE
            else -> RatesStatus.UPDATED
        }
}
