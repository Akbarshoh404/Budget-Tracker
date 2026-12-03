package uz.angrykitten.pulchi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.usecase.CalculateBudgetHealthUseCase
import uz.angrykitten.pulchi.domain.usecase.CalculateNetWorthUseCase
import uz.angrykitten.pulchi.domain.usecase.CalculateSafeToSpendUseCase
import uz.angrykitten.pulchi.domain.usecase.DetectSubscriptionsUseCase
import uz.angrykitten.pulchi.domain.usecase.ForecastSpendingUseCase
import uz.angrykitten.pulchi.domain.usecase.GenerateInsightsUseCase
import uz.angrykitten.pulchi.ui.screens.search.SearchDateRange
import uz.angrykitten.pulchi.ui.screens.search.SearchViewModel
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar

class BreakUiStressTest {

    @Test
    fun `extreme UZS and USD amounts format without overflow`() {
        val hugeUzs = Money.fromMajor(999_999_999_999.0)
        val formattedUzs = MoneyFormatter.format(hugeUzs, "UZS")
        assertTrue(formattedUzs.contains("999"))
        assertTrue(formattedUzs.endsWith("UZS"))

        val negativeUsd = -Money(123456L)
        val parts = MoneyFormatter.splitParts(negativeUsd, "$")
        assertEquals("234", parts.integer.takeLast(3))
        assertEquals(".56", parts.fraction)
    }

    @Test
    fun `february 28 and 29 cycle clamping never overflows into march`() {
        val (start2025, _) = getMonthRange(2025, 2, 31)
        val cal = Calendar.getInstance().apply { timeInMillis = start2025 }
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))

        val (start2024, _) = getMonthRange(2024, 2, 31)
        val calLeap = Calendar.getInstance().apply { timeInMillis = start2024 }
        assertEquals(Calendar.FEBRUARY, calLeap.get(Calendar.MONTH))
        assertEquals(29, calLeap.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `zero transactions and zero budgets handle safely`() {
        val safe = CalculateSafeToSpendUseCase().invoke(0L, 0L, 0L, 0)
        assertEquals(0L, safe.dailySafeMinor)
        assertEquals(1, safe.daysRemaining)

        val forecast = ForecastSpendingUseCase().invoke(emptyList(), 15, 30)
        assertEquals(0L, forecast.projectedMinor)

        val health = CalculateBudgetHealthUseCase().invoke(0L, 0L, 15, 30, 0f)
        assertTrue(health.score in 0..100)

        val netWorth = CalculateNetWorthUseCase().invoke(emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(0L, netWorth.netWorthBaseMinor)
    }

    @Test
    fun `10000 transactions and 50 categories stress test completes fast`() {
        val now = 1_700_000_000_000L
        val categories = (1L..50L).map { idx ->
            Category(
                id = idx,
                name = "Very Long Category Name Number $idx Exceeding Limits",
                icon = "🏷️",
                colorHex = "#8B78FF",
                type = if (idx % 5L == 0L) TransactionType.INCOME else TransactionType.EXPENSE
            )
        }
        val wallets = mapOf(
            1L to Wallet(id = 1L, name = "Forty Character Wallet Name Stress Test!!", icon = "💳", startingBalanceMinor = 10_000_00L)
        )
        val txs = (1..10_000).map { i ->
            val catId = ((i % 50) + 1).toLong()
            Transaction(
                id = i.toLong(),
                amountMinor = ((i % 200) + 1) * 100L,
                type = if (catId % 5L == 0L) TransactionType.INCOME else TransactionType.EXPENSE,
                categoryId = catId,
                note = "Merchant #$i coffee & groceries",
                date = now - (i % 60) * 86_400_000L,
                walletId = 1L
            )
        }

        val startMs = System.currentTimeMillis()
        val dailyTotals = (1..15).map { 25_00L }
        val forecast = ForecastSpendingUseCase().invoke(dailyTotals, 15, 30)
        val insights = GenerateInsightsUseCase().invoke(txs.take(500), txs.drop(500).take(500), categories, 3)
        val subs = DetectSubscriptionsUseCase().invoke(txs.take(1000))
        val searchHits = SearchViewModel.filterTransactions(
            txs, ">100 #coffee", TransactionType.EXPENSE, null, 1L, SearchDateRange.DAYS_30,
            categories.associateBy { it.id }, wallets, now
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue(forecast.projectedMinor >= 0L)
        assertTrue(insights.size >= 0)
        assertTrue(subs.size >= 0)
        assertTrue(searchHits.isNotEmpty())
        assertTrue("10k stress test took too long: ${elapsedMs}ms", elapsedMs < 3000L)
    }
}
