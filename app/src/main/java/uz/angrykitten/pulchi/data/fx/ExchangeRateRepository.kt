package uz.angrykitten.pulchi.data.fx

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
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
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** Where the rate table stands, for "Updated 14:05" / offline hints in the UI. */
data class FxStatus(
    val fetchedAtMs: Long = 0L,
    val refreshing: Boolean = false,
    /** True when the last refresh attempt could not reach the network / API. */
    val lastAttemptFailed: Boolean = false,
    /** Provider of the current table (CBU when the official UZS rate is in use). */
    val source: FxSource = FxSource.BUNDLED,
    /** Publisher's rate date, "dd.MM.yyyy", or null for the bundled table. */
    val sourceDate: String? = null
) {
    /** "CBU · 05.12.2026" — non-localized; see [FxFormat.sourceLabel] for the localized one. */
    val sourceLabel: String
        get() = sourceDate?.let { "${source.shortName} · $it" } ?: source.shortName
}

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
                    _table.value = cached.table
                    _status.update {
                        it.copy(fetchedAtMs = cached.table.fetchedAtMs, source = cached.source, sourceDate = cached.sourceDate)
                    }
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

    /** The current table once the saved rates have been read (workers started cold use this). */
    suspend fun loadedTable(): RateTable {
        loaded.await()
        return _table.value
    }

    fun convert(minor: Long, fromSymbol: String, toSymbol: String): Long =
        _table.value.convert(minor, fromSymbol, toSymbol)

    fun isStale(now: Long = System.currentTimeMillis()): Boolean =
        _table.value.isBundled || now - _table.value.fetchedAtMs > STALE_AFTER_MS

    /** App-start hook: refresh only if the table is older than 12h and we're online. */
    suspend fun refreshIfStale(): FxRefreshResult {
        loaded.await()
        return if (isStale()) refresh() else FxRefreshResult.FRESH
    }

    /**
     * Downloads fresh rates if a network is available: CBU (official UZS) + open.er-api.com
     * (everything else), sanity-checked against the current table and merged. Never throws.
     */
    suspend fun refresh(): FxRefreshResult = refreshMutex.withLock {
        loaded.await()
        if (!isOnline()) {
            _status.update { it.copy(lastAttemptFailed = true) }
            return@withLock FxRefreshResult.OFFLINE
        }
        _status.update { it.copy(refreshing = true) }
        val reference = _table.value
        val fetched = try {
            withContext(Dispatchers.IO) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val cbu = FxRateSources.httpsGet(FxRateSources.CBU_ENDPOINT)
                        ?.let(FxRateSources::parseCbu)
                        ?.let { FxRateSources.sanitize(it, reference, now) }
                    val er = FxRateSources.httpsGet(FxRateSources.ER_API_ENDPOINT)
                        ?.let(FxRateSources::parseErApi)
                        ?.let { FxRateSources.sanitize(it, reference, now) }
                    FxRateSources.merge(er, cbu, reference)
                }.getOrNull()
            }
        } catch (e: CancellationException) {
            // e.g. FxRefreshWorker stopped when the network constraint is lost: don't leave the
            // UI showing "refreshing" forever.
            _status.update { it.copy(refreshing = false) }
            throw e
        }
        if (fetched == null) {
            _status.update { it.copy(refreshing = false, lastAttemptFailed = true) }
            return@withLock FxRefreshResult.FAILED
        }
        val table = RateTable(fetched.usdRates, fetchedAtMs = System.currentTimeMillis())
        _table.value = table
        runCatching { prefs.setFxRatesJson(toCache(table, fetched.source, fetched.sourceDate)) }
        _status.value = FxStatus(
            fetchedAtMs = table.fetchedAtMs,
            refreshing = false,
            lastAttemptFailed = false,
            source = fetched.source,
            sourceDate = fetched.sourceDate
        )
        syncWalletRatesLocked()
        FxRefreshResult.UPDATED
    }

    /**
     * Pushes the current table into every auto-rated wallet. While only the bundled
     * (approximate) table is known, a wallet's existing rate is left alone unless it is the
     * meaningless default 1.0 on a foreign-currency wallet — so rates typed before this
     * feature existed survive until a real download replaces them.
     *
     * Runs under the refresh mutex and writes ONLY the rate column, so it can never race a
     * refresh or clobber a concurrent edit of a wallet's name / balance / currency.
     */
    suspend fun syncWalletRates() = refreshMutex.withLock { syncWalletRatesLocked() }

    private suspend fun syncWalletRatesLocked() {
        runCatching {
            val bundled = _table.value.isBundled
            val base = prefs.currencySymbol.first()
            val manual = prefs.fxManualWalletIds.first()
            val wallets = walletDao.getAll().first()
            wallets.forEach { w ->
                if (w.id in manual) return@forEach
                if (bundled && w.currency != base && w.exchangeRateToBase != 1.0) return@forEach
                val target = if (w.currency == base) 1.0 else rate(w.currency, base) ?: return@forEach
                if (abs(w.exchangeRateToBase - target) >= 1e-9) walletDao.updateRate(w.id, target)
            }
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

    private fun toCache(t: RateTable, source: FxSource, sourceDate: String?): String = JSONObject().apply {
        put("fetchedAtMs", t.fetchedAtMs)
        put("source", source.name)
        sourceDate?.let { put("sourceDate", it) }
        put("rates", JSONObject().apply { t.usdRates.forEach { (k, v) -> put(k, v) } })
    }.toString()

    private class CachedRates(val table: RateTable, val source: FxSource, val sourceDate: String?)

    private fun parseCache(json: String): CachedRates? {
        val root = JSONObject(json)
        val r = root.optJSONObject("rates") ?: return null
        val rates = HashMap<String, Double>()
        r.keys().forEach { k -> r.optDouble(k, Double.NaN).takeIf { !it.isNaN() && it > 0.0 }?.let { rates[k] = it } }
        if (rates.isEmpty()) return null
        val source = FxSource.entries.firstOrNull { it.name == root.optString("source") } ?: FxSource.OPEN_ER_API
        val date = root.optString("sourceDate").takeIf { it.isNotEmpty() }
        return CachedRates(RateTable(FxCurrencies.bundledUsdRates + rates, root.optLong("fetchedAtMs", 0L)), source, date)
    }

    companion object {
        const val ENDPOINT = FxRateSources.ER_API_ENDPOINT
        const val STALE_AFTER_MS = 12L * 60 * 60 * 1000
    }
}
