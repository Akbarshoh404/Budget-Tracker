package uz.angrykitten.pulchi.perf

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.usecase.CalculateNetWorthUseCase
import uz.angrykitten.pulchi.domain.usecase.ForecastSpendingUseCase
import uz.angrykitten.pulchi.domain.usecase.GenerateInsightsUseCase
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsLists
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsOthers
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsParams
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsPeriod
import uz.angrykitten.pulchi.ui.screens.analytics.computeAnalyticsState
import uz.angrykitten.pulchi.ui.screens.analytics.trendBuckets
import uz.angrykitten.pulchi.ui.screens.analytics.trendTotals
import uz.angrykitten.pulchi.ui.screens.home.homeCycleTotals
import uz.angrykitten.pulchi.ui.screens.search.SearchCriteria
import uz.angrykitten.pulchi.ui.screens.search.SearchDateRange
import uz.angrykitten.pulchi.ui.screens.search.SearchSql
import uz.angrykitten.pulchi.ui.screens.search.SearchViewModel
import uz.angrykitten.pulchi.ui.screens.search.searchNetBaseMinor
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

/**
 * Old in-memory math vs the new SQL aggregates on a seeded in-memory DB (multi-currency,
 * transfers with and without stored target amounts, fees, wallet-less rows), plus time budgets
 * on 10k transactions to catch O(N²) regressions. Timings are printed (see test report stdout).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AggregatePerfTest {

    private lateinit var db: AppDatabase
    private lateinit var agg: TransactionAggregateRepository

    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0, "EUR" to 0.9), fetchedAtMs = 1L)
    // Integer rates → per-row and per-wallet-sum conversion are both exact, so results must be identical.
    private val uzs = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS", exchangeRateToBase = 1.0)
    private val usd = Wallet(id = 2, name = "Dollar card", icon = "", currency = "$", exchangeRateToBase = 12_700.0)
    private val eur = Wallet(id = 3, name = "Euro", icon = "", currency = "EUR", exchangeRateToBase = 14_000.0)
    private val archived = Wallet(id = 4, name = "Old", icon = "", currency = "UZS", isArchived = true, startingBalanceMinor = 5_00)
    private val wallets = listOf(uzs, usd, eur, archived)
    private val cats = listOf(
        Category(1, "Food", "", "#FF0000", TransactionType.EXPENSE),
        Category(2, "Taxi", "", "#00FF00", TransactionType.EXPENSE),
        Category(3, "Rent", "", "#0000FF", TransactionType.EXPENSE),
        Category(4, "Salary", "", "#FFFF00", TransactionType.INCOME),
        Category(5, "Transfer", "", "#00FFFF", TransactionType.TRANSFER)
    )
    private val fx = CurrencySnapshot("UZS", wallets, table)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        agg = TransactionAggregateRepository(db.transactionDao())
        runBlocking {
            wallets.forEach { db.walletDao().insert(it) }
            db.categoryDao().insertAll(cats)
        }
    }

    @After
    fun tearDown() = db.close()

    /** [n] random rows over the last ~14 months (+ a few in the future), all kinds of rows. */
    private fun seed(n: Int, seed: Int = 7) = runBlocking {
        val rnd = Random(seed)
        val now = System.currentTimeMillis()
        val span = 430L * 86_400_000L
        val payees = listOf("Korzinka", "Yandex Go", "Makro", "Evos", "", "Landlord")
        val notes = listOf("", "lunch", "Taxi home", "groceries #weekly", "rent 50% share", "under_score")
        val txs = (1..n).map { i ->
            val date = now - (rnd.nextDouble() * span).toLong() + 3L * 86_400_000L
            val r = rnd.nextInt(100)
            val wallet = when (rnd.nextInt(10)) { 0 -> null; 1, 2, 3 -> 2L; 4 -> 3L; 5 -> 4L; else -> 1L }
            when {
                r < 70 -> Transaction(
                    amountMinor = (rnd.nextInt(1, 500_000) * 100L), type = TransactionType.EXPENSE,
                    categoryId = rnd.nextLong(1, 4), payee = payees[rnd.nextInt(payees.size)],
                    note = notes[rnd.nextInt(notes.size)], date = date, createdAt = date, walletId = wallet
                )
                r < 88 -> Transaction(
                    amountMinor = rnd.nextLong(100_000, 10_000_000_00), type = TransactionType.INCOME,
                    categoryId = 4, payee = "Employer", date = date, createdAt = date, walletId = wallet
                )
                else -> {
                    val from = listOf(1L, 2L, 3L)[rnd.nextInt(3)]
                    val to = listOf(1L, 2L, 3L, 4L).filter { it != from }[rnd.nextInt(3)]
                    val amount = rnd.nextLong(1_00, 2_000_00)
                    // USD/EUR → UZS legacy rows (no stored target) convert exactly; others store the credit.
                    val stored = if (to == 1L || to == 4L) (if (rnd.nextBoolean()) null else amount * 12_700) else amount / 3
                    Transaction(
                        amountMinor = amount, type = TransactionType.TRANSFER, categoryId = 5, date = date, createdAt = date,
                        walletId = from, transferTargetWalletId = to, transferFeeMinor = if (rnd.nextInt(4) == 0) 50L else 0L,
                        transferTargetAmountMinor = if (from == 1L && (to == 1L || to == 4L)) null else stored
                    )
                }
            }
        }
        db.withTransaction { txs.forEach { db.transactionDao().insert(it) } }
    }

    private fun allTx(): List<Transaction> = runBlocking { db.transactionDao().getAll().first() }

    // ── Old (pre-perf) reference implementations ─────────────────────────────

    private fun oldTotals(monthTx: List<Transaction>, walletId: Long?): Pair<Long, Long> {
        val base = fx.toBase(monthTx).filter { walletId == null || it.walletId == walletId }
        return base.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } to
            base.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
    }

    private fun oldTrend(all: List<Transaction>, year: Int, month: Int, startDay: Int): List<Pair<Double, Double>> {
        val base = fx.toBase(all)
        return (11 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { set(year, month - 1, 1); add(Calendar.MONTH, -offset) }
            val (s, e) = getMonthRange(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, startDay)
            val m = base.filter { it.date >= s && it.date < e }
            m.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor } / 100.0 to
                m.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } / 100.0
        }
    }

    // ── Equivalence ──────────────────────────────────────────────────────────

    @Test
    fun `wallet balances from aggregates equal the per-row math`() = runBlocking {
        seed(1_500)
        val all = allTx()
        val inputs = agg.balanceInputsOnce()
        wallets.forEach { w ->
            assertEquals("wallet ${w.name}", fx.walletBalanceMinor(w, all), fx.walletBalanceMinor(w, inputs))
            assertEquals(fx.walletBalanceBaseMinor(w, all), fx.walletBalanceBaseMinor(w, inputs))
        }
        // Live flow emits the same thing.
        val live = agg.balanceInputs.first()
        wallets.forEach { assertEquals(fx.walletBalanceMinor(it, inputs), fx.walletBalanceMinor(it, live)) }
    }

    @Test
    fun `home cycle totals from SQL equal the per-row totals, per wallet too`() = runBlocking {
        seed(1_500)
        for (startDay in listOf(1, 15, 31)) {
            val (y, m) = currentCycleYearMonth(startDay)
            val (s, e) = getMonthRange(y, m, startDay)
            val monthTx = db.transactionDao().getByMonth(s, e).first()
            val sums = agg.periodSumsOnce(s, e)
            for (w in listOf(null, 1L, 2L, 3L)) {
                assertEquals("start $startDay wallet $w", oldTotals(monthTx, w), homeCycleTotals(sums, fx, w))
            }
        }
    }

    @Test
    fun `analytics trend from SQL buckets equals the old in-memory bars`() = runBlocking {
        seed(2_000)
        val all = allTx()
        for (startDay in listOf(1, 10, 29, 31)) {
            val (y, m) = currentCycleYearMonth(startDay)
            val trend = trendBuckets(y, m, startDay)
            val (inc, exp) = trendTotals(agg.bucketSumsOnce(trend.bounds), 12, fx)
            val expected = oldTrend(all, y, m, startDay)
            expected.forEachIndexed { i, (ei, ee) ->
                assertEquals("start $startDay bucket $i income", ei, inc[i] / 100.0, 0.0)
                assertEquals("start $startDay bucket $i expense", ee, exp[i] / 100.0, 0.0)
            }
        }
    }

    @Test
    fun `analytics state matches old net worth, totals and bars`() = runBlocking {
        seed(2_000)
        val all = allTx()
        val (y, m) = currentCycleYearMonth(1)
        val state = newAnalytics(y, m, 1)
        val (s, e) = getMonthRange(y, m, 1)
        val curr = fx.toBase(all.filter { it.date >= s && it.date < e })
        assertEquals(curr.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }, state.totalSpentMinor)
        assertEquals(curr.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }, state.totalIncomeMinor)
        val goals = listOf(
            SavingsGoal(id = 1, name = "Car", targetAmountMinor = 1_000_00, savedAmountMinor = 20_00, icon = ""),
            SavingsGoal(id = 2, name = "Trip", targetAmountMinor = 1_000_00, icon = "", linkedWalletId = 3, currency = "UZS")
        )
        val debts = listOf(Debt(id = 1, name = "Ali", totalAmountMinor = 30_00, remainingAmountMinor = 30_00, direction = DebtDirection.I_OWE))
        val old = CalculateNetWorthUseCase()(wallets, all, goals, debts, fx)
        assertEquals(old, uz.angrykitten.pulchi.ui.screens.analytics.netWorthFromAggregates(wallets, agg.balanceInputsOnce(), goals, debts, fx))
        assertEquals(oldTrend(all, y, m, 1).takeLast(6).map { it.second }, state.barData.map { it.amount })
        assertEquals(oldTrend(all, y, m, 1).map { it.first }, state.dualLineData.map { it.income })
    }

    @Test
    fun `search SQL returns exactly what the in-memory filter returns`() = runBlocking {
        seed(1_500)
        val all = allTx()
        val catMap = cats.associateBy { it.id }
        val walletMap = wallets.associateBy { it.id }
        val now = System.currentTimeMillis()
        val cases = listOf(
            SearchCriteria(query = "taxi"),
            SearchCriteria(query = "KORZINKA"),
            SearchCriteria(query = "food"),                  // category name
            SearchCriteria(query = "dollar"),                // wallet name
            SearchCriteria(query = ">1000 <3000"),
            SearchCriteria(query = "#weekly"),
            SearchCriteria(query = "50%"),                   // LIKE wildcard must be literal
            SearchCriteria(query = "under_score"),
            SearchCriteria(query = "lunch", type = TransactionType.EXPENSE, walletId = 1),
            SearchCriteria(type = TransactionType.TRANSFER, dateRange = SearchDateRange.DAYS_90),
            SearchCriteria(categoryId = 2, dateRange = SearchDateRange.DAYS_30),
            SearchCriteria(query = "makro evos")             // AND of tokens → none
        )
        for (c in cases) {
            val old = SearchViewModel.filterTransactions(all, c.query, c.type, c.categoryId, c.walletId, c.dateRange, catMap, walletMap, now)
            val sql = SearchSql.build(c, cats, wallets, now)!!
            val rows = agg.rows(sql.page(100_000))
            assertEquals("criteria $c", old.map { it.id }, rows.map { it.id })
            val sums = agg.sums(sql.summary())
            assertEquals(old.size, sums.sumOf { it.count })
            val oldNet = old.sumOf {
                when (it.type) {
                    TransactionType.INCOME -> fx.baseMinor(it)
                    TransactionType.EXPENSE -> -fx.baseMinor(it)
                    TransactionType.TRANSFER -> 0L
                }
            }
            assertEquals(oldNet, searchNetBaseMinor(sums, fx))
        }
        assertEquals(null, SearchSql.build(SearchCriteria(), cats, wallets, now))
    }

    @Test
    fun `search drill-down filters by payee label and range`() = runBlocking {
        seed(800)
        val all = allTx()
        val (s, e) = getMonthRange(currentCycleYearMonth(1).first, currentCycleYearMonth(1).second, 1)
        val sql = SearchSql.build(SearchCriteria(payee = "Korzinka", fromMs = s, toMs = e), cats, wallets)!!
        val expected = all.filter { it.date >= s && it.date < e && it.payee.ifBlank { it.note }.trim() == "Korzinka" }
        assertEquals(expected.map { it.id }, agg.rows(sql.page(100_000)).map { it.id })
        // Note-as-label rows (blank payee) are matched by their note, like the Stats payee list.
        val byNote = SearchSql.build(SearchCriteria(payee = "lunch"), cats, wallets)!!
        assertEquals(all.filter { it.payee.isBlank() && it.note.trim() == "lunch" }.map { it.id }, agg.rows(byNote.page(100_000)).map { it.id })
    }

    @Test
    fun `cyrillic search matches lower, Capitalised and UPPER notes`() = runBlocking {
        listOf("обед в кафе", "Обед", "ОБЕД дома", "ужин").forEachIndexed { i, note ->
            db.transactionDao().insert(Transaction(amountMinor = 100, type = TransactionType.EXPENSE, categoryId = 1, note = note, date = i.toLong(), walletId = 1))
        }
        val sql = SearchSql.build(SearchCriteria(query = "обед"), cats, wallets)!!
        assertEquals(3, agg.rows(sql.page(10)).size)
    }

    @Test
    fun `fractional rates differ from per-row conversion by rounding only`() = runBlocking {
        seed(1_500)
        val frac = CurrencySnapshot("UZS", listOf(uzs, usd.copy(exchangeRateToBase = 12_750.45), eur.copy(exchangeRateToBase = 13_999.99), archived), table)
        val (y, m) = currentCycleYearMonth(1)
        val (s, e) = getMonthRange(y, m, 1)
        val monthTx = db.transactionDao().getByMonth(s, e).first()
        val base = frac.toBase(monthTx)
        val oldExp = base.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val newExp = frac.sumBaseMinor(agg.periodSumsOnce(s, e), TransactionType.EXPENSE)
        assertTrue("|$oldExp − $newExp| within rounding", abs(oldExp - newExp) <= monthTx.size / 2 + 1)
    }

    // ── Time budgets on 10k transactions ─────────────────────────────────────

    private fun newAnalytics(y: Int, m: Int, startDay: Int, period: AnalyticsPeriod = AnalyticsPeriod.CYCLE) = runBlocking {
        val (s, e) = getMonthRange(y, m, startDay)
        val prevCal = Calendar.getInstance().apply { set(y, m - 1, 1); add(Calendar.MONTH, -1) }
        val (ps, pe) = getMonthRange(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH) + 1, startDay)
        val trend = trendBuckets(y, m, startDay)
        computeAnalyticsState(
            p = AnalyticsParams("UZS", false, startDay, y, m, period, 0L),
            periodStart = s, periodEnd = e, prevLabel = "prev",
            lists = AnalyticsLists(
                db.transactionDao().getByMonth(s, e).first(), db.transactionDao().getByMonth(ps, pe).first(),
                cats, listOf(BudgetLimit(1, 100_000_00))
            ),
            trend = trend,
            buckets = agg.bucketSumsOnce(trend.bounds),
            balances = agg.balanceInputsOnce(),
            others = AnalyticsOthers(wallets, emptyList(), emptyList(), emptyList()),
            fx = fx,
            forecastSpending = ForecastSpendingUseCase(),
            generateInsights = GenerateInsightsUseCase()
        )
    }

    private inline fun timeMs(block: () -> Unit): Long {
        block() // warm-up (class loading, statement compilation)
        return (1..3).map { val t = System.nanoTime(); block(); (System.nanoTime() - t) / 1_000_000 }.sorted()[1]
    }

    @Test
    fun `10k transactions - key computations stay within the time budget`() = runBlocking {
        seed(10_000)
        val (y, m) = currentCycleYearMonth(1)
        val (s, e) = getMonthRange(y, m, 1)
        val catMap = cats.associateBy { it.id }
        val walletMap = wallets.associateBy { it.id }

        val oldHome = timeMs {
            runBlocking {
                val monthTx = db.transactionDao().getByMonth(s, e).first()
                val all = db.transactionDao().getAll().first()
                oldTotals(monthTx, null)
                wallets.map { fx.walletBalanceMinor(it, all) }
                all.take(6)
            }
        }
        val newHome = timeMs {
            runBlocking {
                homeCycleTotals(agg.periodSumsOnce(s, e), fx, null)
                val inputs = agg.balanceInputsOnce()
                wallets.map { fx.walletBalanceMinor(it, inputs) }
                agg.latestOnce(6)
            }
        }
        val oldAnalytics = timeMs {
            runBlocking {
                val all = db.transactionDao().getAll().first()
                oldTrend(all, y, m, 1)
                CalculateNetWorthUseCase()(wallets, all, emptyList(), emptyList(), fx)
                fx.toBase(db.transactionDao().getByMonth(s, e).first()).filter { it.type == TransactionType.EXPENSE }
                    .groupBy { Calendar.getInstance().apply { timeInMillis = it.date }.get(Calendar.DAY_OF_MONTH) }
            }
        }
        val newAnalyticsMs = timeMs { newAnalytics(y, m, 1) }
        val newYearMs = timeMs { newAnalytics(y, 12, 1, AnalyticsPeriod.YEAR) }
        val criteria = SearchCriteria(query = "taxi")
        val oldSearch = timeMs {
            runBlocking {
                val all = db.transactionDao().getAll().first()
                val hits = SearchViewModel.filterTransactions(all, criteria.query, null, null, null, SearchDateRange.ALL, catMap, walletMap)
                hits.associate { it.id to fx.baseMinor(it) }
            }
        }
        val newSearch = timeMs {
            runBlocking {
                val sql = SearchSql.build(criteria, cats, wallets)!!
                agg.rows(sql.page(61)).associate { it.id to fx.baseMinor(it) }
                searchNetBaseMinor(agg.sums(sql.summary()), fx)
            }
        }
        println("PERF 10k: home old=${oldHome}ms new=${newHome}ms | analytics old=${oldAnalytics}ms new=${newAnalyticsMs}ms (year view ${newYearMs}ms) | search old=${oldSearch}ms new=${newSearch}ms")
        assertTrue("home ${newHome}ms", newHome < 500)
        assertTrue("analytics ${newAnalyticsMs}ms", newAnalyticsMs < 500)
        assertTrue("analytics year ${newYearMs}ms", newYearMs < 500)
        assertTrue("search ${newSearch}ms", newSearch < 500)
    }
}
