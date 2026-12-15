package com.riftbound.vault.domain.model

object PriceValuationCalculator {

    private val RECENCY_COMPARATOR = compareByDescending<ResalePrice> { it.fetchedAt }
        .thenByDescending { sourcePriority(it.source) }

    fun convertAmount(
        amount: Double,
        fromCurrency: String,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double
    ): Pair<Double, Boolean> {
        if (!amount.isFinite()) return 0.0 to false
        val normalizedFrom = fromCurrency.trim().uppercase()
        return when {
            normalizedFrom == targetCurrency.code -> amount to false
            normalizedFrom == "USD" && targetCurrency == CurrencyPreference.EUR && eurPerUsdRate > 0.0 ->
                (amount * eurPerUsdRate) to true
            normalizedFrom == "EUR" && targetCurrency == CurrencyPreference.USD && eurPerUsdRate > 0.0 ->
                (amount / eurPerUsdRate) to true
            else -> amount to false
        }
    }

    private fun sourcePriority(source: String): Int = when {
        source.contains("CDP", ignoreCase = true) -> 3
        source.contains("PROXY", ignoreCase = true) -> 2
        else -> 1
    }

    fun findBestPriceForPrinting(
        card: RiftCard,
        printing: CardPrinting,
        prices: List<ResalePrice>
    ): ResalePrice? {
        val priced = prices.filter { it.referencePrice != null }
        if (priced.isEmpty()) return null

        // Exact printing match first, otherwise fall back to freshest available printing
        // (e.g. Signature / Overnumbered cards that only exist as Foil in TCGplayer feeds)
        return priced.filter { it.printing == printing }.minWithOrNull(RECENCY_COMPARATOR)
            ?: priced.minWithOrNull(RECENCY_COMPARATOR)
    }

    fun evaluateUnitPrice(
        card: RiftCard,
        printing: CardPrinting,
        prices: List<ResalePrice>,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double
    ): CardMarketValuation {
        val price = findBestPriceForPrinting(card, printing, prices)
        val rawAmount = price?.referencePrice
            ?: return CardMarketValuation(null, null, false, null, null)

        val (converted, wasConverted) = convertAmount(
            amount = rawAmount,
            fromCurrency = price.currency,
            targetCurrency = targetCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
        return CardMarketValuation(
            unitPriceInDisplayCurrency = converted,
            totalValueInDisplayCurrency = converted,
            isConvertedFromUsd = wasConverted,
            matchedPrinting = price.printing,
            priceSourceLabel = price.source
        )
    }

    fun evaluateOwnedCard(
        card: RiftCard,
        ownedCopies: List<OwnedCopy>,
        prices: List<ResalePrice>,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double
    ): CardMarketValuation {
        val activeCopies = ownedCopies.filter { it.quantity > 0 }
        if (activeCopies.isEmpty()) {
            return evaluateUnitPrice(card, card.defaultPrinting, prices, targetCurrency, eurPerUsdRate)
        }

        var total = 0.0
        var totalQtyWithPrice = 0
        var anyConverted = false
        var primaryPrinting: CardPrinting? = null
        var sourceLabel: String? = null

        for (copy in activeCopies) {
            val unitVal = evaluateUnitPrice(
                card = card,
                printing = copy.printing,
                prices = prices,
                targetCurrency = targetCurrency,
                eurPerUsdRate = eurPerUsdRate
            )
            val unitPrice = unitVal.unitPriceInDisplayCurrency
            if (unitPrice != null) {
                total += unitPrice * copy.quantity
                totalQtyWithPrice += copy.quantity
                anyConverted = anyConverted || unitVal.isConvertedFromUsd
                if (primaryPrinting == null) {
                    primaryPrinting = unitVal.matchedPrinting
                    sourceLabel = unitVal.priceSourceLabel
                }
            }
        }

        if (totalQtyWithPrice == 0) {
            return CardMarketValuation(null, null, false, null, null)
        }

        return CardMarketValuation(
            unitPriceInDisplayCurrency = total / totalQtyWithPrice,
            totalValueInDisplayCurrency = total,
            isConvertedFromUsd = anyConverted,
            matchedPrinting = primaryPrinting,
            priceSourceLabel = sourceLabel
        )
    }
}
