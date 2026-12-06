package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterDisplay
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

object CalculatorEvaluator {
    /**
     * The "=" result as keypad input: plain digits with a '.' decimal mark in every locale
     * ("2.5", never "2,50" — a ru/uz comma used to be dropped, saving 250 instead of 2.5).
     */
    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        return java.math.BigDecimal.valueOf(value)
            .setScale(2, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun evaluate(expression: String): Double {
        val clean = expression
            // A decimal comma (ru/uz) means the same as '.'; grouping commas never reach here.
            .replace(',', '.')
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace(" ", "")
        if (clean.isBlank()) return 0.0

        val tokens = mutableListOf<String>()
        val numBuf = StringBuilder()
        clean.forEachIndexed { index, ch ->
            if (ch.isDigit() || ch == '.' || (ch == '-' && index == 0)) {
                numBuf.append(ch)
            } else if (ch in listOf('+', '-', '*', '/')) {
                if (numBuf.isNotEmpty()) {
                    tokens.add(numBuf.toString())
                    numBuf.clear()
                }
                tokens.add(ch.toString())
            }
        }
        if (numBuf.isNotEmpty()) tokens.add(numBuf.toString())
        if (tokens.isEmpty()) return 0.0

        // First pass: * and /
        val pass1 = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if ((tok == "*" || tok == "/") && pass1.isNotEmpty() && i + 1 < tokens.size) {
                val left = pass1.removeAt(pass1.lastIndex).toDoubleOrNull() ?: 0.0
                val right = tokens[i + 1].toDoubleOrNull() ?: 0.0
                val res = if (tok == "*") left * right else if (right == 0.0) 0.0 else left / right
                pass1.add(res.toString())
                i += 2
            } else {
                pass1.add(tok)
                i++
            }
        }

        // Second pass: + and -
        var acc = pass1.firstOrNull()?.toDoubleOrNull() ?: 0.0
        var j = 1
        while (j + 1 < pass1.size) {
            val op = pass1[j]
            val rhs = pass1[j + 1].toDoubleOrNull() ?: 0.0
            when (op) {
                "+" -> acc += rhs
                "-" -> acc -= rhs
            }
            j += 2
        }
        return if (acc.isNaN() || acc.isInfinite()) 0.0 else acc
    }

    fun hasOperator(expr: String): Boolean =
        expr.drop(1).any { it in listOf('+', '-', '−', '*', '×', '/', '÷') }
}

/**
 * Calculator keypad: three wide digit columns plus one slim operator rail, on a FIXED
 * 4-row grid (its height never changes):
 *
 *     7    8    9   ┃ ÷ ┃
 *     4    5    6   ┃ × ┃
 *     1    2    3   ┃ − ┃
 *     ·    0    ⌫   ┃ + ┃
 *                   ┃ = ┃
 *
 * - Digits are soft, borderless glass keys; the operators share one glass rail so the pad
 *   reads as "numbers + a tool", not 20 equal boxes.
 * - The bottom-left key is "." for currencies with decimals and "000" for whole-unit ones
 *   (UZS, KRW, JPY …) — [allowDecimal] picks which.
 * - "=" is optional (the amount is evaluated live anyway); it lights up only while an
 *   expression is pending.
 * - Holding ⌫ keeps deleting.
 */
@Composable
fun PulchiCalculatorKeypad(
    onInput: (String) -> Unit,
    onBackspace: () -> Unit,
    onEquals: () -> Unit,
    hasPendingExpression: Boolean,
    modifier: Modifier = Modifier,
    allowDecimal: Boolean = true
) {
    val gap = 8.dp
    val keyHeight = 50.dp
    val railWeight = 0.78f
    val smartKey = if (allowDecimal) "." else "000"
    val digitRows = listOf(
        listOf("7", "8", "9"),
        listOf("4", "5", "6"),
        listOf("1", "2", "3"),
        listOf(smartKey, "0", BACKSPACE)
    )
    val totalHeight = keyHeight * 4 + gap * 3

    Row(
        modifier = modifier.fillMaxWidth().height(totalHeight),
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        Column(
            modifier = Modifier.weight(3f),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            digitRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(keyHeight),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    row.forEach { key ->
                        val keyModifier = Modifier.weight(1f).fillMaxHeight()
                        if (key == BACKSPACE) {
                            BackspaceKey(onBackspace = onBackspace, modifier = keyModifier)
                        } else {
                            DigitKey(label = key, onClick = { onInput(key) }, modifier = keyModifier)
                        }
                    }
                }
            }
        }
        OperatorRail(
            onInput = onInput,
            onEquals = onEquals,
            hasPendingExpression = hasPendingExpression,
            modifier = Modifier.weight(railWeight).fillMaxHeight()
        )
    }
}

