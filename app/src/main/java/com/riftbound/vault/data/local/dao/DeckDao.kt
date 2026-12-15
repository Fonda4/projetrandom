package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.DeckCardEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckZone
import kotlinx.coroutines.flow.Flow

data class DeckMembershipRow(
    @Embedded val deck: DeckEntity,
    val totalCardsCount: Int,
    val containsExactCard: Boolean,
    val containsSameBaseName: Boolean,
    val exactCardQuantity: Int
)

@Dao
interface DeckDao {

    @Query("SELECT * FROM decks ORDER BY isGeneral DESC, updatedAt DESC, name ASC")
    fun observeAllDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks ORDER BY isGeneral DESC, updatedAt DESC")
    suspend fun getAllDecks(): List<DeckEntity>

    @Query("SELECT * FROM decks WHERE id = :deckId LIMIT 1")
    fun observeDeckById(deckId: String): Flow<DeckEntity?>

    @Query("SELECT * FROM decks WHERE id = :deckId LIMIT 1")
    suspend fun getDeckById(deckId: String): DeckEntity?

    @Query("SELECT * FROM deck_cards")
    fun observeAllDeckCards(): Flow<List<DeckCardEntity>>

    @Query("SELECT * FROM deck_cards")
    suspend fun getAllDeckCards(): List<DeckCardEntity>

    @Query("SELECT * FROM deck_cards WHERE deckId = :deckId ORDER BY addedAt DESC")
    fun observeDeckCards(deckId: String): Flow<List<DeckCardEntity>>

    @Query("SELECT * FROM deck_cards WHERE deckId = :deckId ORDER BY addedAt DESC")
    suspend fun getDeckCards(deckId: String): List<DeckCardEntity>

    @Query(
        """
        SELECT d.*,
               COALESCE(SUM(dc.quantity), 0) AS totalCardsCount,
               COALESCE(MAX(CASE WHEN dc.cardId = :cardId THEN 1 ELSE 0 END), 0) AS containsExactCard,
               COALESCE(MAX(CASE WHEN :normalizedBaseName != '' AND dc.cardCleanName = :normalizedBaseName THEN 1 ELSE 0 END), 0) AS containsSameBaseName,
               COALESCE(MAX(CASE WHEN dc.cardId = :cardId THEN dc.quantity ELSE 0 END), 0) AS exactCardQuantity
        FROM decks d
        LEFT JOIN deck_cards dc ON dc.deckId = d.id
        WHERE d.isGeneral = 0
        GROUP BY d.id
        ORDER BY d.updatedAt DESC, d.name ASC
        """
    )
    fun observeDeckMembershipsForCard(cardId: String, normalizedBaseName: String): Flow<List<DeckMembershipRow>>

    @Query("SELECT * FROM deck_cards WHERE cardId = :cardId")
    suspend fun getDeckLinksForCard(cardId: String): List<DeckCardEntity>

    @Query("SELECT * FROM deck_cards WHERE deckId = :deckId AND cardId = :cardId LIMIT 1")
    suspend fun getDeckCard(deckId: String, cardId: String): DeckCardEntity?

