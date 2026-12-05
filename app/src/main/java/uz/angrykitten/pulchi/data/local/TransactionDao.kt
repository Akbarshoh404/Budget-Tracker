package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.withSearchKey

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions WHERE date >= :startDate AND date < :endDate ORDER BY date DESC, createdAt DESC, id DESC")
    fun getByMonth(startDate: Long, endDate: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC LIMIT 5")
    fun getRecent(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE date >= :startDate ORDER BY date DESC, createdAt DESC, id DESC")
    fun getSince(startDate: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC")
    fun getAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    /** Raw insert; use [insert], which keeps [Transaction.searchKey] current. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRow(transaction: Transaction): Long

    /** Raw update; use [update], which keeps [Transaction.searchKey] current. */
    @Update
    suspend fun updateRow(transaction: Transaction)

    suspend fun insert(transaction: Transaction): Long = insertRow(transaction.withSearchKey())

    suspend fun update(transaction: Transaction) = updateRow(transaction.withSearchKey())

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAllOnce(): List<Transaction>

    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<Transaction>

    /** Every part of a split expense (parts share [Transaction.splitGroupId]; there is no parent row). */
    @Query("SELECT * FROM transactions WHERE splitGroupId = :groupId ORDER BY id ASC")
    suspend fun getBySplitGroup(groupId: String): List<Transaction>

    @Query("SELECT * FROM transactions WHERE splitGroupId = :groupId ORDER BY id ASC")
    fun observeSplitGroup(groupId: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE walletId = :walletId")
    suspend fun getForSourceWallet(walletId: Long): List<Transaction>

    @Query("SELECT * FROM transactions WHERE transferTargetWalletId = :walletId")
    suspend fun getTransfersInto(walletId: Long): List<Transaction>

    /** Raw batch update; use [updateAll], which keeps [Transaction.searchKey] current. */
    @Update
    suspend fun updateAllRows(transactions: List<Transaction>)

    suspend fun updateAll(transactions: List<Transaction>) = updateAllRows(transactions.map { it.withSearchKey() })

    @Query("DELETE FROM transaction_tags WHERE transactionId IN (:ids)")
    suspend fun deleteTagLinksFor(ids: List<Long>)

    @Query("DELETE FROM transaction_tags")
    suspend fun deleteAllTagLinks()

    /** Deletes a transaction together with its tag links. */
    @androidx.room.Transaction
    suspend fun deleteWithTags(transaction: Transaction) {
        deleteTagLinksFor(listOf(transaction.id))
        delete(transaction)
    }

    /** Deletes transactions by id together with their tag links. */
    @androidx.room.Transaction
    suspend fun deleteByIdsWithTags(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { chunk ->
            deleteTagLinksFor(chunk)
            deleteByIds(chunk)
        }
    }

    /** Deletes every transaction and every tag link. */
    @androidx.room.Transaction
    suspend fun deleteAllWithTags() {
        deleteAllTagLinks()
        deleteAll()
    }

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

    // ── Add-sheet smart defaults (agent "entry"): payee memory, category usage, "repeat last" ──

    /** Named income / expense rows, newest first (folded into payee memory by the add sheet). */
    @Query(
        "SELECT id, payee, type, categoryId, walletId, amountMinor, originalAmountMinor, originalCurrency, date " +
            "FROM transactions WHERE TRIM(payee) != '' AND type != 'TRANSFER' ORDER BY date DESC, id DESC LIMIT :limit"
    )
    fun observePayeeHistory(limit: Int): Flow<List<PayeeHistoryRow>>

    /** How many income / expense rows use each category. */
    @Query("SELECT categoryId, type, COUNT(*) AS uses FROM transactions WHERE type != 'TRANSFER' GROUP BY categoryId, type")
    fun observeCategoryUsage(): Flow<List<CategoryUsageRow>>

    /** The most recently entered non-split transaction of each type (at most one row per type). */
    @Query(
        "SELECT * FROM transactions WHERE id IN (SELECT (SELECT t2.id FROM transactions t2 WHERE t2.type = t1.type " +
            "AND t2.splitGroupId IS NULL ORDER BY t2.createdAt DESC, t2.id DESC LIMIT 1) FROM transactions t1 GROUP BY t1.type)"
    )
    fun observeLastPerType(): Flow<List<Transaction>>

    // ── Aggregates (agent "perf"): totals per wallet so callers convert each group once ──

    /** The newest [limit] transactions (any wallet). */
    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC LIMIT :limit")
    fun getLatest(limit: Int): Flow<List<Transaction>>

    /** The newest [limit] transactions whose source wallet is [walletId]. */
    @Query("SELECT * FROM transactions WHERE walletId = :walletId ORDER BY date DESC, createdAt DESC, id DESC LIMIT :limit")
    fun getLatestForWallet(walletId: Long, limit: Int): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC LIMIT :limit")
    suspend fun getLatestOnce(limit: Int): List<Transaction>

    /** Σ amount / fee / count per (walletId, type) for date in [startDate, endDate). */
    @Query(
        "SELECT walletId, type, SUM(amountMinor) AS totalMinor, SUM(transferFeeMinor) AS feeMinor, COUNT(*) AS count " +
            "FROM transactions WHERE date >= :startDate AND date < :endDate GROUP BY walletId, type"
    )
    fun observeSumsByWalletAndType(startDate: Long, endDate: Long): Flow<List<WalletTypeSum>>

    @Query(
        "SELECT walletId, type, SUM(amountMinor) AS totalMinor, SUM(transferFeeMinor) AS feeMinor, COUNT(*) AS count " +
            "FROM transactions WHERE date >= :startDate AND date < :endDate GROUP BY walletId, type"
    )
    suspend fun sumsByWalletAndType(startDate: Long, endDate: Long): List<WalletTypeSum>

    /**
     * Wallet-balance inputs in ONE query (so a write can't be seen half-applied):
     * kind 0 = Σ amount / Σ fee per (walletId, type); kind 1 = transfer credits per
     * (source walletId → transferTargetWalletId): stored target amounts, and legacy source amounts.
     */
    @Query(BALANCE_ROWS_SQL)
    fun observeBalanceRows(): Flow<List<BalanceAggregateRow>>

    @Query(BALANCE_ROWS_SQL)
    suspend fun balanceRows(): List<BalanceAggregateRow>

    /** Bucketed sums built by `TransactionAggregateQueries.bucketSums` (observes `transactions`). */
    @RawQuery(observedEntities = [Transaction::class])
    fun observeBucketSums(query: androidx.sqlite.db.SupportSQLiteQuery): Flow<List<BucketWalletTypeSum>>

    @RawQuery
    suspend fun bucketSums(query: androidx.sqlite.db.SupportSQLiteQuery): List<BucketWalletTypeSum>

    /** Filtered + paged transaction rows (built by `SearchSql`). */
    @RawQuery(observedEntities = [Transaction::class])
    fun observeRawTransactions(query: androidx.sqlite.db.SupportSQLiteQuery): Flow<List<Transaction>>

    @RawQuery
    suspend fun rawTransactions(query: androidx.sqlite.db.SupportSQLiteQuery): List<Transaction>

    /** Filtered (walletId, type) sums (built by `SearchSql`). */
    @RawQuery(observedEntities = [Transaction::class])
    fun observeRawWalletTypeSums(query: androidx.sqlite.db.SupportSQLiteQuery): Flow<List<WalletTypeSum>>

    @RawQuery
    suspend fun rawWalletTypeSums(query: androidx.sqlite.db.SupportSQLiteQuery): List<WalletTypeSum>
}

/** See [TransactionDao.observeBalanceRows]. */
internal const val BALANCE_ROWS_SQL =
    "SELECT 0 AS kind, walletId AS walletId, NULL AS targetWalletId, type AS type, " +
        "SUM(amountMinor) AS a, SUM(transferFeeMinor) AS b " +
        "FROM transactions WHERE walletId IS NOT NULL GROUP BY walletId, type " +
        "UNION ALL " +
        "SELECT 1 AS kind, walletId AS walletId, transferTargetWalletId AS targetWalletId, 'TRANSFER' AS type, " +
        "COALESCE(SUM(transferTargetAmountMinor), 0) AS a, " +
        "SUM(CASE WHEN transferTargetAmountMinor IS NULL THEN amountMinor ELSE 0 END) AS b " +
        "FROM transactions WHERE type = 'TRANSFER' AND transferTargetWalletId IS NOT NULL " +
        "GROUP BY walletId, transferTargetWalletId"

/** Projection for [TransactionDao.observePayeeHistory] (agent "entry"). */
data class PayeeHistoryRow(
    val id: Long,
    val payee: String,
    val type: uz.angrykitten.pulchi.domain.model.TransactionType,
    val categoryId: Long,
    val walletId: Long?,
    val amountMinor: Long,
    val originalAmountMinor: Long?,
    val originalCurrency: String?,
    val date: Long
)

/** Projection for [TransactionDao.observeCategoryUsage] (agent "entry"). */
data class CategoryUsageRow(
    val categoryId: Long,
    val type: uz.angrykitten.pulchi.domain.model.TransactionType,
    val uses: Int
)
