package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.CategoryGroup

@Dao
interface CategoryGroupDao {
    @Query("SELECT * FROM category_groups ORDER BY sortOrder ASC, name ASC")
    fun getAll(): Flow<List<CategoryGroup>>

    @Query("SELECT * FROM category_groups ORDER BY id ASC")
    suspend fun getAllOnce(): List<CategoryGroup>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(group: CategoryGroup): Long

    @Update
    suspend fun update(group: CategoryGroup)

    @Delete
    suspend fun delete(group: CategoryGroup)
}
