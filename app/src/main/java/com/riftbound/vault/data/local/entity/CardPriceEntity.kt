package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "card_prices",
    primaryKeys = ["cardId", "source", "printing"],
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["fetchedAt"]), Index(value = ["source"])]
)
data class CardPriceEntity(
    val cardId: String,
    val source: String,
    val printing: String,
    val tcgplayerProductId: String?,
    val currency: String,
    val lowPrice: Double?,
    val midPrice: Double?,
    val marketPrice: Double?,
    val highPrice: Double?,
    val directLowPrice: Double?,
    val listingUrl: String?,
    val fetchedAt: Long,
    val lowestWithShipping: Double? = null,
    val listingsCount: Int? = null,
    val lastSalePrice: Double? = null,
    val lastSaleDate: String? = null
)
