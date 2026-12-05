package uz.angrykitten.pulchi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.search.SearchCriteria
import uz.angrykitten.pulchi.ui.screens.search.SearchDateRange
import uz.angrykitten.pulchi.ui.screens.search.SearchSql
import uz.angrykitten.pulchi.ui.screens.search.SearchViewModel

class SearchFilterTest {

    private val now = 1_700_000_000_000L
    private val cats = mapOf(
        1L to Category(id = 1L, name = "Coffee", icon = "☕", colorHex = "#8B78FF", type = TransactionType.EXPENSE),
        2L to Category(id = 2L, name = "Salary", icon = "💼", colorHex = "#22C55E", type = TransactionType.INCOME)
    )
    private val wallets = mapOf(
        1L to Wallet(id = 1L, name = "Cash", icon = "💵", currency = "$", startingBalanceMinor = 0L),
        2L to Wallet(id = 2L, name = "Uzcard", icon = "💳", currency = "$", startingBalanceMinor = 0L)
    )
    private val txs = listOf(
        Transaction(id = 1L, categoryId = 1L, amountMinor = 25_00L, type = TransactionType.EXPENSE, date = now - 1_000L, note = "Morning latte #coffee", walletId = 1L),
        Transaction(id = 2L, categoryId = 1L, amountMinor = 150_00L, type = TransactionType.EXPENSE, date = now - 10L * 86_400_000L, note = "Beans bag", walletId = 2L),
        Transaction(id = 3L, categoryId = 2L, amountMinor = 3000_00L, type = TransactionType.INCOME, date = now - 40L * 86_400_000L, note = "Monthly salary", walletId = 2L)
    )

    @Test
    fun `greater than and less than amount filters work`() {
        val over100 = SearchViewModel.filterTransactions(
            txs, ">100", null, null, null, SearchDateRange.ALL, cats, wallets, now
        )
        assertEquals(listOf(2L, 3L), over100.map { it.id })

        val under50 = SearchViewModel.filterTransactions(
            txs, "<50", null, null, null, SearchDateRange.ALL, cats, wallets, now
        )
        assertEquals(listOf(1L), under50.map { it.id })
    }

    @Test
    fun `tag, wallet, and date range filters combine`() {
        val tagged = SearchViewModel.filterTransactions(
            txs, "#coffee", null, null, null, SearchDateRange.DAYS_7, cats, wallets, now
        )
        assertEquals(listOf(1L), tagged.map { it.id })

        val uzcard30d = SearchViewModel.filterTransactions(
            txs, "", null, null, 2L, SearchDateRange.DAYS_30, cats, wallets, now
        )
        assertEquals(listOf(2L), uzcard30d.map { it.id })
    }

    @Test
    fun `name matching checks the stored and the displayed name`() {
        assertTrue(SearchSql.nameMatches("Food", "Еда", "еда"))
        assertTrue(SearchSql.nameMatches("Food", "Oziq-ovqat", "oziq"))
        assertTrue(SearchSql.nameMatches("Food", "Еда", "foo"))
        assertTrue(SearchSql.nameMatches("Food", null, "food"))
        assertFalse(SearchSql.nameMatches("Food", null, "еда"))
        assertFalse(SearchSql.nameMatches("Food", "Еда", "транс"))
    }

    @Test
    fun `localized category and wallet labels become id alternatives in the SQL`() {
        val food = Category(id = 7L, name = "Food", icon = "", colorHex = "#000000", type = TransactionType.EXPENSE, isDefault = true)
        val gym = Category(id = 8L, name = "Gym", icon = "", colorHex = "#000000", type = TransactionType.EXPENSE)
        val cash = Wallet(id = 3L, name = "Cash", icon = "", currency = "$", startingBalanceMinor = 0L)
        val labels = mapOf("Food" to "Еда")
        val walletLabels = mapOf("Cash" to "Наличные")

        val byCategory = SearchSql.build(
            SearchCriteria(query = "ЕДА"), listOf(food, gym), listOf(cash),
            categoryLabel = { labels[it.name] }, walletLabel = { walletLabels[it.name] }
        )!!.toString()
        assertTrue(byCategory, byCategory.contains("categoryId IN (?)"))
        assertTrue(byCategory, byCategory.contains("7"))
        assertFalse(byCategory, byCategory.contains("walletId IN"))
        // payee / note matching is kept
        assertTrue(byCategory, byCategory.contains("searchKey LIKE"))

        val byWallet = SearchSql.build(
            SearchCriteria(query = "налич"), listOf(food, gym), listOf(cash),
            categoryLabel = { labels[it.name] }, walletLabel = { walletLabels[it.name] }
        )!!.toString()
        assertTrue(byWallet, byWallet.contains("walletId IN (?)"))
        assertFalse(byWallet, byWallet.contains("categoryId IN"))

        // Without labels the localized word finds no category (old behaviour).
        val noLabels = SearchSql.build(SearchCriteria(query = "еда"), listOf(food, gym), listOf(cash))!!.toString()
        assertFalse(noLabels, noLabels.contains("categoryId IN"))
    }
}
