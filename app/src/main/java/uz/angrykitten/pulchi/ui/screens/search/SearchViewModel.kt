package uz.angrykitten.pulchi.ui.screens.search

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject

enum class SearchDateRange(@StringRes val labelRes: Int, val days: Int?) {
    ALL(R.string.main_range_all, null),
    DAYS_7(R.string.main_range_7d, 7),
    DAYS_30(R.string.main_range_30d, 30),
    DAYS_90(R.string.main_range_90d, 90)
}

data class SearchUiState(
    val query: String = "",
    val results: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val savedSearches: List<SavedSearch> = emptyList(),
    val selectedType: TransactionType? = null,
    val selectedCategoryId: Long? = null,
    val selectedWalletId: Long? = null,
    val selectedDateRange: SearchDateRange = SearchDateRange.ALL,
    val currencySymbol: String = "$",
    val privacyMasked: Boolean = false,
    /** Each result's amount in the base currency — use for summary/day totals. */
    val baseAmountById: Map<Long, Long> = emptyMap()
) {
    /** Base-currency amount of [tx] (falls back to the raw wallet amount). */
    fun baseMinor(tx: Transaction): Long = baseAmountById[tx.id] ?: tx.amountMinor
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val walletRepository: WalletRepository,
    private val prefs: UserPreferences,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _selectedType = MutableStateFlow<TransactionType?>(null)
    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    private val _selectedWalletId = MutableStateFlow<Long?>(null)
    private val _selectedDateRange = MutableStateFlow(SearchDateRange.ALL)

    private val filterFlow = combine(
        _query,
        _selectedType,
        _selectedCategoryId,
        _selectedWalletId,
        _selectedDateRange
    ) { q, type, catId, walletId, dateRange ->
        FilterParams(q, type, catId, walletId, dateRange)
    }

    val results: StateFlow<SearchUiState> = combine(
        filterFlow,
        transactionRepository.getAll(),
        categoryTagRepository.getAllCategories(),
        walletRepository.getAllWallets(),
        categoryTagRepository.getAllTags(),
        transactionRepository.getSavedSearches(),
        prefs.currencySymbol,
        prefs.privacyModeEnabled,
        baseConverter.snapshot
    ) { values ->
        val params = values[0] as FilterParams
        @Suppress("UNCHECKED_CAST")
        val allTx = values[1] as List<Transaction>
        @Suppress("UNCHECKED_CAST")
        val cats = values[2] as List<Category>
        @Suppress("UNCHECKED_CAST")
        val wallets = values[3] as List<Wallet>
        @Suppress("UNCHECKED_CAST")
        val tags = values[4] as List<Tag>
        @Suppress("UNCHECKED_CAST")
        val saved = values[5] as List<SavedSearch>
        val currency = values[6] as String
        val privacy = values[7] as Boolean
        val fx = values[8] as CurrencySnapshot

        val catMap = cats.associateBy { it.id }
        val walletMap = wallets.associateBy { it.id }
        val filtered = filterTransactions(allTx, params, catMap, walletMap)

        SearchUiState(
            query = params.query,
            results = filtered,
            categories = cats,
            wallets = wallets,
            tags = tags,
            savedSearches = saved,
            selectedType = params.type,
            selectedCategoryId = params.categoryId,
            selectedWalletId = params.walletId,
            selectedDateRange = params.dateRange,
            currencySymbol = currency,
            privacyMasked = privacy,
            baseAmountById = filtered.associate { it.id to fx.baseMinor(it) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun setQuery(q: String) {
        _query.value = q
    }

    fun setTypeFilter(type: TransactionType?) {
        _selectedType.value = type
    }

    fun setCategoryFilter(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
    }

    fun setWalletFilter(walletId: Long?) {
        _selectedWalletId.value = walletId
    }

    fun setDateRange(range: SearchDateRange) {
        _selectedDateRange.value = range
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
    }

    fun deleteTransaction(tx: Transaction, onDeleted: () -> Unit) = viewModelScope.launch {
        transactionRepository.delete(tx)
        onDeleted()
    }

    fun restoreTransaction(tx: Transaction) = viewModelScope.launch {
        transactionRepository.insert(tx)
    }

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
                        token.startsWith(">") -> {
                            val threshold = token.drop(1).replace(",", ".").toDoubleOrNull()
                            threshold == null || tx.amountMinor > Money.fromMajor(threshold).minorUnits
                        }
                        token.startsWith("<") -> {
                            val threshold = token.drop(1).replace(",", ".").toDoubleOrNull()
                            threshold == null || tx.amountMinor < Money.fromMajor(threshold).minorUnits
                        }
                        token.startsWith("#") -> {
                            val tagWord = token.drop(1).lowercase()
                            tagWord.isBlank() || tx.note.lowercase().contains(tagWord)
                        }
                        else -> {
                            val lower = token.lowercase()
                            val catName = categoriesById[tx.categoryId]?.name?.lowercase().orEmpty()
                            val walletName = tx.walletId?.let { walletsById[it]?.name?.lowercase() }.orEmpty()
                            // "50,000" / "50000" / "12.5" also match the exact amount.
                            val amountMatch = token.replace(",", "").toDoubleOrNull()?.let { major ->
                                tx.amountMinor == Money.fromMajor(major).minorUnits
                            } ?: false
                            amountMatch ||
                                tx.note.lowercase().contains(lower) ||
                                tx.payee.lowercase().contains(lower) ||
                                catName.contains(lower) ||
                                walletName.contains(lower)
                        }
                    }
                }
            }
        }
    }
}
