package com.riftbound.vault.domain.model

/**
 * Pure Kotlin decklist text serializer/parser with strict input bounds to protect against
 * oversized pastes.
 */
object DeckTextCodec {
    const val MAX_TEXT_LENGTH = 50 * 1024 // 50 KiB
    const val MAX_LINES = 500
    const val MAX_LINE_LENGTH = 200
    const val MAX_REPORTED_UNMATCHED = 20

    private val CODE_IN_PARENS = Regex("\\(([A-Za-z0-9/-]+)\\)\\s*$")
    private val QTY_PREFIX = Regex("^\\d+\\s*[x×]?\\s+", RegexOption.IGNORE_CASE)

    data class ParseResult(
        val resolvedCards: List<RiftCard>,
        val unmatchedLines: List<String>,
        val truncatedLinesCount: Int = 0
    )

    fun export(deckName: String, entries: List<Pair<Int, RiftCard>>): String {
        val lines = entries
            .map { (qty, card) -> "${qty.coerceAtLeast(1)}x ${card.name} (${card.displayNumber})" }
            .sorted()
        return buildString {
            append("# ").append(deckName).append('\n')
            lines.forEach { append(it).append('\n') }
        }.trimEnd()
    }

    fun parse(rawText: String, catalogCards: List<RiftCard>): ParseResult {
        if (rawText.length > MAX_TEXT_LENGTH) {
            throw IllegalArgumentException("Liste trop volumineuse (max ${MAX_TEXT_LENGTH / 1024} Ko).")
        }
        val byDisplayNumber = catalogCards.groupBy { it.displayNumber.uppercase() }
        val byRiftboundId = catalogCards.associateBy { it.riftboundId.uppercase() }
        val byLowerName = catalogCards.associateBy { it.name.trim().lowercase() }
        val byBaseName = catalogCards.associateBy { it.baseCardName }

        val resolved = ArrayList<RiftCard>()
        val unmatched = ArrayList<String>()
        var processedLines = 0
        var truncatedLines = 0

        for (rawLine in rawText.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                continue
            }
            if (processedLines >= MAX_LINES) {
                truncatedLines++
                continue
            }
            processedLines++

            val safeLine = trimmed.take(MAX_LINE_LENGTH)
            val withoutQty = QTY_PREFIX.replace(safeLine, "").trim()
            val codeMatch = CODE_IN_PARENS.find(withoutQty)
            val codeToken = codeMatch?.groupValues?.getOrNull(1)?.uppercase()
            val nameOnly = if (codeMatch != null) {
                withoutQty.removeRange(codeMatch.range).trim()
            } else {
                withoutQty
            }

            val codeResolved = codeToken?.let { token ->
                byRiftboundId[token] ?: byDisplayNumber[token]?.let { candidates ->
                    candidates.firstOrNull {
                        nameOnly.isNotBlank() && it.name.equals(nameOnly, ignoreCase = true)
                    } ?: candidates.firstOrNull {
                        nameOnly.isNotBlank() && it.cleanName.equals(nameOnly, ignoreCase = true)
                    } ?: candidates.firstOrNull {
                        !it.isAlternateArt && !it.isSignature && !it.isOvernumbered
                    } ?: candidates.firstOrNull()
                }
            }

            val match = codeResolved
                ?: byLowerName[nameOnly.lowercase()]
                ?: byBaseName[RiftCard.normalizeCardBaseName(nameOnly)]

            if (match == null) {
                if (unmatched.size < MAX_REPORTED_UNMATCHED) {
                    unmatched.add(safeLine)
                }
            } else {
                resolved.add(match)
            }
        }

        return ParseResult(
            resolvedCards = resolved,
            unmatchedLines = unmatched,
            truncatedLinesCount = truncatedLines
        )
    }
}
