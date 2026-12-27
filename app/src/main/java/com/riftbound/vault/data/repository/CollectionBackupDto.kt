package com.riftbound.vault.data.repository

import kotlinx.serialization.Serializable

@Serializable
data class CollectionBackupDto(
    val formatVersion: Int = 5,
    val exportedAt: Long,
    val items: List<CollectionBackupItemDto> = emptyList(),
    val decks: List<DeckBackupDto> = emptyList(),
    val favoriteCardIds: List<String> = emptyList(),
    val favoriteRiftboundIds: List<String> = emptyList(),
    val exhibitions: List<ExhibitionBackupDto>? = null,
    val journal: List<CardJournalBackupDto>? = null
)

@Serializable
data class CollectionBackupItemDto(
    val cardId: String,
    val riftboundId: String = "",
    val printing: String = "NORMAL",
    val condition: String = "NM",
    val language: String = "EN",
    val quantity: Int = 1,
    val purchasePrice: Double? = null,
    val purchaseCurrency: String = "EUR",
    val acquiredAt: Long = 0L
)

@Serializable
data class CardJournalBackupDto(
    val cardId: String,
    val riftboundId: String = "",
    val note: String,
    val updatedAt: Long = 0L
)

@Serializable
data class DeckBackupDto(
    val id: String,
    val name: String,
    val description: String = "",
    val uniqueByCardName: Boolean = false,
    val deckFormat: String = "SINGLETON",
    val cardIds: List<String> = emptyList(),
    val riftboundIds: List<String> = emptyList(),
    val entries: List<DeckCardBackupDto> = emptyList()
)

@Serializable
data class DeckCardBackupDto(
    val cardId: String,
    val riftboundId: String = "",
    val quantity: Int = 1,
    val zone: String = "MAIN"
)

@Serializable
data class ExhibitionBackupDto(
    val id: String,
    val title: String,
    val description: String = "",
    val coverCardId: String? = null,
    val coverRiftboundId: String = "",
    val cardIds: List<String> = emptyList(),
    val riftboundIds: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
