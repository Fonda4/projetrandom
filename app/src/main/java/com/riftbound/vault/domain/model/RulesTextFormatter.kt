package com.riftbound.vault.domain.model

/**
 * Formateur pur de texte pour les règles de cartes.
 * Ne dépend pas de Compose — uniquement du Kotlin pur.
 * Pour le rendu Compose avec styles, utiliser RulesTextComposeFormatter.
 */
object RulesTextFormatter {
    private val mightRegex = Regex(":rb_might:", RegexOption.IGNORE_CASE)
    private val exhaustRegex = Regex(":rb_exhaust:", RegexOption.IGNORE_CASE)
    private val energyRegex = Regex(":rb_energy_([a-zA-Z0-9_]+):", RegexOption.IGNORE_CASE)
    private val runeRegex = Regex(":rb_rune_([a-zA-Z0-9_]+):", RegexOption.IGNORE_CASE)
    private val genericTokenRegex = Regex(":rb_([a-zA-Z0-9_]+):", RegexOption.IGNORE_CASE)

    private val gluedClosingParenRegex = Regex("\\)([\\p{Lu}\\[])")
    // Avoid breaking dotted acronyms like U.S. or K.O.
    private val gluedSentencePunctRegex = Regex("(?<!\\b[A-Z])([.!?])([\\p{Lu}])")
    private val adjacentTokensRegex = Regex("(\\]|\\u2694|\\u21B7)(?=\\[|\\u2694|\\u21B7)")
    private val tokenGluedToWordRegex = Regex("(\\]|\\u2694|\\u21B7)([\\p{L}])")
    private val multiSpaceRegex = Regex("[ \\t]{2,}")

    private val runeLabels = mapOf(
        "rainbow" to "[Rune ★]",
        "fury" to "[Fury]",
        "red" to "[Fury]",
        "calm" to "[Calm]",
        "green" to "[Calm]",
        "mind" to "[Mind]",
        "blue" to "[Mind]",
        "body" to "[Body]",
        "orange" to "[Body]",
        "chaos" to "[Chaos]",
        "purple" to "[Chaos]",
        "order" to "[Order]",
        "yellow" to "[Order]"
    )

    /**
     * Formate le texte brut des règles en texte lisible.
     * Remplace les tokens (:rb_might:, :rb_exhaust:, etc.) par des symboles lisibles.
     */
    fun format(raw: String?): String {
        if (raw.isNullOrBlank()) return ""

        var text = raw.replace("\r\n", "\n")

        text = mightRegex.replace(text, "⚔")
        text = exhaustRegex.replace(text, "↷")

        text = energyRegex.replace(text) { match ->
            "[${match.groupValues[1].uppercase()}]"
        }

        text = runeRegex.replace(text) { match ->
            val key = match.groupValues[1].lowercase()
            runeLabels[key] ?: "[Rune ${formatLabel(key)}]"
        }

        text = genericTokenRegex.replace(text) { match ->
            "[${formatLabel(match.groupValues[1])}]"
        }

        text = adjacentTokensRegex.replace(text, "$1 ")
        text = tokenGluedToWordRegex.replace(text, "$1 $2")
        text = gluedClosingParenRegex.replace(text, ") $1")
        text = gluedSentencePunctRegex.replace(text, "$1 $2")

        return text.lines()
            .joinToString("\n") { line ->
                multiSpaceRegex.replace(line, " ").trim()
            }
            .trim()
    }

    /**
     * Representation orale accessible pour TalkBack screen readers.
     */
    fun formatSpoken(raw: String?): String {
        val formatted = format(raw)
        if (formatted.isEmpty()) return ""
        return formatted
            .replace("⚔", " puissance ")
            .replace("↷", " épuiser ")
            .replace("[Rune ★]", " rune multicolore ")
            .replace(Regex("\\[(\\d+)\\]"), " $1 énergie ")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    private fun formatLabel(token: String): String {
        return token.split('_')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.lowercase().replaceFirstChar { it.uppercase() }
            }
    }
}
