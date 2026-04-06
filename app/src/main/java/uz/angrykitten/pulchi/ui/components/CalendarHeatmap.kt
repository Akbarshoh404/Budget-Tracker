package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.theme.expense
import uz.angrykitten.pulchi.ui.theme.warning
import java.util.Calendar

private val DAY_HEADERS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

@Composable
fun CalendarHeatmap(
    year: Int,
    month: Int,
    spendByDay: Map<Int, Double>,
    onDayClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val calendarData = remember(year, month) {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, 1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        // Day of week for the 1st (Calendar.MONDAY=2..SUNDAY=1 → convert to 0=Mon..6=Sun)
        var startDow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun,2=Mon,...,7=Sat
        // Convert to 0=Mon..6=Sun
        val startOffset = (startDow + 5) % 7

        Pair(daysInMonth, startOffset)
    }

    val (daysInMonth, startOffset) = calendarData
    val maxSpend = spendByDay.values.maxOrNull() ?: 0.0
    val cellBase = MaterialTheme.colorScheme.surfaceVariant
    val midColor = MaterialTheme.colorScheme.warning
    val maxColor = MaterialTheme.colorScheme.expense

    Column(modifier = modifier) {
        // Day-of-week header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DAY_HEADERS.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Build grid: total cells = startOffset empty + daysInMonth
        val totalCells = startOffset + daysInMonth
        val rows = (totalCells + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayOfMonth = cellIndex - startOffset + 1

                        if (cellIndex < startOffset || dayOfMonth > daysInMonth) {
                            // Empty cell
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val spend = spendByDay[dayOfMonth] ?: 0.0
                            val fraction = if (maxSpend > 0.0) {
                                (spend / maxSpend).toFloat().coerceIn(0f, 1f)
                            } else 0f

                            val cellColor = when {
                                fraction <= 0f -> cellBase
                                fraction <= 0.5f -> lerp(cellBase, midColor, fraction * 2f)
                                else -> lerp(midColor, maxColor, (fraction - 0.5f) * 2f)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(cellColor)
                                    .clickable { onDayClick(dayOfMonth) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (fraction > 0.4f)
                                        Color.White.copy(alpha = 0.9f)
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
