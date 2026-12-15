package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.DomainPillBadge
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.PositiveGreen
import com.riftbound.vault.ui.theme.RunicTeal
import kotlin.math.roundToInt

@Composable
fun DecksScreen(
    decks: List<DeckWithStats>,
    onOpenDeck: (String) -> Unit,
    onCreateDeck: (name: String, description: String, uniqueByCardName: Boolean) -> Unit,
    onRenameDeck: (deckId: String, name: String, description: String, uniqueByCardName: Boolean) -> Unit,
    onDeleteDeck: (String) -> Unit,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 104.dp
) {
    val haptics = LocalHapticFeedback.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingDeck by remember { mutableStateOf<DeckWithStats?>(null) }
    var deckPendingDelete by remember { mutableStateOf<DeckWithStats?>(null) }

    val generalDeck = remember(decks) { decks.firstOrNull { it.deck.isGeneral } }
    val specializedDecks = remember(decks) { decks.filter { !it.deck.isGeneral } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topContentPadding + 8.dp,
                bottom = bottomContentPadding + 72.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            if (generalDeck != null) {
                item(key = generalDeck.deck.id, contentType = "general_deck") {
                    Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        Text(
                            text = "DECK GÉNÉRAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = RunicTeal,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        GeneralDeckCard(
                            stats = generalDeck,
                            onClick = { onOpenDeck(generalDeck.deck.id) }
                        )
                    }
                }
            }

            item(key = "specialized_header", contentType = "section_header") {
                Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DECKS SPÉCIALISÉS (${specializedDecks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = HextechGold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "1 exemplaire max / carte",
                            style = MaterialTheme.typography.labelSmall,
                            color = FoilPurple
                        )
                    }
                }
            }

            if (specializedDecks.isEmpty()) {
                item(key = "empty_decks", contentType = "empty_decks") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_layers),
                                contentDescription = null,
                                tint = HextechGold,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Aucun deck spécialisé pour l'instant",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Créez plusieurs decks thématiques. Chaque carte ne peut être ajoutée qu'une seule fois dans un même deck spécialisé.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = HextechGold)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nouveau deck spécialisé")
                            }
                        }
                    }
                }
            } else {
                items(specializedDecks, key = { it.deck.id }, contentType = { "specialized_deck" }) { deckStats ->
                    SpecializedDeckCard(
                        stats = deckStats,
                        onClick = { onOpenDeck(deckStats.deck.id) },
                        onEdit = { editingDeck = deckStats },
                        onDelete = { deckPendingDelete = deckStats },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showCreateDialog = true
            },
            containerColor = HextechGold,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomContentPadding + 6.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Créer un deck spécialisé")
        }
    }

    if (showCreateDialog) {
        DeckEditorDialog(
            title = "Nouveau deck spécialisé",
            initialName = "",
            initialDescription = "",
            initialUniqueByName = false,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc, uniqueByName ->
                onCreateDeck(name, desc, uniqueByName)
                showCreateDialog = false
            }
        )
    }

    val toEdit = editingDeck
    if (toEdit != null) {
        DeckEditorDialog(
            title = "Modifier le deck",
            initialName = toEdit.deck.name,
            initialDescription = toEdit.deck.description,
            initialUniqueByName = toEdit.deck.uniqueByCardName,
            onDismiss = { editingDeck = null },
            onConfirm = { name, desc, uniqueByName ->
                onRenameDeck(toEdit.deck.id, name, desc, uniqueByName)
                editingDeck = null
            }
        )
    }

    val toDelete = deckPendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deckPendingDelete = null },
            title = { Text("Supprimer ce deck ?") },
            text = {
                Text(
                    "Le deck « ${toDelete.deck.name} » (${formatCardCount(toDelete.totalCardsCount)}) sera définitivement supprimé. Vos cartes possédées dans le classeur resteront intactes."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDeck(toDelete.deck.id)
                        deckPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { deckPendingDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun GeneralDeckCard(
    stats: DeckWithStats,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val bgBrush = remember { ArcaneDomainPalette.deckCardBackgroundBrush(emptyList(), isGeneral = true) }
    val borderBrush = remember { ArcaneDomainPalette.deckCardBorderBrush(emptyList(), isGeneral = true) }
    val completion = if (stats.totalCardsCount > 0) {
        (stats.ownedUniqueCount.toFloat() / stats.totalCardsCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.5.dp, borderBrush),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = RunicTeal.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RunicTeal.copy(alpha = 0.55f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_all_inclusive),
                            contentDescription = null,
                            tint = RunicTeal
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stats.deck.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatCardCount(stats.totalCardsCount)} au total • ${stats.ownedUniqueCount} possédées",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = RunicTeal
                )
            }
            if (stats.totalCardsCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { completion },
                    color = RunicTeal,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
private fun SpecializedDeckCard(
    stats: DeckWithStats,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val prefix = if (stats.hasConvertedPrices) "~" else ""
    val dominantDomains = remember(stats.cards) {
        DeckAnalyticsCalculator.computeDominantDomains(stats.cards)
    }
    val primaryStyle = remember(dominantDomains) {
        ArcaneDomainPalette.forDomains(dominantDomains)
    }
    val bgBrush = remember(dominantDomains) {
        ArcaneDomainPalette.deckCardBackgroundBrush(dominantDomains, isGeneral = false)
    }
    val borderBrush = remember(dominantDomains) {
        ArcaneDomainPalette.deckCardBorderBrush(dominantDomains, isGeneral = false)
    }
    val previewCards = remember(stats.cards) {
        stats.cards
            .sortedByDescending { item ->
                when {
                    item.card.cardType.contains("Legend", ignoreCase = true) -> 3
                    item.card.supertype?.contains("Champion", ignoreCase = true) == true -> 2
                    else -> 1
                }
            }
            .take(3)
    }
    val completion = if (stats.totalCardsCount > 0) {
        (stats.ownedUniqueCount.toFloat() / stats.totalCardsCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.4.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (previewCards.isNotEmpty()) {
                    DeckMiniCardFan(cards = previewCards)
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stats.deck.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stats.deck.description.isNotBlank()) {
                        Text(
                            text = stats.deck.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (dominantDomains.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            dominantDomains.forEach { d -> DomainPillBadge(domain = d) }
                        }
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Modifier ${stats.deck.name}",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_outline),
                        contentDescription = "Supprimer ${stats.deck.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pct = (completion * 100f).roundToInt()
                Text(
                    text = "${formatCardCount(stats.totalCardsCount)} • ${stats.ownedUniqueCount} possédées ($pct%)",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "$prefix${stats.displayCurrency.format(stats.estimatedTotalValue)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PositiveGreen
                )
            }

            if (stats.totalCardsCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { completion },
                    color = if (stats.ownedUniqueCount == stats.totalCardsCount) PositiveGreen else primaryStyle.glow,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            if (stats.missingEstimatedCost > 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reste à acquérir : $prefix${stats.displayCurrency.format(stats.missingEstimatedCost)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HextechGoldLight
                )
            }

            if (stats.deck.uniqueByCardName) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Strict : 1 seul exemplaire par nom de carte (tous arts confondus)",
                    style = MaterialTheme.typography.labelSmall,
                    color = FoilPurple
                )
            }
        }
    }
}

@Composable
private fun DeckMiniCardFan(cards: List<CardWithCollection>) {
    val angles = listOf(-9f, 0f, 9f)
    val xOffsets = listOf(0.dp, 12.dp, 24.dp)
    Box(
        modifier = Modifier
            .width(64.dp)
            .height(58.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        cards.forEachIndexed { idx, item ->
            AsyncImage(
                model = item.card.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = xOffsets.getOrElse(idx) { 0.dp })
                    .size(width = 36.dp, height = 50.dp)
                    .graphicsLayer {
                        rotationZ = angles.getOrElse(idx) { 0f }
                    }
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
private fun DeckEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    initialUniqueByName: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String, uniqueByCardName: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    var uniqueByName by remember { mutableStateOf(initialUniqueByName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Nom du deck (ex. Vi Aggro)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text("Description (optionnelle)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Bloquer aussi les arts alternatifs du même nom",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Par défaut, chaque carte unique ne peut être ajoutée qu'une fois.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uniqueByName,
                        onCheckedChange = { uniqueByName = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, description, uniqueByName) },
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
