package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorite_cards ORDER BY favoritedAt DESC")
    fun observeAllFavorites(): Flow<List<FavoriteCardEntity>>

    @Query("SELECT * FROM favorite_cards ORDER BY favoritedAt DESC")
    suspend fun getAllFavorites(): List<FavoriteCardEntity>

    @Query("SELECT * FROM favorite_cards WHERE cardId = :cardId LIMIT 1")
    suspend fun getFavorite(cardId: String): FavoriteCardEntity?

    @Upsert
    suspend fun upsertFavorite(entity: FavoriteCardEntity)

    @Upsert
    suspend fun upsertFavorites(entities: List<FavoriteCardEntity>)

    @Query("DELETE FROM favorite_cards WHERE cardId = :cardId")
    suspend fun deleteFavorite(cardId: String)

    @Query("DELETE FROM favorite_cards")
    suspend fun clearAllFavorites()
}
