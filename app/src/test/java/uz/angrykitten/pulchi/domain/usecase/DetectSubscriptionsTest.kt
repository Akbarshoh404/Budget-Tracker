package uz.angrykitten.pulchi.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar

class DetectSubscriptionsTest {

    private fun at(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis
    private var nextId = 1L
    private fun tx(date: Long, amount: Long, payee: String, cat: Long = 3, type: TransactionType = TransactionType.EXPENSE) =
        Transaction(id = nextId++, amountMinor = amount, type = type, categoryId = cat, payee = payee, date = date, walletId = 9)

    private val now = at(2026, 12, 10)
    private val detect = DetectSubscriptionsUseCase()

    @Test
    fun `monthly merchant is detected with cadence, last charge and monthly cost`() {
        val txs = listOf(
            tx(at(2026, 9, 3), 99_000_00, "Netflix"),
            tx(at(2026, 10, 3), 99_000_00, "Netflix"),
            tx(at(2026, 11, 3), 99_000_00, "netflix "),
            tx(at(2026, 12, 3), 99_000_00, "Netflix")
        )
        val sub = detect(txs, now).single()
        assertEquals("Netflix", sub.label)
        assertEquals(SubscriptionCadence.MONTHLY, sub.cadence)
        assertEquals(4, sub.chargeCount)
        assertEquals(at(2026, 12, 3), sub.lastChargedAt)
        assertEquals(99_000_00, sub.monthlyCostMinor)
        assertEquals(9L, sub.walletId)
        assertEquals(txs.last().id, sub.lastTransactionId)
    }

    @Test
    fun `weekly and yearly costs are normalised per month`() {
        val weekly = (0 until 4).map { tx(at(2026, 11, 12) + it * 7L * 86_400_000, 12_00, "Gym") }
        val yearly = listOf(tx(at(2025, 3, 1), 1200_00, "Domain"), tx(at(2026, 3, 1), 1200_00, "Domain"))
        // Yearly last charged in March, still active in December (within 1.5 years).
        val subs = detect(weekly + yearly, now).associateBy { it.label }
        assertEquals(SubscriptionCadence.WEEKLY, subs.getValue("Gym").cadence)
        assertEquals(52_00, subs.getValue("Gym").monthlyCostMinor)
        assertEquals(SubscriptionCadence.YEARLY, subs.getValue("Domain").cadence)
        assertEquals(100_00, subs.getValue("Domain").monthlyCostMinor)
    }

    @Test
    fun `irregular spacing, varying amounts, single charges, lapsed and income are not subscriptions`() {
        val txs = listOf(
            tx(at(2026, 10, 1), 50_00, "Cafe"), tx(at(2026, 10, 9), 50_00, "Cafe"), tx(at(2026, 11, 20), 50_00, "Cafe"),
            tx(at(2026, 10, 5), 10_00, "Taxi"), tx(at(2026, 11, 5), 30_00, "Taxi"), tx(at(2026, 12, 5), 10_00, "Taxi"),
            tx(at(2026, 12, 1), 80_00, "Once"),
            tx(at(2026, 4, 1), 20_00, "Old"), tx(at(2026, 5, 1), 20_00, "Old"), tx(at(2026, 6, 1), 20_00, "Old"),
            tx(at(2026, 10, 1), 900_00, "Employer", type = TransactionType.INCOME), tx(at(2026, 11, 1), 900_00, "Employer", type = TransactionType.INCOME)
        )
        assertTrue(detect(txs, now).isEmpty())
    }

    @Test
    fun `coverage by an existing rule and the rule created by Make recurring`() {
        val txs = listOf(tx(at(2026, 10, 31), 99_00, "Spotify"), tx(at(2026, 11, 30), 99_00, "Spotify"))
        val sub = detect(txs, now).single()
        val rule = DetectSubscriptionsUseCase.toRecurringRule(sub, walletAmountMinor = 8_00, nowMs = now)
        assertEquals(RecurringFrequency.MONTHLY, rule.frequency)
        assertEquals(8_00, rule.amountMinor)
        assertEquals(9L, rule.walletId)
        assertEquals("Spotify", rule.note)
        assertEquals(TransactionType.EXPENSE, rule.type)
        assertTrue(rule.nextDue >= at(2026, 12, 10) - 86_400_000)
        val c = Calendar.getInstance().apply { timeInMillis = rule.nextDue }
        assertEquals(Calendar.DECEMBER, c.get(Calendar.MONTH))
        assertEquals(30, c.get(Calendar.DAY_OF_MONTH))
        assertTrue(DetectSubscriptionsUseCase.isCoveredBy(sub, listOf(rule.copy(amountMinor = 99_00))) { it.amountMinor })
        assertFalse(DetectSubscriptionsUseCase.isCoveredBy(sub, listOf(rule.copy(note = "Other"))) { it.amountMinor })
        assertFalse(DetectSubscriptionsUseCase.isCoveredBy(sub, emptyList<RecurringTransaction>()) { it.amountMinor })
    }
}
