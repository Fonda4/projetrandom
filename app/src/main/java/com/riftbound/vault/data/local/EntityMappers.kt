package com.riftbound.vault.data.local

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftDeck
import com.riftbound.vault.domain.model.RiftSet

fun CardSetEntity.toDomain(): RiftSet = RiftSet(
    id = id,
    setId = setId,
    name = name,
    cardCount = cardCount,
    tcgplayerGroupId = tcgplayerGroupId,
    cardmarketIds = cardmarketIdsCsv
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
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
    domains = domainsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
    tags = tagsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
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
    updatedOn = updatedOn
)

fun OwnedCardEntity.toDomain(): OwnedCopy = OwnedCopy(
    cardId = cardId,
    printing = CardPrinting.fromString(printing),
    condition = CardCondition.fromCode(condition),
    language = CardLanguage.fromCode(language),
    quantity = quantity,
    purchasePrice = purchasePrice,
    updatedAt = updatedAt,
    purchaseCurrency = purchaseCurrency
)

fun OwnedCopy.toEntity(): OwnedCardEntity = OwnedCardEntity(
    cardId = cardId,
    printing = printing.name,
    condition = condition.code,
    language = language.code,
    quantity = quantity,
    purchasePrice = purchasePrice,
    updatedAt = updatedAt,
    purchaseCurrency = purchaseCurrency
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
    updatedAt = updatedAt
)
