package uz.angrykitten.pulchi.ui.screens.rates

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import javax.inject.Inject

data class RatesUiState(
    val base: String = "$",
    val table: RateTable = RateTable.Bundled,
    val rows: List<RateRow> = emptyList(),
    /** Raw converter amount ("1250.5"); grouping is a visual transformation. */
    val amountText: String = "1",
    /** Converter currencies; until the user picks, "to" is the base currency. */
    val from: String = "$",
    val to: String = "UZS",
    /** Converted amount in minor units of [to], or null if the rate is unknown. */
    val resultMinor: Long? = null
)

@HiltViewModel
class RatesViewModel @Inject constructor(
    private val repo: ExchangeRateRepository,
    prefs: UserPreferences,
    private val savedState: SavedStateHandle
) : ViewModel() {

    val status: StateFlow<FxStatus> = repo.status
    val online: StateFlow<Boolean> = repo.online

    // Converter inputs survive rotation / process death.
    // null = not typed yet: show a sensible round amount for the pair (see RatesMath.sensibleAmount).
    private val amount = savedState.getStateFlow<String?>(KEY_AMOUNT, null)
    private val fromPick = savedState.getStateFlow<String?>(KEY_FROM, null)
    private val toPick = savedState.getStateFlow<String?>(KEY_TO, null)

    val uiState: StateFlow<RatesUiState> = combine(
        prefs.currencySymbol,
        repo.table,
        amount,
        fromPick,
        toPick
    ) { base, table, amountText, fromSel, toSel ->
        val to = toSel ?: base
        val from = fromSel ?: defaultFrom(to)
        val effectiveAmount = amountText ?: RatesMath.sensibleAmount(table.rate(from, to)).toString()
        RatesUiState(
            base = base,
            table = table,
            rows = RatesMath.rows(table, base),
            amountText = effectiveAmount,
            from = from,
            to = to,
            resultMinor = RatesMath.convertMinor(table, parseAmountMinor(effectiveAmount), from, to)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatesUiState())

    fun setAmount(raw: String) {
        savedState[KEY_AMOUNT] = cleanAmountInput(raw)
    }

    fun setFrom(symbol: String) {
        savedState[KEY_FROM] = symbol
    }

    fun setTo(symbol: String) {
        savedState[KEY_TO] = symbol
    }

    fun swap() {
        val s = uiState.value
        savedState[KEY_FROM] = s.to
        savedState[KEY_TO] = s.from
    }

    fun refresh(onResult: (FxRefreshResult) -> Unit) = viewModelScope.launch {
        onResult(repo.refresh())
    }

    private fun defaultFrom(to: String): String =
        if (to != "$") "$" else FxCurrencies.supportedSymbols.first { it != to }

    private companion object {
        const val KEY_AMOUNT = "rates_amount"
        const val KEY_FROM = "rates_from"
        const val KEY_TO = "rates_to"
    }
}
