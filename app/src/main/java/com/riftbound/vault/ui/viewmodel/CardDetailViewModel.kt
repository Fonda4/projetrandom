package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.OwnedCopy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailViewModel(
    private val cardId: String,
    private val repository: CollectionRepository
) : ViewModel() {

    val cardDetail: StateFlow<CardWithCollection?> = repository.observeCardDetail(cardId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val preferences: StateFlow<UserPreferences> = repository.userPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val specializedDecks: StateFlow<List<DeckMembershipForCard>> = cardDetail
        .map { it?.card?.baseCardName }
        .distinctUntilChanged()
        .flatMapLatest { baseName ->
            if (baseName == null) {
                flowOf(emptyList())
            } else {
                repository.observeDeckMembershipsForCard(cardId, baseName)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    fun adjustCopy(
        printing: CardPrinting,
        condition: CardCondition,
        language: CardLanguage,
        delta: Int
    ) {
        viewModelScope.launch {
            val before = repository.adjustOwnedQuantity(
                cardId = cardId,
                printing = printing,
                condition = condition,
                language = language,
                delta = delta
            )
            if (delta < 0 && before != null && before.quantity + delta <= 0) {
                _snackbarEvents.tryEmit(
                    UiSnackbarEvent(
                        message = "Exemplaire ${printing.label} (${condition.code} • ${language.code}) retiré.",
                        actionLabel = "Annuler",
                        undoCopy = before
                    )
                )
            }
        }
    }

    fun restoreCopy(copy: OwnedCopy) {
        viewModelScope.launch {
            repository.restoreOwnedCopy(copy)
            _snackbarEvents.tryEmit(UiSnackbarEvent("Exemplaire restauré."))
        }
    }

    fun saveCopy(
        printing: CardPrinting,
        condition: CardCondition,
        language: CardLanguage,
        quantity: Int,
        purchasePrice: Double?,
        purchaseCurrency: String? = null
    ) {
        viewModelScope.launch {
            repository.setOwnedCopy(
                cardId = cardId,
                printing = printing,
                condition = condition,
                language = language,
                quantity = quantity,
                purchasePrice = purchasePrice,
                purchaseCurrency = purchaseCurrency
            )
            _snackbarEvents.tryEmit(UiSnackbarEvent("Variante enregistrée."))
        }
    }

    fun addToSpecializedDeck(deckId: String, deckName: String) {
        val card = cardDetail.value?.card ?: return
        viewModelScope.launch {
            val result = repository.addCardToSpecializedDeck(deckId, card)
            val msg = when (result) {
                DeckAddResult.Added -> "Ajoutée au deck « $deckName »."
                DeckAddResult.AlreadyInDeck ->
                    "Impossible : cette carte figure déjà dans « $deckName »."
                DeckAddResult.SameNameAlreadyInDeck ->
                    "Impossible : une version de « ${card.cleanName} » est déjà dans « $deckName »."
                DeckAddResult.CannotEditGeneralDeck ->
                    "Le Deck Général contient déjà toutes les cartes."
                DeckAddResult.DeckNotFound ->
                    "Deck introuvable."
            }
            _snackbarEvents.tryEmit(UiSnackbarEvent(msg, isError = result != DeckAddResult.Added))
        }
    }

    fun createDeckAndAddCard(name: String, uniqueByCardName: Boolean) {
        val card = cardDetail.value?.card ?: return
        viewModelScope.launch {
            val deckName = name.trim().ifEmpty { "Nouveau Deck" }
            val deckId = repository.createSpecializedDeck(
                name = deckName,
                description = "",
                uniqueByCardName = uniqueByCardName
            )
            repository.addCardToSpecializedDeck(deckId, card)
            _snackbarEvents.tryEmit(UiSnackbarEvent("Deck « $deckName » créé et « ${card.name} » ajoutée."))
        }
    }

    fun removeFromSpecializedDeck(deckId: String, deckName: String = "") {
        viewModelScope.launch {
            repository.removeCardFromSpecializedDeck(deckId, cardId)
            val msg = if (deckName.isNotBlank()) "Carte retirée de « $deckName »." else "Carte retirée du deck."
            _snackbarEvents.tryEmit(UiSnackbarEvent(msg))
        }
    }

    class Factory(
        private val cardId: String,
        private val repository: CollectionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CardDetailViewModel(cardId, repository) as T
        }
    }
}
