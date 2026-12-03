package uz.angrykitten.pulchi.ui.theme

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.PulchiHaptics
import uz.angrykitten.pulchi.ui.motion.PulchiMotionSpecs
import uz.angrykitten.pulchi.ui.motion.rememberPulchiReducedMotion

// Legacy primitive aliases preserved for incremental migration
val PulchiPurple = Color(0xFF8B78FF)
val PulchiPurpleDark = Color(0xFF6A5AE0)
val PulchiPurpleLight = Color(0xFFA78BFA)
val PulchiPurpleBg = Color(0xFFEDE9FF)

val IncomeGreen = Color(0xFF1DB87E)
val ExpenseRed = Color(0xFFEB5353)
val WarningAmber = Color(0xFFF0A030)
val DangerRed = Color(0xFFA32D2D)

val DarkBackground = Color(0xFF08080F)
val DarkNav = Color(0xFF111118)
val DarkCard = Color(0xFF1A1A28)
val DarkSurface = Color(0xFF252535)
val DarkBorder = Color(0x14FFFFFF)

val TextPrimary = Color(0xFFF5F5F8)
val TextSecondary = Color(0xFF9494A8)
val TextHint = Color(0xFF6E6E84)

val LightBackground = Color(0xFFF7F6F3)
val LightCard = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF0EEE9)
val LightBorder = Color(0xFFE2DFD7)
val LightNav = Color(0xFFFFFFFF)

val LightTextPrimary = Color(0xFF161622)
val LightTextSecondary = Color(0xFF5C596E)
val LightTextHint = Color(0xFF9E9AAE)

/**
 * Inter variable with its optical-size axis, used like SF Pro Text / Display:
 * small text gets the open "Text" cut (opsz 14), titles a middle cut, and large
 * headings/numbers the tighter "Display" cut (opsz 32).
 */
@OptIn(ExperimentalTextApi::class)
private fun interFamily(opsz: Float) = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(
            resId = R.font.inter_variable,
            weight = FontWeight(w),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w),
                FontVariation.Setting("opsz", opsz)
            )
        )
    }
)

val InterNumeric = interFamily(14f)
val InterTitle = interFamily(20f)
val InterDisplay = interFamily(32f)

/** Display/body family. Inter is the closest bundled stand-in for SF Pro. */
val DmSans: FontFamily get() = InterNumeric

val PulchiTypography = Typography(
    // Big numbers (hero balance, stats): Display cut, tabular figures.
    displayLarge = TextStyle(
        fontFamily = InterDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum, lnum"
    ),
    displayMedium = TextStyle(
        fontFamily = InterDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum, lnum"
    ),
    displaySmall = TextStyle(
        fontFamily = InterDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.35).sp,
        fontFeatureSettings = "tnum, lnum"
    ),
    // Large titles ("Overview", "Stats"): heavy Display cut, tight like iOS large titles.
    headlineLarge = TextStyle(
        fontFamily = InterDisplay,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = InterDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.35).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = InterTitle,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = InterTitle,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterTitle,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.05).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.05).sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.05.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterNumeric,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.15.sp
    )
)

val PulchiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Immutable
data class PulchiDimens(
    val spacingXXS: Dp = 4.dp,
    val spacingXS: Dp = 8.dp,
    val spacingSM: Dp = 12.dp,
    val spacingMD: Dp = 16.dp,
    val spacingLG: Dp = 24.dp,
    val spacingXL: Dp = 32.dp,
    val spacingXXL: Dp = 48.dp,
    val cardElevation: Dp = 0.dp,
    val cardBorderWidth: Dp = 0.5.dp
)

@Immutable
data class PulchiExtendedShapes(
    val pill: RoundedCornerShape = RoundedCornerShape(50)
)

@Immutable
data class PulchiExtendedColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val danger: Color,
    val hint: Color,
    val chipPurpleBackground: Color
)

@Immutable
data class PulchiMotion(
    val standardEnterDurationMillis: Int = 240,
    val standardExitDurationMillis: Int = 180,
    val budgetProgressDurationMillis: Int = 400,
    val balanceCountDurationMillis: Int = 550,
    val fabPressStiffness: Float = 600f,
    val transactionDeleteDurationMillis: Int = 260
)

private val LocalPulchiSemanticColors = staticCompositionLocalOf {
    darkSemanticColors(PulchiAccentPreset.VIOLET, amoled = false)
}
private val LocalPulchiSpacing = staticCompositionLocalOf { PulchiSpacing() }
private val LocalPulchiDimens = staticCompositionLocalOf { PulchiDimens() }
private val LocalPulchiExtendedShapes = staticCompositionLocalOf { PulchiExtendedShapes() }
private val LocalPulchiExtendedColors = staticCompositionLocalOf {
    PulchiExtendedColors(
        income = IncomeGreen,
        expense = ExpenseRed,
        warning = WarningAmber,
        danger = DangerRed,
        hint = TextHint,
        chipPurpleBackground = PulchiPurpleBg
    )
}
private val LocalPulchiMotion = staticCompositionLocalOf { PulchiMotion() }
private val LocalPulchiDarkTheme = staticCompositionLocalOf { true }

