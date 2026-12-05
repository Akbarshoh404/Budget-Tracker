package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "🎯",
    val targetAmountMinor: Long,
    val savedAmountMinor: Long = 0L,
    val deadline: Long? = null,
    val colorHex: String = "#8B78FF",
    val celebratedMask: Int = 0,
    /** Currency symbol of the amounts. Null = legacy row, meaning the base currency. */
    val currency: String? = null,
    /**
     * When set, the goal tracks this wallet: its saved amount IS the wallet's balance (in the
     * wallet's currency) and it is not counted again in net worth. [savedAmountMinor] is unused.
     */
    val linkedWalletId: Long? = null
) {
    val targetMoney: Money get() = Money(targetAmountMinor)
    val savedMoney: Money get() = Money(savedAmountMinor)
}
