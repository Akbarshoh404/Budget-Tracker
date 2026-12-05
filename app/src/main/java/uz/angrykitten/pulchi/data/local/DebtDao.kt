package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Debt

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY dueDate ASC")
    fun getAll(): Flow<List<Debt>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun getAllOnce(): List<Debt>

    /** Stamps legacy rows (currency NULL = base) with [currency]. */
    @Query("UPDATE debts SET currency = :currency WHERE currency IS NULL")
    suspend fun fillNullCurrency(currency: String): Int

    @Query("UPDATE debts SET name = :name WHERE id IN (:ids)")
    suspend fun renameAll(ids: List<Long>, name: String)

    @Query("DELETE FROM debts WHERE id IN (:ids)")
    suspend fun deleteAllByIds(ids: List<Long>)

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): Debt?

    @Query("UPDATE debts SET remainingAmountMinor = :remainingMinor WHERE id = :id")
    suspend fun updateRemaining(id: Long, remainingMinor: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(debt: Debt): Long

    @Update
    suspend fun update(debt: Debt)

    @Delete
    suspend fun delete(debt: Debt)
}
