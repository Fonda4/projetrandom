package com.riftbound.vault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckZone
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.ui.components.CardArtworkImage
import com.riftbound.vault.ui.components.formatCardCount
import com.riftbound.vault.ui.components.formatValuation
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddCardToDeckBottomSheet(
    allCatalogCards: List<CardWithCollection>,
    existingQuantitiesById: Map<String, Int>,
    existingCleanNames: Set<String>,
    enforceUniqueName: Boolean,
    deckFormat: DeckFormat,
    onAddCard: (RiftCard, DeckZone) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var onlyOwned by remember { mutableStateOf(false) }
    var targetSideDeck by remember { mutableStateOf(false) }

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
                .fillMaxHeight(0.80f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (deckFormat == DeckFormat.CONSTRUCTED) {
                    "Ajouter au deck (Construit)"
                } else {
                    "Ajouter au deck spécialisé (sans doublon)"
                },
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Nom, numéro, artiste ou texte...") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = onlyOwned,
                        onClick = { onlyOwned = !onlyOwned },
                        label = { Text("Possédées") }
                    )
                    if (deckFormat == DeckFormat.CONSTRUCTED) {
                        FilterChip(
                            selected = targetSideDeck,
                            onClick = { targetSideDeck = !targetSideDeck },
                            label = { Text("Side Deck") }
                        )
                    }
                }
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
                    val curQty = existingQuantitiesById[item.card.id] ?: 0
                    val alreadyExact = curQty > 0
                    val alreadyName = enforceUniqueName && item.card.baseCardName in existingCleanNames
                    val isBlocked = deckFormat == DeckFormat.SINGLETON && (alreadyExact || alreadyName)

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
                            CardArtworkImage(
                                card = item.card,
                                contentDescription = null,
                                clipShape = RoundedCornerShape(6.dp),
                                compactPlaceholder = true,
                                modifier = Modifier
                                    .width(42.dp)
                                    .aspectRatio(0.716f)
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
                                    text = "${item.card.displayNumber} • ${formatValuation(item.catalogUnitPrice, item.displayCurrency)}" +
                                        if (curQty > 0 && deckFormat == DeckFormat.CONSTRUCTED) " • x$curQty dans deck" else "",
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
                                val resolvedZone = if (targetSideDeck && deckFormat == DeckFormat.CONSTRUCTED) {
                                    DeckZone.SIDE
                                } else {
                                    DeckZone.inferForCard(item.card)
                                }
                                IconButton(onClick = { onAddCard(item.card, resolvedZone) }) {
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
