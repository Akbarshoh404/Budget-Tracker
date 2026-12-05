package uz.angrykitten.pulchi.ui.screens.search

import uz.angrykitten.pulchi.data.repository.DeletedTransactions
import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.local.WalletTypeSum
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionSearchKey
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import javax.inject.Inject

enum class SearchDateRange(@StringRes val labelRes: Int, val days: Int?) {
    ALL(R.string.main_range_all, null),
    DAYS_7(R.string.main_range_7d, 7),
    DAYS_30(R.string.main_range_30d, 30),
    DAYS_90(R.string.main_range_90d, 90)
}

data class SearchUiState(
    /** The (debounced) query the results are for — use [SearchViewModel.query] for the text field. */
    val query: String = "",
    /** The loaded page(s) of matches, newest first. */
    val results: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val savedSearches: List<SavedSearch> = emptyList(),
    val selectedType: TransactionType? = null,
    val selectedCategoryId: Long? = null,
    val selectedWalletId: Long? = null,
    val selectedDateRange: SearchDateRange = SearchDateRange.ALL,
    /** Drill-down payee filter (from Stats), removable. */
    val selectedPayee: String? = null,
    /** Drill-down date range [fromMs, toMs) (from Stats), removable. */
    val customFromMs: Long? = null,
    val customToMs: Long? = null,
    val currencySymbol: String = "$",
    val privacyMasked: Boolean = false,
    /** Each loaded result's amount in the base currency — use for day totals. */
    val baseAmountById: Map<Long, Long> = emptyMap(),
    /** Number of ALL matches (not just the loaded page). */
    val totalCount: Int = 0,
    /** Net (income − expense) of ALL matches in the base currency. */
    val netBaseMinor: Long = 0L,
    /** More matches exist beyond [results]; call [SearchViewModel.loadMore]. */
    val hasMore: Boolean = false
) {
    /** Base-currency amount of [tx] (falls back to the raw wallet amount). */
    fun baseMinor(tx: Transaction): Long = baseAmountById[tx.id] ?: tx.amountMinor

    val hasCustomRange: Boolean get() = customFromMs != null || customToMs != null
}

