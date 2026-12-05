package uz.angrykitten.pulchi.ui.screens.transactions.entry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.data.fx.FxCurrencies

class KeypadInputTest {

    private fun type(decimals: Int, vararg keys: String): String =
        keys.fold("") { acc, k -> KeypadInput.append(acc, k, decimals) }

    @Test fun `decimal key is disabled for zero-decimal currencies`() {
        assertFalse(KeypadInput.decimalAllowed(FxCurrencies.decimals("UZS")))
        assertFalse(KeypadInput.decimalAllowed(FxCurrencies.decimals("¥")))
        assertTrue(KeypadInput.decimalAllowed(FxCurrencies.decimals("$")))
        assertEquals("125", type(0, "1", "2", ".", "5"))
    }

    @Test fun `fraction digits are capped at the currency decimals`() {
        assertEquals("12.34", type(2, "1", "2", ".", "3", "4", "5"))
        assertEquals("0.5", type(2, ".", "5"))
        assertEquals("1.5", type(2, "1", ".", ".", "5"))
    }

    @Test fun `triple zero key`() {
        assertEquals("25000", type(0, "2", "5", "000"))
        assertEquals("", type(0, "000"))
        assertEquals("0", type(0, "0", "000"))
        assertEquals("1.00", type(2, "1", ".", "000"))
        assertEquals("1+", type(0, "1", "+", "000").let { it })
    }

    @Test fun `leading zero is replaced and operators do not stack`() {
        assertEquals("7", type(0, "0", "7"))
        assertEquals("5×", type(0, "5", "+", "×"))
        assertEquals("", type(0, "+"))
        assertEquals("5−3", type(2, "5", ".", "−", "3"))
    }

    @Test fun `length is capped`() {
        val long = type(0, *Array(30) { "9" })
        assertEquals(KeypadInput.MAX_LENGTH, long.length)
    }

    @Test fun `zero-decimal values round half up`() {
        assertEquals(1_300L, KeypadInput.roundMinor(1_250L, 0))
        assertEquals(1_200L, KeypadInput.roundMinor(1_249L, 0))
        assertEquals(1_249L, KeypadInput.roundMinor(1_249L, 2))
        assertEquals(3_33L, KeypadInput.evaluateMinor("10÷3", 2))
        assertEquals(3_00L, KeypadInput.evaluateMinor("10÷3", 0))
    }

    @Test fun `equals and currency switch round to the currency`() {
        assertEquals("3", KeypadInput.equals("10÷3", 0))
        assertEquals("3.33", KeypadInput.equals("10÷3", 2))
        assertEquals("13", KeypadInput.fitToDecimals("12.5", 0))
        assertEquals("12.5", KeypadInput.fitToDecimals("12.5", 2))
        assertEquals("125000", KeypadInput.fitToDecimals("125000", 0))
    }

    @Test fun `plain never uses scientific notation`() {
        assertEquals("125000000", KeypadInput.plain(125_000_000_00L))
        assertEquals("19.5", KeypadInput.plain(19_50L))
        assertEquals("", KeypadInput.plain(0L))
    }
}
