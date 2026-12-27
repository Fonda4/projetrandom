package com.riftbound.vault.domain.model

import java.text.Normalizer
import java.util.Locale

sealed interface CardScanMatchResult {
    data class Matched(val card: RiftCard) : CardScanMatchResult
    data class Ambiguous(val candidates: List<RiftCard>) : CardScanMatchResult
    data object NotFound : CardScanMatchResult
    data object Empty : CardScanMatchResult
}

object CardScanMatcher {
    private const val MAX_TEXT_LENGTH = 12_000
    private const val MAX_CANDIDATES = 8
    private const val SCORE_TOLERANCE = 5
    private const val IDENTIFIER_SCORE = 100
    private const val DISPLAY_SCORE = 95
    private const val NAME_SCORE = 90
    private const val CLEAN_NAME_SCORE = 85
    private const val BASE_NAME_SCORE = 75

    fun match(rawText: String, cards: List<RiftCard>): CardScanMatchResult {
        if (rawText.isBlank()) return CardScanMatchResult.Empty
        if (cards.isEmpty()) return CardScanMatchResult.NotFound

        val text = rawText.take(MAX_TEXT_LENGTH)
        val normalizedText = normalize(text)
        val compactText = normalizeIdentifier(text)
        val fullIdentifierMatches = cards.filter { card ->
            val key = normalizeIdentifier(card.riftboundId)
            key.length >= 4 && compactText.contains(key)
        }
        if (fullIdentifierMatches.size == 1) {
            return CardScanMatchResult.Matched(fullIdentifierMatches.first())
        }
        if (fullIdentifierMatches.size > 1) {
            return CardScanMatchResult.Ambiguous(fullIdentifierMatches.take(MAX_CANDIDATES))
        }

        val scoredCards = cards.mapNotNull { card ->
            val score = scoreCard(card, normalizedText, compactText)
            if (score > 0) ScoredCard(card, score) else null
        }.sortedWith(
            compareByDescending<ScoredCard> { it.score }.thenBy { it.card.id }
        )

        if (scoredCards.isEmpty()) return CardScanMatchResult.NotFound

        val bestScore = scoredCards.first().score
        val best = scoredCards.takeWhile { it.score >= bestScore - SCORE_TOLERANCE }
        return if (best.size == 1) {
            CardScanMatchResult.Matched(best.first().card)
        } else {
            CardScanMatchResult.Ambiguous(best.take(MAX_CANDIDATES).map { it.card })
        }
    }

    private fun scoreCard(card: RiftCard, normalizedText: String, compactText: String): Int {
        var score = 0
        val identifiers = listOf(
            card.riftboundId to IDENTIFIER_SCORE,
            card.displayNumber to DISPLAY_SCORE
        )
        identifiers.forEach { (identifier, value) ->
            val key = normalizeIdentifier(identifier)
            if (key.length >= 4 && compactText.contains(key)) score = maxOf(score, value)
        }

        val names = listOf(
            card.name to NAME_SCORE,
            card.cleanName to CLEAN_NAME_SCORE,
            card.baseCardName to BASE_NAME_SCORE
        )
        names.forEach { (name, value) ->
            val key = normalize(name)
            if (key.length >= 3 && containsPhrase(normalizedText, key)) {
                score = maxOf(score, value)
            }
        }
        return score
    }

    private fun containsPhrase(text: String, phrase: String): Boolean =
        " $text ".contains(" $phrase ")

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    private fun normalizeIdentifier(value: String): String =
        value.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")

    private data class ScoredCard(val card: RiftCard, val score: Int)
}
