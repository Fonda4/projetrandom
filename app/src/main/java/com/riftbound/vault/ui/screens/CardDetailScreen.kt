package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.data.remote.MarketplaceLinks
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceHistoryPoint
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.RelatedCardsBundle
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.RulesTextFormatter
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.domain.model.WatchlistAlert
import com.riftbound.vault.domain.model.WatchlistDirection
import com.riftbound.vault.ui.components.Card3DDragMode
import com.riftbound.vault.ui.components.Interactive3DCard
import com.riftbound.vault.ui.components.RulesTextComposeFormatter
import com.riftbound.vault.ui.components.RegionCrestBadge
import com.riftbound.vault.ui.components.cardHeroSharedElement
import com.riftbound.vault.ui.components.rememberCardImageRequest
import com.riftbound.vault.ui.components.formatDate
import com.riftbound.vault.ui.components.formatSignedMoneyDelta
import com.riftbound.vault.ui.components.formatTimestamp
import com.riftbound.vault.ui.components.formatValuation
import com.riftbound.vault.ui.components.friendlyPriceSourceLabel
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DangerRed
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.regionChrome
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetailScreen(
    detail: CardWithCollection?,
    defaultCardLanguage: CardLanguage,
    specializedDecks: List<DeckMembershipForCard>,
    onBack: () -> Unit,
    onAdjustCopy: (CardPrinting, CardCondition, CardLanguage, Int) -> Unit,
    onSaveCopy: (CardPrinting, CardCondition, CardLanguage, Int, Double?, String) -> Unit,
    onAddToDeck: (deckId: String, deckName: String) -> Unit,
    onRemoveFromDeck: (deckId: String, deckName: String) -> Unit,
    onCreateAndAddDeck: (name: String, uniqueByCardName: Boolean) -> Unit,
    onNotifyMessage: (message: String, isError: Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    sets: List<RiftSet> = emptyList(),
    priceHistory: List<PriceHistoryPoint> = emptyList(),
    watchlistAlerts: List<WatchlistAlert> = emptyList(),
    onUpsertWatchlistAlert: (CardPrinting, Double, CurrencyPreference, WatchlistDirection) -> Unit = { _, _, _, _ -> },
    onDeleteWatchlistAlert: (CardPrinting, WatchlistDirection) -> Unit = { _, _ -> },
    onSearchTagOrArtist: ((String) -> Unit)? = null,
    relatedCards: RelatedCardsBundle = RelatedCardsBundle(),
    onToggleFavorite: () -> Unit = {},
    onFilterByRegion: ((String) -> Unit)? = null,
    onFilterByChampion: ((String) -> Unit)? = null,
    onOpenCard: (String) -> Unit = {},
    onUpdateJournalNote: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val detailHazeState = rememberHazeState()
    var showZoomDialog by remember { mutableStateOf(false) }
    var editingCopy by remember { mutableStateOf<OwnedCopy?>(null) }
    var showAddVariantDialog by remember { mutableStateOf(false) }
    var showDeckPickerDialog by remember { mutableStateOf(false) }
    var showWatchlistDialog by remember { mutableStateOf(false) }

    val primaryStyle = remember(detail?.card?.domains) {
        detail?.card?.let { ArcaneDomainPalette.forCard(it) } ?: ArcaneDomainPalette.Neutral
    }
    val secondaryStyle = remember(detail?.card?.domains) {
        detail?.card?.domains?.getOrNull(1)?.let { ArcaneDomainPalette.forDomain(it) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = detail?.card?.name ?: "Détail carte",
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
                        if (detail != null) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFavorite()
                                }
                            ) {
                                Icon(
                                    imageVector = if (detail.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (detail.isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                                    tint = if (detail.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = { showWatchlistDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Configurer une alerte de prix",
                                    tint = if (watchlistAlerts.any { it.enabled }) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .background(ArcaneDomainPalette.headerRadialBrush(primaryStyle, secondaryStyle))
                .hazeSource(detailHazeState)
        ) { innerPadding ->
            if (detail == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Carte introuvable",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Cette carte n'existe pas ou a été supprimée.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onBack) {
                            Text("Retour")
                        }
                    }
                }
                return@Scaffold
            }

            val card = detail.card
            val matchingSet = remember(card.setId, sets) {
                sets.firstOrNull { it.setId.equals(card.setId, ignoreCase = true) }
            }
            val isHoloCard = card.isSignature || card.isOvernumbered || card.isAlternateArt ||
                detail.hasFoil || card.rarity.equals("Showcase", ignoreCase = true)

            val cardArtworkPane: @Composable (Modifier) -> Unit = { paneModifier ->
                Box(
                    modifier = paneModifier.background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryStyle.glow.copy(alpha = 0.28f),
                                primaryStyle.primary.copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        )
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Interactive3DCard(
                        imageUrl = card.imageUrl,
                        contentDescription = card.name,
                        isHolographic = isHoloCard,
                        enableGyroscope = !showZoomDialog,
                        dragMode = Card3DDragMode.HORIZONTAL_ONLY,
                        maxTiltDegrees = 18f,
                        onTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showZoomDialog = true
                        },
                        modifier = Modifier
                            .widthIn(max = if (card.isLandscape) 390.dp else 230.dp)
                            .heightIn(max = 320.dp)
                            .aspectRatio(if (card.isLandscape) 1.39f else 0.716f)
                            .cardHeroSharedElement(card.id)
                    ) {
                        Surface(
                            color = Color(0xD90A101F),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_auto_awesome),
                                    contentDescription = null,
                                    tint = MaterialTheme.regionChrome.navSelectedContent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "3D • Agrandir",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            val quickActionBar: @Composable () -> Unit = {
                val quickValuation = if (detail.totalQuantity > 0) detail.primaryOwnedValuation else detail.catalogUnitPrice
                val quickPrice = formatValuation(
                    valuation = quickValuation,
                    currency = detail.displayCurrency,
                    useTotalForOwned = detail.totalQuantity > 0
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, primaryStyle.glow.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val copy = detail.ownedCopies.firstOrNull { it.quantity > 0 }
                                    if (copy != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAdjustCopy(copy.printing, copy.condition, copy.language, -1)
                                    }
                                },
                                enabled = detail.totalQuantity > 0
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_remove),
                                    contentDescription = "Retirer 1 exemplaire"
                                )
                            }
                            Text(
                                text = "x${detail.totalQuantity}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (detail.totalQuantity > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val copy = detail.ownedCopies.firstOrNull()
                                    onAdjustCopy(
                                        copy?.printing ?: card.defaultPrinting,
                                        copy?.condition ?: CardCondition.NM,
                                        copy?.language ?: defaultCardLanguage,
                                        +1
                                    )
                                }
                            ) {
                                Surface(
                                    color = primaryStyle.primary.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, primaryStyle.glow.copy(alpha = 0.7f)),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Ajouter 1 exemplaire",
                                            tint = primaryStyle.glow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = quickPrice,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PositiveGreen
                            )
                            Text(
                                text = if (detail.totalQuantity > 0) "Total possédé" else "Cote unitaire",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val detailsBody: @Composable (Modifier) -> Unit = { bodyModifier ->
                val formattedRules = remember(card.rulesPlain) {
                    RulesTextComposeFormatter.formatAnnotated(card.rulesPlain)
                }
                val spokenRules = remember(card.rulesPlain) {
                    RulesTextFormatter.formatSpoken(card.rulesPlain)
                }
                val decksContaining = remember(specializedDecks) {
                    specializedDecks.filter { it.containsExactCard }
                }
                val lastFetch = remember(detail.prices) {
                    detail.prices.maxOfOrNull { it.fetchedAt }
                }
                val sourcesSummary = remember(detail.prices) {
                    detail.prices.map { friendlyPriceSourceLabel(it.source) }.distinct().joinToString(", ")
                }
                val hasConvertedPrices = remember(detail.prices, detail.displayCurrency) {
                    detail.prices.any { !it.currency.equals(detail.displayCurrency.code, ignoreCase = true) }
                }

                Column(
                    modifier = bodyModifier,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header info
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = card.name, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${card.setLabel} (${card.displayNumber}) • ${card.rarity}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MetadataBadge(card.cardType)
                            card.domains.forEach { domain -> DomainPillBadge(domain = domain) }
                            val resolvedRegion = card.resolvedRegion
                            val regionInfo = remember(resolvedRegion) {
                                resolvedRegion?.let { RuneterraRegionCatalog.findByKey(it) }
                            }
                            if (regionInfo != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .then(
                                            if (onFilterByRegion != null) {
                                                Modifier.clickable(role = Role.Button) { onFilterByRegion(regionInfo.key) }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        RegionCrestBadge(
                                            crestUrl = regionInfo.crestUrl,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            size = 15.dp
                                        )
                                        Text(
                                            text = regionInfo.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            card.energy?.let { MetadataBadge("Énergie $it") }
                            card.might?.let { MetadataBadge("Puissance $it") }
                            card.power?.let { MetadataBadge("Coût Power $it") }
                            if (card.isSignature) MetadataBadge("Signature", tint = MaterialTheme.colorScheme.tertiary)
                            if (card.isOvernumbered) MetadataBadge("Overnumbered", tint = MaterialTheme.colorScheme.tertiary)
                            if (card.isAlternateArt) MetadataBadge("Alternate Art", tint = MaterialTheme.colorScheme.tertiary)
                        }

                        // Clickable Champion, Tags & Artist chips
                        val championChip = card.supertype
                            ?.takeIf { it.equals("Champion", ignoreCase = true) || it.equals("Legend", ignoreCase = true) }
                            ?.let { card.baseCardName }
                        if (card.tags.isNotEmpty() || !card.artist.isNullOrBlank() || championChip != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                championChip?.let { champ ->
                                    ClickableFilterChipBadge(
                                        label = "Champion : $champ",
                                        accent = MaterialTheme.colorScheme.primary,
                                        enabled = onFilterByChampion != null,
                                        onClick = { onFilterByChampion?.invoke(champ) }
                                    )
                                }
                                card.tags.forEach { tag ->
                                    ClickableFilterChipBadge(
                                        label = "#$tag",
                                        accent = MaterialTheme.colorScheme.secondary,
                                        enabled = onSearchTagOrArtist != null,
                                        onClick = { onSearchTagOrArtist?.invoke(tag) }
                                    )
                                }
                                card.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                                    ClickableFilterChipBadge(
                                        label = "Illustration : $artist",
                                        accent = MaterialTheme.colorScheme.primary,
                                        enabled = onSearchTagOrArtist != null,
                                        onClick = { onSearchTagOrArtist?.invoke(artist) }
                                    )
                                }
                            }
                        }
                    }

                    // Dedicated Univers (Flavor + Artist) & Rules
                    if (formattedRules.isNotEmpty() || !card.flavorText.isNullOrBlank() || !card.artist.isNullOrBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.regionChrome.glassBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "UNIVERS & RÈGLES",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.semantics { heading() }
                                )
                                if (!card.flavorText.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "« ${card.flavorText} »",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                if (formattedRules.isNotEmpty()) {
                                    SelectionContainer {
                                        Text(
                                            text = formattedRules,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.semantics {
                                                contentDescription = spokenRules
                                            }
                                        )
                                    }
                                }
                                card.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                                    Text(
                                        text = "Illustré par $artist",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Galerie des Variantes (Alt Art / Overnumbered / Signature)
                    if (relatedCards.variants.isNotEmpty()) {
                        RelatedCardCarouselSection(
                            title = "GALERIE DES VARIANTES (${relatedCards.variants.size})",
                            cards = relatedCards.variants,
                            onCardClick = onOpenCard
                        )
                    }

                    // Owned Collection Management with Per-Variant ROI / P&L
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "MES EXEMPLAIRES",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Text(
                                        text = "${detail.totalQuantity} en possession",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Button(
                                    onClick = {
                                        editingCopy = null
                                        showAddVariantDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ajouter variante")
                                }
                            }

                            if (detail.ownedCopies.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onAdjustCopy(CardPrinting.NORMAL, CardCondition.NM, defaultCardLanguage, 1)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("+1 Normal (${defaultCardLanguage.code})")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onAdjustCopy(CardPrinting.FOIL, CardCondition.NM, defaultCardLanguage, 1)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("+1 Foil (${defaultCardLanguage.code})")
                                    }
                                }
                            } else {
                                detail.ownedCopies.forEach { copy ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val copyRoi = remember(copy, detail.prices, detail.displayCurrency, detail.eurPerUsdRate, detail.valuationBasis) {
                                        PriceValuationCalculator.evaluateCopyProfitLoss(
                                            card = card,
                                            copy = copy,
                                            prices = detail.prices,
                                            targetCurrency = detail.displayCurrency,
                                            eurPerUsdRate = detail.eurPerUsdRate,
                                            valuationBasis = detail.valuationBasis
                                        )
                                    }
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                editingCopy = copy
                                                showAddVariantDialog = true
                                            }
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(
                                                text = "${copy.printing.label} • ${copy.condition.code} • ${copy.language.code}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            val purchaseCurr = CurrencyPreference.fromCode(copy.purchaseCurrency)
                                            Text(
                                                text = if (copy.purchasePrice != null) {
                                                    "Achat : ${purchaseCurr.format(copy.purchasePrice)} / u • Appuyer pour éditer"
                                                } else {
                                                    "Appuyer pour saisir le coût d'achat"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (copyRoi != null) {
                                                val plColor = if (copyRoi.profitLoss >= 0.0) PositiveGreen else DangerRed
                                                val plStr = formatSignedMoneyDelta(
                                                    amount = copyRoi.profitLoss,
                                                    currency = detail.displayCurrency,
                                                    isConverted = copyRoi.isConverted
                                                )
                                                val pctSign = if (copyRoi.roiPercent >= 0.0) "+" else ""
                                                Text(
                                                    text = "P/L : $plStr ($pctSign${copyRoi.roiPercent.roundToInt()} %)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = plColor
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    onAdjustCopy(copy.printing, copy.condition, copy.language, -1)
                                                }
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_remove),
                                                    contentDescription = "Retirer 1 exemplaire ${copy.printing.label} ${copy.language.code}"
                                                )
                                            }
                                            Text(
                                                text = "${copy.quantity}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                            IconButton(
                                                onClick = {
                                                    onAdjustCopy(copy.printing, copy.condition, copy.language, 1)
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Ajouter 1 exemplaire ${copy.printing.label} ${copy.language.code}",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    JournalSection(
                        cardId = card.id,
                        note = detail.journalNote,
                        acquiredAt = detail.acquiredAt,
                        onSave = onUpdateJournalNote
                    )

                    // Price History Line Chart
                    PriceHistoryCard(
                        history = priceHistory,
                        preferredPrinting = card.defaultPrinting,
                        displayCurrency = detail.displayCurrency,
                        eurPerUsdRate = detail.eurPerUsdRate
                    )

                    // Resale Market Section
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PRIX DISPONIBLES À LA REVENTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.semantics { heading() }
                            )

                            if (detail.totalQuantity > 0) {
                                val ownedVal = detail.primaryOwnedValuation
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Valeur de vos ${detail.totalQuantity} exemplaires")
                                    Text(
                                        text = formatValuation(ownedVal, detail.displayCurrency, useTotalForOwned = true),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PositiveGreen
                                    )
                                }
                            }

                            if (detail.prices.isEmpty()) {
                                Text(
                                    text = "Aucune cotation automatique disponible pour cette carte pour le moment. Vérifiez directement sur Cardmarket ou TCGplayer ci-dessous.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                detail.prices.forEach { price ->
                                    ResalePriceRow(
                                        price = price,
                                        displayCurrency = detail.displayCurrency,
                                        eurPerUsdRate = detail.eurPerUsdRate
                                    )
                                }
                                Text(
                                    text = "Sources : $sourcesSummary • MàJ : ${formatTimestamp(lastFetch)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasConvertedPrices) {
                                    Text(
                                        text = "~ Indique un prix converti selon le taux USD → EUR configuré.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val ok = MarketplaceLinks.safeOpenExternalUrl(
                                            context,
                                            MarketplaceLinks.cardmarketSearchUrl(card, matchingSet)
                                        )
                                        if (!ok) {
                                            onNotifyMessage("Impossible d'ouvrir le navigateur pour Cardmarket.", true)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_open_in_new),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cardmarket")
                                }

                                Button(
                                    onClick = {
                                        val ok = MarketplaceLinks.safeOpenExternalUrl(
                                            context,
                                            MarketplaceLinks.tcgplayerUrl(card, detail.prices)
                                        )
                                        if (!ok) {
                                            onNotifyMessage("Impossible d'ouvrir le lien TCGplayer.", true)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_open_in_new),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("TCGplayer")
                                }
                            }
                        }
                    }

                    // Specialized Decks placement
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "DECKS SPÉCIALISÉS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = if (decksContaining.isEmpty()) {
                                        "Dans aucun deck spécialisé"
                                    } else {
                                        "Présente dans : ${decksContaining.joinToString(", ") {
                                            if (it.exactCardQuantity > 1) "${it.deck.name} (x${it.exactCardQuantity})" else it.deck.name
                                        }}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            OutlinedButton(onClick = { showDeckPickerDialog = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_layers),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Decks")
                            }
                        }
                    }

                    // Cartes liées (Champion / Région / Artiste)
                    if (relatedCards.sameChampion.isNotEmpty()) {
                        RelatedCardCarouselSection(
                            title = "MÊME CHAMPION (${card.baseCardName})",
                            cards = relatedCards.sameChampion,
                            onCardClick = onOpenCard
                        )
                    }
                    if (relatedCards.sameRegion.isNotEmpty()) {
                        val regionLabel = card.resolvedRegion?.let { RuneterraRegionCatalog.findByKey(it)?.displayName }
                            ?: card.resolvedRegion.orEmpty()
                        RelatedCardCarouselSection(
                            title = "MÊME RÉGION ($regionLabel)",
                            cards = relatedCards.sameRegion,
                            onCardClick = onOpenCard
                        )
                    }
                    if (relatedCards.sameArtist.isNotEmpty()) {
                        RelatedCardCarouselSection(
                            title = "MÊME ARTISTE (${card.artist.orEmpty()})",
                            cards = relatedCards.sameArtist,
                            onCardClick = onOpenCard
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isWide = maxWidth >= 600.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            cardArtworkPane(Modifier.fillMaxWidth())
                            quickActionBar()
                        }
                        detailsBody(
                            Modifier
                                .weight(0.58f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 28.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        cardArtworkPane(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        quickActionBar()
                        detailsBody(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (showZoomDialog && detail != null) {
            val card = detail.card
            val isHoloCard = card.isSignature || card.isOvernumbered || card.isAlternateArt ||
                detail.hasFoil || card.rarity.equals("Showcase", ignoreCase = true)
            ZoomableCardDialog(
                card = card,
                isHolographic = isHoloCard,
                hazeState = detailHazeState,
                accentColor = primaryStyle.glow,
                onDismiss = { showZoomDialog = false }
            )
        }
    }

    if (showDeckPickerDialog && detail != null) {
        SpecializedDeckPickerDialog(
            specializedDecks = specializedDecks,
            onAddToDeck = onAddToDeck,
            onRemoveFromDeck = onRemoveFromDeck,
            onCreateAndAddDeck = { name -> onCreateAndAddDeck(name, false) },
            onDismiss = { showDeckPickerDialog = false }
        )
    }

    if (showAddVariantDialog && detail != null) {
        AddVariantDialog(
            detail = detail,
            existingCopy = editingCopy,
            defaultPrinting = detail.card.defaultPrinting,
            defaultLanguage = defaultCardLanguage,
            defaultCurrency = detail.displayCurrency,
            onDismiss = {
                showAddVariantDialog = false
                editingCopy = null
            },
            onConfirm = { printing, condition, language, quantity, purchasePrice, purchaseCurrency ->
                onSaveCopy(printing, condition, language, quantity, purchasePrice, purchaseCurrency)
                showAddVariantDialog = false
                editingCopy = null
            }
        )
    }

    if (showWatchlistDialog && detail != null) {
        WatchlistAlertDialog(
            card = detail.card,
            defaultPrinting = detail.card.defaultPrinting,
            displayCurrency = detail.displayCurrency,
            currentMarketPrice = detail.catalogUnitPrice.unitPriceInDisplayCurrency,
            existingAlerts = watchlistAlerts,
            onUpsertAlert = onUpsertWatchlistAlert,
            onDeleteAlert = onDeleteWatchlistAlert,
            onDismiss = { showWatchlistDialog = false }
        )
    }
}

@Composable
internal fun JournalSection(
    cardId: String,
    note: String?,
    acquiredAt: Long?,
    onSave: (String) -> Unit
) {
    var draft by remember(cardId, note) { mutableStateOf(note.orEmpty()) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "JOURNAL DE LA CARTE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Date d’acquisition : ${formatDate(acquiredAt)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Note du journal") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
            Button(onClick = { onSave(draft) }) {
                Text("Enregistrer la note")
            }
        }
    }
}

@Composable
private fun RelatedCardCarouselSection(
    title: String,
    cards: List<CardWithCollection>,
    onCardClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cards, key = { it.card.id }) { item ->
                val related = item.card
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.regionChrome.glassBorder),
                    modifier = Modifier
                        .width(106.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onCardClick(related.id) }
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.716f)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            if (related.imageUrl.isNotBlank()) {
                                val relatedRequest = rememberCardImageRequest(
                                    rawUrl = related.imageUrl,
                                    tier = ImageQualityTier.THUMBNAIL
                                )
                                AsyncImage(
                                    model = relatedRequest,
                                    contentDescription = related.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(6.dp)) {
                            Text(
                                text = related.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = related.displayNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataBadge(
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ClickableFilterChipBadge(
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = if (enabled) 0.65f else 0.35f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}
