package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(
    tableName = "transaction_tags",
    primaryKeys = ["transactionId", "tagId"]
)
data class TransactionTag(
    val transactionId: Long,
    val tagId: Long
)
