package uz.angrykitten.pulchi.viewmodel

import uz.angrykitten.pulchi.testing.runVmTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.usecase.SubscriptionCadence
import uz.angrykitten.pulchi.testing.Cycle
import uz.angrykitten.pulchi.testing.DAY_MS
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.awaitCallback
import uz.angrykitten.pulchi.testing.major

/** Budgets: category limits with rollover, the overall budget, subscriptions → recurring rules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BudgetsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    @Test
    fun `limits, rollover from last cycle and spend in base currency`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS", monthStartDay = 25)
        val cur = Cycle.current(25)
        val prev = Cycle.previous(25)
        env.seed {
            val cash = wallet("Cash", "UZS")
            val card = wallet("Card", "$", rateToBase = 12_500.0)
            val food = category("Food")
            val taxi = category("Taxi")
            val fun_ = category("Fun")
            val rent = category("Rent")
            limit(food, major(1_000_000), rollover = true)
            limit(taxi, major(300_000), rollover = false)
            limit(rent, major(500_000), rollover = true)
            // Previous cycle
            expense(cash, food, major(400_000), date = prev.start)     // 600,000 unused → rolls over
            expense(cash, taxi, major(100_000), date = prev.start)     // rollover off
            expense(cash, rent, major(700_000), date = prev.start)     // overspent → no negative rollover
            // Current cycle
            expense(cash, food, major(250_000), date = cur.start)
            expense(card, food, major(10), date = cur.start)           // $10 = 125,000 UZS
            expense(cash, taxi, major(50_000), date = cur.start)
            expense(cash, fun_, major(20_000), date = cur.start)       // no limit
        }
        val vm = env.budgetsViewModel()
        val s = vm.uiState.await("budgets") { it.currencySymbol == "UZS" && it.items.size == 4 }
        val byName = s.items.associateBy { it.category.name }

        with(byName.getValue("Food")) {
            assertEquals(major(375_000), spentMinor)
            assertEquals(major(1_000_000), baseLimitMinor)
            assertEquals(major(600_000), rolloverAddedMinor)
            assertEquals(major(1_600_000), effectiveLimitMinor)
            assertTrue(hasLimit && rolloverEnabled)
        }
        with(byName.getValue("Taxi")) {
            assertEquals(0L, rolloverAddedMinor)
            assertEquals(major(300_000), effectiveLimitMinor)
        }
        assertEquals(0L, byName.getValue("Rent").rolloverAddedMinor)
        with(byName.getValue("Fun")) {
            assertFalse(hasLimit)
            assertEquals(major(20_000), spentMinor)
        }
        assertEquals(major(1_600_000 + 300_000 + 500_000), s.categoryLimitsMinor)
        assertEquals(s.categoryLimitsMinor, s.totalBudgetMinor)
        assertEquals(major(375_000 + 50_000 + 20_000), s.totalSpentMinor)
        // Biggest spender first.
        assertEquals("Food", s.items.first().category.name)

        // Overall budget overrides the sum of limits.
        vm.setOverallBudgetMinor(major(5_000_000))
        val withOverall = vm.uiState.await("overall budget") { it.overallBudgetMinor == major(5_000_000) }
        assertEquals(major(5_000_000), withOverall.totalBudgetMinor)
        assertEquals(s.categoryLimitsMinor, withOverall.categoryLimitsMinor)

        vm.setOverallBudgetMinor(-5) // clamps to 0 = cleared
        val cleared = vm.uiState.await("overall cleared") { it.overallBudgetMinor == 0L }
        assertEquals(s.categoryLimitsMinor, cleared.totalBudgetMinor)
    }

    @Test
    fun `setting and removing limits re-emits the items`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        val food = env.seed {
            val cash = wallet("Cash", "UZS")
            val food = category("Food")
            expense(cash, food, major(10_000), date = Cycle.current(1).start)
            food
        }
        val vm = env.budgetsViewModel()
        vm.uiState.await { it.items.size == 1 && !it.items.single().hasLimit }

        vm.setLimit(food.id, 250_000.5, rollover = true)
        val set = vm.uiState.await("limit set") { it.items.single().hasLimit }.items.single()
        assertEquals(25_000_050L, set.baseLimitMinor)
        assertTrue(set.rolloverEnabled)

        vm.setLimitMinor(food.id, 0L, rollover = false) // ignored: must be > 0
        vm.setLimitMinor(food.id, major(90_000), rollover = false)
        vm.uiState.await("limit changed") { it.items.single().baseLimitMinor == major(90_000) && !it.items.single().rolloverEnabled }

        val item = vm.uiState.value.items.single()
        awaitCallback<Unit>("removed") { done -> vm.removeLimit(item) { done(Unit) } }
        val removed = vm.uiState.await("limit removed") { !it.items.single().hasLimit }
        assertEquals(0L, removed.totalBudgetMinor)
    }

    @Test
    fun `detected subscription becomes a recurring rule in its wallet currency`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        val now = System.currentTimeMillis()
        val card = env.seed {
            val card = wallet("Card", "$", rateToBase = 12_500.0)
            val subs = category("Subscriptions")
            listOf(60L, 30L, 0L).forEach { daysAgo ->
                expense(card, subs, major(10), date = now - daysAgo * DAY_MS - 60_000L, payee = "Netflix")
            }
            card
        }
        val vm = env.budgetsViewModel()
        val s = vm.uiState.await("subscription detected") { it.subscriptions.isNotEmpty() }
        val item = s.subscriptions.single()
        assertEquals("Netflix", item.sub.label)
        assertEquals(SubscriptionCadence.MONTHLY, item.sub.cadence)
        assertEquals(major(125_000), item.sub.amountMinor)          // detection runs in base currency
        assertEquals(major(10), item.walletAmountMinor)             // a rule posts in the wallet's currency
        assertEquals(major(125_000), s.subscriptionsMonthlyMinor)
        assertFalse(item.hasRule)

        awaitCallback<Unit>("makeRecurring") { done -> vm.makeRecurring(item) { done(Unit) } }
        val after = vm.uiState.await("rule covers subscription") { it.subscriptions.singleOrNull()?.hasRule == true }
        val rule = env.db.recurringTransactionDao().getAllOnce().single()
        assertEquals(major(10), rule.amountMinor)
        assertEquals(card.id, rule.walletId)
        assertEquals(RecurringFrequency.MONTHLY, rule.frequency)
        assertEquals("Netflix", rule.note)
        assertTrue("next due is not in the past", rule.nextDue >= now - DAY_MS)
        // Active recurring expenses are shown converted to base.
        assertEquals(listOf(major(125_000)), after.activeRecurring.map { it.amountMinor })
    }
}
