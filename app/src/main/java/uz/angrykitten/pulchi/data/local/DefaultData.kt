package uz.angrykitten.pulchi.data.local

import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType

object DefaultData {

    /** The seeded "Cash" wallet in [currency] (the user's base currency). */
    fun defaultWallet(currency: String): Wallet = defaultWallet.copy(currency = currency, exchangeRateToBase = 1.0)

    /**
     * Seeded on DB creation, before onboarding has chosen a base currency. While it is still
     * empty, [uz.angrykitten.pulchi.data.fx.WalletCurrencyAligner] moves it to the base currency
     * (on app start and whenever the base currency changes), so entries don't land in "$".
     */
    val defaultWallet: Wallet = Wallet(
        name = "Cash",
        icon = "💵",
        startingBalanceMinor = 0L,
        currency = "$",
        exchangeRateToBase = 1.0,
        sortOrder = 0,
        isArchived = false,
        type = WalletType.CASH,
        colorHex = "#8B78FF"
    )

    val categories: List<Category> = listOf(
        // Expenses
        Category(name = "Food",          icon = "🍔", colorHex = "#FF6B6B", type = TransactionType.EXPENSE, isDefault = true, iconKey = "restaurant"),
        Category(name = "Transport",     icon = "🚗", colorHex = "#4ECDC4", type = TransactionType.EXPENSE, isDefault = true, iconKey = "directions_car"),
        Category(name = "Shopping",      icon = "🛍️", colorHex = "#A78BFA", type = TransactionType.EXPENSE, isDefault = true, iconKey = "shopping_bag"),
        Category(name = "Bills",         icon = "⚡",  colorHex = "#F5A623", type = TransactionType.EXPENSE, isDefault = true, iconKey = "bolt"),
        Category(name = "Health",        icon = "💊", colorHex = "#34D399", type = TransactionType.EXPENSE, isDefault = true, iconKey = "medical_services"),
        Category(name = "Entertainment", icon = "🎮", colorHex = "#60A5FA", type = TransactionType.EXPENSE, isDefault = true, iconKey = "sports_esports"),
        Category(name = "Education",     icon = "📚", colorHex = "#F472B6", type = TransactionType.EXPENSE, isDefault = true, iconKey = "menu_book"),
        Category(name = "Fitness",       icon = "🏋️", colorHex = "#FB923C", type = TransactionType.EXPENSE, isDefault = true, iconKey = "fitness_center"),
        Category(name = "Travel",        icon = "✈️",  colorHex = "#38BDF8", type = TransactionType.EXPENSE, isDefault = true, iconKey = "flight"),
        Category(name = "Other",         icon = "📦", colorHex = "#9CA3AF", type = TransactionType.EXPENSE, isDefault = true, iconKey = "category"),
        // Income
        Category(name = "Salary",    icon = "💼", colorHex = "#1DB87E", type = TransactionType.INCOME, isDefault = true, iconKey = "work"),
        Category(name = "Freelance", icon = "💻", colorHex = "#1DB87E", type = TransactionType.INCOME, isDefault = true, iconKey = "laptop"),
        Category(name = "Gift",      icon = "🎁", colorHex = "#1DB87E", type = TransactionType.INCOME, isDefault = true, iconKey = "card_giftcard"),
        Category(name = "Other",     icon = "💰", colorHex = "#1DB87E", type = TransactionType.INCOME, isDefault = true, iconKey = "payments")
    )
}
