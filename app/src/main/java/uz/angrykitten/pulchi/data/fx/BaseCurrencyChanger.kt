package uz.angrykitten.pulchi.data.fx

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.LegacyCurrencyFiller
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Switches the user's base currency without changing what their data is worth.
 *
 * In ONE Room transaction, using the table rate `rate(old, new)`:
 *  - budget limits (stored in the base currency, no currency column) are converted;
 *  - debts / savings goals / loan events still marked NULL (= "base") are stamped with the OLD
 *    base. Rows that carry a currency are already exact in that currency and are NOT converted
 *    (a 1,000,000 UZS loan stays 1,000,000 UZS; totals convert it at today's rate);
 *  - wallet rates to base are rescaled: wallets in the new base get 1.0, wallets in the old base
 *    get rate(old, new), other wallets with a meaningful rate (manual or auto) are multiplied by
 *    rate(old, new). Auto wallets are refined afterwards by ExchangeRateRepository.syncWalletRates.
 * Then the preference is updated (which also lets WalletCurrencyAligner move empty wallets).
 *
 * Transactions, recurring rules and templates are in their wallet's currency and never change.
 */
@Singleton
class BaseCurrencyChanger @Inject constructor(
    private val db: AppDatabase,
    private val prefs: UserPreferences,
    private val rates: FxRateSource
) {
    /** Returns false when [newSymbol] already is the base currency (nothing done). */
    suspend fun change(newSymbol: String): Boolean {
        val old = prefs.currencySymbol.first()
        if (old == newSymbol) return false
        val rate = rates.rate(old, newSymbol)
        convertData(db, old, newSymbol, rate)
        // [nav] The overall monthly budget is a base-currency amount too: keep its value.
        val overall = prefs.overallBudgetMinor.first()
        val r = rate?.takeIf { it > 0.0 && !it.isNaN() && !it.isInfinite() }
        if (overall > 0L && r != null) prefs.setOverallBudgetMinor((overall * r).roundToLong())
        prefs.setCurrencySymbol(newSymbol)
        return true
    }

    companion object {
        /**
         * The database half of [change] (unit-tested). [rate] = new units per old unit; null (an
         * unknown currency) leaves amounts and rates untouched but still stamps legacy rows.
         */
        suspend fun convertData(db: AppDatabase, oldBase: String, newBase: String, rate: Double?) {
            db.withTransaction {
                LegacyCurrencyFiller.fillInTransaction(db, oldBase)
                val r = rate?.takeIf { it > 0.0 && !it.isNaN() && !it.isInfinite() } ?: return@withTransaction

                val limits = db.budgetLimitDao().getAllOnce()
                if (limits.isNotEmpty()) {
                    db.budgetLimitDao().updateAll(
                        limits.map { it.copy(monthlyLimitMinor = (it.monthlyLimitMinor * r).roundToLong()) }
                    )
                }

                val wallets = db.walletDao().getAllOnce().mapNotNull { w ->
                    val target = when {
                        w.currency == newBase -> 1.0
                        w.currency == oldBase -> r
                        w.exchangeRateToBase > 0.0 && w.exchangeRateToBase != 1.0 -> w.exchangeRateToBase * r
                        else -> return@mapNotNull null // "use the table" marker; nothing to rescale
                    }
                    if (abs(target - w.exchangeRateToBase) < 1e-12) null else w.copy(exchangeRateToBase = target)
                }
                if (wallets.isNotEmpty()) db.walletDao().updateAll(wallets)
            }
        }
    }
}
