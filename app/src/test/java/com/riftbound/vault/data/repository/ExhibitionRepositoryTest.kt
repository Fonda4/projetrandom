package com.riftbound.vault.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.local.RiftboundDatabase
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.data.remote.RiftcodexCatalogDataSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExhibitionRepositoryTest {

    private lateinit var db: RiftboundDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, RiftboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun card(id: String, riftboundId: String = id): CardEntity = CardEntity(
        id = id,
        riftboundId = riftboundId,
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
        flavorText = "Une légende",
        imageUrl = "",
        artist = "Artiste",
        orientation = "portrait",
        isAlternateArt = false,
        isOvernumbered = false,
        isSignature = false,
        updatedOn = null
    )

    private suspend fun own(cardId: String) {
        db.collectionDao().upsertOwned(
            OwnedCardEntity(
                cardId = cardId,
                printing = "NORMAL",
                condition = "NM",
                language = "EN",
                quantity = 1,
                purchasePrice = null,
                updatedAt = 0L
            )
        )
    }

    private fun repository() = ExhibitionRepository(
        exhibitionDao = db.exhibitionDao(),
        catalogDao = db.catalogDao(),
        collectionDao = db.collectionDao(),
        transactionRunner = { block -> db.withTransaction { block() } }
    )

    private fun backupManager() = CollectionBackupManager(
        catalogDao = db.catalogDao(),
        collectionDao = db.collectionDao(),
        deckDao = db.deckDao(),
        json = RiftcodexCatalogDataSource.defaultJson,
        transactionRunner = { block -> db.withTransaction { block() } },
        favoriteDao = db.favoriteDao(),
        exhibitionDao = db.exhibitionDao(),
        cardJournalDao = db.cardJournalDao()
    )

    @Test
    fun `create update reorder and delete exhibition preserves card order`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1"), card("c2")))
        own("c1")
        own("c2")
        val repository = repository()

        val exhibitionId = repository.createExhibition(
            title = "Mon musée",
            description = "Mes favorites",
            cardIds = listOf("c1", "c2"),
            coverCardId = "c2"
        )
        val created = repository.observeExhibition(exhibitionId).first()!!
        assertEquals(listOf("c1", "c2"), created.cards.map { it.card.id })
        assertEquals("c2", created.exhibition.coverCardId)

        repository.updateExhibition(
            exhibitionId = exhibitionId,
            title = "Nouveau titre",
            description = "",
            cardIds = listOf("c2", "c1"),
            coverCardId = "c1"
        )
        val updated = repository.observeExhibition(exhibitionId).first()!!
        assertEquals("Nouveau titre", updated.exhibition.title)
        assertEquals(listOf("c2", "c1"), updated.cards.map { it.card.id })
        assertEquals("c1", updated.exhibition.coverCardId)

        repository.deleteExhibition(exhibitionId)
        assertNull(repository.observeExhibition(exhibitionId).first())
        assertTrue(db.exhibitionDao().getAllExhibitionCards().isEmpty())
    }

    @Test
    fun `creation rejects blank title and unowned cards`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1"), card("c2")))
        own("c1")
        val repository = repository()

        try {
            repository.createExhibition(" ", "", listOf("c1"))
            fail("Un titre vide doit être refusé")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        try {
            repository.createExhibition("Musée", "", listOf("c2"))
            fail("Une carte non possédée doit être refusée")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun `backup v5 round trip restores exhibitions and their order`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1", "ogn-001"), card("c2", "ogn-002")))
        own("c1")
        own("c2")
        val repository = repository()
        val exhibitionId = repository.createExhibition(
            title = "Galerie",
            description = "Description",
            cardIds = listOf("c1", "c2"),
            coverCardId = "c2"
        )

        val exported = backupManager().exportCollectionJson()
        assertTrue(exported.contains("\"formatVersion\":5"))
        db.exhibitionDao().deleteAllExhibitions()
        backupManager().importCollectionJson(exported, replaceExisting = true)

        val restored = repository.observeExhibition(exhibitionId).first()!!
        assertEquals("Galerie", restored.exhibition.title)
        assertEquals(listOf("c1", "c2"), restored.cards.map { it.card.id })
        assertEquals("c2", restored.exhibition.coverCardId)
    }

    @Test
    fun `null cover defaults to the first selected card`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1"), card("c2")))
        own("c1")
        own("c2")
        val exhibitionId = repository().createExhibition(
            title = "Galerie",
            description = "",
            cardIds = listOf("c1", "c2"),
            coverCardId = null
        )

        val detail = repository().observeExhibition(exhibitionId).first()!!
        assertEquals("c1", detail.exhibition.coverCardId)
    }

    @Test
    fun `legacy backup preserves exhibitions and future versions are rejected`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1")))
        own("c1")
        val repository = repository()
        val exhibitionId = repository.createExhibition("Galerie", "", listOf("c1"))
        val legacyJson = """{"formatVersion":3,"exportedAt":1,"items":[],"decks":[]}"""

        backupManager().importCollectionJson(legacyJson, replaceExisting = true)
        assertTrue(repository.observeExhibition(exhibitionId).first() != null)

        try {
            backupManager().importCollectionJson(
                """{"formatVersion":6,"exportedAt":1}""",
                replaceExisting = false
            )
            fail("Une version future doit être refusée")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun `future backup is rejected before any write`() = runTest {
        val manager = backupManager()
        try {
            manager.importCollectionJson(
                """{"formatVersion":99,"exportedAt":1}""",
                replaceExisting = true
            )
            fail("Une version future doit être refusée")
        } catch (_: IllegalArgumentException) {
            // Expected
        }

        assertTrue(db.exhibitionDao().getAllExhibitions().isEmpty())
        assertTrue(db.deckDao().getAllDecks().isEmpty())
    }

    @Test
    fun `update keeps curated cards after they leave the collection`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1"), card("c2")))
        own("c1")
        val repository = repository()
        val exhibitionId = repository.createExhibition("Galerie", "", listOf("c1"))

        repository.updateExhibition(
            exhibitionId = exhibitionId,
            title = "Galerie",
            description = "",
            cardIds = listOf("c1", "c2")
        )

        val detail = repository.observeExhibition(exhibitionId).first()!!
        assertEquals(listOf("c1", "c2"), detail.cards.map { it.card.id })
    }

    @Test
    fun `unknown exhibition card rejects import without replacing existing data`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1")))
        own("c1")
        val repository = repository()
        val exhibitionId = repository.createExhibition("Galerie", "", listOf("c1"))
        val invalidBackup = """{"formatVersion":4,"exportedAt":1,"items":[],"decks":[],"exhibitions":[{"id":"bad","title":"Invalide","cardIds":["missing"],"riftboundIds":[""],"createdAt":1,"updatedAt":1}]}"""

        try {
            backupManager().importCollectionJson(invalidBackup, replaceExisting = true)
            fail("Une carte d'exposition inconnue doit être refusée")
        } catch (_: IllegalArgumentException) {
            // Expected
        }

        assertTrue(repository.observeExhibition(exhibitionId).first() != null)
        assertEquals(1, db.collectionDao().getAllOwned().size)
    }

    @Test
    fun `v4 backup without exhibitions preserves existing curated exhibitions`() = runTest {
        db.catalogDao().upsertCards(listOf(card("c1")))
        own("c1")
        val repository = repository()
        val exhibitionId = repository.createExhibition("Galerie", "", listOf("c1"))
        val legacyV4 = """{"formatVersion":4,"exportedAt":1,"items":[],"decks":[],"exhibitions":null}"""

        backupManager().importCollectionJson(legacyV4, replaceExisting = true)

        assertTrue(repository.observeExhibition(exhibitionId).first() != null)
    }
}
