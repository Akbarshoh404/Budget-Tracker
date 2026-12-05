package uz.angrykitten.pulchi.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.testing.major

/** LoanRepository: record / repay / edit / delete per currency, and that balances never drift. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LoanRepositoryCurrencyTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: LoanRepository

    @Before
    fun setUp() {
        db = inMemoryDb()
        repo = LoanRepository(db, db.loanContactDao(), db.loanEventDao(), db.debtDao())
    }

    @After
    fun tearDown() = db.close()

    private suspend fun debts(): Map<Long, Debt> = db.debtDao().getAllOnce().associateBy { it.id }

    @Test
    fun `recording creates one contact per person key and an origin event in the loan currency`(): Unit = runBlocking {
        val d1 = repo.recordLoan(" Ali ", DebtDirection.OWED_TO_ME, major(100_000), 1, dueDate = 9, note = " lunch ", currency = "UZS", walletId = 4)
        val d2 = repo.recordLoan("ALI", DebtDirection.I_OWE, major(20), 2, null, "", currency = "$")
        assertEquals(1, db.loanContactDao().getAll().size)
        assertEquals("Ali", db.loanContactDao().getAll().single().name)
        val events = db.loanEventDao().getAll().associateBy { it.debtId }
        with(events.getValue(d1)) {
            assertEquals(LoanEventKind.LENT, kind)
            assertEquals("ali", personKey)
            assertEquals("lunch", note)
            assertEquals("UZS", currency)
            assertEquals(4L, walletId)
        }
        assertEquals(LoanEventKind.BORROWED, events.getValue(d2).kind)
        assertEquals("$", debts().getValue(d2).currency)
        assertEquals(9L, debts().getValue(d1).dueDate)
    }

    @Test
    fun `repayment spreads oldest first within its currency, includes legacy loans, caps at what is open`(): Unit = runBlocking {
        val old = repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(30), 1, null, "", currency = "$")
        val legacy = db.debtDao().insert(Debt(name = "ali", totalAmountMinor = major(10), remainingAmountMinor = major(10), direction = DebtDirection.OWED_TO_ME, currency = null))
        val uzs = repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(100_000), 3, null, "", currency = "UZS")
        val newer = repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(50), 4, null, "", currency = "$")
        val mine = repo.recordLoan("Ali", DebtDirection.I_OWE, major(70), 5, null, "", currency = "$")

        val applied = repo.recordRepayment("ali", DebtDirection.OWED_TO_ME, major(100), 6, "", currency = "$", walletId = 2)
        assertEquals(major(90), applied) // 30 + 10 (legacy) + 50
        val d = debts()
        assertEquals(0L, d.getValue(old).remainingAmountMinor)
        assertEquals(0L, d.getValue(legacy).remainingAmountMinor)
        assertEquals(0L, d.getValue(newer).remainingAmountMinor)
        assertEquals(major(100_000), d.getValue(uzs).remainingAmountMinor)
        assertEquals(major(70), d.getValue(mine).remainingAmountMinor) // other direction untouched
        val ev = db.loanEventDao().getAll().single { it.kind == LoanEventKind.RECEIVED }
        assertNull("spread over several loans → no single debt id", ev.debtId)
        assertEquals(major(90), ev.amountMinor)
        assertEquals("$", ev.currency)
        assertEquals(2L, ev.walletId)

        assertEquals(0L, repo.recordRepayment("ali", DebtDirection.OWED_TO_ME, major(5), 7, "", currency = "$"))
        assertEquals(0L, repo.recordRepayment("ali", DebtDirection.OWED_TO_ME, 0L, 7, "", currency = "UZS"))
        assertEquals(1, db.loanEventDao().getAll().count { it.kind == LoanEventKind.RECEIVED })
    }

    @Test
    fun `deleting a spread repayment gives it back newest first, restore re-applies nothing twice`(): Unit = runBlocking {
        val a = repo.recordLoan("Vali", DebtDirection.I_OWE, major(40), 1, null, "", currency = "$")
        val b = repo.recordLoan("Vali", DebtDirection.I_OWE, major(40), 2, null, "", currency = "$")
        repo.recordRepayment("Vali", DebtDirection.I_OWE, major(60), 3, "", currency = "$")
        assertEquals(listOf(0L, major(20)), listOf(debts().getValue(a).remainingAmountMinor, debts().getValue(b).remainingAmountMinor))
        val paid = db.loanEventDao().getAll().single { it.kind == LoanEventKind.PAID }

        val snap = repo.deleteEventUndoable(paid)
        // 60 back: newest (b) first up to its room (20), then a (40).
        assertEquals(listOf(major(40), major(40)), listOf(debts().getValue(a).remainingAmountMinor, debts().getValue(b).remainingAmountMinor))
        assertTrue(db.loanEventDao().getAll().none { it.kind == LoanEventKind.PAID })

        repo.restore(snap)
        assertEquals(listOf(0L, major(20)), listOf(debts().getValue(a).remainingAmountMinor, debts().getValue(b).remainingAmountMinor))
        assertEquals(paid, db.loanEventDao().getById(paid.id))
    }

    @Test
    fun `repayment on one debt is capped and stamped with that debt's currency`(): Unit = runBlocking {
        val d = repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(25), 1, null, "", currency = "€")
        assertEquals(major(25), repo.recordRepaymentOnDebt(d, major(40), date = 2, walletId = 3))
        assertEquals(0L, repo.recordRepaymentOnDebt(d, major(1), date = 3))
        assertEquals(0L, repo.recordRepaymentOnDebt(999, major(1)))
        val ev = db.loanEventDao().getAll().single { it.kind == LoanEventKind.RECEIVED }
        assertEquals(d, ev.debtId)
        assertEquals("€", ev.currency)
        assertEquals(major(25), ev.amountMinor)
    }

    @Test
    fun `editing a repayment down gives back on the same loan, up is capped by what is open`(): Unit = runBlocking {
        val d = repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(100), 1, dueDate = 7, note = "", currency = "$")
        repo.recordRepaymentOnDebt(d, major(30), date = 2)
        val ev = db.loanEventDao().getAll().single { it.kind == LoanEventKind.RECEIVED }

        val down = repo.updateEvent(ev.id, major(10), 3, "less", currency = "UZS", walletId = 8, dueDate = 99)!!
        assertEquals(major(10), down.amountMinor)
        assertEquals("$", down.currency) // a repayment always stays in its loan's currency
        assertEquals(8L, down.walletId)
        assertEquals(major(90), debts().getValue(d).remainingAmountMinor)
        assertEquals(7L, debts().getValue(d).dueDate) // dueDate is ignored for repayments

        val up = repo.updateEvent(ev.id, major(500), 4, "more", currency = "$", walletId = null, dueDate = null)!!
        assertEquals(major(100), up.amountMinor) // 10 already + the 90 still open
        assertEquals(0L, debts().getValue(d).remainingAmountMinor)

        assertNull(repo.updateEvent(12_345, major(1), 1, "", null, null, null))
        assertEquals(up, repo.updateEvent(ev.id, 0L, 5, "ignored", "$", null, null)) // non-positive: unchanged
    }

    @Test
    fun `deleting a person removes their loans and history and restore brings everything back`(): Unit = runBlocking {
        repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(10), 1, null, "", currency = "$")
        repo.recordLoan("Vali", DebtDirection.I_OWE, major(20), 1, null, "", currency = "$")
        repo.recordRepayment("Ali", DebtDirection.OWED_TO_ME, major(4), 2, "", currency = "$")
        val snap = repo.deleteContactUndoable("ali")
        assertEquals(listOf("Vali"), db.debtDao().getAllOnce().map { it.name })
        assertTrue(db.loanEventDao().getAll().none { it.personKey == "ali" })
        assertEquals(listOf("vali"), db.loanContactDao().getAll().map { it.nameKey })

        repo.restore(snap)
        assertEquals(setOf("Ali", "Vali"), db.debtDao().getAllOnce().map { it.name }.toSet())
        assertEquals(major(6), db.debtDao().getAllOnce().single { it.name == "Ali" }.remainingAmountMinor)
        assertEquals(2, db.loanEventDao().getAll().count { it.personKey == "ali" })
        assertEquals(2, db.loanContactDao().getAll().size)
    }

    @Test
    fun `renaming a contact onto an existing one merges them`(): Unit = runBlocking {
        repo.recordLoan("Ali", DebtDirection.OWED_TO_ME, major(10), 1, null, "", currency = "$")
        repo.recordLoan("Alisher", DebtDirection.OWED_TO_ME, major(20), 1, null, "", currency = "$")
        val ali = db.loanContactDao().getAll().single { it.nameKey == "ali" }
        repo.updateContact(ali.id, "alisher", phone = "+998", note = "")
        val contacts = db.loanContactDao().getAll()
        assertEquals(1, contacts.size)
        assertEquals("+998", contacts.single().phone)
        assertTrue(db.loanEventDao().getAll().all { it.personKey == "alisher" })
        assertTrue(db.debtDao().getAllOnce().all { it.name.lowercase() == "alisher" })
    }
}
