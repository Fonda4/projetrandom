package com.riftbound.vault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Tokens d'accessibilité pour les surfaces sombres fixes.
 * Ces couleurs garantissent un contraste WCAG AA (>= 4.5:1 pour le texte, >= 3:1 pour les composants)
 * quel que soit le thème actif, y compris le thème clair Demacia.
 */
data class AccessibilityColors(
    val onDarkSurface: Color,
    val onDarkSurfaceVariant: Color,
    val positiveOnDark: Color,
    val negativeOnDark: Color,
    val accentOnDark: Color,
    val accessibleOutline: Color,
    val positiveOnLight: Color,
    val negativeOnLight: Color,
    val accentOnLight: Color
)

/**
 * Couleurs d'accessibilité fixes optimisées pour les surfaces sombres (scrims, bannières sombres).
 * Ces valeurs sont constantes car elles doivent fonctionner sur TOUS les fonds sombres.
 */
val DarkSurfaceAccessibility = AccessibilityColors(
    onDarkSurface = Color(0xFFF1F5F9),          // Texte principal sur fond sombre
    onDarkSurfaceVariant = Color(0xFFA8B8CE),   // Texte secondaire sur fond sombre
    positiveOnDark = Color(0xFF4ADEA7),         // Vert positif sur fond sombre
    negativeOnDark = Color(0xFFFCA5A5),         // Rouge négatif sur fond sombre
    accentOnDark = Color(0xFFF0D283),           // Accent or sur fond sombre
    accessibleOutline = Color(0xFF647896),      // Bordure accessible sur fond sombre
    positiveOnLight = Color(0xFF036F46),        // Vert positif sur fond clair Demacia
    negativeOnLight = Color(0xFFB91C1C),        // Rouge négatif sur fond clair Demacia
    accentOnLight = Color(0xFF1D4ED8)           // Accent bleu sur fond clair Demacia
)

/**
 * Fournit les couleurs d'accessibilité adaptées au thème actuel.
 * Pour les surfaces sombres fixes, utilise DarkSurfaceAccessibility.
 * Pour les surfaces thématisées, adapte selon isLight du thème.
 */
val LocalAccessibilityColors = staticCompositionLocalOf { DarkSurfaceAccessibility }

val MaterialTheme.accessibilityColors: AccessibilityColors
    @Composable get() = LocalAccessibilityColors.current

/**
 * Wrapper theme qui fournit les couleurs d'accessibilité.
 * À utiliser dans RiftboundVaultTheme pour fournir les tokens.
 */
@Composable
fun ProvideAccessibilityColors(
    isLightTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colors = if (isLightTheme) {
        // Thème clair (Demacia) : utilise les variantes light avec bons contrastes
        DarkSurfaceAccessibility.copy(
            onDarkSurface = Color(0xFF0F172A),
            onDarkSurfaceVariant = Color(0xFF475569),
            positiveOnDark = Color(0xFF036F46),
            negativeOnDark = Color(0xFFB91C1C),
            accentOnDark = Color(0xFF1D4ED8),
            accessibleOutline = Color(0xFF64748B)
        )
    } else {
        DarkSurfaceAccessibility
    }
    CompositionLocalProvider(
        LocalAccessibilityColors provides colors,
        content = content
    )
}
