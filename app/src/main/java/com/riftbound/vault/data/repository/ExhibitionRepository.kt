package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.ExhibitionDao
import com.riftbound.vault.data.local.entity.ExhibitionCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionEntity
import com.riftbound.vault.data.local.toDomain
import com.riftbound.vault.domain.model.ExhibitionDetail
import com.riftbound.vault.domain.model.ExhibitionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.UUID

class ExhibitionRepository(
    private val exhibitionDao: ExhibitionDao,
    private val catalogDao: CatalogDao,
    private val collectionDao: CollectionDao,
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit
) {

    fun observeExhibitions(): Flow<List<ExhibitionSummary>> = combine(
        exhibitionDao.observeExhibitions(),
        exhibitionDao.observeAllExhibitionCards(),
        catalogDao.observeAllCards()
    ) { exhibitions, links, cards ->
        val cardsById = cards.associateBy { it.id }
        val linksByExhibition = links.groupBy { it.exhibitionId }
        exhibitions.map { entity ->
            val entries = linksByExhibition[entity.id].orEmpty()
                .sortedBy { it.position }
                .mapNotNull { link ->
                    cardsById[link.cardId]?.let { link.toDomain(it.toDomain()) }
                }
            val coverCard = entries.firstOrNull { it.card.id == entity.coverCardId }?.card
                ?: entries.firstOrNull()?.card
            ExhibitionSummary(
                exhibition = entity.toDomain(),
                cardCount = entries.size,
                coverCard = coverCard
            )
        }
    }.flowOn(Dispatchers.Default)

    fun observeExhibition(exhibitionId: String): Flow<ExhibitionDetail?> = combine(
        exhibitionDao.observeExhibition(exhibitionId),
        exhibitionDao.observeExhibitionCards(exhibitionId),
        catalogDao.observeAllCards()
    ) { entity, links, cards ->
        if (entity == null) return@combine null
        val cardsById = cards.associateBy { it.id }
        val entries = links.sortedBy { it.position }.mapNotNull { link ->
            cardsById[link.cardId]?.let { link.toDomain(it.toDomain()) }
        }
        ExhibitionDetail(
            exhibition = entity.toDomain(),
            cards = entries
        )
    }.flowOn(Dispatchers.Default)

    suspend fun createExhibition(
        title: String,
        description: String,
        cardIds: List<String>,
        coverCardId: String? = null
    ): String = withContext(Dispatchers.IO) {
        val (cleanTitle, cleanDescription) = validateMetadata(title, description)
        val ids = validateCardIds(cardIds)
        val ownedIds = collectionDao.getAllOwned()
            .filter { it.quantity > 0 }
            .map { it.cardId }
            .toSet()
        val catalogIds = catalogDao.getAllCards().map { it.id }.toSet()
        require(ids.all { it in ownedIds }) {
            "Sélectionne uniquement des cartes possédées."
        }
        require(ids.all { it in catalogIds }) {
            "Une ou plusieurs cartes sont introuvables dans le catalogue."
        }

        val now = System.currentTimeMillis()
        val exhibitionId = UUID.randomUUID().toString()
        val entity = ExhibitionEntity(
            id = exhibitionId,
            title = cleanTitle,
            description = cleanDescription,
            coverCardId = resolveCover(coverCardId, ids),
            createdAt = now,
            updatedAt = now
        )
        transactionRunner {
            exhibitionDao.upsertExhibition(entity)
            exhibitionDao.replaceExhibitionCards(
                exhibitionId,
                ids.mapIndexed { index, cardId -> ExhibitionCardEntity(exhibitionId, cardId, index) }
            )
        }
        exhibitionId
    }

    /**
     * Met à jour une exposition. Les cartes doivent exister dans le catalogue, mais pas
     * nécessairement être actuellement possédées : une exposition conserve ainsi ses
     * cartes après une perte de quantité dans le classeur.
     */
    suspend fun updateExhibition(
        exhibitionId: String,
        title: String,
        description: String,
        cardIds: List<String>,
        coverCardId: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = exhibitionDao.getExhibition(exhibitionId)
            ?: throw NoSuchElementException("Exposition introuvable.")
        val (cleanTitle, cleanDescription) = validateMetadata(title, description)
        val ids = validateCardIds(cardIds)
        val catalogIds = catalogDao.getAllCards().map { it.id }.toSet()
        require(ids.all { it in catalogIds }) {
            "Une ou plusieurs cartes sont introuvables dans le catalogue."
        }
        val entity = existing.copy(
            title = cleanTitle,
            description = cleanDescription,
            coverCardId = resolveCover(coverCardId, ids),
            updatedAt = System.currentTimeMillis()
        )
        transactionRunner {
            exhibitionDao.upsertExhibition(entity)
            exhibitionDao.replaceExhibitionCards(
                exhibitionId,
                ids.mapIndexed { index, cardId -> ExhibitionCardEntity(exhibitionId, cardId, index) }
            )
        }
    }

    suspend fun deleteExhibition(exhibitionId: String) = withContext(Dispatchers.IO) {
        exhibitionDao.deleteExhibition(exhibitionId)
    }

    private fun validateMetadata(title: String, description: String): Pair<String, String> {
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        require(cleanTitle.isNotEmpty()) { "Le titre est obligatoire." }
        require(cleanTitle.length <= MAX_TITLE_LENGTH) {
            "Le titre ne peut pas dépasser $MAX_TITLE_LENGTH caractères."
        }
        require(cleanDescription.length <= MAX_DESCRIPTION_LENGTH) {
            "La description ne peut pas dépasser $MAX_DESCRIPTION_LENGTH caractères."
        }
        return cleanTitle to cleanDescription
    }

    private fun validateCardIds(cardIds: List<String>): List<String> {
        val ids = cardIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(ids.isNotEmpty()) { "Sélectionne au moins une carte." }
        require(ids.size <= MAX_CARDS_PER_EXHIBITION) {
            "Une exposition ne peut pas contenir plus de $MAX_CARDS_PER_EXHIBITION cartes."
        }
        return ids
    }

    private fun resolveCover(coverCardId: String?, cardIds: List<String>): String =
        coverCardId?.trim()?.takeIf { it in cardIds } ?: cardIds.first()

    companion object {
        const val MAX_TITLE_LENGTH = 80
        const val MAX_DESCRIPTION_LENGTH = 500
        const val MAX_CARDS_PER_EXHIBITION = 100
    }
}