object PulchiTheme {
    val colors: PulchiSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiSemanticColors.current

    val spacing: PulchiSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiSpacing.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiDarkTheme.current
}

object PulchiThemeDefaults {
    val dimens: PulchiDimens
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiDimens.current

    val shapes: PulchiExtendedShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiExtendedShapes.current

    val motion: PulchiMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiMotion.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalPulchiDarkTheme.current
}

val ColorScheme.income: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.income

val ColorScheme.expense: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.expense

val ColorScheme.warning: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.warning

val ColorScheme.danger: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.danger

val ColorScheme.hint: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.hint

val ColorScheme.chipPurpleBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPulchiExtendedColors.current.chipPurpleBackground

fun pulchiBudgetProgressColor(progress: Float): Color = when {
    progress >= 0.9f -> ExpenseRed
    progress >= 0.7f -> WarningAmber
    else -> IncomeGreen
}

@Composable
fun pulchiOutlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = PulchiTheme.colors.controlFill,
    unfocusedContainerColor = PulchiTheme.colors.controlFill,
    disabledContainerColor = PulchiTheme.colors.controlFill.copy(alpha = 0.04f),
    focusedBorderColor = PulchiTheme.colors.accentPrimary.copy(alpha = 0.85f),
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = PulchiTheme.colors.borderHairline.copy(alpha = 0.5f),
    focusedTextColor = PulchiTheme.colors.contentPrimary,
    unfocusedTextColor = PulchiTheme.colors.contentPrimary,
    cursorColor = PulchiTheme.colors.accentPrimary,
    focusedLabelColor = PulchiTheme.colors.accentPrimary,
    unfocusedLabelColor = PulchiTheme.colors.contentSecondary,
    focusedPlaceholderColor = PulchiTheme.colors.contentTertiary,
    unfocusedPlaceholderColor = PulchiTheme.colors.contentTertiary
)

@Composable
fun pulchiPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = PulchiTheme.colors.accentButtonFill,
    contentColor = Color.White,
    disabledContainerColor = PulchiTheme.colors.accentButtonFill.copy(alpha = 0.38f),
    disabledContentColor = Color.White.copy(alpha = 0.85f)
)

fun Modifier.pulchiPressScale(interactionSource: InteractionSource, targetScale: Float = 0.95f): Modifier = composed {
    val isPressed = interactionSource.collectIsPressedAsState().value
    val reducedMotion = LocalPulchiReducedMotion.current
    val scale = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) targetScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "pulchiPressScale"
    )
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

fun Modifier.pulchiTopHighlight(color: Color): Modifier = drawBehind {
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, color, Color.Transparent)
        ),
        start = Offset(0f, 0.5f),
        end = Offset(size.width, 0.5f),
        strokeWidth = 1.dp.toPx()
    )
}

fun Modifier.pulchiAmbientGlow(glowColor: Color, peakAlpha: Float = 0.08f): Modifier = drawBehind {
    val radius = maxOf(size.width, size.height) * 0.72f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = peakAlpha), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

@Composable
fun pulchiStandardEnter(initialOffsetY: Dp = 20.dp): EnterTransition {
    val reduced = LocalPulchiReducedMotion.current
    if (reduced) return fadeIn(tween(150))
    val offsetPx = with(LocalDensity.current) { initialOffsetY.roundToPx() }
    return fadeIn(animationSpec = tween(240, easing = EaseOut)) +
        slideInVertically(animationSpec = tween(240, easing = EaseOut)) { offsetPx }
}

@Composable
fun pulchiStandardExit(targetOffsetY: Dp = 20.dp): ExitTransition {
    val reduced = LocalPulchiReducedMotion.current
    if (reduced) return fadeOut(tween(120))
    val offsetPx = with(LocalDensity.current) { targetOffsetY.roundToPx() }
    return fadeOut(animationSpec = tween(180, easing = EaseIn)) +
        slideOutVertically(animationSpec = tween(180, easing = EaseIn)) { offsetPx }
}

@Composable
fun pulchiDeleteExit(targetOffsetX: Dp = 64.dp): ExitTransition {
    val reduced = LocalPulchiReducedMotion.current
    if (reduced) return fadeOut(tween(120))
    val offsetPx = with(LocalDensity.current) { targetOffsetX.roundToPx() }
    return fadeOut(animationSpec = tween(260, easing = EaseIn)) +
        slideOutHorizontally(animationSpec = tween(260, easing = EaseIn)) { offsetPx }
}

val LocalPulchiPrivacyMode = staticCompositionLocalOf { false }

