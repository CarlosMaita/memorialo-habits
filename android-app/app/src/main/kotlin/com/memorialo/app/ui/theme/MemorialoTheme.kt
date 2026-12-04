package com.memorialo.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.memorialo.app.domain.AppThemeStyle

data class MemorialoPalette(
    val heat0: Color,
    val heat1: Color,
    val heat2: Color,
    val heat3: Color,
    val heat4: Color,
    val frozen: Color,
    val frozenBorder: Color,
    val goldConsolidation: Color,
    val confettiColors: List<Color>,
    val statusBarColor: Color,
    val isDarkSurface: Boolean,
) {
    fun colorForLevel(level: Int, isFrozen: Boolean): Color {
        if (isFrozen) return frozen
        return when (level) {
            1 -> heat1
            2 -> heat2
            3 -> heat3
            4 -> heat4
            else -> heat0
        }
    }
}

object MemorialoColors {
    val CanvasWarm = Color(0xFFFAF9F6)
    val SurfaceWhite = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF2F0EB)
    val InkPrimary = Color(0xFF14171A)
    val InkSecondary = Color(0xFF4B5563)
    val ForestPrimary = Color(0xFF047857)
    val EmeraldAccent = Color(0xFF10B981)

    val DarkCanvas = Color(0xFF0D1117)
    val DarkSurface = Color(0xFF161B22)
    val DarkSurfaceMuted = Color(0xFF21262D)
    val DarkInkPrimary = Color(0xFFF3F4F6)
    val DarkInkSecondary = Color(0xFF9CA3AF)
    val DarkPrimary = Color(0xFF34D399)
    val DarkOnPrimary = Color(0xFF022C22)
    val DarkPrimaryContainer = Color(0xFF064E3B)
    val DarkOnPrimaryContainer = Color(0xFFA7F3D0)
    val DarkOutline = Color(0xFF4B5563)
    val DarkOutlineVariant = Color(0xFF30363D)

    val Heat0 = Color(0xFFE5E7EB)
    val Heat1 = Color(0xFFBBF7D0)
    val Heat2 = Color(0xFF4ADE80)
    val Heat3 = Color(0xFF10B981)
    val Heat4 = Color(0xFF047857)
    val FrozenIce = Color(0xFFBAE6FD)
    val FrozenBorder = Color(0xFF0284C7)
    val GoldConsolidation = Color(0xFFD97706)
}

private val ClassicLightColors = lightColorScheme(
    primary = MemorialoColors.ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = MemorialoColors.Heat1,
    onPrimaryContainer = MemorialoColors.ForestPrimary,
    secondary = MemorialoColors.EmeraldAccent,
    onSecondary = Color.White,
    background = MemorialoColors.CanvasWarm,
    onBackground = MemorialoColors.InkPrimary,
    surface = MemorialoColors.SurfaceWhite,
    onSurface = MemorialoColors.InkPrimary,
    surfaceVariant = MemorialoColors.SurfaceMuted,
    onSurfaceVariant = MemorialoColors.InkSecondary,
    outline = Color(0xFF9CA3AF),
    outlineVariant = MemorialoColors.Heat0,
)

private val ClassicDarkColors = darkColorScheme(
    primary = MemorialoColors.DarkPrimary,
    onPrimary = MemorialoColors.DarkOnPrimary,
    primaryContainer = MemorialoColors.DarkPrimaryContainer,
    onPrimaryContainer = MemorialoColors.DarkOnPrimaryContainer,
    secondary = MemorialoColors.EmeraldAccent,
    onSecondary = MemorialoColors.DarkOnPrimary,
    background = MemorialoColors.DarkCanvas,
    onBackground = MemorialoColors.DarkInkPrimary,
    surface = MemorialoColors.DarkSurface,
    onSurface = MemorialoColors.DarkInkPrimary,
    surfaceVariant = MemorialoColors.DarkSurfaceMuted,
    onSurfaceVariant = MemorialoColors.DarkInkSecondary,
    outline = MemorialoColors.DarkOutline,
    outlineVariant = MemorialoColors.DarkOutlineVariant,
)

private val ClassicLightPalette = MemorialoPalette(
    heat0 = Color(0xFFE5E7EB),
    heat1 = Color(0xFFBBF7D0),
    heat2 = Color(0xFF4ADE80),
    heat3 = Color(0xFF10B981),
    heat4 = Color(0xFF047857),
    frozen = Color(0xFFBAE6FD),
    frozenBorder = Color(0xFF0284C7),
    goldConsolidation = Color(0xFFD97706),
    confettiColors = listOf(
        Color(0xFF047857),
        Color(0xFF10B981),
        Color(0xFF34D399),
        Color(0xFFF59E0B),
        Color(0xFF38BDF8),
    ),
    statusBarColor = Color(0xFF047857),
    isDarkSurface = false,
)

private val ClassicDarkPalette = MemorialoPalette(
    heat0 = Color(0xFF21262D),
    heat1 = Color(0xFF064E3B),
    heat2 = Color(0xFF047857),
    heat3 = Color(0xFF10B981),
    heat4 = Color(0xFF34D399),
    frozen = Color(0xFF0C4A6E),
    frozenBorder = Color(0xFF38BDF8),
    goldConsolidation = Color(0xFFF59E0B),
    confettiColors = listOf(
        Color(0xFF34D399),
        Color(0xFF10B981),
        Color(0xFFA7F3D0),
        Color(0xFFFBBF24),
        Color(0xFF38BDF8),
    ),
    statusBarColor = Color(0xFF0D1117),
    isDarkSurface = true,
)

