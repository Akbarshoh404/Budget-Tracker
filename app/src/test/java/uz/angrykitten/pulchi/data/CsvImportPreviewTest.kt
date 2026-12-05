package uz.angrykitten.pulchi.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.data.backup.CsvPreset
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.settings.AccountTarget
import uz.angrykitten.pulchi.ui.screens.settings.CsvImportPlanner

class CsvImportPreviewTest {

    private val monefy = """
        date,account,category,amount,currency,converted amount,currency,description
        05/12/2026,Cash,Food,-25000,UZS,-25000,UZS,Lunch
        06/12/2026,Card USD,Salary,1500,USD,18000000,UZS,December
        nope,Cash,Food,-1000,UZS,-1000,UZS,Bad date
        07/12/2026,Cash,Food,,UZS,,UZS,No amount
    """.trimIndent()

    @Test
    fun `preview shows parsed values and the reason for skipped rows`() {
        val table = CsvImportParser.parse(monefy)
        assertEquals(CsvPreset.MONEFY, CsvImportParser.detectPreset(table.headers))
        val mapping = CsvPreset.MONEFY.mapping(table.headers)
        val preview = CsvImportParser.previewRows(table, mapping, limit = 10)
        assertEquals(4, preview.size)
        assertEquals(CsvImportParser.RowStatus.OK, preview[0].status)
        assertEquals(-25_000_00L, preview[0].amountMinor)
        assertEquals(TransactionType.EXPENSE, preview[0].type)
        assertEquals("Cash", preview[0].account)
        assertEquals("UZS", preview[0].currency)
        assertEquals(TransactionType.INCOME, preview[1].type)
        assertEquals(CsvImportParser.RowStatus.BAD_DATE, preview[2].status)
        assertNull(preview[2].dateMs)
        assertEquals(CsvImportParser.RowStatus.BAD_AMOUNT, preview[3].status)
        assertEquals(2, CsvImportParser.previewRows(table, mapping, limit = 2).size)
    }

    @Test
    fun `accounts with their currency map to wallets and convert foreign amounts`() {
        val table = CsvImportParser.parse(monefy)
        val mapping = CsvPreset.MONEFY.mapping(table.headers)
        val accounts = CsvImportParser.accounts(table, mapping)
        assertEquals(listOf("Cash", "Card USD"), accounts.keys.toList())
        assertEquals("UZS", accounts["Cash"])
        assertEquals("USD", accounts["Card USD"])

        // Card USD goes into a UZS wallet → converted, original kept.
        val result = CsvImportParser.mapRowsToTransactions(
            table, mapping, walletId = 1L, categories = emptyList(),
            fallbackExpenseCategoryId = 10, fallbackIncomeCategoryId = 20,
            walletForAccount = { if (it == "Card USD") 2L else 1L },
            walletCurrency = { "UZS" },
            convert = { minor, from, to -> if (from == "$" && to == "UZS") minor * 12_000 else minor }
        )
        assertEquals(2, result.transactions.size)
        assertEquals(1, result.skippedBadDate)
        assertEquals(1, result.skippedBadAmount)
        val cash = result.transactions[0]
        assertEquals(1L, cash.walletId)
        assertNull(cash.originalCurrency)
        assertEquals(25_000_00L, cash.amountMinor)
        val usd = result.transactions[1]
        assertEquals(2L, usd.walletId)
        assertEquals(1_500_00L * 12_000, usd.amountMinor)
        assertEquals(1_500_00L, usd.originalAmountMinor)
        assertEquals("$", usd.originalCurrency)
    }

    @Test
    fun `account targets default to same-named wallets, else a new wallet with the file currency`() {
        val wallets = listOf(Wallet(id = 4, name = "cash", icon = "", currency = "UZS"))
        val targets = CsvImportPlanner.defaultTargets(listOf("Cash", "Card USD"), wallets)
        assertEquals(AccountTarget.Existing(4), targets["Cash"])
        assertEquals(AccountTarget.CreateNew, targets["Card USD"])
        val w = CsvImportPlanner.newWallet("card USD", "USD", "UZS", 3)
        assertEquals("Card USD", w.name)
        assertEquals("$", w.currency)
        assertEquals("UZS", CsvImportPlanner.newWallet("x", null, "UZS", 0).currency)
    }

    @Test
    fun `currency normalisation`() {
        assertEquals("$", CsvImportParser.normalizeCurrency("usd"))
        assertEquals(CsvImportParser.normalizeCurrency("UZS"), CsvImportParser.normalizeCurrency("so'm"))
        assertEquals("XYZ", CsvImportParser.normalizeCurrency(" XYZ "))
    }
}
