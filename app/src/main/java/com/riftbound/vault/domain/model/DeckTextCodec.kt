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
    private val QTY_PREFIX_CAPTURE = Regex("^(\\d+)\\s*[x×]?\\s+", RegexOption.IGNORE_CASE)
    private val ZONE_HEADER_PREFIX = Regex("^(?:#|//)\\s*(?:zone\\s*[:=]\\s*)?([A-Za-z][A-Za-z\\s_-]*)(?:\\(.*\\))?\\s*$", RegexOption.IGNORE_CASE)

    data class ParseEntry(
        val card: RiftCard,
        val quantity: Int = 1,
        val zone: DeckZone = DeckZone.inferForCard(card)
    )

    data class ParseResult(
        val entries: List<ParseEntry>,
        val unmatchedLines: List<String>,
        val truncatedLinesCount: Int = 0
    ) {
        val resolvedCards: List<RiftCard>
            get() = entries.flatMap { entry -> List(entry.quantity.coerceAtLeast(1)) { entry.card } }
    }

    fun export(deckName: String, entries: List<Pair<Int, RiftCard>>): String {
        val lines = entries
            .map { (qty, card) -> "${qty.coerceAtLeast(1)}x ${card.name} (${card.displayNumber})" }
            .sorted()
        return buildString {
            append("# ").append(deckName).append('\n')
            lines.forEach { append(it).append('\n') }
        }.trimEnd()
    }

    fun exportEntries(
        deckName: String,
        entries: List<DeckCardEntry>,
        format: DeckFormat = DeckFormat.CONSTRUCTED
    ): String = exportZonedCards(
        deckName = deckName,
        entries = entries.map { Triple(it.zone, it.quantity, it.item.card) },
        format = format
    )

    fun exportZonedCards(
        deckName: String,
        entries: List<Triple<DeckZone, Int, RiftCard>>,
        format: DeckFormat = DeckFormat.CONSTRUCTED
    ): String {
        if (format == DeckFormat.SINGLETON) {
            return export(deckName, entries.map { (_, qty, card) -> qty to card })
        }
        val byZone = entries
            .groupBy { it.first }
            .toSortedMap(compareBy { it.sortOrder })
        return buildString {
            append("# ").append(deckName).append(" (").append(format.shortLabel).append(")\n")
            for ((zone, zoneEntries) in byZone) {
                append("\n# Zone: ").append(zone.id).append(" (").append(zone.label).append(")\n")
                zoneEntries
                    .sortedWith(compareBy({ it.third.energy ?: Int.MAX_VALUE }, { it.third.name }))
                    .forEach { (_, qty, card) ->
                        append("${qty.coerceAtLeast(1)}x ${card.name} (${card.displayNumber})\n")
                    }
            }
        }.trimEnd()
    }

    fun exportMissingShoppingList(
        deckName: String,
        entries: List<DeckCardEntry>,
        displayCurrency: CurrencyPreference
    ): String {
        val missing = entries.mapNotNull { entry ->
            val owned = entry.item.totalQuantity.coerceAtLeast(0)
            val missingQty = (entry.quantity - owned).coerceAtLeast(0)
            if (missingQty <= 0) null else Triple(missingQty, entry.item.card, entry.item.catalogUnitPrice.unitPriceInDisplayCurrency)
        }
        if (missing.isEmpty()) {
            return "# $deckName\nAucune carte manquante !"
        }
        var totalEstimate = 0.0
        val lines = missing.map { (qty, card, unitPrice) ->
            if (unitPrice != null) {
                totalEstimate += unitPrice * qty
                "${qty}x ${card.name} (${card.displayNumber}) — ~${displayCurrency.format(unitPrice * qty)}"
            } else {
                "${qty}x ${card.name} (${card.displayNumber})"
            }
        }
        return buildString {
            append("# Achats manquants — ").append(deckName).append('\n')
            lines.forEach { append(it).append('\n') }
            if (totalEstimate > 0.0) {
                append("\nTotal estimé : ").append(displayCurrency.format(totalEstimate))
            }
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

        val resolved = ArrayList<ParseEntry>()
        val unmatched = ArrayList<String>()
        var processedLines = 0
        var truncatedLines = 0
        var activeZone: DeckZone? = null

        for (rawLine in rawText.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#") || trimmed.startsWith("//")) {
                parseZoneHeader(trimmed)?.let { activeZone = it }
                continue
            }
            if (processedLines >= MAX_LINES) {
                truncatedLines++
                continue
            }
            processedLines++

            val safeLine = trimmed.take(MAX_LINE_LENGTH)
            val qtyMatch = QTY_PREFIX_CAPTURE.find(safeLine)
            val parsedQty = qtyMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 99) ?: 1
            val withoutQty = if (qtyMatch != null) {
                safeLine.removeRange(qtyMatch.range).trim()
            } else {
                safeLine
            }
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
                val resolvedZone = activeZone ?: DeckZone.inferForCard(match)
                resolved.add(ParseEntry(card = match, quantity = parsedQty, zone = resolvedZone))
            }
        }

        return ParseResult(
            entries = resolved,
            unmatchedLines = unmatched,
            truncatedLinesCount = truncatedLines
        )
    }

    private fun parseZoneHeader(line: String): DeckZone? {
        val raw = ZONE_HEADER_PREFIX.matchEntire(line)?.groupValues?.getOrNull(1)?.trim() ?: return null
        val lower = raw.lowercase()
        return when {
            lower.startsWith("legend") -> DeckZone.LEGEND
            lower.startsWith("champion") -> DeckZone.CHAMPION
            lower.startsWith("main") -> DeckZone.MAIN
            lower.startsWith("rune") -> DeckZone.RUNES
            lower.startsWith("battlefield") -> DeckZone.BATTLEFIELDS
            lower.startsWith("side") -> DeckZone.SIDE
            else -> null
        }
    }
}
