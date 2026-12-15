package com.riftbound.vault.data.remote

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

/**
 * Merges the primary Riftcodex catalog (HD official cmsassets.rgpub.io artwork)
 * with newer sets and exclusive bundles published on TCGCSV (such as RAD, SGN,
 * RWB, T12025, RXK/DA, GRFT) that are not yet indexed by Riftcodex.
 */
class HybridCatalogDataSource(
    private val primary: CatalogDataSource,
    private val http: HttpClientHelper,
    private val tcgcsvBaseUrl: String = TcgcsvPriceDataSource.DEFAULT_BASE_URL,
    private val json: Json = RiftcodexCatalogDataSource.defaultJson
) : CatalogDataSource {

    override suspend fun fetchSets(): List<CardSetEntity> = fetchCatalog().sets

    override suspend fun fetchAllCards(
        onProgress: ((loaded: Int, total: Int) -> Unit)?
    ): List<CardEntity> = fetchCatalog(onProgress).cards

    override suspend fun fetchCatalog(
        onProgress: ((loaded: Int, total: Int) -> Unit)?
    ): CatalogPayload = coroutineScope {
        val primarySetsDeferred = async { primary.fetchSets() }
        val primaryCardsDeferred = async { primary.fetchAllCards(onProgress) }
        val tcgGroupsDeferred = async {
            suspendRunCatching {
                http.getJson<TcgcsvGroupsResponse>(
                    "$tcgcsvBaseUrl/tcgplayer/${TcgcsvPriceDataSource.RIFTBOUND_CATEGORY_ID}/groups",
                    json
                ).results
            }.getOrDefault(emptyList())
        }

        val primarySets = primarySetsDeferred.await().toMutableList()
        val primaryCards = primaryCardsDeferred.await().toMutableList()
        val allTcgGroups = tcgGroupsDeferred.await()

        if (allTcgGroups.isEmpty()) {
            return@coroutineScope CatalogPayload(sets = primarySets, cards = primaryCards)
        }

        val mergeResult = suspendRunCatching {
            mergeAllTcgcsvGroups(
                allGroups = allTcgGroups,
                primarySets = primarySets,
                primaryCards = primaryCards
            )
        }.getOrDefault(CatalogPayload(sets = primarySets, cards = primaryCards))

        mergeResult
    }

    private suspend fun mergeAllTcgcsvGroups(
        allGroups: List<TcgcsvGroupDto>,
        primarySets: MutableList<CardSetEntity>,
        primaryCards: MutableList<CardEntity>
    ): CatalogPayload = coroutineScope {
        val setIndexByAbbr = HashMap<String, Int>(primarySets.size)
        val knownGroupIds = HashSet<String>(primarySets.size)
        primarySets.forEachIndexed { idx, set ->
            setIndexByAbbr[set.setId.uppercase()] = idx
            set.tcgplayerGroupId?.takeIf { it.isNotBlank() }?.let { knownGroupIds.add(it) }
        }

        val knownTcgIds = HashSet<String>(primaryCards.size * 2)
        val primaryIndicesBySet = HashMap<String, MutableList<Int>>()
        primaryCards.forEachIndexed { idx, card ->
            card.tcgplayerId?.takeIf { it.isNotBlank() }?.let { knownTcgIds.add(it) }
            primaryIndicesBySet.getOrPut(card.setId.uppercase()) { ArrayList() }.add(idx)
        }

        val groupProductsList = ArrayList<Pair<TcgcsvGroupDto, List<TcgcsvProductDto>>>(allGroups.size)
        for (batch in allGroups.chunked(4)) {
            val fetched = batch.map { group ->
                async {
                    val products = suspendRunCatching {
                        val productsRaw = http.getString(
                            "$tcgcsvBaseUrl/tcgplayer/${TcgcsvPriceDataSource.RIFTBOUND_CATEGORY_ID}/${group.groupId}/products"
                        )
                        json.decodeFromString<TcgcsvProductsResponse>(productsRaw).results
                    }.getOrDefault(emptyList())
                    group to products
                }
            }.awaitAll()
            groupProductsList.addAll(fetched)
        }

        val extraSets = ArrayList<CardSetEntity>()
        val extraCards = ArrayList<CardEntity>()

        for ((group, products) in groupProductsList) {
            if (products.isEmpty()) continue
            val setCode = (group.abbreviation?.trim()?.takeIf { it.isNotEmpty() }
                ?: "TCG${group.groupId}").uppercase()

            // Fill missing tcgplayerGroupId on an existing Riftcodex set when matched by abbreviation
            val existingSetIdx = setIndexByAbbr[setCode]
            if (existingSetIdx != null) {
                val curSet = primarySets[existingSetIdx]
                if (curSet.tcgplayerGroupId.isNullOrBlank()) {
                    primarySets[existingSetIdx] = curSet.copy(tcgplayerGroupId = group.groupId.toString())
                    knownGroupIds.add(group.groupId.toString())
                }
            }

            val setCandidateIndices = primaryIndicesBySet[setCode].orEmpty()
            val mappedNewCards = ArrayList<CardEntity>()

            for (product in products) {
                val productIdStr = product.productId.toString()
                if (productIdStr in knownTcgIds) continue

                val parsedCard = product.toCardEntityOrNull(group = group, setCode = setCode)
                val matchIdx = findMatchingPrimaryCardIndex(
                    product = product,
                    parsedCandidate = parsedCard,
                    primaryCards = primaryCards,
                    candidateIndices = setCandidateIndices
                )

                if (matchIdx != null) {
                    val existing = primaryCards[matchIdx]
                    if (existing.tcgplayerId.isNullOrBlank()) {
                        primaryCards[matchIdx] = existing.copy(tcgplayerId = productIdStr)
                    }
                    knownTcgIds.add(productIdStr)
                    continue
                }

                if (parsedCard != null) {
                    mappedNewCards.add(parsedCard)
                    knownTcgIds.add(productIdStr)
                }
            }

            extraCards.addAll(mappedNewCards)
            if (existingSetIdx == null &&
                group.groupId.toString() !in knownGroupIds &&
                mappedNewCards.isNotEmpty()
            ) {
                extraSets.add(
                    CardSetEntity(
                        id = "tcgcsv_set_${group.groupId}",
                        setId = setCode,
                        name = group.name.ifBlank { setCode },
                        cardCount = mappedNewCards.size,
                        tcgplayerGroupId = group.groupId.toString(),
                        cardmarketIdsCsv = null,
                        publishedOn = group.publishedOn
                    )
                )
            }
        }

        CatalogPayload(
            sets = primarySets + extraSets,
            cards = primaryCards + extraCards
        )
    }

    private fun findMatchingPrimaryCardIndex(
        product: TcgcsvProductDto,
        parsedCandidate: CardEntity?,
        primaryCards: List<CardEntity>,
        candidateIndices: List<Int>
    ): Int? {
        if (candidateIndices.isEmpty()) return null
        val numberToken = TcgcsvPriceDataSource.extractNumberTokenFromExtendedData(
            product.extendedData.firstOrNull { it.name.equals("Number", ignoreCase = true) }?.value
        )?.lowercase()
        val prodCleanName = (product.cleanName.ifBlank { product.name }).trim()

        var bestMatchIdx: Int? = null
        for (idx in candidateIndices) {
            val existing = primaryCards[idx]
            val existingToken = TcgcsvPriceDataSource.extractCollectorNumberToken(existing.riftboundId)?.lowercase()

            val tokenMatches = numberToken != null && existingToken != null && existingToken == numberToken
            val variantMatches = parsedCandidate == null || (
                existing.isSignature == parsedCandidate.isSignature &&
                    existing.isOvernumbered == parsedCandidate.isOvernumbered &&
                    existing.isAlternateArt == parsedCandidate.isAlternateArt
                )
            val nameMatches = existing.cleanName.equals(prodCleanName, ignoreCase = true) ||
                existing.name.equals(product.name, ignoreCase = true)

            if (tokenMatches && variantMatches) {
                if (existing.tcgplayerId.isNullOrBlank()) return idx
                if (bestMatchIdx == null) bestMatchIdx = idx
            } else if (nameMatches && variantMatches) {
                if (existing.tcgplayerId.isNullOrBlank()) {
                    bestMatchIdx = idx
                }
            }
        }
        return bestMatchIdx
    }

    private fun TcgcsvProductDto.toCardEntityOrNull(
        group: TcgcsvGroupDto,
        setCode: String
    ): CardEntity? {
        if (extendedData.isEmpty()) return null
        val attrs = extendedData.associate { it.name.lowercase() to it.value.orEmpty() }
        val cardType = attrs["card type"]?.trim().orEmpty()
        val rarity = attrs["rarity"]?.trim().orEmpty()
        val numberRaw = attrs["number"]?.trim().orEmpty()

        // Skip sealed products / bundles that lack card metadata
        if (cardType.isEmpty() && numberRaw.isEmpty() && rarity.isEmpty()) return null

        val leftToken = numberRaw.substringBefore("/").trim()
        val numericPart = leftToken.filter { it.isDigit() }.toIntOrNull() ?: 0
        val cleanToken = leftToken.ifEmpty { productId.toString() }
        val riftboundId = "${setCode.lowercase()}-${cleanToken.lowercase()}"

        val domains = attrs["domain"]
            ?.split(";")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val tags = attrs["tag"]
            ?.split(";")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val highResImageUrl = upgradeTcgplayerImageUrl(imageUrl, productId)
        val rulesPlain = cleanHtml(attrs["description"])
        val flavorText = cleanHtml(attrs["flavor text"])

        return CardEntity(
            id = "tcgcsv_$productId",
            riftboundId = riftboundId,
            tcgplayerId = productId.toString(),
            setId = setCode,
            setLabel = group.name.ifBlank { setCode },
            collectorNumber = numericPart,
            name = name,
            cleanName = cleanName.ifBlank { name },
            rarity = rarity.ifBlank { "Promo" },
            cardType = cardType.ifBlank { "Card" },
            supertype = null,
            domainsCsv = domains.joinToString("|"),
            tagsCsv = tags.joinToString("|"),
            energy = attrs["energy cost"]?.toIntOrNull(),
            might = attrs["might"]?.toIntOrNull(),
            power = attrs["power cost"]?.toIntOrNull(),
            rulesPlain = rulesPlain,
            flavorText = flavorText,
            imageUrl = highResImageUrl,
            artist = null,
            orientation = if (cardType.equals("Battlefield", ignoreCase = true)) "landscape" else "portrait",
            isAlternateArt = name.contains("Alternate Art", ignoreCase = true) ||
                leftToken.endsWith("a", ignoreCase = true),
            isOvernumbered = name.contains("Overnumbered", ignoreCase = true) ||
                rarity.equals("Showcase", ignoreCase = true) ||
                (leftToken.contains("*") && !name.contains("Signature", ignoreCase = true) && !rarity.contains("Signature", ignoreCase = true)),
            isSignature = name.contains("Signature", ignoreCase = true) ||
                rarity.contains("Signature", ignoreCase = true),
            updatedOn = modifiedOn,
            primaryRegion = RuneterraRegionCatalog.detectPrimaryRegion(tags)
        )
    }

    companion object {
        private val HTML_BR_REGEX = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("<[^>]+>")

        fun upgradeTcgplayerImageUrl(rawUrl: String?, productId: Long): String {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isEmpty()) {
                return "https://tcgplayer-cdn.tcgplayer.com/product/${productId}_in_1000x1000.jpg"
            }
            return trimmed.replace("_200w.jpg", "_in_1000x1000.jpg")
        }

        fun cleanHtml(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            return raw
                .replace(HTML_BR_REGEX, "\n")
                .replace(HTML_TAG_REGEX, "")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&")
                .trim()
                .takeIf { it.isNotEmpty() }
        }
    }
}
