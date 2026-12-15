package com.riftbound.vault.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.data.remote.MarketplaceLinks
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.domain.model.RulesTextFormatter
import com.riftbound.vault.ui.components.Card3DDragMode
import com.riftbound.vault.ui.components.Interactive3DCard
import com.riftbound.vault.ui.components.cardHeroSharedElement
import com.riftbound.vault.ui.components.cardImageFraming
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatTimestamp
import com.riftbound.vault.ui.components.formatValuation
import com.riftbound.vault.ui.components.friendlyPriceSourceLabel
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechNavy
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val detailHazeState = rememberHazeState()
    var showZoomDialog by remember { mutableStateOf(false) }
    var editingCopy by remember { mutableStateOf<OwnedCopy?>(null) }
    var showAddVariantDialog by remember { mutableStateOf(false) }
    var showDeckPickerDialog by remember { mutableStateOf(false) }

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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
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
                CircularProgressIndicator(color = HextechGold)
            }
            return@Scaffold
        }

        val card = detail.card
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
                        .widthIn(max = if (card.isLandscape) 420.dp else 320.dp)
                        .fillMaxWidth()
                        .aspectRatio(if (card.isLandscape) 1.39f else 0.716f)
                        .cardHeroSharedElement(card.id)
                ) {
                    Surface(
                        color = Color(0xCC0A101F),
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
                                tint = HextechGold,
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

        val detailsBody: @Composable (Modifier) -> Unit = { bodyModifier ->
            val formattedRules = remember(card.rulesPlain) {
                RulesTextFormatter.formatAnnotated(card.rulesPlain)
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        card.energy?.let { MetadataBadge("Énergie $it") }
                        card.might?.let { MetadataBadge("Puissance $it") }
                        card.power?.let { MetadataBadge("Coût Power $it") }
                        if (card.isSignature) MetadataBadge("Signature", tint = FoilPurple)
                        if (card.isOvernumbered) MetadataBadge("Overnumbered", tint = FoilPurple)
                        if (card.isAlternateArt) MetadataBadge("Alternate Art", tint = FoilPurple)
                    }
                }

                // Rules & Flavor
                if (formattedRules.isNotEmpty() || !card.flavorText.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                            if (!card.flavorText.isNullOrBlank()) {
                                Text(
                                    text = card.flavorText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!card.artist.isNullOrBlank()) {
                                Text(
                                    text = "Illustration : ${card.artist}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Owned Collection Management
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, HextechGold.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "MES EXEMPLAIRES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HextechGold,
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
                                colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingCopy = copy
                                            showAddVariantDialog = true
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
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
                                                tint = HextechGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Resale Market Section
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RunicTeal.copy(alpha = 0.45f))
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
                            color = RunicTeal,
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
                                        MarketplaceLinks.cardmarketSearchUrl(card)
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
                                colors = ButtonDefaults.buttonColors(containerColor = RunicTeal),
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
                    border = BorderStroke(1.dp, FoilPurple.copy(alpha = 0.45f))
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
                                color = FoilPurple,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = if (decksContaining.isEmpty()) {
                                    "Dans aucun deck spécialisé"
                                } else {
                                    "Présente dans : ${decksContaining.joinToString(", ") { it.deck.name }}"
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
                    cardArtworkPane(
                        Modifier
                            .widthIn(max = 360.dp)
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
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
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    cardArtworkPane(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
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
            imageUrl = card.imageUrl,
            contentDescription = card.name,
            isHolographic = isHoloCard,
            isLandscape = card.isLandscape,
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
            onCreateAndAddDeck = { name ->
                onCreateAndAddDeck(name, false)
            },
            onDismiss = { showDeckPickerDialog = false }
        )
    }

    if (showAddVariantDialog && detail != null) {
        AddVariantDialog(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResalePriceRow(
    price: ResalePrice,
    displayCurrency: CurrencyPreference,
    eurPerUsdRate: Double
) {
    fun fmt(raw: Double?): String {
        if (raw == null) return "—"
        val (converted, wasConverted) = PriceValuationCalculator.convertAmount(
            amount = raw,
            fromCurrency = price.currency,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
        return (if (wasConverted) "~" else "") + displayCurrency.format(converted)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    Text(
                        text = "Finition ${price.printing.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (price.printing == CardPrinting.FOIL) FoilPurple else MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = friendlyPriceSourceLabel(price.source),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Marché : ${fmt(price.marketPrice)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PositiveGreen
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Min : ${fmt(price.lowPrice)}", style = MaterialTheme.typography.labelSmall)
                Text("Médian : ${fmt(price.midPrice)}", style = MaterialTheme.typography.labelSmall)
                Text("Max : ${fmt(price.highPrice)}", style = MaterialTheme.typography.labelSmall)
            }
            val hasLiquidity = price.lowestWithShipping != null ||
                price.listingsCount != null ||
                price.lastSalePrice != null
            if (hasLiquidity) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    price.lowestWithShipping?.let { shipped ->
                        Text(
                            text = "Livré dès : ${fmt(shipped)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RunicTeal
                        )
                    }
                    price.listingsCount?.let { count ->
                        Text(
                            text = if (count <= 1) "$count annonce" else "$count annonces",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    price.lastSalePrice?.let { sale ->
                        val dateSuffix = price.lastSaleDate?.take(10)?.let { " ($it)" } ?: ""
                        Text(
                            text = "Dernière vente : ${fmt(sale)}$dateSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableCardDialog(
    imageUrl: String,
    contentDescription: String,
    isHolographic: Boolean,
    isLandscape: Boolean,
    hazeState: HazeState,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    var mode3D by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    BackHandler(onBack = onDismiss)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = HazeMaterials.ultraThin(containerColor = HextechNavy)
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        Color(0xD6050811)
                    )
                )
            )
            .safeDrawingPadding()
            .clickable { if (mode3D || scale == 1f) onDismiss() }
    ) {
            val aspect = if (isLandscape) 1.39f else 0.716f
            val availW = (maxWidth - 48.dp).coerceAtLeast(120.dp)
            val availH = (maxHeight - 160.dp).coerceAtLeast(160.dp)
            val cardWidth = min(availW, availH * aspect)
            val maxPanX = ((scale - 1f) * constraints.maxWidth * 0.5f).coerceAtLeast(0f)
            val maxPanY = ((scale - 1f) * constraints.maxHeight * 0.5f).coerceAtLeast(0f)

            val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
                val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                scale = nextScale
                offset = if (nextScale > 1f) {
                    Offset(
                        x = (offset.x + offsetChange.x).coerceIn(-maxPanX, maxPanX),
                        y = (offset.y + offsetChange.y).coerceIn(-maxPanY, maxPanY)
                    )
                } else {
                    Offset.Zero
                }
            }

            if (mode3D) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Interactive3DCard(
                        imageUrl = imageUrl,
                        contentDescription = contentDescription,
                        isHolographic = isHolographic,
                        dragMode = Card3DDragMode.FREE_2D,
                        maxTiltDegrees = 24f,
                        modifier = Modifier
                            .width(cardWidth)
                            .aspectRatio(aspect)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(cardWidth)
                            .aspectRatio(aspect)
                            .cardImageFraming(imageUrl, RoundedCornerShape(16.dp), isLandscape = isLandscape)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                            .transformable(state = transformState)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (mode3D) "Glissez la carte pour incliner en 3D" else "Pincez ou double-tapez pour zoomer",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = mode3D,
                        onClick = { mode3D = true },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_auto_awesome),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Effet 3D") }
                    )
                    FilterChip(
                        selected = !mode3D,
                        onClick = {
                            mode3D = false
                            scale = 1f
                            offset = Offset.Zero
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_zoom_in),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Zoom") }
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Fermer l'aperçu plein écran", tint = Color.White)
            }
        }
}

@Composable
private fun SpecializedDeckPickerDialog(
    specializedDecks: List<DeckMembershipForCard>,
    onAddToDeck: (deckId: String, deckName: String) -> Unit,
    onRemoveFromDeck: (deckId: String, deckName: String) -> Unit,
    onCreateAndAddDeck: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var newDeckName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter à un deck spécialisé") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Règle : 1 exemplaire maximum de la même carte par deck spécialisé.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FoilPurple
                )
                if (specializedDecks.isEmpty()) {
                    Text(
                        text = "Aucun deck spécialisé créé. Créez-en un ci-dessous :",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    specializedDecks.forEach { membership ->
                        val sameNameBlocked = membership.deck.uniqueByCardName && membership.containsSameBaseName

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = membership.deck.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = formatCardCount(membership.totalCardsCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    membership.containsExactCard -> {
                                        TextButton(onClick = { onRemoveFromDeck(membership.deck.id, membership.deck.name) }) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Ajoutée (Retirer)")
                                        }
                                    }
                                    sameNameBlocked -> {
                                        Text(
                                            text = "Même nom déjà présent",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FoilPurple
                                        )
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onAddToDeck(membership.deck.id, membership.deck.name) },
                                            colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
                                        ) {
                                            Text("Ajouter")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newDeckName,
                        onValueChange = { if (it.length <= 80) newDeckName = it },
                        label = { Text("Nouveau deck...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newDeckName.isNotBlank()) {
                                onCreateAndAddDeck(newDeckName)
                                newDeckName = ""
                            }
                        },
                        enabled = newDeckName.isNotBlank(),
                        modifier = Modifier.semantics {
                            contentDescription = "Créer le deck et ajouter la carte"
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVariantDialog(
    existingCopy: OwnedCopy?,
    defaultPrinting: CardPrinting,
    defaultLanguage: CardLanguage,
    defaultCurrency: CurrencyPreference,
    onDismiss: () -> Unit,
    onConfirm: (CardPrinting, CardCondition, CardLanguage, Int, Double?, String) -> Unit
) {
    var printing by remember(existingCopy) { mutableStateOf(existingCopy?.printing ?: defaultPrinting) }
    var condition by remember(existingCopy) { mutableStateOf(existingCopy?.condition ?: CardCondition.NM) }
    var language by remember(existingCopy) { mutableStateOf(existingCopy?.language ?: defaultLanguage) }
    var quantity by remember(existingCopy) { mutableIntStateOf(existingCopy?.quantity ?: 1) }
    var purchaseCurrency by remember(existingCopy) {
        mutableStateOf(
            existingCopy?.purchaseCurrency?.let { CurrencyPreference.fromCode(it) } ?: defaultCurrency
        )
    }
    var purchasePriceText by remember(existingCopy) {
        mutableStateOf(existingCopy?.purchasePrice?.toString().orEmpty())
    }

    val parsedPriceResult = remember(purchasePriceText) {
        val cleaned = purchasePriceText.trim().replace(',', '.')
        if (cleaned.isEmpty()) {
            null to false
        } else {
            val value = cleaned.toDoubleOrNull()
            if (value == null || !value.isFinite() || value < 0.0 || value > 1_000_000.0) {
                null to true
            } else {
                value to false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingCopy != null) "Modifier l'exemplaire" else "Ajouter / Modifier un exemplaire")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Finition", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardPrinting.entries.forEach { p ->
                        FilterChip(
                            selected = printing == p,
                            onClick = { printing = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                Text("État", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardCondition.entries.forEach { c ->
                        FilterChip(
                            selected = condition == c,
                            onClick = { condition = c },
                            label = { Text(c.code) }
                        )
                    }
                }

                Text("Langue", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardLanguage.entries.forEach { l ->
                        FilterChip(
                            selected = language == l,
                            onClick = { language = l },
                            label = { Text(l.code) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Quantité", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (quantity > 1) quantity-- }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_remove),
                                contentDescription = "Diminuer la quantité"
                            )
                        }
                        Text(
                            text = "$quantity",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { if (quantity < 99_999) quantity++ }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Augmenter la quantité"
                            )
                        }
                    }
                }

                Text("Devise d'achat", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyPreference.entries.forEach { curr ->
                        FilterChip(
                            selected = purchaseCurrency == curr,
                            onClick = { purchaseCurrency = curr },
                            label = { Text("${curr.code} (${curr.symbol})") }
                        )
                    }
                }

                OutlinedTextField(
                    value = purchasePriceText,
                    onValueChange = { purchasePriceText = it },
                    label = { Text("Prix d'achat unitaire (${purchaseCurrency.symbol}, optionnel)") },
                    isError = parsedPriceResult.second,
                    supportingText = if (parsedPriceResult.second) {
                        { Text("Entrez un montant positif valide (ex. 12.50).") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !parsedPriceResult.second,
                onClick = {
                    onConfirm(
                        printing,
                        condition,
                        language,
                        quantity,
                        parsedPriceResult.first,
                        purchaseCurrency.code
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
