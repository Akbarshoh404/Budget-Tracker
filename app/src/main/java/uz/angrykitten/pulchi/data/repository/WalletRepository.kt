package uz.angrykitten.pulchi.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.LoanEventDao
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.SavingsGoalDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/** How much data points at a wallet (shown before deleting it). */
data class WalletUsage(
    val transactions: Int = 0,
    val recurring: Int = 0,
    val templates: Int = 0
) {
    val isEmpty: Boolean get() = transactions == 0 && recurring == 0 && templates == 0
}

@Singleton
class WalletRepository @Inject constructor(
    private val db: AppDatabase,
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val recurringDao: RecurringTransactionDao,
    private val templateDao: TransactionTemplateDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val loanEventDao: LoanEventDao,
    private val rates: FxRateSource,
    private val snapshots: CurrencySnapshotProvider
) {
    fun getActiveWallets(): Flow<List<Wallet>> = walletDao.getActive()
    fun getAllWallets(): Flow<List<Wallet>> = walletDao.getAll()
    suspend fun getWalletById(id: Long): Wallet? = walletDao.getById(id)
    suspend fun insertWallet(wallet: Wallet): Long = walletDao.insert(wallet)
    suspend fun updateWallet(wallet: Wallet) = walletDao.update(wallet)
    suspend fun updateAllWallets(wallets: List<Wallet>) = walletDao.updateAll(wallets)
    suspend fun deleteWallet(wallet: Wallet) = walletDao.delete(wallet)

    suspend fun walletUsage(walletId: Long): WalletUsage = WalletUsage(
        transactions = transactionDao.countForWallet(walletId),
        recurring = recurringDao.countForWallet(walletId),
        templates = templateDao.countForWallet(walletId)
    )

    /**
     * Deletes the wallet and everything that points at it, atomically.
     *
     * With [moveToWalletId] its transactions (as source and as transfer target), recurring rules,
     * templates and wallet-linked loan events are re-pointed to that wallet; transfers that thereby
     * become wallet→same-wallet are dropped. When the target wallet has a DIFFERENT currency, moved
     * amounts are converted (rate(from, to) from the rate table, else the wallets' rates):
     *  - outgoing rows: amountMinor + transferFeeMinor; the original typed amount/currency is kept
     *    in originalAmountMinor/originalCurrency when those were empty;
     *  - transfers into the wallet: transferTargetAmountMinor (the credited amount) is converted;
     *  - recurring rules (in the wallet's currency) and templates: amountMinor.
     * Without it, its transactions (incl. transfers into it) and recurring rules are deleted,
     * templates forget the wallet, and loan events keep their history but leave the wallet.
     *
     * Goals linked to the wallet are unlinked and keep its last balance as their saved amount.
     *
     * Refuses to delete the last remaining wallet. Returns false when nothing was deleted.
     */
    suspend fun deleteWalletWithData(walletId: Long, moveToWalletId: Long?): Boolean {
        // Taken BEFORE the Room transaction: the live snapshot reads wallets / loan events through
        // Flows on other connections, which must not wait on our own transaction.
        val fx = snapshots.current()
        return db.withTransaction { deleteWalletInTransaction(walletId, moveToWalletId, fx) }
    }

    private suspend fun deleteWalletInTransaction(walletId: Long, moveToWalletId: Long?, fx: CurrencySnapshot): Boolean {
        if (walletDao.count() <= 1) return false
        val wallet = walletDao.getById(walletId) ?: return false
        val target = moveToWalletId?.takeIf { it != walletId }?.let { walletDao.getById(it) }

        unlinkGoals(wallet, fx)

        if (target != null) {
            if (target.currency != wallet.currency) {
                convertForMove(wallet, target, rateBetween(wallet, target))
            }
            transactionDao.moveSourceWallet(walletId, target.id)
            transactionDao.moveTransferTargetWallet(walletId, target.id)
            transactionDao.deleteSelfTransferTags(target.id)
            transactionDao.deleteSelfTransfers(target.id)
            recurringDao.moveWallet(walletId, target.id)
            templateDao.moveWallet(walletId, target.id)
            loanEventDao.moveWallet(walletId, target.id)
        } else {
            transactionDao.deleteTagsForWallet(walletId)
            transactionDao.deleteForWallet(walletId)
            recurringDao.deleteForWallet(walletId)
            templateDao.moveWallet(walletId, null)
            loanEventDao.moveWallet(walletId, null)
        }
        walletDao.deleteById(walletId)
        return true
    }

    /** New units of [to]'s currency per unit of [from]'s currency. */
    private fun rateBetween(from: Wallet, to: Wallet): Double {
        rates.rate(from.currency, to.currency)?.takeIf { it > 0.0 }?.let { return it }
        val f = from.exchangeRateToBase.takeIf { it > 0.0 } ?: 1.0
        val t = to.exchangeRateToBase.takeIf { it > 0.0 } ?: 1.0
        return f / t
    }

    /** Rewrites amounts stored in [from]'s currency into [to]'s, before the rows are re-pointed. */
    private suspend fun convertForMove(from: Wallet, to: Wallet, rate: Double) {
        fun conv(minor: Long): Long = (minor * rate).roundToLong()
        val wallets = walletDao.getAllOnce().associateBy { it.id }
        fun currencyOf(id: Long?): String? = id?.let { wallets[it]?.currency }

        val outgoing = transactionDao.getForSourceWallet(from.id).map { tx ->
            var out: Transaction = tx.copy(
                amountMinor = conv(tx.amountMinor),
                transferFeeMinor = conv(tx.transferFeeMinor),
                originalAmountMinor = tx.originalAmountMinor ?: tx.amountMinor,
                originalCurrency = tx.originalCurrency ?: from.currency
            )
            // Keep the exact credit of a same-currency transfer that used to be implicit.
            if (tx.type == TransactionType.TRANSFER && tx.transferTargetAmountMinor == null &&
                tx.transferTargetWalletId != from.id && currencyOf(tx.transferTargetWalletId) == from.currency
            ) {
                out = out.copy(transferTargetAmountMinor = tx.amountMinor)
            }
            out
        }
        if (outgoing.isNotEmpty()) transactionDao.updateAll(outgoing)

        val incoming = transactionDao.getTransfersInto(from.id).mapNotNull { tx ->
            // Self-transfers were handled above (and are dropped later when moved onto [to]).
            if (tx.walletId == from.id) return@mapNotNull null
            val oldCredit = tx.transferTargetAmountMinor
                ?: tx.amountMinor.takeIf { currencyOf(tx.walletId) == from.currency }
                ?: return@mapNotNull null // credit was converted from another currency; still derivable
            tx.copy(transferTargetAmountMinor = conv(oldCredit))
        }
        if (incoming.isNotEmpty()) transactionDao.updateAll(incoming)

        // Rules with their own currency keep it (they're converted when posted); legacy rules in the
        // wallet's currency are converted. A rule already in the target's currency becomes "wallet currency".
        val recurring = recurringDao.getForWallet(from.id).mapNotNull {
            when (it.currency) {
                null -> it.copy(amountMinor = conv(it.amountMinor))
                to.currency -> it.copy(currency = null)
                else -> null
            }
        }
        if (recurring.isNotEmpty()) recurringDao.updateAll(recurring)

        val templates = templateDao.getForWallet(from.id).map { it.copy(amountMinor = conv(it.amountMinor)) }
        if (templates.isNotEmpty()) templateDao.updateAll(templates)
    }

    /**
     * Goals mirroring [wallet] stop tracking it and keep EXACTLY the saved amount they were showing:
     * [CurrencySnapshot.goalSavedMinor] — the wallet balance including wallet-linked loan events and
     * converted cross-currency credits, in the goal's currency (the wallet's when it had none).
     */
    private suspend fun unlinkGoals(wallet: Wallet, fx: CurrencySnapshot) {
        val linked = savingsGoalDao.getLinkedTo(wallet.id)
        if (linked.isEmpty()) return
        val txs = transactionDao.getAllOnce()
        // A snapshot that predates the wallet (should not happen) still needs it to mirror the balance.
        val snapshot = if (fx.wallet(wallet.id) != null) fx
        else CurrencySnapshot(fx.baseCurrency, walletDao.getAllOnce(), loanEvents = loanEventDao.getAll())
        savingsGoalDao.updateAll(
            linked.map { g ->
                val cur = g.currency ?: wallet.currency
                val saved = snapshot.goalSavedMinor(g.copy(linkedWalletId = wallet.id, currency = cur), txs)
                g.copy(linkedWalletId = null, currency = cur, savedAmountMinor = saved.coerceAtLeast(0L))
            }
        )
    }
}

/**
 * The [CurrencySnapshot] the UI is currently showing (production: `BaseCurrencyConverter.current()`),
 * so data rewritten on wallet deletion matches what the user saw.
 */
fun interface CurrencySnapshotProvider {
    suspend fun current(): CurrencySnapshot
}
