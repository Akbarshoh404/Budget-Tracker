package uz.angrykitten.pulchi.testing

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.fx.RateTable
import uz.angrykitten.pulchi.data.fx.WalletCurrencyAligner
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.data.repository.CurrencySnapshotProvider
import uz.angrykitten.pulchi.domain.usecase.CalculateBudgetHealthUseCase
import uz.angrykitten.pulchi.domain.usecase.CalculateSafeToSpendUseCase
import uz.angrykitten.pulchi.domain.usecase.DetectSubscriptionsUseCase
import uz.angrykitten.pulchi.domain.usecase.ForecastSpendingUseCase
import uz.angrykitten.pulchi.domain.usecase.GenerateInsightsUseCase
import uz.angrykitten.pulchi.domain.usecase.SimulateDebtPayoffUseCase
import uz.angrykitten.pulchi.ui.screens.analytics.AnalyticsViewModel
import uz.angrykitten.pulchi.ui.screens.budgets.BudgetsViewModel
import uz.angrykitten.pulchi.ui.screens.goals.GoalsViewModel
import uz.angrykitten.pulchi.ui.screens.home.HomeViewModel
import uz.angrykitten.pulchi.ui.screens.search.SearchViewModel
import uz.angrykitten.pulchi.ui.screens.transactions.TransactionsViewModel
import uz.angrykitten.pulchi.ui.screens.wallets.WalletsViewModel

/**
 * The app's object graph, hand-wired for Robolectric tests (no Hilt): an in-memory Room
 * database, a real DataStore-backed [UserPreferences] on its own per-env file, reset to a known state, the real
 * exchange-rate repository / base-currency converter on a private app scope, every repository,
 * and factories for the ViewModels.
 *
 * Create with [PulchiTestEnv.create] (suspend: it resets preferences BEFORE anything that reads
 * them starts), and [close] it in `@After`. ViewModels made here live in a [ViewModelStore] that
 * [close] clears, so their `viewModelScope` is cancelled before the database closes.
 *
 * Determinism notes:
 *  - foreign-currency wallets should be seeded with an explicit `exchangeRateToBase` (≠ 1.0): the
 *    repository then never rewrites it from the bundled table, and conversions are exact;
 *  - the one-time "align empty wallets to base" fix is pre-marked as done;
 *  - [rateTable] backs [rates] (wallet moves, entry previews); change it before using them.
 */
