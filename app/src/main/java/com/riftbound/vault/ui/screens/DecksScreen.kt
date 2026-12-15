package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.ui.components.formatCardCount

@Composable
fun DecksScreen(
    decks: List<DeckWithStats>,
    onOpenDeck: (String) -> Unit,
    onCreateDeck: (name: String, description: String, uniqueByCardName: Boolean, deckFormat: DeckFormat) -> Unit,
    onRenameDeck: (deckId: String, name: String, description: String, uniqueByCardName: Boolean, deckFormat: DeckFormat) -> Unit,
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
                            color = MaterialTheme.colorScheme.secondary,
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
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Singleton ou Construit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Aucun deck spécialisé pour l'instant",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Créez des decks Singleton ou Construit (zones Legend, Main Deck, Runes, Battlefields & Side).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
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
            containerColor = MaterialTheme.colorScheme.primary,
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
            initialFormat = DeckFormat.SINGLETON,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc, uniqueByName, fmt ->
                onCreateDeck(name, desc, uniqueByName, fmt)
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
            initialFormat = toEdit.deck.deckFormat,
            onDismiss = { editingDeck = null },
            onConfirm = { name, desc, uniqueByName, fmt ->
                onRenameDeck(toEdit.deck.id, name, desc, uniqueByName, fmt)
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
