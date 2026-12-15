package com.riftbound.vault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.ChampionShowcaseItem
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.RegionShowcaseItem
import com.riftbound.vault.domain.model.RiftCard

/**
 * Compact collapsible "Explorer par : Régions | Champions" browser strip for CatalogScreen.
 * Shows at most 1 horizontal illustrated row at a time to keep the card grid spacious.
 */
@Composable
fun RegionAndChampionBrowser(
    regionShowcases: List<RegionShowcaseItem>,
    championShowcases: List<ChampionShowcaseItem>,
    selectedRegions: Set<String>,
    selectedChampion: String?,
    onToggleRegion: (String) -> Unit,
    onSelectChampion: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (regionShowcases.isEmpty() && championShowcases.isEmpty()) return

    var expanded by rememberSaveable { mutableStateOf(false) }
    var activeMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Régions, 1 = Champions
    val haptics = LocalHapticFeedback.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Explorer :",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (regionShowcases.isNotEmpty()) {
                val isRegionsOpen = expanded && activeMode == 0
                FilterChip(
                    selected = isRegionsOpen || selectedRegions.isNotEmpty(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isRegionsOpen) {
                            expanded = false
                        } else {
                            activeMode = 0
                            expanded = true
                        }
                    },
                    label = {
                        Text(
                            if (selectedRegions.isNotEmpty()) {
                                "Régions (${selectedRegions.size})"
                            } else {
                                "Régions (${regionShowcases.size})"
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
            if (championShowcases.isNotEmpty()) {
                val isChampsOpen = expanded && activeMode == 1
                FilterChip(
                    selected = isChampsOpen || !selectedChampion.isNullOrBlank(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isChampsOpen) {
                            expanded = false
                        } else {
                            activeMode = 1
                            expanded = true
                        }
                    },
                    label = {
                        Text(
                            selectedChampion?.takeIf { it.isNotBlank() } ?: "Champions"
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            if (activeMode == 0 && regionShowcases.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = regionShowcases,
                        key = { it.region.key }
                    ) { item ->
                        val isSelected = selectedRegions.any { it.equals(item.region.key, ignoreCase = true) }
                        RegionShowcaseChipCard(
                            item = item,
                            selected = isSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRegion(item.region.key)
                            }
                        )
                    }
                }
            } else if (activeMode == 1 && championShowcases.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = championShowcases,
                        key = { it.name }
                    ) { item ->
                        val isSelected = selectedChampion.equals(item.name, ignoreCase = true)
                        ChampionShowcaseChip(
                            item = item,
                            selected = isSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectChampion(if (isSelected) null else item.name)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionShowcaseChipCard(
    item: RegionShowcaseItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = shape,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(136.dp)
            .height(76.dp)
            .clip(shape)
            .semantics {
                contentDescription = "Filtrer par région ${item.region.displayName}, ${item.cardCount} cartes"
            }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val rep = item.representativeCard
            if (rep != null && rep.imageUrl.isNotBlank()) {
                val repRequest = rememberCardImageRequest(
                    rawUrl = rep.imageUrl,
                    tier = ImageQualityTier.THUMBNAIL
                )
                AsyncImage(
                    model = repRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x66080E1A),
                                Color(0xE0080E1A)
                            )
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                RegionCrestBadge(
                    crestUrl = item.region.crestUrl,
                    tint = Color(0xFFF1F5F9),
                    size = 22.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.region.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF1F5F9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.cardCount} cartes",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ChampionShowcaseChip(
    item: ChampionShowcaseItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = shape,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
        ) {
            CardArtworkImage(
                card = item.representativeCard,
                contentDescription = null,
                clipShape = CircleShape,
                compactPlaceholder = true,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
            )
            Column {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${item.cardCount} cartes",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Illustrated empty / initial-sync state displaying a random catalog card with its flavor text,
 * or the Riftbound Vault emblem if the catalog has not been populated yet.
 */
@Composable
fun IllustratedEmptyOrSyncState(
    spotlightCard: RiftCard?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            if (spotlightCard != null && spotlightCard.imageUrl.isNotBlank()) {
                CardArtworkImage(
                    card = spotlightCard,
                    contentDescription = "Aperçu aléatoire : ${spotlightCard.name}",
                    clipShape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .width(112.dp)
                        .aspectRatio(0.716f)
                        .clip(RoundedCornerShape(14.dp))
                )
                val flavor = spotlightCard.flavorText?.takeIf { it.isNotBlank() }
                if (flavor != null) {
                    Text(
                        text = "« $flavor » — ${spotlightCard.name}",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_brand_emblem),
                    contentDescription = null,
                    modifier = Modifier.size(72.dp)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
