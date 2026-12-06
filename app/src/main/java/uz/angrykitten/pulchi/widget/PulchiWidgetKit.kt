package uz.angrykitten.pulchi.widget

import androidx.core.net.toUri
import androidx.core.graphics.toColorInt
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as dayNight
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.MainActivity
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.repository.TransactionAggregateRepository
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.util.currentCycleYearMonth
import uz.angrykitten.pulchi.ui.util.daysRemainingInCycle
import uz.angrykitten.pulchi.ui.util.defaultNameRes
import uz.angrykitten.pulchi.ui.util.formatTransactionDate
import uz.angrykitten.pulchi.ui.util.getMonthRange
import uz.angrykitten.pulchi.ui.util.monthName
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

/** Aggregate queries for widget data (agent "perf"); kept beside the loader that uses them. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PulchiWidgetDataEntryPoint {
    fun transactionAggregates(): TransactionAggregateRepository
}

/** Shown instead of amounts while privacy mode is on. */
internal const val WIDGET_MASK = "•••"

/** Liquid-glass palette for widgets: dark text on light glass, white text on dark glass. */
internal object WidgetColors {
    val textPrimary: ColorProvider = dayNight(day = Color(0xFF14141D), night = Color(0xFFF7F7FB))
    // Glass is translucent now, so secondary/tertiary stay strong enough over any wallpaper.
    val textSecondary: ColorProvider = dayNight(day = Color(0xFF474759), night = Color(0xD1FFFFFF))
    val textTertiary: ColorProvider = dayNight(day = Color(0xFF63637A), night = Color(0xA6FFFFFF))
    val accent: ColorProvider = dayNight(day = Color(0xFF6753E0), night = Color(0xFF8B78FF))
    val income: ColorProvider = dayNight(day = Color(0xFF12945F), night = Color(0xFF3DDC97))
    val expense: ColorProvider = dayNight(day = Color(0xFFD64545), night = Color(0xFFFF8080))
    val track: ColorProvider = dayNight(day = Color(0x1F14141D), night = Color(0x26FFFFFF))
    val onAccent: ColorProvider = dayNight(day = Color.White, night = Color.White)
}

/** One recent transaction, already resolved to display strings. */
internal data class WidgetTx(
    val title: String,
    val subtitle: String,
    val amountMinor: Long,
    val type: TransactionType,
    val color: Color
)

/** Everything the widgets show, loaded once per update. */
internal data class WidgetSnapshot(
    val currency: String,
    val privacy: Boolean,
    val todaySpentMinor: Long,
    val dailySafeMinor: Long,
    val hasBudget: Boolean,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val totalBudgetMinor: Long,
    val daysLeft: Int,
    val monthLabel: String,
    val recent: List<WidgetTx>
) {
    val balanceMinor: Long get() = incomeMinor - expenseMinor
    val budgetFraction: Float
        get() = if (totalBudgetMinor > 0L) expenseMinor.toFloat() / totalBudgetMinor.toFloat() else 0f

    fun money(minor: Long, showPlus: Boolean = false): String =
        if (privacy) WIDGET_MASK else MoneyFormatter.format(Money(minor), currency, showPlus)
}

