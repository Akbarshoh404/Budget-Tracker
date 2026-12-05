package uz.angrykitten.pulchi.data.repository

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
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.testing.Seeder
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.testing.major

/** Split groups and tag-link hygiene on every delete path (incl. >500-id chunking). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SplitAndTagIntegrityTest {

    private lateinit var db: AppDatabase
    private lateinit var seed: Seeder
    private lateinit var repo: TransactionRepository

    @Before
    fun setUp() {
        db = inMemoryDb()
        seed = Seeder(db)
        repo = TransactionRepository(db, db.transactionDao(), db.transactionTemplateDao(), db.savedSearchDao(), db.tagDao())
    }

    @After
    fun tearDown() = db.close()

    private fun part(cat: Long, minor: Long, wallet: Long) = Transaction(
        id = 77, amountMinor = minor, type = TransactionType.EXPENSE, categoryId = cat, date = 5, walletId = wallet,
        parentId = 3, splitGroupId = "ignored"
    )

    @Test
    fun `split parts get fresh ids, the group id and every tag, and one part can be deleted alone`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val (food, taxi, fun_) = Triple(seed.category("Food"), seed.category("Taxi"), seed.category("Fun"))
        val (t1, t2) = seed.tag("trip") to seed.tag("work")
        val ids = repo.insertSplitGroup("g1", listOf(part(food.id, 600, cash.id), part(taxi.id, 300, cash.id), part(fun_.id, 100, cash.id)), listOf(t1.id, t2.id, t1.id))
        assertEquals(3, ids.distinct().size)
        val group = repo.getSplitGroup("g1")
        assertEquals(ids, group.map { it.id })
        assertTrue(group.all { it.splitGroupId == "g1" && it.parentId == null })
        assertEquals(1_000L, group.sumOf { it.amountMinor })
        assertEquals(6, db.tagDao().getAllTransactionTags().size) // duplicates collapsed

        val removed = repo.deleteUndoable(group[1])
        assertEquals(listOf(ids[0], ids[2]), repo.observeSplitGroup("g1").first().map { it.id })
        assertEquals(4, db.tagDao().getAllTransactionTags().size)
        repo.restore(removed)
        assertEquals(ids, repo.getSplitGroup("g1").map { it.id })
        assertEquals(6, db.tagDao().getAllTransactionTags().size)
    }

    @Test
    fun `deleting a group leaves other groups and their tags alone`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val tag = seed.tag("t")
        repo.insertSplitGroup("a", listOf(part(food.id, 1, cash.id), part(food.id, 2, cash.id)), listOf(tag.id))
        val b = repo.insertSplitGroup("b", listOf(part(food.id, 3, cash.id), part(food.id, 4, cash.id)), listOf(tag.id))
        val deleted = repo.deleteSplitGroup("a")
        assertEquals(2, deleted.transactions.size)
        assertEquals(2, deleted.tagLinks.size)
        assertEquals(b, db.transactionDao().getAllOnce().map { it.id })
        assertEquals(b.toSet(), db.tagDao().getAllTransactionTags().map { it.transactionId }.toSet())
        assertTrue(repo.deleteSplitGroup("missing").isEmpty)
    }

    @Test
    fun `bulk delete of more than 500 ids removes every row and link, undo restores all`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val tag = seed.tag("bulk")
        val rows = (1..1_201).map { seed.expense(cash, food, it.toLong(), date = it.toLong()) }
        db.tagDao().insertTransactionTags(rows.map { TransactionTag(it.id, tag.id) })
        val keep = seed.expense(cash, food, major(1), date = 1).also { seed.link(it, tag) }

        val deleted = repo.deleteByIdsUndoable(rows.map { it.id })
        assertEquals(1_201, deleted.transactions.size)
        assertEquals(1_201, deleted.tagLinks.size)
        assertEquals(listOf(keep.id), db.transactionDao().getAllOnce().map { it.id })
        assertEquals(listOf(keep.id), db.tagDao().getAllTransactionTags().map { it.transactionId })

        repo.restore(deleted)
        assertEquals(1_202, db.transactionDao().getAllOnce().size)
        assertEquals(1_202, db.tagDao().getAllTransactionTags().size)

        repo.deleteByIds(rows.map { it.id }) // non-undoable path, same chunking
        assertEquals(listOf(keep.id), db.tagDao().getAllTransactionTags().map { it.transactionId })
    }

    @Test
    fun `restore skips links to tags deleted in the meantime`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val (keepTag, goneTag) = seed.tag("keep") to seed.tag("gone")
        val tx = seed.expense(cash, food, major(1), date = 1).also { seed.link(it, keepTag, goneTag) }
        val deleted = repo.deleteUndoable(tx)
        db.tagDao().deleteTag(goneTag)
        repo.restore(deleted)
        assertEquals(listOf(keepTag.id), db.tagDao().getTagIdsForTransaction(tx.id))
    }

    @Test
    fun `plain deletes, clear-all and tag deletes never leave orphan links`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val (a, b) = seed.tag("a") to seed.tag("b")
        val t1 = seed.expense(cash, food, 1, date = 1).also { seed.link(it, a, b) }
        val t2 = seed.expense(cash, food, 2, date = 2).also { seed.link(it, a, b) }
        val t3 = seed.expense(cash, food, 3, date = 3).also { seed.link(it, a) }

        repo.delete(t1)
        assertEquals(setOf(t2.id, t3.id), db.tagDao().getAllTransactionTags().map { it.transactionId }.toSet())
        db.tagDao().deleteTag(b)
        assertEquals(setOf(t2.id to a.id, t3.id to a.id), db.tagDao().getAllTransactionTags().map { it.transactionId to it.tagId }.toSet())

        // snapshot + restoreTags round trip (used by Home / Search undo).
        val snap = repo.snapshotTags(listOf(t2.id, t3.id))
        db.transactionDao().deleteTagLinksFor(listOf(t2.id, t3.id))
        repo.restoreTags(snap)
        assertEquals(2, db.tagDao().getAllTransactionTags().size)

        repo.clearAll()
        assertTrue(db.transactionDao().getAllOnce().isEmpty())
        assertTrue(db.tagDao().getAllTransactionTags().isEmpty())
        assertEquals(1, db.tagDao().getAllOnce().size) // tags themselves survive
    }
}
