package uz.angrykitten.pulchi.data.fx

import android.content.Context
import androidx.annotation.StringRes
import uz.angrykitten.pulchi.R
import java.util.Locale
import kotlin.math.roundToLong

/**
 * One supported currency. [symbol] is what wallets / prefs store ("$", "UZS", "€" …).
 *
 * [decimals] is DISPLAY precision only (UZS / KRW / JPY have no minor units in practice);
 * money is still stored as major × 100 for every currency (see domain/model/Money.kt).
 */
data class FxCurrency(
    val symbol: String,
    val iso: String,
    val decimals: Int,
    /** Position in pickers / lists (0 first). */
    val sortOrder: Int,
    /** Localized full name ("Uzbek som", "Узбекский сум", "O'zbek so'mi"). */
    @StringRes val nameRes: Int,
    /** Localized short word shown after amounts where a symbol reads poorly ("so'm", "сум"). */
    @StringRes val shortLabelRes: Int,
    /** English fallback for non-Android contexts (tests, logs). */
    val englishName: String,
    /** Formatted amounts put the symbol first ("$12.50") or after ("25,000 UZS"). */
    val prefixSymbol: Boolean = true
)

/**
 * THE currency registry. Everything about a supported currency (symbol, ISO code, names,
 * decimals, display order, bundled rate) lives here; UI code should migrate to these helpers
 * instead of keeping its own lists.
 */
object FxCurrencies {

    /** All supported currencies in display order: UZS, $, €, ₽, ₸, £, ₺, ₹, ₩, ¥. */
    val all: List<FxCurrency> = listOf(
        FxCurrency("UZS", "UZS", 0, 0, R.string.workers_ccy_name_uzs, R.string.workers_ccy_short_uzs, "Uzbek som", prefixSymbol = false),
        FxCurrency("$", "USD", 2, 1, R.string.workers_ccy_name_usd, R.string.workers_ccy_short_usd, "US dollar"),
        FxCurrency("€", "EUR", 2, 2, R.string.workers_ccy_name_eur, R.string.workers_ccy_short_eur, "Euro"),
        FxCurrency("₽", "RUB", 2, 3, R.string.workers_ccy_name_rub, R.string.workers_ccy_short_rub, "Russian ruble"),
        FxCurrency("₸", "KZT", 0, 4, R.string.workers_ccy_name_kzt, R.string.workers_ccy_short_kzt, "Kazakhstani tenge", prefixSymbol = false),
        FxCurrency("£", "GBP", 2, 5, R.string.workers_ccy_name_gbp, R.string.workers_ccy_short_gbp, "British pound"),
        FxCurrency("₺", "TRY", 2, 6, R.string.workers_ccy_name_try, R.string.workers_ccy_short_try, "Turkish lira"),
        FxCurrency("₹", "INR", 2, 7, R.string.workers_ccy_name_inr, R.string.workers_ccy_short_inr, "Indian rupee"),
        FxCurrency("₩", "KRW", 0, 8, R.string.workers_ccy_name_krw, R.string.workers_ccy_short_krw, "South Korean won"),
        FxCurrency("¥", "JPY", 0, 9, R.string.workers_ccy_name_jpy, R.string.workers_ccy_short_jpy, "Japanese yen")
    ).sortedBy { it.sortOrder }

    private val bySymbol: Map<String, FxCurrency> = all.associateBy { it.symbol }
    private val byIso: Map<String, FxCurrency> = all.associateBy { it.iso }

    /** Symbol → ISO 4217 code, in display order. */
    val symbolToIso: Map<String, String> = LinkedHashMap<String, String>().apply {
        all.forEach { put(it.symbol, it.iso) }
    }

    /** Every supported symbol, in display order. */
    val supportedSymbols: List<String> = all.map { it.symbol }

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

    /** When [bundledUsdRates] were compiled (1 Nov 2026 UTC); drives the FX sanity tolerance. */
    const val BUNDLED_AT_MS: Long = 1_793_491_200_000L

    /** Registry entry for a stored symbol or an ISO code ("$", "USD", "usd"), or null. */
    fun find(symbolOrIso: String): FxCurrency? {
        bySymbol[symbolOrIso]?.let { return it }
        val upper = symbolOrIso.trim().uppercase(Locale.ROOT)
        return bySymbol[upper] ?: byIso[upper]
    }

    /** ISO code for a stored symbol; accepts ISO codes as-is ("usd" → "USD"). */
    fun isoFor(symbol: String): String? {
        find(symbol)?.let { return it.iso }
        val upper = symbol.trim().uppercase(Locale.ROOT)
        return upper.takeIf { it.length == 3 && it.all { c -> c in 'A'..'Z' } }
    }

    /** The symbol wallets store for an ISO code ("USD" → "$"), or null when unsupported. */
    fun symbolForIso(iso: String): String? = byIso[iso.trim().uppercase(Locale.ROOT)]?.symbol

    /** Display decimals (0 for UZS / KZT / KRW / JPY, 2 otherwise; 2 for unknown currencies). */
    fun decimals(symbolOrIso: String): Int = find(symbolOrIso)?.decimals ?: 2

    /** Picker position; unknown currencies sort after all known ones. */
    fun sortOrder(symbolOrIso: String): Int = find(symbolOrIso)?.sortOrder ?: Int.MAX_VALUE

    /** Sorts arbitrary symbols by the registry order (unknown ones last, alphabetically). */
    fun sortSymbols(symbols: Collection<String>): List<String> =
        symbols.distinct().sortedWith(compareBy<String>({ sortOrder(it) }, { it }))

    /** Localized full name, falling back to the ISO code / input for unknown currencies. */
    fun displayName(context: Context, symbolOrIso: String): String =
        find(symbolOrIso)?.let { context.getString(it.nameRes) } ?: (isoFor(symbolOrIso) ?: symbolOrIso)

    /** Localized short label ("so'm" / "сум" for UZS, "$" for USD …). */
    fun shortLabel(context: Context, symbolOrIso: String): String =
        find(symbolOrIso)?.let { context.getString(it.shortLabelRes) } ?: symbolOrIso

    /** English name without a Context, for logs and tests. */
    fun englishName(symbolOrIso: String): String? = find(symbolOrIso)?.englishName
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
