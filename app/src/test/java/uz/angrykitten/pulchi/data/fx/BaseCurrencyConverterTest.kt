package uz.angrykitten.pulchi.data.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.usecase.CalculateNetWorthUseCase

class BaseCurrencyConverterTest {

    private val table = RateTable(mapOf("USD" to 1.0, "UZS" to 12_700.0, "EUR" to 0.9), fetchedAtMs = 1L)
    private val usd = Wallet(id = 1, name = "Dollars", icon = "", currency = "$", exchangeRateToBase = 12_700.0)
    private val uzs = Wallet(id = 2, name = "Cash", icon = "", currency = "UZS", exchangeRateToBase = 1.0)

    private fun tx(id: Long, minor: Long, type: TransactionType, wallet: Long?, target: Long? = null, fee: Long = 0) =
        Transaction(id = id, amountMinor = minor, type = type, categoryId = 1, date = 0L,
            walletId = wallet, transferTargetWalletId = target, transferFeeMinor = fee)

    @Test
    fun `ten dollar expense in USD wallet is 127000 UZS in a UZS base`() {
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs), table)
        val expense = tx(1, 10_00, TransactionType.EXPENSE, wallet = 1)
        assertEquals(127_000_00L, fx.baseMinor(expense))
        assertEquals(127_000_00L, fx.toBase(expense).amountMinor)
    }

    @Test
    fun `falls back to the rate table when the wallet rate was never set`() {
        val unsynced = usd.copy(exchangeRateToBase = 1.0)
        val fx = CurrencySnapshot("UZS", listOf(unsynced), table)
        assertEquals(127_000_00L, fx.baseMinor(tx(1, 10_00, TransactionType.EXPENSE, wallet = 1)))
    }

    @Test
    fun `manual wallet rate wins over the table`() {
        val fx = CurrencySnapshot("UZS", listOf(usd.copy(exchangeRateToBase = 12_000.0)), table)
        assertEquals(120_000_00L, fx.baseMinor(tx(1, 10_00, TransactionType.EXPENSE, wallet = 1)))
    }

    @Test
    fun `same-currency wallet ignores a stale stored rate`() {
        val fx = CurrencySnapshot("UZS", listOf(uzs.copy(exchangeRateToBase = 0.0000787)), table)
        assertEquals(5_000_00L, fx.baseMinor(tx(1, 5_000_00, TransactionType.EXPENSE, wallet = 2)))
    }

    @Test
    fun `null or unknown wallet is treated as base currency`() {
        val fx = CurrencySnapshot("UZS", listOf(usd), table)
        assertEquals(10_00L, fx.baseMinor(tx(1, 10_00, TransactionType.EXPENSE, wallet = null)))
        assertEquals(10_00L, fx.baseMinor(tx(2, 10_00, TransactionType.EXPENSE, wallet = 99)))
    }

    @Test
    fun `mixed list totals sum in base currency`() {
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs), table)
        val total = fx.toBase(listOf(
            tx(1, 10_00, TransactionType.EXPENSE, wallet = 1),
            tx(2, 50_000_00, TransactionType.EXPENSE, wallet = 2)
        )).sumOf { it.amountMinor }
        assertEquals(177_000_00L, total)
    }

    @Test
    fun `transfer between currencies credits the target in its own currency`() {
        val fx = CurrencySnapshot("UZS", listOf(usd, uzs), table)
        val transfer = tx(1, 10_00, TransactionType.TRANSFER, wallet = 1, target = 2, fee = 1_00)
        assertEquals(127_000_00L, fx.transferCreditMinor(transfer))
        assertEquals(12_700_00L, fx.transferFeeBaseMinor(transfer))

        val txs = listOf(transfer)
        assertEquals(-11_00L, fx.walletBalanceMinor(usd, txs))
        assertEquals(127_000_00L, fx.walletBalanceMinor(uzs, txs))
        // Back the other way: 127,000 UZS → $10.
        val back = tx(2, 127_000_00, TransactionType.TRANSFER, wallet = 2, target = 1)
        assertEquals(10_00L, fx.transferCreditMinor(back))
    }

    @Test
    fun `same-currency transfer credits the raw amount`() {
        val usd2 = usd.copy(id = 3)
        val fx = CurrencySnapshot("UZS", listOf(usd, usd2), table)
        assertEquals(10_00L, fx.transferCreditMinor(tx(1, 10_00, TransactionType.TRANSFER, wallet = 1, target = 3)))
    }

    @Test
    fun `net worth only loses the transfer fee on a cross-currency transfer`() {
        val start = listOf(usd.copy(startingBalanceMinor = 100_00), uzs)
        val fx = CurrencySnapshot("UZS", start, table)
        val txs = listOf(tx(1, 10_00, TransactionType.TRANSFER, wallet = 1, target = 2, fee = 1_00))
        val nw = CalculateNetWorthUseCase()(start, txs, emptyList(), emptyList(), fx)
        // $100 = 1,270,000 UZS; minus a $1 fee = 12,700 UZS.
        assertEquals(1_270_000_00L - 12_700_00L, nw.netWorthBaseMinor)
    }

    @Test
    fun `aligner moves only empty eligible wallets to base`() {
        val emptyUsd = usd.copy(id = 10, exchangeRateToBase = 1.0)
        val usedUsd = usd.copy(id = 11)
        val fundedUsd = usd.copy(id = 12, startingBalanceMinor = 5_00)
        val targetOnly = usd.copy(id = 13)
        val txs = listOf(
            tx(1, 1_00, TransactionType.EXPENSE, wallet = 11),
            tx(2, 1_00, TransactionType.TRANSFER, wallet = 2, target = 13)
        )
        val changed = WalletCurrencyAligner.walletsToAlign(
            listOf(emptyUsd, usedUsd, fundedUsd, targetOnly, uzs), txs, "UZS"
        ) { it.currency != "UZS" }
        assertEquals(listOf(10L), changed.map { it.id })
        assertTrue(changed.all { it.currency == "UZS" && it.exchangeRateToBase == 1.0 })
    }
}
