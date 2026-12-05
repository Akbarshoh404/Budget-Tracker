package uz.angrykitten.pulchi.data.backup

import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CsvTable(
    val headers: List<String>,
    val rows: List<List<String>>,
    /** Field delimiter that was detected: ',', ';' or '\t'. */
    val delimiter: Char = ','
)

/** How to read ambiguous numeric dates such as 03/04/2026. */
enum class CsvDateOrder {
    /** Decide from the data (a first part > 12 means day-first); day-first when undecidable. */
    AUTO,
    DAY_FIRST,
    MONTH_FIRST
}

data class CsvColumnMapping(
    val dateCol: Int = 0,
    val amountCol: Int = 1,
    val noteCol: Int? = null,
    val typeCol: Int? = null,
    val categoryCol: Int? = null,
    /**
     * Column holding the category of INCOME rows when it differs from [categoryCol]
     * (CoinKeeper: income comes "From" a category, expenses go "To" one).
     */
    val incomeCategoryCol: Int? = null,
    /** Payee / merchant, if the export has one (Wallet by BudgetBakers). */
    val payeeCol: Int? = null,
    /** Currency of [amountCol]; informational for the import UI (amounts are not converted). */
    val currencyCol: Int? = null,
    /** Source account / wallet name; informational for the import UI. */
    val accountCol: Int? = null,
    val dateOrder: CsvDateOrder = CsvDateOrder.AUTO
)

data class CsvImportResult(
    val transactions: List<Transaction>,
    /** Every row that was not imported (sum of the counters below). */
    val skippedRows: Int,
    /** Rows whose date could not be read — they are skipped, never dated "now". */
    val skippedBadDate: Int = 0,
    /** Rows with an empty / zero / unreadable amount. */
    val skippedBadAmount: Int = 0,
    /** Transfer rows (between the user's own accounts) — not imported as income or expense. */
    val skippedTransfers: Int = 0
)

/**
 * Known export formats. Detection is by header names only (case-insensitive, trimmed); the
 * header sets below come from the apps' documented / commonly seen CSV exports. Where an app
 * localizes its headers, the Russian variants are included. Assumptions are noted per preset.
 */
enum class CsvPreset(val displayName: String) {
    /**
     * Monefy (Settings → Export to file):
     * `date,account,category,amount,currency,converted amount,currency,description`.
     * Expenses have negative amounts; there is no type column. Date follows the phone's
     * locale (dd/MM/yyyy or MM/dd/yyyy) → AUTO date order. Delimiter is ',' or ';'.
     */
    MONEFY("Monefy"),

    /**
     * Money Manager by Realbyte (export → Excel/CSV/TSV):
     * `Period, Accounts, Category, Subcategory, Note, <CUR>, Income/Expense, Description,
     * Amount, Currency, Accounts`. "Income/Expense" holds Income / Exp. / Expense /
     * Transfer-Out / Transfer-In; amounts are positive. "Note" is the short memo, "Description"
     * the long one — we use Note and fall back to Description. Period is usually MM/dd/yyyy
     * with time → AUTO date order resolves it.
     */
    MONEY_MANAGER("Money Manager"),

    /**
     * Spendee (Web → Export CSV):
     * `Date,Wallet,Type,Category name,Amount,Currency,Note,Labels,Author`.
     * Date is ISO-8601 with time and offset; Type is Expense / Income / Transfer; expense
     * amounts are negative.
     */
    SPENDEE("Spendee"),

    /**
     * Wallet by BudgetBakers (Web → Export records, ';'-separated):
     * `account;category;currency;amount;ref_currency_amount;type;payment_type;
     * payment_type_local;note;date;gps_latitude;…;transfer;payee;labels;envelope_id;custom_category`.
     * type is Expenses / Income; amounts negative for expenses; date "yyyy-MM-dd HH:mm:ss"
     * or ISO-8601.
     */
    WALLET("Wallet by BudgetBakers"),

