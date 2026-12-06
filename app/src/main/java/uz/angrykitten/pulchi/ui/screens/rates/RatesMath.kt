package uz.angrykitten.pulchi.ui.screens.rates

import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.data.fx.RateTable
import kotlin.math.roundToLong

/**
 * One line of the Exchange rates list.
 * [baseForOne]: how many base units 1 [symbol] buys ("1 USD = 12,650 UZS").
 * [oneForBase]: how many [symbol] units 1 base unit buys ("1 UZS = 0.0000791 USD").
 * Both are null when the table doesn't know one of the currencies.
 */
data class RateRow(
    val symbol: String,
    val code: String,
    val isBase: Boolean,
    val baseForOne: Double?,
    val oneForBase: Double?
)

/** Pure helpers behind the Exchange rates page (unit-tested, no Android). */
object RatesMath {

    /** ISO code for display ("$" → "USD"); unknown symbols are shown as-is. */
    fun code(symbol: String): String = FxCurrencies.isoFor(symbol) ?: symbol

    /** Base currency pinned first, then every other supported currency in registry order. */
    fun rows(table: RateTable, base: String, symbols: List<String> = FxCurrencies.supportedSymbols): List<RateRow> {
        val baseCode = code(base)
        val others = symbols.filter { code(it) != baseCode }
        return buildList {
            add(RateRow(base, baseCode, isBase = true, baseForOne = 1.0, oneForBase = 1.0))
            others.forEach { s ->
                add(RateRow(s, code(s), isBase = false, baseForOne = table.rate(s, base), oneForBase = table.rate(base, s)))
            }
        }
    }

    /**
     * Default converter amount before the user types: the smallest power of ten whose result
     * is at least 1 unit (1 USD → UZS stays 1; UZS → USD becomes 100,000 instead of "1 → $0.00").
     */
    fun sensibleAmount(rate: Double?): Long {
        if (rate == null || rate <= 0.0 || rate.isNaN() || rate.isInfinite()) return 1L
        var amount = 1L
        while (amount * rate < 1.0 && amount < 1_000_000_000L) amount *= 10
        return amount
    }

    /** "1 USD = 12,650 UZS", or null when the rate is unknown. */
    fun rateLine(from: String, value: Double?, to: String): String? =
        value?.takeIf { it > 0.0 && !it.isInfinite() }?.let { "1 ${code(from)} = ${FxFormat.rate(it)} ${code(to)}" }

    /**
     * Converts an amount in minor units (money is always stored ×100). Null when the rate is
     * unknown or the result would overflow a Long.
     */
    fun convertMinor(table: RateTable, minor: Long, from: String, to: String): Long? {
        val r = table.rate(from, to) ?: return null
        val result = minor * r
        if (result.isNaN() || result.isInfinite() || kotlin.math.abs(result) >= Long.MAX_VALUE / 2.0) return null
        return result.roundToLong()
    }
}
