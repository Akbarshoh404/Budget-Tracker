package uz.angrykitten.pulchi.ui.screens.split

import androidx.room.withTransaction
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/** What a split saved, for "Remind them" and Undo. */
data class FriendSplitOutcome(
    /** The expense (your share). */
    val expenseId: Long,
    /** One loan ("owed to me") per friend, same order as [shares]. */
    val debtIds: List<Long>,
    val shares: List<FriendShare>,
    /** Currency of every amount here (the wallet's). */
    val currency: String,
    /** What the bill was for (payee / category), used in reminders. */
    val label: String,
    /** The expense as it was before an existing transaction was split (null for a new one). */
    val previous: Transaction?
)

/**
 * Saves "Split with friends". The whole bill leaves the wallet: your share as an EXPENSE and each
 * friend's share as a LENT loan event on the same wallet (loan events with a walletId move the
 * wallet balance but are never income/expense — see CurrencySnapshot.walletBalanceMinor). So the
 * wallet drops by the full amount while spending only counts your part.
 */
@Singleton
class FriendSplitter @Inject constructor(
    private val db: AppDatabase,
    private val transactions: TransactionRepository,
    private val loans: LoanRepository,
    private val tags: CategoryTagRepository
) {
    /**
     * New bill [tx] (amount = the whole bill, in its wallet's [currency]) shared per [split].
     * Returns null when [split] isn't valid for that amount.
     */
    suspend fun saveNew(
        tx: Transaction,
        tagIds: List<Long>,
        split: FriendSplitResult,
        currency: String,
        label: String,
        loanNote: String
    ): FriendSplitOutcome? {
        if (!split.isValid || split.totalMinor != tx.amountMinor || tx.type != TransactionType.EXPENSE) return null
        return db.withTransaction {
            // The typed original was for the whole bill, not your part.
            val id = transactions.insert(tx.copy(id = 0L, amountMinor = split.myShareMinor, originalAmountMinor = null, originalCurrency = null))
            if (tagIds.isNotEmpty()) tags.setTagsForTransaction(id, tagIds)
            val debts = recordShares(split, tx, currency, loanNote)
            FriendSplitOutcome(id, debts, split.friends, currency, label, previous = null)
        }
    }

    /** Splits an already saved expense: its amount becomes your share, friends' shares become loans. */
    suspend fun splitExisting(
        transactionId: Long,
        split: FriendSplitResult,
        currency: String,
        label: String,
        loanNote: String
    ): FriendSplitOutcome? = db.withTransaction {
        val tx = transactions.getById(transactionId) ?: return@withTransaction null
        if (!split.isValid || split.totalMinor != tx.amountMinor || tx.type != TransactionType.EXPENSE) return@withTransaction null
        transactions.update(tx.copy(amountMinor = split.myShareMinor, originalAmountMinor = null, originalCurrency = null))
        val debts = recordShares(split, tx, currency, loanNote)
        FriendSplitOutcome(tx.id, debts, split.friends, currency, label, previous = tx)
    }

    /** Undo: removes the friends' loans and the new expense (or puts the old amount back). */
    suspend fun undo(outcome: FriendSplitOutcome) {
        db.withTransaction {
            outcome.debtIds.forEach { id -> db.debtDao().getById(id)?.let { loans.deleteDebtUndoable(it) } }
        }
        val prev = outcome.previous
        if (prev != null) transactions.update(prev) else transactions.deleteByIdsUndoable(listOf(outcome.expenseId))
    }

    private suspend fun recordShares(split: FriendSplitResult, tx: Transaction, currency: String, note: String): List<Long> =
        split.friends.map { share ->
            loans.recordLoan(
                personName = share.name,
                direction = DebtDirection.OWED_TO_ME,
                amountMinor = share.minor,
                date = tx.date,
                dueDate = null,
                note = note,
                currency = currency,
                walletId = tx.walletId
            )
        }
}
