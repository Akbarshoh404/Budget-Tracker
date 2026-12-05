package uz.angrykitten.pulchi.ui.screens.goals

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.goals.debt.groupLoanPeople

/** Editing history entries from the person sheet and currency-scoped repayments (in-memory Room). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoanEntryEditTest {

    private lateinit var db: AppDatabase
    private lateinit var loans: LoanRepository
    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0), fetchedAtMs = 1L)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        loans = LoanRepository(db, db.loanContactDao(), db.loanEventDao(), db.debtDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `repayment only pays down loans in its own currency`() = runBlocking {
        val usd = loans.recordLoan("Aziz", DebtDirection.OWED_TO_ME, 200_00, 1L, null, "", currency = "$")
        val uzs = loans.recordLoan("Aziz", DebtDirection.OWED_TO_ME, 500_000_00, 2L, null, "", currency = "UZS")

        val applied = loans.recordRepayment("Aziz", DebtDirection.OWED_TO_ME, 300_000_00, 3L, "", currency = "UZS")
        assertEquals(300_000_00L, applied)
        assertEquals(200_00L, db.debtDao().getById(usd)!!.remainingAmountMinor)
        assertEquals(200_000_00L, db.debtDao().getById(uzs)!!.remainingAmountMinor)

        val fx = CurrencySnapshot("UZS", emptyList(), table)
        val aziz = groupLoanPeople(db.debtDao().getAllOnce(), fx = fx, nowMs = 0L).single()
        assertEquals(listOf(CurrencyAmount("UZS", 200_000_00), CurrencyAmount("$", 200_00)), aziz.owedToMeByCurrency)
        assertEquals(200_000_00L + 2_540_000_00L, aziz.owedToMeMinor)
    }

    @Test
    fun `editing an origin entry moves the loan total, currency and due date but keeps repayments`() = runBlocking {
        val debtId = loans.recordLoan("Bob", DebtDirection.I_OWE, 100_00, 1L, null, "", currency = "UZS")
        loans.recordRepaymentOnDebt(debtId, 30_00, 2L)
        val origin = db.loanEventDao().getAll().first { it.kind == LoanEventKind.BORROWED }

        // Typo fix: it was $150, not 100 so'm, and due on day 99.
        val wallet = db.walletDao().insert(Wallet(name = "Dollars", icon = "", currency = "$"))
        loans.updateEvent(origin.id, 150_00, 5L, " fixed ", "$", wallet, dueDate = 99L)

        val debt = db.debtDao().getById(debtId)!!
        assertEquals(150_00L, debt.totalAmountMinor)
        assertEquals(120_00L, debt.remainingAmountMinor) // 30 already repaid stays repaid
        assertEquals("$", debt.currency)
        assertEquals(99L, debt.dueDate)
        val events = db.loanEventDao().getAll()
        val edited = events.first { it.id == origin.id }
        assertEquals(150_00L, edited.amountMinor)
        assertEquals(5L, edited.date)
        assertEquals("fixed", edited.note)
        assertEquals(wallet, edited.walletId)
        // The loan's repayment is relabelled to the corrected currency.
        assertEquals("$", events.first { it.kind == LoanEventKind.PAID }.currency)
    }

    @Test
    fun `editing a repayment amount pays down or gives back the difference, capped at what is open`() = runBlocking {
        val debtId = loans.recordLoan("Cat", DebtDirection.OWED_TO_ME, 100_00, 1L, null, "", currency = "$")
        loans.recordRepaymentOnDebt(debtId, 40_00, 2L)
        val repayment = db.loanEventDao().getAll().first { it.kind == LoanEventKind.RECEIVED }

        loans.updateEvent(repayment.id, 25_00, 2L, "", "UZS", null, dueDate = 123L)
        assertEquals(75_00L, db.debtDao().getById(debtId)!!.remainingAmountMinor)
        val after = db.loanEventDao().getById(repayment.id)!!
        assertEquals(25_00L, after.amountMinor)
        assertEquals("$", after.currency) // a repayment keeps its loan's currency
        assertEquals(null, db.debtDao().getById(debtId)!!.dueDate) // due date ignored for repayments

        loans.updateEvent(repayment.id, 500_00, 2L, "", "$", null, null)
        assertEquals(0L, db.debtDao().getById(debtId)!!.remainingAmountMinor)
        assertEquals(100_00L, db.loanEventDao().getById(repayment.id)!!.amountMinor) // capped
    }
}
