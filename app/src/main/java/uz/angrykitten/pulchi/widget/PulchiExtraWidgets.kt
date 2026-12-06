package uz.angrykitten.pulchi.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider as dayNight
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.TransactionType
import java.util.Locale

/* ============================== Today (2x2) ============================== */

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayGlanceWidget()
}

/** Small square: spent today, what's safe to spend, and a quick-add "+". */
class TodayGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 110.dp), DpSize(160.dp, 160.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context, recentCount = 0)
        val locale = Locale.getDefault()
        val todayLabel = context.getString(R.string.w_today).uppercase(locale)
        val spentLabel = context.getString(R.string.w_spent)
        val safeLabel = context.getString(R.string.w_safe_today)
        val monthLabel = context.getString(R.string.w_month_spent)

        provideContent {
            val roomy = LocalSize.current.height >= 150.dp
            val heroRoom = LocalSize.current.width - 28.dp
            GlassWidgetSurface(onClick = actionStartActivity(openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = todayLabel,
                        style = TextStyle(color = WidgetColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    GlassAddButton(context, size = if (roomy) 36.dp else 30.dp)
                }
                Spacer(GlanceModifier.defaultWeight())
                WidgetHero(snap.money(snap.todaySpentMinor), size = if (roomy) 28.sp else 22.sp, fitWidth = heroRoom)
                WidgetLabel(spentLabel)
                Spacer(GlanceModifier.height(if (roomy) 10.dp else 6.dp))
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .glassPanel()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    WidgetLabel(if (snap.hasBudget) safeLabel else monthLabel, size = 10.sp)
                    Text(
                        text = snap.money(if (snap.hasBudget) snap.dailySafeMinor else snap.expenseMinor),
                        style = TextStyle(
                            color = if (snap.hasBudget) WidgetColors.income else WidgetColors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/* ============================== This month (4x2) ============================== */

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthGlanceWidget()
}

/** Wide card: month balance, income vs expense and a mini budget bar. */
class MonthGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(220.dp, 110.dp), DpSize(260.dp, 170.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context, recentCount = 0)
        val locale = Locale.getDefault()
        val title = snap.monthLabel.uppercase(locale)
        val daysLeft = context.resources.getQuantityString(R.plurals.w_days_left, snap.daysLeft, snap.daysLeft)
        val balanceLabel = context.getString(R.string.w_balance)
        val incomeLabel = context.getString(R.string.main_type_income)
        val expenseLabel = context.getString(R.string.main_type_expense)
        val pct = (snap.budgetFraction * 100).toInt()
        val budgetText = if (snap.totalBudgetMinor > 0L) {
            context.getString(R.string.w_budget_pct, pct)
        } else {
            context.getString(R.string.w_no_budget)
        }
        val overBudget = snap.totalBudgetMinor > 0L && snap.expenseMinor > snap.totalBudgetMinor

        provideContent {
            val tall = LocalSize.current.height >= 160.dp
            val room = LocalSize.current.width - 28.dp
            GlassWidgetSurface(onClick = actionStartActivity(openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = TextStyle(color = WidgetColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    WidgetLabel(daysLeft, color = WidgetColors.textTertiary, size = 10.sp)
                }
                Spacer(GlanceModifier.height(if (tall) 8.dp else 2.dp))
                if (tall) WidgetLabel(balanceLabel, size = 10.sp)
                WidgetHero(snap.money(snap.balanceMinor), size = if (tall) 28.sp else 22.sp, fitWidth = room)
                Spacer(GlanceModifier.height(if (tall) 10.dp else 4.dp))
                if (tall) {
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        FlowPanel(incomeLabel, "↑ " + snap.money(snap.incomeMinor), isIncome = true, modifier = GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        FlowPanel(expenseLabel, "↓ " + snap.money(snap.expenseMinor), isIncome = false, modifier = GlanceModifier.defaultWeight())
                    }
                } else {
                    // Each half gets equal room and shrinks its own text, so a big income
                    // can't push the expense off the edge.
                    val income = "↑ " + snap.money(snap.incomeMinor)
                    val expense = "↓ " + snap.money(snap.expenseMinor)
                    val half = ((room - 14.dp) / 2).value
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = income,
                            style = TextStyle(color = WidgetColors.income, fontSize = WidgetFormat.fitTextSp(income, 13f, half, 10f).sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(14.dp))
                        Text(
                            text = expense,
                            style = TextStyle(color = WidgetColors.expense, fontSize = WidgetFormat.fitTextSp(expense, 13f, half, 10f).sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1
                        )
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (snap.totalBudgetMinor > 0L) {
                    LinearProgressIndicator(
                        progress = snap.budgetFraction.coerceIn(0f, 1f),
                        modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
                        color = if (overBudget) WidgetColors.expense else WidgetColors.accent,
                        backgroundColor = WidgetColors.track
                    )
                    Spacer(GlanceModifier.height(4.dp))
                }
                WidgetLabel(budgetText, color = if (overBudget) WidgetColors.expense else WidgetColors.textSecondary, size = 10.sp)
            }
        }
    }
}

@Composable
private fun FlowPanel(label: String, value: String, isIncome: Boolean, modifier: GlanceModifier) {
    Column(modifier = modifier.glassPanel().padding(horizontal = 10.dp, vertical = 8.dp)) {
        WidgetLabel(label, size = 10.sp)
        Text(
            text = value,
            style = TextStyle(
                color = if (isIncome) WidgetColors.income else WidgetColors.expense,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

/* ============================== Recent (4x3) ============================== */

class RecentWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentGlanceWidget()
}

/** Last few transactions with category colour, plus a quick-add "+". */
class RecentGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(220.dp, 140.dp), DpSize(250.dp, 200.dp), DpSize(250.dp, 260.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context, recentCount = 4)
        val title = context.getString(R.string.w_recent)
        val empty = context.getString(R.string.w_recent_empty)

        provideContent {
            val h = LocalSize.current.height
            val rows = when {
                h >= 250.dp -> 4
                h >= 190.dp -> 3
                else -> 2
            }
            GlassWidgetSurface(onClick = actionStartActivity(openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = title,
                            style = TextStyle(color = WidgetColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        WidgetLabel(snap.monthLabel + " · ↓ " + snap.money(snap.expenseMinor), size = 10.sp)
                    }
                    GlassAddButton(context, size = 34.dp)
                }
                Spacer(GlanceModifier.height(8.dp))
                if (snap.recent.isEmpty()) {
                    Box(
                        modifier = GlanceModifier.fillMaxSize().glassPanel(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = empty,
                            style = TextStyle(color = WidgetColors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center),
                            modifier = GlanceModifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .glassPanel()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        snap.recent.take(rows).forEach { tx -> RecentRow(snap, tx) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(snap: WidgetSnapshot, tx: WidgetTx) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(26.dp)
                .background(dayNight(day = tx.color.copy(alpha = 0.18f), night = tx.color.copy(alpha = 0.28f)))
                .cornerRadius(9.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .background(dayNight(day = tx.color, night = tx.color))
                    .cornerRadius(4.dp)
            ) {}
        }
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = tx.title,
                style = TextStyle(color = WidgetColors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Text(
                text = tx.subtitle,
                style = TextStyle(color = WidgetColors.textTertiary, fontSize = 10.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        val isIncome = tx.type == TransactionType.INCOME
        Text(
            text = when (tx.type) {
                TransactionType.INCOME -> snap.money(tx.amountMinor, showPlus = true)
                TransactionType.EXPENSE -> if (snap.privacy) WIDGET_MASK else "−" + snap.money(tx.amountMinor)
                else -> snap.money(tx.amountMinor)
            },
            style = TextStyle(
                color = if (isIncome) WidgetColors.income else WidgetColors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

/* ============================== Quick add (2x1 / 4x1) ============================== */

class QuickAddWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickAddGlanceWidget()
}

/** Slim bar with one-tap Expense / Income buttons that open the add sheet. */
class QuickAddGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 48.dp), DpSize(200.dp, 48.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val expenseLabel = context.getString(R.string.main_type_expense)
        val incomeLabel = context.getString(R.string.main_type_income)

        provideContent {
            val wide = LocalSize.current.width >= 190.dp
            GlassWidgetSurface(onClick = null, padding = 6.dp) {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickButton(
                        text = if (wide) "−  $expenseLabel" else "−",
                        accent = true,
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                            .clickable(actionStartActivity(quickAddIntent(context, TransactionType.EXPENSE)))
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    QuickButton(
                        text = if (wide) "+  $incomeLabel" else "+",
                        accent = false,
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                            .clickable(actionStartActivity(quickAddIntent(context, TransactionType.INCOME)))
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickButton(text: String, accent: Boolean, modifier: GlanceModifier) {
    Box(
        modifier = modifier
            .background(ImageProvider(if (accent) R.drawable.widget_accent_pill else R.drawable.widget_glass_panel))
            .cornerRadius(android.R.dimen.system_app_widget_inner_radius),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = if (accent) WidgetColors.onAccent else WidgetColors.income,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}
