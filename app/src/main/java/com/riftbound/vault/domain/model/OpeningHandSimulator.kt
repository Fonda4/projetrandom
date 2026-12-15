package com.riftbound.vault.domain.model

import kotlin.math.exp
import kotlin.math.ln
import kotlin.random.Random

data class HandCategoryOdds(
    val label: String,
    val copiesInLibrary: Int,
    val atLeastOnePercent: Double,
    val atLeastTwoPercent: Double
)

data class SimulatedOpeningHand(
    val librarySize: Int,
    val handSize: Int,
    val drawnCards: List<DeckCardEntry>,
    val remainingLibrary: List<DeckCardEntry>,
    val mulliganedIndices: Set<Int> = emptySet(),
    val categoryOdds: List<HandCategoryOdds> = emptyList()
)

/**
 * Pure statistical & sampling helper for simulating an opening hand from a deck's main library
 * using the exact hypergeometric distribution. Strictly an informational deck-building aid.
 */
object OpeningHandSimulator {

    const val DEFAULT_OPENING_HAND_SIZE = 4

    fun extractMainLibrary(entries: List<DeckCardEntry>): List<DeckCardEntry> {
        val mainOnly = entries.filter { it.zone == DeckZone.MAIN && it.quantity > 0 }
        if (mainOnly.isNotEmpty()) return mainOnly
        return entries.filter {
            it.quantity > 0 &&
                it.zone != DeckZone.LEGEND &&
                it.zone != DeckZone.CHAMPION &&
                it.zone != DeckZone.RUNES &&
                it.zone != DeckZone.BATTLEFIELDS &&
                it.zone != DeckZone.SIDE
        }
    }

    fun computeOdds(
        entries: List<DeckCardEntry>,
        handSize: Int = DEFAULT_OPENING_HAND_SIZE
    ): List<HandCategoryOdds> {
        val library = extractMainLibrary(entries)
        val totalN = library.sumOf { it.quantity.coerceAtLeast(0) }
        if (totalN <= 0 || handSize <= 0) return emptyList()

        val effectiveDraws = handSize.coerceAtMost(totalN)
        val lowCostDrops = library
            .filter { (it.item.card.energy ?: Int.MAX_VALUE) <= 2 }
            .sumOf { it.quantity }
        val midCostDrops = library
            .filter { (it.item.card.energy ?: Int.MAX_VALUE) in 3..4 }
            .sumOf { it.quantity }
        val units = library
            .filter {
                val type = it.item.card.normalizedCardType
                type == "Unit" || type == "Champion"
            }
            .sumOf { it.quantity }
        val spells = library
            .filter { it.item.card.normalizedCardType == "Spell" }
            .sumOf { it.quantity }
        val gear = library
            .filter { it.item.card.normalizedCardType == "Gear" }
            .sumOf { it.quantity }

        val buckets = listOf(
            "Tour 1–2 (Énergie ≤ 2)" to lowCostDrops,
            "Midgame (Énergie 3–4)" to midCostDrops,
            "Unités / Champions" to units,
            "Sorts (Spells)" to spells,
            "Équipements (Gear)" to gear
        )

        return buckets
            .filter { it.second > 0 }
            .map { (label, k) ->
                HandCategoryOdds(
                    label = label,
                    copiesInLibrary = k,
                    atLeastOnePercent = probabilityAtLeastK(totalN, k, effectiveDraws, 1) * 100.0,
                    atLeastTwoPercent = probabilityAtLeastK(totalN, k, effectiveDraws, 2) * 100.0
                )
            }
    }

    fun drawOpeningHand(
        entries: List<DeckCardEntry>,
        handSize: Int = DEFAULT_OPENING_HAND_SIZE,
        random: Random = Random.Default
    ): SimulatedOpeningHand {
        val library = extractMainLibrary(entries)
        val expanded = buildExpandedPool(library).shuffled(random)
        val effectiveHandSize = handSize.coerceIn(0, expanded.size)
        val hand = expanded.take(effectiveHandSize)
        val remaining = expanded.drop(effectiveHandSize)
        return SimulatedOpeningHand(
            librarySize = expanded.size,
            handSize = effectiveHandSize,
            drawnCards = hand,
            remainingLibrary = remaining,
            categoryOdds = computeOdds(entries, handSize)
        )
    }

    /**
     * Simulates a Riftbound mulligan: keeps non-selected cards, draws fresh replacements
     * from the top of the remaining library, then shuffles the returned cards back in.
     */
    fun applyMulligan(
        current: SimulatedOpeningHand,
        replaceIndices: Set<Int>,
        random: Random = Random.Default
    ): SimulatedOpeningHand {
        if (replaceIndices.isEmpty() || current.drawnCards.isEmpty()) return current
        val validIndices = replaceIndices.filter { it in current.drawnCards.indices }.toSet()
        if (validIndices.isEmpty()) return current

        val returned = ArrayList<DeckCardEntry>(validIndices.size)
        val kept = ArrayList<DeckCardEntry>(current.drawnCards.size)
        for (i in current.drawnCards.indices) {
            if (i in validIndices) {
                returned.add(current.drawnCards[i])
            } else {
                kept.add(current.drawnCards[i])
            }
        }

        val drawCount = returned.size.coerceAtMost(current.remainingLibrary.size)
        val newDraws = current.remainingLibrary.take(drawCount)
        val stillInDeck = current.remainingLibrary.drop(drawCount)
        val nextHand = kept + newDraws
        val nextRemaining = (stillInDeck + returned).shuffled(random)

        return current.copy(
            drawnCards = nextHand,
            remainingLibrary = nextRemaining,
            mulliganedIndices = validIndices
        )
    }

    fun probabilityAtLeastK(
        population: Int,
        successes: Int,
        draws: Int,
        minHits: Int
    ): Double {
        if (population <= 0 || draws <= 0 || successes <= 0) {
            return if (minHits <= 0) 1.0 else 0.0
        }
        val effectiveDraws = draws.coerceAtMost(population)
        if (minHits <= 0) return 1.0
        if (minHits > effectiveDraws || minHits > successes) return 0.0

        var belowTarget = 0.0
        for (x in 0 until minHits) {
            belowTarget += hypergeometricExact(population, successes, effectiveDraws, x)
        }
        return (1.0 - belowTarget).coerceIn(0.0, 1.0)
    }

    fun hypergeometricExact(
        population: Int,
        successes: Int,
        draws: Int,
        exactHits: Int
    ): Double {
        if (exactHits < 0 || exactHits > draws || exactHits > successes) return 0.0
        val failures = population - successes
        val neededFailures = draws - exactHits
        if (neededFailures < 0 || neededFailures > failures) return 0.0

        val logProb = lnBinom(successes, exactHits) +
            lnBinom(failures, neededFailures) -
            lnBinom(population, draws)
        return exp(logProb).coerceIn(0.0, 1.0)
    }

    private fun lnBinom(n: Int, k: Int): Double {
        if (k <= 0 || k >= n) return 0.0
        val symK = k.coerceAtMost(n - k)
        var acc = 0.0
        for (i in 0 until symK) {
            acc += ln((n - i).toDouble()) - ln((i + 1).toDouble())
        }
        return acc
    }

    private fun buildExpandedPool(library: List<DeckCardEntry>): List<DeckCardEntry> {
        val pool = ArrayList<DeckCardEntry>(library.sumOf { it.quantity.coerceAtLeast(0) })
        for (entry in library) {
            val qty = entry.quantity.coerceAtLeast(0)
            repeat(qty) {
                pool.add(entry.copy(quantity = 1))
            }
        }
        return pool
    }
}
