package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetAlertTest {

    private fun tx(cat: Long, minor: Long, wallet: Long? = null, type: TransactionType = TransactionType.EXPENSE) =
        Transaction(amountMinor = minor, type = type, categoryId = cat, date = 0L, walletId = wallet)

    @Test
    fun `spends are per category, expenses only, and include rollover`() {
        val limits = listOf(
            BudgetLimit(categoryId = 1, monthlyLimitMinor = 100_00),
            BudgetLimit(categoryId = 2, monthlyLimitMinor = 50_00, rolloverEnabled = true),
            BudgetLimit(categoryId = 3, monthlyLimitMinor = 0)
        )
        val current = listOf(tx(1, 30_00), tx(1, 20_00), tx(1, 999_00, type = TransactionType.INCOME), tx(2, 10_00))
        val previous = listOf(tx(2, 20_00))
        val spends = BudgetAlertPlanner.spends(limits, current, previous)
        assertEquals(listOf(CategorySpend(1, 50_00, 100_00), CategorySpend(2, 10_00, 80_00)), spends)
    }

    @Test
    fun `expenses in another wallet currency are converted to base before evaluation`() {
        val usd = Wallet(id = 7, name = "USD", icon = "", currency = "$", exchangeRateToBase = 12_700.0)
        val fx = CurrencySnapshot("UZS", listOf(usd), RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0), 1L))
        val current = fx.toBase(listOf(tx(1, 10_00, wallet = 7))) // $10 → 127,000 UZS
        val spends = BudgetAlertPlanner.spends(listOf(BudgetLimit(1, 150_000_00)), current, emptyList())
        assertEquals(127_000_00L, spends.single().spentMinor)
        assertEquals(BudgetAlertLevel.WARNING_80, BudgetAlertPlanner.plan(spends, emptyMap()).single().level)
    }

    @Test
    fun `each level fires once per category, the most severe new level only`() {
        val spends = listOf(
            CategorySpend(1, 80_00, 100_00),   // exactly 80%
            CategorySpend(2, 120_00, 100_00),  // straight past 100%
            CategorySpend(3, 10_00, 100_00)    // nothing
        )
        val first = BudgetAlertPlanner.plan(spends, emptyMap())
        assertEquals(
            listOf(1L to BudgetAlertLevel.WARNING_80, 2L to BudgetAlertLevel.EXCEEDED_100),
            first.map { it.categoryId to it.level }
        )
        val alreadyAlerted = first.associate { it.categoryId to it.level }
        assertTrue(BudgetAlertPlanner.plan(spends, alreadyAlerted).isEmpty())

        val later = listOf(CategorySpend(1, 101_00, 100_00), CategorySpend(2, 200_00, 100_00))
        assertEquals(listOf(1L to BudgetAlertLevel.EXCEEDED_100), BudgetAlertPlanner.plan(later, alreadyAlerted).map { it.categoryId to it.level })
    }

    @Test
    fun `store persists per cycle and resets when the cycle changes`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = BudgetAlertStore.from(ctx)
        val a = BudgetAlert(1, BudgetAlertLevel.WARNING_80, 80_00, 100_00)
        store.markAlerted("cycleA", listOf(a))
        assertEquals(mapOf(1L to BudgetAlertLevel.WARNING_80), BudgetAlertStore.from(ctx).alerted("cycleA"))
        store.markAlerted("cycleA", listOf(a.copy(categoryId = 2, level = BudgetAlertLevel.EXCEEDED_100)))
        assertEquals(2, store.alerted("cycleA").size)

        assertTrue(store.alerted("cycleB").isEmpty())
        store.markAlerted("cycleB", listOf(a.copy(categoryId = 3)))
        assertEquals(mapOf(3L to BudgetAlertLevel.WARNING_80), store.alerted("cycleB"))
        assertTrue(store.alerted("cycleA").isEmpty())
    }

    @Test
    @Config(qualifiers = "ru")
    fun `alert texts are localized`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Еда: бюджет превышен", ctx.getString(R.string.workers_budget_100_title, "Еда"))
    }

    @Test
    fun `notification glyph and tap intent are provided in one place`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val n = PulchiNotifications.builder(ctx, PulchiNotifications.CHANNEL_BUDGET, PulchiNotifications.Target.BUDGETS).build()
        assertEquals(R.drawable.ic_stat_pulchi, n.smallIcon.resId)
        assertTrue(n.contentIntent != null)
    }
}
