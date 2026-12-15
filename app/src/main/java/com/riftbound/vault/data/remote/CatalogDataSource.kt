package com.riftbound.vault.data.remote

import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.domain.model.RuneterraRegionCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

data class CatalogPayload(
    val sets: List<CardSetEntity>,
    val cards: List<CardEntity>
)

interface CatalogDataSource {
    suspend fun fetchSets(): List<CardSetEntity>
    suspend fun fetchAllCards(
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): List<CardEntity>

    suspend fun fetchCatalog(
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null
    ): CatalogPayload = CatalogPayload(
        sets = fetchSets(),
        cards = fetchAllCards(onProgress)
    )
}

class RiftcodexCatalogDataSource(
    private val http: HttpClientHelper,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val json: Json = defaultJson
) : CatalogDataSource {

    override suspend fun fetchSets(): List<CardSetEntity> {
        val firstRaw = http.getString("$baseUrl/sets?page=1&size=100")
        val firstPage = json.decodeFromString<RiftcodexSetsResponse>(firstRaw)
        val allDtos = ArrayList<RiftcodexSetDto>(firstPage.total.coerceAtLeast(firstPage.items.size))
        allDtos.addAll(firstPage.items)

        val totalPages = firstPage.pages.coerceAtLeast(1)
        for (pageNum in 2..totalPages) {
            val raw = http.getString("$baseUrl/sets?page=$pageNum&size=100")
            allDtos.addAll(json.decodeFromString<RiftcodexSetsResponse>(raw).items)
        }

        return allDtos.map { dto ->
            CardSetEntity(
                id = dto.id,
                setId = dto.setId.uppercase(),
                name = dto.name,
                cardCount = dto.cardCount,
                tcgplayerGroupId = dto.tcgplayerId?.takeIf { it.isNotBlank() },
                cardmarketIdsCsv = dto.cardmarketIds.joinToString(",").takeIf { it.isNotBlank() },
                publishedOn = dto.publishedOn
            )
        }
    }

    override suspend fun fetchAllCards(
        onProgress: ((loaded: Int, total: Int) -> Unit)?
    ): List<CardEntity> = coroutineScope {
        val firstRaw = http.getString("$baseUrl/cards?page=1&size=$PAGE_SIZE")
        val firstPage = json.decodeFromString<RiftcodexCardsResponse>(firstRaw)

        val collected = ArrayList<CardEntity>(firstPage.total.coerceAtLeast(firstPage.items.size))
        collected.addAll(firstPage.items.map { it.toEntity() })
        onProgress?.invoke(collected.size, firstPage.total)

        val totalPages = firstPage.pages.coerceAtLeast(1)
        if (totalPages > 1) {
            val remainingPages = (2..totalPages).toList()
            for (batch in remainingPages.chunked(CONCURRENT_PAGE_BATCH)) {
                val batchResults = batch.map { pageNum ->
                    async {
                        val raw = http.getString("$baseUrl/cards?page=$pageNum&size=$PAGE_SIZE")
                        json.decodeFromString<RiftcodexCardsResponse>(raw).items.map { it.toEntity() }
                    }
                }.awaitAll()

                for (pageEntities in batchResults) {
                    collected.addAll(pageEntities)
                }
                onProgress?.invoke(collected.size, firstPage.total)
            }
        }
        collected
    }

    private fun RiftcodexCardDto.toEntity(): CardEntity = CardEntity(
        id = id,
        riftboundId = riftboundId,
        tcgplayerId = tcgplayerId?.takeIf { it.isNotBlank() },
        setId = set?.setId?.uppercase().orEmpty(),
        setLabel = set?.label.orEmpty(),
        collectorNumber = collectorNumber,
        name = name,
        cleanName = metadata?.cleanName?.takeIf { it.isNotBlank() } ?: name,
        rarity = classification?.rarity.orEmpty(),
        cardType = classification?.type.orEmpty(),
        supertype = classification?.supertype,
        domainsCsv = classification?.domain.orEmpty().joinToString("|"),
        tagsCsv = tags.joinToString("|"),
        energy = attributes?.energy,
        might = attributes?.might,
        power = attributes?.power,
        rulesPlain = text?.plain?.takeIf { it.isNotBlank() },
        flavorText = text?.flavour?.takeIf { it.isNotBlank() },
        imageUrl = media?.imageUrl.orEmpty(),
        artist = media?.artist?.takeIf { it.isNotBlank() },
        orientation = orientation,
        isAlternateArt = metadata?.alternateArt == true,
        isOvernumbered = metadata?.overnumbered == true,
        isSignature = metadata?.signature == true,
        updatedOn = metadata?.updatedOn,
        primaryRegion = RuneterraRegionCatalog.detectPrimaryRegion(tags)
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://api.riftcodex.com"
        private const val PAGE_SIZE = 100
        private const val CONCURRENT_PAGE_BATCH = 3

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
