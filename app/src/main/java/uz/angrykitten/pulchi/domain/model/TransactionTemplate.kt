package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(tableName = "transaction_templates")
data class TransactionTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Double,
    val categoryId: Long,
    val type: TransactionType,
    val note: String = ""
)
