package com.riftbound.vault.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.riftbound.vault.domain.model.RegionTheme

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

val LocalRegionChrome = staticCompositionLocalOf { RegionPalettes.Hextech.chrome }

val MaterialTheme.regionChrome: RegionChromeColors
    @Composable get() = LocalRegionChrome.current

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
fun RiftboundVaultTheme(
    regionTheme: RegionTheme = RegionTheme.HEXTECH,
    content: @Composable () -> Unit
) {
    val target = RegionPalettes.forTheme(regionTheme)
    val animatedScheme = animateColorScheme(target.colorScheme)
    val animatedChrome = animateChromeColors(target.chrome)

    CompositionLocalProvider(LocalRegionChrome provides animatedChrome) {
        ProvideAccessibilityColors(isLightTheme = target.chrome.isLight) {
            MaterialTheme(
                colorScheme = animatedScheme,
                typography = RiftboundTypography,
                content = content
            )
        }
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 300)
    val primary by animateColorAsState(target.primary, spec, label = "m3_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "m3_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "m3_primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "m3_onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "m3_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "m3_onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "m3_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "m3_onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "m3_tertiary")
    val background by animateColorAsState(target.background, spec, label = "m3_background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "m3_onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "m3_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "m3_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "m3_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "m3_onSurfaceVariant")
    val outline by animateColorAsState(target.outline, spec, label = "m3_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "m3_outlineVariant")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = background,
        surfaceContainerLow = background,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant
    )
}

@Composable
private fun animateChromeColors(target: RegionChromeColors): RegionChromeColors {
    val spec = tween<Color>(durationMillis = 300)
    val glassSurface by animateColorAsState(target.glassSurface, spec, label = "chrome_glass")
    val glassBorder by animateColorAsState(target.glassBorder, spec, label = "chrome_border")
    val glassHighlight by animateColorAsState(target.glassHighlight, spec, label = "chrome_highlight")
    val navSelectedContainer by animateColorAsState(target.navSelectedContainer, spec, label = "chrome_navSelBg")
    val navSelectedContent by animateColorAsState(target.navSelectedContent, spec, label = "chrome_navSelFg")
    val navUnselectedContent by animateColorAsState(target.navUnselectedContent, spec, label = "chrome_navUnsel")
    val headerGradientTop by animateColorAsState(target.headerGradientTop, spec, label = "chrome_hdrTop")
    val headerGradientMid by animateColorAsState(target.headerGradientMid, spec, label = "chrome_hdrMid")
    val positiveAccent by animateColorAsState(target.positiveAccent, spec, label = "chrome_pos")

    return target.copy(
        glassSurface = glassSurface,
        glassBorder = glassBorder,
        glassHighlight = glassHighlight,
        navSelectedContainer = navSelectedContainer,
        navSelectedContent = navSelectedContent,
        navUnselectedContent = navUnselectedContent,
        headerGradientTop = headerGradientTop,
        headerGradientMid = headerGradientMid,
        positiveAccent = positiveAccent
    )
}
