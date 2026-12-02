package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val type: TransactionType,
    val categoryId: Long,
    val note: String = "",
    val payee: String = "",
    val date: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val walletId: Long? = null,
    val transferTargetWalletId: Long? = null,
    val transferFeeMinor: Long = 0L,
    val splitGroupId: String? = null,
    val parentId: Long? = null
) {
    val money: Money get() = Money(amountMinor)
}
