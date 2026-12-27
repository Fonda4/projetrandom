package com.riftbound.vault.data.local

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import com.riftbound.vault.data.local.entity.PriceHistoryEntity
import com.riftbound.vault.data.remote.CatalogDataSource
import com.riftbound.vault.data.remote.ExchangeRateProvider
import com.riftbound.vault.data.remote.HttpClientHelper
import com.riftbound.vault.data.remote.PriceDataSource
import com.riftbound.vault.data.repository.CollectionRepository
import com.riftbound.vault.data.repository.PriceHistoryRecorder
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardScanMatchResult
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckAddResult
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckZone
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.WatchlistDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CollectionDatabaseTest {

    private lateinit var db: RiftboundDatabase
    private lateinit var context: Context
    private val repositories = mutableListOf<CollectionRepository>()

    private val fakeFx = object : ExchangeRateProvider {
        override suspend fun fetchEurPerUsd(): Double = 0.90
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RiftboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        repositories.forEach { it.close() }
        repositories.clear()
        db.close()
    }

    private fun buildRepo(
        catalogDataSource: CatalogDataSource,
        priceDataSource: PriceDataSource
    ): CollectionRepository {
        val repository = CollectionRepository(
            catalogDao = db.catalogDao(),
            collectionDao = db.collectionDao(),
            priceDao = db.priceDao(),
            deckDao = db.deckDao(),
            favoriteDao = db.favoriteDao(),
            cardJournalDao = db.cardJournalDao(),
            prefsRepo = UserPreferencesRepository(context, InMemorySecretStore()),
            catalogDataSource = catalogDataSource,
            tcgcsvPriceDataSource = priceDataSource,
            http = HttpClientHelper(),
            exchangeRateProvider = fakeFx,
            transactionRunner = { block -> db.withTransaction { block() } },
            priceHistoryDao = db.priceHistoryDao(),
            exhibitionDao = db.exhibitionDao()
        )
        repositories += repository
        return repository
    }

    @Test
    fun `adjustQuantity increments and deletes row when quantity reaches zero`() = runTest {
        val catalogDao = db.catalogDao()
        val collectionDao = db.collectionDao()

        catalogDao.upsertCards(
            listOf(
                CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
            )
        )

        collectionDao.adjustQuantity("c1", "NORMAL", "NM", "FR", delta = 2, nowMs = 100L)
        assertEquals(2, collectionDao.getAllOwned().single().quantity)

        collectionDao.adjustQuantity("c1", "NORMAL", "NM", "FR", delta = -1, nowMs = 200L)
        assertEquals(1, collectionDao.getAllOwned().single().quantity)

        collectionDao.adjustQuantity("c1", "NORMAL", "NM", "FR", delta = -1, nowMs = 300L)
        assertTrue(collectionDao.getAllOwned().isEmpty())
    }

    @Test
    fun `scan matching reads catalog without changing owned cards`() = runTest {
        val cardEntity = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(cardEntity))
        db.collectionDao().adjustQuantity("c1", "NORMAL", "NM", "FR", delta = 1, nowMs = 100L)
        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "FAKE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        val result = repo.matchScannedCard("OGN-001-298")

        assertEquals("c1", (result as CardScanMatchResult.Matched).card.id)
        assertEquals(1, db.collectionDao().getAllOwned().single().quantity)
    }

    @Test
    fun `repository respects 24h TTL on price sync and roundtrips JSON export import with decks`() = runTest {
        var priceFetchCalls = 0
        val card1 = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "https://cmsassets.rgpub.io/garen.png", null, "portrait", false, false, false, null)
        val card2 = CardEntity("c2", "ogn-001a-298", "1002", "OGN", "Origins", 1, "Garen (Alternate Art)", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "https://cmsassets.rgpub.io/garen_alt.png", null, "portrait", true, false, false, null)
        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = listOf(CardSetEntity("s1", "OGN", "Origins", 2, "24344", "6286", null))
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = listOf(card1, card2)
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "FAKE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?): List<CardPriceEntity> {
                    priceFetchCalls++
                    return listOf(
                        CardPriceEntity("c1", "FAKE", "NORMAL", "1001", "EUR", 4.0, 5.0, 5.5, 8.0, null, null, System.currentTimeMillis())
                    )
                }
            }
        )

        repo.syncCatalog()
        val firstSync = repo.syncPrices(force = false)
        assertFalse(firstSync.skippedDueToTtl)
        assertEquals(1, priceFetchCalls)

        val secondSync = repo.syncPrices(force = false)
        assertTrue(secondSync.skippedDueToTtl)
        assertEquals(1, priceFetchCalls)

        repo.setOwnedCopy("c1", CardPrinting.FOIL, CardCondition.NM, CardLanguage.FR, 3, 4.25, "EUR")
        val deckId = repo.createSpecializedDeck("Deck Demacia", "Test deck", uniqueByCardName = true)
        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckId, card1.toDomain()))

        val exported = repo.exportCollectionJson()
        db.collectionDao().clearAllOwned()
        db.deckDao().clearAllSpecializedDecks()
        assertTrue(db.collectionDao().getAllOwned().isEmpty())

        val importedCount = repo.importCollectionJson(exported, replaceExisting = true)
        assertEquals(1, importedCount)
        val restored = repo.observeCardDetail("c1").first()!!
        assertEquals(3, restored.totalQuantity)
        assertEquals(CardPrinting.FOIL, restored.ownedCopies.single().printing)

        val decks = repo.observeDecksWithStats().first()
        assertTrue(decks.any { it.deck.isGeneral && it.totalCardsCount == 2 })
        val restoredDeck = decks.first { !it.deck.isGeneral }
        assertEquals("Deck Demacia", restoredDeck.deck.name)
        assertEquals(1, restoredDeck.totalCardsCount)
        // Strict baseCardName preserved after restore
        assertEquals(DeckAddResult.SameNameAlreadyInDeck, repo.addCardToSpecializedDeck(restoredDeck.deck.id, card2.toDomain()))
    }

    @Test
    fun `specialized decks block duplicate cards while general deck includes all cards`() = runTest {
        val cardNormal = CardEntity("c1", "unl-229-219", "1", "UNL", "Unleashed", 229, "Vi - Piltover Enforcer", "Vi Piltover Enforcer", "Rare", "Legend", null, "Fury", "", null, null, null, null, null, "", null, "portrait", false, false, false, null)
        val cardAlt = CardEntity("c2", "unl-229a-219", "2", "UNL", "Unleashed", 229, "Vi - Piltover Enforcer (Alternate Art)", "Vi Piltover Enforcer Alternate Art", "Rare", "Legend", null, "Fury", "", null, null, null, null, null, "", null, "portrait", true, false, false, null)
        val cardOther = CardEntity("c3", "rad-136-167", "3", "RAD", "Radiance", 136, "Dockside Lock-Up", "Dockside Lock Up", "Epic", "Gear", null, "Order", "", 6, 0, 2, null, null, "", null, "portrait", false, false, false, null)

        db.catalogDao().upsertCards(listOf(cardNormal, cardAlt, cardOther))
        db.deckDao().ensureGeneralDeckExists()

        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        val deckByCardId = repo.createSpecializedDeck("Deck Aggro", uniqueByCardName = false)
        val deckByName = repo.createSpecializedDeck("Deck Highlander Strict", uniqueByCardName = true)

        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckByCardId, cardNormal.toDomain()))
        assertEquals(DeckAddResult.AlreadyInDeck, repo.addCardToSpecializedDeck(deckByCardId, cardNormal.toDomain()))
        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckByCardId, cardAlt.toDomain()))

        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckByName, cardNormal.toDomain()))
        assertEquals(DeckAddResult.SameNameAlreadyInDeck, repo.addCardToSpecializedDeck(deckByName, cardAlt.toDomain()))
        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckByName, cardOther.toDomain()))

        assertEquals(
            DeckAddResult.CannotEditGeneralDeck,
            repo.addCardToSpecializedDeck(DeckEntity.GENERAL_DECK_ID, cardNormal.toDomain())
        )
        val generalDeck = repo.observeDecksWithStats().first().first { it.deck.isGeneral }
        assertEquals(3, generalDeck.totalCardsCount)
    }

    @Test
    fun `migration 1 to 8 validates cleanly with Room`() {
        val dbName = "test_full_migration_1_4.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `card_sets` (`id` TEXT NOT NULL, `setId` TEXT NOT NULL, `name` TEXT NOT NULL, `cardCount` INTEGER NOT NULL, `tcgplayerGroupId` TEXT, `cardmarketIdsCsv` TEXT, `publishedOn` TEXT, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `cards` (`id` TEXT NOT NULL, `riftboundId` TEXT NOT NULL, `tcgplayerId` TEXT, `setId` TEXT NOT NULL, `setLabel` TEXT NOT NULL, `collectorNumber` INTEGER NOT NULL, `name` TEXT NOT NULL, `cleanName` TEXT NOT NULL, `rarity` TEXT NOT NULL, `cardType` TEXT NOT NULL, `supertype` TEXT, `domainsCsv` TEXT NOT NULL, `tagsCsv` TEXT NOT NULL, `energy` INTEGER, `might` INTEGER, `power` INTEGER, `rulesPlain` TEXT, `flavorText` TEXT, `imageUrl` TEXT NOT NULL, `artist` TEXT, `orientation` TEXT NOT NULL, `isAlternateArt` INTEGER NOT NULL, `isOvernumbered` INTEGER NOT NULL, `isSignature` INTEGER NOT NULL, `updatedOn` TEXT, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_setId` ON `cards` (`setId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_tcgplayerId` ON `cards` (`tcgplayerId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_name` ON `cards` (`name`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_collectorNumber` ON `cards` (`collectorNumber`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `owned_cards` (`cardId` TEXT NOT NULL, `printing` TEXT NOT NULL, `condition` TEXT NOT NULL, `language` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `purchasePrice` REAL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`cardId`, `printing`, `condition`, `language`), FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_owned_cards_cardId` ON `owned_cards` (`cardId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `card_prices` (`cardId` TEXT NOT NULL, `source` TEXT NOT NULL, `printing` TEXT NOT NULL, `tcgplayerProductId` TEXT, `currency` TEXT NOT NULL, `lowPrice` REAL, `midPrice` REAL, `marketPrice` REAL, `highPrice` REAL, `directLowPrice` REAL, `listingUrl` TEXT, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`cardId`, `source`, `printing`), FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_prices_cardId` ON `card_prices` (`cardId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_prices_fetchedAt` ON `card_prices` (`fetchedAt`)")
                        db.execSQL("INSERT INTO cards VALUES ('c1', 'ogn-001-298', '1001', 'OGN', 'Origins', 1, 'Garen', 'Garen', 'Rare', 'Champion', NULL, 'Order', 'Unit,Demacia', 5, 5, 1, NULL, NULL, 'https://example.com/garen.png', NULL, 'portrait', 0, 0, 0, NULL)")
                        db.execSQL("INSERT INTO owned_cards VALUES ('c1', 'NORMAL', 'NM', 'EN', 2, 10.0, 500)")
                        db.execSQL("INSERT INTO card_prices VALUES ('c1', 'TCGCSV', 'NORMAL', '1001', 'USD', 1.0, 2.0, 2.5, 4.0, NULL, 'https://www.tcgplayer.com/product/1001', 500)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        // Let Room run MIGRATION_1_2 through MIGRATION_7_8 and validate v8 schema integrity!
        val migratedDb = Room.databaseBuilder(context, RiftboundDatabase::class.java, dbName)
            .addMigrations(
                RiftboundDatabase.MIGRATION_1_2,
                RiftboundDatabase.MIGRATION_2_3,
                RiftboundDatabase.MIGRATION_3_4,
                RiftboundDatabase.MIGRATION_4_5,
                RiftboundDatabase.MIGRATION_5_6,
                RiftboundDatabase.MIGRATION_6_7,
                RiftboundDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        val cursor = migratedDb.openHelper.readableDatabase.query(
            "SELECT quantity, purchaseCurrency, acquiredAt FROM owned_cards WHERE cardId = 'c1'"
        )
        assertTrue(cursor.moveToFirst())
        assertEquals(2, cursor.getInt(0))
        assertEquals("EUR", cursor.getString(1))
        assertEquals(500L, cursor.getLong(2))
        cursor.close()

        val deckCursor = migratedDb.openHelper.readableDatabase.query("SELECT id, isGeneral, deckFormat FROM decks")
        assertTrue(deckCursor.moveToFirst())
        assertEquals(DeckEntity.GENERAL_DECK_ID, deckCursor.getString(0))
        assertEquals("CONSTRUCTED", deckCursor.getString(2))
        deckCursor.close()

        val indexCursor = migratedDb.openHelper.readableDatabase.query("PRAGMA index_list('exhibition_cards')")
        var hasCardIdIndex = false
        while (indexCursor.moveToNext()) {
            val nameColumn = indexCursor.getColumnIndex("name")
            if (nameColumn >= 0 && indexCursor.getString(nameColumn) == "index_exhibition_cards_cardId") {
                hasCardIdIndex = true
            }
        }
        indexCursor.close()
        assertTrue(hasCardIdIndex)

        // Verify v5 to v8 tables and primaryRegion backfill work post-migration
        runBlocking {
            migratedDb.priceHistoryDao().observePortfolioSnapshots().first()
            assertEquals("Demacia", migratedDb.catalogDao().getCardById("c1")?.primaryRegion)
            assertEquals(1, migratedDb.catalogDao().getRepresentativeCardsForRegion("Demacia", 5).size)
            migratedDb.favoriteDao().upsertFavorite(FavoriteCardEntity("c1", 1234L))
            assertTrue(migratedDb.favoriteDao().getFavorite("c1") != null)
            assertEquals(0, migratedDb.exhibitionDao().getAllExhibitions().size)
            assertEquals(0, migratedDb.exhibitionDao().getAllExhibitionCards().size)
            assertEquals(0, migratedDb.cardJournalDao().getAllJournals().size)
        }

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `CONSTRUCTED deck format supports 1-3x copies, zones, variant switch, price history, snapshots and watchlist triggers`() = runTest {
        val base = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Vi", "Vi", "Rare", "Champion", "Champion", "Fury", "", 3, 4, 1, null, null, "", null, "portrait", false, false, false, null)
        val alt = CardEntity("c2", "ogn-001a-298", "1002", "OGN", "Origins", 1, "Vi (Alternate Art)", "Vi", "Rare", "Champion", "Champion", "Fury", "", 3, 4, 1, null, null, "", null, "portrait", true, false, false, null)
        val rune = CardEntity("c3", "ogn-200-298", "1003", "OGN", "Origins", 200, "Fury Rune", "Fury Rune", "Common", "Rune", null, "Fury", "", 0, null, null, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(base, alt, rune))

        var currentUsdPrice = 15.0
        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = listOf(CardSetEntity("s1", "OGN", "Origins", 3, "24344", null, null))
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = listOf(base, alt, rune)
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "TCGCSV_TCGPLAYER"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = listOf(
                    CardPriceEntity("c1", "TCGCSV_TCGPLAYER", "NORMAL", "1001", "USD", currentUsdPrice, currentUsdPrice, currentUsdPrice, currentUsdPrice, null, null, System.currentTimeMillis())
                )
            }
        )

        // Constructed deck allows incrementing copies, moving zones, and switching editions
        val deckId = repo.createSpecializedDeck("Construit Vi", deckFormat = DeckFormat.CONSTRUCTED)
        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckId, base.toDomain(), DeckZone.CHAMPION, 1))
        assertEquals(DeckAddResult.Incremented, repo.addCardToSpecializedDeck(deckId, base.toDomain(), DeckZone.MAIN, 2))
        repo.setDeckCardQuantityOrZone(deckId, "c1", zone = DeckZone.MAIN)
        assertTrue(repo.switchCardVariantInDeck(deckId, "c1", alt.toDomain()))

        val deckStats = repo.observeDeckDetail(deckId).first()!!
        assertEquals(3, deckStats.totalCardsCount)
        assertEquals("c2", deckStats.entries.single().item.card.id)
        assertEquals(DeckZone.MAIN, deckStats.entries.single().zone)

        // Owned copy + Watchlist trigger & 24h cooldown
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 2, 10.0, "USD")
        repo.upsertWatchlistAlert("c1", CardPrinting.NORMAL, 12.0, CurrencyPreference.USD, WatchlistDirection.BELOW)

        // At $15, alert should NOT trigger
        val sync1 = repo.syncPrices(force = true)
        assertTrue(sync1.triggeredAlerts.isEmpty())
        assertEquals(1, repo.observePriceHistoryForCard("c1").first().size)
        assertEquals(1, repo.observePortfolioSnapshots().first().size)

        // Drop to $9 -> triggers Watchlist alert once
        currentUsdPrice = 9.0
        val sync2 = repo.syncPrices(force = true)
        assertEquals(1, sync2.triggeredAlerts.size)
        assertEquals(9.0, sync2.triggeredAlerts.single().currentPrice, 0.001)

        // Cooldown prevents spamming the exact same triggered alert immediately on another sync
        val sync3 = repo.syncPrices(force = true)
        assertTrue(sync3.triggeredAlerts.isEmpty())
    }

    @Test
    fun `unpriced new sets bypass 24h TTL while priced sets remain cached`() = runTest {
        val setPriced = CardSetEntity("s1", "OGN", "Origins", 1, "24344", null, null)
        val setUnpriced = CardSetEntity("s2", "RAD", "Radiance", 1, "24902", null, null)
        val card1 = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        val card2 = CardEntity("c2", "rad-001-167", "2001", "RAD", "Radiance", 1, "Kai'Sa", "Kaisa", "Rare", "Champion", null, "Fury", "", 4, 4, 1, null, null, "", null, "portrait", false, false, false, null)

        var currentSets = listOf(setPriced)
        var currentCards = listOf(card1)
        val recordedTargetSets = mutableListOf<Set<String>?>()

        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = currentSets
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = currentCards
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "TCGCSV"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?): List<CardPriceEntity> {
                    recordedTargetSets.add(targetSetIds)
                    return sets.mapNotNull { set ->
                        val targetCard = cards.firstOrNull { it.setId == set.setId } ?: return@mapNotNull null
                        CardPriceEntity(targetCard.id, "TCGCSV", "NORMAL", targetCard.tcgplayerId, "USD", 1.0, 2.0, 2.5, 4.0, null, null, System.currentTimeMillis())
                    }
                }
            }
        )

        repo.syncCatalog()
        assertFalse(repo.syncPrices(force = false).skippedDueToTtl)
        assertTrue(repo.syncPrices(force = false).skippedDueToTtl)

        currentSets = listOf(setPriced, setUnpriced)
        currentCards = listOf(card1, card2)
        repo.syncCatalog()
        val deltaSync = repo.syncPrices(force = false)
        assertFalse(deltaSync.skippedDueToTtl)
        assertEquals(setOf("RAD"), recordedTargetSets.last())

        assertTrue(repo.syncPrices(force = false).skippedDueToTtl)
    }

    @Test
    fun `importPriceSnapshotJson imports CDP liquidity metrics and deck text export import enforces uniqueness`() = runTest {
        val card1 = CardEntity("c1", "ogs-015-024", "685522", "OGS", "Origins Proving Grounds", 15, "Svellsongur", "Svellsongur", "Uncommon", "Gear", null, "Calm", "", 3, null, null, null, null, "", null, "portrait", false, false, false, null)
        val card2 = CardEntity("c2", "ogs-015a-024", "685523", "OGS", "Origins Proving Grounds", 15, "Svellsongur (Alternate Art)", "Svellsongur Alternate Art", "Uncommon", "Gear", null, "Calm", "", 3, null, null, null, null, "", null, "portrait", true, false, false, null)
        val card3 = CardEntity("c3", "ogn-005-298", "685524", "OGN", "Origins", 5, "Blue Sentinel", "Blue Sentinel", "Common", "Unit", null, "Order", "", 2, 2, null, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(card1, card2, card3))
        db.deckDao().ensureGeneralDeckExists()

        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        val cdpJson = "\uFEFF" + """
            {
              "currency": "USD",
              "prices": [
                {
                  "tcgplayerId": "685522",
                  "printing": "Normal",
                  "lowPrice": 1.25,
                  "midPrice": 1.60,
                  "marketPrice": 1.75,
                  "highPrice": 3.00,
                  "lowestWithShipping": 1.99,
                  "listingsCount": 14,
                  "lastSalePrice": 1.80,
                  "lastSaleDate": "2026-12-14T10:00:00Z",
                  "listingUrl": "https://www.tcgplayer.com/product/685522"
                }
              ]
            }
        """.trimIndent()

        val imported = repo.importPriceSnapshotJson(cdpJson)
        assertEquals(1, imported)
        val detail = repo.observeCardDetail("c1").first()!!
        val cdpPrice = detail.prices.single()
        assertEquals("CDP_SNAPSHOT", cdpPrice.source)
        assertEquals(1.99, cdpPrice.lowestWithShipping!!, 0.001)
        assertEquals(14, cdpPrice.listingsCount)
        assertEquals(1.80, cdpPrice.lastSalePrice!!, 0.001)
        assertEquals("2026-12-14T10:00:00Z", cdpPrice.lastSaleDate)

        val deckId = repo.createSpecializedDeck("Deck Import Test", uniqueByCardName = true)
        val importReport = repo.importDeckFromText(
            deckId = deckId,
            rawText = """
                # Comment ignored
                1x Svellsongur (OGS-015)
                1x Svellsongur (Alternate Art) (OGS-015)
                1x Blue Sentinel
                1x Unknown Card (XYZ-999)
            """.trimIndent()
        )
        assertEquals(2, importReport.addedCount)
        assertEquals(1, importReport.blockedDuplicateCount)
        assertEquals(1, importReport.unmatchedLines.size)

        val exportedText = repo.exportDeckAsText(deckId)
        assertTrue(exportedText.contains("1x Blue Sentinel (OGN-005)"))
        assertTrue(exportedText.contains("1x Svellsongur (OGS-015)"))
    }

    @Test
    fun `reconciles legacy tcgcsv cards into official Riftcodex UUIDs without losing ownership or decks`() = runTest {
        val legacySet = CardSetEntity("tcgcsv_set_24902", "RAD", "Radiance", 1, "24902", null, null)
        val legacyCard = CardEntity("tcgcsv_700001", "rad-001-167", "700001", "RAD", "Radiance", 1, "Kai'Sa", "Kaisa", "Rare", "Champion", null, "Fury", "", 4, 4, 1, null, null, "", null, "portrait", false, false, false, null)

        val officialSet = CardSetEntity("official-set-rad", "RAD", "Radiance", 1, "24902", null, null)
        val officialCard = legacyCard.copy(id = "official-uuid-kaisa")

        var serveOfficial = false
        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = if (serveOfficial) listOf(officialSet) else listOf(legacySet)
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = if (serveOfficial) listOf(officialCard) else listOf(legacyCard)
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        repo.syncCatalog()
        repo.setOwnedCopy("tcgcsv_700001", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 2, 12.0, "EUR")
        val deckId = repo.createSpecializedDeck("Deck RAD")
        assertEquals(DeckAddResult.Added, repo.addCardToSpecializedDeck(deckId, legacyCard.toDomain()))

        serveOfficial = true
        repo.syncCatalog()

        // Legacy placeholder card and set purged; ownership and deck membership moved cleanly
        val remainingCards = db.catalogDao().getAllCards()
        assertEquals(listOf("official-uuid-kaisa"), remainingCards.map { it.id })
        assertEquals(listOf("official-set-rad"), db.catalogDao().getAllSets().map { it.id })

        val migratedOwned = db.collectionDao().getAllOwned().single()
        assertEquals("official-uuid-kaisa", migratedOwned.cardId)
        assertEquals(2, migratedOwned.quantity)

        val migratedLink = db.deckDao().getDeckCards(deckId).single()
        assertEquals("official-uuid-kaisa", migratedLink.cardId)
    }

    @Test
    fun `tracked P L excludes untracked owned cards and replaceExisting refuses unmatched backup`() = runTest {
        val card1 = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Garen", "Garen", "Rare", "Champion", null, "Order", "", 5, 5, 1, null, null, "", null, "portrait", false, false, false, null)
        val card2 = CardEntity("c2", "ogn-002-298", "1002", "OGN", "Origins", 2, "Ahri", "Ahri", "Rare", "Champion", null, "Calm", "", 3, 3, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(card1, card2))
        db.priceDao().upsertPrices(
            listOf(
                CardPriceEntity("c1", "TCGCSV", "NORMAL", "1001", "EUR", 9.0, 10.0, 10.0, 12.0, null, null, 100L),
                CardPriceEntity("c2", "TCGCSV", "NORMAL", "1002", "EUR", 190.0, 200.0, 200.0, 220.0, null, null, 100L)
            )
        )

        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        // c1 bought for 15 EUR (worth 10 EUR -> -5 EUR P/L); c2 worth 200 EUR with NO purchasePrice
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 1, 15.0, "EUR")
        repo.setOwnedCopy("c2", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 1, null, "EUR")

        val summary = repo.observeCollectionSummary().first()
        assertEquals(210.0, summary.estimatedTotalValue, 0.001)
        assertEquals(15.0, summary.totalInvestedValue, 0.001)
        assertEquals(10.0, summary.trackedMarketValue, 0.001)
        assertEquals(-5.0, summary.trackedProfitLoss, 0.001)
        assertEquals(1, summary.trackedCopiesCount)

        // Unmatched backup with replaceExisting=true must fail without wiping existing collection
        val unmatchedJson = """{"formatVersion":2,"exportedAt":1,"items":[{"cardId":"does-not-exist","quantity":1}]}"""
        try {
            repo.importCollectionJson(unmatchedJson, replaceExisting = true)
            fail("Expected unmatched backup to be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
        assertEquals(2, db.collectionDao().getAllOwned().size)
    }

    @Test
    fun `computePriceMovers ignores same-day history and cross-printing fallbacks`() = runTest {
        val c1 = CardEntity("c1", "opp-153-221", "153", "OPP", "Promo", 153, "Eye", "Eye", "Rare", "Spell", null, "Mind", "", 2, null, null, null, null, "", null, "portrait", false, false, false, null)
        val c2 = CardEntity("c2", "ogn-001-298", "100", "OGN", "Origins", 1, "Vi", "Vi", "Rare", "Unit", null, "Fury", "", 3, 4, 1, null, null, "", null, "portrait", false, false, false, null)
        db.catalogDao().upsertCards(listOf(c1, c2))
        db.priceDao().upsertPrices(
            listOf(
                CardPriceEntity("c1", "TCGCSV", "NORMAL", "153", "EUR", 2000.0, null, null, null, null, null, 100L),
                CardPriceEntity("c1", "TCGCSV", "FOIL", "153", "EUR", 0.40, 0.45, 0.46, null, null, null, 100L),
                CardPriceEntity("c2", "TCGCSV", "NORMAL", "100", "EUR", 10.0, 12.0, 12.0, null, null, null, 100L)
            )
        )
        val todayEpoch = System.currentTimeMillis() / PriceHistoryRecorder.MILLIS_PER_DAY
        db.priceHistoryDao().upsertPriceHistory(
            listOf(
                // Same-day FOIL only: must not compare against NORMAL 2000.0 or today's snapshot
                PriceHistoryEntity("c1", "FOIL", todayEpoch, "EUR", 0.46, 0.40),
                // Prior-day NORMAL history for c2: 10.0 -> 12.0 (+20%)
                PriceHistoryEntity("c2", "NORMAL", todayEpoch - 2, "EUR", 10.0, 9.0)
            )
        )
        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )
        val cards = repo.observeAllCardsWithCollection().first()
        val movers = repo.computePriceMovers(cards)
        assertEquals(1, movers.size)
        assertEquals("c2", movers.single().item.card.id)
        assertEquals(20.0, movers.single().deltaPercent, 0.01)
    }

    @Test
    fun `favorites, UserPreferences regionTheme, and backup v3 round-trip`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val c1 = CardEntity("c1", "ogn-001-298", "1001", "OGN", "Origins", 1, "Ahri", "Ahri", "Rare", "Unit", "Champion", "Calm", "Ionia", 3, 4, 1, null, null, "https://example.com/ahri.png", null, "portrait", false, false, false, null, "Ionia")
        db.catalogDao().upsertCards(listOf(c1))

        val repo = buildRepo(
            catalogDataSource = object : CatalogDataSource {
                override suspend fun fetchSets() = emptyList<CardSetEntity>()
                override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = emptyList<CardEntity>()
            },
            priceDataSource = object : PriceDataSource {
                override val sourceId = "NONE"
                override suspend fun fetchPrices(sets: List<CardSetEntity>, cards: List<CardEntity>, targetSetIds: Set<String>?) = emptyList<CardPriceEntity>()
            }
        )

        repo.toggleFavorite("c1")
        repo.setOwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, 2, 5.0, "EUR")
        assertTrue(repo.observeAllCardsWithCollection().first().single().isFavorite)

        val exportedV3 = repo.exportCollectionJson()
        assertTrue(exportedV3.contains("\"favoriteCardIds\""))

        // Clear favorite then re-import v3 backup
        assertFalse(repo.toggleFavorite("c1"))
        withTimeout(3_000) {
            repo.observeAllCardsWithCollection().first { !it.single().isFavorite }
        }
        repo.importCollectionJson(exportedV3, replaceExisting = true)
        val reimported = withTimeout(3_000) {
            repo.observeAllCardsWithCollection().first { it.single().isFavorite }
        }
        assertTrue(reimported.single().isFavorite)

        // Verify DataStore persistence of regionTheme
        val prefsRepo = UserPreferencesRepository(context, InMemorySecretStore())
        prefsRepo.setRegionTheme(RegionTheme.DEMACIA)
        val prefs = prefsRepo.preferences.first()
        assertEquals(RegionTheme.DEMACIA, prefs.regionTheme)
        prefsRepo.setRegionTheme(RegionTheme.HEXTECH)

        // Verify owned + favorite image URLs query & image cache prefs
        val cFavOnly = CardEntity("c2", "ogn-002-298", "1002", "OGN", "Origins", 2, "Lux", "Lux", "Rare", "Unit", "Champion", "Mind", "Demacia", 4, 4, 1, null, null, "https://example.com/lux.png", null, "portrait", false, false, false, null, "Demacia")
        db.catalogDao().upsertCards(listOf(cFavOnly))
        repo.toggleFavorite("c2")
        val offlineUrls = repo.getOwnedAndFavoriteImageUrls()
        assertEquals(setOf("https://example.com/ahri.png", "https://example.com/lux.png"), offlineUrls.toSet())

        prefsRepo.setImageCacheLimit(com.riftbound.vault.domain.model.ImageCacheSizeLimit.MB_50)
        prefsRepo.setImageDataSaverEnabled(false)
        val imgPrefs = prefsRepo.preferences.first()
        assertEquals(com.riftbound.vault.domain.model.ImageCacheSizeLimit.MB_50, imgPrefs.imageCacheLimit)
        assertFalse(imgPrefs.imageDataSaverEnabled)
    }
}
