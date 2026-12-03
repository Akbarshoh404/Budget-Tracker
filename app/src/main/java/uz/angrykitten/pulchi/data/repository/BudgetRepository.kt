package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.BudgetLimitDao
import uz.angrykitten.pulchi.data.local.CategoryDao
import uz.angrykitten.pulchi.data.local.DebtDao
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.SavingsGoalDao
import uz.angrykitten.pulchi.data.local.TagDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val budgetLimitDao: BudgetLimitDao,
    private val walletDao: WalletDao,
    private val recurringTransactionDao: RecurringTransactionDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val debtDao: DebtDao,
    private val transactionTemplateDao: TransactionTemplateDao,
    private val tagDao: TagDao,
    private val loanRepository: LoanRepository
) {
    // Transactions
    fun getTransactionsByMonth(startDate: Long, endDate: Long): Flow<List<Transaction>> =
        transactionDao.getByMonth(startDate, endDate)

    fun getTransactionsByMonthAndType(startDate: Long, endDate: Long, type: TransactionType): Flow<List<Transaction>> =
        transactionDao.getByMonthAndType(startDate, endDate, type.name)

    fun getRecentTransactions(): Flow<List<Transaction>> = transactionDao.getRecent()

    fun getTransactionsSince(startDate: Long): Flow<List<Transaction>> = transactionDao.getSince(startDate)

    fun getAllTransactions(): Flow<List<Transaction>> = transactionDao.getAll()

    suspend fun getTransactionById(id: Long): Transaction? = transactionDao.getById(id)

    suspend fun insertTransaction(transaction: Transaction): Long = transactionDao.insert(transaction)

    suspend fun updateTransaction(transaction: Transaction) = transactionDao.update(transaction)

    suspend fun deleteTransaction(transaction: Transaction) = transactionDao.delete(transaction)

    suspend fun clearAllTransactions() = transactionDao.deleteAll()

    fun searchTransactions(query: String): Flow<List<Transaction>> = transactionDao.search(query)

    suspend fun deleteTransactionsByIds(ids: List<Long>) = transactionDao.deleteByIds(ids)

    // Categories
    fun getAllCategories(): Flow<List<Category>> = categoryDao.getAll()

    fun getCategoriesByType(type: TransactionType): Flow<List<Category>> =
        categoryDao.getByType(type.name)

    suspend fun getCategoryById(id: Long): Category? = categoryDao.getById(id)

    suspend fun getCategoryCount(): Int = categoryDao.count()

    suspend fun insertCategory(category: Category): Long = categoryDao.insert(category)

    suspend fun insertAllCategories(categories: List<Category>) = categoryDao.insertAll(categories)

    suspend fun updateCategory(category: Category) = categoryDao.update(category)

    suspend fun deleteCategory(category: Category) = categoryDao.delete(category)

    suspend fun clearAllCategories() = categoryDao.deleteAll()

    // Budget Limits
    fun getAllLimits(): Flow<List<BudgetLimit>> = budgetLimitDao.getAll()

    suspend fun setLimit(limit: BudgetLimit) = budgetLimitDao.insert(limit)

    suspend fun deleteLimit(categoryId: Long) = budgetLimitDao.deleteForCategory(categoryId)

    suspend fun clearAllLimits() = budgetLimitDao.deleteAll()

    // Wallets
    fun getAllWallets(): Flow<List<Wallet>> = walletDao.getAll()

    suspend fun getWalletById(id: Long): Wallet? = walletDao.getById(id)

    suspend fun insertWallet(wallet: Wallet): Long = walletDao.insert(wallet)

    suspend fun updateWallet(wallet: Wallet) = walletDao.update(wallet)

    suspend fun deleteWallet(wallet: Wallet) = walletDao.delete(wallet)

    // Recurring Transactions
    fun getAllRecurring(): Flow<List<RecurringTransaction>> = recurringTransactionDao.getAll()

    suspend fun getDueRecurring(nowMs: Long): List<RecurringTransaction> = recurringTransactionDao.getDue(nowMs)

    suspend fun insertRecurring(r: RecurringTransaction): Long = recurringTransactionDao.insert(r)

    suspend fun updateRecurring(r: RecurringTransaction) = recurringTransactionDao.update(r)

    suspend fun deleteRecurring(r: RecurringTransaction) = recurringTransactionDao.delete(r)

    // Savings Goals
    fun getAllSavingsGoals(): Flow<List<SavingsGoal>> = savingsGoalDao.getAll()

    suspend fun getSavingsGoalById(id: Long): SavingsGoal? = savingsGoalDao.getById(id)

    suspend fun insertSavingsGoal(goal: SavingsGoal): Long = savingsGoalDao.insert(goal)

    suspend fun updateSavingsGoal(goal: SavingsGoal) = savingsGoalDao.update(goal)

    suspend fun deleteSavingsGoal(goal: SavingsGoal) = savingsGoalDao.delete(goal)

    suspend fun addToSaved(goalId: Long, amountMinor: Long) = savingsGoalDao.addToSaved(goalId, amountMinor)

    // Debts
    fun getAllDebts(): Flow<List<Debt>> = debtDao.getAll()

    suspend fun getDebtById(id: Long): Debt? = debtDao.getById(id)

    suspend fun insertDebt(debt: Debt): Long = loanRepository.insertDebtWithHistory(debt)

    suspend fun updateDebt(debt: Debt) = loanRepository.updateDebtWithHistory(debt)

    suspend fun deleteDebt(debt: Debt) = loanRepository.deleteDebtWithHistory(debt)

    suspend fun updateDebtRemaining(debtId: Long, remainingMinor: Long) = debtDao.updateRemaining(debtId, remainingMinor)

    // Transaction Templates
    fun getAllTemplates(): Flow<List<TransactionTemplate>> = transactionTemplateDao.getAll()

    suspend fun insertTemplate(template: TransactionTemplate): Long = transactionTemplateDao.insert(template)

    suspend fun deleteTemplate(template: TransactionTemplate) = transactionTemplateDao.delete(template)

    // Tags
    fun getAllTags(): Flow<List<Tag>> = tagDao.getAll()

    fun getTagsForTransaction(transactionId: Long): Flow<List<Tag>> = tagDao.getTagsForTransaction(transactionId)

    suspend fun insertTag(tag: Tag): Long = tagDao.insertTag(tag)

    suspend fun deleteTag(tag: Tag) = tagDao.deleteTag(tag)

    suspend fun setTagsForTransaction(transactionId: Long, tagIds: List<Long>) {
        tagDao.deleteTagsForTransaction(transactionId)
        tagIds.forEach { tagId ->
            tagDao.insertTransactionTag(TransactionTag(transactionId = transactionId, tagId = tagId))
        }
    }
}
