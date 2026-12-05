package uz.angrykitten.pulchi.ui.screens.transactions.entry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.datastore.EntryTypeDefaults
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

class EntryFormStateTest {

    // Bundled rates: 1 $ = 12,700 UZS.
    private val usd = Wallet(id = 1, name = "Cash $", icon = "cash", currency = "$")
    private val uzs = Wallet(id = 2, name = "Card", icon = "card", currency = "UZS")
    private val usd2 = Wallet(id = 3, name = "Savings $", icon = "cash", currency = "$")
    private val env = EntryEnv(listOf(usd, uzs, usd2), baseCurrency = "$", rates = RateTable.Bundled)

    private val food = Category(id = 10, name = "Food", icon = "x", colorHex = "#000", type = TransactionType.EXPENSE, iconKey = "restaurant")
    private val transport = Category(id = 11, name = "Transport", icon = "x", colorHex = "#000", type = TransactionType.EXPENSE, iconKey = "directions_car")
    private val bills = Category(id = 12, name = "Bills", icon = "x", colorHex = "#000", type = TransactionType.EXPENSE, iconKey = "bolt")
    private val cats = listOf(food, transport, bills)

    private fun expense(walletId: Long = 2, vararg keys: String): EntryFormState {
        var s = EntryFormState(tab = EntryTab.EXPENSE, walletId = walletId, targetWalletId = 1, categoryId = food.id, dateMillis = 1_000L)
        keys.forEach { s = s.withKey(it, env) }
        return s
    }

    private fun EntryFormState.plan() = buildPlan(env, repayDirection = null, fallbackCategoryId = 1L, now = 5L)

    // ── Save building ──

    @Test fun `new expense in wallet currency stores the typed amount`() {
        val s = expense(2, "2", "5", "000").withPayee("Korzinka ")
        val plan = s.plan() as EntrySavePlan.Insert
        assertEquals(25_000_00L, plan.tx.amountMinor)
        assertEquals(TransactionType.EXPENSE, plan.tx.type)
        assertEquals("Korzinka", plan.tx.payee)
        assertNull(plan.tx.originalAmountMinor)
        assertNull(plan.tx.originalCurrency)
        assertEquals(5L, plan.tx.createdAt)
    }

    @Test fun `amount typed in another currency is converted to the wallet and the original kept`() {
        val s = expense(2).withEntryCurrency("$", env).withKey("1", env).withKey("0", env).withKey("0", env)
        val plan = s.plan() as EntrySavePlan.Insert
        assertEquals(1_270_000_00L, plan.tx.amountMinor)
        assertEquals(100_00L, plan.tx.originalAmountMinor)
        assertEquals("$", plan.tx.originalCurrency)
    }

    @Test fun `invalid form builds no plan`() {
        assertNull(expense(2).plan())
        assertNull(expense(2, "5").copy(categoryId = null).plan())
    }

    // ── Edit drift ──

    private val savedConverted = Transaction(
        id = 7, amountMinor = 1_260_000_00L, type = TransactionType.EXPENSE, categoryId = food.id, date = 100L,
        walletId = 2, createdAt = 50L, originalAmountMinor = 100_00L, originalCurrency = "$", payee = "Rent"
    )

    @Test fun `editing without touching the amount keeps the stored amount (no rate drift)`() {
        val s = EntryFormState.restoredFrom(savedConverted, listOf(3L), env).withNote("paid")
        val plan = s.plan() as EntrySavePlan.Update
        assertEquals(1_260_000_00L, plan.tx.amountMinor) // not today's 1,270,000
        assertEquals(100_00L, plan.tx.originalAmountMinor)
        assertEquals("$", plan.tx.originalCurrency)
        assertEquals("paid", plan.tx.note)
        assertEquals(50L, plan.tx.createdAt)
        assertEquals(savedConverted, plan.previous)
        assertEquals(listOf(3L), plan.previousTagIds)
    }

    @Test fun `editing the amount re-converts at the current rate`() {
        val s = EntryFormState.restoredFrom(savedConverted, emptyList(), env).withBackspace(env).withBackspace(env).withKey("2", env).withKey("0", env)
        assertEquals("120", s.amountExpr)
        val plan = s.plan() as EntrySavePlan.Update
        assertEquals(120L * 12_700L * 100L, plan.tx.amountMinor)
        assertEquals(120_00L, plan.tx.originalAmountMinor)
    }

