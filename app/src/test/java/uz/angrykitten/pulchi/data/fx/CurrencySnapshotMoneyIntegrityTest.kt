package uz.angrykitten.pulchi.data.fx

import org.junit.Assert.assertEquals
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.usecase.CalculateNetWorthUseCase

class CurrencySnapshotMoneyIntegrityTest {

    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0, "EUR" to 0.9), fetchedAtMs = 1L)
    private val usd = Wallet(id = 1, name = "Dollars", icon = "", currency = "$", exchangeRateToBase = 12_700.0)
    private val uzs = Wallet(id = 2, name = "Cash", icon = "", currency = "UZS", exchangeRateToBase = 1.0)

    private fun transfer(minor: Long, from: Long, to: Long, target: Long? = null) = Transaction(
        id = 1, amountMinor = minor, type = TransactionType.TRANSFER, categoryId = 1, date = 0L,
        walletId = from, transferTargetWalletId = to, transferTargetAmountMinor = target
    )

    @Test
    fun `transfer credit uses the stored target amount instead of today's rate`() {
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs), table)
        // The bank actually gave 125,000 UZS for $10 that day (today's rate would say 127,000).
        val tx = transfer(10_00, from = 1, to = 2, target = 125_000_00)
        assertEquals(125_000_00L, fx.transferCreditMinor(tx))
        assertEquals(125_000_00L, fx.walletBalanceMinor(uzs, listOf(tx)))
        assertEquals(-10_00L, fx.walletBalanceMinor(usd, listOf(tx)))
    }

    @Test
    fun `legacy transfer without stored target amount still converts at the snapshot rate`() {
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs), table)
        assertEquals(127_000_00L, fx.transferCreditMinor(transfer(10_00, from = 1, to = 2)))
    }

    @Test
    fun `wallet-linked loan events move the wallet balance in both directions`() {
        val events = listOf(
            LoanEvent(id = 1, personKey = "ali", debtId = 1, kind = LoanEventKind.LENT, amountMinor = 500_000_00, date = 0, currency = "UZS", walletId = 2),
            LoanEvent(id = 2, personKey = "ali", debtId = 1, kind = LoanEventKind.RECEIVED, amountMinor = 200_000_00, date = 1, currency = "UZS", walletId = 2),
            LoanEvent(id = 3, personKey = "bob", debtId = 2, kind = LoanEventKind.BORROWED, amountMinor = 100_00, date = 2, currency = "$", walletId = 1),
            LoanEvent(id = 4, personKey = "bob", debtId = 2, kind = LoanEventKind.PAID, amountMinor = 40_00, date = 3, currency = "$", walletId = 1),
            // Not linked to a wallet: never touches balances.
            LoanEvent(id = 5, personKey = "cat", debtId = 3, kind = LoanEventKind.LENT, amountMinor = 999_00, date = 4, currency = "UZS")
        )
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs.copy(startingBalanceMinor = 1_000_000_00)), table, events)
        assertEquals(700_000_00L, fx.walletBalanceMinor(uzs.copy(startingBalanceMinor = 1_000_000_00), emptyList()))
        assertEquals(60_00L, fx.walletBalanceMinor(usd, emptyList()))
        // A $ loan paid out of a UZS wallet is converted into the wallet's currency.
        val cross = CurrencySnapshot(
            "UZS", listOf(uzs), table,
            listOf(LoanEvent(personKey = "x", debtId = null, kind = LoanEventKind.LENT, amountMinor = 10_00, date = 0, currency = "$", walletId = 2))
        )
        assertEquals(-127_000_00L, cross.walletBalanceMinor(uzs, emptyList()))
        // Legacy (null snapshot) math ignores loans.
        assertEquals(0L, CurrencySnapshot.walletBalanceMinor(usd, emptyList(), null))
    }

    @Test
    fun `loans are not income or expense - only the balance moves`() {
        val events = listOf(
            LoanEvent(personKey = "ali", debtId = 1, kind = LoanEventKind.LENT, amountMinor = 100_00, date = 0, currency = "UZS", walletId = 2)
        )
        val fx = CurrencySnapshot("UZS", listOf(uzs), table, events)
        val txs = emptyList<Transaction>()
        assertEquals(0, fx.toBase(txs).count { it.type == TransactionType.EXPENSE })
        assertEquals(-100_00L, fx.walletBalanceMinor(uzs, txs))
    }

    @Test
    fun `debts goals and loans in other currencies convert to base`() {
        val fx = CurrencySnapshot("UZS", listOf(uzs), table)
        val debt = Debt(name = "Ali", totalAmountMinor = 100_00, remainingAmountMinor = 50_00, currency = "$")
        assertEquals(1_270_000_00L, fx.debtTotalBaseMinor(debt))
        assertEquals(635_000_00L, fx.debtRemainingBaseMinor(debt))
        assertEquals(50_00L, fx.debtRemainingBaseMinor(debt.copy(currency = null))) // legacy = base
        val goal = SavingsGoal(name = "Car", targetAmountMinor = 1_000_00, savedAmountMinor = 100_00, currency = "$")
        assertEquals(1_270_000_00L, fx.goalSavedBaseMinor(goal, emptyList()))
        assertEquals(12_700_000_00L, fx.goalTargetBaseMinor(goal))
        val ev = LoanEvent(personKey = "a", debtId = null, kind = LoanEventKind.LENT, amountMinor = 1_00, date = 0, currency = "$")
        assertEquals(12_700_00L, fx.loanBaseMinor(ev))
    }

    @Test
    fun `linked goal mirrors its wallet balance and is not double counted in net worth`() {
        val savings = uzs.copy(id = 3, name = "Savings", startingBalanceMinor = 2_000_000_00)
        val wallets = listOf(uzs.copy(startingBalanceMinor = 500_000_00), savings)
        val txs = listOf(
            Transaction(id = 1, amountMinor = 300_000_00, type = TransactionType.INCOME, categoryId = 1, date = 0, walletId = 3)
        )
        val linked = SavingsGoal(id = 1, name = "Car", targetAmountMinor = 10_000_000_00, savedAmountMinor = 77, linkedWalletId = 3)
        val unlinked = SavingsGoal(id = 2, name = "Phone", targetAmountMinor = 5_000_000_00, savedAmountMinor = 100_000_00, currency = "UZS")
        val fx = CurrencySnapshot("UZS", wallets, table)

        assertEquals(2_300_000_00L, fx.goalSavedMinor(linked, txs))
        assertEquals("UZS", fx.goalCurrency(linked))

        val nw = CalculateNetWorthUseCase()(wallets, txs, listOf(linked, unlinked), emptyList(), fx)
        // Wallets 500,000 + 2,300,000; unlinked goal 100,000; linked goal NOT added again.
        assertEquals(2_900_000_00L, nw.totalAssetsMinor)
    }

    @Test
    fun `net worth converts foreign currency debts to base`() {
        val fx = CurrencySnapshot("UZS", listOf(uzs), table)
        val debts = listOf(
            Debt(name = "Bank", totalAmountMinor = 100_00, remainingAmountMinor = 100_00, direction = DebtDirection.I_OWE, currency = "$"),
            Debt(name = "Ali", totalAmountMinor = 50_000_00, remainingAmountMinor = 50_000_00, direction = DebtDirection.OWED_TO_ME, currency = "UZS")
        )
        val nw = CalculateNetWorthUseCase()(listOf(uzs), emptyList(), emptyList(), debts, fx)
        assertEquals(1_270_000_00L, nw.totalLiabilitiesMinor)
        assertEquals(50_000_00L, nw.totalAssetsMinor)
        assertEquals(50_000_00L - 1_270_000_00L, nw.netWorthBaseMinor)
    }

    @Test
    fun `wallet-linked loan keeps net worth unchanged`() {
        val wallet = uzs.copy(startingBalanceMinor = 1_000_000_00)
        val lent = LoanEvent(personKey = "ali", debtId = 1, kind = LoanEventKind.LENT, amountMinor = 300_000_00, date = 0, currency = "UZS", walletId = 2)
        val debt = Debt(id = 1, name = "Ali", totalAmountMinor = 300_000_00, remainingAmountMinor = 300_000_00, direction = DebtDirection.OWED_TO_ME, currency = "UZS")
        val before = CalculateNetWorthUseCase()(listOf(wallet), emptyList(), emptyList(), emptyList(), CurrencySnapshot("UZS", listOf(wallet), table))
        val after = CalculateNetWorthUseCase()(listOf(wallet), emptyList(), emptyList(), listOf(debt), CurrencySnapshot("UZS", listOf(wallet), table, listOf(lent)))
        assertEquals(before.netWorthBaseMinor, after.netWorthBaseMinor)
    }
}
