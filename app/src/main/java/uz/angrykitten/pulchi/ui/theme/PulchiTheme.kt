package uz.angrykitten.pulchi.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
val DarkBorder = Color(0x0FFFFFFF) // 6% white

val TextPrimary = Color(0xFFF5F5F8)
val TextSecondary = Color(0xFF8B8BA0)
val TextHint = Color(0xFF4E4E62)

val LightBackground = Color(0xFFFAFAFA)
val LightCard = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF5F5F7)
val LightBorder = Color(0xFFE5E5EA)
val LightNav = Color(0xFFFFFFFF)

val LightTextPrimary = Color(0xFF1A1A2E)
val LightTextSecondary = Color(0xFF6E6B82)
val LightTextHint = Color(0xFFAEAEB2)

@OptIn(ExperimentalTextApi::class)
val DmSans = FontFamily(
    Font(
        resId = R.font.dm_sans_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.dm_sans_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.dm_sans_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

@OptIn(ExperimentalTextApi::class)
val InterNumeric = FontFamily(
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

val PulchiTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.05.sp
    )
)

val PulchiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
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
    val standardEnterDurationMillis: Int = 280,
    val standardExitDurationMillis: Int = 220,
    val budgetProgressDurationMillis: Int = 400,
    val balanceCountDurationMillis: Int = 600,
    val fabPressStiffness: Float = 400f,
    val transactionDeleteDurationMillis: Int = 300
)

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

private val DarkColorScheme = darkColorScheme(
    primary = PulchiPurple,
    onPrimary = Color.White,
    primaryContainer = DarkSurface,
    onPrimaryContainer = TextPrimary,
    secondary = PulchiPurpleLight,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = IncomeGreen,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = DarkNav,
    onSurface = TextPrimary,
    surfaceVariant = DarkCard,
    onSurfaceVariant = TextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = DangerRed,
    onErrorContainer = TextPrimary,
    scrim = Color.Black.copy(alpha = 0.7f),
    surfaceTint = Color.Transparent
)

private val LightColorScheme = lightColorScheme(
    primary = PulchiPurple,
    onPrimary = Color.White,
    primaryContainer = PulchiPurpleBg,
    onPrimaryContainer = PulchiPurple,
    secondary = PulchiPurpleLight,
    onSecondary = Color.White,
    secondaryContainer = PulchiPurpleBg,
    onSecondaryContainer = PulchiPurple,
    tertiary = IncomeGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurface,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRed.copy(alpha = 0.12f),
    onErrorContainer = DangerRed,
    scrim = Color.Black.copy(alpha = 0.35f),
    surfaceTint = Color.Transparent
)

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
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun pulchiPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = PulchiPurple,
    contentColor = Color.White,
    disabledContainerColor = Color(0xFFE5E5EA),
    disabledContentColor = Color(0xFFAEAEB2)
)

fun Modifier.pulchiPressScale(interactionSource: InteractionSource): Modifier = composed {
    val isPressed = interactionSource.collectIsPressedAsState().value
    val scale = animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(stiffness = PulchiThemeDefaults.motion.fabPressStiffness, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pulchiPressScale"
    )
    scale(scale.value)
}

@Composable
fun pulchiStandardEnter(initialOffsetY: Dp = 24.dp): EnterTransition {
    val offsetPx = with(LocalDensity.current) { initialOffsetY.roundToPx() }
    return fadeIn(animationSpec = tween(280, easing = EaseOut)) +
        slideInVertically(animationSpec = tween(280, easing = EaseOut)) { offsetPx }
}

@Composable
fun pulchiStandardExit(targetOffsetY: Dp = 24.dp): ExitTransition {
    val offsetPx = with(LocalDensity.current) { targetOffsetY.roundToPx() }
    return fadeOut(animationSpec = tween(220, easing = EaseIn)) +
        slideOutVertically(animationSpec = tween(220, easing = EaseIn)) { offsetPx }
}

@Composable
fun pulchiDeleteExit(targetOffsetX: Dp = 64.dp): ExitTransition {
    val offsetPx = with(LocalDensity.current) { targetOffsetX.roundToPx() }
    return fadeOut(animationSpec = tween(300, easing = EaseIn)) +
        slideOutHorizontally(animationSpec = tween(300, easing = EaseIn)) { offsetPx }
}

@Composable
fun PulchiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = PulchiExtendedColors(
        income = IncomeGreen,
        expense = ExpenseRed,
        warning = WarningAmber,
        danger = DangerRed,
        hint = if (darkTheme) TextHint else LightTextHint,
        chipPurpleBackground = if (darkTheme) PulchiPurple.copy(alpha = 0.18f) else PulchiPurpleBg
    )

    androidx.compose.runtime.CompositionLocalProvider(
        LocalPulchiDimens provides PulchiDimens(),
        LocalPulchiExtendedShapes provides PulchiExtendedShapes(),
        LocalPulchiExtendedColors provides extendedColors,
        LocalPulchiMotion provides PulchiMotion(),
        LocalPulchiDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulchiTypography,
            shapes = PulchiShapes,
            content = content
        )
    }
}
