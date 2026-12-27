package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CatalogFilterState
import com.riftbound.vault.domain.model.OwnershipFilter
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.regionChrome
import kotlinx.coroutines.launch

private val ENERGY_ROWS = listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6, 7))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardFilterBottomSheet(
    filter: CatalogFilterState,
    sets: List<RiftSet>,
    domains: List<String>,
    rarities: List<String>,
    cardTypes: List<String>,
    showOwnershipFilter: Boolean,
    resultCount: Int?,
    onFilterChange: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val activeCount = remember(filter) { CardFilterEngine.activeFilterCount(filter) }

    fun dismissAnimated() {
        scope.launch {
            runCatching { sheetState.hide() }
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Sheet header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Filtres avancés",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = if (activeCount == 0) {
                            "Sélection multiple par Domaine, Région, Type, Énergie et Set"
                        } else {
                            "$activeCount critère(s) actif(s)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeCount > 0) {
                    TextButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFilterChange { it.clearCriteria(keepSearchQuery = true) }
                        }
                    ) {
                        Text("Réinitialiser", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Scrollable sections
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Domains (Arcane Vibrant multi-select with proper toggleable semantics)
                if (domains.isNotEmpty()) {
                    FilterSection(title = "DOMAINES (MULTI-SÉLECTION)") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            domains.forEach { domain ->
                                val isSelected = filter.selectedDomains.any { it.equals(domain, ignoreCase = true) }
                                val style = ArcaneDomainPalette.forDomain(domain)
                                Surface(
                                    color = if (isSelected) style.surfaceTop else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) style.glow else style.primary.copy(alpha = 0.4f)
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = style.glow,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        } else {
                                            Surface(
                                                color = style.primary,
                                                shape = CircleShape,
                                                modifier = Modifier.size(8.dp)
                                            ) {}
                                        }
                                        Text(
                                            text = domain,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) style.glow else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Régions de Runeterra
                FilterSection(title = "RÉGIONS DE RUNETERRA") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RuneterraRegionCatalog.allRegions.forEach { region ->
                            val isSelected = filter.selectedRegions.any { it.equals(region.key, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onFilterChange { it.toggleRegion(region.key) }
                                },
                                label = { Text(region.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }

                // 3. Card Types
                val displayTypes = cardTypes.ifEmpty { CardFilterEngine.CANONICAL_CARD_TYPES }
                FilterSection(title = "TYPES DE CARTES") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        displayTypes.forEach { cardType ->
                            val isSelected = filter.selectedCardTypes.any { it.equals(cardType, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onFilterChange { it.toggleCardType(cardType) }
                                },
                                label = { Text(cardType) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }

                // 3. Energy Cost buckets (2x4 grid -> guaranteed >= 48dp touch targets & TalkBack labels)
                FilterSection(title = "COÛT D'ÉNERGIE") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ENERGY_ROWS.forEach { rowBuckets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowBuckets.forEach { bucket ->
                                    val isSelected = bucket in filter.selectedEnergies
                                    val label = if (bucket == 7) "7+" else "$bucket"
                                    val spoken = if (bucket == 7) "Énergie 7 ou plus" else "Énergie $bucket"
                                    Surface(
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .semantics { contentDescription = spoken }
                                            .toggleable(
                                                value = isSelected,
                                                role = Role.Checkbox,
                                                onValueChange = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onFilterChange { it.toggleEnergy(bucket) }
                                                }
                                            )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Power & Might (Puissance)
                FilterSection(title = "COÛT POWER & PUISSANCE (MIGHT)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0, 1, 2, 3).forEach { bucket ->
                            val isSelected = bucket in filter.selectedPowers
                            val label = if (bucket == 3) "3+" else "$bucket"
                            val spoken = if (bucket == 3) "Power 3 ou plus" else "Power $bucket"
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .semantics { contentDescription = spoken }
                                    .toggleable(
                                        value = isSelected,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onFilterChange { it.togglePower(bucket) }
                                        }
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "⚡ $label",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val mightPresets = listOf(
                            Triple("Might 0–2", 0, 2),
                            Triple("Might 2+", 2, null),
                            Triple("Might 4+", 4, null),
                            Triple("Might 6+", 6, null)
                        )
                        mightPresets.forEach { (label, minM, maxM) ->
                            val isSelected = filter.minMight == minM && filter.maxMight == maxM
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onFilterChange {
                                        if (isSelected) it.withMightBounds(null, null) else it.withMightBounds(minM, maxM)
                                    }
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                // 5. Keywords
                FilterSection(title = "MOTS-CLÉS (RÈGLES)") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CardFilterEngine.CANONICAL_KEYWORDS.forEach { keyword ->
                            val isSelected = filter.selectedKeywords.any { it.equals(keyword, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onFilterChange { it.toggleKeyword(keyword) }
                                },
                                label = { Text(keyword) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }

                // 6. Rarities
                if (rarities.isNotEmpty()) {
                    FilterSection(title = "RARETÉS") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rarities.forEach { rarity ->
                                val isSelected = filter.selectedRarities.any { it.equals(rarity, ignoreCase = true) }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onFilterChange { it.toggleRarity(rarity) }
                                    },
                                    label = { Text(rarity) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                // 5. Special & Ownership / Pricing options
                FilterSection(title = "OPTIONS & POSSESSION") {
                    val posColor = MaterialTheme.regionChrome.positiveAccent
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filter.onlyFavorites,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterChange { it.copy(onlyFavorites = !it.onlyFavorites) }
                            },
                            label = { Text("Favoris ❤️") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        )
                        FilterChip(
                            selected = filter.onlyFoilOrSpecial,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterChange { it.copy(onlyFoilOrSpecial = !it.onlyFoilOrSpecial) }
                            },
                            label = { Text("Foil / Alt / Signature") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        FilterChip(
                            selected = filter.onlyPriced,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFilterChange { it.copy(onlyPriced = !it.onlyPriced) }
                            },
                            label = { Text("Cotées uniquement") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = posColor.copy(alpha = 0.35f),
                                selectedLabelColor = posColor
                            )
                        )
                    }

                    if (showOwnershipFilter) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OwnershipFilter.entries.forEach { mode ->
                                val isSelected = filter.ownershipFilter == mode
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onFilterChange { it.copy(ownershipFilter = mode) }
                                    },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                // 6. Sets
                if (sets.isNotEmpty()) {
                    FilterSection(title = "EXTENSIONS (SETS)") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sets.forEach { set ->
                                val isSelected = filter.selectedSetIds.any { it.equals(set.setId, ignoreCase = true) }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onFilterChange { it.toggleSet(set.setId) }
                                    },
                                    label = { Text("${set.setId} (${set.cardCount})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Sticky bottom action bar with animated sheet dismissal
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = ::dismissAnimated,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val cta = if (resultCount != null) {
                        "Afficher ${formatCardCount(resultCount)}"
                    } else {
                        "Appliquer les filtres"
                    }
                    Text(
                        text = cta,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        content()
    }
}
