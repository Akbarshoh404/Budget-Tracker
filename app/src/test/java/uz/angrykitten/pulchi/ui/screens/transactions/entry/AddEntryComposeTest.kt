package uz.angrykitten.pulchi.ui.screens.transactions.entry

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.ui.components.PulchiCalculatorKeypad
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

/**
 * The add sheet's happy path at the UI level, under Robolectric. The full AddEditTransactionSheet
 * needs Hilt ViewModels (receipts, split-with-friends), so this drives the sheet's real stateless
 * pieces — [EntryAmountHeader] + [PulchiCalculatorKeypad] — wired to [EntryFormState] exactly as the
 * sheet wires them, and checks what Save would hand to `TransactionsViewModel.saveEntry`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AddEntryComposeTest {

    @get:Rule val compose = createComposeRule()

    private val cash = Wallet(id = 1, name = "Cash", icon = "", currency = "UZS")
    private val card = Wallet(id = 2, name = "Card", icon = "", currency = "$", exchangeRateToBase = 12_500.0)
    private val env = EntryEnv(listOf(cash, card), "UZS", PulchiTestEnv.DEFAULT_TABLE)
    private val foodId = 10L
    private var plans = mutableListOf<EntrySavePlan?>()

    @Composable
    private fun AddSheetUnderTest(initial: EntryFormState) {
        var form by remember { mutableStateOf(initial.withInitialWallets(env)) }
        val amounts = form.amounts(env)
        PulchiTheme(darkTheme = true) {
            Column {
                EntryAmountHeader(
                    form = form,
                    amounts = amounts,
                    heroColor = Color.White,
                    compact = false,
                    onClear = { form = form.clearAmount() },
                    onFocusMain = { form = form.withFocus(AmountTarget.Main) },
                    onCurrencyClick = {}
                )
                PulchiCalculatorKeypad(
                    onInput = { form = form.withKey(it, env) },
                    onBackspace = { form = form.withBackspace(env) },
                    onEquals = { form = form.withEquals(env) },
                    hasPendingExpression = KeypadInput.hasOperator(form.focusedExpr()),
                    allowDecimal = KeypadInput.decimalAllowed(form.decimalsFor(form.focus, env))
                )
                Button(
                    onClick = { plans += form.buildPlan(env, repayDirection = null, fallbackCategoryId = foodId, now = 1L) },
                    enabled = form.isValid(env, null)
                ) { Text("Save") }
            }
        }
    }

    private fun key(label: String) = compose.onNodeWithContentDescription(label).performClick()

    private fun shown(minor: Long, currency: String) = MoneyFormatter.format(Money(minor), currency)

    @Test
    fun `typing an amount on the keypad and saving emits an insert plan`() {
        compose.setContent { AddSheetUnderTest(EntryFormState(categoryId = foodId, dateMillis = 5L)) }
        compose.onNodeWithText("Save").assertIsNotEnabled()

        key("2"); key("5"); key("000")
        compose.onNodeWithText(shown(25_000_00, "UZS")).assertExists()
        compose.onNodeWithText("Save").assertIsEnabled().performClick()

        val plan = plans.single() as EntrySavePlan.Insert
        assertEquals(25_000_00L, plan.tx.amountMinor)
        assertEquals(cash.id, plan.tx.walletId)
        assertEquals(foodId, plan.tx.categoryId)
        assertEquals(5L, plan.tx.date)
        assertNull(plan.tx.originalCurrency)
    }

    @Test
    fun `calculator keys evaluate, backspace edits and clear resets`() {
        compose.setContent { AddSheetUnderTest(EntryFormState(categoryId = foodId, dateMillis = 5L)) }
        key("1"); key("2"); key("Multiply"); key("3")
        // Pending expression is previewed; the hero shows the running result.
        compose.onNodeWithText("12×3").assertExists()
        compose.onNodeWithText(shown(36_00, "UZS")).assertExists()
        key("Equals")
        compose.onNodeWithText(shown(36_00, "UZS")).assertExists()
        key("Delete")
        compose.onNodeWithText(shown(3_00, "UZS")).assertExists()

        compose.onNodeWithContentDescription("Clear amount").performClick()
        compose.onNodeWithText(shown(0, "UZS")).assertExists()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `whole-unit currency swaps the decimal key for 000`() {
        // UZS has no decimals: the keypad's smart key shows "000" instead of a dead ".".
        compose.setContent { AddSheetUnderTest(EntryFormState(categoryId = foodId, dateMillis = 5L)) }
        compose.onNodeWithContentDescription(".").assertDoesNotExist()
        compose.onNodeWithContentDescription("000").assertIsEnabled()
    }

    @Test
    fun `dollar wallet takes two decimals and saves cents`() {
        val usd = EntryFormState(categoryId = foodId, dateMillis = 5L, walletId = card.id, walletTouched = true)
        compose.setContent { AddSheetUnderTest(usd) }
        compose.onNodeWithContentDescription(".").assertIsEnabled()
        key("4"); key("."); key("9"); key("9"); key("9") // third decimal is ignored
        compose.onNodeWithText(shown(4_99, "$")).assertExists()
        compose.onNodeWithText("Save").performClick()
        val plan = plans.single() as EntrySavePlan.Insert
        assertEquals(4_99L, plan.tx.amountMinor)
        assertEquals(card.id, plan.tx.walletId)
        assertTrue(plan.tagIds.isEmpty())
    }
}
