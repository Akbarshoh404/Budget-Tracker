package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_limits")
data class BudgetLimit(
    @PrimaryKey val categoryId: Long,
    val monthlyLimitMinor: Long,
    val rolloverEnabled: Boolean = false
) {
    val money: Money get() = Money(monthlyLimitMinor)
}
