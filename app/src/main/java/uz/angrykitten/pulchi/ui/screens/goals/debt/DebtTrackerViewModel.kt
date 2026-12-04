package uz.angrykitten.pulchi.ui.screens.goals.debt

import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.LoanSnapshot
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
    private val prefs: UserPreferences,
    private val loanRepository: LoanRepository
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

    /** Deletes a loan with its history; [onDeleted] gets what's needed to undo it exactly. */
    fun deleteDebtUndoable(debt: Debt, onDeleted: (LoanSnapshot) -> Unit) = viewModelScope.launch {
        onDeleted(loanRepository.deleteDebtUndoable(debt))
    }

    fun deleteLoanEventUndoable(event: uz.angrykitten.pulchi.domain.model.LoanEvent, onDeleted: (LoanSnapshot) -> Unit) =
        viewModelScope.launch { onDeleted(loanRepository.deleteEventUndoable(event)) }

    fun restoreLoans(snapshot: LoanSnapshot) = viewModelScope.launch { loanRepository.restore(snapshot) }

    fun updateDebtRemaining(debtId: Long, newRemaining: Double) = viewModelScope.launch {
        repository.updateDebtRemaining(debtId, uz.angrykitten.pulchi.domain.model.Money.fromMajor(newRemaining).minorUnits)
    }
}
