package uz.angrykitten.pulchi.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import uz.angrykitten.pulchi.MainActivity
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.fx.ExchangeRateRepository
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.data.fx.FxFormat
import uz.angrykitten.pulchi.worker.PulchiNotifications
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RatesWidgetEntryPoint {
    fun exchangeRates(): ExchangeRateRepository
    fun userPreferences(): UserPreferences
}

/** One rate line: "1 $" → "12,700" (in [RatesSnapshot.base]). */
internal data class WidgetRate(val symbol: String, val iso: String, val unitsLabel: String, val value: String)

internal data class RatesSnapshot(
    val base: String,
    val baseIso: String,
    val rates: List<WidgetRate>,
    val status: String
)

private const val MAX_RATES = 4

internal suspend fun loadRatesSnapshot(context: Context): RatesSnapshot {
    val ep = EntryPointAccessors.fromApplication(context.applicationContext, RatesWidgetEntryPoint::class.java)
    val repo = ep.exchangeRates()
    val base = ep.userPreferences().currencySymbol.first()
    // Cold process: the cached table loads asynchronously; give it a moment so the widget
    // doesn't flash built-in rates (the auto-refresh observer re-renders later anyway).
    if (repo.table.value.isBundled) withTimeoutOrNull(800L) { repo.table.first { !it.isBundled } }

    val table = repo.table.value
    val rates = WidgetFormat.pickRateSymbols(base, MAX_RATES).mapNotNull { symbol ->
        val rate = table.rate(symbol, base) ?: return@mapNotNull null
        val q = WidgetFormat.quote(rate)
        WidgetRate(
            symbol = symbol,
            iso = FxCurrencies.isoFor(symbol) ?: symbol,
            unitsLabel = "${WidgetFormat.units(q.units)} $symbol",
            value = "${WidgetFormat.value(q.value)} $base"
        )
    }

    val st = repo.status.value
    val time = if (table.fetchedAtMs > 0L) FxFormat.fetchedAt(table.fetchedAtMs) else ""
    val status = when (WidgetFormat.ratesStatus(st.refreshing, table.isBundled, repo.online.value, st.lastAttemptFailed)) {
        WidgetFormat.RatesStatus.UPDATING -> context.getString(R.string.w_rates_updating)
        WidgetFormat.RatesStatus.BUILT_IN -> context.getString(R.string.w_rates_builtin)
        WidgetFormat.RatesStatus.OFFLINE -> context.getString(R.string.w_rates_offline, time)
        WidgetFormat.RatesStatus.UPDATED -> context.getString(R.string.w_rates_updated, time)
    }
    return RatesSnapshot(base = base, baseIso = FxCurrencies.isoFor(base) ?: base, rates = rates, status = status)
}

/** Opens the app on the exchange-rates page (same routing contract as notifications). */
internal fun ratesIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(PulchiNotifications.EXTRA_TARGET, PulchiNotifications.Target.RATES.name)
        // Distinct data keeps this PendingIntent from merging with the plain "open app" one.
        data = "pulchi://widget/rates".toUri()
    }

/** Refresh button: downloads fresh rates (no-op offline), then re-renders. */
class RefreshRatesAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext
        val repo = EntryPointAccessors.fromApplication(app, RatesWidgetEntryPoint::class.java).exchangeRates()
        runCatching { repo.refresh() }
        runCatching { RatesGlanceWidget().updateAll(app) }
    }
}

class RatesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RatesGlanceWidget()
}

/** Exchange rates vs the base currency: 2x1 single rate, 2x2 list, 4x2 pills, 4x3 detailed list. */
class RatesGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SLIM, SQUARE, WIDE, TALL)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadRatesSnapshot(context)
        val title = context.getString(R.string.w_rates_title)
        val baseLabel = context.getString(R.string.w_rates_base, snap.baseIso)
        val refreshCd = context.getString(R.string.w_rates_refresh_cd)
        val names = snap.rates.associate { it.symbol to FxCurrencies.displayName(context, it.symbol) }

        provideContent {
            val size = LocalSize.current
            val open = actionStartActivity(ratesIntent(context))
            val refresh = actionRunCallback<RefreshRatesAction>()
            when {
                size.height < SQUARE.height -> SlimRates(snap, open, refresh, refreshCd)
                size.width < WIDE.width -> SquareRates(snap, title, open, refresh, refreshCd)
                size.height < TALL.height -> WideRates(snap, title, baseLabel, open, refresh, refreshCd)
                else -> TallRates(snap, title, baseLabel, names, open, refresh, refreshCd)
            }
        }
    }

    private companion object {
        val SLIM = DpSize(110.dp, 48.dp)
        val SQUARE = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(220.dp, 110.dp)
        val TALL = DpSize(220.dp, 180.dp)
    }
}

/* ---------- Layouts ---------- */

