package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.image.OfflineCardImageStore
import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.data.local.dao.CardJournalDao
import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.DeckDao
import com.riftbound.vault.data.local.dao.ExhibitionDao
import com.riftbound.vault.data.local.dao.FavoriteDao
import com.riftbound.vault.data.local.dao.PriceDao
import com.riftbound.vault.data.local.dao.PriceHistoryDao
import com.riftbound.vault.data.local.entity.CardJournalEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.data.local.entity.WatchlistAlertEntity
import com.riftbound.vault.data.local.toDomain
import com.riftbound.vault.data.local.toEntity
import com.riftbound.vault.data.remote.CatalogDataSource
import com.riftbound.vault.data.remote.CustomProxyPriceDataSource
import com.riftbound.vault.data.remote.CustomProxyPriceMapper
import com.riftbound.vault.data.remote.ExchangeRateProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.data.remote.PriceDataSource
import com.riftbound.vault.data.remote.RiftcodexCatalogDataSource
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardFilterEngine
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardScanMatchResult
import com.riftbound.vault.domain.model.CardScanMatcher
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckAnalyticsCalculator
import com.riftbound.vault.domain.model.DeckCardEntry
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.DeckTextCodec
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.DeckZone
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceHistoryPoint
import com.riftbound.vault.domain.model.PriceMoverEntry
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.ValuationBasis
import com.riftbound.vault.domain.model.WatchlistAlert
import com.riftbound.vault.domain.model.WatchlistDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID

data class SyncReport(
    val setsCount: Int = 0,
    val cardsCount: Int = 0,
    val pricesCount: Int = 0,
    val skippedDueToTtl: Boolean = false,
    val triggeredAlerts: List<TriggeredWatchlistAlert> = emptyList()
)

data class DeckTextImportReport(
    val addedCount: Int,
    val blockedDuplicateCount: Int,
    val unmatchedLines: List<String>,
    val truncatedLinesCount: Int = 0
)

/**
 * Repository principal orchestrant l'accès aux données de la collection.
 *
 * Coordonne les DAO Room, les sources réseau (Riftcodex, TCGCSV),
 * les préférences et le stockage d'images hors-ligne.
 * Implémente le pattern Repository pour abstraire les sources de données.
 */
