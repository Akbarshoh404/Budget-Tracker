package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.BudgetLimit

@Dao
interface BudgetLimitDao {

    @Query("SELECT * FROM budget_limits")
    fun getAll(): Flow<List<BudgetLimit>>

    @Query("SELECT * FROM budget_limits WHERE categoryId = :categoryId")
    suspend fun getForCategory(categoryId: Long): BudgetLimit?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(limit: BudgetLimit)

    @Query("DELETE FROM budget_limits WHERE categoryId = :categoryId")
    suspend fun deleteForCategory(categoryId: Long)

    @Query("DELETE FROM budget_limits")
    suspend fun deleteAll()
}
