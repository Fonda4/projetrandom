package com.riftbound.vault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionAnalytics
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAnalytics
import com.riftbound.vault.domain.model.RiftboundDeckGuidelines
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Collapsible Deck Analytics panel using Vico 3.4.0 M3 for the energy curve,
 * plus completion bar, Domain/Type breakdown, and informational Riftbound deck reference badges.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeckAnalyticsCard(
    analytics: DeckAnalytics,
    ownedCount: Int,
    totalCount: Int,
    missingCostFormatted: String?,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val primaryStyle = remember(analytics.dominantDomains) {
        ArcaneDomainPalette.forDomains(analytics.dominantDomains)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, primaryStyle.glow.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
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
                        tint = primaryStyle.glow,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Analytics du deck",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val avgText = analytics.averageEnergy?.let {
                            "Énergie moy. ${String.format(Locale.US, "%.1f", it)}"
                        } ?: "Courbe & composition Riftbound"
                        Text(
                            text = avgText,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Surface(
                    color = primaryStyle.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (expanded) "Masquer" else "Afficher",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryStyle.glow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    // Completion progress bar + missing cost
                    val pct = (analytics.completionRatio * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Complétion : $ownedCount / $totalCount ($pct %)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (missingCostFormatted != null) {
                            Text(
                                text = "Manquant : $missingCostFormatted",
                                style = MaterialTheme.typography.labelSmall,
                                color = HextechGoldLight,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { analytics.completionRatio },
                        color = if (pct == 100) PositiveGreen else primaryStyle.glow,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    // Energy Curve via Vico 3.4.0
                    val hasEnergyData = analytics.energyCurve.any { it.count > 0 }
                    if (hasEnergyData) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Courbe d'énergie",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = HextechGoldLight
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        VicoLabeledBarChart(
                            labels = analytics.energyCurve.map { it.label },
                            values = analytics.energyCurve.map { it.count.toDouble() },
                            barColor = primaryStyle.primary,
                            isIntegerY = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        )
                    }

                    // Domains
                    if (analytics.domainCounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Domaines",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            analytics.domainCounts.forEach { entry ->
                                DomainPillBadge(domain = entry.label, count = entry.count)
                            }
                        }
                    }

                    // Types
                    if (analytics.typeCounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Types de cartes",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            analytics.typeCounts.forEach { entry ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${entry.label} : ${entry.count}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Informational Riftbound Constructed Guidelines
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Repères format Construit Riftbound (indicatif)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val g = analytics.guidelines
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GuidelineChip(
                            label = "Main ${g.mainDeckCount}/${RiftboundDeckGuidelines.RECOMMENDED_MAIN_MIN}+",
                            met = g.mainDeckCount >= RiftboundDeckGuidelines.RECOMMENDED_MAIN_MIN
                        )
                        GuidelineChip(
                            label = "Runes ${g.runeCount}/${RiftboundDeckGuidelines.RECOMMENDED_RUNES}",
                            met = g.runeCount == RiftboundDeckGuidelines.RECOMMENDED_RUNES
                        )
                        GuidelineChip(
                            label = "Battlefields ${g.battlefieldCount}/${RiftboundDeckGuidelines.RECOMMENDED_BATTLEFIELDS}",
                            met = g.battlefieldCount == RiftboundDeckGuidelines.RECOMMENDED_BATTLEFIELDS
                        )
                        GuidelineChip(
                            label = "Legend ${g.legendCount}/${RiftboundDeckGuidelines.RECOMMENDED_LEGENDS}",
                            met = g.legendCount == RiftboundDeckGuidelines.RECOMMENDED_LEGENDS
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidelineChip(label: String, met: Boolean) {
    Surface(
        color = if (met) PositiveGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (met) PositiveGreen.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = if (met) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (met) PositiveGreen else TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Collapsible Collection Analytics section embedded inside PortfolioSummaryCard:
 * Vico 3.4.0 value breakdown by Set or by Domain + clickable Top 5 most valuable cards.
 */
@Composable
fun CollectionAnalyticsSection(
    analytics: CollectionAnalytics,
    currency: CurrencyPreference,
    onCardClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (analytics.valueBySet.isEmpty() && analytics.valueByDomain.isEmpty() && analytics.topValuableCards.isEmpty()) {
        return
    }

    var expanded by rememberSaveable { mutableStateOf(false) }
    var groupByDomain by rememberSaveable { mutableStateOf(false) }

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
                    tint = RunicTeal,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Répartition & Top 5 cartes",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = HextechGoldLight
                )
            }
            Text(
                text = if (expanded) "Masquer" else "Analyser",
                style = MaterialTheme.typography.labelSmall,
                color = RunicTeal,
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !groupByDomain,
                        onClick = { groupByDomain = false },
                        label = { Text("Par Set") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HextechGold.copy(alpha = 0.22f),
                            selectedLabelColor = HextechGoldLight
                        )
                    )
                    FilterChip(
                        selected = groupByDomain,
                        onClick = { groupByDomain = true },
                        label = { Text("Par Domaine") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RunicTeal.copy(alpha = 0.22f),
                            selectedLabelColor = RunicTeal
                        )
                    )
                }

                val entries = if (groupByDomain) analytics.valueByDomain else analytics.valueBySet
                if (entries.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    VicoLabeledBarChart(
                        labels = entries.map { it.label },
                        values = entries.map { it.value },
                        barColor = if (groupByDomain) RunicTeal else HextechGold,
                        isIntegerY = false,
                        currencySymbol = currency.symbol,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                    )
                }

                if (analytics.topValuableCards.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Top ${analytics.topValuableCards.size} cartes les plus cotées",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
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
                color = HextechGoldLight,
                modifier = Modifier.width(22.dp)
            )
            AsyncImage(
                model = item.card.imageUrl,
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
                    color = TextSecondary
                )
            }
            Text(
                text = unitFormatted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = PositiveGreen
            )
        }
    }
}

@Composable
private fun VicoLabeledBarChart(
    labels: List<String>,
    values: List<Double>,
    barColor: Color,
    isIntegerY: Boolean,
    modifier: Modifier = Modifier,
    currencySymbol: String = ""
) {
    if (labels.isEmpty() || values.isEmpty()) return

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(labels, values) {
        modelProducer.runTransaction {
            columnModel {
                series(values)
            }
        }
    }

    val bottomFormatter = remember(labels) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt()
            labels.getOrElse(idx) { "" }.take(7)
        }
    }
    val startFormatter = remember(isIntegerY, currencySymbol) {
        CartesianValueFormatter { _, value, _ ->
            if (isIntegerY) {
                value.roundToInt().toString()
            } else {
                val rounded = value.roundToInt()
                if (currencySymbol.isNotEmpty()) "$rounded$currencySymbol" else rounded.toString()
            }
        }
    }

    val vicoTheme = rememberM3VicoTheme()
    ProvideVicoTheme(vicoTheme) {
        val columnComponent = rememberLineComponent(
            fill = Fill(barColor),
            thickness = 16.dp
        )
        val axisLabel = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
        val verticalItemPlacer = remember(isIntegerY, values) {
            if (isIntegerY) {
                val maxV = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                val step = when {
                    maxV <= 5.0 -> 1.0
                    maxV <= 12.0 -> 2.0
                    else -> (maxV / 5.0).roundToInt().coerceAtLeast(1).toDouble()
                }
                VerticalAxis.ItemPlacer.step({ step })
            } else {
                VerticalAxis.ItemPlacer.count({ 4 })
            }
        }
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(columnComponent)
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = startFormatter,
                    itemPlacer = verticalItemPlacer
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = bottomFormatter
                )
            ),
            modelProducer = modelProducer,
            modifier = modifier
        )
    }
}
