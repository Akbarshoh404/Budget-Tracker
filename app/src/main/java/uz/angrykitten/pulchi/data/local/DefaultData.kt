package uz.angrykitten.pulchi.data.local

import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType

object DefaultData {

    val categories: List<Category> = listOf(
        // Expenses
        Category(name = "Food",          icon = "🍔", colorHex = "#FF6B6B", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Transport",     icon = "🚗", colorHex = "#4ECDC4", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Shopping",      icon = "🛍️", colorHex = "#A78BFA", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Bills",         icon = "⚡",  colorHex = "#F5A623", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Health",        icon = "💊", colorHex = "#34D399", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Entertainment", icon = "🎮", colorHex = "#60A5FA", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Education",     icon = "📚", colorHex = "#F472B6", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Fitness",       icon = "🏋️", colorHex = "#FB923C", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Travel",        icon = "✈️",  colorHex = "#38BDF8", type = TransactionType.EXPENSE, isDefault = true),
        Category(name = "Other",         icon = "📦", colorHex = "#9CA3AF", type = TransactionType.EXPENSE, isDefault = true),
        // Income
        Category(name = "Salary",    icon = "💼", colorHex = "#00E5A0", type = TransactionType.INCOME, isDefault = true),
        Category(name = "Freelance", icon = "💻", colorHex = "#00E5A0", type = TransactionType.INCOME, isDefault = true),
        Category(name = "Gift",      icon = "🎁", colorHex = "#00E5A0", type = TransactionType.INCOME, isDefault = true),
        Category(name = "Other",     icon = "💰", colorHex = "#00E5A0", type = TransactionType.INCOME, isDefault = true)
    )
}
