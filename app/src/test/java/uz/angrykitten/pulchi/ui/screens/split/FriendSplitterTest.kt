package uz.angrykitten.pulchi.ui.screens.split

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.attachments.ReceiptStore
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

/** Split with friends against a real database: the wallet loses the whole bill, spending is only your part. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FriendSplitterTest {

    @get:Rule val tmp = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var txRepo: TransactionRepository
    private lateinit var loans: LoanRepository
    private lateinit var splitter: FriendSplitter
    private lateinit var receipts: ReceiptStore

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        receipts = ReceiptStore(tmp.newFolder("receipts"))
        txRepo = TransactionRepository(db, db.transactionDao(), db.transactionTemplateDao(), db.savedSearchDao(), db.tagDao(), receipts)
        loans = LoanRepository(db, db.loanContactDao(), db.loanEventDao(), db.debtDao())
        splitter = FriendSplitter(db, txRepo, loans, CategoryTagRepository(db.categoryDao(), db.categoryGroupDao(), db.tagDao()))
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "c", startingBalanceMinor = 1_000_000_00, currency = "UZS"))
        db.categoryDao().insert(Category(id = 1, name = "Food", icon = "f", colorHex = "#000000", type = TransactionType.EXPENSE))
        Unit
    }

    @After
    fun tearDown() = db.close()

    private fun bill(minor: Long) = Transaction(
        amountMinor = minor, type = TransactionType.EXPENSE, categoryId = 1, payee = "Cafe", date = 5_000L,
        walletId = 1, originalAmountMinor = 8_00, originalCurrency = "$"
    )

    private suspend fun walletBalance(): Long {
        val wallets = db.walletDao().getAllOnce()
        val fx = CurrencySnapshot("UZS", wallets, loanEvents = db.loanEventDao().getAll())
        return fx.walletBalanceMinor(wallets.single(), db.transactionDao().getAllOnce())
    }

    @Test
    fun `new bill - expense is your share, friends owe theirs, wallet drops by the whole bill`() = runBlocking {
        val split = FriendSplitMath.equal(100_000_00, listOf("Aziz", "Bek"), decimals = 0)
        val out = splitter.saveNew(bill(100_000_00), emptyList(), split, "UZS", "Cafe", "Split · Cafe")
        assertNotNull(out)

        val expense = db.transactionDao().getAllOnce().single()
        assertEquals(33_334_00L, expense.amountMinor)
        assertNull("typed original was for the whole bill", expense.originalAmountMinor)

        val debts = db.debtDao().getAllOnce()
        assertEquals(setOf("Aziz", "Bek"), debts.map { it.name }.toSet())
        assertTrue(debts.all { it.direction == DebtDirection.OWED_TO_ME && it.remainingAmountMinor == 33_333_00L && it.currency == "UZS" })
        val events = db.loanEventDao().getAll()
        assertTrue(events.all { it.kind == LoanEventKind.LENT && it.walletId == 1L && it.note == "Split · Cafe" })

        assertEquals(1_000_000_00L - 100_000_00L, walletBalance())
    }

    @Test
    fun `existing expense - amount becomes your share, undo restores everything`() = runBlocking {
        val id = txRepo.insert(bill(90_00))
        val split = FriendSplitMath.custom(90_00, listOf(FriendShare("Aziz", 50_00)))
        val out = splitter.splitExisting(id, split, "UZS", "Cafe", "n")!!
        assertEquals(40_00L, txRepo.getById(id)!!.amountMinor)
        assertEquals(1_000_000_00L - 90_00L, walletBalance())

        splitter.undo(out)
        assertEquals(90_00L, txRepo.getById(id)!!.amountMinor)
        assertTrue(db.debtDao().getAllOnce().isEmpty())
        assertTrue(db.loanEventDao().getAll().isEmpty())
        assertEquals(1_000_000_00L - 90_00L, walletBalance())
    }

    @Test
    fun `invalid splits save nothing`() = runBlocking {
        val tooMuch = FriendSplitMath.custom(100_00, listOf(FriendShare("Aziz", 150_00)))
        assertNull(splitter.saveNew(bill(100_00), emptyList(), tooMuch, "UZS", "Cafe", "n"))
        val wrongTotal = FriendSplitMath.equal(50_00, listOf("Aziz"), 0)
        assertNull(splitter.saveNew(bill(100_00), emptyList(), wrongTotal, "UZS", "Cafe", "n"))
        assertTrue(db.transactionDao().getAllOnce().isEmpty())
        assertTrue(db.debtDao().getAllOnce().isEmpty())
    }

    @Test
    fun `deleting a transaction trashes its receipts and undo brings them back`() = runBlocking {
        val id = txRepo.insert(bill(10_00))
        receipts.newFileIn(receipts.dirFor(id)).writeText("jpeg")
        val deleted = txRepo.deleteUndoable(txRepo.getById(id)!!)
        assertTrue(receipts.list(id).isEmpty())
        assertEquals(1, deleted.receiptTrash.size)

        txRepo.restore(deleted)
        assertEquals("jpeg", receipts.list(id).single().readText())

        txRepo.deleteByIds(listOf(id))
        assertTrue(receipts.list(id).isEmpty())
        assertTrue(receipts.trashedNames().isEmpty())
    }
}
