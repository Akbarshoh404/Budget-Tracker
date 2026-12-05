package uz.angrykitten.pulchi.ui.screens.goals

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanPerson
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanReminderMessage
import uz.angrykitten.pulchi.ui.screens.goals.debt.ReminderTemplates
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoanReminderMessageTest {

    private fun templates(lang: String): ReminderTemplates {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val conf = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
        return ReminderTemplates.from(base.createConfigurationContext(conf))
    }

    private fun dec15(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 15, 12, 0, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val usd = listOf(CurrencyAmount("$", 200_00))
    private val mixed = listOf(CurrencyAmount("$", 200_00), CurrencyAmount("UZS", 500_000_00))

    @Test
    fun `uzbek message matches the agreed wording`() {
        assertEquals(
            "Salom, Aziz! Eslatma: $200 qarz, muddati 15-dekabr. Rahmat!",
            LoanReminderMessage.build(templates("uz"), "Aziz", usd, dec15(), overdue = false)
        )
    }

    @Test
    fun `russian message uses the genitive month`() {
        assertEquals(
            "Привет, Азиз! Напоминаю: долг $200 + 500,000 UZS, срок — 15 декабря. Спасибо!",
            LoanReminderMessage.build(templates("ru"), "Азиз", mixed, dec15(), overdue = false)
        )
    }

    @Test
    fun `english message lists every currency`() {
        assertEquals(
            "Hi, Aziz! Just a friendly reminder: $200 + 500,000 UZS loan, due December 15. Thank you!",
            LoanReminderMessage.build(templates("en"), "Aziz", mixed, dec15(), overdue = false)
        )
    }

    @Test
    fun `overdue and no-due variants in every language`() {
        assertEquals(
            "Salom, Aziz! Eslatma: $200 qarz, muddati 15-dekabr edi. Rahmat!",
            LoanReminderMessage.build(templates("uz"), "Aziz", usd, dec15(), overdue = true)
        )
        assertEquals(
            "Привет, Азиз! Напоминаю про долг 500,000 UZS. Спасибо!",
            LoanReminderMessage.build(templates("ru"), " Азиз ", listOf(CurrencyAmount("UZS", 500_000_00)), null, overdue = false)
        )
        assertEquals(
            "Hi, Aziz! Just a friendly reminder: $12.50 loan, it was due December 15. Thank you!",
            LoanReminderMessage.build(templates("en"), "Aziz", listOf(CurrencyAmount("$", 12_50)), dec15(), overdue = true)
        )
    }

    @Test
    fun `split share message in all three languages`() {
        assertEquals("Salom, Aziz! «Kafe» uchun sizning ulushingiz 50,000 UZS. Rahmat!",
            LoanReminderMessage.splitShare(templates("uz"), "Aziz", 50_000_00, "UZS", "Kafe"))
        assertEquals("Привет, Азиз! Твоя доля за «Кафе» — 50,000 UZS. Спасибо!",
            LoanReminderMessage.splitShare(templates("ru"), "Азиз", 50_000_00, "UZS", "Кафе"))
        assertEquals("Hi, Aziz! Your share of «Cafe» is $15. Thank you!",
            LoanReminderMessage.splitShare(templates("en"), "Aziz", 15_00, "$", "Cafe"))
    }

    @Test
    fun `person reminder uses what they owe and the earliest due date`() {
        val now = dec15() + 20L * 24 * 3600 * 1000 // Jan 4 — the Dec 15 loan is overdue
        val loans = listOf(
            Debt(id = 1, name = "Aziz", totalAmountMinor = 200_00, remainingAmountMinor = 200_00, dueDate = dec15(), direction = DebtDirection.OWED_TO_ME, currency = "$"),
            Debt(id = 2, name = "Aziz", totalAmountMinor = 1_00, remainingAmountMinor = 1_00, dueDate = dec15() - 99L * 24 * 3600 * 1000, direction = DebtDirection.I_OWE, currency = "$")
        )
        val person = LoanPerson(
            key = "aziz", name = "Aziz", contact = null, owedToMeMinor = 200_00, iOweMinor = 1_00,
            loans = loans, events = emptyList(),
            owedToMeByCurrency = listOf(CurrencyAmount("$", 200_00)),
            netByCurrency = listOf(CurrencyAmount("$", 199_00), CurrencyAmount("UZS", -5_000_00))
        )
        assertTrue(LoanReminderMessage.canRemind(person))
        assertEquals(
            "Hi, Aziz! Just a friendly reminder: $199 loan, it was due December 15. Thank you!",
            LoanReminderMessage.forPerson(templates("en"), person, now)
        )
        val (due, overdue) = LoanReminderMessage.dueOf(person, dec15())
        assertEquals(dec15(), due)
        assertFalse("due today is not overdue", overdue)

        val owesNothing = person.copy(owedToMeByCurrency = emptyList(), netByCurrency = listOf(CurrencyAmount("$", -5_00)))
        assertFalse(LoanReminderMessage.canRemind(owesNothing))
        assertNull(LoanReminderMessage.forPerson(templates("en"), owesNothing, now))
    }
}
