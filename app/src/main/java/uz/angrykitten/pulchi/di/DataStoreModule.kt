package uz.angrykitten.pulchi.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.datastore.UserPrefsStore
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.repository.CurrencySnapshotProvider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    /**
     * The one app-wide user-preferences store. Same file and default scope (IO + SupervisorJob)
     * as the `preferencesDataStore(name = "flo_prefs")` delegate it replaces, so user data is kept.
     * Must stay a singleton: two active DataStores on one file are an error.
     */
    @Provides
    @Singleton
    @UserPrefsStore
    fun provideUserPrefsStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { UserPreferences.productionFile(context) })

    /** What WalletRepository uses so wallet deletion matches the balances on screen. */
    @Provides
    fun provideCurrencySnapshotProvider(converter: BaseCurrencyConverter): CurrencySnapshotProvider =
        CurrencySnapshotProvider { converter.current() }
}
