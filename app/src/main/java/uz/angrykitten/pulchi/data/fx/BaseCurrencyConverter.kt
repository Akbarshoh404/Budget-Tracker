package uz.angrykitten.pulchi.data.fx

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.LoanEventDao
import uz.angrykitten.pulchi.data.local.WalletBalanceInputs
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.data.local.WalletTypeSum
import uz.angrykitten.pulchi.di.ApplicationScope
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.walletSign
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
 *
 * Wallet balances also include [loanEvents] that name a wallet (lent / paid → out,
 * borrowed / received → in). Loans never count as income or expense.
 *
 * Debts, goals and loan events carry their own `currency` (null = legacy = base currency);
 * use [debtRemainingBaseMinor], [goalSavedBaseMinor], [loanBaseMinor]… for totals.
 */
class CurrencySnapshot(
    val baseCurrency: String,
    wallets: List<Wallet>,
    private val table: RateTable = RateTable.Bundled,
    loanEvents: List<LoanEvent> = emptyList()
) {
    private val walletsById: Map<Long, Wallet> = wallets.associateBy { it.id }
    // Concurrent: the snapshot is shared (shareIn) across ViewModels collecting on different threads.
    private val rateCache = java.util.concurrent.ConcurrentHashMap<Long, Double>()
    private val currencyRateCache = java.util.concurrent.ConcurrentHashMap<String, Double>()
    private val loanEventsByWallet: Map<Long, List<LoanEvent>> =
        loanEvents.filter { it.walletId != null }.groupBy { it.walletId!! }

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

    /**
     * Multiplier from [currency] (null = base) to the base currency. Uses the rate of a wallet
     * held in that currency when there is one (so a manual wallet rate also values loans/goals in
     * that currency), otherwise the rate table; unknown currencies fall back to 1.0.
     */
    fun currencyRateToBase(currency: String?): Double {
        if (currency == null || currency == baseCurrency) return 1.0
        return currencyRateCache.getOrPut(currency) {
            val w = walletsById.values.firstOrNull { it.currency == currency && !it.isArchived }
                ?: walletsById.values.firstOrNull { it.currency == currency }
            w?.let(::rateToBase) ?: table.rate(currency, baseCurrency) ?: 1.0
        }
    }

    /** Converts [minor] from [from] to [to] (null = base currency) at the snapshot's rates. */
    fun convertMinor(minor: Long, from: String?, to: String?): Long {
        val f = from ?: baseCurrency
        val t = to ?: baseCurrency
        if (f == t || minor == 0L) return minor
        val toRate = currencyRateToBase(t)
        val base = minor * currencyRateToBase(f)
        return if (toRate > 0.0) (base / toRate).roundToLong() else base.roundToLong()
    }

    /** Converts an amount in [currency] (null = base) to base-currency minor units. */
    fun currencyToBaseMinor(minor: Long, currency: String?): Long {
        val r = currencyRateToBase(currency)
        return if (r == 1.0) minor else (minor * r).roundToLong()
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

    /** Σ of [sums] for [type] converted to base (each wallet group converted once). */
    fun sumBaseMinor(sums: List<WalletTypeSum>, type: TransactionType, walletId: Long? = null): Long =
        sums.sumOf { s ->
            if (s.type != type || (walletId != null && s.walletId != walletId)) 0L
            else toBaseMinor(s.totalMinor, s.walletId)
        }

    /**
     * What a transfer credits to its target wallet, in the TARGET wallet's currency. Uses the
     * amount stored at entry time ([Transaction.transferTargetAmountMinor]) when present; legacy
     * rows are converted at today's rates (a $10 transfer into a UZS wallet credits ~127,000 UZS).
     */
    fun transferCreditMinor(tx: Transaction): Long {
        tx.transferTargetAmountMinor?.let { return it }
        val fromCur = currencyOf(tx.walletId)
        val toCur = currencyOf(tx.transferTargetWalletId)
        if (fromCur == toCur) return tx.amountMinor
        val toRate = rateToBase(tx.transferTargetWalletId)
        val base = baseMinor(tx).toDouble()
        return if (toRate > 0.0) (base / toRate).roundToLong() else base.roundToLong()
    }

    // ---- Loans ----

    /** A loan event's amount in the currency of the wallet it moved through (or its own if none). */
    fun loanWalletMinor(event: LoanEvent): Long =
        if (event.walletId == null) event.amountMinor
        else convertMinor(event.amountMinor, event.currency, currencyOf(event.walletId))

    /** Net effect of wallet-linked loan events on [walletId]'s balance, in the wallet's currency. */
    fun loanWalletDeltaMinor(walletId: Long): Long =
        loanEventsByWallet[walletId].orEmpty().sumOf { it.kind.walletSign * loanWalletMinor(it) }

    /** A loan event's amount in the base currency. */
    fun loanBaseMinor(event: LoanEvent): Long = currencyToBaseMinor(event.amountMinor, event.currency)

    fun debtRemainingBaseMinor(debt: Debt): Long = currencyToBaseMinor(debt.remainingAmountMinor, debt.currency)

    fun debtTotalBaseMinor(debt: Debt): Long = currencyToBaseMinor(debt.totalAmountMinor, debt.currency)

    // ---- Savings goals ----

    /** True when the goal mirrors a wallet that still exists. */
    fun isGoalLinked(goal: SavingsGoal): Boolean = wallet(goal.linkedWalletId) != null

    /**
     * Currency the goal's target (and [goalSavedMinor]) is expressed in: its own currency, else
     * the linked wallet's, else (legacy) the base currency.
     */
    fun goalCurrency(goal: SavingsGoal): String =
        goal.currency ?: wallet(goal.linkedWalletId)?.currency ?: baseCurrency

    /**
     * Saved amount in [goalCurrency]. A linked goal mirrors its wallet's current balance
     * (converted if the goal's currency differs); otherwise the stored [SavingsGoal.savedAmountMinor].
     */
    fun goalSavedMinor(goal: SavingsGoal, txs: List<Transaction>): Long {
        val w = wallet(goal.linkedWalletId) ?: return goal.savedAmountMinor
        return convertMinor(walletBalanceMinor(w, txs), w.currency, goalCurrency(goal))
    }

    fun goalSavedBaseMinor(goal: SavingsGoal, txs: List<Transaction>): Long =
        currencyToBaseMinor(goalSavedMinor(goal, txs), goalCurrency(goal))

    /** [goalSavedMinor] from SQL aggregates instead of the full transaction list. */
    fun goalSavedMinor(goal: SavingsGoal, inputs: WalletBalanceInputs): Long {
        val w = wallet(goal.linkedWalletId) ?: return goal.savedAmountMinor
        return convertMinor(walletBalanceMinor(w, inputs), w.currency, goalCurrency(goal))
    }

    fun goalSavedBaseMinor(goal: SavingsGoal, inputs: WalletBalanceInputs): Long =
        currencyToBaseMinor(goalSavedMinor(goal, inputs), goalCurrency(goal))

    fun goalTargetBaseMinor(goal: SavingsGoal): Long =
        currencyToBaseMinor(goal.targetAmountMinor, goalCurrency(goal))

    // ---- Wallets ----

    /** Wallet balance in the wallet's OWN currency, with cross-currency transfer credits converted. */
    fun walletBalanceMinor(wallet: Wallet, txs: List<Transaction>): Long =
        walletBalanceMinor(wallet, txs, this)

    /** Wallet balance converted to the base currency. */
    fun walletBalanceBaseMinor(wallet: Wallet, txs: List<Transaction>): Long {
        val bal = walletBalanceMinor(wallet, txs)
        val r = rateToBase(wallet)
        return if (r == 1.0) bal else (bal * r).roundToLong()
    }

    /**
     * Same as [walletBalanceMinor] (list version) but from SQL aggregates
     * ([uz.angrykitten.pulchi.data.local.TransactionDao.observeBalanceRows]). Legacy cross-currency
     * credits are converted per (source → target) group instead of per row, so they may differ
     * from the list version by rounding only (< 1 minor unit per legacy row).
     */
    fun walletBalanceMinor(wallet: Wallet, inputs: WalletBalanceInputs): Long {
        var bal = wallet.startingBalanceMinor
        inputs.sums[wallet.id]?.let { byType ->
            byType[TransactionType.INCOME]?.let { bal += it.totalMinor }
            byType[TransactionType.EXPENSE]?.let { bal -= it.totalMinor }
            byType[TransactionType.TRANSFER]?.let { bal -= it.totalMinor + it.feeMinor }
        }
        inputs.creditsInto[wallet.id]?.forEach { c ->
            bal += c.storedCreditMinor
            if (c.legacySourceMinor != 0L) bal += legacyCreditMinor(c.legacySourceMinor, c.sourceWalletId, wallet.id)
        }
        bal += loanWalletDeltaMinor(wallet.id)
        return bal
    }

    /** Wallet balance (from aggregates) converted to the base currency. */
    fun walletBalanceBaseMinor(wallet: Wallet, inputs: WalletBalanceInputs): Long {
        val bal = walletBalanceMinor(wallet, inputs)
        val r = rateToBase(wallet)
        return if (r == 1.0) bal else (bal * r).roundToLong()
    }

    /** [transferCreditMinor] for a legacy amount (no stored target amount), same math. */
    private fun legacyCreditMinor(sourceMinor: Long, sourceWalletId: Long?, targetWalletId: Long): Long {
        if (currencyOf(sourceWalletId) == currencyOf(targetWalletId)) return sourceMinor
        val toRate = rateToBase(targetWalletId)
        val base = toBaseMinor(sourceMinor, sourceWalletId).toDouble()
        return if (toRate > 0.0) (base / toRate).roundToLong() else base.roundToLong()
    }

    companion object {
        /**
         * Shared balance math (also usable by WalletsViewModel). [snapshot] = null keeps the
         * legacy same-currency behaviour for transfer credits and ignores wallet-linked loans.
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
                            bal += snapshot?.transferCreditMinor(tx) ?: tx.transferTargetAmountMinor ?: tx.amountMinor
                        }
                    }
                }
            }
            if (snapshot != null) bal += snapshot.loanWalletDeltaMinor(wallet.id)
            return bal
        }
    }
}

/**
 * Hilt entry point for [CurrencySnapshot]: a live flow that re-emits whenever wallets, the
 * base currency, the rate table or the loan history change. ViewModels `combine` with
 * [snapshot] and convert only the lists they aggregate; workers/widgets call [current].
 *
 * [snapshot] is a hot shared flow (one upstream for the whole app, last value replayed), so
 * Home, Stats, Wallets, Search and widgets don't each re-query wallets / loan events and
 * rebuild their own snapshot. It stops 5 s after the last subscriber leaves.
 */
@Singleton
class BaseCurrencyConverter @Inject constructor(
    private val walletDao: WalletDao,
    private val prefs: UserPreferences,
    private val exchangeRates: ExchangeRateRepository,
    private val loanEventDao: LoanEventDao,
    @ApplicationScope private val appScope: CoroutineScope
) {
    val snapshot: Flow<CurrencySnapshot> = combine(
        walletDao.getAll(),
        prefs.currencySymbol.distinctUntilChanged(),
        exchangeRates.table,
        loanEventDao.observeAll()
    ) { wallets, base, table, loanEvents -> CurrencySnapshot(base, wallets, table, loanEvents) }
        // replayExpiration 0: once stopped, a late subscriber (e.g. current()) never gets a stale snapshot.
        .shareIn(appScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    suspend fun current(): CurrencySnapshot = snapshot.first()
}
