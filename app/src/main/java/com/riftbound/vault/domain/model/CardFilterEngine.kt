package com.riftbound.vault.domain.model

import java.util.Locale

/**
 * Multi-criteria filter & sort state shared across Collection, Catalog, and General Deck views.
 * Lives in the domain layer so [CardFilterEngine] has zero dependency on UI/ViewModel packages.
 */
data class CatalogFilterState(
    val searchQuery: String = "",
    val selectedSetIds: Set<String> = emptySet(),
    val selectedDomains: Set<String> = emptySet(),
    val selectedRarities: Set<String> = emptySet(),
    val selectedCardTypes: Set<String> = emptySet(),
    val selectedEnergies: Set<Int> = emptySet(), // 0..6 exact, 7 represents 7+
    val selectedPowers: Set<Int> = emptySet(),   // 0..2 exact, 3 represents 3+
    val minMight: Int? = null,
    val maxMight: Int? = null,
    val selectedKeywords: Set<String> = emptySet(),
    val selectedRegions: Set<String> = emptySet(),
    val selectedChampion: String? = null,
    val onlyFavorites: Boolean = false,
    val onlyFoilOrSpecial: Boolean = false,
    val onlyPriced: Boolean = false,
    val ownershipFilter: OwnershipFilter = OwnershipFilter.ALL,
    val sortOption: CollectionSortOption = CollectionSortOption.VALUE_DESC
) {
    fun toggleSet(setId: String): CatalogFilterState =
        copy(selectedSetIds = selectedSetIds.toggleCaseInsensitive(setId))

    fun toggleRegion(regionKey: String): CatalogFilterState =
        copy(selectedRegions = selectedRegions.toggleCaseInsensitive(regionKey))

    fun withChampion(champion: String?): CatalogFilterState =
        copy(selectedChampion = champion?.takeIf { it.isNotBlank() })

    fun toggleDomain(domain: String): CatalogFilterState =
        copy(selectedDomains = selectedDomains.toggleCaseInsensitive(domain))

    fun toggleRarity(rarity: String): CatalogFilterState =
        copy(selectedRarities = selectedRarities.toggleCaseInsensitive(rarity))

    fun toggleCardType(cardType: String): CatalogFilterState =
        copy(selectedCardTypes = selectedCardTypes.toggleCaseInsensitive(cardType))

    fun toggleEnergy(bucket: Int): CatalogFilterState {
        val clamped = bucket.coerceIn(0, 7)
        return copy(
            selectedEnergies = if (clamped in selectedEnergies) {
                selectedEnergies - clamped
            } else {
                selectedEnergies + clamped
            }
        )
    }

    fun togglePower(bucket: Int): CatalogFilterState {
        val clamped = bucket.coerceIn(0, 3)
        return copy(
            selectedPowers = if (clamped in selectedPowers) {
                selectedPowers - clamped
            } else {
                selectedPowers + clamped
            }
        )
    }

    fun toggleKeyword(keyword: String): CatalogFilterState =
        copy(selectedKeywords = selectedKeywords.toggleCaseInsensitive(keyword))

    fun withMightBounds(min: Int?, max: Int?): CatalogFilterState =
        copy(minMight = min, maxMight = max)

    fun clearCriteria(keepSearchQuery: Boolean = false): CatalogFilterState = copy(
        searchQuery = if (keepSearchQuery) searchQuery else "",
        selectedSetIds = emptySet(),
        selectedDomains = emptySet(),
        selectedRarities = emptySet(),
        selectedCardTypes = emptySet(),
        selectedEnergies = emptySet(),
        selectedPowers = emptySet(),
        minMight = null,
        maxMight = null,
        selectedKeywords = emptySet(),
        selectedRegions = emptySet(),
        selectedChampion = null,
        onlyFavorites = false,
        onlyFoilOrSpecial = false,
        onlyPriced = false,
        ownershipFilter = OwnershipFilter.ALL
    )

    companion object {
        private fun Set<String>.toggleCaseInsensitive(target: String): Set<String> {
            val existing = firstOrNull { it.equals(target, ignoreCase = true) }
            return if (existing != null) this - existing else this + target
        }
    }
}

