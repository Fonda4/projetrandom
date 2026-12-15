package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.DeckDao
import com.riftbound.vault.data.local.dao.PriceDao
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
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
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckMembershipForCard
import com.riftbound.vault.domain.model.DeckTextCodec
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.PriceValuationCalculator
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class SyncReport(
    val setsCount: Int = 0,
    val cardsCount: Int = 0,
    val pricesCount: Int = 0,
    val skippedDueToTtl: Boolean = false
)

data class DeckTextImportReport(
    val addedCount: Int,
    val blockedDuplicateCount: Int,
    val unmatchedLines: List<String>,
    val truncatedLinesCount: Int = 0
)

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
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val proxyDataSourceFactory: (String, String) -> PriceDataSource = { url, key ->
        CustomProxyPriceDataSource(http = http, proxyBaseUrl = url, apiKey = key, json = json)
    }
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val catalogSyncMutex = Mutex()
    private val priceSyncMutex = Mutex()

    val userPreferences: Flow<UserPreferences> = prefsRepo.preferences

    private val sharedAllCardsFlow: SharedFlow<List<CardWithCollection>> =
        combine(
            catalogDao.observeAllCards(),
            collectionDao.observeAllOwned(),
            priceDao.observeAllPrices(),
            prefsRepo.preferences
        ) { cards, owned, prices, prefs ->
            val ownedByCard = owned.groupBy { it.cardId }
            val pricesByCard = prices.groupBy { it.cardId }

            cards.map { entity ->
                val domainCard = entity.toDomain()
                val domainOwned = ownedByCard[entity.id].orEmpty().map { it.toDomain() }
                val domainPrices = pricesByCard[entity.id].orEmpty().map { it.toDomain() }
                CardWithCollection(
                    card = domainCard,
                    ownedCopies = domainOwned,
                    prices = domainPrices,
                    displayCurrency = prefs.currency,
                    eurPerUsdRate = prefs.eurPerUsdRate
                )
            }
        }
            .flowOn(Dispatchers.Default)
            .shareIn(repoScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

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
            prefsRepo.preferences
        ) { cardEntity, ownedEntities, priceEntities, prefs ->
            cardEntity?.let { entity ->
                CardWithCollection(
                    card = entity.toDomain(),
                    ownedCopies = ownedEntities.map { it.toDomain() },
                    prices = priceEntities.map { it.toDomain() },
                    displayCurrency = prefs.currency,
                    eurPerUsdRate = prefs.eurPerUsdRate
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeCollectionSummary(
        cardsFlow: Flow<List<CardWithCollection>> = observeAllCardsWithCollection()
    ): Flow<CollectionSummary> =
        combine(cardsFlow, prefsRepo.preferences) { allCards, prefs ->
            val ownedCards = allCards.filter { it.totalQuantity > 0 }
            var totalCopies = 0
            var estimatedTotal = 0.0
            var trackedInvested = 0.0
            var trackedMarket = 0.0
            var trackedCopies = 0
            var trackedConverted = false
            var pricedUniqueCards = 0
            var anyConverted = false

            for (item in ownedCards) {
                totalCopies += item.totalQuantity
                val valuation = item.primaryOwnedValuation
                if (valuation.totalValueInDisplayCurrency != null) {
                    estimatedTotal += valuation.totalValueInDisplayCurrency
                    pricedUniqueCards++
                    anyConverted = anyConverted || valuation.isConvertedFromUsd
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
                            eurPerUsdRate = prefs.eurPerUsdRate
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
                uniqueCards = ownedCards.size,
                estimatedTotalValue = estimatedTotal,
                totalInvestedValue = trackedInvested,
                trackedMarketValue = trackedMarket,
                trackedCopiesCount = trackedCopies,
                trackedHasConvertedPrices = trackedConverted,
                pricedUniqueCards = pricedUniqueCards,
                displayCurrency = prefs.currency,
                hasConvertedPrices = anyConverted,
                lastPriceSyncAt = prefs.lastPriceSyncAt.takeIf { it > 0L }
            )
        }.flowOn(Dispatchers.Default)

    suspend fun ensureGeneralDeck() = withContext(Dispatchers.IO) {
        deckDao.ensureGeneralDeckExists()
    }

    /**
     * Lightweight membership projection for [CardDetailScreen]: avoids recomputing catalog-wide
     * valuations when inspecting a single card.
     */
    fun observeDeckMembershipsForCard(
        cardId: String,
        baseCardName: String
    ): Flow<List<DeckMembershipForCard>> =
        combine(
            deckDao.observeAllDecks(),
            deckDao.observeAllDeckCards()
        ) { decks, allLinks ->
            val linksByDeck = allLinks.groupBy { it.deckId }
            decks
                .filter { !it.isGeneral }
                .map { entity ->
                    val links = linksByDeck[entity.id].orEmpty()
                    DeckMembershipForCard(
                        deck = entity.toDomain(),
                        totalCardsCount = links.size,
                        containsExactCard = links.any { it.cardId == cardId },
                        containsSameBaseName = baseCardName.isNotEmpty() &&
                            links.any { it.cardCleanName == baseCardName }
                    )
                }
        }.flowOn(Dispatchers.Default)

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

            val resolvedDecks = if (deckEntities.any { it.isGeneral }) {
                deckEntities
            } else {
                val now = System.currentTimeMillis()
                listOf(
                    DeckEntity(
                        id = DeckEntity.GENERAL_DECK_ID,
                        name = "Deck Général (Toutes les cartes)",
                        description = "Vue complète de toutes les cartes et exclusives disponibles.",
                        isGeneral = true,
                        uniqueByCardName = false,
                        createdAt = now,
                        updatedAt = now
                    )
                ) + deckEntities
            }

            resolvedDecks.map { entity ->
                val domainDeck = entity.toDomain()
                if (entity.isGeneral) {
                    val owned = allCards.filter { it.totalQuantity > 0 }
                    var totalVal = 0.0
                    var converted = false
                    for (item in allCards) {
                        val v = if (item.totalQuantity > 0) {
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
                        if (v != null) {
                            totalVal += v
                        }
                    }
                    DeckWithStats(
                        deck = domainDeck,
                        cards = allCards,
                        totalCardsCount = allCards.size,
                        ownedUniqueCount = owned.size,
                        estimatedTotalValue = totalVal,
                        missingEstimatedCost = 0.0,
                        displayCurrency = prefs.currency,
                        hasConvertedPrices = converted
                    )
                } else {
                    val deckCards = deckCardsByDeck[entity.id].orEmpty()
                        .mapNotNull { link -> cardById[link.cardId] }
                    var totalVal = 0.0
                    var missingCost = 0.0
                    var ownedCount = 0
                    var converted = false
                    for (item in deckCards) {
                        if (item.totalQuantity > 0) ownedCount++
                        val unit = item.catalogUnitPrice
                        val amount = unit.unitPriceInDisplayCurrency
                        if (amount != null) {
                            totalVal += amount
                            if (item.totalQuantity == 0) {
                                missingCost += amount
                            }
                            converted = converted || unit.isConvertedFromUsd
                        }
                    }
                    DeckWithStats(
                        deck = domainDeck,
                        cards = deckCards,
                        totalCardsCount = deckCards.size,
                        ownedUniqueCount = ownedCount,
                        estimatedTotalValue = totalVal,
                        missingEstimatedCost = missingCost,
                        displayCurrency = prefs.currency,
                        hasConvertedPrices = converted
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
        uniqueByCardName: Boolean = false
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
                updatedAt = now
            )
        )
        id
    }

    suspend fun renameDeck(
        deckId: String,
        newName: String,
        newDescription: String,
        uniqueByCardName: Boolean
    ) = withContext(Dispatchers.IO) {
        val existing = deckDao.getDeckById(deckId) ?: return@withContext
        if (existing.isGeneral) return@withContext
        deckDao.upsertDeck(
            existing.copy(
                name = newName.trim().take(MAX_DECK_NAME_LEN).ifEmpty { existing.name },
                description = newDescription.trim().take(MAX_DECK_DESC_LEN),
                uniqueByCardName = uniqueByCardName,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSpecializedDeck(deckId: String) = withContext(Dispatchers.IO) {
        deckDao.deleteSpecializedDeck(deckId)
    }

    suspend fun addCardToSpecializedDeck(deckId: String, card: RiftCard): DeckAddResult =
        withContext(Dispatchers.IO) {
            deckDao.addCardToSpecializedDeck(
                deckId = deckId,
                cardId = card.id,
                cleanName = card.baseCardName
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
                reconcileLegacyTcgcsvEntries(payload.sets, payload.cards)
            }
            prefsRepo.setLastCatalogSyncAt(System.currentTimeMillis())
            SyncReport(setsCount = payload.sets.size, cardsCount = payload.cards.size)
        }
    }

    /**
     * When Riftcodex starts indexing an expansion that was previously imported via TCGCSV
     * (`tcgcsv_*` / `tcgcsv_set_*`), migrates owned copies, deck memberships, and prices to the
     * official Riftcodex card UUID and deletes obsolete placeholder entries.
     */
    private suspend fun reconcileLegacyTcgcsvEntries(
        incomingSets: List<CardSetEntity>,
        incomingCards: List<CardEntity>
    ) {
        val officialCards = incomingCards.filterNot { it.id.startsWith("tcgcsv_") }
        val officialSets = incomingSets.filterNot { it.id.startsWith("tcgcsv_set_") }
        if (officialCards.isEmpty() && officialSets.isEmpty()) return

        val officialByTcgId = officialCards
            .mapNotNull { c -> c.tcgplayerId?.takeIf { it.isNotBlank() }?.let { it to c } }
            .toMap()
        val officialBySetAndNum = officialCards
            .groupBy { it.setId.uppercase() to it.collectorNumber }

        val legacyCards = catalogDao.getCardsWithPrefix("tcgcsv_")
        val now = System.currentTimeMillis()
        for (legacy in legacyCards) {
            val replacement = legacy.tcgplayerId?.let { officialByTcgId[it] }
                ?: officialBySetAndNum[legacy.setId.uppercase() to legacy.collectorNumber]?.firstOrNull { candidate ->
                    candidate.isAlternateArt == legacy.isAlternateArt &&
                        candidate.isSignature == legacy.isSignature &&
                        candidate.isOvernumbered == legacy.isOvernumbered
                }
                ?: continue

            if (replacement.id == legacy.id) continue

            // Migrate owned copies (summing quantities if a copy already exists on replacement)
            val legacyOwned = collectionDao.getOwnedForCard(legacy.id)
            for (owned in legacyOwned) {
                val existingTarget = collectionDao.getExactCopy(
                    replacement.id,
                    owned.printing,
                    owned.condition,
                    owned.language
                )
                val mergedQty = ((existingTarget?.quantity ?: 0) + owned.quantity).coerceAtMost(MAX_QUANTITY)
                collectionDao.upsertOwned(
                    owned.copy(
                        cardId = replacement.id,
                        quantity = mergedQty,
                        purchasePrice = existingTarget?.purchasePrice ?: owned.purchasePrice,
                        purchaseCurrency = existingTarget?.purchaseCurrency ?: owned.purchaseCurrency,
                        updatedAt = maxOf(existingTarget?.updatedAt ?: 0L, owned.updatedAt)
                    )
                )
            }
            if (legacyOwned.isNotEmpty()) {
                collectionDao.deleteOwnedForCard(legacy.id)
            }

            // Migrate specialized deck links
            val legacyLinks = deckDao.getDeckLinksForCard(legacy.id)
            if (legacyLinks.isNotEmpty()) {
                val replacementBaseName = replacement.toDomain().baseCardName
                val migratedLinks = legacyLinks.map { link ->
                    link.copy(
                        cardId = replacement.id,
                        cardCleanName = replacementBaseName,
                        addedAt = link.addedAt.coerceAtLeast(now)
                    )
                }
                deckDao.insertDeckCardsIgnore(migratedLinks)
                deckDao.deleteLinksForCard(legacy.id)
            }

            // Migrate prices if replacement lacks them
            val legacyPrices = priceDao.getPricesForCard(legacy.id)
            if (legacyPrices.isNotEmpty()) {
                val targetPrices = priceDao.getPricesForCard(replacement.id)
                    .map { it.source to it.printing }
                    .toSet()
                val toMigrate = legacyPrices
                    .filter { (it.source to it.printing) !in targetPrices }
                    .map { it.copy(cardId = replacement.id) }
                if (toMigrate.isNotEmpty()) {
                    priceDao.upsertPrices(toMigrate)
                }
                priceDao.deletePricesForCard(legacy.id)
            }

            catalogDao.deleteCardById(legacy.id)
        }

        val officialSetAbbrs = officialSets.map { it.setId.uppercase() }.toSet()
        val officialGroupIds = officialSets.mapNotNull { it.tcgplayerGroupId }.toSet()
        val legacySets = catalogDao.getSetsWithPrefix("tcgcsv_set_")
        for (legacySet in legacySets) {
            val superseded = legacySet.setId.uppercase() in officialSetAbbrs ||
                (legacySet.tcgplayerGroupId != null && legacySet.tcgplayerGroupId in officialGroupIds)
            if (superseded) {
                catalogDao.deleteSetById(legacySet.id)
            }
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

            fxRate?.let { prefsRepo.setEurPerUsdRate(it) }

            if (priceEntities.isNotEmpty()) {
                priceDao.upsertPrices(priceEntities)
                prefsRepo.setLastPriceSyncAt(now)
            }
            SyncReport(pricesCount = priceEntities.size)
        }
    }

    suspend fun importPriceSnapshotJson(rawJson: String): Int = withContext(Dispatchers.IO) {
        val cards = catalogDao.getAllCards()
        if (cards.isEmpty()) return@withContext 0

        val now = System.currentTimeMillis()
        val entities = CustomProxyPriceMapper.parsePayload(
            rawJson = rawJson.stripJsonBom(),
            cards = cards,
            sourceId = CustomProxyPriceMapper.CDP_SNAPSHOT_SOURCE_ID,
            json = json,
            fetchedAt = now
        )
        if (entities.isNotEmpty()) {
            priceDao.upsertPrices(entities)
            prefsRepo.setLastPriceSyncAt(now)
        }
        entities.size
    }

    suspend fun exportDeckAsText(deckId: String): String = withContext(Dispatchers.IO) {
        val deck = deckDao.getDeckById(deckId) ?: return@withContext ""
        val cardsById = catalogDao.getAllCards().associateBy { it.id }
        val entries = if (deck.isGeneral) {
            collectionDao.getAllOwned()
                .groupBy { it.cardId }
                .mapNotNull { (cardId, copies) ->
                    val card = cardsById[cardId]?.toDomain() ?: return@mapNotNull null
                    copies.sumOf { it.quantity } to card
                }
        } else {
            deckDao.getDeckCards(deckId)
                .mapNotNull { link ->
                    val card = cardsById[link.cardId]?.toDomain() ?: return@mapNotNull null
                    1 to card
                }
        }
        DeckTextCodec.export(deck.name, entries)
    }

    suspend fun importDeckFromText(deckId: String, rawText: String): DeckTextImportReport =
        withContext(Dispatchers.IO) {
            val deck = deckDao.getDeckById(deckId)
                ?: return@withContext DeckTextImportReport(0, 0, emptyList())
            if (deck.isGeneral) {
                return@withContext DeckTextImportReport(0, 0, emptyList())
            }

            val allCards = catalogDao.getAllCards().map { it.toDomain() }
            val parsed = DeckTextCodec.parse(rawText, allCards)

            val entries = parsed.resolvedCards.map { card -> card.id to card.baseCardName }
            val (added, blocked) = deckDao.addCardsBatchToSpecializedDeck(
                deckId = deckId,
                entries = entries
            )

            DeckTextImportReport(
                addedCount = added,
                blockedDuplicateCount = blocked,
                unmatchedLines = parsed.unmatchedLines,
                truncatedLinesCount = parsed.truncatedLinesCount
            )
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
        before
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
    }

    suspend fun exportCollectionJson(): String = withContext(Dispatchers.IO) {
        val owned = collectionDao.getAllOwned()
        val cardsById = catalogDao.getAllCards().associateBy { it.id }
        val specializedDecks = deckDao.getAllDecks().filter { !it.isGeneral }
        val deckLinksByDeck = deckDao.getAllDeckCards().groupBy { it.deckId }

        val backup = CollectionBackupDto(
            formatVersion = 2,
            exportedAt = System.currentTimeMillis(),
            items = owned.map { entity ->
                CollectionBackupItemDto(
                    cardId = entity.cardId,
                    riftboundId = cardsById[entity.cardId]?.riftboundId.orEmpty(),
                    printing = entity.printing,
                    condition = entity.condition,
                    language = entity.language,
                    quantity = entity.quantity,
                    purchasePrice = entity.purchasePrice,
                    purchaseCurrency = entity.purchaseCurrency
                )
            },
            decks = specializedDecks.map { deck ->
                val links = deckLinksByDeck[deck.id].orEmpty()
                DeckBackupDto(
                    id = deck.id,
                    name = deck.name,
                    description = deck.description,
                    uniqueByCardName = deck.uniqueByCardName,
                    cardIds = links.map { it.cardId },
                    riftboundIds = links.map { cardsById[it.cardId]?.riftboundId.orEmpty() }
                )
            }
        )
        json.encodeToString(backup)
    }

    suspend fun importCollectionJson(rawJson: String, replaceExisting: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            deckDao.ensureGeneralDeckExists()
            val backup = json.decodeFromString<CollectionBackupDto>(rawJson.stripJsonBom())
            val allCards = catalogDao.getAllCards()
            if (replaceExisting && allCards.isEmpty()) {
                throw IllegalStateException("Synchronisez d'abord le catalogue avant un import en mode remplacement.")
            }

            val byId = allCards.associateBy { it.id }
            val byRiftboundId = allCards.associateBy { it.riftboundId.uppercase() }

            val now = System.currentTimeMillis()
            val validEntities = backup.items.mapNotNull { item ->
                val resolvedCard = byId[item.cardId]
                    ?: item.riftboundId.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                    ?: return@mapNotNull null

                if (item.quantity !in 1..MAX_QUANTITY) return@mapNotNull null
                val sanitizedPrice = item.purchasePrice?.takeIf { it.isFinite() && it in 0.0..MAX_PRICE }
                val currency = item.purchaseCurrency.trim().uppercase().takeIf { it in SUPPORTED_CURRENCIES } ?: "EUR"

                OwnedCardEntity(
                    cardId = resolvedCard.id,
                    printing = CardPrinting.fromString(item.printing).name,
                    condition = CardCondition.fromCode(item.condition).code,
                    language = CardLanguage.fromCode(item.language).code,
                    quantity = item.quantity,
                    purchasePrice = sanitizedPrice,
                    updatedAt = now,
                    purchaseCurrency = currency
                )
            }

            if (replaceExisting && backup.items.isNotEmpty() && validEntities.isEmpty()) {
                throw IllegalArgumentException("Aucune carte du fichier n'a pu être reconnue dans le catalogue actuel.")
            }

            val preparedDecks = backup.decks.map { deckDto ->
                val rawId = deckDto.id.trim()
                val deckId = rawId.takeIf {
                    it != DeckEntity.GENERAL_DECK_ID && SAFE_DECK_ID_REGEX.matches(it)
                } ?: UUID.randomUUID().toString()
                val deckEntity = DeckEntity(
                    id = deckId,
                    name = deckDto.name.trim().take(MAX_DECK_NAME_LEN).ifBlank { "Deck importé" },
                    description = deckDto.description.trim().take(MAX_DECK_DESC_LEN),
                    isGeneral = false,
                    uniqueByCardName = deckDto.uniqueByCardName,
                    createdAt = now,
                    updatedAt = now
                )
                val entries = deckDto.cardIds.mapIndexedNotNull { idx, cid ->
                    val fallbackRid = deckDto.riftboundIds.getOrNull(idx).orEmpty()
                    val resolved = byId[cid]
                        ?: fallbackRid.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                        ?: return@mapIndexedNotNull null
                    resolved.id to resolved.toDomain().baseCardName
                }
                deckEntity to entries
            }

            transactionRunner {
                if (replaceExisting) {
                    collectionDao.clearAllOwned()
                    deckDao.clearAllSpecializedDecks()
                }
                if (validEntities.isNotEmpty()) {
                    collectionDao.upsertOwnedAll(validEntities)
                }
                preparedDecks.forEach { (deckEntity, entries) ->
                    deckDao.upsertDeck(deckEntity)
                    if (entries.isNotEmpty()) {
                        deckDao.addCardsBatchToSpecializedDeck(
                            deckId = deckEntity.id,
                            entries = entries,
                            nowMs = now
                        )
                    }
                }
            }

            validEntities.size
        }

    suspend fun getOwnedImageUrls(): List<String> = withContext(Dispatchers.IO) {
        collectionDao.getOwnedImageUrls()
    }

    suspend fun updateCurrency(currency: CurrencyPreference) {
        prefsRepo.setCurrency(currency)
    }

    suspend fun updateDefaultCardLanguage(language: CardLanguage) {
        prefsRepo.setDefaultCardLanguage(language)
    }

    suspend fun updatePriceSourceConfig(
        mode: PriceSourceMode,
        proxyUrl: String,
        apiKey: String
    ) {
        prefsRepo.setPriceSourceConfig(mode, proxyUrl, apiKey)
    }

    private fun String.stripJsonBom(): String =
        trimStart('\uFEFF', ' ', '\t', '\r', '\n')

    companion object {
        const val PRICE_TTL_MS = 24L * 60L * 60L * 1000L
        const val MAX_QUANTITY = 99_999
        const val MAX_PRICE = 1_000_000.0
        const val MAX_DECK_NAME_LEN = 80
        const val MAX_DECK_DESC_LEN = 500
        private val SUPPORTED_CURRENCIES = setOf("EUR", "USD")
        private val SAFE_DECK_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
    }
}
