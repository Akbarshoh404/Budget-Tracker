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
    val baseEquivalentMinor: Long
)

@Immutable
data class WalletsUiState(
    val baseCurrency: String = "$",
    val privacyMasked: Boolean = false,
    val totalBaseBalanceMinor: Long = 0L,
    val activeWallets: List<WalletItemUi> = emptyList(),
    val archivedWallets: List<WalletItemUi> = emptyList()
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        walletRepository.getAllWallets(),
        transactionRepository.getAll(),
        prefs.currencySymbol,
        prefs.privacyModeEnabled
    ) { wallets, txs, baseCurrency, privacy ->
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
                baseEquivalentMinor = (bal * w.exchangeRateToBase).roundToLong()
            )
        }
        val active = items.filter { !it.wallet.isArchived }
        val archived = items.filter { it.wallet.isArchived }
        WalletsUiState(
            baseCurrency = baseCurrency,
            privacyMasked = privacy,
            totalBaseBalanceMinor = active.sumOf { it.baseEquivalentMinor },
            activeWallets = active,
            archivedWallets = archived
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WalletsUiState())

    fun saveWallet(wallet: Wallet) {
        viewModelScope.launch {
            if (wallet.id == 0L) walletRepository.insertWallet(wallet)
            else walletRepository.updateWallet(wallet)
        }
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
