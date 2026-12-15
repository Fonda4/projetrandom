package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.PriceHistoryPoint
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.ui.components.VicoPriceHistoryLineChart
import com.riftbound.vault.ui.components.formatDayEpoch
import com.riftbound.vault.ui.components.friendlyPriceSourceLabel
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.regionChrome

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResalePriceRow(
    price: ResalePrice,
    displayCurrency: CurrencyPreference,
    eurPerUsdRate: Double
) {
    fun fmt(raw: Double?): String {
        if (raw == null) return "—"
        val (converted, wasConverted) = PriceValuationCalculator.convertAmount(
            amount = raw,
            fromCurrency = price.currency,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
        return (if (wasConverted) "~" else "") + displayCurrency.format(converted)
    }

    val posColor = MaterialTheme.regionChrome.positiveAccent
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        border = if (price.isIlliquid) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Finition ${price.printing.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (price.printing == CardPrinting.FOIL) FoilPurple else MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = friendlyPriceSourceLabel(price.source),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (price.isIlliquid) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "⚠ Faible stock",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Marché : ${fmt(price.marketPrice)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = posColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("Min : ${fmt(price.lowPrice)}", style = MaterialTheme.typography.labelSmall)
                price.directLowPrice?.let {
                    Text("Direct : ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text("Médian : ${fmt(price.midPrice)}", style = MaterialTheme.typography.labelSmall)
                Text("Max : ${fmt(price.highPrice)}", style = MaterialTheme.typography.labelSmall)
            }
            val hasLiquidity = price.lowestWithShipping != null ||
                price.listingsCount != null ||
                price.lastSalePrice != null
            if (hasLiquidity) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    price.lowestWithShipping?.let { shipped ->
                        Text(
                            text = "Livré dès : ${fmt(shipped)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    price.listingsCount?.let { count ->
                        Text(
                            text = if (count <= 1) "$count annonce" else "$count annonces",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    price.lastSalePrice?.let { sale ->
                        val dateSuffix = price.lastSaleDate?.take(10)?.let { " ($it)" } ?: ""
                        Text(
                            text = "Dernière vente : ${fmt(sale)}$dateSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PriceHistoryCard(
    history: List<PriceHistoryPoint>,
    preferredPrinting: CardPrinting,
    displayCurrency: CurrencyPreference,
    eurPerUsdRate: Double,
    modifier: Modifier = Modifier
) {
    if (history.size < 2) return
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }

    val filtered = remember(history, preferredPrinting, rangeDays, displayCurrency, eurPerUsdRate) {
        val exactPrinting = history.filter { it.printing == preferredPrinting }
        val pool = if (exactPrinting.size >= 2) exactPrinting else history
        val maxDay = pool.maxOfOrNull { it.dayEpoch } ?: 0L
        val minDay = maxDay - rangeDays
        pool
            .filter { it.dayEpoch >= minDay }
            .sortedBy { it.dayEpoch }
            .mapNotNull { pt ->
                val raw = pt.marketPrice ?: pt.lowPrice ?: return@mapNotNull null
                val (converted, _) = PriceValuationCalculator.convertAmount(
                    amount = raw,
                    fromCurrency = pt.currency,
                    targetCurrency = displayCurrency,
                    eurPerUsdRate = eurPerUsdRate
                )
                formatDayEpoch(pt.dayEpoch) to converted
            }
    }

    if (filtered.size < 2) return

    val posColor = MaterialTheme.regionChrome.positiveAccent
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HISTORIQUE DES PRIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.semantics { heading() }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7 to "7j", 30 to "30j", 90 to "90j").forEach { (days, label) ->
                        FilterChip(
                            selected = rangeDays == days,
                            onClick = { rangeDays = days },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            VicoPriceHistoryLineChart(
                labels = filtered.map { it.first },
                values = filtered.map { it.second },
                lineColor = posColor,
                currencySymbol = displayCurrency.symbol,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            )
        }
    }
}
