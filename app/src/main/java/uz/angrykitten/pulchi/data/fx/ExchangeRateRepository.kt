package uz.angrykitten.pulchi.data.fx

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.di.ApplicationScope
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** Where the rate table stands, for "Updated 14:05" / offline hints in the UI. */
data class FxStatus(
    val fetchedAtMs: Long = 0L,
    val refreshing: Boolean = false,
    /** True when the last refresh attempt could not reach the network / API. */
    val lastAttemptFailed: Boolean = false
)

enum class FxRefreshResult { UPDATED, FRESH, OFFLINE, FAILED }

/**
 * Exchange rates that work offline forever: a bundled table ships with the app, the last
 * successful download is cached in DataStore, and a refresh is attempted only when a
 * network is present. Nothing here ever blocks the UI — reads are synchronous against the
 * in-memory table, network work runs on IO and fails silently.
 *
 * Wallets whose currency differs from the base currency get their `exchangeRateToBase`
 * kept in sync with the table after every refresh (and when the base currency changes),
 * unless the user typed a manual rate for that wallet (see [UserPreferences.fxManualWalletIds]).
 */
@Singleton
class ExchangeRateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: UserPreferences,
    private val walletDao: WalletDao,
    @ApplicationScope private val scope: CoroutineScope,
    private val walletAligner: WalletCurrencyAligner
) {
    private val _table = MutableStateFlow(RateTable.Bundled)
    val table: StateFlow<RateTable> = _table.asStateFlow()

    private val _status = MutableStateFlow(FxStatus())
    val status: StateFlow<FxStatus> = _status.asStateFlow()

    private val _online = MutableStateFlow(isOnline())
    /** Live connectivity, so the UI can say "Offline · saved rates from …". */
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val loaded = CompletableDeferred<Unit>()
    private val refreshMutex = Mutex()

    init {
        scope.launch {
            runCatching { prefs.fxRatesJson.first()?.let(::parseCache) }
                .getOrNull()
                ?.let { cached ->
                    _table.value = cached
                    _status.update { it.copy(fetchedAtMs = cached.fetchedAtMs) }
                }
            loaded.complete(Unit)
            watchConnectivity()
            syncWalletRates()
            // Empty wallets created in the wrong currency (e.g. the seeded "$" Cash wallet for a
            // UZS user) are moved to the base currency once; waits for the wallet to exist.
            scope.launch {
                walletAligner.runStartupFixOnce()
                syncWalletRates()
            }
            // Base currency changed → empty wallets follow it, and every auto wallet's rate
            // to base changes too.
            var previousBase: String? = null
            prefs.currencySymbol.distinctUntilChanged().collect { base ->
                val prev = previousBase
                previousBase = base
                if (prev != null) {
                    walletAligner.onBaseCurrencyChanged(prev, base)
                    syncWalletRates()
                }
            }
        }
    }

    fun rate(fromSymbol: String, toSymbol: String): Double? = _table.value.rate(fromSymbol, toSymbol)

    fun convert(minor: Long, fromSymbol: String, toSymbol: String): Long =
        _table.value.convert(minor, fromSymbol, toSymbol)

    fun isStale(now: Long = System.currentTimeMillis()): Boolean =
        _table.value.isBundled || now - _table.value.fetchedAtMs > STALE_AFTER_MS

    /** App-start hook: refresh only if the table is older than 12h and we're online. */
    suspend fun refreshIfStale(): FxRefreshResult {
        loaded.await()
        return if (isStale()) refresh() else FxRefreshResult.FRESH
    }

    /** Downloads a fresh table if a network is available. Never throws. */
    suspend fun refresh(): FxRefreshResult = refreshMutex.withLock {
        loaded.await()
        if (!isOnline()) {
            _status.update { it.copy(lastAttemptFailed = true) }
            return@withLock FxRefreshResult.OFFLINE
        }
        _status.update { it.copy(refreshing = true) }
        val fetched = withContext(Dispatchers.IO) { runCatching { download() }.getOrNull() }
        if (fetched == null) {
            _status.update { it.copy(refreshing = false, lastAttemptFailed = true) }
            return@withLock FxRefreshResult.FAILED
        }
        _table.value = fetched
        runCatching { prefs.setFxRatesJson(toCache(fetched)) }
        _status.value = FxStatus(fetchedAtMs = fetched.fetchedAtMs, refreshing = false, lastAttemptFailed = false)
        syncWalletRates()
        FxRefreshResult.UPDATED
    }

    /**
     * Pushes the current table into every auto-rated wallet. While only the bundled
     * (approximate) table is known, a wallet's existing rate is left alone unless it is the
     * meaningless default 1.0 on a foreign-currency wallet — so rates typed before this
     * feature existed survive until a real download replaces them.
     */
    suspend fun syncWalletRates() {
        runCatching {
            val bundled = _table.value.isBundled
            val base = prefs.currencySymbol.first()
            val manual = prefs.fxManualWalletIds.first()
            val wallets = walletDao.getAll().first()
            val changed = wallets.mapNotNull { w ->
                if (w.id in manual) return@mapNotNull null
                if (bundled && w.currency != base && w.exchangeRateToBase != 1.0) return@mapNotNull null
                val target = if (w.currency == base) 1.0 else rate(w.currency, base) ?: return@mapNotNull null
                if (abs(w.exchangeRateToBase - target) < 1e-9) null else w.copy(exchangeRateToBase = target)
            }
            if (changed.isNotEmpty()) walletDao.updateAll(changed)
        }
    }

    /** Tracks connectivity and, when the phone comes back online with old rates, refreshes them. */
    private fun watchConnectivity() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val nowOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    val wasOnline = _online.value
                    _online.value = nowOnline
                    if (nowOnline && !wasOnline) scope.launch { refreshIfStale() }
                }
                override fun onLost(network: Network) { _online.value = isOnline() }
            })
        }
    }

    private fun isOnline(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun download(): RateTable? {
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            if (root.optString("result") != "success") return null
            val ratesJson = root.optJSONObject("rates") ?: return null
            val rates = HashMap<String, Double>(ratesJson.length())
            ratesJson.keys().forEach { k ->
                val v = ratesJson.optDouble(k, Double.NaN)
                if (!v.isNaN() && v > 0.0) rates[k] = v
            }
            if (rates.isEmpty()) return null
            rates["USD"] = 1.0
            // Keep bundled values for anything the API dropped, so conversion never breaks.
            val merged = FxCurrencies.bundledUsdRates + rates
            return RateTable(merged, fetchedAtMs = System.currentTimeMillis())
        } finally {
            conn.disconnect()
        }
    }

    private fun toCache(t: RateTable): String = JSONObject().apply {
        put("fetchedAtMs", t.fetchedAtMs)
        put("rates", JSONObject().apply { t.usdRates.forEach { (k, v) -> put(k, v) } })
    }.toString()

    private fun parseCache(json: String): RateTable? {
        val root = JSONObject(json)
        val r = root.optJSONObject("rates") ?: return null
        val rates = HashMap<String, Double>()
        r.keys().forEach { k -> r.optDouble(k, Double.NaN).takeIf { !it.isNaN() && it > 0.0 }?.let { rates[k] = it } }
        if (rates.isEmpty()) return null
        return RateTable(FxCurrencies.bundledUsdRates + rates, root.optLong("fetchedAtMs", 0L))
    }

    companion object {
        const val ENDPOINT = "https://open.er-api.com/v6/latest/USD"
        const val STALE_AFTER_MS = 12L * 60 * 60 * 1000
    }
}
