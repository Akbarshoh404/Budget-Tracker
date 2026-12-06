package uz.angrykitten.pulchi.ui.navigation

import android.content.Intent
import uz.angrykitten.pulchi.domain.model.TransactionType

/**
 * Where an external launch (notification, notification action, shortcut, QS tile, widget) wants
 * the app to land. MainActivity parses the intent into one of these; [PulchiApp] consumes it once
 * the app is composed — which only happens after the app lock is passed (fail-closed lock).
 */
sealed interface LaunchRequest {
    data object Home : LaunchRequest
    data object Budgets : LaunchRequest
    /** Goals → Loans tab (loan due / overdue reminders). */
    data object Loans : LaunchRequest
    /** Auto-capture "to review" inbox (the "payment captured" notification). */
    data object CaptureInbox : LaunchRequest
    /** Exchange-rates page (the rates widget). */
    data object Rates : LaunchRequest
    /** Opens the add sheet; [type] null = the user's default tab. */
    data class QuickAdd(val type: TransactionType?) : LaunchRequest

    companion object {
        /** Notification target extra (values: HOME, BUDGETS, QUICK_ADD, LOANS, CAPTURE_INBOX, RATES). Mirrors PulchiNotifications.EXTRA_TARGET. */
        const val EXTRA_TARGET = "extra_notification_target"
        /** Widget / shortcut / tile extra: EXPENSE, INCOME, TRANSFER, LOAN. */
        const val EXTRA_QUICK_ADD_TYPE = "extra_quick_add_type"
        /** Notification id to cancel when the launch came from a notification action button. */
        const val EXTRA_DISMISS_NOTIFICATION_ID = "extra_dismiss_notification_id"

        /**
         * Pure parser (unit-tested). A quick-add type wins over a notification target; unknown
         * values fall back sensibly (unknown target → null, unknown quick-add type → default tab).
         */
        fun parse(target: String?, quickAddType: String?): LaunchRequest? {
            if (quickAddType != null) {
                return QuickAdd(TransactionType.entries.firstOrNull { it.name == quickAddType.trim().uppercase() })
            }
            return when (target?.trim()?.uppercase()) {
                "HOME" -> Home
                "BUDGETS" -> Budgets
                "LOANS" -> Loans
                "CAPTURE_INBOX" -> CaptureInbox
                "RATES" -> Rates
                "QUICK_ADD" -> QuickAdd(TransactionType.EXPENSE)
                else -> null
            }
        }

        /**
         * Reads [intent]. Relaunches from Recents replay the original intent, so those are
         * ignored (otherwise reopening the app from history would pop the add sheet again).
         */
        fun from(intent: Intent?): LaunchRequest? {
            if (intent == null) return null
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            return parse(intent.getStringExtra(EXTRA_TARGET), intent.getStringExtra(EXTRA_QUICK_ADD_TYPE))
        }
    }
}
