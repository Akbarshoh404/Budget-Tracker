package uz.angrykitten.pulchi.ui.screens.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.local.DefaultData
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.screens.budgets.OverallBudget

class OnboardingDefaultsTest {

    // ── Region → base currency ──

    @Test
    fun `regions map to their currency`() {
        assertEquals("UZS", OnboardingDefaults.currencyForRegion("UZ"))
        assertEquals("UZS", OnboardingDefaults.currencyForRegion("uz"))
        assertEquals("₽", OnboardingDefaults.currencyForRegion("RU"))
        assertEquals("₸", OnboardingDefaults.currencyForRegion("kz"))
        assertEquals("€", OnboardingDefaults.currencyForRegion("DE"))
        assertEquals("£", OnboardingDefaults.currencyForRegion("GB"))
        assertEquals("$", OnboardingDefaults.currencyForRegion("US"))
        assertEquals("$", OnboardingDefaults.currencyForRegion("TJ"))
        assertEquals("$", OnboardingDefaults.currencyForRegion(null))
    }

    @Test
    fun `sim country beats network and locale, blanks skipped`() {
        assertEquals("UZ", OnboardingDefaults.pickRegion("uz", "ru", "US"))
        assertEquals("RU", OnboardingDefaults.pickRegion("", "ru", "US"))
        assertEquals("US", OnboardingDefaults.pickRegion(null, " ", "US"))
        assertNull(OnboardingDefaults.pickRegion(null, null, ""))
    }

    // ── Starter wallets ──

    private val names = OnboardingDefaults.WalletNames(card = "Card", savings = "Dollar savings")
    private val seededCash = Wallet(id = 1, name = "Cash", icon = "💵", currency = "UZS", type = WalletType.CASH)

    @Test
    fun `cash balance updates the seeded wallet and card is created in base currency`() {
        val changes = OnboardingDefaults.planWallets(
            existing = listOf(seededCash),
            baseCurrency = "UZS",
            plan = OnboardingDefaults.WalletPlan(cashBalanceMinor = 50_000_00, cardBalanceMinor = 1_200_000_00),
            names = names,
            usdToBaseRate = 12_700.0
        )
        assertEquals(listOf(seededCash.copy(startingBalanceMinor = 50_000_00)), changes.updates)
        assertEquals(1, changes.inserts.size)
        val card = changes.inserts.single()
        assertEquals(WalletType.CARD, card.type)
        assertEquals("UZS", card.currency)
        assertEquals(1_200_000_00L, card.startingBalanceMinor)
        assertEquals(1, card.sortOrder)
    }

    @Test
    fun `usd savings uses the dollar rate and nothing is touched when unchanged`() {
        val changes = OnboardingDefaults.planWallets(
            existing = listOf(seededCash),
            baseCurrency = "UZS",
            plan = OnboardingDefaults.WalletPlan(cardEnabled = false, savingsEnabled = true, savingsBalanceMinor = 300_00),
            names = names,
            usdToBaseRate = 12_700.0
        )
        assertTrue(changes.updates.isEmpty())
        val savings = changes.inserts.single()
        assertEquals("$", savings.currency)
        assertEquals(12_700.0, savings.exchangeRateToBase, 0.0)
        assertEquals(WalletType.SAVINGS, savings.type)
    }

    @Test
    fun `existing card is updated not duplicated and a missing cash wallet is recreated`() {
        val card = Wallet(id = 5, name = "card", icon = "card", type = WalletType.CARD, currency = "UZS", sortOrder = 3)
        val changes = OnboardingDefaults.planWallets(
            existing = listOf(card),
            baseCurrency = "UZS",
            plan = OnboardingDefaults.WalletPlan(cashBalanceMinor = 10_00, cardBalanceMinor = 20_00),
            names = names,
            usdToBaseRate = null
        )
        assertEquals(listOf(card.copy(startingBalanceMinor = 20_00)), changes.updates)
        val cash = changes.inserts.single()
        assertEquals(WalletType.CASH, cash.type)
        assertEquals(4, cash.sortOrder)
    }

    // ── Overall budget ──

    @Test
    fun `overall budget wins over category limits when set`() {
        assertEquals(5_000_00L, OverallBudget.effectiveTotal(5_000_00L, 3_000_00L))
        assertEquals(3_000_00L, OverallBudget.effectiveTotal(0L, 3_000_00L))
        assertEquals(0L, OverallBudget.effectiveTotal(0L, 0L))
    }

    @Test
    fun `unallocated and progress`() {
        assertEquals(2_000_00L, OverallBudget.unallocated(5_000_00L, 3_000_00L))
        assertEquals(-1_000_00L, OverallBudget.unallocated(2_000_00L, 3_000_00L))
        assertEquals(0L, OverallBudget.unallocated(0L, 3_000_00L))
        assertEquals(0.5f, OverallBudget.progress(50, 100), 0.0001f)
        assertEquals(1f, OverallBudget.progress(500, 100), 0.0001f)
        assertEquals(0f, OverallBudget.progress(500, 0), 0.0001f)
    }

    // ── Suggested categories ──

    @Test
    fun `new installs seed the local categories and missing ones are detected by name`() {
        val seeded = DefaultData.categories.map { it.name }
        DefaultData.suggestedCategories.forEach { assertTrue(it.name in seeded) }
        assertTrue(DefaultData.missingSuggested(DefaultData.categories).isEmpty())

        val old = listOf(
            Category(name = "groceries", icon = "", colorHex = "#000000", type = TransactionType.EXPENSE),
            // Same name as an income category doesn't count.
            Category(name = "Rent", icon = "", colorHex = "#000000", type = TransactionType.INCOME)
        )
        val missing = DefaultData.missingSuggested(old).map { it.name }
        assertTrue("Groceries" !in missing)
        assertTrue("Rent" in missing)
        assertEquals(DefaultData.suggestedCategories.size - 1, missing.size)
    }
}
