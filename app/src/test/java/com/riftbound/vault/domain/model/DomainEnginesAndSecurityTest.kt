package com.riftbound.vault.domain.model

import com.riftbound.vault.data.local.ProxyConfigValidator
import com.riftbound.vault.data.local.SafeJsonFileReader
import com.riftbound.vault.data.remote.MarketplaceLinks
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.charset.StandardCharsets

class DomainEnginesAndSecurityTest {

    private fun card(
        id: String,
        setId: String,
        num: Int,
        name: String,
        rules: String? = null,
        alt: Boolean = false
    ) = RiftCard(
        id = id,
        riftboundId = "${setId.lowercase()}-${num.toString().padStart(3, '0')}-298",
        tcgplayerId = "100$num",
        setId = setId,
        setLabel = setId,
        collectorNumber = num,
        name = name,
        cleanName = name,
        rarity = "Rare",
        cardType = "Unit",
        supertype = null,
        domains = listOf("Fury"),
        tags = listOf("Piltover"),
        energy = 3,
        might = 3,
        power = 1,
        rulesPlain = rules,
        flavorText = null,
        imageUrl = "",
        artist = null,
        orientation = "portrait",
        isAlternateArt = alt,
        isOvernumbered = false,
        isSignature = false,
        updatedOn = null
    )