// Theme 2: Moderno Negro (Sleek OLED Noir + Crisp Zinc + Indigo Accent)
private val ModernNoirColors = darkColorScheme(
    primary = Color(0xFFF4F4F5),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF09090B),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF141418),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF1F1F26),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3F3F46),
    outlineVariant = Color(0xFF27272A),
)

private val ModernNoirPalette = MemorialoPalette(
    heat0 = Color(0xFF1F1F26),
    heat1 = Color(0xFF3F3F46),
    heat2 = Color(0xFF6366F1),
    heat3 = Color(0xFFA5B4FC),
    heat4 = Color(0xFFFAFAFA),
    frozen = Color(0xFF1E3A8A),
    frozenBorder = Color(0xFF60A5FA),
    goldConsolidation = Color(0xFFFBBF24),
    confettiColors = listOf(
        Color(0xFFFAFAFA),
        Color(0xFF818CF8),
        Color(0xFFA5B4FC),
        Color(0xFFFBBF24),
        Color(0xFF38BDF8),
    ),
    statusBarColor = Color(0xFF09090B),
    isDarkSurface = true,
)

// Theme 3: Blossom / Juvenil (Rose Blush + Lavender + Warm Coral)
private val BlossomLightColors = lightColorScheme(
    primary = Color(0xFFDB2777),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE7F3),
    onPrimaryContainer = Color(0xFF9D174D),
    secondary = Color(0xFFA855F7),
    onSecondary = Color.White,
    background = Color(0xFFFFF7FA),
    onBackground = Color(0xFF2D1624),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2D1624),
    surfaceVariant = Color(0xFFFCE7F3),
    onSurfaceVariant = Color(0xFF7A546B),
    outline = Color(0xFFF3C6DB),
    outlineVariant = Color(0xFFFBCFE8),
)

private val BlossomDarkColors = darkColorScheme(
    primary = Color(0xFFF472B6),
    onPrimary = Color(0xFF2B0719),
    primaryContainer = Color(0xFF50183B),
    onPrimaryContainer = Color(0xFFFBCFE8),
    secondary = Color(0xFFC084FC),
    onSecondary = Color(0xFF1F0A33),
    background = Color(0xFF160D14),
    onBackground = Color(0xFFFDF2F8),
    surface = Color(0xFF231420),
    onSurface = Color(0xFFFDF2F8),
    surfaceVariant = Color(0xFF331D2E),
    onSurfaceVariant = Color(0xFFD8B4CC),
    outline = Color(0xFF5C3352),
    outlineVariant = Color(0xFF3E2238),
)

private val BlossomLightPalette = MemorialoPalette(
    heat0 = Color(0xFFFCE7F3),
    heat1 = Color(0xFFFBCFE8),
    heat2 = Color(0xFFF472B6),
    heat3 = Color(0xFFEC4899),
    heat4 = Color(0xFFBE185D),
    frozen = Color(0xFFE0E7FF),
    frozenBorder = Color(0xFF818CF8),
    goldConsolidation = Color(0xFFF59E0B),
    confettiColors = listOf(
        Color(0xFFDB2777),
        Color(0xFFF472B6),
        Color(0xFFA855F7),
        Color(0xFFFB7185),
        Color(0xFFFBBF24),
    ),
    statusBarColor = Color(0xFFDB2777),
    isDarkSurface = false,
)

private val BlossomDarkPalette = MemorialoPalette(
    heat0 = Color(0xFF331D2E),
    heat1 = Color(0xFF50183B),
    heat2 = Color(0xFF9D174D),
    heat3 = Color(0xFFEC4899),
    heat4 = Color(0xFFF9A8D4),
    frozen = Color(0xFF312E81),
    frozenBorder = Color(0xFFA5B4FC),
    goldConsolidation = Color(0xFFFBBF24),
    confettiColors = listOf(
        Color(0xFFF472B6),
        Color(0xFFC084FC),
        Color(0xFFFDA4AF),
        Color(0xFFFBBF24),
        Color(0xFFFCE7F3),
    ),
    statusBarColor = Color(0xFF160D14),
    isDarkSurface = true,
)

val LocalMemorialoPalette = staticCompositionLocalOf { ClassicLightPalette }

private fun resolveTheme(
    themeStyle: AppThemeStyle,
    darkTheme: Boolean,
): Pair<ColorScheme, MemorialoPalette> {
    return when (themeStyle) {
        AppThemeStyle.CLASSIC -> if (darkTheme) {
            ClassicDarkColors to ClassicDarkPalette
        } else {
            ClassicLightColors to ClassicLightPalette
        }
        AppThemeStyle.MODERN_NOIR -> ModernNoirColors to ModernNoirPalette
        AppThemeStyle.BLOSSOM -> if (darkTheme) {
            BlossomDarkColors to BlossomDarkPalette
        } else {
            BlossomLightColors to BlossomLightPalette
        }
    }
}

val MemorialoTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun MemorialoTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.CLASSIC,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val (colorScheme, palette) = resolveTheme(themeStyle, darkTheme)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.statusBarColor.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colorScheme.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDarkSurface
            controller.isAppearanceLightNavigationBars = !palette.isDarkSurface
        }
    }

    CompositionLocalProvider(LocalMemorialoPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MemorialoTypography,
            content = content,
        )
    }
}
