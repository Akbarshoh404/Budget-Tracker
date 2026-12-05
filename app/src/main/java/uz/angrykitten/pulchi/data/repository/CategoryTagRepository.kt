package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.CategoryDao
import uz.angrykitten.pulchi.data.local.CategoryGroupDao
import uz.angrykitten.pulchi.data.local.TagDao
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.CategoryGroup
import uz.angrykitten.pulchi.domain.model.Tag
import uz.angrykitten.pulchi.domain.model.TransactionTag
import uz.angrykitten.pulchi.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryTagRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val categoryGroupDao: CategoryGroupDao,
    private val tagDao: TagDao
) {
    fun getAllCategories(): Flow<List<Category>> = categoryDao.getAll()
    fun getCategoriesByType(type: TransactionType): Flow<List<Category>> = categoryDao.getByType(type.name)
    suspend fun getCategoryById(id: Long): Category? = categoryDao.getById(id)
    suspend fun insertCategory(category: Category): Long = categoryDao.insert(category)
    suspend fun updateCategory(category: Category) = categoryDao.update(category)
    suspend fun deleteCategory(category: Category) {
        categoryDao.delete(category)
        tagDao.deleteOrphanLinks()
    }

    /** How many records point at a category (shown before deleting it). */
    suspend fun getCategoryUsage(categoryId: Long): CategoryUsage = CategoryUsage(
        transactions = categoryDao.countTransactions(categoryId),
        budgets = categoryDao.countBudgetLimits(categoryId),
        recurring = categoryDao.countRecurring(categoryId),
        templates = categoryDao.countTemplates(categoryId)
    )

    /** Same-type "Other" category other than [excludeId], if one exists. */
    suspend fun findOtherCategory(type: TransactionType, excludeId: Long): Category? =
        categoryDao.findOther(type.name, excludeId)

    /**
     * Deletes [category] without orphaning anything: its transactions, recurring rules and
     * templates move to [targetId] (or to the same-type "Other" category, created if missing).
     * Its budget moves too when the target has none; otherwise it is removed.
     */
    suspend fun deleteCategoryReassigning(category: Category, targetId: Long?) {
        val target = targetId
            ?.takeIf { it != category.id }
            ?.let { categoryDao.getById(it) }
            ?.takeIf { it.type == category.type }
            ?: findOtherCategory(category.type, category.id)
            ?: run {
                val usage = getCategoryUsage(category.id)
                if (usage.isUnused) null else {
                    val other = Category(
                        name = "Other",
                        icon = "category",
                        iconKey = if (category.type == TransactionType.INCOME) "payments" else "category",
                        colorHex = if (category.type == TransactionType.INCOME) "#1DB87E" else "#9CA3AF",
                        type = category.type,
                        isDefault = true
                    )
                    val newId = categoryDao.insert(other)
                    categoryDao.getById(newId)
                }
            }
        if (target == null) {
            // Nothing references it; still clear a stray budget row before deleting.
            categoryDao.deleteBudgetLimits(category.id)
            categoryDao.deleteById(category.id)
        } else {
            categoryDao.deleteAndReassign(category.id, target.id)
        }
        tagDao.deleteOrphanLinks()
    }

    fun getAllGroups(): Flow<List<CategoryGroup>> = categoryGroupDao.getAll()
    suspend fun insertGroup(group: CategoryGroup): Long = categoryGroupDao.insert(group)
    suspend fun deleteGroup(group: CategoryGroup) = categoryGroupDao.delete(group)

    fun getAllTags(): Flow<List<Tag>> = tagDao.getAll()
    fun getTagsForTransaction(transactionId: Long): Flow<List<Tag>> = tagDao.getTagsForTransaction(transactionId)
    suspend fun getTagIdsForTransaction(transactionId: Long): List<Long> = tagDao.getTagIdsForTransaction(transactionId)
    suspend fun insertTag(tag: Tag): Long = tagDao.insertTag(tag)
    /** Deletes the tag and its links to transactions. */
    suspend fun deleteTag(tag: Tag) = tagDao.deleteTag(tag)
    suspend fun setTagsForTransaction(transactionId: Long, tagIds: List<Long>) {
        tagDao.deleteTagsForTransaction(transactionId)
        tagIds.forEach { tagId ->
            tagDao.insertTransactionTag(TransactionTag(transactionId = transactionId, tagId = tagId))
        }
    }
}

data class CategoryUsage(
    val transactions: Int = 0,
    val budgets: Int = 0,
    val recurring: Int = 0,
    val templates: Int = 0
) {
    val isUnused: Boolean get() = transactions == 0 && budgets == 0 && recurring == 0 && templates == 0
}
