package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository

/** Periodic (12h, network-constrained) exchange-rate refresh. Failure is silent: cached rates stay. */
@HiltWorker
class FxRefreshWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val exchangeRates: ExchangeRateRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        exchangeRates.refresh()
        return Result.success()
    }
}
