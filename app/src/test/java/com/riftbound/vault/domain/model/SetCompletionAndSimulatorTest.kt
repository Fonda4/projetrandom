package com.riftbound.vault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SetCompletionAndSimulatorTest {

    private fun makeCard(
        id: String,
        setId: String,
        num: Int,
        name: String,
        cleanName: String = name,
        cardType: String = "Unit",
        energy: Int? = 2,
        qty: Int = 0,
        priceUsd: Double? = 5.0,
        isAlt: Boolean = false
    ): CardWithCollection {
        val card = RiftCard(
            id = id,
            riftboundId = "${setId.lowercase()}-$num",
            tcgplayerId = null,
            setId = setId,
            setLabel = setId,
            collectorNumber = num,
            name = name,
            cleanName = cleanName,
            rarity = "Rare",
            cardType = cardType,
            supertype = null,
            domains = listOf("Fury"),
            tags = emptyList(),
            energy = energy,
            might = 3,
            power = 1,
            rulesPlain = null,
            flavorText = null,
            imageUrl = "",
            artist = null,
            orientation = "portrait",
            isAlternateArt = isAlt,
            isOvernumbered = false,
            isSignature = false,
            updatedOn = null
        )
        val owned = if (qty > 0) {
            listOf(OwnedCopy(id, CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, qty, 3.0, 1L, "USD"))
        } else {
            emptyList()
        }
        val prices = priceUsd?.let {
            listOf(ResalePrice(id, "TCGCSV", CardPrinting.NORMAL, "USD", it * 0.8, it * 0.9, it, it * 1.2, null, null, 10L))
        } ?: emptyList()

        return CardWithCollection(card, owned, prices, CurrencyPreference.USD, 0.92)
    }

    @Test
    fun `SetCompletionCalculator distinguishes Standard, Master Set, and Playset 3x modes`() {
        val base1 = makeCard("c1", "OGN", 1, "Ahri", cleanName = "Ahri", qty = 2, priceUsd = 10.0)
        val alt1 = makeCard("c2", "OGN", 1, "Ahri (Alternate Art)", cleanName = "Ahri Alternate Art", qty = 0, priceUsd = 40.0, isAlt = true)
        val base2 = makeCard("c3", "OGN", 2, "Garen", cleanName = "Garen", qty = 4, priceUsd = 5.0)
        val setsMap = mapOf("OGN" to RiftSet("s1", "OGN", "Origins", 2, null, emptyList(), null))
        val cards = listOf(base1, alt1, base2)

        // Standard: 2 slots (Ahri + Garen) -> both owned -> 2/2 (100%)
        val standard = SetCompletionCalculator.compute(cards, setsMap, SetCompletionMode.STANDARD)
        assertEquals(2, standard.overallOwned)
        assertEquals(2, standard.overallTotal)
        assertEquals(100, standard.overallPercent)
        assertEquals(0.0, standard.totalMissingValue, 0.001)

        // Master Set: 3 distinct variants -> 2 owned (base1 + base2), missing alt1 ($40)
        val master = SetCompletionCalculator.compute(cards, setsMap, SetCompletionMode.MASTER)
        assertEquals(2, master.overallOwned)
        assertEquals(3, master.overallTotal)
        assertEquals(40.0, master.totalMissingValue, 0.001)

        // Playset 3x: 2 slots * 3 = 6 target copies. Ahri has 2 (capped 2/3, missing 1 * $10 = $10), Garen has 4 (capped 3/3). Total = 5/6
        val playset = SetCompletionCalculator.compute(cards, setsMap, SetCompletionMode.PLAYSET_3X)
        assertEquals(5, playset.overallOwned)
        assertEquals(6, playset.overallTotal)
        assertEquals(10.0, playset.totalMissingValue, 0.001)
    }

    @Test
    fun `OpeningHandSimulator computes exact hypergeometric odds and preserves deck size on mulligan`() {
        val cheapUnit = DeckCardEntry(makeCard("u1", "OGN", 1, "Tiny Unit", cardType = "Unit", energy = 1), quantity = 10, zone = DeckZone.MAIN)
        val priceySpell = DeckCardEntry(makeCard("s1", "OGN", 2, "Big Spell", cardType = "Spell", energy = 6), quantity = 30, zone = DeckZone.MAIN)
        val rune = DeckCardEntry(makeCard("r1", "OGN", 3, "Fury Rune", cardType = "Rune", energy = 0), quantity = 12, zone = DeckZone.RUNES)
        val entries = listOf(cheapUnit, priceySpell, rune)

        val hand = OpeningHandSimulator.drawOpeningHand(entries, handSize = 4, random = Random(42))
        assertEquals(40, hand.librarySize) // Excludes RUNES
        assertEquals(4, hand.drawnCards.size)
        assertEquals(36, hand.remainingLibrary.size)

        // With 10 hits in 40 cards drawing 4, P(X >= 1) = 1 - C(30,4)/C(40,4) ≈ 69.98%
        val turnTwoOdds = hand.categoryOdds.first { it.label.contains("Tour 1") }
        assertEquals(10, turnTwoOdds.copiesInLibrary)
        assertEquals(69.98, turnTwoOdds.atLeastOnePercent, 0.2)

        // Guaranteed draw when hits > N - n
        assertEquals(1.0, OpeningHandSimulator.probabilityAtLeastK(40, 38, 4, 1), 0.0001)

        // Mulligan replaces 2 cards cleanly keeping total deck + hand invariant (4 + 36 = 40)
        val afterMulligan = OpeningHandSimulator.applyMulligan(hand, replaceIndices = setOf(0, 2), random = Random(99))
        assertEquals(4, afterMulligan.drawnCards.size)
        assertEquals(36, afterMulligan.remainingLibrary.size)
        assertNotNull(afterMulligan.mulliganedIndices)
    }

    @Test
    fun `CardFilterEngine filters Might, Power, Keywords, Artist, Flavor and SURPLUS_3X`() {
        val c1 = makeCard("f1", "OGN", 1, "Vi", cardType = "Unit", energy = 3, qty = 4).let {
            it.copy(
                card = it.card.copy(
                    might = 5,
                    power = 2,
                    artist = "Kudos Productions",
                    flavorText = "Piltover Enforcer lore",
                    rulesPlain = "Shield 1. Assault."
                )
            )
        }
        val c2 = makeCard("f2", "OGN", 2, "Teemo", cardType = "Unit", energy = 1, qty = 2).let {
            it.copy(
                card = it.card.copy(
                    might = 1,
                    power = 0,
                    artist = "Other Artist",
                    rulesPlain = "Hidden"
                )
            )
        }
        val list = listOf(c1, c2)

        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState().togglePower(2), false).map { it.card.id })
        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState().withMightBounds(4, null), false).map { it.card.id })
        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState().toggleKeyword("Assault"), false).map { it.card.id })
        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState(searchQuery = "Kudos"), false).map { it.card.id })
        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState(searchQuery = "Enforcer lore"), false).map { it.card.id })
        assertEquals(listOf("f1"), CardFilterEngine.apply(list, CatalogFilterState(ownershipFilter = OwnershipFilter.SURPLUS_3X), true).map { it.card.id })
        assertFalse(list.first().catalogUnitPrice.isIlliquid)
    }
}
