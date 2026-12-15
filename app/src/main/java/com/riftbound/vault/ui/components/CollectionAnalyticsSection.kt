package com.riftbound.vault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionAnalytics
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceMoverEntry
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DangerRed
import com.riftbound.vault.ui.theme.regionChrome
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Collapsible Collection Analytics section embedded inside PortfolioSummaryCard:
 * Portfolio history line chart, Vico 3.4.0 value breakdown by Set or Domain,
 * 7-day Top Movers, and clickable Top 5 most valuable cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionAnalyticsSection(
    analytics: CollectionAnalytics,
    currency: CurrencyPreference,
    eurPerUsdRate: Double,
    portfolioSnapshots: List<PortfolioSnapshotPoint>,
    priceMovers: List<PriceMoverEntry>,
    onCardClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (analytics.valueBySet.isEmpty() &&
        analytics.valueByDomain.isEmpty() &&
        analytics.topValuableCards.isEmpty() &&
        portfolioSnapshots.size < 2 &&
        priceMovers.isEmpty()
    ) {
        return
    }

    var expanded by rememberSaveable { mutableStateOf(false) }
    var analyticsTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Set, 1 = Domain, 2 = Evolution

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bar_chart),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Répartition, tendances & Top 5",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = if (expanded) "Masquer" else "Analyser",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = analyticsTab == 0,
                        onClick = { analyticsTab = 0 },
                        label = { Text("Par Set") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    FilterChip(
                        selected = analyticsTab == 1,
                        onClick = { analyticsTab = 1 },
                        label = { Text("Par Domaine") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                    if (portfolioSnapshots.size >= 2) {
                        val pos = MaterialTheme.regionChrome.positiveAccent
                        FilterChip(
                            selected = analyticsTab == 2,
                            onClick = { analyticsTab = 2 },
                            label = { Text("Évolution") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = pos.copy(alpha = 0.22f),
                                selectedLabelColor = pos
                            )
                        )
                    }
                }

                when (analyticsTab) {
                    2 -> {
                        val sorted = portfolioSnapshots.sortedBy { it.dayEpoch }.takeLast(30)
                        val labels = sorted.map { formatDayEpoch(it.dayEpoch) }
                        val values = sorted.map { pt ->
                            PriceValuationCalculator.convertAmount(
                                amount = pt.estimatedTotalValue,
                                fromCurrency = pt.currency,
                                targetCurrency = currency,
                                eurPerUsdRate = eurPerUsdRate
                            ).first
                        }
                        if (values.size >= 2) {
                            Spacer(modifier = Modifier.height(6.dp))
                            VicoPriceHistoryLineChart(
                                labels = labels,
                                values = values,
                                lineColor = MaterialTheme.regionChrome.positiveAccent,
                                currencySymbol = currency.symbol,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                            )
                        }
                    }
                    else -> {
                        val byDomain = analyticsTab == 1
                        val entries = if (byDomain) analytics.valueByDomain else analytics.valueBySet
                        if (entries.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            VicoLabeledBarChart(
                                labels = entries.map { it.label },
                                values = entries.map { it.value },
                                barColor = if (byDomain) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                isIntegerY = false,
                                currencySymbol = currency.symbol,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                            )
                        }
                    }
                }

                if (priceMovers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Variations marquantes (7 jours)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        priceMovers.forEach { mover ->
                            PriceMoverRow(
                                mover = mover,
                                currency = currency,
                                onClick = { onCardClick(mover.item.card.id) }
                            )
                        }
                    }
                }

                if (analytics.topValuableCards.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Top ${analytics.topValuableCards.size} cartes les plus cotées",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        analytics.topValuableCards.forEachIndexed { idx, item ->
                            TopValuableCardRow(
                                rank = idx + 1,
                                item = item,
                                onClick = { onCardClick(item.card.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceMoverRow(
    mover: PriceMoverEntry,
    currency: CurrencyPreference,
    onClick: () -> Unit
) {
    val positive = mover.deltaDisplay >= 0.0
    val accent = if (positive) MaterialTheme.regionChrome.positiveAccent else MaterialTheme.colorScheme.error
    val sign = if (positive) "+" else ""
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = mover.item.card.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${currency.format(mover.previousPriceDisplay)} → ${currency.format(mover.currentPriceDisplay)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "$sign${mover.deltaPercent.roundToInt()} %",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun TopValuableCardRow(
    rank: Int,
    item: CardWithCollection,
    onClick: () -> Unit
) {
    val style = ArcaneDomainPalette.forCard(item.card)
    val unitFormatted = formatValuation(
        valuation = item.primaryOwnedValuation,
        currency = item.displayCurrency,
        useTotalForOwned = false
    )
    Surface(
        color = style.surfaceTop.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, style.glow.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(22.dp)
            )
            val moverRequest = rememberCardImageRequest(
                rawUrl = item.card.imageUrl,
                tier = ImageQualityTier.THUMBNAIL
            )
            AsyncImage(
                model = moverRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 28.dp, height = 38.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.card.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.card.displayNumber} • x${item.totalQuantity}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA8B8CE)
                )
            }
            Text(
                text = unitFormatted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4ADEA7)
            )
        }
    }
}
