package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CatalogFilterState
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.OwnershipFilter
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DangerRed
import com.riftbound.vault.ui.theme.regionChrome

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
    resultCount: Int? = null,
    onScanCard: (() -> Unit)? = null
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
                        text = "Nom, n°, artiste, règle...",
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
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.weight(1f)
            )

            if (onScanCard != null) {
                IconButton(onClick = onScanCard) {
                    Icon(
                        painter = painterResource(R.drawable.ic_photo_camera),
                        contentDescription = "Scanner une carte",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Filter Studio button with live active badge count
            Box {
                Surface(
                    color = if (activeCount > 0)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (activeCount > 0) 1.4.dp else 1.dp,
                        color = if (activeCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showFilterSheet = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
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
                            tint = if (activeCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (activeCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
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
                            color = MaterialTheme.colorScheme.onPrimary,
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
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
                                stateDescription = "Tri actif : ${filter.sortOption.label}"
                            }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sort),
                            contentDescription = "Trier la liste",
                            tint = MaterialTheme.colorScheme.primary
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
                                    color = if (option == filter.sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFilterChange { it.clearCriteria(keepSearchQuery = false) }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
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

            // Quick Favorites ❤️ toggle chip
            Surface(
                color = if (filter.onlyFavorites) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    width = if (filter.onlyFavorites) 1.5.dp else 1.dp,
                    color = if (filter.onlyFavorites) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .toggleable(
                        value = filter.onlyFavorites,
                        role = Role.Checkbox,
                        onValueChange = { next ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFilterChange { it.copy(onlyFavorites = next) }
                        }
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (filter.onlyFavorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (filter.onlyFavorites) MaterialTheme.colorScheme.error else DangerRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Favoris",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (filter.onlyFavorites) FontWeight.Bold else FontWeight.Medium,
                        color = if (filter.onlyFavorites) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            domains.forEach { domain ->
                val isSelected = filter.selectedDomains.any { it.equals(domain, ignoreCase = true) }
                val style = ArcaneDomainPalette.forDomain(domain)
                Surface(
                    color = if (isSelected) style.surfaceTop else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) style.glow else style.primary.copy(alpha = 0.42f)
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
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
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showFilterSheet = true
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = "Sets, Types, Stats…",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Active non-domain filter pills strip (1-tap removable)
        val hasSecondaryPills = filter.selectedSetIds.isNotEmpty() ||
            filter.selectedCardTypes.isNotEmpty() ||
            filter.selectedEnergies.isNotEmpty() ||
            filter.selectedPowers.isNotEmpty() ||
            filter.minMight != null ||
            filter.maxMight != null ||
            filter.selectedKeywords.isNotEmpty() ||
            filter.selectedRegions.isNotEmpty() ||
            !filter.selectedChampion.isNullOrBlank() ||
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
                filter.selectedRegions.sorted().forEach { regionKey ->
                    val label = RuneterraRegionCatalog.findByKey(regionKey)?.displayName ?: regionKey
                    RemovableFilterPill(
                        label = "Région : $label",
                        accent = MaterialTheme.colorScheme.secondary,
                        onRemove = { onFilterChange { it.toggleRegion(regionKey) } }
                    )
                }
                filter.selectedChampion?.takeIf { it.isNotBlank() }?.let { champ ->
                    RemovableFilterPill(
                        label = "Champion : $champ",
                        accent = MaterialTheme.colorScheme.primary,
                        onRemove = { onFilterChange { it.withChampion(null) } }
                    )
                }
                filter.selectedSetIds.sorted().forEach { setId ->
                    RemovableFilterPill(
                        label = "Set : $setId",
                        accent = MaterialTheme.colorScheme.primary,
                        onRemove = { onFilterChange { it.toggleSet(setId) } }
                    )
                }
                filter.selectedCardTypes.sorted().forEach { type ->
                    RemovableFilterPill(
                        label = type,
                        accent = MaterialTheme.colorScheme.secondary,
                        onRemove = { onFilterChange { it.toggleCardType(type) } }
                    )
                }
                filter.selectedEnergies.sorted().forEach { energy ->
                    val label = if (energy == 7) "Énergie 7+" else "Énergie $energy"
                    RemovableFilterPill(
                        label = label,
                        accent = MaterialTheme.colorScheme.primary,
                        onRemove = { onFilterChange { it.toggleEnergy(energy) } }
                    )
                }
                filter.selectedPowers.sorted().forEach { power ->
                    val label = if (power == 3) "Power 3+" else "Power $power"
                    RemovableFilterPill(
                        label = label,
                        accent = MaterialTheme.colorScheme.secondary,
                        onRemove = { onFilterChange { it.togglePower(power) } }
                    )
                }
                if (filter.minMight != null || filter.maxMight != null) {
                    val label = when {
                        filter.minMight != null && filter.maxMight != null -> "Might ${filter.minMight}–${filter.maxMight}"
                        filter.minMight != null -> "Might ${filter.minMight}+"
                        else -> "Might ≤ ${filter.maxMight}"
                    }
                    RemovableFilterPill(
                        label = label,
                        accent = MaterialTheme.colorScheme.primary,
                        onRemove = { onFilterChange { it.withMightBounds(null, null) } }
                    )
                }
                filter.selectedKeywords.sorted().forEach { kw ->
                    RemovableFilterPill(
                        label = kw,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onRemove = { onFilterChange { it.toggleKeyword(kw) } }
                    )
                }
                filter.selectedRarities.sorted().forEach { rarity ->
                    RemovableFilterPill(
                        label = rarity,
                        accent = MaterialTheme.colorScheme.primary,
                        onRemove = { onFilterChange { it.toggleRarity(rarity) } }
                    )
                }
                if (filter.onlyFoilOrSpecial) {
                    RemovableFilterPill(
                        label = "Foil / Alt / Sig",
                        accent = MaterialTheme.colorScheme.tertiary,
                        onRemove = { onFilterChange { it.copy(onlyFoilOrSpecial = false) } }
                    )
                }
                if (filter.onlyPriced) {
                    RemovableFilterPill(
                        label = "Cotées",
                        accent = MaterialTheme.regionChrome.positiveAccent,
                        onRemove = { onFilterChange { it.copy(onlyPriced = false) } }
                    )
                }
                if (filter.ownershipFilter != OwnershipFilter.ALL) {
                    RemovableFilterPill(
                        label = filter.ownershipFilter.label,
                        accent = MaterialTheme.colorScheme.secondary,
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
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = "Retirer le filtre $label"
            }
            .clickable(role = Role.Button, onClick = onRemove)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(start = 11.dp, end = 9.dp, top = 7.dp, bottom = 7.dp)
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
