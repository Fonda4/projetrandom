package com.riftbound.vault.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.riftbound.vault.data.local.entity.CardJournalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CardJournalDao {

    @Query("SELECT * FROM card_journal ORDER BY updatedAt DESC")
    fun observeAllJournals(): Flow<List<CardJournalEntity>>

    @Query("SELECT * FROM card_journal WHERE cardId = :cardId LIMIT 1")
    fun observeJournal(cardId: String): Flow<CardJournalEntity?>

    @Query("SELECT * FROM card_journal ORDER BY updatedAt DESC")
    suspend fun getAllJournals(): List<CardJournalEntity>

    @Query("SELECT * FROM card_journal WHERE cardId = :cardId LIMIT 1")
    suspend fun getJournal(cardId: String): CardJournalEntity?

    @Upsert
    suspend fun upsertJournal(entity: CardJournalEntity)

    @Upsert
    suspend fun upsertJournals(entities: List<CardJournalEntity>)

    @Query("DELETE FROM card_journal WHERE cardId = :cardId")
    suspend fun deleteJournal(cardId: String)

    @Query("DELETE FROM card_journal")
    suspend fun clearAllJournals()
}
