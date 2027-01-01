package com.ashvalkan.rootmysam.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * GhostSam palette (ported from GhostSam/ui/theme/Colors.kt): near-black background,
 * #1C1C1E cards, one green success accent, NatsumeGray for icons/section labels and
 * paired status containers/contents.
 */
object RmColors {
    // GhostSam constants
    val NatsumeGray = Color(0xFF617172)
    val SuccessAccent = Color(0xFF36D167)
    val WarningAccent = Color(0xFFFFB300)
    val KsudCardBlue = Color(0xFF619AC3)

    // Dark surfaces
    val Background = Color(0xFF0B0B0C)
    val Card = Color(0xFF1C1C1E)
    val CardAlt = Color(0xFF26262A)
    val SurfacePill = Color(0xFF1C1C1E)
    val Border = Color(0xFF2E2E32)
    val OnBackground = Color(0xFFEDEDED)
    val Muted = Color(0xFF9A9A9F)

    // Aliases kept for older call sites
    val Accent = SuccessAccent
    val AccentDim = Color(0xFF279B4B)

    // Status containers (dark variants from GhostSam StatusColors)
    val SuccessContainer = Color(0xFF1A3825)
    val SuccessContent = Color(0xFFDFFAE4)
    val WarningContainer = Color(0xFF4D4400)
    val WarningContent = Color(0xFFFFF3CD)
    val ErrorContainer = Color(0xFF3A1E20)
    val ErrorContent = Color(0xFFCF6679)
    val BeanYellowContainer = Color(0xFF3A3120)
    val BeanYellowContent = Color(0xFFF0E6CE)
    val GreenContainer = SuccessContainer
    val InfoContainer = Color(0xFF1F2C3A)
    val InfoContent = Color(0xFF9FCBFF)
}

private val DarkScheme = darkColorScheme(
    primary = RmColors.SuccessAccent,
    onPrimary = Color(0xFF00390F),
    primaryContainer = RmColors.SuccessContainer,
    onPrimaryContainer = RmColors.SuccessContent,
    secondary = RmColors.CardAlt,
    onSecondary = RmColors.OnBackground,
    secondaryContainer = RmColors.CardAlt,
    onSecondaryContainer = RmColors.OnBackground,
    tertiary = RmColors.InfoContent,
    background = RmColors.Background,
    onBackground = RmColors.OnBackground,
    surface = RmColors.Card,
    onSurface = RmColors.OnBackground,
    surfaceVariant = RmColors.CardAlt,
    onSurfaceVariant = RmColors.Muted,
    outline = RmColors.Border,
    outlineVariant = RmColors.Border,
    error = RmColors.ErrorContent,
    onError = Color(0xFF3A0000),
    errorContainer = RmColors.ErrorContainer,
    onErrorContainer = RmColors.ErrorContent,
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1E8E3E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFFAE4),
    onPrimaryContainer = Color(0xFF1A3825),
    secondary = Color(0xFFECEDEC),
    onSecondary = Color(0xFF1B1B1B),
    background = Color(0xFFF3F4F3),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1B1B),
    surfaceVariant = Color(0xFFECEDEC),
    onSurfaceVariant = Color(0xFF6B6F73),
    outline = Color(0xFFD9DADB),
    outlineVariant = Color(0xFFD9DADB),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val RmTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
)

/** Theme-aware surface/text tokens (follow the active light/dark/Monet scheme). */
object Rm {
    val background: Color @Composable get() = MaterialTheme.colorScheme.background
    val card: Color @Composable get() = MaterialTheme.colorScheme.surface
    val cardAlt: Color @Composable get() = MaterialTheme.colorScheme.surfaceVariant
    val onBackground: Color @Composable get() = MaterialTheme.colorScheme.onBackground
    val muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val accent: Color @Composable get() = MaterialTheme.colorScheme.primary
    val onAccent: Color @Composable get() = MaterialTheme.colorScheme.onPrimary
    val border: Color @Composable get() = MaterialTheme.colorScheme.outline
    val isDark: Boolean @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f
}

/** GhostSam StatusColors pair (dark/light aware). */
data class StatusPair(val container: Color, val content: Color)

@Composable
fun successColors(): StatusPair = if (Rm.isDark) {
    StatusPair(RmColors.SuccessContainer, RmColors.SuccessContent)
} else {
    StatusPair(Color(0xFFDFFAE4), Color(0xFF1A3825))
}

@Composable
fun warningColors(): StatusPair = if (Rm.isDark) {
    StatusPair(RmColors.WarningContainer, RmColors.WarningContent)
} else {
    StatusPair(Color(0xFFFFF3CD), Color(0xFF5D4E00))
}

@Composable
fun errorColors(): StatusPair = if (Rm.isDark) {
    StatusPair(RmColors.ErrorContainer, Color(0xFFF5C2C7))
} else {
    StatusPair(Color(0xFFFDE7E9), Color(0xFF8C1D18))
}

@Composable
fun beanYellowColors(): StatusPair = if (Rm.isDark) {
    StatusPair(RmColors.BeanYellowContainer, RmColors.BeanYellowContent)
} else {
    StatusPair(Color(0xFFF8E8C1), Color(0xFF4A3A1A))
}

/**
 * themeMode: 0 follow system, 1 light, 2 dark — same numbering as GhostSam's
 * ThemePrefs.themeMode (SYSTEM/LIGHT/DARK).
 * monet: toggles Monet/dynamic colour (GhostSam "Monet 颜色").
 * keyColor: ARGB override for the accent colour (0 = follow dynamic/default).
 */
@Composable
fun RootMySamTheme(
    themeMode: Int = 2,
    monet: Boolean = false,
    keyColor: Int = 0,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val base = if (dark) DarkScheme else LightScheme
    val monetScheme = if (monet) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                null
            }
        }.getOrNull()
    } else {
        null
    }
    val effective = monetScheme ?: base
    val scheme = if (keyColor != 0) {
        val accent = Color(keyColor)
        val onAccent = if (accent.luminance() > 0.55f) Color(0xFF101010) else Color.White
        effective.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = if (dark) Color(0xFFF2F2F2) else Color(0xFF141414),
        )
    } else {
        effective
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = RmTypography,
        content = content,
    )
}
