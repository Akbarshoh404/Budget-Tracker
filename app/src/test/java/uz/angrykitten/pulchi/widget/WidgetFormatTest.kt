package uz.angrykitten.pulchi.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.widget.WidgetFormat.RatesStatus

class WidgetFormatTest {

    @Test
    fun `short text keeps the max size`() {
        assertEquals(26f, WidgetFormat.fitTextSp("$12", 26f, 200f), 0.001f)
    }

    @Test
    fun `long text shrinks but not below min`() {
        val sp = WidgetFormat.fitTextSp("12,345,678.90 UZS", 28f, 132f)
        assertTrue(sp < 28f)
        assertTrue(sp >= 13f)
        assertEquals(13f, WidgetFormat.fitTextSp("x".repeat(200), 28f, 100f), 0.001f)
    }

    @Test
    fun `fit handles empty text and no room`() {
        assertEquals(20f, WidgetFormat.fitTextSp("", 20f, 100f), 0.001f)
        assertEquals(20f, WidgetFormat.fitTextSp("abc", 20f, 0f), 0.001f)
    }

    @Test
    fun `picks key currencies and skips the base`() {
        assertEquals(listOf("$", "€", "₽", "₸"), WidgetFormat.pickRateSymbols("UZS", 4))
        assertEquals(listOf("UZS", "€", "₽"), WidgetFormat.pickRateSymbols("$", 3))
        // ISO code for the base is matched too.
        assertEquals(listOf("UZS", "€", "₽"), WidgetFormat.pickRateSymbols("USD", 3))
        assertEquals(listOf("UZS", "$", "€"), WidgetFormat.pickRateSymbols("¥", 3))
        assertEquals(emptyList<String>(), WidgetFormat.pickRateSymbols("UZS", 0))
    }

    @Test
    fun `quote scales tiny rates`() {
        assertEquals(WidgetFormat.RateQuote(1, 12_700.0), WidgetFormat.quote(12_700.0))
        assertEquals(1L, WidgetFormat.quote(1.08).units)
        assertEquals(10L, WidgetFormat.quote(0.92).units)
        val rub = WidgetFormat.quote(0.0120742)
        assertEquals(100L, rub.units)
        assertEquals(1.207, rub.value, 0.001)
        val uzs = WidgetFormat.quote(1.0 / 12_700.0)
        assertEquals(100_000L, uzs.units)
        assertEquals(7.87, uzs.value, 0.01)
        assertEquals(1_000_000L, WidgetFormat.quote(1e-12).units)
        assertEquals(1L, WidgetFormat.quote(0.0).units)
    }

    @Test
    fun `values get sensible precision`() {
        assertEquals("12,700", WidgetFormat.value(12_700.4))
        assertEquals("82.82", WidgetFormat.value(82.8212))
        assertEquals("1.21", WidgetFormat.value(1.2074206))
        assertEquals("0.787", WidgetFormat.value(0.78712))
    }

    @Test
    fun `units are grouped`() {
        assertEquals("1", WidgetFormat.units(1))
        assertEquals("10,000", WidgetFormat.units(10_000))
    }

    @Test
    fun `rates status priority`() {
        assertEquals(RatesStatus.UPDATING, WidgetFormat.ratesStatus(true, true, false, true))
        assertEquals(RatesStatus.BUILT_IN, WidgetFormat.ratesStatus(false, true, false, false))
        assertEquals(RatesStatus.OFFLINE, WidgetFormat.ratesStatus(false, false, false, false))
        assertEquals(RatesStatus.OFFLINE, WidgetFormat.ratesStatus(false, false, true, true))
        assertEquals(RatesStatus.UPDATED, WidgetFormat.ratesStatus(false, false, true, false))
    }
}
