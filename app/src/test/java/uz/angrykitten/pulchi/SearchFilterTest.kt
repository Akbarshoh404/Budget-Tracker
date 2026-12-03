package uz.angrykitten.pulchi

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.search.SearchDateRange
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
}
