package uz.angrykitten.pulchi.domain.model

import androidx.room.*

@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val startingBalance: Double = 0.0,
    val currency: String = "$"
)
