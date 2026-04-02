package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amount: Double,
    val type: TransactionType,
    val walletId: Long? = null,
    val frequency: RecurringFrequency,
    val startDate: Long,
    val endDate: Long? = null,
    val nextDue: Long,
    val note: String = "",
    val isPaused: Boolean = false
)
