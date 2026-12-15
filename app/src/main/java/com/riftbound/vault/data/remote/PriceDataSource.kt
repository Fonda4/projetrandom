package com.riftbound.vault.data.remote

import com.riftbound.vault.data.local.ProxyConfigValidator
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.domain.model.CardPrinting
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl

interface PriceDataSource {
    val sourceId: String
    suspend fun fetchPrices(
        sets: List<CardSetEntity>,
        cards: List<CardEntity>,
        targetSetIds: Set<String>? = null
    ): List<CardPriceEntity>
}

/**
 * Pulls live daily TCGplayer market & low prices from tcgcsv.com (Category 89 = Riftbound).
 * Free and requires zero API key. Matches primarily by tcgplayerId and falls back to
 * (set abbreviation + collector number) when a card's tcgplayer_id is not yet populated.
 */
class TcgcsvPriceDataSource(
    private val http: HttpClientHelper,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val json: Json = RiftcodexCatalogDataSource.defaultJson
) : PriceDataSource {

    override val sourceId: String = SOURCE_ID

    override suspend fun fetchPrices(
        sets: List<CardSetEntity>,
        cards: List<CardEntity>,
        targetSetIds: Set<String>?
    ): List<CardPriceEntity> = coroutineScope {
        if (cards.isEmpty()) return@coroutineScope emptyList()

        val groups = http.getJson<TcgcsvGroupsResponse>(
            "$baseUrl/tcgplayer/$RIFTBOUND_CATEGORY_ID/groups",
            json
        ).results

        val setAbbrToGroupId = HashMap<String, Int>()
        groups.forEach { g ->
            val abbr = g.abbreviation?.trim()?.uppercase()
            if (!abbr.isNullOrEmpty()) {
                setAbbrToGroupId[abbr] = g.groupId
            }
        }
        sets.forEach { set ->
            val gid = set.tcgplayerGroupId?.toIntOrNull()
            if (gid != null) {
                setAbbrToGroupId.putIfAbsent(set.setId.uppercase(), gid)
            }
        }

        val relevantCards = if (targetSetIds.isNullOrEmpty()) {
            cards
        } else {
            val normalizedTargets = targetSetIds.map { it.uppercase() }.toSet()
            cards.filter { it.setId.uppercase() in normalizedTargets }
        }
        if (relevantCards.isEmpty()) return@coroutineScope emptyList()

        val cardsByGroupId = relevantCards.groupBy { setAbbrToGroupId[it.setId.uppercase()] }
        val groupIdsToFetch = cardsByGroupId.keys.filterNotNull()

        val cardsByTcgplayerId = relevantCards
            .mapNotNull { c -> c.tcgplayerId?.takeIf { it.isNotBlank() }?.let { it to c } }
            .toMap()

        // Secondary index: (setId, numberToken) -> candidate list for sets missing tcgplayer_id
        val cardsBySetAndNumber = HashMap<Pair<String, String>, MutableList<CardEntity>>()
        relevantCards.forEach { card ->
            extractCollectorNumberToken(card.riftboundId)?.let { token ->
                cardsBySetAndNumber.getOrPut(card.setId.uppercase() to token) { ArrayList() }.add(card)
            }
        }

        val groupIdToSetAbbr = setAbbrToGroupId.entries.associate { (abbr, gid) -> gid to abbr }
        val fetchedAt = System.currentTimeMillis()
        val results = ArrayList<CardPriceEntity>(relevantCards.size)

        for (batch in groupIdsToFetch.chunked(3)) {
            val batchEntities = batch.map { groupId ->
                async {
                    val pricesUrl = "$baseUrl/tcgplayer/$RIFTBOUND_CATEGORY_ID/$groupId/prices"
                    val productsUrl = "$baseUrl/tcgplayer/$RIFTBOUND_CATEGORY_ID/$groupId/products"
                    val groupCards = cardsByGroupId[groupId].orEmpty()
                    val needsProductFallback = groupCards.any { it.tcgplayerId.isNullOrBlank() }

                    val pricesDeferred = async {
                        http.getJson<TcgcsvPricesResponse>(pricesUrl, json).results
                    }
                    val productsDeferred = if (needsProductFallback) {
                        async<List<TcgcsvProductDto>> {
                            suspendRunCatching {
                                http.getJson<TcgcsvProductsResponse>(productsUrl, json).results
                            }.getOrDefault(emptyList())
                        }
                    } else {
                        null
                    }

                    val priceDtos = pricesDeferred.await()
                    val productDtos = productsDeferred?.await().orEmpty()

                    val productUrlById = HashMap<Long, String>(productDtos.size)
                    val cardByProductIdFallback = HashMap<Long, CardEntity>()
                    val setAbbr = groupIdToSetAbbr[groupId]

                    for (product in productDtos) {
                        MarketplaceLinks.sanitizeExternalUrl(product.url)?.let { safe ->
                            productUrlById[product.productId] = safe
                        }
                        if (cardsByTcgplayerId[product.productId.toString()] == null && setAbbr != null) {
                            val numberValue = product.extendedData
                                .firstOrNull { it.name.equals("Number", ignoreCase = true) }
                                ?.value
                            val token = extractNumberTokenFromExtendedData(numberValue)
                            if (token != null) {
                                val candidates = cardsBySetAndNumber[setAbbr to token]
                                if (!candidates.isNullOrEmpty()) {
                                    pickBestFallbackCandidate(product, candidates)?.let { matched ->
                                        cardByProductIdFallback[product.productId] = matched
                                    }
                                }
                            }
                        }
                    }

                    priceDtos.mapNotNull { dto ->
                        val pidStr = dto.productId.toString()
                        val card = cardsByTcgplayerId[pidStr] ?: cardByProductIdFallback[dto.productId]
                            ?: return@mapNotNull null

                        val printing = if (dto.subTypeName.equals("Foil", ignoreCase = true)) {
                            CardPrinting.FOIL
                        } else {
                            CardPrinting.NORMAL
                        }

                        val fallbackUrl = if (dto.productId > 0L) {
                            "https://www.tcgplayer.com/product/$pidStr"
                        } else {
                            null
                        }

                        CardPriceEntity(
                            cardId = card.id,
                            source = SOURCE_ID,
                            printing = printing.name,
                            tcgplayerProductId = pidStr,
                            currency = "USD",
                            lowPrice = sanitizePrice(dto.lowPrice),
                            midPrice = sanitizePrice(dto.midPrice),
                            marketPrice = sanitizePrice(dto.marketPrice),
                            highPrice = sanitizePrice(dto.highPrice),
                            directLowPrice = sanitizePrice(dto.directLowPrice),
                            listingUrl = productUrlById[dto.productId] ?: fallbackUrl,
                            fetchedAt = fetchedAt
                        )
                    }
                }
            }.awaitAll()

            batchEntities.forEach { results.addAll(it) }
        }

        results
    }

    private fun pickBestFallbackCandidate(
        product: TcgcsvProductDto,
        candidates: List<CardEntity>
    ): CardEntity? {
        if (candidates.size == 1) return candidates.first()
        val prodName = product.name.trim()
        val prodClean = product.cleanName.trim()
        val prodSig = prodName.contains("Signature", ignoreCase = true)
        val prodAlt = prodName.contains("Alternate Art", ignoreCase = true)
        val prodOver = prodName.contains("Overnumbered", ignoreCase = true)

        return candidates.firstOrNull {
            it.name.equals(prodName, ignoreCase = true)
        } ?: candidates.firstOrNull {
            prodClean.isNotEmpty() && it.cleanName.equals(prodClean, ignoreCase = true) &&
                it.isSignature == prodSig &&
                it.isAlternateArt == prodAlt &&
                it.isOvernumbered == prodOver
        } ?: candidates.firstOrNull {
            it.isSignature == prodSig &&
                it.isAlternateArt == prodAlt &&
                it.isOvernumbered == prodOver
        } ?: candidates.firstOrNull()
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://tcgcsv.com"
        const val RIFTBOUND_CATEGORY_ID = 89
        const val SOURCE_ID = "TCGCSV_TCGPLAYER"

        internal fun sanitizePrice(value: Double?): Double? =
            value?.takeIf { it.isFinite() && it in 0.0..1_000_000.0 }

        /**
         * Extracts "229*" from "unl-229*-219" or "121" from "unl-121-219".
         */
        fun extractCollectorNumberToken(riftboundId: String): String? {
            val parts = riftboundId.trim().split("-")
            if (parts.size < 2) return null
            return parts[1].trimStart('0').ifEmpty { "0" }
        }

        /**
         * Extracts "229*" from TCGCSV Number extended data (e.g. "229* / 219" or "121/219").
         */
        fun extractNumberTokenFromExtendedData(value: String?): String? {
            if (value.isNullOrBlank()) return null
            val left = value.substringBefore("/").trim()
            return left.trimStart('0').ifEmpty { "0" }
        }
    }
}

