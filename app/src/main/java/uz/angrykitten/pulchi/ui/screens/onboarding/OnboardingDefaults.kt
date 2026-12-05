package uz.angrykitten.pulchi.ui.screens.onboarding

import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import java.util.Locale

/** Pure onboarding defaults (unit-tested): region → base currency, and the starter wallet plan. */
object OnboardingDefaults {

    private val euroRegions = setOf(
        "AT", "BE", "CY", "DE", "EE", "ES", "FI", "FR", "GR", "HR", "IE", "IT",
        "LT", "LU", "LV", "MT", "NL", "PT", "SI", "SK"
    )

    /** The base currency (stored symbol) to preselect for an ISO 3166 region; "$" when unknown. */
    fun currencyForRegion(region: String?): String = when (region?.trim()?.uppercase(Locale.ROOT)) {
        "UZ" -> "UZS"
        "RU" -> "₽"
        "KZ" -> "₸"
        "TR" -> "₺"
        "IN" -> "₹"
        "KR" -> "₩"
        "JP" -> "¥"
        "GB" -> "£"
        in euroRegions -> "€"
        else -> "$"
    }

    /**
     * The most trustworthy region signal: SIM country, then network country, then the system
     * locale's region (a phone in English often still says "US" there). Blank values are skipped.
     */
    fun pickRegion(simCountry: String?, networkCountry: String?, localeCountry: String?): String? =
        listOf(simCountry, networkCountry, localeCountry)
            .firstOrNull { !it.isNullOrBlank() && it.trim().length == 2 }
            ?.trim()?.uppercase(Locale.ROOT)

    /** What the "Your wallets" step asks for. Balances are minor units in each wallet's currency. */
    data class WalletPlan(
        val cashBalanceMinor: Long = 0L,
        val cardEnabled: Boolean = true,
        val cardBalanceMinor: Long = 0L,
        val savingsEnabled: Boolean = false,
        val savingsBalanceMinor: Long = 0L
    )

    /** Localized names the new wallets are created with (the seeded Cash wallet keeps its name). */
    data class WalletNames(val card: String, val savings: String)

    /** Result of [planWallets]: rows to update and rows to insert. */
    data class WalletChanges(val updates: List<Wallet>, val inserts: List<Wallet>)

    /** Currency of the optional savings wallet. */
    const val SAVINGS_CURRENCY = "$"

    /**
     * Turns the user's answers into wallet writes. The seeded Cash wallet (or a new one if it was
     * deleted) gets the cash balance; Card and USD savings are created unless a wallet of that type
     * and name already exists (then only its balance is updated). [usdToBaseRate] = base units per $.
     */
    fun planWallets(
        existing: List<Wallet>,
        baseCurrency: String,
        plan: WalletPlan,
        names: WalletNames,
        usdToBaseRate: Double?
    ): WalletChanges {
        val updates = mutableListOf<Wallet>()
        val inserts = mutableListOf<Wallet>()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var order = nextOrder

        val cash = existing.firstOrNull { it.type == WalletType.CASH && !it.isArchived }
        if (cash != null) {
            if (cash.startingBalanceMinor != plan.cashBalanceMinor) {
                updates += cash.copy(startingBalanceMinor = plan.cashBalanceMinor.coerceAtLeast(0L))
            }
        } else {
            inserts += Wallet(
                name = "Cash", icon = "cash", type = WalletType.CASH, currency = baseCurrency,
                exchangeRateToBase = 1.0, startingBalanceMinor = plan.cashBalanceMinor.coerceAtLeast(0L),
                sortOrder = order++, colorHex = "#8B78FF"
            )
        }

        if (plan.cardEnabled) {
            val card = existing.firstOrNull { it.type == WalletType.CARD && it.name.equals(names.card, ignoreCase = true) }
            if (card != null) {
                if (card.startingBalanceMinor != plan.cardBalanceMinor) {
                    updates += card.copy(startingBalanceMinor = plan.cardBalanceMinor.coerceAtLeast(0L))
                }
            } else {
                inserts += Wallet(
                    name = names.card, icon = "card", type = WalletType.CARD, currency = baseCurrency,
                    exchangeRateToBase = 1.0, startingBalanceMinor = plan.cardBalanceMinor.coerceAtLeast(0L),
                    sortOrder = order++, colorHex = "#4ECDC4"
                )
            }
        }

        if (plan.savingsEnabled) {
            val rate = if (baseCurrency == SAVINGS_CURRENCY) 1.0 else (usdToBaseRate?.takeIf { it > 0.0 } ?: 1.0)
            val savings = existing.firstOrNull {
                it.type == WalletType.SAVINGS && it.currency == SAVINGS_CURRENCY && it.name.equals(names.savings, ignoreCase = true)
            }
            if (savings != null) {
                if (savings.startingBalanceMinor != plan.savingsBalanceMinor) {
                    updates += savings.copy(startingBalanceMinor = plan.savingsBalanceMinor.coerceAtLeast(0L))
                }
            } else {
                inserts += Wallet(
                    name = names.savings, icon = "savings", type = WalletType.SAVINGS, currency = SAVINGS_CURRENCY,
                    exchangeRateToBase = rate, startingBalanceMinor = plan.savingsBalanceMinor.coerceAtLeast(0L),
                    sortOrder = order, colorHex = "#34D399"
                )
            }
        }
        return WalletChanges(updates, inserts)
    }
}
