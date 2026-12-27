package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.dao.CardJournalDao
import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.DeckDao
import com.riftbound.vault.data.local.dao.FavoriteDao
import com.riftbound.vault.data.local.dao.ExhibitionDao
import com.riftbound.vault.data.local.entity.CardJournalEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.ExhibitionCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionEntity
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.data.local.toDomain
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckTextCodec
import com.riftbound.vault.domain.model.DeckZone
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

internal class CollectionBackupManager(
    private val catalogDao: CatalogDao,
    private val collectionDao: CollectionDao,
    private val deckDao: DeckDao,
    private val json: Json,
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit,
    private val exhibitionDao: ExhibitionDao,
    private val favoriteDao: FavoriteDao? = null,
    private val cardJournalDao: CardJournalDao? = null
) {
    private val exportJson: Json = Json(json) { encodeDefaults = true }

    suspend fun exportCollectionJson(): String {
        var backup: CollectionBackupDto? = null
        transactionRunner {
            val owned = collectionDao.getAllOwned()
            val cardsById = catalogDao.getAllCards().associateBy { it.id }
            val specializedDecks = deckDao.getAllDecks().filter { !it.isGeneral }
            val deckLinksByDeck = deckDao.getAllDeckCards().groupBy { it.deckId }
            val favorites = favoriteDao?.getAllFavorites().orEmpty()
            val journals = cardJournalDao?.getAllJournals().orEmpty()
            val exhibitions = exhibitionDao.getAllExhibitions()
            val exhibitionLinksByExhibition = exhibitionDao.getAllExhibitionCards()
                .groupBy { it.exhibitionId }

            backup = CollectionBackupDto(
                formatVersion = 5,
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
                        purchaseCurrency = entity.purchaseCurrency,
                        acquiredAt = entity.acquiredAt
                    )
                },
                decks = specializedDecks.map { deck ->
                    val links = deckLinksByDeck[deck.id].orEmpty()
                    DeckBackupDto(
                        id = deck.id,
                        name = deck.name,
                        description = deck.description,
                        uniqueByCardName = deck.uniqueByCardName,
                        deckFormat = deck.deckFormat,
                        cardIds = links.map { it.cardId },
                        riftboundIds = links.map { cardsById[it.cardId]?.riftboundId.orEmpty() },
                        entries = links.map { link ->
                            DeckCardBackupDto(
                                cardId = link.cardId,
                                riftboundId = cardsById[link.cardId]?.riftboundId.orEmpty(),
                                quantity = link.quantity,
                                zone = link.zone
                            )
                        }
                    )
                },
                favoriteCardIds = favorites.map { it.cardId },
                favoriteRiftboundIds = favorites.map { cardsById[it.cardId]?.riftboundId.orEmpty() },
                journal = journals.map { entity ->
                    CardJournalBackupDto(
                        cardId = entity.cardId,
                        riftboundId = cardsById[entity.cardId]?.riftboundId.orEmpty(),
                        note = entity.note,
                        updatedAt = entity.updatedAt
                    )
                },
                exhibitions = exhibitions.map { exhibition ->
                    val links = exhibitionLinksByExhibition[exhibition.id].orEmpty().sortedBy { it.position }
                    val cardIds = links.map { it.cardId }
                    ExhibitionBackupDto(
                        id = exhibition.id,
                        title = exhibition.title,
                        description = exhibition.description,
                        coverCardId = exhibition.coverCardId,
                        coverRiftboundId = exhibition.coverCardId?.let { cardsById[it] }?.riftboundId.orEmpty(),
                        cardIds = cardIds,
                        riftboundIds = cardIds.map { cardsById[it]?.riftboundId.orEmpty() },
                        createdAt = exhibition.createdAt,
                        updatedAt = exhibition.updatedAt
                    )
                }
            )
        }
        return exportJson.encodeToString(requireNotNull(backup))
    }

    suspend fun importCollectionJson(rawJson: String, replaceExisting: Boolean): Int {
        val backup = json.decodeFromString<CollectionBackupDto>(rawJson.stripJsonBom())
        require(backup.formatVersion in 1..5) {
            "Version de sauvegarde non prise en charge : ${backup.formatVersion}."
        }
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

            if (item.quantity !in 1..CollectionRepository.MAX_QUANTITY) return@mapNotNull null
            val sanitizedPrice = item.purchasePrice?.takeIf {
                it.isFinite() && it in 0.0..CollectionRepository.MAX_PRICE
            }
            val currency = item.purchaseCurrency.trim().uppercase()
                .takeIf { it in CollectionRepository.SUPPORTED_CURRENCIES } ?: "EUR"

            OwnedCardEntity(
                cardId = resolvedCard.id,
                printing = CardPrinting.fromString(item.printing).name,
                condition = CardCondition.fromCode(item.condition).code,
                language = CardLanguage.fromCode(item.language).code,
                quantity = item.quantity,
                purchasePrice = sanitizedPrice,
                updatedAt = now,
                purchaseCurrency = currency,
                acquiredAt = item.acquiredAt.takeIf { it > 0L } ?: now
            )
        }

        if (replaceExisting && backup.items.isNotEmpty() && validEntities.isEmpty()) {
            throw IllegalArgumentException("Aucune carte du fichier n'a pu être reconnue dans le catalogue actuel.")
        }

        val preparedDecks = backup.decks.map { deckDto ->
            val rawId = deckDto.id.trim()
            val deckId = rawId.takeIf {
                it != DeckEntity.GENERAL_DECK_ID && CollectionRepository.SAFE_DECK_ID_REGEX.matches(it)
            } ?: UUID.randomUUID().toString()
            val resolvedFormat = DeckFormat.fromId(deckDto.deckFormat)
            val deckEntity = DeckEntity(
                id = deckId,
                name = deckDto.name.trim().take(CollectionRepository.MAX_DECK_NAME_LEN).ifBlank { "Deck importé" },
                description = deckDto.description.trim().take(CollectionRepository.MAX_DECK_DESC_LEN),
                isGeneral = false,
                uniqueByCardName = deckDto.uniqueByCardName,
                createdAt = now,
                updatedAt = now,
                deckFormat = resolvedFormat.id
            )
            val deckIdPairs = ArrayList<Pair<String, String>>()
            val quantities = ArrayList<Int>()
            val zones = ArrayList<String>()
            if (deckDto.entries.isNotEmpty()) {
                for (entryDto in deckDto.entries) {
                    val resolved = byId[entryDto.cardId]
                        ?: entryDto.riftboundId.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                        ?: continue
                    val domain = resolved.toDomain()
                    deckIdPairs.add(resolved.id to domain.baseCardName)
                    quantities.add(entryDto.quantity.coerceIn(1, CollectionRepository.MAX_QUANTITY))
                    zones.add(DeckZone.fromId(entryDto.zone).id)
                }
            } else {
                deckDto.cardIds.forEachIndexed { idx, cid ->
                    val fallbackRid = deckDto.riftboundIds.getOrNull(idx).orEmpty()
                    val resolved = byId[cid]
                        ?: fallbackRid.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                        ?: return@forEachIndexed
                    val domain = resolved.toDomain()
                    deckIdPairs.add(resolved.id to domain.baseCardName)
                    quantities.add(1)
                    zones.add(DeckZone.inferForCard(domain).id)
                }
            }
            Triple(deckEntity, deckIdPairs, quantities to zones)
        }

        val favoriteEntities = backup.favoriteCardIds.mapIndexedNotNull { idx, cid ->
            val fallbackRid = backup.favoriteRiftboundIds.getOrNull(idx).orEmpty()
            val resolved = byId[cid]
                ?: fallbackRid.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                ?: return@mapIndexedNotNull null
            FavoriteCardEntity(
                cardId = resolved.id,
                favoritedAt = (now - idx).coerceAtLeast(1L)
            )
        }.distinctBy { it.cardId }

        val preparedJournals = backup.journal.orEmpty().mapIndexedNotNull { index, journalDto ->
            if (journalDto.note.isBlank()) return@mapIndexedNotNull null
            val resolvedCard = byId[journalDto.cardId]
                ?: journalDto.riftboundId.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                ?: return@mapIndexedNotNull null
            CardJournalEntity(
                cardId = resolvedCard.id,
                note = journalDto.note,
                updatedAt = journalDto.updatedAt.takeIf { it > 0L } ?: (now - index).coerceAtLeast(1L)
            )
        }.distinctBy { it.cardId }

        val exhibitionDtos = backup.exhibitions.orEmpty()
        val preparedExhibitions = exhibitionDtos.mapNotNull { exhibitionDto ->
            if (exhibitionDto.cardIds.isEmpty()) return@mapNotNull null
            val rawId = exhibitionDto.id.trim()
            val exhibitionId = rawId.takeIf {
                it.isNotBlank() && CollectionRepository.SAFE_DECK_ID_REGEX.matches(it)
            } ?: UUID.randomUUID().toString()
            val resolvedCards = exhibitionDto.cardIds.mapIndexed { index, cardId ->
                val fallbackRid = exhibitionDto.riftboundIds.getOrNull(index).orEmpty()
                byId[cardId]
                    ?: fallbackRid.takeIf { it.isNotBlank() }?.let { byRiftboundId[it.uppercase()] }
                    ?: throw IllegalArgumentException(
                        "Une carte de l'exposition « ${exhibitionDto.title} » est introuvable."
                    )
            }.distinctBy { it.id }
            if (resolvedCards.isEmpty()) return@mapNotNull null
            val resolvedCardIds = resolvedCards.map { it.id }.toSet()
            val coverCard = exhibitionDto.coverCardId?.let { byId[it] }
                ?: exhibitionDto.coverRiftboundId.takeIf { it.isNotBlank() }?.let {
                    byRiftboundId[it.uppercase()]
                }
            val entity = ExhibitionEntity(
                id = exhibitionId,
                title = exhibitionDto.title.trim()
                    .take(ExhibitionRepository.MAX_TITLE_LENGTH)
                    .ifBlank { "Exposition importée" },
                description = exhibitionDto.description.trim().take(ExhibitionRepository.MAX_DESCRIPTION_LENGTH),
                coverCardId = coverCard?.id?.takeIf { it in resolvedCardIds } ?: resolvedCards.first().id,
                createdAt = exhibitionDto.createdAt.takeIf { it > 0L } ?: now,
                updatedAt = exhibitionDto.updatedAt.takeIf { it > 0L } ?: now
            )
            entity to resolvedCards.mapIndexed { index, card ->
                ExhibitionCardEntity(exhibitionId, card.id, index)
            }
        }

        transactionRunner {
            deckDao.ensureGeneralDeckExists()
            if (replaceExisting) {
                collectionDao.clearAllOwned()
                deckDao.clearAllSpecializedDecks()
                favoriteDao?.clearAllFavorites()
                if (backup.formatVersion >= 5 && backup.journal != null) {
                    cardJournalDao?.clearAllJournals()
                }
            }
            if (replaceExisting && backup.formatVersion >= 4 && backup.exhibitions != null) {
                exhibitionDao.deleteAllExhibitions()
            }
            if (validEntities.isNotEmpty()) {
                collectionDao.upsertOwnedAll(validEntities)
            }
            if (favoriteEntities.isNotEmpty()) {
                favoriteDao?.upsertFavorites(favoriteEntities)
            }
            if (preparedJournals.isNotEmpty()) {
                cardJournalDao?.upsertJournals(preparedJournals)
            }
            preparedDecks.forEach { (deckEntity, deckIdPairs, qtyZones) ->
                deckDao.upsertDeck(deckEntity)
                if (deckIdPairs.isNotEmpty()) {
                    deckDao.addCardsBatchToSpecializedDeck(
                        deckId = deckEntity.id,
                        entries = deckIdPairs,
                        quantities = qtyZones.first,
                        zones = qtyZones.second,
                        nowMs = now
                    )
                }
            }
            preparedExhibitions.forEach { (exhibitionEntity, links) ->
                exhibitionDao.upsertExhibition(exhibitionEntity)
                exhibitionDao.replaceExhibitionCards(exhibitionEntity.id, links)
            }
        }

        return validEntities.size
    }

    suspend fun exportDeckAsText(deckId: String): String {
        val deck = deckDao.getDeckById(deckId) ?: return ""
        val cardsById = catalogDao.getAllCards().associateBy { it.id }
        if (deck.isGeneral) {
            val entries = collectionDao.getAllOwned()
                .groupBy { it.cardId }
                .mapNotNull { (cardId, copies) ->
                    val card = cardsById[cardId]?.toDomain() ?: return@mapNotNull null
                    copies.sumOf { it.quantity } to card
                }
            return DeckTextCodec.export(deck.name, entries)
        }

        val format = DeckFormat.fromId(deck.deckFormat)
        val links = deckDao.getDeckCards(deckId)
        val zonedCards = links.mapNotNull { link ->
            val card = cardsById[link.cardId]?.toDomain() ?: return@mapNotNull null
            Triple(DeckZone.fromId(link.zone), link.quantity, card)
        }
        return DeckTextCodec.exportZonedCards(deck.name, zonedCards, format)
    }

    suspend fun importDeckFromText(deckId: String, rawText: String): DeckTextImportReport {
        val deck = deckDao.getDeckById(deckId)
            ?: return DeckTextImportReport(0, 0, emptyList())
        if (deck.isGeneral) {
            return DeckTextImportReport(0, 0, emptyList())
        }

        val allCards = catalogDao.getAllCards().map { it.toDomain() }
        val parsed = DeckTextCodec.parse(rawText, allCards)

        val entries = parsed.entries.map { it.card.id to it.card.baseCardName }
        val quantities = parsed.entries.map { it.quantity }
        val zones = parsed.entries.map { it.zone.id }
        val (added, blocked) = deckDao.addCardsBatchToSpecializedDeck(
            deckId = deckId,
            entries = entries,
            quantities = quantities,
            zones = zones
        )

        return DeckTextImportReport(
            addedCount = added,
            blockedDuplicateCount = blocked,
            unmatchedLines = parsed.unmatchedLines,
            truncatedLinesCount = parsed.truncatedLinesCount
        )
    }

    private fun String.stripJsonBom(): String =
        trimStart('\uFEFF', ' ', '\t', '\r', '\n')
}
