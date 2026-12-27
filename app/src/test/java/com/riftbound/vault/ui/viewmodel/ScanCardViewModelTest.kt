package com.riftbound.vault.ui.viewmodel

import android.app.Application
import android.net.Uri
import com.riftbound.vault.data.scan.CardScanImageRecognizer
import com.riftbound.vault.domain.model.CardScanMatchResult
import com.riftbound.vault.domain.model.RiftCard
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScanCardViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `matched card emits one navigation event`() = runTest {
        val card = card()
        val viewModel = ScanCardViewModel(FakeRecognizer("OGN-001")) {
            CardScanMatchResult.Matched(card)
        }
        val events = mutableListOf<String>()
        val collection = backgroundScope.launch(Dispatchers.Unconfined) {
            viewModel.cardMatched.collect { events += it }
        }

        viewModel.processImage(Uri.parse("content://scan/test"))

        assertEquals(listOf("c1"), events)
        assertFalse(viewModel.uiState.value.isProcessing)
        collection.cancel()
    }

    @Test
    fun `ambiguous scan exposes candidates without navigation`() = runTest {
        val card = card()
        val viewModel = ScanCardViewModel(FakeRecognizer("Garen")) {
            CardScanMatchResult.Ambiguous(listOf(card))
        }
        val events = mutableListOf<String>()
        val collection = backgroundScope.launch(Dispatchers.Unconfined) {
            viewModel.cardMatched.collect { events += it }
        }

        viewModel.processImage(Uri.parse("content://scan/test"))

        assertTrue(events.isEmpty())
        assertEquals(listOf("c1"), viewModel.uiState.value.candidates.map { it.id })
        assertFalse(viewModel.uiState.value.isProcessing)
        collection.cancel()
    }

    @Test
    fun `unreadable image exposes an error and stops processing`() = runTest {
        val viewModel = ScanCardViewModel(FakeRecognizer(error = IOException("boom"))) {
            CardScanMatchResult.NotFound
        }

        viewModel.processImage(Uri.parse("content://scan/test"))

        assertNotNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isProcessing)
    }

    @Test
    fun `blank OCR text exposes a readable error`() = runTest {
        val viewModel = ScanCardViewModel(FakeRecognizer("")) {
            CardScanMatchResult.Empty
        }

        viewModel.processImage(Uri.parse("content://scan/test"))

        assertNotNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isProcessing)
    }

    private class FakeRecognizer(
        private val text: String = "",
        private val error: Exception? = null
    ) : CardScanImageRecognizer {
        override fun createCameraImageUri(): Uri = Uri.parse("content://scan/test")

        override suspend fun recognize(uri: Uri): String {
            error?.let { throw it }
            return text
        }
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
