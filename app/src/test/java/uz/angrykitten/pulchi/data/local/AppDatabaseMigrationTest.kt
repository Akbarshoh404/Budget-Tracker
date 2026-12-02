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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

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

        // Open via Room v3 with MIGRATION_2_3
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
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

        assertNotNull(roomDb.savedSearchDao())
        roomDb.close()
        context.deleteDatabase(dbName)
    }
}