private const val BACKSPACE = "⌫"

@Composable
private fun keyDescription(label: String): String = when (label) {
    BACKSPACE -> stringResource(R.string.main_key_backspace)
    "=" -> stringResource(R.string.main_key_equals)
    "÷" -> stringResource(R.string.main_key_divide)
    "×" -> stringResource(R.string.main_key_multiply)
    "−" -> stringResource(R.string.main_key_minus)
    "+" -> stringResource(R.string.main_key_plus)
    else -> label
}

/** Soft glass digit key: no outline, large numeral, press = sink + brighten. */
@Composable
private fun DigitKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val description = keyDescription(label)
    val shape = RoundedCornerShape(18.dp)
    val rest = if (colors.isDark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.62f)
    val down = if (colors.isDark) Color.White.copy(alpha = 0.16f) else colors.accentSubtle
    val fill by animateColorAsState(if (pressed) down else rest, tween(if (pressed) 40 else 220), label = "keyFill")
    Box(
        modifier = modifier
            .pulchiPressScale(interaction, 0.94f)
            .clip(shape)
            .background(fill)
            // Hairline top highlight only — reads as glass without boxing every key.
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.5f), Color.Transparent),
                    endY = 40f
                )
            )
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = InterDisplay,
            fontSize = if (label.length > 1) 19.sp else 25.sp,
            fontWeight = if (label.length > 1) FontWeight.SemiBold else FontWeight.Medium,
            color = colors.contentPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Backspace: no fill, just the glyph; holding it repeats (like a phone keyboard). */
@Composable
private fun BackspaceKey(onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val description = keyDescription(BACKSPACE)
    val latest by rememberUpdatedState(onBackspace)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, tween(120), label = "bkScale")
    val shape = RoundedCornerShape(18.dp)
    val fill by animateColorAsState(
        if (pressed) colors.contentPrimary.copy(alpha = 0.08f) else Color.Transparent,
        tween(140),
        label = "bkFill"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick { latest(); true }
            }
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        haptics.tick()
                        latest()
                        // Hold: after a beat, keep deleting until the finger lifts.
                        val repeatJob = launch {
                            delay(380)
                            while (true) {
                                latest()
                                delay(70)
                            }
                        }
                        waitForUpOrCancellation()
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = null,
            tint = colors.contentPrimary,
            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        )
    }
}

/** One glass capsule holding ÷ × − + =; "=" fills with the accent only while it would do something. */
@Composable
private fun OperatorRail(
    onInput: (String) -> Unit,
    onEquals: () -> Unit,
    hasPendingExpression: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .glass(shape = shape, strong = false, tint = colors.accentSubtle, elevation = 0.dp)
            .clip(shape)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf("÷", "×", "−", "+").forEach { op ->
            RailKey(
                label = op,
                highlighted = false,
                enabled = true,
                onClick = { onInput(op) },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
        RailKey(
            label = "=",
            highlighted = hasPendingExpression,
            enabled = hasPendingExpression,
            onClick = onEquals,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
private fun RailKey(
    label: String,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val description = keyDescription(label)
    val shape = RoundedCornerShape(16.dp)
    val bg by animateColorAsState(
        when {
            highlighted -> colors.accentPrimary
            pressed -> colors.accentPrimary.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        tween(if (pressed) 40 else 200),
        label = "railBg"
    )
    val fg by animateColorAsState(
        when {
            highlighted -> Color.White
            !enabled -> colors.accentPrimary.copy(alpha = 0.35f)
            else -> colors.accentPrimary
        },
        tween(200),
        label = "railFg"
    )
    Box(
        modifier = modifier
            .pulchiPressScale(interaction, 0.9f)
            .clip(shape)
            .background(bg)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = InterDisplay,
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}
