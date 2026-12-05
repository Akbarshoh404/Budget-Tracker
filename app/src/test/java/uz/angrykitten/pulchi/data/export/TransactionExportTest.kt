package uz.angrykitten.pulchi.data.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.settings.ExportPeriod
import uz.angrykitten.pulchi.ui.screens.settings.ExportPeriods
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionExportTest {

    private fun at(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis

    private val rows = listOf(
        ExportRow(at(2026, 12, 5), "Расход", 3_000_000_00, "UZS", 3_000_000_00, "Аренда", "Хозяин", "Декабрь; \"квартира\"", "Наличные", "дом, ежемесячно"),
        ExportRow(at(2026, 12, 6), "Income", 1_250_50, "$", 15_000_000_00, "Salary", "", "=SUM(A1)", "Card", "")
    )

    // ── CSV ──

    @Test
    fun `csv starts with a UTF-8 BOM, uses semicolons and decimal commas, quotes when needed`() {
        val out = ByteArrayOutputStream()
        CsvTransactionWriter(';').write(rows, ExportHeaders(amountBase = "Сумма в основной"), "UZS", out)
        val bytes = out.toByteArray()
        assertEquals(0xEF.toByte(), bytes[0]); assertEquals(0xBB.toByte(), bytes[1]); assertEquals(0xBF.toByte(), bytes[2])
        val lines = String(bytes, Charsets.UTF_8).removePrefix("﻿").split("\r\n").filter { it.isNotEmpty() }
        assertEquals(3, lines.size)
        assertEquals("Date;Type;Amount;Currency;Сумма в основной (UZS);Category;Name;Note;Wallet;Tags", lines[0])
        assertEquals("2026-12-05;Расход;3000000,00;UZS;3000000,00;Аренда;Хозяин;\"Декабрь; \"\"квартира\"\"\";Наличные;дом, ежемесячно", lines[1])
        // Formula injection is neutralised.
        assertTrue(lines[2].contains(";'=SUM(A1);"))
        assertTrue(lines[2].contains(";1250,50;$;15000000,00;"))
    }

    @Test
    fun `csv with commas uses decimal points and quotes commas`() {
        val out = ByteArrayOutputStream()
        CsvTransactionWriter(',').write(rows, ExportHeaders(), "UZS", out)
        val text = String(out.toByteArray(), Charsets.UTF_8)
        assertTrue(text.contains(",3000000.00,UZS,3000000.00,"))
        assertTrue(text.contains(",\"дом, ежемесячно\"\r\n"))
    }

    // ── XLSX ──

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                result[e.name] = String(zin.readBytes(), Charsets.UTF_8)
            }
        }
        return result
    }

    private fun parse(xml: String) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

    @Test
    fun `xlsx has all parts, well-formed XML, inline strings and numeric cells`() {
        val out = ByteArrayOutputStream()
        XlsxTransactionWriter().write(rows, ExportHeaders(), "UZS", out)
        val parts = unzip(out.toByteArray())
        assertEquals(
            setOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml"),
            parts.keys
        )
        parts.values.forEach { parse(it) } // every part is well-formed
        assertTrue(parts.getValue("[Content_Types].xml").contains("/xl/worksheets/sheet1.xml"))

        val doc = parse(parts.getValue("xl/worksheets/sheet1.xml"))
        val rowEls = doc.getElementsByTagName("row")
        assertEquals(3, rowEls.length)
        fun cell(ref: String): Element {
            val cells = doc.getElementsByTagName("c")
            for (i in 0 until cells.length) {
                val c = cells.item(i) as Element
                if (c.getAttribute("r") == ref) return c
            }
            error("no cell $ref")
        }
        assertEquals("inlineStr", cell("A1").getAttribute("t"))
        assertEquals("Amount in base (UZS)", cell("E1").textContent)
        // Date: numeric serial with the date style.
        assertEquals("1", cell("A2").getAttribute("s"))
        assertEquals(XlsxTransactionWriter.excelSerialDate(at(2026, 12, 5)).toString(), cell("A2").textContent)
        assertEquals(46361L, XlsxTransactionWriter.excelSerialDate(at(2026, 12, 5)))
        // Amounts: numeric, number style, no t attribute.
        assertEquals("", cell("C2").getAttribute("t"))
        assertEquals("2", cell("C2").getAttribute("s"))
        assertEquals("3000000.00", cell("C2").textContent)
        assertEquals("1250.50", cell("C3").textContent)
        // Text survives escaping (quotes, ;, Cyrillic) and is not treated as a formula.
        assertEquals("Декабрь; \"квартира\"", cell("H2").textContent)
        assertEquals("=SUM(A1)", cell("H3").textContent)
        assertEquals(0, doc.getElementsByTagName("f").length)
    }

    @Test
    fun `xlsx helpers`() {
        assertEquals("A1", XlsxTransactionWriter.ref(0, 1))
        assertEquals("J9", XlsxTransactionWriter.ref(9, 9))
        assertEquals("AA3", XlsxTransactionWriter.ref(26, 3))
        assertEquals("a&amp;b&lt;c&gt;", XlsxTransactionWriter.xmlEscape("a&b<c>\u0001"))
    }

    // ── Rows & filters ──

    @Test
    fun `row builder filters by period and wallet, converts to base, labels transfers`() {
        val usd = Wallet(id = 2, name = "Card", icon = "", currency = "$", exchangeRateToBase = 12_000.0)
        val cash = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS")
        val fx = CurrencySnapshot("UZS", listOf(cash, usd))
        val txs = listOf(
            Transaction(id = 1, amountMinor = 10_00, type = TransactionType.EXPENSE, categoryId = 5, date = at(2026, 12, 2), walletId = 2, note = "Coffee"),
            Transaction(id = 2, amountMinor = 50_000_00, type = TransactionType.EXPENSE, categoryId = 5, date = at(2026, 11, 2), walletId = 1),
            Transaction(id = 3, amountMinor = 20_00, type = TransactionType.TRANSFER, categoryId = 0, date = at(2026, 12, 3), walletId = 2, transferTargetWalletId = 1)
        )
        val result = ExportRowBuilder.build(
            txs, ExportFilter(at(2026, 12, 1), at(2026, 12, 31), walletId = null), fx,
            mapOf(1L to cash, 2L to usd), { if (it == 5L) "Food" else "?" }, mapOf(1L to listOf("work", "cafe"))
        )
        assertEquals(listOf(at(2026, 12, 2), at(2026, 12, 3)), result.map { it.dateMs })
        val coffee = result[0]
        assertEquals("$", coffee.currency)
        assertEquals(10_00, coffee.amountMinor)
        assertEquals(fx.baseMinor(txs[0]), coffee.amountBaseMinor)
        assertEquals("Food", coffee.category)
        assertEquals("work, cafe", coffee.tags)
        assertEquals("Card", coffee.wallet)
        assertEquals("Transfer", result[1].type)
        assertEquals("→ Cash", result[1].name)
        assertEquals("", result[1].category)

        val onlyCash = ExportRowBuilder.build(txs, ExportFilter(walletId = 1), fx, mapOf(1L to cash, 2L to usd), { "" }, emptyMap())
        assertEquals(listOf(at(2026, 11, 2), at(2026, 12, 3)), onlyCash.map { it.dateMs }) // incl. transfer into Cash
    }

    @Test
    fun `export periods`() {
        val now = Calendar.getInstance().apply { clear(); set(2026, 11, 5, 15, 0, 0) }
        val (yFrom, yTo) = ExportPeriods.range(ExportPeriod.THIS_YEAR, 1, now)
        assertTrue(yFrom!! <= at(2026, 1, 1) && yTo!! >= at(2026, 12, 31))
        assertFalse(yTo!! >= at(2027, 1, 1))
        assertEquals(null to null, ExportPeriods.range(ExportPeriod.ALL, 1, now))
        val (cFrom, cTo) = ExportPeriods.range(ExportPeriod.THIS_CYCLE, 25, now)
        assertTrue(cFrom!! <= at(2026, 11, 25) && cFrom > at(2026, 11, 24))
        assertTrue(cTo!! >= at(2026, 12, 24) && cTo < at(2026, 12, 25))
        val (fFrom, fTo) = ExportPeriods.range(ExportPeriod.CUSTOM, 1, now, at(2026, 3, 1), at(2026, 3, 2))
        assertTrue(fFrom!! < at(2026, 3, 1) && fTo!! > at(2026, 3, 2))
    }

    @Test
    fun `minor to plain`() {
        assertEquals("0.05", minorToPlain(5))
        assertEquals("-12,30", minorToPlain(-1230, ','))
    }
}
