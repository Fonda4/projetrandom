package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.image.CardImagePrefetcher
import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.remote.suspendRunCatching
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.RiftSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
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

typealias CatalogFilterState = com.riftbound.vault.domain.model.CatalogFilterState

data class SyncStatusState(
    val isSyncingCatalog: Boolean = false,
    val catalogProgressText: String? = null,
    val isSyncingPrices: Boolean = false,
    val isPrefetchingImages: Boolean = false,
    val imagePrefetchProgress: String? = null,
    val errorMessage: String? = null
)

data class UiSnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val isError: Boolean = false,
    val undoCopy: OwnedCopy? = null
)

@OptIn(FlowPreview::class)
class MainViewModel(
    private val repository: CollectionRepository,
    private val imagePrefetcher: CardImagePrefetcher?,
    autoBootstrap: Boolean = true
) : ViewModel() {

    private val _collectionFilter = MutableStateFlow(CatalogFilterState(sortOption = CollectionSortOption.VALUE_DESC))
    val collectionFilter: StateFlow<CatalogFilterState> = _collectionFilter.asStateFlow()

    private val _catalogFilter = MutableStateFlow(CatalogFilterState(sortOption = CollectionSortOption.SET_NUMBER))
    val catalogFilter: StateFlow<CatalogFilterState> = _catalogFilter.asStateFlow()

    private val _syncState = MutableStateFlow(SyncStatusState())
    val syncState: StateFlow<SyncStatusState> = _syncState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    private val allCardsFlow = repository.observeAllCardsWithCollection()

    val sets: StateFlow<List<RiftSet>> = repository.observeSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<UserPreferences> = repository.userPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val collectionSummary: StateFlow<CollectionSummary> = repository.observeCollectionSummary(allCardsFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionSummary())

    val availableDomains: StateFlow<List<String>> = allCardsFlow
        .map { cards -> cards.flatMap { it.card.domains }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val availableRarities: StateFlow<List<String>> = allCardsFlow
        .map { cards -> cards.mapNotNull { it.card.rarity.takeIf { r -> r.isNotBlank() } }.distinct().sorted() }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val availableCardTypes: StateFlow<List<String>> = allCardsFlow
        .map { cards ->
            val present = cards.map { CardFilterEngine.normalizedCardType(it.card) }.toSet()
            val ordered = CardFilterEngine.CANONICAL_CARD_TYPES.filter { it in present }
            val extra = (present - CardFilterEngine.CANONICAL_CARD_TYPES.toSet()).sorted()
            ordered + extra
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val debouncedCollectionFilter = _collectionFilter.debounceSearchOnly()

    private val debouncedCatalogFilter = _catalogFilter.debounceSearchOnly()

    private fun StateFlow<CatalogFilterState>.debounceSearchOnly() = combine(
        map { it.copy(searchQuery = "") }.distinctUntilChanged(),
        map { it.searchQuery }.distinctUntilChanged().debounce { q -> if (q.isEmpty()) 0L else 150L }
    ) { nonSearchCriteria, query ->
        nonSearchCriteria.copy(searchQuery = query)
    }.distinctUntilChanged()

    val collectionCards: StateFlow<List<CardWithCollection>> =
        combine(allCardsFlow, debouncedCollectionFilter) { cards, filter ->
            val ownedOnly = cards.filter { it.totalQuantity > 0 }
            CardFilterEngine.apply(ownedOnly, filter, isCollectionView = true)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val catalogCards: StateFlow<List<CardWithCollection>> =
        combine(allCardsFlow, debouncedCatalogFilter) { cards, filter ->
            CardFilterEngine.apply(cards, filter, isCollectionView = false)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (autoBootstrap) {
            bootstrapSync()
        }
    }

    private fun bootstrapSync() {
        viewModelScope.launch {
            suspendRunCatching {
                _syncState.update { it.copy(isSyncingCatalog = true, errorMessage = null) }
                repository.syncCatalogIfEmpty()
                _syncState.update { it.copy(isSyncingCatalog = false, catalogProgressText = null, isSyncingPrices = true) }
                repository.syncPrices(force = false)
                _syncState.update { it.copy(isSyncingPrices = false) }
            }.onFailure { e ->
                _syncState.update {
                    it.copy(
                        isSyncingCatalog = false,
                        isSyncingPrices = false,
                        catalogProgressText = null,
                        errorMessage = "Synchronisation impossible : ${e.localizedMessage ?: "erreur réseau"}"
                    )
                }
            }
        }
    }

    fun syncCatalogNow() {
        if (_syncState.value.isSyncingCatalog) return
        viewModelScope.launch {
            _syncState.update {
                it.copy(
                    isSyncingCatalog = true,
                    catalogProgressText = "Connexion à Riftcodex...",
                    errorMessage = null
                )
            }
            suspendRunCatching {
                val report = repository.syncCatalog { loaded, total ->
                    val label = if (total > 0) "$loaded / $total cartes" else "$loaded cartes"
                    _syncState.update { it.copy(catalogProgressText = label) }
                }
                _syncState.update {
                    it.copy(
                        isSyncingCatalog = false,
                        catalogProgressText = null,
                        isSyncingPrices = true
                    )
                }
                val priceReport = repository.syncPrices(force = false)
                _syncState.update { it.copy(isSyncingPrices = false) }
                val priceSuffix = if (priceReport.pricesCount > 0) {
                    " • ${priceReport.pricesCount} cotations ajoutées"
                } else {
                    ""
                }
                emitMessage("Catalogue synchronisé : ${report.cardsCount} cartes (${report.setsCount} sets)$priceSuffix.")
            }.onFailure { e ->
                _syncState.update {
                    it.copy(
                        isSyncingCatalog = false,
                        isSyncingPrices = false,
                        catalogProgressText = null,
                        errorMessage = "Échec synchronisation catalogue : ${e.localizedMessage ?: "erreur réseau"}"
                    )
                }
            }
        }
    }

    fun syncPricesNow(force: Boolean = true) {
        if (_syncState.value.isSyncingPrices) return
        viewModelScope.launch {
            _syncState.update { it.copy(isSyncingPrices = true, errorMessage = null) }
            suspendRunCatching {
                val report = repository.syncPrices(force = force)
                _syncState.update { it.copy(isSyncingPrices = false) }
                val msg = if (report.skippedDueToTtl) {
                    "Les prix sont déjà à jour (cache 24h)."
                } else {
                    "${report.pricesCount} cotations de revente actualisées."
                }
                emitMessage(msg)
            }.onFailure { e ->
                _syncState.update {
                    it.copy(
                        isSyncingPrices = false,
                        errorMessage = "Échec actualisation des prix : ${e.localizedMessage ?: "erreur réseau"}"
                    )
                }
            }
        }
    }

    fun prefetchOwnedImages() {
        val prefetcher = imagePrefetcher ?: return
        if (_syncState.value.isPrefetchingImages) return
        viewModelScope.launch {
            _syncState.update {
                it.copy(
                    isPrefetchingImages = true,
                    imagePrefetchProgress = "Préparation...",
                    errorMessage = null
                )
            }
            suspendRunCatching {
                val urls = repository.getOwnedImageUrls()
                val ok = prefetcher.prefetchUrls(urls) { done, total ->
                    _syncState.update { it.copy(imagePrefetchProgress = "$done / $total images") }
                }
                _syncState.update {
                    it.copy(isPrefetchingImages = false, imagePrefetchProgress = null)
                }
                emitMessage("$ok images de votre classeur mises en cache hors-ligne.")
            }.onFailure { e ->
                _syncState.update {
                    it.copy(
                        isPrefetchingImages = false,
                        imagePrefetchProgress = null,
                        errorMessage = "Échec téléchargement images : ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _syncState.update { it.copy(errorMessage = null) }
    }

    fun emitMessage(message: String, isError: Boolean = false) {
        _snackbarEvents.tryEmit(UiSnackbarEvent(message = message, isError = isError))
    }

    fun updateCollectionFilter(transform: (CatalogFilterState) -> CatalogFilterState) {
        _collectionFilter.update(transform)
    }

    fun updateCatalogFilter(transform: (CatalogFilterState) -> CatalogFilterState) {
        _catalogFilter.update(transform)
    }

    fun adjustCardQuantity(card: CardWithCollection, delta: Int, printing: CardPrinting = card.card.defaultPrinting) {
        viewModelScope.launch {
            val defaultLang = preferences.value.defaultCardLanguage
            val existingDefault = card.ownedCopies.firstOrNull { it.printing == printing }
                ?: card.ownedCopies.firstOrNull()
            val targetPrinting = existingDefault?.printing ?: printing
            val targetCondition = existingDefault?.condition ?: CardCondition.NM
            val targetLanguage = existingDefault?.language ?: defaultLang

            val before = repository.adjustOwnedQuantity(
                cardId = card.card.id,
                printing = targetPrinting,
                condition = targetCondition,
                language = targetLanguage,
                delta = delta
            )
            if (delta < 0 && before != null && before.quantity + delta <= 0) {
                _snackbarEvents.tryEmit(
                    UiSnackbarEvent(
                        message = "« ${card.card.name} » retirée du classeur.",
                        actionLabel = "Annuler",
                        undoCopy = before
                    )
                )
            }
        }
    }

    fun restoreOwnedCopy(copy: OwnedCopy) {
        viewModelScope.launch {
            repository.restoreOwnedCopy(copy)
            emitMessage("Exemplaire restauré.")
        }
    }

    fun setCurrency(currency: CurrencyPreference) {
        viewModelScope.launch {
            repository.updateCurrency(currency)
        }
    }

    fun setDefaultCardLanguage(language: CardLanguage) {
        viewModelScope.launch {
            repository.updateDefaultCardLanguage(language)
            emitMessage("Langue par défaut des cartes : ${language.label}.")
        }
    }

    fun savePriceSourceConfig(mode: PriceSourceMode, proxyUrl: String, apiKey: String) {
        viewModelScope.launch {
            suspendRunCatching {
                repository.updatePriceSourceConfig(mode, proxyUrl, apiKey)
                emitMessage("Configuration de source de prix enregistrée.")
            }.onFailure { e ->
                emitMessage(e.localizedMessage ?: "Configuration proxy invalide.", isError = true)
            }
        }
    }

    suspend fun exportCollectionJson(): String = repository.exportCollectionJson()

    fun importCollectionJson(rawJson: String, replaceExisting: Boolean = false) {
        viewModelScope.launch {
            suspendRunCatching {
                val imported = repository.importCollectionJson(rawJson, replaceExisting)
                emitMessage("$imported entrées importées dans votre collection.")
            }.onFailure { e ->
                emitMessage("Fichier invalide : ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun importPriceSnapshotJson(rawJson: String) {
        viewModelScope.launch {
            suspendRunCatching {
                val imported = repository.importPriceSnapshotJson(rawJson)
                val msg = if (imported == 0) {
                    "Aucun tarif reconnu dans ce snapshot JSON (synchronisez d'abord le catalogue)."
                } else {
                    "$imported tarifs CDP importés et appliqués."
                }
                emitMessage(msg)
            }.onFailure { e ->
                emitMessage("Snapshot prix invalide : ${e.localizedMessage}", isError = true)
            }
        }
    }

    class Factory(
        private val repository: CollectionRepository,
        private val imagePrefetcher: CardImagePrefetcher
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, imagePrefetcher) as T
        }
    }
}
