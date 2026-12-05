package uz.angrykitten.pulchi.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.data.attachments.ReceiptStore
import uz.angrykitten.pulchi.data.attachments.TrashedReceipts
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.SavedSearchDao
import uz.angrykitten.pulchi.data.local.TagDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything an undoable transaction delete removed: the rows (with their ids) and their tag
 * links. Pass it back to [TransactionRepository.restore] to put both back exactly.
 */
data class DeletedTransactions(
    val transactions: List<Transaction>,
    val tagLinks: List<TransactionTag>,
    /** Receipt folders moved to the trash (put back by restore, purged after the Undo window). */
    val receiptTrash: List<TrashedReceipts> = emptyList()
) {
    val isEmpty: Boolean get() = transactions.isEmpty()
}

@Singleton
class TransactionRepository @Inject constructor(
    private val db: AppDatabase,
    private val transactionDao: TransactionDao,
    private val templateDao: TransactionTemplateDao,
    private val savedSearchDao: SavedSearchDao,
    private val tagDao: TagDao,
    /** Receipt photos follow their transaction's deletes (null in tests that don't need files). */
    private val receipts: ReceiptStore? = null
) {
    fun getByMonth(startDate: Long, endDate: Long): Flow<List<Transaction>> =
        transactionDao.getByMonth(startDate, endDate)

    fun getRecent(): Flow<List<Transaction>> = transactionDao.getRecent()
    fun getSince(startDate: Long): Flow<List<Transaction>> = transactionDao.getSince(startDate)
    fun getAll(): Flow<List<Transaction>> = transactionDao.getAll()
    suspend fun getById(id: Long): Transaction? = transactionDao.getById(id)
    suspend fun insert(transaction: Transaction): Long = transactionDao.insert(transaction)
    suspend fun update(transaction: Transaction) = transactionDao.update(transaction)

    /** Deletes the transaction and its tag links (use [deleteUndoable] when offering Undo). */
    suspend fun delete(transaction: Transaction) {
        transactionDao.deleteWithTags(transaction)
        receiptsIo { deleteFor(listOf(transaction.id)) }
    }

    /** Deletes the transactions and their tag links. */
    suspend fun deleteByIds(ids: List<Long>) {
        transactionDao.deleteByIdsWithTags(ids)
        receiptsIo { deleteFor(ids) }
    }

    /** Deletes every transaction and every tag link. */
    suspend fun clearAll() {
        transactionDao.deleteAllWithTags()
        receiptsIo { clearAll() }
    }

    // ---- Split expenses: parts are ordinary transactions sharing splitGroupId (no parent row) ----

    suspend fun getSplitGroup(groupId: String): List<Transaction> = transactionDao.getBySplitGroup(groupId)
    fun observeSplitGroup(groupId: String): Flow<List<Transaction>> = transactionDao.observeSplitGroup(groupId)

    /**
     * Inserts each part of a split expense as its own transaction sharing one [groupId], each with
     * [tagIds]. [parts] are complete transactions (amount/category per part). Returns the new ids.
     */
    suspend fun insertSplitGroup(groupId: String, parts: List<Transaction>, tagIds: List<Long>): List<Long> =
        db.withTransaction {
            parts.map { part ->
                val id = transactionDao.insert(part.copy(id = 0L, splitGroupId = groupId, parentId = null))
                if (tagIds.isNotEmpty()) {
                    tagDao.insertTransactionTags(tagIds.distinct().map { TransactionTag(id, it) })
                }
                id
            }
        }

    /** Deletes every part of a split expense (and their tags); returns what Undo needs. */
    suspend fun deleteSplitGroup(groupId: String): DeletedTransactions = db.withTransaction {
        deleteUndoableInternal(transactionDao.getBySplitGroup(groupId))
    }

    // ---- Undoable deletes ----

    /** Deletes [transaction] with its tag links and returns a snapshot for [restore]. */
    suspend fun deleteUndoable(transaction: Transaction): DeletedTransactions = db.withTransaction {
        deleteUndoableInternal(listOfNotNull(transactionDao.getById(transaction.id) ?: transaction))
    }

    /** Deletes the transactions with ids [ids] (and their tags) and returns a snapshot for [restore]. */
    suspend fun deleteByIdsUndoable(ids: List<Long>): DeletedTransactions = db.withTransaction {
        deleteUndoableInternal(ids.chunked(500).flatMap { transactionDao.getByIds(it) })
    }

    /** Tag links of [transactionIds], to snapshot before a delete the caller performs itself. */
    suspend fun snapshotTags(transactionIds: List<Long>): List<TransactionTag> =
        if (transactionIds.isEmpty()) emptyList()
        else transactionIds.chunked(500).flatMap { tagDao.getLinksForTransactions(it) }

    /** Re-inserts tag links captured by [snapshotTags] (links whose tag is gone are skipped). */
    suspend fun restoreTags(links: List<TransactionTag>) {
        if (links.isEmpty()) return
        db.withTransaction {
            tagDao.insertTransactionTags(links)
            tagDao.deleteOrphanLinks()
        }
    }

    /** Puts back what [deleteUndoable] / [deleteByIdsUndoable] / [deleteSplitGroup] removed. */
    suspend fun restore(deleted: DeletedTransactions) {
        if (deleted.isEmpty) return
        db.withTransaction {
            deleted.transactions.forEach { transactionDao.insert(it) }
            tagDao.insertTransactionTags(deleted.tagLinks)
            tagDao.deleteOrphanLinks()
        }
        if (deleted.receiptTrash.isNotEmpty()) receiptsIo { restoreFromTrash(deleted.receiptTrash) }
    }

    /**
     * Housekeeping for receipt files: drops trash older than the Undo window, stale pending
     * sessions, and folders of transactions deleted outside this repository (e.g. with a wallet).
     */
    suspend fun maintainReceipts() {
        val store = receipts ?: return
        withContext(Dispatchers.IO) {
            store.purgeTrash()
            store.pruneOrphans { id -> transactionDao.getById(id) != null }
            store.refreshIndex()
        }
    }

    private suspend fun receiptsIo(block: ReceiptStore.() -> Unit) {
        val store = receipts ?: return
        withContext(Dispatchers.IO) { runCatching { store.block() } }
    }

    private suspend fun deleteUndoableInternal(txs: List<Transaction>): DeletedTransactions {
        if (txs.isEmpty()) return DeletedTransactions(emptyList(), emptyList())
        val ids = txs.map { it.id }
        val links = snapshotTags(ids)
        transactionDao.deleteByIdsWithTags(ids)
        // Files are kept in the trash so Undo can bring them back.
        val trash = receipts?.let { store -> withContext(Dispatchers.IO) { runCatching { store.trash(ids) }.getOrDefault(emptyList()) } }
        return DeletedTransactions(txs, links, trash.orEmpty())
    }

    fun getAllTemplates(): Flow<List<TransactionTemplate>> = templateDao.getAll()
    suspend fun insertTemplate(template: TransactionTemplate): Long = templateDao.insert(template)
    suspend fun deleteTemplate(template: TransactionTemplate) = templateDao.delete(template)

    fun getSavedSearches(): Flow<List<SavedSearch>> = savedSearchDao.getAll()
    suspend fun saveSearch(search: SavedSearch): Long = savedSearchDao.insert(search)
    suspend fun deleteSavedSearch(search: SavedSearch) = savedSearchDao.delete(search)
}
