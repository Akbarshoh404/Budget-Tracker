package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BillRemindersTest {

    private lateinit var db: AppDatabase
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, 0, 0)
    }.timeInMillis

    private fun day(ms: Long) = RecurringSchedule.dayKey(ms)

    private suspend fun insertRule(start: Long, freq: RecurringFrequency = RecurringFrequency.MONTHLY, end: Long? = null): Long =
        db.recurringTransactionDao().insert(
            RecurringTransaction(
                categoryId = 1, amountMinor = 3_000_000_00, type = TransactionType.EXPENSE, walletId = null,
                frequency = freq, startDate = start, endDate = end, nextDue = start, note = "Rent"
            )
        )

    private suspend fun txCount() = db.transactionDao().getAll().first().size
    private suspend fun rule(id: Long) = db.recurringTransactionDao().getAllOnce().firstOrNull { it.id == id }

    @Test
    fun `ask-first rule is not posted, its due occurrence is returned as pending`() = runBlocking {
        val id = insertRule(at(2026, 12, 5))
        // 08:00 on the due day: auto rules would wait for noon, a bill is announced the whole day.
        val result = RecurringCatchUp(db).runAll(at(2026, 12, 5, h = 8)) { it == id }
        assertEquals(0, result.inserted)
        assertEquals(0, txCount())
        assertEquals(1, result.pending.size)
        assertEquals(day(at(2026, 12, 5)), day(result.pending.single().occurrenceMs))
        assertEquals(at(2026, 12, 5), rule(id)!!.nextDue) // untouched until the user answers
    }

    @Test
    fun `auto rules keep posting when other rules ask first`() = runBlocking {
        val ask = insertRule(at(2026, 11, 5))
        val auto = insertRule(at(2026, 11, 5))
        val result = RecurringCatchUp(db).runAll(at(2026, 12, 5, h = 13)) { it == ask }
        assertEquals(2, result.inserted) // 5 Nov + 5 Dec for the auto rule
        assertEquals(listOf(ask), result.pending.map { it.rule.id })
        assertEquals(day(at(2026, 11, 5)), day(result.pending.single().occurrenceMs)) // earliest first
        assertEquals(day(at(2027, 1, 5)), day(rule(auto)!!.nextDue))
    }

    @Test
    fun `pressing Paid twice inserts once and advances once`() = runBlocking {
        val id = insertRule(at(2026, 12, 5))
        val occ = at(2026, 12, 5)
        assertTrue(BillActions(db).markPaid(id, occ))
        assertFalse(BillActions(db).markPaid(id, occ))
        assertEquals(1, txCount())
        val tx = db.transactionDao().getAll().first().single()
        assertEquals(3_000_000_00, tx.amountMinor)
        assertEquals(day(occ), day(tx.date))
        assertEquals(day(at(2027, 1, 5)), day(rule(id)!!.nextDue))
    }

    @Test
    fun `Skip advances without recording and Paid afterwards is ignored`() = runBlocking {
        val id = insertRule(at(2026, 12, 5))
        val occ = at(2026, 12, 5)
        assertTrue(BillActions(db).skip(id, occ))
        assertFalse(BillActions(db).markPaid(id, occ))
        assertEquals(0, txCount())
        assertEquals(day(at(2027, 1, 5)), day(rule(id)!!.nextDue))
    }

    @Test
    fun `paying the last occurrence before the end date deletes the rule`() = runBlocking {
        val id = insertRule(at(2026, 12, 5), end = at(2026, 12, 20))
        assertTrue(BillActions(db).markPaid(id, at(2026, 12, 5)))
        assertNull(rule(id))
        assertEquals(1, txCount())
    }

    @Test
    fun `due tomorrow lists only ask-first rules due on the next date`() = runBlocking {
        val soon = insertRule(at(2026, 12, 6))
        insertRule(at(2026, 12, 7))
        val auto = insertRule(at(2026, 12, 6))
        val list = BillActions(db).dueTomorrow(at(2026, 12, 5, h = 9)) { it != auto }
        assertEquals(listOf(soon), list.map { it.rule.id })
    }

    @Test
    fun `pending is null for paused rules and for tomorrow`() = runBlocking {
        val id = insertRule(at(2026, 12, 6))
        assertNull(BillActions(db).pending(id, at(2026, 12, 5)))
        assertNotNull(BillActions(db).pending(id, at(2026, 12, 6, h = 7)))
        db.recurringTransactionDao().update(rule(id)!!.copy(isPaused = true))
        assertNull(BillActions(db).pending(id, at(2026, 12, 6)))
    }

    // ── Settings ──

    @Test
    fun `reminder settings - global and per rule ask-first, loans default on`() {
        context.getSharedPreferences(ReminderSettings.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        val s = ReminderSettings(context)
        assertFalse(s.current().asksFirst(7))
        assertTrue(s.current().loanRemindersEnabled)
        s.setAskBeforePosting(7, true)
        assertTrue(s.config.value.asksFirst(7))
        assertFalse(s.config.value.asksFirst(8))
        s.setAskBeforePostingAll(true)
        assertTrue(s.config.value.asksFirst(8))
        s.setAskBeforePosting(7, false)
        s.setAskBeforePostingAll(false)
        assertFalse(s.current().asksFirst(7))
        s.setLoanRemindersEnabled(false)
        assertFalse(ReminderSettings(context).current().loanRemindersEnabled)
    }

    @Test
    fun `claimOncePerDay fires once per key per day`() {
        val s = ReminderSettings(context)
        assertTrue(s.claimOncePerDay("loan_1", 20261205))
        assertFalse(s.claimOncePerDay("loan_1", 20261205))
        assertTrue(s.claimOncePerDay("loan_2", 20261205))
        assertTrue(s.claimOncePerDay("loan_1", 20261206))
    }

    // ── Loans ──

    private fun debt(id: Long, due: Long?, remaining: Long = 100_00) =
        Debt(id = id, name = "Ali", totalAmountMinor = 100_00, remainingAmountMinor = remaining, dueDate = due)

    @Test
    fun `loan planner - tomorrow, today, overdue, skips paid off, undated and later`() {
        val now = at(2026, 12, 5, h = 10)
        val plan = LoanReminderPlanner.plan(
            listOf(
                debt(1, at(2026, 12, 6)),
                debt(2, at(2026, 12, 5, h = 20)),
                debt(3, at(2026, 12, 1)),
                debt(4, at(2026, 12, 1), remaining = 0),
                debt(5, null),
                debt(6, at(2026, 12, 9))
            ),
            now
        ).associateBy { it.debt.id }
        assertEquals(setOf(1L, 2L, 3L), plan.keys)
        assertEquals(LoanReminderKind.DUE_TOMORROW, plan[1]!!.kind)
        assertEquals(LoanReminderKind.DUE_TODAY, plan[2]!!.kind)
        assertEquals(LoanReminderKind.OVERDUE, plan[3]!!.kind)
        assertEquals(4, plan[3]!!.daysOverdue)
    }

    // ── Overall budget alert ──

    @Test
    fun `overall budget alert uses the overall budget and fires once per level`() {
        val spends = listOf(CategorySpend(1, 50_00, 100_00))
        val txs = listOf(
            uz.angrykitten.pulchi.domain.model.Transaction(amountMinor = 850_00, type = TransactionType.EXPENSE, categoryId = 1, date = 0),
            uz.angrykitten.pulchi.domain.model.Transaction(amountMinor = 999_00, type = TransactionType.INCOME, categoryId = 2, date = 0)
        )
        assertNull(BudgetAlertPlanner.overallSpend(0L, spends, txs))
        val overall = BudgetAlertPlanner.overallSpend(1000_00, spends, txs)!!
        assertEquals(BudgetAlertPlanner.OVERALL_ID, overall.categoryId)
        assertEquals(850_00, overall.spentMinor)
        assertEquals(1000_00, overall.limitMinor)
        val alerts = BudgetAlertPlanner.plan(listOf(overall), emptyMap())
        assertEquals(BudgetAlertLevel.WARNING_80, alerts.single().level)
        assertTrue(BudgetAlertPlanner.plan(listOf(overall), mapOf(BudgetAlertPlanner.OVERALL_ID to BudgetAlertLevel.WARNING_80)).isEmpty())
    }

    @Test
    fun `alert store keeps the overall pseudo category`() {
        val store = BudgetAlertStore(context.getSharedPreferences("test_alerts_overall", Context.MODE_PRIVATE))
        store.markAlerted("c1", listOf(BudgetAlert(BudgetAlertPlanner.OVERALL_ID, BudgetAlertLevel.EXCEEDED_100, 1, 1)))
        assertEquals(BudgetAlertLevel.EXCEEDED_100, store.alerted("c1")[BudgetAlertPlanner.OVERALL_ID])
    }
}
