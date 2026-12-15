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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.ui.components.BinderFlipPager
import com.riftbound.vault.ui.components.DeckAnalyticsCard
import com.riftbound.vault.ui.components.RiftCardGridItem
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.cardHeroSharedElement
import com.riftbound.vault.ui.components.cardImageFraming
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatValuation
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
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
    onAddCardToDeck: (RiftCard) -> Unit,
    onRemoveCardFromDeck: (String) -> Unit,
    onIncrementOwned: (CardWithCollection) -> Unit,
    onDecrementOwned: (CardWithCollection) -> Unit,
    onExportDeckText: suspend () -> String,
    onImportDeckText: (String) -> Unit,
    onNotifyMessage: (message: String, isError: Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    generalVisibleCards: List<CardWithCollection>? = null,
    cardTypes: List<String> = CardFilterEngine.CANONICAL_CARD_TYPES
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var showAddCardSheet by remember { mutableStateOf(false) }
    var exportedTextDialog by remember { mutableStateOf<String?>(null) }
    var showImportTextDialog by remember { mutableStateOf(false) }
    var importTextInput by remember { mutableStateOf("") }
    var isCarouselMode by rememberSaveable { mutableStateOf(false) }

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
                                tint = if (isCarouselMode) HextechGoldLight else MaterialTheme.colorScheme.onSurface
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
                                    exportedTextDialog = onExportDeckText()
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (deckStats != null && !deckStats.deck.isGeneral) {
                FloatingActionButton(
                    onClick = { showAddCardSheet = true },
                    containerColor = HextechGold,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter une carte au deck")
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        if (deckStats == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = HextechGold)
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
                bottomPadding = 24.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (isGeneral) {
            val hasActiveFilters = remember(generalFilter, onlyOwnedInGeneral) {
                onlyOwnedInGeneral ||
                    generalFilter.searchQuery.isNotEmpty() ||
                    CardFilterEngine.activeFilterCount(generalFilter) > 0
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "deck_header", span = { GridItemSpan(maxLineSpan) }, contentType = "deck_header") {
                    DeckHeaderCard(
                        deckStats = deckStats,
                        isGeneral = true,
                        onlyOwnedInGeneral = onlyOwnedInGeneral,
                        onOnlyOwnedInGeneralChange = onOnlyOwnedInGeneralChange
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
                    items(visibleGeneralCards, key = { it.card.id }, contentType = { "card_grid_item" }) { item ->
                        RiftCardGridItem(
                            item = item,
                            showTotalOwnedPrice = onlyOwnedInGeneral,
                            onCardClick = { onCardClick(item.card.id) },
                            onIncrement = { onIncrementOwned(item) },
                            onDecrement = { onDecrementOwned(item) },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        } else {
            val deckAnalytics = remember(deckStats.cards, deckStats.ownedUniqueCount) {
                DeckAnalyticsCalculator.computeDeckAnalytics(
                    cards = deckStats.cards,
                    ownedUniqueCount = deckStats.ownedUniqueCount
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

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArcaneDomainPalette.headerRadialBrush(primaryStyle, secondaryStyle))
                    .padding(innerPadding)
            ) {
                item(key = "deck_header", contentType = "deck_header") {
                    DeckHeaderCard(
                        deckStats = deckStats,
                        isGeneral = false,
                        onlyOwnedInGeneral = false,
                        onOnlyOwnedInGeneralChange = {},
                        horizontalPadding = false,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                if (deckStats.cards.isNotEmpty()) {
                    item(key = "deck_analytics", contentType = "deck_analytics") {
                        DeckAnalyticsCard(
                            analytics = deckAnalytics,
                            ownedCount = deckStats.ownedUniqueCount,
                            totalCount = deckStats.totalCardsCount,
                            missingCostFormatted = missingCostText,
                            modifier = Modifier.widthIn(max = 720.dp)
                        )
                    }
                }

                if (deckStats.cards.isEmpty()) {
                    item(key = "empty_deck", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aucune carte dans ce deck spécialisé.\nAppuyez sur + pour ajouter des cartes uniques ou importez une decklist texte.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(deckStats.cards, key = { it.card.id }, contentType = { "deck_card_row" }) { item ->
                        SpecializedDeckCardRow(
                            item = item,
                            onClick = { onCardClick(item.card.id) },
                            onRemove = { onRemoveCardFromDeck(item.card.id) },
                            modifier = Modifier.widthIn(max = 720.dp)
                        )
                    }
                }
            }
        }
    }

    if (exportedTextDialog != null && deckStats != null) {
        val deckText = exportedTextDialog.orEmpty()
        AlertDialog(
            onDismissRequest = { exportedTextDialog = null },
            title = { Text("Exporter ${deckStats.deck.name}") },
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
                        clipboard.setPrimaryClip(ClipData.newPlainText(deckStats.deck.name, deckText))
                        onNotifyMessage("Decklist copiée dans le presse-papiers.", false)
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
                                    putExtra(Intent.EXTRA_SUBJECT, deckStats.deck.name)
                                    putExtra(Intent.EXTRA_TEXT, deckText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Partager le deck"))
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
                        text = "Collez vos lignes au format « 1x Nom (SET-NNN) » ou « 1x Nom ». Les doublons sont ignorés automatiquement (max 500 lignes).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importTextInput,
                        onValueChange = { importTextInput = it },
                        placeholder = { Text("1x Svellsongur (OGS-015)\n1x Blue Sentinel (OGN-005)") },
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

    if (showAddCardSheet && deckStats != null && !deckStats.deck.isGeneral) {
        val existingIds = remember(deckStats.cards) { deckStats.cards.map { it.card.id }.toSet() }
        val existingNames = remember(deckStats.cards) {
            deckStats.cards.map { it.card.baseCardName }.toSet()
        }

        AddCardToDeckBottomSheet(
            allCatalogCards = allCatalogCards,
            existingCardIds = existingIds,
            existingCleanNames = existingNames,
            enforceUniqueName = deckStats.deck.uniqueByCardName,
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
    modifier: Modifier = Modifier,
    horizontalPadding: Boolean = true
) {
    val prefix = if (deckStats.hasConvertedPrices) "~" else ""
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isGeneral) RunicTeal.copy(alpha = 0.55f) else HextechGold.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (horizontalPadding) 16.dp else 0.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isGeneral) "DECK GÉNÉRAL • TOUTES LES CARTES"
                        else "DECK SPÉCIALISÉ • 1 EXEMPLAIRE MAX / CARTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGeneral) RunicTeal else FoilPurple
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatCardCount(deckStats.totalCardsCount)} (${deckStats.ownedUniqueCount} possédées)",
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

            if (!isGeneral && deckStats.missingEstimatedCost > 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Manquantes estimées à $prefix${deckStats.displayCurrency.format(deckStats.missingEstimatedCost)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

@Composable
private fun SpecializedDeckCardRow(
    item: CardWithCollection,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val card = item.card
    val priceLabel = formatValuation(item.catalogUnitPrice, item.displayCurrency)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = card.imageUrl,
                contentDescription = null,
                contentScale = if (card.isLandscape) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .width(54.dp)
                    .aspectRatio(0.716f)
                    .cardImageFraming(card.imageUrl, RoundedCornerShape(8.dp), isLandscape = card.isLandscape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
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
                    text = "${card.displayNumber} • ${card.rarity}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (item.totalQuantity > 0) "Possédée (x${item.totalQuantity})" else "Non possédée",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.totalQuantity > 0) RunicTeal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PositiveGreen
                    )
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCardToDeckBottomSheet(
    allCatalogCards: List<CardWithCollection>,
    existingCardIds: Set<String>,
    existingCleanNames: Set<String>,
    enforceUniqueName: Boolean,
    onAddCard: (RiftCard) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var onlyOwned by remember { mutableStateOf(false) }

    val filtered by produceState(
        initialValue = emptyList(),
        key1 = allCatalogCards,
        key2 = query,
        key3 = onlyOwned
    ) {
        value = withContext(Dispatchers.Default) {
            val base = if (onlyOwned) allCatalogCards.filter { it.totalQuantity > 0 } else allCatalogCards
            CardFilterEngine.apply(
                source = base,
                filter = CatalogFilterState(
                    searchQuery = query,
                    sortOption = CollectionSortOption.SET_NUMBER
                ),
                isCollectionView = onlyOwned
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ajouter au deck spécialisé (sans doublon)",
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Nom, numéro ou texte...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Effacer la recherche")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyOwned,
                    onClick = { onlyOwned = !onlyOwned },
                    label = { Text("Mes cartes possédées") }
                )
                Text(
                    text = formatCardCount(filtered.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.card.id }, contentType = { "picker_card_row" }) { item ->
                    val alreadyExact = item.card.id in existingCardIds
                    val alreadyName = enforceUniqueName &&
                        item.card.baseCardName in existingCleanNames
                    val isBlocked = alreadyExact || alreadyName

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = item.card.imageUrl,
                                contentDescription = null,
                                contentScale = if (item.card.isLandscape) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier
                                    .width(42.dp)
                                    .aspectRatio(0.716f)
                                    .cardImageFraming(
                                        item.card.imageUrl,
                                        RoundedCornerShape(6.dp),
                                        isLandscape = item.card.isLandscape
                                    )
                                    .background(MaterialTheme.colorScheme.surface)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.card.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.card.displayNumber} • ${formatValuation(item.catalogUnitPrice, item.displayCurrency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isBlocked) {
                                Surface(
                                    color = HextechGold.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = HextechGoldLight,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (alreadyExact) "Ajoutée" else "Même nom",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HextechGoldLight
                                        )
                                    }
                                }
                            } else {
                                IconButton(onClick = { onAddCard(item.card) }) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Ajouter ${item.card.name} au deck",
                                        tint = HextechGold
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
