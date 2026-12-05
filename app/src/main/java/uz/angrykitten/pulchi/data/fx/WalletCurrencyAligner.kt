package uz.angrykitten.pulchi.data.fx

import androidx.core.content.edit
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps EMPTY wallets in the user's base currency, so a UZS user doesn't end up logging
 * into the "$" Cash wallet that [uz.angrykitten.pulchi.data.local.DefaultData] seeds before
 * onboarding. A wallet is only ever touched when it has no transactions (as source or transfer
 * target) and a zero starting balance — wallets with history are never silently re-currencied.
 */
@Singleton
class WalletCurrencyAligner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val prefs: UserPreferences
) {
    private val flags by lazy { context.getSharedPreferences(FLAGS_FILE, Context.MODE_PRIVATE) }

    /**
     * One-time startup fix for existing installs: every empty wallet whose currency differs
     * from the base (and has no manual rate) is aligned to base. Waits for the first wallet to
     * exist, so it also catches the default wallet inserted asynchronously on DB creation.
     */
    suspend fun runStartupFixOnce() {
        if (flags.getBoolean(KEY_STARTUP_FIX, false)) return
        runCatching {
            walletDao.getAll().first { it.isNotEmpty() }
            val base = prefs.currencySymbol.first()
            val manual = prefs.fxManualWalletIds.first()
            align(base) { w -> w.currency != base && w.id !in manual }
            flags.edit { putBoolean(KEY_STARTUP_FIX, true) }
        }
    }

    /**
     * Base currency changed (onboarding or Settings): empty wallets that were simply following
     * the old base move to the new one. Deliberately foreign wallets (≠ old base) are left alone.
     */
    suspend fun onBaseCurrencyChanged(previousBase: String?, newBase: String) {
        runCatching {
            align(newBase) { w -> w.currency != newBase && (previousBase == null || w.currency == previousBase) }
        }
    }

    private suspend fun align(base: String, eligible: (Wallet) -> Boolean) {
        val wallets = walletDao.getAll().first()
        val txs = transactionDao.getAll().first()
        val changed = walletsToAlign(wallets, txs, base, eligible)
        if (changed.isNotEmpty()) walletDao.updateAll(changed)
    }

    companion object {
        private const val FLAGS_FILE = "pulchi_fx_fixes"
        private const val KEY_STARTUP_FIX = "align_empty_wallets_v1"

        /** Pure selection logic (unit-tested): empty, eligible wallets re-currencied to [base]. */
        fun walletsToAlign(
            wallets: List<Wallet>,
            txs: List<Transaction>,
            base: String,
            eligible: (Wallet) -> Boolean
        ): List<Wallet> {
            val used = HashSet<Long>()
            txs.forEach { tx ->
                tx.walletId?.let(used::add)
                tx.transferTargetWalletId?.let(used::add)
            }
            return wallets
                .filter { it.startingBalanceMinor == 0L && it.id !in used && eligible(it) }
                .map { it.copy(currency = base, exchangeRateToBase = 1.0) }
        }
    }
}
