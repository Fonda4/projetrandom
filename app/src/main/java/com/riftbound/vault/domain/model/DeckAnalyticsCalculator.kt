package com.riftbound.vault.domain.model

/**
 * Pure analytics calculator for decks and collections.
 * Riftbound guidelines reported here are strictly informational reference badges
 * (never a blocking rules-enforcement engine).
 */
data class EnergyBucket(
    val label: String,
    val count: Int
)

data class LabeledCount(
    val label: String,
    val count: Int
)

data class ValueBreakdownEntry(
    val label: String,
    val value: Double,
    val cardCount: Int
)

data class RiftboundDeckGuidelines(
    val mainDeckCount: Int,
    val runeCount: Int,
    val battlefieldCount: Int,
    val legendCount: Int,
    val championCount: Int,
    val sideDeckCount: Int = 0
) {
    companion object {
        const val RECOMMENDED_MAIN_MIN = 40
        const val RECOMMENDED_RUNES = 12
        const val RECOMMENDED_BATTLEFIELDS = 3
        const val RECOMMENDED_LEGENDS = 1
        const val RECOMMENDED_PLAYSET_MAX = 3
    }
}

data class DeckAnalytics(
    val energyCurve: List<EnergyBucket>,
    val averageEnergy: Double?,
    val domainCounts: List<LabeledCount>,
    val typeCounts: List<LabeledCount>,
    val guidelines: RiftboundDeckGuidelines,
    val completionRatio: Float,
    val dominantDomains: List<String>,
    val totalDeckCopies: Int = 0,
    val totalPowerPips: Int = 0,
    val informationalWarnings: List<String> = emptyList()
)

data class CollectionAnalytics(
    val valueBySet: List<ValueBreakdownEntry>,
    val valueByDomain: List<ValueBreakdownEntry>,
    val topValuableCards: List<CardWithCollection>
)

object DeckAnalyticsCalculator {

    private val ENERGY_LABELS = listOf("0", "1", "2", "3", "4", "5", "6", "7+")

    fun computeDeckAnalytics(
        cards: List<CardWithCollection>,
        ownedUniqueCount: Int
    ): DeckAnalytics {
        val entries = cards.map { item ->
            DeckCardEntry(
                item = item,
                quantity = 1,
                zone = DeckZone.inferForCard(item.card)
            )
        }
        return computeDeckAnalyticsForEntries(
            entries = entries,
            ownedNeededUnits = ownedUniqueCount,
            deckFormat = DeckFormat.SINGLETON
        )
    }

    fun computeDeckAnalyticsForEntries(
        entries: List<DeckCardEntry>,
        ownedNeededUnits: Int,
        deckFormat: DeckFormat = DeckFormat.SINGLETON
    ): DeckAnalytics {
        val energyCounts = IntArray(ENERGY_LABELS.size)
        var energySum = 0
        var energyCardCount = 0
        var totalPowerPips = 0
        var totalCopies = 0

        val domainMap = LinkedHashMap<String, Int>()
        val typeMap = LinkedHashMap<String, Int>()

        var mainDeckCount = 0
        var runeCount = 0
        var battlefieldCount = 0
        var legendCount = 0
        var championCount = 0
        var sideDeckCount = 0

        val copiesByBaseName = LinkedHashMap<String, Int>()
        val runeBaseNames = HashSet<String>()

        for (entry in entries) {
            val qty = entry.quantity.coerceAtLeast(1)
            totalCopies += qty
            val card = entry.item.card
            val displayType = card.normalizedCardType

            if (displayType == "Rune") {
                runeBaseNames.add(card.baseCardName)
            } else {
                copiesByBaseName[card.baseCardName] = (copiesByBaseName[card.baseCardName] ?: 0) + qty
            }

            if (entry.zone == DeckZone.SIDE) {
                sideDeckCount += qty
            } else {
                when (entry.zone) {
                    DeckZone.LEGEND -> legendCount += qty
                    DeckZone.BATTLEFIELDS -> battlefieldCount += qty
                    DeckZone.RUNES -> runeCount += qty
                    DeckZone.CHAMPION -> {
                        championCount += qty
                        mainDeckCount += qty
                    }
                    DeckZone.MAIN -> {
                        if (displayType == "Champion") championCount += qty
                        mainDeckCount += qty
                    }
                    DeckZone.SIDE -> Unit
                }
                typeMap[displayType] = (typeMap[displayType] ?: 0) + qty
            }

            for (rawDomain in card.domains) {
                val clean = rawDomain.trim()
                if (clean.isNotEmpty()) {
                    domainMap[clean] = (domainMap[clean] ?: 0) + qty
                }
            }

            val power = card.power
            if (power != null && power > 0 && entry.zone != DeckZone.SIDE) {
                totalPowerPips += power * qty
            }

            val energy = card.energy
            val isCurveZone = entry.zone == DeckZone.MAIN || entry.zone == DeckZone.CHAMPION
            val isNonCurveType = displayType == "Rune" || displayType == "Battlefield" || displayType == "Legend"
            if (energy != null && energy >= 0 && isCurveZone && !isNonCurveType) {
                val bucketIdx = energy.coerceAtMost(7)
                energyCounts[bucketIdx] += qty
                energySum += energy * qty
                energyCardCount += qty
            }
        }

        val energyCurve = ENERGY_LABELS.mapIndexed { idx, label ->
            EnergyBucket(label = label, count = energyCounts[idx])
        }

        val sortedDomains = domainMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { LabeledCount(it.key, it.value) }

        val sortedTypes = typeMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { LabeledCount(it.key, it.value) }

        val completion = if (totalCopies <= 0) {
            0f
        } else {
            (ownedNeededUnits.toFloat() / totalCopies.toFloat()).coerceIn(0f, 1f)
        }

        val warnings = if (deckFormat == DeckFormat.CONSTRUCTED && totalCopies > 0) {
            buildList {
                if (legendCount != RiftboundDeckGuidelines.RECOMMENDED_LEGENDS) {
                    add("Repère Riftbound : $legendCount/${RiftboundDeckGuidelines.RECOMMENDED_LEGENDS} Legend.")
                }
                if (mainDeckCount < RiftboundDeckGuidelines.RECOMMENDED_MAIN_MIN) {
                    add("Main Deck : $mainDeckCount/${RiftboundDeckGuidelines.RECOMMENDED_MAIN_MIN} cartes minimum.")
                }
                if (runeCount != RiftboundDeckGuidelines.RECOMMENDED_RUNES) {
                    add("Runes : $runeCount/${RiftboundDeckGuidelines.RECOMMENDED_RUNES} recommandées.")
                }
                if (battlefieldCount != RiftboundDeckGuidelines.RECOMMENDED_BATTLEFIELDS) {
                    add("Battlefields : $battlefieldCount/${RiftboundDeckGuidelines.RECOMMENDED_BATTLEFIELDS} recommandés.")
                }
                val overPlayset = copiesByBaseName.entries.firstOrNull { (base, count) ->
                    base !in runeBaseNames && count > RiftboundDeckGuidelines.RECOMMENDED_PLAYSET_MAX
                }
                if (overPlayset != null) {
                    add("Playset : >${RiftboundDeckGuidelines.RECOMMENDED_PLAYSET_MAX} exemplaires d'une même carte.")
                }
            }
        } else {
            emptyList()
        }

        return DeckAnalytics(
            energyCurve = energyCurve,
            averageEnergy = if (energyCardCount > 0) energySum.toDouble() / energyCardCount else null,
            domainCounts = sortedDomains,
            typeCounts = sortedTypes,
            guidelines = RiftboundDeckGuidelines(
                mainDeckCount = mainDeckCount,
                runeCount = runeCount,
                battlefieldCount = battlefieldCount,
                legendCount = legendCount,
                championCount = championCount,
                sideDeckCount = sideDeckCount
            ),
            completionRatio = completion,
            dominantDomains = sortedDomains.take(2).map { it.label },
            totalDeckCopies = totalCopies,
            totalPowerPips = totalPowerPips,
            informationalWarnings = warnings
        )
    }

