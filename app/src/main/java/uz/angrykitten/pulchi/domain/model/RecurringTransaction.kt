package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    val isPaused: Boolean = false
) {
    val money: Money get() = Money(amountMinor)
}
