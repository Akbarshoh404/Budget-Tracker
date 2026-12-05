package uz.angrykitten.pulchi.data.repository

import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.BudgetLimitDao
import uz.angrykitten.pulchi.data.local.CategoryDao
import uz.angrykitten.pulchi.data.local.CategoryGroupDao
import uz.angrykitten.pulchi.data.local.DebtDao
import uz.angrykitten.pulchi.data.local.LoanContactDao
import uz.angrykitten.pulchi.data.local.LoanEventDao
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.SavedSearchDao
import uz.angrykitten.pulchi.data.local.SavingsGoalDao
import uz.angrykitten.pulchi.data.local.TagDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.data.local.WalletDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    val database: AppDatabase,
    val transactionDao: TransactionDao,
    val categoryDao: CategoryDao,
    val budgetLimitDao: BudgetLimitDao,
    val walletDao: WalletDao,
    val recurringDao: RecurringTransactionDao,
    val savingsGoalDao: SavingsGoalDao,
    val debtDao: DebtDao,
    val templateDao: TransactionTemplateDao,
    val tagDao: TagDao,
    val loanContactDao: LoanContactDao,
    val loanEventDao: LoanEventDao,
    val categoryGroupDao: CategoryGroupDao,
    val savedSearchDao: SavedSearchDao
) {
    companion object {
        /** Builds the repository straight from a database (tests, workers without Hilt). */
        fun from(db: AppDatabase): BackupRepository = BackupRepository(
            db, db.transactionDao(), db.categoryDao(), db.budgetLimitDao(), db.walletDao(),
            db.recurringTransactionDao(), db.savingsGoalDao(), db.debtDao(), db.transactionTemplateDao(),
            db.tagDao(), db.loanContactDao(), db.loanEventDao(), db.categoryGroupDao(), db.savedSearchDao()
        )
    }
}
