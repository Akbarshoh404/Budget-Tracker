package uz.angrykitten.pulchi.ui.screens.goals.debt

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.components.PulchiCapsuleButton
import uz.angrykitten.pulchi.ui.components.PulchiGlassDialog
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.screens.goals.CurrencyAmount
import uz.angrykitten.pulchi.ui.screens.goals.startOfDay
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import java.util.Calendar
import kotlin.math.abs

/** Localised pieces of a reminder message (from strings_share.xml in the app language). */
data class ReminderTemplates(
    /** %1$s name, %2$s amounts, %3$s due date. */
    val withDue: String,
    /** Same args, for a due date that has passed. */
    val overdue: String,
    /** %1$s name, %2$s amounts. */
    val noDue: String,
    /** Split share: %1$s name, %2$s amount, %3$s what it was for. */
    val splitShare: String,
    /** %1$d day, %2$s month name. */
    val dateFormat: String,
    /** 12 month names, as used inside [dateFormat]. */
    val months: List<String>
) {
    companion object {
        fun from(context: Context): ReminderTemplates = ReminderTemplates(
            withDue = context.getString(R.string.share_remind_with_due),
            overdue = context.getString(R.string.share_remind_overdue),
            noDue = context.getString(R.string.share_remind_no_due),
            splitShare = context.getString(R.string.share_split_remind),
            dateFormat = context.getString(R.string.share_date_format),
            months = context.resources.getStringArray(R.array.share_months).toList()
        )
    }
}

/** Builds the polite "please pay me back" text. Pure, so all three languages are unit-tested. */
object LoanReminderMessage {

    /** "$200", "$12.50", "500,000 UZS" — no ".00" on whole amounts. */
    fun amount(minor: Long, currency: String): String {
        val s = MoneyFormatter.format(Money(abs(minor)), currency)
        return if (abs(minor) % 100L == 0L) s.replace(".00", "") else s
    }

    fun amounts(list: List<CurrencyAmount>): String = list.joinToString(" + ") { amount(it.minor, it.currency) }

    fun date(t: ReminderTemplates, millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val month = t.months.getOrNull(cal.get(Calendar.MONTH)).orEmpty()
        return String.format(java.util.Locale.ROOT, t.dateFormat, cal.get(Calendar.DAY_OF_MONTH), month)
    }

    fun build(
        t: ReminderTemplates,
        name: String,
        amounts: List<CurrencyAmount>,
        dueDate: Long?,
        overdue: Boolean
    ): String {
        val who = name.trim()
        val sum = amounts(amounts)
        return when {
            dueDate == null -> String.format(java.util.Locale.ROOT, t.noDue, who, sum)
            overdue -> String.format(java.util.Locale.ROOT, t.overdue, who, sum, date(t, dueDate))
            else -> String.format(java.util.Locale.ROOT, t.withDue, who, sum, date(t, dueDate))
        }
    }

    /** "Hi, Aziz! Your share of «Dinner» is 50,000 UZS. Thank you!" */
    fun splitShare(t: ReminderTemplates, name: String, minor: Long, currency: String, label: String): String =
        String.format(java.util.Locale.ROOT, t.splitShare, name.trim(), amount(minor, currency), label.trim())

    /** What [person] owes you per currency (net, positive only), or empty when they owe you nothing. */
    fun owedAmounts(person: LoanPerson): List<CurrencyAmount> =
        person.netByCurrency.filter { it.minor > 0L }.ifEmpty { person.owedToMeByCurrency }

    /** Earliest due date among their open "owed to me" loans, and whether it has passed. */
    fun dueOf(person: LoanPerson, nowMs: Long): Pair<Long?, Boolean> {
        val due = person.loans
            .filter { it.direction == DebtDirection.OWED_TO_ME && it.remainingAmountMinor > 0L && it.dueDate != null }
            .minOfOrNull { it.dueDate!! }
        return due to (due != null && startOfDay(due) < startOfDay(nowMs))
    }

    fun forPerson(t: ReminderTemplates, person: LoanPerson, nowMs: Long = System.currentTimeMillis()): String? {
        val owed = owedAmounts(person)
        if (owed.isEmpty()) return null
        val (due, overdue) = dueOf(person, nowMs)
        return build(t, person.name, owed, due, overdue)
    }

    fun canRemind(person: LoanPerson): Boolean = owedAmounts(person).isNotEmpty()
}

/** Opens a share target for plain text. Nothing is sent until the user does it in the other app. */
object ShareText {
    /** Telegram, Telegram Web build, Telegram X. */
    val TELEGRAM_PACKAGES = listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram")

    private fun sendIntent(text: String) = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

    /** Telegram if installed, otherwise the system chooser. */
    fun viaTelegram(context: Context, text: String) {
        for (pkg in TELEGRAM_PACKAGES) {
            try {
                context.startActivity(sendIntent(text).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
        chooser(context, text)
    }

    fun chooser(context: Context, text: String) {
        val chooser = Intent.createChooser(sendIntent(text), context.getString(R.string.share_remind_chooser))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }
}

/** Editable preview of a reminder; sends only when the user picks Telegram / another app. */
@Composable
fun RemindPreviewDialog(
    title: String,
    initialText: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = PulchiTheme.colors
    var text by remember(initialText) { mutableStateOf(initialText) }
    PulchiGlassDialog(onDismissRequest = onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.share_remind_preview_hint), style = MaterialTheme.typography.bodySmall, color = colors.contentSecondary)
        Spacer(Modifier.height(12.dp))
        PulchiTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = false,
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        PulchiCapsuleButton(
            text = stringResource(R.string.share_remind_telegram),
            icon = Icons.AutoMirrored.Rounded.Send,
            filled = true,
            enabled = text.isNotBlank(),
            onClick = { ShareText.viaTelegram(context, text.trim()); onDismiss() },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PulchiCapsuleButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            PulchiCapsuleButton(
                text = stringResource(R.string.share_remind_other_apps),
                icon = Icons.Rounded.IosShare,
                enabled = text.isNotBlank(),
                onClick = { ShareText.chooser(context, text.trim()); onDismiss() },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Reminder preview for a loan person (null text = they owe you nothing; nothing shown). */
@Composable
fun PersonRemindDialog(person: LoanPerson, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // Keyed by identity, not the whole row: the row is rebuilt on every data/FX emission, which
    // would reset the message the user is editing.
    val text = remember(person.key) { LoanReminderMessage.forPerson(ReminderTemplates.from(context), person) }
    if (text == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onDismiss() }
        return
    }
    RemindPreviewDialog(
        title = stringResource(R.string.share_remind_title, person.name),
        initialText = text,
        onDismiss = onDismiss
    )
}
