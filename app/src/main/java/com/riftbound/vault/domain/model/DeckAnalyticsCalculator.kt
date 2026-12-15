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
    val championCount: Int
) {
    companion object {
        const val RECOMMENDED_MAIN_MIN = 40
        const val RECOMMENDED_RUNES = 12
        const val RECOMMENDED_BATTLEFIELDS = 3
        const val RECOMMENDED_LEGENDS = 1
    }
}

data class DeckAnalytics(
    val energyCurve: List<EnergyBucket>,
    val averageEnergy: Double?,
    val domainCounts: List<LabeledCount>,
    val typeCounts: List<LabeledCount>,
    val guidelines: RiftboundDeckGuidelines,
    val completionRatio: Float,
    val dominantDomains: List<String>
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
        val energyCounts = IntArray(ENERGY_LABELS.size)
        var energySum = 0
        var energyCardCount = 0

        val domainMap = LinkedHashMap<String, Int>()
        val typeMap = LinkedHashMap<String, Int>()

        var mainDeckCount = 0
        var runeCount = 0
        var battlefieldCount = 0
        var legendCount = 0
        var championCount = 0

        for (item in cards) {
            val card = item.card
            val normalizedType = card.cardType.trim().lowercase()
            val normalizedSuper = card.supertype?.trim()?.lowercase().orEmpty()

            // Type counts & informational Riftbound buckets
            val displayType = when {
                normalizedType.contains("legend") -> {
                    legendCount++
                    "Legend"
                }
                normalizedType.contains("battlefield") -> {
                    battlefieldCount++
                    "Battlefield"
                }
                normalizedType.contains("rune") -> {
                    runeCount++
                    "Rune"
                }
                normalizedSuper.contains("champion") || normalizedType.contains("champion") -> {
                    championCount++
                    mainDeckCount++
                    "Champion"
                }
                normalizedType.contains("unit") -> {
                    mainDeckCount++
                    "Unit"
                }
                normalizedType.contains("spell") -> {
                    mainDeckCount++
                    "Spell"
                }
                normalizedType.contains("gear") -> {
                    mainDeckCount++
                    "Gear"
                }
                else -> {
                    mainDeckCount++
                    card.cardType.ifBlank { "Autre" }
                }
            }
            typeMap[displayType] = (typeMap[displayType] ?: 0) + 1

            // Domains
            for (rawDomain in card.domains) {
                val clean = rawDomain.trim()
                if (clean.isNotEmpty()) {
                    domainMap[clean] = (domainMap[clean] ?: 0) + 1
                }
            }

            // Energy curve (exclude Runes, Legends, and Battlefields when energy is null or not applicable)
            val energy = card.energy
            val isNonCurveZone = normalizedType.contains("rune") ||
                normalizedType.contains("battlefield") ||
                normalizedType.contains("legend")
            if (energy != null && energy >= 0 && !isNonCurveZone) {
                val bucketIdx = energy.coerceAtMost(7)
                energyCounts[bucketIdx]++
                energySum += energy
                energyCardCount++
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

        val completion = if (cards.isEmpty()) 0f else (ownedUniqueCount.toFloat() / cards.size.toFloat()).coerceIn(0f, 1f)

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
                championCount = championCount
            ),
            completionRatio = completion,
            dominantDomains = sortedDomains.take(2).map { it.label }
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