    fun computeDominantDomains(cards: List<CardWithCollection>): List<String> {
        val counts = LinkedHashMap<String, Int>()
        for (item in cards) {
            for (d in item.card.domains) {
                val clean = d.trim()
                if (clean.isNotEmpty()) counts[clean] = (counts[clean] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(2)
            .map { it.key }
    }

    fun computeCollectionAnalytics(
        ownedCards: List<CardWithCollection>,
        topLimit: Int = 5,
        breakdownLimit: Int = 6
    ): CollectionAnalytics {
        val bySetValue = LinkedHashMap<String, Double>()
        val bySetCount = LinkedHashMap<String, Int>()

        val byDomainValue = LinkedHashMap<String, Double>()
        val byDomainCount = LinkedHashMap<String, Int>()

        for (item in ownedCards) {
            if (item.totalQuantity <= 0) continue
            val totalValue = item.primaryOwnedValuation.totalValueInDisplayCurrency ?: 0.0

            val setKey = item.card.setId.ifBlank { "Autre" }
            bySetValue[setKey] = (bySetValue[setKey] ?: 0.0) + totalValue
            bySetCount[setKey] = (bySetCount[setKey] ?: 0) + item.totalQuantity

            val domains = item.card.domains.map { it.trim() }.filter { it.isNotEmpty() }
            if (domains.isEmpty()) {
                byDomainValue["Neutre"] = (byDomainValue["Neutre"] ?: 0.0) + totalValue
                byDomainCount["Neutre"] = (byDomainCount["Neutre"] ?: 0) + item.totalQuantity
            } else {
                // Split multi-domain card value proportionally so sum stays consistent
                val splitValue = totalValue / domains.size
                for (d in domains) {
                    byDomainValue[d] = (byDomainValue[d] ?: 0.0) + splitValue
                    byDomainCount[d] = (byDomainCount[d] ?: 0) + item.totalQuantity
                }
            }
        }

        val valueBySet = bySetValue.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .take(breakdownLimit)
            .map { ValueBreakdownEntry(label = it.key, value = it.value, cardCount = bySetCount[it.key] ?: 0) }

        val valueByDomain = byDomainValue.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .take(breakdownLimit)
            .map { ValueBreakdownEntry(label = it.key, value = it.value, cardCount = byDomainCount[it.key] ?: 0) }

        val topCards = ownedCards
            .filter { it.totalQuantity > 0 && (it.primaryOwnedValuation.unitPriceInDisplayCurrency ?: 0.0) > 0.0 }
            .sortedByDescending { it.primaryOwnedValuation.unitPriceInDisplayCurrency ?: 0.0 }
            .take(topLimit)

        return CollectionAnalytics(
            valueBySet = valueBySet,
            valueByDomain = valueByDomain,
            topValuableCards = topCards
        )
    }
}