    @Test fun `typing the same amount again still keeps the stored amount`() {
        val s = EntryFormState.restoredFrom(savedConverted, emptyList(), env).clearAmount().withKey("1", env).withKey("0", env).withKey("0", env)
        assertEquals(1_260_000_00L, (s.plan() as EntrySavePlan.Update).tx.amountMinor)
    }

    @Test fun `moving a non-converted dollar amount to a UZS wallet converts it`() {
        val tx = Transaction(id = 8, amountMinor = 100_00L, type = TransactionType.EXPENSE, categoryId = food.id, date = 1L, walletId = 1)
        val s = EntryFormState.restoredFrom(tx, emptyList(), env).withWallet(2, env)
        assertEquals("$", s.entryCurrency)
        val plan = s.plan() as EntrySavePlan.Update
        assertEquals(1_270_000_00L, plan.tx.amountMinor) // not 100 UZS
        assertEquals(2L, plan.tx.walletId)
        assertEquals(100_00L, plan.tx.originalAmountMinor)
        assertEquals("$", plan.tx.originalCurrency)
    }

    @Test fun `moving to a wallet in the same currency changes nothing but the wallet`() {
        val tx = Transaction(id = 8, amountMinor = 100_00L, type = TransactionType.EXPENSE, categoryId = food.id, date = 1L, walletId = 1)
        val s = EntryFormState.restoredFrom(tx, emptyList(), env).withWallet(3, env)
        assertNull(s.entryCurrency)
        val plan = s.plan() as EntrySavePlan.Update
        assertEquals(100_00L, plan.tx.amountMinor)
        assertNull(plan.tx.originalCurrency)
    }

    @Test fun `converted entry moved back to its typed currency stops converting`() {
        val s = EntryFormState.restoredFrom(savedConverted, emptyList(), env).withWallet(1, env)
        assertNull(s.entryCurrency)
        val plan = s.plan() as EntrySavePlan.Update
        assertEquals(100_00L, plan.tx.amountMinor)
        assertNull(plan.tx.originalAmountMinor)
    }

    // ── Exchange transfers ──

    private fun transfer(): EntryFormState =
        EntryFormState(tab = EntryTab.TRANSFER, walletId = 1, targetWalletId = 2, dateMillis = 1L)
            .withKey("1", env).withKey("0", env).withKey("0", env)

    @Test fun `cross-currency transfer prefills received from the rate`() {
        val a = transfer().amounts(env)
        assertTrue(a.crossCurrency)
        assertEquals("UZS", a.targetCurrency)
        assertEquals(1_270_000_00L, a.receivedMinor)
        assertEquals(12_700.0, a.effectiveRate!!, 0.0001)
        val plan = transfer().plan() as EntrySavePlan.Insert
        assertEquals(100_00L, plan.tx.amountMinor)
        assertEquals(1_270_000_00L, plan.tx.transferTargetAmountMinor)
        assertEquals(1L, plan.tx.categoryId) // fallback category for transfers
    }

    @Test fun `typed received amount is stored and gives the effective rate`() {
        var s = transfer().withFocus(AmountTarget.Received)
        "1285000".forEach { s = s.withKey(it.toString(), env) }
        val a = s.amounts(env)
        assertEquals(1_285_000_00L, a.receivedMinor)
        assertEquals(12_850.0, a.effectiveRate!!, 0.0001)
        assertEquals(1_285_000_00L, (s.plan() as EntrySavePlan.Insert).tx.transferTargetAmountMinor)
        // UZS has no decimals: "." does nothing in the received field.
        assertEquals(s.receivedExpr, s.withKey(".", env).receivedExpr)
    }

    @Test fun `typed received survives a change of the sent amount, auto received does not`() {
        var typed = transfer().withFocus(AmountTarget.Received).withKey("5", env).withFocus(AmountTarget.Main).withKey("0", env)
        assertEquals(5_00L, typed.amounts(env).receivedMinor)
        val auto = transfer().withKey("0", env)
        assertEquals(12_700_000_00L, auto.amounts(env).receivedMinor)
        typed = typed.withWallet(3, env) // new wallets: typed value no longer applies
        assertNull(typed.receivedExpr)
    }

