package uz.angrykitten.pulchi.data.local

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.testing.PulchiTestEnv
import uz.angrykitten.pulchi.testing.Seeder
import uz.angrykitten.pulchi.testing.inMemoryDb
import uz.angrykitten.pulchi.testing.major
import kotlin.random.Random

/**
 * The hand-written aggregate SQL (UNION ALL balance rows, bucketed CASE sums, per-wallet sums)
 * against straightforward Kotlin reference implementations over the same rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TransactionAggregateQueriesTest {

    private lateinit var db: AppDatabase
    private lateinit var seed: Seeder
    private lateinit var agg: TransactionAggregateRepository
    private lateinit var wallets: List<Wallet>

    @Before
    fun setUp() {
        db = inMemoryDb()
        seed = Seeder(db)
        agg = TransactionAggregateRepository(db.transactionDao())
    }

    @After
    fun tearDown() = db.close()

    /** Random mix incl. wallet-less rows, self-transfers, fees, stored and legacy credits. */
    private fun seedRandom(n: Int = 600, r: Random = Random(42)): List<Transaction> = runBlocking {
        val uzs = seed.wallet("Cash", "UZS", startMinor = major(10_000))
        val usd = seed.wallet("Card", "$", rateToBase = 12_500.0, startMinor = major(20))
        val usd2 = seed.wallet("Savings", "$", rateToBase = 12_500.0)
        val rub = seed.wallet("Rub", "₽", rateToBase = 125.0, archived = true)
        wallets = listOf(uzs, usd, usd2, rub)
        val food = seed.category("Food")
        val salary = seed.category("Salary", TransactionType.INCOME)
        (1..n).map { i ->
            val w = if (r.nextInt(12) == 0) null else wallets[r.nextInt(wallets.size)]
            val date = 1_000_000L + r.nextLong(0, 1_000L) * 60_000L
            val amount = r.nextLong(1, 5_000) * 100
            when (r.nextInt(10)) {
                in 0..5 -> seed.expense(w, food, amount, date)
                in 6..7 -> seed.income(w, salary, amount, date)
                else -> {
                    val from = wallets[r.nextInt(wallets.size)]
                    val to = wallets[r.nextInt(wallets.size)] // may equal from: a self-transfer
                    val credited = if (r.nextBoolean()) null else r.nextLong(1, 9_000) * 100
                    seed.transfer(from, to, amount, date, feeMinor = if (r.nextInt(3) == 0) 100L else 0L, creditedMinor = credited)
                }
            }
        }
    }

    @Test
    fun `balance rows give the same balances as the per-row math for every wallet`(): Unit = runBlocking {
        val txs = seedRandom()
        val fx = CurrencySnapshot("UZS", wallets, PulchiTestEnv.DEFAULT_TABLE)
        val inputs = agg.balanceInputsOnce()
        wallets.forEach { w ->
            val expected = fx.walletBalanceMinor(w, txs)
            val actual = fx.walletBalanceMinor(w, inputs)
            // Legacy cross-currency credits are converted per group instead of per row: rounding only.
            assertTrue("${w.name}: $expected vs $actual", kotlin.math.abs(expected - actual) <= txs.size)
        }
        // Same-currency wallets have exact integer maths: identical.
        val uzs = wallets.first()
        assertEquals(fx.walletBalanceMinor(uzs, txs), fx.walletBalanceMinor(uzs, inputs))
    }

    @Test
    fun `balance rows split stored and legacy credits per source-target pair`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        seed.transfer(card, cash, major(1), date = 1, creditedMinor = major(12_000))
        seed.transfer(card, cash, major(2), date = 2, creditedMinor = major(25_500))
        seed.transfer(card, cash, major(3), date = 3)                       // legacy
        seed.transfer(cash, cash, major(7), date = 4, feeMinor = major(1)) // self-transfer
        seed.expense(null, seed.category("Food"), major(9), date = 5)      // wallet-less: no balance row

        val rows = db.transactionDao().balanceRows()
        val credits = rows.filter { it.kind == 1 }.associate { (it.walletId to it.targetWalletId) to (it.a to it.b) }
        assertEquals(major(37_500) to major(3), credits[card.id to cash.id])
        assertEquals(0L to major(7), credits[cash.id to cash.id])
        assertTrue(rows.none { it.kind == 0 && it.walletId == null })
        val sums = rows.filter { it.kind == 0 }.associate { (it.walletId to it.type) to (it.a to it.b) }
        assertEquals(major(6) to 0L, sums[card.id to TransactionType.TRANSFER])
        assertEquals(major(7) to major(1), sums[cash.id to TransactionType.TRANSFER])

        // A self-transfer costs exactly its fee.
        val fx = CurrencySnapshot("UZS", listOf(cash, card), PulchiTestEnv.DEFAULT_TABLE)
        val inputs = WalletBalanceInputs.from(rows)
        assertEquals(major(37_500) + major(3) * 12_500 - major(1), fx.walletBalanceMinor(cash, inputs))
    }

    @Test
    fun `period sums group by wallet and type, half-open range, wallet-less rows included`(): Unit = runBlocking {
        val txs = seedRandom(r = Random(7))
        val start = 1_000_000L + 200L * 60_000L
        val end = 1_000_000L + 700L * 60_000L
        val sums = agg.periodSumsOnce(start, end)
        val ref = txs.filter { it.date >= start && it.date < end }.groupBy { it.walletId to it.type }
        assertEquals(ref.keys, sums.map { it.walletId to it.type }.toSet())
        sums.forEach { s ->
            val rows = ref.getValue(s.walletId to s.type)
            assertEquals(rows.sumOf { it.amountMinor }, s.totalMinor)
            assertEquals(rows.sumOf { it.transferFeeMinor }, s.feeMinor)
            assertEquals(rows.size, s.count)
        }
    }

    @Test
    fun `bucket sums put boundary rows in the later bucket and drop rows outside`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val card = seed.wallet("Card", "$", rateToBase = 12_500.0)
        val food = seed.category("Food")
        val bounds = listOf(100L, 200L, 300L, 400L)
        seed.expense(cash, food, 1, date = 99)    // before the first bound: excluded
        seed.expense(cash, food, 10, date = 100)  // bucket 0
        seed.expense(cash, food, 20, date = 199)  // bucket 0
        seed.expense(cash, food, 40, date = 200)  // bucket 1 (boundary)
        seed.expense(card, food, 80, date = 250)  // bucket 1, other wallet
        seed.income(cash, seed.category("Salary", TransactionType.INCOME), 160, date = 399) // bucket 2
        seed.expense(cash, food, 320, date = 400) // == last bound: excluded

        val got = agg.bucketSumsOnce(bounds).associate { Triple(it.bucket, it.walletId, it.type) to it.totalMinor }
        assertEquals(
            mapOf(
                Triple(0, cash.id, TransactionType.EXPENSE) to 30L,
                Triple(1, cash.id, TransactionType.EXPENSE) to 40L,
                Triple(1, card.id, TransactionType.EXPENSE) to 80L,
                Triple(2, cash.id, TransactionType.INCOME) to 160L
            ),
            got
        )
    }

    @Test
    fun `bucket sums equal a reference over random rows and many bounds`(): Unit = runBlocking {
        val txs = seedRandom(r = Random(99))
        val bounds = (0..12).map { 1_000_000L + it * 80L * 60_000L }
        val got = agg.bucketSumsOnce(bounds)
        val ref = HashMap<Triple<Int, Long?, TransactionType>, Long>()
        txs.forEach { tx ->
            val b = (1 until bounds.size).firstOrNull { tx.date < bounds[it] }?.minus(1) ?: return@forEach
            if (tx.date < bounds.first()) return@forEach
            val k = Triple(b, tx.walletId, tx.type)
            ref[k] = (ref[k] ?: 0L) + tx.amountMinor
        }
        assertEquals(ref, got.associate { Triple(it.bucket, it.walletId, it.type) to it.totalMinor })
    }

    @Test
    fun `live balance inputs re-emit after a write`(): Unit = runBlocking {
        val cash = seed.wallet("Cash", "UZS")
        val food = seed.category("Food")
        val first = agg.balanceInputs.first()
        assertTrue(first.sums.isEmpty())
        val next = async { agg.balanceInputs.first { it.sums.isNotEmpty() } }
        yield()
        seed.expense(cash, food, major(5), date = 1)
        val updated = withTimeout(10_000) { next.await() }
        assertEquals(major(5), updated.sums.getValue(cash.id).getValue(TransactionType.EXPENSE).totalMinor)
    }
}