/**
 * Optional adapter for a user-hosted backend proxy returning native Cardmarket EUR prices
 * (for example backed by JustTCG or TCGGO with server-side caching).
 */
class CustomProxyPriceDataSource(
    private val http: HttpClientHelper,
    private val proxyBaseUrl: String,
    private val apiKey: String,
    private val json: Json = RiftcodexCatalogDataSource.defaultJson,
    private val allowCleartextForTesting: Boolean = false
) : PriceDataSource {

    override val sourceId: String = SOURCE_ID

    override suspend fun fetchPrices(
        sets: List<CardSetEntity>,
        cards: List<CardEntity>,
        targetSetIds: Set<String>?
    ): List<CardPriceEntity> {
        val validatedBase = ProxyConfigValidator.validateBaseUrl(proxyBaseUrl, allowCleartextForTesting)
        if (validatedBase.isEmpty()) return emptyList()

        val validatedKey = ProxyConfigValidator.validateApiKey(apiKey)
        val headers = if (validatedKey.isNotEmpty()) {
            mapOf("x-api-key" to validatedKey)
        } else {
            emptyMap()
        }

        val urlBuilder = validatedBase.toHttpUrl().newBuilder()
            .addPathSegment("prices")
        val setList = targetSetIds
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.joinToString(",")
        if (!setList.isNullOrEmpty()) {
            urlBuilder.addQueryParameter("sets", setList)
        }

        val raw = http.getString(urlBuilder.build().toString(), headers = headers)
        return CustomProxyPriceMapper.parsePayload(
            rawJson = raw,
            cards = cards,
            sourceId = SOURCE_ID,
            json = json
        )
    }

    companion object {
        const val SOURCE_ID = "CUSTOM_PROXY_EUR"
    }
}

