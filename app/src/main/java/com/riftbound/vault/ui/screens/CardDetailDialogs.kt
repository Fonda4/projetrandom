package com.riftbound.vault.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.WatchlistAlert
import com.riftbound.vault.domain.model.WatchlistDirection
import com.riftbound.vault.ui.components.Card3DDragMode
import com.riftbound.vault.ui.components.CardArtworkImage
import com.riftbound.vault.ui.components.Interactive3DCard
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.theme.DangerRed
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechNavy
import com.riftbound.vault.ui.theme.regionChrome
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials

@Composable
internal fun ZoomableCardDialog(
    card: RiftCard,
    isHolographic: Boolean,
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
                        accentColor.copy(alpha = 0.24f),
                        Color(0xDC050811)
                    )
                )
            )
            .safeDrawingPadding()
            .clickable { if (mode3D || scale <= 1.01f) onDismiss() }
    ) {
        val aspect = if (card.isLandscape) 1.39f else 0.716f
        val availW = (maxWidth - 48.dp).coerceAtLeast(120.dp)
        val availH = (maxHeight - 160.dp).coerceAtLeast(160.dp)
        val cardWidth = min(availW, availH * aspect)
        val maxPanX = ((scale - 1f) * constraints.maxWidth * 0.5f).coerceAtLeast(0f)
        val maxPanY = ((scale - 1f) * constraints.maxHeight * 0.5f).coerceAtLeast(0f)

        val transformState = rememberTransformableState { _, zoomChange, panChange, _ ->
            val oldScale = scale
            val nextScale = (oldScale * zoomChange).coerceIn(1f, 4f)
            val ratio = if (oldScale > 0f) nextScale / oldScale else 1f
            scale = nextScale
            offset = if (nextScale > 1.01f) {
                Offset(
                    x = (offset.x * ratio + panChange.x).coerceIn(-maxPanX, maxPanX),
                    y = (offset.y * ratio + panChange.y).coerceIn(-maxPanY, maxPanY)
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
                    imageUrl = card.imageUrl,
                    contentDescription = card.name,
                    isHolographic = isHolographic,
                    dragMode = Card3DDragMode.FREE_2D,
                    maxTiltDegrees = 24f,
                    qualityTier = ImageQualityTier.HD,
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
                CardArtworkImage(
                    card = card,
                    contentDescription = card.name,
                    clipShape = RoundedCornerShape(16.dp),
                    qualityTier = ImageQualityTier.HD,
                    modifier = Modifier
                        .width(cardWidth)
                        .aspectRatio(aspect)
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
                val modalChipColors = FilterChipDefaults.filterChipColors(
                    labelColor = Color(0xFFE2E8F0),
                    iconColor = Color(0xFFE2E8F0),
                    selectedContainerColor = accentColor.copy(alpha = 0.24f),
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                )
                FilterChip(
                    selected = mode3D,
                    onClick = { mode3D = true },
                    colors = modalChipColors,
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
                    colors = modalChipColors,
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
internal fun SpecializedDeckPickerDialog(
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
                    text = "Les decks Singleton limitent à 1 copie ; les decks Construit autorisent les exemplaires multiples.",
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
                        val isConstructed = membership.deck.deckFormat == DeckFormat.CONSTRUCTED
                        val sameNameBlocked = !isConstructed &&
                            membership.deck.uniqueByCardName &&
                            membership.containsSameBaseName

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
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(
                                        text = membership.deck.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${formatCardCount(membership.totalCardsCount)} • ${membership.deck.deckFormat.shortLabel}" +
                                            if (membership.exactCardQuantity > 0) " • x${membership.exactCardQuantity} dedans" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    isConstructed -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (membership.exactCardQuantity > 0) {
                                                TextButton(onClick = { onRemoveFromDeck(membership.deck.id, membership.deck.name) }) {
                                                    Text("Retirer", color = DangerRed)
                                                }
                                            }
                                            Button(
                                                onClick = { onAddToDeck(membership.deck.id, membership.deck.name) },
                                                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                                            ) {
                                                Text("+1")
                                            }
                                        }
                                    }
                                    membership.containsExactCard -> {
                                        TextButton(onClick = { onRemoveFromDeck(membership.deck.id, membership.deck.name) }) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Retirer")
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
                                            colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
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
internal fun AddVariantDialog(
    detail: CardWithCollection,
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

    val referenceMarket = remember(detail, printing, purchaseCurrency) {
        PriceValuationCalculator.evaluateUnitPrice(
            card = detail.card,
            printing = printing,
            prices = detail.prices,
            targetCurrency = purchaseCurrency,
            eurPerUsdRate = detail.eurPerUsdRate,
            valuationBasis = detail.valuationBasis
        )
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

                val marketRef = referenceMarket.unitPriceInDisplayCurrency
                if (marketRef != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cote actuelle : ${if (referenceMarket.isConvertedFromUsd) "~" else ""}${purchaseCurrency.format(marketRef)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.regionChrome.positiveAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = {
                                    purchasePriceText = String.format(java.util.Locale.US, "%.2f", marketRef)
                                }
                            ) {
                                Text("Appliquer", style = MaterialTheme.typography.labelSmall)
                            }
                        }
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
internal fun WatchlistAlertDialog(
    card: RiftCard,
    defaultPrinting: CardPrinting,
    displayCurrency: CurrencyPreference,
    currentMarketPrice: Double?,
    existingAlerts: List<WatchlistAlert>,
    onUpsertAlert: (CardPrinting, Double, CurrencyPreference, WatchlistDirection) -> Unit,
    onDeleteAlert: (CardPrinting, WatchlistDirection) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var printing by remember { mutableStateOf(defaultPrinting) }
    var direction by remember { mutableStateOf(WatchlistDirection.BELOW) }
    var thresholdText by remember {
        mutableStateOf(
            currentMarketPrice?.let { String.format(java.util.Locale.US, "%.2f", it) }.orEmpty()
        )
    }

    var permissionDeclinedHint by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDeclinedHint = !granted
        val threshold = thresholdText.trim().replace(',', '.').toDoubleOrNull()
        if (threshold != null && threshold > 0.0) {
            onUpsertAlert(printing, threshold, displayCurrency, direction)
            if (granted) onDismiss()
        }
    }

    val parsedThreshold = remember(thresholdText) {
        val cleaned = thresholdText.trim().replace(',', '.')
        cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000.0 }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alerte de prix — ${card.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Recevez une notification locale lors de la synchro quotidienne si la carte franchit votre seuil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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

                Text("Condition", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WatchlistDirection.entries.forEach { dir ->
                        FilterChip(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            label = { Text("${dir.symbol} ${dir.label}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Seuil (${displayCurrency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (permissionDeclinedHint) {
                    Text(
                        text = "Notifications Android refusées : l'alerte est enregistrée et suivie en interne, mais sans bannière système.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (existingAlerts.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Alertes actives", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    existingAlerts.forEach { alert ->
                        val c = CurrencyPreference.fromCode(alert.currency)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${alert.printing.label} ${alert.direction.symbol} ${c.format(alert.targetPrice)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(
                                onClick = { onDeleteAlert(alert.printing, alert.direction) }
                            ) {
                                Text("Suppr.", color = DangerRed)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedThreshold != null,
                onClick = {
                    val threshold = parsedThreshold ?: return@Button
                    val needsRuntimePerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    if (needsRuntimePerm) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpsertAlert(printing, threshold, displayCurrency, direction)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Activer l'alerte")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}
