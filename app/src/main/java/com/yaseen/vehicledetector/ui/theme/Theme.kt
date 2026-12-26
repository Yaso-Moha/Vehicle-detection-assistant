package com.yaseen.vehicledetector.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object CockpitColors {
    val Obsidian = Color(0xFF070B14)
    val GlassSurface = Color(0xCC0D1526)
    val GlassCard = Color(0xD9111B30)
    val GlassBorder = Color(0x5547628C)
    val NavyAccent = Color(0xFF1B3B6F)
    val CyanTelemetry = Color(0xFF38BDF8)
    val SafeGreen = Color(0xFF10B981)
    val CautionAmber = Color(0xFFF59E0B)
    val DangerRed = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
}

private val DarkCockpitScheme = darkColorScheme(
    primary = CockpitColors.CyanTelemetry,
    secondary = CockpitColors.NavyAccent,
    background = CockpitColors.Obsidian,
    surface = Color(0xFF0F172A),
    onPrimary = Color(0xFF04101B),
    onBackground = CockpitColors.TextPrimary,
    onSurface = CockpitColors.TextPrimary
)

@Composable
fun DriveSenseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkCockpitScheme,
        content = content
    )
}
