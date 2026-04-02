package uz.angrykitten.pulchi.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.Wallet

@Database(
    entities = [
        Transaction::class,
        Category::class,
        BudgetLimit::class,
        Wallet::class,
        RecurringTransaction::class,
        SavingsGoal::class,
        Debt::class,
        TransactionTemplate::class,
        Tag::class,
        TransactionTag::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetLimitDao(): BudgetLimitDao
    abstract fun walletDao(): WalletDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun debtDao(): DebtDao
    abstract fun transactionTemplateDao(): TransactionTemplateDao
    abstract fun tagDao(): TagDao

    companion object {
        const val DATABASE_NAME = "flo_database"

        // Note: AppModule wires this migration via .addMigrations(MIGRATION_1_2)
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN walletId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN splitGroupId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN parentId INTEGER")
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
            }
        }
    }
}
