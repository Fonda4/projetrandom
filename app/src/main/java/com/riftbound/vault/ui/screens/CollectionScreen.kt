package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionAnalytics
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceMoverEntry
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.SetCompletionMode
import com.riftbound.vault.domain.model.SetCompletionSummary
import com.riftbound.vault.ui.components.BinderFlipPager
import com.riftbound.vault.ui.components.CardBrowserMode
import com.riftbound.vault.ui.components.CollectionAnalyticsSection
import com.riftbound.vault.ui.components.IllustratedEmptyOrSyncState
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.rememberCardImageRequest
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.SetCompletionBottomSheet
import com.riftbound.vault.ui.components.SetCompletionTriggerStrip
import com.riftbound.vault.ui.components.SyncStatusBanner
import com.riftbound.vault.ui.components.ViewModeAndDensityBar
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatTimestamp
import com.riftbound.vault.ui.components.friendlyBasisShortLabel
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.regionChrome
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
    hidePrices: Boolean = false,
    spotlightCard: RiftCard? = null,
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
                        hidePrices = hidePrices,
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
                            CollectionHeroBanner(
                                summary = summary,
                                cards = cards,
                                spotlightCard = spotlightCard,
                                hidePrices = hidePrices,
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
                                hidePrices = hidePrices,
                                onOpenTracker = { showCompletionSheet = true }
                            )
                        }
                    }

                    if (summary.uniqueCards == 0 && !hasActiveFilters) {
                        item(key = "empty_collection", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                            if (spotlightCard != null) {
                                IllustratedEmptyOrSyncState(
                                    title = "Votre classeur est encore vide",
                                    subtitle = "Parcourez le catalogue Riftbound et appuyez sur + pour ajouter vos cartes possédées, vos favoris ❤️ et suivre leur cote.",
                                    spotlightCard = spotlightCard,
                                    actionLabel = "Ouvrir le catalogue",
                                    onAction = onGoToCatalog
                                )
                            } else {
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
                                                            colors = listOf(
                                                                MaterialTheme.colorScheme.primary,
                                                                MaterialTheme.colorScheme.secondary,
                                                                MaterialTheme.colorScheme.tertiary
                                                            )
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
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        ) {
                                            Text("Ouvrir le catalogue")
                                        }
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
                                    hidePrices = hidePrices,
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
        color = MaterialTheme.regionChrome.glassSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.regionChrome.glassBorder),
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
                color = MaterialTheme.colorScheme.primary
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onDecrementAll) {
                    Text("-1")
                }
                Button(
                    onClick = onIncrementAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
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
private fun CollectionHeroBanner(
    summary: CollectionSummary,
    cards: List<CardWithCollection>,
    spotlightCard: RiftCard?,
    hidePrices: Boolean,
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
    val favoriteCards = remember(cards) {
        cards.filter { it.isFavorite }.sortedByDescending { it.favoritedAt ?: 0L }
    }
    var heroIndex by rememberSaveable { mutableIntStateOf(0) }
    val featuredCard = remember(favoriteCards, cards, spotlightCard, heroIndex) {
        if (favoriteCards.isNotEmpty()) {
            favoriteCards[heroIndex.mod(favoriteCards.size)].card
        } else {
            cards.maxByOrNull { it.catalogUnitPrice.unitPriceInDisplayCurrency ?: 0.0 }?.card ?: spotlightCard
        }
    }

    val chrome = MaterialTheme.regionChrome
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
        )
    )
    // Hero banner always uses a dark artwork scrim so text stays WCAG AA in every theme (including Demacia Light)
    val heroPrimaryText = Color(0xFFF8FAFC)
    val heroSecondaryText = Color(0xFFD6E0F0)
    // Use a fixed light accent color that works on dark scrim regardless of theme
    val heroAccent = Color(0xFFF0D283)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1020)),
        border = BorderStroke(1.4.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (featuredCard?.imageUrl?.isNotBlank() == true) {
                val featuredRequest = rememberCardImageRequest(
                    rawUrl = featuredCard.imageUrl,
                    tier = ImageQualityTier.THUMBNAIL
                )
                AsyncImage(
                    model = featuredRequest,
                    contentDescription = "Illustration vedette : ${featuredCard.name}",
                    contentScale = ContentScale.Crop,
                    alpha = 0.42f,
                    modifier = Modifier.matchParentSize()
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xB8080D1B),
                                Color(0xE80A1020)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = favoriteCards.size > 1) {
                        heroIndex = (heroIndex + 1) % favoriteCards.size
                    }
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hidePrices) {
                                "GALERIE DU COLLECTIONNEUR"
                            } else {
                                "VALEUR ESTIMÉE (${friendlyBasisShortLabel(summary.valuationBasis).uppercase()})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = heroAccent,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (hidePrices) {
                            Text(
                                text = "${formatCardCount(summary.totalCopies)} • ${summary.uniqueCards} uniques",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = heroPrimaryText
                            )
                        } else {
                            val prefix = if (summary.hasConvertedPrices) "~" else ""
                            Text(
                                text = "$prefix${summary.displayCurrency.format(summary.estimatedTotalValue)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = PositiveGreen
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (favoriteCards.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x991E1024),
                                border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFF43F5E),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${favoriteCards.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = heroPrimaryText
                                    )
                                }
                            }
                        }
                        if (!hidePrices) {
                            IconButton(onClick = onRefreshPrices, enabled = !isRefreshing) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Actualiser les prix",
                                    tint = if (isRefreshing) heroSecondaryText.copy(alpha = 0.4f) else heroAccent
                                )
                            }
                        }
                    }
                }

                if (featuredCard != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append(if (favoriteCards.isNotEmpty()) "Coup de cœur : " else "Pièce maîtresse : ")
                            append(featuredCard.name)
                            if (favoriteCards.size > 1) append(" (toucher pour changer)")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = heroSecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!hidePrices) {
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${formatCardCount(summary.totalCopies)} (${summary.uniqueCards} uniques)",
                                style = MaterialTheme.typography.labelMedium,
                                color = heroPrimaryText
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
                                    color = heroSecondaryText
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "MàJ prix : ${formatTimestamp(summary.lastPriceSyncAt, locale)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = heroSecondaryText
                            )
                            if (summary.totalInvestedValue > 0.0 && summary.trackedCopiesCount > 0) {
                                val delta = summary.trackedProfitLoss
                                val sign = if (delta >= 0) "+" else ""
                                val convPrefix = if (summary.trackedHasConvertedPrices) "~" else ""
                                val roiSuffix = summary.trackedRoiPercent?.let { " (${if (it >= 0) "+" else ""}${it.roundToInt()}%)" }.orEmpty()
                                Text(
                                    text = "P/L suivi (${summary.trackedCopiesCount}) : $convPrefix$sign${summary.displayCurrency.format(delta)}$roiSuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (delta >= 0) PositiveGreen else Color(0xFFFF8A80)
                                )
                            }
                        }
                    }

                    if (summary.hasConvertedPrices) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "~ Prix converti depuis USD (1 $ = ${String.format(locale, "%.4f", eurPerUsdRate)} €)",
                            style = MaterialTheme.typography.labelSmall,
                            color = heroSecondaryText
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
    }
}
