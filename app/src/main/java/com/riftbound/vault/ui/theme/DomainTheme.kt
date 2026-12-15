package com.riftbound.vault.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.RiftCard

/**
 * Arcane Vibrant domain visual identity for Riftbound cards, decks, and detail headers.
 * All accent tones are tuned for dark Hextech surfaces while keeping text labels WCAG AA readable.
 */
data class DomainStyle(
    val id: String,
    val primary: Color,
    val glow: Color,
    val surfaceTop: Color,
    val surfaceBottom: Color
)

object ArcaneDomainPalette {
    val Fury = DomainStyle(
        id = "Fury",
        primary = Color(0xFFFF4D5E),
        glow = Color(0xFFFFA89E),
        surfaceTop = Color(0xFF331420),
        surfaceBottom = Color(0xFF141B2E)
    )
    val Calm = DomainStyle(
        id = "Calm",
        primary = Color(0xFF10D99B),
        glow = Color(0xFF6EF5D6),
        surfaceTop = Color(0xFF0E2E2B),
        surfaceBottom = Color(0xFF131C31)
    )
    val Mind = DomainStyle(
        id = "Mind",
        primary = Color(0xFF38C6FF),
        glow = Color(0xFF9BE6FF),
        surfaceTop = Color(0xFF102A42),
        surfaceBottom = Color(0xFF131C31)
    )
    val Body = DomainStyle(
        id = "Body",
        primary = Color(0xFFFFB020),
        glow = Color(0xFFFFE585),
        surfaceTop = Color(0xFF34240E),
        surfaceBottom = Color(0xFF141B2F)
    )
    val Chaos = DomainStyle(
        id = "Chaos",
        primary = Color(0xFFC06CFF),
        glow = Color(0xFFF4B8FF),
        surfaceTop = Color(0xFF2B1442),
        surfaceBottom = Color(0xFF141B2F)
    )
    val Order = DomainStyle(
        id = "Order",
        primary = Color(0xFFF5C542),
        glow = Color(0xFFFFF2B2),
        surfaceTop = Color(0xFF312710),
        surfaceBottom = Color(0xFF141B2F)
    )
    val Neutral = DomainStyle(
        id = "Neutral",
        primary = HextechGold,
        glow = HextechGoldLight,
        surfaceTop = HextechSurfaceVariant,
        surfaceBottom = HextechSurface
    )

    val allDomains: List<DomainStyle> = listOf(Fury, Calm, Mind, Body, Chaos, Order)

    fun forDomain(domain: String?): DomainStyle = when (domain?.trim()?.lowercase()) {
        "fury", "furie" -> Fury
        "calm", "calme" -> Calm
        "mind", "esprit" -> Mind
        "body", "corps" -> Body
        "chaos" -> Chaos
        "order", "ordre" -> Order
        else -> Neutral
    }

    fun forDomains(domains: List<String>): DomainStyle {
        val first = domains.firstOrNull { it.isNotBlank() }
        return forDomain(first)
    }

    fun forCard(card: RiftCard): DomainStyle = forDomains(card.domains)

    fun isPrismaticCard(card: RiftCard, hasFoil: Boolean = false): Boolean =
        card.isSignature ||
            card.isOvernumbered ||
            card.isAlternateArt ||
            hasFoil ||
            card.rarity.equals("Showcase", ignoreCase = true)

    fun cardBackgroundBrush(card: RiftCard): Brush {
        val style = forCard(card)
        val secondary = card.domains.getOrNull(1)?.let { forDomain(it) }
        return if (secondary != null && secondary.id != style.id) {
            Brush.linearGradient(
                colors = listOf(
                    style.surfaceTop,
                    secondary.surfaceTop.copy(alpha = 0.85f),
                    style.surfaceBottom
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(style.surfaceTop, style.surfaceBottom)
            )
        }
    }

    fun cardBorderBrush(card: RiftCard, isOwned: Boolean, hasFoil: Boolean): Brush {
        val style = forCard(card)
        val secondary = card.domains.getOrNull(1)?.let { forDomain(it) }
        return when {
            isPrismaticCard(card, hasFoil) -> Brush.linearGradient(
                colors = listOf(
                    HextechGoldLight,
                    FoilPurple,
                    RunicTeal,
                    style.glow
                )
            )
            secondary != null && secondary.id != style.id -> Brush.linearGradient(
                colors = listOf(
                    style.primary.copy(alpha = if (isOwned) 0.92f else 0.58f),
                    secondary.glow.copy(alpha = if (isOwned) 0.88f else 0.50f)
                )
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    style.glow.copy(alpha = if (isOwned) 0.92f else 0.55f),
                    style.primary.copy(alpha = if (isOwned) 0.72f else 0.36f)
                )
            )
        }
    }

    fun headerRadialBrush(style: DomainStyle, secondary: DomainStyle? = null): Brush =
        Brush.verticalGradient(
            colors = listOf(
                style.primary.copy(alpha = 0.28f),
                (secondary?.glow ?: style.glow).copy(alpha = 0.12f),
                Color.Transparent
            )
        )

    fun deckCardBackgroundBrush(
        dominantDomains: List<String>,
        isGeneral: Boolean,
        surfaceFallback: Color = HextechSurface,
        generalTop: Color = Color(0xFF10333B),
        generalMid: Color = Color(0xFF15223D)
    ): Brush {
        if (isGeneral) {
            return Brush.linearGradient(
                colors = listOf(
                    generalTop,
                    generalMid,
                    surfaceFallback
                )
            )
        }
        val primary = forDomain(dominantDomains.firstOrNull())
        val secondary = dominantDomains.getOrNull(1)?.let { forDomain(it) }
        return Brush.linearGradient(
            colors = listOf(
                primary.surfaceTop,
                (secondary?.surfaceTop ?: primary.surfaceBottom).copy(alpha = 0.92f),
                surfaceFallback
            )
        )
    }

    fun deckCardBorderBrush(
        dominantDomains: List<String>,
        isGeneral: Boolean,
        primaryFallback: Color = HextechGold,
        secondaryFallback: Color = RunicTeal
    ): Brush {
        if (isGeneral) {
            return Brush.linearGradient(
                colors = listOf(secondaryFallback.copy(alpha = 0.85f), primaryFallback.copy(alpha = 0.65f))
            )
        }
        val primary = forDomain(dominantDomains.firstOrNull())
        val secondary = dominantDomains.getOrNull(1)?.let { forDomain(it) }
        return Brush.linearGradient(
            colors = listOf(
                primary.glow.copy(alpha = 0.85f),
                (secondary?.primary ?: primary.primary).copy(alpha = 0.55f)
            )
        )
    }
}

@Composable
fun DomainPillBadge(
    domain: String,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    val style = ArcaneDomainPalette.forDomain(domain)
    Surface(
        color = style.surfaceTop.copy(alpha = 0.94f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, style.primary.copy(alpha = 0.85f)),
        modifier = modifier
    ) {
        Text(
            text = if (count != null) "$domain • $count" else domain,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = style.glow,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
