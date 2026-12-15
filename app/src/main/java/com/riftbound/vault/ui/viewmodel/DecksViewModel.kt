package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.remote.suspendRunCatching
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.OwnershipFilter
import com.riftbound.vault.domain.model.RiftCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class DecksViewModel(
    private val repository: CollectionRepository,
    autoEnsureGeneral: Boolean = true
) : ViewModel() {

    val decks: StateFlow<List<DeckWithStats>> = repository.observeDecksWithStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allCatalogCards: StateFlow<List<CardWithCollection>> = repository.observeAllCardsWithCollection()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _generalDeckFilter = MutableStateFlow(CatalogFilterState(sortOption = CollectionSortOption.SET_NUMBER))
    val generalDeckFilter: StateFlow<CatalogFilterState> = _generalDeckFilter.asStateFlow()

    private val _onlyOwnedInGeneral = MutableStateFlow(false)
    val onlyOwnedInGeneral: StateFlow<Boolean> = _onlyOwnedInGeneral.asStateFlow()

    private val debouncedGeneralDeckFilter = combine(
        _generalDeckFilter.map { it.copy(searchQuery = "") }.distinctUntilChanged(),
        _generalDeckFilter.map { it.searchQuery }.distinctUntilChanged().debounce { q -> if (q.isEmpty()) 0L else 150L }
    ) { criteria, query ->
        criteria.copy(searchQuery = query)
    }.distinctUntilChanged()

    val generalDeckCards: StateFlow<List<CardWithCollection>> = combine(
        allCatalogCards,
        debouncedGeneralDeckFilter,
        _onlyOwnedInGeneral
    ) { cards, filter, onlyOwned ->
        val base = if (onlyOwned) cards.filter { it.totalQuantity > 0 } else cards
        val effectiveFilter = if (onlyOwned && filter.ownershipFilter == OwnershipFilter.MISSING) {
            filter.copy(ownershipFilter = OwnershipFilter.ALL)
        } else {
            filter
        }
        CardFilterEngine.apply(base, effectiveFilter, isCollectionView = onlyOwned)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    init {
        if (autoEnsureGeneral) {
            viewModelScope.launch {
                repository.ensureGeneralDeck()
            }
        }
    }

    fun observeDeck(deckId: String): Flow<DeckWithStats?> =
        decks.map { list -> list.firstOrNull { it.deck.id == deckId } }

    fun updateGeneralDeckFilter(transform: (CatalogFilterState) -> CatalogFilterState) {
        _generalDeckFilter.update(transform)
    }

    fun setOnlyOwnedInGeneral(onlyOwned: Boolean) {
        _onlyOwnedInGeneral.value = onlyOwned
        if (onlyOwned && _generalDeckFilter.value.ownershipFilter == OwnershipFilter.MISSING) {
            _generalDeckFilter.update { it.copy(ownershipFilter = OwnershipFilter.ALL) }
        }
    }

    fun createDeck(
        name: String,
        description: String,
        uniqueByCardName: Boolean,
        onCreated: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val id = repository.createSpecializedDeck(
                name = name,
                description = description,
                uniqueByCardName = uniqueByCardName
            )
            emitFeedback("Deck spécialisé « ${name.trim().ifEmpty { "Nouveau Deck" }} » créé.")
            onCreated?.invoke(id)
        }
    }

    fun renameDeck(deckId: String, name: String, description: String, uniqueByCardName: Boolean) {
        viewModelScope.launch {
            repository.renameDeck(deckId, name, description, uniqueByCardName)
            emitFeedback("Deck mis à jour.")
        }
    }

    fun deleteDeck(deckId: String) {
        viewModelScope.launch {
            repository.deleteSpecializedDeck(deckId)
            emitFeedback("Deck supprimé.")
        }
    }

    fun addCardToDeck(deckId: String, card: RiftCard) {
        viewModelScope.launch {
            val result = repository.addCardToSpecializedDeck(deckId, card)
            val msg = when (result) {
                DeckAddResult.Added -> "« ${card.name} » ajoutée au deck."
                DeckAddResult.AlreadyInDeck ->
                    "Impossible : « ${card.name} » est déjà dans ce deck spécialisé."
                DeckAddResult.SameNameAlreadyInDeck ->
                    "Impossible : une carte du nom « ${card.cleanName} » est déjà dans ce deck."
                DeckAddResult.CannotEditGeneralDeck ->
                    "Le Deck Général contient automatiquement toutes les cartes."
                DeckAddResult.DeckNotFound ->
                    "Deck introuvable."
            }
            emitFeedback(msg, isError = result != DeckAddResult.Added)
        }
    }

    fun removeCardFromDeck(deckId: String, cardId: String) {
        viewModelScope.launch {
            repository.removeCardFromSpecializedDeck(deckId, cardId)
        }
    }

    suspend fun exportDeckAsText(deckId: String): String = repository.exportDeckAsText(deckId)

    fun importDeckFromText(deckId: String, rawText: String) {
        viewModelScope.launch {
            suspendRunCatching {
                val report = repository.importDeckFromText(deckId, rawText)
                val msg = buildString {
                    append("${report.addedCount} carte(s) ajoutée(s)")
                    if (report.blockedDuplicateCount > 0) {
                        append(", ${report.blockedDuplicateCount} doublon(s) ignoré(s)")
                    }
                    if (report.unmatchedLines.isNotEmpty()) {
                        val preview = report.unmatchedLines.take(3).joinToString(" ; ")
                        append(", ${report.unmatchedLines.size} non reconnue(s) ($preview)")
                    }
                    if (report.truncatedLinesCount > 0) {
                        append(", ${report.truncatedLinesCount} ligne(s) ignorée(s) au-delà de la limite")
                    }
                    append(".")
                }
                emitFeedback(msg)
            }.onFailure { e ->
                emitFeedback("Import impossible : ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun showFeedback(message: String, isError: Boolean = false) {
        emitFeedback(message, isError)
    }

    private fun emitFeedback(message: String, isError: Boolean = false) {
        _snackbarEvents.tryEmit(UiSnackbarEvent(message = message, isError = isError))
    }

    class Factory(
        private val repository: CollectionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DecksViewModel(repository) as T
        }
    }
}
