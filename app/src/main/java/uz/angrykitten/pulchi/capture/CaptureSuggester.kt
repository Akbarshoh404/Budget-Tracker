package uz.angrykitten.pulchi.capture

import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.transactions.entry.CategoryRanker
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemory
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemoryBuilder

/** Why a wallet was suggested (the UI says "card •1234" when it came from the mapping). */
enum class WalletReason { CARD, PAYEE, LAST_USED, CURRENCY, FIRST, NONE }

/** What the inbox proposes for a captured payment. */
data class CaptureSuggestion(
    val type: TransactionType,
    val categoryId: Long?,
    val walletId: Long?,
    val walletReason: WalletReason,
    val payee: String
)

/**
 * Turns a captured payment into a transaction proposal, reusing the add sheet's payee memory and
 * category ranker. Pure: unit-tested without Android.
 */
object CaptureSuggester {

    fun suggest(
        item: CapturedPayment,
        categories: List<Category>,
        wallets: List<Wallet>,
        memories: List<PayeeMemory>,
        cardWallets: Map<String, Long>,
        lastWalletByType: Map<TransactionType, Long?>,
        categoryUsage: Map<Long, Int> = emptyMap()
    ): CaptureSuggestion {
        val type = if (item.direction == CaptureDirection.CREDIT) TransactionType.INCOME else TransactionType.EXPENSE
        val payee = item.merchant.trim()
        val active = wallets.filter { !it.isArchived }

        val category = CategoryRanker.suggest(payee, type, categories, memories, payee)
            ?: CategoryRanker.order(categories, type, categoryUsage).let { ordered ->
                // No confident guess: "Other" when the user has it, else the most used.
                ordered.firstOrNull { it.iconKey == "category" || it.iconKey == "payments" || it.name.equals("Other", true) }
                    ?: ordered.firstOrNull()
            }?.id

        val memory = PayeeMemoryBuilder.exact(memories, payee, type)
        fun live(id: Long?): Long? = id?.takeIf { wid -> active.any { it.id == wid } }

        val (walletId, reason) = live(item.cardLast4?.let { cardWallets[it] })?.let { it to WalletReason.CARD }
            ?: live(memory?.walletId)?.let { it to WalletReason.PAYEE }
            ?: live(lastWalletByType[type])?.let { it to WalletReason.LAST_USED }
            ?: active.firstOrNull { it.currency == item.currency }?.let { it.id to WalletReason.CURRENCY }
            ?: active.firstOrNull()?.let { it.id to WalletReason.FIRST }
            ?: (null to WalletReason.NONE)

        return CaptureSuggestion(type, category, walletId, reason, payee)
    }

    /**
     * The transaction to insert: stored in the wallet's currency; when the capture is in another
     * currency the typed amount is kept as original amount / currency (like the add sheet does).
     * [convert] = (minor, from, to) → minor.
     */
    fun toTransaction(
        item: CapturedPayment,
        suggestion: CaptureSuggestion,
        walletCurrency: String?,
        fallbackCategoryId: Long,
        convert: (Long, String, String) -> Long
    ): Transaction {
        val target = walletCurrency ?: item.currency
        val same = target == item.currency
        return Transaction(
            amountMinor = if (same) item.amountMinor else convert(item.amountMinor, item.currency, target),
            type = suggestion.type,
            categoryId = suggestion.categoryId ?: fallbackCategoryId,
            payee = suggestion.payee,
            date = item.postedAt,
            walletId = suggestion.walletId,
            originalAmountMinor = if (same) null else item.amountMinor,
            originalCurrency = if (same) null else item.currency
        )
    }
}
