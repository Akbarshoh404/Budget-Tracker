package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.DebtDao
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.SavingsGoalDao
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoalsRepository @Inject constructor(
    private val savingsGoalDao: SavingsGoalDao,
    private val debtDao: DebtDao,
    private val recurringDao: RecurringTransactionDao
) {
    fun getAllSavingsGoals(): Flow<List<SavingsGoal>> = savingsGoalDao.getAll()
    suspend fun getSavingsGoalById(id: Long): SavingsGoal? = savingsGoalDao.getById(id)
    suspend fun insertSavingsGoal(goal: SavingsGoal): Long = savingsGoalDao.insert(goal)
    suspend fun updateSavingsGoal(goal: SavingsGoal) = savingsGoalDao.update(goal)
    suspend fun deleteSavingsGoal(goal: SavingsGoal) = savingsGoalDao.delete(goal)
    suspend fun addToSaved(goalId: Long, amountMinor: Long) = savingsGoalDao.addToSaved(goalId, amountMinor)
    suspend fun updateCelebratedMask(goalId: Long, mask: Int) = savingsGoalDao.updateCelebratedMask(goalId, mask)

    fun getAllDebts(): Flow<List<Debt>> = debtDao.getAll()
    suspend fun getDebtById(id: Long): Debt? = debtDao.getById(id)
    suspend fun insertDebt(debt: Debt): Long = debtDao.insert(debt)
    suspend fun updateDebt(debt: Debt) = debtDao.update(debt)
    suspend fun deleteDebt(debt: Debt) = debtDao.delete(debt)
    suspend fun updateDebtRemaining(debtId: Long, remainingMinor: Long) = debtDao.updateRemaining(debtId, remainingMinor)

    fun getAllRecurring(): Flow<List<RecurringTransaction>> = recurringDao.getAll()
    suspend fun getDueRecurring(nowMs: Long): List<RecurringTransaction> = recurringDao.getDue(nowMs)
    suspend fun insertRecurring(r: RecurringTransaction): Long = recurringDao.insert(r)
    suspend fun updateRecurring(r: RecurringTransaction) = recurringDao.update(r)
    suspend fun deleteRecurring(r: RecurringTransaction) = recurringDao.delete(r)
}
