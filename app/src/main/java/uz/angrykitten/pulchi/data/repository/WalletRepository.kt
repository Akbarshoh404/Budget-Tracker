package uz.angrykitten.pulchi.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton

/** How much data points at a wallet (shown before deleting it). */
data class WalletUsage(
    val transactions: Int = 0,
    val recurring: Int = 0,
    val templates: Int = 0
) {
    val isEmpty: Boolean get() = transactions == 0 && recurring == 0 && templates == 0
}

@Singleton
class WalletRepository @Inject constructor(
    private val db: AppDatabase,
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val recurringDao: RecurringTransactionDao,
    private val templateDao: TransactionTemplateDao
) {
    fun getActiveWallets(): Flow<List<Wallet>> = walletDao.getActive()
    fun getAllWallets(): Flow<List<Wallet>> = walletDao.getAll()
    suspend fun getWalletById(id: Long): Wallet? = walletDao.getById(id)
    suspend fun insertWallet(wallet: Wallet): Long = walletDao.insert(wallet)
    suspend fun updateWallet(wallet: Wallet) = walletDao.update(wallet)
    suspend fun updateAllWallets(wallets: List<Wallet>) = walletDao.updateAll(wallets)
    suspend fun deleteWallet(wallet: Wallet) = walletDao.delete(wallet)

    suspend fun walletUsage(walletId: Long): WalletUsage = WalletUsage(
        transactions = transactionDao.countForWallet(walletId),
        recurring = recurringDao.countForWallet(walletId),
        templates = templateDao.countForWallet(walletId)
    )

    /**
     * Deletes the wallet and everything that points at it, atomically.
     *
     * With [moveToWalletId] its transactions (as source and as transfer target), recurring rules and
     * templates are re-pointed to that wallet; transfers that thereby become wallet→same-wallet are
     * dropped. Without it, its transactions (incl. transfers into it) and recurring rules are deleted,
     * and templates just forget the wallet (they fall back to the default wallet when used).
     *
     * Refuses to delete the last remaining wallet. Returns false when nothing was deleted.
     */
    suspend fun deleteWalletWithData(walletId: Long, moveToWalletId: Long?): Boolean = db.withTransaction {
        if (walletDao.count() <= 1) return@withTransaction false
        walletDao.getById(walletId) ?: return@withTransaction false
        val target = moveToWalletId?.takeIf { it != walletId }?.let { walletDao.getById(it) }
        if (target != null) {
            transactionDao.moveSourceWallet(walletId, target.id)
            transactionDao.moveTransferTargetWallet(walletId, target.id)
            transactionDao.deleteSelfTransferTags(target.id)
            transactionDao.deleteSelfTransfers(target.id)
            recurringDao.moveWallet(walletId, target.id)
            templateDao.moveWallet(walletId, target.id)
        } else {
            transactionDao.deleteTagsForWallet(walletId)
            transactionDao.deleteForWallet(walletId)
            recurringDao.deleteForWallet(walletId)
            templateDao.moveWallet(walletId, null)
        }
        walletDao.deleteById(walletId)
        true
    }
}
