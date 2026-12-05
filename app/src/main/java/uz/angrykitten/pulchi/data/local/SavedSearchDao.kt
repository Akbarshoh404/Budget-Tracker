package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.SavedSearch

@Dao
interface SavedSearchDao {
    @Query("SELECT * FROM saved_searches ORDER BY createdAt DESC LIMIT 12")
    fun getAll(): Flow<List<SavedSearch>>

    @Query("SELECT * FROM saved_searches ORDER BY id ASC")
    suspend fun getAllOnce(): List<SavedSearch>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(search: SavedSearch): Long

    @Delete
    suspend fun delete(search: SavedSearch)
}
