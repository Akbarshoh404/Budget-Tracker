package uz.angrykitten.pulchi.capture

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CapturedPaymentDao {

    @Query("SELECT * FROM captured_payments WHERE status = 'PENDING' ORDER BY postedAt DESC, id DESC")
    fun observePending(): Flow<List<CapturedPayment>>

    @Query("SELECT COUNT(*) FROM captured_payments WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM captured_payments WHERE id = :id")
    suspend fun getById(id: Long): CapturedPayment?

    @Query("SELECT * FROM captured_payments WHERE status = 'PENDING' ORDER BY postedAt DESC, id DESC")
    suspend fun getPendingOnce(): List<CapturedPayment>

    /** Rows posted in [from, to] with the same amount: dedupe candidates. */
    @Query("SELECT * FROM captured_payments WHERE amountMinor = :amountMinor AND postedAt BETWEEN :from AND :to")
    suspend fun findNear(amountMinor: Long, from: Long, to: Long): List<CapturedPayment>

    @Query("SELECT * FROM captured_payments ORDER BY id ASC")
    suspend fun getAllOnce(): List<CapturedPayment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CapturedPayment): Long

    @Query("UPDATE captured_payments SET status = :status, transactionId = :transactionId WHERE id = :id")
    suspend fun setStatus(id: Long, status: CaptureStatus, transactionId: Long?)

    /** Reviewed rows older than [before] are no longer needed for dedupe. */
    @Query("DELETE FROM captured_payments WHERE status != 'PENDING' AND capturedAt < :before")
    suspend fun pruneReviewed(before: Long)

    @Query("DELETE FROM captured_payments")
    suspend fun deleteAll()
}
