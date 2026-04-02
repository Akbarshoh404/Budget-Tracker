package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.TransactionTemplate

@Dao
interface TransactionTemplateDao {
    @Query("SELECT * FROM transaction_templates ORDER BY name ASC")
    fun getAll(): Flow<List<TransactionTemplate>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: TransactionTemplate): Long

    @Delete
    suspend fun delete(t: TransactionTemplate)
}
