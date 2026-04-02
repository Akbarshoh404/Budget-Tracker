package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val totalAmount: Double,
    val remainingAmount: Double,
    val interestRate: Double = 0.0,
    val dueDate: Long? = null,
    val colorHex: String = "#FF5C5C"
)
