package com.riftbound.vault.data.repository

import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.DeckDao
import com.riftbound.vault.data.local.dao.FavoriteDao
import com.riftbound.vault.data.local.dao.PriceDao
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import com.riftbound.vault.data.local.toDomain

/**
 * When Riftcodex begins indexing an expansion previously imported via TCGCSV
 * (`tcgcsv_*` / `tcgcsv_set_*`), migrates owned copies, deck links, and prices to the
 * official Riftcodex card UUID and deletes obsolete placeholder entries.
 */
internal class TcgcsvLegacyReconciler(
    private val catalogDao: CatalogDao,
    private val collectionDao: CollectionDao,
    private val priceDao: PriceDao,
    private val deckDao: DeckDao,
    private val favoriteDao: FavoriteDao? = null
) {
    suspend fun reconcile(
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

            val legacyOwned = collectionDao.getOwnedForCard(legacy.id)
            for (owned in legacyOwned) {
                val existingTarget = collectionDao.getExactCopy(
                    replacement.id,
                    owned.printing,
                    owned.condition,
                    owned.language
                )
                val mergedQty = ((existingTarget?.quantity ?: 0) + owned.quantity)
                    .coerceAtMost(CollectionRepository.MAX_QUANTITY)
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

            val legacyFav = favoriteDao?.getFavorite(legacy.id)
            if (legacyFav != null) {
                favoriteDao.upsertFavorite(
                    FavoriteCardEntity(
                        cardId = replacement.id,
                        favoritedAt = maxOf(
                            legacyFav.favoritedAt,
                            favoriteDao.getFavorite(replacement.id)?.favoritedAt ?: 0L
                        )
                    )
                )
                favoriteDao.deleteFavorite(legacy.id)
            }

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
}
