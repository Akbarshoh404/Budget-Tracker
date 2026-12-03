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
    val note: String = ""
)

/** Event kind that opens a loan in [direction]. */
fun originEventKind(direction: DebtDirection): LoanEventKind =
    if (direction == DebtDirection.OWED_TO_ME) LoanEventKind.LENT else LoanEventKind.BORROWED

/** Event kind that pays back a loan in [direction]. */
fun repaymentEventKind(direction: DebtDirection): LoanEventKind =
    if (direction == DebtDirection.OWED_TO_ME) LoanEventKind.RECEIVED else LoanEventKind.PAID
