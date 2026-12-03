package uz.angrykitten.pulchi

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType

class CsvImportParserTest {

    @Test
    fun `parses quoted csv and maps rows to transactions`() {
        val csv = """
            Date,Amount,Note,Category
            2026-11-01,-12.50,"Coffee, Morning",Food
            2026-11-02,1500.00,Monthly Salary,Salary
            2026-11-03,0.00,Zero row,Food
        """.trimIndent()

        val table = CsvImportParser.parse(csv)
        assertEquals(3, table.rows.size)
        val mapping = CsvImportParser.autoDetectMapping(table.headers)

        val cats = listOf(
            Category(id = 10L, name = "Food", icon = "🍔", colorHex = "#EB5353", type = TransactionType.EXPENSE),
            Category(id = 20L, name = "Salary", icon = "💼", colorHex = "#1DB87E", type = TransactionType.INCOME)
        )
        val result = CsvImportParser.mapRowsToTransactions(table, mapping, 1L, cats, 10L, 20L)

        assertEquals(2, result.transactions.size)
        assertEquals(1, result.skippedRows)
        assertEquals(TransactionType.EXPENSE, result.transactions[0].type)
        assertEquals(1250L, result.transactions[0].amountMinor)
        assertEquals("Coffee, Morning", result.transactions[0].note)
        assertEquals(TransactionType.INCOME, result.transactions[1].type)
        assertEquals(150000L, result.transactions[1].amountMinor)
    }
}