    /**
     * CoinKeeper (Settings → Export to CSV):
     * `Data,Type,From,To,Tags,Amount,Currency,Amount converted,Currency of conversion,
     * Recurrence,Note` (English; "Data" sic, "Date" also accepted) or the Russian
     * `Дата,Тип,Из,В,Метки,Сумма,Валюта,Сумма в валюте конвертации,Валюта конвертации,
     * Повторение,Примечание`. Amounts are positive; Type is Expense/Income/Transfer
     * (Расход/Доход/Перевод). An expense goes From an account To a category; income goes
     * From an income category To an account. Dates are dd.MM.yyyy or MM/dd/yyyy.
     */
    COINKEEPER("CoinKeeper"),

    /** Anything else: columns guessed from common English / Russian / Uzbek header words. */
    GENERIC("CSV");

    /** Column mapping for this preset applied to [headers]. */
    fun mapping(headers: List<String>): CsvColumnMapping = CsvImportParser.mappingFor(this, headers)
}

object CsvImportParser {

    // ---------------------------------------------------------------- Tokenizing

    /**
     * Parses a whole CSV document: strips a UTF-8 BOM, auto-detects ',', ';' or TAB,
     * honours quoted fields containing delimiters, newlines and "" escapes, and drops
     * blank records.
     */
    fun parse(csvText: String): CsvTable {
        val text = csvText.removePrefix("\uFEFF")
        val delimiter = detectDelimiter(text)
        val records = tokenize(text, delimiter)
            .filter { rec -> rec.any { it.isNotBlank() } }
        if (records.isEmpty()) return CsvTable(emptyList(), emptyList(), delimiter)
        return CsvTable(records.first(), records.drop(1), delimiter)
    }

    /** Single-line convenience kept for callers that already split lines. */
    fun parseCsvLine(line: String, delimiter: Char = ','): List<String> =
        tokenize(line, delimiter).firstOrNull() ?: listOf("")

    /** Picks the candidate delimiter that occurs most often (outside quotes) in the first record. */
    fun detectDelimiter(text: String): Char {
        val counts = HashMap<Char, Int>()
        var inQuotes = false
        for (ch in text.removePrefix("\uFEFF")) {
            if (ch == '"') inQuotes = !inQuotes
            if (inQuotes) continue
            if (ch == '\n' || ch == '\r') break
            if (ch == ',' || ch == ';' || ch == '\t') counts[ch] = (counts[ch] ?: 0) + 1
        }
        // Tie-break: tab > semicolon > comma (a ';' file often has decimal commas in it).
        return listOf('\t', ';', ',').maxByOrNull { counts[it] ?: 0 }
            ?.takeIf { (counts[it] ?: 0) > 0 } ?: ','
    }

