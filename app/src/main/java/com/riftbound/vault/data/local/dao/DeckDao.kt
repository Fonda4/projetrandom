package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.DeckCardEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.domain.model.DeckAddResult
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT * FROM deck_cards ORDER BY addedAt DESC")
    fun observeAllDeckCards(): Flow<List<DeckCardEntity>>

    @Query("SELECT * FROM deck_cards")
    suspend fun getAllDeckCards(): List<DeckCardEntity>

    @Query("SELECT * FROM deck_cards WHERE deckId = :deckId ORDER BY addedAt DESC")
    fun observeDeckCards(deckId: String): Flow<List<DeckCardEntity>>

    @Query("SELECT * FROM deck_cards WHERE deckId = :deckId ORDER BY addedAt DESC")
    suspend fun getDeckCards(deckId: String): List<DeckCardEntity>

    @Query("SELECT * FROM deck_cards WHERE cardId = :cardId")
    suspend fun getDeckLinksForCard(cardId: String): List<DeckCardEntity>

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
                name = "Deck Général (Toutes les cartes)",
                description = "Vue complète de toutes les cartes et exclusives disponibles.",
                isGeneral = true,
                uniqueByCardName = false,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
    }

    @Transaction
    suspend fun addCardToSpecializedDeck(
        deckId: String,
        cardId: String,
        cleanName: String,
        nowMs: Long = System.currentTimeMillis()
    ): DeckAddResult {
        val deck = getDeckById(deckId) ?: return DeckAddResult.DeckNotFound
        if (deck.isGeneral) return DeckAddResult.CannotEditGeneralDeck

        if (existsExactCardInDeck(deckId, cardId)) {
            return DeckAddResult.AlreadyInDeck
        }

        val normalizedName = cleanName.trim().lowercase()
        if (deck.uniqueByCardName && normalizedName.isNotEmpty() &&
            existsCardNameInDeck(deckId, normalizedName)
        ) {
            return DeckAddResult.SameNameAlreadyInDeck
        }

        insertDeckCard(
            DeckCardEntity(
                deckId = deckId,
                cardId = cardId,
                cardCleanName = normalizedName,
                addedAt = nowMs
            )
        )
        touchDeck(deckId, nowMs)
        return DeckAddResult.Added
    }

    @Transaction
    suspend fun addCardsBatchToSpecializedDeck(
        deckId: String,
        entries: List<Pair<String, String>>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, Int> {
        val deck = getDeckById(deckId) ?: return 0 to 0
        if (deck.isGeneral) return 0 to 0

        val existing = getDeckCards(deckId)
        val existingIds = existing.map { it.cardId }.toMutableSet()
        val existingNames = existing.map { it.cardCleanName }.toMutableSet()

        val toInsert = mutableListOf<DeckCardEntity>()
        var blocked = 0
        entries.forEachIndexed { idx, (cardId, cleanName) ->
            val normalizedName = cleanName.trim().lowercase()
            if (cardId in existingIds) {
                blocked++
            } else if (deck.uniqueByCardName && normalizedName.isNotEmpty() && normalizedName in existingNames) {
                blocked++
            } else {
                existingIds.add(cardId)
                if (normalizedName.isNotEmpty()) existingNames.add(normalizedName)
                toInsert.add(
                    DeckCardEntity(
                        deckId = deckId,
                        cardId = cardId,
                        cardCleanName = normalizedName,
                        addedAt = nowMs + idx
                    )
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            insertDeckCardsIgnore(toInsert)
            touchDeck(deckId, nowMs)
        }
        return toInsert.size to blocked
    }
}
