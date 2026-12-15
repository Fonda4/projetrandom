package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val isGeneral: Boolean = false,
    val uniqueByCardName: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
) {
    companion object {
        const val GENERAL_DECK_ID = "deck_general"
    }
}

@Entity(
    tableName = "deck_cards",
    primaryKeys = ["deckId", "cardId"],
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cardId"]),
        Index(value = ["deckId", "cardCleanName"]),
        Index(value = ["deckId", "addedAt"])
    ]
)
data class DeckCardEntity(
    val deckId: String,
    val cardId: String,
    val cardCleanName: String,
    val addedAt: Long
)
