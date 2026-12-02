package uz.angrykitten.pulchi.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class WalletType { CASH, CARD, SAVINGS, CUSTOM }

@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val startingBalanceMinor: Long = 0L,
    val currency: String = "$",
    val exchangeRateToBase: Double = 1.0,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val type: WalletType = WalletType.CASH,
    val colorHex: String = "#8B78FF"
) {
    val startingMoney: Money get() = Money(startingBalanceMinor)
}
