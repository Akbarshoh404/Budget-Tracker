package uz.angrykitten.pulchi.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import uz.angrykitten.pulchi.MainActivity
import uz.angrykitten.pulchi.R

/**
 * One place for everything notifications share: channels, the status-bar glyph and the tap
 * action. Workers build notifications through [builder] so a later change (deep links into a
 * specific screen, actions, colours) only touches this file.
 */
object PulchiNotifications {

    const val CHANNEL_REMINDER = "flo_reminder"
    const val CHANNEL_BUDGET = "flo_budget"
    const val CHANNEL_BILLS = "pulchi_bills"
    const val CHANNEL_LOANS = "pulchi_loans"

    const val ID_DAILY_REMINDER = 1001
    private const val ID_BUDGET_BASE = 20_000
    private const val ID_BILL_BASE = 30_000
    private const val ID_BILL_SOON_BASE = 40_000
    private const val ID_LOAN_BASE = 50_000
    /** Overall (whole-month) budget alert. */
    const val ID_BUDGET_OVERALL = 19_999

    /** Where a notification tap should land. Extend with more targets as screens gain deep links. */
    enum class Target { HOME, BUDGETS, QUICK_ADD, LOANS, CAPTURE_INBOX, RATES }

    /** Extra carrying [Target.name] on the launch intent, for MainActivity to route on later. */
    const val EXTRA_TARGET = "extra_notification_target"

    /** Stable notification id per budgeted category (80% replaces nothing; 100% replaces 80%). */
    fun budgetNotificationId(categoryId: Long): Int = ID_BUDGET_BASE + (categoryId % 10_000).toInt()

    /** "Due today" bill per recurring rule (re-posting replaces, never stacks). */
    fun billNotificationId(ruleId: Long): Int = ID_BILL_BASE + (ruleId % 10_000).toInt()

    /** "Due tomorrow" heads-up per recurring rule. */
    fun billSoonNotificationId(ruleId: Long): Int = ID_BILL_SOON_BASE + (ruleId % 10_000).toInt()

    /** Loan due / overdue reminder per loan. */
    fun loanNotificationId(loanId: Long): Int = ID_LOAN_BASE + (loanId % 10_000).toInt()

    fun ensureChannel(context: Context, channelId: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val nameRes = when (channelId) {
            CHANNEL_BUDGET -> R.string.main_notif_channel_budget
            CHANNEL_BILLS -> R.string.rem_channel_bills
            CHANNEL_LOANS -> R.string.rem_channel_loans
            else -> R.string.main_notif_channel_reminder
        }
        nm.createNotificationChannel(
            NotificationChannel(channelId, context.getString(nameRes), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** Opens the app (MainActivity) on tap; [target] is passed along as [EXTRA_TARGET]. */
    fun contentIntent(context: Context, target: Target = Target.HOME, requestCode: Int = target.ordinal): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET, target.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Builder pre-filled with the channel, the Pulchi glyph, the tap action and auto-cancel. */
    fun builder(context: Context, channelId: String, target: Target = Target.HOME): NotificationCompat.Builder {
        ensureChannel(context, channelId)
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_pulchi)
            .setContentIntent(contentIntent(context, target))
            .setAutoCancel(true)
    }

    fun notify(context: Context, id: Int, builder: NotificationCompat.Builder) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, builder.build())
    }
}
