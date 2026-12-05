package uz.angrykitten.pulchi.viewmodel

import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.testing.runVmTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.MainDispatcherRule
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.await
import uz.angrykitten.pulchi.testing.awaitCallback
import uz.angrykitten.pulchi.testing.major

/** Wallet balances (transfers, fees, legacy credits, loans), base total, setCurrentBalance, delete guard. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class WalletsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private lateinit var env: PulchiTestEnv
    private lateinit var cash: Wallet
    private lateinit var card: Wallet

    @After
    fun tearDown() { if (::env.isInitialized) env.close() }

    private suspend fun seed() {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        env.seed {
            cash = wallet("Cash", "UZS", startMinor = major(1_000_000))
            card = wallet("Card", "$", rateToBase = 12_500.0, startMinor = major(50))
            wallet("Old", "UZS", startMinor = major(5_000), archived = true)
            val food = category("Food")
            val salary = category("Salary", TransactionType.INCOME)
            expense(cash, food, major(100_000), date = 10)
            income(card, salary, major(20), date = 11)
            transfer(card, cash, major(10), date = 12, feeMinor = major(1), creditedMinor = major(125_000))
            // Legacy cross-currency transfer (no stored credit): 250,000 UZS → $20 at the card's rate.
            transfer(cash, card, major(250_000), date = 13)
            loanEvent("Ali", LoanEventKind.LENT, major(50_000), "UZS", cash)
            loanEvent("Ali", LoanEventKind.RECEIVED, major(2), "$", card)
        }
    }

    @Test
    fun `balances in own currency, base equivalents and active total`() = runVmTest {
        seed()
        val vm = env.walletsViewModel()
        val s = vm.uiState.await("wallets") { it.walletCount == 3 && it.baseCurrency == "UZS" }
        val c = s.itemFor(cash.id)!!
        val k = s.itemFor(card.id)!!
        // 1,000,000 − 100,000 + 125,000 − 250,000 − 50,000 (lent from cash)
        assertEquals(major(725_000), c.balanceMinor)
        assertEquals(c.balanceMinor, c.baseEquivalentMinor)
        // $50 + $20 − ($10 + $1 fee) + $20 (legacy credit) + $2 (repaid into the card)
        assertEquals(major(81), k.balanceMinor)
        assertEquals(major(81) * 12_500, k.baseEquivalentMinor)
        assertEquals(1, s.archivedWallets.size)
        // Archived wallets are not in the total.
        assertEquals(c.baseEquivalentMinor + k.baseEquivalentMinor, s.totalBaseBalanceMinor)
        assertTrue(s.canDeleteWallets)
        assertTrue(k.autoRate)
    }

    @Test
    fun `setCurrentBalance shifts the starting balance without creating a transaction`() = runVmTest {
        seed()
        val vm = env.walletsViewModel()
        vm.uiState.await { it.walletCount == 3 }
        val txCount = env.db.transactionDao().getAllOnce().size

        vm.setCurrentBalance(cash.id, major(800_000))
        val s = vm.uiState.await("cash corrected") { it.itemFor(cash.id)?.balanceMinor == major(800_000) }
        assertEquals(major(1_075_000), s.itemFor(cash.id)!!.wallet.startingBalanceMinor)

        vm.setCurrentBalance(card.id, major(100))
        val s2 = vm.uiState.await("card corrected") { it.itemFor(card.id)?.balanceMinor == major(100) }
        assertEquals(major(50 + 19), s2.itemFor(card.id)!!.wallet.startingBalanceMinor)
        assertEquals(txCount, env.db.transactionDao().getAllOnce().size)

        // Overdrawn targets are allowed (negative balances).
        vm.setCurrentBalance(cash.id, -major(1))
        vm.uiState.await("negative balance") { it.itemFor(cash.id)?.balanceMinor == -major(1) }
    }

    @Test
    fun `manual rate is kept and flagged, auto rate follows the table`() = runVmTest {
        seed()
        val vm = env.walletsViewModel()
        vm.uiState.await { it.walletCount == 3 }

        vm.saveWallet(card.copy(exchangeRateToBase = 13_000.0), autoRate = false, baseCurrency = "UZS")
        val manual = vm.uiState.await("manual rate") { card.id in it.manualRateWalletIds && it.itemFor(card.id)?.wallet?.exchangeRateToBase == 13_000.0 }
        val item = manual.itemFor(card.id)!!
        assertFalse(item.autoRate)
        assertEquals(13_000.0, item.wallet.exchangeRateToBase, 1e-9)
        assertEquals(item.balanceMinor * 13_000, item.baseEquivalentMinor)

        val euro = Wallet(name = "Euro", icon = "", currency = "€", exchangeRateToBase = 1.0)
        vm.saveWallet(euro, autoRate = true, baseCurrency = "UZS")
        val withEuro = vm.uiState.await("euro wallet") { s -> s.activeWallets.any { it.wallet.name == "Euro" } }
        val e = withEuro.activeWallets.first { it.wallet.name == "Euro" }
        assertTrue(e.autoRate)
        // Rate comes from the live table (bundled here), never the meaningless default 1.0.
        assertEquals(env.exchangeRates.rate("€", "UZS")!!, e.wallet.exchangeRateToBase, 1e-6)

        // Base-currency wallets are always stored at 1.0, even if a rate was typed.
        vm.saveWallet(cash.copy(exchangeRateToBase = 7.0), autoRate = false, baseCurrency = "UZS")
        vm.uiState.await("base wallet rate reset") { it.itemFor(cash.id)?.wallet?.exchangeRateToBase == 1.0 }
        assertFalse(cash.id in env.prefs.fxManualWalletIds.first())
    }

    @Test
    fun `the last wallet cannot be deleted`() = runVmTest {
        env = PulchiTestEnv.create(baseCurrency = "UZS")
        val only = env.seed { wallet("Cash", "UZS") }
        val vm = env.walletsViewModel()
        val s = vm.uiState.await { it.walletCount == 1 }
        assertFalse(s.canDeleteWallets)
        val ok = awaitCallback<Boolean>("delete") { done -> vm.deleteWallet(only.id, null, done) }
        assertFalse(ok)
        assertEquals(1, env.db.walletDao().count())
    }

    @Test
    fun `deleting a wallet with a move target reports success and clears its manual-rate flag`() = runVmTest {
        seed()
        val vm = env.walletsViewModel()
        vm.uiState.await { it.walletCount == 3 }
        env.prefs.setWalletManualRate(card.id, manual = true)
        assertEquals(3, vm.walletUsage(card.id).transactions)

        val ok = awaitCallback<Boolean>("delete") { done -> vm.deleteWallet(card.id, cash.id, done) }
        assertTrue(ok)
        val s = vm.uiState.await("card gone") { it.walletCount == 2 }
        assertFalse(card.id in env.prefs.fxManualWalletIds.first())
        assertTrue(env.db.transactionDao().getAllOnce().none { it.walletId == card.id || it.transferTargetWalletId == card.id })
        assertTrue(s.itemFor(card.id) == null)
    }
}
