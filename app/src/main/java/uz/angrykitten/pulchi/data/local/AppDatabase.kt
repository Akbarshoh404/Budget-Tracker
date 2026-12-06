package uz.angrykitten.pulchi.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import uz.angrykitten.pulchi.capture.CapturedPayment
import uz.angrykitten.pulchi.capture.CapturedPaymentDao
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionSearchKey
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.Wallet

@Database(
    entities = [
        Transaction::class,
        Category::class,
        CategoryGroup::class,
        BudgetLimit::class,
        Wallet::class,
        RecurringTransaction::class,
        SavingsGoal::class,
        Debt::class,
        TransactionTemplate::class,
        Tag::class,
        TransactionTag::class,
        SavedSearch::class,
        LoanContact::class,
        LoanEvent::class,
        CapturedPayment::class
    ],
    version = 9,
    exportSchema = true,
    // 7 → 8 is an AutoMigration (adds transactions.searchKey) so every builder — app and tests —
    // picks it up without listing it; the spec backfills existing rows in Kotlin.
    autoMigrations = [AutoMigration(from = 7, to = 8, spec = AppDatabase.SearchKeyMigrationSpec::class)]
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun categoryGroupDao(): CategoryGroupDao
    abstract fun budgetLimitDao(): BudgetLimitDao
    abstract fun walletDao(): WalletDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun debtDao(): DebtDao
    abstract fun transactionTemplateDao(): TransactionTemplateDao
    abstract fun tagDao(): TagDao
    abstract fun savedSearchDao(): SavedSearchDao
    abstract fun loanContactDao(): LoanContactDao
    abstract fun loanEventDao(): LoanEventDao
    abstract fun capturedPaymentDao(): CapturedPaymentDao

    /**
     * v8: `transactions.searchKey` — lowercased payee + note (Kotlin lowercase, so Cyrillic folds
     * too) for case-insensitive Search. Room adds the column; existing rows are backfilled here.
     */
    class SearchKeyMigrationSpec : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) = backfillSearchKeys(db)
    }

    companion object {
        const val DATABASE_NAME = "flo_database"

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. New tables: category_groups, saved_searches
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS category_groups (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "sortOrder INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS saved_searches (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "query TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL)"
                )

                // 2. Extend categories
                db.execSQL("ALTER TABLE categories ADD COLUMN groupId INTEGER")
                db.execSQL("ALTER TABLE categories ADD COLUMN iconKey TEXT")

                // 3. Migrate wallets -> v3 (startingBalanceMinor + currency/ordering/archive/type/color)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS wallets_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "icon TEXT NOT NULL, " +
                        "startingBalanceMinor INTEGER NOT NULL, " +
                        "currency TEXT NOT NULL, " +
                        "exchangeRateToBase REAL NOT NULL, " +
                        "sortOrder INTEGER NOT NULL, " +
                        "isArchived INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "colorHex TEXT NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO wallets_new (id, name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) " +
                        "SELECT id, name, icon, CAST(ROUND(startingBalance * 100.0) AS INTEGER), currency, 1.0, 0, 0, 'CASH', '#8B78FF' FROM wallets"
                )
                db.execSQL("DROP TABLE wallets")
                db.execSQL("ALTER TABLE wallets_new RENAME TO wallets")

                // Seed default Cash wallet if none existed
                db.execSQL(
                    "INSERT INTO wallets (name, icon, startingBalanceMinor, currency, exchangeRateToBase, sortOrder, isArchived, type, colorHex) " +
                        "SELECT 'Cash', '💵', 0, '$', 1.0, 0, 0, 'CASH', '#8B78FF' " +
                        "WHERE NOT EXISTS (SELECT 1 FROM wallets)"
                )

                // 4. Migrate transactions -> v3 (amountMinor, payee, transferTargetWalletId, transferFeeMinor, assign null walletId to default wallet)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS transactions_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "amountMinor INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "categoryId INTEGER NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "payee TEXT NOT NULL, " +
                        "date INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "walletId INTEGER, " +
                        "transferTargetWalletId INTEGER, " +
                        "transferFeeMinor INTEGER NOT NULL, " +
                        "splitGroupId TEXT, " +
                        "parentId INTEGER)"
                )
                db.execSQL(
                    "INSERT INTO transactions_new (id, amountMinor, type, categoryId, note, payee, date, createdAt, walletId, transferTargetWalletId, transferFeeMinor, splitGroupId, parentId) " +
                        "SELECT id, CAST(ROUND(amount * 100.0) AS INTEGER), type, categoryId, note, '', date, createdAt, " +
                        "COALESCE(walletId, (SELECT id FROM wallets ORDER BY id ASC LIMIT 1)), NULL, 0, splitGroupId, parentId FROM transactions"
                )
                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")

                // 5. Migrate budget_limits -> v3
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS budget_limits_new (" +
                        "categoryId INTEGER NOT NULL PRIMARY KEY, " +
                        "monthlyLimitMinor INTEGER NOT NULL, " +
                        "rolloverEnabled INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO budget_limits_new (categoryId, monthlyLimitMinor, rolloverEnabled) " +
                        "SELECT categoryId, CAST(ROUND(monthlyLimit * 100.0) AS INTEGER), 0 FROM budget_limits"
                )
                db.execSQL("DROP TABLE budget_limits")
                db.execSQL("ALTER TABLE budget_limits_new RENAME TO budget_limits")

                // 6. Migrate recurring_transactions -> v3
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS recurring_transactions_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "categoryId INTEGER NOT NULL, " +
                        "amountMinor INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "walletId INTEGER, " +
                        "frequency TEXT NOT NULL, " +
                        "startDate INTEGER NOT NULL, " +
                        "endDate INTEGER, " +
                        "nextDue INTEGER NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "isPaused INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO recurring_transactions_new (id, categoryId, amountMinor, type, walletId, frequency, startDate, endDate, nextDue, note, isPaused) " +
                        "SELECT id, categoryId, CAST(ROUND(amount * 100.0) AS INTEGER), type, " +
                        "COALESCE(walletId, (SELECT id FROM wallets ORDER BY id ASC LIMIT 1)), frequency, startDate, endDate, nextDue, note, isPaused FROM recurring_transactions"
                )
                db.execSQL("DROP TABLE recurring_transactions")
                db.execSQL("ALTER TABLE recurring_transactions_new RENAME TO recurring_transactions")

                // 7. Migrate savings_goals -> v3
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS savings_goals_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "icon TEXT NOT NULL, " +
                        "targetAmountMinor INTEGER NOT NULL, " +
                        "savedAmountMinor INTEGER NOT NULL, " +
                        "deadline INTEGER, " +
                        "colorHex TEXT NOT NULL, " +
                        "celebratedMask INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO savings_goals_new (id, name, icon, targetAmountMinor, savedAmountMinor, deadline, colorHex, celebratedMask) " +
                        "SELECT id, name, icon, CAST(ROUND(targetAmount * 100.0) AS INTEGER), CAST(ROUND(savedAmount * 100.0) AS INTEGER), deadline, colorHex, 0 FROM savings_goals"
                )
                db.execSQL("DROP TABLE savings_goals")
                db.execSQL("ALTER TABLE savings_goals_new RENAME TO savings_goals")

                // 8. Migrate debts -> v3
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS debts_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "totalAmountMinor INTEGER NOT NULL, " +
                        "remainingAmountMinor INTEGER NOT NULL, " +
                        "interestRate REAL NOT NULL, " +
                        "dueDate INTEGER, " +
                        "colorHex TEXT NOT NULL, " +
                        "direction TEXT NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO debts_new (id, name, totalAmountMinor, remainingAmountMinor, interestRate, dueDate, colorHex, direction) " +
                        "SELECT id, name, CAST(ROUND(totalAmount * 100.0) AS INTEGER), CAST(ROUND(remainingAmount * 100.0) AS INTEGER), interestRate, dueDate, colorHex, 'I_OWE' FROM debts"
                )
                db.execSQL("DROP TABLE debts")
                db.execSQL("ALTER TABLE debts_new RENAME TO debts")

                // 9. Migrate transaction_templates -> v3
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS transaction_templates_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "amountMinor INTEGER NOT NULL, " +
                        "categoryId INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "note TEXT NOT NULL, " +
                        "walletId INTEGER)"
                )
                db.execSQL(
                    "INSERT INTO transaction_templates_new (id, name, amountMinor, categoryId, type, note, walletId) " +
                        "SELECT id, name, CAST(ROUND(amount * 100.0) AS INTEGER), categoryId, type, note, NULL FROM transaction_templates"
                )
                db.execSQL("DROP TABLE transaction_templates")
                db.execSQL("ALTER TABLE transaction_templates_new RENAME TO transaction_templates")
            }
        }

        /** v5: remember the amount + currency a transaction was typed in before conversion. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN originalAmountMinor INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN originalCurrency TEXT")
            }
        }

        /**
         * v6:
         *  - split expenses lose their full-amount parent row (it was counted on top of its parts):
         *    the parent's tags are copied to every part, the parent is deleted, parentId is cleared;
         *  - transactions.transferTargetAmountMinor (credited amount in the target wallet currency);
         *  - lookup indices on transactions / transaction_tags;
         *  - currency on debts / savings_goals / loan_events (NULL = legacy = base currency, filled
         *    in at startup by [LegacyCurrencyFiller]); savings_goals.linkedWalletId;
         *    loan_events.walletId.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrateSplitParents(db)

                db.execSQL("ALTER TABLE transactions ADD COLUMN transferTargetAmountMinor INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date` ON `transactions` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId` ON `transactions` (`walletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferTargetWalletId` ON `transactions` (`transferTargetWalletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_splitGroupId` ON `transactions` (`splitGroupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_tags_transactionId` ON `transaction_tags` (`transactionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_tags_tagId` ON `transaction_tags` (`tagId`)")

                db.execSQL("ALTER TABLE debts ADD COLUMN currency TEXT")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN currency TEXT")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN linkedWalletId INTEGER")
                db.execSQL("ALTER TABLE loan_events ADD COLUMN currency TEXT")
                db.execSQL("ALTER TABLE loan_events ADD COLUMN walletId INTEGER")

                // Tag links pointing at rows that no longer exist.
                db.execSQL(
                    "DELETE FROM transaction_tags WHERE transactionId NOT IN (SELECT id FROM transactions) " +
                        "OR tagId NOT IN (SELECT id FROM tags)"
                )
            }
        }

        /** v7: "Private auto-capture" inbox (parsed payment fields only, never notification text). */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `captured_payments` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`amountMinor` INTEGER NOT NULL, " +
                        "`currency` TEXT NOT NULL, " +
                        "`merchant` TEXT NOT NULL, " +
                        "`cardLast4` TEXT, " +
                        "`direction` TEXT NOT NULL, " +
                        "`sourcePackage` TEXT NOT NULL, " +
                        "`postedAt` INTEGER NOT NULL, " +
                        "`capturedAt` INTEGER NOT NULL, " +
                        "`dedupeHash` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`transactionId` INTEGER)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_captured_payments_status` ON `captured_payments` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_captured_payments_dedupeHash` ON `captured_payments` (`dedupeHash`)")
            }
        }

        /**
         * v9: `recurring_transactions.currency` — the currency a rule's amount is in, so a rule can
         * differ from its wallet's currency (converted when posted). NULL = legacy = the wallet's.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN currency TEXT DEFAULT NULL")
            }
        }

        /** Every manual migration, oldest first (7 → 8 is automatic, see [SearchKeyMigrationSpec]). */
        val ALL_MIGRATIONS: Array<Migration>
            get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_8_9)

        /** Recomputes `searchKey` for every transaction row (cursor + per-row update). */
        internal fun backfillSearchKeys(db: SupportSQLiteDatabase) {
            val updates = ArrayList<Pair<Long, String>>()
            db.query("SELECT id, payee, note FROM transactions").use { c ->
                while (c.moveToNext()) {
                    val payee = if (c.isNull(1)) "" else c.getString(1)
                    val note = if (c.isNull(2)) "" else c.getString(2)
                    updates += c.getLong(0) to TransactionSearchKey.of(payee, note)
                }
            }
            updates.forEach { (id, key) ->
                db.execSQL("UPDATE transactions SET searchKey = ? WHERE id = ?", arrayOf<Any>(key, id))
            }
        }

        /** Split parents = rows referenced by another row's parentId. Shared with tests. */
        internal fun migrateSplitParents(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO transaction_tags (transactionId, tagId) " +
                    "SELECT c.id, tt.tagId FROM transactions c " +
                    "JOIN transaction_tags tt ON tt.transactionId = c.parentId " +
                    "WHERE c.parentId IS NOT NULL"
            )
            db.execSQL(
                "DELETE FROM transaction_tags WHERE transactionId IN " +
                    "(SELECT DISTINCT parentId FROM transactions WHERE parentId IS NOT NULL)"
            )
            db.execSQL(
                "DELETE FROM transactions WHERE id IN " +
                    "(SELECT DISTINCT parentId FROM transactions WHERE parentId IS NOT NULL)"
            )
            db.execSQL("UPDATE transactions SET parentId = NULL WHERE parentId IS NOT NULL")
        }

        /** v4: loan people + loan interaction history, backfilled from existing debts. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `loan_people` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`nameKey` TEXT NOT NULL, " +
                        "`phone` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loan_people_nameKey` ON `loan_people` (`nameKey`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `loan_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`personKey` TEXT NOT NULL, " +
                        "`debtId` INTEGER, " +
                        "`kind` TEXT NOT NULL, " +
                        "`amountMinor` INTEGER NOT NULL, " +
                        "`date` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_events_personKey` ON `loan_events` (`personKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_events_debtId` ON `loan_events` (`debtId`)")

                // Backfill in Kotlin (not SQL lower()/trim()) so keys match loanPersonKey() exactly.
                val debts = mutableListOf<Debt>()
                db.query("SELECT id, name, totalAmountMinor, remainingAmountMinor, direction FROM debts ORDER BY id ASC").use { c ->
                    while (c.moveToNext()) {
                        debts += Debt(
                            id = c.getLong(0),
                            name = c.getString(1),
                            totalAmountMinor = c.getLong(2),
                            remainingAmountMinor = c.getLong(3),
                            direction = runCatching { DebtDirection.valueOf(c.getString(4)) }
                                .getOrDefault(DebtDirection.I_OWE)
                        )
                    }
                }
                if (debts.isEmpty()) return
                val now = System.currentTimeMillis()
                LoanBackfill.contactsFor(debts, now).forEach { p ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO loan_people (name, nameKey, phone, note, createdAt) VALUES (?, ?, ?, ?, ?)",
                        arrayOf<Any?>(p.name, p.nameKey, p.phone, p.note, p.createdAt)
                    )
                }
                LoanBackfill.eventsFor(debts, now).forEach { e ->
                    db.execSQL(
                        "INSERT INTO loan_events (personKey, debtId, kind, amountMinor, date, note) VALUES (?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(e.personKey, e.debtId, e.kind.name, e.amountMinor, e.date, e.note)
                    )
                }
            }
        }
    }
}
