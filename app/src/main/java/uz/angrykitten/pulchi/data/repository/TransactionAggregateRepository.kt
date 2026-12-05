package uz.angrykitten.pulchi.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uz.angrykitten.pulchi.data.local.BucketWalletTypeSum
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.WalletBalanceInputs
import uz.angrykitten.pulchi.data.local.WalletTypeSum
import uz.angrykitten.pulchi.domain.model.Transaction
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Read-only SQL aggregates over transactions (agent "perf"). Screens use these instead of
 * loading every transaction and summing in Kotlin. Amounts are per wallet in the wallet's
 * currency — convert each group once through `CurrencySnapshot`.
 */
@Singleton
class TransactionAggregateRepository @Inject constructor(
    private val dao: TransactionDao
) {
    /** Live (walletId, type) sums for date in [start, end). */
    fun periodSums(start: Long, end: Long): Flow<List<WalletTypeSum>> = dao.observeSumsByWalletAndType(start, end)

    suspend fun periodSumsOnce(start: Long, end: Long): List<WalletTypeSum> = dao.sumsByWalletAndType(start, end)

    /** Live wallet-balance inputs (all time). */
    val balanceInputs: Flow<WalletBalanceInputs> = dao.observeBalanceRows().map(WalletBalanceInputs::from)

    suspend fun balanceInputsOnce(): WalletBalanceInputs = WalletBalanceInputs.from(dao.balanceRows())

    /**
     * Live sums per (bucket, walletId, type) where bucket i covers [bounds[i], bounds[i+1]).
     * [bounds] must be ascending; rows outside [bounds.first, bounds.last) are excluded.
     */
    fun bucketSums(bounds: List<Long>): Flow<List<BucketWalletTypeSum>> = dao.observeBucketSums(bucketSumsQuery(bounds))

    suspend fun bucketSumsOnce(bounds: List<Long>): List<BucketWalletTypeSum> = dao.bucketSums(bucketSumsQuery(bounds))

    /** Newest [limit] rows, optionally only from [walletId]. */
    fun latest(limit: Int, walletId: Long? = null): Flow<List<Transaction>> =
        if (walletId == null) dao.getLatest(limit) else dao.getLatestForWallet(walletId, limit)

    suspend fun latestOnce(limit: Int): List<Transaction> = dao.getLatestOnce(limit)

    /** Live rows for a caller-built filtered/paged SELECT over `transactions`. */
    fun observeRows(query: SupportSQLiteQuery): Flow<List<Transaction>> = dao.observeRawTransactions(query)

    /** Live (walletId, type) sums for a caller-built aggregate SELECT over `transactions`. */
    fun observeSums(query: SupportSQLiteQuery): Flow<List<WalletTypeSum>> = dao.observeRawWalletTypeSums(query)

    suspend fun rows(query: SupportSQLiteQuery): List<Transaction> = dao.rawTransactions(query)

    suspend fun sums(query: SupportSQLiteQuery): List<WalletTypeSum> = dao.rawWalletTypeSums(query)

    companion object {
        /**
         * `CASE WHEN date < b1 THEN 0 WHEN date < b2 THEN 1 …` — exact bucket boundaries (cycle
         * start days, DST) come from Kotlin, so SQLite needs no timezone knowledge. Uses the date index.
         */
        fun bucketSumsQuery(bounds: List<Long>): SimpleSQLiteQuery {
            require(bounds.size >= 2) { "need at least one bucket" }
            val case = StringBuilder("CASE")
            val args = ArrayList<Any>()
            for (i in 1 until bounds.size) {
                case.append(" WHEN date < ? THEN ").append(i - 1)
                args += bounds[i]
            }
            case.append(" ELSE -1 END")
            args += bounds.first()
            args += bounds.last()
            val sql = "SELECT $case AS bucket, walletId, type, SUM(amountMinor) AS totalMinor " +
                "FROM transactions WHERE date >= ? AND date < ? GROUP BY bucket, walletId, type"
            return SimpleSQLiteQuery(sql, args.toTypedArray())
        }
    }
}
