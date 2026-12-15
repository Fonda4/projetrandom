package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardMarketValuation
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CatalogFilterState
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.OwnershipFilter
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.HextechSurfaceVariant
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.viewmodel.SyncStatusState
import com.valentinilk.shimmer.shimmer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatValuation(
    valuation: CardMarketValuation,
    currency: CurrencyPreference,
    useTotalForOwned: Boolean = false
): String {
    val value = if (useTotalForOwned) {
        valuation.totalValueInDisplayCurrency
    } else {
        valuation.unitPriceInDisplayCurrency
    } ?: return "Prix N/D"
    val prefix = if (valuation.isConvertedFromUsd) "~" else ""
    return "$prefix${currency.format(value)}"
}

fun formatTimestamp(timestampMs: Long?, locale: Locale = Locale.getDefault()): String {
    if (timestampMs == null || timestampMs <= 0L) return "Jamais"
    return runCatching {
        Instant.ofEpochMilli(timestampMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM HH:mm", locale))
    }.getOrDefault("Jamais")
}

fun friendlyPriceSourceLabel(source: String): String = when {
    source.startsWith("CDP", ignoreCase = true) -> "TCGplayer (Live)"
    source.contains("PROXY", ignoreCase = true) -> "Source personnalisée"
    source.startsWith("TCGCSV", ignoreCase = true) -> "TCGplayer (Quotidien)"
    else -> source.replace('_', ' ')
}

fun formatCardCount(count: Int): String = if (count <= 1) "$count carte" else "$count cartes"

@Composable
fun SyncStatusBanner(
    syncState: SyncStatusState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (syncState.isSyncingCatalog || syncState.isSyncingPrices || syncState.isPrefetchingImages) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    val label = when {
                        syncState.isSyncingCatalog ->
                            "Synchronisation du catalogue ${syncState.catalogProgressText?.let { "($it)" }.orEmpty()}..."
                        syncState.isSyncingPrices ->
                            "Actualisation des prix de revente..."
                        else ->
                            "Téléchargement hors-ligne ${syncState.imagePrefetchProgress.orEmpty()}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = HextechGold
                    )
                }
            }
        }

        val errorMsg = syncState.errorMessage
        if (errorMsg != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fermer le message d'erreur",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchAndFilterHeader(
    filter: CatalogFilterState,
    sets: List<RiftSet>,
    domains: List<String>,
    rarities: List<String>,
    onFilterChange: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    modifier: Modifier = Modifier,
    cardTypes: List<String> = CardFilterEngine.CANONICAL_CARD_TYPES,
    showOwnershipFilter: Boolean = false,
    resultCount: Int? = null
) {
    val haptics = LocalHapticFeedback.current
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val activeCount = remember(filter) { CardFilterEngine.activeFilterCount(filter) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = { q -> onFilterChange { it.copy(searchQuery = q) } },
                placeholder = {
                    Text(
                        text = "Nom, n°, règle, tag...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onFilterChange { it.copy(searchQuery = "") } }) {
                            Icon(Icons.Default.Close, contentDescription = "Effacer la recherche")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = HextechGoldLight
                ),
                modifier = Modifier.weight(1f)
            )

            // Filter Studio button with live active badge count
            Box {
                Surface(
                    color = if (activeCount > 0)
                        HextechGold.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (activeCount > 0) 1.4.dp else 1.dp,
                        color = if (activeCount > 0) HextechGoldLight else MaterialTheme.colorScheme.outline
                    )
                ) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showFilterSheet = true
                        },
                        modifier = Modifier.semantics {
                            stateDescription = if (activeCount > 0) {
                                "$activeCount filtres actifs"
                            } else {
                                "Aucun filtre actif"
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_filter_list),
                            contentDescription = "Filtres avancés",
                            tint = if (activeCount > 0) HextechGoldLight else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (activeCount > 0) {
                    Surface(
                        color = HextechGold,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .clearAndSetSemantics {}
                    ) {
                        Text(
                            text = "$activeCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1200),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Box {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSortMenu = true
                        },
                        modifier = Modifier.semantics {
                            stateDescription = "Tri actif : ${filter.sortOption.label}"
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sort),
                            contentDescription = "Trier la liste",
                            tint = HextechGoldLight
                        )
                    }
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    CollectionSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (option == filter.sortOption) "✓ ${option.label}" else option.label,
                                    fontWeight = if (option == filter.sortOption) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == filter.sortOption) HextechGoldLight else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterChange { it.copy(sortOption = option) }
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick 1-tap Domain bar + quick Sets/Sheet shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeCount > 0 || filter.searchQuery.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFilterChange { it.clearCriteria(keepSearchQuery = false) }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Effacer (${activeCount + if (filter.searchQuery.isNotEmpty()) 1 else 0})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            domains.forEach { domain ->
                val isSelected = filter.selectedDomains.any { it.equals(domain, ignoreCase = true) }
                val style = ArcaneDomainPalette.forDomain(domain)
                Surface(
                    color = if (isSelected) style.primary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) style.glow else style.primary.copy(alpha = 0.38f)
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .toggleable(
                            value = isSelected,
                            role = Role.Checkbox,
                            onValueChange = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterChange { it.toggleDomain(domain) }
                            }
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            color = if (isSelected) style.glow else style.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(7.dp)
                        ) {}
                        Text(
                            text = domain,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) style.glow else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, HextechGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showFilterSheet = true
                    }
            ) {
                Text(
                    text = "Sets, Types, Énergie…",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = HextechGoldLight,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }

        // Active non-domain filter pills strip (1-tap removable)
        val hasSecondaryPills = filter.selectedSetIds.isNotEmpty() ||
            filter.selectedCardTypes.isNotEmpty() ||
            filter.selectedEnergies.isNotEmpty() ||
            filter.selectedRarities.isNotEmpty() ||
            filter.onlyFoilOrSpecial ||
            filter.onlyPriced ||
            filter.ownershipFilter != OwnershipFilter.ALL

        if (hasSecondaryPills) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                filter.selectedSetIds.sorted().forEach { setId ->
                    RemovableFilterPill(
                        label = "Set : $setId",
                        accent = HextechGoldLight,
                        onRemove = { onFilterChange { it.toggleSet(setId) } }
                    )
                }
                filter.selectedCardTypes.sorted().forEach { type ->
                    RemovableFilterPill(
                        label = type,
                        accent = RunicTeal,
                        onRemove = { onFilterChange { it.toggleCardType(type) } }
                    )
                }
                filter.selectedEnergies.sorted().forEach { energy ->
                    val label = if (energy == 7) "Énergie 7+" else "Énergie $energy"
                    RemovableFilterPill(
                        label = label,
                        accent = HextechGoldLight,
                        onRemove = { onFilterChange { it.toggleEnergy(energy) } }
                    )
                }
                filter.selectedRarities.sorted().forEach { rarity ->
                    RemovableFilterPill(
                        label = rarity,
                        accent = HextechGold,
                        onRemove = { onFilterChange { it.toggleRarity(rarity) } }
                    )
                }
                if (filter.onlyFoilOrSpecial) {
                    RemovableFilterPill(
                        label = "Foil / Alt / Sig",
                        accent = FoilPurple,
                        onRemove = { onFilterChange { it.copy(onlyFoilOrSpecial = false) } }
                    )
                }
                if (filter.onlyPriced) {
                    RemovableFilterPill(
                        label = "Cotées",
                        accent = PositiveGreen,
                        onRemove = { onFilterChange { it.copy(onlyPriced = false) } }
                    )
                }
                if (filter.ownershipFilter != OwnershipFilter.ALL) {
                    RemovableFilterPill(
                        label = filter.ownershipFilter.label,
                        accent = RunicTeal,
                        onRemove = { onFilterChange { it.copy(ownershipFilter = OwnershipFilter.ALL) } }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        CardFilterBottomSheet(
            filter = filter,
            sets = sets,
            domains = domains,
            rarities = rarities,
            cardTypes = cardTypes,
            showOwnershipFilter = showOwnershipFilter,
            resultCount = resultCount,
            onFilterChange = onFilterChange,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun RemovableFilterPill(
    label: String,
    accent: Color,
    onRemove: () -> Unit
) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(999.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = "Retirer le filtre $label"
            }
            .clickable(role = Role.Button, onClick = onRemove)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(start = 11.dp, end = 9.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

enum class CardBrowserMode {
    GRID_DETAILED,
    GRID_COMPACT,
    CAROUSEL_3D
}

@Composable
fun ViewModeAndDensityBar(
    mode: CardBrowserMode,
    allowCarousel: Boolean,
    countLabel: String,
    onModeChange: (CardBrowserMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeToggleIconButton(
                    iconRes = R.drawable.ic_catalog_grid,
                    label = "Grille détaillée (2 colonnes)",
                    selected = mode == CardBrowserMode.GRID_DETAILED,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(CardBrowserMode.GRID_DETAILED)
                    }
                )
                ModeToggleIconButton(
                    iconRes = R.drawable.ic_grid_compact,
                    label = "Grille compacte (3 colonnes)",
                    selected = mode == CardBrowserMode.GRID_COMPACT,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(CardBrowserMode.GRID_COMPACT)
                    }
                )
                if (allowCarousel) {
                    ModeToggleIconButton(
                        iconRes = R.drawable.ic_view_carousel,
                        label = "Vitrine Classeur 3D",
                        selected = mode == CardBrowserMode.CAROUSEL_3D,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onModeChange(CardBrowserMode.CAROUSEL_3D)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeToggleIconButton(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) HextechGold.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
        border = if (selected) BorderStroke(1.dp, HextechGoldLight.copy(alpha = 0.6f)) else null
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(34.dp)
                .semantics { stateDescription = if (selected) "Actif" else "Inactif" }
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (selected) HextechGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun RiftCardGridItem(
    item: CardWithCollection,
    showTotalOwnedPrice: Boolean,
    onCardClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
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
    val borderBrush = remember(card.id, card.domains, item.totalQuantity > 0, item.hasFoil) {
        ArcaneDomainPalette.cardBorderBrush(
            card = card,
            isOwned = item.totalQuantity > 0,
            hasFoil = item.hasFoil
        )
    }
    val topClipShape = remember { RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp) }
    var isImageLoading by remember(card.imageUrl) { mutableStateOf(true) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            width = if (item.totalQuantity > 0 || ArcaneDomainPalette.isPrismaticCard(card, item.hasFoil)) 1.6.dp else 1.1.dp,
            brush = borderBrush
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBackdrop)
            .clickable(onClick = onCardClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.716f)
                    .background(cardBackdrop)
                    .cardHeroSharedElement(card.id)
            ) {
                if (isImageLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmer()
                            .background(domainStyle.surfaceTop.copy(alpha = 0.85f))
                    )
                }

                AsyncImage(
                    model = card.imageUrl,
                    contentDescription = null,
                    contentScale = if (card.isLandscape) ContentScale.Fit else ContentScale.Crop,
                    onState = { state ->
                        isImageLoading = state is AsyncImagePainter.State.Loading
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .cardImageFraming(
                            imageUrl = card.imageUrl,
                            clipShape = topClipShape,
                            isLandscape = card.isLandscape
                        )
                )

                // Top-left special tag
                if (card.isSignature || card.isOvernumbered || card.isAlternateArt || item.hasFoil) {
                    val tagText = when {
                        card.isSignature -> "SIG"
                        card.isOvernumbered -> "OVR"
                        card.isAlternateArt -> "ALT"
                        else -> "FOIL"
                    }
                    Surface(
                        color = FoilPurple.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(if (compact) 4.dp else 6.dp)
                    ) {
                        Text(
                            text = tagText,
                            style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp) else MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 1.dp)
                        )
                    }
                } else if (card.isLandscape && !compact) {
                    Surface(
                        color = Color(0xD90A101F),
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

                // Top-right owned count badge
                if (item.totalQuantity > 0) {
                    Surface(
                        color = HextechGold,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (compact) 4.dp else 6.dp)
                    ) {
                        Text(
                            text = "x${item.totalQuantity}",
                            style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1200),
                            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp)
                        )
                    }
                }

                // Bottom-right price pill with WCAG AA contrast
                Surface(
                    color = Color(0xE60A101F),
                    shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
                    border = BorderStroke(0.75.dp, domainStyle.glow.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(if (compact) 4.dp else 6.dp)
                ) {
                    Text(
                        text = priceText,
                        style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (valuation.unitPriceInDisplayCurrency != null) PositiveGreen else Color(0xFFCBD5E1),
                        modifier = Modifier.padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 2.dp else 3.dp)
                    )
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.displayNumber,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = domainStyle.glow.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Surface(
                            color = domainStyle.primary.copy(alpha = 0.25f),
                            shape = CircleShape,
                            border = BorderStroke(0.8.dp, domainStyle.glow.copy(alpha = 0.65f)),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Ajouter 1 exemplaire de ${card.name}",
                                    tint = domainStyle.glow,
                                    modifier = Modifier.size(14.dp)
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.totalQuantity > 0) {
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDecrement()
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_remove),
                                        contentDescription = "Retirer 1 exemplaire de ${card.name}",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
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
