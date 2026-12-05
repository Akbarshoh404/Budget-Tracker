package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DebtDirection { I_OWE, OWED_TO_ME }

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val totalAmountMinor: Long,
    val remainingAmountMinor: Long,
    val interestRate: Double = 0.0,
    val dueDate: Long? = null,
    val colorHex: String = "#EB5353",
    val direction: DebtDirection = DebtDirection.I_OWE,
    /** Currency symbol of the amounts. Null = legacy row, meaning the base currency. */
    val currency: String? = null
) {
    val totalMoney: Money get() = Money(totalAmountMinor)
    val remainingMoney: Money get() = Money(remainingAmountMinor)
}