    @Test fun `same-currency transfer stores no received amount`() {
        val s = EntryFormState(tab = EntryTab.TRANSFER, walletId = 1, targetWalletId = 3, dateMillis = 1L).withKey("5", env)
        assertFalse(s.amounts(env).crossCurrency)
        assertNull((s.plan() as EntrySavePlan.Insert).tx.transferTargetAmountMinor)
    }

    @Test fun `editing a transfer restores and keeps its received amount`() {
        val tx = Transaction(
            id = 9, amountMinor = 100_00L, type = TransactionType.TRANSFER, categoryId = 4, date = 1L,
            walletId = 1, transferTargetWalletId = 2, transferTargetAmountMinor = 1_280_000_00L
        )
        val s = EntryFormState.restoredFrom(tx, emptyList(), env)
        assertEquals("1280000", s.receivedExpr)
        val plan = s.withNote("x").plan() as EntrySavePlan.Update
        assertEquals(1_280_000_00L, plan.tx.transferTargetAmountMinor)
        assertEquals(4L, plan.tx.categoryId)
        // Changing the sent amount goes back to the rate.
        val changed = s.withKey("0", env).plan() as EntrySavePlan.Update
        assertEquals(12_700_000_00L, changed.tx.transferTargetAmountMinor)
    }

    @Test fun `swap exchanges wallets and resets received`() {
        val s = transfer().withFocus(AmountTarget.Received).withKey("9", env).swapWallets(env)
        assertEquals(2L, s.walletId)
        assertEquals(1L, s.targetWalletId)
        assertNull(s.receivedExpr)
    }

    // ── Split ──

    @Test fun `two-part split defaults to halves and follows the slider`() {
        var s = expense(1, "1", "0", "0").withSplitEnabled(true, cats)
        assertEquals(transport.id, s.splitParts.single().categoryId)
        var parts = s.amounts(env).splitParts
        assertEquals(listOf(50_00L, 50_00L), parts.map { it.walletMinor })
        s = s.withSplitFraction(0.25f)
        parts = s.amounts(env).splitParts
        assertEquals(listOf(75_00L, 25_00L), parts.map { it.walletMinor })
        val plan = s.plan() as EntrySavePlan.InsertSplit
        assertEquals(listOf(food.id, transport.id), plan.parts.map { it.categoryId })
        assertEquals(100_00L, plan.parts.sumOf { it.amountMinor })
        assertTrue(plan.parts.all { it.originalAmountMinor == null })
    }

    @Test fun `custom parts sum to the total and the first takes the rest`() {
        var s = expense(1, "1", "0", "0").withSplitEnabled(true, cats).withFocus(AmountTarget.Split(0))
        s = s.withKey("3", env).withKey("0", env) // part 2 = 30
        s = s.withSplitPartAdded(cats) // part 3 focused
        assertEquals(bills.id, s.splitParts[1].categoryId)
        s = s.withKey("2", env).withKey("5", env) // part 3 = 25
        val a = s.amounts(env)
        assertEquals(listOf(45_00L, 30_00L, 25_00L), a.splitParts.map { it.walletMinor })
        assertTrue(a.splitValid)
        assertEquals(3, (s.plan() as EntrySavePlan.InsertSplit).parts.size)
    }

    @Test fun `split parts larger than the total are invalid`() {
        var s = expense(1, "1", "0").withSplitEnabled(true, cats).withFocus(AmountTarget.Split(0))
        s = s.withKey("2", env).withKey("0", env)
        assertFalse(s.isValid(env, null))
    }

    @Test fun `split in a converted currency still sums exactly to the wallet amount`() {
        var s = expense(2).withEntryCurrency("$", env).withKey("1", env).withKey("0", env).withSplitEnabled(true, cats)
        s = s.withSplitFraction(0.35f)
        val a = s.amounts(env)
        assertEquals(a.walletAmountMinor, a.splitParts.sumOf { it.walletMinor })
    }

