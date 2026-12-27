package com.riftbound.vault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardScanMatcherTest {

    @Test
    fun `matches normalized card name`() {
        val card = card(id = "c1", name = "Kai'Sa")
        val result = CardScanMatcher.match("  KAI SA\n", listOf(card, card(id = "c2", name = "Garen")))

        assertEquals("c1", (result as CardScanMatchResult.Matched).card.id)
    }

    @Test
    fun `matches unique display number`() {
        val card = card(id = "c1", name = "Garen", collectorNumber = 1)
        val other = card(id = "c2", name = "Lux", collectorNumber = 2, riftboundId = "ogn-002-298")
        val result = CardScanMatcher.match("OGN-001", listOf(card, other))

        assertEquals("c1", (result as CardScanMatchResult.Matched).card.id)
    }

    @Test
    fun `complete identifier resolves variants`() {
        val normal = card(id = "c1", name = "Garen")
        val alternate = card(
            id = "c2",
            name = "Garen (Alternate Art)",
            cleanName = "Garen",
            riftboundId = "ogn-001a-298",
            alternate = true
        )
        val result = CardScanMatcher.match("Garen OGN-001-298", listOf(normal, alternate))

        assertEquals("c1", (result as CardScanMatchResult.Matched).card.id)
    }

    @Test
    fun `variant name and display number resolve exact card`() {
        val exact = card(
            id = "exact",
            name = "Fury Rune (R01c)",
            cleanName = "Fury Rune",
            setId = "GRFT",
            riftboundId = "grft-001-123"
        )
        val other = card(
            id = "other",
            name = "Fury Rune",
            collectorNumber = 7,
            riftboundId = "ogn-007-123"
        )
        val result = CardScanMatcher.match("Fury Rune (R01c)\nGRFT-001", listOf(exact, other))

        assertEquals("exact", (result as CardScanMatchResult.Matched).card.id)
    }

    @Test
    fun `variant name alone resolves exact variant`() {
        val exact = card(
            id = "exact",
            name = "Fury Rune (R01c)",
            cleanName = "Fury Rune",
            setId = "GRFT",
            riftboundId = "grft-001-123"
        )
        val other = card(
            id = "other",
            name = "Fury Rune",
            collectorNumber = 7,
            riftboundId = "ogn-007-123"
        )
        val result = CardScanMatcher.match("Fury Rune (R01c)", listOf(exact, other))

        assertEquals("exact", (result as CardScanMatchResult.Matched).card.id)
    }

    @Test
    fun `shared base name returns candidates`() {
        val normal = card(id = "c1", name = "Garen")
        val alternate = card(
            id = "c2",
            name = "Garen (Alternate Art)",
            cleanName = "Garen",
            riftboundId = "ogn-001a-298",
            alternate = true
        )
        val result = CardScanMatcher.match("Garen", listOf(normal, alternate))

        val candidates = (result as CardScanMatchResult.Ambiguous).candidates
        assertEquals(listOf("c1", "c2"), candidates.map { it.id })
    }

    @Test
    fun `unrelated text returns not found`() {
        val result = CardScanMatcher.match("règle de jeu sans carte", listOf(card(id = "c1", name = "Garen")))

        assertTrue(result is CardScanMatchResult.NotFound)
    }

    @Test
    fun `blank OCR text returns empty`() {
        val result = CardScanMatcher.match("  \n ", listOf(card(id = "c1", name = "Garen")))

        assertTrue(result is CardScanMatchResult.Empty)
    }

    private fun card(
        id: String,
        name: String,
        cleanName: String = name,
        collectorNumber: Int = 1,
        setId: String = "OGN",
        riftboundId: String = "ogn-001-298",
        alternate: Boolean = false
    ) = RiftCard(
        id = id,
        riftboundId = riftboundId,
        tcgplayerId = null,
        setId = setId,
        setLabel = "Origins",
        collectorNumber = collectorNumber,
        name = name,
        cleanName = cleanName,
        rarity = "Rare",
        cardType = "Champion",
        supertype = null,
        domains = listOf("Order"),
        tags = emptyList(),
        energy = 5,
        might = 5,
        power = 1,
        rulesPlain = null,
        flavorText = null,
        imageUrl = "",
        artist = null,
        orientation = "portrait",
        isAlternateArt = alternate,
        isOvernumbered = false,
        isSignature = false,
        updatedOn = null
    )
}
