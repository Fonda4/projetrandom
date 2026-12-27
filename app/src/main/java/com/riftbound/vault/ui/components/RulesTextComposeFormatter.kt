package com.riftbound.vault.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.riftbound.vault.domain.model.RulesTextFormatter
import com.riftbound.vault.ui.theme.FoilPurple
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.RunicTeal
import com.riftbound.vault.ui.theme.TextSecondary

/**
 * Formateur Compose pour les règles de cartes avec styles riches.
 * Construit un [AnnotatedString] en enfatise les badges d'énergie/rune, mots-clés,
 * et met en italique le texte de rappel entre parenthèses.
 *
 * Utilise [RulesTextFormatter.format] pour le formatage de base (pur Kotlin),
 * puis applique les styles Compose.
 */
object RulesTextComposeFormatter {

    private val annotatedHighlightRegex = Regex(
        "(\\([^()]+\\)|\\[(?:Rune [^\\]]+|Fury|Calm|Mind|Body|Chaos|Order|\\d+)\\]|\\[[A-Z][a-zA-Z ]{1,24}\\]|\\u2694|\\u21B7)"
    )

    /**
     * Construit un [AnnotatedString] stylisé à partir du texte brut des règles.
     */
    fun formatAnnotated(raw: String?): AnnotatedString {
        val formatted = RulesTextFormatter.format(raw)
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
}
