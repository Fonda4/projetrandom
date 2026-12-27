package com.riftbound.vault.data.local

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.remote.CatalogDataSource
import com.riftbound.vault.data.remote.ExchangeRateProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.data.remote.PriceDataSource
import com.riftbound.vault.data.repository.CollectionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CardJournalTest {

    private lateinit var db: RiftboundDatabase
    private lateinit var context: Context
    private lateinit var repo: CollectionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RiftboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = CollectionRepository(
            catalogDao = db.catalogDao(),
            collectionDao = db.collectionDao(),
            priceDao = db.priceDao(),
            deckDao = db.deckDao(),
            favoriteDao = db.favoriteDao(),
            cardJournalDao = db.cardJournalDao(),
            prefsRepo = UserPreferencesRepository(context, InMemorySecretStore()),
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            tcgcsvPriceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(
                    sets: List<CardSetEntity>,
                    cards: List<CardEntity>,
                    targetSetIds: Set<String>?
                ): List<CardPriceEntity> = emptyList()
            },
            http = HttpClientHelper(),
            exchangeRateProvider = object : ExchangeRateProvider {
                override suspend fun fetchEurPerUsd() = 0.90
            },
            transactionRunner = { block -> db.withTransaction { block() } },
            priceHistoryDao = db.priceHistoryDao(),
            exhibitionDao = db.exhibitionDao()
        )
    }

    @After
    fun tearDown() {
        repo.close()
        db.close()
    }

    private fun card(id: String) = CardEntity(
        id = id,
        riftboundId = id,
        tcgplayerId = null,
        setId = "OGN",
        setLabel = "Origins",
        collectorNumber = 1,
        name = id,
        cleanName = id,
        rarity = "Rare",
        cardType = "Unit",
        supertype = null,
        domainsCsv = "Fury",
        tagsCsv = "",
        energy = 1,
        might = 1,
        power = 1,
        rulesPlain = null,
        flavorText = null,
        imageUrl = "",
        artist = null,
        orientation = "portrait",
        isAlternateArt = false,
        isOvernumbered = false,
        isSignature = false,
        updatedOn = null
    )

    private suspend fun givenCard(id: String = "c1") {
        db.catalogDao().upsertCards(listOf(card(id)))
    }

    @Test
    fun `journal note is unique editable and blank clears it`() = runTest {
        givenCard()

        repo.upsertJournalNote("c1", "Bijou rare")
        assertEquals("Bijou rare", db.cardJournalDao().getJournal("c1")?.note)

        repo.upsertJournalNote("c1", "Bijou restauré")
        assertEquals(1, db.cardJournalDao().getAllJournals().size)
        assertEquals("Bijou restauré", repo.observeCardDetail("c1").first()?.journalNote)

        repo.upsertJournalNote("c1", " ")
        assertNull(db.cardJournalDao().getJournal("c1"))
    }

    @Test
    fun `acquisition date is initialized once and survives edits`() = runTest {
        givenCard()
        val dao = db.collectionDao()

        dao.adjustQuantity(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN",
            delta = 1,
            nowMs = 100L
        )
        assertEquals(100L, dao.getAllOwned().single().acquiredAt)

        dao.adjustQuantity(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN",
            delta = 1,
            nowMs = 200L
        )
        assertEquals(100L, dao.getAllOwned().single().acquiredAt)

        dao.setExactCopy(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN",
            quantity = 3,
            purchasePrice = null,
            nowMs = 300L
        )
        assertEquals(100L, dao.getAllOwned().single().acquiredAt)
        assertEquals(100L, repo.observeCardDetail("c1").first()?.acquiredAt)

        dao.deleteExactCopy(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN"
        )
        dao.adjustQuantity(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN",
            delta = 1,
            nowMs = 400L
        )
        assertEquals(400L, dao.getAllOwned().single().acquiredAt)
    }

    @Test
    fun `backup v5 preserves journal and acquisition while v4 keeps notes`() = runTest {
        givenCard()
        db.collectionDao().adjustQuantity(
            cardId = "c1",
            printing = "NORMAL",
            condition = "NM",
            language = "EN",
            delta = 1,
            nowMs = 123L
        )
        repo.upsertJournalNote("c1", "Note de collection")

        val exported = repo.exportCollectionJson()
        assertTrue(exported.contains("\"formatVersion\":5"))
        assertTrue(exported.contains("Note de collection"))

        db.collectionDao().clearAllOwned()
        db.cardJournalDao().clearAllJournals()
        repo.importCollectionJson(exported, replaceExisting = true)

        assertEquals("Note de collection", db.cardJournalDao().getJournal("c1")?.note)
        assertEquals(123L, db.collectionDao().getAllOwned().single().acquiredAt)

        val legacyV4 = """{"formatVersion":4,"exportedAt":1,"items":[],"decks":[]}"""
        repo.importCollectionJson(legacyV4, replaceExisting = true)
        assertEquals("Note de collection", db.cardJournalDao().getJournal("c1")?.note)
    }

    @Test
    fun `deleting a card cascades its journal entry`() = runTest {
        givenCard()
        repo.upsertJournalNote("c1", "À conserver avec la carte")

        db.catalogDao().deleteCardById("c1")

        assertNull(db.cardJournalDao().getJournal("c1"))
    }
}
