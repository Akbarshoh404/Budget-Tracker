package uz.angrykitten.pulchi.ui.screens.wallets

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.data.repository.WalletUsage
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import kotlin.math.roundToLong

@Immutable
data class WalletItemUi(
    val wallet: Wallet,
    val balanceMinor: Long,
    val baseEquivalentMinor: Long,
    /** True when the wallet's rate follows the live table (no manual rate typed). */
    val autoRate: Boolean = true
)

@Immutable
data class WalletsUiState(
    val baseCurrency: String = "$",
    val privacyMasked: Boolean = false,
    val totalBaseBalanceMinor: Long = 0L,
    val activeWallets: List<WalletItemUi> = emptyList(),
    val archivedWallets: List<WalletItemUi> = emptyList(),
    val manualRateWalletIds: Set<Long> = emptySet()
) {
    /** Active + archived; the last remaining wallet can't be deleted. */
    val walletCount: Int get() = activeWallets.size + archivedWallets.size
    val canDeleteWallets: Boolean get() = walletCount > 1
    fun itemFor(walletId: Long): WalletItemUi? =
        activeWallets.firstOrNull { it.wallet.id == walletId } ?: archivedWallets.firstOrNull { it.wallet.id == walletId }
}

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository,
    private val currencyConverter: BaseCurrencyConverter,
    private val aggregates: TransactionAggregateRepository
) : ViewModel() {

    val fxStatus: StateFlow<FxStatus> = exchangeRates.status
    val fxOnline: StateFlow<Boolean> = exchangeRates.online
    val fxTable: StateFlow<RateTable> = exchangeRates.table

    val uiState: StateFlow<WalletsUiState> = combine(
        walletRepository.getAllWallets(),
        // SQL sums per wallet/type + transfer credits: O(groups), not O(wallets × transactions).
        aggregates.balanceInputs,
        currencyConverter.snapshot,
        prefs.privacyModeEnabled,
        prefs.fxManualWalletIds
    ) { wallets, balances, snapshot, privacy, manualIds ->
        val baseCurrency = snapshot.baseCurrency
        val items = wallets.map { w ->
            // Shared balance math: cross-currency transfer credits are converted to w's currency.
            val bal = snapshot.walletBalanceMinor(w, balances)
            val rate = snapshot.rateToBase(w)
            WalletItemUi(
                wallet = w,
                balanceMinor = bal,
                baseEquivalentMinor = if (rate == 1.0) bal else (bal * rate).roundToLong(),
                autoRate = w.id !in manualIds
            )
        }
        val active = items.filter { !it.wallet.isArchived }
        val archived = items.filter { it.wallet.isArchived }
        WalletsUiState(
            baseCurrency = baseCurrency,
            privacyMasked = privacy,
            totalBaseBalanceMinor = active.sumOf { it.baseEquivalentMinor },
            activeWallets = active,
            archivedWallets = archived,
            manualRateWalletIds = manualIds
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WalletsUiState())

    /** Live rate from [fromCurrency] to the base currency, if both are known. */
    fun liveRate(fromCurrency: String, baseCurrency: String): Double? = exchangeRates.rate(fromCurrency, baseCurrency)

    /**
     * Saves the wallet. With [autoRate] the rate is taken from the current table now and
     * kept in sync after every refresh; otherwise the typed rate is kept as-is.
     */
    fun saveWallet(wallet: Wallet, autoRate: Boolean, baseCurrency: String) {
        viewModelScope.launch {
            val toSave = when {
                wallet.currency == baseCurrency -> wallet.copy(exchangeRateToBase = 1.0)
                autoRate -> wallet.copy(exchangeRateToBase = exchangeRates.rate(wallet.currency, baseCurrency) ?: wallet.exchangeRateToBase)
                else -> wallet
            }
            val id = if (toSave.id == 0L) walletRepository.insertWallet(toSave) else {
                walletRepository.updateWallet(toSave); toSave.id
            }
            prefs.setWalletManualRate(id, manual = !autoRate && wallet.currency != baseCurrency)
        }
    }

    /**
     * Sets the wallet's CURRENT balance to [targetMinor] by shifting its starting balance by the
     * difference — no adjustment transaction is created, so stats stay untouched.
     */
    fun setCurrentBalance(walletId: Long, targetMinor: Long) {
        viewModelScope.launch {
            val fresh = walletRepository.getWalletById(walletId) ?: return@launch
            // Same math as the displayed balance (incl. converted cross-currency transfer credits).
            val current = currencyConverter.current().walletBalanceMinor(fresh, aggregates.balanceInputsOnce())
            val delta = targetMinor - current
            if (delta == 0L) return@launch
            walletRepository.updateWallet(fresh.copy(startingBalanceMinor = fresh.startingBalanceMinor + delta))
        }
    }

    /** Counts of transactions / recurring rules / templates that use the wallet. */
    suspend fun walletUsage(walletId: Long): WalletUsage = walletRepository.walletUsage(walletId)

    /**
     * Deletes the wallet in one Room transaction. [moveToWalletId] re-points its data there;
     * null deletes its transactions and recurring rules too (templates are kept, wallet-less).
     */
    fun deleteWallet(walletId: Long, moveToWalletId: Long?, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = walletRepository.deleteWalletWithData(walletId, moveToWalletId)
            if (ok) prefs.setWalletManualRate(walletId, manual = false)
            onDone(ok)
        }
    }

    fun refreshRates(onResult: (FxRefreshResult) -> Unit) {
        viewModelScope.launch { onResult(exchangeRates.refresh()) }
    }

    fun toggleArchive(wallet: Wallet) {
        viewModelScope.launch {
            walletRepository.updateWallet(wallet.copy(isArchived = !wallet.isArchived))
        }
    }

    fun moveWalletUp(wallets: List<Wallet>, index: Int) {
        if (index <= 0) return
        val mutable = wallets.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(index - 1, item)
        viewModelScope.launch {
            walletRepository.updateAllWallets(mutable.mapIndexed { idx, w -> w.copy(sortOrder = idx) })
        }
    }
}
