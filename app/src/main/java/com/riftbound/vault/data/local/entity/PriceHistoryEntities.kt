package com.riftbound.vault.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "price_history",
    primaryKeys = ["cardId", "printing", "dayEpoch"],
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dayEpoch"])]
)
data class PriceHistoryEntity(
    val cardId: String,
    val printing: String,
    val dayEpoch: Long,
    val currency: String,
    val marketPrice: Double?,
    val lowPrice: Double?
)

@Entity(
    tableName = "portfolio_snapshots",
    primaryKeys = ["dayEpoch"]
)
data class PortfolioSnapshotEntity(
    val dayEpoch: Long,
    val currency: String,
    val estimatedTotalValue: Double,
    val totalInvestedValue: Double,
    val totalCopies: Int
)

@Entity(
    tableName = "watchlist_alerts",
    primaryKeys = ["cardId", "printing", "direction"],
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WatchlistAlertEntity(
    val cardId: String,
    val printing: String,
    val targetPrice: Double,
    val currency: String,
    val direction: String,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
    val lastTriggeredAt: Long? = null
)
