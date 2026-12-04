package uz.angrykitten.pulchi

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.di.ApplicationScope
import uz.angrykitten.pulchi.worker.WorkScheduler
import javax.inject.Inject

@HiltAndroidApp
class PulchiApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var workScheduler: WorkScheduler

    @Inject
    lateinit var userPreferences: UserPreferences

    @Inject
    lateinit var exchangeRates: ExchangeRateRepository

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        workScheduler.scheduleRecurringAndBudgetChecks()
        uz.angrykitten.pulchi.widget.PulchiWidgets.startAutoRefresh(this, applicationScope)
        workScheduler.scheduleFxRefresh()
        // Off the main thread; silently no-ops when offline or when rates are < 12h old.
        applicationScope.launch { exchangeRates.refreshIfStale() }
        applicationScope.launch {
            val enabled = userPreferences.notificationsEnabled.first()
            if (enabled) {
                val hour = userPreferences.notificationHour.first()
                val minute = userPreferences.notificationMinute.first()
                workScheduler.scheduleDailyReminder(hour, minute)
            }
        }
    }
}
