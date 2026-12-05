package uz.angrykitten.pulchi.data.export

import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CSV for spreadsheets: UTF-8 with BOM (so Excel opens Cyrillic / Uzbek text correctly), CRLF
 * line ends, RFC 4180 quoting. With ';' (the Excel default where the decimal mark is a comma —
 * Russia, Uzbekistan) amounts use a decimal comma; with ',' a decimal point. Dates are ISO
 * yyyy-MM-dd, which every spreadsheet recognises.
 */
class CsvTransactionWriter(private val delimiter: Char = ',') : TransactionWriter {

    init { require(delimiter == ',' || delimiter == ';' || delimiter == '\t') { "Unsupported delimiter" } }

    private val decimal = if (delimiter == ';') ',' else '.'

    override fun write(rows: List<ExportRow>, headers: ExportHeaders, baseCurrency: String, out: OutputStream) {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val writer = out.bufferedWriter(Charsets.UTF_8)
        writer.write("\uFEFF")
        val titles = headers.asList().toMutableList()
        titles[4] = "${titles[4]} ($baseCurrency)"
        writer.write(line(titles))
        rows.forEach { r ->
            writer.write(
                line(
                    listOf(
                        dateFmt.format(Date(r.dateMs)),
                        r.type,
                        minorToPlain(r.amountMinor, decimal),
                        r.currency,
                        minorToPlain(r.amountBaseMinor, decimal),
                        r.category,
                        r.name,
                        r.note,
                        r.wallet,
                        r.tags
                    )
                )
            )
        }
        writer.flush()
    }

    private fun line(fields: List<String>): String = fields.joinToString(delimiter.toString(), postfix = "\r\n") { escape(it) }

    internal fun escape(value: String): String {
        // Leading = + - @ would be run as a formula by Excel (CSV injection): prefix a quote.
        val safe = if (value.isNotEmpty() && value[0] in "=+-@" && value.toDoubleOrNull() == null &&
            value.replace(',', '.').toDoubleOrNull() == null
        ) "'$value" else value
        val needsQuotes = safe.any { it == delimiter || it == '"' || it == '\n' || it == '\r' } || safe != safe.trim()
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
