package com.riftbound.vault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.ChampionShowcaseItem
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.RegionShowcaseItem
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.SetCompletionMode
import com.riftbound.vault.domain.model.SetCompletionSummary
import com.riftbound.vault.ui.components.CardBrowserMode
import com.riftbound.vault.ui.components.IllustratedEmptyOrSyncState
import com.riftbound.vault.ui.components.RegionAndChampionBrowser
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.SetCompletionBottomSheet
import com.riftbound.vault.ui.components.SetCompletionTriggerStrip
import com.riftbound.vault.ui.components.SyncStatusBanner
import com.riftbound.vault.ui.components.ViewModeAndDensityBar
import com.riftbound.vault.ui.components.cardSkeletonItems
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import com.riftbound.vault.ui.viewmodel.SyncStatusState
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    cards: List<CardWithCollection>,
    filter: CatalogFilterState,
    sets: List<RiftSet>,
    domains: List<String>,
    rarities: List<String>,
    syncState: SyncStatusState,
    onFilterChange: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onCardClick: (String) -> Unit,
    onIncrementCard: (CardWithCollection) -> Unit,
    onDecrementCard: (CardWithCollection) -> Unit,
    onRetrySync: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    cardTypes: List<String> = CardFilterEngine.CANONICAL_CARD_TYPES,
    displayCurrency: CurrencyPreference = CurrencyPreference.EUR,
    setCompletionSummary: SetCompletionSummary? = null,
    isOnline: Boolean = true,
    selectedCardIds: Set<String> = emptySet(),
    onToggleSelectCard: (String) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkAdjustSelected: (Int) -> Unit = {},
    onSetCompletionModeChange: (SetCompletionMode) -> Unit = {},
    onSelectMissingSet: (String) -> Unit = {},
    onQuickAddBoosterNumbers: ((setId: String, numbers: String, printing: CardPrinting) -> Int)? = null,
    regionShowcases: List<RegionShowcaseItem> = emptyList(),
    championShowcases: List<ChampionShowcaseItem> = emptyList(),
    spotlightCard: RiftCard? = null,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 104.dp
) {
    val hasActiveFilters = remember(filter) {
        filter.searchQuery.isNotEmpty() || CardFilterEngine.activeFilterCount(filter) > 0
    }
    var browserMode by rememberSaveable { mutableStateOf(CardBrowserMode.GRID_DETAILED) }
    var showCompletionSheet by remember { mutableStateOf(false) }
    var showBoosterDialog by remember { mutableStateOf(false) }
    val isCompact = browserMode == CardBrowserMode.GRID_COMPACT
    val isSelectionMode = selectedCardIds.isNotEmpty()
    val sharedShimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    val gridPadding = if (isCompact) 10.dp else 16.dp

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = syncState.isSyncingCatalog || syncState.isSyncingPrices,
            onRefresh = onRetrySync,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isCompact) 108.dp else 156.dp),
                contentPadding = PaddingValues(
                    top = topContentPadding,
                    bottom = bottomContentPadding + if (isSelectionMode) 68.dp else 0.dp,
                    start = gridPadding,
                    end = gridPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "sync_banner", span = { GridItemSpan(maxLineSpan) }, contentType = "banner") {
                    SyncStatusBanner(syncState = syncState, onDismiss = onDismissBanner, isOnline = isOnline)
                }

                if (setCompletionSummary != null && sets.isNotEmpty()) {
                    item(key = "set_completion_strip", span = { GridItemSpan(maxLineSpan) }, contentType = "set_completion") {
                        SetCompletionTriggerStrip(
                            summary = setCompletionSummary,
                            currency = displayCurrency,
                            onOpenTracker = { showCompletionSheet = true }
                        )
                    }
                }

                item(key = "search_header", span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                    SearchAndFilterHeader(
                        filter = filter,
                        sets = sets,
                        domains = domains,
                        rarities = rarities,
                        cardTypes = cardTypes,
                        showOwnershipFilter = true,
                        resultCount = cards.size,
                        onFilterChange = onFilterChange
                    )
                }

                if (regionShowcases.isNotEmpty() || championShowcases.isNotEmpty()) {
                    item(key = "region_champion_browser", span = { GridItemSpan(maxLineSpan) }, contentType = "browser") {
                        RegionAndChampionBrowser(
                            regionShowcases = regionShowcases,
                            championShowcases = championShowcases,
                            selectedRegions = filter.selectedRegions,
                            selectedChampion = filter.selectedChampion,
                            onToggleRegion = { region -> onFilterChange { it.toggleRegion(region) } },
                            onSelectChampion = { champ -> onFilterChange { it.withChampion(champ) } }
                        )
                    }
                }

                item(key = "count_row", span = { GridItemSpan(maxLineSpan) }, contentType = "count_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ViewModeAndDensityBar(
                            mode = browserMode,
                            allowCarousel = false,
                            countLabel = "${formatCardCount(cards.size)} • Appui long : sélection",
                            onModeChange = { next ->
                                browserMode = if (next == CardBrowserMode.CAROUSEL_3D) {
                                    CardBrowserMode.GRID_DETAILED
                                } else {
                                    next
                                }
                            }
                        )
                        if (onQuickAddBoosterNumbers != null && sets.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showBoosterDialog = true }) {
                                    Text(
                                        text = "+ Saisie rapide par n° (Booster)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (cards.isEmpty() && syncState.isSyncingCatalog) {
                    cardSkeletonItems(
                        count = if (isCompact) 9 else 8,
                        compact = isCompact,
                        progressText = syncState.catalogProgressText ?: "Chargement du catalogue Riftbound...",
                        sharedShimmer = sharedShimmer
                    )
                } else if (cards.isEmpty()) {
                    item(key = "empty_catalog", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                        IllustratedEmptyOrSyncState(
                            title = if (sets.isEmpty()) "Catalogue non chargé" else "Aucun résultat trouvé",
                            subtitle = if (sets.isEmpty()) {
                                "Téléchargez le catalogue Riftcodex pour explorer toutes les cartes, régions et cotes."
                            } else {
                                "Aucune carte ne correspond à vos critères actuels."
                            },
                            spotlightCard = spotlightCard,
                            actionLabel = when {
                                sets.isEmpty() -> "Télécharger le catalogue Riftcodex"
                                hasActiveFilters -> "Réinitialiser les filtres"
                                else -> null
                            },
                            onAction = when {
                                sets.isEmpty() -> onRetrySync
                                hasActiveFilters -> { { onFilterChange { it.clearCriteria(keepSearchQuery = false) } } }
                                else -> null
                            }
                        )
                    }
                } else {
                    items(cards, key = { it.card.id }, contentType = { if (isCompact) "card_compact" else "card_grid_item" }) { item ->
                        RiftCardGridItem(
                            item = item,
                            showTotalOwnedPrice = false,
                            compact = isCompact,
                            sharedShimmer = sharedShimmer,
                            isSelectionMode = isSelectionMode,
                            isSelected = item.card.id in selectedCardIds,
                            onCardClick = {
                                if (isSelectionMode) {
                                    onToggleSelectCard(item.card.id)
                                } else {
                                    onCardClick(item.card.id)
                                }
                            },
                            onLongClick = { onToggleSelectCard(item.card.id) },
                            onIncrement = { onIncrementCard(item) },
                            onDecrement = { onDecrementCard(item) }
                        )
                    }
                }
            }
        }

        if (isSelectionMode) {
            BulkSelectionActionBar(
                selectedCount = selectedCardIds.size,
                onIncrementAll = { onBulkAdjustSelected(+1) },
                onDecrementAll = { onBulkAdjustSelected(-1) },
                onClear = onClearSelection,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomContentPadding + 8.dp)
            )
        }
    }

    if (showCompletionSheet && setCompletionSummary != null) {
        SetCompletionBottomSheet(
            summary = setCompletionSummary,
            currency = displayCurrency,
            onModeChange = onSetCompletionModeChange,
            onSelectMissingSet = onSelectMissingSet,
            onDismiss = { showCompletionSheet = false }
        )
    }

    if (showBoosterDialog && onQuickAddBoosterNumbers != null && sets.isNotEmpty()) {
        QuickBoosterEntryDialog(
            sets = sets,
            onConfirm = { setId, nums, printing ->
                onQuickAddBoosterNumbers(setId, nums, printing)
                showBoosterDialog = false
            },
            onDismiss = { showBoosterDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickBoosterEntryDialog(
    sets: List<RiftSet>,
    onConfirm: (setId: String, numbers: String, printing: CardPrinting) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSetId by remember { mutableStateOf(sets.first().setId) }
    var selectedPrinting by remember { mutableStateOf(CardPrinting.NORMAL) }
    var rawNumbers by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saisie rapide (Booster)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Extension", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sets.take(10).forEach { set ->
                        FilterChip(
                            selected = selectedSetId == set.setId,
                            onClick = { selectedSetId = set.setId },
                            label = { Text(set.setId) }
                        )
                    }
                }
                Text("Finition", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardPrinting.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPrinting == p,
                            onClick = { selectedPrinting = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = rawNumbers,
                    onValueChange = { rawNumbers = it },
                    label = { Text("Numéros de carte (ex. 12, 45, 118)") },
                    placeholder = { Text("3, 19, 44, 128") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = rawNumbers.isNotBlank(),
                onClick = { onConfirm(selectedSetId, rawNumbers, selectedPrinting) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Ajouter au classeur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
