package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepository @Inject constructor(
    private val walletDao: WalletDao
) {
    fun getActiveWallets(): Flow<List<Wallet>> = walletDao.getActive()
    fun getAllWallets(): Flow<List<Wallet>> = walletDao.getAll()
    suspend fun getWalletById(id: Long): Wallet? = walletDao.getById(id)
    suspend fun insertWallet(wallet: Wallet): Long = walletDao.insert(wallet)
    suspend fun updateWallet(wallet: Wallet) = walletDao.update(wallet)
    suspend fun updateAllWallets(wallets: List<Wallet>) = walletDao.updateAll(wallets)
    suspend fun deleteWallet(wallet: Wallet) = walletDao.delete(wallet)
}
