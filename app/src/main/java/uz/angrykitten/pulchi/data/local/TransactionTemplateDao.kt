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

    // ── Wallet deletion helpers ──

    @Query("SELECT * FROM transaction_templates WHERE walletId = :walletId")
    suspend fun getForWallet(walletId: Long): List<TransactionTemplate>

    @Query("SELECT * FROM transaction_templates ORDER BY id ASC")
    suspend fun getAllOnce(): List<TransactionTemplate>

    @Update
    suspend fun updateAll(items: List<TransactionTemplate>)

    @Query("SELECT COUNT(*) FROM transaction_templates WHERE walletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("UPDATE transaction_templates SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun moveWallet(fromWalletId: Long, toWalletId: Long?)
}
