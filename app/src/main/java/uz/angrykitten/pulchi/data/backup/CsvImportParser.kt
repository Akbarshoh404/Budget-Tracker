package uz.angrykitten.pulchi.data.backup

import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

data class CsvTable(
    val headers: List<String>,
    val rows: List<List<String>>
)

data class CsvColumnMapping(
    val dateCol: Int = 0,
    val amountCol: Int = 1,
    val noteCol: Int? = null,
    val typeCol: Int? = null,
    val categoryCol: Int? = null
)

data class CsvImportResult(
    val transactions: List<Transaction>,
    val skippedRows: Int
)

object CsvImportParser {

    fun parse(csvText: String): CsvTable {
        val lines = csvText.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return CsvTable(emptyList(), emptyList())
        val headers = parseCsvLine(lines.first())
        val rows = lines.drop(1).map { parseCsvLine(it) }
        return CsvTable(headers, rows)
    }

    fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return out
    }

    fun autoDetectMapping(headers: List<String>): CsvColumnMapping {
        val lower = headers.map { it.lowercase(Locale.ROOT) }
        val dateIdx = lower.indexOfFirst { it.contains("date") || it.contains("time") }.takeIf { it >= 0 } ?: 0
        val amountIdx = lower.indexOfFirst { it.contains("amount") || it.contains("sum") || it.contains("value") }.takeIf { it >= 0 }
            ?: (if (headers.size > 1) 1 else 0)
        val noteIdx = lower.indexOfFirst { it.contains("note") || it.contains("desc") || it.contains("memo") || it.contains("merchant") }.takeIf { it >= 0 }
        val typeIdx = lower.indexOfFirst { it.contains("type") }.takeIf { it >= 0 }
        val catIdx = lower.indexOfFirst { it.contains("cat") }.takeIf { it >= 0 }
        return CsvColumnMapping(dateIdx, amountIdx, noteIdx, typeIdx, catIdx)
    }

    fun mapRowsToTransactions(
        table: CsvTable,
        mapping: CsvColumnMapping,
        walletId: Long?,
        categories: List<Category>,
        fallbackExpenseCategoryId: Long,
        fallbackIncomeCategoryId: Long
    ): CsvImportResult {
        val byName = categories.associateBy { it.name.lowercase(Locale.ROOT) }
        val result = mutableListOf<Transaction>()
        var skipped = 0

        for (row in table.rows) {
            val rawAmount = row.getOrNull(mapping.amountCol)
                ?.replace(Regex("[^0-9.,\\-]"), "")
                ?.replace(",", ".")
                ?.toDoubleOrNull()
            if (rawAmount == null || rawAmount == 0.0) {
                skipped++
                continue
            }

            val rawType = mapping.typeCol?.let { row.getOrNull(it)?.lowercase(Locale.ROOT) }.orEmpty()
            val type = when {
                rawType.contains("inc") || rawType.contains("credit") || rawType == "+" -> TransactionType.INCOME
                rawType.contains("exp") || rawType.contains("debit") || rawType == "-" -> TransactionType.EXPENSE
                rawAmount < 0.0 -> TransactionType.EXPENSE
                else -> TransactionType.INCOME
            }

            val dateMs = parseDateMillis(row.getOrNull(mapping.dateCol).orEmpty()) ?: System.currentTimeMillis()
            val note = mapping.noteCol?.let { row.getOrNull(it) }.orEmpty()
            val catName = mapping.categoryCol?.let { row.getOrNull(it)?.lowercase(Locale.ROOT) }
            val matchedCat = catName?.let { byName[it] }
            val catId = matchedCat?.id ?: if (type == TransactionType.INCOME) fallbackIncomeCategoryId else fallbackExpenseCategoryId

            result.add(
                Transaction(
                    amountMinor = Money.fromMajor(abs(rawAmount)).minorUnits,
                    type = type,
                    categoryId = catId,
                    note = note,
                    date = dateMs,
                    walletId = walletId
                )
            )
        }
        return CsvImportResult(result, skipped)
    }

    private fun parseDateMillis(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        trimmed.toLongOrNull()?.let { num ->
            return if (num < 10_000_000_000L) num * 1000L else num
        }
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy/MM/dd", "dd.MM.yyyy")
        for (pattern in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                fmt.parse(trimmed)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }
}
