package uz.angrykitten.pulchi.domain.usecase

import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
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
        debts: List<Debt>
    ): NetWorthResult {
        val walletAssets = wallets.filter { !it.isArchived }.sumOf { wallet ->
            val walletTxs = transactions.filter { it.walletId == wallet.id || it.transferTargetWalletId == wallet.id }
            var balance = wallet.startingBalanceMinor
            walletTxs.forEach { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> if (tx.walletId == wallet.id) balance += tx.amountMinor
                    TransactionType.EXPENSE -> if (tx.walletId == wallet.id) balance -= tx.amountMinor
                    TransactionType.TRANSFER -> {
                        if (tx.walletId == wallet.id) balance -= (tx.amountMinor + tx.transferFeeMinor)
                        if (tx.transferTargetWalletId == wallet.id) balance += tx.amountMinor
                    }
                }
            }
            (balance * wallet.exchangeRateToBase).roundToLong()
        }

        val goalsSaved = savingsGoals.sumOf { it.savedAmountMinor }
        val owedToMe = debts.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.remainingAmountMinor }
        val iOwe = debts.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.remainingAmountMinor }

        val totalAssets = walletAssets + goalsSaved + owedToMe
        return NetWorthResult(
            netWorthBaseMinor = totalAssets - iOwe,
            totalAssetsMinor = totalAssets,
            totalLiabilitiesMinor = iOwe
        )
    }
}
