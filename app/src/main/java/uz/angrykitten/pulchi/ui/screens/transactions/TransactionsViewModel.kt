package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class SortOrder { NEWEST, OLDEST, HIGHEST, LOWEST }

/** A person in the loans book and where you stand with them. */
@Immutable
data class LoanBalance(
    val key: String,
    val name: String,
    /** Positive: they owe you. Negative: you owe them. */
    val netMinor: Long,
    val lastActivity: Long
)
enum class TypeFilter { ALL, INCOME, EXPENSE, TRANSFER }

@Immutable
data class SplitPartInput(
    val categoryId: Long,
    val amountMinor: Long
)

@Immutable
data class TransactionsUiState(
    val currencySymbol: String = "$",
    val privacyMasked: Boolean = false,
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val selectedWalletId: Long? = null,
    val selectedTagId: Long? = null,
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val monthlyIncomeMinor: Long = 0L,
    val monthlyExpensesMinor: Long = 0L,
    val selectedIds: Set<Long> = emptySet(),
    /** Each listed transaction's amount in the base currency — use for day/group totals. */
    val baseAmountById: Map<Long, Long> = emptyMap()
) {
    /** Base-currency amount of [tx] (falls back to the raw wallet amount). */
    fun baseMinor(tx: Transaction): Long = baseAmountById[tx.id] ?: tx.amountMinor
}