@Composable
fun PulchiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    dynamicColor: Boolean = false,
    accentPreset: PulchiAccentPreset = PulchiAccentPreset.VIOLET,
    hapticsEnabled: Boolean = true,
    privacyMode: Boolean = false,
    glassStyle: uz.angrykitten.pulchi.ui.glass.GlassStyle = uz.angrykitten.pulchi.ui.glass.GlassStyle.FROSTED,
    forceReducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = rememberPulchiReducedMotion() || forceReducedMotion

    val baseSemantic = if (darkTheme) {
        darkSemanticColors(PulchiAccentPreset.VIOLET, amoled)
    } else {
        lightSemanticColors(PulchiAccentPreset.VIOLET)
    }

    val colorScheme = if (false && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dyn.copy(
            background = if (darkTheme && amoled) Color.Black else dyn.background,
            error = baseSemantic.negative,
            tertiary = baseSemantic.positive
        )
    } else {
        if (darkTheme) {
            darkColorScheme(
                primary = baseSemantic.accentPrimary,
                onPrimary = Color.White,
                primaryContainer = baseSemantic.surface3,
                onPrimaryContainer = baseSemantic.contentPrimary,
                secondary = baseSemantic.accentPrimary.copy(alpha = 0.85f),
                onSecondary = baseSemantic.surface0,
                secondaryContainer = baseSemantic.surface3,
                onSecondaryContainer = baseSemantic.contentPrimary,
                tertiary = baseSemantic.positive,
                onTertiary = Color.White,
                background = baseSemantic.surface0,
                onBackground = baseSemantic.contentPrimary,
                surface = baseSemantic.surface1,
                onSurface = baseSemantic.contentPrimary,
                surfaceVariant = baseSemantic.surface2,
                onSurfaceVariant = baseSemantic.contentSecondary,
                outline = baseSemantic.borderHairline,
                outlineVariant = baseSemantic.borderStrong,
                error = baseSemantic.negative,
                onError = Color.White,
                errorContainer = baseSemantic.danger,
                onErrorContainer = baseSemantic.contentPrimary,
                scrim = baseSemantic.scrim,
                surfaceTint = Color.Transparent
            )
        } else {
            lightColorScheme(
                primary = baseSemantic.accentPrimary,
                onPrimary = Color.White,
                primaryContainer = baseSemantic.accentSubtle,
                onPrimaryContainer = baseSemantic.accentPrimary,
                secondary = baseSemantic.accentPrimary.copy(alpha = 0.85f),
                onSecondary = Color.White,
                secondaryContainer = baseSemantic.accentSubtle,
                onSecondaryContainer = baseSemantic.accentPrimary,
                tertiary = baseSemantic.positive,
                onTertiary = Color.White,
                background = baseSemantic.surface0,
                onBackground = baseSemantic.contentPrimary,
                surface = baseSemantic.surface1,
                onSurface = baseSemantic.contentPrimary,
                surfaceVariant = baseSemantic.surface2,
                onSurfaceVariant = baseSemantic.contentSecondary,
                outline = baseSemantic.borderHairline,
                outlineVariant = baseSemantic.borderStrong,
                error = baseSemantic.negative,
                onError = Color.White,
                errorContainer = baseSemantic.negativeSubtle,
                onErrorContainer = baseSemantic.danger,
                scrim = baseSemantic.scrim,
                surfaceTint = Color.Transparent
            )
        }
    }

    val semantic = if (false && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseSemantic.copy(
            accentPrimary = colorScheme.primary,
            accentButtonFill = colorScheme.primary,
            accentSubtle = colorScheme.primaryContainer
        )
    } else {
        baseSemantic
    }

    val extendedColors = PulchiExtendedColors(
        income = semantic.positive,
        expense = semantic.negative,
        warning = semantic.warning,
        danger = semantic.danger,
        hint = semantic.contentTertiary,
        chipPurpleBackground = semantic.accentSubtle
    )

    val haptics = remember(view, context, hapticsEnabled) {
        PulchiHaptics(view = view, context = context, enabled = hapticsEnabled)
    }

    CompositionLocalProvider(
        LocalPulchiSemanticColors provides semantic,
        LocalPulchiSpacing provides PulchiSpacing(),
        LocalPulchiDimens provides PulchiDimens(),
        LocalPulchiExtendedShapes provides PulchiExtendedShapes(),
        LocalPulchiExtendedColors provides extendedColors,
        LocalPulchiMotion provides PulchiMotion(),
        LocalPulchiDarkTheme provides darkTheme,
        LocalPulchiReducedMotion provides reducedMotion,
        LocalPulchiHaptics provides haptics,
        LocalPulchiPrivacyMode provides privacyMode,
        uz.angrykitten.pulchi.ui.glass.LocalGlassStyle provides glassStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme.copy(
                surfaceContainerHighest = Color(0x52787880),
                surfaceContainerHigh = semantic.glassFillStrong,
                surfaceContainer = semantic.glassFill
            ),
            typography = PulchiTypography,
            shapes = PulchiShapes,
            content = content
        )
    }
}
