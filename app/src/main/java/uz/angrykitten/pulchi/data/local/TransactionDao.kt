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

    // ── Wallet deletion helpers (WalletRepository.deleteWallet runs these in one Room transaction) ──

    /** Transactions that use [walletId] as source or transfer target. */
    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId OR transferTargetWalletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("UPDATE transactions SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun moveSourceWallet(fromWalletId: Long, toWalletId: Long)

    @Query("UPDATE transactions SET transferTargetWalletId = :toWalletId WHERE transferTargetWalletId = :fromWalletId")
    suspend fun moveTransferTargetWallet(fromWalletId: Long, toWalletId: Long)

    /** Tag links of every transaction that would be removed by [deleteSelfTransfers] for [walletId]. */
    @Query("DELETE FROM transaction_tags WHERE transactionId IN (SELECT id FROM transactions WHERE type = 'TRANSFER' AND walletId = :walletId AND transferTargetWalletId = :walletId)")
    suspend fun deleteSelfTransferTags(walletId: Long)

    /** Transfers from a wallet to itself (left behind when moving a wallet's history onto its transfer partner). */
    @Query("DELETE FROM transactions WHERE type = 'TRANSFER' AND walletId = :walletId AND transferTargetWalletId = :walletId")
    suspend fun deleteSelfTransfers(walletId: Long)

    @Query("DELETE FROM transaction_tags WHERE transactionId IN (SELECT id FROM transactions WHERE walletId = :walletId OR transferTargetWalletId = :walletId)")
    suspend fun deleteTagsForWallet(walletId: Long)

    @Query("DELETE FROM transactions WHERE walletId = :walletId OR transferTargetWalletId = :walletId")
    suspend fun deleteForWallet(walletId: Long)
}
