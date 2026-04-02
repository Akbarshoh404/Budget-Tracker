package uz.angrykitten.pulchi.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPreferences
) : ViewModel() {

    val currencySymbol: StateFlow<String> = prefs.currencySymbol.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        "$"
    )

    val monthStartDay: StateFlow<Int> = prefs.monthStartDay.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        1
    )

    fun setCurrency(symbol: String) {
        viewModelScope.launch { prefs.setCurrencySymbol(symbol) }
    }

    fun setMonthStartDay(day: Int) {
        viewModelScope.launch { prefs.setMonthStartDay(day) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setHasCompletedOnboarding(true) }
    }
}
