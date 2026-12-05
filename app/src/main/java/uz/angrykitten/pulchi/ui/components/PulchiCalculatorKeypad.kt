package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import uz.angrykitten.pulchi.R
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.InterNumeric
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
 * Calculator keypad on a FIXED 5-column × 4-row grid, so its height never changes:
 *
 *     7    8    9    ÷    ⌫
 *     4    5    6    ×    =
 *     1    2    3    −    =
 *     000  0    .    +    =
 *
 * "=" is one tall key; it lights up (accent fill) only while an expression is pending.
 * [allowDecimal] = false (UZS, KRW, JPY …) dims and disables ".".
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
    val keyHeight = 52.dp
    val digitRows = listOf(
        listOf("7", "8", "9"),
        listOf("4", "5", "6"),
        listOf("1", "2", "3"),
        listOf("000", "0", ".")
    )
    val operators = listOf("÷", "×", "−", "+")

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val keyWidth = (maxWidth - gap * 4) / 5
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            // Digits: 3 columns
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                digitRows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { key ->
                            val enabled = key != "." || allowDecimal
                            KeypadButton(
                                label = key,
                                isOperator = false,
                                isEquals = false,
                                enabled = enabled,
                                onClick = { onInput(key) },
                                modifier = Modifier.width(keyWidth).height(keyHeight)
                            )
                        }
                    }
                }
            }
            // Operators
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                operators.forEach { op ->
                    KeypadButton(
                        label = op,
                        isOperator = true,
                        isEquals = false,
                        onClick = { onInput(op) },
                        modifier = Modifier.width(keyWidth).height(keyHeight)
                    )
                }
            }
            // Backspace + tall "="
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                KeypadButton(
                    label = "⌫",
                    isOperator = false,
                    isEquals = false,
                    onClick = onBackspace,
                    modifier = Modifier.width(keyWidth).height(keyHeight)
                )
                KeypadButton(
                    label = "=",
                    isOperator = true,
                    isEquals = hasPendingExpression,
                    onClick = onEquals,
                    modifier = Modifier.width(keyWidth).height(keyHeight * 3 + gap * 2)
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    isOperator: Boolean,
    isEquals: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val keyDescription = when (label) {
        "⌫" -> stringResource(R.string.main_key_backspace)
        "=" -> stringResource(R.string.main_key_equals)
        "÷" -> stringResource(R.string.main_key_divide)
        "×" -> stringResource(R.string.main_key_multiply)
        "−" -> stringResource(R.string.main_key_minus)
        "+" -> stringResource(R.string.main_key_plus)
        else -> label
    }

    val shape = GlassShapes.capsule
    val fg = when {
        !enabled -> colors.contentDisabled
        isEquals -> Color.White
        isOperator -> colors.accentPrimary
        else -> colors.contentPrimary
    }

    val surface = if (isEquals) {
        Modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)))
            .border(0.75.dp, Color.White.copy(alpha = 0.4f), shape)
    } else {
        Modifier.glass(
            shape = shape,
            strong = !isOperator,
            tint = if (isOperator) colors.accentSubtle else Color.Unspecified,
            elevation = 0.dp
        )
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pulchiPressScale(interactionSource, 0.93f)
            .then(surface)
            .clip(shape)
            .semantics {
                contentDescription = keyDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (label == "⌫") {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = null,
                tint = colors.contentPrimary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = label,
                fontFamily = InterDisplay,
                fontSize = if (label.length > 1) 17.sp else 20.sp,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