internal suspend fun loadWidgetSnapshot(context: Context, recentCount: Int = 4): WidgetSnapshot {
    val ep = EntryPointAccessors.fromApplication(context.applicationContext, PulchiWidgetEntryPoint::class.java)
    val prefs = ep.userPreferences()
    val currency = prefs.currencySymbol.first()
    val privacy = prefs.privacyModeEnabled.first()
    val startDay = prefs.monthStartDay.first()

    // Same cycle as Home: the one containing today (start day 25 on 5 Dec -> from 25 Nov).
    val (year, month) = currentCycleYearMonth(startDay)
    val (cycleStart, cycleEnd) = getMonthRange(year, month, startDay)
    // Totals are in the base currency: SQL sums per wallet, each converted once (no row scan).
    val fx = ep.baseCurrencyConverter().current()
    val aggregates = EntryPointAccessors.fromApplication(context.applicationContext, PulchiWidgetDataEntryPoint::class.java)
        .transactionAggregates()
    val cycleSums = aggregates.periodSumsOnce(cycleStart, cycleEnd)
    val limits = ep.budgetRepository().getAllLimits().first()
    // Overall monthly budget when set, else the sum of category limits (same as the Budgets screen).
    val totalBudgetMinor = uz.angrykitten.pulchi.ui.screens.budgets.OverallBudget.effectiveTotal(
        prefs.overallBudgetMinor.first(),
        limits.sumOf { it.monthlyLimitMinor }
    )
    val incomeMinor = fx.sumBaseMinor(cycleSums, TransactionType.INCOME)
    val expenseMinor = fx.sumBaseMinor(cycleSums, TransactionType.EXPENSE)

    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val todaySpentMinor = fx.sumBaseMinor(
        aggregates.periodSumsOnce(maxOf(todayStart, cycleStart), cycleEnd),
        TransactionType.EXPENSE
    )

    val daysLeft = daysRemainingInCycle(year, month, startDay)
    val safe = ep.calculateSafeToSpend().invoke(totalBudgetMinor, incomeMinor, expenseMinor, daysLeft)

    val categories = ep.categoryTagRepository().getAllCategories().first().associateBy { it.id }
    val todayLabel = context.getString(R.string.w_today)
    val yesterdayLabel = context.getString(R.string.w_yesterday)
    val typeLabels = mapOf(
        TransactionType.EXPENSE to context.getString(R.string.main_type_expense),
        TransactionType.INCOME to context.getString(R.string.main_type_income),
        TransactionType.TRANSFER to context.getString(R.string.main_type_transfer)
    )
    val recent = aggregates.latestOnce(recentCount).map { tx ->
        val cat = categories[tx.categoryId]
        val catName = cat?.let { c ->
            (if (c.isDefault) defaultNameRes(c.name) else null)?.let { context.getString(it) } ?: c.name
        } ?: typeLabels[tx.type].orEmpty()
        val color = cat?.colorHex
            ?.let { runCatching { Color(it.toColorInt()) }.getOrNull() }
            ?: Color(0xFF8B78FF)
        WidgetTx(
            title = tx.note.ifBlank { tx.payee }.ifBlank { catName },
            subtitle = "$catName · ${formatTransactionDate(tx.date, todayLabel, yesterdayLabel)}",
            // Widgets label every amount with the base symbol, so show the base equivalent.
            amountMinor = fx.baseMinor(tx),
            type = tx.type,
            color = color
        )
    }

    return WidgetSnapshot(
        currency = currency,
        privacy = privacy,
        todaySpentMinor = todaySpentMinor,
        dailySafeMinor = safe.dailySafeMinor,
        hasBudget = safe.hasConfiguredBudgets || totalBudgetMinor > 0L,
        incomeMinor = incomeMinor,
        expenseMinor = expenseMinor,
        totalBudgetMinor = totalBudgetMinor,
        daysLeft = daysLeft,
        monthLabel = if (startDay == 1) monthName(month) else context.getString(R.string.w_this_month),
        recent = recent
    )
}

/* ---------- Intents (same contract as QuickAddTileService and app shortcuts) ---------- */

internal fun quickAddIntent(context: Context, type: TransactionType = TransactionType.EXPENSE): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = "uz.angrykitten.pulchi.ACTION_QUICK_ADD"
        putExtra("extra_quick_add_type", type.name)
        // Distinct data keeps expense/income PendingIntents from collapsing into one.
        data = "pulchi://widget/quick-add/${type.name.lowercase()}".toUri()
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

internal fun openAppIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

/* ---------- Shared glass building blocks ---------- */

/** Root glass slab: translucent gradient + light rim, system widget corner radius. */
@Composable
internal fun GlassWidgetSurface(
    onClick: Action?,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    var modifier = GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .background(ImageProvider(R.drawable.widget_glass_bg))
        .cornerRadius(android.R.dimen.system_app_widget_background_radius)
    if (onClick != null) modifier = modifier.clickable(onClick)
    Column(modifier = modifier.padding(padding), content = content)
}

/** Inner frosted panel used to group content inside a widget. */
internal fun GlanceModifier.glassPanel(): GlanceModifier =
    this.background(ImageProvider(R.drawable.widget_glass_panel)).cornerRadius(16.dp)

/** Frosted glass capsule for chips and stat pills; [height] sets the fully rounded radius. */
internal fun GlanceModifier.glassPill(height: Dp = 28.dp): GlanceModifier =
    this.background(ImageProvider(R.drawable.widget_glass_pill)).cornerRadius(height / 2)

