package com.riftbound.vault.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.data.scan.CardScanImageRecognizer
import com.riftbound.vault.domain.model.CardScanMatchResult
import com.riftbound.vault.domain.model.RiftCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanCardUiState(
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val rawText: String = "",
    val candidates: List<RiftCard> = emptyList()
)

class ScanCardViewModel(
    private val recognizer: CardScanImageRecognizer,
    private val matchCard: suspend (String) -> CardScanMatchResult
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanCardUiState())
    val uiState: StateFlow<ScanCardUiState> = _uiState.asStateFlow()

    private val _cardMatched = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 1)
    val cardMatched: SharedFlow<String> = _cardMatched.asSharedFlow()

    fun createCameraImageUri(): Uri = recognizer.createCameraImageUri()

    fun processImage(uri: Uri) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isProcessing = true, errorMessage = null, rawText = "", candidates = emptyList())
            }
            try {
                val rawText = recognizer.recognize(uri)
                _uiState.update { it.copy(rawText = rawText) }
                when (val result = matchCard(rawText)) {
                    is CardScanMatchResult.Matched -> _cardMatched.tryEmit(result.card.id)
                    is CardScanMatchResult.Ambiguous -> _uiState.update {
                        it.copy(candidates = result.candidates)
                    }
                    CardScanMatchResult.Empty -> _uiState.update {
                        it.copy(errorMessage = "Aucun texte lisible. Réessayez avec une photo plus nette.")
                    }
                    CardScanMatchResult.NotFound -> _uiState.update {
                        it.copy(errorMessage = "Carte non reconnue. Vérifiez le nom ou le numéro printed.")
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Lecture impossible. Vérifiez la photo et réessayez.")
                }
            } finally {
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(isProcessing = false, errorMessage = message) }
    }

    fun reset() {
        _uiState.update { ScanCardUiState() }
    }

    class Factory(
        private val repository: CollectionRepository,
        private val recognizer: CardScanImageRecognizer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScanCardViewModel(recognizer) { rawText ->
                repository.matchScannedCard(rawText)
            } as T
        }
    }
}
