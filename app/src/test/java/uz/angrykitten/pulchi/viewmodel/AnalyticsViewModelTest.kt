package uz.angrykitten.pulchi.viewmodel

import uz.angrykitten.pulchi.testing.runVmTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.Cycle
import uz.angrykitten.pulchi.testing.DAY_MS
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.major
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsPeriod
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsUiState
import uz.angrykitten.pulchi.ui.screens.analytics.addWeeks
import uz.angrykitten.pulchi.ui.screens.analytics.heatmapDayOffset
import uz.angrykitten.pulchi.ui.screens.analytics.heatmapLayout
import uz.angrykitten.pulchi.ui.screens.analytics.startOfWeek
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar

/**
 * Stats period navigation (week / cycle / month / year) and base-currency totals, checked against
 * an in-memory reference over the seeded rows. Start day 25, base UZS, USD card at 12,500.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AnalyticsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv
    private lateinit var rows: List<Transaction>
    private lateinit var wallets: Map<Long, Wallet>

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private fun baseOf(tx: Transaction): Long = (tx.amountMinor * wallets.getValue(tx.walletId!!).exchangeRateToBase).toLong()

    private fun refTotal(type: TransactionType, start: Long, end: Long): Long =
        rows.filter { it.type == type && it.date >= start && it.date < end }.sumOf(::baseOf)

    private fun assertTotals(s: AnalyticsUiState, prevStart: Long, prevEnd: Long) {
        assertEquals("spent in [${s.periodStartMs}, ${s.periodEndMs})", refTotal(TransactionType.EXPENSE, s.periodStartMs, s.periodEndMs), s.totalSpentMinor)
        assertEquals(refTotal(TransactionType.INCOME, s.periodStartMs, s.periodEndMs), s.totalIncomeMinor)
        assertEquals(refTotal(TransactionType.EXPENSE, prevStart, prevEnd), s.prevSpentMinor)
    }

    /** One expense + one income every ~2.3 days for ~15 months, alternating wallets (UZS cash / USD card). */
    private suspend fun seed() {
        env = PulchiTestEnv.create(baseCurrency = "UZS", monthStartDay = 25)
        val now = System.currentTimeMillis()
        rows = env.seed {
            val cash = wallet("Cash", "UZS")
            val card = wallet("Card", "$", rateToBase = 12_500.0)
            wallets = mapOf(cash.id to cash, card.id to card)
            val food = category("Food")
            val salary = category("Salary", TransactionType.INCOME)
            val out = ArrayList<Transaction>()
            var i = 0
            var t = now - 460L * DAY_MS
            while (t <= now) {
                val w = if (i % 3 == 0) card else cash
                val amt = if (w == card) major(5L + i % 7) else major(10_000L + 1_000L * (i % 13))
                out += expense(w, food, amt, date = t)
                if (i % 4 == 0) out += income(w, salary, amt * 3, date = t + 1)
                // A transfer is neither income nor expense.
                if (i % 5 == 0) out += transfer(cash, card, major(12_500), date = t, creditedMinor = major(1))
                t += 2L * DAY_MS + 7L * 60 * 60 * 1000
                i++
            }
            out
        }
    }

    @Test
    fun `opens on the budget cycle containing today and totals it in base`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        val c = Cycle.current(25)
        val p = Cycle.previous(25)
        val s = vm.uiState.await("cycle state") { it.monthStartDay == 25 && it.period == AnalyticsPeriod.CYCLE && it.periodStartMs == c.start }
        assertEquals(c.end, s.periodEndMs)
        assertEquals(c.year, s.selectedYear)
        assertEquals(c.month, s.selectedMonth)
        assertTotals(s, p.start, p.end)
        assertEquals(12, s.dualLineData.size)
    }

    @Test
    fun `cycle heatmap is keyed by day offset from the cycle start, not day of month`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        vm.uiState.await { it.monthStartDay == 25 && it.periodStartMs == Cycle.current(25).start }
        vm.stepPeriod(-1) // a full past cycle: 25th of one month to the 24th of the next
        val p = Cycle.previous(25)
        val s = vm.uiState.await("previous cycle") { it.periodStartMs == p.start }

        val expected = rows
            .filter { it.type == TransactionType.EXPENSE && it.date >= s.periodStartMs && it.date < s.periodEndMs }
            .groupBy { heatmapDayOffset(s.periodStartMs, it.date) }
            .mapValues { (_, txs) -> txs.sumOf(::baseOf) }
        assertEquals(expected.keys, s.calendarSpend.keys)
        expected.forEach { (day, minor) -> assertEquals("day $day", minor / 100.0, s.calendarSpend.getValue(day), 0.01) }

        val layout = heatmapLayout(s.periodStartMs, s.periodEndMs)
        // Every spend day has a cell, and the cycle spans more than one month's day numbers.
        assertTrue(s.calendarSpend.keys.all { it in layout.days.indices })
        assertTrue(layout.days.any { it.dayOfMonth == 1 && it.offset > 0 })
        assertEquals(25, layout.days.first().dayOfMonth)
        assertEquals(24, layout.days.last().dayOfMonth)
    }

    @Test
    fun `cycle steps back and forward but never past the current cycle`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        val c = Cycle.current(25)
        vm.uiState.await { it.monthStartDay == 25 && it.periodStartMs == c.start }

        vm.stepPeriod(-1)
        val p = Cycle.previous(25)
        val back = vm.uiState.await("previous cycle") { it.periodStartMs == p.start }
        assertEquals(p.end, back.periodEndMs)
        val pp = Calendar.getInstance().apply { clear(); set(p.year, p.month - 1, 1); add(Calendar.MONTH, -1) }
        val (ppStart, ppEnd) = getMonthRange(pp.get(Calendar.YEAR), pp.get(Calendar.MONTH) + 1, 25)
        assertTotals(back, ppStart, ppEnd)

        vm.stepPeriod(1)
        vm.uiState.await("back to current") { it.periodStartMs == c.start }
        vm.stepPeriod(1) // future: ignored
        vm.stepPeriod(-1)
        // If the forward step had been taken, -1 would land on the current cycle, not the previous one.
        vm.uiState.await("still navigable from current") { it.periodStartMs == p.start }
    }

    private fun monthRange(y: Int, m: Int, delta: Int = 0): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { clear(); set(y, m - 1, 1); add(Calendar.MONTH, delta) }
        return getMonthRange(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, 1)
    }

    @Test
    fun `month view uses calendar months regardless of the cycle start day`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        vm.uiState.await { it.monthStartDay == 25 && it.periodStartMs == Cycle.current(25).start }
        vm.setPeriod(AnalyticsPeriod.MONTH)
        vm.goToCurrent()
        val today = Calendar.getInstance()
        val y = today.get(Calendar.YEAR)
        val m = today.get(Calendar.MONTH) + 1
        val (ms, me) = monthRange(y, m)
        val s = vm.uiState.await("this month") { it.period == AnalyticsPeriod.MONTH && it.periodStartMs == ms }
        assertEquals(me, s.periodEndMs)
        assertEquals(y to m, s.selectedYear to s.selectedMonth)
        val (ps, pe) = monthRange(y, m, -1)
        assertTotals(s, ps, pe)

        vm.stepPeriod(-12)
        val (ys, ye) = monthRange(y, m, -12)
        val yearAgo = vm.uiState.await("12 months back") { it.periodStartMs == ys }
        assertEquals(ye, yearAgo.periodEndMs)
        assertEquals(y - 1, yearAgo.selectedYear)
        val (yps, ype) = monthRange(y, m, -13)
        assertTotals(yearAgo, yps, ype)
    }

    @Test
    fun `week view steps whole weeks and blocks the future`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        vm.uiState.await { it.monthStartDay == 25 }
        vm.setPeriod(AnalyticsPeriod.WEEK)
        val ws = startOfWeek(System.currentTimeMillis())
        val week = vm.uiState.await("this week") { it.period == AnalyticsPeriod.WEEK && it.periodStartMs == ws }
        assertEquals(addWeeks(ws, 1), week.periodEndMs)
        assertTotals(week, addWeeks(ws, -1), ws)
        assertEquals("last week", week.prevLabel)

        vm.stepPeriod(-3)
        val back = vm.uiState.await("3 weeks back") { it.periodStartMs == addWeeks(ws, -3) }
        assertTotals(back, addWeeks(ws, -4), addWeeks(ws, -3))

        vm.goToCurrent()
        vm.uiState.await("current week again") { it.periodStartMs == ws }
        vm.stepPeriod(1) // next week starts in the future: ignored
        vm.stepPeriod(-1)
        vm.uiState.await("one week back from current") { it.periodStartMs == addWeeks(ws, -1) }
    }

    @Test
    fun `year view totals the calendar year and steps to December of past years`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        vm.uiState.await { it.monthStartDay == 25 }
        vm.setPeriod(AnalyticsPeriod.YEAR)
        val year = Calendar.getInstance().get(Calendar.YEAR)
        fun jan1(y: Int) = Calendar.getInstance().apply { clear(); set(y, Calendar.JANUARY, 1, 0, 0, 0) }.timeInMillis
        val s = vm.uiState.await("this year") { it.period == AnalyticsPeriod.YEAR && it.periodStartMs == jan1(it.selectedYear) }
        assertEquals(jan1(s.selectedYear + 1), s.periodEndMs)
        assertTotals(s, jan1(s.selectedYear - 1), jan1(s.selectedYear))
        assertEquals((s.selectedYear - 1).toString(), s.prevLabel)

        vm.stepPeriod(-1)
        val last = vm.uiState.await("previous year") { it.periodStartMs == jan1(s.selectedYear - 1) }
        assertEquals(12, last.selectedMonth)
        assertTotals(last, jan1(s.selectedYear - 2), jan1(s.selectedYear - 1))
        assertEquals(12, last.paceTotalBuckets)
        // A past year's pace covers all 12 months.
        assertEquals(12, last.paceCumulativeMinor.size)
        assertEquals(last.totalSpentMinor, last.paceCumulativeMinor.last())
        if (s.selectedYear == year) {
            vm.stepPeriod(1); vm.stepPeriod(1) // the second step would be next year: ignored
            vm.uiState.await("current year again") { it.periodStartMs == jan1(year) }
        }
    }

    @Test
    fun `privacy and base currency flow into the state`() = runVmTest {
        seed()
        val vm = env.analyticsViewModel()
        vm.uiState.await { it.monthStartDay == 25 }
        env.prefs.setPrivacyModeEnabled(true)
        val s = vm.uiState.await("privacy") { it.privacyMasked }
        assertEquals("UZS", s.currencySymbol)
    }
}