@Composable
private fun RatesHeader(
    title: String,
    subtitle: String?,
    refresh: androidx.glance.action.Action,
    refreshCd: String
) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title.uppercase(Locale.getDefault()),
                style = TextStyle(color = WidgetColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            if (subtitle != null) WidgetLabel(subtitle, color = WidgetColors.textTertiary, size = 10.sp)
        }
        GlassIconButton(R.drawable.widget_ic_refresh, refreshCd, refresh, size = 30.dp)
    }
}

/** 2x1: the first rate only, e.g. "1 $" / "12,700 UZS". */
@Composable
private fun SlimRates(snap: RatesSnapshot, open: androidx.glance.action.Action, refresh: androidx.glance.action.Action, refreshCd: String) {
    val width = LocalSize.current.width
    GlassWidgetSurface(onClick = open, padding = 10.dp) {
        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                val first = snap.rates.firstOrNull()
                if (first != null) {
                    WidgetLabel(first.unitsLabel, size = 10.sp)
                    WidgetHero("${first.value} ${snap.base}", size = 17.sp, fitWidth = width - 20.dp - 34.dp)
                } else {
                    WidgetLabel(snap.status, size = 10.sp)
                }
            }
            Spacer(GlanceModifier.width(4.dp))
            GlassIconButton(R.drawable.widget_ic_refresh, refreshCd, refresh, size = 28.dp)
        }
    }
}

/** 2x2: up to three rows plus the status line. */
@Composable
private fun SquareRates(
    snap: RatesSnapshot,
    title: String,
    open: androidx.glance.action.Action,
    refresh: androidx.glance.action.Action,
    refreshCd: String
) {
    val h = LocalSize.current.height
    val rows = when {
        h >= 150.dp -> 4
        h >= 125.dp -> 3
        else -> 2
    }
    GlassWidgetSurface(onClick = open, padding = 12.dp) {
        // Base + status share the subtitle so the list keeps its room on a small 2x2.
        RatesHeader(title, "${snap.baseIso} · ${snap.status}", refresh, refreshCd)
        Spacer(GlanceModifier.height(6.dp))
        Column(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight().glassPanel()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            snap.rates.take(rows).forEach { r ->
                RateLine(left = r.unitsLabel, value = r.value, vertical = 2.dp)
            }
        }
    }
}

/** 4x2: header with base + status, rates as glass pills side by side. */
@Composable
private fun WideRates(
    snap: RatesSnapshot,
    title: String,
    baseLabel: String,
    open: androidx.glance.action.Action,
    refresh: androidx.glance.action.Action,
    refreshCd: String
) {
    val width = LocalSize.current.width
    val shown = snap.rates.take(if (width >= 280.dp) 4 else 3)
    val pillWidth = (width - 24.dp - 6.dp * (shown.size - 1).coerceAtLeast(0)) / shown.size.coerceAtLeast(1)
    GlassWidgetSurface(onClick = open, padding = 12.dp) {
        RatesHeader(title, "$baseLabel · ${snap.status}", refresh, refreshCd)
        Spacer(GlanceModifier.defaultWeight())
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            shown.forEachIndexed { i, r ->
                if (i > 0) Spacer(GlanceModifier.width(6.dp))
                Column(
                    modifier = GlanceModifier.defaultWeight().glassPill(height = 44.dp)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = r.unitsLabel,
                        style = TextStyle(color = WidgetColors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                        maxLines = 1
                    )
                    Text(
                        text = r.value,
                        style = TextStyle(
                            color = WidgetColors.textPrimary,
                            fontSize = WidgetFormat.fitTextSp(r.value, 14f, (pillWidth - 12.dp).value, minSp = 10f).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 4x3+: detailed list with currency names. */
@Composable
private fun TallRates(
    snap: RatesSnapshot,
    title: String,
    baseLabel: String,
    names: Map<String, String>,
    open: androidx.glance.action.Action,
    refresh: androidx.glance.action.Action,
    refreshCd: String
) {
    GlassWidgetSurface(onClick = open) {
        RatesHeader(title, baseLabel, refresh, refreshCd)
        Spacer(GlanceModifier.height(8.dp))
        Column(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight().glassPanel()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            snap.rates.forEach { r ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "${r.iso}  ${r.symbol}",
                            style = TextStyle(color = WidgetColors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        WidgetLabel(names[r.symbol].orEmpty(), color = WidgetColors.textTertiary, size = 10.sp)
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${r.value} ${snap.base}",
                            style = TextStyle(color = WidgetColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        if (r.unitsLabel != "1 ${r.symbol}") {
                            WidgetLabel(r.unitsLabel, color = WidgetColors.textTertiary, size = 10.sp)
                        }
                    }
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        WidgetLabel(snap.status, color = WidgetColors.textTertiary, size = 10.sp)
    }
}

@Composable
private fun RateLine(left: String, value: String, vertical: androidx.compose.ui.unit.Dp) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = left,
            style = TextStyle(color = WidgetColors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = value,
            style = TextStyle(color = WidgetColors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}
