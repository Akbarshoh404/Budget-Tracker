package uz.angrykitten.pulchi.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.DAY_MS
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.major
import uz.angrykitten.pulchi.testing.runVmTest
import uz.angrykitten.pulchi.ui.screens.search.ARG_CATEGORY_ID
import uz.angrykitten.pulchi.ui.screens.search.ARG_FROM
import uz.angrykitten.pulchi.ui.screens.search.ARG_PAYEE
import uz.angrykitten.pulchi.ui.screens.search.ARG_TO
import uz.angrykitten.pulchi.ui.screens.search.PAGE_SIZE
import java.util.Collections

/** Search: drill-down route args, query debounce, SQL paging and base-currency totals. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SearchViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv
    private lateinit var cash: Wallet
    private lateinit var card: Wallet
    private lateinit var food: Category
    private lateinit var taxi: Category
    private val t0 = 1_750_000_000_000L

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private suspend fun setUp(): List<Transaction> {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        return env.seed {
            cash = wallet("Cash", "UZS")
            card = wallet("Card", "$", rateToBase = 12_500.0)
            food = category("Food")
            taxi = category("Taxi")
            val salary = category("Salary", TransactionType.INCOME)
            listOf(
                expense(cash, food, major(50_000), date = t0, payee = "Korzinka"),
                expense(card, food, major(4), date = t0 + DAY_MS, payee = "Korzinka"),
                expense(cash, food, major(70_000), date = t0 + 2 * DAY_MS, note = "Korzinka"),        // label from note
                expense(cash, food, major(9_000), date = t0 + 10 * DAY_MS, payee = "Korzinka"),       // outside range
                expense(cash, taxi, major(20_000), date = t0 + DAY_MS, payee = "Korzinka"),           // other category
                expense(cash, food, major(30_000), date = t0 + DAY_MS, payee = "Makro"),
                income(card, salary, major(1_000), date = t0 + DAY_MS, payee = "Employer")
            )
        }
    }

    @Test
    fun `drill-down args filter by category, payee label and date range`() = runVmTest {
        val rows = setUp()
        val vm = env.searchViewModel(
            mapOf(ARG_CATEGORY_ID to food.id, ARG_PAYEE to " Korzinka ", ARG_FROM to t0, ARG_TO to t0 + 5 * DAY_MS)
        )
        val s = vm.results.await("drill-down results") { it.totalCount > 0 }
        val expected = rows.filter { it.categoryId == food.id && it.date < t0 + 5 * DAY_MS && (it.payee.ifBlank { it.note }) == "Korzinka" }
        assertEquals(expected.map { it.id }.sortedDescending(), s.results.map { it.id }.sortedDescending())
        assertEquals(3, s.totalCount)
        assertEquals(food.id, s.selectedCategoryId)
        assertEquals("Korzinka", s.selectedPayee)
        assertEquals(t0, s.customFromMs)
        assertTrue(s.hasCustomRange)
        // Newest first.
        assertEquals(s.results.sortedByDescending { it.date }, s.results)
        // Net in base: −(50,000 + $4 × 12,500 + 70,000)
        assertEquals(-major(50_000 + 50_000 + 70_000), s.netBaseMinor)
        assertEquals(major(50_000), s.baseMinor(s.results.first { it.walletId == card.id }))

        // Removing the payee chip widens the search to every Food row in range.
        vm.clearPayeeFilter()
        val widened = vm.results.await("payee removed") { it.selectedPayee == null && it.totalCount == 4 }
        assertTrue(widened.results.any { it.payee == "Makro" })
        vm.clearCustomRange()
        vm.results.await("range removed") { !it.hasCustomRange && it.totalCount == 5 }
    }

    @Test
    fun `negative and string route args follow the nav conventions`() = runVmTest {
        setUp()
        // -1 = "not set"; deep links may deliver numbers as strings.
        val vm = env.searchViewModel(mapOf(ARG_CATEGORY_ID to -1L, ARG_PAYEE to "  ", ARG_FROM to "$t0", ARG_TO to (t0 + DAY_MS + 1).toString()))
        val s = vm.results.await("string args") { it.totalCount > 0 }
        assertNull(s.selectedCategoryId)
        assertNull(s.selectedPayee)
        assertEquals(t0, s.customFromMs)
        assertEquals(5, s.totalCount) // every row dated t0 or t0 + 1 day
    }

    @Test
    fun `typing is debounced, results follow the last query only`() = runVmTest {
        setUp()
        val vm = env.searchViewModel()
        vm.results.await("start state") { it.wallets.size == 2 }
        val seenQueries = Collections.synchronizedList(ArrayList<String>())
        backgroundScope.launch(Dispatchers.Default) { vm.results.collect { seenQueries += it.query } }

        vm.setQuery("m")
        vm.setQuery("ma")
        vm.setQuery("mak")
        // The text field updates immediately; results wait for the 250 ms pause.
        assertEquals("mak", vm.query.value)
        assertNotEquals("mak", vm.results.value.query)

        val s = vm.results.await("debounced query") { it.query == "mak" }
        assertEquals(listOf("Makro"), s.results.map { it.payee })
        assertFalse("intermediate queries reached the results: $seenQueries", seenQueries.any { it == "m" || it == "ma" })

        // Clearing is not debounced and returns to the empty start state.
        vm.clearFilters()
        val cleared = vm.results.await("cleared") { it.query.isEmpty() }
        assertTrue(cleared.results.isEmpty())
        assertEquals(0, cleared.totalCount)
    }

    @Test
    fun `query matches category and wallet names and amount tokens`() = runVmTest {
        setUp()
        val vm = env.searchViewModel()
        vm.setQuery("taxi")
        assertEquals(listOf(major(20_000)), vm.results.await { it.query == "taxi" }.results.map { it.amountMinor })
        vm.setQuery("card")
        assertEquals(2, vm.results.await { it.query == "card" }.totalCount)
        vm.setQuery(">60000")
        assertEquals(listOf(major(70_000)), vm.results.await { it.query == ">60000" }.results.map { it.amountMinor })
        vm.setQuery("50,000")
        assertEquals(listOf(major(50_000)), vm.results.await { it.query == "50,000" }.results.map { it.amountMinor })
    }

    @Test
    fun `results are paged and totals cover every match`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        val total = PAGE_SIZE * 2 + 10
        env.seed {
            val cash = wallet("Cash", "UZS")
            val card = wallet("Card", "$", rateToBase = 12_500.0)
            val food = category("Food")
            repeat(total) { i ->
                if (i % 2 == 0) expense(cash, food, major(1_000), date = t0 + i * 60_000L, payee = "Evos")
                else expense(card, food, major(1), date = t0 + i * 60_000L, payee = "Evos")
            }
        }
        val vm = env.searchViewModel(mapOf(ARG_PAYEE to "Evos"))
        val first = vm.results.await("first page") { it.totalCount == total }
        assertEquals(PAGE_SIZE, first.results.size)
        assertTrue(first.hasMore)
        assertEquals(-(total / 2) * (major(1_000) + major(12_500)), first.netBaseMinor)

        vm.loadMore()
        val second = vm.results.await("second page") { it.results.size == PAGE_SIZE * 2 }
        assertTrue(second.hasMore)
        // Pages extend the list; they never reorder what was already shown.
        assertEquals(first.results.map { it.id }, second.results.take(PAGE_SIZE).map { it.id })

        vm.loadMore()
        val last = vm.results.await("last page") { it.results.size == total }
        assertFalse(last.hasMore)
        vm.loadMore() // no-op
        assertEquals(total, vm.results.value.results.size)

        // A filter change starts again from the first page.
        vm.setTypeFilter(TransactionType.EXPENSE)
        val reset = vm.results.await("paging reset") { it.selectedType == TransactionType.EXPENSE && it.results.size == PAGE_SIZE }
        assertTrue(reset.hasMore)
    }

    @Test
    fun `Cyrillic words match in any letter case`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        env.seed {
            val cash = wallet("Cash", "UZS")
            val food = category("Food")
            expense(cash, food, major(1), date = t0, note = "Обед с коллегами")
            expense(cash, food, major(2), date = t0, payee = "КОРЗИНКА")
            expense(cash, food, major(3), date = t0, note = "оБеД дома")
            expense(cash, food, major(4), date = t0, note = "ужин")
        }
        val vm = env.searchViewModel()
        vm.setQuery("обед")
        assertEquals(listOf(major(1), major(3)), vm.results.await { it.query == "обед" }.results.map { it.amountMinor }.sorted())
        vm.setQuery("Корзинка")
        assertEquals(listOf(major(2)), vm.results.await { it.query == "Корзинка" }.results.map { it.amountMinor })
    }

    @Test
    @Config(qualifiers = "ru")
    fun `built-in category and Cash wallet match their localized names`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        env.seed {
            val cash = wallet("Cash", "UZS")
            val card = wallet("Card", "UZS")
            val food = category("Food", isDefault = true)
            val renamed = category("Food", isDefault = false) // user-made: shown as typed, not translated
            expense(card, food, major(1), date = t0, note = "x")
            expense(card, renamed, major(2), date = t0, note = "y")
            expense(cash, renamed, major(3), date = t0, note = "z")
        }
        val vm = env.searchViewModel()
        vm.setQuery("еда")      // ru default_name_food = "Еда"
        assertEquals(listOf(major(1)), vm.results.await { it.query == "еда" }.results.map { it.amountMinor })
        vm.setQuery("НАЛИЧ")    // ru default_name_cash = "Наличные"
        assertEquals(listOf(major(3)), vm.results.await { it.query == "НАЛИЧ" }.results.map { it.amountMinor })
        vm.setQuery("food")     // the stored name still matches
        assertEquals(listOf(major(1), major(2), major(3)), vm.results.await { it.query == "food" }.results.map { it.amountMinor }.sorted())
    }

    @Test
    fun `deleting a result keeps its tags for undo`() = runVmTest {
        setUp()
        val tagged = env.seed {
            val t = tag("work")
            expense(cash, food, major(555), date = t0, payee = "Unique").also { link(it, t) }
        }
        val vm = env.searchViewModel()
        vm.setQuery("unique")
        vm.results.await { it.query == "unique" && it.totalCount == 1 }
        val deleted = uz.angrykitten.pulchi.testing.awaitCallback<uz.angrykitten.pulchi.data.repository.DeletedTransactions>("delete") { done ->
            vm.deleteTransaction(tagged, done)
        }
        vm.results.await("result removed") { it.query == "unique" && it.totalCount == 0 }
        vm.restoreDeleted(deleted)
        vm.results.await("result restored") { it.query == "unique" && it.totalCount == 1 }
        assertEquals(1, env.db.tagDao().getTagIdsForTransaction(tagged.id).size)
    }
}
