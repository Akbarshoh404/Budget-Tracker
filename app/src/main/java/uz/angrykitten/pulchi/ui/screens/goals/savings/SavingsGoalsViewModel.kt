package uz.angrykitten.pulchi.ui.screens.goals.savings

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
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import javax.inject.Inject

data class SavingsGoalsUiState(
    val goals: List<SavingsGoal> = emptyList(),
    val currencySymbol: String = "$"
)

@HiltViewModel
class SavingsGoalsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val uiState: StateFlow<SavingsGoalsUiState> = combine(
        repository.getAllSavingsGoals(),
        prefs.currencySymbol
    ) { goals, currency ->
        SavingsGoalsUiState(goals = goals, currencySymbol = currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SavingsGoalsUiState())

    fun insertGoal(goal: SavingsGoal) = viewModelScope.launch {
        repository.insertSavingsGoal(goal)
    }

    fun updateGoal(goal: SavingsGoal) = viewModelScope.launch {
        repository.updateSavingsGoal(goal)
    }

    fun deleteGoal(goal: SavingsGoal) = viewModelScope.launch {
        repository.deleteSavingsGoal(goal)
    }

    fun addToSaved(goalId: Long, amount: Double) = viewModelScope.launch {
        repository.addToSaved(goalId, uz.angrykitten.pulchi.domain.model.Money.fromMajor(amount).minorUnits)
    }
}
