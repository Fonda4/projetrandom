package com.riftbound.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.riftbound.vault.data.image.CardImageCacheManager
import com.riftbound.vault.data.image.CardImagePrefetcher
import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.remote.NetworkMonitor
import com.riftbound.vault.data.remote.suspendRunCatching
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.ChampionShowcaseItem
import com.riftbound.vault.domain.model.CollectionAnalytics
import com.riftbound.vault.domain.model.CollectionSortOption
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.ImageStorageStats
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.formatByteSize
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceMoverEntry
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.RegionShowcaseItem
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.domain.model.SetCompletionCalculator
import com.riftbound.vault.domain.model.SetCompletionMode
import com.riftbound.vault.domain.model.SetCompletionSummary
import com.riftbound.vault.domain.model.ValuationBasis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.flowOf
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
    val undoCopy: OwnedCopy? = null,
    val onAction: (() -> Unit)? = null
)

@OptIn(FlowPreview::class)
/**
 * ViewModel principal de l'application gérant le catalogue, la collection,
 * les filtres, la synchronisation et les images.
 *
 * Expose des StateFlow pour l'état UI et utilise le repository pour
 * l'accès aux données. Le bootstrap réseau est différé de 500ms pour
 * améliorer le temps de startup.
 */
class MainViewModel(
    private val repository: CollectionRepository,
    private val imagePrefetcher: CardImagePrefetcher?,
    autoBootstrap: Boolean = true,
    networkMonitor: NetworkMonitor? = null,
    private val imageCacheManager: CardImageCacheManager? = null
) : ViewModel() {

    private val _collectionFilter = MutableStateFlow(CatalogFilterState(sortOption = CollectionSortOption.VALUE_DESC))
    val collectionFilter: StateFlow<CatalogFilterState> = _collectionFilter.asStateFlow()

    private val _catalogFilter = MutableStateFlow(CatalogFilterState(sortOption = CollectionSortOption.SET_NUMBER))
    val catalogFilter: StateFlow<CatalogFilterState> = _catalogFilter.asStateFlow()

    private val _setCompletionMode = MutableStateFlow(SetCompletionMode.STANDARD)
    val setCompletionMode: StateFlow<SetCompletionMode> = _setCompletionMode.asStateFlow()

    private val _selectedCardIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedCardIds: StateFlow<Set<String>> = _selectedCardIds.asStateFlow()

    private val _syncState = MutableStateFlow(SyncStatusState())
    val syncState: StateFlow<SyncStatusState> = _syncState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    val isOnline: StateFlow<Boolean> = (networkMonitor?.isOnline ?: flowOf(true))
        .stateIn(viewModelScope, SharingStarted.Eagerly, networkMonitor?.isCurrentlyOnline() ?: true)

    val imageStorageStats: StateFlow<ImageStorageStats> =
        imageCacheManager?.storageStats ?: MutableStateFlow(ImageStorageStats())

    private val allCardsFlow: StateFlow<List<CardWithCollection>> = repository.observeAllCardsWithCollection()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sets: StateFlow<List<RiftSet>> = repository.observeSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<UserPreferences> = repository.userPreferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val collectionSummary: StateFlow<CollectionSummary> = repository.observeCollectionSummary(allCardsFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionSummary())

    val collectionAnalytics: StateFlow<CollectionAnalytics> = allCardsFlow
        .map { cards -> DeckAnalyticsCalculator.computeCollectionAnalytics(cards) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CollectionAnalytics(emptyList(), emptyList(), emptyList())
        )

    val setCompletionSummary: StateFlow<SetCompletionSummary> =
        combine(allCardsFlow, sets, _setCompletionMode) { cards, setList, mode ->
            SetCompletionCalculator.compute(
                cards = cards,
                setsById = setList.associateBy { it.setId.uppercase() },
                mode = mode
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                SetCompletionSummary(SetCompletionMode.STANDARD, 0, 0, 0.0, emptyList())
            )

    val portfolioSnapshots: StateFlow<List<PortfolioSnapshotPoint>> = repository.observePortfolioSnapshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceMovers: StateFlow<List<PriceMoverEntry>> = repository.observePriceMovers(allCardsFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
            val present = cards.map { it.card.normalizedCardType }.toSet()
            val ordered = CardFilterEngine.CANONICAL_CARD_TYPES.filter { it in present }
            val extra = (present - CardFilterEngine.CANONICAL_CARD_TYPES.toSet()).sorted()
            ordered + extra
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val regionRepresentativeArtworks: StateFlow<Map<RegionTheme, RiftCard>> =
        repository.observeRegionRepresentativeArtworks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val regionShowcases: StateFlow<List<RegionShowcaseItem>> = allCardsFlow
        .map { cards -> CardFilterEngine.computeRegionShowcases(cards) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val championShowcases: StateFlow<List<ChampionShowcaseItem>> = allCardsFlow
        .map { cards -> CardFilterEngine.computeChampionShowcases(cards) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val spotlightCard: StateFlow<RiftCard?> = allCardsFlow
        .map { cards ->
            cards.map { it.card }
                .filter { it.imageUrl.isNotBlank() && !it.flavorText.isNullOrBlank() }
                .let { pool -> if (pool.isEmpty()) null else pool.random() }
        }
        .distinctUntilChanged { old, new -> (old != null) == (new != null) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
            // Diffère le bootstrap réseau de 500ms pour laisser l'UI se charger d'abord
            viewModelScope.launch {
                delay(500)
                bootstrapSync()
            }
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
                val urls = (repository.getOwnedAndFavoriteImageUrls() + RuneterraRegionCatalog.allCrestUrls).distinct()
                val ok = prefetcher.prefetchToOfflineVault(urls) { done, total ->
                    _syncState.update { it.copy(imagePrefetchProgress = "$done / $total images") }
                }
                val stats = imageCacheManager?.refreshStorageStats()
                _syncState.update {
                    it.copy(isPrefetchingImages = false, imagePrefetchProgress = null)
                }
                val sizeSuffix = stats?.let { " (${formatByteSize(it.offlineVaultBytes)})" }.orEmpty()
                emitMessage("$ok images (classeur & favoris) en cache hors-ligne$sizeSuffix.")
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

    fun setSetCompletionMode(mode: SetCompletionMode) {
        _setCompletionMode.value = mode
    }

    fun filterCatalogForMissingInSet(setId: String) {
        _catalogFilter.value = CatalogFilterState(
            selectedSetIds = setOf(setId),
            ownershipFilter = com.riftbound.vault.domain.model.OwnershipFilter.MISSING,
            sortOption = CollectionSortOption.SET_NUMBER
        )
    }

    fun searchCatalogByTagOrArtist(query: String) {
        _catalogFilter.value = CatalogFilterState(
            searchQuery = query.trim(),
            sortOption = CollectionSortOption.SET_NUMBER
        )
    }

    fun toggleCardSelection(cardId: String) {
        _selectedCardIds.update { cur ->
            if (cardId in cur) cur - cardId else cur + cardId
        }
    }

    fun selectCards(cardIds: Collection<String>) {
        _selectedCardIds.value = cardIds.toSet()
    }

    fun clearSelection() {
        _selectedCardIds.value = emptySet()
    }

    fun bulkAdjustSelected(
        delta: Int,
        printing: CardPrinting = CardPrinting.NORMAL
    ) {
        val ids = _selectedCardIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.adjustOwnedBatch(
                cardIds = ids,
                printing = printing,
                delta = delta
            )
            val action = if (delta > 0) "+$delta ajoutée(s)" else "retirée(s)"
            emitMessage("${ids.size} carte(s) mise(s) à jour ($action).")
            _selectedCardIds.value = emptySet()
        }
    }

    fun quickAddBoosterCardNumbers(
        setId: String,
        rawNumbers: String,
        printing: CardPrinting = CardPrinting.NORMAL
    ): Int {
        val tokens = rawNumbers
            .split(',', ';', ' ', '\n', '\t')
            .mapNotNull { it.trim().trimStart('0').toIntOrNull() ?: if (it.trim() == "0") 0 else null }
            .filter { it >= 0 }
        if (tokens.isEmpty()) return 0

        val pool = allCardsFlow.value
            .ifEmpty { catalogCards.value }
            .ifEmpty { collectionCards.value }
        val setCards = pool.filter { it.card.setId.equals(setId, ignoreCase = true) }
        val matchedIds = tokens.mapNotNull { num ->
            setCards.firstOrNull { it.card.collectorNumber == num && !it.card.isAlternateArt && !it.card.isSignature }
                ?.card?.id
                ?: setCards.firstOrNull { it.card.collectorNumber == num }?.card?.id
        }
        if (matchedIds.isEmpty()) {
            emitMessage("Aucun numéro reconnu dans $setId.", isError = true)
            return 0
        }
        viewModelScope.launch {
            repository.adjustOwnedBatch(
                cardIds = matchedIds,
                printing = printing,
                delta = +1
            )
            emitMessage("${matchedIds.size} carte(s) de $setId ajoutée(s) (${printing.label}).")
        }
        return matchedIds.size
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

    fun setValuationBasis(basis: ValuationBasis) {
        viewModelScope.launch {
            repository.updateValuationBasis(basis)
            emitMessage("Base de valorisation : ${basis.label}.")
        }
    }

    fun setManualFxRate(rawRate: String) {
        val normalized = rawRate.trim().replace(',', '.')
        val parsed = normalized.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite() || parsed !in 0.2..5.0) {
            emitMessage("Taux EUR/USD invalide (doit être entre 0.20 et 5.00).", isError = true)
            return
        }
        viewModelScope.launch {
            repository.updateEurPerUsdRate(parsed, manualOverride = true)
            emitMessage("Taux manuel EUR/USD enregistré ($parsed).")
        }
    }

    fun resetManualFxRate() {
        viewModelScope.launch {
            repository.clearManualFxOverride()
            syncPricesNow(force = true)
        }
    }

    fun updateRegionTheme(theme: RegionTheme) {
        viewModelScope.launch {
            repository.updateRegionTheme(theme)
        }
    }

    fun updateHideCollectionPrices(hide: Boolean) {
        viewModelScope.launch {
            repository.updateHideCollectionPrices(hide)
        }
    }

    fun toggleFavorite(cardId: String) {
        viewModelScope.launch {
            val isNowFav = repository.toggleFavorite(cardId)
            emitMessage(if (isNowFav) "Ajoutée aux favoris ❤️." else "Retirée des favoris.")
        }
    }

    fun filterCatalogByRegion(regionKey: String) {
        _catalogFilter.update {
            CatalogFilterState(
                selectedRegions = setOf(regionKey),
                sortOption = CollectionSortOption.SET_NUMBER
            )
        }
    }

    fun filterCatalogByChampion(championName: String) {
        _catalogFilter.update {
            CatalogFilterState(
                selectedChampion = championName,
                sortOption = CollectionSortOption.SET_NUMBER
            )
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

    fun refreshImageStorageStats() {
        val manager = imageCacheManager ?: return
        viewModelScope.launch {
            suspendRunCatching { manager.refreshStorageStats() }
        }
    }

    fun updateImageCacheLimit(limit: ImageCacheSizeLimit) {
        viewModelScope.launch {
            suspendRunCatching {
                repository.updateImageCacheLimit(limit)
                imageCacheManager?.updateCacheLimit(limit)
                emitMessage("Plafond du cache images fixé à ${limit.label}.")
            }.onFailure { e ->
                emitMessage("Impossible de modifier le plafond : ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun updateImageDataSaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateImageDataSaverEnabled(enabled)
        }
    }

    fun clearImageCache(alsoClearOfflineVault: Boolean = false) {
        val manager = imageCacheManager ?: return
        viewModelScope.launch {
            suspendRunCatching {
                manager.clearCoilCache()
                if (alsoClearOfflineVault) {
                    manager.clearOfflineVault()
                }
                val msg = if (alsoClearOfflineVault) {
                    "Cache images et coffre hors-ligne vidés."
                } else {
                    "Cache images vidé (coffre hors-ligne conservé)."
                }
                emitMessage(msg)
            }.onFailure { e ->
                emitMessage("Erreur lors de la purge : ${e.localizedMessage}", isError = true)
            }
        }
    }

    class Factory(
        private val repository: CollectionRepository,
        private val imagePrefetcher: CardImagePrefetcher,
        private val networkMonitor: NetworkMonitor? = null,
        private val imageCacheManager: CardImageCacheManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository,
                imagePrefetcher = imagePrefetcher,
                networkMonitor = networkMonitor,
                imageCacheManager = imageCacheManager
            ) as T
        }
    }
}