/**
 * Pure filtering and sorting engine shared across Collection, Catalog, General Deck,
 * and Deck Card Picker screens so every view applies identical search & sort behavior.
 * Pre-computes lowercase lookup sets and sort keys once per item to keep 1,700+ card passes O(N + M log M)
 * with minimal allocations and deterministic tie-breaking.
 */
object CardFilterEngine {

    val CANONICAL_CARD_TYPES: List<String> = listOf(
        "Legend",
        "Champion",
        "Unit",
        "Spell",
        "Gear",
        "Rune",
        "Battlefield"
    )

    val CANONICAL_KEYWORDS: List<String> = listOf(
        "Accelerate",
        "Assault",
        "Deflect",
        "Ganking",
        "Hidden",
        "Legion",
        "Mighty",
        "Reaction",
        "Shield",
        "Tank",
        "Vision"
    )

    fun normalizedCardType(card: RiftCard): String = card.normalizedCardType

    fun apply(
        source: List<CardWithCollection>,
        filter: CatalogFilterState,
        isCollectionView: Boolean
    ): List<CardWithCollection> {
        val query = filter.searchQuery.trim()
        val setLookup = filter.selectedSetIds.toLowerRootSet()
        val domainLookup = filter.selectedDomains.toLowerRootSet()
        val rarityLookup = filter.selectedRarities.toLowerRootSet()
        val typeLookup = filter.selectedCardTypes.toLowerRootSet()
        val keywordLookup = filter.selectedKeywords.toLowerRootSet()
        val regionLookup = filter.selectedRegions.toLowerRootSet()
        val championQuery = filter.selectedChampion?.trim()?.takeIf { it.isNotEmpty() }
        val hasMightFilter = filter.minMight != null || filter.maxMight != null

        val filtered = source.filter { item ->
            val card = item.card

            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                card.name.contains(query, ignoreCase = true) ||
                    card.cleanName.contains(query, ignoreCase = true) ||
                    card.riftboundId.contains(query, ignoreCase = true) ||
                    card.displayNumber.contains(query, ignoreCase = true) ||
                    card.cardType.contains(query, ignoreCase = true) ||
                    (card.artist?.contains(query, ignoreCase = true) == true) ||
                    (card.flavorText?.contains(query, ignoreCase = true) == true) ||
                    (card.rulesPlain?.contains(query, ignoreCase = true) == true) ||
                    card.tags.any { it.contains(query, ignoreCase = true) }
            }

            val matchesSet = setLookup.isEmpty() ||
                card.setId.lowercase(Locale.ROOT) in setLookup

            val matchesDomain = domainLookup.isEmpty() ||
                card.domains.any { it.lowercase(Locale.ROOT) in domainLookup }

            val matchesRarity = rarityLookup.isEmpty() ||
                card.rarity.lowercase(Locale.ROOT) in rarityLookup

            val matchesType = typeLookup.isEmpty() ||
                card.normalizedCardType.lowercase(Locale.ROOT) in typeLookup

            val matchesEnergy = filter.selectedEnergies.isEmpty() || run {
                val e = card.energy
                e != null && e >= 0 && e.coerceAtMost(7) in filter.selectedEnergies
            }

            val matchesPower = filter.selectedPowers.isEmpty() || run {
                val p = card.power
                p != null && p >= 0 && p.coerceAtMost(3) in filter.selectedPowers
            }

            val matchesMight = !hasMightFilter || run {
                val m = card.might ?: return@run false
                (filter.minMight == null || m >= filter.minMight) &&
                    (filter.maxMight == null || m <= filter.maxMight)
            }

            val matchesKeywords = keywordLookup.isEmpty() || run {
                val rulesLower = card.rulesPlain?.lowercase(Locale.ROOT).orEmpty()
                keywordLookup.any { kw ->
                    rulesLower.contains(kw) || card.tags.any { tag -> tag.equals(kw, ignoreCase = true) }
                }
            }

            val matchesSpecial = !filter.onlyFoilOrSpecial ||
                item.hasFoil ||
                card.isAlternateArt ||
                card.isOvernumbered ||
                card.isSignature

            val matchesPriced = !filter.onlyPriced || run {
                val price = if (isCollectionView && item.totalQuantity > 0) {
                    item.primaryOwnedValuation.unitPriceInDisplayCurrency
                } else {
                    item.catalogUnitPrice.unitPriceInDisplayCurrency
                }
                price != null && price > 0.0
            }

            val matchesRegion = regionLookup.isEmpty() || run {
                val resolved = card.resolvedRegion?.lowercase(Locale.ROOT)
                (resolved != null && resolved in regionLookup) ||
                    card.tags.any { tag ->
                        val tl = tag.lowercase(Locale.ROOT)
                        regionLookup.any { reg -> tl == reg || tl.contains(reg) }
                    }
            }

            val matchesChampion = championQuery == null ||
                card.tags.any { it.equals(championQuery, ignoreCase = true) } ||
                card.name.contains(championQuery, ignoreCase = true) ||
                card.cleanName.contains(championQuery, ignoreCase = true)

            val matchesFavorites = !filter.onlyFavorites || item.isFavorite

            val matchesOwnership = when (filter.ownershipFilter) {
                OwnershipFilter.ALL -> true
                OwnershipFilter.OWNED -> item.totalQuantity > 0
                OwnershipFilter.MISSING -> item.totalQuantity == 0
                OwnershipFilter.SURPLUS_3X -> item.totalQuantity > 3
            }

            matchesQuery &&
                matchesSet &&
                matchesDomain &&
                matchesRarity &&
                matchesType &&
                matchesEnergy &&
                matchesPower &&
                matchesMight &&
                matchesKeywords &&
                matchesRegion &&
                matchesChampion &&
                matchesFavorites &&
                matchesSpecial &&
                matchesPriced &&
                matchesOwnership
        }

