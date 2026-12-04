package uz.angrykitten.pulchi.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.domain.model.Wallet

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun getActive(): Flow<List<Wallet>>

    @Query("SELECT * FROM wallets ORDER BY sortOrder ASC, id ASC")
    fun getAll(): Flow<List<Wallet>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: Long): Wallet?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: Wallet): Long

    @Update
    suspend fun update(wallet: Wallet)

    @Update
    suspend fun updateAll(wallets: List<Wallet>)

    @Delete
    suspend fun delete(wallet: Wallet)

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun count(): Int

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: Long)
}
