package uz.angrykitten.pulchi.data.export

import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import java.io.OutputStream

enum class ExportFormat(val extension: String, val mimeType: String) {
    CSV("csv", "text/csv"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
}

/** One spreadsheet row. Amounts are minor units (×100), always positive; [type] says the sign. */
data class ExportRow(
    val dateMs: Long,
    val type: String,
    val amountMinor: Long,
    val currency: String,
    val amountBaseMinor: Long,
    val category: String,
    val name: String,
    val note: String,
    val wallet: String,
    val tags: String
)

/** Localized column titles, in column order: date, type, amount, currency, amount in base, category, name, note, wallet, tags. */
data class ExportHeaders(
    val date: String = "Date",
    val type: String = "Type",
    val amount: String = "Amount",
    val currency: String = "Currency",
    val amountBase: String = "Amount in base",
    val category: String = "Category",
    val name: String = "Name",
    val note: String = "Note",
    val wallet: String = "Wallet",
    val tags: String = "Tags"
) {
    fun asList() = listOf(date, type, amount, currency, amountBase, category, name, note, wallet, tags)
}

/** Localized type labels. */
data class ExportTypeLabels(
    val expense: String = "Expense",
    val income: String = "Income",
    val transfer: String = "Transfer"
)

/** Which transactions to export: inclusive [fromMs]..[toMs] (null = open) and an optional wallet. */
data class ExportFilter(val fromMs: Long? = null, val toMs: Long? = null, val walletId: Long? = null) {
    fun matches(tx: Transaction): Boolean {
        if (fromMs != null && tx.date < fromMs) return false
        if (toMs != null && tx.date > toMs) return false
        if (walletId != null && tx.walletId != walletId && tx.transferTargetWalletId != walletId) return false
        return true
    }
}

object ExportRowBuilder {

    /**
     * Rows sorted by date (oldest first). [categoryName] resolves a category id to its display
     * name; [tagsByTx] maps a transaction id to its tag names.
     */
    fun build(
        transactions: List<Transaction>,
        filter: ExportFilter,
        fx: CurrencySnapshot,
        walletsById: Map<Long, Wallet>,
        categoryName: (Long) -> String,
        tagsByTx: Map<Long, List<String>>,
        labels: ExportTypeLabels = ExportTypeLabels()
    ): List<ExportRow> = transactions
        .filter(filter::matches)
        .sortedWith(compareBy({ it.date }, { it.id }))
        .map { tx ->
            val type = when (tx.type) {
                TransactionType.EXPENSE -> labels.expense
                TransactionType.INCOME -> labels.income
                TransactionType.TRANSFER -> labels.transfer
            }
            val name = if (tx.type == TransactionType.TRANSFER) {
                tx.transferTargetWalletId?.let { walletsById[it]?.name }?.let { "→ $it" } ?: tx.payee
            } else tx.payee
            ExportRow(
                dateMs = tx.date,
                type = type,
                amountMinor = kotlin.math.abs(tx.amountMinor),
                currency = fx.currencyOf(tx.walletId),
                amountBaseMinor = kotlin.math.abs(fx.baseMinor(tx)),
                category = if (tx.type == TransactionType.TRANSFER) "" else categoryName(tx.categoryId),
                name = name,
                note = tx.note,
                wallet = tx.walletId?.let { walletsById[it]?.name }.orEmpty(),
                tags = tagsByTx[tx.id].orEmpty().joinToString(", ")
            )
        }
}

interface TransactionWriter {
    fun write(rows: List<ExportRow>, headers: ExportHeaders, baseCurrency: String, out: OutputStream)
}

/** "123456" minor → "1234.56" (or with a decimal comma). No grouping: spreadsheets parse it as a number. */
internal fun minorToPlain(minor: Long, decimalSeparator: Char = '.'): String {
    val neg = minor < 0
    val abs = kotlin.math.abs(minor)
    val s = "${abs / 100}$decimalSeparator${(abs % 100).toString().padStart(2, '0')}"
    return if (neg) "-$s" else s
}
