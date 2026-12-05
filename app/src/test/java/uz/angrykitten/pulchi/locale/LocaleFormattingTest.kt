package uz.angrykitten.pulchi.locale

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.ui.components.CalculatorEvaluator
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryEnv
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryFormState
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntrySavePlan
import uz.angrykitten.pulchi.ui.screens.transactions.entry.KeypadInput
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.groupThousands
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.plainAmount
import java.util.Locale

/**
 * Money display, amount input and the calculator keypad must give identical results whatever the
 * phone's language: the primary user runs English, Russian or Uzbek (Latin), and ru/uz use a
 * decimal COMMA and a space / dot for grouping in java.text defaults. Every case runs per locale.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LocaleFormattingTest(private val tag: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = listOf(arrayOf<Any>("en-US"), arrayOf<Any>("ru-RU"), arrayOf<Any>("uz-Latn-UZ"))
    }

    private lateinit var saved: Locale

    @Before
    fun setLocale() {
        saved = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(tag))
    }

    @After
    fun restoreLocale() = Locale.setDefault(saved)

    @Test
    fun `money is always formatted with comma grouping and a dot decimal`() {
        assertEquals("1,234,568 UZS", MoneyFormatter.format(Money(1_234_567_89), "UZS"))
        assertEquals("$1,234,567.89", MoneyFormatter.format(Money(1_234_567_89), "$"))
        assertEquals("-$0.05", MoneyFormatter.format(Money(-5), "$"))
        assertEquals("+12,500 UZS", MoneyFormatter.format(Money(12_500_00), "UZS", showPlus = true))
        val parts = MoneyFormatter.splitParts(Money(9_876_543_21), "$")
        assertEquals("9,876,543" to ".21", parts.integer to parts.fraction)
    }

    @Test
    fun `keypad builds, evaluates and rounds amounts the same way`() {
        val typed = listOf("1", "2", ".", "5").fold("") { e, k -> KeypadInput.append(e, k, decimals = 2) }
        assertEquals("12.5", typed)
        assertEquals(12_50L, KeypadInput.evaluateMinor(typed, 2))
        assertEquals("36", KeypadInput.equals("12×3", 0))
        assertEquals("2.5", KeypadInput.equals("10÷4", 2))
        assertEquals("3", KeypadInput.equals("10÷4", 0)) // UZS: whole units, half-up
        assertEquals("13", KeypadInput.fitToDecimals("12.5", 0))
        assertEquals("12700000", KeypadInput.plain(12_700_000_00))
        assertEquals("19.5", plainAmount(19_50))
    }

    @Test
    fun `calculator reads a decimal comma and writes a dot`() {
        assertEquals(3.5, CalculatorEvaluator.evaluate("2,5+1"), 1e-9)
        assertEquals(2.5, CalculatorEvaluator.evaluate("10÷4"), 1e-9)
        assertEquals("2.5", CalculatorEvaluator.formatResult(2.5))
        assertEquals("1234567.89", CalculatorEvaluator.formatResult(1_234_567.891))
        assertEquals("0", CalculatorEvaluator.formatResult(Double.NaN))
    }

    @Test
    fun `amount fields clean and parse typed text identically`() {
        assertEquals("1,250,000.5", groupThousands("1250000.5"))
        assertEquals("12.5", cleanAmountInput("12,5"))          // comma-decimal keyboard
        assertEquals("1250000", cleanAmountInput("1,250,000"))  // grouping commas
        assertEquals("1250000.55", cleanAmountInput("1 250 000.559"))
        assertEquals(1_250_000_50L, parseAmountMinor("1250000.5"))
        assertEquals(12_50L, Money.fromMajorString("12,50").minorUnits)
    }

    @Test
    fun `exchange rates display with a dot and comma grouping`() {
        assertEquals("12,700", FxFormat.rate(12_700.0))
        assertEquals("1.08", FxFormat.rate(1.08))
        assertEquals("0.0000787", FxFormat.rate(0.0000787))
        assertEquals("0.0000787", FxFormat.rateInput(0.0000787))
        assertEquals("12700", FxFormat.rateInput(12_700.0))
    }

    @Test
    fun `an entry typed on the keypad in dollars saves the same amount in every locale`() {
        val cash = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS")
        val env = EntryEnv(listOf(cash), "UZS", PulchiTestEnv.DEFAULT_TABLE)
        val form = listOf("1", "0", ".", "5", "×", "2", "=")
            .fold(EntryFormState(categoryId = 3, dateMillis = 1).withInitialWallets(env).withEntryCurrency("$", env)) { f, k ->
                if (k == "=") f.withEquals(env) else f.withKey(k, env)
            }
        assertEquals("21", form.amountExpr)
        val plan = form.buildPlan(env, null, fallbackCategoryId = 3, now = 1) as EntrySavePlan.Insert
        assertEquals(21_00L, plan.tx.originalAmountMinor)
        assertEquals("$", plan.tx.originalCurrency)
        assertEquals(21_00L * 12_500, plan.tx.amountMinor)
    }
}
