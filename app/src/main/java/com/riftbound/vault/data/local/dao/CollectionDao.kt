package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {

    @Query("SELECT * FROM owned_cards WHERE quantity > 0")
    fun observeAllOwned(): Flow<List<OwnedCardEntity>>

    /**
     * Récupère une page de cartes possédées avec pagination.
     */
    @Query("SELECT * FROM owned_cards WHERE quantity > 0 ORDER BY cardId ASC LIMIT :limit OFFSET :offset")
    suspend fun getOwnedPage(limit: Int, offset: Int): List<OwnedCardEntity>

    /**
     * Observe une page de cartes possédées avec pagination.
     */
    @Query("SELECT * FROM owned_cards WHERE quantity > 0 ORDER BY cardId ASC LIMIT :limit OFFSET :offset")
    fun observeOwnedPage(limit: Int, offset: Int): Flow<List<OwnedCardEntity>>

    @Query("SELECT * FROM owned_cards WHERE quantity > 0")
    suspend fun getAllOwned(): List<OwnedCardEntity>

    @Query("SELECT * FROM owned_cards WHERE cardId = :cardId AND quantity > 0")
    fun observeOwnedForCard(cardId: String): Flow<List<OwnedCardEntity>>

    @Query("SELECT * FROM owned_cards WHERE cardId = :cardId")
    suspend fun getOwnedForCard(cardId: String): List<OwnedCardEntity>

    @Query("DELETE FROM owned_cards WHERE cardId = :cardId")
    suspend fun deleteOwnedForCard(cardId: String)

    @Query(
        """
        SELECT * FROM owned_cards
        WHERE cardId = :cardId AND printing = :printing AND condition = :condition AND language = :language
        LIMIT 1
        """
    )
    suspend fun getExactCopy(
        cardId: String,
        printing: String,
        condition: String,
        language: String
    ): OwnedCardEntity?

    @Upsert
    suspend fun upsertOwned(entity: OwnedCardEntity)

    @Upsert
    suspend fun upsertOwnedAll(entities: List<OwnedCardEntity>)

    @Query(
        """
        DELETE FROM owned_cards
        WHERE cardId = :cardId AND printing = :printing AND condition = :condition AND language = :language
        """
    )
    suspend fun deleteExactCopy(
        cardId: String,
        printing: String,
        condition: String,
        language: String
    )

    @Query("DELETE FROM owned_cards")
    suspend fun clearAllOwned()

    @Query(
        """
        SELECT DISTINCT c.setId FROM cards c
        INNER JOIN owned_cards o ON c.id = o.cardId
        WHERE o.quantity > 0
        """
    )
    suspend fun getOwnedSetIds(): List<String>

    @Query(
        """
        SELECT DISTINCT c.imageUrl FROM cards c
        INNER JOIN owned_cards o ON c.id = o.cardId
        WHERE o.quantity > 0 AND c.imageUrl != ''
        """
    )
    suspend fun getOwnedImageUrls(): List<String>

    @Query(
        """
        SELECT DISTINCT c.imageUrl FROM cards c
        WHERE c.imageUrl != '' AND (
            EXISTS (SELECT 1 FROM owned_cards o WHERE o.cardId = c.id AND o.quantity > 0)
            OR EXISTS (SELECT 1 FROM favorite_cards f WHERE f.cardId = c.id)
        )
        """
    )
    suspend fun getOwnedAndFavoriteImageUrls(): List<String>

    @Transaction
    suspend fun adjustQuantity(
        cardId: String,
        printing: String,
        condition: String,
        language: String,
        delta: Int,
        purchasePrice: Double? = null,
        purchaseCurrency: String = "EUR",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val existing = getExactCopy(cardId, printing, condition, language)
        val newQty = (existing?.quantity ?: 0) + delta
        val isNewCopy = existing == null || existing.quantity <= 0
        val acquiredAt = if (isNewCopy) {
            nowMs
        } else {
            existing.acquiredAt.takeIf { it > 0L } ?: nowMs
        }
        if (newQty <= 0) {
            if (existing != null) {
                deleteExactCopy(cardId, printing, condition, language)
            }
        } else {
            upsertOwned(
                OwnedCardEntity(
                    cardId = cardId,
                    printing = printing,
                    condition = condition,
                    language = language,
                    quantity = newQty.coerceAtMost(99_999),
                    purchasePrice = purchasePrice ?: existing?.purchasePrice,
                    updatedAt = nowMs,
                    purchaseCurrency = if (purchasePrice != null) purchaseCurrency else (existing?.purchaseCurrency ?: purchaseCurrency),
                    acquiredAt = acquiredAt
                )
            )
        }
    }

    @Transaction
    suspend fun setExactCopy(
        cardId: String,
        printing: String,
        condition: String,
        language: String,
        quantity: Int,
        purchasePrice: Double?,
        purchaseCurrency: String = "EUR",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val existing = getExactCopy(cardId, printing, condition, language)
        val isNewCopy = existing == null || existing.quantity <= 0
        val acquiredAt = if (isNewCopy) {
            nowMs
        } else {
            existing.acquiredAt.takeIf { it > 0L } ?: nowMs
        }
        if (quantity <= 0) {
            deleteExactCopy(cardId, printing, condition, language)
        } else {
            upsertOwned(
                OwnedCardEntity(
                    cardId = cardId,
                    printing = printing,
                    condition = condition,
                    language = language,
                    quantity = quantity.coerceAtMost(99_999),
                    purchasePrice = purchasePrice,
                    updatedAt = nowMs,
                    purchaseCurrency = purchaseCurrency,
                    acquiredAt = acquiredAt
                )
            )
        }
    }
}
