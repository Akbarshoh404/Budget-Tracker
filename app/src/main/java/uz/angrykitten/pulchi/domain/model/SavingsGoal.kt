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
    val celebratedMask: Int = 0
) {
    val targetMoney: Money get() = Money(targetAmountMinor)
    val savedMoney: Money get() = Money(savedAmountMinor)
}
