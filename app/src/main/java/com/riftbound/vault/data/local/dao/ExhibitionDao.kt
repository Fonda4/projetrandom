package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.ExhibitionCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExhibitionDao {

    @Query("SELECT * FROM exhibitions ORDER BY updatedAt DESC, title ASC")
    fun observeExhibitions(): Flow<List<ExhibitionEntity>>

    @Query("SELECT * FROM exhibitions ORDER BY updatedAt DESC, title ASC")
    suspend fun getAllExhibitions(): List<ExhibitionEntity>

    @Query("SELECT * FROM exhibitions WHERE id = :exhibitionId LIMIT 1")
    fun observeExhibition(exhibitionId: String): Flow<ExhibitionEntity?>

    @Query("SELECT * FROM exhibitions WHERE id = :exhibitionId LIMIT 1")
    suspend fun getExhibition(exhibitionId: String): ExhibitionEntity?

    @Query("SELECT * FROM exhibition_cards ORDER BY exhibitionId ASC, position ASC")
    fun observeAllExhibitionCards(): Flow<List<ExhibitionCardEntity>>

    @Query("SELECT * FROM exhibition_cards ORDER BY exhibitionId ASC, position ASC")
    suspend fun getAllExhibitionCards(): List<ExhibitionCardEntity>

    @Query("SELECT * FROM exhibition_cards WHERE exhibitionId = :exhibitionId ORDER BY position ASC")
    fun observeExhibitionCards(exhibitionId: String): Flow<List<ExhibitionCardEntity>>

    @Query("SELECT * FROM exhibition_cards WHERE exhibitionId = :exhibitionId ORDER BY position ASC")
    suspend fun getExhibitionCards(exhibitionId: String): List<ExhibitionCardEntity>

    @Upsert
    suspend fun upsertExhibition(entity: ExhibitionEntity)

    @Upsert
    suspend fun upsertExhibitionCards(entities: List<ExhibitionCardEntity>)

    @Query("DELETE FROM exhibition_cards WHERE exhibitionId = :exhibitionId")
    suspend fun deleteCardsForExhibition(exhibitionId: String)

    @Query("DELETE FROM exhibitions WHERE id = :exhibitionId")
    suspend fun deleteExhibition(exhibitionId: String)

    @Query("DELETE FROM exhibitions")
    suspend fun deleteAllExhibitions()

    @Transaction
    suspend fun replaceExhibitionCards(exhibitionId: String, cards: List<ExhibitionCardEntity>) {
        deleteCardsForExhibition(exhibitionId)
        if (cards.isNotEmpty()) upsertExhibitionCards(cards)
    }
}
