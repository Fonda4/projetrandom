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

    private fun isBetterCandidate(candidate: ResalePrice, currentBest: ResalePrice?): Boolean =
        currentBest == null || RECENCY_COMPARATOR.compare(candidate, currentBest) < 0

    fun findBestPriceForPrinting(
        card: RiftCard,
        printing: CardPrinting,
        prices: List<ResalePrice>,
        valuationBasis: ValuationBasis = ValuationBasis.MARKET
    ): ResalePrice? {
        if (prices.isEmpty()) return null
        var bestExact: ResalePrice? = null
        var bestFallback: ResalePrice? = null
        // Exact printing match first, otherwise fall back to freshest available printing
        // (e.g. Signature / Overnumbered cards that only exist as Foil in TCGplayer feeds)
        for (price in prices) {
            if (price.referencePriceFor(valuationBasis) == null) continue
            if (price.printing == printing) {
                if (isBetterCandidate(price, bestExact)) {
                    bestExact = price
                }
            } else if (bestExact == null && isBetterCandidate(price, bestFallback)) {
                bestFallback = price
            }
        }
        return bestExact ?: bestFallback
    }

    fun evaluateUnitPrice(
        card: RiftCard,
        printing: CardPrinting,
        prices: List<ResalePrice>,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double,
        valuationBasis: ValuationBasis = ValuationBasis.MARKET
    ): CardMarketValuation {
        val price = findBestPriceForPrinting(card, printing, prices, valuationBasis)
        val rawAmount = price?.referencePriceFor(valuationBasis)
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
            priceSourceLabel = price.source,
            isIlliquid = price.isIlliquid
        )
    }

    fun evaluateOwnedCard(
        card: RiftCard,
        ownedCopies: List<OwnedCopy>,
        prices: List<ResalePrice>,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double,
        valuationBasis: ValuationBasis = ValuationBasis.MARKET
    ): CardMarketValuation {
        var hasPositiveCopy = false
        var total = 0.0
        var totalQtyWithPrice = 0
        var anyConverted = false
        var anyIlliquid = false
        var primaryPrinting: CardPrinting? = null
        var sourceLabel: String? = null

        for (copy in ownedCopies) {
            if (copy.quantity <= 0) continue
            hasPositiveCopy = true
            val unitVal = evaluateUnitPrice(
                card = card,
                printing = copy.printing,
                prices = prices,
                targetCurrency = targetCurrency,
                eurPerUsdRate = eurPerUsdRate,
                valuationBasis = valuationBasis
            )
            val unitPrice = unitVal.unitPriceInDisplayCurrency
            if (unitPrice != null) {
                total += unitPrice * copy.quantity
                totalQtyWithPrice += copy.quantity
                anyConverted = anyConverted || unitVal.isConvertedFromUsd
                anyIlliquid = anyIlliquid || unitVal.isIlliquid
                if (primaryPrinting == null) {
                    primaryPrinting = unitVal.matchedPrinting
                    sourceLabel = unitVal.priceSourceLabel
                }
            }
        }

        if (!hasPositiveCopy) {
            return evaluateUnitPrice(
                card = card,
                printing = card.defaultPrinting,
                prices = prices,
                targetCurrency = targetCurrency,
                eurPerUsdRate = eurPerUsdRate,
                valuationBasis = valuationBasis
            )
        }

        if (totalQtyWithPrice == 0) {
            return CardMarketValuation(null, null, false, null, null)
        }

        return CardMarketValuation(
            unitPriceInDisplayCurrency = total / totalQtyWithPrice,
            totalValueInDisplayCurrency = total,
            isConvertedFromUsd = anyConverted,
            matchedPrinting = primaryPrinting,
            priceSourceLabel = sourceLabel,
            isIlliquid = anyIlliquid
        )
    }

    fun evaluateCopyProfitLoss(
        card: RiftCard,
        copy: OwnedCopy,
        prices: List<ResalePrice>,
        targetCurrency: CurrencyPreference,
        eurPerUsdRate: Double,
        valuationBasis: ValuationBasis = ValuationBasis.MARKET
    ): CopyProfitLoss? {
        val rawPurchase = copy.purchasePrice
        if (copy.quantity <= 0 || rawPurchase == null || !rawPurchase.isFinite() || rawPurchase <= 0.0) {
            return null
        }
        val unitVal = evaluateUnitPrice(
            card = card,
            printing = copy.printing,
            prices = prices,
            targetCurrency = targetCurrency,
            eurPerUsdRate = eurPerUsdRate,
            valuationBasis = valuationBasis
        )
        val currentUnit = unitVal.unitPriceInDisplayCurrency ?: return null
        val (purchaseUnit, purchaseConverted) = convertAmount(
            amount = rawPurchase,
            fromCurrency = copy.purchaseCurrency,
            targetCurrency = targetCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
        val invested = purchaseUnit * copy.quantity
        if (invested <= 0.0) return null
        val currentValue = currentUnit * copy.quantity
        val profitLoss = currentValue - invested
        val roiPercent = (profitLoss / invested) * 100.0
        return CopyProfitLoss(
            investedInDisplayCurrency = invested,
            currentValueInDisplayCurrency = currentValue,
            profitLoss = profitLoss,
            roiPercent = roiPercent,
            isConverted = unitVal.isConvertedFromUsd || purchaseConverted
        )
    }
}
