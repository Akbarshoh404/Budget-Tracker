package uz.angrykitten.pulchi.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.capture.CapturedPaymentDao
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.BudgetLimitDao
import uz.angrykitten.pulchi.data.local.CategoryDao
import uz.angrykitten.pulchi.data.local.CategoryGroupDao
import uz.angrykitten.pulchi.data.local.DebtDao
import uz.angrykitten.pulchi.data.local.DefaultData
import uz.angrykitten.pulchi.data.local.LegacyCurrencyFiller
import uz.angrykitten.pulchi.data.local.LoanContactDao
import uz.angrykitten.pulchi.data.local.LoanEventDao
import uz.angrykitten.pulchi.data.local.RecurringTransactionDao
import uz.angrykitten.pulchi.data.local.SavedSearchDao
import uz.angrykitten.pulchi.data.local.SavingsGoalDao
import uz.angrykitten.pulchi.data.local.TagDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.TransactionTemplateDao
import uz.angrykitten.pulchi.data.local.WalletDao
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
        prefs: UserPreferences
    ): AppDatabase {
        var db: AppDatabase? = null
        db = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(database: SupportSQLiteDatabase) {
                    super.onCreate(database)
                    scope.launch {
                        db?.categoryDao()?.insertAll(DefaultData.categories)
                        db?.walletDao()?.insert(DefaultData.defaultWallet)
                    }
                }
            })
            .build()
        // Legacy debts / goals / loan events (currency NULL) get the current base currency stamped.
        val built = db
        scope.launch { runCatching { LegacyCurrencyFiller.fill(built, prefs.currencySymbol.first()) } }
        return built
    }

    @Provides
    @Singleton
    fun provideFxRateSource(repo: ExchangeRateRepository): FxRateSource =
        FxRateSource { from, to -> repo.rate(from, to) }

    @Provides
    fun provideTransactionDao(db: AppDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideCategoryGroupDao(db: AppDatabase): CategoryGroupDao = db.categoryGroupDao()

    @Provides
    fun provideBudgetLimitDao(db: AppDatabase): BudgetLimitDao = db.budgetLimitDao()

    @Provides
    fun provideWalletDao(db: AppDatabase): WalletDao = db.walletDao()

    @Provides
    fun provideRecurringTransactionDao(db: AppDatabase): RecurringTransactionDao = db.recurringTransactionDao()

    @Provides
    fun provideSavingsGoalDao(db: AppDatabase): SavingsGoalDao = db.savingsGoalDao()

    @Provides
    fun provideDebtDao(db: AppDatabase): DebtDao = db.debtDao()

    @Provides
    fun provideTransactionTemplateDao(db: AppDatabase): TransactionTemplateDao = db.transactionTemplateDao()

    @Provides
    fun provideTagDao(db: AppDatabase): TagDao = db.tagDao()

    @Provides
    fun provideSavedSearchDao(db: AppDatabase): SavedSearchDao = db.savedSearchDao()

    @Provides
    fun provideLoanContactDao(db: AppDatabase): LoanContactDao = db.loanContactDao()

    @Provides
    fun provideLoanEventDao(db: AppDatabase): LoanEventDao = db.loanEventDao()

    @Provides
    fun provideCapturedPaymentDao(db: AppDatabase): CapturedPaymentDao = db.capturedPaymentDao()
}
