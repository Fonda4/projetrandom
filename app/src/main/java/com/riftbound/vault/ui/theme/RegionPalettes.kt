package com.riftbound.vault.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.riftbound.vault.domain.model.RegionTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class RegionMotifKind {
    HEX_GRID,
    JADE_DIAMOND,
    PETAL_ARC,
    FROST_SHARD,
    PETRICITE_CHEVRON,
    MIST_WAVE,
    IRON_SPIRE,
    SOLAR_DISC,
    VOID_RIFT,
    CELESTIAL_ORB
}

data class RegionChromeColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val navSelectedContainer: Color,
    val navSelectedContent: Color,
    val navUnselectedContent: Color,
    val headerGradientTop: Color,
    val headerGradientMid: Color,
    val positiveAccent: Color,
    val isLight: Boolean,
    val motifKind: RegionMotifKind
)

data class RegionPaletteSpec(
    val theme: RegionTheme,
    val colorScheme: ColorScheme,
    val chrome: RegionChromeColors
)

/**
 * Pure W3C WCAG 2.1 relative luminance & contrast ratio math, unit-tested on every theme.
 */
object ContrastMath {
    fun relativeLuminance(argb: Int): Double {
        val r = linearize(((argb ushr 16) and 0xFF) / 255.0)
        val g = linearize(((argb ushr 8) and 0xFF) / 255.0)
        val b = linearize((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fg: Color, bg: Color): Double =
        contrastRatio(fg.toArgb(), bg.toArgb())

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun linearize(v: Double): Double =
        if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
}

object RegionPalettes {

    /** Mélange sRGB opaque pour que les tests WCAG mesurent la couleur réellement affichée. */
    private fun blend(fg: Color, bg: Color, alpha: Float = fg.alpha): Color {
        val amount = alpha.coerceIn(0f, 1f)
        return Color(
            red = fg.red * amount + bg.red * (1f - amount),
            green = fg.green * amount + bg.green * (1f - amount),
            blue = fg.blue * amount + bg.blue * (1f - amount)
        )
    }

    private fun darkSpec(
        theme: RegionTheme,
        bg: Long,
        surf: Long,
        sv: Long,
        svHigh: Long,
        pri: Long,
        onPri: Long,
        priCon: Long,
        onPriCon: Long,
        sec: Long,
        onSec: Long,
        secCon: Long,
        onSecCon: Long,
        ter: Long,
        onTer: Long,
        onBg: Long,
        onSv: Long,
        out: Long,
        outVar: Long,
        glass: Long,
        navUnselected: Long,
        motif: RegionMotifKind
    ): RegionPaletteSpec {
        val tertiaryContainer = blend(Color(ter), Color(surf), 0.24f)
        val glassSurface = blend(Color(glass), Color(bg))
        val scheme = darkColorScheme(
            primary = Color(pri),
            onPrimary = Color(onPri),
            primaryContainer = Color(priCon),
            onPrimaryContainer = Color(onPriCon),
            secondary = Color(sec),
            onSecondary = Color(onSec),
            secondaryContainer = Color(secCon),
            onSecondaryContainer = Color(onSecCon),
            tertiary = Color(ter),
            onTertiary = Color(onTer),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = Color(onBg),
            background = Color(bg),
            onBackground = Color(onBg),
            surface = Color(surf),
            onSurface = Color(onBg),
            surfaceVariant = Color(sv),
            onSurfaceVariant = Color(onSv),
            surfaceContainerLowest = Color(bg),
            surfaceContainerLow = Color(bg),
            surfaceContainer = Color(surf),
            surfaceContainerHigh = Color(sv),
            surfaceContainerHighest = Color(svHigh),
            outline = Color(out),
            outlineVariant = Color(outVar),
            error = DangerRed,
            onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF4A1822),
            onErrorContainer = Color(0xFFFECACA)
        )
        val chrome = RegionChromeColors(
            glassSurface = glassSurface,
            glassBorder = Color(out),
            glassHighlight = Color(sec),
            navSelectedContainer = Color(priCon),
            navSelectedContent = Color(onPriCon),
            navUnselectedContent = Color(navUnselected),
            headerGradientTop = Color(priCon),
            headerGradientMid = Color(secCon),
            positiveAccent = PositiveGreen,
            isLight = false,
            motifKind = motif
        )
        return RegionPaletteSpec(theme, scheme, chrome)
    }

    val Hextech = darkSpec(
        theme = RegionTheme.HEXTECH,
        bg = 0xFF0A101F, surf = 0xFF131C31, sv = 0xFF1D2944, svHigh = 0xFF233152,
        pri = 0xFFC89B3C, onPri = 0xFF1A1200, priCon = 0xFF3D2E0A, onPriCon = 0xFFF0D283,
        sec = 0xFF4FDAD5, onSec = 0xFF00201F, secCon = 0xFF103837, onSecCon = 0xFFA7F3F0,
        ter = 0xFFD6B8FF, onTer = 0xFF1F0C42,
        onBg = 0xFFF1F5F9, onSv = 0xFFA8B8CE, out = 0xFF647896, outVar = 0xFF647896,
        glass = 0xDE0B1325, navUnselected = 0xFFCBD5E1, motif = RegionMotifKind.HEX_GRID
    )

    val Ixtal = darkSpec(
        theme = RegionTheme.IXTAL,
        bg = 0xFF071410, surf = 0xFF0E221B, sv = 0xFF163329, svHigh = 0xFF1E4437,
        pri = 0xFF34D399, onPri = 0xFF032217, priCon = 0xFF0C3B2B, onPriCon = 0xFFA7F3D0,
        sec = 0xFFF0C35E, onSec = 0xFF231900, secCon = 0xFF3B2E0D, onSecCon = 0xFFFCE59E,
        ter = 0xFF6EE7D8, onTer = 0xFF03211E,
        onBg = 0xFFECFDF5, onSv = 0xFF9EC7B8, out = 0xFF50806E, outVar = 0xFF50806E,
        glass = 0xDE091813, navUnselected = 0xFFC5E3D8, motif = RegionMotifKind.JADE_DIAMOND
    )

    val Ionia = darkSpec(
        theme = RegionTheme.IONIA,
        bg = 0xFF140D18, surf = 0xFF1F1526, sv = 0xFF2D1F38, svHigh = 0xFF3A2848,
        pri = 0xFFF48FB1, onPri = 0xFF2D0816, priCon = 0xFF4A192C, onPriCon = 0xFFFFD1E1,
        sec = 0xFF5EEAD4, onSec = 0xFF04221E, secCon = 0xFF103B36, onSecCon = 0xFFB5F7EC,
        ter = 0xFFE9C46A, onTer = 0xFF221800,
        onBg = 0xFFFDF2F8, onSv = 0xFFCCB3C8, out = 0xFF7E627C, outVar = 0xFF7E627C,
        glass = 0xDE170F1C, navUnselected = 0xFFE2CDE0, motif = RegionMotifKind.PETAL_ARC
    )

    val Freljord = darkSpec(
        theme = RegionTheme.FRELJORD,
        bg = 0xFF07111C, surf = 0xFF0F1E2E, sv = 0xFF182E45, svHigh = 0xFF213E5C,
        pri = 0xFF7DD3FC, onPri = 0xFF031D2E, priCon = 0xFF0E3652, onPriCon = 0xFFCBEFFF,
        sec = 0xFFE2F1FF, onSec = 0xFF0A1D2E, secCon = 0xFF1F3B54, onSecCon = 0xFFE6F4FF,
        ter = 0xFF93C5FD, onTer = 0xFF0A1931,
        onBg = 0xFFF0F9FF, onSv = 0xFFA3C2DC, out = 0xFF557A99, outVar = 0xFF557A99,
        glass = 0xDE091522, navUnselected = 0xFFC9E2F5, motif = RegionMotifKind.FROST_SHARD
    )

    val Demacia = RegionPaletteSpec(
        theme = RegionTheme.DEMACIA,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1D4ED8),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFF775407),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFF6E7BD),
            onSecondaryContainer = Color(0xFF4A3400),
            tertiary = Color(0xFF4338CA),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFE0E7FF),
            onTertiaryContainer = Color(0xFF1E1B4B),
            background = Color(0xFFF6F5F0),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFEAE7DC),
            onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F5F0),
            surfaceContainer = Color(0xFFF6F5F0),
            surfaceContainerHigh = Color(0xFFEAE7DC),
            surfaceContainerHighest = Color(0xFFE2DEC9),
            outline = Color(0xFF64748B),
            outlineVariant = Color(0xFF64748B),
            error = Color(0xFFB91C1C),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        ),
        chrome = RegionChromeColors(
            glassSurface = blend(Color(0xECF2F0E8), Color(0xFFF6F5F0)),
            glassBorder = Color(0xFF64748B),
            glassHighlight = Color(0xFF775407),
            navSelectedContainer = Color(0xFFDBEAFE),
            navSelectedContent = Color(0xFF1E3A8A),
            navUnselectedContent = Color(0xFF334155),
            headerGradientTop = Color(0xFFDBEAFE),
            headerGradientMid = Color(0xFFF6E7BD),
            positiveAccent = Color(0xFF036F46),
            isLight = true,
            motifKind = RegionMotifKind.PETRICITE_CHEVRON
        )
    )

    val ShadowIsles = darkSpec(
        theme = RegionTheme.SHADOW_ISLES,
        bg = 0xFF060D0D, surf = 0xFF0D1A1A, sv = 0xFF142728, svHigh = 0xFF1C3537,
        pri = 0xFF2EE6A6, onPri = 0xFF022116, priCon = 0xFF0A382A, onPriCon = 0xFF9BFCE0,
        sec = 0xFF7EE8FA, onSec = 0xFF022026, secCon = 0xFF0E3740, onSecCon = 0xFFC4F7FF,
        ter = 0xFFB8A6FF, onTer = 0xFF1A0F3B,
        onBg = 0xFFEAFDF8, onSv = 0xFF94BABA, out = 0xFF4C7575, outVar = 0xFF4C7575,
        glass = 0xDE081212, navUnselected = 0xFFBED8D8, motif = RegionMotifKind.MIST_WAVE
    )

    val Noxus = darkSpec(
        theme = RegionTheme.NOXUS,
        bg = 0xFF14090B, surf = 0xFF211013, sv = 0xFF31181D, svHigh = 0xFF402027,
        pri = 0xFFF87171, onPri = 0xFF2B0609, priCon = 0xFF4D1419, onPriCon = 0xFFFECACA,
        sec = 0xFFE5B567, onSec = 0xFF211600, secCon = 0xFF3D2B0C, onSecCon = 0xFFFDE6B8,
        ter = 0xFFCBD5E1, onTer = 0xFF121821,
        onBg = 0xFFFEF2F2, onSv = 0xFFCCA9AF, out = 0xFF9A6B73, outVar = 0xFF9A6B73,
        glass = 0xDE180B0E, navUnselected = 0xFFE3C8CC, motif = RegionMotifKind.IRON_SPIRE
    )

    val Shurima = darkSpec(
        theme = RegionTheme.SHURIMA,
        bg = 0xFF141008, surf = 0xFF211B0E, sv = 0xFF302716, svHigh = 0xFF3F331E,
        pri = 0xFFF2BD42, onPri = 0xFF211600, priCon = 0xFF423108, onPriCon = 0xFFFFE69C,
        sec = 0xFF5DD9C1, onSec = 0xFF03211C, secCon = 0xFF0F3831, onSecCon = 0xFFB5F7EA,
        ter = 0xFFF7A072, onTer = 0xFF260D00,
        onBg = 0xFFFEFCE8, onSv = 0xFFCBBBA0, out = 0xFF827053, outVar = 0xFF827053,
        glass = 0xDE18130A, navUnselected = 0xFFE3D6BF, motif = RegionMotifKind.SOLAR_DISC
    )

    val TheVoid = darkSpec(
        theme = RegionTheme.THE_VOID,
        bg = 0xFF0E0717, surf = 0xFF180E26, sv = 0xFF26173B, svHigh = 0xFF33204F,
        pri = 0xFFE879F9, onPri = 0xFF290433, priCon = 0xFF4A1259, onPriCon = 0xFFFBD0FF,
        sec = 0xFFA78BFA, onSec = 0xFF180A3D, secCon = 0xFF2E1C61, onSecCon = 0xFFE2D9FF,
        ter = 0xFF38BDF8, onTer = 0xFF031D2E,
        onBg = 0xFFFAF5FF, onSv = 0xFFBDA8D6, out = 0xFF8664A5, outVar = 0xFF8664A5,
        glass = 0xDE12091E, navUnselected = 0xFFD9C9EC, motif = RegionMotifKind.VOID_RIFT
    )

    val Targon = darkSpec(
        theme = RegionTheme.TARGON,
        bg = 0xFF090B1C, surf = 0xFF121630, sv = 0xFF1C2247, svHigh = 0xFF262D5E,
        pri = 0xFFC7D2FE, onPri = 0xFF121738, priCon = 0xFF2B326B, onPriCon = 0xFFE6EBFF,
        sec = 0xFFF5CB69, onSec = 0xFF241800, secCon = 0xFF3F300A, onSecCon = 0xFFFCE8A8,
        ter = 0xFF93C5FD, onTer = 0xFF0A1B38,
        onBg = 0xFFF4F6FF, onSv = 0xFFAAB4DA, out = 0xFF616D9C, outVar = 0xFF616D9C,
        glass = 0xDE0C1026, navUnselected = 0xFFCFD6F0, motif = RegionMotifKind.CELESTIAL_ORB
    )

    val allSpecs: List<RegionPaletteSpec> = listOf(
        Hextech, Ixtal, Ionia, Freljord, Demacia,
        ShadowIsles, Noxus, Shurima, TheVoid, Targon
    )

    fun forTheme(theme: RegionTheme): RegionPaletteSpec = when (theme) {
        RegionTheme.HEXTECH -> Hextech
        RegionTheme.IXTAL -> Ixtal
        RegionTheme.IONIA -> Ionia
        RegionTheme.FRELJORD -> Freljord
        RegionTheme.DEMACIA -> Demacia
        RegionTheme.SHADOW_ISLES -> ShadowIsles
        RegionTheme.NOXUS -> Noxus
        RegionTheme.SHURIMA -> Shurima
        RegionTheme.THE_VOID -> TheVoid
        RegionTheme.TARGON -> Targon
    }
}
