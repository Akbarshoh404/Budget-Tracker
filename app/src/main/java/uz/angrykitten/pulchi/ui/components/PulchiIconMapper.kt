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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.ui.graphics.vector.ImageVector
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType

object PulchiIconMapper {

    /** Selectable icon keys. Stored in the `icon` string field of categories, wallets and goals. */
    val catalog: Map<String, ImageVector> = linkedMapOf(
        "food" to Icons.Rounded.Restaurant,
        "groceries" to Icons.Rounded.ShoppingCart,
        "cafe" to Icons.Rounded.LocalCafe,
        "transport" to Icons.Rounded.DirectionsCar,
        "shopping" to Icons.Rounded.ShoppingBag,
        "bills" to Icons.Rounded.Bolt,
        "home" to Icons.Rounded.Home,
        "health" to Icons.Rounded.MedicalServices,
        "fitness" to Icons.Rounded.FitnessCenter,
        "fun" to Icons.Rounded.SportsEsports,
        "education" to Icons.Rounded.School,
        "travel" to Icons.Rounded.Flight,
        "subscription" to Icons.Rounded.Subscriptions,
        "gift" to Icons.Rounded.CardGiftcard,
        "work" to Icons.Rounded.Work,
        "freelance" to Icons.Rounded.LaptopMac,
        "invest" to Icons.AutoMirrored.Rounded.TrendingUp,
        "savings" to Icons.Rounded.Savings,
        "cash" to Icons.Rounded.Payments,
        "card" to Icons.Rounded.CreditCard,
        "wallet" to Icons.Rounded.AccountBalanceWallet,
        "goal" to Icons.Rounded.Flag,
        "heart" to Icons.Rounded.Favorite,
        // [nav] keys for the suggested local categories (Mobile & internet, Kids, Celebrations, Charity).
        "phone" to Icons.Rounded.Smartphone,
        "kids" to Icons.Rounded.ChildCare,
        "celebration" to Icons.Rounded.Celebration,
        "charity" to Icons.Rounded.VolunteerActivism,
        "other" to Icons.Rounded.Category
    )

    /** Any stored icon string (catalog key, legacy emoji or blank) → vector icon. */
    fun iconFor(raw: String?, name: String = "", fallback: ImageVector = Icons.Rounded.Category): ImageVector {
        catalog[raw]?.let { return it }
        val guess = categoryIcon(name = name, rawIcon = raw.orEmpty())
        return if (guess == Icons.Rounded.Category) fallback else guess
    }


    fun categoryIcon(category: Category?): ImageVector {
        if (category == null) return Icons.Rounded.Category
        catalog[category.iconKey]?.let { return it }
        catalog[category.icon]?.let { return it }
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
            lower.contains("invest") || lower.contains("stock") || lower.contains("crypto") || rawIcon == "📈" -> Icons.AutoMirrored.Rounded.TrendingUp
            lower.contains("saving") || lower.contains("emerg") || rawIcon == "🐷" -> Icons.Rounded.Savings
            lower.contains("transfer") -> Icons.Rounded.SwapHoriz
            lower.contains("goal") || rawIcon == "🎯" -> Icons.Rounded.Flag
            rawIcon == "❤️" -> Icons.Rounded.Favorite
            else -> Icons.Rounded.Category
        }
    }

    fun walletIcon(wallet: Wallet?): ImageVector {
        if (wallet == null) return Icons.Rounded.AccountBalanceWallet
        catalog[wallet.icon]?.let { return it }
        return when (wallet.type) {
            WalletType.CASH -> Icons.Rounded.Payments
            WalletType.CARD -> Icons.Rounded.CreditCard
            WalletType.SAVINGS -> Icons.Rounded.Savings
            WalletType.CUSTOM -> Icons.Rounded.AccountBalanceWallet
        }
    }

    fun goalIcon(raw: String?, name: String = ""): ImageVector = iconFor(raw, name, Icons.Rounded.Flag)

    fun recurringFallbackIcon(): ImageVector = Icons.Rounded.Repeat
}
