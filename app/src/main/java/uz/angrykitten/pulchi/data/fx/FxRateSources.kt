package uz.angrykitten.pulchi.data.fx

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** Where the current rate table came from. [shortName] is the non-localized label part. */
enum class FxSource(val shortName: String) {
    BUNDLED("Bundled"),
    /** Central Bank of the Republic of Uzbekistan — official UZS rates. */
    CBU("CBU"),
    OPEN_ER_API("open.er-api.com")
}

/** A parsed download: units per 1 USD keyed by ISO code, plus the publisher's rate date. */
data class FetchedRates(
    val usdRates: Map<String, Double>,
    val source: FxSource,
    /** Rate date as published, "dd.MM.yyyy" (e.g. "05.12.2026"), or null if unknown. */
    val sourceDate: String?
)

/**
 * Pure (testable) parts of the exchange-rate download: endpoints, HTTPS fetch with a body cap,
 * parsers for both providers, the sanity filter and the merge. The repository wires them up.
 */
object FxRateSources {

    /** CBU: JSON array of {"Ccy":"USD","Rate":"12750.45","Nominal":"1","Date":"05.12.2026",…}. */
    const val CBU_ENDPOINT = "https://cbu.uz/uz/arkhiv-kursov-valyut/json/"
    const val ER_API_ENDPOINT = "https://open.er-api.com/v6/latest/USD"

    const val MAX_BODY_BYTES = 256 * 1024
    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 10_000

    /** A reference rate is "fresh" for 30 days; within that a new rate may move at most ±50%. */
    const val FRESH_REFERENCE_MS = 30L * 24 * 60 * 60 * 1000
    private const val NORMAL_MAX_DEVIATION = 0.5
    /** Old reference (e.g. a bundled table shipped months ago): accept up to 5× either way. */
    private const val OLD_REFERENCE_FACTOR = 5.0

    // ---------- Network ----------

    /**
     * GET over HTTPS only (no redirects, timeouts, body capped at [MAX_BODY_BYTES]).
     * Returns null on any failure. Must be called off the main thread.
     */
    fun httpsGet(url: String): String? = runCatching {
        val u = URL(url)
        if (!u.protocol.equals("https", ignoreCase = true)) return null
        val conn = u.openConnection() as? HttpsURLConnection ?: return null
        try {
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            if (conn.contentLengthLong > MAX_BODY_BYTES) return null
            conn.inputStream.use { readCapped(it, MAX_BODY_BYTES) }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** Reads the whole stream as UTF-8, or null if it is longer than [maxBytes]. */
    fun readCapped(input: InputStream, maxBytes: Int): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    // ---------- Parsers ----------

    /**
     * CBU publishes "UZS per [Nominal] units of Ccy". Converted to the app's USD-based shape:
     * UZS per USD = USD.Rate / USD.Nominal, and X per USD = (UZS per USD) / (UZS per 1 X).
     * Returns null unless the array has a valid USD entry.
     */
    fun parseCbu(body: String): FetchedRates? = runCatching {
        val arr = JSONArray(body)
        val uzsPerUnit = HashMap<String, Double>()
        var date: String? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ccy = o.optString("Ccy").trim().uppercase(Locale.ROOT)
            if (ccy.length != 3) continue
            val rate = o.optString("Rate").trim().replace(',', '.').toDoubleOrNull() ?: continue
            val nominal = o.optString("Nominal").trim().toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
            if (!(rate > 0.0) || rate.isInfinite()) continue
            uzsPerUnit[ccy] = rate / nominal
            if (ccy == "USD") date = o.optString("Date").trim().takeIf { it.isNotEmpty() }
        }
        val uzsPerUsd = uzsPerUnit["USD"] ?: return null
        val rates = HashMap<String, Double>()
        uzsPerUnit.forEach { (ccy, uzs) -> rates[ccy] = uzsPerUsd / uzs }
        rates["USD"] = 1.0
        rates["UZS"] = uzsPerUsd
        FetchedRates(rates, FxSource.CBU, date)
    }.getOrNull()

    /** open.er-api.com: {"result":"success","time_last_update_unix":…,"rates":{"UZS":12700.0,…}}. */
    fun parseErApi(body: String): FetchedRates? = runCatching {
        val root = JSONObject(body)
        if (root.optString("result") != "success") return null
        val ratesJson = root.optJSONObject("rates") ?: return null
        val rates = HashMap<String, Double>(ratesJson.length())
        ratesJson.keys().forEach { k ->
            val v = ratesJson.optDouble(k, Double.NaN)
            if (v > 0.0 && !v.isInfinite()) rates[k.uppercase(Locale.ROOT)] = v
        }
        if (rates.isEmpty()) return null
        rates["USD"] = 1.0
        val unix = root.optLong("time_last_update_unix", 0L)
        FetchedRates(rates, FxSource.OPEN_ER_API, if (unix > 0L) formatDate(unix * 1000L) else null)
    }.getOrNull()

    fun formatDate(ms: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date(ms))

    // ---------- Sanity + merge ----------

    /**
     * Drops rates that are implausible next to [reference] (the cached table, or the bundled
     * one before the first download). Normally a rate may differ by at most 50%; when the
     * reference is older than 30 days (bundled with an old build, or a cache from a phone that
     * stayed offline) it may differ up to 5× either way, so real devaluations still get in.
     * Currencies missing from the reference are accepted as-is.
     */
    fun sanitize(fresh: FetchedRates, reference: RateTable, nowMs: Long): FetchedRates {
        val refAt = if (reference.isBundled) FxCurrencies.BUNDLED_AT_MS else reference.fetchedAtMs
        val old = nowMs - refAt > FRESH_REFERENCE_MS
        val kept = fresh.usdRates.filter { (iso, v) ->
            if (!(v > 0.0) || v.isInfinite()) return@filter false
            val ref = reference.usdRates[iso]?.takeIf { it > 0.0 } ?: return@filter true
            val ratio = v / ref
            if (old) ratio in (1.0 / OLD_REFERENCE_FACTOR)..OLD_REFERENCE_FACTOR
            else kotlin.math.abs(ratio - 1.0) <= NORMAL_MAX_DEVIATION
        }
        return fresh.copy(usdRates = kept)
    }

    /**
     * Combines both providers into one USD-based table. open.er-api.com supplies every
     * currency; CBU is authoritative for UZS (and fills in everything if the global API
     * failed). Rejected / missing values fall back to [reference] (then the bundled table).
     * Returns null when neither provider delivered anything usable.
     */
    fun merge(erApi: FetchedRates?, cbu: FetchedRates?, reference: RateTable): FetchedRates? {
        val cbuHasUzs = cbu?.usdRates?.containsKey("UZS") == true
        val erUseful = erApi != null && erApi.usdRates.keys.any { it != "USD" }
        if (!cbuHasUzs && !erUseful) return null
        val rates = HashMap<String, Double>()
        rates += FxCurrencies.bundledUsdRates
        rates += reference.usdRates
        if (!erUseful && cbu != null) rates += cbu.usdRates
        if (erUseful) rates += erApi.usdRates
        if (cbuHasUzs) rates["UZS"] = cbu.usdRates.getValue("UZS")
        rates["USD"] = 1.0
        return if (cbuHasUzs) FetchedRates(rates, FxSource.CBU, cbu.sourceDate)
        else FetchedRates(rates, FxSource.OPEN_ER_API, erApi!!.sourceDate)
    }
}
