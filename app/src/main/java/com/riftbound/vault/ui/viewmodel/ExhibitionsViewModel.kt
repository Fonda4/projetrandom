package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.remote.suspendRunCatching
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.data.repository.ExhibitionRepository
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.ExhibitionDetail
import com.riftbound.vault.domain.model.ExhibitionSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExhibitionsViewModel(
    private val exhibitionRepository: ExhibitionRepository,
    collectionRepository: CollectionRepository
) : ViewModel() {

    private val _exhibitionsLoaded = MutableStateFlow(false)
    val exhibitionsLoaded: StateFlow<Boolean> = _exhibitionsLoaded.asStateFlow()

    val exhibitions: StateFlow<List<ExhibitionSummary>> = exhibitionRepository.observeExhibitions()
        .onEach { _exhibitionsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val catalogCards: StateFlow<List<CardWithCollection>> = collectionRepository
        .observeAllCardsWithCollection()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun observeExhibition(exhibitionId: String): Flow<ExhibitionDetail?> =
        exhibitionRepository.observeExhibition(exhibitionId)

    fun createExhibition(
        title: String,
        description: String,
        cardIds: List<String>,
        coverCardId: String?,
        onCreated: (String) -> Unit
    ) {
        launchSave("Impossible de créer l’exposition.") {
            val exhibitionId = exhibitionRepository.createExhibition(
                title = title,
                description = description,
                cardIds = cardIds,
                coverCardId = coverCardId
            )
            emitMessage("Exposition créée.")
            onCreated(exhibitionId)
        }
    }

    fun updateExhibition(
        exhibitionId: String,
        title: String,
        description: String,
        cardIds: List<String>,
        coverCardId: String?,
        onUpdated: () -> Unit
    ) {
        launchSave("Impossible de modifier l’exposition.") {
            exhibitionRepository.updateExhibition(
                exhibitionId = exhibitionId,
                title = title,
                description = description,
                cardIds = cardIds,
                coverCardId = coverCardId
            )
            emitMessage("Exposition mise à jour.")
            onUpdated()
        }
    }

    fun deleteExhibition(exhibitionId: String, onDeleted: () -> Unit) {
        launchSave("Impossible de supprimer l’exposition.") {
            exhibitionRepository.deleteExhibition(exhibitionId)
            emitMessage("Exposition supprimée.")
            onDeleted()
        }
    }

    private fun launchSave(errorMessage: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            if (_isSaving.value) return@launch
            _isSaving.value = true
            try {
                suspendRunCatching { action() }.onFailure { error ->
                    emitMessage(error.localizedMessage ?: errorMessage, isError = true)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        _snackbarEvents.tryEmit(UiSnackbarEvent(message = message, isError = isError))
    }

    class Factory(
        private val exhibitionRepository: ExhibitionRepository,
        private val collectionRepository: CollectionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExhibitionsViewModel(exhibitionRepository, collectionRepository) as T
    }
}
