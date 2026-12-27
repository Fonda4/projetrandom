package com.riftbound.vault.domain.model

import java.util.Locale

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
    val updatedOn: String?,
    val primaryRegion: String? = null
) {
    val resolvedRegion: String?
        get() = primaryRegion ?: RuneterraRegionCatalog.detectPrimaryRegion(tags)
    val displayNumber: String = "$setId-${collectorNumber.toString().padStart(3, '0')}"

    val isLandscape: Boolean
        get() = orientation.equals("landscape", ignoreCase = true)

    val defaultPrinting: CardPrinting
        get() = if (isSignature || isOvernumbered) CardPrinting.FOIL else CardPrinting.NORMAL

    val normalizedCardType: String by lazy(LazyThreadSafetyMode.NONE) {
        val type = cardType.trim().lowercase(Locale.ROOT)
        val superLower = supertype?.trim()?.lowercase(Locale.ROOT).orEmpty()
        when {
            type.contains("legend") -> "Legend"
            type.contains("battlefield") -> "Battlefield"
            type.contains("rune") -> "Rune"
            superLower.contains("champion") || type.contains("champion") -> "Champion"
            type.contains("unit") -> "Unit"
            type.contains("spell") -> "Spell"
            type.contains("gear") -> "Gear"
            else -> cardType.trim().ifBlank { "Autre" }
        }
    }

    val baseCardName: String by lazy(LazyThreadSafetyMode.NONE) {
        normalizeCardBaseName(cleanName.ifBlank { name })
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val TRAILING_VARIANT_SUFFIXES_REGEX = Regex(
            pattern = "(?:\\s*(?:\\((?:alternate art|overnumbered|signature|showcase|metal|top 8|champion)\\)|\\b(?:alternate art|overnumbered|signature|showcase|metal)\\b))+$",
            option = RegexOption.IGNORE_CASE
        )

        fun normalizeCardBaseName(raw: String): String {
            val normalized = raw
                .take(200)
                .trim()
                .replace("-", " ")
                .replace(WHITESPACE_REGEX, " ")
            return TRAILING_VARIANT_SUFFIXES_REGEX.replace(normalized, "").trim().lowercase(Locale.ROOT)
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
    val purchaseCurrency: String = "EUR",
    val acquiredAt: Long = 0L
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
        get() = referencePriceFor(ValuationBasis.MARKET)

    fun referencePriceFor(basis: ValuationBasis): Double? = when (basis) {
        ValuationBasis.MARKET -> marketPrice ?: midPrice ?: lowPrice ?: lowestWithShipping
        ValuationBasis.LOW -> lowPrice ?: directLowPrice ?: midPrice ?: marketPrice ?: lowestWithShipping
        ValuationBasis.LAST_SALE -> lastSalePrice ?: marketPrice ?: midPrice ?: lowPrice ?: lowestWithShipping
        ValuationBasis.LANDED_WITH_SHIPPING -> lowestWithShipping ?: lowPrice ?: marketPrice ?: midPrice
    }

    val isIlliquid: Boolean
        get() = (listingsCount != null && listingsCount in 1..3) ||
            (marketPrice != null && lowPrice != null && lowPrice > 0.0 && marketPrice / lowPrice >= 2.5)
}

data class CardMarketValuation(
    val unitPriceInDisplayCurrency: Double?,
    val totalValueInDisplayCurrency: Double?,
    val isConvertedFromUsd: Boolean,
    val matchedPrinting: CardPrinting?,
    val priceSourceLabel: String?,
    val isIlliquid: Boolean = false
)

data class CopyProfitLoss(
    val investedInDisplayCurrency: Double,
    val currentValueInDisplayCurrency: Double,
    val profitLoss: Double,
    val roiPercent: Double,
    val isConverted: Boolean
)

data class CardWithCollection(
    val card: RiftCard,
    val ownedCopies: List<OwnedCopy>,
    val prices: List<ResalePrice>,
    val displayCurrency: CurrencyPreference,
    val eurPerUsdRate: Double,
    val valuationBasis: ValuationBasis = ValuationBasis.MARKET,
    val isFavorite: Boolean = false,
    val favoritedAt: Long? = null,
    val journalNote: String? = null,
    val acquiredAt: Long? = null
) {
    val totalQuantity: Int = ownedCopies.sumOf { it.quantity }

    val hasFoil: Boolean = ownedCopies.any { it.printing == CardPrinting.FOIL && it.quantity > 0 }

    val primaryOwnedValuation: CardMarketValuation by lazy(LazyThreadSafetyMode.NONE) {
        PriceValuationCalculator.evaluateOwnedCard(
            card = card,
            ownedCopies = ownedCopies,
            prices = prices,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate,
            valuationBasis = valuationBasis
        )
    }

    val catalogUnitPrice: CardMarketValuation by lazy(LazyThreadSafetyMode.NONE) {
        PriceValuationCalculator.evaluateUnitPrice(
            card = card,
            printing = card.defaultPrinting,
            prices = prices,
            targetCurrency = displayCurrency,
            eurPerUsdRate = eurPerUsdRate,
            valuationBasis = valuationBasis
        )
    }

    val trackedRoiPercent: Double? by lazy(LazyThreadSafetyMode.NONE) {
        val trackedCopies = ownedCopies.filter { it.quantity > 0 && it.purchasePrice != null && it.purchasePrice > 0.0 }
        if (trackedCopies.isEmpty()) return@lazy null
        var invested = 0.0
        var market = 0.0
        for (copy in trackedCopies) {
            val res = PriceValuationCalculator.evaluateCopyProfitLoss(
                card = card,
                copy = copy,
                prices = prices,
                targetCurrency = displayCurrency,
                eurPerUsdRate = eurPerUsdRate,
                valuationBasis = valuationBasis
            ) ?: continue
            invested += res.investedInDisplayCurrency
            market += res.currentValueInDisplayCurrency
        }
        if (invested > 0.0) ((market - invested) / invested) * 100.0 else null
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
    val illiquidCardsCount: Int = 0,
    val displayCurrency: CurrencyPreference = CurrencyPreference.EUR,
    val valuationBasis: ValuationBasis = ValuationBasis.MARKET,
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
    data object Incremented : DeckAddResult()
    data object AlreadyInDeck : DeckAddResult()
    data object SameNameAlreadyInDeck : DeckAddResult()
    data object CopyLimitReached : DeckAddResult()
    data object CannotEditGeneralDeck : DeckAddResult()
    data object DeckNotFound : DeckAddResult()

    fun toUserMessage(cardName: String, cleanName: String, deckName: String? = null): String {
        val deckSuffix = if (deckName.isNullOrBlank()) "ce deck" else "« $deckName »"
        return when (this) {
            Added -> "« $cardName » ajoutée à $deckSuffix."
            Incremented -> "Quantité de « $cardName » augmentée dans $deckSuffix."
            AlreadyInDeck -> "Impossible : « $cardName » est déjà dans $deckSuffix (mode Singleton)."
            SameNameAlreadyInDeck -> "Impossible : une version de « $cleanName » est déjà dans $deckSuffix."
            CopyLimitReached -> "Impossible : limite de copies atteinte dans $deckSuffix."
            CannotEditGeneralDeck -> "Le Deck Général contient automatiquement toutes les cartes."
            DeckNotFound -> "Deck introuvable."
        }
    }
}

data class RiftDeck(
    val id: String,
    val name: String,
    val description: String,
    val isGeneral: Boolean,
    val uniqueByCardName: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deckFormat: DeckFormat = DeckFormat.SINGLETON
)

data class DeckCardEntry(
    val item: CardWithCollection,
    val quantity: Int = 1,
    val zone: DeckZone = DeckZone.MAIN
)

data class DeckWithStats(
    val deck: RiftDeck,
    val cards: List<CardWithCollection>,
    val totalCardsCount: Int,
    val ownedUniqueCount: Int,
    val estimatedTotalValue: Double,
    val missingEstimatedCost: Double,
    val displayCurrency: CurrencyPreference,
    val hasConvertedPrices: Boolean,
    val entries: List<DeckCardEntry> = emptyList(),
    val ownedNeededUnits: Int = ownedUniqueCount,
    val sharedAcrossOtherDecksCount: Map<String, Int> = emptyMap(),
    val analytics: DeckAnalytics? = null,
    val coverCard: RiftCard? = null,
    val dominantRegion: String? = null
)

data class DeckMembershipForCard(
    val deck: RiftDeck,
    val totalCardsCount: Int,
    val containsExactCard: Boolean,
    val containsSameBaseName: Boolean,
    val exactCardQuantity: Int = if (containsExactCard) 1 else 0
)

data class PriceHistoryPoint(
    val cardId: String,
    val printing: CardPrinting,
    val dayEpoch: Long,
    val currency: String,
    val marketPrice: Double?,
    val lowPrice: Double?
)

data class PortfolioSnapshotPoint(
    val dayEpoch: Long,
    val currency: String,
    val estimatedTotalValue: Double,
    val totalInvestedValue: Double,
    val totalCopies: Int
)

data class WatchlistAlert(
    val cardId: String,
    val printing: CardPrinting,
    val targetPrice: Double,
    val currency: String,
    val direction: WatchlistDirection,
    val enabled: Boolean = true,
    val lastTriggeredAt: Long? = null
)

data class PriceMoverEntry(
    val item: CardWithCollection,
    val previousPriceDisplay: Double,
    val currentPriceDisplay: Double,
    val deltaDisplay: Double,
    val deltaPercent: Double
)

data class RegionShowcaseItem(
    val region: RuneterraRegionInfo,
    val cardCount: Int,
    val representativeCard: RiftCard?
)

data class ChampionShowcaseItem(
    val name: String,
    val cardCount: Int,
    val representativeCard: RiftCard
)

data class RelatedCardsBundle(
    val variants: List<CardWithCollection> = emptyList(),
    val sameChampion: List<CardWithCollection> = emptyList(),
    val sameRegion: List<CardWithCollection> = emptyList(),
    val sameArtist: List<CardWithCollection> = emptyList()
)