/** Round frosted glass icon button (e.g. refresh), icon tinted with the accent. */
@Composable
internal fun GlassIconButton(
    icon: Int,
    contentDescription: String,
    onClick: Action,
    size: Dp = 32.dp
) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(ImageProvider(R.drawable.widget_glass_circle))
            .cornerRadius(size / 2)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(WidgetColors.accent),
            modifier = GlanceModifier.size(size * 0.55f)
        )
    }
}

/** Round violet "+" button that opens the add sheet. */
@Composable
internal fun GlassAddButton(context: Context, size: Dp = 36.dp, type: TransactionType = TransactionType.EXPENSE) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(ImageProvider(R.drawable.widget_accent_circle))
            .cornerRadius(size / 2)
            .clickable(actionStartActivity(quickAddIntent(context, type))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.widget_ic_add),
            contentDescription = context.getString(R.string.w_add_cd),
            modifier = GlanceModifier.size(size * 0.5f)
        )
    }
}

@Composable
internal fun WidgetLabel(text: String, color: ColorProvider = WidgetColors.textSecondary, size: TextUnit = 11.sp) {
    Text(
        text = text,
        style = TextStyle(color = color, fontSize = size, fontWeight = FontWeight.Medium),
        maxLines = 1
    )
}

/**
 * Big bold amount. Pass [fitWidth] (the room it has) to shrink long amounts instead of
 * letting Glance ellipsize them.
 */
@Composable
internal fun WidgetHero(
    text: String,
    size: TextUnit = 24.sp,
    color: ColorProvider = WidgetColors.textPrimary,
    fitWidth: Dp? = null
) {
    val fontSize = if (fitWidth != null) WidgetFormat.fitTextSp(text, size.value, fitWidth.value).sp else size
    Text(
        text = text,
        style = TextStyle(color = color, fontSize = fontSize, fontWeight = FontWeight.Bold),
        maxLines = 1
    )
}

/* ---------- Refresh ---------- */

/** Single place that refreshes every Pulchi home-screen widget. */
object PulchiWidgets {

    private val observing = AtomicBoolean(false)

    /** Re-renders all placed Pulchi widgets. Cheap when none are placed. */
    suspend fun refreshAll(context: Context) {
        val app = context.applicationContext
        runCatching { PulchiGlanceWidget().updateAll(app) }
        runCatching { TodayGlanceWidget().updateAll(app) }
        runCatching { MonthGlanceWidget().updateAll(app) }
        runCatching { RecentGlanceWidget().updateAll(app) }
        runCatching { QuickAddGlanceWidget().updateAll(app) }
        runCatching { RatesGlanceWidget().updateAll(app) }
    }

    /**
     * Keeps widgets in sync for as long as [scope] lives: any change to transactions, budgets,
     * categories, wallets, exchange rates, currency, cycle start or privacy mode triggers a (debounced) refresh.
     * Safe to call more than once; only the first call starts observing.
     */
    @OptIn(FlowPreview::class)
    fun startAutoRefresh(context: Context, scope: CoroutineScope) {
        if (!observing.compareAndSet(false, true)) return
        val app = context.applicationContext
        val ep = EntryPointAccessors.fromApplication(app, PulchiWidgetEntryPoint::class.java)
        scope.launch {
            merge(
                // Room flows re-emit on every write to their table, so these act as change signals.
                ep.transactionRepository().getRecent().map { },
                ep.budgetRepository().getAllLimits().map { },
                ep.categoryTagRepository().getAllCategories().map { },
                ep.userPreferences().privacyModeEnabled.map { },
                ep.userPreferences().currencySymbol.map { },
                ep.userPreferences().monthStartDay.map { },
                ep.userPreferences().overallBudgetMinor.map { },
                // Wallets (currency, rate, balance) + the exchange-rate table: the snapshot
                // re-emits on any wallet write, base-currency change or rate refresh.
                ep.baseCurrencyConverter().snapshot.map { }
            )
                .debounce(600L)
                .collectLatest { refreshAll(app) }
        }
        // The rates widget also shows refresh progress / connectivity, which the money
        // widgets don't care about, so it gets its own lighter observer.
        val fx = EntryPointAccessors.fromApplication(app, RatesWidgetEntryPoint::class.java).exchangeRates()
        scope.launch {
            merge(
                fx.table.map { },
                fx.status.map { },
                fx.online.map { },
                ep.userPreferences().currencySymbol.map { }
            )
                .debounce(400L)
                .collectLatest { runCatching { RatesGlanceWidget().updateAll(app) } }
        }
    }
}