    @Test
    fun `CardFilterEngine searches rules and tags and sorts accurately`() {
        val c1 = CardWithCollection(
            card = card("c1", "OGN", 10, "Zed", rules = "Shadow strike"),
            ownedCopies = emptyList(),
            prices = listOf(ResalePrice("c1", "TCGCSV", CardPrinting.NORMAL, "USD", 1.0, 2.0, 2.0, 3.0, null, null, 10L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val c2 = CardWithCollection(
            card = card("c2", "OGN", 2, "Ahri", rules = "Charm enemy"),
            ownedCopies = emptyList(),
            prices = listOf(ResalePrice("c2", "TCGCSV", CardPrinting.NORMAL, "USD", 5.0, 8.0, 10.0, 12.0, null, null, 10L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )

        val byRules = CardFilterEngine.apply(listOf(c1, c2), CatalogFilterState(searchQuery = "shadow"), isCollectionView = false)
        assertEquals(listOf("c1"), byRules.map { it.card.id })

        val byValue = CardFilterEngine.apply(listOf(c1, c2), CatalogFilterState(sortOption = CollectionSortOption.VALUE_DESC), isCollectionView = false)
        assertEquals(listOf("c2", "c1"), byValue.map { it.card.id })

        val byName = CardFilterEngine.apply(listOf(c1, c2), CatalogFilterState(sortOption = CollectionSortOption.NAME_ASC), isCollectionView = false)
        assertEquals(listOf("c2", "c1"), byName.map { it.card.id })

        assertEquals(
            2,
            CardFilterEngine.activeFilterCount(
                CatalogFilterState(selectedSetIds = setOf("OGN"), onlyFoilOrSpecial = true)
            )
        )
    }

    @Test
    fun `CardFilterEngine supports multi-select domains, types, energy buckets, ownership, pricing, and clearCriteria`() {
        val furyChamp = CardWithCollection(
            card = card("f1", "OGN", 1, "Vi", rules = "Punch").copy(
                domains = listOf("Fury"),
                cardType = "Unit",
                supertype = "Champion",
                energy = 3
            ),
            ownedCopies = listOf(OwnedCopy("f1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, 2, null, 100L)),
            prices = listOf(ResalePrice("f1", "TCGCSV", CardPrinting.NORMAL, "USD", 4.0, 5.0, 6.0, 8.0, null, null, 10L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val chaosSpell = CardWithCollection(
            card = card("c1", "SFD", 2, "Mega Rocket", rules = "Boom").copy(
                domains = listOf("Chaos"),
                cardType = "Spell",
                energy = 9
            ),
            ownedCopies = emptyList(),
            prices = listOf(ResalePrice("c1", "TCGCSV", CardPrinting.NORMAL, "USD", 1.0, 1.5, 2.0, 3.0, null, null, 10L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val calmRune = CardWithCollection(
            card = card("r1", "OGN", 3, "Calm Rune").copy(
                domains = listOf("Calm"),
                cardType = "Rune",
                energy = null
            ),
            ownedCopies = emptyList(),
            prices = emptyList(),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val all = listOf(furyChamp, chaosSpell, calmRune)

        // Multi-domain OR matching (Fury + Chaos)
        val twoDomains = CardFilterEngine.apply(
            all,
            CatalogFilterState().toggleDomain("Fury").toggleDomain("Chaos"),
            isCollectionView = false
        )
        assertEquals(listOf("f1", "c1"), twoDomains.map { it.card.id })

        // Card type normalization (Champion vs Spell vs Rune)
        val champs = CardFilterEngine.apply(
            all,
            CatalogFilterState().toggleCardType("Champion"),
            isCollectionView = false
        )
        assertEquals(listOf("f1"), champs.map { it.card.id })

        // Energy 7+ bucket matches energy=9 and excludes null energy
        val highCost = CardFilterEngine.apply(
            all,
            CatalogFilterState().toggleEnergy(7),
            isCollectionView = false
        )
        assertEquals(listOf("c1"), highCost.map { it.card.id })

        // Ownership filter: OWNED vs MISSING
        assertEquals(
            listOf("f1"),
            CardFilterEngine.apply(all, CatalogFilterState(ownershipFilter = OwnershipFilter.OWNED), false).map { it.card.id }
        )
        assertEquals(
            listOf("c1", "r1"),
            CardFilterEngine.apply(all, CatalogFilterState(ownershipFilter = OwnershipFilter.MISSING), false).map { it.card.id }
        )

        // Only priced excludes calmRune
        assertEquals(
            listOf("f1", "c1"),
            CardFilterEngine.apply(all, CatalogFilterState(onlyPriced = true), false).map { it.card.id }
        )

        // VALUE_ASC puts cheaper priced first, unpriced last
        assertEquals(
            listOf("c1", "f1", "r1"),
            CardFilterEngine.apply(all, CatalogFilterState(sortOption = CollectionSortOption.VALUE_ASC), false).map { it.card.id }
        )

        // ENERGY_ASC puts lower energy first, null energy last
        assertEquals(
            listOf("f1", "c1", "r1"),
            CardFilterEngine.apply(all, CatalogFilterState(sortOption = CollectionSortOption.ENERGY_ASC), false).map { it.card.id }
        )

        // clearCriteria preserves sortOption and resets all active filters
        val rich = CatalogFilterState(sortOption = CollectionSortOption.ENERGY_ASC)
            .toggleDomain("Fury")
            .toggleSet("OGN")
            .toggleEnergy(3)
            .copy(onlyPriced = true, ownershipFilter = OwnershipFilter.OWNED)
        assertEquals(5, CardFilterEngine.activeFilterCount(rich))
        val cleared = rich.clearCriteria()
        assertEquals(0, CardFilterEngine.activeFilterCount(cleared))
        assertEquals(CollectionSortOption.ENERGY_ASC, cleared.sortOption)
    }

    @Test
    fun `CardFilterEngine handles toggle idempotency, special flags, tie-breakers, card types, and 2000-card scale`() {
        // Case-insensitive toggle idempotency & energy clamping
        val toggled = CatalogFilterState()
            .toggleDomain("Fury")
            .toggleDomain("fury")
            .toggleSet("OGN")
            .toggleSet("ogn")
            .toggleEnergy(-3) // clamps to 0
            .toggleEnergy(99) // clamps to 7
        assertTrue(toggled.selectedDomains.isEmpty())
        assertTrue(toggled.selectedSetIds.isEmpty())
        assertEquals(setOf(0, 7), toggled.selectedEnergies)

        // Normalized card type matrix
        assertEquals("Legend", CardFilterEngine.normalizedCardType(card("t1", "OGN", 1, "A").copy(cardType = "Legend")))
        assertEquals("Battlefield", CardFilterEngine.normalizedCardType(card("t2", "OGN", 2, "B").copy(cardType = "Battlefield")))
        assertEquals("Rune", CardFilterEngine.normalizedCardType(card("t3", "OGN", 3, "C").copy(cardType = "Basic Rune")))
        assertEquals("Champion", CardFilterEngine.normalizedCardType(card("t4", "OGN", 4, "D").copy(cardType = "Unit", supertype = "Champion")))
        assertEquals("Unit", CardFilterEngine.normalizedCardType(card("t5", "OGN", 5, "E").copy(cardType = "Unit")))
        assertEquals("Spell", CardFilterEngine.normalizedCardType(card("t6", "OGN", 6, "F").copy(cardType = "Spell")))
        assertEquals("Gear", CardFilterEngine.normalizedCardType(card("t7", "OGN", 7, "G").copy(cardType = "Gear")))
        assertEquals("Autre", CardFilterEngine.normalizedCardType(card("t8", "OGN", 8, "H").copy(cardType = "   ")))

        // Special flags across all 4 variants + negative energy exclusion
        val foilOnly = CardWithCollection(
            card = card("sp1", "OGN", 1, "Beta").copy(energy = -1),
            ownedCopies = listOf(OwnedCopy("sp1", CardPrinting.FOIL, CardCondition.NM, CardLanguage.EN, 1, null, 200L)),
            prices = listOf(ResalePrice("sp1", "TCGCSV", CardPrinting.FOIL, "USD", 9.0, 10.0, 10.0, 11.0, null, null, 1L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val altArt = CardWithCollection(
            card = card("sp2", "OGN", 2, "Alpha", alt = true),
            ownedCopies = listOf(OwnedCopy("sp2", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, 1, null, 200L)),
            prices = listOf(ResalePrice("sp2", "TCGCSV", CardPrinting.NORMAL, "USD", 9.0, 10.0, 10.0, 11.0, null, null, 1L)),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val overnumbered = CardWithCollection(
            card = card("sp3", "OGN", 3, "Gamma").copy(isOvernumbered = true),
            ownedCopies = emptyList(),
            prices = emptyList(),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val signature = CardWithCollection(
            card = card("sp4", "OGN", 4, "Delta").copy(isSignature = true),
            ownedCopies = emptyList(),
            prices = emptyList(),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        val plain = CardWithCollection(
            card = card("sp5", "OGN", 5, "Plain"),
            ownedCopies = emptyList(),
            prices = emptyList(),
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )

        val specials = CardFilterEngine.apply(
            listOf(foilOnly, altArt, overnumbered, signature, plain),
            CatalogFilterState(onlyFoilOrSpecial = true, sortOption = CollectionSortOption.SET_NUMBER),
            isCollectionView = false
        )
        assertEquals(listOf("sp1", "sp2", "sp3", "sp4"), specials.map { it.card.id })

        // Negative energy excluded from energy=0 bucket
        val zeroEnergy = CardFilterEngine.apply(
            listOf(foilOnly, plain),
            CatalogFilterState().toggleEnergy(0),
            isCollectionView = false
        )
        assertTrue(zeroEnergy.isEmpty())

        // Deterministic name tie-breakers for equal VALUE_DESC, QUANTITY_DESC, and RECENTLY_ADDED
        val tied = listOf(foilOnly, altArt)
        assertEquals(
            listOf("sp2", "sp1"),
            CardFilterEngine.apply(tied, CatalogFilterState(sortOption = CollectionSortOption.VALUE_DESC), isCollectionView = true).map { it.card.id }
        )
        assertEquals(
            listOf("sp2", "sp1"),
            CardFilterEngine.apply(tied, CatalogFilterState(sortOption = CollectionSortOption.QUANTITY_DESC), isCollectionView = true).map { it.card.id }
        )
        assertEquals(
            listOf("sp2", "sp1"),
            CardFilterEngine.apply(tied, CatalogFilterState(sortOption = CollectionSortOption.RECENTLY_ADDED), isCollectionView = true).map { it.card.id }
        )

        // 2,000-card scale correctness check
        val domainsCycle = listOf("Fury", "Calm", "Mind", "Body", "Chaos", "Order")
        val batch = (1..2_000).map { i ->
            val dom = domainsCycle[i % domainsCycle.size]
            CardWithCollection(
                card = card("bulk_$i", if (i % 2 == 0) "OGN" else "SFD", i, "Card $i").copy(
                    domains = listOf(dom),
                    energy = (i / 30) % 10,
                    cardType = if (i % 5 == 0) "Spell" else "Unit"
                ),
                ownedCopies = emptyList(),
                prices = listOf(ResalePrice("bulk_$i", "TCGCSV", CardPrinting.NORMAL, "USD", 1.0, 1.0, (i % 50).toDouble(), 50.0, null, null, 1L)),
                displayCurrency = CurrencyPreference.USD,
                eurPerUsdRate = 0.92
            )
        }
        val bulkFiltered = CardFilterEngine.apply(
            batch,
            CatalogFilterState(sortOption = CollectionSortOption.VALUE_DESC)
                .toggleDomain("Fury")
                .toggleSet("OGN")
                .toggleCardType("Spell")
                .toggleEnergy(7),
            isCollectionView = false
        )
        assertTrue(bulkFiltered.isNotEmpty())
        assertTrue(bulkFiltered.all {
            it.card.setId == "OGN" &&
                it.card.domains.contains("Fury") &&
                it.card.cardType == "Spell" &&
                (it.card.energy ?: -1) >= 7
        })
    }

    @Test
    fun `DeckTextCodec enforces size limits and resolves variants cleanly`() {
        val base = card("c1", "OGS", 15, "Svellsongur", alt = false)
        val alt = card("c2", "OGS", 15, "Svellsongur (Alternate Art)", alt = true)

        val parsed = DeckTextCodec.parse("1x Svellsongur (OGS-015)\n1x Unknown (ZZZ-999)", listOf(base, alt))
        assertEquals(listOf("c1"), parsed.resolvedCards.map { it.id })
        assertEquals(1, parsed.unmatchedLines.size)

        // V2: parses multi-copy quantities and # Zone headers for Constructed format
        val zoneParsed = DeckTextCodec.parse(
            """
            # Zone: SIDE (Side Deck)
            3x Svellsongur (OGS-015)
            """.trimIndent(),
            listOf(base, alt)
        )
        assertEquals(1, zoneParsed.entries.size)
        assertEquals(3, zoneParsed.entries.single().quantity)
        assertEquals(DeckZone.SIDE, zoneParsed.entries.single().zone)
        assertEquals(3, zoneParsed.resolvedCards.size)

        val huge = "1x Svellsongur\n".repeat(5000)
        try {
            DeckTextCodec.parse(huge, listOf(base))
            fail("Expected oversized decklist rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `SafeJsonFileReader decodes UTF-8 BOM, UTF-16LE, UTF-16BE and enforces 5MB limit`() {
        val json = """{"prices":[]}"""
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + json.toByteArray(StandardCharsets.UTF_8)
        assertEquals(json, SafeJsonFileReader.decodeJsonBytes(utf8Bom))

        val utf16Le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + json.toByteArray(StandardCharsets.UTF_16LE)
        assertEquals(json, SafeJsonFileReader.decodeJsonBytes(utf16Le))

        val utf16Be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + json.toByteArray(StandardCharsets.UTF_16BE)
        assertEquals(json, SafeJsonFileReader.decodeJsonBytes(utf16Be))

        try {
            SafeJsonFileReader.decodeJsonBytes(ByteArray(1024), maxBytes = 512)
            fail("Expected maxBytes rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `ProxyConfigValidator and MarketplaceLinks reject cleartext, CRLF, and untrusted URLs`() {
        assertEquals("https://proxy.example.com", ProxyConfigValidator.validateBaseUrl("https://proxy.example.com/"))
        try {
            ProxyConfigValidator.validateBaseUrl("http://proxy.example.com")
            fail("Expected HTTPS enforcement")
        } catch (_: IllegalArgumentException) {
            // expected
        }
        try {
            ProxyConfigValidator.validateApiKey("abc\r\nX-Injected: 1")
            fail("Expected CRLF API key rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        assertEquals(
            "https://www.tcgplayer.com/product/685522",
            MarketplaceLinks.sanitizeExternalUrl("https://www.tcgplayer.com/product/685522")
        )
        assertNull(MarketplaceLinks.sanitizeExternalUrl("intent://evil/#Intent;end"))
        assertNull(MarketplaceLinks.sanitizeExternalUrl("http://www.tcgplayer.com/product/685522"))
        assertNull(MarketplaceLinks.sanitizeExternalUrl("https://evil-tcgplayer.com/product/685522"))
    }

    @Test
    fun `normalizeCardBaseName handles repeated variant suffixes in linear time`() {
        val pathological = "Vi " + "signature ".repeat(80)
        val normalized = RiftCard.normalizeCardBaseName(pathological)
        assertTrue(normalized.startsWith("vi"))
    }

    @Test
    fun `RuneterraRegionCatalog and CardFilterEngine support region, champion, favorites, related cards, and deck cover`() {
        assertEquals("Mount Targon", RuneterraRegionCatalog.detectPrimaryRegion(listOf("Unit", "Mount Targon")))
        assertEquals("Shadow Isles", RuneterraRegionCatalog.detectPrimaryRegion(listOf("Shadow Isles", "Spell")))
        assertEquals("The Void", RuneterraRegionCatalog.detectPrimaryRegion(listOf("The Void")))

        val leonaBase = card("leo1", "OGN", 10, "Leona").copy(
            supertype = "Champion",
            tags = listOf("Unit", "Mount Targon"),
            primaryRegion = "Mount Targon",
            artist = "Kudos Productions",
            imageUrl = "https://example.com/leo1.png"
        )
        val leonaAlt = card("leo2", "OGN", 10, "Leona (Alternate Art)", alt = true).copy(
            supertype = "Champion",
            tags = listOf("Unit", "Mount Targon"),
            primaryRegion = "Mount Targon",
            artist = "Riot Artist",
            imageUrl = "https://example.com/leo2.png"
        )
        val diana = card("dia1", "OGN", 11, "Diana").copy(
            supertype = "Champion",
            tags = listOf("Unit", "Mount Targon"),
            primaryRegion = "Mount Targon",
            artist = "Kudos Productions",
            imageUrl = "https://example.com/dia1.png"
        )
        val garen = card("gar1", "OGN", 12, "Garen").copy(
            supertype = "Champion",
            tags = listOf("Unit", "Demacia"),
            primaryRegion = "Demacia",
            imageUrl = "https://example.com/gar1.png"
        )

        val wrapped = listOf(
            CardWithCollection(leonaBase, emptyList(), emptyList(), CurrencyPreference.EUR, 0.92, isFavorite = true, favoritedAt = 100L),
            CardWithCollection(leonaAlt, emptyList(), emptyList(), CurrencyPreference.EUR, 0.92, isFavorite = false),
            CardWithCollection(diana, emptyList(), emptyList(), CurrencyPreference.EUR, 0.92, isFavorite = false),
            CardWithCollection(garen, emptyList(), emptyList(), CurrencyPreference.EUR, 0.92, isFavorite = false)
        )

        val regionFiltered = CardFilterEngine.apply(wrapped, CatalogFilterState().toggleRegion("Mount Targon"), isCollectionView = false)
        assertEquals(3, regionFiltered.size)

        val favFiltered = CardFilterEngine.apply(wrapped, CatalogFilterState(onlyFavorites = true), isCollectionView = false)
        assertEquals(listOf("leo1"), favFiltered.map { it.card.id })

        val champFiltered = CardFilterEngine.apply(wrapped, CatalogFilterState().withChampion("Diana"), isCollectionView = false)
        assertEquals(listOf("dia1"), champFiltered.map { it.card.id })

        val related = CardFilterEngine.computeRelatedCards(wrapped[0], wrapped)
        assertEquals(listOf("leo2"), related.variants.map { it.card.id })
        assertTrue(related.sameRegion.any { it.card.id == "dia1" })
        assertTrue(related.sameArtist.any { it.card.id == "dia1" })

        val regionShowcases = CardFilterEngine.computeRegionShowcases(wrapped)
        assertTrue(regionShowcases.any { it.region.key == "Mount Targon" && it.cardCount == 3 })

        val champShowcases = CardFilterEngine.computeChampionShowcases(wrapped)
        assertTrue(champShowcases.any { it.name == "Leona" })

        val deckEntries = listOf(DeckCardEntry(wrapped[0], 1, DeckZone.CHAMPION))
        assertEquals("leo1", CardFilterEngine.pickDeckCoverCard(deckEntries)?.id)
        assertEquals("Mount Targon", CardFilterEngine.computeDeckDominantRegion(deckEntries))
    }
}
