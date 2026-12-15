package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "card_sets")
data class CardSetEntity(
    @PrimaryKey val id: String,
    val setId: String,
    val name: String,
    val cardCount: Int,
    val tcgplayerGroupId: String?,
    val cardmarketIdsCsv: String?,
    val publishedOn: String?
)
