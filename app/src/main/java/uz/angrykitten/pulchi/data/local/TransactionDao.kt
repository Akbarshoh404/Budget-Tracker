package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Transaction

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions WHERE date >= :startDate AND date < :endDate ORDER BY date DESC, createdAt DESC, id DESC")
    fun getByMonth(startDate: Long, endDate: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE date >= :startDate AND date < :endDate AND type = :type ORDER BY date DESC, createdAt DESC, id DESC")
    fun getByMonthAndType(startDate: Long, endDate: Long, type: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC LIMIT 5")
    fun getRecent(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE date >= :startDate ORDER BY date DESC, createdAt DESC, id DESC")
    fun getSince(startDate: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC")
    fun getAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: Transaction): Long

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("SELECT * FROM transactions WHERE note LIKE '%' || :query || '%' OR payee LIKE '%' || :query || '%' ORDER BY date DESC, createdAt DESC, id DESC")
    fun search(query: String): Flow<List<Transaction>>

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
