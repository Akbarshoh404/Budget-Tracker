package uz.angrykitten.pulchi.data.fx

import java.util.Locale
import kotlin.math.roundToLong

/** The currencies the app offers, keyed by the symbol stored on wallets and in prefs. */
object FxCurrencies {

    /** Symbol → ISO 4217 code. Keep in sync with PulchiCurrencyPicker. */
    val symbolToIso: Map<String, String> = linkedMapOf(
        "$" to "USD",
        "€" to "EUR",
        "£" to "GBP",
        "₸" to "KZT",
        "UZS" to "UZS",
        "₩" to "KRW",
        "¥" to "JPY",
        "₽" to "RUB",
        "₺" to "TRY",
        "₹" to "INR"
    )

    /** Every supported symbol, in display order. */
    val supportedSymbols: List<String> = symbolToIso.keys.toList()

    /**
     * Units of each currency per 1 USD, shipped with the app and used until the first
     * successful fetch. Rough late-2026 values — good enough for a preview, replaced as
     * soon as the device is online once.
     */
    val bundledUsdRates: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "KZT" to 500.0,
        "UZS" to 12_700.0,
        "KRW" to 1_390.0,
        "JPY" to 150.0,
        "RUB" to 92.0,
        "TRY" to 34.5,
        "INR" to 84.5
    )

    /** ISO code for a stored symbol; accepts ISO codes as-is ("usd" → "USD"). */
    fun isoFor(symbol: String): String? {
        symbolToIso[symbol]?.let { return it }
        val upper = symbol.trim().uppercase(Locale.ROOT)
        symbolToIso[upper]?.let { return it }
        return upper.takeIf { it.length == 3 && it.all { c -> c in 'A'..'Z' } }
    }
}

/**
 * A USD-based rate table: [usdRates] holds units of each ISO currency per 1 USD.
 * [fetchedAtMs] is 0 while only the bundled fallback is known.
 */
data class RateTable(
    val usdRates: Map<String, Double>,
    val fetchedAtMs: Long
) {
    val isBundled: Boolean get() = fetchedAtMs <= 0L

    /** How many [to] units one [from] unit buys, or null if either currency is unknown. */
    fun rate(fromSymbol: String, toSymbol: String): Double? {
        if (fromSymbol == toSymbol) return 1.0
        val fromIso = FxCurrencies.isoFor(fromSymbol) ?: return null
        val toIso = FxCurrencies.isoFor(toSymbol) ?: return null
        if (fromIso == toIso) return 1.0
        val f = usdRates[fromIso]?.takeIf { it > 0.0 } ?: return null
        val t = usdRates[toIso]?.takeIf { it > 0.0 } ?: return null
        return t / f
    }

    /**
     * Converts an amount in minor units. Money is always stored ×100 regardless of the
     * currency's display decimals, so the same factor applies to minor and major units.
     * Unknown currencies pass through unchanged.
     */
    fun convert(minor: Long, fromSymbol: String, toSymbol: String): Long {
        val r = rate(fromSymbol, toSymbol) ?: return minor
        return (minor * r).roundToLong()
    }

    companion object {
        val Bundled = RateTable(FxCurrencies.bundledUsdRates, fetchedAtMs = 0L)
    }
}
