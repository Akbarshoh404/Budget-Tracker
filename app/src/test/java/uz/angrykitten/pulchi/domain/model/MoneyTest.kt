package uz.angrykitten.pulchi.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun `fromMajor converts decimals accurately without float drift`() {
        assertEquals(1999L, Money.fromMajor(19.99).minorUnits)
        assertEquals(2500000L, Money.fromMajor(25000.0).minorUnits)
        assertEquals(-450L, Money.fromMajor(-4.5).minorUnits)
    }

    @Test
    fun `fromMajorString parses whole and fractional inputs`() {
        assertEquals(1234L, Money.fromMajorString("12.34").minorUnits)
        assertEquals(2500000L, Money.fromMajorString("25 000").minorUnits)
        assertEquals(0L, Money.fromMajorString("invalid").minorUnits)
    }

    @Test
    fun `format renders UZS and KRW with zero decimals and USD with two decimals`() {
        assertEquals("$1,234.50", MoneyFormatter.format(Money(123450L), "$"))
        assertEquals("25,000 UZS", MoneyFormatter.format(Money(2500000L), "UZS"))
        assertEquals("₩15,000", MoneyFormatter.format(Money(1500000L), "₩"))
        assertEquals("-$12.30", MoneyFormatter.format(Money(-1230L), "$"))
    }

    @Test
    fun `format handles huge UZS amounts without overflow`() {
        val huge = Money(99_999_999_999_900L) // 999,999,999,999 UZS
        assertEquals("999,999,999,999 UZS", MoneyFormatter.format(huge, "UZS"))
    }
}
