package com.riftbound.vault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceValuationCalculatorTest {

    private fun sampleCard(isSignature: Boolean = false) = RiftCard(
        id = "card-1",
        riftboundId = "unl-229-219",
        tcgplayerId = "685522",
        setId = "UNL",
        setLabel = "Unleashed",
        collectorNumber = 229,
        name = "Vi - Piltover Enforcer",
        cleanName = "Vi Piltover Enforcer",
        rarity = "Rare",
        cardType = "Legend",
        supertype = null,
        domains = listOf("Fury", "Order"),
        tags = listOf("Vi"),
        energy = null,
        might = null,
        power = null,
        rulesPlain = null,
        flavorText = null,
        imageUrl = "https://cmsassets.rgpub.io/example.png",
        artist = null,
        orientation = "portrait",
        isAlternateArt = false,
        isOvernumbered = false,
        isSignature = isSignature,
        updatedOn = null
    )

    @Test
    fun `evaluateOwnedCard sums multiple variants and converts USD to EUR`() {
        val card = sampleCard()
        val owned = listOf(
            OwnedCopy("card-1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, quantity = 2, purchasePrice = 5.0, updatedAt = 1L),
            OwnedCopy("card-1", CardPrinting.FOIL, CardCondition.NM, CardLanguage.EN, quantity = 1, purchasePrice = 20.0, updatedAt = 2L)
        )
        val prices = listOf(
            ResalePrice("card-1", "TCGCSV", CardPrinting.NORMAL, "USD", 8.0, 9.5, 10.0, 15.0, null, null, 1L),
            ResalePrice("card-1", "TCGCSV", CardPrinting.FOIL, "USD", 25.0, 28.0, 30.0, 40.0, null, null, 1L)
        )

        val valuation = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = prices,
            targetCurrency = CurrencyPreference.EUR,
            eurPerUsdRate = 0.90
        )

        // (2 * 10.0 + 1 * 30.0) * 0.90 = 45.0 EUR
        assertEquals(45.0, valuation.totalValueInDisplayCurrency!!, 0.001)
        assertEquals(15.0, valuation.unitPriceInDisplayCurrency!!, 0.001)
        // Check Pricing bases (LOW, LAST_SALE, LANDED_WITH_SHIPPING) and P/L ROI
        val basisLow = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = prices,
            targetCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.90,
            valuationBasis = ValuationBasis.LOW
        )
        // 2 * 8.0 + 1 * 25.0 = 41.0 USD
        assertEquals(41.0, basisLow.totalValueInDisplayCurrency!!, 0.001)

        val roi = PriceValuationCalculator.evaluateCopyProfitLoss(
            card = card,
            copy = owned[0], // bought 2x at 5.0 EUR each (purchaseCurrency="EUR"), worth 10.0 USD * 0.9 = 9.0 EUR each
            prices = prices,
            targetCurrency = CurrencyPreference.EUR,
            eurPerUsdRate = 0.90
        )!!
        // Invested: 2 * 5.0 = 10.0 EUR; Current: 2 * 9.0 = 18.0 EUR; P/L = +8.0 EUR (+80%)
        assertEquals(10.0, roi.investedInDisplayCurrency, 0.001)
        assertEquals(18.0, roi.currentValueInDisplayCurrency, 0.001)
        assertEquals(8.0, roi.profitLoss, 0.001)
        assertEquals(80.0, roi.roiPercent, 0.001)
    }

    @Test
    fun `signature card owned as normal falls back cleanly when only foil price exists`() {
        val card = sampleCard(isSignature = true)
        val owned = listOf(
            OwnedCopy("card-1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, quantity = 1, purchasePrice = null, updatedAt = 1L)
        )
        val prices = listOf(
            ResalePrice("card-1", "TCGCSV", CardPrinting.FOIL, "USD", 449.99, 642.85, 654.19, 1500.0, null, null, 1L)
        )

        val valuation = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = prices,
            targetCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )

        assertEquals(654.19, valuation.totalValueInDisplayCurrency!!, 0.001)
        assertFalse(valuation.isConvertedFromUsd)
        assertEquals(CardPrinting.FOIL, valuation.matchedPrinting)
    }

    @Test
    fun `missing prices return null amounts`() {
        val card = sampleCard()
        val owned = listOf(
            OwnedCopy("card-1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, quantity = 3, purchasePrice = null, updatedAt = 1L)
        )

        val valuation = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = emptyList(),
            targetCurrency = CurrencyPreference.EUR,
            eurPerUsdRate = 0.92
        )

        assertNull(valuation.totalValueInDisplayCurrency)
        assertNull(valuation.unitPriceInDisplayCurrency)
    }

    @Test
    fun `prefers freshest price source and breaks timestamp ties by CDP then PROXY then TCGCSV`() {
        val card = sampleCard()
        val owned = listOf(
            OwnedCopy("card-1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.EN, quantity = 1, purchasePrice = null, updatedAt = 1L)
        )
        val tcgcsv = ResalePrice("card-1", "TCGCSV", CardPrinting.NORMAL, "USD", 5.0, 6.0, 6.5, 9.0, null, null, 1_000L)
        val cdpOlder = ResalePrice(
            cardId = "card-1",
            source = "CDP_SNAPSHOT",
            printing = CardPrinting.NORMAL,
            currency = "USD",
            lowPrice = 7.0,
            midPrice = null,
            marketPrice = 7.5,
            highPrice = null,
            directLowPrice = null,
            listingUrl = null,
            fetchedAt = 900L,
            lowestWithShipping = 8.49,
            listingsCount = 12
        )
        // Newer TCGCSV beats older CDP
        val newestWins = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = listOf(tcgcsv, cdpOlder),
            targetCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        assertEquals(6.5, newestWins.unitPriceInDisplayCurrency!!, 0.001)

        // Newer CDP beats older TCGCSV
        val cdpNewer = cdpOlder.copy(fetchedAt = 2_000L)
        val cdpWinsNewer = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = listOf(tcgcsv, cdpNewer),
            targetCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        assertEquals(7.5, cdpWinsNewer.unitPriceInDisplayCurrency!!, 0.001)

        // Equal timestamp tie: CDP > PROXY > TCGCSV
        val proxySameTs = tcgcsv.copy(source = "PROXY", marketPrice = 9.0, fetchedAt = 1_000L)
        val cdpSameTs = cdpOlder.copy(marketPrice = 8.25, fetchedAt = 1_000L)
        val tieBreak = PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = owned,
            prices = listOf(tcgcsv, proxySameTs, cdpSameTs),
            targetCurrency = CurrencyPreference.USD,
            eurPerUsdRate = 0.92
        )
        assertEquals(8.25, tieBreak.unitPriceInDisplayCurrency!!, 0.001)
    }

    @Test
    fun `falls back to lowestWithShipping when market mid and low are absent`() {
        val price = ResalePrice(
            cardId = "card-1",
            source = "CDP_SNAPSHOT",
            printing = CardPrinting.NORMAL,
            currency = "USD",
            lowPrice = null,
            midPrice = null,
            marketPrice = null,
            highPrice = null,
            directLowPrice = null,
            listingUrl = null,
            fetchedAt = 1_000L,
            lowestWithShipping = 4.95,
            listingsCount = 4
        )
        // Illiquid detection: low listings count (1..3) or high market/low spread (>= 2.5)
        val illiquidSpread = price.copy(listingsCount = 10, marketPrice = 20.0, lowPrice = 5.0)
        assertTrue(illiquidSpread.isIlliquid)
        val liquidCard = price.copy(listingsCount = 12, marketPrice = 10.0, lowPrice = 8.0)
        assertFalse(liquidCard.isIlliquid)
    }
}
