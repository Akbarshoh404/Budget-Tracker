package uz.angrykitten.pulchi.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.LoanEvent

@Dao
interface LoanEventDao {
    @Query("SELECT * FROM loan_events ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<LoanEvent>>

    @Query("SELECT * FROM loan_events ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<LoanEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: LoanEvent): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<LoanEvent>)

    /** Stamps legacy rows (currency NULL = base) with [currency]. */
    @Query("UPDATE loan_events SET currency = :currency WHERE currency IS NULL")
    suspend fun fillNullCurrency(currency: String): Int

    @Query("UPDATE loan_events SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun moveWallet(fromWalletId: Long, toWalletId: Long?)

    @Query("SELECT * FROM loan_events WHERE walletId = :walletId")
    suspend fun getForWallet(walletId: Long): List<LoanEvent>

    @androidx.room.Update
    suspend fun updateAll(events: List<LoanEvent>)

    @Query("UPDATE loan_events SET personKey = :newKey WHERE personKey = :oldKey")
    suspend fun renamePersonKey(oldKey: String, newKey: String)

    @Query("UPDATE loan_events SET personKey = :newKey WHERE debtId = :debtId")
    suspend fun setPersonKeyForDebt(debtId: Long, newKey: String)

    @Query("DELETE FROM loan_events WHERE personKey = :personKey")
    suspend fun deleteByPersonKey(personKey: String)

    @Query("DELETE FROM loan_events WHERE debtId = :debtId")
    suspend fun deleteByDebtId(debtId: Long)

    @Query("SELECT * FROM loan_events WHERE id = :id")
    suspend fun getById(id: Long): LoanEvent?

    @Query("DELETE FROM loan_events WHERE id = :id")
    suspend fun deleteById(id: Long)
}
