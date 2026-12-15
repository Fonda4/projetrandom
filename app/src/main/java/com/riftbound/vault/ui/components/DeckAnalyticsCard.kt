package com.riftbound.vault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.DeckAnalytics
import com.riftbound.vault.domain.model.RiftboundDeckGuidelines
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.regionChrome
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Collapsible Deck Analytics panel using Vico 3.4.0 for the energy curve,
 * plus completion bar, Power pip load, Domain/Type breakdown, and informational
 * Riftbound deck guidelines (never a rules-enforcement engine).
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
                        val subtitle = buildString {
                            analytics.averageEnergy?.let {
                                append("Énergie moy. ").append(String.format(Locale.US, "%.1f", it))
                            } ?: append("Courbe & composition Riftbound")
                            if (analytics.totalPowerPips > 0) {
                                append(" • ⚡ ").append(analytics.totalPowerPips).append(" Power")
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = primaryStyle.surfaceTop,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.8.dp, primaryStyle.glow.copy(alpha = 0.45f))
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
                    val pct = (analytics.completionRatio * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Possession : $ownedCount / $totalCount ex. ($pct %)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (missingCostFormatted != null) {
                            Text(
                                text = "Manquant : $missingCostFormatted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { analytics.completionRatio },
                        color = if (pct == 100) MaterialTheme.regionChrome.positiveAccent else primaryStyle.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    val hasEnergyData = analytics.energyCurve.any { it.count > 0 }
                    if (hasEnergyData) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Courbe d'énergie",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        VicoLabeledBarChart(
                            labels = analytics.energyCurve.map { it.label },
                            values = analytics.energyCurve.map { it.count.toDouble() },
                            barColor = primaryStyle.primary,
                            isIntegerY = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        )
                    }

                    if (analytics.domainCounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Domaines",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

                    if (analytics.typeCounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Types de cartes",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Repères format Construit Riftbound (indicatif)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        if (g.sideDeckCount > 0) {
                            GuidelineChip(
                                label = "Side ${g.sideDeckCount}/8",
                                met = g.sideDeckCount <= 8
                            )
                        }
                    }

                    if (analytics.informationalWarnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                analytics.informationalWarnings.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
private fun GuidelineChip(label: String, met: Boolean) {
    val pos = MaterialTheme.regionChrome.positiveAccent
    Surface(
        color = if (met) pos.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (met) pos.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = if (met) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (met) pos else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