private data class FilterParams(
    val currency: String,
    val privacyMasked: Boolean,
    val startDay: Int,
    val year: Int,
    val month: Int,
    val typeFilter: TypeFilter,
    val sortOrder: SortOrder,
    val walletId: Long?
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val walletRepository: WalletRepository,
    private val prefs: UserPreferences,
    private val loanRepository: LoanRepository,
    private val goalsRepository: GoalsRepository,
    private val exchangeRates: ExchangeRateRepository,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    /** Current exchange-rate table (bundled → cached → live); recomposes previews when it updates. */
    val fxTable: StateFlow<RateTable> = exchangeRates.table
    val fxStatus: StateFlow<uz.angrykitten.pulchi.data.fx.FxStatus> = exchangeRates.status
    val fxOnline: StateFlow<Boolean> = exchangeRates.online

    /** Tab the add sheet opens on (Profile > Appearance): EXPENSE, INCOME, TRANSFER or LOAN. */
    val defaultEntryType: StateFlow<String> = prefs.defaultEntryType
        .stateIn(viewModelScope, SharingStarted.Eagerly, "EXPENSE")

    /** Everyone in the loans book with their current net balance (positive = they owe you). */
    val loanPeople: StateFlow<List<LoanBalance>> = combine(
        loanRepository.observeContacts(),
        goalsRepository.getAllDebts()
    ) { contacts, debts ->
        val byKey = debts.groupBy { loanPersonKey(it.name) }
        val names = LinkedHashMap<String, String>()
        contacts.forEach { names[it.nameKey] = it.name }
        byKey.forEach { (key, list) -> if (key !in names) names[key] = list.maxByOrNull { it.id }!!.name.trim() }
        names.map { (key, name) ->
            val list = byKey[key].orEmpty()
            val owedToMe = list.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.remainingAmountMinor }
            val iOwe = list.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.remainingAmountMinor }
            LoanBalance(key = key, name = name, netMinor = owedToMe - iOwe, lastActivity = list.maxOfOrNull { it.id } ?: 0L)
        }.sortedWith(compareByDescending<LoanBalance> { it.netMinor != 0L }.thenByDescending { it.lastActivity }.thenBy { it.name.lowercase() })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun recordLoan(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        dueDate: Long?,
        note: String,
        onDone: () -> Unit
    ) = viewModelScope.launch {
        loanRepository.recordLoan(personName.trim(), direction, amountMinor, date, dueDate, note.trim())
        onDone()
    }

    fun recordRepayment(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        note: String,
        onDone: () -> Unit
    ) = viewModelScope.launch {
        loanRepository.recordRepayment(personName.trim(), direction, amountMinor, date, note.trim())
        onDone()
    }

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    private val _selectedYear = MutableStateFlow(initYear)
    private val _selectedMonth = MutableStateFlow(initMonth)
    private val _typeFilter = MutableStateFlow(TypeFilter.ALL)
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _selectedWalletId = MutableStateFlow<Long?>(null)
    private val _selectedTagId = MutableStateFlow<Long?>(null)

    val _selectedIds = MutableStateFlow(emptySet<Long>())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds
    val isMultiSelectMode: Flow<Boolean> = _selectedIds.map { it.isNotEmpty() }

    val uiState: StateFlow<TransactionsUiState> = combine(
        combine(prefs.currencySymbol, prefs.privacyModeEnabled, prefs.monthStartDay) { c, p, d -> Triple(c, p, d) },
        combine(_selectedYear, _selectedMonth) { y, m -> Pair(y, m) },
        combine(_typeFilter, _sortOrder, _selectedWalletId) { f, s, w -> Triple(f, s, w) }
    ) { (currency, privacy, startDay), (year, month), (filter, sort, walletId) ->
        FilterParams(currency, privacy, startDay, year, month, filter, sort, walletId)
    }.flatMapLatest { params ->
        val (start, end) = getMonthRange(params.year, params.month, params.startDay)
        combine(
            transactionRepository.getByMonth(start, end),
            categoryTagRepository.getAllCategories(),
            walletRepository.getActiveWallets(),
            categoryTagRepository.getAllTags(),
            combine(_selectedIds, baseConverter.snapshot) { ids, fx -> ids to fx }
        ) { txList, cats, wallets, tags, (selectedIds, fx) ->
            val walletFiltered = if (params.walletId != null) {
                txList.filter { it.walletId == params.walletId || it.transferTargetWalletId == params.walletId }
            } else txList

            val filtered = when (params.typeFilter) {
                TypeFilter.ALL -> walletFiltered
                TypeFilter.INCOME -> walletFiltered.filter { it.type == TransactionType.INCOME }
                TypeFilter.EXPENSE -> walletFiltered.filter { it.type == TransactionType.EXPENSE }
                TypeFilter.TRANSFER -> walletFiltered.filter { it.type == TransactionType.TRANSFER }
            }
            val sorted = when (params.sortOrder) {
                SortOrder.NEWEST -> filtered.sortedByDescending { it.date }
                SortOrder.OLDEST -> filtered.sortedBy { it.date }
                SortOrder.HIGHEST -> filtered.sortedByDescending { fx.baseMinor(it) }
                SortOrder.LOWEST -> filtered.sortedBy { fx.baseMinor(it) }
            }
            // Month summary is in the base currency; rows keep their wallet-currency amounts.
            val income = walletFiltered.filter { it.type == TransactionType.INCOME }.sumOf { fx.baseMinor(it) }
            val expenses = walletFiltered.filter { it.type == TransactionType.EXPENSE }.sumOf { fx.baseMinor(it) }
            TransactionsUiState(
                currencySymbol = params.currency,
                privacyMasked = params.privacyMasked,
                selectedYear = params.year,
                selectedMonth = params.month,
                typeFilter = params.typeFilter,
                sortOrder = params.sortOrder,
                selectedWalletId = params.walletId,
                selectedTagId = _selectedTagId.value,
                transactions = sorted,
                categories = cats,
                wallets = wallets,
                tags = tags,
                monthlyIncomeMinor = income,
                monthlyExpensesMinor = expenses,
                selectedIds = selectedIds,
                baseAmountById = sorted.associate { it.id to fx.baseMinor(it) }
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TransactionsUiState(selectedYear = initYear, selectedMonth = initMonth)
    )

    val templates: StateFlow<List<TransactionTemplate>> = transactionRepository.getAllTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun prevMonth() {
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 1) { _selectedMonth.value = 12; _selectedYear.value = y - 1 }
        else _selectedMonth.value = m - 1
    }

    fun nextMonth() {
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 12) { _selectedMonth.value = 1; _selectedYear.value = y + 1 }
        else _selectedMonth.value = m + 1
    }

    fun setTypeFilter(filter: TypeFilter) { _typeFilter.value = filter }
    fun setSortOrder(sort: SortOrder) { _sortOrder.value = sort }
    fun setWalletFilter(walletId: Long?) { _selectedWalletId.value = walletId }

    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.toMutableSet().apply {
            if (contains(id)) remove(id) else add(id)
        }
    }

    fun enterMultiSelect(id: Long) { _selectedIds.value = setOf(id) }
    fun clearSelection() { _selectedIds.value = emptySet() }

    fun deleteSelected(onDone: () -> Unit) {
        val ids = _selectedIds.value.toList()
        viewModelScope.launch {
            transactionRepository.deleteByIds(ids)
            clearSelection()
            onDone()
        }
    }

    fun deleteTransaction(tx: Transaction, onDone: () -> Unit) {
        viewModelScope.launch { transactionRepository.delete(tx); onDone() }
    }

    fun restoreTransaction(tx: Transaction) {
        viewModelScope.launch { transactionRepository.insert(tx) }
    }

    fun duplicateTransaction(tx: Transaction, onDone: () -> Unit) {
        viewModelScope.launch {
            transactionRepository.insert(
                tx.copy(
                    id = 0L,
                    date = System.currentTimeMillis(),
                    createdAt = System.currentTimeMillis()
                )
            )
            onDone()
        }
    }

    suspend fun getTransactionById(id: Long): Transaction? = transactionRepository.getById(id)

    fun getTagsForTransaction(transactionId: Long): Flow<List<Tag>> =
        categoryTagRepository.getTagsForTransaction(transactionId)

    fun addCategory(category: Category) {
        viewModelScope.launch { categoryTagRepository.insertCategory(category) }
    }

    fun addTag(name: String, colorHex: String = "#8B78FF") {
        viewModelScope.launch {
            if (name.isNotBlank()) categoryTagRepository.insertTag(Tag(name = name.trim(), colorHex = colorHex))
        }
    }

    fun saveTransaction(
        tx: Transaction,
        tagIds: List<Long> = emptyList(),
        splits: List<SplitPartInput> = emptyList()
    ) {
        viewModelScope.launch {
            if (splits.size >= 2) {
                val groupId = UUID.randomUUID().toString()
                val parentId = transactionRepository.insert(tx.copy(splitGroupId = groupId))
                categoryTagRepository.setTagsForTransaction(parentId, tagIds)
                splits.forEach { part ->
                    transactionRepository.insert(
                        tx.copy(
                            id = 0L,
                            amountMinor = part.amountMinor,
                            categoryId = part.categoryId,
                            splitGroupId = groupId,
                            parentId = parentId,
                            // The typed original belongs to the parent only.
                            originalAmountMinor = null,
                            originalCurrency = null
                        )
                    )
                }
            } else {
                val insertedId = transactionRepository.insert(tx)
                if (tagIds.isNotEmpty()) {
                    categoryTagRepository.setTagsForTransaction(insertedId, tagIds)
                }
            }
        }
    }

    fun updateTransaction(tx: Transaction, tagIds: List<Long> = emptyList()) {
        viewModelScope.launch {
            transactionRepository.update(tx)
            categoryTagRepository.setTagsForTransaction(tx.id, tagIds)
        }
    }

    fun saveTemplate(template: TransactionTemplate) {
        viewModelScope.launch { transactionRepository.insertTemplate(template) }
    }

    fun deleteTemplate(template: TransactionTemplate) {
        viewModelScope.launch { transactionRepository.deleteTemplate(template) }
    }

    fun rankCategories(categories: List<Category>, noteOrPayee: String, type: TransactionType): List<Category> {
        val filtered = categories.filter { it.type == type }
        val q = noteOrPayee.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return filtered

        val keywordHints = mapOf(
            "coffee" to "Food",
            "cafe" to "Food",
            "lunch" to "Food",
            "dinner" to "Food",
            "uber" to "Transport",
            "taxi" to "Transport",
            "metro" to "Transport",
            "bus" to "Transport",
            "rent" to "Bills",
            "electric" to "Bills",
            "internet" to "Bills",
            "gym" to "Fitness",
            "pharmacy" to "Health",
            "doctor" to "Health",
            "flight" to "Travel",
            "hotel" to "Travel",
            "salary" to "Salary"
        )
        val matchedCategoryName = keywordHints.entries.firstOrNull { q.contains(it.key) }?.value
        return filtered.sortedByDescending { cat ->
            when {
                cat.name.equals(matchedCategoryName, ignoreCase = true) -> 2
                cat.name.lowercase(Locale.ROOT).contains(q) -> 1
                else -> 0
            }
        }
    }
}
