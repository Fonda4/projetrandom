package com.riftbound.vault.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.Exhibition
import com.riftbound.vault.domain.model.ExhibitionCardEntry
import com.riftbound.vault.domain.model.ExhibitionDetail
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.ui.screens.ExhibitionDetailScreen
import com.riftbound.vault.ui.screens.ExhibitionEditorScreen
import com.riftbound.vault.ui.screens.ExhibitionsScreen
import com.riftbound.vault.ui.theme.RiftboundVaultTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExhibitionsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty museum shows collector call to action`() {
        composeRule.setContent {
            RiftboundVaultTheme {
                ExhibitionsScreen(
                    exhibitions = emptyList(),
                    onCreate = {},
                    onOpen = {}
                )
            }
        }

        composeRule.onNodeWithText("Ta collection peut devenir un musée.").assertIsDisplayed()
    }

    @Test
    fun `editor accepts a card in available and selected lists`() {
        val card = RiftCard(
            id = "c1",
            riftboundId = "ogn-001",
            tcgplayerId = null,
            setId = "OGN",
            setLabel = "Origins",
            collectorNumber = 1,
            name = "Carte test",
            cleanName = "Carte test",
            rarity = "Rare",
            cardType = "Unit",
            supertype = null,
            domains = listOf("Fury"),
            tags = emptyList(),
            energy = 1,
            might = 1,
            power = 1,
            rulesPlain = null,
            flavorText = "Légende",
            imageUrl = "",
            artist = "Artiste",
            orientation = "portrait",
            isAlternateArt = false,
            isOvernumbered = false,
            isSignature = false,
            updatedOn = null
        )
        val item = CardWithCollection(
            card = card,
            ownedCopies = emptyList(),
            prices = emptyList(),
            displayCurrency = CurrencyPreference.EUR,
            eurPerUsdRate = 0.92
        )
        val detail = ExhibitionDetail(
            exhibition = Exhibition(
                id = "e1",
                title = "Galerie",
                createdAt = 1L,
                updatedAt = 1L
            ),
            cards = listOf(ExhibitionCardEntry(card = card, position = 0))
        )

        composeRule.setContent {
            RiftboundVaultTheme {
                ExhibitionEditorScreen(
                    exhibitionId = "e1",
                    exhibition = detail,
                    catalogCards = listOf(item),
                    onBack = {},
                    onSave = { _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Ordre et couverture").assertIsDisplayed()
    }

    @Test
    fun `missing exhibition offers a way back`() {
        var backCount = 0
        composeRule.setContent {
            RiftboundVaultTheme {
                ExhibitionDetailScreen(
                    detail = null,
                    onBack = { backCount++ },
                    onEdit = {},
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("Exposition introuvable.").assertIsDisplayed()
        composeRule.onNodeWithText("Retour").performClick()
        assertEquals(1, backCount)
    }
}
