package com.riftbound.vault.ui.screens

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.riftbound.vault.ui.components.formatDate
import com.riftbound.vault.ui.theme.RiftboundVaultTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CardJournalUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `journal section displays acquisition date and saves edited note`() {
        val acquiredAt = 123L
        var savedNote: String? = null
        composeRule.setContent {
            RiftboundVaultTheme {
                JournalSection(
                    cardId = "c1",
                    note = "Note existante",
                    acquiredAt = acquiredAt,
                    onSave = { savedNote = it }
                )
            }
        }

        composeRule.onNodeWithText("JOURNAL DE LA CARTE").assertIsDisplayed()
        composeRule.onNodeWithText("Date d’acquisition : ${formatDate(acquiredAt)}").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Nouvelle note")
        composeRule.onNodeWithText("Enregistrer la note").performClick()

        assertEquals("Nouvelle note", savedNote)
    }
}
