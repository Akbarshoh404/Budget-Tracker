package uz.angrykitten.pulchi.ui.screens.rates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.RateTable

class RatesMathTest {

    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_650.0, "EUR" to 0.92), fetchedAtMs = 1L)

    @Test
    fun `base currency is pinned first and listed once`() {
        val rows = RatesMath.rows(table, "UZS")
        assertTrue(rows.first().isBase)
        assertEquals("UZS", rows.first().code)
        assertEquals(1, rows.count { it.code == "UZS" })
        assertEquals(FxCurrencies.supportedSymbols.size, rows.size)
        assertFalse(rows.drop(1).any { it.isBase })
    }

    @Test
    fun `rows hold the rate both ways`() {
        val usd = RatesMath.rows(table, "UZS").first { it.code == "USD" }
        assertEquals(12_650.0, usd.baseForOne!!, 1e-9)
        assertEquals(1 / 12_650.0, usd.oneForBase!!, 1e-12)
    }

    @Test
    fun `currencies missing from the table have no rate`() {
        val krw = RatesMath.rows(table, "UZS").first { it.code == "KRW" }
        assertNull(krw.baseForOne)
        assertNull(RatesMath.rateLine("₩", krw.baseForOne, "UZS"))
    }

    @Test
    fun `rate lines use ISO codes and readable numbers`() {
        assertEquals("1 USD = 12,650 UZS", RatesMath.rateLine("$", 12_650.0, "UZS"))
        assertEquals("1 UZS = 0.00007905 USD", RatesMath.rateLine("UZS", 1 / 12_650.0, "$"))
    }

    @Test
    fun `convert works on minor units and guards overflow`() {
        // 100 USD -> 1,265,000 UZS (minor units are always x100)
        assertEquals(126_500_000L, RatesMath.convertMinor(table, 10_000L, "$", "UZS"))
        assertEquals(10_000L, RatesMath.convertMinor(table, 126_500_000L, "UZS", "$"))
        assertEquals(500L, RatesMath.convertMinor(table, 500L, "€", "€"))
        assertNull(RatesMath.convertMinor(table, 100L, "$", "₩"))
        assertNull(RatesMath.convertMinor(table, Long.MAX_VALUE / 10, "$", "UZS"))
    }
}
