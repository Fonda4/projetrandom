package com.riftbound.vault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.ui.components.CardBrowserMode
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.SyncStatusBanner
import com.riftbound.vault.ui.components.ViewModeAndDensityBar
import com.riftbound.vault.ui.components.cardSkeletonItems
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import com.riftbound.vault.ui.viewmodel.SyncStatusState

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
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 104.dp
) {
    val hasActiveFilters = remember(filter) {
        filter.searchQuery.isNotEmpty() || CardFilterEngine.activeFilterCount(filter) > 0
    }
    var browserMode by rememberSaveable { mutableStateOf(CardBrowserMode.GRID_DETAILED) }
    val isCompact = browserMode == CardBrowserMode.GRID_COMPACT

    PullToRefreshBox(
        isRefreshing = syncState.isSyncingCatalog || syncState.isSyncingPrices,
        onRefresh = onRetrySync,
        modifier = modifier.fillMaxSize()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isCompact) 108.dp else 156.dp),
            contentPadding = PaddingValues(
                top = topContentPadding,
                bottom = bottomContentPadding,
                start = if (isCompact) 8.dp else 0.dp,
                end = if (isCompact) 8.dp else 0.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "sync_banner", span = { GridItemSpan(maxLineSpan) }, contentType = "banner") {
                SyncStatusBanner(syncState = syncState, onDismiss = onDismissBanner)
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

            item(key = "count_row", span = { GridItemSpan(maxLineSpan) }, contentType = "count_row") {
                ViewModeAndDensityBar(
                    mode = browserMode,
                    allowCarousel = false,
                    countLabel = "${formatCardCount(cards.size)} • + pour ajouter",
                    onModeChange = { next ->
                        browserMode = if (next == CardBrowserMode.CAROUSEL_3D) {
                            CardBrowserMode.GRID_DETAILED
                        } else {
                            next
                        }
                    }
                )
            }

            if (cards.isEmpty() && syncState.isSyncingCatalog) {
                cardSkeletonItems(
                    count = if (isCompact) 9 else 8,
                    compact = isCompact,
                    progressText = syncState.catalogProgressText ?: "Chargement du catalogue Riftbound..."
                )
            } else if (cards.isEmpty()) {
                item(key = "empty_catalog", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (sets.isEmpty()) "Catalogue non chargé" else "Aucun résultat trouvé",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (sets.isEmpty()) {
                                Button(
                                    onClick = onRetrySync,
                                    colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
                                ) {
                                    Text("Télécharger le catalogue Riftcodex")
                                }
                            } else if (hasActiveFilters) {
                                OutlinedButton(
                                    onClick = { onFilterChange { it.clearCriteria(keepSearchQuery = false) } }
                                ) {
                                    Text("Réinitialiser les filtres")
                                }
                            }
                        }
                    }
                }
            } else {
                items(cards, key = { it.card.id }, contentType = { if (isCompact) "card_compact" else "card_grid_item" }) { item ->
                    RiftCardGridItem(
                        item = item,
                        showTotalOwnedPrice = false,
                        compact = isCompact,
                        onCardClick = { onCardClick(item.card.id) },
                        onIncrement = { onIncrementCard(item) },
                        onDecrement = { onDecrementCard(item) },
                        modifier = Modifier.padding(horizontal = if (isCompact) 0.dp else 8.dp)
                    )
                }
            }
        }
    }
}
