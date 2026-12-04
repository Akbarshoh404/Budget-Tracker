package uz.angrykitten.pulchi.data.fx

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Immutable "how much is this worth in the base currency" snapshot built from the wallets,
 * the user's base currency and the current rate table. This is THE single place that knows
 * how to turn a transaction's [Transaction.amountMinor] (stored in its wallet's currency) into
 * base-currency minor units — every total, chart, budget and widget must go through it.
 *
 * Rows in lists keep showing the raw wallet amount; only aggregation inputs are converted.
 *
 * Rate for a wallet → base:
 *  - wallet currency == base → 1.0 (even if a stale exchangeRateToBase is stored)
 *  - wallet.exchangeRateToBase when it is meaningful (≠ 1.0); it is kept in sync with the
 *    table by [ExchangeRateRepository.syncWalletRates], or holds the user's manual rate
 *  - otherwise the rate table; unknown currencies fall back to 1.0
 *  - a null / unknown wallet id is treated as already being in the base currency.
 */
class CurrencySnapshot(
    val baseCurrency: String,
    wallets: List<Wallet>,
    private val table: RateTable = RateTable.Bundled
) {
    private val walletsById: Map<Long, Wallet> = wallets.associateBy { it.id }
    private val rateCache = HashMap<Long, Double>()

    fun wallet(walletId: Long?): Wallet? = walletId?.let { walletsById[it] }

    /** Currency the wallet's amounts are stored in (base for null/unknown wallets). */
    fun currencyOf(walletId: Long?): String = wallet(walletId)?.currency ?: baseCurrency

    /** Multiplier from the wallet's currency to the base currency. */
    fun rateToBase(walletId: Long?): Double {
        val w = wallet(walletId) ?: return 1.0
        return rateCache.getOrPut(w.id) { rateToBase(w) }
    }

    fun rateToBase(wallet: Wallet): Double = when {
        wallet.currency == baseCurrency -> 1.0
        wallet.exchangeRateToBase > 0.0 && wallet.exchangeRateToBase != 1.0 -> wallet.exchangeRateToBase
        else -> table.rate(wallet.currency, baseCurrency) ?: wallet.exchangeRateToBase.takeIf { it > 0.0 } ?: 1.0
    }

    /** Converts an amount stored in [walletId]'s currency to base-currency minor units. */
    fun toBaseMinor(minor: Long, walletId: Long?): Long {
        val r = rateToBase(walletId)
        return if (r == 1.0) minor else (minor * r).roundToLong()
    }

    /** The transaction's amount in the base currency. */
    fun baseMinor(tx: Transaction): Long = toBaseMinor(tx.amountMinor, tx.walletId)

    /** The transfer fee (charged in the source wallet's currency) in the base currency. */
    fun transferFeeBaseMinor(tx: Transaction): Long = toBaseMinor(tx.transferFeeMinor, tx.walletId)

    /** A copy of [tx] whose amount and fee are in the base currency — for aggregation only. */
    fun toBase(tx: Transaction): Transaction {
        val r = rateToBase(tx.walletId)
        if (r == 1.0) return tx
        return tx.copy(
            amountMinor = (tx.amountMinor * r).roundToLong(),
            transferFeeMinor = (tx.transferFeeMinor * r).roundToLong()
        )
    }

    fun toBase(txs: List<Transaction>): List<Transaction> =
        if (walletsById.values.all { rateToBase(it.id) == 1.0 }) txs else txs.map(::toBase)

    /**
     * What a transfer credits to its target wallet, in the TARGET wallet's currency. A $10
     * transfer from a USD wallet into a UZS wallet credits ~127,000 UZS, not 10 UZS.
     */
    fun transferCreditMinor(tx: Transaction): Long {
        val fromCur = currencyOf(tx.walletId)
        val toCur = currencyOf(tx.transferTargetWalletId)
        if (fromCur == toCur) return tx.amountMinor
        val toRate = rateToBase(tx.transferTargetWalletId)
        val base = baseMinor(tx).toDouble()
        return if (toRate > 0.0) (base / toRate).roundToLong() else base.roundToLong()
    }

    /** Wallet balance in the wallet's OWN currency, with cross-currency transfer credits converted. */
    fun walletBalanceMinor(wallet: Wallet, txs: List<Transaction>): Long =
        walletBalanceMinor(wallet, txs, this)

    /** Wallet balance converted to the base currency. */
    fun walletBalanceBaseMinor(wallet: Wallet, txs: List<Transaction>): Long {
        val bal = walletBalanceMinor(wallet, txs)
        val r = rateToBase(wallet)
        return if (r == 1.0) bal else (bal * r).roundToLong()
    }

    companion object {
        /**
         * Shared balance math (also usable by WalletsViewModel). [snapshot] = null keeps the
         * legacy same-currency behaviour for transfer credits.
         */
        fun walletBalanceMinor(wallet: Wallet, txs: List<Transaction>, snapshot: CurrencySnapshot?): Long {
            var bal = wallet.startingBalanceMinor
            txs.forEach { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> if (tx.walletId == wallet.id) bal += tx.amountMinor
                    TransactionType.EXPENSE -> if (tx.walletId == wallet.id) bal -= tx.amountMinor
                    TransactionType.TRANSFER -> {
                        if (tx.walletId == wallet.id) bal -= (tx.amountMinor + tx.transferFeeMinor)
                        if (tx.transferTargetWalletId == wallet.id) {
                            bal += snapshot?.transferCreditMinor(tx) ?: tx.amountMinor
                        }
                    }
                }
            }
            return bal
        }
    }
}

/**
 * Hilt entry point for [CurrencySnapshot]: a live flow that re-emits whenever wallets, the
 * base currency or the rate table change. ViewModels `combine` with [snapshot] and convert
 * only the lists they aggregate; workers/widgets call [current].
 */
@Singleton
class BaseCurrencyConverter @Inject constructor(
    private val walletDao: WalletDao,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository
) {
    val snapshot: Flow<CurrencySnapshot> = combine(
        walletDao.getAll(),
        prefs.currencySymbol.distinctUntilChanged(),
        exchangeRates.table
    ) { wallets, base, table -> CurrencySnapshot(base, wallets, table) }

    suspend fun current(): CurrencySnapshot = snapshot.first()
}
