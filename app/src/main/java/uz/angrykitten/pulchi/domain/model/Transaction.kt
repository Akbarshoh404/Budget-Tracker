package uz.angrykitten.pulchi.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One money movement. [amountMinor] is in the WALLET's currency.
 *
 * Split expenses (DB v6+): there is NO parent row. Each part is an ordinary transaction and
 * the parts share [splitGroupId]; [parentId] is legacy and always null for new rows.
 */
@Entity(
    tableName = "transactions",
    indices = [
        Index("date"),
        Index("walletId"),
        Index("categoryId"),
        Index("transferTargetWalletId"),
        Index("splitGroupId")
    ]
)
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
    val originalCurrency: String? = null,
    /**
     * For TRANSFERs: what was credited to the target wallet, in the TARGET wallet's currency.
     * Null = legacy row / same currency; the credit is then derived from [amountMinor].
     */
    val transferTargetAmountMinor: Long? = null
) {
    val money: Money get() = Money(amountMinor)

    /**
     * Lowercased payee + note for case-insensitive (Cyrillic too) search; see [TransactionSearchKey].
     * Derived data: kept out of equals / copy and recomputed by every TransactionDao write.
     */
    @ColumnInfo(defaultValue = "")
    var searchKey: String = ""
}
