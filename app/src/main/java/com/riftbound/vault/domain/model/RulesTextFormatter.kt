package com.riftbound.vault.domain.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.theme.TextSecondary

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

    private val annotatedHighlightRegex = Regex(
        "(\\([^()]+\\)|\\[(?:Rune [^\\]]+|Fury|Calm|Mind|Body|Chaos|Order|\\d+)\\]|\\[[A-Z][a-zA-Z ]{1,24}\\]|\\u2694|\\u21B7)"
    )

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
     * Builds a rich [AnnotatedString] emphasizing energy/rune badges, keywords, and italicizing
     * parenthetical reminder text.
     */
    fun formatAnnotated(raw: String?): AnnotatedString {
        val formatted = format(raw)
        if (formatted.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            var cursor = 0
            for (match in annotatedHighlightRegex.findAll(formatted)) {
                val range = match.range
                if (range.first > cursor) {
                    append(formatted.substring(cursor, range.first))
                }
                val token = match.value
                val style = when {
                    token.startsWith("(") && token.endsWith(")") -> SpanStyle(
                        fontStyle = FontStyle.Italic,
                        color = TextSecondary
                    )
                    token == "⚔" || token == "↷" -> SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = HextechGoldLight
                    )
                    token.startsWith("[Rune") -> SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = FoilPurple
                    )
                    token == "[Fury]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF87171))
                    token == "[Calm]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80))
                    token == "[Mind]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFF60A5FA))
                    token == "[Body]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFFB923C))
                    token == "[Chaos]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFC084FC))
                    token == "[Order]" -> SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFFACC15))
                    token.startsWith("[") && token.endsWith("]") && token.drop(1).dropLast(1).all { it.isDigit() } ->
                        SpanStyle(fontWeight = FontWeight.Bold, color = RunicTeal)
                    else -> SpanStyle(fontWeight = FontWeight.SemiBold, color = HextechGoldLight)
                }
                pushStyle(style)
                append(token)
                pop()
                cursor = range.last + 1
            }
            if (cursor < formatted.length) {
                append(formatted.substring(cursor))
            }
        }
    }

    /**
     * Accessible spoken representation for TalkBack screen readers.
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
