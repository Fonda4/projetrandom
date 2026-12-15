package com.riftbound.vault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val HextechNavy = Color(0xFF0A101F)
val HextechSurface = Color(0xFF131C31)
val HextechSurfaceVariant = Color(0xFF1D2944)
val HextechSurfaceHigh = Color(0xFF233152)
val HextechGold = Color(0xFFC89B3C)
val HextechGoldLight = Color(0xFFF0D283)
val RunicTeal = Color(0xFF4FDAD5)
val FoilPurple = Color(0xFFD6B8FF)
val FoilPurpleAccent = Color(0xFFB388FF)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFFA8B8CE)
val NavUnselectedTint = Color(0xFFCBD5E1)
val PositiveGreen = Color(0xFF4ADEA7)
val DangerRed = Color(0xFFFCA5A5)

// Arcane Vibrant & Glassmorphism chrome tokens (high-opacity dark glass for WCAG AA legibility)
val HextechGlassSurface = Color(0xDE0B1325)
val HextechGlassBorder = Color(0x5CF0D283)
val HextechGlassHighlight = Color(0x474FDAD5)

private val RiftboundDarkColorScheme = darkColorScheme(
    primary = HextechGold,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF3D2E0A),
    onPrimaryContainer = HextechGoldLight,
    secondary = RunicTeal,
    onSecondary = Color(0xFF00201F),
    secondaryContainer = Color(0xFF103837),
    onSecondaryContainer = Color(0xFFA7F3F0),
    tertiary = FoilPurple,
    onTertiary = Color(0xFF1F0C42),
    background = HextechNavy,
    onBackground = TextPrimary,
    surface = HextechSurface,
    onSurface = TextPrimary,
    surfaceVariant = HextechSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color(0xFF070B16),
    surfaceContainerLow = Color(0xFF0F172A),
    surfaceContainer = HextechSurface,
    surfaceContainerHigh = HextechSurfaceVariant,
    surfaceContainerHighest = HextechSurfaceHigh,
    outline = Color(0xFF566882),
    outlineVariant = Color(0xFF2A3650),
    error = DangerRed,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4A1822),
    onErrorContainer = Color(0xFFFECACA)
)

private val RiftboundTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun RiftboundVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RiftboundDarkColorScheme,
        typography = RiftboundTypography,
        content = content
    )
}
