package com.riftbound.vault.domain.model

data class RiftSet(
    val id: String,
    val setId: String,
    val name: String,
    val cardCount: Int,
    val tcgplayerGroupId: String?,
    val cardmarketIds: List<String>,
    val publishedOn: String?
)

data class RiftCard(
    val id: String,
    val riftboundId: String,
    val tcgplayerId: String?,
    val setId: String,
    val setLabel: String,
    val collectorNumber: Int,
    val name: String,
    val cleanName: String,
    val rarity: String,
    val cardType: String,
    val supertype: String?,
    val domains: List<String>,
    val tags: List<String>,
    val energy: Int?,
    val might: Int?,
    val power: Int?,
    val rulesPlain: String?,
    val flavorText: String?,
    val imageUrl: String,
    val artist: String?,
    val orientation: String,
    val isAlternateArt: Boolean,
    val isOvernumbered: Boolean,
    val isSignature: Boolean,
    val updatedOn: String?
) {
    val displayNumber: String = "$setId-${collectorNumber.toString().padStart(3, '0')}"

    val isLandscape: Boolean
        get() = orientation.equals("landscape", ignoreCase = true)

    val defaultPrinting: CardPrinting
        get() = if (isSignature || isOvernumbered) CardPrinting.FOIL else CardPrinting.NORMAL

    val baseCardName: String by lazy(LazyThreadSafetyMode.NONE) {
        normalizeCardBaseName(cleanName.ifBlank { name })
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val TRAILING_VARIANT_SUFFIXES_REGEX = Regex(
            pattern = "(?:\\s*(?:\\((?:alternate art|overnumbered|signature|showcase|metal)\\)|\\b(?:alternate art|overnumbered|signature|showcase|metal)\\b))+$",
            option = RegexOption.IGNORE_CASE
        )

        fun normalizeCardBaseName(raw: String): String {
            val normalized = raw
                .take(200)
                .trim()
                .replace("-", " ")
                .replace(WHITESPACE_REGEX, " ")
            return TRAILING_VARIANT_SUFFIXES_REGEX.replace(normalized, "").trim().lowercase()
        }
    }
}

data class OwnedCopy(
    val cardId: String,
    val printing: CardPrinting,
    val condition: CardCondition,
    val language: CardLanguage,
    val quantity: Int,
    val purchasePrice: Double?,
    val updatedAt: Long,
    val purchaseCurrency: String = "EUR"
)

data class ResalePrice(
    val cardId: String,
    val source: String,
    val printing: CardPrinting,
    val currency: String,
    val lowPrice: Double?,
    val midPrice: Double?,
    val marketPrice: Double?,
    val highPrice: Double?,
    val directLowPrice: Double?,
    val listingUrl: String?,
    val fetchedAt: Long,
    val lowestWithShipping: Double? = null,
    val listingsCount: Int? = null,
    val lastSalePrice: Double? = null,
    val lastSaleDate: String? = null
) {
    val referencePrice: Double?
        get() = marketPrice ?: midPrice ?: lowPrice ?: lowestWithShipping
}

data class CardMarketValuation(
    val unitPriceInDisplayCurrency: Double?,
    val totalValueInDisplayCurrency: Double?,
    val isConvertedFromUsd: Boolean,
    val matchedPrinting: CardPrinting?,
    val priceSourceLabel: String?
)

data class CardWithCollection(
    val card: RiftCard,
    val ownedCopies: List<OwnedCopy>,
    val prices: List<ResalePrice>,
    val displayCurrency: CurrencyPreference,
    val eurPerUsdRate: Double
) {
    val totalQuantity: Int = ownedCopies.sumOf { it.quantity }

    val hasFoil: Boolean = ownedCopies.any { it.printing == CardPrinting.FOIL && it.quantity > 0 }

    val primaryOwnedValuation: CardMarketValuation by lazy(LazyThreadSafetyMode.NONE) {
        PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = ownedCopies,
            prices = prices,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
    }

    val catalogUnitPrice: CardMarketValuation by lazy(LazyThreadSafetyMode.NONE) {
        PriceValuationCalculator.evaluateUnitPrice(
            card = card,
            printing = card.defaultPrinting,
            prices = prices,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate
        )
    }
}

data class CollectionSummary(
    val totalCopies: Int = 0,
    val uniqueCards: Int = 0,
    val estimatedTotalValue: Double = 0.0,
    val totalInvestedValue: Double = 0.0,
    val trackedMarketValue: Double = 0.0,
    val trackedCopiesCount: Int = 0,
    val trackedHasConvertedPrices: Boolean = false,
    val pricedUniqueCards: Int = 0,
    val displayCurrency: CurrencyPreference = CurrencyPreference.EUR,
    val hasConvertedPrices: Boolean = false,
    val lastPriceSyncAt: Long? = null
) {
    val trackedProfitLoss: Double
        get() = trackedMarketValue - totalInvestedValue

    val trackedRoiPercent: Double?
        get() = if (totalInvestedValue > 0.0) {
            ((trackedMarketValue - totalInvestedValue) / totalInvestedValue) * 100.0
        } else {
            null
        }
}

sealed class DeckAddResult {
    data object Added : DeckAddResult()
    data object AlreadyInDeck : DeckAddResult()
    data object SameNameAlreadyInDeck : DeckAddResult()
    data object CannotEditGeneralDeck : DeckAddResult()
    data object DeckNotFound : DeckAddResult()
}

data class RiftDeck(
    val id: String,
    val name: String,
    val description: String,
    val isGeneral: Boolean,
    val uniqueByCardName: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class DeckWithStats(
    val deck: RiftDeck,
    val cards: List<CardWithCollection>,
    val totalCardsCount: Int,
    val ownedUniqueCount: Int,
    val estimatedTotalValue: Double,
    val missingEstimatedCost: Double,
    val displayCurrency: CurrencyPreference,
    val hasConvertedPrices: Boolean
)

/**
 * Lightweight projection for [CardDetailScreen] so observing deck membership never recomputes
 * valuations for the entire catalog.
 */
data class DeckMembershipForCard(
    val deck: RiftDeck,
    val totalCardsCount: Int,
    val containsExactCard: Boolean,
    val containsSameBaseName: Boolean
)
