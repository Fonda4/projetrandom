package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechNavy
import com.riftbound.vault.ui.theme.PositiveGreen
import kotlin.math.absoluteValue

/**
 * Single-card 3D Showcase Carousel ("Vitrine Classeur 3D") with Arcane Vibrant domain glow,
 * 3D perspective page turn, quick +/- quantity actions, and Hero click to CardDetailScreen.
 */
@Composable
fun BinderFlipPager(
    cards: List<CardWithCollection>,
    showTotalOwnedPrice: Boolean,
    onCardClick: (String) -> Unit,
    onIncrementCard: (CardWithCollection) -> Unit,
    onDecrementCard: (CardWithCollection) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 104.dp,
    hidePrices: Boolean = false
) {
    if (cards.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val pagerState = rememberPagerState(pageCount = { cards.size })

    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val activeCard = cards.getOrNull(pagerState.currentPage.coerceIn(0, cards.lastIndex)) ?: cards.first()
    val activeStyle = remember(activeCard.card.domains) { ArcaneDomainPalette.forCard(activeCard.card) }
    val secondaryStyle = remember(activeCard.card.domains) {
        activeCard.card.domains.getOrNull(1)?.let { ArcaneDomainPalette.forDomain(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArcaneDomainPalette.headerRadialBrush(activeStyle, secondaryStyle))
            .padding(bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Page indicator pill (dark Hextech Navy backdrop for WCAG AA contrast)
        Surface(
            color = HextechNavy.copy(alpha = 0.88f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, activeStyle.glow.copy(alpha = 0.72f)),
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
        ) {
            Text(
                text = "Vitrine 3D • ${pagerState.currentPage + 1} / ${cards.size}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = activeStyle.glow,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val horizontalPeekPadding = if (maxWidth >= 600.dp) {
                ((maxWidth - 400.dp) / 2f).coerceAtLeast(48.dp)
            } else {
                42.dp
            }
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = horizontalPeekPadding),
                pageSpacing = 16.dp,
                key = { index -> cards[index].card.id },
                modifier = Modifier.fillMaxSize()
            ) { page ->
            val item = cards[page]
            val card = item.card
            val pageOffset = pagerState.getOffsetDistanceInPages(page)
            val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1.5f)
            val domainStyle = ArcaneDomainPalette.forCard(card)
            val borderBrush = ArcaneDomainPalette.cardBorderBrush(card, item.totalQuantity > 0, item.hasFoil)
            val backdropBrush = ArcaneDomainPalette.cardBackgroundBrush(card)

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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - (0.12f * absOffset.coerceAtMost(1f))
                        scaleX = scale
                        scaleY = scale
                        rotationY = (pageOffset * -24f).coerceIn(-34f, 34f)
                        alpha = (1f - 0.32f * absOffset.coerceAtMost(1f)).coerceIn(0.45f, 1f)
                        cameraDistance = 14f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(2.dp, borderBrush),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(backdropBrush)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .aspectRatio(if (card.isLandscape) 1.32f else 0.716f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            domainStyle.glow.copy(alpha = 0.25f),
                                            Color(0xFF0A101F)
                                        )
                                    )
                                )
                                .cardHeroSharedElement(card.id)
                                .clickable { onCardClick(card.id) }
                        ) {
                            CardArtworkImage(
                                card = card,
                                contentDescription = card.name,
                                clipShape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxSize()
                            )

                            if (item.totalQuantity > 0) {
                                Surface(
                                    color = HextechGold,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "x${item.totalQuantity}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1A1200),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (!hidePrices) {
                                Surface(
                                    color = Color(0xE60A101F),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, domainStyle.glow.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = priceText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (valuation.unitPriceInDisplayCurrency != null) PositiveGreen else Color(0xFFCBD5E1),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF1F5F9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${card.displayNumber} • ${card.cardType} • ${card.rarity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA8B8CE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (card.domains.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                card.domains.take(2).forEach { domain ->
                                    DomainPillBadge(domain = domain)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (item.totalQuantity > 0) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDecrementCard(item)
                                        }
                                    },
                                    enabled = item.totalQuantity > 0
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_remove),
                                        contentDescription = "Retirer 1 exemplaire de ${card.name}",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "${item.totalQuantity}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onIncrementCard(item)
                                    }
                                ) {
                                    Surface(
                                        color = domainStyle.primary.copy(alpha = 0.25f),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, domainStyle.glow.copy(alpha = 0.7f)),
                                        modifier = Modifier.size(32.dp)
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

                            Button(
                                onClick = { onCardClick(card.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = domainStyle.primary,
                                    contentColor = Color(0xFF0A101F)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_auto_awesome),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Voir en 3D", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
