package uz.angrykitten.pulchi.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class PulchiAccentPreset(
    val displayName: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val darkButtonFill: Color,
    val lightButtonFill: Color,
    val darkSubtle: Color,
    val lightSubtle: Color
) {
    VIOLET(
        displayName = "Pulchi Violet",
        darkPrimary = Color(0xFF8B78FF),
        lightPrimary = Color(0xFF6753E0),
        darkButtonFill = Color(0xFF6A5AE0),
        lightButtonFill = Color(0xFF5A46D1),
        darkSubtle = Color(0x268B78FF),
        lightSubtle = Color(0x1A6753E0)
    ),
    EMERALD(
        displayName = "Emerald Mint",
        darkPrimary = Color(0xFF1DB87E),
        lightPrimary = Color(0xFF0D8558),
        darkButtonFill = Color(0xFF139464),
        lightButtonFill = Color(0xFF0B734C),
        darkSubtle = Color(0x241DB87E),
        lightSubtle = Color(0x1A0D8558)
    ),
    CHAMPAGNE(
        displayName = "Champagne Gold",
        darkPrimary = Color(0xFFD4A853),
        lightPrimary = Color(0xFF9E731F),
        darkButtonFill = Color(0xFF9E731F),
        lightButtonFill = Color(0xFF876015),
        darkSubtle = Color(0x24D4A853),
        lightSubtle = Color(0x1A9E731F)
    ),
    COBALT(
        displayName = "Cobalt Ink",
        darkPrimary = Color(0xFF5B88FF),
        lightPrimary = Color(0xFF355FE0),
        darkButtonFill = Color(0xFF3B66E0),
        lightButtonFill = Color(0xFF2B51C7),
        darkSubtle = Color(0x245B88FF),
        lightSubtle = Color(0x1A355FE0)
    ),
    ROSE(
        displayName = "Rose Quartz",
        darkPrimary = Color(0xFFE26D8A),
        lightPrimary = Color(0xFFB83E5D),
        darkButtonFill = Color(0xFFB83E5D),
        lightButtonFill = Color(0xFF9E304C),
        darkSubtle = Color(0x24E26D8A),
        lightSubtle = Color(0x1AB83E5D)
    ),
    SILVER(
        displayName = "Monochrome Silver",
        darkPrimary = Color(0xFFB8BDCC),
        lightPrimary = Color(0xFF3E4252),
        darkButtonFill = Color(0xFF4B5063),
        lightButtonFill = Color(0xFF2D313E),
        darkSubtle = Color(0x24B8BDCC),
        lightSubtle = Color(0x1A3E4252)
    );

    companion object {
        fun fromKey(key: String): PulchiAccentPreset =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: VIOLET
    }
}

@Immutable
data class PulchiSemanticColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val surface4: Color,
    val contentPrimary: Color,
    val contentSecondary: Color,
    val contentTertiary: Color,
    val contentDisabled: Color,
    val accentPrimary: Color,
    val accentButtonFill: Color,
    val accentSubtle: Color,
    val positive: Color,
    val positiveSubtle: Color,
    val negative: Color,
    val negativeSubtle: Color,
    val warning: Color,
    val warningSubtle: Color,
    val danger: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val topHighlight: Color,
    val scrim: Color,
    // Liquid-glass layer
    val glassFill: Color = Color.Unspecified,
    val glassFillStrong: Color = Color.Unspecified,
    val glassTint: Color = Color.Unspecified,
    val glassRimTop: Color = Color.Unspecified,
    val glassRimBottom: Color = Color.Unspecified,
    val glassShadow: Color = Color.Unspecified,
    val glassEdge: Color = Color.Unspecified,
    val auroraA: Color = Color.Unspecified,
    val auroraB: Color = Color.Unspecified,
    val auroraC: Color = Color.Unspecified
) {
    /** iOS "tertiarySystemFill": visible on white sheets, glass and dark surfaces alike. */
    val controlFill: Color
        get() = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0x14787880)
}

@Immutable
data class PulchiSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val section: Dp = 32.dp,
    val hero: Dp = 40.dp,
    val bottomClearance: Dp = 96.dp
)

