package uz.angrykitten.pulchi.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType

object PulchiIconMapper {

    fun categoryIcon(category: Category?): ImageVector {
        if (category == null) return Icons.Rounded.Category
        return categoryIcon(name = category.name, rawIcon = category.icon)
    }

    fun categoryIcon(name: String, rawIcon: String = ""): ImageVector {
        val lower = name.lowercase()
        return when {
            lower.contains("bill") || lower.contains("util") || lower.contains("electr") || rawIcon == "⚡" -> Icons.Rounded.Bolt
            lower.contains("educat") || lower.contains("book") || lower.contains("school") || rawIcon == "📚" -> Icons.Rounded.School
            lower.contains("entertain") || lower.contains("game") || lower.contains("movie") || rawIcon == "🎮" -> Icons.Rounded.SportsEsports
            lower.contains("coffee") || lower.contains("cafe") || rawIcon == "☕" -> Icons.Rounded.LocalCafe
            lower.contains("grocer") || lower.contains("market") || rawIcon == "🛒" -> Icons.Rounded.ShoppingCart
            lower.contains("food") || lower.contains("dining") || lower.contains("restaur") || rawIcon == "🍔" || rawIcon == "🍽️" -> Icons.Rounded.Restaurant
            lower.contains("transport") || lower.contains("car") || lower.contains("taxi") || lower.contains("fuel") || rawIcon == "🚗" -> Icons.Rounded.DirectionsCar
            lower.contains("fitness") || lower.contains("gym") || lower.contains("sport") || rawIcon == "🏋️" || rawIcon == "💪" -> Icons.Rounded.FitnessCenter
            lower.contains("health") || lower.contains("med") || lower.contains("pharm") || rawIcon == "💊" || rawIcon == "🏥" -> Icons.Rounded.MedicalServices
            lower.contains("shop") || lower.contains("cloth") || rawIcon == "🛍️" || rawIcon == "👕" -> Icons.Rounded.ShoppingBag
            lower.contains("travel") || lower.contains("flight") || lower.contains("vacat") || rawIcon == "✈️" -> Icons.Rounded.Flight
            lower.contains("home") || lower.contains("rent") || lower.contains("hous") || rawIcon == "🏠" -> Icons.Rounded.Home
            lower.contains("sub") || rawIcon == "🔁" -> Icons.Rounded.Subscriptions
            lower.contains("salary") || lower.contains("work") || lower.contains("paycheck") || rawIcon == "💼" -> Icons.Rounded.Work
            lower.contains("freelance") || lower.contains("tech") || lower.contains("laptop") || rawIcon == "💻" -> Icons.Rounded.LaptopMac
            lower.contains("gift") || lower.contains("bonus") || rawIcon == "🎁" -> Icons.Rounded.CardGiftcard
            lower.contains("invest") || lower.contains("stock") || lower.contains("crypto") || rawIcon == "📈" -> Icons.Rounded.TrendingUp
            lower.contains("saving") || lower.contains("emerg") || rawIcon == "🐷" -> Icons.Rounded.Savings
            lower.contains("transfer") -> Icons.Rounded.SwapHoriz
            lower.contains("goal") || rawIcon == "🎯" -> Icons.Rounded.Flag
            rawIcon == "❤️" -> Icons.Rounded.Favorite
            else -> Icons.Rounded.Category
        }
    }

    fun walletIcon(wallet: Wallet?): ImageVector {
        if (wallet == null) return Icons.Rounded.AccountBalanceWallet
        return when (wallet.type) {
            WalletType.CASH -> Icons.Rounded.Payments
            WalletType.CARD -> Icons.Rounded.CreditCard
            WalletType.SAVINGS -> Icons.Rounded.Savings
            WalletType.CUSTOM -> Icons.Rounded.AccountBalanceWallet
        }
    }

    fun recurringFallbackIcon(): ImageVector = Icons.Rounded.Repeat
}
