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
    suspend fun deleteCategory(category: Category) = categoryDao.delete(category)

    fun getAllGroups(): Flow<List<CategoryGroup>> = categoryGroupDao.getAll()
    suspend fun insertGroup(group: CategoryGroup): Long = categoryGroupDao.insert(group)
    suspend fun updateGroup(group: CategoryGroup) = categoryGroupDao.update(group)
    suspend fun deleteGroup(group: CategoryGroup) = categoryGroupDao.delete(group)

    fun getAllTags(): Flow<List<Tag>> = tagDao.getAll()
    fun getTagsForTransaction(transactionId: Long): Flow<List<Tag>> = tagDao.getTagsForTransaction(transactionId)
    suspend fun insertTag(tag: Tag): Long = tagDao.insertTag(tag)
    suspend fun deleteTag(tag: Tag) = tagDao.deleteTag(tag)
    suspend fun setTagsForTransaction(transactionId: Long, tagIds: List<Long>) {
        tagDao.deleteTagsForTransaction(transactionId)
        tagIds.forEach { tagId ->
            tagDao.insertTransactionTag(TransactionTag(transactionId = transactionId, tagId = tagId))
        }
    }
}