class CollectionRepository(
    private val catalogDao: CatalogDao,
    private val collectionDao: CollectionDao,
    private val priceDao: PriceDao,
    private val deckDao: DeckDao,
    private val prefsRepo: UserPreferencesRepository,
    private val catalogDataSource: CatalogDataSource,
    private val tcgcsvPriceDataSource: PriceDataSource,
    private val http: HttpClientHelper,
    private val exchangeRateProvider: ExchangeRateProvider,
    private val json: Json = RiftcodexCatalogDataSource.defaultJson,
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit,
    private val proxyDataSourceFactory: (String, String) -> PriceDataSource = { url, key ->
        CustomProxyPriceDataSource(http = http, proxyBaseUrl = url, apiKey = key, json = json)
    },
    private val exhibitionDao: ExhibitionDao,
    private val priceHistoryDao: PriceHistoryDao? = null,
    private val favoriteDao: FavoriteDao? = null,
    private val cardJournalDao: CardJournalDao? = null,
    private val offlineImageStore: OfflineCardImageStore? = null
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun close() {
        repoScope.cancel()
    }

    private val catalogSyncMutex = Mutex()
    private val priceSyncMutex = Mutex()

    private val legacyReconciler = TcgcsvLegacyReconciler(
        catalogDao = catalogDao,
        collectionDao = collectionDao,
        priceDao = priceDao,
        deckDao = deckDao,
        favoriteDao = favoriteDao
    )

    private val backupManager = CollectionBackupManager(
        catalogDao = catalogDao,
        collectionDao = collectionDao,
        deckDao = deckDao,
        json = json,
        transactionRunner = transactionRunner,
        favoriteDao = favoriteDao,
        exhibitionDao = exhibitionDao,
        cardJournalDao = cardJournalDao
    )

    private val historyRecorder = PriceHistoryRecorder(
        priceHistoryDao = priceHistoryDao,
        priceDao = priceDao,
        collectionDao = collectionDao,
        catalogDao = catalogDao,
        prefsRepo = prefsRepo
    )

    val userPreferences: Flow<UserPreferences> = prefsRepo.preferences

    /**
     * Domain catalog mapping isolated from owned-copy mutations and preference edits so
     * tapping +1/-1 does not re-parse 1,771+ CardEntity domain strings or regexes.
     */
    private val sharedDomainCardsFlow: SharedFlow<List<RiftCard>> =
        catalogDao.observeAllCards()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .shareIn(repoScope, SharingStarted.WhileSubscribed(), replay = 1)

    private val favoritesAndJournalsFlow: Flow<Pair<List<FavoriteCardEntity>, List<CardJournalEntity>>> =
        combine(
            favoriteDao?.observeAllFavorites() ?: flowOf(emptyList<FavoriteCardEntity>()),
            cardJournalDao?.observeAllJournals() ?: flowOf(emptyList<CardJournalEntity>())
        ) { favorites, journals -> favorites to journals }

    private val sharedAllCardsFlow: SharedFlow<List<CardWithCollection>> =
        combine(
            sharedDomainCardsFlow,
            collectionDao.observeAllOwned(),
            priceDao.observeAllPrices(),
            favoritesAndJournalsFlow,
            prefsRepo.preferences
        ) { domainCards, owned, prices, favoriteJournal, prefs ->
            val (favorites, journals) = favoriteJournal
            val ownedByCard = owned.groupBy { it.cardId }
            val pricesByCard = prices.groupBy { it.cardId }
            val favByCard = favorites.associateBy { it.cardId }
            val journalsByCard = journals.associateBy { it.cardId }

            domainCards.map { card ->
                val domainOwned = ownedByCard[card.id].orEmpty().map { it.toDomain() }
                val domainPrices = pricesByCard[card.id].orEmpty().map { it.toDomain() }
                val fav = favByCard[card.id]
                val journal = journalsByCard[card.id]
                CardWithCollection(
                    card = card,
                    ownedCopies = domainOwned,
                    prices = domainPrices,
                    displayCurrency = prefs.currency,
                    eurPerUsdRate = prefs.eurPerUsdRate,
                    valuationBasis = prefs.valuationBasis,
                    isFavorite = fav != null,
                    favoritedAt = fav?.favoritedAt,
                    journalNote = journal?.note,
                    acquiredAt = firstAcquisition(domainOwned)
                )
            }
        }
            .flowOn(Dispatchers.Default)
            .shareIn(repoScope, SharingStarted.WhileSubscribed(), replay = 1)

    private fun firstAcquisition(owned: List<OwnedCopy>): Long? =
        owned.filter { it.quantity > 0 && it.acquiredAt > 0L }
            .minOfOrNull { it.acquiredAt }

    suspend fun matchScannedCard(rawText: String): CardScanMatchResult = withContext(Dispatchers.IO) {
        val cards = catalogDao.getAllCards().map { it.toDomain() }
        CardScanMatcher.match(rawText, cards)
    }

    fun observeSets(): Flow<List<RiftSet>> =
        catalogDao.observeSets()
            .map { sets -> sets.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeAllCardsWithCollection(): Flow<List<CardWithCollection>> = sharedAllCardsFlow

    fun observeCardDetail(cardId: String): Flow<CardWithCollection?> =
        combine(
            catalogDao.observeCardById(cardId),
            collectionDao.observeOwnedForCard(cardId),
            priceDao.observePricesForCard(cardId),
            favoritesAndJournalsFlow,
            prefsRepo.preferences
        ) { cardEntity, ownedEntities, priceEntities, favoriteJournal, prefs ->
            val (favorites, journals) = favoriteJournal
            cardEntity?.let { entity ->
                val fav = favorites.firstOrNull { it.cardId == entity.id }
                val journal = journals.firstOrNull { it.cardId == entity.id }
                val domainOwned = ownedEntities.map { it.toDomain() }
                CardWithCollection(
                    card = entity.toDomain(),
                    ownedCopies = domainOwned,
                    prices = priceEntities.map { it.toDomain() },
                    displayCurrency = prefs.currency,
                    eurPerUsdRate = prefs.eurPerUsdRate,
                    valuationBasis = prefs.valuationBasis,
                    isFavorite = fav != null,
                    favoritedAt = fav?.favoritedAt,
                    journalNote = journal?.note,
                    acquiredAt = firstAcquisition(domainOwned)
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeRegionRepresentativeArtworks(): Flow<Map<RegionTheme, RiftCard>> =
        catalogDao.observeRegionTaggedCards()
            .map { entities ->
                val byRegion = HashMap<String, RiftCard>()
                for (entity in entities) {
                    val region = entity.primaryRegion ?: continue
                    val key = region.lowercase()
                    if (key !in byRegion) {
                        byRegion[key] = entity.toDomain()
                    }
                }
                buildMap {
                    for (theme in RegionTheme.entries) {
                        val rep = theme.catalogRegionKeys
                            .firstNotNullOfOrNull { byRegion[it.lowercase()] }
                        if (rep != null) put(theme, rep)
                    }
                }
            }
            .flowOn(Dispatchers.Default)

    suspend fun upsertJournalNote(cardId: String, note: String) = withContext(Dispatchers.IO) {
        val dao = cardJournalDao ?: return@withContext
        if (note.isBlank()) {
            dao.deleteJournal(cardId)
        } else {
            dao.upsertJournal(
                CardJournalEntity(
                    cardId = cardId,
                    note = note,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleFavorite(cardId: String): Boolean = withContext(Dispatchers.IO) {
        val dao = favoriteDao ?: return@withContext false
        val existing = dao.getFavorite(cardId)
        if (existing != null) {
            dao.deleteFavorite(cardId)
            pruneOfflineImagesIfNeeded()
            false
        } else {
            dao.upsertFavorite(FavoriteCardEntity(cardId = cardId, favoritedAt = System.currentTimeMillis()))
            true
        }
    }

    fun observeCollectionSummary(
        cardsFlow: Flow<List<CardWithCollection>> = observeAllCardsWithCollection()
    ): Flow<CollectionSummary> =
        combine(cardsFlow, prefsRepo.preferences) { allCards, prefs ->
            var totalCopies = 0
            var uniqueCards = 0
            var estimatedTotal = 0.0
            var trackedInvested = 0.0
            var trackedMarket = 0.0
            var trackedCopies = 0
            var trackedConverted = false
            var pricedUniqueCards = 0
            var illiquidCardsCount = 0
            var anyConverted = false

            for (item in allCards) {
                if (item.totalQuantity <= 0) continue
                uniqueCards++
                totalCopies += item.totalQuantity

                val valuation = item.primaryOwnedValuation
                if (valuation.totalValueInDisplayCurrency != null) {
                    estimatedTotal += valuation.totalValueInDisplayCurrency
                    pricedUniqueCards++
                    anyConverted = anyConverted || valuation.isConvertedFromUsd
                    if (valuation.isIlliquid) illiquidCardsCount++
                }

                for (copy in item.ownedCopies) {
                    val purchase = copy.purchasePrice
                    if (purchase != null && purchase.isFinite() && purchase >= 0.0 && copy.quantity > 0) {
                        val (convertedPurchase, purchaseWasConverted) = PriceValuationCalculator.convertAmount(
                            amount = purchase * copy.quantity,
                            fromCurrency = copy.purchaseCurrency,
                            targetCurrency = prefs.currency,
                            eurPerUsdRate = prefs.eurPerUsdRate
                        )
                        trackedInvested += convertedPurchase
                        trackedCopies += copy.quantity
                        trackedConverted = trackedConverted || purchaseWasConverted

                        val copyMarket = PriceValuationCalculator.evaluateUnitPrice(
                            card = item.card,
                            printing = copy.printing,
                            prices = item.prices,
                            targetCurrency = prefs.currency,
                            eurPerUsdRate = prefs.eurPerUsdRate,
                            valuationBasis = prefs.valuationBasis
                        )
                        val unitMarket = copyMarket.unitPriceInDisplayCurrency
                        if (unitMarket != null) {
                            trackedMarket += unitMarket * copy.quantity
                            trackedConverted = trackedConverted || copyMarket.isConvertedFromUsd
                        }
                    }
                }
            }

            CollectionSummary(
                totalCopies = totalCopies,
                uniqueCards = uniqueCards,
                estimatedTotalValue = estimatedTotal,
                totalInvestedValue = trackedInvested,
                trackedMarketValue = trackedMarket,
                trackedCopiesCount = trackedCopies,
                trackedHasConvertedPrices = trackedConverted,
                pricedUniqueCards = pricedUniqueCards,
                illiquidCardsCount = illiquidCardsCount,
                displayCurrency = prefs.currency,
                valuationBasis = prefs.valuationBasis,
                hasConvertedPrices = anyConverted,
                lastPriceSyncAt = prefs.lastPriceSyncAt.takeIf { it > 0L }
            )
        }.flowOn(Dispatchers.Default)

    suspend fun ensureGeneralDeck() = withContext(Dispatchers.IO) {
        deckDao.ensureGeneralDeckExists()
    }

    fun observeDeckMembershipsForCard(
        cardId: String,
        baseCardName: String
    ): Flow<List<DeckMembershipForCard>> =
        deckDao.observeDeckMembershipsForCard(cardId, baseCardName)
            .map { rows ->
                rows.map { row ->
                    DeckMembershipForCard(
                        deck = row.deck.toDomain(),
                        totalCardsCount = row.totalCardsCount,
                        containsExactCard = row.exactCardQuantity > 0,
                        containsSameBaseName = row.containsSameBaseName,
                        exactCardQuantity = row.exactCardQuantity
                    )
                }
            }
            .flowOn(Dispatchers.Default)

    fun observeDecksWithStats(
        cardsFlow: Flow<List<CardWithCollection>> = observeAllCardsWithCollection()
    ): Flow<List<DeckWithStats>> =
        combine(
            deckDao.observeAllDecks(),
            deckDao.observeAllDeckCards(),
            cardsFlow,
            prefsRepo.preferences
        ) { deckEntities, allDeckCards, allCards, prefs ->
            val cardById = allCards.associateBy { it.card.id }
            val deckCardsByDeck = allDeckCards.groupBy { it.deckId }

            // Compute shared card usage across other specialized decks (card.baseCardName -> set of deckIds)
            val decksContainingBaseName = HashMap<String, HashSet<String>>()
            for (link in allDeckCards) {
                decksContainingBaseName.getOrPut(link.cardCleanName) { HashSet() }.add(link.deckId)
            }

            val resolvedDecks = if (deckEntities.any { it.isGeneral }) {
                deckEntities
            } else {
                val now = System.currentTimeMillis()
                listOf(
                    DeckEntity(
                        id = DeckEntity.GENERAL_DECK_ID,
                        name = DeckEntity.GENERAL_DECK_NAME,
                        description = DeckEntity.GENERAL_DECK_DESCRIPTION,
                        isGeneral = true,
                        uniqueByCardName = false,
                        createdAt = now,
                        updatedAt = now,
                        deckFormat = DeckFormat.CONSTRUCTED.id
                    )
                ) + deckEntities
            }

            resolvedDecks.map { entity ->
                val domainDeck = entity.toDomain()
                if (entity.isGeneral) {
                    var ownedUniqueCount = 0
                    var totalVal = 0.0
                    var converted = false
                    for (item in allCards) {
                        val v = if (item.totalQuantity > 0) {
                            ownedUniqueCount++
                            val ownedVal = item.primaryOwnedValuation
                            if (ownedVal.totalValueInDisplayCurrency != null) {
                                converted = converted || ownedVal.isConvertedFromUsd
                            }
                            ownedVal.totalValueInDisplayCurrency
                        } else {
                            val unitVal = item.catalogUnitPrice
                            if (unitVal.unitPriceInDisplayCurrency != null) {
                                converted = converted || unitVal.isConvertedFromUsd
                            }
                            unitVal.unitPriceInDisplayCurrency
                        }
                        if (v != null) totalVal += v
                    }
                    DeckWithStats(
                        deck = domainDeck,
                        cards = allCards,
                        totalCardsCount = allCards.size,
                        ownedUniqueCount = ownedUniqueCount,
                        estimatedTotalValue = totalVal,
                        missingEstimatedCost = 0.0,
                        displayCurrency = prefs.currency,
                        hasConvertedPrices = converted
                    )
                } else {
                    val links = deckCardsByDeck[entity.id].orEmpty()
                    val entries = ArrayList<DeckCardEntry>(links.size)
                    val orderedCards = ArrayList<CardWithCollection>(links.size)
                    val sharedMap = HashMap<String, Int>()
                    var totalCopiesCount = 0
                    var ownedUniqueCount = 0
                    var ownedNeededUnits = 0
                    var totalVal = 0.0
                    var missingCost = 0.0
                    var converted = false

                    for (link in links) {
                        val item = cardById[link.cardId] ?: continue
                        val qty = link.quantity.coerceAtLeast(1)
                        val zone = DeckZone.fromId(link.zone)
                        entries.add(DeckCardEntry(item = item, quantity = qty, zone = zone))
                        orderedCards.add(item)
                        totalCopiesCount += qty

                        val ownedQty = item.totalQuantity.coerceAtLeast(0)
                        if (ownedQty > 0) ownedUniqueCount++
                        val covered = ownedQty.coerceAtMost(qty)
                        ownedNeededUnits += covered
                        val missingCopies = (qty - covered).coerceAtLeast(0)

                        val otherDecks = decksContainingBaseName[item.card.baseCardName]?.count { it != entity.id } ?: 0
                        if (otherDecks > 0) {
                            sharedMap[item.card.id] = otherDecks
                        }

                        val unit = item.catalogUnitPrice
                        val amount = unit.unitPriceInDisplayCurrency
                        if (amount != null) {
                            totalVal += amount * qty
                            if (missingCopies > 0) {
                                missingCost += amount * missingCopies
                            }
                            converted = converted || unit.isConvertedFromUsd
                        }
                    }

                    val analytics = DeckAnalyticsCalculator.computeDeckAnalyticsForEntries(
                        entries = entries,
                        ownedNeededUnits = ownedNeededUnits,
                        deckFormat = domainDeck.deckFormat
                    )

                    DeckWithStats(
                        deck = domainDeck,
                        cards = orderedCards,
                        totalCardsCount = totalCopiesCount,
                        ownedUniqueCount = ownedUniqueCount,
                        estimatedTotalValue = totalVal,
                        missingEstimatedCost = missingCost,
                        displayCurrency = prefs.currency,
                        hasConvertedPrices = converted,
                        entries = entries,
                        ownedNeededUnits = ownedNeededUnits,
                        sharedAcrossOtherDecksCount = sharedMap,
                        analytics = analytics,
                        coverCard = CardFilterEngine.pickDeckCoverCard(entries),
                        dominantRegion = CardFilterEngine.computeDeckDominantRegion(entries)
                    )
                }
            }
        }.flowOn(Dispatchers.Default)

    fun observeDeckDetail(
        deckId: String,
        cardsFlow: Flow<List<CardWithCollection>> = observeAllCardsWithCollection()
    ): Flow<DeckWithStats?> =
        observeDecksWithStats(cardsFlow).map { list ->
            list.firstOrNull { it.deck.id == deckId }
        }

    suspend fun createSpecializedDeck(
        name: String,
        description: String = "",
        uniqueByCardName: Boolean = false,
        deckFormat: DeckFormat = DeckFormat.SINGLETON
    ): String = withContext(Dispatchers.IO) {
        deckDao.ensureGeneralDeckExists()
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val trimmedName = name.trim().take(MAX_DECK_NAME_LEN).ifEmpty { "Nouveau Deck" }
        deckDao.upsertDeck(
            DeckEntity(
                id = id,
                name = trimmedName,
                description = description.trim().take(MAX_DECK_DESC_LEN),
                isGeneral = false,
                uniqueByCardName = uniqueByCardName,
                createdAt = now,
                updatedAt = now,
                deckFormat = deckFormat.id
            )
        )
        id
    }

    suspend fun renameDeck(
        deckId: String,
        newName: String,
        newDescription: String,
        uniqueByCardName: Boolean,
        deckFormat: DeckFormat? = null
    ) = withContext(Dispatchers.IO) {
        val existing = deckDao.getDeckById(deckId) ?: return@withContext
        if (existing.isGeneral) return@withContext
        deckDao.upsertDeck(
            existing.copy(
                name = newName.trim().take(MAX_DECK_NAME_LEN).ifEmpty { existing.name },
                description = newDescription.trim().take(MAX_DECK_DESC_LEN),
                uniqueByCardName = uniqueByCardName,
                deckFormat = (deckFormat ?: DeckFormat.fromId(existing.deckFormat)).id,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSpecializedDeck(deckId: String) = withContext(Dispatchers.IO) {
        deckDao.deleteSpecializedDeck(deckId)
    }

    suspend fun addCardToSpecializedDeck(
        deckId: String,
        card: RiftCard,
        zone: DeckZone = DeckZone.inferForCard(card),
        quantityDelta: Int = 1
    ): DeckAddResult = withContext(Dispatchers.IO) {
        deckDao.addCardToSpecializedDeck(
            deckId = deckId,
            cardId = card.id,
            cleanName = card.baseCardName,
            zone = zone.id,
            quantityDelta = quantityDelta
        )
    }

    suspend fun setDeckCardQuantityOrZone(
        deckId: String,
        cardId: String,
        quantity: Int? = null,
        zone: DeckZone? = null
    ) = withContext(Dispatchers.IO) {
        deckDao.setDeckCardQuantityOrZone(
            deckId = deckId,
            cardId = cardId,
            quantity = quantity,
            zone = zone
        )
    }

    suspend fun switchCardVariantInDeck(
        deckId: String,
        oldCardId: String,
        newCard: RiftCard
    ): Boolean = withContext(Dispatchers.IO) {
        deckDao.switchCardVariantInDeck(
            deckId = deckId,
            oldCardId = oldCardId,
            newCardId = newCard.id,
            newCleanName = newCard.baseCardName
        )
    }

    suspend fun removeCardFromSpecializedDeck(deckId: String, cardId: String) =
        withContext(Dispatchers.IO) {
            deckDao.removeCardFromDeck(deckId, cardId)
            deckDao.touchDeck(deckId, System.currentTimeMillis())
        }

    suspend fun syncCatalogIfEmpty(
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        deckDao.ensureGeneralDeckExists()
        if (catalogDao.getCardCount() > 0) return@withContext false
        syncCatalog(onProgress)
        true
    }

    suspend fun syncCatalog(
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): SyncReport = catalogSyncMutex.withLock {
        withContext(Dispatchers.IO) {
            deckDao.ensureGeneralDeckExists()
            val payload = catalogDataSource.fetchCatalog(onProgress)
            transactionRunner {
                catalogDao.replaceSetsAndUpsertCards(payload.sets, payload.cards)
                legacyReconciler.reconcile(payload.sets, payload.cards)
            }
            prefsRepo.setLastCatalogSyncAt(System.currentTimeMillis())
            SyncReport(setsCount = payload.sets.size, cardsCount = payload.cards.size)
        }
    }

    suspend fun syncPrices(
        force: Boolean = false,
        onlyOwnedSets: Boolean = false
    ): SyncReport = priceSyncMutex.withLock {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val latestAutoFetch = priceDao.getLatestAutoSyncTimestamp() ?: 0L
            val autoRowCount = priceDao.getAutoSyncPriceRowCount()
            val unpricedSets = if (!force) {
                catalogDao.getCompletelyUnpricedSetIds().toSet()
            } else {
                emptySet()
            }

            val isWithinTtl = !force && autoRowCount > 0 && (now - latestAutoFetch) < PRICE_TTL_MS
            if (isWithinTtl && unpricedSets.isEmpty()) {
                return@withContext SyncReport(skippedDueToTtl = true)
            }

            val sets = catalogDao.getAllSets()
            val cards = catalogDao.getAllCards()
            if (cards.isEmpty()) {
                return@withContext SyncReport(pricesCount = 0)
            }

            val targetSets = when {
                isWithinTtl && unpricedSets.isNotEmpty() -> unpricedSets
                onlyOwnedSets -> collectionDao.getOwnedSetIds().toSet().takeIf { it.isNotEmpty() }
                else -> null
            }

            val prefs = prefsRepo.current()
            val (fxRate, priceEntities) = coroutineScope {
                val fxDeferred = async { exchangeRateProvider.fetchEurPerUsd() }
                val pricesDeferred = async {
                    if (prefs.priceSourceMode == PriceSourceMode.CUSTOM_PROXY &&
                        prefs.customProxyBaseUrl.isNotBlank()
                    ) {
                        proxyDataSourceFactory(prefs.customProxyBaseUrl, prefs.customProxyApiKey)
                            .fetchPrices(sets, cards, targetSets)
                    } else {
                        tcgcsvPriceDataSource.fetchPrices(sets, cards, targetSets)
                    }
                }
                fxDeferred.await() to pricesDeferred.await()
            }

            fxRate?.let { prefsRepo.setAutoEurPerUsdRateIfAllowed(it) }

            val triggeredAlerts = if (priceEntities.isNotEmpty()) {
                var alerts: List<TriggeredWatchlistAlert> = emptyList()
                transactionRunner {
                    priceDao.upsertPrices(priceEntities)
                    prefsRepo.setLastPriceSyncAt(now)
                    alerts = historyRecorder.recordPricesAndSnapshot(priceEntities, now)
                }
                alerts
            } else {
                emptyList()
            }
            SyncReport(
                pricesCount = priceEntities.size,
                triggeredAlerts = triggeredAlerts
            )
        }
    }

    suspend fun importPriceSnapshotJson(rawJson: String): Int = withContext(Dispatchers.IO) {
        val cards = catalogDao.getAllCards()
        if (cards.isEmpty()) return@withContext 0

        val now = System.currentTimeMillis()
        val entities = CustomProxyPriceMapper.parsePayload(
            rawJson = rawJson.trimStart('\uFEFF', ' ', '\t', '\r', '\n'),
            cards = cards,
            sourceId = CustomProxyPriceMapper.CDP_SNAPSHOT_SOURCE_ID,
            json = json,
            fetchedAt = now
        )
        if (entities.isNotEmpty()) {
            transactionRunner {
                priceDao.upsertPrices(entities)
                prefsRepo.setLastPriceSyncAt(now)
                historyRecorder.recordPricesAndSnapshot(entities, now)
            }
        }
        entities.size
    }

    suspend fun exportDeckAsText(deckId: String): String = withContext(Dispatchers.IO) {
        backupManager.exportDeckAsText(deckId)
    }

    suspend fun importDeckFromText(deckId: String, rawText: String): DeckTextImportReport =
        withContext(Dispatchers.IO) {
            backupManager.importDeckFromText(deckId, rawText)
        }

    suspend fun getExactOwnedCopy(
        cardId: String,
        printing: CardPrinting,
        condition: CardCondition,
        language: CardLanguage
    ): OwnedCopy? = withContext(Dispatchers.IO) {
        collectionDao.getExactCopy(cardId, printing.name, condition.code, language.code)?.toDomain()
    }

    suspend fun restoreOwnedCopy(copy: OwnedCopy) = withContext(Dispatchers.IO) {
        collectionDao.upsertOwned(copy.toEntity())
    }

    suspend fun adjustOwnedQuantity(
        cardId: String,
        printing: CardPrinting,
        condition: CardCondition = CardCondition.NM,
        language: CardLanguage = CardLanguage.EN,
        delta: Int
    ): OwnedCopy? = withContext(Dispatchers.IO) {
        val before = collectionDao.getExactCopy(cardId, printing.name, condition.code, language.code)?.toDomain()
        val currency = prefsRepo.current().currency.code
        collectionDao.adjustQuantity(
            cardId = cardId,
            printing = printing.name,
            condition = condition.code,
            language = language.code,
            delta = delta,
            purchaseCurrency = before?.purchaseCurrency ?: currency
        )
        if (delta < 0) {
            pruneOfflineImagesIfNeeded()
        }
        before
    }

    suspend fun adjustOwnedBatch(
        cardIds: Collection<String>,
        printing: CardPrinting = CardPrinting.NORMAL,
        condition: CardCondition = CardCondition.NM,
        language: CardLanguage? = null,
        delta: Int
    ) = withContext(Dispatchers.IO) {
        if (cardIds.isEmpty() || delta == 0) return@withContext
        val prefs = prefsRepo.current()
        val lang = language ?: prefs.defaultCardLanguage
        transactionRunner {
            for (cid in cardIds) {
                val before = collectionDao.getExactCopy(cid, printing.name, condition.code, lang.code)?.toDomain()
                collectionDao.adjustQuantity(
                    cardId = cid,
                    printing = printing.name,
                    condition = condition.code,
                    language = lang.code,
                    delta = delta,
                    purchaseCurrency = before?.purchaseCurrency ?: prefs.currency.code
                )
            }
        }
        if (delta < 0) {
            pruneOfflineImagesIfNeeded()
        }
    }

    suspend fun setOwnedCopy(
        cardId: String,
        printing: CardPrinting,
        condition: CardCondition,
        language: CardLanguage,
        quantity: Int,
        purchasePrice: Double?,
        purchaseCurrency: String? = null
    ) = withContext(Dispatchers.IO) {
        val sanitizedPrice = purchasePrice?.takeIf { it.isFinite() && it in 0.0..MAX_PRICE }
        val resolvedCurrency = purchaseCurrency?.uppercase()?.takeIf { it in SUPPORTED_CURRENCIES }
            ?: prefsRepo.current().currency.code
        collectionDao.setExactCopy(
            cardId = cardId,
            printing = printing.name,
            condition = condition.code,
            language = language.code,
            quantity = quantity.coerceIn(0, MAX_QUANTITY),
            purchasePrice = sanitizedPrice,
            purchaseCurrency = resolvedCurrency
        )
        if (quantity <= 0) {
            pruneOfflineImagesIfNeeded()
        }
    }

    fun observePriceHistoryForCard(cardId: String): Flow<List<PriceHistoryPoint>> =
        priceHistoryDao?.observeHistoryForCard(cardId)
            ?.map { list -> list.map { it.toDomain() } }
            ?.flowOn(Dispatchers.Default)
            ?: flowOf(emptyList())

    fun observePortfolioSnapshots(): Flow<List<PortfolioSnapshotPoint>> =
        priceHistoryDao?.observePortfolioSnapshots()
            ?.map { list -> list.map { it.toDomain() } }
            ?.flowOn(Dispatchers.Default)
            ?: flowOf(emptyList())

    fun observeAllWatchlistAlerts(): Flow<List<WatchlistAlert>> =
        priceHistoryDao?.observeAllWatchlistAlerts()
            ?.map { list -> list.map { it.toDomain() } }
            ?.flowOn(Dispatchers.Default)
            ?: emptyFlow()

    fun observeWatchlistForCard(cardId: String): Flow<List<WatchlistAlert>> =
        priceHistoryDao?.observeWatchlistForCard(cardId)
            ?.map { list -> list.map { it.toDomain() } }
            ?.flowOn(Dispatchers.Default)
            ?: flowOf(emptyList())

    suspend fun upsertWatchlistAlert(
        cardId: String,
        printing: CardPrinting,
        targetPrice: Double,
        currency: CurrencyPreference,
        direction: WatchlistDirection,
        enabled: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val dao = priceHistoryDao ?: return@withContext
        val sanitized = targetPrice.takeIf { it.isFinite() && it in 0.0..MAX_PRICE } ?: return@withContext
        dao.upsertWatchlistAlert(
            WatchlistAlertEntity(
                cardId = cardId,
                printing = printing.name,
                targetPrice = sanitized,
                currency = currency.code,
                direction = direction.id,
                enabled = enabled,
                lastTriggeredAt = null
            )
        )
    }

    suspend fun deleteWatchlistAlert(
        cardId: String,
        printing: CardPrinting,
        direction: WatchlistDirection
    ) = withContext(Dispatchers.IO) {
        priceHistoryDao?.deleteWatchlistAlert(cardId, printing.name, direction.id)
    }

    fun observePriceMovers(
        cardsFlow: Flow<List<CardWithCollection>>,
        sinceDays: Long = 7L,
        limit: Int = 5
    ): Flow<List<PriceMoverEntry>> {
        val dao = priceHistoryDao ?: return flowOf(emptyList())
        val sinceEpoch = System.currentTimeMillis() / PriceHistoryRecorder.MILLIS_PER_DAY - sinceDays
        val priceRelevantCardsFlow = cardsFlow.distinctUntilChanged { old, new ->
            old.size == new.size && old.indices.all { idx ->
                val a = old[idx]
                val b = new[idx]
                a.card.id == b.card.id &&
                    a.catalogUnitPrice.unitPriceInDisplayCurrency == b.catalogUnitPrice.unitPriceInDisplayCurrency &&
                    a.card.defaultPrinting == b.card.defaultPrinting &&
                    a.card.imageUrl == b.card.imageUrl
            }
        }
        return combine(
            priceRelevantCardsFlow,
            dao.observeHistorySince(sinceEpoch),
            prefsRepo.preferences
        ) { cards, history, prefs ->
            val currentDay = System.currentTimeMillis() / PriceHistoryRecorder.MILLIS_PER_DAY
            computePriceMoversFromHistory(
                cards = cards,
                history = history,
                prefs = prefs,
                nowDay = currentDay,
                limit = limit
            )
        }.flowOn(Dispatchers.Default)
    }

    suspend fun computePriceMovers(
        cards: List<CardWithCollection>,
        sinceDays: Long = 7L,
        limit: Int = 5
    ): List<PriceMoverEntry> = withContext(Dispatchers.Default) {
        val dao = priceHistoryDao ?: return@withContext emptyList()
        if (cards.isEmpty()) return@withContext emptyList()
        val prefs = prefsRepo.current()
        val nowDay = System.currentTimeMillis() / PriceHistoryRecorder.MILLIS_PER_DAY
        val history = dao.getHistorySince(nowDay - sinceDays)
        computePriceMoversFromHistory(
            cards = cards,
            history = history,
            prefs = prefs,
            nowDay = nowDay,
            limit = limit
        )
    }

    private fun computePriceMoversFromHistory(
        cards: List<CardWithCollection>,
        history: List<com.riftbound.vault.data.local.entity.PriceHistoryEntity>,
        prefs: UserPreferences,
        nowDay: Long,
        limit: Int
    ): List<PriceMoverEntry> {
        if (cards.isEmpty() || history.isEmpty()) return emptyList()

        val cardsById = cards.associateBy { it.card.id }
        val byCard = history.groupBy { it.cardId }
        val movers = ArrayList<PriceMoverEntry>()

        for ((cardId, points) in byCard) {
            val item = cardsById[cardId] ?: continue
            val current = item.catalogUnitPrice.unitPriceInDisplayCurrency ?: continue
            val targetPrinting = (item.catalogUnitPrice.matchedPrinting ?: item.card.defaultPrinting).name
            val earliestPoint = points
                .filter {
                    it.dayEpoch < nowDay &&
                        it.printing == targetPrinting &&
                        (it.marketPrice ?: it.lowPrice) != null
                }
                .minByOrNull { it.dayEpoch }
                ?: continue
            val rawPrev = when (prefs.valuationBasis) {
                ValuationBasis.LOW -> earliestPoint.lowPrice ?: earliestPoint.marketPrice
                else -> earliestPoint.marketPrice ?: earliestPoint.lowPrice
            } ?: continue
            val (prevDisplay, _) = PriceValuationCalculator.convertAmount(
                amount = rawPrev,
                fromCurrency = earliestPoint.currency,
                targetCurrency = prefs.currency,
                eurPerUsdRate = prefs.eurPerUsdRate
            )
            if (prevDisplay <= 0.05) continue
            val delta = current - prevDisplay
            val pct = (delta / prevDisplay) * 100.0
            if (kotlin.math.abs(pct) < 2.0) continue
            movers.add(
                PriceMoverEntry(
                    item = item,
                    previousPriceDisplay = prevDisplay,
                    currentPriceDisplay = current,
                    deltaDisplay = delta,
                    deltaPercent = pct
                )
            )
        }
        return movers.sortedByDescending { kotlin.math.abs(it.deltaPercent) }.take(limit)
    }

    suspend fun exportCollectionJson(): String = withContext(Dispatchers.IO) {
        backupManager.exportCollectionJson()
    }

    suspend fun importCollectionJson(rawJson: String, replaceExisting: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            backupManager.importCollectionJson(rawJson, replaceExisting)
        }

    suspend fun getOwnedImageUrls(): List<String> = withContext(Dispatchers.IO) {
        collectionDao.getOwnedImageUrls()
    }

    suspend fun getOwnedAndFavoriteImageUrls(): List<String> = withContext(Dispatchers.IO) {
        collectionDao.getOwnedAndFavoriteImageUrls()
    }

    suspend fun pruneOfflineImagesIfNeeded(): Int = withContext(Dispatchers.IO) {
        val store = offlineImageStore ?: return@withContext 0
        runCatching {
            val active = (collectionDao.getOwnedAndFavoriteImageUrls() + RuneterraRegionCatalog.allCrestUrls).toSet()
            store.pruneToKeep(active)
        }.getOrDefault(0)
    }

    suspend fun updateCurrency(currency: CurrencyPreference) {
        prefsRepo.setCurrency(currency)
    }

    suspend fun updateDefaultCardLanguage(language: CardLanguage) {
        prefsRepo.setDefaultCardLanguage(language)
    }

    suspend fun updateValuationBasis(basis: ValuationBasis) {
        prefsRepo.setValuationBasis(basis)
    }

    suspend fun updateEurPerUsdRate(rate: Double, manualOverride: Boolean) {
        prefsRepo.setEurPerUsdRate(rate, manualOverride = manualOverride)
    }

    suspend fun clearManualFxOverride() {
        prefsRepo.clearManualFxOverride()
    }

    suspend fun updatePriceSourceConfig(
        mode: PriceSourceMode,
        proxyUrl: String,
        apiKey: String
    ) {
        prefsRepo.setPriceSourceConfig(mode, proxyUrl, apiKey)
    }

    suspend fun updateRegionTheme(theme: RegionTheme) {
        prefsRepo.setRegionTheme(theme)
    }

    suspend fun updateImageCacheLimit(limit: ImageCacheSizeLimit) {
        prefsRepo.setImageCacheLimit(limit)
    }

    suspend fun updateImageDataSaverEnabled(enabled: Boolean) {
        prefsRepo.setImageDataSaverEnabled(enabled)
    }

    companion object {
        const val PRICE_TTL_MS = 24L * 60L * 60L * 1000L
        const val MAX_QUANTITY = 99_999
        const val MAX_PRICE = 1_000_000.0
        const val MAX_DECK_NAME_LEN = 80
        const val MAX_DECK_DESC_LEN = 500
        internal val SUPPORTED_CURRENCIES = setOf("EUR", "USD")
        internal val SAFE_DECK_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
    }
}
