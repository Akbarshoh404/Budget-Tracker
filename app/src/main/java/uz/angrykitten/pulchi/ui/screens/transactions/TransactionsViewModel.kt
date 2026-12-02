package uz.angrykitten.pulchi.ui.screens.transactions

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
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.util.currentYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import javax.inject.Inject

enum class SortOrder { NEWEST, OLDEST, HIGHEST, LOWEST }
enum class TypeFilter { ALL, INCOME, EXPENSE }

data class TransactionsUiState(
    val currencySymbol: String = "$",
    val selectedYear: Int = 0,
    val selectedMonth: Int = 0,
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val monthlyIncome: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val selectedIds: Set<Long> = emptySet()
)

private data class FilterParams(
    val currency: String,
    val startDay: Int,
    val year: Int,
    val month: Int,
    val typeFilter: TypeFilter,
    val sortOrder: SortOrder
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    private val initYear = currentYearMonth().first
    private val initMonth = currentYearMonth().second
    private val _selectedYear = MutableStateFlow(initYear)
    private val _selectedMonth = MutableStateFlow(initMonth)
    private val _typeFilter = MutableStateFlow(TypeFilter.ALL)
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)

    val _selectedIds = MutableStateFlow(emptySet<Long>())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds

    val isMultiSelectMode: Flow<Boolean> = _selectedIds.map { it.isNotEmpty() }

    val uiState: StateFlow<TransactionsUiState> = combine(
        prefs.currencySymbol,
        prefs.monthStartDay,
        combine(_selectedYear, _selectedMonth) { y, m -> Pair(y, m) },
        combine(_typeFilter, _sortOrder) { f, s -> Pair(f, s) }
    ) { currency, startDay, (year, month), (filter, sort) ->
        FilterParams(currency, startDay, year, month, filter, sort)
    }.flatMapLatest { params ->
        val (start, end) = getMonthRange(params.year, params.month, params.startDay)
        combine(
            repository.getTransactionsByMonth(start, end),
            repository.getAllCategories(),
            _selectedIds
        ) { txList, cats, selectedIds ->
            val filtered = when (params.typeFilter) {
                TypeFilter.ALL -> txList
                TypeFilter.INCOME -> txList.filter { it.type == TransactionType.INCOME }
                TypeFilter.EXPENSE -> txList.filter { it.type == TransactionType.EXPENSE }
            }
            val sorted = when (params.sortOrder) {
                SortOrder.NEWEST -> filtered.sortedByDescending { it.date }
                SortOrder.OLDEST -> filtered.sortedBy { it.date }
                SortOrder.HIGHEST -> filtered.sortedByDescending { it.amountMinor }
                SortOrder.LOWEST -> filtered.sortedBy { it.amountMinor }
            }
            val income = txList.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } / 100.0
            val expenses = txList.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } / 100.0
            TransactionsUiState(
                currencySymbol = params.currency,
                selectedYear = params.year,
                selectedMonth = params.month,
                typeFilter = params.typeFilter,
                sortOrder = params.sortOrder,
                transactions = sorted,
                categories = cats,
                monthlyIncome = income,
                monthlyExpenses = expenses,
                selectedIds = selectedIds
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TransactionsUiState(selectedYear = initYear, selectedMonth = initMonth)
    )

    // Templates — independent of month selection
    val templates: StateFlow<List<TransactionTemplate>> = repository.getAllTemplates()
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

    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.toMutableSet().apply {
            if (contains(id)) remove(id) else add(id)
        }
    }

    fun enterMultiSelect(id: Long) {
        _selectedIds.value = setOf(id)
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun deleteSelected(onDone: () -> Unit) {
        val ids = _selectedIds.value.toList()
        viewModelScope.launch {
            repository.deleteTransactionsByIds(ids)
            clearSelection()
            onDone()
        }
    }

    fun deleteTransaction(tx: Transaction, onDone: () -> Unit) {
        viewModelScope.launch { repository.deleteTransaction(tx); onDone() }
    }

    fun restoreTransaction(tx: Transaction) {
        viewModelScope.launch { repository.insertTransaction(tx) }
    }

    suspend fun getTransactionById(id: Long): Transaction? = repository.getTransactionById(id)

    fun addCategory(category: Category) {
        viewModelScope.launch { repository.insertCategory(category) }
    }

    fun saveTransaction(tx: Transaction) {
        viewModelScope.launch { repository.insertTransaction(tx) }
    }

    fun updateTransaction(tx: Transaction) {
        viewModelScope.launch { repository.updateTransaction(tx) }
    }

    fun saveTemplate(template: TransactionTemplate) {
        viewModelScope.launch { repository.insertTemplate(template) }
    }

    fun deleteTemplate(template: TransactionTemplate) {
        viewModelScope.launch { repository.deleteTemplate(template) }
    }
}
