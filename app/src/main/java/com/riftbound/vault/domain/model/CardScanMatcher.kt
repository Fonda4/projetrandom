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
    private const val MIN_IDENTIFIER_LENGTH = 4
    private const val MIN_NAME_LENGTH = 3

    fun match(rawText: String, cards: List<RiftCard>): CardScanMatchResult {
        if (rawText.isBlank()) return CardScanMatchResult.Empty
        if (cards.isEmpty()) return CardScanMatchResult.NotFound

        val text = rawText.take(MAX_TEXT_LENGTH)
        val normalizedText = normalize(text)
        val compactText = normalizeIdentifier(text)

        val fullIdentifierMatches = cards.filter { card ->
            val key = normalizeIdentifier(card.riftboundId)
            key.length >= MIN_IDENTIFIER_LENGTH && compactText.contains(key)
        }
        if (fullIdentifierMatches.isNotEmpty()) return resultFor(fullIdentifierMatches)

        val displayMatches = cards.filter { card ->
            val key = normalizeIdentifier(card.displayNumber)
            key.length >= MIN_IDENTIFIER_LENGTH && compactText.contains(key)
        }
        if (displayMatches.isNotEmpty()) return resultFor(displayMatches)

        val nameMatches = cards.mapNotNull { card ->
            val fullKey = normalize(card.name)
            val cleanKey = normalize(card.cleanName)
            val baseKey = normalize(card.baseCardName)
            val fullMatch = matches(normalizedText, fullKey)
            val nameMatch = fullMatch || matches(normalizedText, cleanKey) || matches(normalizedText, baseKey)
            if (!nameMatch) {
                null
            } else {
                NameMatch(card, variantSpecific = fullMatch && fullKey != baseKey)
            }
        }
        if (nameMatches.isEmpty()) return CardScanMatchResult.NotFound

        val variantMatches = nameMatches.filter { it.variantSpecific }
        val candidates = if (variantMatches.isEmpty()) {
            nameMatches.map { it.card }
        } else {
            variantMatches.map { it.card }
        }
        return resultFor(candidates)
    }

    private fun resultFor(cards: List<RiftCard>): CardScanMatchResult {
        val distinctCards = cards.distinctBy { it.id }
        return if (distinctCards.size == 1) {
            CardScanMatchResult.Matched(distinctCards.first())
        } else {
            CardScanMatchResult.Ambiguous(distinctCards.take(MAX_CANDIDATES))
        }
    }

    private fun matches(text: String, key: String): Boolean =
        key.length >= MIN_NAME_LENGTH && containsPhrase(text, key)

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

    private data class NameMatch(val card: RiftCard, val variantSpecific: Boolean)
}
