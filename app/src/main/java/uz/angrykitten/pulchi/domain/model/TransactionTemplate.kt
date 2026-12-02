package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transaction_templates")
data class TransactionTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val categoryId: Long,
    val type: TransactionType,
    val note: String = "",
    val walletId: Long? = null
) {
    val money: Money get() = Money(amountMinor)
}
