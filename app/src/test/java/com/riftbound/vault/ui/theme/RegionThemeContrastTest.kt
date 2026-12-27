package com.riftbound.vault.ui.theme

import androidx.compose.ui.graphics.Color
import com.riftbound.vault.domain.model.RegionTheme
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionThemeContrastTest {

    @Test
    fun allTenRegionThemes_meetWcagAaContrastRatios() {
        val requiredTextRatio = 4.5
        val requiredUiRatio = 3.0

        RegionTheme.entries.forEach { theme ->
            val spec = RegionPalettes.forTheme(theme)
            val s = spec.colorScheme
            val c = spec.chrome

            val textPairs = listOf(
                "onBackground/background" to ContrastMath.contrastRatio(s.onBackground, s.background),
                "onSurface/surface" to ContrastMath.contrastRatio(s.onSurface, s.surface),
                "onSurfaceVariant/surface" to ContrastMath.contrastRatio(s.onSurfaceVariant, s.surface),
                "onSurfaceVariant/surfaceVariant" to ContrastMath.contrastRatio(s.onSurfaceVariant, s.surfaceVariant),
                "onPrimary/primary" to ContrastMath.contrastRatio(s.onPrimary, s.primary),
                "onPrimaryContainer/primaryContainer" to ContrastMath.contrastRatio(s.onPrimaryContainer, s.primaryContainer),
                "onSecondary/secondary" to ContrastMath.contrastRatio(s.onSecondary, s.secondary),
                "onSecondaryContainer/secondaryContainer" to ContrastMath.contrastRatio(s.onSecondaryContainer, s.secondaryContainer),
                "primary/surface" to ContrastMath.contrastRatio(s.primary, s.surface),
                "secondary/surface" to ContrastMath.contrastRatio(s.secondary, s.surface),
                "navSelectedContent/navSelectedContainer" to ContrastMath.contrastRatio(c.navSelectedContent, c.navSelectedContainer),
                "navUnselectedContent/glassSurface" to ContrastMath.contrastRatio(c.navUnselectedContent, c.glassSurface)
            )

            textPairs.forEach { (label, ratio) ->
                assertTrue(
                    "Theme ${theme.name} failed AA text contrast for $label: ${"%.2f".format(ratio)} < $requiredTextRatio",
                    ratio >= requiredTextRatio
                )
            }

            val uiPairs = listOf(
                "outline/surface" to ContrastMath.contrastRatio(s.outline, s.surface),
                "glassBorder/glassSurface" to ContrastMath.contrastRatio(c.glassBorder, c.glassSurface),
                "glassHighlight/glassSurface" to ContrastMath.contrastRatio(c.glassHighlight, c.glassSurface)
            )
            uiPairs.forEach { (label, ratio) ->
                assertTrue(
                    "Theme ${theme.name} failed AA UI contrast for $label: ${"%.2f".format(ratio)} < $requiredUiRatio",
                    ratio >= requiredUiRatio
                )
            }
        }
    }

    @Test
    fun invariantDomainPillBadges_meetWcagAaContrastRatios() {
        val domains = listOf("Fury", "Calm", "Mind", "Body", "Chaos", "Order", "Unknown")
        domains.forEach { domain ->
            val style = ArcaneDomainPalette.forDomain(domain)
            val ratio = ContrastMath.contrastRatio(style.glow, style.surfaceTop)
            assertTrue(
                "Domain $domain pill contrast failed AA: ${"%.2f".format(ratio)} < 4.5",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun accessibilityTokens_meetWcagAaContrastRatios() {
        val requiredTextRatio = 4.5
        val requiredUiRatio = 3.0

        // Test dark surface accessibility colors on typical dark backgrounds
        val darkBackgrounds = listOf(
            Color(0xFF0A101F), // HextechNavy
            Color(0xFF0A1020), // Hero scrim
            Color(0xFF131C31)  // HextechSurface
        )
        val darkPairs = listOf(
            "onDarkSurface/onDarkSurface" to DarkSurfaceAccessibility.onDarkSurface,
            "onDarkSurfaceVariant/onDarkSurfaceVariant" to DarkSurfaceAccessibility.onDarkSurfaceVariant,
            "positiveOnDark/positiveOnDark" to DarkSurfaceAccessibility.positiveOnDark,
            "negativeOnDark/negativeOnDark" to DarkSurfaceAccessibility.negativeOnDark,
            "accentOnDark/accentOnDark" to DarkSurfaceAccessibility.accentOnDark
        )

        darkBackgrounds.forEach { bg ->
            darkPairs.forEach { (label, fg) ->
                val ratio = ContrastMath.contrastRatio(fg, bg)
                assertTrue(
                    "Accessibility token $label failed AA on $bg: ${"%.2f".format(ratio)} < $requiredTextRatio",
                    ratio >= requiredTextRatio
                )
            }
            val outlineRatio = ContrastMath.contrastRatio(DarkSurfaceAccessibility.accessibleOutline, bg)
            assertTrue(
                "accessibleOutline failed UI contrast on $bg: ${"%.2f".format(outlineRatio)} < $requiredUiRatio",
                outlineRatio >= requiredUiRatio
            )
        }

        // Test light surface accessibility colors on Demacia light surfaces
        val lightBackgrounds = listOf(
            Color(0xFFFFFFFF), // Demacia surface
            Color(0xFFF6F5F0), // Demacia background
            Color(0xFFEAE7DC)  // Demacia surfaceVariant
        )
        val lightPairs = listOf(
            "positiveOnLight/positiveOnLight" to DarkSurfaceAccessibility.positiveOnLight,
            "negativeOnLight/negativeOnLight" to DarkSurfaceAccessibility.negativeOnLight,
            "accentOnLight/accentOnLight" to DarkSurfaceAccessibility.accentOnLight
        )

        lightBackgrounds.forEach { bg ->
            lightPairs.forEach { (label, fg) ->
                val ratio = ContrastMath.contrastRatio(fg, bg)
                assertTrue(
                    "Accessibility token $label failed AA on $bg: ${"%.2f".format(ratio)} < $requiredTextRatio",
                    ratio >= requiredTextRatio
                )
            }
        }
    }

    @Test
    fun allTenRegionThemes_tertiaryAndSurfaceContainerMeetContrast() {
        val requiredTextRatio = 4.5
        val requiredUiRatio = 3.0

        RegionTheme.entries.forEach { theme ->
            val spec = RegionPalettes.forTheme(theme)
            val s = spec.colorScheme

            val additionalPairs = listOf(
                "onTertiary/tertiary" to ContrastMath.contrastRatio(s.onTertiary, s.tertiary),
                "onTertiaryContainer/tertiaryContainer" to ContrastMath.contrastRatio(s.onTertiaryContainer, s.tertiaryContainer),
                "onSurface/surfaceContainerHighest" to ContrastMath.contrastRatio(s.onSurface, s.surfaceContainerHighest),
                "onSurfaceVariant/surfaceContainerHighest" to ContrastMath.contrastRatio(s.onSurfaceVariant, s.surfaceContainerHighest),
                "primary/surfaceVariant" to ContrastMath.contrastRatio(s.primary, s.surfaceVariant),
                "secondary/surfaceVariant" to ContrastMath.contrastRatio(s.secondary, s.surfaceVariant)
            )

            additionalPairs.forEach { (label, ratio) ->
                assertTrue(
                    "Theme ${theme.name} failed AA for $label: ${"%.2f".format(ratio)} < $requiredTextRatio",
                    ratio >= requiredTextRatio
                )
            }

            // Outline variant should be at least 3:1 on surface when used as border
            val outlineVariantSurface = ContrastMath.contrastRatio(s.outlineVariant, s.surface)
            assertTrue(
                "Theme ${theme.name} outlineVariant/surface below UI threshold: ${"%.2f".format(outlineVariantSurface)} < $requiredUiRatio",
                outlineVariantSurface >= requiredUiRatio
            )
        }
    }
}
