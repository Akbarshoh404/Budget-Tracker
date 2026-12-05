package uz.angrykitten.pulchi.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import uz.angrykitten.pulchi.R
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.theme.InterNumeric
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiAmbientGlow

/** Shown in place of hidden figures, like "•••• UZS" in banking apps. */
const val MaskedFigure = "••••"

/**
 * Money figure that shrinks to fit: a large UZS amount ("250 000 000 UZS" at 44sp, or any
 * amount at 1.3x font scale) scales its type down to the available width (never below 55%)
 * instead of being clipped on a 360dp phone.
 */
@Composable
fun PulchiMoneyText(
    money: Money,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    color: Color = PulchiTheme.colors.contentPrimary,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    privacyMasked: Boolean = false,
    showPositiveSign: Boolean = false,
    animateOdometer: Boolean = true
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val masked = privacyMasked || uz.angrykitten.pulchi.ui.theme.LocalPulchiPrivacyMode.current
        val bounded = constraints.hasBoundedWidth
        val maxPx = constraints.maxWidth
        val fittedStyle = remember(money.minorUnits, currencySymbol, style, showPositiveSign, masked, maxPx, bounded, density) {
            if (!bounded || style.fontSize == TextUnit.Unspecified) return@remember style
            val parts = MoneyFormatter.splitParts(money, currencySymbol)
            val sign = if (money.minorUnits < 0L || (showPositiveSign && money.minorUnits > 0L)) "+" else ""
            val main = sign + if (masked) MaskedFigure else parts.integer
            val sub = (if (parts.prefixSymbol) parts.symbol else " ${parts.symbol}") +
                if (masked) "" else parts.fraction
            val subScale = if (style.fontSize.value >= 24f) 0.58f else 0.78f
            val width = measurer.measure(main, style, maxLines = 1, softWrap = false).size.width +
                measurer.measure(
                    sub,
                    style.copy(fontSize = (style.fontSize.value * subScale).sp, fontWeight = FontWeight.Normal),
                    maxLines = 1,
                    softWrap = false
                ).size.width +
                with(density) { 6.dp.roundToPx() } // spacer + per-digit odometer slack
            if (width <= maxPx) style
            else {
                val k = (maxPx.toFloat() / width).coerceIn(0.55f, 1f)
                style.copy(
                    fontSize = (style.fontSize.value * k).sp,
                    lineHeight = if (style.lineHeight.isSp) (style.lineHeight.value * k).sp else style.lineHeight,
                    letterSpacing = if (style.letterSpacing.isSp) (style.letterSpacing.value * k).sp else style.letterSpacing
                )
            }
        }
        PulchiMoneyTextRow(
            money = money,
            currencySymbol = currencySymbol,
            color = color,
            style = fittedStyle,
            privacyMasked = privacyMasked,
            showPositiveSign = showPositiveSign,
            animateOdometer = animateOdometer
        )
    }
}

