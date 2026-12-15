package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionAnalytics
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceMoverEntry
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.SetCompletionMode
import com.riftbound.vault.domain.model.SetCompletionSummary
import com.riftbound.vault.ui.components.BinderFlipPager
import com.riftbound.vault.ui.components.CardBrowserMode
import com.riftbound.vault.ui.components.CollectionAnalyticsSection
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.SetCompletionBottomSheet
import com.riftbound.vault.ui.components.SetCompletionTriggerStrip
import com.riftbound.vault.ui.components.SyncStatusBanner
import com.riftbound.vault.ui.components.ViewModeAndDensityBar
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatTimestamp
import com.riftbound.vault.ui.components.friendlyBasisShortLabel
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGlassBorder
import com.riftbound.vault.ui.theme.HextechGlassSurface
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.HextechSurface
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import com.riftbound.vault.ui.viewmodel.SyncStatusState
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    summary: CollectionSummary,
    eurPerUsdRate: Double,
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
    onRefreshPrices: () -> Unit,
    onGoToCatalog: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    cardTypes: List<String> = CardFilterEngine.CANONICAL_CARD_TYPES,
    collectionAnalytics: CollectionAnalytics = CollectionAnalytics(emptyList(), emptyList(), emptyList()),
    setCompletionSummary: SetCompletionSummary? = null,
    portfolioSnapshots: List<PortfolioSnapshotPoint> = emptyList(),
    priceMovers: List<PriceMoverEntry> = emptyList(),
    isOnline: Boolean = true,
    selectedCardIds: Set<String> = emptySet(),
    onToggleSelectCard: (String) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkAdjustSelected: (Int) -> Unit = {},
    onSetCompletionModeChange: (SetCompletionMode) -> Unit = {},
    onSelectMissingSet: (String) -> Unit = {},
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 104.dp
) {
    val hasActiveFilters = remember(filter) {
        filter.searchQuery.isNotEmpty() || CardFilterEngine.activeFilterCount(filter) > 0
    }
    var browserMode by rememberSaveable { mutableStateOf(CardBrowserMode.GRID_DETAILED) }
    var showCompletionSheet by remember { mutableStateOf(false) }
    val isSelectionMode = selectedCardIds.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = syncState.isSyncingPrices,
            onRefresh = onRefreshPrices,
            modifier = Modifier.fillMaxSize()
        ) {
            if (browserMode == CardBrowserMode.CAROUSEL_3D && cards.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topContentPadding)
                ) {
                    SyncStatusBanner(syncState = syncState, onDismiss = onDismissBanner, isOnline = isOnline)
                    ViewModeAndDensityBar(
                        mode = browserMode,
                        allowCarousel = true,
                        countLabel = formatCardCount(cards.size),
                        onModeChange = { browserMode = it }
                    )
                    BinderFlipPager(
                        cards = cards,
                        showTotalOwnedPrice = true,
                        onCardClick = onCardClick,
                        onIncrementCard = onIncrementCard,
                        onDecrementCard = onDecrementCard,
                        bottomPadding = bottomContentPadding,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val isCompact = browserMode == CardBrowserMode.GRID_COMPACT
                val sharedShimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
                val gridPadding = if (isCompact) 10.dp else 16.dp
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

                    if (summary.uniqueCards > 0 || hasActiveFilters) {
                        item(key = "portfolio_summary", span = { GridItemSpan(maxLineSpan) }, contentType = "summary") {
                            PortfolioSummaryCard(
                                summary = summary,
                                analytics = collectionAnalytics,
                                eurPerUsdRate = eurPerUsdRate,
                                portfolioSnapshots = portfolioSnapshots,
                                priceMovers = priceMovers,
                                isRefreshing = syncState.isSyncingPrices,
                                onRefreshPrices = onRefreshPrices,
                                onCardClick = onCardClick,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }

                    if (setCompletionSummary != null && summary.uniqueCards > 0) {
                        item(key = "set_completion_strip", span = { GridItemSpan(maxLineSpan) }, contentType = "set_completion") {
                            SetCompletionTriggerStrip(
                                summary = setCompletionSummary,
                                currency = summary.displayCurrency,
                                onOpenTracker = { showCompletionSheet = true }
                            )
                        }
                    }

                    if (summary.uniqueCards == 0 && !hasActiveFilters) {
                        item(key = "empty_collection", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_brand_emblem),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .border(
                                                BorderStroke(
                                                    1.5.dp,
                                                    Brush.linearGradient(
                                                        colors = listOf(HextechGoldLight, RunicTeal, FoilPurple)
                                                    )
                                                ),
                                                RoundedCornerShape(22.dp)
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "Votre classeur est encore vide",
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Parcourez le catalogue Riftbound et appuyez sur + pour ajouter vos cartes possédées et suivre leur cote de revente.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = onGoToCatalog,
                                        colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
                                    ) {
                                        Text("Ouvrir le catalogue")
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "search_header", span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                            SearchAndFilterHeader(
                                filter = filter,
                                sets = sets,
                                domains = domains,
                                rarities = rarities,
                                cardTypes = cardTypes,
                                showOwnershipFilter = false,
                                resultCount = cards.size,
                                onFilterChange = onFilterChange
                            )
                        }

                        item(key = "mode_bar", span = { GridItemSpan(maxLineSpan) }, contentType = "mode_bar") {
                            ViewModeAndDensityBar(
                                mode = browserMode,
                                allowCarousel = cards.isNotEmpty(),
                                countLabel = formatCardCount(cards.size),
                                onModeChange = { browserMode = it }
                            )
                        }

                        if (cards.isEmpty()) {
                            item(key = "empty_filtered", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_filtered") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Aucune carte possédée ne correspond à ces filtres.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    if (hasActiveFilters) {
                                        OutlinedButton(
                                            onClick = { onFilterChange { it.clearCriteria(keepSearchQuery = false) } }
                                        ) {
                                            Text("Réinitialiser les filtres")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(cards, key = { it.card.id }, contentType = { if (isCompact) "card_compact" else "card_grid_item" }) { item ->
                                RiftCardGridItem(
                                    item = item,
                                    showTotalOwnedPrice = true,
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
            currency = summary.displayCurrency,
            onModeChange = onSetCompletionModeChange,
            onSelectMissingSet = onSelectMissingSet,
            onDismiss = { showCompletionSheet = false }
        )
    }
}

@Composable
internal fun BulkSelectionActionBar(
    selectedCount: Int,
    onIncrementAll: () -> Unit,
    onDecrementAll: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HextechGlassSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, HextechGlassBorder),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$selectedCount sélectionnée(s)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = HextechGoldLight
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onDecrementAll) {
                    Text("-1")
                }
                Button(
                    onClick = onIncrementAll,
                    colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
                ) {
                    Text("+1")
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = "Annuler la sélection")
                }
            }
        }
    }
}

@Composable
private fun PortfolioSummaryCard(
    summary: CollectionSummary,
    analytics: CollectionAnalytics,
    eurPerUsdRate: Double,
    portfolioSnapshots: List<PortfolioSnapshotPoint>,
    priceMovers: List<PriceMoverEntry>,
    isRefreshing: Boolean,
    onRefreshPrices: () -> Unit,
    onCardClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }
    val cardGradient = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF1F2242),
                Color(0xFF132238),
                HextechSurface
            )
        )
    }
    val borderBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                HextechGoldLight.copy(alpha = 0.78f),
                RunicTeal.copy(alpha = 0.65f),
                FoilPurple.copy(alpha = 0.65f)
            )
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.4.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardGradient)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "VALEUR ESTIMÉE (${friendlyBasisShortLabel(summary.valuationBasis).uppercase()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = HextechGoldLight,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val prefix = if (summary.hasConvertedPrices) "~" else ""
                    Text(
                        text = "$prefix${summary.displayCurrency.format(summary.estimatedTotalValue)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = PositiveGreen
                    )
                }
                IconButton(onClick = onRefreshPrices, enabled = !isRefreshing) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualiser les prix",
                        tint = if (isRefreshing) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else HextechGoldLight
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${formatCardCount(summary.totalCopies)} (${summary.uniqueCards} uniques)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (summary.uniqueCards > 0) {
                        val illiquidSuffix = if (summary.illiquidCardsCount > 0) {
                            " • ${summary.illiquidCardsCount} peu liquide(s)"
                        } else {
                            ""
                        }
                        Text(
                            text = "${summary.pricedUniqueCards}/${summary.uniqueCards} cotées$illiquidSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MàJ prix : ${formatTimestamp(summary.lastPriceSyncAt, locale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.totalInvestedValue > 0.0 && summary.trackedCopiesCount > 0) {
                        val delta = summary.trackedProfitLoss
                        val sign = if (delta >= 0) "+" else ""
                        val convPrefix = if (summary.trackedHasConvertedPrices) "~" else ""
                        val roiSuffix = summary.trackedRoiPercent?.let { " (${if (it >= 0) "+" else ""}${it.roundToInt()}%)" }.orEmpty()
                        Text(
                            text = "P/L suivi (${summary.trackedCopiesCount}) : $convPrefix$sign${summary.displayCurrency.format(delta)}$roiSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (delta >= 0) PositiveGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (summary.hasConvertedPrices) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "~ Prix converti depuis USD (1 $ = ${String.format(locale, "%.4f", eurPerUsdRate)} €)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CollectionAnalyticsSection(
                analytics = analytics,
                currency = summary.displayCurrency,
                eurPerUsdRate = eurPerUsdRate,
                portfolioSnapshots = portfolioSnapshots,
                priceMovers = priceMovers,
                onCardClick = onCardClick
            )
        }
    }
}
