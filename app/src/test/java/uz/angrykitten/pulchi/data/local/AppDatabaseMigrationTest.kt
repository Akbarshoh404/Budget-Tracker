package uz.angrykitten.pulchi.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    /** Builds a database exactly as Room created it at [version], from the exported schema JSON. */
    private fun createFromExportedSchema(
        context: android.content.Context,
        dbName: String,
        version: Int,
        seed: (SupportSQLiteDatabase) -> Unit
    ) {
        val rel = "schemas/uz.angrykitten.pulchi.data.local.AppDatabase/$version.json"
        val file = listOf(File(rel), File("app/$rel")).first { it.exists() }
        val database = JSONObject(file.readText()).getJSONObject("database")
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    val entities = database.getJSONArray("entities")
                    for (i in 0 until entities.length()) {
                        val e = entities.getJSONObject(i)
                        val table = e.getString("tableName")
                        db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                        val indices = e.optJSONArray("indices") ?: continue
                        for (j in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                        }
                    }
                    val setup = database.getJSONArray("setupQueries")
                    for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                    seed(db)
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()
    }

    @Test
    fun `migrate v2 to v3 converts Double amounts to Long minor units and seeds default Cash wallet`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v2_v3"
        context.deleteDatabase(dbName)

        // Create v2 database manually with legacy REAL schema & sample rows
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS transactions (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "amount REAL NOT NULL, " +
                            "type TEXT NOT NULL, " +
                            "categoryId INTEGER NOT NULL, " +
                            "note TEXT NOT NULL, " +
                            "date INTEGER NOT NULL, " +
                            "createdAt INTEGER NOT NULL, " +
                            "walletId INTEGER, " +
                            "splitGroupId TEXT, " +
                            "parentId INTEGER)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS categories (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "icon TEXT NOT NULL, " +
                            "colorHex TEXT NOT NULL, " +
                            "type TEXT NOT NULL, " +
                            "isDefault INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS budget_limits (" +
                            "categoryId INTEGER NOT NULL PRIMARY KEY, " +
                            "monthlyLimit REAL NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS wallets (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "icon TEXT NOT NULL, " +
                            "startingBalance REAL NOT NULL DEFAULT 0.0, " +
                            "currency TEXT NOT NULL DEFAULT '$')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS recurring_transactions (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "categoryId INTEGER NOT NULL, " +
                            "amount REAL NOT NULL, " +
                            "type TEXT NOT NULL, " +
                            "walletId INTEGER, " +
                            "frequency TEXT NOT NULL, " +
                            "startDate INTEGER NOT NULL, " +
                            "endDate INTEGER, " +
                            "nextDue INTEGER NOT NULL, " +
                            "note TEXT NOT NULL DEFAULT '', " +
                            "isPaused INTEGER NOT NULL DEFAULT 0)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS savings_goals (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "icon TEXT NOT NULL DEFAULT '🎯', " +
                            "targetAmount REAL NOT NULL, " +
                            "savedAmount REAL NOT NULL DEFAULT 0.0, " +
                            "deadline INTEGER, " +
                            "colorHex TEXT NOT NULL DEFAULT '#00E5A0')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS debts (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "totalAmount REAL NOT NULL, " +
                            "remainingAmount REAL NOT NULL, " +
                            "interestRate REAL NOT NULL DEFAULT 0.0, " +
                            "dueDate INTEGER, " +
                            "colorHex TEXT NOT NULL DEFAULT '#FF5C5C')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS transaction_templates (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "amount REAL NOT NULL, " +
                            "categoryId INTEGER NOT NULL, " +
                            "type TEXT NOT NULL, " +
                            "note TEXT NOT NULL DEFAULT '')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS tags (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "name TEXT NOT NULL, " +
                            "colorHex TEXT NOT NULL DEFAULT '#60A5FA')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS transaction_tags (" +
                            "transactionId INTEGER NOT NULL, " +
                            "tagId INTEGER NOT NULL, " +
                            "PRIMARY KEY(transactionId, tagId))"
                    )

                    // Insert v2 test data (19.99 checks float precision, null walletId checks default assignment)
                    db.execSQL("INSERT INTO transactions (amount, type, categoryId, note, date, createdAt, walletId) VALUES (19.99, 'EXPENSE', 1, 'Coffee', 1700000000000, 1700000000000, NULL)")
                    db.execSQL("INSERT INTO budget_limits (categoryId, monthlyLimit) VALUES (1, 250.50)")
                    db.execSQL("INSERT INTO savings_goals (name, targetAmount, savedAmount) VALUES ('Trip', 1000.0, 250.25)")
                    db.execSQL("INSERT INTO debts (name, totalAmount, remainingAmount, interestRate) VALUES ('Card', 500.0, 123.45, 18.0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.close()

        // Open via Room (latest) with MIGRATION_2_3 … MIGRATION_5_6
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        val wallets = roomDb.walletDao().getAll().first()
        assertEquals(1, wallets.size)
        assertEquals("Cash", wallets.first().name)

        val txs = roomDb.transactionDao().getAll().first()
        assertEquals(1, txs.size)
        assertEquals(1999L, txs.first().amountMinor)
        assertEquals(wallets.first().id, txs.first().walletId)

        val limits = roomDb.budgetLimitDao().getAll().first()
        assertEquals(25050L, limits.first().monthlyLimitMinor)

        val goals = roomDb.savingsGoalDao().getAll().first()
        assertEquals(100000L, goals.first().targetAmountMinor)
        assertEquals(25025L, goals.first().savedAmountMinor)

        val debts = roomDb.debtDao().getAll().first()
        assertEquals(50000L, debts.first().totalAmountMinor)
        assertEquals(12345L, debts.first().remainingAmountMinor)

        // v3 -> v4 backfill: one contact + origin BORROWED (v2 debts are I_OWE) + PAID repayment
        val contacts = roomDb.loanContactDao().getAll()
        assertEquals(1, contacts.size)
        assertEquals("Card", contacts.first().name)
        assertEquals("card", contacts.first().nameKey)

        val events = roomDb.loanEventDao().getAll()
        assertEquals(2, events.size)
        val origin = events.single { it.kind == LoanEventKind.BORROWED }
        assertEquals(50000L, origin.amountMinor)
        assertEquals(debts.first().id, origin.debtId)
        assertEquals("card", origin.personKey)
        val paid = events.single { it.kind == LoanEventKind.PAID }
        assertEquals(37655L, paid.amountMinor)
        assertEquals(debts.first().id, paid.debtId)
        assertEquals("", paid.note)

        assertNotNull(roomDb.savedSearchDao())
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate v3 to v4 matches exported schema and backfills people and history`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v3_v4"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 3) { db ->
            db.execSQL("INSERT INTO debts (id, name, totalAmountMinor, remainingAmountMinor, interestRate, dueDate, colorHex, direction) VALUES (1, 'Ali', 10000, 10000, 0.0, NULL, '#EB5353', 'OWED_TO_ME')")
            db.execSQL("INSERT INTO debts (id, name, totalAmountMinor, remainingAmountMinor, interestRate, dueDate, colorHex, direction) VALUES (2, ' ali  ', 5000, 2000, 0.0, NULL, '#EB5353', 'I_OWE')")
            db.execSQL("INSERT INTO debts (id, name, totalAmountMinor, remainingAmountMinor, interestRate, dueDate, colorHex, direction) VALUES (3, 'Bob', 3000, 0, 0.0, NULL, '#EB5353', 'OWED_TO_ME')")
        }

        // Opening runs MIGRATION_3_4 (+ 4_5, 5_6); Room then validates every table + index against the
        // latest entities and the identity hash in room_master_table (throws on any mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        val contacts = roomDb.loanContactDao().getAll()
        assertEquals(listOf("ali", "bob"), contacts.map { it.nameKey })
        assertEquals("ali", contacts[0].name) // newest debt's (trimmed) name wins
        assertEquals("Bob", contacts[1].name)

        val events = roomDb.loanEventDao().getAll().sortedBy { it.id }
        assertEquals(
            listOf(
                Triple(1L, LoanEventKind.LENT, 10000L),
                Triple(2L, LoanEventKind.BORROWED, 5000L),
                Triple(2L, LoanEventKind.PAID, 3000L),
                Triple(3L, LoanEventKind.LENT, 3000L),
                Triple(3L, LoanEventKind.RECEIVED, 3000L)
            ),
            events.map { Triple(it.debtId, it.kind, it.amountMinor) }
        )
        assertEquals(listOf("ali", "ali", "ali", "bob", "bob"), events.map { it.personKey })

        // Debts are untouched
        val debts = roomDb.debtDao().getAllOnce()
        assertEquals(3, debts.size)
        assertEquals(DebtDirection.OWED_TO_ME, debts[0].direction)
        assertEquals(2000L, debts[1].remainingAmountMinor)
        assertNull(debts[2].dueDate)
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate v4 to v5 adds nullable original amount and currency to transactions`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v4_v5"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 4) { db ->
            db.execSQL("INSERT INTO wallets (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) VALUES (1, 'Cash', 'cash', 0, 'UZS', 1.0, 0, 0, 'CASH', '#8B78FF')")
            db.execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferTargetWalletId, transferFeeMinor, splitGroupId, parentId) VALUES (1, 1270000, 'EXPENSE', 1, 'Lunch', 'Bon', 1700000000000, 1700000000000, 1, NULL, 0, NULL, NULL)")
        }

        // Room validates the migrated tables against the latest entities (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        val old = roomDb.transactionDao().getById(1L)!!
        assertEquals(1270000L, old.amountMinor)
        assertEquals("Bon", old.payee)
        assertNull(old.originalAmountMinor)
        assertNull(old.originalCurrency)

        val newId = roomDb.transactionDao().insert(
            old.copy(id = 0L, amountMinor = 1270000L, originalAmountMinor = 10000L, originalCurrency = "$")
        )
        val converted = roomDb.transactionDao().getById(newId)!!
        assertEquals(10000L, converted.originalAmountMinor)
        assertEquals("$", converted.originalCurrency)
        roomDb.close()
        context.deleteDatabase(dbName)
    }
    @Test
    fun `migrate v5 to v6 removes split parents, moves their tags and adds columns and indices`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v5_v6"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 5) { db ->
            db.execSQL("INSERT INTO wallets (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) VALUES (1, 'Cash', 'cash', 0, 'UZS', 1.0, 0, 0, 'CASH', '#8B78FF')")
            db.execSQL("INSERT INTO tags (id, name, colorHex) VALUES (1, 'trip', '#111111')")
            db.execSQL("INSERT INTO tags (id, name, colorHex) VALUES (2, 'work', '#222222')")
            val cols = "(id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferTargetWalletId, transferFeeMinor, splitGroupId, parentId, originalAmountMinor, originalCurrency)"
            // Split parent (full amount) + two parts that point at it, and an unrelated expense.
            db.execSQL("INSERT INTO transactions $cols VALUES (10, 100000, 'EXPENSE', 1, 'Dinner', '', 1700000000000, 1700000000000, 1, NULL, 0, 'g1', NULL, 1000, '$')")
            db.execSQL("INSERT INTO transactions $cols VALUES (11, 60000, 'EXPENSE', 1, 'Dinner', '', 1700000000000, 1700000000000, 1, NULL, 0, 'g1', 10, NULL, NULL)")
            db.execSQL("INSERT INTO transactions $cols VALUES (12, 40000, 'EXPENSE', 2, 'Dinner', '', 1700000000000, 1700000000000, 1, NULL, 0, 'g1', 10, NULL, NULL)")
            db.execSQL("INSERT INTO transactions $cols VALUES (13, 5000, 'EXPENSE', 1, 'Tea', '', 1700000000000, 1700000000000, 1, NULL, 0, NULL, NULL, NULL, NULL)")
            db.execSQL("INSERT INTO transaction_tags (transactionId, tagId) VALUES (10, 1)")
            db.execSQL("INSERT INTO transaction_tags (transactionId, tagId) VALUES (10, 2)")
            db.execSQL("INSERT INTO transaction_tags (transactionId, tagId) VALUES (11, 1)") // already there: no dup
            db.execSQL("INSERT INTO transaction_tags (transactionId, tagId) VALUES (13, 2)")
            db.execSQL("INSERT INTO transaction_tags (transactionId, tagId) VALUES (99, 1)") // orphan
            db.execSQL("INSERT INTO debts (id, name, totalAmountMinor, remainingAmountMinor, interestRate, dueDate, colorHex, direction) VALUES (1, 'Ali', 10000, 10000, 0.0, NULL, '#EB5353', 'OWED_TO_ME')")
            db.execSQL("INSERT INTO savings_goals (id, name, icon, targetAmountMinor, savedAmountMinor, deadline, colorHex, celebratedMask) VALUES (1, 'Car', 'car', 500000, 1000, NULL, '#8B78FF', 0)")
            db.execSQL("INSERT INTO loan_events (id, personKey, debtId, kind, amountMinor, date, note) VALUES (1, 'ali', 1, 'LENT', 10000, 1700000000000, '')")
        }

        // Room validates every table and index against the v6 entities (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        val txs = roomDb.transactionDao().getAllOnce()
        assertEquals(listOf(11L, 12L, 13L), txs.map { it.id })
        assertEquals(105000L, txs.sumOf { it.amountMinor }) // the 100000 parent is no longer counted
        assertTrue(txs.all { it.parentId == null })
        assertEquals(listOf("g1", "g1", null), txs.map { it.splitGroupId })
        assertTrue(txs.all { it.transferTargetAmountMinor == null })

        val links = roomDb.tagDao().getAllTransactionTags().map { it.transactionId to it.tagId }
        assertEquals(listOf(11L to 1L, 11L to 2L, 12L to 1L, 12L to 2L, 13L to 2L), links)

        val debt = roomDb.debtDao().getAllOnce().single()
        assertNull(debt.currency)
        val goal = roomDb.savingsGoalDao().getAllOnce().single()
        assertNull(goal.currency)
        assertNull(goal.linkedWalletId)
        val event = roomDb.loanEventDao().getAll().single()
        assertNull(event.currency)
        assertNull(event.walletId)

        val indices = mutableSetOf<String>()
        roomDb.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { c ->
            while (c.moveToNext()) indices += c.getString(0)
        }
        assertTrue(
            indices.containsAll(
                listOf(
                    "index_transactions_date", "index_transactions_walletId", "index_transactions_categoryId",
                    "index_transactions_transferTargetWalletId", "index_transactions_splitGroupId",
                    "index_transaction_tags_transactionId", "index_transaction_tags_tagId"
                )
            )
        )

        // Legacy NULL currencies get stamped with the base currency by the startup filler.
        LegacyCurrencyFiller.fill(roomDb, "UZS")
        assertEquals("UZS", roomDb.debtDao().getAllOnce().single().currency)
        assertEquals("UZS", roomDb.savingsGoalDao().getAllOnce().single().currency)
        assertEquals("UZS", roomDb.loanEventDao().getAll().single().currency)
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate v6 to v7 adds the captured payments table and keeps data`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v6_v7"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 6) { db ->
            db.execSQL("INSERT INTO wallets (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) VALUES (1, 'Cash', 'cash', 0, 'UZS', 1.0, 0, 0, 'CASH', '#8B78FF')")
            db.execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferFeeMinor) VALUES (1, 5000, 'EXPENSE', 1, '', 'Tea', 1700000000000, 1700000000000, 1, 0)")
        }

        // Room validates the new table and its indices against the v7 entity (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_8_9)
            .allowMainThreadQueries()
            .build()

        assertEquals(listOf(1L), roomDb.transactionDao().getAllOnce().map { it.id })
        val dao = roomDb.capturedPaymentDao()
        assertTrue(dao.getAllOnce().isEmpty())
        val id = dao.insert(
            uz.angrykitten.pulchi.capture.CapturedPayment(
                amountMinor = 4_500_000, currency = "UZS", merchant = "Korzinka", cardLast4 = "1234",
                sourcePackage = "uz.dida.payme", postedAt = 1_700_000_000_000, dedupeHash = "h"
            )
        )
        assertEquals(1, dao.observePendingCount().first())
        assertEquals("1234", dao.getById(id)?.cardLast4)
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `manual migrations chain 1 to 9 without gaps besides the 7 to 8 AutoMigration and the database is at version 9`() {
        val chain = AppDatabase.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }
        assertEquals((1..6).map { it to it + 1 } + (8 to 9), chain)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        // 7 → 8 has no manual Migration: it is the AutoMigration (tested below from the v6 / v7 schemas).
        assertEquals(9, db.openHelper.writableDatabase.version)
        db.close()
    }

    @Test
    fun `migrate v6 through ALL_MIGRATIONS and the AutoMigration to v9 keeps data and fills searchKey`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v6_v8"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 6) { db ->
            db.execSQL("INSERT INTO wallets (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) VALUES (1, 'Cash', 'cash', 0, 'UZS', 1.0, 0, 0, 'CASH', '#8B78FF')")
            db.execSQL("INSERT INTO transactions (id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferFeeMinor) VALUES (1, 5000, 'EXPENSE', 1, 'Плов', 'Evos', 1700000000000, 1700000000000, 1, 0)")
        }

        // Room validates the final schema against the v8 entities (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val tx = roomDb.transactionDao().getAllOnce().single()
        assertEquals(5000L, tx.amountMinor)
        assertEquals(uz.angrykitten.pulchi.domain.model.TransactionSearchKey.of("Evos", "Плов"), tx.searchKey)
        assertTrue(roomDb.capturedPaymentDao().getAllOnce().isEmpty())
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate v7 to v8 backfills searchKey and Cyrillic search ignores case`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v7_v8"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 7) { db ->
            val cols = "(id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferFeeMinor)"
            db.execSQL("INSERT INTO transactions $cols VALUES (1, 5000, 'EXPENSE', 1, 'обед в кафе', '', 1700000000000, 1700000000000, 1, 0)")
            db.execSQL("INSERT INTO transactions $cols VALUES (2, 6000, 'EXPENSE', 1, '', 'ОБЕД', 1700000000001, 1700000000001, 1, 0)")
            db.execSQL("INSERT INTO transactions $cols VALUES (3, 7000, 'EXPENSE', 1, 'ужин', 'Evos', 1700000000002, 1700000000002, 1, 0)")
            db.execSQL("INSERT INTO transactions $cols VALUES (4, 8000, 'EXPENSE', 1, 'Обед дома', 'Ёлка', 1700000000003, 1700000000003, 1, 0)")
        }

        // The 7 → 8 AutoMigration runs without being listed (Room validates the result).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val key = uz.angrykitten.pulchi.domain.model.TransactionSearchKey
        val rows = roomDb.transactionDao().getAllOnce().associateBy { it.id }
        assertEquals(key.of("", "обед в кафе"), rows.getValue(1).searchKey)
        assertEquals(key.of("ОБЕД", ""), rows.getValue(2).searchKey)
        assertEquals(key.of("Ёлка", "Обед дома"), rows.getValue(4).searchKey)

        val agg = uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository(roomDb.transactionDao())
        val search = uz.angrykitten.pulchi.ui.screens.search.SearchSql
        val crit = uz.angrykitten.pulchi.ui.screens.search.SearchCriteria(query = "оБЕд")
        assertEquals(listOf(4L, 2L, 1L), agg.rows(search.build(crit, emptyList(), emptyList())!!.page(10)).map { it.id })
        // ё folds to е.
        val elka = search.build(crit.copy(query = "елка"), emptyList(), emptyList())!!
        assertEquals(listOf(4L), agg.rows(elka.page(10)).map { it.id })
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate v8 to v9 adds a nullable recurring currency and keeps rules`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v8_v9"
        context.deleteDatabase(dbName)
        createFromExportedSchema(context, dbName, 8) { db ->
            db.execSQL("INSERT INTO wallets (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) VALUES (1, 'Card', 'card', 0, '$', 12000.0, 0, 0, 'CARD', '#8B78FF')")
            db.execSQL(
                "INSERT INTO recurring_transactions (id, categoryId, amountMinor, type, walletId, frequency, startDate, endDate, nextDue, note, isPaused) " +
                    "VALUES (1, 1, 999, 'EXPENSE', 1, 'MONTHLY', 1700000000000, NULL, 1700000000000, 'Netflix', 0)"
            )
        }

        // Room validates the final schema against the v9 entities (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val dao = roomDb.recurringTransactionDao()
        val rule = dao.getAllOnce().single()
        assertEquals(999L, rule.amountMinor)
        assertEquals("Netflix", rule.note)
        assertNull(rule.currency) // legacy = the wallet's currency
        dao.update(rule.copy(currency = "UZS"))
        assertEquals("UZS", dao.getAllOnce().single().currency)
        roomDb.close()
        context.deleteDatabase(dbName)
    }
}
