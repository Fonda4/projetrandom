package com.riftbound.vault.data.remote

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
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

        val primarySets = primarySetsDeferred.await()
        val primaryCards = primaryCardsDeferred.await()
        val allTcgGroups = tcgGroupsDeferred.await()

        val knownGroupIds = primarySets.mapNotNull { it.tcgplayerGroupId }.toSet()
        val knownSetIds = primarySets.map { it.setId.uppercase() }.toSet()
        val knownTcgIds = primaryCards.mapNotNull { it.tcgplayerId }.toHashSet()

        val supplementary = if (allTcgGroups.isNotEmpty()) {
            suspendRunCatching {
                fetchMissingTcgcsvCatalog(
                    allGroups = allTcgGroups,
                    knownGroupIds = knownGroupIds,
                    knownSetIds = knownSetIds,
                    knownTcgIds = knownTcgIds
                )
            }.getOrDefault(CatalogPayload(emptyList(), emptyList()))
        } else {
            CatalogPayload(emptyList(), emptyList())
        }

        CatalogPayload(
            sets = primarySets + supplementary.sets,
            cards = primaryCards + supplementary.cards
        )
    }

    private suspend fun fetchMissingTcgcsvCatalog(
        allGroups: List<TcgcsvGroupDto>,
        knownGroupIds: Set<String>,
        knownSetIds: Set<String>,
        knownTcgIds: Set<String>
    ): CatalogPayload = coroutineScope {
        val missingGroups = allGroups.filter { group ->
            val gid = group.groupId.toString()
            val abbr = group.abbreviation?.trim()?.uppercase().orEmpty()
            gid !in knownGroupIds && (abbr.isEmpty() || abbr !in knownSetIds)
        }

        if (missingGroups.isEmpty()) return@coroutineScope CatalogPayload(emptyList(), emptyList())

        val extraSets = ArrayList<CardSetEntity>()
        val extraCards = ArrayList<CardEntity>()

        for (batch in missingGroups.chunked(3)) {
            val batchResults = batch.map { group ->
                async {
                    val productsRaw = http.getString(
                        "$tcgcsvBaseUrl/tcgplayer/${TcgcsvPriceDataSource.RIFTBOUND_CATEGORY_ID}/${group.groupId}/products"
                    )
                    val products = json.decodeFromString<TcgcsvProductsResponse>(productsRaw).results
                    val setCode = (group.abbreviation?.trim()?.takeIf { it.isNotEmpty() }
                        ?: "TCG${group.groupId}").uppercase()

                    val mappedCards = products.mapNotNull { product ->
                        if (product.productId.toString() in knownTcgIds) return@mapNotNull null
                        product.toCardEntityOrNull(group = group, setCode = setCode)
                    }

                    if (mappedCards.isEmpty()) {
                        null
                    } else {
                        val setEntity = CardSetEntity(
                            id = "tcgcsv_set_${group.groupId}",
                            setId = setCode,
                            name = group.name.ifBlank { setCode },
                            cardCount = mappedCards.size,
                            tcgplayerGroupId = group.groupId.toString(),
                            cardmarketIdsCsv = null,
                            publishedOn = group.publishedOn
                        )
                        setEntity to mappedCards
                    }
                }
            }.awaitAll()

            for (pair in batchResults) {
                if (pair != null) {
                    extraSets.add(pair.first)
                    extraCards.addAll(pair.second)
                }
            }
        }

        CatalogPayload(sets = extraSets, cards = extraCards)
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
                rarity.equals("Showcase", ignoreCase = true),
            isSignature = name.contains("Signature", ignoreCase = true) ||
                leftToken.contains("*"),
            updatedOn = modifiedOn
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
