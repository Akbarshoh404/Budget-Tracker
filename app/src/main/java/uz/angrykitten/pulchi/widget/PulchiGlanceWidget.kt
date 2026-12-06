package uz.angrykitten.pulchi.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.usecase.CalculateSafeToSpendUseCase
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PulchiWidgetEntryPoint {
    fun transactionRepository(): TransactionRepository
    fun budgetRepository(): BudgetRepository
    fun categoryTagRepository(): CategoryTagRepository
    fun userPreferences(): UserPreferences
    fun calculateSafeToSpend(): CalculateSafeToSpendUseCase
    fun baseCurrencyConverter(): uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
}

class PulchiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulchiGlanceWidget()
}

/** Original resizable overview: safe-to-spend, budget line and (when tall) recent activity. */
class PulchiGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 120.dp),
            DpSize(220.dp, 120.dp),
            DpSize(260.dp, 220.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = loadWidgetSnapshot(context, recentCount = 3)
        val locale = Locale.getDefault()
        val safeTodayLabel = context.getString(R.string.safe_to_spend_today).uppercase(locale)
        val todaySpendLabel = context.getString(R.string.main_widget_today_spend).uppercase(locale)
        val pctUsed = (snap.budgetFraction * 100).toInt()
        val budgetLine = if (snap.totalBudgetMinor > 0L) {
            context.getString(R.string.main_widget_budget_used, pctUsed)
        } else {
            context.getString(R.string.main_widget_today_amount, snap.money(snap.todaySpentMinor))
        }

        provideContent {
            val size = LocalSize.current
            val isLarge = size.height >= 200.dp
            val isWide = size.width >= 200.dp

            GlassWidgetSurface(onClick = actionStartActivity(openAppIntent(context))) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetLabel(if (isWide) safeTodayLabel else todaySpendLabel, size = 10.sp)
                        Spacer(GlanceModifier.height(4.dp))
                        WidgetHero(
                            snap.money(if (isWide) snap.dailySafeMinor else snap.todaySpentMinor),
                            size = if (isWide) 26.sp else 22.sp,
                            // Room left of the "+" button (padding 2x14dp + button + gap).
                            fitWidth = size.width - 28.dp - (if (isWide) 40.dp else 32.dp) - 4.dp
                        )
                    }
                    GlassAddButton(context, size = if (isWide) 40.dp else 32.dp)
                }
                if (isWide) {
                    Spacer(GlanceModifier.height(2.dp))
                    WidgetLabel(budgetLine)
                }
                if (isLarge && snap.recent.isNotEmpty()) {
                    Spacer(GlanceModifier.height(10.dp))
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .glassPanel()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        snap.recent.forEach { tx ->
                            Row(
                                modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tx.title,
                                    style = TextStyle(color = WidgetColors.textPrimary, fontSize = 12.sp),
                                    modifier = GlanceModifier.defaultWeight(),
                                    maxLines = 1
                                )
                                Text(
                                    text = snap.money(tx.amountMinor),
                                    style = TextStyle(
                                        color = WidgetColors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
