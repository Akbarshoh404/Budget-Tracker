package uz.angrykitten.pulchi.worker

import androidx.core.content.edit
import android.content.Context
import android.content.SharedPreferences
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.screens.budgets.OverallBudget
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar

/** Ordered: a higher ordinal is a more severe level. */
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
            ratio >= 0.8 -> BudgetAlertLevel.WARNING_80
            else -> null
        }
    }

    fun evaluate(spentMinor: Long, limitMinor: Long): BudgetAlertLevel? =
        evaluate(spentMinor.toDouble(), limitMinor.toDouble())
}

/** Spending vs the effective limit of one category in the current cycle (base-currency minor units). */
data class CategorySpend(val categoryId: Long, val spentMinor: Long, val limitMinor: Long)

data class BudgetAlert(val categoryId: Long, val level: BudgetAlertLevel, val spentMinor: Long, val limitMinor: Long)

object BudgetAlertPlanner {

    /**
     * Per-category spend for a cycle. Same rules as the Budgets screen: expenses only, in the
     * base currency; a rollover limit adds whatever was left unspent in the previous cycle.
     */
    fun spends(
        limits: List<BudgetLimit>,
        currentBaseTxs: List<Transaction>,
        previousBaseTxs: List<Transaction>
    ): List<CategorySpend> {
        val spent = currentBaseTxs.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        val prevSpent = previousBaseTxs.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        return limits.filter { it.monthlyLimitMinor > 0L }.map { l ->
            val rollover = if (l.rolloverEnabled) {
                (l.monthlyLimitMinor - (prevSpent[l.categoryId] ?: 0L)).coerceAtLeast(0L)
            } else 0L
            CategorySpend(l.categoryId, spent[l.categoryId] ?: 0L, l.monthlyLimitMinor + rollover)
        }
    }

    /** Pseudo category id of the overall (whole-month) budget in alerts and the alert store. */
    const val OVERALL_ID = -1L

    /**
     * Spending vs the overall monthly budget, or null when none is set. The total comes from
     * [OverallBudget.effectiveTotal] — the same number the Budgets screen and widgets show.
     */
    fun overallSpend(overallMinor: Long, categorySpends: List<CategorySpend>, currentBaseTxs: List<Transaction>): CategorySpend? {
        if (overallMinor <= 0L) return null
        val total = OverallBudget.effectiveTotal(overallMinor, categorySpends.sumOf { it.limitMinor })
        val spent = currentBaseTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        return CategorySpend(OVERALL_ID, spent, total)
    }

    /**
     * Alerts to post now: each level fires at most once per category per cycle, and only the
     * most severe newly reached level is posted (jumping straight past 100% skips the 80% one).
     */
    fun plan(spends: List<CategorySpend>, alreadyAlerted: Map<Long, BudgetAlertLevel>): List<BudgetAlert> =
        spends.mapNotNull { s ->
            val level = BudgetAlertEvaluator.evaluate(s.spentMinor, s.limitMinor) ?: return@mapNotNull null
            val prev = alreadyAlerted[s.categoryId]
            if (prev != null && prev.ordinal >= level.ordinal) null
            else BudgetAlert(s.categoryId, level, s.spentMinor, s.limitMinor)
        }
}

/**
 * Remembers which level was already announced per category for one cycle. A new cycle key
 * (different cycle start) wipes the state, so every cycle can alert again.
 */
class BudgetAlertStore(private val prefs: SharedPreferences) {

    fun alerted(cycleKey: String): Map<Long, BudgetAlertLevel> {
        if (prefs.getString(KEY_CYCLE, null) != cycleKey) return emptyMap()
        return prefs.all.mapNotNull { (k, v) ->
            if (!k.startsWith(PREFIX)) return@mapNotNull null
            val id = k.removePrefix(PREFIX).toLongOrNull() ?: return@mapNotNull null
            val level = (v as? String)?.let { n -> BudgetAlertLevel.entries.firstOrNull { it.name == n } }
                ?: return@mapNotNull null
            id to level
        }.toMap()
    }

