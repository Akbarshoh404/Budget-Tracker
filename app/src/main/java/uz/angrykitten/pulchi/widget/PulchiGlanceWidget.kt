package uz.angrykitten.pulchi.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import uz.angrykitten.pulchi.MainActivity
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.usecase.CalculateSafeToSpendUseCase
import uz.angrykitten.pulchi.ui.util.daysRemainingInCycle
import uz.angrykitten.pulchi.ui.util.getMonthRange
import java.util.Calendar
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PulchiWidgetEntryPoint {
    fun transactionRepository(): TransactionRepository
    fun budgetRepository(): BudgetRepository
    fun userPreferences(): UserPreferences
    fun calculateSafeToSpend(): CalculateSafeToSpendUseCase
}

class PulchiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulchiGlanceWidget()
}

class PulchiGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 120.dp),
            DpSize(220.dp, 120.dp),
            DpSize(260.dp, 220.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ep = EntryPointAccessors.fromApplication(context.applicationContext, PulchiWidgetEntryPoint::class.java)
        val currency = ep.userPreferences().currencySymbol.first()
        val startDay = ep.userPreferences().monthStartDay.first()
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val (cycleStart, cycleEnd) = getMonthRange(year, month, startDay)
        val cycleTxs = ep.transactionRepository().getByMonth(cycleStart, cycleEnd).first()
        val limits = ep.budgetRepository().getAllLimits().first()
        val totalBudgetMinor = limits.sumOf { it.monthlyLimitMinor }
        val incomeMinor = cycleTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val spentMinor = cycleTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val todayStart = todayCal.timeInMillis
        val todaySpentMinor = cycleTxs
            .filter { it.type == TransactionType.EXPENSE && it.date >= todayStart }
            .sumOf { it.amountMinor }

        val daysLeft = daysRemainingInCycle(year, month, startDay)
        val safeResult = ep.calculateSafeToSpend().invoke(totalBudgetMinor, incomeMinor, spentMinor, daysLeft)
        val recent = ep.transactionRepository().getRecent().first().take(3)

        val quickAddIntent = Intent(context, MainActivity::class.java).apply {
            action = "uz.angrykitten.pulchi.ACTION_QUICK_ADD"
            putExtra("extra_quick_add_type", "EXPENSE")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        // Glance content can't read compose-ui resources, so resolve all text up front.
        val locale = Locale.getDefault()
        val safeTodayLabel = context.getString(R.string.safe_to_spend_today).uppercase(locale)
        val todaySpendLabel = context.getString(R.string.main_widget_today_spend).uppercase(locale)
        val addLabel = context.getString(R.string.main_widget_add)
        val pctUsed = if (totalBudgetMinor > 0L) ((spentMinor * 100L) / totalBudgetMinor).toInt() else 0
        val budgetLine = if (totalBudgetMinor > 0L) {
            context.getString(R.string.main_widget_budget_used, pctUsed)
        } else {
            context.getString(R.string.main_widget_today_amount, MoneyFormatter.format(Money(todaySpentMinor), currency))
        }
        val typeLabels = mapOf(
            TransactionType.EXPENSE to context.getString(R.string.main_type_expense),
            TransactionType.INCOME to context.getString(R.string.main_type_income),
            TransactionType.TRANSFER to context.getString(R.string.main_type_transfer)
        )

        val bgColor = ColorProvider(day = Color(0xFFF7F6F3), night = Color(0xFF111118))
        val surfaceColor = ColorProvider(day = Color(0xFFEBEAE4), night = Color(0xFF1A1A28))
        val primaryText = ColorProvider(day = Color(0xFF14141D), night = Color(0xFFF5F5F8))
        val secondaryText = ColorProvider(day = Color(0xFF5A5A6E), night = Color(0xFF9494A8))
        val accentColor = ColorProvider(day = Color(0xFF6753E0), night = Color(0xFF8B78FF))

        provideContent {
            val size = LocalSize.current
            val isLarge = size.height >= 200.dp
            val isMediumOrLarger = size.width >= 200.dp

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bgColor)
                    .cornerRadius(20.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity(openHomeIntent)),
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isMediumOrLarger) safeTodayLabel else todaySpendLabel,
                        style = TextStyle(color = secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (isMediumOrLarger) {
                        Box(
                            modifier = GlanceModifier
                                .background(accentColor)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .clickable(actionStartActivity(quickAddIntent))
                        ) {
                            Text(
                                text = addLabel,
                                style = TextStyle(
                                    color = ColorProvider(Color.White, Color.White),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))
                val heroMoney = if (isMediumOrLarger) {
                    Money(safeResult.dailySafeMinor)
                } else {
                    Money(todaySpentMinor)
                }
                Text(
                    text = MoneyFormatter.format(heroMoney, currency),
                    style = TextStyle(color = primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )

                if (isMediumOrLarger) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = budgetLine,
                        style = TextStyle(color = secondaryText, fontSize = 11.sp)
                    )
                }

                if (isLarge && recent.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(10.dp))
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(surfaceColor)
                            .cornerRadius(14.dp)
                            .padding(10.dp)
                    ) {
                        recent.forEach { tx ->
                            Row(
                                modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tx.note.ifBlank { typeLabels[tx.type].orEmpty() },
                                    style = TextStyle(color = primaryText, fontSize = 12.sp),
                                    modifier = GlanceModifier.defaultWeight(),
                                    maxLines = 1
                                )
                                Text(
                                    text = MoneyFormatter.format(tx.money, currency),
                                    style = TextStyle(color = secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
