package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A repeating income / expense. [amountMinor] is denominated in [currency]; null (legacy rows and
 * rules entered in the wallet's own currency) means "the wallet's currency" (base for no wallet).
 * When [currency] differs from the wallet's, each posting converts at that day's rate and keeps
 * the rule amount in [Transaction.originalAmountMinor] / [Transaction.originalCurrency].
 */
@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amountMinor: Long,
    val type: TransactionType,
    val walletId: Long? = null,
    val frequency: RecurringFrequency,
    val startDate: Long,
    val endDate: Long? = null,
    val nextDue: Long,
    val note: String = "",
    val isPaused: Boolean = false,
    /** Currency symbol [amountMinor] is in (DB v9+); null = the wallet's currency. */
    val currency: String? = null
) {
    val money: Money get() = Money(amountMinor)
}
