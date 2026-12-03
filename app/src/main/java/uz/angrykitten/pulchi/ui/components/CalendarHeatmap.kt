package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import java.util.Calendar

/** Monday-first two-letter weekday headers in the current locale. */
private fun dayHeaders(): List<String> {
    val names = java.text.DateFormatSymbols.getInstance(java.util.Locale.getDefault()).shortWeekdays
    // shortWeekdays is indexed by Calendar.SUNDAY(1)..SATURDAY(7)
    return listOf(2, 3, 4, 5, 6, 7, 1).map { idx ->
        names[idx].trimEnd('.').take(2).replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
    }
}

@Composable
fun CalendarHeatmap(
    year: Int,
    month: Int,
    spendByDay: Map<Int, Double>,
    onDayClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    var selectedDay by remember(year, month) { mutableIntStateOf(-1) }

    val (daysInMonth, startOffset) = remember(year, month) {
        val cal = Calendar.getInstance().apply { set(year, month - 1, 1) }
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        days to ((dow + 5) % 7)
    }

    val maxSpend = spendByDay.values.maxOrNull() ?: 0.0
    val totalCells = startOffset + daysInMonth
    val rows = (totalCells + 6) / 7

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            remember { dayHeaders() }.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.contentTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayOfMonth = cellIndex - startOffset + 1
                        if (cellIndex < startOffset || dayOfMonth > daysInMonth) {
                            Box(modifier = Modifier.weight(1f).aspectRatio(1.3f))
                        } else {
                            val spend = spendByDay[dayOfMonth] ?: 0.0
                            val fraction = if (maxSpend > 0.0) (spend / maxSpend).toFloat().coerceIn(0f, 1f) else 0f
                            val cellColor = when {
                                fraction <= 0f -> colors.contentTertiary.copy(alpha = 0.10f)
                                else -> colors.accentPrimary.copy(alpha = 0.18f + 0.82f * fraction)
                            }
                            val isSelected = selectedDay == dayOfMonth
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cellColor)
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, colors.contentPrimary, RoundedCornerShape(8.dp))
                                        else Modifier
                                    )
                                    .semantics { contentDescription = dayOfMonth.toString() }
                                    .clickable {
                                        haptics.tick()
                                        selectedDay = dayOfMonth
                                        onDayClick(dayOfMonth)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (fraction > 0.5f) Color.White else colors.contentSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
