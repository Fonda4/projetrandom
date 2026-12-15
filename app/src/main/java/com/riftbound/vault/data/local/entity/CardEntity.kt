package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cards",
    indices = [
        Index(value = ["setId"]),
        Index(value = ["tcgplayerId"]),
        Index(value = ["name"]),
        Index(value = ["collectorNumber"]),
        Index(value = ["setId", "collectorNumber", "name"])
    ]
)
data class CardEntity(
    @PrimaryKey val id: String,
    val riftboundId: String,
    val tcgplayerId: String?,
    val setId: String,
    val setLabel: String,
    val collectorNumber: Int,
    val name: String,
    val cleanName: String,
    val rarity: String,
    val cardType: String,
    val supertype: String?,
    val domainsCsv: String,
    val tagsCsv: String,
    val energy: Int?,
    val might: Int?,
    val power: Int?,
    val rulesPlain: String?,
    val flavorText: String?,
    val imageUrl: String,
    val artist: String?,
    val orientation: String,
    val isAlternateArt: Boolean,
    val isOvernumbered: Boolean,
    val isSignature: Boolean,
    val updatedOn: String?
)