    @Query("DELETE FROM deck_cards WHERE cardId = :cardId")
    suspend fun deleteLinksForCard(cardId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM deck_cards WHERE deckId = :deckId AND cardId = :cardId)")
    suspend fun existsExactCardInDeck(deckId: String, cardId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM deck_cards WHERE deckId = :deckId AND cardCleanName = :normalizedName)")
    suspend fun existsCardNameInDeck(deckId: String, normalizedName: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDeckIfAbsent(deck: DeckEntity)

    @Upsert
    suspend fun upsertDeck(deck: DeckEntity)

    @Upsert
    suspend fun upsertDeckCard(entity: DeckCardEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeckCard(entity: DeckCardEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDeckCardsIgnore(entities: List<DeckCardEntity>)

    @Query("UPDATE decks SET updatedAt = :updatedAt WHERE id = :deckId")
    suspend fun touchDeck(deckId: String, updatedAt: Long)

    @Query("DELETE FROM deck_cards WHERE deckId = :deckId AND cardId = :cardId")
    suspend fun removeCardFromDeck(deckId: String, cardId: String)

    @Query("DELETE FROM decks WHERE id = :deckId AND isGeneral = 0")
    suspend fun deleteSpecializedDeck(deckId: String)

    @Query("DELETE FROM decks WHERE isGeneral = 0")
    suspend fun clearAllSpecializedDecks()

    @Transaction
    suspend fun ensureGeneralDeckExists(nowMs: Long = System.currentTimeMillis()) {
        insertDeckIfAbsent(
            DeckEntity(
                id = DeckEntity.GENERAL_DECK_ID,
                name = DeckEntity.GENERAL_DECK_NAME,
                description = DeckEntity.GENERAL_DECK_DESCRIPTION,
                isGeneral = true,
                uniqueByCardName = false,
                createdAt = nowMs,
                updatedAt = nowMs,
                deckFormat = DeckFormat.CONSTRUCTED.id
            )
        )
    }

    @Transaction
    suspend fun addCardToSpecializedDeck(
        deckId: String,
        cardId: String,
        cleanName: String,
        zone: String = DeckZone.MAIN.id,
        quantityDelta: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): DeckAddResult {
        val deck = getDeckById(deckId) ?: return DeckAddResult.DeckNotFound
        if (deck.isGeneral) return DeckAddResult.CannotEditGeneralDeck

        val normalizedName = cleanName.trim().lowercase()
        val isConstructed = deck.deckFormat == DeckFormat.CONSTRUCTED.id
        val existing = getDeckCard(deckId, cardId)

        if (existing != null) {
            if (!isConstructed) {
                return DeckAddResult.AlreadyInDeck
            }
            val nextQty = (existing.quantity + quantityDelta).coerceAtLeast(1).coerceAtMost(MAX_DECK_CARD_QTY)
            upsertDeckCard(existing.copy(quantity = nextQty))
            touchDeck(deckId, nowMs)
            return DeckAddResult.Incremented
        }

        if (!isConstructed && deck.uniqueByCardName && normalizedName.isNotEmpty() &&
            existsCardNameInDeck(deckId, normalizedName)
        ) {
            return DeckAddResult.SameNameAlreadyInDeck
        }

        upsertDeckCard(
            DeckCardEntity(
                deckId = deckId,
                cardId = cardId,
                cardCleanName = normalizedName,
                addedAt = nowMs,
                quantity = quantityDelta.coerceIn(1, MAX_DECK_CARD_QTY),
                zone = DeckZone.fromId(zone).id
            )
        )
        touchDeck(deckId, nowMs)
        return DeckAddResult.Added
    }

    @Transaction
    suspend fun setDeckCardQuantityOrZone(
        deckId: String,
        cardId: String,
        quantity: Int? = null,
        zone: DeckZone? = null,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val deck = getDeckById(deckId) ?: return
        if (deck.isGeneral) return
        val existing = getDeckCard(deckId, cardId) ?: return
        val nextQty = quantity ?: existing.quantity
        if (nextQty <= 0) {
            removeCardFromDeck(deckId, cardId)
        } else {
            val clampedQty = if (deck.deckFormat == DeckFormat.CONSTRUCTED.id) {
                nextQty.coerceAtMost(MAX_DECK_CARD_QTY)
            } else {
                1
            }
            upsertDeckCard(
                existing.copy(
                    quantity = clampedQty,
                    zone = (zone ?: DeckZone.fromId(existing.zone)).id
                )
            )
        }
        touchDeck(deckId, nowMs)
    }

    @Transaction
    suspend fun switchCardVariantInDeck(
        deckId: String,
        oldCardId: String,
        newCardId: String,
        newCleanName: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (oldCardId == newCardId) return false
        val deck = getDeckById(deckId) ?: return false
        if (deck.isGeneral) return false
        val oldEntry = getDeckCard(deckId, oldCardId) ?: return false
        val existingTarget = getDeckCard(deckId, newCardId)
        removeCardFromDeck(deckId, oldCardId)
        if (existingTarget != null) {
            val combinedQty = if (deck.deckFormat == DeckFormat.CONSTRUCTED.id) {
                (existingTarget.quantity + oldEntry.quantity).coerceAtMost(MAX_DECK_CARD_QTY)
            } else {
                1
            }
            upsertDeckCard(existingTarget.copy(quantity = combinedQty))
        } else {
            upsertDeckCard(
                oldEntry.copy(
                    cardId = newCardId,
                    cardCleanName = newCleanName.trim().lowercase()
                )
            )
        }
        touchDeck(deckId, nowMs)
        return true
    }

    @Transaction
    suspend fun addCardsBatchToSpecializedDeck(
        deckId: String,
        entries: List<Pair<String, String>>,
        quantities: List<Int> = emptyList(),
        zones: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, Int> {
        val deck = getDeckById(deckId) ?: return 0 to 0
        if (deck.isGeneral) return 0 to 0

        val isConstructed = deck.deckFormat == DeckFormat.CONSTRUCTED.id
        val existing = getDeckCards(deckId)
        val byCardId = existing.associateBy { it.cardId }.toMutableMap()
        val existingNames = existing.map { it.cardCleanName }.toMutableSet()

        var addedOrUpdated = 0
        var blocked = 0

        entries.forEachIndexed { idx, (cardId, cleanName) ->
            val normalizedName = cleanName.trim().lowercase()
            val reqQty = quantities.getOrNull(idx)?.coerceIn(1, MAX_DECK_CARD_QTY) ?: 1
            val reqZone = DeckZone.fromId(zones.getOrNull(idx)).id

            val current = byCardId[cardId]
            if (current != null) {
                if (isConstructed) {
                    val updated = current.copy(
                        quantity = (current.quantity + reqQty).coerceAtMost(MAX_DECK_CARD_QTY),
                        zone = reqZone
                    )
                    upsertDeckCard(updated)
                    byCardId[cardId] = updated
                    addedOrUpdated++
                } else {
                    blocked++
                }
            } else if (!isConstructed && deck.uniqueByCardName && normalizedName.isNotEmpty() && normalizedName in existingNames) {
                blocked++
            } else {
                if (normalizedName.isNotEmpty()) existingNames.add(normalizedName)
                val inserted = DeckCardEntity(
                    deckId = deckId,
                    cardId = cardId,
                    cardCleanName = normalizedName,
                    addedAt = nowMs + idx,
                    quantity = if (isConstructed) reqQty else 1,
                    zone = reqZone
                )
                upsertDeckCard(inserted)
                byCardId[cardId] = inserted
                addedOrUpdated++
            }
        }
        if (addedOrUpdated > 0) {
            touchDeck(deckId, nowMs)
        }
        return addedOrUpdated to blocked
    }

    companion object {
        const val MAX_DECK_CARD_QTY = 99
    }
}