    private fun tokenize(text: String, delimiter: Char): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var record = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cur.append('"'); i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> { record.add(cur.toString().trim()); cur.clear() }
                    '\r', '\n' -> {
                        record.add(cur.toString().trim()); cur.clear()
                        records.add(record); record = mutableListOf()
                        if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    }
                    else -> cur.append(ch)
                }
            }
            i++
        }
        if (cur.isNotEmpty() || record.isNotEmpty()) {
            record.add(cur.toString().trim())
            records.add(record)
        }
        return records
    }

    // ---------------------------------------------------------------- Presets & mapping

    private fun norm(h: String) = h.trim().trim('"').lowercase(Locale.ROOT)

    /** Recognises a known app export from its header row; [CsvPreset.GENERIC] otherwise. */
    fun detectPreset(headers: List<String>): CsvPreset {
        val h = headers.map(::norm).toSet()
        fun has(vararg names: String) = names.all { it in h }
        return when {
            has("ref_currency_amount") || has("payment_type", "envelope_id") ||
                has("account", "category", "currency", "amount", "type", "payment_type") -> CsvPreset.WALLET
            has("category name", "wallet") || has("category name", "labels", "author") -> CsvPreset.SPENDEE
            has("from", "to", "amount", "type") && (has("data") || has("date")) &&
                (has("amount converted") || has("tags") || has("recurrence")) -> CsvPreset.COINKEEPER
            has("дата", "тип", "из", "в", "сумма") -> CsvPreset.COINKEEPER
            has("period", "income/expense") || has("period", "accounts", "category") -> CsvPreset.MONEY_MANAGER
            has("date", "account", "category", "amount") && (has("converted amount") || has("description")) ->
                CsvPreset.MONEFY
            else -> CsvPreset.GENERIC
        }
    }

    /** Preset-aware mapping; falls back to the generic header heuristics. */
    fun autoDetectMapping(headers: List<String>): CsvColumnMapping = mappingFor(detectPreset(headers), headers)

    internal fun mappingFor(preset: CsvPreset, headers: List<String>): CsvColumnMapping {
        val h = headers.map(::norm)
        fun col(vararg names: String): Int? = names.firstNotNullOfOrNull { n -> h.indexOf(n).takeIf { it >= 0 } }
        val generic = genericMapping(headers)
        return when (preset) {
            CsvPreset.MONEFY -> CsvColumnMapping(
                dateCol = col("date") ?: 0,
                amountCol = col("amount") ?: 3,
                noteCol = col("description"),
                categoryCol = col("category"),
                currencyCol = col("currency"),
                accountCol = col("account")
            )
            CsvPreset.MONEY_MANAGER -> CsvColumnMapping(
                dateCol = col("period") ?: 0,
                amountCol = col("amount") ?: generic.amountCol,
                noteCol = col("note", "description"),
                typeCol = col("income/expense"),
                categoryCol = col("category"),
                currencyCol = col("currency"),
                accountCol = col("accounts")
            )
            CsvPreset.SPENDEE -> CsvColumnMapping(
                dateCol = col("date") ?: 0,
                amountCol = col("amount") ?: generic.amountCol,
                noteCol = col("note"),
                typeCol = col("type"),
                categoryCol = col("category name"),
                currencyCol = col("currency"),
                accountCol = col("wallet")
            )
            CsvPreset.WALLET -> CsvColumnMapping(
                dateCol = col("date") ?: 0,
                amountCol = col("amount") ?: generic.amountCol,
                noteCol = col("note"),
                typeCol = col("type"),
                categoryCol = col("category", "custom_category"),
                payeeCol = col("payee"),
                currencyCol = col("currency"),
                accountCol = col("account")
            )
            CsvPreset.COINKEEPER -> CsvColumnMapping(
                dateCol = col("data", "date", "дата") ?: 0,
                amountCol = col("amount", "сумма") ?: generic.amountCol,
                noteCol = col("note", "примечание"),
                typeCol = col("type", "тип"),
                categoryCol = col("to", "в"),
                incomeCategoryCol = col("from", "из"),
                currencyCol = col("currency", "валюта")
            )
            CsvPreset.GENERIC -> generic
        }
    }

    /** Header-word heuristics in English, Russian and Uzbek (Latin). */
    private fun genericMapping(headers: List<String>): CsvColumnMapping {
        val lower = headers.map(::norm)
        fun find(vararg keys: String): Int? =
            lower.indexOfFirst { h -> keys.any { h.contains(it) } }.takeIf { it >= 0 }
        val dateIdx = find("date", "time", "period", "дата", "sana") ?: 0
        val amountIdx = find("amount", "sum", "value", "сумма", "summa", "miqdor")
            ?: (if (headers.size > 1) 1 else 0)
        val noteIdx = find("note", "desc", "memo", "comment", "примеч", "коммент", "описан", "izoh")
        val typeIdx = find("type", "тип", "turi")
        val catIdx = find("cat", "катег", "kateg", "toifa")
        val payeeIdx = find("payee", "merchant", "получател", "продав")
        val currencyIdx = find("currency", "валют", "valyuta")
        return CsvColumnMapping(dateIdx, amountIdx, noteIdx, typeIdx, catIdx,
            payeeCol = payeeIdx?.takeIf { it != noteIdx }, currencyCol = currencyIdx)
    }

    // ---------------------------------------------------------------- Amounts

    /**
     * Reads an amount written with any common grouping / decimal convention and returns it
     * in minor units (×100, signed), or null.
     *
     * Rules: spaces (incl. NBSP), apostrophes and underscores are always grouping. Among '.'
     * and ',': if both appear, the LAST one is the decimal mark. If only one kind appears it
     * is the decimal mark when its last occurrence is followed by exactly 1–2 digits (or by
     * more than 3); a single separator followed by exactly 3 digits, or a repeated one, is
     * grouping. Negative: leading/trailing '-', Unicode minus, or parentheses.
     *   "1,234" → 1234 · "12,500" → 12500 · "1,234.56" · "1.234,56" · "1 234,56" · "12.50"
     */
    fun parseAmountMinor(raw: String): Long? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        var negative = false
        if (s.startsWith("(") && s.endsWith(")")) { negative = true; s = s.substring(1, s.length - 1) }
        s = s.replace('−', '-').replace('–', '-')
        // Keep digits, separators and signs; drops currency symbols / codes / letters.
        s = s.filter { it.isDigit() || it == '.' || it == ',' || it == '-' || it == '+' }
        if (s.contains('-')) negative = !negative
        s = s.replace("-", "").replace("+", "")
        if (s.none { it.isDigit() }) return null

        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val decimalIdx: Int = when {
            lastDot < 0 && lastComma < 0 -> -1
            lastDot >= 0 && lastComma >= 0 -> maxOf(lastDot, lastComma)
            else -> {
                val sep = if (lastDot >= 0) '.' else ','
                val idx = maxOf(lastDot, lastComma)
                val occurrences = s.count { it == sep }
                val digitsAfter = s.length - idx - 1
                when {
                    digitsAfter in 1..2 -> idx
                    digitsAfter == 3 -> -1 // "1,234" / "1.234.567" → grouping
                    occurrences > 1 -> -1
                    else -> idx // "12." or "0.12345"
                }
            }
        }
        val intPart = (if (decimalIdx >= 0) s.substring(0, decimalIdx) else s).filter { it.isDigit() }
        val fracPart = if (decimalIdx >= 0) s.substring(decimalIdx + 1).filter { it.isDigit() } else ""
        val number = runCatching {
            BigDecimal((intPart.ifEmpty { "0" }) + if (fracPart.isNotEmpty()) ".$fracPart" else "")
        }.getOrNull() ?: return null
        val minor = runCatching {
            number.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }.getOrNull() ?: return null
        return if (negative) -minor else minor
    }

    /** Major-unit convenience over [parseAmountMinor]. */
    fun parseAmount(raw: String): Double? = parseAmountMinor(raw)?.let { it / 100.0 }

    // ---------------------------------------------------------------- Dates

    private val numericDate = Regex("""^(\d{1,4})[./\-](\d{1,2})[./\-](\d{1,4})(?:[ T,].*)?$""")

    /** Looks at every value of a date column to decide whether 03/04 means 3 April or 4 March. */
    fun detectDateOrder(values: List<String>): CsvDateOrder {
        var dayFirst = false
        var monthFirst = false
        for (v in values) {
            val m = numericDate.matchEntire(v.trim()) ?: continue
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            if (m.groupValues[1].length == 4) continue // yyyy-MM-dd is unambiguous
            if (a > 12 && b <= 12) dayFirst = true
            if (b > 12 && a <= 12) monthFirst = true
        }
        return when {
            monthFirst && !dayFirst -> CsvDateOrder.MONTH_FIRST
            else -> CsvDateOrder.DAY_FIRST
        }
    }

    /**
     * Parses a date to LOCAL NOON of that calendar day (the app's date-only convention), or
     * null. Time-of-day and offsets in the source are ignored on purpose: "2026-12-05T23:30"
     * stays on 5 December.
     */
    fun parseDateMillis(raw: String, order: CsvDateOrder = CsvDateOrder.AUTO): Long? {
        val trimmed = raw.trim().trim('"')
        if (trimmed.isEmpty()) return null

        // Compact yyyyMMdd (20261205) before epoch seconds, which it would otherwise look like.
        if (trimmed.length == 8 && trimmed.all { it.isDigit() } && (trimmed.startsWith("19") || trimmed.startsWith("20"))) {
            noon(trimmed.substring(0, 4).toInt(), trimmed.substring(4, 6).toInt(), trimmed.substring(6, 8).toInt())
                ?.let { return it }
        }
        trimmed.toLongOrNull()?.let { num ->
            if (num <= 0L) return null
            val ms = if (num < 10_000_000_000L) num * 1000L else num
            val c = Calendar.getInstance().apply { timeInMillis = ms }
            return noon(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        }

        numericDate.matchEntire(trimmed)?.let { m ->
            val p1 = m.groupValues[1]
            val p2 = m.groupValues[2].toInt()
            val p3 = m.groupValues[3]
            return if (p1.length == 4) {
                noon(p1.toInt(), p2, p3.toInt())
            } else {
                if (p3.length == 3) return null
                val year = p3.toInt().let { if (p3.length <= 2) 2000 + it else it }
                val a = p1.toInt()
                // A value that contradicts the column's order (13/04 in a month-first file) is
                // read the only way it can be valid.
                val monthFirst = when (order) {
                    CsvDateOrder.MONTH_FIRST -> a <= 12
                    CsvDateOrder.DAY_FIRST, CsvDateOrder.AUTO -> a <= 12 && p2 > 12
                }
                if (monthFirst) noon(year, a, p2) else noon(year, p2, a)
            }
        }

        // Textual months: "Dec 5, 2026", "5 Dec 2026", "05 December 2026", "5 декабря 2026".
        // SimpleDateFormat.parse(String) ignores trailing text, so a time after the date is fine.
        val textual = listOf("MMM d, yyyy", "MMMM d, yyyy", "d MMM yyyy", "d MMMM yyyy", "EEE, d MMM yyyy")
        for (locale in listOf(Locale.US, Locale.forLanguageTag("ru"))) {
            for (pattern in textual) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, locale).apply { isLenient = false }.parse(trimmed)
                }.getOrNull() ?: continue
                val c = Calendar.getInstance().apply { time = parsed }
                return noon(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            }
        }
        return null
    }

    private fun noon(year: Int, month: Int, day: Int): Long? {
        if (year !in 1900..2200 || month !in 1..12 || day < 1) return null
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1, 12, 0, 0)
        }
        if (day > cal.getActualMaximum(Calendar.DAY_OF_MONTH)) return null
        cal.set(Calendar.DAY_OF_MONTH, day)
        return cal.timeInMillis
    }

    // ---------------------------------------------------------------- Rows → transactions

    private enum class RowKind { INCOME, EXPENSE, TRANSFER, UNKNOWN }

    private fun kindOf(rawType: String): RowKind {
        val t = rawType.trim().lowercase(Locale.ROOT)
        if (t.isEmpty()) return RowKind.UNKNOWN
        return when {
            t.contains("transfer") || t.contains("перевод") || t.contains("o'tkazma") || t.contains("o‘tkazma") ->
                RowKind.TRANSFER
            t.contains("inc") || t.contains("credit") || t == "+" || t.contains("доход") ||
                t.contains("приход") || t.contains("kirim") || t.contains("daromad") -> RowKind.INCOME
            t.contains("exp") || t.contains("debit") || t == "-" || t.contains("расход") ||
                t.contains("chiqim") || t.contains("xarajat") -> RowKind.EXPENSE
            else -> RowKind.UNKNOWN
        }
    }

    /** Why a row is (not) imported — shared by the preview and the import. */
    enum class RowStatus { OK, BAD_DATE, BAD_AMOUNT, TRANSFER }

    /** One parsed row for the import preview. */
    data class PreviewRow(
        val rawDate: String,
        val rawAmount: String,
        val dateMs: Long?,
        /** Signed minor units as read (negative = expense in sign-based files). */
        val amountMinor: Long?,
        val type: TransactionType?,
        val account: String,
        val currency: String,
        val status: RowStatus
    )

    private data class Classified(
        val status: RowStatus,
        val amountMinor: Long?,
        val dateMs: Long?,
        val type: TransactionType?
    )

    private fun classify(row: List<String>, mapping: CsvColumnMapping, order: CsvDateOrder): Classified {
        val amountMinor = row.getOrNull(mapping.amountCol)?.let(::parseAmountMinor)
        if (amountMinor == null || amountMinor == 0L) return Classified(RowStatus.BAD_AMOUNT, amountMinor, null, null)
        val kind = kindOf(mapping.typeCol?.let { row.getOrNull(it) }.orEmpty())
        if (kind == RowKind.TRANSFER) return Classified(RowStatus.TRANSFER, amountMinor, null, TransactionType.TRANSFER)
        val dateMs = parseDateMillis(row.getOrNull(mapping.dateCol).orEmpty(), order)
            ?: return Classified(RowStatus.BAD_DATE, amountMinor, null, null)
        val type = when (kind) {
            RowKind.INCOME -> TransactionType.INCOME
            RowKind.EXPENSE -> TransactionType.EXPENSE
            else -> if (amountMinor < 0L) TransactionType.EXPENSE else TransactionType.INCOME
        }
        return Classified(RowStatus.OK, amountMinor, dateMs, type)
    }

    private fun effectiveOrder(table: CsvTable, mapping: CsvColumnMapping): CsvDateOrder =
        if (mapping.dateOrder == CsvDateOrder.AUTO) {
            detectDateOrder(table.rows.mapNotNull { it.getOrNull(mapping.dateCol) })
        } else mapping.dateOrder

    /** The first [limit] rows as they would be imported (parsed date / amount / type, or why not). */
    fun previewRows(table: CsvTable, mapping: CsvColumnMapping, limit: Int = 5): List<PreviewRow> {
        val order = effectiveOrder(table, mapping)
        return table.rows.take(limit).map { row ->
            val c = classify(row, mapping, order)
            PreviewRow(
                rawDate = row.getOrNull(mapping.dateCol).orEmpty(),
                rawAmount = row.getOrNull(mapping.amountCol).orEmpty(),
                dateMs = c.dateMs,
                amountMinor = c.amountMinor,
                type = c.type,
                account = mapping.accountCol?.let { row.getOrNull(it) }?.trim().orEmpty(),
                currency = mapping.currencyCol?.let { row.getOrNull(it) }?.trim().orEmpty(),
                status = c.status
            )
        }
    }

    /**
     * Distinct account names in the account column (file order) with the currency most of their
     * rows use (null without a currency column).
     */
    fun accounts(table: CsvTable, mapping: CsvColumnMapping): Map<String, String?> {
        val col = mapping.accountCol ?: return emptyMap()
        val result = LinkedHashMap<String, MutableMap<String, Int>>()
        for (row in table.rows) {
            val name = row.getOrNull(col)?.trim().orEmpty()
            if (name.isEmpty()) continue
            val counts = result.getOrPut(name) { HashMap() }
            val cur = mapping.currencyCol?.let { row.getOrNull(it) }?.trim().orEmpty()
            if (cur.isNotEmpty()) counts[cur] = (counts[cur] ?: 0) + 1
        }
        return result.mapValues { (_, counts) -> counts.maxByOrNull { it.value }?.key }
    }

    /**
     * Rows to transactions.
     * - [walletForAccount]: maps the account column's value to a wallet (null / unknown: [walletId]).
     * - [walletCurrency] + [convert]: when the row's currency column differs from its wallet's
     *   currency, the amount is converted into the wallet currency and the typed amount is kept
     *   as originalAmountMinor / originalCurrency (the app's normal multi-currency shape).
     */
    fun mapRowsToTransactions(
        table: CsvTable,
        mapping: CsvColumnMapping,
        walletId: Long?,
        categories: List<Category>,
        fallbackExpenseCategoryId: Long,
        fallbackIncomeCategoryId: Long,
        walletForAccount: ((String) -> Long?)? = null,
        walletCurrency: ((Long?) -> String?)? = null,
        convert: ((minor: Long, from: String, to: String) -> Long)? = null
    ): CsvImportResult {
        val byName = categories.associateBy { it.name.trim().lowercase(Locale.ROOT) }
        val order = effectiveOrder(table, mapping)
        val result = mutableListOf<Transaction>()
        var badAmount = 0
        var badDate = 0
        var transfers = 0

        for (row in table.rows) {
            val c = classify(row, mapping, order)
            when (c.status) {
                RowStatus.BAD_AMOUNT -> { badAmount++; continue }
                RowStatus.TRANSFER -> { transfers++; continue }
                RowStatus.BAD_DATE -> { badDate++; continue }
                RowStatus.OK -> Unit
            }
            val type = c.type ?: continue
            val dateMs = c.dateMs ?: continue
            val absMinor = kotlin.math.abs(c.amountMinor ?: continue)

            val note = mapping.noteCol?.let { row.getOrNull(it) }.orEmpty()
            val payee = mapping.payeeCol?.let { row.getOrNull(it) }.orEmpty()
            val catCol = if (type == TransactionType.INCOME) mapping.incomeCategoryCol ?: mapping.categoryCol
            else mapping.categoryCol
            val catName = catCol?.let { row.getOrNull(it)?.trim()?.lowercase(Locale.ROOT) }
            val matchedCat = catName?.let { byName[it] }
            val catId = matchedCat?.id
                ?: if (type == TransactionType.INCOME) fallbackIncomeCategoryId else fallbackExpenseCategoryId

            val account = mapping.accountCol?.let { row.getOrNull(it) }?.trim().orEmpty()
            val rowWallet = (if (account.isNotEmpty()) walletForAccount?.invoke(account) else null) ?: walletId
            val rowCurrency = mapping.currencyCol?.let { row.getOrNull(it) }?.trim()
                ?.takeIf { it.isNotEmpty() }?.let { normalizeCurrency(it) }
            val targetCurrency = walletCurrency?.invoke(rowWallet)
            val conv = convert
            val converted = rowCurrency != null && targetCurrency != null && conv != null &&
                !rowCurrency.equals(targetCurrency, ignoreCase = true)

            result.add(
                Transaction(
                    amountMinor = if (converted) conv(absMinor, rowCurrency, targetCurrency) else absMinor,
                    type = type,
                    categoryId = catId,
                    note = note,
                    payee = payee,
                    date = dateMs,
                    walletId = rowWallet,
                    originalAmountMinor = if (converted) absMinor else null,
                    originalCurrency = if (converted) rowCurrency else null
                )
            )
        }
        return CsvImportResult(
            transactions = result,
            skippedRows = badAmount + badDate + transfers,
            skippedBadDate = badDate,
            skippedBadAmount = badAmount,
            skippedTransfers = transfers
        )
    }

    /** ISO code, symbol or a common local spelling of a currency to the app's symbol when known; else the trimmed input. */
    fun normalizeCurrency(raw: String): String {
        val t = raw.trim()
        FxCurrencies.find(t)?.let { return it.symbol }
        val iso = when (t.lowercase(Locale.ROOT)) {
            "so'm", "som", "сум", "so‘m", "сўм" -> "UZS"
            "руб", "руб.", "р.", "rub." -> "RUB"
            else -> null
        }
        return iso?.let { FxCurrencies.symbolForIso(it) } ?: t
    }
}
