package com.riftbound.vault.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

@Entity(
    tableName = "owned_cards",
    primaryKeys = ["cardId", "printing", "condition", "language"],
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class OwnedCardEntity(
    val cardId: String,
    val printing: String,
    val condition: String,
    val language: String,
    val quantity: Int,
    val purchasePrice: Double?,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "EUR")
    val purchaseCurrency: String = "EUR",
    @ColumnInfo(defaultValue = "0")
    val acquiredAt: Long = 0L
)
