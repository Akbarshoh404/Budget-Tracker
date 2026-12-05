package uz.angrykitten.pulchi.capture

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Transaction
import javax.inject.Inject
import javax.inject.Singleton

/** Storage for captured payments. Nothing here ever sees or stores raw notification text. */
@Singleton
class CaptureRepository @Inject constructor(
    private val db: AppDatabase
) {
    private val dao get() = db.capturedPaymentDao()

    fun observePending(): Flow<List<CapturedPayment>> = dao.observePending()
    fun observePendingCount(): Flow<Int> = dao.observePendingCount()
    suspend fun getById(id: Long): CapturedPayment? = dao.getById(id)
    suspend fun pendingOnce(): List<CapturedPayment> = dao.getPendingOnce()

    /**
     * Stores [parsed] unless the same payment was captured within 2 minutes.
     * Returns the new row id, or null for a duplicate.
     */
    suspend fun record(parsed: ParsedPayment, sourcePackage: String, postedAt: Long, now: Long = System.currentTimeMillis()): Long? =
        db.withTransaction {
            val near = dao.findNear(parsed.amountMinor, postedAt - CaptureDeduper.WINDOW_MS, postedAt + CaptureDeduper.WINDOW_MS)
            if (CaptureDeduper.isDuplicate(parsed, postedAt, near)) return@withTransaction null
            dao.pruneReviewed(now - PRUNE_AFTER_MS)
            dao.insert(
                CapturedPayment(
                    amountMinor = parsed.amountMinor,
                    currency = parsed.currency,
                    merchant = parsed.merchant,
                    cardLast4 = parsed.cardLast4,
                    direction = parsed.direction,
                    sourcePackage = sourcePackage,
                    postedAt = postedAt,
                    capturedAt = now,
                    dedupeHash = CaptureDeduper.hashOf(parsed)
                )
            )
        }

    /** Inserts [tx] and marks the capture added, atomically. Returns the transaction id. */
    suspend fun addAsTransaction(itemId: Long, tx: Transaction): Long = db.withTransaction {
        val txId = db.transactionDao().insert(tx)
        dao.setStatus(itemId, CaptureStatus.ADDED, txId)
        txId
    }

    /** The user saved the capture through the add sheet as [txId] (null = recorded as a loan). */
    suspend fun markAdded(itemId: Long, txId: Long?) = dao.setStatus(itemId, CaptureStatus.ADDED, txId)

    /** Undo of [addAsTransaction]: the transaction goes, the capture is back in the inbox. */
    suspend fun undoAdd(itemId: Long, txId: Long) = db.withTransaction {
        db.transactionDao().deleteByIdsWithTags(listOf(txId))
        dao.setStatus(itemId, CaptureStatus.PENDING, null)
    }

    suspend fun ignore(itemId: Long) = dao.setStatus(itemId, CaptureStatus.IGNORED, null)
    suspend fun restorePending(itemId: Long) = dao.setStatus(itemId, CaptureStatus.PENDING, null)

    suspend fun deleteAll() = dao.deleteAll()

    companion object {
        /** Reviewed rows are kept this long for dedupe, then dropped. */
        const val PRUNE_AFTER_MS: Long = 30L * 24 * 60 * 60 * 1000
    }
}
