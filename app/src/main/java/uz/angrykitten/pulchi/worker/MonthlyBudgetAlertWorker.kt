package uz.angrykitten.pulchi.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Calendar

enum class BudgetAlertLevel {
    WARNING_80,
    EXCEEDED_100
}

object BudgetAlertEvaluator {
    fun evaluate(spent: Double, limit: Double): BudgetAlertLevel? {
        if (limit <= 0.0) return null
        val ratio = spent / limit
        return when {
            ratio >= 1.0 -> BudgetAlertLevel.EXCEEDED_100
            ratio > 0.8 -> BudgetAlertLevel.WARNING_80
            else -> null
        }
    }
}

@HiltWorker
class MonthlyBudgetAlertWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository,
    private val baseConverter: BaseCurrencyConverter
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!WorkScheduler.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH)

        val monthStart = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val monthEnd = Calendar.getInstance().apply {
            set(year, month + 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Limits are in the base currency; convert each tx from its wallet's currency.
        val fx = baseConverter.current()
        val transactions = fx.toBase(repository.getTransactionsByMonth(monthStart, monthEnd).first())
        val totalExpenses = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountMinor } / 100.0

        val limits = repository.getAllLimits().first()
        val totalLimit = limits.sumOf { it.monthlyLimitMinor } / 100.0

        val level = BudgetAlertEvaluator.evaluate(totalExpenses, totalLimit)
        if (level != null) {
            showNotification(applicationContext, level)
        }

        return Result.success()
    }

    private fun showNotification(context: Context, level: BudgetAlertLevel) {
        val channelId = "flo_budget"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            channelId,
            context.getString(R.string.main_notif_channel_budget),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(channel)

        val (title, body, notificationId) = when (level) {
            BudgetAlertLevel.WARNING_80 -> Triple(
                context.getString(R.string.main_notif_budget_80_title),
                context.getString(R.string.main_notif_budget_80_body, 80),
                1002
            )
            BudgetAlertLevel.EXCEEDED_100 -> Triple(
                context.getString(R.string.main_notif_budget_100_title),
                context.getString(R.string.main_notif_budget_100_body, 100),
                1003
            )
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()

        nm.notify(notificationId, notification)
    }
}
