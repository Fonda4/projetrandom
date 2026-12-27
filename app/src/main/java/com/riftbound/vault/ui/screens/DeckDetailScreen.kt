package com.riftbound.vault.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.DeckCardEntry
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.DeckZone
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.ui.components.BinderFlipPager
import com.riftbound.vault.ui.components.CardArtworkImage
import com.riftbound.vault.ui.components.CardBrowserMode
import com.riftbound.vault.ui.components.DeckAnalyticsCard
import com.riftbound.vault.ui.components.RegionCrestBadge
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.ViewModeAndDensityBar
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatValuation
import com.riftbound.vault.ui.components.rememberCardImageRequest
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.regionChrome
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeckDetailScreen(
    deckStats: DeckWithStats?,
    allCatalogCards: List<CardWithCollection>,
    sets: List<RiftSet>,
    domains: List<String>,
    rarities: List<String>,
    generalFilter: CatalogFilterState,
    onlyOwnedInGeneral: Boolean,
    onGeneralFilterChange: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onOnlyOwnedInGeneralChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onCardClick: (String) -> Unit,
    onAddCardToDeck: (RiftCard, DeckZone) -> Unit,
    onRemoveCardFromDeck: (DeckCardEntry) -> Unit,
    onIncrementOwned: (CardWithCollection) -> Unit,
    onDecrementOwned: (CardWithCollection) -> Unit,
    onExportDeckText: suspend () -> String,
    onImportDeckText: (String) -> Unit,
    onNotifyMessage: (message: String, isError: Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    generalVisibleCards: List<CardWithCollection>? = null,
    cardTypes: List<String> = CardFilterEngine.CANONICAL_CARD_TYPES,
    onSetDeckCardQuantityOrZone: (cardId: String, quantity: Int?, zone: DeckZone?) -> Unit = { _, _, _ -> },
    onSwitchCardVariant: (oldCardId: String, newCard: RiftCard) -> Unit = { _, _ -> },
    onExportMissingShoppingList: ((DeckWithStats) -> String)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val detailHazeState = rememberHazeState()
    var showAddCardSheet by remember { mutableStateOf(false) }
    var exportedTextDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showImportTextDialog by remember { mutableStateOf(false) }
    var importTextInput by remember { mutableStateOf("") }
    var isCarouselMode by rememberSaveable { mutableStateOf(false) }
    var generalBrowserMode by rememberSaveable { mutableStateOf(CardBrowserMode.GRID_DETAILED) }
    var showSimulator by remember { mutableStateOf(false) }
    var variantSwitchTarget by remember { mutableStateOf<DeckCardEntry?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = deckStats?.deck?.name ?: "Deck",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (deckStats != null && !deckStats.deck.isGeneral && deckStats.entries.isNotEmpty()) {
                        IconButton(onClick = { showSimulator = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bar_chart),
                                contentDescription = "Simulateur main de départ",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (deckStats != null && deckStats.cards.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isCarouselMode = !isCarouselMode
                            }
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isCarouselMode) R.drawable.ic_catalog_grid else R.drawable.ic_view_carousel
                                ),
                                contentDescription = if (isCarouselMode) "Afficher en liste" else "Afficher en vitrine 3D",
                                tint = if (isCarouselMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (deckStats != null && !deckStats.deck.isGeneral) {
                        IconButton(onClick = { showImportTextDialog = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_file_upload),
                                contentDescription = "Importer une decklist texte"
                            )
                        }
                    }
                    if (deckStats != null) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    exportedTextDialog = "Exporter ${deckStats.deck.name}" to onExportDeckText()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Exporter la decklist en texte"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .hazeBlur(
                        input = HazeInput.Sources(detailHazeState),
                        style = HazeMaterials.thin(containerColor = MaterialTheme.regionChrome.headerGradientTop)
                    )
                    .background(MaterialTheme.regionChrome.glassSurface.copy(alpha = 0.72f))
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (deckStats != null && !deckStats.deck.isGeneral) {
                FloatingActionButton(
                    onClick = { showAddCardSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter une carte au deck")
                }
            }
        },
        modifier = modifier.hazeSource(detailHazeState)
    ) { innerPadding ->
        if (deckStats == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Scaffold
        }

        val isGeneral = deckStats.deck.isGeneral
        val visibleGeneralCards: List<CardWithCollection> = if (isGeneral) {
            generalVisibleCards ?: produceState(
                initialValue = deckStats.cards,
                key1 = deckStats.cards,
                key2 = generalFilter,
                key3 = onlyOwnedInGeneral
            ) {
                value = withContext(Dispatchers.Default) {
                    val base = if (onlyOwnedInGeneral) {
                        deckStats.cards.filter { it.totalQuantity > 0 }
                    } else {
                        deckStats.cards
                    }
                    CardFilterEngine.apply(base, generalFilter, isCollectionView = onlyOwnedInGeneral)
                }
            }.value
        } else {
            emptyList()
        }
        val carouselCards = if (isGeneral) visibleGeneralCards else deckStats.cards

        if (isCarouselMode && carouselCards.isNotEmpty()) {
            BinderFlipPager(
                cards = carouselCards,
                showTotalOwnedPrice = onlyOwnedInGeneral || !isGeneral,
                onCardClick = onCardClick,
                onIncrementCard = onIncrementOwned,
                onDecrementCard = onDecrementOwned,
                bottomPadding = innerPadding.calculateBottomPadding() + 16.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            )
        } else if (isGeneral) {
            val isCompact = generalBrowserMode == CardBrowserMode.GRID_COMPACT
            val sharedShimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
            val hasActiveFilters = remember(generalFilter, onlyOwnedInGeneral) {
                onlyOwnedInGeneral ||
                    generalFilter.searchQuery.isNotEmpty() ||
                    CardFilterEngine.activeFilterCount(generalFilter) > 0
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isCompact) 108.dp else 156.dp),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                    start = if (isCompact) 10.dp else 16.dp,
                    end = if (isCompact) 10.dp else 16.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "deck_header", span = { GridItemSpan(maxLineSpan) }, contentType = "deck_header") {
                    DeckHeaderCard(
                        deckStats = deckStats,
                        isGeneral = true,
                        onlyOwnedInGeneral = onlyOwnedInGeneral,
                        onOnlyOwnedInGeneralChange = onOnlyOwnedInGeneralChange,
                        onExportMissingList = null
                    )
                }

                item(key = "search_header", span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                    SearchAndFilterHeader(
                        filter = generalFilter,
                        sets = sets,
                        domains = domains,
                        rarities = rarities,
                        cardTypes = cardTypes,
                        showOwnershipFilter = !onlyOwnedInGeneral,
                        resultCount = visibleGeneralCards.size,
                        onFilterChange = onGeneralFilterChange
                    )
                }

                item(key = "mode_bar", span = { GridItemSpan(maxLineSpan) }, contentType = "mode_bar") {
                    ViewModeAndDensityBar(
                        mode = generalBrowserMode,
                        allowCarousel = false,
                        countLabel = formatCardCount(visibleGeneralCards.size),
                        onModeChange = { next ->
                            generalBrowserMode = if (next == CardBrowserMode.CAROUSEL_3D) {
                                CardBrowserMode.GRID_DETAILED
                            } else {
                                next
                            }
                        }
                    )
                }

                if (visibleGeneralCards.isEmpty()) {
                    item(key = "empty_general_filtered", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Aucune carte du Deck Général ne correspond à ces filtres.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasActiveFilters) {
                                OutlinedButton(
                                    onClick = {
                                        onOnlyOwnedInGeneralChange(false)
                                        onGeneralFilterChange { it.clearCriteria(keepSearchQuery = false) }
                                    }
                                ) {
                                    Text("Réinitialiser les filtres")
                                }
                            }
                        }
                    }
                } else {
                    items(
                        visibleGeneralCards,
                        key = { it.card.id },
                        contentType = { if (isCompact) "card_compact" else "card_grid_item" }
                    ) { item ->
                        RiftCardGridItem(
                            item = item,
                            showTotalOwnedPrice = onlyOwnedInGeneral,
                            compact = isCompact,
                            sharedShimmer = sharedShimmer,
                            onCardClick = { onCardClick(item.card.id) },
                            onIncrement = { onIncrementOwned(item) },
                            onDecrement = { onDecrementOwned(item) }
                        )
                    }
                }
            }
        } else {
            val deckAnalytics = deckStats.analytics ?: remember(deckStats.entries, deckStats.ownedNeededUnits, deckStats.deck.deckFormat) {
                DeckAnalyticsCalculator.computeDeckAnalyticsForEntries(
                    entries = deckStats.entries,
                    ownedNeededUnits = deckStats.ownedNeededUnits,
                    deckFormat = deckStats.deck.deckFormat
                )
            }
            val primaryStyle = remember(deckAnalytics.dominantDomains) {
                ArcaneDomainPalette.forDomains(deckAnalytics.dominantDomains)
            }
            val secondaryStyle = remember(deckAnalytics.dominantDomains) {
                deckAnalytics.dominantDomains.getOrNull(1)?.let { ArcaneDomainPalette.forDomain(it) }
            }
            val prefix = if (deckStats.hasConvertedPrices) "~" else ""
            val missingCostText = if (deckStats.missingEstimatedCost > 0.0) {
                "$prefix${deckStats.displayCurrency.format(deckStats.missingEstimatedCost)}"
            } else {
                null
            }
            val missingUnitsCount = (deckStats.totalCardsCount - deckStats.ownedNeededUnits).coerceAtLeast(0)
            val variantCountByBaseName = remember(allCatalogCards) {
                allCatalogCards.groupingBy { it.card.baseCardName }.eachCount()
            }
            val groupedByZone = remember(deckStats.entries) {
                deckStats.entries
                    .groupBy { it.zone }
                    .toSortedMap(compareBy { it.sortOrder })
            }

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 6.dp,
                    bottom = innerPadding.calculateBottomPadding() + 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArcaneDomainPalette.headerRadialBrush(primaryStyle, secondaryStyle))
            ) {
                item(key = "deck_header", contentType = "deck_header") {
                    DeckHeaderCard(
                        deckStats = deckStats,
                        isGeneral = false,
                        onlyOwnedInGeneral = false,
                        onOnlyOwnedInGeneralChange = {},
                        onExportMissingList = if (missingUnitsCount > 0 && onExportMissingShoppingList != null) {
                            {
                                exportedTextDialog = "Liste d'achats — ${deckStats.deck.name}" to
                                    onExportMissingShoppingList(deckStats)
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                if (deckStats.entries.isNotEmpty()) {
                    item(key = "deck_analytics", contentType = "deck_analytics") {
                        DeckAnalyticsCard(
                            analytics = deckAnalytics,
                            ownedCount = deckStats.ownedNeededUnits,
                            totalCount = deckStats.totalCardsCount,
                            missingCostFormatted = missingCostText,
                            modifier = Modifier.widthIn(max = 720.dp)
                        )
                    }
                }

                if (deckStats.entries.isEmpty()) {
                    item(key = "empty_deck", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aucune carte dans ce deck.\nAppuyez sur + pour ajouter des cartes ou importez une decklist texte.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    groupedByZone.forEach { (zone, zoneEntries) ->
                        val zoneCopies = zoneEntries.sumOf { it.quantity }
                        item(key = "zone_header_${zone.id}", contentType = "zone_header") {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${zone.label.uppercase()} ($zoneCopies)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                        }
                        items(
                            zoneEntries,
                            key = { "${zone.id}_${it.item.card.id}" },
                            contentType = { "deck_card_row" }
                        ) { entry ->
                            val sharedCount = deckStats.sharedAcrossOtherDecksCount[entry.item.card.id] ?: 0
                            val hasVariants = (variantCountByBaseName[entry.item.card.baseCardName] ?: 0) > 1
                            SpecializedDeckCardRow(
                                entry = entry,
                                deckFormat = deckStats.deck.deckFormat,
                                sharedOtherDecksCount = sharedCount,
                                hasAlternateVariants = hasVariants,
                                onClick = { onCardClick(entry.item.card.id) },
                                onChangeQuantity = { nextQty ->
                                    onSetDeckCardQuantityOrZone(entry.item.card.id, nextQty, null)
                                },
                                onChangeZone = { nextZone ->
                                    onSetDeckCardQuantityOrZone(entry.item.card.id, null, nextZone)
                                },
                                onRequestSwitchVariant = { variantSwitchTarget = entry },
                                onRemove = { onRemoveCardFromDeck(entry) },
                                modifier = Modifier.widthIn(max = 720.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val exportDialogState = exportedTextDialog
    if (exportDialogState != null && deckStats != null) {
        val (dialogTitle, deckText) = exportDialogState
        AlertDialog(
            onDismissRequest = { exportedTextDialog = null },
            title = { Text(dialogTitle) },
            text = {
                OutlinedTextField(
                    value = deckText,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(dialogTitle, deckText))
                        onNotifyMessage("Texte copié dans le presse-papiers.", false)
                        exportedTextDialog = null
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_content_copy),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copier")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val opened = runCatching {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, dialogTitle)
                                    putExtra(Intent.EXTRA_TEXT, deckText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Partager"))
                                true
                            }.getOrDefault(false)
                            if (!opened) {
                                onNotifyMessage("Aucune application disponible pour partager le texte.", true)
                            }
                        }
                    ) {
                        Text("Partager")
                    }
                    TextButton(onClick = { exportedTextDialog = null }) {
                        Text("Fermer")
                    }
                }
            }
        )
    }

    if (showImportTextDialog && deckStats != null && !deckStats.deck.isGeneral) {
        AlertDialog(
            onDismissRequest = { showImportTextDialog = false },
            title = { Text("Importer une decklist texte") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Collez vos lignes au format « 3x Nom (SET-NNN) » et sections optionnelles « # Zone: RUNES ». Max 500 lignes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importTextInput,
                        onValueChange = { importTextInput = it },
                        placeholder = { Text("3x Blue Sentinel (OGN-005)\n1x Svellsongur (OGS-015)") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = importTextInput.isNotBlank(),
                    onClick = {
                        onImportDeckText(importTextInput)
                        importTextInput = ""
                        showImportTextDialog = false
                    }
                ) {
                    Text("Importer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportTextDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showSimulator && deckStats != null && !deckStats.deck.isGeneral) {
        DeckSimulatorDialog(
            deckName = deckStats.deck.name,
            entries = deckStats.entries,
            onDismiss = { showSimulator = false }
        )
    }

    val variantTarget = variantSwitchTarget
    if (variantTarget != null && deckStats != null) {
        val candidates = remember(variantTarget.item.card.id, allCatalogCards) {
            allCatalogCards.filter {
                it.card.baseCardName == variantTarget.item.card.baseCardName &&
                    it.card.id != variantTarget.item.card.id
            }
        }
        AlertDialog(
            onDismissRequest = { variantSwitchTarget = null },
            title = { Text("Changer d'édition — ${variantTarget.item.card.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidates.take(10).forEach { alt ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSwitchCardVariant(variantTarget.item.card.id, alt.card)
                                    variantSwitchTarget = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alt.card.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${alt.card.displayNumber} • Possédée x${alt.totalQuantity}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatValuation(alt.catalogUnitPrice, alt.displayCurrency),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PositiveGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { variantSwitchTarget = null }) { Text("Fermer") }
            }
        )
    }

    if (showAddCardSheet && deckStats != null && !deckStats.deck.isGeneral) {
        val existingQuantitiesById = remember(deckStats.entries) {
            deckStats.entries.associate { it.item.card.id to it.quantity }
        }
        val existingNames = remember(deckStats.entries) {
            deckStats.entries.map { it.item.card.baseCardName }.toSet()
        }

        AddCardToDeckBottomSheet(
            allCatalogCards = allCatalogCards,
            existingQuantitiesById = existingQuantitiesById,
            existingCleanNames = existingNames,
            enforceUniqueName = deckStats.deck.uniqueByCardName,
            deckFormat = deckStats.deck.deckFormat,
            onAddCard = onAddCardToDeck,
            onDismiss = { showAddCardSheet = false }
        )
    }
}

@Composable
private fun DeckHeaderCard(
    deckStats: DeckWithStats,
    isGeneral: Boolean,
    onlyOwnedInGeneral: Boolean,
    onOnlyOwnedInGeneralChange: (Boolean) -> Unit,
    onExportMissingList: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val prefix = if (deckStats.hasConvertedPrices) "~" else ""
    val regionInfo = remember(deckStats.dominantRegion) {
        deckStats.dominantRegion?.let { RuneterraRegionCatalog.findByKey(it) }
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isGeneral) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!isGeneral && (deckStats.coverCard != null || regionInfo != null)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(Color(0xFF0A1020))
                ) {
                    val coverUrl = deckStats.coverCard?.imageUrl
                    if (!coverUrl.isNullOrBlank()) {
                        val coverRequest = rememberCardImageRequest(
                            rawUrl = coverUrl,
                            tier = ImageQualityTier.THUMBNAIL
                        )
                        AsyncImage(
                            model = coverRequest,
                            contentDescription = "Illustration leader : ${deckStats.coverCard.name}",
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
                                    colors = listOf(Color(0xD9080D1B), Color(0x66080D1B))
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
                            text = deckStats.coverCard?.name?.let { "Leader : $it" } ?: "Identité régionale",
                            style = MaterialTheme.typography.labelLarge,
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
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    RegionCrestBadge(
                                        crestUrl = regionInfo.crestUrl,
                                        tint = Color(0xFFF8FAFC),
                                        size = 14.dp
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
            Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isGeneral) {
                            "DECK GÉNÉRAL • TOUTES LES CARTES"
                        } else {
                            "DECK ${deckStats.deck.deckFormat.shortLabel.uppercase()}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGeneral) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isGeneral) {
                            "${formatCardCount(deckStats.totalCardsCount)} (${deckStats.ownedUniqueCount} possédées)"
                        } else {
                            "${formatCardCount(deckStats.totalCardsCount)} (${deckStats.ownedNeededUnits} en stock)"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "$prefix${deckStats.displayCurrency.format(deckStats.estimatedTotalValue)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PositiveGreen
                )
            }

            val missingUnitsCount = (deckStats.totalCardsCount - deckStats.ownedNeededUnits).coerceAtLeast(0)
            if (!isGeneral && (missingUnitsCount > 0 || deckStats.missingEstimatedCost > 0.0)) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val missingSummary = if (deckStats.missingEstimatedCost > 0.0) {
                        "Manquantes ($missingUnitsCount) : $prefix${deckStats.displayCurrency.format(deckStats.missingEstimatedCost)}"
                    } else {
                        "Manquantes : $missingUnitsCount carte(s) (prix non dispo)"
                    }
                    Text(
                        text = missingSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onExportMissingList != null) {
                        TextButton(onClick = onExportMissingList) {
                            Text("Liste d'achats", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (isGeneral) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !onlyOwnedInGeneral,
                        onClick = { onOnlyOwnedInGeneralChange(false) },
                        label = { Text("Toutes les cartes") }
                    )
                    FilterChip(
                        selected = onlyOwnedInGeneral,
                        onClick = { onOnlyOwnedInGeneralChange(true) },
                        label = { Text("Mes cartes possédées") }
                    )
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpecializedDeckCardRow(
    entry: DeckCardEntry,
    deckFormat: DeckFormat,
    sharedOtherDecksCount: Int,
    hasAlternateVariants: Boolean,
    onClick: () -> Unit,
    onChangeQuantity: (Int) -> Unit,
    onChangeZone: (DeckZone) -> Unit,
    onRequestSwitchVariant: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = entry.item
    val card = item.card
    val priceLabel = formatValuation(item.catalogUnitPrice, item.displayCurrency)
    var showZoneMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardArtworkImage(
                    card = card,
                    contentDescription = null,
                    clipShape = RoundedCornerShape(8.dp),
                    compactPlaceholder = true,
                    modifier = Modifier
                        .width(52.dp)
                        .aspectRatio(0.716f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${card.displayNumber} • ${card.rarity} • $priceLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val missingInStock = (entry.quantity - item.totalQuantity).coerceAtLeast(0)
                        Text(
                            text = if (missingInStock == 0) {
                                "En stock (x${item.totalQuantity})"
                            } else {
                                "Stock ${item.totalQuantity}/${entry.quantity} (manque $missingInStock)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (missingInStock == 0) PositiveGreen else MaterialTheme.colorScheme.primary
                        )
                        if (sharedOtherDecksCount > 0) {
                            Text(
                                text = "• Dans $sharedOtherDecksCount autre(s) deck(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_outline),
                        contentDescription = "Retirer ${card.name} du deck",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (deckFormat == DeckFormat.CONSTRUCTED || hasAlternateVariants) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { showZoneMenu = true }
                            ) {
                                Text(
                                    text = "Zone : ${entry.zone.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showZoneMenu,
                                onDismissRequest = { showZoneMenu = false }
                            ) {
                                DeckZone.entries.forEach { z ->
                                    DropdownMenuItem(
                                        text = { Text(z.label) },
                                        onClick = {
                                            onChangeZone(z)
                                            showZoneMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (hasAlternateVariants) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable(onClick = onRequestSwitchVariant)
                            ) {
                                Text(
                                    text = "Variante",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (deckFormat == DeckFormat.CONSTRUCTED) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (entry.quantity <= 1) onRemove() else onChangeQuantity(entry.quantity - 1)
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_remove),
                                    contentDescription = "Diminuer quantité dans le deck",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "x${entry.quantity}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { onChangeQuantity(entry.quantity + 1) }) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Augmenter quantité dans le deck",
                                    tint = MaterialTheme.colorScheme.primary,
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
