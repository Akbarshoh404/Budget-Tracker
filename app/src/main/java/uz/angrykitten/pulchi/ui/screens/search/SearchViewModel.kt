package uz.angrykitten.pulchi.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val results: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val currencySymbol: String = "$"
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val _query = MutableStateFlow("")

    private val searchResults = _query
        .debounce(300L)
        .flatMapLatest { q ->
            if (q.length < 2) {
                kotlinx.coroutines.flow.flowOf(emptyList())
            } else {
                repository.searchTransactions(q)
            }
        }

    val results: StateFlow<SearchUiState> = combine(
        _query,
        searchResults,
        repository.getAllCategories(),
        prefs.currencySymbol
    ) { query, txList, cats, currency ->
        SearchUiState(
            query = query,
            results = txList,
            categories = cats,
            currencySymbol = currency
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun setQuery(q: String) {
        _query.value = q
    }
}
