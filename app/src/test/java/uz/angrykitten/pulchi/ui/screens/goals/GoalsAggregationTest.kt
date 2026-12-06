package uz.angrykitten.pulchi.ui.screens.goals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import uz.angrykitten.pulchi.ui.screens.goals.debt.groupLoanPeople
import java.util.concurrent.TimeUnit

/** Aggregation behind GoalsViewModel: per-currency loans, linked goals, base-currency totals. */
class GoalsAggregationTest {

    // Base = so'm; $1 = 12,700 so'm.
    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0, "EUR" to 0.9), fetchedAtMs = 1L)
    private val cash = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS", startingBalanceMinor = 1_000_000_00)
    private val dollars = Wallet(id = 2, name = "Dollars", icon = "", currency = "$", type = WalletType.SAVINGS, startingBalanceMinor = 300_00)
    private val fx = CurrencySnapshot("UZS", listOf(cash, dollars), table)

    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 1_800_000_000_000L

    private fun loan(id: Long, name: String, dir: DebtDirection, remaining: Long, currency: String?, total: Long = remaining, due: Long? = null) =
        Debt(id = id, name = name, totalAmountMinor = total, remainingAmountMinor = remaining, direction = dir, currency = currency, dueDate = due)

    @Test
    fun `person balances are grouped by currency and totalled in base`() {
        val debts = listOf(
            loan(1, "Aziz", DebtDirection.OWED_TO_ME, 200_00, "$"),
            loan(2, "aziz ", DebtDirection.OWED_TO_ME, 500_000_00, "UZS"),
            loan(3, "Aziz", DebtDirection.OWED_TO_ME, 0, "$", total = 50_00) // settled: ignored
        )
        val aziz = groupLoanPeople(debts, listOf(LoanContact(id = 1, name = "Aziz", nameKey = "aziz")), fx = fx, nowMs = now).single()

        assertEquals(listOf(CurrencyAmount("UZS", 500_000_00), CurrencyAmount("$", 200_00)), aziz.owedToMeByCurrency)
        assertEquals(aziz.owedToMeByCurrency, aziz.netByCurrency)
        // $200 → 2,540,000 so'm, never 200 + 500,000 raw.
        assertEquals(500_000_00L + 2_540_000_00L, aziz.owedToMeMinor)
        assertEquals(0L, aziz.iOweMinor)
        assertFalse(aziz.settled)
        val text = formatAmounts(aziz.owedToMeByCurrency)
        assertTrue(text, text.contains(" + ") && text.contains("500,000") && text.contains("200"))
    }

    @Test
    fun `mixed directions in different currencies stay separate`() {
        val debts = listOf(
            loan(1, "Bob", DebtDirection.OWED_TO_ME, 100_00, "$"),
            loan(2, "Bob", DebtDirection.I_OWE, 1_270_000_00, "UZS")
        )
        val bob = groupLoanPeople(debts, fx = fx, nowMs = now).single()
        // Worth the same in base, but they are two real balances — not "settled".
        assertEquals(0L, bob.netMinor)
        assertFalse(bob.settled)
        assertEquals(listOf(CurrencyAmount("UZS", -1_270_000_00), CurrencyAmount("$", 100_00)), bob.netByCurrency)
        assertEquals(listOf(CurrencyAmount("$", 100_00)), bob.owedToMeByCurrency)
        assertEquals(listOf(CurrencyAmount("UZS", 1_270_000_00)), bob.iOweByCurrency)
    }

    @Test
    fun `loan totals convert to base and keep a per-currency breakdown`() {
        val debts = listOf(
            loan(1, "A", DebtDirection.OWED_TO_ME, 200_00, "$"),
            loan(2, "B", DebtDirection.OWED_TO_ME, 500_000_00, "UZS"),
            loan(3, "C", DebtDirection.I_OWE, 10_00, "$"),
            loan(4, "D", DebtDirection.I_OWE, 100_000_00, null) // legacy row = base
        )
        val totals = loanTotals(debts, fx)
        assertEquals(2_540_000_00L + 500_000_00L, totals.owedToMeBaseMinor)
        assertEquals(127_000_00L + 100_000_00L, totals.iOweBaseMinor)
        assertEquals(listOf(CurrencyAmount("UZS", 500_000_00), CurrencyAmount("$", 200_00)), totals.owedToMeByCurrency)
        assertEquals(listOf(CurrencyAmount("UZS", 100_000_00), CurrencyAmount("$", 10_00)), totals.iOweByCurrency)
        assertTrue(needsBreakdown(totals.owedToMeByCurrency, "UZS"))
        assertFalse(needsBreakdown(listOf(CurrencyAmount("UZS", 1)), "UZS"))
    }

    @Test
    fun `linked goal shows its wallet balance and totals are in base`() {
        val income = Transaction(id = 1, amountMinor = 200_00, type = TransactionType.INCOME, categoryId = 1, date = 0L, walletId = 2)
        val linked = SavingsGoal(id = 1, name = "Car", targetAmountMinor = 1_000_00, savedAmountMinor = 9_999_00, linkedWalletId = 2)
        val own = SavingsGoal(id = 2, name = "Trip", targetAmountMinor = 2_000_000_00, savedAmountMinor = 500_000_00, currency = "UZS")
        val views = goalViews(listOf(linked, own), listOf(income), fx)

        val car = views.first { it.goal.id == 1L }
        assertTrue(car.isLinked)
        assertEquals("$", car.currency)                 // goal currency follows the wallet
        assertEquals(500_00L, car.savedMinor)           // 300 start + 200 income; stored 9,999 ignored
        assertEquals(6_350_000_00L, car.savedBaseMinor) // $500 × 12,700
        assertEquals(0.5f, car.progress, 0.0001f)

        val trip = views.first { it.goal.id == 2L }
        assertFalse(trip.isLinked)
        assertEquals(500_000_00L, trip.savedMinor)

        val totals = savingsTotals(views)
        assertEquals(6_350_000_00L + 500_000_00L, totals.savedBaseMinor)
        assertEquals(12_700_000_00L + 2_000_000_00L, totals.targetBaseMinor)
        assertEquals(2, totals.count)
    }

    @Test
    fun `recurring outflow converts each item from its wallet currency`() {
        fun rec(id: Long, minor: Long, wallet: Long?, type: TransactionType = TransactionType.EXPENSE, paused: Boolean = false) =
            RecurringTransaction(
                id = id, categoryId = 1, amountMinor = minor, type = type, frequency = RecurringFrequency.MONTHLY,
                startDate = 0L, nextDue = 0L, walletId = wallet, isPaused = paused
            )
        val items = listOf(
            rec(1, 10_00, wallet = 2),                     // $10 → 127,000
            rec(2, 50_000_00, wallet = 1),                 // 50,000 so'm
            rec(3, 5_00, wallet = null),                   // no wallet = base
            rec(4, 99_00, wallet = 2, paused = true),      // paused: ignored
            rec(5, 99_00, wallet = 2, type = TransactionType.INCOME)
        )
        assertEquals(127_000_00L + 50_000_00L + 5_00L, recurringOutflowBaseMinor(items, fx))
        assertEquals("$", recurringCurrency(items[0], fx))
        assertEquals("UZS", recurringCurrency(items[2], fx))
    }

    @Test
    fun `recurring rule with its own currency is shown in it and converted from it`() {
        // $10 rule paid from the so'm wallet, and a € rule with no wallet.
        val usdFromCash = RecurringTransaction(
            id = 1, categoryId = 1, amountMinor = 10_00, type = TransactionType.EXPENSE, frequency = RecurringFrequency.MONTHLY,
            startDate = 0L, nextDue = 0L, walletId = 1, currency = "$"
        )
        val eur = usdFromCash.copy(id = 2, walletId = null, amountMinor = 9_00, currency = "€")
        assertEquals("$", recurringCurrency(usdFromCash, fx))
        assertEquals(127_000_00L, recurringBaseMinor(usdFromCash, fx))
        assertEquals("€", recurringCurrency(eur, fx))
        assertEquals(127_000_00L, recurringBaseMinor(eur, fx)) // €9 = $10
        assertEquals(254_000_00L, recurringOutflowBaseMinor(listOf(usdFromCash, eur), fx))
    }

    @Test
    fun `overdue and due-soon loans are listed and flag the person`() {
        val debts = listOf(
            loan(1, "Late", DebtDirection.OWED_TO_ME, 10_00, "$", due = now - 2 * day),
            loan(2, "Soon", DebtDirection.I_OWE, 10_00, "$", due = now + 2 * day),
            loan(3, "Later", DebtDirection.I_OWE, 10_00, "$", due = now + 30 * day),
            loan(4, "Paid", DebtDirection.I_OWE, 0, "$", total = 10_00, due = now - 5 * day)
        )
        val r = loanReminders(debts, now)
        assertEquals(listOf(1L), r.overdue.map { it.debt.id })
        assertEquals(listOf(2L), r.dueSoon.map { it.debt.id })
        assertTrue(r.overdue.single().daysLeft < 0)

        val people = groupLoanPeople(debts, fx = fx, nowMs = now).associateBy { it.key }
        assertTrue(people.getValue("late").overdue)
        assertTrue(people.getValue("soon").dueSoon)
        assertFalse(people.getValue("later").overdue || people.getValue("later").dueSoon)
        assertFalse(people.getValue("paid").overdue)
        // Overdue people sort before others with open balances.
        assertEquals("late", groupLoanPeople(debts, fx = fx, nowMs = now).first().key)
    }

    @Test
    fun `aggregate feeds the payoff simulation with base amounts`() {
        val debts = listOf(
            loan(1, "Bank", DebtDirection.I_OWE, 100_00, "$"),
            loan(2, "Ali", DebtDirection.I_OWE, 100_000_00, "UZS")
        )
        val agg = aggregateGoals(emptyList(), debts, emptyList(), emptyList(), emptyList(), emptyList(), fx, now)
        assertEquals(1_270_000_00L + 100_000_00L, agg.iOweBaseMinor)
        val inBase = debtsInBase(debts, fx)
        assertEquals(listOf(1_270_000_00L, 100_000_00L), inBase.map { it.remainingAmountMinor })
        assertTrue(inBase.all { it.currency == "UZS" })
    }
}
