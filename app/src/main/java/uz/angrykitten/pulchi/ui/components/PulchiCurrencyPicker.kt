package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.content.Context
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterDisplay
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/** Caption under a tile: the localized short word ("so'm", "сум") or, when that is just the symbol, the ISO code. */
private fun currencyCaption(context: Context, symbol: String): String {
    val short = FxCurrencies.shortLabel(context, symbol)
    return if (short != symbol) short else FxCurrencies.isoFor(symbol) ?: symbol
}

/**
 * Equal glass tiles in a fixed grid (symbol centred, code underneath), so every
 * currency lines up regardless of how wide its symbol is.
 */
@Composable
fun PulchiCurrencyPicker(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 4
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val context = LocalContext.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val gap = 10.dp
    val tileWidth = (maxWidth - gap * (columns - 1)) / columns
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        options.chunked(columns).forEach { row ->
            // Fixed-width tiles; an incomplete last row is centred under the full ones.
            Row(horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                row.forEach { symbol ->
                    val isSel = symbol == selected
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(20.dp)
                    var m = Modifier
                        .width(tileWidth)
                        .heightIn(min = 72.dp)
                        .pulchiPressScale(interaction, 0.94f)
                    m = if (isSel) {
                        m.clip(shape)
                            .background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)))
                            .border(0.75.dp, Color.White.copy(alpha = 0.4f), shape)
                    } else {
                        m.glass(shape = shape, elevation = 0.dp)
                    }
                    Box(
                        modifier = m
                            .clip(shape)
                            .semantics { this.selected = isSel }
                            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton) {
                                haptics.tick()
                                onSelect(symbol)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                symbol,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = InterDisplay),
                                color = if (isSel) Color.White else colors.contentPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Text(
                                remember(symbol, context) { currencyCaption(context, symbol) },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSel) Color.White.copy(alpha = 0.8f) else colors.contentTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    }
}
