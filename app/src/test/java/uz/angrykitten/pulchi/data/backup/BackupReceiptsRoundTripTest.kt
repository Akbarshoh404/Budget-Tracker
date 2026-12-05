package uz.angrykitten.pulchi.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.testing.IsolatedPreferences
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.BackupRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupReceiptsRoundTripTest {

    @get:Rule val tmp = TemporaryFolder()

    private lateinit var source: AppDatabase
    private lateinit var target: AppDatabase
    private lateinit var isolatedPrefs: IsolatedPreferences
    private val prefs: UserPreferences get() = isolatedPrefs.prefs

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        source = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        target = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        isolatedPrefs = IsolatedPreferences(context)
    }

    @After
    fun tearDown() {
        source.close()
        target.close()
        isolatedPrefs.close()
    }

    private suspend fun seed(db: AppDatabase) {
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "c", currency = "UZS"))
        db.categoryDao().insert(Category(id = 1, name = "Food", icon = "f", colorHex = "#000000", type = TransactionType.EXPENSE))
        db.transactionDao().insert(Transaction(id = 1, amountMinor = 10_00, type = TransactionType.EXPENSE, categoryId = 1, date = 1, walletId = 1))
        db.transactionDao().insert(Transaction(id = 2, amountMinor = 20_00, type = TransactionType.EXPENSE, categoryId = 1, date = 2, walletId = 1))
    }

    @Test
    fun `receipts survive an encrypted backup and follow remapped ids on merge`(): Unit = runBlocking {
        seed(source)
        val srcReceipts = ReceiptStore(tmp.newFolder("src"))
        srcReceipts.importPhoto(2, "a.jpg", "photo-bytes".byteInputStream())
        // An orphan folder (no such transaction) is not exported.
        srcReceipts.importPhoto(99, "x.jpg", "nope".byteInputStream())

        val manager = PulchiBackupManager(BackupRepository.from(source), prefs, srcReceipts)
        assertEquals(15L, manager.receiptsBytes())
        val (bytes, _) = manager.exportToBytes(passphrase = "secret")

        // Replace: ids kept, device receipts replaced.
        val replaceStore = ReceiptStore(tmp.newFolder("replace"))
        replaceStore.importPhoto(1, "old.jpg", "old".byteInputStream())
        PulchiBackupManager(BackupRepository.from(target), prefs, replaceStore).restoreFromBytes(bytes, "secret", replaceExisting = true)
        assertTrue(replaceStore.list(1).isEmpty())
        assertEquals("photo-bytes", replaceStore.list(2).single().readText())
        assertTrue(replaceStore.list(99).isEmpty())

        // Merge into a database that already has rows: transaction 2 comes back with a new id.
        val mergeDb = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            seed(mergeDb)
            val mergeStore = ReceiptStore(tmp.newFolder("merge"))
            PulchiBackupManager(BackupRepository.from(mergeDb), prefs, mergeStore).restoreFromBytes(bytes, "secret", replaceExisting = false)
            val restored = mergeDb.transactionDao().getAllOnce().filter { it.amountMinor == 20_00L }.maxBy { it.id }
            assertTrue(restored.id > 2)
            assertEquals("photo-bytes", mergeStore.list(restored.id).single().readText())
            assertTrue(mergeStore.list(2).isEmpty())
        } finally {
            mergeDb.close()
        }
    }

    @Test
    fun `receipt entry names are validated`() {
        assertEquals(12L to "a.jpg", PulchiBackupManager.parseReceiptEntry("receipts/12/a.jpg"))
        assertNull(PulchiBackupManager.parseReceiptEntry("receipts/12/../../a.jpg"))
        assertNull(PulchiBackupManager.parseReceiptEntry("receipts/x/a.jpg"))
        assertNull(PulchiBackupManager.parseReceiptEntry("receipts/12/a.png"))
        assertNull(PulchiBackupManager.parseReceiptEntry("backup.json"))
    }
}
