package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.RecurringTransaction

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY nextDue ASC")
    fun getAll(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions WHERE nextDue <= :nowMs AND isPaused = 0")
    suspend fun getDue(nowMs: Long): List<RecurringTransaction>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(r: RecurringTransaction): Long

    @Update
    suspend fun update(r: RecurringTransaction)

    @Delete
    suspend fun delete(r: RecurringTransaction)

    // ── Wallet deletion helpers ──

    @Query("SELECT * FROM recurring_transactions WHERE walletId = :walletId")
    suspend fun getForWallet(walletId: Long): List<RecurringTransaction>

    @Query("SELECT * FROM recurring_transactions ORDER BY id ASC")
    suspend fun getAllOnce(): List<RecurringTransaction>

    @Update
    suspend fun updateAll(items: List<RecurringTransaction>)

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE walletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("UPDATE recurring_transactions SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun moveWallet(fromWalletId: Long, toWalletId: Long?)

    @Query("DELETE FROM recurring_transactions WHERE walletId = :walletId")
    suspend fun deleteForWallet(walletId: Long)
}