fun darkSemanticColors(accent: PulchiAccentPreset, amoled: Boolean): PulchiSemanticColors =
    PulchiSemanticColors(
        isDark = true,
        isAmoled = amoled,
        surface0 = if (amoled) Color(0xFF000000) else Color(0xFF05050B),
        surface1 = if (amoled) Color(0xFF09090D) else Color(0xFF111118),
        surface2 = if (amoled) Color(0xFF12121A) else Color(0xFF1A1A28),
        surface3 = if (amoled) Color(0xFF1C1C26) else Color(0xFF252535),
        surface4 = if (amoled) Color(0xFF262634) else Color(0xFF303044),
        contentPrimary = Color(0xFFF5F5F8),
        contentSecondary = Color(0xFFB9B9CE),
        contentTertiary = Color(0xFF8E8EA8),
        contentDisabled = Color(0xFF4A4A5E),
        accentPrimary = accent.darkPrimary,
        accentButtonFill = accent.darkButtonFill,
        accentSubtle = accent.darkSubtle,
        positive = Color(0xFF1DB87E),
        positiveSubtle = Color(0x1F1DB87E),
        negative = Color(0xFFEB5353),
        negativeSubtle = Color(0x1FEB5353),
        warning = Color(0xFFF0A030),
        warningSubtle = Color(0x1FF0A030),
        danger = Color(0xFFA32D2D),
        borderHairline = if (amoled) Color(0x1AFFFFFF) else Color(0x14FFFFFF),
        borderStrong = if (amoled) Color(0x33FFFFFF) else Color(0x29FFFFFF),
        topHighlight = Color(0x12FFFFFF),
        scrim = if (amoled) Color(0xCC000000) else Color(0xB3040408),
        glassFill = Color(0x14FFFFFF),
        glassFillStrong = Color(0x24FFFFFF),
        glassTint = Color(0xFF0B0B14).copy(alpha = if (amoled) 0.45f else 0.38f),
        glassRimTop = Color(0x66FFFFFF),
        glassRimBottom = Color(0x0FFFFFFF),
        glassShadow = Color(0x8C000000),
        glassEdge = Color(0x40000000),
        auroraA = accent.darkPrimary.copy(alpha = if (amoled) 0.20f else 0.30f),
        auroraB = Color(0xFF2E7BFF).copy(alpha = if (amoled) 0.12f else 0.20f),
        auroraC = Color(0xFFE26DD0).copy(alpha = if (amoled) 0.08f else 0.14f)
    )

fun lightSemanticColors(accent: PulchiAccentPreset): PulchiSemanticColors =
    // iOS 26 light: neutral system greys (no lavender/beige cast), bright milky glass,
    // soft neutral shadows and a quiet wallpaper the glass can refract.
    PulchiSemanticColors(
        isDark = false,
        isAmoled = false,
        surface0 = Color(0xFFF2F2F7),
        surface1 = Color(0xFFFFFFFF),
        surface2 = Color(0xFFF2F2F7),
        surface3 = Color(0xFFE5E5EA),
        surface4 = Color(0xFFD1D1D6),
        contentPrimary = Color(0xFF0B0B10),
        contentSecondary = Color(0xFF3C3C43),
        contentTertiary = Color(0xFF6C6C72),
        contentDisabled = Color(0xFFAEAEB2),
        accentPrimary = accent.lightPrimary,
        accentButtonFill = accent.lightButtonFill,
        accentSubtle = accent.lightSubtle,
        positive = Color(0xFF0D8558),
        positiveSubtle = Color(0x1A0D8558),
        negative = Color(0xFFD70015),
        negativeSubtle = Color(0x14D70015),
        warning = Color(0xFFB25000),
        warningSubtle = Color(0x17B25000),
        danger = Color(0xFF991F1F),
        borderHairline = Color(0xFFE5E5EA),
        borderStrong = Color(0xFFC6C6C8),
        topHighlight = Color(0xE6FFFFFF),
        scrim = Color(0x47000000),
        glassFill = Color(0xB8FFFFFF),
        glassFillStrong = Color(0xE6FFFFFF),
        glassTint = Color(0xFFFFFFFF).copy(alpha = 0.62f),
        glassRimTop = Color(0xFFFFFFFF),
        glassRimBottom = Color(0x80FFFFFF),
        glassShadow = Color(0x1F000000),
        glassEdge = Color(0x12000000),
        auroraA = accent.lightPrimary.copy(alpha = 0.18f),
        auroraB = Color(0xFF5AC8FA).copy(alpha = 0.14f),
        auroraC = Color(0xFFFFB38A).copy(alpha = 0.12f)
    )
