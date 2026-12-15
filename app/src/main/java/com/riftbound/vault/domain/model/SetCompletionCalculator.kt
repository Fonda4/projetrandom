package com.riftbound.vault.domain.model

import java.util.Locale

data class SetCompletionEntry(
    val setId: String,
    val setName: String,
    val mode: SetCompletionMode,
    val ownedCount: Int,
    val totalCount: Int,
    val estimatedOwnedValue: Double,
    val estimatedMissingValue: Double
) {
    val ratio: Float
        get() = if (totalCount <= 0) 0f else (ownedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    val percent: Int
        get() = (ratio * 100f).toInt()

    val missingCount: Int
        get() = (totalCount - ownedCount).coerceAtLeast(0)
}

data class SetCompletionSummary(
    val mode: SetCompletionMode,
    val overallOwned: Int,
    val overallTotal: Int,
    val totalMissingValue: Double,
    val entries: List<SetCompletionEntry>
) {
    val overallRatio: Float
        get() = if (overallTotal <= 0) 0f else (overallOwned.toFloat() / overallTotal.toFloat()).coerceIn(0f, 1f)

    val overallPercent: Int
        get() = (overallRatio * 100f).toInt()
}

/**
 * Pure calculator computing collection completion per Riftbound expansion under
 * Standard (1x per unique card), Master Set (all alt/overnumbered/signature variants),
 * and Playset 3x modes.
 */
object SetCompletionCalculator {

    private val SET_DISPLAY_ORDER = mapOf(
        "OGN" to 0,
        "OGS" to 1,
        "SFD" to 2,
        "UNL" to 3,
        "VEN" to 4,
        "RAD" to 5,
        "ARC" to 6,
        "OPP" to 7,
        "PR" to 8
    )

    fun compute(
        cards: List<CardWithCollection>,
        setsById: Map<String, RiftSet>,
        mode: SetCompletionMode
    ): SetCompletionSummary {
        if (cards.isEmpty()) {
            return SetCompletionSummary(
                mode = mode,
                overallOwned = 0,
                overallTotal = 0,
                totalMissingValue = 0.0,
                entries = emptyList()
            )
        }

        val bySet = cards.groupBy { it.card.setId.uppercase(Locale.ROOT).ifBlank { "AUTRE" } }
        val entries = ArrayList<SetCompletionEntry>(bySet.size)
        var overallOwned = 0
        var overallTotal = 0
        var totalMissingValue = 0.0

        for ((setId, setCards) in bySet) {
            val setMeta = setsById[setId]
            val setName = setMeta?.name?.takeIf { it.isNotBlank() }
                ?: setCards.firstOrNull()?.card?.setLabel?.takeIf { it.isNotBlank() }
                ?: setId

            var ownedCount = 0
            var totalCount = 0
            var ownedValue = 0.0
            var missingValue = 0.0

            when (mode) {
                SetCompletionMode.MASTER -> {
                    totalCount = setCards.size
                    for (item in setCards) {
                        val unitPrice = item.catalogUnitPrice.unitPriceInDisplayCurrency ?: 0.0
                        if (item.totalQuantity > 0) {
                            ownedCount++
                            ownedValue += item.primaryOwnedValuation.totalValueInDisplayCurrency ?: unitPrice
                        } else {
                            missingValue += unitPrice
                        }
                    }
                }
                SetCompletionMode.STANDARD -> {
                    val slots = setCards.groupBy { it.card.baseCardName }
                    totalCount = slots.size
                    for (variants in slots.values) {
                        val ownedVariants = variants.filter { it.totalQuantity > 0 }
                        if (ownedVariants.isNotEmpty()) {
                            ownedCount++
                            for (ov in ownedVariants) {
                                ownedValue += ov.primaryOwnedValuation.totalValueInDisplayCurrency ?: 0.0
                            }
                        } else {
                            val minUnit = variants
                                .mapNotNull { it.catalogUnitPrice.unitPriceInDisplayCurrency }
                                .minOrNull() ?: 0.0
                            missingValue += minUnit
                        }
                    }
                }
                SetCompletionMode.PLAYSET_3X -> {
                    val slots = setCards.groupBy { it.card.baseCardName }
                    totalCount = slots.size * 3
                    for (variants in slots.values) {
                        val slotOwnedCopies = variants.sumOf { it.totalQuantity.coerceAtLeast(0) }
                        val cappedOwned = slotOwnedCopies.coerceAtMost(3)
                        ownedCount += cappedOwned
                        for (ov in variants) {
                            if (ov.totalQuantity > 0) {
                                ownedValue += ov.primaryOwnedValuation.totalValueInDisplayCurrency ?: 0.0
                            }
                        }
                        val missingCopies = (3 - cappedOwned).coerceAtLeast(0)
                        if (missingCopies > 0) {
                            val minUnit = variants
                                .mapNotNull { it.catalogUnitPrice.unitPriceInDisplayCurrency }
                                .minOrNull() ?: 0.0
                            missingValue += minUnit * missingCopies
                        }
                    }
                }
            }

            overallOwned += ownedCount
            overallTotal += totalCount
            totalMissingValue += missingValue

            entries.add(
                SetCompletionEntry(
                    setId = setId,
                    setName = setName,
                    mode = mode,
                    ownedCount = ownedCount,
                    totalCount = totalCount,
                    estimatedOwnedValue = ownedValue,
                    estimatedMissingValue = missingValue
                )
            )
        }

        val sortedEntries = entries.sortedWith(
            compareBy<SetCompletionEntry> { SET_DISPLAY_ORDER[it.setId] ?: 100 }
                .thenBy { it.setId }
        )

        return SetCompletionSummary(
            mode = mode,
            overallOwned = overallOwned,
            overallTotal = overallTotal,
            totalMissingValue = totalMissingValue,
            entries = sortedEntries
        )
    }
}
