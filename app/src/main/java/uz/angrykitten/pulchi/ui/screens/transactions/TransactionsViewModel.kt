package uz.angrykitten.pulchi.ui.screens.transactions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.EntryTypeDefaults
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.DeletedTransactions
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.screens.transactions.entry.CategoryRanker
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntrySavePlan
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemory
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemoryBuilder
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.UUID
import javax.inject.Inject

enum class SortOrder { NEWEST, OLDEST, HIGHEST, LOWEST }

/** A person in the loans book and where you stand with them. */
@Immutable
data class LoanBalance(
    val key: String,
    val name: String,
    /** Positive: they owe you. Negative: you owe them. In the base currency. */
    val netMinor: Long,
    val lastActivity: Long,
    /** Net per loan currency (legacy loans count as the base currency), same sign rule. */
    val netByCurrency: Map<String, Long> = emptyMap()
) {
    /** Net in [currency] only (what a repayment in that currency pays down). */
    fun netIn(currency: String): Long = netByCurrency[currency] ?: 0L
}

enum class TypeFilter { ALL, INCOME, EXPENSE, TRANSFER }

/**
 * What a save from the add sheet did, for the "Saved · Undo / Edit" toast.
 * [undo] reverts exactly that save (null when it can't be undone).
 */
@Immutable
data class EntrySaved(
    val kind: Kind,
    /** Transactions created / updated (empty for loans). */
    val transactionIds: List<Long>,
    /** The sheet stays open for another entry ("Save & add another"). */
    val addAnother: Boolean,
    val undo: (() -> Unit)?
) {
    enum class Kind { CREATED, UPDATED, SPLIT, LOAN, REPAYMENT }

    /** Transaction to open for "Edit" (single created / updated transaction), else null. */
    val editTransactionId: Long?
        get() = transactionIds.singleOrNull()?.takeIf { kind == Kind.CREATED || kind == Kind.UPDATED }
}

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
    private val baseConverter: BaseCurrencyConverter,
    private val transactionDao: TransactionDao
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
        goalsRepository.getAllDebts(),
        baseConverter.snapshot
    ) { contacts, debts, fx ->
        val byKey = debts.groupBy { loanPersonKey(it.name) }
        val names = LinkedHashMap<String, String>()
        contacts.forEach { names[it.nameKey] = it.name }
        byKey.forEach { (key, list) -> if (key !in names) names[key] = list.maxByOrNull { it.id }!!.name.trim() }
        names.map { (key, name) ->
            val list = byKey[key].orEmpty()
            val byCurrency = list.groupBy { it.currency ?: fx.baseCurrency }.mapValues { (_, ds) ->
                ds.sumOf { if (it.direction == DebtDirection.OWED_TO_ME) it.remainingAmountMinor else -it.remainingAmountMinor }
            }
            LoanBalance(
                key = key,
                name = name,
                netMinor = byCurrency.entries.sumOf { (cur, minor) -> fx.currencyToBaseMinor(minor, cur) },
                lastActivity = list.maxOfOrNull { it.id } ?: 0L,
                netByCurrency = byCurrency.filterValues { it != 0L }
            )
        }.sortedWith(compareByDescending<LoanBalance> { it.netMinor != 0L }.thenByDescending { it.lastActivity }.thenBy { it.name.lowercase() })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ───────────── Add-sheet smart defaults ─────────────

    /** Remembered payees / names (most used first), for suggestions and category guesses. */
    val payeeMemory: StateFlow<List<PayeeMemory>> = transactionDao.observePayeeHistory(PAYEE_HISTORY_LIMIT)
        .map { rows ->
            PayeeMemoryBuilder.build(rows)
                .sortedWith(compareByDescending<PayeeMemory> { it.uses }.thenByDescending { it.lastDate })
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** How often each category is used, per type (orders the category chips). */
    val categoryUsage: StateFlow<Map<TransactionType, Map<Long, Int>>> = transactionDao.observeCategoryUsage()
        .map { rows -> rows.groupBy { it.type }.mapValues { (_, r) -> r.associate { it.categoryId to it.uses } } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** The last entered (non-split) transaction of each type, for the "Repeat last" chip. */
    val lastByType: StateFlow<Map<TransactionType, Transaction>> = transactionDao.observeLastPerType()
        .map { list -> list.associateBy { it.type } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Remembered wallet / entry currency per entry type (read once when the sheet opens). */
    suspend fun loadEntryDefaults(): Map<String, EntryTypeDefaults> =
        runCatching { prefs.entryTypeDefaults.first() }.getOrDefault(emptyMap())

    /** Category chips for the add sheet: most used first (computed once per open / type). */
    fun orderCategories(categories: List<Category>, type: TransactionType): List<Category> =
        CategoryRanker.order(categories, type, categoryUsage.value[type].orEmpty())

    /**
     * Executes a save built by the add sheet's form, remembers [defaults] for its entry type and
     * reports what happened (with Undo) through [onResult].
     */
    fun saveEntry(
        plan: EntrySavePlan,
        defaults: Pair<String, EntryTypeDefaults>?,
        addAnother: Boolean,
        onError: () -> Unit = {},
        onResult: (EntrySaved) -> Unit
    ) {
        viewModelScope.launch {
            defaults?.let { (type, d) -> runCatching { prefs.setEntryTypeDefaults(type, d.walletId, d.currency) } }
            // A failed write (disk full, constraint error) must not crash the app or leave the
            // sheet stuck on "saving"; the form keeps its input so the user can retry.
            val result = try { when (plan) {
                is EntrySavePlan.Insert -> {
                    val id = transactionRepository.insert(plan.tx)
                    if (plan.tagIds.isNotEmpty()) categoryTagRepository.setTagsForTransaction(id, plan.tagIds)
                    EntrySaved(EntrySaved.Kind.CREATED, listOf(id), addAnother) {
                        viewModelScope.launch { transactionRepository.deleteByIdsUndoable(listOf(id)) }
                    }
                }
                is EntrySavePlan.InsertSplit -> {
                    // No parent row: each part is an ordinary transaction sharing splitGroupId.
                    val groupId = UUID.randomUUID().toString()
                    val ids = transactionRepository.insertSplitGroup(groupId, plan.parts, plan.tagIds)
                    EntrySaved(EntrySaved.Kind.SPLIT, ids, addAnother) {
                        viewModelScope.launch { transactionRepository.deleteSplitGroup(groupId) }
                    }
                }
                is EntrySavePlan.Update -> {
                    transactionRepository.update(plan.tx)
                    categoryTagRepository.setTagsForTransaction(plan.tx.id, plan.tagIds)
                    EntrySaved(EntrySaved.Kind.UPDATED, listOf(plan.tx.id), addAnother) {
                        viewModelScope.launch {
                            transactionRepository.update(plan.previous)
                            categoryTagRepository.setTagsForTransaction(plan.previous.id, plan.previousTagIds)
                        }
                    }
                }
                is EntrySavePlan.Loan -> {
                    val debtId = loanRepository.recordLoan(
                        plan.person, plan.direction, plan.amountMinor, plan.date, plan.dueDate, plan.note,
                        currency = plan.currency, walletId = plan.walletId
                    )
                    EntrySaved(EntrySaved.Kind.LOAN, emptyList(), addAnother) {
                        viewModelScope.launch {
                            goalsRepository.getDebtById(debtId)?.let { loanRepository.deleteDebtUndoable(it) }
                        }
                    }
                }
                is EntrySavePlan.Repayment -> {
                    val before = loanRepository.observeEvents().first().maxOfOrNull { it.id } ?: 0L
                    val applied = loanRepository.recordRepayment(
                        plan.person, plan.direction, plan.amountMinor, plan.date, plan.note,
                        currency = plan.currency, walletId = plan.walletId
                    )
                    val key = loanPersonKey(plan.person)
                    val event = if (applied > 0L) {
                        loanRepository.observeEvents().first()
                            .filter { it.id > before && it.personKey == key && (it.kind == LoanEventKind.RECEIVED || it.kind == LoanEventKind.PAID) }
                            .maxByOrNull { it.id }
                    } else null
                    val undo: (() -> Unit)? = event?.let { e -> { viewModelScope.launch { loanRepository.deleteEventUndoable(e) } } }
                    EntrySaved(EntrySaved.Kind.REPAYMENT, emptyList(), addAnother, undo)
                }
            } } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Pulchi", "saveEntry failed", e)
                onError()
                return@launch
            }
            onResult(result)
        }
    }

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    private val _selectedYear = MutableStateFlow(initYear)
    private val _selectedMonth = MutableStateFlow(initMonth)
    private val _typeFilter = MutableStateFlow(TypeFilter.ALL)
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _selectedWalletId = MutableStateFlow<Long?>(null)
    private val _selectedTagId = MutableStateFlow<Long?>(null)

    private val _selectedIds = MutableStateFlow(emptySet<Long>())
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
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TransactionsUiState(selectedYear = initYear, selectedMonth = initMonth)
    )

    val templates: StateFlow<List<TransactionTemplate>> = transactionRepository.getAllTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun prevMonth() {
        // A selection made in another month would otherwise be deleted unseen.
        clearSelection()
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 1) { _selectedMonth.value = 12; _selectedYear.value = y - 1 }
        else _selectedMonth.value = m - 1
    }

    fun nextMonth() {
        clearSelection()
        val m = _selectedMonth.value; val y = _selectedYear.value
        if (m == 12) { _selectedMonth.value = 1; _selectedYear.value = y + 1 }
        else _selectedMonth.value = m + 1
    }

    fun setTypeFilter(filter: TypeFilter) { clearSelection(); _typeFilter.value = filter }
    fun setSortOrder(sort: SortOrder) { _sortOrder.value = sort }
    fun setWalletFilter(walletId: Long?) { clearSelection(); _selectedWalletId.value = walletId }

    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.toMutableSet().apply {
            if (contains(id)) remove(id) else add(id)
        }
    }

    fun enterMultiSelect(id: Long) { _selectedIds.value = setOf(id) }
    fun clearSelection() { _selectedIds.value = emptySet() }

    /** Deletes the selected transactions; [onDone] gets the snapshot [restoreDeleted] puts back (tags too). */
    fun deleteSelected(onDone: (DeletedTransactions) -> Unit) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        // Cleared up front so a second tap can't re-delete the same rows and replace the
        // Undo toast with an empty snapshot.
        clearSelection()
        viewModelScope.launch {
            val deleted = transactionRepository.deleteByIdsUndoable(ids)
            onDone(deleted)
        }
    }

    /** Deletes [tx] with its tag links; [onDone] gets the snapshot for [restoreDeleted]. */
    fun deleteTransaction(tx: Transaction, onDone: (DeletedTransactions) -> Unit) {
        viewModelScope.launch { onDone(transactionRepository.deleteUndoable(tx)) }
    }

    /** Undo for [deleteTransaction] / [deleteSelected]: puts the rows and their tags back. */
    fun restoreDeleted(deleted: DeletedTransactions) {
        viewModelScope.launch { transactionRepository.restore(deleted) }
    }

    fun duplicateTransaction(tx: Transaction, onDone: () -> Unit) {
        viewModelScope.launch {
            transactionRepository.insert(
                tx.copy(
                    id = 0L,
                    // A copy of one part of a split is a standalone entry, not a new member of that split.
                    splitGroupId = null,
                    parentId = null,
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

    fun addCategory(category: Category, onAdded: (Long) -> Unit = {}) {
        viewModelScope.launch { onAdded(categoryTagRepository.insertCategory(category)) }
    }

    fun addTag(name: String, colorHex: String = "#8B78FF", onAdded: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (name.isNotBlank()) onAdded(categoryTagRepository.insertTag(Tag(name = name.trim(), colorHex = colorHex)))
        }
    }

    fun saveTemplate(template: TransactionTemplate, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            transactionRepository.insertTemplate(template)
            onSaved()
        }
    }

    fun deleteTemplate(template: TransactionTemplate) {
        viewModelScope.launch { transactionRepository.deleteTemplate(template) }
    }

    private companion object {
        const val PAYEE_HISTORY_LIMIT = 3000
    }
}
