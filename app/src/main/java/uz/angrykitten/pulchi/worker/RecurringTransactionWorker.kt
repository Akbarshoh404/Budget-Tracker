package uz.angrykitten.pulchi.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.Transaction
import java.util.Calendar

@HiltWorker
class RecurringTransactionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val nowMs = System.currentTimeMillis()
        val dueItems = repository.getDueRecurring(nowMs)
        dueItems.forEach { r ->
            val tx = Transaction(
                amountMinor = r.amountMinor,
                type = r.type,
                categoryId = r.categoryId,
                note = r.note,
                date = r.nextDue,
                walletId = r.walletId
            )
            repository.insertTransaction(tx)
            val nextDue = advanceNextDue(r.nextDue, r.frequency)
            if (r.endDate == null || nextDue <= r.endDate) {
                repository.updateRecurring(r.copy(nextDue = nextDue))
            } else {
                repository.deleteRecurring(r)
            }
        }
        return Result.success()
    }

    private fun advanceNextDue(current: Long, freq: RecurringFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = current }
        when (freq) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }
}
