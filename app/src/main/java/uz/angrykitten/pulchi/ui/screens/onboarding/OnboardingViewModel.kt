package uz.angrykitten.pulchi.ui.screens.onboarding

import android.content.Context
import android.telephony.TelephonyManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: UserPreferences,
    private val walletRepository: WalletRepository,
    private val exchangeRates: ExchangeRateRepository,
    private val walletAligner: uz.angrykitten.pulchi.data.fx.WalletCurrencyAligner,
    private val baseCurrencyChanger: uz.angrykitten.pulchi.data.fx.BaseCurrencyChanger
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

    /** Currency changes run one at a time so a quick double tap can't interleave conversions. */
    private val currencyMutex = Mutex()

    init {
        // Fresh install: preselect the base currency from the device's region (uz → UZS …).
        viewModelScope.launch {
            if (!prefs.currencySymbolIsSet.first() && !prefs.hasCompletedOnboarding.first()) {
                val region = OnboardingDefaults.pickRegion(
                    simCountry = telephony()?.simCountryIso,
                    networkCountry = telephony()?.networkCountryIso,
                    localeCountry = context.resources.configuration.locales[0]?.country
                )
                changeCurrency(OnboardingDefaults.currencyForRegion(region))
            }
        }
    }

    private fun telephony(): TelephonyManager? =
        runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()

    fun setCurrency(symbol: String) {
        viewModelScope.launch { changeCurrency(symbol) }
    }

    private suspend fun changeCurrency(symbol: String) = currencyMutex.withLock {
        val previous = prefs.currencySymbol.first()
        // Converts base-currency data (budget limits, wallet rates) and stamps legacy rows,
        // then stores the new base.
        baseCurrencyChanger.change(symbol)
        // Empty wallets (the seeded "Cash" one) follow the chosen base currency; wallets
        // that already hold transactions are never re-currencied. ExchangeRateRepository
        // also reacts to the pref change — this direct call just makes it immediate.
        walletAligner.onBaseCurrencyChanged(previous, symbol)
    }

    fun setMonthStartDay(day: Int) {
        viewModelScope.launch { prefs.setMonthStartDay(day.coerceIn(1, 28)) }
    }

    /**
     * Finishes onboarding: writes the starter wallets, stores the OVERALL monthly budget (if any)
     * and marks onboarding done. [onDone] runs after everything is saved.
     */
    fun finish(
        walletPlan: OnboardingDefaults.WalletPlan,
        names: OnboardingDefaults.WalletNames,
        overallBudgetMinor: Long?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                currencyMutex.withLock {
                    val base = prefs.currencySymbol.first()
                    val changes = OnboardingDefaults.planWallets(
                        existing = walletRepository.getAllWallets().first(),
                        baseCurrency = base,
                        plan = walletPlan,
                        names = names,
                        usdToBaseRate = exchangeRates.rate(OnboardingDefaults.SAVINGS_CURRENCY, base)
                    )
                    if (changes.updates.isNotEmpty()) walletRepository.updateAllWallets(changes.updates)
                    changes.inserts.forEach { walletRepository.insertWallet(it) }
                }
            }
            if (overallBudgetMinor != null && overallBudgetMinor > 0L) {
                prefs.setOverallBudgetMinor(overallBudgetMinor)
            }
            prefs.setHasCompletedOnboarding(true)
            onDone()
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setHasCompletedOnboarding(true) }
    }
}
