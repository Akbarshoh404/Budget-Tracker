package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Category

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    fun getAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY isDefault DESC, name ASC")
    fun getByType(type: String): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): Category?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: Category): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<Category>)

    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    // ---- Usage + safe delete (reassigns every reference so nothing is orphaned) ----

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countTransactions(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM budget_limits WHERE categoryId = :categoryId")
    suspend fun countBudgetLimits(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE categoryId = :categoryId")
    suspend fun countRecurring(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM transaction_templates WHERE categoryId = :categoryId")
    suspend fun countTemplates(categoryId: Long): Int

    /** Same-type "Other" category (built-in or user-made), excluding [excludeId]. */
    @Query(
        "SELECT * FROM categories WHERE type = :type AND LOWER(TRIM(name)) = 'other' AND id != :excludeId " +
            "ORDER BY isDefault DESC, id ASC LIMIT 1"
    )
    suspend fun findOther(type: String, excludeId: Long): Category?

    @Query("UPDATE transactions SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveTransactions(fromId: Long, toId: Long)

    @Query("UPDATE recurring_transactions SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveRecurring(fromId: Long, toId: Long)

    @Query("UPDATE transaction_templates SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveTemplates(fromId: Long, toId: Long)

    /** Moves the budget only when the target has none of its own (limits are keyed by category). */
    @Query(
        "UPDATE budget_limits SET categoryId = :toId WHERE categoryId = :fromId " +
            "AND NOT EXISTS (SELECT 1 FROM budget_limits WHERE categoryId = :toId)"
    )
    suspend fun moveBudgetLimitIfFree(fromId: Long, toId: Long)

    @Query("DELETE FROM budget_limits WHERE categoryId = :categoryId")
    suspend fun deleteBudgetLimits(categoryId: Long)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteById(categoryId: Long)

    /**
     * Deletes [fromId] after pointing its transactions, recurring rules and templates at [toId].
     * The budget limit moves when [toId] has none, otherwise it is dropped. All-or-nothing.
     */
    @Transaction
    suspend fun deleteAndReassign(fromId: Long, toId: Long) {
        moveTransactions(fromId, toId)
        moveRecurring(fromId, toId)
        moveTemplates(fromId, toId)
        moveBudgetLimitIfFree(fromId, toId)
        deleteBudgetLimits(fromId)
        deleteById(fromId)
    }
}
