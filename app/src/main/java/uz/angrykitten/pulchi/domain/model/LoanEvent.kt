package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** RECEIVED = they paid me back, PAID = I paid them back. */
enum class LoanEventKind { LENT, BORROWED, RECEIVED, PAID }

/** One entry in the lend/borrow history of a person (keyed by [personKey]). */
@Entity(tableName = "loan_events", indices = [Index("personKey"), Index("debtId")])
data class LoanEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personKey: String,
    val debtId: Long?,
    val kind: LoanEventKind,
    val amountMinor: Long,
    val date: Long,
    val note: String = "",
    /** Currency symbol of [amountMinor]. Null = legacy row, meaning the base currency. */
    val currency: String? = null,
    /**
     * Wallet the money physically moved through, if any. LENT / PAID take it out of the wallet,
     * BORROWED / RECEIVED put it in. It changes the wallet's balance but is never income/expense.
     */
    val walletId: Long? = null
)

/** Sign of this event's effect on its wallet's balance: -1 (money out) or +1 (money in). */
val LoanEventKind.walletSign: Int
    get() = when (this) {
        LoanEventKind.LENT, LoanEventKind.PAID -> -1
        LoanEventKind.BORROWED, LoanEventKind.RECEIVED -> 1
    }

/** Event kind that opens a loan in [direction]. */
fun originEventKind(direction: DebtDirection): LoanEventKind =
    if (direction == DebtDirection.OWED_TO_ME) LoanEventKind.LENT else LoanEventKind.BORROWED

/** Event kind that pays back a loan in [direction]. */
fun repaymentEventKind(direction: DebtDirection): LoanEventKind =
    if (direction == DebtDirection.OWED_TO_ME) LoanEventKind.RECEIVED else LoanEventKind.PAID
