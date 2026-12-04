package uz.angrykitten.pulchi.ui.screens.wallets

import androidx.compose.runtime.Immutable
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
import uz.angrykitten.pulchi.data.fx.FxRefreshResult
import uz.angrykitten.pulchi.data.fx.FxStatus
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.TransactionType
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
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository
) : ViewModel() {

    val fxStatus: StateFlow<FxStatus> = exchangeRates.status
    val fxOnline: StateFlow<Boolean> = exchangeRates.online
    val fxTable: StateFlow<RateTable> = exchangeRates.table

    val uiState: StateFlow<WalletsUiState> = combine(
        walletRepository.getAllWallets(),
        transactionRepository.getAll(),
        prefs.currencySymbol,
        prefs.privacyModeEnabled,
        prefs.fxManualWalletIds
    ) { wallets, txs, baseCurrency, privacy, manualIds ->
        val items = wallets.map { w ->
            var bal = w.startingBalanceMinor
            txs.forEach { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> if (tx.walletId == w.id) bal += tx.amountMinor
                    TransactionType.EXPENSE -> if (tx.walletId == w.id) bal -= tx.amountMinor
                    TransactionType.TRANSFER -> {
                        if (tx.walletId == w.id) bal -= (tx.amountMinor + tx.transferFeeMinor)
                        if (tx.transferTargetWalletId == w.id) bal += tx.amountMinor
                    }
                }
            }
            WalletItemUi(
                wallet = w,
                balanceMinor = bal,
                baseEquivalentMinor = (bal * w.exchangeRateToBase).roundToLong(),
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WalletsUiState())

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
