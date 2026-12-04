package uz.angrykitten.pulchi.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.TransactionType
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val walletRepository: WalletRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val budgetRepository: BudgetRepository,
    private val walletAligner: uz.angrykitten.pulchi.data.fx.WalletCurrencyAligner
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
        viewModelScope.launch {
            val previous = prefs.currencySymbol.first()
            prefs.setCurrencySymbol(symbol)
            // Empty wallets (the seeded "Cash" one) follow the chosen base currency; wallets
            // that already hold transactions are never re-currencied. ExchangeRateRepository
            // also reacts to the pref change — this direct call just makes it immediate.
            walletAligner.onBaseCurrencyChanged(previous, symbol)
        }
    }

    fun setMonthStartDay(day: Int) {
        viewModelScope.launch { prefs.setMonthStartDay(day.coerceIn(1, 28)) }
    }

    fun setOptionalMonthlyBudget(amountMajor: Double?) {
        viewModelScope.launch {
            if (amountMajor != null && amountMajor > 0.0) {
                val expenseCats = categoryTagRepository.getCategoriesByType(TransactionType.EXPENSE).first()
                val targetCat = expenseCats.firstOrNull { it.name == "Other" } ?: expenseCats.firstOrNull()
                if (targetCat != null) {
                    budgetRepository.setLimit(
                        BudgetLimit(
                            categoryId = targetCat.id,
                            monthlyLimitMinor = Money.fromMajor(amountMajor).minorUnits
                        )
                    )
                }
            }
            prefs.setHasCompletedOnboarding(true)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setHasCompletedOnboarding(true) }
    }
}