object CustomProxyPriceMapper {
    const val CDP_SNAPSHOT_SOURCE_ID = "CDP_SNAPSHOT"
    private val SUPPORTED_CURRENCIES = setOf("USD", "EUR")

    fun parsePayload(
        rawJson: String,
        cards: List<CardEntity>,
        sourceId: String,
        json: Json = RiftcodexCatalogDataSource.defaultJson,
        fetchedAt: Long = System.currentTimeMillis()
    ): List<CardPriceEntity> {
        val decoded = json.decodeFromString<CustomProxyPricesResponse>(rawJson)
        val byCardId = cards.associateBy { it.id }
        val byRiftboundId = cards.associateBy { it.riftboundId.trim().uppercase() }
        val byTcgId = cards.mapNotNull { c -> c.tcgplayerId?.takeIf { it.isNotBlank() }?.let { it to c } }.toMap()

        return decoded.prices.mapNotNull { item ->
            val currency = item.currency.trim().uppercase()
            if (currency !in SUPPORTED_CURRENCIES) return@mapNotNull null

            val card = item.cardId?.let { byCardId[it] }
                ?: item.riftboundId?.trim()?.uppercase()?.let { byRiftboundId[it] }
                ?: item.tcgplayerId?.trim()?.let { byTcgId[it] }
                ?: return@mapNotNull null

            val printing = CardPrinting.fromString(item.printing)
            val lowPrice = TcgcsvPriceDataSource.sanitizePrice(item.lowPrice)
            val midPrice = TcgcsvPriceDataSource.sanitizePrice(item.trendPrice)
            val marketPrice = TcgcsvPriceDataSource.sanitizePrice(item.marketPrice) ?: midPrice
            val lowestWithShipping = TcgcsvPriceDataSource.sanitizePrice(item.lowestWithShipping)
            val lastSalePrice = TcgcsvPriceDataSource.sanitizePrice(item.lastSalePrice)
            val listingsCount = item.listingsCount?.takeIf { it in 0..1_000_000 }
            val safeListingUrl = MarketplaceLinks.sanitizeExternalUrl(item.listingUrl)

            CardPriceEntity(
                cardId = card.id,
                source = sourceId,
                printing = printing.name,
                tcgplayerProductId = card.tcgplayerId ?: item.tcgplayerId?.trim(),
                currency = currency,
                lowPrice = lowPrice,
                midPrice = midPrice,
                marketPrice = marketPrice,
                highPrice = null,
                directLowPrice = null,
                lowestWithShipping = lowestWithShipping,
                listingsCount = listingsCount,
                lastSalePrice = lastSalePrice,
                lastSaleDate = item.lastSaleDate?.take(32),
                listingUrl = safeListingUrl,
                fetchedAt = fetchedAt
            )
        }
    }
}
