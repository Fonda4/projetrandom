package com.riftbound.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.DeckCardEntry
import com.riftbound.vault.domain.model.OpeningHandSimulator
import com.riftbound.vault.ui.components.CardArtworkImage
import com.riftbound.vault.ui.theme.regionChrome
import kotlin.math.roundToInt

/**
 * Informational statistical Opening Hand & Mulligan Simulator (hypergeometric odds + sample draw).
 */
@Composable
internal fun DeckSimulatorDialog(
    deckName: String,
    entries: List<DeckCardEntry>,
    onDismiss: () -> Unit
) {
    var hand by remember(entries) { mutableStateOf(OpeningHandSimulator.drawOpeningHand(entries)) }
    var selectedForMulligan by remember { mutableStateOf<Set<Int>>(emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Main de départ — $deckName") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Simulation statistique indicative sur ${hand.librarySize} cartes du Main Deck (tirage ${hand.handSize} cartes).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hand.librarySize == 0) {
                    Text(
                        text = "Ajoutez des cartes au Main Deck pour simuler une main d'ouverture.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = "Échantillon (touchez une carte pour la mulligan)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hand.drawnCards.forEachIndexed { idx, entry ->
                            val marked = idx in selectedForMulligan
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (marked) 2.dp else 1.dp,
                                    color = if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedForMulligan = if (marked) {
                                            selectedForMulligan - idx
                                        } else {
                                            selectedForMulligan + idx
                                        }
                                    }
                                    .semantics {
                                        selected = marked
                                        toggleableState = if (marked) ToggleableState.On else ToggleableState.Off
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CardArtworkImage(
                                        card = entry.item.card,
                                        contentDescription = entry.item.card.name,
                                        clipShape = RoundedCornerShape(6.dp),
                                        compactPlaceholder = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.716f)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = entry.item.card.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                hand = OpeningHandSimulator.drawOpeningHand(entries)
                                selectedForMulligan = emptySet()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Nouveau tirage")
                        }
                        if (selectedForMulligan.isNotEmpty()) {
                            Button(
                                onClick = {
                                    hand = OpeningHandSimulator.applyMulligan(hand, selectedForMulligan)
                                    selectedForMulligan = emptySet()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Mulligan (${selectedForMulligan.size})")
                            }
                        }
                    }

                    if (hand.categoryOdds.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Probabilités hypergéométriques",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        val posColor = MaterialTheme.regionChrome.positiveAccent
                        hand.categoryOdds.forEach { odds ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(odds.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "${odds.copiesInLibrary} ex. dans le Main Deck",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "≥ 1 : ${odds.atLeastOnePercent.roundToInt()} %",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = posColor
                                    )
                                    if (odds.copiesInLibrary >= 2) {
                                        Text(
                                            text = "≥ 2 : ${odds.atLeastTwoPercent.roundToInt()} %",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}
