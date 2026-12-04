package com.memorialo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MemorialoColors {
    val CanvasWarm = Color(0xFFFAF9F6)
    val SurfaceWhite = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF2F0EB)
    val InkPrimary = Color(0xFF14171A)
    val InkSecondary = Color(0xFF4B5563)
    val ForestPrimary = Color(0xFF047857)
    val EmeraldAccent = Color(0xFF10B981)

    // Dark Mode Palette (GitHub Dark + Emerald)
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

    // 5-Level GitHub Intensity Scale + Frozen + Gold 21d Border
    val Heat0 = Color(0xFFE5E7EB)
    val Heat0Dark = Color(0xFF21262D)
    val Heat1 = Color(0xFFBBF7D0)
    val Heat1Dark = Color(0xFF064E3B)
    val Heat2 = Color(0xFF4ADE80)
    val Heat2Dark = Color(0xFF047857)
    val Heat3 = Color(0xFF10B981)
    val Heat4 = Color(0xFF047857)
    val Heat4Dark = Color(0xFF34D399)
    val FrozenIce = Color(0xFFBAE6FD)
    val FrozenIceDark = Color(0xFF0C4A6E)
    val FrozenBorder = Color(0xFF0284C7)
    val GoldConsolidation = Color(0xFFD97706)

    fun colorForLevel(level: Int, isFrozen: Boolean, isDark: Boolean = false): Color {
        if (isFrozen) return if (isDark) FrozenIceDark else FrozenIce
        return if (isDark) {
            when (level) {
                1 -> Heat1Dark
                2 -> Heat2Dark
                3 -> Heat3
                4 -> Heat4Dark
                else -> Heat0Dark
            }
        } else {
            when (level) {
                1 -> Heat1
                2 -> Heat2
                3 -> Heat3
                4 -> Heat4
                else -> Heat0
            }
        }
    }
}

private val LightColors = lightColorScheme(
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

private val DarkColors = darkColorScheme(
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

@Composable
fun MemorialoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
