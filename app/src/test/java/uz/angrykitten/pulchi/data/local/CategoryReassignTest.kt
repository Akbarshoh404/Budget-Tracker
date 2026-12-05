package uz.angrykitten.pulchi.data.local

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.testing.Seeder
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.testing.major

/** CategoryDao.deleteAndReassign and CategoryTagRepository.deleteCategoryReassigning. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CategoryReassignTest {

    private lateinit var db: AppDatabase
    private lateinit var seed: Seeder
    private lateinit var repo: CategoryTagRepository

    @Before
    fun setUp() {
        db = inMemoryDb()
        seed = Seeder(db)
        repo = CategoryTagRepository(db.categoryDao(), db.categoryGroupDao(), db.tagDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `reassign moves transactions, rules, templates and a budget the target lacks`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val groceries = seed.category("Groceries")
        val taxi = seed.category("Taxi")
        val a = seed.expense(cash, food, major(1), date = 1)
        val b = seed.expense(cash, taxi, major(2), date = 1)
        seed.recurring(cash, food, major(3))
        seed.template("T", cash, food, major(4))
        seed.limit(food, major(500_000), rollover = true)
        assertEquals(CategoryUsageCounts(1, 1, 1, 1), counts(food.id))

        db.categoryDao().deleteAndReassign(food.id, groceries.id)

        assertNull(db.categoryDao().getById(food.id))
        assertEquals(groceries.id, db.transactionDao().getById(a.id)!!.categoryId)
        assertEquals(taxi.id, db.transactionDao().getById(b.id)!!.categoryId)
        assertEquals(groceries.id, db.recurringTransactionDao().getAllOnce().single().categoryId)
        assertEquals(groceries.id, db.transactionTemplateDao().getAllOnce().single().categoryId)
        val limit = db.budgetLimitDao().getAllOnce().single()
        assertEquals(groceries.id, limit.categoryId)
        assertEquals(major(500_000), limit.monthlyLimitMinor)
        assertTrue(limit.rolloverEnabled)
        assertEquals(CategoryUsageCounts(0, 0, 0, 0), counts(food.id))
    }

    @Test
    fun `target's own budget wins and the deleted one is dropped`(): Unit = runBlocking {
        val food = seed.category("Food")
        val groceries = seed.category("Groceries")
        seed.limit(food, major(500_000))
        seed.limit(groceries, major(200_000))
        db.categoryDao().deleteAndReassign(food.id, groceries.id)
        val limits = db.budgetLimitDao().getAllOnce()
        assertEquals(listOf(groceries.id to major(200_000)), limits.map { it.categoryId to it.monthlyLimitMinor })
    }

    @Test
    fun `repository falls back to the same-type Other category, creating it once`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val bonus = seed.category("Bonus", TransactionType.INCOME)
        val taxi = seed.category("Taxi")
        seed.expense(cash, food, major(1), date = 1)
        seed.expense(cash, taxi, major(1), date = 1)

        // Target of another type is rejected → "Other" (expense) is created.
        repo.deleteCategoryReassigning(food, bonus.id)
        val other = db.categoryDao().getAllOnce().single { it.name == "Other" }
        assertEquals(TransactionType.EXPENSE, other.type)
        assertEquals(other.id, db.transactionDao().getAllOnce().first { it.amountMinor == major(1) && it.categoryId != taxi.id }.categoryId)

        // Next delete reuses it (matched case- and space-insensitively).
        repo.deleteCategoryReassigning(taxi, null)
        assertEquals(1, db.categoryDao().getAllOnce().count { it.name.trim().equals("other", true) })
        assertTrue(db.transactionDao().getAllOnce().all { it.categoryId == other.id })
    }

    @Test
    fun `unused category is just deleted, a budget-only one hands its budget to Other`(): Unit = runBlocking {
        val lonely = seed.category("Lonely")
        repo.deleteCategoryReassigning(lonely, null)
        assertNull(db.categoryDao().getById(lonely.id))
        assertTrue(db.categoryDao().getAllOnce().none { it.name == "Other" })

        val fun_ = seed.category("Fun")
        seed.limit(fun_, major(70_000))
        // Asking to reassign onto itself is ignored.
        repo.deleteCategoryReassigning(fun_, targetId = fun_.id)
        assertNull(db.categoryDao().getById(fun_.id))
        val other = db.categoryDao().getAllOnce().single { it.name == "Other" }
        assertEquals(listOf(other.id to major(70_000)), db.budgetLimitDao().getAllOnce().map { it.categoryId to it.monthlyLimitMinor })
    }

    private data class CategoryUsageCounts(val tx: Int, val budgets: Int, val recurring: Int, val templates: Int)

    private suspend fun counts(id: Long) = CategoryUsageCounts(
        db.categoryDao().countTransactions(id), db.categoryDao().countBudgetLimits(id),
        db.categoryDao().countRecurring(id), db.categoryDao().countTemplates(id)
    )
}
