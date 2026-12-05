package uz.angrykitten.pulchi.locale

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.testing.Seeder
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.ui.screens.search.SearchCriteria
import uz.angrykitten.pulchi.ui.screens.search.SearchAmountToken
import uz.angrykitten.pulchi.ui.screens.search.SearchDateRange
import uz.angrykitten.pulchi.ui.screens.search.SearchSql
import uz.angrykitten.pulchi.ui.screens.search.SearchViewModel

/** Amount tokens in Search as a ru / uz user types them (decimal comma). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SearchAmountTokenTest {

    private lateinit var db: AppDatabase
    private lateinit var seed: Seeder

    @Before
    fun setUp() { db = inMemoryDb(); seed = Seeder(db) }

    @After
    fun tearDown() = db.close()

    private suspend fun amountsFor(query: String): List<Long> {
        val sql = SearchSql.build(SearchCriteria(query = query), db.categoryDao().getAllOnce(), db.walletDao().getAllOnce())!!
        return db.transactionDao().rawTransactions(sql.page(100)).map { it.amountMinor }.sorted()
    }

    /** The same query through the in-memory twin (SearchViewModel.filterTransactions). */
    private suspend fun inMemoryAmountsFor(query: String): List<Long> {
        val hits = SearchViewModel.filterTransactions(
            db.transactionDao().getAllOnce(), query, null, null, null, SearchDateRange.ALL,
            db.categoryDao().getAllOnce().associateBy { it.id }, db.walletDao().getAllOnce().associateBy { it.id }
        )
        return hits.map { it.amountMinor }.sorted()
    }

    private suspend fun assertBoth(expected: List<Long>, query: String) {
        assertEquals("SQL: $query", expected, amountsFor(query))
        assertEquals("in-memory: $query", expected, inMemoryAmountsFor(query))
    }

    private suspend fun seedAmounts() {
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        val food = seed.category("Food")
        listOf(12_50L, 125_00L, 12_500_00L, 50_000_00L, 1_234_56L).forEach { seed.expense(card, food, it, date = 1) }
    }

    @Test
    fun `dot decimals, grouping commas and comma thresholds`(): Unit = runBlocking {
        seedAmounts()
        assertEquals(listOf(12_50L), amountsFor("12.5"))
        assertEquals(listOf(50_000_00L), amountsFor("50,000"))
        assertEquals(listOf(125_00L, 1_234_56L, 12_500_00L, 50_000_00L), amountsFor(">12,5")) // threshold: comma = decimal
    }

    @Test
    fun `a decimal comma in an exact-amount token means the same as in thresholds`(): Unit = runBlocking {
        seedAmounts()
        assertEquals(listOf(12_50L), amountsFor("12,5"))
    }

    @Test
    fun `exact, greater and less tokens share one rule set in SQL and in memory`(): Unit = runBlocking {
        seedAmounts()
        assertBoth(listOf(12_50L), "12,5")
        assertBoth(listOf(12_50L), "12.50")
        assertBoth(listOf(12_500_00L), "12,500")     // single comma + 3 digits = grouping
        assertBoth(listOf(12_500_00L), "12.500")     // same for a dot
        assertBoth(listOf(1_234_56L), "1,234.56")
        assertBoth(listOf(1_234_56L), "1.234,56")
        assertBoth(listOf(1_234_56L), "1\u00A0234,56") // NBSP grouping stays one token
        assertBoth(listOf(50_000_00L), ">12,500")      // strictly greater than 12,500.00
        assertBoth(listOf(12_50L, 125_00L), "<1,234.56")
        assertBoth(listOf(125_00L, 1_234_56L), ">12,5 <12,500")
        assertBoth(listOf(12_50L, 125_00L, 1_234_56L, 12_500_00L, 50_000_00L), ">abc") // not a bound → ignored
        assertBoth(emptyList(), "12,5x")             // not a number → text search (no note matches)
    }

    @Test
    fun `token parser`() {
        assertEquals(12_50L, SearchAmountToken.parseMinor("12,5"))
        assertEquals(12_500_00L, SearchAmountToken.parseMinor("12,500"))
        assertEquals(1_234_56L, SearchAmountToken.parseMinor("1,234.56"))
        assertEquals(1_234_56L, SearchAmountToken.parseMinor("1\u00A0234,56"))
        assertEquals(null, SearchAmountToken.parseMinor("lunch"))
        assertEquals(null, SearchAmountToken.parseMinor("12a"))
        assertEquals(null, SearchAmountToken.parseMinor(","))
        assertEquals(true to 12_50L, SearchAmountToken.parseBound(">12,5"))
        assertEquals(false to 12_500_00L, SearchAmountToken.parseBound("<12,500"))
        assertEquals(null, SearchAmountToken.parseBound(">"))
    }
}
