package com.riftbound.vault.data.repository

import kotlinx.serialization.Serializable

@Serializable
data class CollectionBackupDto(
    val formatVersion: Int = 3,
    val exportedAt: Long,
    val items: List<CollectionBackupItemDto> = emptyList(),
    val decks: List<DeckBackupDto> = emptyList(),
    val favoriteCardIds: List<String> = emptyList(),
    val favoriteRiftboundIds: List<String> = emptyList()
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
    val purchaseCurrency: String = "EUR"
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
