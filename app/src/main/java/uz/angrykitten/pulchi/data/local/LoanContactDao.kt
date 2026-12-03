package uz.angrykitten.pulchi.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.LoanContact

@Dao
interface LoanContactDao {
    @Query("SELECT * FROM loan_people ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LoanContact>>

    @Query("SELECT * FROM loan_people ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<LoanContact>

    @Query("SELECT * FROM loan_people WHERE id = :id")
    suspend fun getById(id: Long): LoanContact?

    @Query("SELECT * FROM loan_people WHERE nameKey = :nameKey LIMIT 1")
    suspend fun getByKey(nameKey: String): LoanContact?

    /** Returns -1 when a contact with the same id or nameKey already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(contact: LoanContact): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(contacts: List<LoanContact>)

    @Update
    suspend fun update(contact: LoanContact)

    @Query("DELETE FROM loan_people WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM loan_people WHERE nameKey = :nameKey")
    suspend fun deleteByKey(nameKey: String)
}
