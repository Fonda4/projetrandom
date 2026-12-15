package com.riftbound.vault.data.remote

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.toDomain
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RiftcodexAndTcgcsvParsingTest {

    private lateinit var server: MockWebServer
    private lateinit var http: HttpClientHelper

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        http = HttpClientHelper()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `RiftcodexCatalogDataSource parses polymorphic cardmarket_id and paginated cards`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/sets") -> MockResponse().setBody(
                        """
                        {
                          "items": [
                            {
                              "id": "set-1",
                              "name": "Origins",
                              "set_id": "OGN",
                              "card_count": 352,
                              "tcgplayer_id": "24344",
                              "cardmarket_id": "6286",
                              "published_on": "2025-10-31T00:00:00"
                            },
                            {
                              "id": "set-2",
                              "name": "Promotional",
                              "set_id": "OPP",
                              "card_count": 133,
                              "tcgplayer_id": "24343",
                              "cardmarket_id": ["6322", "6483"],
                              "published_on": "2025-10-31T00:00:00"
                            },
                            {
                              "id": "set-3",
                              "name": "Unleashed",
                              "set_id": "UNL",
                              "card_count": 280,
                              "tcgplayer_id": "24560",
                              "cardmarket_id": null
                            }
                          ],
                          "total": 3
                        }
                        """.trimIndent()
                    )
                    path.startsWith("/cards?page=1") -> MockResponse().setBody(
                        """
                        {
                          "items": [
                            {
                              "id": "c1",
                              "name": "Vi - Piltover Enforcer (Signature)",
                              "riftbound_id": "unl-229*-219",
                              "tcgplayer_id": "685522",
                              "collector_number": 229,
                              "attributes": { "energy": null, "might": null, "power": null },
                              "classification": { "type": "Legend", "rarity": "Rare", "domain": ["Fury", "Order"] },
                              "text": { "plain": "Ready a unit." },
                              "set": { "set_id": "UNL", "label": "Unleashed" },
                              "media": { "image_url": "https://cmsassets.rgpub.io/vi.png", "artist": "Jonathan Santoro" },
                              "tags": ["Vi"],
                              "orientation": "portrait",
                              "metadata": { "clean_name": "Vi Piltover Enforcer Signature", "signature": true }
                            }
                          ],
                          "total": 2,
                          "page": 1,
                          "size": 100,
                          "pages": 2
                        }
                        """.trimIndent()
                    )
                    path.startsWith("/cards?page=2") -> MockResponse().setBody(
                        """
                        {
                          "items": [
                            {
                              "id": "c2",
                              "name": "Bewitching Spirit",
                              "riftbound_id": "unl-121-219",
                              "tcgplayer_id": null,
                              "collector_number": 121,
                              "attributes": { "energy": 3, "might": 2, "power": null },
                              "classification": { "type": "Unit", "rarity": "Common", "domain": ["Chaos"] },
                              "text": { "plain": "Discard 1." },
                              "set": { "set_id": "UNL", "label": "Unleashed" },
                              "media": { "image_url": "https://cmsassets.rgpub.io/spirit.png" },
                              "tags": ["Spirit"],
                              "orientation": "portrait",
                              "metadata": { "clean_name": "Bewitching Spirit" }
                            }
                          ],
                          "total": 2,
                          "page": 2,
                          "size": 100,
                          "pages": 2
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val source = RiftcodexCatalogDataSource(http, baseUrl = server.url("").toString().trimEnd('/'))
        val sets = source.fetchSets()
        val cards = source.fetchAllCards()

        assertEquals(3, sets.size)
        assertEquals("6286", sets[0].cardmarketIdsCsv)
        assertEquals("6322,6483", sets[1].cardmarketIdsCsv)
        assertEquals(null, sets[2].cardmarketIdsCsv)

        assertEquals(2, cards.size)
        assertTrue(cards[0].isSignature)
        assertEquals("Fury|Order", cards[0].domainsCsv)
        assertEquals("685522", cards[0].tcgplayerId)
        assertEquals("Bewitching Spirit", cards[1].name)
    }

    @Test
    fun `TcgcsvPriceDataSource matches direct tcgplayerId and fallback collector number`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/tcgplayer/89/groups" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            { "groupId": 24560, "name": "Unleashed", "abbreviation": "UNL", "categoryId": 89 }
                          ]
                        }
                        """.trimIndent()
                    )
                    "/tcgplayer/89/24560/prices" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            { "productId": 685522, "lowPrice": 449.99, "midPrice": 642.85, "highPrice": 1500.0, "marketPrice": 654.19, "subTypeName": "Foil" },
                            { "productId": 685592, "lowPrice": 0.05, "midPrice": 0.25, "highPrice": 1.0, "marketPrice": 0.18, "subTypeName": "Normal" }
                          ]
                        }
                        """.trimIndent()
                    )
                    "/tcgplayer/89/24560/products" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            {
                              "productId": 685522,
                              "name": "Vi Signature",
                              "url": "https://www.tcgplayer.com/product/685522",
                              "extendedData": [{ "name": "Number", "value": "229*/219" }]
                            },
                            {
                              "productId": 685592,
                              "name": "Bewitching Spirit",
                              "url": "https://www.tcgplayer.com/product/685592",
                              "extendedData": [{ "name": "Number", "value": "121/219" }]
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val sets = listOf(CardSetEntity("s1", "UNL", "Unleashed", 280, "24560", null, null))
        val cards = listOf(
            CardEntity("c1", "unl-229*-219", "685522", "UNL", "Unleashed", 229, "Vi", "Vi", "Rare", "Legend", null, "Fury", "", null, null, null, null, null, "", null, "portrait", false, false, true, null),
            CardEntity("c2", "unl-121-219", null, "UNL", "Unleashed", 121, "Bewitching Spirit", "Bewitching Spirit", "Common", "Unit", null, "Chaos", "", 3, 2, null, null, null, "", null, "portrait", false, false, false, null)
        )

        val priceSource = TcgcsvPriceDataSource(http, baseUrl = server.url("").toString().trimEnd('/'))
        val prices = priceSource.fetchPrices(sets, cards)

        assertEquals(2, prices.size)
        val viPrice = prices.first { it.cardId == "c1" }
        assertEquals("FOIL", viPrice.printing)
        assertEquals(654.19, viPrice.marketPrice!!, 0.001)
        assertEquals("https://www.tcgplayer.com/product/685522", viPrice.listingUrl)

        val spiritPrice = prices.first { it.cardId == "c2" }
        assertEquals("NORMAL", spiritPrice.printing)
        assertEquals(0.18, spiritPrice.marketPrice!!, 0.001)
        assertEquals("https://www.tcgplayer.com/product/685592", spiritPrice.listingUrl)
    }

    @Test
    fun `MarketplaceLinks builds explicit Riftbound TCGplayer search URL when no product ID exists`() {
        val card = CardEntity(
            "c-ven", "ven-001-300", null, "VEN", "Vendetta", 1,
            "Sample Champion", "Sample Champion", "Rare", "Champion", null,
            "Chaos", "", 4, 4, 1, null, null, "", null, "portrait",
            false, false, false, null
        ).toDomain()

        val url = MarketplaceLinks.tcgplayerUrl(card, emptyList())
        assertTrue(url.contains("productLineName=riftbound-league-of-legends-trading-card-game"))
        assertTrue(url.contains("view=grid"))
        assertTrue(url.contains("q=Sample+Champion"))
    }

    @Test
    fun `HybridCatalogDataSource merges TCGCSV exclusive bundles and RAD while filtering sealed boxes`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/tcgplayer/89/groups" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            { "groupId": 24560, "name": "Unleashed", "abbreviation": "UNL", "categoryId": 89 },
                            { "groupId": 24943, "name": "Riftbound x K/DA: Couture Collection", "abbreviation": "RXK/DA", "categoryId": 89, "publishedOn": "2026-11-11T00:00:00" }
                          ]
                        }
                        """.trimIndent()
                    )
                    "/tcgplayer/89/24943/products" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            {
                              "productId": 732650,
                              "name": "Couture Collection Box",
                              "cleanName": "Couture Collection Box",
                              "imageUrl": "https://tcgplayer-cdn.tcgplayer.com/product/732650_200w.jpg",
                              "extendedData": []
                            },
                            {
                              "productId": 732651,
                              "name": "Ahri, Nine-Tailed Fox",
                              "cleanName": "Ahri Nine Tailed Fox",
                              "imageUrl": "https://tcgplayer-cdn.tcgplayer.com/product/732651_200w.jpg",
                              "extendedData": [
                                { "name": "Rarity", "value": "Showcase" },
                                { "name": "Number", "value": "001*/005" },
                                { "name": "Description", "value": "Give it -1 Might.<br>Use once." },
                                { "name": "Card Type", "value": "Legend" },
                                { "name": "Domain", "value": "Calm;Mind" }
                              ]
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val fakePrimary = object : CatalogDataSource {
            override suspend fun fetchSets() = listOf(
                CardSetEntity("s1", "UNL", "Unleashed", 280, "24560", null, null)
            )
            override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = listOf(
                CardEntity("c1", "unl-121-219", "685592", "UNL", "Unleashed", 121, "Bewitching Spirit", "Bewitching Spirit", "Common", "Unit", null, "Chaos", "", 3, 2, null, null, null, "", null, "portrait", false, false, false, null)
            )
        }

        val hybrid = HybridCatalogDataSource(
            primary = fakePrimary,
            http = http,
            tcgcsvBaseUrl = server.url("").toString().trimEnd('/')
        )
        val payload = hybrid.fetchCatalog()

        assertEquals(2, payload.sets.size)
        assertTrue(payload.sets.any { it.setId == "RXK/DA" && it.cardCount == 1 })
        assertEquals(2, payload.cards.size)

        val ahri = payload.cards.first { it.tcgplayerId == "732651" }
        assertEquals("https://tcgplayer-cdn.tcgplayer.com/product/732651_in_1000x1000.jpg", ahri.imageUrl)
        assertFalse(ahri.isSignature)
        assertTrue(ahri.isOvernumbered)
        assertEquals("Calm|Mind", ahri.domainsCsv)
        assertEquals("Give it -1 Might.\nUse once.", ahri.rulesPlain)
        assertFalse(payload.cards.any { it.tcgplayerId == "732650" })
    }

    @Test
    fun `HybridCatalogDataSource performs per-card merge on known sets and enriches missing tcgplayerIds`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/tcgplayer/89/groups" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            { "groupId": 24560, "name": "Unleashed", "abbreviation": "UNL", "categoryId": 89 },
                            { "groupId": 24999, "name": "Vendetta", "abbreviation": "VEN", "categoryId": 89 }
                          ]
                        }
                        """.trimIndent()
                    )
                    "/tcgplayer/89/24560/products" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            {
                              "productId": 685592,
                              "name": "Bewitching Spirit",
                              "cleanName": "Bewitching Spirit",
                              "imageUrl": "https://tcgplayer-cdn.tcgplayer.com/product/685592_200w.jpg",
                              "extendedData": [{ "name": "Number", "value": "121/219" }, { "name": "Rarity", "value": "Common" }, { "name": "Card Type", "value": "Unit" }]
                            },
                            {
                              "productId": 799999,
                              "name": "Unleashed Promo (Signature)",
                              "cleanName": "Unleashed Promo Signature",
                              "imageUrl": "https://tcgplayer-cdn.tcgplayer.com/product/799999_200w.jpg",
                              "extendedData": [{ "name": "Number", "value": "250*/219" }, { "name": "Rarity", "value": "Signature" }, { "name": "Card Type", "value": "Unit" }]
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    "/tcgplayer/89/24999/products" -> MockResponse().setBody(
                        """
                        {
                          "success": true,
                          "results": [
                            {
                              "productId": 888001,
                              "name": "Venom Strike",
                              "cleanName": "Venom Strike",
                              "imageUrl": "https://tcgplayer-cdn.tcgplayer.com/product/888001_200w.jpg",
                              "extendedData": [{ "name": "Number", "value": "001/180" }, { "name": "Rarity", "value": "Rare" }, { "name": "Card Type", "value": "Spell" }]
                            }
                          ]
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val fakePrimary = object : CatalogDataSource {
            override suspend fun fetchSets() = listOf(
                CardSetEntity("s1", "UNL", "Unleashed", 280, "24560", null, null),
                CardSetEntity("s2", "VEN", "Vendetta", 180, null, null, null)
            )
            override suspend fun fetchAllCards(onProgress: ((Int, Int) -> Unit)?) = listOf(
                CardEntity("c1", "unl-121-219", "685592", "UNL", "Unleashed", 121, "Bewitching Spirit", "Bewitching Spirit", "Common", "Unit", null, "Chaos", "", 3, 2, null, null, null, "", null, "portrait", false, false, false, null),
                CardEntity("c2", "ven-001-180", null, "VEN", "Vendetta", 1, "Venom Strike", "Venom Strike", "Rare", "Spell", null, "Chaos", "", 2, null, null, null, null, "", null, "portrait", false, false, false, null)
            )
        }

        val hybrid = HybridCatalogDataSource(
            primary = fakePrimary,
            http = http,
            tcgcsvBaseUrl = server.url("").toString().trimEnd('/')
        )
        val payload = hybrid.fetchCatalog()

        // Existing UNL + VEN + extra missing UNL Promo = 3 cards total without duplicating Bewitching Spirit
        assertEquals(3, payload.cards.size)
        val enrichedVen = payload.cards.first { it.id == "c2" }
        assertEquals("888001", enrichedVen.tcgplayerId)
        val extraPromo = payload.cards.first { it.tcgplayerId == "799999" }
        assertTrue(extraPromo.isSignature)
        val venSet = payload.sets.first { it.setId == "VEN" }
        assertEquals("24999", venSet.tcgplayerGroupId)
    }
}
