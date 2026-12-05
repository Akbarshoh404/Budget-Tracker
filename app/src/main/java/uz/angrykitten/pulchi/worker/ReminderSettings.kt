package uz.angrykitten.pulchi.worker

import androidx.core.content.edit
import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** UI-facing snapshot of the reminder settings. */
data class ReminderConfig(
    /** "Ask me before recording recurring payments" — applies to every rule. */
    val askBeforePostingAll: Boolean = false,
    /** Rules that ask before posting even when the global switch is off. */
    val askRuleIds: Set<Long> = emptySet(),
    /** Daily reminders for loans due tomorrow / overdue. */
    val loanRemindersEnabled: Boolean = true
) {
    /** Whether [ruleId] waits for the user's "Paid" instead of being recorded automatically. */
    fun asksFirst(ruleId: Long): Boolean = askBeforePostingAll || ruleId in askRuleIds
}

/**
 * Reminder flags that have no DB column (no schema change): the global/per-rule "ask before
 * posting" switches, the loan-reminder switch and the "already notified" bookkeeping that keeps
 * every reminder to at most once per day. Backed by plain SharedPreferences so the
 * notification-action receiver and workers can read it synchronously.
 */
@Singleton
class ReminderSettings internal constructor(private val prefs: SharedPreferences) {

    @Inject
    constructor(@ApplicationContext context: Context) :
        this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(read())
    val config: StateFlow<ReminderConfig> = state.asStateFlow()

    fun current(): ReminderConfig = read()

    private fun read() = ReminderConfig(
        askBeforePostingAll = prefs.getBoolean(KEY_ASK_ALL, false),
        askRuleIds = prefs.getStringSet(KEY_ASK_RULES, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
        loanRemindersEnabled = prefs.getBoolean(KEY_LOANS, true)
    )

    private fun publish() { state.value = read() }

    fun setAskBeforePostingAll(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_ASK_ALL, enabled) }
        publish()
    }

    fun setAskBeforePosting(ruleId: Long, enabled: Boolean) {
        if (ruleId <= 0L) return
        val ids = prefs.getStringSet(KEY_ASK_RULES, emptySet()).orEmpty().toMutableSet()
        if (enabled) ids.add(ruleId.toString()) else ids.remove(ruleId.toString())
        prefs.edit(commit = true) { putStringSet(KEY_ASK_RULES, ids) }
        publish()
    }

    fun setLoanRemindersEnabled(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_LOANS, enabled) }
        publish()
    }

    // ── Once-per-day bookkeeping (keys hold a yyyymmdd day key) ──

    /** True (and remembered) the first time [key] is claimed on [dayKey]; false afterwards that day. */
    fun claimOncePerDay(key: String, dayKey: Int): Boolean {
        val full = PREFIX_SENT + key
        if (prefs.getInt(full, 0) == dayKey) return false
        prefs.edit(commit = true) { putInt(full, dayKey) }
        return true
    }

    /** True (and remembered) the first time [key] is claimed for [occurrenceDayKey] (heads-ups). */
    fun claimOnce(key: String, occurrenceDayKey: Int): Boolean = claimOncePerDay(key, occurrenceDayKey)

    companion object {
        const val PREFS_NAME = "pulchi_reminders"
        private const val KEY_ASK_ALL = "ask_before_posting_all"
        private const val KEY_ASK_RULES = "ask_before_posting_rules"
        private const val KEY_LOANS = "loan_reminders_enabled"
        private const val PREFIX_SENT = "sent_"
    }
}
