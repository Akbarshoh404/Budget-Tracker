package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.SavedSearchDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.domain.model.SavedSearch
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionTemplate
import uz.angrykitten.pulchi.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val templateDao: TransactionTemplateDao,
    private val savedSearchDao: SavedSearchDao
) {
    fun getByMonth(startDate: Long, endDate: Long): Flow<List<Transaction>> =
        transactionDao.getByMonth(startDate, endDate)

    fun getByMonthAndType(startDate: Long, endDate: Long, type: TransactionType): Flow<List<Transaction>> =
        transactionDao.getByMonthAndType(startDate, endDate, type.name)

    fun getRecent(): Flow<List<Transaction>> = transactionDao.getRecent()
    fun getSince(startDate: Long): Flow<List<Transaction>> = transactionDao.getSince(startDate)
    fun getAll(): Flow<List<Transaction>> = transactionDao.getAll()
    suspend fun getById(id: Long): Transaction? = transactionDao.getById(id)
    suspend fun insert(transaction: Transaction): Long = transactionDao.insert(transaction)
    suspend fun update(transaction: Transaction) = transactionDao.update(transaction)
    suspend fun delete(transaction: Transaction) = transactionDao.delete(transaction)
    suspend fun deleteByIds(ids: List<Long>) = transactionDao.deleteByIds(ids)
    suspend fun clearAll() = transactionDao.deleteAll()
    fun search(query: String): Flow<List<Transaction>> = transactionDao.search(query)

    fun getAllTemplates(): Flow<List<TransactionTemplate>> = templateDao.getAll()
    suspend fun insertTemplate(template: TransactionTemplate): Long = templateDao.insert(template)
    suspend fun deleteTemplate(template: TransactionTemplate) = templateDao.delete(template)

    fun getSavedSearches(): Flow<List<SavedSearch>> = savedSearchDao.getAll()
    suspend fun saveSearch(search: SavedSearch): Long = savedSearchDao.insert(search)
    suspend fun deleteSavedSearch(search: SavedSearch) = savedSearchDao.delete(search)
    suspend fun clearSavedSearches() = savedSearchDao.clearAll()
}