        if (filtered.size <= 1) return filtered

        // Pre-compute sort keys once per item (Schwartzian transform) to avoid O(N log N) allocations & repeated lazy valuations
        return when (filter.sortOption) {
            CollectionSortOption.VALUE_DESC -> {
                filtered
                    .map { item ->
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            doubleKey = valuationForSort(item, isCollectionView) ?: Double.NEGATIVE_INFINITY
                        )
                    }
                    .sortedWith(
                        compareByDescending<SortEntry> { it.doubleKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.VALUE_ASC -> {
                filtered
                    .map { item ->
                        val v = valuationForSort(item, isCollectionView)
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            doubleKey = v ?: Double.POSITIVE_INFINITY,
                            flagKey = v == null
                        )
                    }
                    .sortedWith(
                        compareBy<SortEntry> { it.flagKey }
                            .thenBy { it.doubleKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.ENERGY_ASC -> {
                filtered
                    .map { item ->
                        val e = item.card.energy
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            longKey = (e ?: Int.MAX_VALUE).toLong(),
                            flagKey = e == null
                        )
                    }
                    .sortedWith(
                        compareBy<SortEntry> { it.flagKey }
                            .thenBy { it.longKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.QUANTITY_DESC -> {
                filtered
                    .map { item ->
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            longKey = item.totalQuantity.toLong()
                        )
                    }
                    .sortedWith(
                        compareByDescending<SortEntry> { it.longKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.NAME_ASC -> {
                filtered
                    .map { item ->
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT)
                        )
                    }
                    .sortedWith(compareBy<SortEntry> { it.nameKey }.thenBy { it.item.card.id })
                    .map { it.item }
            }
            CollectionSortOption.SET_NUMBER -> {
                filtered
                    .map { item ->
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            stringKey = item.card.setId.lowercase(Locale.ROOT),
                            longKey = item.card.collectorNumber.toLong()
                        )
                    }
                    .sortedWith(
                        compareBy<SortEntry> { it.stringKey }
                            .thenBy { it.longKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.MIGHT_DESC -> {
                filtered
                    .map { item ->
                        val m = item.card.might
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            longKey = (m ?: Int.MIN_VALUE).toLong(),
                            flagKey = m == null
                        )
                    }
                    .sortedWith(
                        compareBy<SortEntry> { it.flagKey }
                            .thenByDescending { it.longKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.ROI_DESC -> {
                filtered
                    .map { item ->
                        val roi = item.trackedRoiPercent
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            doubleKey = roi ?: Double.NEGATIVE_INFINITY,
                            flagKey = roi == null
                        )
                    }
                    .sortedWith(
                        compareBy<SortEntry> { it.flagKey }
                            .thenByDescending { it.doubleKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
            CollectionSortOption.RECENTLY_ADDED -> {
                filtered
                    .map { item ->
                        SortEntry(
                            item = item,
                            nameKey = item.card.name.lowercase(Locale.ROOT),
                            longKey = item.ownedCopies.maxOfOrNull { it.updatedAt } ?: 0L
                        )
                    }
                    .sortedWith(
                        compareByDescending<SortEntry> { it.longKey }
                            .thenBy { it.nameKey }
                            .thenBy { it.item.card.id }
                    )
                    .map { it.item }
            }
        }
    }

    private class SortEntry(
        val item: CardWithCollection,
        val nameKey: String,
        val stringKey: String = "",
        val longKey: Long = 0L,
        val doubleKey: Double = 0.0,
        val flagKey: Boolean = false
    )

    private fun Set<String>.toLowerRootSet(): Set<String> {
        if (isEmpty()) return emptySet()
        val out = HashSet<String>(size * 2)
        for (entry in this) {
            out.add(entry.lowercase(Locale.ROOT))
        }
        return out
    }

    private fun valuationForSort(item: CardWithCollection, isCollectionView: Boolean): Double? =
        if (isCollectionView) {
            item.primaryOwnedValuation.totalValueInDisplayCurrency
        } else {
            item.catalogUnitPrice.unitPriceInDisplayCurrency
        }

    fun activeFilterCount(filter: CatalogFilterState): Int =
        filter.selectedSetIds.size +
            filter.selectedDomains.size +
            filter.selectedRarities.size +
            filter.selectedCardTypes.size +
            filter.selectedEnergies.size +
            filter.selectedPowers.size +
            filter.selectedKeywords.size +
            filter.selectedRegions.size +
            (if (!filter.selectedChampion.isNullOrBlank()) 1 else 0) +
            (if (filter.onlyFavorites) 1 else 0) +
            (if (filter.minMight != null || filter.maxMight != null) 1 else 0) +
            (if (filter.onlyFoilOrSpecial) 1 else 0) +
            (if (filter.onlyPriced) 1 else 0) +
            (if (filter.ownershipFilter != OwnershipFilter.ALL) 1 else 0)

    fun computeRelatedCards(
        target: CardWithCollection,
        allCards: List<CardWithCollection>,
        maxRelatedPerGroup: Int = 12
    ): RelatedCardsBundle {
        val card = target.card
        val variants = allCards
            .filter { it.card.id != card.id && it.card.baseCardName == card.baseCardName }
            .sortedWith(
                compareByDescending<CardWithCollection> { it.card.isSignature }
                    .thenByDescending { it.card.isOvernumbered }
                    .thenByDescending { it.card.isAlternateArt }
                    .thenBy { it.card.setId }
                    .thenBy { it.card.collectorNumber }
            )

        val variantIds = variants.mapTo(HashSet()) { it.card.id }
        val championToken = extractChampionToken(card)
        val sameChampion = if (championToken == null) {
            emptyList()
        } else {
            allCards
                .filter {
                    it.card.id != card.id &&
                        it.card.id !in variantIds &&
                        (it.card.tags.any { t -> t.equals(championToken, ignoreCase = true) } ||
                            it.card.name.startsWith("$championToken ", ignoreCase = true) ||
                            it.card.name.equals(championToken, ignoreCase = true))
                }
                .take(maxRelatedPerGroup)
        }

        val targetRegion = card.resolvedRegion
        val sameRegion = if (targetRegion == null) {
            emptyList()
        } else {
            allCards
                .filter {
                    it.card.id != card.id &&
                        it.card.id !in variantIds &&
                        it.card.resolvedRegion.equals(targetRegion, ignoreCase = true)
                }
                .sortedWith(
                    compareByDescending<CardWithCollection> {
                        it.card.normalizedCardType == "Legend" || it.card.normalizedCardType == "Champion"
                    }.thenBy { it.card.name }
                )
                .take(maxRelatedPerGroup)
        }

        val targetArtist = card.artist?.trim()?.takeIf { it.isNotBlank() }
        val sameArtist = if (targetArtist == null) {
            emptyList()
        } else {
            allCards
                .filter {
                    it.card.id != card.id &&
                        it.card.id !in variantIds &&
                        it.card.artist.equals(targetArtist, ignoreCase = true)
                }
                .take(maxRelatedPerGroup)
        }

        return RelatedCardsBundle(
            variants = variants,
            sameChampion = sameChampion,
            sameRegion = sameRegion,
            sameArtist = sameArtist
        )
    }

    fun computeRegionShowcases(allCards: List<CardWithCollection>): List<RegionShowcaseItem> {
        if (allCards.isEmpty()) return emptyList()
        val byRegion = HashMap<String, MutableList<RiftCard>>()
        for (item in allCards) {
            val region = item.card.resolvedRegion ?: continue
            byRegion.getOrPut(region.lowercase(Locale.ROOT)) { ArrayList() }.add(item.card)
        }
        return RuneterraRegionCatalog.allRegions.mapNotNull { info ->
            val cards = byRegion[info.key.lowercase(Locale.ROOT)].orEmpty()
            if (cards.isEmpty()) {
                null
            } else {
                val rep = cards
                    .filter { it.imageUrl.isNotBlank() }
                    .maxWithOrNull(
                        compareBy<RiftCard>(
                            { it.normalizedCardType == "Champion" || it.normalizedCardType == "Legend" },
                            { it.isAlternateArt || it.isOvernumbered },
                            { !it.isLandscape }
                        )
                    )
                RegionShowcaseItem(region = info, cardCount = cards.size, representativeCard = rep)
            }
        }
    }

    fun computeChampionShowcases(
        allCards: List<CardWithCollection>,
        limit: Int = 40
    ): List<ChampionShowcaseItem> {
        if (allCards.isEmpty()) return emptyList()
        val championNames = LinkedHashSet<String>()
        for (item in allCards) {
            val c = item.card
            if (c.normalizedCardType == "Champion" || c.normalizedCardType == "Legend") {
                val token = extractChampionToken(c) ?: continue
                championNames.add(token)
            }
        }
        if (championNames.isEmpty()) return emptyList()

        return championNames.mapNotNull { champ ->
            val matching = allCards.filter { item ->
                val c = item.card
                c.tags.any { it.equals(champ, ignoreCase = true) } ||
                    c.name.startsWith("$champ -", ignoreCase = true) ||
                    c.name.startsWith("$champ,", ignoreCase = true) ||
                    c.name.equals(champ, ignoreCase = true)
            }
            val rep = matching
                .map { it.card }
                .filter { it.imageUrl.isNotBlank() }
                .maxWithOrNull(
                    compareBy<RiftCard>(
                        { it.normalizedCardType == "Champion" || it.normalizedCardType == "Legend" },
                        { !it.isAlternateArt && !it.isSignature },
                        { it.isOvernumbered }
                    )
                ) ?: return@mapNotNull null
            ChampionShowcaseItem(name = champ, cardCount = matching.size, representativeCard = rep)
        }
            .sortedWith(compareByDescending<ChampionShowcaseItem> { it.cardCount }.thenBy { it.name })
            .take(limit)
    }

    fun pickDeckCoverCard(entries: List<DeckCardEntry>): RiftCard? {
        if (entries.isEmpty()) return null
        return entries
            .map { it.item.card }
            .firstOrNull { it.normalizedCardType == "Legend" && it.imageUrl.isNotBlank() }
            ?: entries.map { it.item.card }
                .firstOrNull { it.normalizedCardType == "Champion" && it.imageUrl.isNotBlank() }
            ?: entries.map { it.item.card }
                .firstOrNull { it.imageUrl.isNotBlank() }
    }

    fun computeDeckDominantRegion(entries: List<DeckCardEntry>): String? {
        if (entries.isEmpty()) return null
        val counts = HashMap<String, Int>()
        for (entry in entries) {
            val region = entry.item.card.resolvedRegion ?: continue
            counts[region] = (counts[region] ?: 0) + entry.quantity.coerceAtLeast(1)
        }
        return counts.maxByOrNull { it.value }?.key
    }

    private fun extractChampionToken(card: RiftCard): String? {
        val candidateFromName = card.name
            .substringBefore(" - ")
            .substringBefore(",")
            .substringBefore("(")
            .trim()
        val matchedTag = card.tags.firstOrNull { tag ->
            tag.equals(candidateFromName, ignoreCase = true)
        }
        if (matchedTag != null) return matchedTag
        if ((card.normalizedCardType == "Champion" || card.normalizedCardType == "Legend") &&
            candidateFromName.length in 2..28
        ) {
            return candidateFromName
        }
        return null
    }
}
