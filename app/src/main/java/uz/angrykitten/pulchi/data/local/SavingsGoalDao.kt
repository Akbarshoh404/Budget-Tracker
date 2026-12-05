package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.SavingsGoal

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY name ASC")
    fun getAll(): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    suspend fun getAllOnce(): List<SavingsGoal>

    @Update
    suspend fun updateAll(goals: List<SavingsGoal>)

    /** Stamps legacy unlinked rows (currency NULL = base) with [currency]. Linked goals follow their wallet. */
    @Query("UPDATE savings_goals SET currency = :currency WHERE currency IS NULL AND linkedWalletId IS NULL")
    suspend fun fillNullCurrency(currency: String): Int

    @Query("SELECT * FROM savings_goals WHERE linkedWalletId = :walletId")
    suspend fun getLinkedTo(walletId: Long): List<SavingsGoal>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: Long): SavingsGoal?

    @Query("UPDATE savings_goals SET savedAmountMinor = savedAmountMinor + :amountMinor WHERE id = :id")
    suspend fun addToSaved(id: Long, amountMinor: Long)

    @Query("UPDATE savings_goals SET celebratedMask = :mask WHERE id = :id")
    suspend fun updateCelebratedMask(id: Long, mask: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingsGoal): Long

    @Update
    suspend fun update(goal: SavingsGoal)

    @Delete
    suspend fun delete(goal: SavingsGoal)
}
