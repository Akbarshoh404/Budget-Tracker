package uz.angrykitten.pulchi.ui.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Wallet

/**
 * Built-in categories and the default wallet are stored with English names. Show them in the
 * app language as long as the user hasn't renamed them; user-created names are shown as typed.
 */
private val defaultNameRes: Map<String, Int> = mapOf(
    "food" to R.string.default_name_food,
    "transport" to R.string.default_name_transport,
    "shopping" to R.string.default_name_shopping,
    "bills" to R.string.default_name_bills,
    "health" to R.string.default_name_health,
    "entertainment" to R.string.default_name_entertainment,
    "education" to R.string.default_name_education,
    "fitness" to R.string.default_name_fitness,
    "travel" to R.string.default_name_travel,
    "other" to R.string.default_name_other,
    "salary" to R.string.default_name_salary,
    "freelance" to R.string.default_name_freelance,
    "gift" to R.string.default_name_gift,
    "cash" to R.string.default_name_cash,
    // [nav] suggested local categories (DefaultData.suggestedCategories)
    "groceries" to R.string.nav_default_groceries,
    "mobile & internet" to R.string.nav_default_mobile,
    "utilities" to R.string.nav_default_utilities,
    "rent" to R.string.nav_default_rent,
    "kids" to R.string.nav_default_kids,
    "celebrations" to R.string.nav_default_celebrations,
    "charity" to R.string.nav_default_charity
)

@StringRes
fun defaultNameRes(name: String): Int? = defaultNameRes[name.trim().lowercase()]

/** Localized display name for a category (built-in English names are translated). */
@Composable
fun displayName(category: Category?): String {
    if (category == null) return ""
    val res = if (category.isDefault) defaultNameRes(category.name) else null
    return res?.let { stringResource(it) } ?: category.name
}

/** Localized display name for a wallet (the seeded "Cash" wallet is translated). */
@Composable
fun displayName(wallet: Wallet?): String {
    if (wallet == null) return ""
    val res = if (wallet.name.equals("Cash", ignoreCase = true)) defaultNameRes(wallet.name) else null
    return res?.let { stringResource(it) } ?: wallet.name
}

/** Same rule for places that only have a raw name string (e.g. chart labels). */
@Composable
fun displayCategoryName(name: String): String =
    defaultNameRes(name)?.let { stringResource(it) } ?: name
