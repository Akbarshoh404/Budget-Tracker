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

        // Open via Room (latest) with MIGRATION_2_3 + MIGRATION_3_4 + MIGRATION_4_5
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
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

        // Opening runs MIGRATION_3_4 (+ 4_5); Room then validates every table + index against the
        // latest entities and the identity hash in room_master_table (throws on any mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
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

        // Room validates the migrated tables against the v5 entities (throws on mismatch).
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_4_5)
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
}
