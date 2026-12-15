package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.PriceHistoryEntity
import com.riftbound.vault.data.local.entity.PortfolioSnapshotEntity
import com.riftbound.vault.data.local.entity.WatchlistAlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceHistoryDao {

    @Query("SELECT * FROM price_history WHERE cardId = :cardId ORDER BY dayEpoch ASC")
    fun observeHistoryForCard(cardId: String): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE dayEpoch >= :sinceEpoch")
    fun observeHistorySince(sinceEpoch: Long): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE dayEpoch >= :sinceEpoch")
    suspend fun getHistorySince(sinceEpoch: Long): List<PriceHistoryEntity>

    @Upsert
    suspend fun upsertPriceHistory(points: List<PriceHistoryEntity>)

    @Query("DELETE FROM price_history WHERE dayEpoch < :minEpoch")
    suspend fun prunePriceHistoryBefore(minEpoch: Long)

    @Query("SELECT * FROM portfolio_snapshots ORDER BY dayEpoch ASC")
    fun observePortfolioSnapshots(): Flow<List<PortfolioSnapshotEntity>>

    @Upsert
    suspend fun upsertPortfolioSnapshot(snapshot: PortfolioSnapshotEntity)

    @Query("SELECT * FROM watchlist_alerts ORDER BY enabled DESC, targetPrice DESC")
    fun observeAllWatchlistAlerts(): Flow<List<WatchlistAlertEntity>>

    @Query("SELECT * FROM watchlist_alerts WHERE cardId = :cardId")
    fun observeWatchlistForCard(cardId: String): Flow<List<WatchlistAlertEntity>>

    @Query("SELECT * FROM watchlist_alerts WHERE enabled = 1")
    suspend fun getEnabledWatchlistAlerts(): List<WatchlistAlertEntity>

    @Upsert
    suspend fun upsertWatchlistAlert(alert: WatchlistAlertEntity)

    @Query("DELETE FROM watchlist_alerts WHERE cardId = :cardId AND printing = :printing AND direction = :direction")
    suspend fun deleteWatchlistAlert(cardId: String, printing: String, direction: String)

    @Query("UPDATE watchlist_alerts SET lastTriggeredAt = :triggeredAt WHERE cardId = :cardId AND printing = :printing AND direction = :direction")
    suspend fun markAlertTriggered(cardId: String, printing: String, direction: String, triggeredAt: Long)
}
