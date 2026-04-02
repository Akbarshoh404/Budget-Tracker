package uz.angrykitten.pulchi.ui.screens.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import javax.inject.Inject

data class GoalsUiState(
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val recurringCount: Int = 0,
    val currencySymbol: String = "$"
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val uiState: StateFlow<GoalsUiState> = combine(
        repository.getAllSavingsGoals(),
        repository.getAllDebts(),
        repository.getAllRecurring(),
        prefs.currencySymbol
    ) { goals, debts, recurring, currency ->
        GoalsUiState(
            savingsGoals = goals,
            debts = debts,
            recurringCount = recurring.count { !it.isPaused },
            currencySymbol = currency
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalsUiState())
}
