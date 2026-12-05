package uz.angrykitten.pulchi.ui.screens.transactions.entry

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType

/** The add sheet's DAO queries: payee history, category usage, last entry per type. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EntryDaoQueriesTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun tx(type: TransactionType, payee: String, cat: Long, date: Long, created: Long, group: String? = null) = Transaction(
        amountMinor = 1_000_00, type = type, categoryId = cat, payee = payee, date = date, createdAt = created,
        walletId = 1, splitGroupId = group
    )

    @Test
    fun `payee history, category usage and last per type`(): Unit = runBlocking {
        val dao = db.transactionDao()
        dao.insert(tx(TransactionType.EXPENSE, "Korzinka", 10, date = 1, created = 1))
        dao.insert(tx(TransactionType.EXPENSE, "korzinka", 12, date = 5, created = 2))
        dao.insert(tx(TransactionType.EXPENSE, "  ", 10, date = 3, created = 3))
        dao.insert(tx(TransactionType.INCOME, "Boss", 20, date = 2, created = 4))
        dao.insert(tx(TransactionType.TRANSFER, "ignored", 1, date = 2, created = 5))
        dao.insert(tx(TransactionType.EXPENSE, "Split", 10, date = 9, created = 9, group = "g"))

        val rows = dao.observePayeeHistory(100).first()
        assertEquals(listOf("Split", "korzinka", "Boss", "Korzinka"), rows.map { it.payee })
        val memories = PayeeMemoryBuilder.build(rows)
        assertEquals(2, memories.single { it.key == "korzinka" }.uses)
        assertEquals(12L, memories.single { it.key == "korzinka" }.categoryId)

        val usage = dao.observeCategoryUsage().first().associate { (it.type to it.categoryId) to it.uses }
        assertEquals(3, usage[TransactionType.EXPENSE to 10L])
        assertEquals(1, usage[TransactionType.EXPENSE to 12L])
        assertEquals(null, usage[TransactionType.TRANSFER to 1L])

        val last = dao.observeLastPerType().first().associateBy { it.type }
        assertEquals(3, last.size)
        assertEquals("  ", last.getValue(TransactionType.EXPENSE).payee) // newest non-split expense
        assertEquals("Boss", last.getValue(TransactionType.INCOME).payee)
        assertEquals("ignored", last.getValue(TransactionType.TRANSFER).payee)
    }
}
