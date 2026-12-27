package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DangerRed
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.PositiveGreen
import com.valentinilk.shimmer.Shimmer

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RiftCardGridItem(
    item: CardWithCollection,
    showTotalOwnedPrice: Boolean,
    onCardClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    sharedShimmer: Shimmer? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    hidePrices: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val card = item.card
    val valuation = if (showTotalOwnedPrice && item.totalQuantity > 0) {
        item.primaryOwnedValuation
    } else {
        item.catalogUnitPrice
    }
    val priceText = formatValuation(
        valuation = valuation,
        currency = item.displayCurrency,
        useTotalForOwned = showTotalOwnedPrice && item.totalQuantity > 0
    )

    val domainStyle = remember(card.domains) { ArcaneDomainPalette.forCard(card) }
    val cardBackdrop = remember(card.id, card.domains) { ArcaneDomainPalette.cardBackgroundBrush(card) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val borderBrush = remember(card.id, card.domains, item.totalQuantity > 0, item.hasFoil, isSelected, primaryColor) {
        if (isSelected) {
            Brush.linearGradient(colors = listOf(primaryColor, primaryColor.copy(alpha = 0.7f)))
        } else {
            ArcaneDomainPalette.cardBorderBrush(
                card = card,
                isOwned = item.totalQuantity > 0,
                hasFoil = item.hasFoil
            )
        }
    }
    val topClipShape = remember { RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp) }

    val interactionModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onCardClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        )
    } else {
        Modifier.clickable(onClick = onCardClick)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            width = when {
                isSelected -> 2.4.dp
                item.totalQuantity > 0 || ArcaneDomainPalette.isPrismaticCard(card, item.hasFoil) -> 1.6.dp
                else -> 1.1.dp
            },
            brush = borderBrush
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBackdrop)
            .semantics {
                if (isSelectionMode) {
                    selected = isSelected
                }
            }
            .then(interactionModifier)
    ) {
        CompositionLocalProvider(LocalContentColor provides Color(0xFFF1F5F9)) {
            Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.716f)
                    .cardHeroSharedElement(card.id)
            ) {
                CardArtworkImage(
                    card = card,
                    contentDescription = null,
                    clipShape = topClipShape,
                    sharedShimmer = sharedShimmer,
                    compactPlaceholder = compact,
                    modifier = Modifier.fillMaxSize()
                )

                // Selection mode checkmark OR Special variant badge (WCAG AA contrast)
                if (isSelectionMode) {
                    Surface(
                        color = if (isSelected) primaryColor else Color(0xD90A101F),
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, if (isSelected) primaryColor else Color(0xFF94A3B8)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(if (compact) 5.dp else 7.dp)
                            .size(if (compact) 22.dp else 26.dp)
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Sélectionnée",
                                    tint = onPrimaryColor,
                                    modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                                )
                            }
                        }
                    }
                } else if (card.isSignature || card.isOvernumbered || card.isAlternateArt || item.hasFoil) {
                    val tagText = when {
                        card.isSignature -> "SIG"
                        card.isOvernumbered -> "OVR"
                        card.isAlternateArt -> "ALT"
                        else -> "FOIL"
                    }
                    Surface(
                        color = Color(0xE6221042),
                        shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
                        border = BorderStroke(0.9.dp, FoilPurple.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(if (compact) 4.dp else 6.dp)
                    ) {
                        Text(
                            text = tagText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compact) 10.sp else 11.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = FoilPurple,
                            modifier = Modifier.padding(horizontal = if (compact) 5.dp else 6.dp, vertical = 1.dp)
                        )
                    }
                } else if (card.isLandscape && !compact) {
                    Surface(
                        color = Color(0xE60A101F),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "PAYSAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Top-right favorite ❤️ + owned count badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (compact) 4.dp else 6.dp)
                ) {
                    if (item.isFavorite) {
                        Surface(
                            color = Color(0xE60A101F),
                            shape = CircleShape,
                            border = BorderStroke(0.8.dp, DangerRed.copy(alpha = 0.7f)),
                            modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = "Carte favorite",
                                    tint = DangerRed,
                                    modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                                )
                            }
                        }
                    }
                    if (item.totalQuantity > 0) {
                        Surface(
                            color = primaryColor,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "x${item.totalQuantity}",
                                style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = onPrimaryColor,
                                modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp)
                            )
                        }
                    }
                }

                // Bottom-right price pill with WCAG AA contrast + illiquidity mark (hidden in Mode Musée)
                if (!hidePrices) {
                    Surface(
                        color = Color(0xE60A101F),
                        shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
                        border = BorderStroke(0.75.dp, domainStyle.glow.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(if (compact) 4.dp else 6.dp)
                    ) {
                        Text(
                            text = if (valuation.isIlliquid && valuation.unitPriceInDisplayCurrency != null) {
                                "⚠ $priceText"
                            } else {
                                priceText
                            },
                            style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                valuation.unitPriceInDisplayCurrency == null -> Color(0xFFCBD5E1)
                                valuation.isIlliquid -> HextechGoldLight
                                else -> PositiveGreen
                            },
                            modifier = Modifier.padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 2.dp else 3.dp)
                        )
                    }
                }
            }

            // Arcane Vibrant domain accent divider bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                domainStyle.primary.copy(alpha = 0.9f),
                                domainStyle.glow.copy(alpha = 0.7f),
                                Color.Transparent
                            )
                        )
                    )
            )

            if (compact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF1F5F9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.displayNumber,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = domainStyle.glow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isSelectionMode) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrement()
                            }
                    ) {
                        Surface(
                            color = domainStyle.primary.copy(alpha = 0.25f),
                            shape = CircleShape,
                            border = BorderStroke(0.8.dp, domainStyle.glow.copy(alpha = 0.65f)),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Ajouter 1 exemplaire de ${card.name}",
                                    tint = domainStyle.glow,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF1F5F9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${card.displayNumber} • ${card.rarity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA8B8CE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.totalQuantity > 0 && !isSelectionMode) {
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDecrement()
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_remove),
                                        contentDescription = "Retirer 1 exemplaire de ${card.name}",
                                        tint = Color(0xFFF1F5F9),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (!isSelectionMode) {
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onIncrement()
                                    }
                                ) {
                                    Surface(
                                        color = domainStyle.primary.copy(alpha = 0.22f),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, domainStyle.glow.copy(alpha = 0.65f)),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Ajouter 1 exemplaire de ${card.name}",
                                                tint = domainStyle.glow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
