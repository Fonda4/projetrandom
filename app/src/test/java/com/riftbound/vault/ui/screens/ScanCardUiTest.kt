package com.riftbound.vault.ui.screens

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.riftbound.vault.data.scan.CardScanImageRecognizer
import com.riftbound.vault.domain.model.CardScanMatchResult
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.ui.theme.RiftboundVaultTheme
import com.riftbound.vault.ui.viewmodel.ScanCardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScanCardUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `scan screen offers both sources and opens a selected candidate`() {
        val card = card()
        val viewModel = ScanCardViewModel(FakeRecognizer()) {
            CardScanMatchResult.Ambiguous(listOf(card))
        }
        viewModel.processImage(Uri.parse("content://scan/test"))
        var selectedCardId: String? = null

        composeRule.setContent {
            RiftboundVaultTheme {
                ScanCardScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onCardSelected = { selectedCardId = it }
                )
            }
        }

        composeRule.onNodeWithText("Scanner une carte").assertIsDisplayed()
        composeRule.onNodeWithText("Prendre une photo").assertIsDisplayed()
        composeRule.onNodeWithText("Choisir dans la galerie").assertIsDisplayed()
        composeRule.onNodeWithText("Garen · OGN-001").performClick()
        assertEquals("c1", selectedCardId)
    }

    private class FakeRecognizer : CardScanImageRecognizer {
        override fun createCameraImageUri(): Uri = Uri.parse("content://scan/test")

        override suspend fun recognize(uri: Uri): String = "Garen"
    }

    private fun card() = RiftCard(
        id = "c1",
        riftboundId = "ogn-001-298",
        tcgplayerId = null,
        setId = "OGN",
        setLabel = "Origins",
        collectorNumber = 1,
        name = "Garen",
        cleanName = "Garen",
        rarity = "Rare",
        cardType = "Champion",
        supertype = null,
        domains = listOf("Order"),
        tags = emptyList(),
        energy = 5,
        might = 5,
        power = 1,
        rulesPlain = null,
        flavorText = null,
        imageUrl = "",
        artist = null,
        orientation = "portrait",
        isAlternateArt = false,
        isOvernumbered = false,
        isSignature = false,
        updatedOn = null
    )
}
