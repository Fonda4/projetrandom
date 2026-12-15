package com.riftbound.vault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTextFormatterTest {

    @Test
    fun `formats riftbound inline tokens case-insensitively and preserves acronyms`() {
        val raw = ":RB_ENERGY_2::RB_EXHAUST:: Give a unit +2 :RB_MIGHT: (While K.O. boosted, draw 1.)Your opponent discards 1 and pays :rb_rune_rainbow: or :rb_rune_fury:."
        val formatted = RulesTextFormatter.format(raw)
        assertEquals(
            "[2] ↷: Give a unit +2 ⚔ (While K.O. boosted, draw 1.) Your opponent discards 1 and pays [Rune ★] or [Fury].",
            formatted
        )
    }

    @Test
    fun `separates tokens glued to words and builds annotated and spoken forms`() {
        val raw = ":rb_energy_1:Draw 1 card. :rb_exhaust:Deal 2 :rb_might:."
        assertEquals("[1] Draw 1 card. ↷ Deal 2 ⚔.", RulesTextFormatter.format(raw))
        val annotated = RulesTextFormatter.formatAnnotated(raw)
        assertEquals("[1] Draw 1 card. ↷ Deal 2 ⚔.", annotated.text)
        assertTrue(annotated.spanStyles.isNotEmpty())
        val spoken = RulesTextFormatter.formatSpoken(raw)
        assertTrue(spoken.contains("1 énergie"))
        assertTrue(spoken.contains("épuiser"))
        assertTrue(spoken.contains("puissance"))
    }

    @Test
    fun `preserves newlines and handles null or blank`() {
        assertEquals("", RulesTextFormatter.format(null))
        assertEquals("", RulesTextFormatter.format("   "))
        assertEquals(
            "Line 1 +1 ⚔\nLine 2 ↷",
            RulesTextFormatter.format("Line 1 +1 :rb_might:\r\nLine 2 :rb_exhaust:")
        )
    }
}
