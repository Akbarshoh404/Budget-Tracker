package uz.angrykitten.pulchi.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.angrykitten.pulchi.data.backup.CsvDateOrder
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.data.backup.CsvPreset
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar

class CsvImportParserFormatsTest {

    private fun ymdh(ms: Long): List<Int> {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return listOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY))
    }

    private val cats = listOf(
        Category(id = 10L, name = "Food", icon = "", colorHex = "#000000", type = TransactionType.EXPENSE),
        Category(id = 20L, name = "Salary", icon = "", colorHex = "#000000", type = TransactionType.INCOME)
    )

    // ---------- amounts ----------

    @Test
    fun `amount separators`() {
        val cases = mapOf(
            "1,234" to 1234_00L,
            "12,500" to 12500_00L,
            "1,234.56" to 1234_56L,
            "1.234,56" to 1234_56L,
            "1 234,56" to 1234_56L,
            "1 234 567" to 1234567_00L,
            "12.50" to 12_50L,
            "12,5" to 12_50L,
            "1.234.567" to 1234567_00L,
            "1,234,567.8" to 1234567_80L,
            "0.12345" to 12L,
            "-12.50" to -12_50L,
            "(45.00)" to -45_00L,
            "−7" to -7_00L,
            "UZS 1 500 000,00" to 1_500_000_00L,
            "$1,999.99" to 1999_99L,
            "1'234.5" to 1234_50L
        )
        cases.forEach { (raw, expected) -> assertEquals(raw, expected, CsvImportParser.parseAmountMinor(raw)) }
        assertNull(CsvImportParser.parseAmountMinor(""))
        assertNull(CsvImportParser.parseAmountMinor("abc"))
    }

    // ---------- tokenizer ----------

    @Test
    fun `quoted fields with commas, newlines and escaped quotes, BOM`() {
        val csv = "﻿Date,Amount,Note\r\n2026-11-01,-5,\"Line one\nline \"\"two\"\", end\"\r\n\r\n2026-11-02,7,plain\r\n"
        val t = CsvImportParser.parse(csv)
        assertEquals(listOf("Date", "Amount", "Note"), t.headers)
        assertEquals(2, t.rows.size)
        assertEquals("Line one\nline \"two\", end", t.rows[0][2])
        assertEquals(',', t.delimiter)
    }

    @Test
    fun `semicolon and tab delimiters are detected`() {
        val semi = CsvImportParser.parse("date;amount;note\n05.12.2026;1 234,56;\"a;b\"")
        assertEquals(';', semi.delimiter)
        assertEquals(listOf("05.12.2026", "1 234,56", "a;b"), semi.rows[0])
        val tab = CsvImportParser.parse("Period\tAmount\tNote\n12/05/2026\t12,500\tx, y")
        assertEquals('\t', tab.delimiter)
        assertEquals(listOf("12/05/2026", "12,500", "x, y"), tab.rows[0])
    }

    // ---------- dates ----------

    @Test
    fun `dates land at local noon`() {
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("2026-12-05")!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("2026-12-05T23:30:00+05:00")!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("05.12.2026")!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("05.12.26")!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("12/05/2026 10:00:00", CsvDateOrder.MONTH_FIRST)!!))
        assertEquals(listOf(2026, 5, 12, 12), ymdh(CsvImportParser.parseDateMillis("12/05/2026", CsvDateOrder.DAY_FIRST)!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("Dec 5, 2026")!!))
        assertEquals(listOf(2026, 12, 5, 12), ymdh(CsvImportParser.parseDateMillis("20261205")!!))
        assertNull(CsvImportParser.parseDateMillis("31.02.2026"))
        assertNull(CsvImportParser.parseDateMillis("yesterday"))
    }

    @Test
    fun `date order is inferred from the whole column`() {
        assertEquals(CsvDateOrder.MONTH_FIRST, CsvImportParser.detectDateOrder(listOf("03/04/2026", "12/25/2026")))
        assertEquals(CsvDateOrder.DAY_FIRST, CsvImportParser.detectDateOrder(listOf("03/04/2026", "25/12/2026")))
        assertEquals(CsvDateOrder.DAY_FIRST, CsvImportParser.detectDateOrder(listOf("03/04/2026")))
    }

    @Test
    fun `rows with unreadable dates are skipped and counted`() {
        val t = CsvImportParser.parse("Date,Amount\n2026-11-01,-10\nsoon,-20\n,-30\n2026-11-02,0")
        val r = CsvImportParser.mapRowsToTransactions(t, CsvImportParser.autoDetectMapping(t.headers), 1L, cats, 10L, 20L)
        assertEquals(1, r.transactions.size)
        assertEquals(2, r.skippedBadDate)
        assertEquals(1, r.skippedBadAmount)
        assertEquals(3, r.skippedRows)
    }

    // ---------- presets ----------

    @Test
    fun `monefy export`() {
        val csv = "date,account,category,amount,currency,converted amount,currency,description\n" +
            "05/12/2026,Cash,Food,\"-12,500\",UZS,\"-12,500\",UZS,Lunch\n" +
            "25/11/2026,Cash,Salary,\"1,500,000\",UZS,\"1,500,000\",UZS,"
        val t = CsvImportParser.parse(csv)
        assertEquals(CsvPreset.MONEFY, CsvImportParser.detectPreset(t.headers))
        val r = CsvImportParser.mapRowsToTransactions(t, CsvPreset.MONEFY.mapping(t.headers), 1L, cats, 10L, 20L)
        assertEquals(2, r.transactions.size)
        assertEquals(TransactionType.EXPENSE, r.transactions[0].type)
        assertEquals(12_500_00L, r.transactions[0].amountMinor)
        assertEquals("Lunch", r.transactions[0].note)
        assertEquals(10L, r.transactions[0].categoryId)
        assertEquals(listOf(2026, 12, 5, 12), ymdh(r.transactions[0].date))
        assertEquals(20L, r.transactions[1].categoryId)
    }

    @Test
    fun `money manager export with type column and transfers`() {
        val csv = "Period\tAccounts\tCategory\tSubcategory\tNote\tUSD\tIncome/Expense\tDescription\tAmount\tCurrency\tAccounts\n" +
            "12/25/2026 10:00:00\tCard\tFood\t\tPizza\t20\tExp.\t\t20.00\tUSD\t20\n" +
            "12/01/2026 09:00:00\tCard\tSalary\t\tDecember\t1000\tIncome\t\t1,000.00\tUSD\t1000\n" +
            "12/02/2026 09:00:00\tCard\tCash\t\t\t50\tTransfer-Out\t\t50.00\tUSD\t50"
        val t = CsvImportParser.parse(csv)
        assertEquals(CsvPreset.MONEY_MANAGER, CsvImportParser.detectPreset(t.headers))
        val r = CsvImportParser.mapRowsToTransactions(t, CsvImportParser.autoDetectMapping(t.headers), 1L, cats, 10L, 20L)
        assertEquals(2, r.transactions.size)
        assertEquals(1, r.skippedTransfers)
        assertEquals(TransactionType.EXPENSE, r.transactions[0].type)
        assertEquals(TransactionType.INCOME, r.transactions[1].type)
        assertEquals(1000_00L, r.transactions[1].amountMinor)
        assertEquals(listOf(2026, 12, 1, 12), ymdh(r.transactions[1].date))
    }

    @Test
    fun `spendee export`() {
        val csv = "Date,Wallet,Type,Category name,Amount,Currency,Note,Labels,Author\n" +
            "2026-12-05T10:00:00+00:00,Main,Expense,Food,-8.40,USD,Coffee,,me"
        val t = CsvImportParser.parse(csv)
        assertEquals(CsvPreset.SPENDEE, CsvImportParser.detectPreset(t.headers))
        val tx = CsvImportParser.mapRowsToTransactions(t, CsvImportParser.autoDetectMapping(t.headers), 1L, cats, 10L, 20L).transactions.single()
        assertEquals(8_40L, tx.amountMinor)
        assertEquals(10L, tx.categoryId)
        assertEquals("Coffee", tx.note)
    }

    @Test
    fun `wallet by budgetbakers export`() {
        val csv = "account;category;currency;amount;ref_currency_amount;type;payment_type;payment_type_local;note;date;" +
            "gps_latitude;gps_longitude;gps_accuracy_in_meters;warranty_in_month;transfer;payee;labels;envelope_id;custom_category\n" +
            "Cash;Food;UZS;-45000,00;-45000,00;Expenses;CASH;Cash;Plov;2026-12-04 13:10:00;;;;0;false;Oqtepa;;1000;false"
        val t = CsvImportParser.parse(csv)
        assertEquals(';', t.delimiter)
        assertEquals(CsvPreset.WALLET, CsvImportParser.detectPreset(t.headers))
        val tx = CsvImportParser.mapRowsToTransactions(t, CsvImportParser.autoDetectMapping(t.headers), 1L, cats, 10L, 20L).transactions.single()
        assertEquals(45_000_00L, tx.amountMinor)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals("Oqtepa", tx.payee)
        assertEquals(listOf(2026, 12, 4, 12), ymdh(tx.date))
    }

    @Test
    fun `coinkeeper export in english and russian`() {
        val en = "\"Data\",\"Type\",\"From\",\"To\",\"Tags\",\"Amount\",\"Currency\",\"Amount converted\",\"Currency of conversion\",\"Recurrence\",\"Note\"\n" +
            "\"05.12.2026\",\"Expense\",\"Card\",\"Food\",\"\",\"12,50\",\"USD\",\"12,50\",\"USD\",\"\",\"Lunch\"\n" +
            "\"01.12.2026\",\"Income\",\"Salary\",\"Card\",\"\",\"1000\",\"USD\",\"1000\",\"USD\",\"\",\"\""
        val t = CsvImportParser.parse(en)
        assertEquals(CsvPreset.COINKEEPER, CsvImportParser.detectPreset(t.headers))
        val r = CsvImportParser.mapRowsToTransactions(t, CsvImportParser.autoDetectMapping(t.headers), 1L, cats, 10L, 20L)
        assertEquals(10L, r.transactions[0].categoryId) // expense category from "To"
        assertEquals(12_50L, r.transactions[0].amountMinor)
        assertEquals(20L, r.transactions[1].categoryId) // income category from "From"

        val ru = "Дата,Тип,Из,В,Метки,Сумма,Валюта,Сумма в валюте конвертации,Валюта конвертации,Повторение,Примечание"
        assertEquals(CsvPreset.COINKEEPER, CsvImportParser.detectPreset(CsvImportParser.parse(ru).headers))
    }

    @Test
    fun `unknown headers fall back to generic, including russian words`() {
        assertEquals(CsvPreset.GENERIC, CsvImportParser.detectPreset(listOf("Date", "Amount", "Note")))
        val m = CsvImportParser.autoDetectMapping(listOf("Дата", "Категория", "Сумма", "Комментарий"))
        assertEquals(0, m.dateCol)
        assertEquals(2, m.amountCol)
        assertEquals(1, m.categoryCol)
        assertEquals(3, m.noteCol)
    }
}
