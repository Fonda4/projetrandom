package com.riftbound.vault.data.local

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.data.local.entity.PortfolioSnapshotEntity
import com.riftbound.vault.data.local.entity.PriceHistoryEntity
import com.riftbound.vault.data.local.entity.WatchlistAlertEntity
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.PortfolioSnapshotPoint
import com.riftbound.vault.domain.model.PriceHistoryPoint
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftDeck
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.WatchlistAlert
import com.riftbound.vault.domain.model.WatchlistDirection

private fun splitPipeTokens(csv: String): List<String> {
    if (csv.isEmpty()) return emptyList()
    val out = ArrayList<String>(4)
    var start = 0
    while (start <= csv.length) {
        val bar = csv.indexOf('|', start)
        val end = if (bar == -1) csv.length else bar
        val token = csv.substring(start, end).trim()
        if (token.isNotEmpty()) out.add(token)
        if (bar == -1) break
        start = bar + 1
    }
    return out
}

fun CardSetEntity.toDomain(): RiftSet = RiftSet(
    id = id,
    setId = setId,
    name = name,
    cardCount = cardCount,
    tcgplayerGroupId = tcgplayerGroupId,
    cardmarketIds = cardmarketIdsCsv
        ?.split(",")
        ?.mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        ?: emptyList(),
    publishedOn = publishedOn
)

fun CardEntity.toDomain(): RiftCard = RiftCard(
    id = id,
    riftboundId = riftboundId,
    tcgplayerId = tcgplayerId,
    setId = setId,
    setLabel = setLabel,
    collectorNumber = collectorNumber,
    name = name,
    cleanName = cleanName,
    rarity = rarity,
    cardType = cardType,
    supertype = supertype,
    domains = splitPipeTokens(domainsCsv),
    tags = splitPipeTokens(tagsCsv),
    energy = energy,
    might = might,
    power = power,
    rulesPlain = rulesPlain,
    flavorText = flavorText,
    imageUrl = imageUrl,
    artist = artist,
    orientation = orientation,
    isAlternateArt = isAlternateArt,
    isOvernumbered = isOvernumbered,
    isSignature = isSignature,
    updatedOn = updatedOn,
    primaryRegion = primaryRegion
)

fun OwnedCardEntity.toDomain(): OwnedCopy = OwnedCopy(
    cardId = cardId,
    printing = CardPrinting.fromString(printing),
    condition = CardCondition.fromCode(condition),
    language = CardLanguage.fromCode(language),
    quantity = quantity,
    purchasePrice = purchasePrice,
    updatedAt = updatedAt,
    purchaseCurrency = purchaseCurrency,
    acquiredAt = acquiredAt
)

fun OwnedCopy.toEntity(): OwnedCardEntity = OwnedCardEntity(
    cardId = cardId,
    printing = printing.name,
    condition = condition.code,
    language = language.code,
    quantity = quantity,
    purchasePrice = purchasePrice,
    updatedAt = updatedAt,
    purchaseCurrency = purchaseCurrency,
    acquiredAt = acquiredAt
)

fun CardPriceEntity.toDomain(): ResalePrice = ResalePrice(
    cardId = cardId,
    source = source,
    printing = CardPrinting.fromString(printing),
    currency = currency,
    lowPrice = lowPrice,
    midPrice = midPrice,
    marketPrice = marketPrice,
    highPrice = highPrice,
    directLowPrice = directLowPrice,
    lowestWithShipping = lowestWithShipping,
    listingsCount = listingsCount,
    lastSalePrice = lastSalePrice,
    lastSaleDate = lastSaleDate,
    listingUrl = listingUrl,
    fetchedAt = fetchedAt
)

fun DeckEntity.toDomain(): RiftDeck = RiftDeck(
    id = id,
    name = name,
    description = description,
    isGeneral = isGeneral,
    uniqueByCardName = uniqueByCardName,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deckFormat = DeckFormat.fromId(deckFormat)
)

fun PriceHistoryEntity.toDomain(): PriceHistoryPoint = PriceHistoryPoint(
    cardId = cardId,
    printing = CardPrinting.fromString(printing),
    dayEpoch = dayEpoch,
    currency = currency,
    marketPrice = marketPrice,
    lowPrice = lowPrice
)

fun PortfolioSnapshotEntity.toDomain(): PortfolioSnapshotPoint = PortfolioSnapshotPoint(
    dayEpoch = dayEpoch,
    currency = currency,
    estimatedTotalValue = estimatedTotalValue,
    totalInvestedValue = totalInvestedValue,
    totalCopies = totalCopies
)

fun WatchlistAlertEntity.toDomain(): WatchlistAlert = WatchlistAlert(
    cardId = cardId,
    printing = CardPrinting.fromString(printing),
    targetPrice = targetPrice,
    currency = currency,
    direction = WatchlistDirection.fromId(direction),
    enabled = enabled,
    lastTriggeredAt = lastTriggeredAt
)