@Composable
private fun PulchiMoneyTextRow(
    money: Money,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    color: Color,
    style: TextStyle,
    privacyMasked: Boolean,
    showPositiveSign: Boolean,
    animateOdometer: Boolean
) {
    val reducedMotion = LocalPulchiReducedMotion.current
    val effectiveMasked = privacyMasked || uz.angrykitten.pulchi.ui.theme.LocalPulchiPrivacyMode.current
    val parts = remember(money.minorUnits, currencySymbol) {
        MoneyFormatter.splitParts(money, currencySymbol)
    }
    val accessibleText = if (effectiveMasked) {
        stringResource(R.string.main_amount_hidden)
    } else {
        MoneyFormatter.format(money, currencySymbol, showPlus = showPositiveSign)
    }

    var previousMinor by remember { mutableLongStateOf(money.minorUnits) }
    val directionUp = money.minorUnits >= previousMinor
    SideEffect { previousMinor = money.minorUnits }

    val displaySign = when {
        money.minorUnits < 0L -> "−"
        showPositiveSign && money.minorUnits > 0L -> "+"
        else -> ""
    }

    val subScale = if (style.fontSize.value >= 24f) 0.58f else 0.78f
    val subStyle = style.copy(
        fontSize = (style.fontSize.value * subScale).sp,
        fontWeight = FontWeight.Normal,
        color = color.copy(alpha = 0.72f)
    )

    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = accessibleText },
        verticalAlignment = Alignment.Bottom
    ) {
        if (effectiveMasked) {
            // Banking-app convention: keep the currency, replace the figure with dots.
            if (parts.prefixSymbol) {
                Text(text = parts.symbol, style = subStyle, modifier = Modifier.alignByBaseline())
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = MaskedFigure,
                style = style.copy(color = color.copy(alpha = 0.9f), letterSpacing = (style.fontSize.value * 0.06f).sp),
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
            if (!parts.prefixSymbol) {
                Text(text = " ${parts.symbol}", style = subStyle, modifier = Modifier.alignByBaseline())
            }
            return@Row
        }
        if (displaySign.isNotEmpty()) {
            Text(
                text = displaySign,
                style = style.copy(color = color),
                modifier = Modifier.alignByBaseline()
            )
        }
        if (parts.prefixSymbol) {
            Text(
                text = parts.symbol,
                style = subStyle,
                modifier = Modifier.alignByBaseline()
            )
        }
        if (animateOdometer && !reducedMotion && !effectiveMasked) {
            parts.integer.forEachIndexed { index, ch ->
                AnimatedContent(
                    targetState = ch,
                    modifier = Modifier.alignByBaseline(),
                    transitionSpec = {
                        val enter = slideInVertically(PulchiMotionSpecs.gentle()) { h ->
                            if (directionUp) h / 2 else -h / 2
                        } + fadeIn(PulchiMotionSpecs.enterTween(180))
                        val exit = slideOutVertically(PulchiMotionSpecs.gentle()) { h ->
                            if (directionUp) -h / 2 else h / 2
                        } + fadeOut(PulchiMotionSpecs.exitTween(140))
                        enter togetherWith exit
                    },
                    label = "odometer_$index"
                ) { digitChar ->
                    Text(
                        text = digitChar.toString(),
                        style = style.copy(color = color),
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        } else {
            Text(
                text = parts.integer,
                style = style.copy(color = color),
                modifier = Modifier.alignByBaseline()
            )
        }
        if (parts.fraction.isNotEmpty()) {
            Text(
                text = parts.fraction,
                style = subStyle,
                modifier = Modifier.alignByBaseline()
            )
        }
        if (!parts.prefixSymbol) {
            Text(
                text = " ${parts.symbol}",
                style = subStyle,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
fun PulchiHeroBalance(
    label: String,
    money: Money,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    privacyMasked: Boolean = false,
    accentGlow: Boolean = true,
    valueColor: Color = PulchiTheme.colors.contentPrimary
) {
    val colors = PulchiTheme.colors
    Column(
        modifier = modifier.let {
            if (accentGlow) it.pulchiAmbientGlow(colors.accentPrimary, peakAlpha = 0.07f) else it
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = colors.contentPrimary.copy(alpha = 0.78f)
        )
        PulchiMoneyText(
            money = money,
            currencySymbol = currencySymbol,
            color = valueColor,
            style = MaterialTheme.typography.displayLarge,
            privacyMasked = privacyMasked
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentPrimary.copy(alpha = 0.62f)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080F)
@Composable
private fun PulchiHeroBalanceDarkPreview() {
    PulchiTheme(darkTheme = true) {
        PulchiHeroBalance(
            label = "Safe to spend today",
            money = Money(124_550L),
            currencySymbol = "$",
            subtitle = "14 days left in cycle"
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF7F6F3, fontScale = 2.0f)
@Composable
private fun PulchiHeroBalanceLightLargePreview() {
    PulchiTheme(darkTheme = false) {
        PulchiHeroBalance(
            label = "Safe to spend today",
            money = Money(250_000_000L),
            currencySymbol = "UZS",
            subtitle = "14 days left in cycle"
        )
    }
}
