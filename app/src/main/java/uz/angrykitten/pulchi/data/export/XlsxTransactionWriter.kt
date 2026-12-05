package uz.angrykitten.pulchi.data.export

import java.io.OutputStream
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A minimal, valid Office Open XML workbook written by hand (no dependency): one sheet with a
 * bold header row, inline strings, real date cells (yyyy-mm-dd) and numeric amounts (#,##0.00),
 * so Excel / Google Sheets / LibreOffice can sum and sort them.
 */
class XlsxTransactionWriter : TransactionWriter {

    override fun write(rows: List<ExportRow>, headers: ExportHeaders, baseCurrency: String, out: OutputStream) {
        val zip = ZipOutputStream(out)
        fun entry(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        entry("[Content_Types].xml", CONTENT_TYPES)
        entry("_rels/.rels", ROOT_RELS)
        entry("xl/workbook.xml", WORKBOOK)
        entry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
        entry("xl/styles.xml", STYLES)
        entry("xl/worksheets/sheet1.xml", sheet(rows, headers, baseCurrency))
        zip.finish()
        zip.flush()
    }

    internal fun sheet(rows: List<ExportRow>, headers: ExportHeaders, baseCurrency: String): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.append("<cols>")
        COLUMN_WIDTHS.forEachIndexed { i, w -> sb.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
        sb.append("</cols><sheetData>")
        val titles = headers.asList().toMutableList()
        titles[4] = "${titles[4]} ($baseCurrency)"
        sb.append("""<row r="1">""")
        titles.forEachIndexed { c, t -> sb.append(inlineCell(ref(c, 1), t, STYLE_HEADER)) }
        sb.append("</row>")
        rows.forEachIndexed { i, r ->
            val rowNum = i + 2
            sb.append("""<row r="$rowNum">""")
            sb.append("""<c r="${ref(0, rowNum)}" s="$STYLE_DATE"><v>${excelSerialDate(r.dateMs)}</v></c>""")
            sb.append(inlineCell(ref(1, rowNum), r.type))
            sb.append("""<c r="${ref(2, rowNum)}" s="$STYLE_NUMBER"><v>${minorToPlain(r.amountMinor)}</v></c>""")
            sb.append(inlineCell(ref(3, rowNum), r.currency))
            sb.append("""<c r="${ref(4, rowNum)}" s="$STYLE_NUMBER"><v>${minorToPlain(r.amountBaseMinor)}</v></c>""")
            sb.append(inlineCell(ref(5, rowNum), r.category))
            sb.append(inlineCell(ref(6, rowNum), r.name))
            sb.append(inlineCell(ref(7, rowNum), r.note))
            sb.append(inlineCell(ref(8, rowNum), r.wallet))
            sb.append(inlineCell(ref(9, rowNum), r.tags))
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun inlineCell(ref: String, text: String, style: Int = 0): String {
        if (text.isEmpty()) return ""
        val s = if (style != 0) """ s="$style"""" else ""
        return """<c r="$ref" t="inlineStr"$s><is><t xml:space="preserve">${xmlEscape(text)}</t></is></c>"""
    }

    companion object {
        const val STYLE_DATE = 1
        const val STYLE_NUMBER = 2
        const val STYLE_HEADER = 3
        private val COLUMN_WIDTHS = listOf(12, 11, 15, 9, 17, 18, 20, 28, 16, 18)

        /** A1-style reference for 0-based [col] (A..Z, AA..) and 1-based [row]. */
        fun ref(col: Int, row: Int): String {
            var c = col
            val letters = StringBuilder()
            do {
                letters.insert(0, 'A' + c % 26)
                c = c / 26 - 1
            } while (c >= 0)
            return "$letters$row"
        }

        /** Excel serial day (1900 system) of [ms]'s LOCAL calendar date. */
        fun excelSerialDate(ms: Long): Long {
            val local = Calendar.getInstance().apply { timeInMillis = ms }
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
            }
            return utc.timeInMillis / 86_400_000L + 25_569L
        }

        /** Escapes markup and drops characters XML 1.0 forbids (control chars break the file). */
        fun xmlEscape(s: String): String {
            val sb = StringBuilder(s.length)
            for (ch in s) {
                when {
                    ch == '&' -> sb.append("&amp;")
                    ch == '<' -> sb.append("&lt;")
                    ch == '>' -> sb.append("&gt;")
                    ch == '"' -> sb.append("&quot;")
                    ch == '\t' || ch == '\n' || ch == '\r' -> sb.append(ch)
                    ch < ' ' || ch == '￾' || ch == '￿' -> Unit
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>"""

        private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

        private const val WORKBOOK = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Transactions" sheetId="1" r:id="rId1"/></sheets></workbook>"""

        private const val WORKBOOK_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""

        private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="yyyy-mm-dd"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
    }
}
