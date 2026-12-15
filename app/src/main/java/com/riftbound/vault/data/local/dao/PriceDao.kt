package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.CardPriceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceDao {

    @Query("SELECT * FROM card_prices")
    fun observeAllPrices(): Flow<List<CardPriceEntity>>

    @Query("SELECT * FROM card_prices")
    suspend fun getAllPrices(): List<CardPriceEntity>

    @Query("SELECT * FROM card_prices WHERE cardId = :cardId")
    fun observePricesForCard(cardId: String): Flow<List<CardPriceEntity>>

    @Query("SELECT * FROM card_prices WHERE cardId = :cardId")
    suspend fun getPricesForCard(cardId: String): List<CardPriceEntity>

    @Query("SELECT MAX(fetchedAt) FROM card_prices")
    suspend fun getLatestFetchTimestamp(): Long?

    @Query("SELECT MAX(fetchedAt) FROM card_prices WHERE source != 'CDP_SNAPSHOT'")
    suspend fun getLatestAutoSyncTimestamp(): Long?

    @Query("SELECT COUNT(*) FROM card_prices")
    suspend fun getPriceRowCount(): Int

    @Query("SELECT COUNT(*) FROM card_prices WHERE source != 'CDP_SNAPSHOT'")
    suspend fun getAutoSyncPriceRowCount(): Int

    @Upsert
    suspend fun upsertPrices(prices: List<CardPriceEntity>)

    @Query("DELETE FROM card_prices WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM card_prices WHERE cardId = :cardId")
    suspend fun deletePricesForCard(cardId: String)
}
