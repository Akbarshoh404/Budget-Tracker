package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject
import kotlin.math.roundToLong

data class NetWorthResult(
    val netWorthBaseMinor: Long,
    val totalAssetsMinor: Long,
    val totalLiabilitiesMinor: Long
)

class CalculateNetWorthUseCase @Inject constructor() {
    operator fun invoke(
        wallets: List<Wallet>,
        transactions: List<Transaction>,
        savingsGoals: List<SavingsGoal>,
        debts: List<Debt>,
        /** Pass the live snapshot so wallet balances use the correct rates; null = legacy math. */
        fx: CurrencySnapshot? = null
    ): NetWorthResult {
        val walletAssets = wallets.filter { !it.isArchived }.sumOf { wallet ->
            if (fx != null) {
                // Balance in the wallet's own currency (cross-currency transfer credits
                // converted), then into the base currency via the shared snapshot.
                fx.walletBalanceBaseMinor(wallet, transactions)
            } else {
                val balance = CurrencySnapshot.walletBalanceMinor(wallet, transactions, null)
                (balance * wallet.exchangeRateToBase).roundToLong()
            }
        }

        // Goals linked to a wallet ARE that wallet's balance — already counted above.
        val goalsSaved = if (fx != null) {
            savingsGoals.filter { !fx.isGoalLinked(it) }
                .sumOf { fx.goalSavedBaseMinor(it, transactions) }
        } else {
            savingsGoals.filter { it.linkedWalletId == null }.sumOf { it.savedAmountMinor }
        }
        fun debtBase(d: Debt): Long = fx?.debtRemainingBaseMinor(d) ?: d.remainingAmountMinor
        val owedToMe = debts.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf(::debtBase)
        val iOwe = debts.filter { it.direction == DebtDirection.I_OWE }.sumOf(::debtBase)

        val totalAssets = walletAssets + goalsSaved + owedToMe
        return NetWorthResult(
            netWorthBaseMinor = totalAssets - iOwe,
            totalAssetsMinor = totalAssets,
            totalLiabilitiesMinor = iOwe
        )
    }
}