    @Test fun `split cannot reuse the main category`() {
        val s = expense(1, "5").withSplitEnabled(true, cats).withCategory(transport.id)
        assertNull(s.splitParts.single().categoryId)
        assertFalse(s.isValid(env, null))
    }

    // ── Loans ──

    @Test fun `loan carries its currency and wallet`() {
        var s = EntryFormState(tab = EntryTab.LOAN, dateMillis = 3L).withLoanPerson(" Ali ")
            .withEntryCurrency("UZS", env).withLoanWallet(2)
        "500000".forEach { s = s.withKey(it.toString(), env) }
        val plan = s.plan() as EntrySavePlan.Loan
        assertEquals("Ali", plan.person)
        assertEquals(DebtDirection.OWED_TO_ME, plan.direction)
        assertEquals(500_000_00L, plan.amountMinor)
        assertEquals("UZS", plan.currency)
        assertEquals(2L, plan.walletId)
    }

    @Test fun `loan defaults to the base currency and repayment needs a direction`() {
        val s = EntryFormState(tab = EntryTab.LOAN, loanAction = LoanAction.REPAID, dateMillis = 3L)
            .withLoanPerson("Vali").withKey("5", env)
        assertNull(s.buildPlan(env, null, 1L, 0L))
        val plan = s.buildPlan(env, DebtDirection.I_OWE, 1L, 0L) as EntrySavePlan.Repayment
        assertEquals("$", plan.currency)
        assertNull(plan.walletId)
    }

    // ── Defaults / add another ──

    @Test fun `remembered defaults apply per tab without overriding a manual choice`() {
        val defaults = mapOf(
            "EXPENSE" to EntryTypeDefaults(walletId = 2, currency = "$"),
            "INCOME" to EntryTypeDefaults(walletId = 3, currency = null),
            "LOAN" to EntryTypeDefaults(walletId = 1, currency = "UZS")
        )
        var s = EntryFormState(walletId = 1, targetWalletId = 2).withDefaults(defaults, env)
        assertEquals(2L, s.walletId)
        assertEquals("$", s.entryCurrency)
        s = s.withTab(EntryTab.INCOME, defaults, env)
        assertEquals(3L, s.walletId)
        assertNull(s.entryCurrency)
        s = s.withTab(EntryTab.LOAN, defaults, env)
        assertEquals("UZS", s.loanCurrency)
        assertEquals(1L, s.loanWalletId)
        val manual = EntryFormState(walletId = 1).withWallet(3, env).withDefaults(defaults, env)
        assertEquals(3L, manual.walletId)
    }

    @Test fun `save and add another keeps date, wallet and category`() {
        val s = expense(2, "9").withPayee("Taxi").withDate(42L).clearedForNext()
        assertEquals("", s.amountExpr)
        assertEquals("", s.payee)
        assertEquals(42L, s.dateMillis)
        assertEquals(2L, s.walletId)
        assertEquals(food.id, s.categoryId)
    }

    @Test fun `smart category guess never overrides a hand-picked category`() {
        val s = expense(2).withSuggestedCategory(transport.id)
        assertEquals(transport.id, s.categoryId)
        val pinned = expense(2).withCategory(bills.id).withSuggestedCategory(transport.id)
        assertEquals(bills.id, pinned.categoryId)
    }

    @Test fun `repeat last fills amount, category, wallet and name`() {
        val last = Transaction(id = 3, amountMinor = 25_000_00L, type = TransactionType.EXPENSE, categoryId = transport.id, date = 1L, walletId = 2, payee = "Taxi")
        val s = EntryFormState(walletId = 1, dateMillis = 99L).withRepeat(last, env)
        assertEquals("25000", s.amountExpr)
        assertEquals(transport.id, s.categoryId)
        assertEquals(2L, s.walletId)
        assertEquals("Taxi", s.payee)
        assertEquals(99L, s.dateMillis)
        assertNotNull(s.plan())
    }

    @Test fun `palette picks the least used colour`() {
        assertEquals("#8B78FF", EntryPalette.pick(emptyList()))
        assertEquals("#1DB87E", EntryPalette.pick(listOf("#8b78ff")))
        assertEquals("#D4A853", EntryPalette.pick(listOf("#8B78FF", "#1DB87E")))
    }
}
