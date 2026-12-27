@file:OptIn(ExperimentalMaterial3Api::class)

package com.riftbound.vault.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.ExhibitionDetail

@Composable
fun ExhibitionEditorScreen(
    exhibitionId: String?,
    exhibition: ExhibitionDetail?,
    catalogCards: List<CardWithCollection>,
    onBack: () -> Unit,
    onSave: (String, String, List<String>, String?) -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false
) {
    val isEditing = exhibitionId != null
    var title by rememberSaveable(exhibitionId) {
        mutableStateOf(exhibition?.exhibition?.title.orEmpty())
    }
    var description by rememberSaveable(exhibitionId) {
        mutableStateOf(exhibition?.exhibition?.description.orEmpty())
    }
    var selectedIds by rememberSaveable(exhibitionId) {
        mutableStateOf(exhibition?.cards?.map { it.card.id }.orEmpty())
    }
    var coverCardId by rememberSaveable(exhibitionId) {
        mutableStateOf(exhibition?.exhibition?.coverCardId)
    }

    val availableCards = remember(catalogCards, selectedIds) {
        catalogCards.filter { it.totalQuantity > 0 || it.card.id in selectedIds }
    }
    val selectedCards = selectedIds.mapNotNull { id ->
        availableCards.firstOrNull { it.card.id == id }?.card
    }

    val onCardCheckedChange: (String, Boolean) -> Unit = { cardId, checked ->
        selectedIds = if (checked) {
            if (cardId in selectedIds) selectedIds else selectedIds + cardId
        } else {
            selectedIds - cardId
        }
        if (!checked && coverCardId == cardId) {
            coverCardId = selectedIds.firstOrNull()
        }
    }
    val onMove: (Int, Int) -> Unit = { index, offset ->
        val target = index + offset
        if (target in selectedIds.indices) {
            selectedIds = selectedIds.toMutableList().apply {
                add(target, removeAt(index))
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Modifier l’exposition" else "Nouvelle exposition") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description ou légende") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Text(
                    text = "Cartes possédées",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (availableCards.isEmpty()) {
                item {
                    Text(
                        text = "Ajoute d’abord des cartes à ton classeur.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(availableCards, key = { "available_${it.card.id}" }) { item ->
                    val selected = item.card.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCardCheckedChange(item.card.id, !selected) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { checked ->
                                onCardCheckedChange(item.card.id, checked)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.card.name)
                            Text(
                                text = "${item.card.setLabel} • ${item.card.displayNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.totalQuantity <= 0) {
                                Text(
                                    text = "Actuellement absente du classeur",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item {
                HorizontalDivider()
                Text(
                    text = "Ordre et couverture",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Sélectionne la couverture avec le bouton radio, puis règle l’ordre.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selectedCards.isEmpty()) {
                item {
                    Text("Sélectionne au moins une carte.")
                }
            } else {
                items(selectedCards, key = { "selected_${it.id}" }) { card ->
                    val index = selectedIds.indexOf(card.id)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = coverCardId == card.id,
                            onClick = { coverCardId = card.id }
                        )
                        Text(
                            text = "${index + 1}. ${card.name}",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            enabled = index > 0,
                            onClick = { onMove(index, -1) }
                        ) {
                            Text("↑")
                        }
                        TextButton(
                            enabled = index < selectedIds.lastIndex,
                            onClick = { onMove(index, 1) }
                        ) {
                            Text("↓")
                        }
                    }
                }
            }
            item {
                Button(
                    enabled = !isSaving && title.isNotBlank() && selectedIds.isNotEmpty(),
                    onClick = {
                        onSave(
                            title.trim(),
                            description.trim(),
                            selectedIds,
                            coverCardId ?: selectedIds.first()
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isSaving) "Enregistrement…"
                        else if (isEditing) "Enregistrer"
                        else "Créer l’exposition"
                    )
                }
            }
        }
    }
}