    fun markAlerted(cycleKey: String, alerts: List<BudgetAlert>) {
        prefs.edit(commit = true) {
            if (prefs.getString(KEY_CYCLE, null) != cycleKey) {
                prefs.all.keys.filter { it.startsWith(PREFIX) }.forEach { remove(it) }
                putString(KEY_CYCLE, cycleKey)
            }
            alerts.forEach { putString(PREFIX + it.categoryId, it.level.name) }
        }
    }

    companion object {
        const val PREFS_NAME = "pulchi_budget_alerts"
        private const val KEY_CYCLE = "cycle"
        private const val PREFIX = "cat_"

        fun from(context: Context) = BudgetAlertStore(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}

@HiltWorker
class MonthlyBudgetAlertWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: BudgetRepository,
    private val baseConverter: BaseCurrencyConverter,
    private val prefs: UserPreferences
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!WorkScheduler.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val startDay = prefs.monthStartDay.first()
        val (year, month) = currentCycleYearMonth(startDay)
        val (cycleStart, cycleEnd) = getMonthRange(year, month, startDay)
        val prevCal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, -1)
        }
        val (prevStart, prevEnd) = getMonthRange(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH) + 1, startDay)

        // Limits are in the base currency; convert each tx from its wallet's currency.
        val fx = baseConverter.current()
        val current = fx.toBase(repository.getTransactionsByMonth(cycleStart, cycleEnd).first())
        val previous = fx.toBase(repository.getTransactionsByMonth(prevStart, prevEnd).first())
        val limits = repository.getAllLimits().first()

        val cycleKey = cycleStart.toString()
        val store = BudgetAlertStore.from(applicationContext)
        val categorySpends = BudgetAlertPlanner.spends(limits, current, previous)
        val overall = BudgetAlertPlanner.overallSpend(prefs.overallBudgetMinor.first(), categorySpends, current)
        val alerts = BudgetAlertPlanner.plan(listOfNotNull(overall) + categorySpends, store.alerted(cycleKey))
        if (alerts.isEmpty()) return Result.success()

        val categories = repository.getAllCategories().first().associateBy { it.id }
        alerts.forEach { alert ->
            if (alert.categoryId == BudgetAlertPlanner.OVERALL_ID) {
                showNotification(applicationContext, alert, applicationContext.getString(R.string.rem_budget_overall_name), fx.baseCurrency)
                return@forEach
            }
            val cat = categories[alert.categoryId]
            val name = cat?.let { c ->
                (if (c.isDefault) defaultNameRes(c.name) else null)?.let { applicationContext.getString(it) } ?: c.name
            } ?: applicationContext.getString(R.string.main_notif_channel_budget)
            showNotification(applicationContext, alert, name, fx.baseCurrency)
        }
        store.markAlerted(cycleKey, alerts)
        return Result.success()
    }

    private fun showNotification(context: Context, alert: BudgetAlert, categoryName: String, currency: String) {
        val title = when (alert.level) {
            BudgetAlertLevel.WARNING_80 -> context.getString(R.string.workers_budget_80_title, categoryName)
            BudgetAlertLevel.EXCEEDED_100 -> context.getString(R.string.workers_budget_100_title, categoryName)
        }
        val body = context.getString(
            R.string.workers_budget_body,
            MoneyFormatter.format(Money(alert.spentMinor), currency),
            MoneyFormatter.format(Money(alert.limitMinor), currency)
        )
        val builder = PulchiNotifications.builder(context, PulchiNotifications.CHANNEL_BUDGET, PulchiNotifications.Target.BUDGETS)
            .setContentTitle(title)
            .setContentText(body)
        val id = if (alert.categoryId == BudgetAlertPlanner.OVERALL_ID) PulchiNotifications.ID_BUDGET_OVERALL
        else PulchiNotifications.budgetNotificationId(alert.categoryId)
        PulchiNotifications.notify(context, id, builder)
    }
}
