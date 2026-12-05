package uz.angrykitten.pulchi.data.local

import uz.angrykitten.pulchi.domain.model.TransactionType

/**
 * SQL aggregate rows over `transactions`. Amounts stay in the WALLET's currency — grouping by
 * walletId keeps conversion correct: convert each group once with [uz.angrykitten.pulchi.data.fx.CurrencySnapshot]
 * (`toBaseMinor(totalMinor, walletId)`) instead of loading and converting every row.
 */
data class WalletTypeSum(
    val walletId: Long?,
    val type: TransactionType,
    /** Sum of amountMinor (wallet currency). */
    val totalMinor: Long,
    /** Sum of transferFeeMinor (wallet currency; only meaningful for TRANSFER). */
    val feeMinor: Long,
    val count: Int
)

/** [WalletTypeSum] split into numbered date buckets (see `TransactionDao.observeBucketSums`). */
data class BucketWalletTypeSum(
    val bucket: Int,
    val walletId: Long?,
    val type: TransactionType,
    val totalMinor: Long
)

/**
 * One row of `TransactionDao.observeBalanceRows`: kind 0 = per (walletId, type) sums
 * ([a] = amount, [b] = fee); kind 1 = transfer credits per (walletId → targetWalletId)
 * ([a] = stored target amounts, [b] = legacy source amounts with no stored target amount).
 */
data class BalanceAggregateRow(
    val kind: Int,
    val walletId: Long?,
    val targetWalletId: Long?,
    val type: TransactionType,
    val a: Long,
    val b: Long
)

/** Transfer credits from [sourceWalletId] into one target wallet. */
data class TransferCreditSum(
    val sourceWalletId: Long?,
    /** Σ transferTargetAmountMinor (already in the TARGET wallet's currency). */
    val storedCreditMinor: Long,
    /** Σ amountMinor of legacy rows without a stored target amount (SOURCE wallet's currency). */
    val legacySourceMinor: Long
)

/**
 * Everything wallet balances need, aggregated in SQL: O(groups) instead of O(wallets × transactions).
 * Feed to `CurrencySnapshot.walletBalanceMinor(wallet, inputs)`.
 */
class WalletBalanceInputs(
    /** (walletId, type) → sums, for non-null wallets. */
    val sums: Map<Long, Map<TransactionType, WalletTypeSum>>,
    /** targetWalletId → credits grouped by source wallet. */
    val creditsInto: Map<Long, List<TransferCreditSum>>
) {
    companion object {
        val EMPTY = WalletBalanceInputs(emptyMap(), emptyMap())

        fun from(rows: List<BalanceAggregateRow>): WalletBalanceInputs {
            val sums = HashMap<Long, HashMap<TransactionType, WalletTypeSum>>()
            val credits = HashMap<Long, MutableList<TransferCreditSum>>()
            for (r in rows) {
                if (r.kind == 0) {
                    val w = r.walletId ?: continue
                    sums.getOrPut(w) { HashMap() }[r.type] = WalletTypeSum(w, r.type, r.a, r.b, 0)
                } else {
                    val t = r.targetWalletId ?: continue
                    credits.getOrPut(t) { ArrayList() } += TransferCreditSum(r.walletId, r.a, r.b)
                }
            }
            return WalletBalanceInputs(sums, credits)
        }
    }
}
