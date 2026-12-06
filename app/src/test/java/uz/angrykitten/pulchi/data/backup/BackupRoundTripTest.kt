package uz.angrykitten.pulchi.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.testing.IsolatedPreferences
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.BackupRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.WalletType
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRoundTripTest {

    private lateinit var context: Context
    private lateinit var source: AppDatabase
    private lateinit var target: AppDatabase
    private lateinit var isolatedPrefs: IsolatedPreferences
    private val prefs: UserPreferences get() = isolatedPrefs.prefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
        db.walletDao().insert(Wallet(id = 1, name = "Cash", icon = "cash", startingBalanceMinor = 100, currency = "UZS", exchangeRateToBase = 1.0, sortOrder = 0, type = WalletType.CASH, colorHex = "#111111"))
        db.walletDao().insert(Wallet(id = 2, name = "Card", icon = "card", startingBalanceMinor = 5_00, currency = "$", exchangeRateToBase = 12_000.0, sortOrder = 1, isArchived = true, type = WalletType.CARD, colorHex = "#222222"))
        db.categoryGroupDao().insert(CategoryGroup(id = 1, name = "Home", sortOrder = 2))
        db.categoryDao().insert(Category(id = 1, name = "Food", icon = "f", colorHex = "#333333", type = TransactionType.EXPENSE, isDefault = true, groupId = 1, iconKey = "restaurant"))
        db.categoryDao().insert(Category(id = 2, name = "Salary", icon = "s", colorHex = "#444444", type = TransactionType.INCOME))
        db.budgetLimitDao().insert(BudgetLimit(categoryId = 1, monthlyLimitMinor = 1_000_000_00, rolloverEnabled = true))
        db.tagDao().insertTag(Tag(id = 1, name = "trip", colorHex = "#555555"))
        db.tagDao().insertTag(Tag(id = 2, name = "work", colorHex = "#666666"))
        db.transactionDao().insert(Transaction(id = 1, amountMinor = 60_00, type = TransactionType.EXPENSE, categoryId = 1, note = "Dinner", payee = "Cafe", date = 10, createdAt = 11, walletId = 1, splitGroupId = "g1"))
        db.transactionDao().insert(Transaction(id = 2, amountMinor = 40_00, type = TransactionType.EXPENSE, categoryId = 1, date = 10, createdAt = 12, walletId = 1, splitGroupId = "g1", originalAmountMinor = 1_00, originalCurrency = "$"))
        db.transactionDao().insert(Transaction(id = 3, amountMinor = 10_00, type = TransactionType.TRANSFER, categoryId = 1, date = 20, createdAt = 21, walletId = 2, transferTargetWalletId = 1, transferFeeMinor = 50, transferTargetAmountMinor = 125_000_00))
        db.tagDao().insertTransactionTags(listOf(TransactionTag(1, 1), TransactionTag(2, 1), TransactionTag(3, 2)))
        db.savingsGoalDao().insert(SavingsGoal(id = 1, name = "Car", icon = "car", targetAmountMinor = 10_000_00, savedAmountMinor = 5_00, deadline = 99, colorHex = "#777777", celebratedMask = 3, currency = "$", linkedWalletId = 2))
        db.savingsGoalDao().insert(SavingsGoal(id = 2, name = "Phone", targetAmountMinor = 5_000_000_00, savedAmountMinor = 1_00, currency = "UZS"))
        db.debtDao().insert(Debt(id = 1, name = "Ali", totalAmountMinor = 300_00, remainingAmountMinor = 200_00, interestRate = 1.5, dueDate = 77, colorHex = "#888888", direction = DebtDirection.OWED_TO_ME, currency = "UZS"))
        db.recurringTransactionDao().insert(RecurringTransaction(id = 1, categoryId = 2, amountMinor = 1_000_00, type = TransactionType.INCOME, walletId = 2, frequency = RecurringFrequency.MONTHLY, startDate = 1, endDate = 5, nextDue = 3, note = "pay", isPaused = true, currency = "UZS"))
        db.recurringTransactionDao().insert(RecurringTransaction(id = 2, categoryId = 1, amountMinor = 9_99, type = TransactionType.EXPENSE, walletId = 1, frequency = RecurringFrequency.WEEKLY, startDate = 1, nextDue = 2))
        db.transactionTemplateDao().insert(TransactionTemplate(id = 1, name = "Coffee", amountMinor = 25_000_00, categoryId = 1, type = TransactionType.EXPENSE, note = "c", walletId = 1))
        db.loanContactDao().insert(LoanContact(id = 1, name = "Ali", nameKey = "ali", phone = "+998", note = "n", createdAt = 5))
        db.loanEventDao().insert(LoanEvent(id = 1, personKey = "ali", debtId = 1, kind = LoanEventKind.LENT, amountMinor = 300_00, date = 1, note = "x", currency = "UZS", walletId = 1))
        db.loanEventDao().insert(LoanEvent(id = 2, personKey = "ali", debtId = 1, kind = LoanEventKind.RECEIVED, amountMinor = 100_00, date = 2, currency = "UZS", walletId = null))
        db.savedSearchDao().insert(SavedSearch(id = 1, name = "Cafes", query = "cafe", createdAt = 8))
    }

    private suspend fun snapshot(db: AppDatabase): List<Any> = listOf(
        db.walletDao().getAllOnce(),
        db.categoryGroupDao().getAllOnce(),
        db.categoryDao().getAllOnce(),
        db.budgetLimitDao().getAllOnce(),
        db.tagDao().getAllOnce(),
        db.transactionDao().getAllOnce(),
        db.tagDao().getAllTransactionTags(),
        db.savingsGoalDao().getAllOnce(),
        db.debtDao().getAllOnce(),
        db.recurringTransactionDao().getAllOnce(),
        db.transactionTemplateDao().getAllOnce(),
        db.loanContactDao().getAll(),
        db.loanEventDao().getAll(),
        db.savedSearchDao().getAllOnce()
    )

    @Test
    fun `round trip restores every table and the settings exactly`(): Unit = runBlocking {
        seed(source)
        prefs.setCurrencySymbol("UZS")
        prefs.setMonthStartDay(5)
        prefs.setWalletManualRate(2, manual = true)
        val (bytes, preview) = PulchiBackupManager(BackupRepository.from(source), prefs).exportToBytes()
        assertEquals(BACKUP_SCHEMA_VERSION, preview.schemaVersion)

        // Device state drifts before the restore.
        prefs.setCurrencySymbol("€")
        prefs.setMonthStartDay(1)
        prefs.setWalletManualRate(2, manual = false)
        prefs.setWalletManualRate(9, manual = true)
        target.walletDao().insert(Wallet(id = 50, name = "Junk", icon = "", currency = "€"))

        PulchiBackupManager(BackupRepository.from(target), prefs).restoreFromBytes(bytes, replaceExisting = true)

        val expected = snapshot(source)
        val actual = snapshot(target)
        for (i in expected.indices) assertEquals("table #$i", expected[i], actual[i])
        assertEquals("UZS", prefs.currencySymbol.first())
        assertEquals(5, prefs.monthStartDay.first())
        assertEquals(setOf(2L), prefs.fxManualWalletIds.first())
    }

    @Test
    fun `merge restore appends rows and remaps every reference`(): Unit = runBlocking {
        seed(source)
        prefs.setCurrencySymbol("UZS")
        val (bytes, _) = PulchiBackupManager(BackupRepository.from(source), prefs).exportToBytes()
        seed(target)

        PulchiBackupManager(BackupRepository.from(target), prefs).restoreFromBytes(bytes, replaceExisting = false)

        val wallets = target.walletDao().getAllOnce()
        assertEquals(4, wallets.size)
        val newCash = wallets.filter { it.name == "Cash" }.maxBy { it.id }
        val newCard = wallets.filter { it.name == "Card" }.maxBy { it.id }
        val txs = target.transactionDao().getAllOnce()
        assertEquals(6, txs.size)
        val newTransfer = txs.single { it.id > 3 && it.type == TransactionType.TRANSFER }
        assertEquals(newCard.id, newTransfer.walletId)
        assertEquals(newCash.id, newTransfer.transferTargetWalletId)
        assertEquals(125_000_00L, newTransfer.transferTargetAmountMinor)
        val newFood = target.categoryDao().getAllOnce().filter { it.name == "Food" }.maxBy { it.id }
        assertEquals(newFood.id, txs.single { it.id > 3 && it.note == "Dinner" }.categoryId)
        assertEquals(target.categoryGroupDao().getAllOnce().maxOf { it.id }, newFood.groupId)
        val links = target.tagDao().getAllTransactionTags()
        assertEquals(6, links.size)
        val txIds = txs.map { it.id }.toSet()
        val tagIds = target.tagDao().getAllOnce().map { it.id }.toSet()
        assertTrue(links.all { it.transactionId in txIds && it.tagId in tagIds })
        assertEquals(newCard.id, target.savingsGoalDao().getAllOnce().single { it.id > 2 && it.name == "Car" }.linkedWalletId)
        val newEvent = target.loanEventDao().getAll().single { it.id > 2 && it.kind == LoanEventKind.LENT }
        assertEquals(newCash.id, newEvent.walletId)
        assertEquals(target.debtDao().getAllOnce().maxOf { it.id }, newEvent.debtId)
    }

    @Test
    fun `old v4 backups without the new fields still restore`(): Unit = runBlocking {
        prefs.setCurrencySymbol("UZS")
        val root = JSONObject().apply {
            put("schemaVersion", 4)
            put("wallets", JSONArray().put(JSONObject().put("id", 1).put("name", "Cash").put("currency", "UZS")))
            put("categories", JSONArray().put(JSONObject().put("id", 1).put("name", "Food").put("type", "EXPENSE")))
            put("transactions", JSONArray().put(
                JSONObject().put("id", 1).put("amountMinor", 500).put("type", "EXPENSE").put("categoryId", 1)
                    .put("date", 42).put("walletId", 1).put("transferTargetWalletId", JSONObject.NULL)
            ))
            put("debts", JSONArray().put(
                JSONObject().put("id", 1).put("name", "Ali").put("totalAmountMinor", 100).put("remainingAmountMinor", 40)
                    .put("dueDate", JSONObject.NULL).put("direction", "OWED_TO_ME")
            ))
            put("recurring", JSONArray().put(
                JSONObject().put("id", 1).put("categoryId", 1).put("amountMinor", 700).put("type", "EXPENSE")
                    .put("walletId", 1).put("frequency", "MONTHLY").put("startDate", 1).put("nextDue", 2)
            ))
        }
        PulchiBackupManager(BackupRepository.from(target), prefs).restoreFromBytes(zip(root.toString()), replaceExisting = true)

        val tx = target.transactionDao().getAllOnce().single()
        assertEquals(42L, tx.createdAt) // falls back to the date
        assertEquals(null, tx.transferTargetAmountMinor)
        assertEquals("UZS", target.debtDao().getAllOnce().single().currency) // legacy rows get the base
        assertEquals(2, target.loanEventDao().getAll().size) // backfilled LENT + RECEIVED
        assertEquals("UZS", prefs.currencySymbol.first()) // no settings block → untouched
        val rule = target.recurringTransactionDao().getAllOnce().single()
        assertEquals(700L, rule.amountMinor)
        assertEquals(null, rule.currency) // no rule currency in old backups = the wallet's
    }

    @Test
    fun `recurring rule currency survives a backup round trip`(): Unit = runBlocking {
        seed(source)
        prefs.setCurrencySymbol("UZS")
        val (bytes, _) = PulchiBackupManager(BackupRepository.from(source), prefs).exportToBytes()
        PulchiBackupManager(BackupRepository.from(target), prefs).restoreFromBytes(bytes, replaceExisting = true)
        val rules = target.recurringTransactionDao().getAllOnce().associateBy { it.id }
        assertEquals("UZS", rules.getValue(1).currency)
        assertEquals(null, rules.getValue(2).currency)
    }

    @Test
    fun `oversized backup json is refused`() {
        val big = "{\"pad\":\"" + "a".repeat(10_000) + "\"}"
        assertThrows(BackupTooLargeException::class.java) {
            PulchiBackupManager.extractJson(zip(big), maxBytes = 1_000)
        }
        assertEquals(10_000, PulchiBackupManager.extractJson(zip(big), maxBytes = 100_000).getString("pad").length)
    }

    /** 1 $ = 12,500 UZS; anything else is unknown. */
    private val rates = FxRateSource { from, to ->
        when {
            from == to -> 1.0
            from == "UZS" && to == "$" -> 1.0 / 12_500
            from == "$" && to == "UZS" -> 12_500.0
            else -> null
        }
    }

    private fun manager(db: AppDatabase) = PulchiBackupManager(BackupRepository.from(db), prefs, fxRates = rates)

    @Test
    fun `new backups carry the overall budget and replace restores it`(): Unit = runBlocking {
        prefs.setCurrencySymbol("UZS")
        prefs.setOverallBudgetMinor(5_000_000_00)
        val (bytes, _) = manager(source).exportToBytes()
        val settings = PulchiBackupManager.extractJson(bytes, 1_000_000).getJSONObject("settings")
        assertEquals(5_000_000_00L, settings.getLong("overallBudgetMinor"))
        assertEquals("UZS", settings.getString("overallBudgetCurrency"))

        // Device moved to $ with its own budget; replace takes over the backup's base + budget.
        prefs.setCurrencySymbol("$")
        prefs.setOverallBudgetMinor(300_00)
        manager(target).restoreFromBytes(bytes, replaceExisting = true)

        assertEquals("UZS", prefs.currencySymbol.first())
        assertEquals(5_000_000_00L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `replace restore of a backup without a budget clears the device budget`(): Unit = runBlocking {
        prefs.setCurrencySymbol("UZS")
        val (bytes, _) = manager(source).exportToBytes()
        prefs.setOverallBudgetMinor(1_000_00)
        manager(target).restoreFromBytes(bytes, replaceExisting = true)
        assertEquals(0L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `backup budget in another currency is converted to the resulting base`(): Unit = runBlocking {
        val root = JSONObject().apply {
            put("schemaVersion", 6)
            put("settings", JSONObject().put("currencySymbol", "$")
                .put("overallBudgetMinor", 5_000_000_00L).put("overallBudgetCurrency", "UZS"))
        }
        prefs.setCurrencySymbol("UZS")
        manager(target).restoreFromBytes(zip(root.toString()), replaceExisting = true)
        assertEquals("$", prefs.currencySymbol.first())
        assertEquals(400_00L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `old backup without a budget converts the device budget when the base changes`(): Unit = runBlocking {
        val root = JSONObject().apply {
            put("schemaVersion", 5)
            put("settings", JSONObject().put("currencySymbol", "$").put("monthStartDay", 1))
        }
        prefs.setCurrencySymbol("UZS")
        prefs.setOverallBudgetMinor(5_000_000_00)
        manager(target).restoreFromBytes(zip(root.toString()), replaceExisting = true)
        assertEquals("$", prefs.currencySymbol.first())
        assertEquals(400_00L, prefs.overallBudgetMinor.first()) // not 5,000,000 $
    }

    @Test
    fun `old backup with an unknown rate keeps the budget amount`(): Unit = runBlocking {
        val root = JSONObject().apply {
            put("schemaVersion", 5)
            put("settings", JSONObject().put("currencySymbol", "XYZ"))
        }
        prefs.setCurrencySymbol("UZS")
        prefs.setOverallBudgetMinor(5_000_000_00)
        manager(target).restoreFromBytes(zip(root.toString()), replaceExisting = true)
        assertEquals("XYZ", prefs.currencySymbol.first())
        assertEquals(5_000_000_00L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `old backup with the same base keeps the device budget`(): Unit = runBlocking {
        val root = JSONObject().apply {
            put("schemaVersion", 4)
            put("settings", JSONObject().put("currencySymbol", "UZS"))
        }
        prefs.setCurrencySymbol("UZS")
        prefs.setOverallBudgetMinor(5_000_000_00)
        manager(target).restoreFromBytes(zip(root.toString()), replaceExisting = true)
        assertEquals(5_000_000_00L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `merge fills only an unset budget, converted to the device base`(): Unit = runBlocking {
        prefs.setCurrencySymbol("UZS")
        prefs.setOverallBudgetMinor(5_000_000_00)
        val (bytes, _) = manager(source).exportToBytes()

        prefs.setCurrencySymbol("$")
        prefs.setOverallBudgetMinor(250_00)
        manager(target).restoreFromBytes(bytes, replaceExisting = false)
        assertEquals(250_00L, prefs.overallBudgetMinor.first()) // set budget untouched
        assertEquals("$", prefs.currencySymbol.first())

        prefs.setOverallBudgetMinor(0)
        manager(target).restoreFromBytes(bytes, replaceExisting = false)
        assertEquals(400_00L, prefs.overallBudgetMinor.first())
    }

    @Test
    fun `merging the same backup twice keeps split groups apart`(): Unit = runBlocking {
        seed(source)
        prefs.setCurrencySymbol("UZS")
        val (bytes, _) = manager(source).exportToBytes()
        manager(target).restoreFromBytes(bytes, replaceExisting = false)
        manager(target).restoreFromBytes(bytes, replaceExisting = false)

        val groups = target.transactionDao().getAllOnce().mapNotNull { it.splitGroupId }.groupBy { it }
        assertEquals(2, groups.size)
        assertTrue(groups.values.all { it.size == 2 }) // each restore's two split rows stay together
        assertTrue("g1" !in groups.keys)
    }

    private fun zip(json: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(json.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }
}
