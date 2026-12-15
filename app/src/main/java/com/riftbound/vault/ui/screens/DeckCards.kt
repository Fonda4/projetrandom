package com.riftbound.vault.ui.screens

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.ui.components.CardArtworkImage
import com.riftbound.vault.ui.components.RegionCrestBadge
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.rememberCardImageRequest
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.regionChrome
import kotlin.math.roundToInt

@Composable
internal fun GeneralDeckCard(
    stats: DeckWithStats,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val secondary = MaterialTheme.colorScheme.secondary
    val primary = MaterialTheme.colorScheme.primary
    val bgBrush = remember(surface, surfaceVariant) {
        ArcaneDomainPalette.deckCardBackgroundBrush(
            dominantDomains = emptyList(),
            isGeneral = true,
            surfaceFallback = surface,
            generalTop = surfaceVariant,
            generalMid = surface
        )
    }
    val borderBrush = remember(primary, secondary) {
        ArcaneDomainPalette.deckCardBorderBrush(
            dominantDomains = emptyList(),
            isGeneral = true,
            primaryFallback = primary,
            secondaryFallback = secondary
        )
    }
    val completion = if (stats.totalCardsCount > 0) {
        (stats.ownedUniqueCount.toFloat() / stats.totalCardsCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.5.dp, borderBrush),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = secondary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.55f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_all_inclusive),
                            contentDescription = null,
                            tint = secondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stats.deck.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatCardCount(stats.totalCardsCount)} au total • ${stats.ownedUniqueCount} possédées",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = secondary
                )
            }
            if (stats.totalCardsCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { completion },
                    color = secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
internal fun SpecializedDeckCard(
    stats: DeckWithStats,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val prefix = if (stats.hasConvertedPrices) "~" else ""
    val dominantDomains = remember(stats.analytics, stats.cards) {
        stats.analytics?.dominantDomains ?: DeckAnalyticsCalculator.computeDominantDomains(stats.cards)
    }
    val primaryStyle = remember(dominantDomains) {
        ArcaneDomainPalette.forDomains(dominantDomains)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val borderBrush = remember(dominantDomains, primaryColor, secondaryColor) {
        ArcaneDomainPalette.deckCardBorderBrush(
            dominantDomains = dominantDomains,
            isGeneral = false,
            primaryFallback = primaryColor,
            secondaryFallback = secondaryColor
        )
    }
    val regionInfo = remember(stats.dominantRegion) {
        stats.dominantRegion?.let { RuneterraRegionCatalog.findByKey(it) }
    }
    val previewCards = remember(stats.cards) {
        stats.cards
            .sortedByDescending { item ->
                when (item.card.normalizedCardType) {
                    "Legend" -> 3
                    "Champion" -> 2
                    else -> 1
                }
            }
            .take(3)
    }
    val ownedNeeded = stats.ownedNeededUnits
    val completion = if (stats.totalCardsCount > 0) {
        (ownedNeeded.toFloat() / stats.totalCardsCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.4.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Illustrated Cover Banner (Legend / Champion) + Dominant Region Badge
            if (stats.coverCard != null || regionInfo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(Color(0xFF0A1020))
                ) {
                    val coverUrl = stats.coverCard?.imageUrl
                    if (!coverUrl.isNullOrBlank()) {
                        val coverRequest = rememberCardImageRequest(
                            rawUrl = coverUrl,
                            tier = ImageQualityTier.THUMBNAIL
                        )
                        AsyncImage(
                            model = coverRequest,
                            contentDescription = "Couverture du deck : ${stats.coverCard.name}",
                            contentScale = ContentScale.Crop,
                            alpha = 0.55f,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xCC080D1B), Color(0x66080D1B))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stats.coverCard?.name?.let { "Leader : $it" } ?: "Identité régionale",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF8FAFC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (regionInfo != null) {
                            Surface(
                                color = Color(0xCC0D162C),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    RegionCrestBadge(
                                        crestUrl = regionInfo.crestUrl,
                                        tint = Color(0xFFF8FAFC),
                                        size = 13.dp
                                    )
                                    Text(
                                        text = regionInfo.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF8FAFC)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (previewCards.isNotEmpty()) {
                    DeckMiniCardFan(cards = previewCards)
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stats.deck.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = if (stats.deck.deckFormat == DeckFormat.CONSTRUCTED) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stats.deck.deckFormat.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (stats.deck.deckFormat == DeckFormat.CONSTRUCTED) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (stats.deck.description.isNotBlank()) {
                        Text(
                            text = stats.deck.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (dominantDomains.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            dominantDomains.forEach { d -> DomainPillBadge(domain = d) }
                        }
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Modifier ${stats.deck.name}",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_outline),
                        contentDescription = "Supprimer ${stats.deck.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pct = (completion * 100f).roundToInt()
                Text(
                    text = "${formatCardCount(stats.totalCardsCount)} • $ownedNeeded possédées ($pct%)",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "$prefix${stats.displayCurrency.format(stats.estimatedTotalValue)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PositiveGreen
                )
            }

            if (stats.totalCardsCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { completion },
                    color = if (ownedNeeded >= stats.totalCardsCount) PositiveGreen else primaryStyle.glow,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            if (stats.missingEstimatedCost > 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reste à acquérir : $prefix${stats.displayCurrency.format(stats.missingEstimatedCost)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (stats.deck.deckFormat == DeckFormat.SINGLETON && stats.deck.uniqueByCardName) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Strict : 1 seul exemplaire par nom de carte (tous arts confondus)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        }
    }
}

@Composable
private fun DeckMiniCardFan(cards: List<CardWithCollection>) {
    val angles = listOf(-9f, 0f, 9f)
    val xOffsets = listOf(0.dp, 12.dp, 24.dp)
    Box(
        modifier = Modifier
            .width(64.dp)
            .height(58.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        cards.forEachIndexed { idx, item ->
            CardArtworkImage(
                card = item.card,
                contentDescription = null,
                clipShape = RoundedCornerShape(6.dp),
                compactPlaceholder = true,
                modifier = Modifier
                    .offset(x = xOffsets.getOrElse(idx) { 0.dp })
                    .size(width = 36.dp, height = 50.dp)
                    .graphicsLayer {
                        rotationZ = angles.getOrElse(idx) { 0f }
                    }
                    .clip(RoundedCornerShape(6.dp))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    initialUniqueByName: Boolean,
    initialFormat: DeckFormat,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, uniqueByCardName: Boolean, deckFormat: DeckFormat) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    var uniqueByName by remember { mutableStateOf(initialUniqueByName) }
    var deckFormat by remember { mutableStateOf(initialFormat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Nom du deck (ex. Vi Aggro)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text("Description (optionnelle)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Format du deck", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = deckFormat == fmt,
                            onClick = { deckFormat = fmt },
                            label = { Text(fmt.shortLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                Text(
                    text = deckFormat.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (deckFormat == DeckFormat.SINGLETON) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Bloquer aussi les arts alternatifs du même nom",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Par défaut, chaque carte unique ne peut être ajoutée qu'une fois.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uniqueByName,
                            onCheckedChange = { uniqueByName = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, description, uniqueByName, deckFormat) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
