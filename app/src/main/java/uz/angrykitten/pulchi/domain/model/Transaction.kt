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
    val parentId: Long? = null,
    /** What the user typed when it was in another currency; [amountMinor] is the converted wallet amount. */
    val originalAmountMinor: Long? = null,
    /** Currency symbol of [originalAmountMinor] (e.g. "UZS"), or null when entered in the wallet currency. */
    val originalCurrency: String? = null
) {
    val money: Money get() = Money(amountMinor)
}
