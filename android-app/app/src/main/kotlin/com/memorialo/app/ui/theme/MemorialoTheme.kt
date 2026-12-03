package com.memorialo.app.ui.theme

import androidx.compose.material3.MaterialTheme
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

    // 5-Level GitHub Intensity Scale + Frozen + Gold 21d Border
    val Heat0 = Color(0xFFE5E7EB)
    val Heat1 = Color(0xFFBBF7D0)
    val Heat2 = Color(0xFF4ADE80)
    val Heat3 = Color(0xFF10B981)
    val Heat4 = Color(0xFF047857)
    val FrozenIce = Color(0xFFBAE6FD)
    val FrozenBorder = Color(0xFF0284C7)
    val GoldConsolidation = Color(0xFFD97706)

    fun colorForLevel(level: Int, isFrozen: Boolean): Color {
        if (isFrozen) return FrozenIce
        return when (level) {
            1 -> Heat1
            2 -> Heat2
            3 -> Heat3
            4 -> Heat4
            else -> Heat0
        }
    }
}

private val LightColors = lightColorScheme(
    primary = MemorialoColors.ForestPrimary,
    onPrimary = Color.White,
    secondary = MemorialoColors.EmeraldAccent,
    onSecondary = Color.White,
    background = MemorialoColors.CanvasWarm,
    onBackground = MemorialoColors.InkPrimary,
    surface = MemorialoColors.SurfaceWhite,
    onSurface = MemorialoColors.InkPrimary,
    surfaceVariant = MemorialoColors.SurfaceMuted,
    onSurfaceVariant = MemorialoColors.InkSecondary,
)

@Composable
fun MemorialoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content,
    )
}
