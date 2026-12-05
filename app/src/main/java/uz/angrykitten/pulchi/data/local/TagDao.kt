package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.TransactionTag

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAll(): Flow<List<Tag>>

    @Query("SELECT t.* FROM tags t INNER JOIN transaction_tags tt ON t.id = tt.tagId WHERE tt.transactionId = :transactionId")
    fun getTagsForTransaction(transactionId: Long): Flow<List<Tag>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: Tag): Long

    @Delete
    suspend fun deleteTagRow(tag: Tag)

    @Query("DELETE FROM transaction_tags WHERE tagId = :tagId")
    suspend fun deleteLinksForTag(tagId: Long)

    /** Deletes the tag and every link to it. */
    @Transaction
    suspend fun deleteTag(tag: Tag) {
        deleteLinksForTag(tag.id)
        deleteTagRow(tag)
    }

    @Query("SELECT * FROM tags ORDER BY id ASC")
    suspend fun getAllOnce(): List<Tag>

    @Query("SELECT tagId FROM transaction_tags WHERE transactionId = :transactionId ORDER BY tagId ASC")
    suspend fun getTagIdsForTransaction(transactionId: Long): List<Long>

    @Query("SELECT * FROM transaction_tags WHERE transactionId IN (:transactionIds)")
    suspend fun getLinksForTransactions(transactionIds: List<Long>): List<TransactionTag>

    @Query("SELECT * FROM transaction_tags ORDER BY transactionId ASC, tagId ASC")
    suspend fun getAllTransactionTags(): List<TransactionTag>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionTags(links: List<TransactionTag>)

    /** Removes links whose transaction or tag no longer exists. */
    @Query(
        "DELETE FROM transaction_tags WHERE transactionId NOT IN (SELECT id FROM transactions) " +
            "OR tagId NOT IN (SELECT id FROM tags)"
    )
    suspend fun deleteOrphanLinks()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionTag(tt: TransactionTag)

    @Query("DELETE FROM transaction_tags WHERE transactionId = :transactionId")
    suspend fun deleteTagsForTransaction(transactionId: Long)
}
