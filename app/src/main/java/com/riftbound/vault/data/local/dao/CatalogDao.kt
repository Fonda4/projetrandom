package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Query("SELECT * FROM card_sets ORDER BY publishedOn DESC, name ASC")
    fun observeSets(): Flow<List<CardSetEntity>>

    @Query("SELECT * FROM card_sets")
    suspend fun getAllSets(): List<CardSetEntity>

    @Query("SELECT * FROM cards ORDER BY setId ASC, collectorNumber ASC, name ASC")
    fun observeAllCards(): Flow<List<CardEntity>>

    /**
     * Récupère une page de cartes avec pagination.
     * @param limit Nombre maximum de cartes à retourner
     * @param offset Nombre de cartes à sauter
     */
    @Query("SELECT * FROM cards ORDER BY setId ASC, collectorNumber ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getCardsPage(limit: Int, offset: Int): List<CardEntity>

    /**
     * Observe une page de cartes avec pagination.
     */
    @Query("SELECT * FROM cards ORDER BY setId ASC, collectorNumber ASC, name ASC LIMIT :limit OFFSET :offset")
    fun observeCardsPage(limit: Int, offset: Int): Flow<List<CardEntity>>

    @Query(
        """
        SELECT * FROM cards
        WHERE primaryRegion = :regionKey AND imageUrl != ''
        ORDER BY
            CASE WHEN supertype = 'Champion' OR cardType = 'Legend' THEN 0 ELSE 1 END,
            isAlternateArt DESC,
            isOvernumbered DESC,
            collectorNumber ASC
        LIMIT :limit
        """
    )
    suspend fun getRepresentativeCardsForRegion(regionKey: String, limit: Int = 3): List<CardEntity>

    @Query(
        """
        SELECT * FROM cards
        WHERE primaryRegion IS NOT NULL AND imageUrl != ''
        ORDER BY
            CASE WHEN supertype = 'Champion' OR cardType = 'Legend' THEN 0 ELSE 1 END,
            isAlternateArt DESC,
            isOvernumbered DESC,
            collectorNumber ASC
        """
    )
    fun observeRegionTaggedCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :cardId LIMIT 1")
    fun observeCardById(cardId: String): Flow<CardEntity?>

    @Query("SELECT * FROM cards WHERE id = :cardId LIMIT 1")
    suspend fun getCardById(cardId: String): CardEntity?

    @Query("SELECT * FROM cards")
    suspend fun getAllCards(): List<CardEntity>

    @Query("SELECT COUNT(*) FROM cards")
    suspend fun getCardCount(): Int

    @Query(
        """
        SELECT DISTINCT c.setId FROM cards c
        WHERE NOT EXISTS (
            SELECT 1 FROM cards c2
            INNER JOIN card_prices p ON c2.id = p.cardId
            WHERE c2.setId = c.setId
        )
        """
    )
    suspend fun getCompletelyUnpricedSetIds(): List<String>

    @Upsert
    suspend fun upsertSets(sets: List<CardSetEntity>)

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Query("SELECT * FROM cards WHERE id LIKE :prefix || '%'")
    suspend fun getCardsWithPrefix(prefix: String): List<CardEntity>

    @Query("SELECT * FROM card_sets WHERE id LIKE :prefix || '%'")
    suspend fun getSetsWithPrefix(prefix: String): List<CardSetEntity>

    @Query("DELETE FROM cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: String)

    @Query("DELETE FROM card_sets WHERE id = :setPrimaryId")
    suspend fun deleteSetById(setPrimaryId: String)

    @Transaction
    suspend fun replaceSetsAndUpsertCards(
        sets: List<CardSetEntity>,
        cards: List<CardEntity>
    ) {
        if (sets.isNotEmpty()) upsertSets(sets)
        if (cards.isNotEmpty()) upsertCards(cards)
    }
}
