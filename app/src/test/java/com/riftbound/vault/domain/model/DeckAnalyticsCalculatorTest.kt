package com.riftbound.vault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckAnalyticsCalculatorTest {

    private fun fakeCard(
        id: String,
        name: String,
        setId: String = "OGN",
        cardType: String = "Unit",
        supertype: String? = null,
        domains: List<String> = listOf("Fury"),
        energy: Int? = 2,
        quantity: Int = 1,
        marketUsd: Double? = 5.0
    ): CardWithCollection {
        val card = RiftCard(
            id = id,
            riftboundId = id,
            tcgplayerId = null,
            setId = setId,
            setLabel = setId,
            collectorNumber = 1,
            name = name,
            cleanName = name,
            rarity = "Rare",
            cardType = cardType,
            supertype = supertype,
            domains = domains,
            tags = emptyList(),
            energy = energy,
            might = 3,
            power = null,
            rulesPlain = null,
            flavorText = null,
            imageUrl = "https://example.com/$id.png",
            artist = null,
            orientation = "portrait",
            isAlternateArt = false,
            isOvernumbered = false,
            isSignature = false,
            updatedOn = null
        )
        val copies = if (quantity > 0) {
            listOf(
                OwnedCopy(
                    cardId = id,
                    printing = CardPrinting.NORMAL,
                    condition = CardCondition.NM,
                    language = CardLanguage.FR,
                    quantity = quantity,
                    purchasePrice = null,
                    updatedAt = 0L
                )
            )
        } else {
            emptyList()
        }
        val prices = marketUsd?.let {
            listOf(
                ResalePrice(
                    cardId = id,
                    source = "TCGCSV_TCGPLAYER",
                    printing = CardPrinting.NORMAL,
                    currency = "USD",
                    lowPrice = it,
                    midPrice = it,
                    marketPrice = it,
                    highPrice = it,
                    directLowPrice = null,
                    listingUrl = null,
                    fetchedAt = 1L
                )
            )
        } ?: emptyList()

        return CardWithCollection(
            card = card,
            ownedCopies = copies,
            prices = prices,
            displayCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
    }

    @Test
    fun `computeDeckAnalytics aggregates energy curve, domains, types, and guidelines`() {
        val cards = listOf(
            fakeCard("l1", "Vi Legend", cardType = "Legend", domains = listOf("Fury", "Chaos"), energy = null),
            fakeCard("c1", "Vi Champion", cardType = "Unit", supertype = "Champion", domains = listOf("Fury"), energy = 3),
            fakeCard("u1", "Brawler", cardType = "Unit", domains = listOf("Fury"), energy = 0),
            fakeCard("s1", "Mega Blast", cardType = "Spell", domains = listOf("Chaos"), energy = 9),
            fakeCard("r1", "Fury Rune", cardType = "Rune", domains = listOf("Fury"), energy = 0),
            fakeCard("b1", "Piltover Plaza", cardType = "Battlefield", domains = emptyList(), energy = null)
        )

        val analytics = DeckAnalyticsCalculator.computeDeckAnalytics(cards, ownedUniqueCount = 3)

        // Energy curve excludes Rune, Legend, Battlefield -> counts 0 (1), 3 (1), 7+ (1 for energy=9)
        assertEquals(8, analytics.energyCurve.size)
        assertEquals(1, analytics.energyCurve[0].count)
        assertEquals(1, analytics.energyCurve[3].count)
        assertEquals(1, analytics.energyCurve[7].count)
        assertNotNull(analytics.averageEnergy)
        assertEquals(4.0, analytics.averageEnergy!!, 0.001)

        // Guidelines
        assertEquals(1, analytics.guidelines.legendCount)
        assertEquals(1, analytics.guidelines.championCount)
        assertEquals(3, analytics.guidelines.mainDeckCount)
        assertEquals(1, analytics.guidelines.runeCount)
        assertEquals(1, analytics.guidelines.battlefieldCount)

        // Dominant domains
        assertEquals(listOf("Fury", "Chaos"), analytics.dominantDomains)
        assertEquals(0.5f, analytics.completionRatio, 0.001f)
    }

    @Test
    fun `computeDeckAnalytics handles empty deck safely`() {
        val analytics = DeckAnalyticsCalculator.computeDeckAnalytics(emptyList(), ownedUniqueCount = 0)
        assertNull(analytics.averageEnergy)
        assertEquals(0f, analytics.completionRatio, 0.001f)
        assertTrue(analytics.domainCounts.isEmpty())
    }

    @Test
    fun `computeCollectionAnalytics breaks down value by set, domain, and top 5 cards`() {
        val cards = listOf(
            fakeCard("a", "Cheap", setId = "OGN", domains = listOf("Calm"), quantity = 2, marketUsd = 2.0), // total 4
            fakeCard("b", "Mid", setId = "SFD", domains = listOf("Fury", "Chaos"), quantity = 1, marketUsd = 20.0), // 10 each
            fakeCard("c", "Chase", setId = "OGN", domains = listOf("Fury"), quantity = 1, marketUsd = 80.0),
            fakeCard("d", "Unowned", setId = "VEN", domains = listOf("Mind"), quantity = 0, marketUsd = 500.0)
        )

        val result = DeckAnalyticsCalculator.computeCollectionAnalytics(cards, topLimit = 2)

        assertEquals(2, result.topValuableCards.size)
        assertEquals("Chase", result.topValuableCards[0].card.name)
        assertEquals("Mid", result.topValuableCards[1].card.name)

        // Set breakdown: OGN = 84.0, SFD = 20.0 (VEN excluded because qty=0)
        assertEquals(2, result.valueBySet.size)
        assertEquals("OGN", result.valueBySet[0].label)
        assertEquals(84.0, result.valueBySet[0].value, 0.001)

        // Domain breakdown: Fury = 80 + 10 = 90, Chaos = 10, Calm = 4
        assertEquals("Fury", result.valueByDomain[0].label)
        assertEquals(90.0, result.valueByDomain[0].value, 0.001)
    }
}