class PulchiTestEnv private constructor(
    val context: Context,
    val baseCurrency: String
) : AutoCloseable {

    /** Room's query/transaction threads, owned here so teardown can wait for in-flight queries. */
    private val roomExecutor: ExecutorService = Executors.newFixedThreadPool(4)
    val db: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(roomExecutor)
        .setTransactionExecutor(roomExecutor)
        .build()
    private val isolatedPrefs = IsolatedPreferences(context)
    /** Per-env DataStore (own file + scope), so tests never share preference state or files. */
    val prefs: UserPreferences = isolatedPrefs.prefs
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** USD-based table: 1 USD = 12,500 UZS = 0.9 EUR = 90 RUB. Integer UZS rate keeps maths exact. */
    var rateTable: RateTable = DEFAULT_TABLE
    val rates = FxRateSource { from, to -> rateTable.rate(from, to) }

    val seed = Seeder(db)

    // ---- Graph (lazy, so nothing reads prefs before create() has reset them) ----
    val aligner by lazy { WalletCurrencyAligner(context, db.walletDao(), db.transactionDao(), prefs) }
    val exchangeRates by lazy { ExchangeRateRepository(context, prefs, db.walletDao(), appScope, aligner) }
    val converter by lazy { BaseCurrencyConverter(db.walletDao(), prefs, exchangeRates, db.loanEventDao(), appScope) }
    val loanRepository by lazy { LoanRepository(db, db.loanContactDao(), db.loanEventDao(), db.debtDao()) }
    val transactionRepository by lazy {
        TransactionRepository(db, db.transactionDao(), db.transactionTemplateDao(), db.savedSearchDao(), db.tagDao())
    }
    val walletRepository by lazy {
        WalletRepository(
            db, db.walletDao(), db.transactionDao(), db.recurringTransactionDao(), db.transactionTemplateDao(),
            db.savingsGoalDao(), db.loanEventDao(), rates, CurrencySnapshotProvider { converter.current() }
        )
    }
    val categoryTagRepository by lazy { CategoryTagRepository(db.categoryDao(), db.categoryGroupDao(), db.tagDao()) }
    val goalsRepository by lazy { GoalsRepository(db.savingsGoalDao(), db.debtDao(), db.recurringTransactionDao(), loanRepository) }
    val budgetRepository by lazy {
        BudgetRepository(
            db.transactionDao(), db.categoryDao(), db.budgetLimitDao(), db.walletDao(), db.recurringTransactionDao(),
            db.savingsGoalDao(), db.debtDao(), db.transactionTemplateDao(), db.tagDao(), loanRepository
        )
    }
    val aggregates by lazy { TransactionAggregateRepository(db.transactionDao()) }

    // ---- ViewModels ----
    private val store = ViewModelStore()

    private fun <VM : ViewModel> provide(clazz: Class<VM>, key: String, create: () -> VM): VM {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
        }
        return ViewModelProvider(store, factory)[key, clazz]
    }

    fun homeViewModel(key: String = "home") = provide(HomeViewModel::class.java, key) {
        HomeViewModel(
            transactionRepository, budgetRepository, walletRepository, categoryTagRepository, goalsRepository, prefs,
            CalculateSafeToSpendUseCase(), GenerateInsightsUseCase(), converter, aggregates
        )
    }

    fun analyticsViewModel(key: String = "analytics") = provide(AnalyticsViewModel::class.java, key) {
        AnalyticsViewModel(
            transactionRepository, categoryTagRepository, budgetRepository, walletRepository, goalsRepository, prefs,
            ForecastSpendingUseCase(), GenerateInsightsUseCase(), converter, aggregates
        )
    }

    fun budgetsViewModel(key: String = "budgets") = provide(BudgetsViewModel::class.java, key) {
        BudgetsViewModel(
            budgetRepository, transactionRepository, categoryTagRepository, goalsRepository, prefs,
            CalculateBudgetHealthUseCase(), DetectSubscriptionsUseCase(), converter
        )
    }

    fun walletsViewModel(key: String = "wallets") = provide(WalletsViewModel::class.java, key) {
        WalletsViewModel(walletRepository, prefs, exchangeRates, converter, aggregates)
    }

    fun transactionsViewModel(key: String = "transactions") = provide(TransactionsViewModel::class.java, key) {
        TransactionsViewModel(
            transactionRepository, categoryTagRepository, walletRepository, prefs, loanRepository, goalsRepository,
            exchangeRates, converter, db.transactionDao()
        )
    }

    fun searchViewModel(args: Map<String, Any?> = emptyMap(), key: String = "search") = provide(SearchViewModel::class.java, key) {
        SearchViewModel(
            transactionRepository, categoryTagRepository, walletRepository, prefs, converter, aggregates,
            context, SavedStateHandle(args)
        )
    }

    fun goalsViewModel(key: String = "goals") = provide(GoalsViewModel::class.java, key) {
        GoalsViewModel(
            goalsRepository, loanRepository, categoryTagRepository, prefs, SimulateDebtPayoffUseCase(),
            walletRepository, converter, transactionRepository
        )
    }

    /** Cancels ViewModels, then the app scope, then closes the database (in that order). */
    override fun close() {
        store.clear()
        MainDispatcherRule.current?.drain()
        runBlocking { appScope.coroutineContext.job.cancelAndJoin() }
        // Let queries already running finish before the database closes underneath them;
        // later dispatches are rejected and the (cancelled) coroutines fall back harmlessly.
        roomExecutor.shutdown()
        roomExecutor.awaitTermination(5, TimeUnit.SECONDS)
        db.close()
        isolatedPrefs.close()
    }

    companion object {
        val DEFAULT_TABLE = RateTable(mapOf("USD" to 1.0, "UZS" to 12_500.0, "EUR" to 0.9, "RUB" to 90.0), fetchedAtMs = 1L)

        /**
         * Builds a fresh graph. [baseCurrency] / [monthStartDay] / [overallBudgetMinor] are written to
         * the env's own (isolated, DataStore-backed) preferences first, and every other preference the
         * ViewModels read is set to a known state.
         */
        suspend fun create(
            baseCurrency: String = "UZS",
            monthStartDay: Int = 1,
            overallBudgetMinor: Long = 0L,
            context: Context = ApplicationProvider.getApplicationContext()
        ): PulchiTestEnv {
            context.getSharedPreferences("pulchi_fx_fixes", Context.MODE_PRIVATE)
                .edit().putBoolean("align_empty_wallets_v1", true).commit()
            val env = PulchiTestEnv(context, baseCurrency)
            env.prefs.resetForTest(baseCurrency, monthStartDay, overallBudgetMinor)
            return env
        }
    }
}

/** Puts every preference the ViewModels read back to a known state. */
suspend fun UserPreferences.resetForTest(baseCurrency: String, monthStartDay: Int, overallBudgetMinor: Long = 0L) {
    setCurrencySymbol(baseCurrency)
    setMonthStartDay(monthStartDay)
    setOverallBudgetMinor(overallBudgetMinor)
    setPrivacyModeEnabled(false)
    setHomeHeroMode("safe_to_spend")
    setDefaultEntryType("EXPENSE")
    // No "rates" object → the repository ignores the cache and keeps the bundled table.
    setFxRatesJson("{}")
    fxManualWalletIds.first().forEach { setWalletManualRate(it, manual = false) }
    listOf("EXPENSE", "INCOME", "TRANSFER", "LOAN").forEach { setEntryTypeDefaults(it, null, null) }
}

/** Bare in-memory database for DAO / repository tests that need no preferences or ViewModels. */
fun inMemoryDb(context: Context = ApplicationProvider.getApplicationContext()): AppDatabase =
    Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
