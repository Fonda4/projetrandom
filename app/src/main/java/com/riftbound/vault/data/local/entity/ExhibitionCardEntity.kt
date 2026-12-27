package com.riftbound.vault.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "exhibition_cards",
    primaryKeys = ["exhibitionId", "cardId"],
    foreignKeys = [
        ForeignKey(
            entity = ExhibitionEntity::class,
            parentColumns = ["id"],
            childColumns = ["exhibitionId"],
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
        Index(value = ["exhibitionId", "position"], unique = true),
        Index(value = ["cardId"])
    ]
)
data class ExhibitionCardEntity(
    val exhibitionId: String,
    val cardId: String,
    val position: Int
)
