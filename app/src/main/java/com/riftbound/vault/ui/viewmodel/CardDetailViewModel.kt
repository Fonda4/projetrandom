package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.DeckZone
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceHistoryPoint
import com.riftbound.vault.domain.model.RelatedCardsBundle
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.WatchlistAlert
import com.riftbound.vault.domain.model.WatchlistDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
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

    val sets: StateFlow<List<RiftSet>> = repository.observeSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceHistory: StateFlow<List<PriceHistoryPoint>> = repository.observePriceHistoryForCard(cardId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watchlistAlerts: StateFlow<List<WatchlistAlert>> = repository.observeWatchlistForCard(cardId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val relatedCards: StateFlow<RelatedCardsBundle> = combine(
        cardDetail,
        repository.observeAllCardsWithCollection()
    ) { detail, all ->
        if (detail == null) {
            RelatedCardsBundle()
        } else {
            CardFilterEngine.computeRelatedCards(detail, all)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RelatedCardsBundle())

    fun toggleFavorite() {
        viewModelScope.launch {
            val isNowFav = repository.toggleFavorite(cardId)
            _snackbarEvents.tryEmit(
                UiSnackbarEvent(if (isNowFav) "Ajoutée aux favoris ❤️." else "Retirée des favoris.")
            )
        }
    }

    fun updateJournalNote(note: String) {
        viewModelScope.launch {
            repository.upsertJournalNote(cardId, note)
            _snackbarEvents.tryEmit(
                UiSnackbarEvent(if (note.isBlank()) "Note du journal supprimée." else "Note du journal enregistrée.")
            )
        }
    }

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

    fun upsertWatchlistAlert(
        printing: CardPrinting,
        targetPrice: Double,
        currency: CurrencyPreference,
        direction: WatchlistDirection
    ) {
        viewModelScope.launch {
            repository.upsertWatchlistAlert(
                cardId = cardId,
                printing = printing,
                targetPrice = targetPrice,
                currency = currency,
                direction = direction,
                enabled = true
            )
            _snackbarEvents.tryEmit(
                UiSnackbarEvent("Alerte configurée (${direction.symbol} ${currency.format(targetPrice)}).")
            )
        }
    }

    fun deleteWatchlistAlert(printing: CardPrinting, direction: WatchlistDirection) {
        viewModelScope.launch {
            repository.deleteWatchlistAlert(cardId, printing, direction)
            _snackbarEvents.tryEmit(UiSnackbarEvent("Alerte supprimée."))
        }
    }

    fun addToSpecializedDeck(
        deckId: String,
        deckName: String,
        zone: DeckZone? = null,
        quantityDelta: Int = 1
    ) {
        val card = cardDetail.value?.card ?: return
        viewModelScope.launch {
            val result = repository.addCardToSpecializedDeck(
                deckId = deckId,
                card = card,
                zone = zone ?: DeckZone.inferForCard(card),
                quantityDelta = quantityDelta
            )
            val isSuccess = result == DeckAddResult.Added || result == DeckAddResult.Incremented
            _snackbarEvents.tryEmit(
                UiSnackbarEvent(
                    message = result.toUserMessage(card.name, card.cleanName, deckName),
                    isError = !isSuccess
                )
            )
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
