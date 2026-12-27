package com.riftbound.vault.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riftbound.vault.ui.viewmodel.ScanCardViewModel

@Composable
fun ScanCardScreen(
    viewModel: ScanCardViewModel,
    onBack: () -> Unit,
    onCardSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri?.let(Uri::parse)
        cameraUri = null
        if (success && uri != null) viewModel.processImage(uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.processImage(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.cardMatched.collect { cardId -> onCardSelected(cardId) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour"
                )
            }
            Text(
                text = "Scanner une carte",
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Text(
            text = "Prenez une photo de la carte ou choisissez une image. La lecture est locale et ne modifie pas votre collection.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = {
                try {
                    val uri = viewModel.createCameraImageUri()
                    cameraUri = uri.toString()
                    cameraLauncher.launch(uri)
                } catch (_: Exception) {
                    viewModel.showError("Impossible de préparer la photo.")
                }
            },
            enabled = !state.isProcessing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Prendre une photo")
        }
        OutlinedButton(
            onClick = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            enabled = !state.isProcessing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Choisir dans la galerie")
        }

        if (state.isProcessing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Lecture de la carte…")
            }
        }

        state.errorMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (state.candidates.isNotEmpty()) {
            Text(
                text = "Plusieurs cartes correspondent :",
                style = MaterialTheme.typography.titleMedium
            )
            state.candidates.forEach { card ->
                OutlinedButton(
                    onClick = { onCardSelected(card.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${card.name} · ${card.displayNumber}")
                }
            }
        }

        if (state.rawText.isNotBlank() &&
            (state.candidates.isNotEmpty() || state.errorMessage != null)
        ) {
            Text("Texte lu :", style = MaterialTheme.typography.labelLarge)
            Text(
                text = state.rawText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
