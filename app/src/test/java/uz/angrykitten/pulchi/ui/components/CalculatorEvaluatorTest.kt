package uz.angrykitten.pulchi.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorEvaluatorTest {

    @Test
    fun `evaluates arithmetic expressions respecting order of operations`() {
        assertEquals(14.0, CalculatorEvaluator.evaluate("2+3*4"), 0.0001)
        assertEquals(12.5, CalculatorEvaluator.evaluate("25/2"), 0.0001)
        assertEquals(15.0, CalculatorEvaluator.evaluate("20-5"), 0.0001)
        assertEquals(0.0, CalculatorEvaluator.evaluate("10/0"), 0.0001)
    }

    @Test
    fun `evaluates plain decimal numbers cleanly`() {
        assertEquals(19.99, CalculatorEvaluator.evaluate("19.99"), 0.0001)
        assertEquals(25000.0, CalculatorEvaluator.evaluate("25000"), 0.0001)
    }

    @Test
    fun `equals result is locale independent and round trips`() {
        val ru = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ru-RU"))
            val r = CalculatorEvaluator.formatResult(CalculatorEvaluator.evaluate("10÷4"))
            assertEquals("2.5", r)
            assertEquals(2.5, CalculatorEvaluator.evaluate(r), 0.0001)
            assertEquals("33333.33", CalculatorEvaluator.formatResult(CalculatorEvaluator.evaluate("100000÷3")))
            assertEquals("25000", CalculatorEvaluator.formatResult(25000.0))
        } finally {
            java.util.Locale.setDefault(ru)
        }
    }

    @Test
    fun `decimal comma is read as a decimal point`() {
        assertEquals(2.5, CalculatorEvaluator.evaluate("2,5"), 0.0001)
    }
}