/** One page of matches + totals over every match. */
private data class SearchPage(
    val criteria: SearchCriteria,
    val rows: List<Transaction>,
    val baseById: Map<Long, Long>,
    val totalCount: Int,
    val netBaseMinor: Long,
    val hasMore: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val walletRepository: WalletRepository,
    private val prefs: UserPreferences,
    private val baseConverter: BaseCurrencyConverter,
    private val aggregates: TransactionAggregateRepository,
    @ApplicationContext private val appContext: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _query = MutableStateFlow("")
    /** What the user typed — bind the text field to this (results follow after a 250 ms pause). */
    val query: StateFlow<String> = _query.asStateFlow()
    private val _selectedType = MutableStateFlow<TransactionType?>(null)
    private val _selectedCategoryId = MutableStateFlow(savedStateHandle.longArg(ARG_CATEGORY_ID))
    private val _selectedWalletId = MutableStateFlow<Long?>(null)
    private val _selectedDateRange = MutableStateFlow(SearchDateRange.ALL)
    private val _payee = MutableStateFlow(savedStateHandle.get<String>(ARG_PAYEE)?.trim()?.takeIf { it.isNotEmpty() })
    private val _customRange = MutableStateFlow(
        savedStateHandle.longArg(ARG_FROM) to savedStateHandle.longArg(ARG_TO)
    )
    private val _limit = MutableStateFlow(PAGE_SIZE)

    private val debouncedQuery: Flow<String> = _query
        .debounce { if (it.isBlank()) 0L else QUERY_DEBOUNCE_MS }
        .distinctUntilChanged()

    private val criteriaFlow: Flow<SearchCriteria> = combine(
        combine(debouncedQuery, _selectedType, _selectedCategoryId, _selectedWalletId, _selectedDateRange) { q, type, catId, walletId, range ->
            SearchCriteria(q, type, catId, walletId, range)
        },
        _payee,
        _customRange
    ) { c, payee, (from, to) -> c.copy(payee = payee, fromMs = from, toMs = to) }
        .distinctUntilChanged()

    private val categoriesFlow = categoryTagRepository.getAllCategories()
    private val walletsFlow = walletRepository.getAllWallets()

    /** SQL filtering + LIMIT paging; only the loaded page is converted to the base currency. */
    private val pageFlow: Flow<SearchPage> = combine(criteriaFlow, _limit, categoriesFlow, walletsFlow) { c, limit, cats, wallets ->
        PageRequest(c, limit, cats, wallets)
    }.flatMapLatest { req ->
        // Labels are resolved at query time, so they follow the current app language.
        val sql = SearchSql.build(
            req.criteria, req.categories, req.wallets,
            categoryLabel = ::localizedCategoryName,
            walletLabel = ::localizedWalletName
        )
        if (sql == null) {
            flowOf(SearchPage(req.criteria, emptyList(), emptyMap(), 0, 0L, false))
        } else {
            // One extra row tells whether another page exists.
            combine(
                aggregates.observeRows(sql.page(req.limit + 1)),
                aggregates.observeSums(sql.summary()),
                baseConverter.snapshot
            ) { rows, sums, fx ->
                val page = rows.take(req.limit)
                SearchPage(
                    criteria = req.criteria,
                    rows = page,
                    baseById = page.associate { it.id to fx.baseMinor(it) },
                    totalCount = sums.sumOf { it.count },
                    netBaseMinor = searchNetBaseMinor(sums, fx),
                    hasMore = rows.size > req.limit
                )
            }
        }
    }

    val results: StateFlow<SearchUiState> = combine(
        pageFlow,
        combine(categoriesFlow, walletsFlow, categoryTagRepository.getAllTags(), transactionRepository.getSavedSearches()) { c, w, t, s ->
            SearchLookups(c, w, t, s)
        },
        prefs.currencySymbol,
        prefs.privacyModeEnabled
    ) { page, lookups, currency, privacy ->
        val c = page.criteria
        SearchUiState(
            query = c.query,
            results = page.rows,
            categories = lookups.categories,
            wallets = lookups.wallets,
            tags = lookups.tags,
            savedSearches = lookups.saved,
            selectedType = c.type,
            selectedCategoryId = c.categoryId,
            selectedWalletId = c.walletId,
            selectedDateRange = c.dateRange,
            selectedPayee = c.payee,
            customFromMs = c.fromMs,
            customToMs = c.toMs,
            currencySymbol = currency,
            privacyMasked = privacy,
            baseAmountById = page.baseById,
            totalCount = page.totalCount,
            netBaseMinor = page.netBaseMinor,
            hasMore = page.hasMore
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    /** Loads the next page (no-op when everything is loaded). */
    fun loadMore() {
        if (results.value.hasMore) _limit.value = results.value.results.size + PAGE_SIZE
    }

    private fun resetPaging() {
        _limit.value = PAGE_SIZE
    }

    fun setQuery(q: String) {
        _query.value = q
        resetPaging()
    }

    fun setTypeFilter(type: TransactionType?) {
        _selectedType.value = type
        resetPaging()
    }

    fun setCategoryFilter(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
        resetPaging()
    }

    fun setWalletFilter(walletId: Long?) {
        _selectedWalletId.value = walletId
        resetPaging()
    }

    fun setDateRange(range: SearchDateRange) {
        _selectedDateRange.value = range
        resetPaging()
    }

    fun clearPayeeFilter() {
        _payee.value = null
        resetPaging()
    }

    fun clearCustomRange() {
        _customRange.value = null to null
        resetPaging()
    }

    fun saveCurrentSearch() = viewModelScope.launch {
        val q = _query.value.trim()
        if (q.isBlank()) return@launch
        transactionRepository.saveSearch(SavedSearch(name = q, query = q))
    }

    fun deleteSavedSearch(search: SavedSearch) = viewModelScope.launch {
        transactionRepository.deleteSavedSearch(search)
    }

    fun clearFilters() {
        _query.value = ""
        _selectedType.value = null
        _selectedCategoryId.value = null
        _selectedWalletId.value = null
        _selectedDateRange.value = SearchDateRange.ALL
        _payee.value = null
        _customRange.value = null to null
        resetPaging()
    }

    /** Deletes with tags + receipts kept for Undo; pass the snapshot to [restoreDeleted]. */
    fun deleteTransaction(tx: Transaction, onDeleted: (DeletedTransactions) -> Unit) = viewModelScope.launch {
        onDeleted(transactionRepository.deleteUndoable(tx))
    }

    /** Undo for [deleteTransaction]: puts the row, its tags and its receipts back. */
    fun restoreDeleted(deleted: DeletedTransactions) = viewModelScope.launch {
        transactionRepository.restore(deleted)
    }

    /** The translated name a built-in category is shown with (see `displayName`), else null. */
    private fun localizedCategoryName(c: Category): String? =
        (if (c.isDefault) defaultNameRes(c.name) else null)?.let { runCatching { appContext.getString(it) }.getOrNull() }

    /** The translated name of the seeded "Cash" wallet (see `displayName`), else null. */
    private fun localizedWalletName(w: Wallet): String? =
        (if (w.name.equals("Cash", ignoreCase = true)) defaultNameRes(w.name) else null)
            ?.let { runCatching { appContext.getString(it) }.getOrNull() }

    private data class PageRequest(
        val criteria: SearchCriteria,
        val limit: Int,
        val categories: List<Category>,
        val wallets: List<Wallet>
    )

    private data class SearchLookups(
        val categories: List<Category>,
        val wallets: List<Wallet>,
        val tags: List<Tag>,
        val saved: List<SavedSearch>
    )

    private data class FilterParams(
        val query: String,
        val type: TransactionType?,
        val categoryId: Long?,
        val walletId: Long?,
        val dateRange: SearchDateRange
    )

    companion object {
        internal fun filterTransactions(
            transactions: List<Transaction>,
            query: String,
            type: TransactionType?,
            categoryId: Long?,
            walletId: Long?,
            dateRange: SearchDateRange,
            categoriesById: Map<Long, Category>,
            walletsById: Map<Long, Wallet>,
            nowMs: Long = System.currentTimeMillis()
        ): List<Transaction> {
            return filterTransactions(
                transactions,
                FilterParams(query, type, categoryId, walletId, dateRange),
                categoriesById,
                walletsById,
                nowMs
            )
        }

        private fun filterTransactions(
            transactions: List<Transaction>,
            params: FilterParams,
            categoriesById: Map<Long, Category>,
            walletsById: Map<Long, Wallet>,
            nowMs: Long = System.currentTimeMillis()
        ): List<Transaction> {
            val tokens = params.query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val minCutoffMs = params.dateRange.days?.let { days ->
                nowMs - days * 24L * 60L * 60L * 1000L
            }

            if (tokens.isEmpty() && params.type == null && params.categoryId == null &&
                params.walletId == null && minCutoffMs == null
            ) {
                return emptyList()
            }

            return transactions.filter { tx ->
                if (params.type != null && tx.type != params.type) return@filter false
                if (params.categoryId != null && tx.categoryId != params.categoryId) return@filter false
                if (params.walletId != null && tx.walletId != params.walletId) return@filter false
                if (minCutoffMs != null && tx.date < minCutoffMs) return@filter false

                tokens.all { token ->
                    when {
                        token.startsWith(">") || token.startsWith("<") -> {
                            val bound = SearchAmountToken.parseBound(token)
                            when {
                                bound == null -> true
                                bound.first -> tx.amountMinor > bound.second
                                else -> tx.amountMinor < bound.second
                            }
                        }
                        token.startsWith("#") -> {
                            val tagWord = TransactionSearchKey.normalize(token.drop(1))
                            tagWord.isBlank() || TransactionSearchKey.normalize(tx.note).contains(tagWord)
                        }
                        else -> {
                            val lower = TransactionSearchKey.normalize(token)
                            val catName = categoriesById[tx.categoryId]?.name?.let(TransactionSearchKey::normalize).orEmpty()
                            val walletName = tx.walletId?.let { walletsById[it]?.name?.let(TransactionSearchKey::normalize) }.orEmpty()
                            // "50,000" / "50000" / "12.5" / "12,5" also match the exact amount (SearchAmountToken).
                            val amountMatch = SearchAmountToken.parseMinor(token)?.let { tx.amountMinor == it } ?: false
                            amountMatch ||
                                TransactionSearchKey.normalize(tx.note).contains(lower) ||
                                TransactionSearchKey.normalize(tx.payee).contains(lower) ||
                                catName.contains(lower) ||
                                walletName.contains(lower)
                        }
                    }
                }
            }
        }
    }
}

/** Route args (agent "nav" declares them; -1 / null = not set). */
internal const val ARG_CATEGORY_ID = "categoryId"
internal const val ARG_PAYEE = "payee"
internal const val ARG_FROM = "from"
internal const val ARG_TO = "to"

internal const val PAGE_SIZE = 60
internal const val QUERY_DEBOUNCE_MS = 250L

/** A Long route arg, or null when absent / negative (nav uses -1 for "not set"). Tolerates String values (deep links). */
internal fun SavedStateHandle.longArg(key: String): Long? = when (val v = get<Any?>(key)) {
    is Long -> v
    is Int -> v.toLong()
    is String -> v.toLongOrNull()
    else -> null
}?.takeIf { it >= 0L }

/** Net (income − expense) of per-wallet sums, each wallet converted once. */
internal fun searchNetBaseMinor(sums: List<WalletTypeSum>, fx: CurrencySnapshot): Long =
    fx.sumBaseMinor(sums, TransactionType.INCOME) - fx.sumBaseMinor(sums, TransactionType.EXPENSE)
