package com.riftbound.vault.ui

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.local.InMemorySecretStore
import com.riftbound.vault.data.local.RiftboundDatabase
import com.riftbound.vault.data.local.UserPreferencesRepository
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.remote.CatalogDataSource
import com.riftbound.vault.data.remote.ExchangeRateProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.data.remote.PriceDataSource
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.data.repository.ExhibitionRepository
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.OwnershipFilter
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.ui.viewmodel.CardDetailViewModel
import com.riftbound.vault.ui.viewmodel.DecksViewModel
import com.riftbound.vault.ui.viewmodel.ExhibitionsViewModel
import com.riftbound.vault.ui.viewmodel.MainViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ViewModelsTest {

    private lateinit var db: RiftboundDatabase
    private lateinit var context: Context
    private lateinit var repo: CollectionRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RiftboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val http = HttpClientHelper()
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
                override val sourceId = "FAKE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            },
            http = http,
            exchangeRateProvider = object : ExchangeRateProvider {
                override suspend fun fetchEurPerUsd() = 0.92
            },
            transactionRunner = { block -> db.withTransaction { block() } },
            exhibitionDao = db.exhibitionDao()
        )
    }

    @After
    fun tearDown() {
        if (::repo.isInitialized) repo.close()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `MainViewModel emits Undo event on decrement to zero and rejects cleartext proxy URL`() = runBlocking {
        val cardEntity = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(cardEntity))
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 1, 5.0, "EUR")

        val vm = MainViewModel(repo, imagePrefetcher = null, autoBootstrap = false)
        val item = repo.observeCardDetail("c1").first()!!

        val undoEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { vm.snackbarEvents.first() }
        }
        vm.adjustCardQuantity(item, delta = -1)
        val undoEvent = undoEventDeferred.await()
        assertEquals("Annuler", undoEvent.actionLabel)
        assertNotNull(undoEvent.undoCopy)
        assertEquals(0, repo.observeCardDetail("c1").first()!!.totalQuantity)

        val restoreEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { vm.snackbarEvents.first() }
        }
        vm.restoreOwnedCopy(undoEvent.undoCopy!!)
        restoreEventDeferred.await()
        val restored = repo.observeCardDetail("c1").first()!!
        assertEquals(1, restored.totalQuantity)
        assertEquals(5.0, restored.ownedCopies.single().purchasePrice!!, 0.001)

        val errEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { vm.snackbarEvents.first { it.isError } }
        }
        vm.savePriceSourceConfig(PriceSourceMode.CUSTOM_PROXY, "http://insecure.example.com", "")
        val errEvent = errEventDeferred.await()
        assertTrue(errEvent.message.contains("HTTPS"))
    }

    @Test
    fun `CardDetailViewModel createDeckAndAddCard emits feedback directly on detail stream`() = runBlocking {
        val cardEntity = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(cardEntity))

        val detailVm = CardDetailViewModel("c1", repo)
        val loaded = withTimeout(5_000) { detailVm.cardDetail.first { it != null } }
        assertNotNull(loaded)

        val msgDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { detailVm.snackbarEvents.first() }
        }
        detailVm.createDeckAndAddCard("Deck Demacia", uniqueByCardName = true)
        val evt = msgDeferred.await()
        assertTrue(evt.message.contains("Deck Demacia"))
    }

    @Test
    fun `MainViewModel and DecksViewModel filter flows expose facets and clear conflicting MISSING filter`() = runBlocking {
        val c1 = CardEntity("c1", "ogn-001", "1001", "OGN", "Origins", 1, "Vi", "Vi", "Epic", "Unit", "Champion", "Fury", "", 3, 4, 1, null, null, "", null, "portrait", false, false, false, null)
        val c2 = CardEntity("c2", "sfd-002", "1002", "SFD", "Spiritforged", 2, "Ahri", "Ahri", "Rare", "Spell", null, "Mind", "", 2, null, null, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(c1, c2))
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, 1, null, "EUR")

        val mainVm = MainViewModel(repo, imagePrefetcher = null, autoBootstrap = false)
        val types = withTimeout(5_000) { mainVm.availableCardTypes.first { it.size == 2 } }
        assertEquals(listOf("Champion", "Spell"), types)

        mainVm.updateCatalogFilter { it.toggleDomain("Fury").toggleCardType("Champion") }
        val filteredCatalog = withTimeout(5_000) { mainVm.catalogCards.first { it.size == 1 } }
        assertEquals("c1", filteredCatalog.single().card.id)

        val decksVm = DecksViewModel(repo, autoEnsureGeneral = false)
        decksVm.updateGeneralDeckFilter { it.copy(ownershipFilter = OwnershipFilter.MISSING) }
        val missingOnly = withTimeout(5_000) { decksVm.generalDeckCards.first { it.size == 1 && it.single().card.id == "c2" } }
        assertEquals("c2", missingOnly.single().card.id)

        // Enabling onlyOwnedInGeneral must automatically clear OwnershipFilter.MISSING instead of trapping at 0 results
        decksVm.setOnlyOwnedInGeneral(true)
        assertEquals(OwnershipFilter.ALL, decksVm.generalDeckFilter.value.ownershipFilter)
        val ownedGeneral = withTimeout(5_000) { decksVm.generalDeckCards.first { it.size == 1 && it.single().card.id == "c1" } }
        assertEquals("c1", ownedGeneral.single().card.id)
    }

    @Test
    fun `importCollectionJson sanitizes unsafe imported deck IDs before persisting`() = runBlocking {
        val c1 = CardEntity("c1", "ogn-001", "1001", "OGN", "Origins", 1, "Vi", "Vi", "Epic", "Unit", "Champion", "Fury", "", 3, 4, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(c1))

        val craftedBackup = """
            {
              "formatVersion": 2,
              "exportedAt": 1700000000000,
              "items": [],
              "decks": [
                {
                  "id": "../bad/route?inject=1",
                  "name": "Deck Importé",
                  "description": "Test",
                  "uniqueByCardName": false,
                  "cardIds": ["c1"],
                  "riftboundIds": ["ogn-001"]
                }
              ]
            }
        """.trimIndent()

        repo.importCollectionJson(craftedBackup, replaceExisting = false)
        val imported = db.deckDao().getAllDecks().first { !it.isGeneral }
        assertTrue(Regex("^[A-Za-z0-9_-]{1,64}$").matches(imported.id))
        assertTrue(!imported.id.contains("/") && !imported.id.contains("?"))
    }

    @Test
    fun `MainViewModel supports bulk selection and quick booster number entry`() = runBlocking {
        val c1 = CardEntity("c1", "ogn-012", "1012", "OGN", "Origins", 12, "Garen", "Garen", "Rare", "Champion", "Champion", "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        val c2 = CardEntity("c2", "ogn-045", "1045", "OGN", "Origins", 45, "Lux", "Lux", "Rare", "Champion", "Champion", "Mind", "", 4, 4, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(c1, c2))

        val vm = MainViewModel(repo, imagePrefetcher = null, autoBootstrap = false)
        withTimeout(5_000) { vm.catalogCards.first { it.size == 2 } }

        val addedCount = vm.quickAddBoosterCardNumbers("OGN", "12, 045")
        assertEquals(2, addedCount)
        val updated = withTimeout(5_000) { vm.collectionCards.first { it.size == 2 } }
        assertEquals(setOf("c1", "c2"), updated.map { it.card.id }.toSet())

        // Regression test: even when Catalog filter hides owned cards & switches set, booster quick-add uses unfiltered catalog
        vm.updateCatalogFilter { it.copy(selectedSetIds = setOf("SFD"), ownershipFilter = OwnershipFilter.MISSING) }
        withTimeout(5_000) { vm.catalogCards.first { it.isEmpty() } }
        val addedWhileFiltered = vm.quickAddBoosterCardNumbers("OGN", "12")
        assertEquals(1, addedWhileFiltered)
        val c1Updated = withTimeout(5_000) {
            vm.collectionCards.first { list -> list.firstOrNull { it.card.id == "c1" }?.totalQuantity == 2 }
        }
        assertEquals(2, c1Updated.first { it.card.id == "c1" }.totalQuantity)

        vm.toggleCardSelection("c1")
        vm.toggleCardSelection("c2")
        vm.bulkAdjustSelected(delta = +1)
        val doubled = withTimeout(5_000) {
            vm.collectionCards.first { list -> list.size == 2 && list.all { it.totalQuantity >= 2 } && list.first { it.card.id == "c1" }.totalQuantity == 3 }
        }
        assertEquals(3, doubled.first { it.card.id == "c1" }.totalQuantity)
    }

    @Test
    fun `MainViewModel manages regionTheme, favorites, and region-champion filters`() = runBlocking {
        val c1 = CardEntity("c1", "ogn-012", "1012", "OGN", "Origins", 12, "Garen", "Garen", "Rare", "Unit", "Champion", "Order", "Unit,Demacia", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null, "Demacia")
        val c2 = CardEntity("c2", "ogn-045", "1045", "OGN", "Origins", 45, "Lux", "Lux", "Rare", "Unit", "Champion", "Mind", "Unit,Ionia", 4, 4, 1, null, null, "", null, "portrait", false, false, false, null, "Ionia")
        db.catalogDao().upsertCards(listOf(c1, c2))

        val vm = MainViewModel(repo, imagePrefetcher = null, autoBootstrap = false)
        withTimeout(5_000) { vm.catalogCards.first { it.size == 2 } }

        vm.updateRegionTheme(com.riftbound.vault.domain.model.RegionTheme.DEMACIA)
        val prefs = withTimeout(5_000) {
            vm.preferences.first { it.regionTheme == com.riftbound.vault.domain.model.RegionTheme.DEMACIA }
        }
        assertEquals(com.riftbound.vault.domain.model.RegionTheme.DEMACIA, prefs.regionTheme)

        vm.toggleFavorite("c1")
        val favCard = withTimeout(5_000) {
            vm.catalogCards.first { list -> list.firstOrNull { it.card.id == "c1" }?.isFavorite == true }
        }
        assertTrue(favCard.first { it.card.id == "c1" }.isFavorite)

        vm.filterCatalogByRegion("Demacia")
        val demaciaOnly = withTimeout(5_000) { vm.catalogCards.first { it.size == 1 } }
        assertEquals("c1", demaciaOnly.single().card.id)

        vm.filterCatalogByChampion("Lux")
        val luxOnly = withTimeout(5_000) { vm.catalogCards.first { it.size == 1 && it.single().card.id == "c2" } }
        assertEquals("c2", luxOnly.single().card.id)
    }

    @Test
    fun `ExhibitionsViewModel blocks concurrent saves and resets isSaving`() = runBlocking {
        val cardEntity = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(cardEntity))
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 1, null, "EUR")

        val gate = CompletableDeferred<Unit>()
        val exhibitionRepository = ExhibitionRepository(
            exhibitionDao = db.exhibitionDao(),
            catalogDao = db.catalogDao(),
            collectionDao = db.collectionDao(),
            transactionRunner = { block ->
                gate.await()
                db.withTransaction { block() }
            }
        )
        val viewModel = ExhibitionsViewModel(exhibitionRepository, repo)
        var createdCount = 0

        viewModel.createExhibition("Galerie", "", listOf("c1"), null) { createdCount++ }
        withTimeout(5_000) { viewModel.isSaving.first { it } }
        viewModel.createExhibition("Autre galerie", "", listOf("c1"), null) { createdCount++ }
        gate.complete(Unit)
        withTimeout(5_000) { viewModel.isSaving.first { !it } }

        assertEquals(1, db.exhibitionDao().getAllExhibitions().size)
        assertEquals(1, createdCount)
        assertTrue(!viewModel.isSaving.value)
    }
}
