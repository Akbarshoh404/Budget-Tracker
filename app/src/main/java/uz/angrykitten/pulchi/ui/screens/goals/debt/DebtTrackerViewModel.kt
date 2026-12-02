package uz.angrykitten.pulchi.ui.screens.goals.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.Debt
import javax.inject.Inject

data class DebtTrackerUiState(
    val debts: List<Debt> = emptyList(),
    val currencySymbol: String = "$"
)

@HiltViewModel
class DebtTrackerViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val uiState: StateFlow<DebtTrackerUiState> = combine(
        repository.getAllDebts(),
        prefs.currencySymbol
    ) { debts, currency ->
        DebtTrackerUiState(debts = debts, currencySymbol = currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DebtTrackerUiState())

    fun insertDebt(debt: Debt) = viewModelScope.launch {
        repository.insertDebt(debt)
    }

    fun updateDebt(debt: Debt) = viewModelScope.launch {
        repository.updateDebt(debt)
    }

    fun deleteDebt(debt: Debt) = viewModelScope.launch {
        repository.deleteDebt(debt)
    }

    fun updateDebtRemaining(debtId: Long, newRemaining: Double) = viewModelScope.launch {
        repository.updateDebtRemaining(debtId, uz.angrykitten.pulchi.domain.model.Money.fromMajor(newRemaining).minorUnits)
    }
}
