package com.riftbound.vault.ui.theme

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

            val outlineSurface = ContrastMath.contrastRatio(s.outline, s.surface)
            assertTrue(
                "Theme ${theme.name} failed AA UI contrast for outline/surface: ${"%.2f".format(outlineSurface)} < $requiredUiRatio",
                outlineSurface >= requiredUiRatio
            )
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
}
