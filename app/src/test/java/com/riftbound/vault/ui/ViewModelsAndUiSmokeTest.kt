package com.riftbound.vault.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.riftbound.vault.domain.model.CardCondition
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CardPrinting
import com.riftbound.vault.domain.model.CardWithCollection
import com.riftbound.vault.domain.model.CollectionSummary
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.DeckFormat
import com.riftbound.vault.domain.model.DeckWithStats
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.domain.model.ResalePrice
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.RiftDeck
import com.riftbound.vault.domain.model.RiftSet
import com.riftbound.vault.domain.model.SetCompletionEntry
import com.riftbound.vault.domain.model.SetCompletionMode
import com.riftbound.vault.domain.model.SetCompletionSummary
import com.riftbound.vault.ui.components.SearchAndFilterHeader
import com.riftbound.vault.ui.components.SetCompletionBottomSheet
import com.riftbound.vault.ui.screens.CatalogScreen
import com.riftbound.vault.ui.screens.CollectionScreen
import com.riftbound.vault.ui.screens.DecksScreen
import com.riftbound.vault.ui.theme.RiftboundVaultTheme
import com.riftbound.vault.ui.viewmodel.CatalogFilterState
import com.riftbound.vault.ui.viewmodel.SyncStatusState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ViewModelsAndUiSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `DecksScreen requires confirmation before deleting a specialized deck`() {
        var deletedId: String? = null
        val deck = DeckWithStats(
            deck = RiftDeck("d1", "Deck Vi", "Aggro", isGeneral = false, uniqueByCardName = true, createdAt = 1L, updatedAt = 1L),
            cards = emptyList(),
            totalCardsCount = 2,
            ownedUniqueCount = 1,
            estimatedTotalValue = 12.0,
            missingEstimatedCost = 4.0,
            displayCurrency = CurrencyPreference.EUR,
            hasConvertedPrices = false
        )

        composeRule.setContent {
            RiftboundVaultTheme {
                DecksScreen(
                    decks = listOf(deck),
                    onOpenDeck = {},
                    onCreateDeck = { _, _, _, _ -> },
                    onRenameDeck = { _, _, _, _, _ -> },
                    onDeleteDeck = { deletedId = it }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Supprimer Deck Vi").performClick()
        assertEquals(null, deletedId)
        composeRule.onNodeWithText("Supprimer ce deck ?").assertIsDisplayed()
        composeRule.onNodeWithText("Supprimer").performClick()
        assertEquals("d1", deletedId)
    }

    @Test
    fun `CollectionScreen shows tracked P L and USD conversion legend`() {
        val summary = CollectionSummary(
            totalCopies = 3,
            uniqueCards = 2,
            estimatedTotalValue = 100.0,
            totalInvestedValue = 20.0,
            trackedMarketValue = 25.0,
            trackedCopiesCount = 1,
            trackedHasConvertedPrices = true,
            pricedUniqueCards = 2,
            displayCurrency = CurrencyPreference.EUR,
            hasConvertedPrices = true,
            lastPriceSyncAt = 1_700_000_000_000L
        )

        composeRule.setContent {
            RiftboundVaultTheme {
                CollectionScreen(
                    summary = summary,
                    eurPerUsdRate = 0.92,
                    cards = emptyList<CardWithCollection>(),
                    filter = CatalogFilterState(),
                    sets = emptyList(),
                    domains = emptyList(),
                    rarities = emptyList(),
                    syncState = SyncStatusState(),
                    onFilterChange = {},
                    onCardClick = {},
                    onIncrementCard = {},
                    onDecrementCard = {},
                    onRefreshPrices = {},
                    onGoToCatalog = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithText("P/L suivi (1)", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("~ Prix converti depuis USD", substring = true).assertIsDisplayed()
    }

    @Test
    fun `SearchAndFilterHeader opens CardFilterBottomSheet, applies multi-filters, removes pills, and resets`() {
        var latestFilter = CatalogFilterState()
        val sets = listOf(RiftSet("s1", "OGN", "Origins", 298, null, emptyList(), null))

        composeRule.setContent {
            var filter by remember { mutableStateOf(CatalogFilterState()) }
            RiftboundVaultTheme {
                SearchAndFilterHeader(
                    filter = filter,
                    sets = sets,
                    domains = listOf("Fury", "Calm"),
                    rarities = listOf("Rare", "Epic"),
                    cardTypes = listOf("Champion", "Spell"),
                    showOwnershipFilter = true,
                    resultCount = 12,
                    onFilterChange = { transform ->
                        filter = transform(filter)
                        latestFilter = filter
                    }
                )
            }
        }

        // Quick 1-tap domain toggle
        composeRule.onNodeWithText("Fury").performClick()
        assertEquals(setOf("Fury"), latestFilter.selectedDomains)

        // Open advanced filter bottom sheet and select Type + Energy 3 (via semantics action for ModalBottomSheet dialog window in Robolectric)
        composeRule.onNodeWithContentDescription("Filtres avancés").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Filtres avancés").assertIsDisplayed()
        composeRule.onNodeWithText("Champion").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Énergie 3").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Afficher 12 cartes").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertEquals(setOf("Champion"), latestFilter.selectedCardTypes)
        assertEquals(setOf(3), latestFilter.selectedEnergies)

        // Removable pill removes Champion in 1 tap
        composeRule.onNodeWithContentDescription("Retirer le filtre Champion").performClick()
        composeRule.waitForIdle()
        assertTrue(latestFilter.selectedCardTypes.isEmpty())

        // Reset button clears remaining criteria
        composeRule.onNodeWithText("Effacer (2)").performClick()
        composeRule.waitForIdle()
        assertTrue(latestFilter.selectedDomains.isEmpty())
        assertTrue(latestFilter.selectedEnergies.isEmpty())
    }

    @Test
    fun `SetCompletionBottomSheet switches completion modes cleanly`() {
        var selectedMode = SetCompletionMode.STANDARD
        val summary = SetCompletionSummary(
            mode = SetCompletionMode.STANDARD,
            overallOwned = 10,
            overallTotal = 50,
            totalMissingValue = 120.0,
            entries = listOf(
                SetCompletionEntry("OGN", "Origins", SetCompletionMode.STANDARD, 10, 50, 35.0, 120.0)
            )
        )

        composeRule.setContent {
            RiftboundVaultTheme {
                SetCompletionBottomSheet(
                    summary = summary,
                    currency = CurrencyPreference.EUR,
                    onModeChange = { selectedMode = it },
                    onSelectMissingSet = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Progression par extension").assertIsDisplayed()
        composeRule.onNodeWithText("Playset 3x").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(SetCompletionMode.PLAYSET_3X, selectedMode)
    }

    @Test
    fun `RegionThemeGridSection selects theme and Mode Musee hides prices on Collection only`() {
        var chosenTheme = com.riftbound.vault.domain.model.RegionTheme.HEXTECH
        val sampleCard = CardWithCollection(
            card = RiftCard(
                id = "c1",
                riftboundId = "ogn-001",
                tcgplayerId = "1",
                setId = "OGN",
                setLabel = "Origins",
                collectorNumber = 1,
                name = "Garen",
                cleanName = "Garen",
                rarity = "Rare",
                cardType = "Unit",
                supertype = "Champion",
                domains = listOf("Order"),
                tags = listOf("Demacia"),
                energy = 5,
                might = 5,
                power = 1,
                rulesPlain = null,
                flavorText = "Pour Demacia !",
                imageUrl = "",
                artist = null,
                orientation = "portrait",
                isAlternateArt = false,
                isOvernumbered = false,
                isSignature = false,
                updatedOn = null,
                primaryRegion = "DEMACIA"
            ),
            ownedCopies = listOf(OwnedCopy("c1", CardPrinting.NORMAL, CardCondition.NM, CardLanguage.FR, 1, purchasePrice = null, updatedAt = 1L)),
            prices = listOf(ResalePrice("c1", "TCGCSV", CardPrinting.NORMAL, "EUR", 12.50, 12.50, 12.50, 15.0, null, null, 1L)),
            displayCurrency = CurrencyPreference.EUR,
            eurPerUsdRate = 0.92,
            isFavorite = true
        )
        val summary = CollectionSummary(
            uniqueCards = 1,
            totalCopies = 1,
            estimatedTotalValue = 12.50,
            pricedUniqueCards = 1,
            lastPriceSyncAt = null,
            displayCurrency = CurrencyPreference.EUR
        )

        composeRule.setContent {
            var currentTab by remember { mutableStateOf(0) }
            RiftboundVaultTheme(regionTheme = chosenTheme) {
                if (currentTab == 0) {
                    com.riftbound.vault.ui.components.RegionThemeGridSection(
                        selectedTheme = chosenTheme,
                        representativeArtworks = emptyMap(),
                        onSelectTheme = {
                            chosenTheme = it
                            currentTab = 1
                        }
                    )
                } else if (currentTab == 1) {
                    CollectionScreen(
                        summary = summary,
                        eurPerUsdRate = 0.92,
                        cards = listOf(sampleCard),
                        filter = CatalogFilterState(),
                        sets = emptyList(),
                        domains = listOf("Order"),
                        rarities = listOf("Rare"),
                        syncState = SyncStatusState(),
                        onFilterChange = {},
                        onCardClick = {},
                        onIncrementCard = {},
                        onDecrementCard = {},
                        onRefreshPrices = {},
                        onGoToCatalog = { currentTab = 2 },
                        onDismissBanner = {},
                        hidePrices = true
                    )
                } else {
                    CatalogScreen(
                        cards = listOf(sampleCard),
                        filter = CatalogFilterState(),
                        sets = emptyList(),
                        domains = listOf("Order"),
                        rarities = listOf("Rare"),
                        syncState = SyncStatusState(),
                        onFilterChange = {},
                        onCardClick = {},
                        onIncrementCard = {},
                        onDecrementCard = {},
                        onRetrySync = {},
                        onDismissBanner = {},
                        displayCurrency = CurrencyPreference.EUR
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Thème Demacia, clair").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(com.riftbound.vault.domain.model.RegionTheme.DEMACIA, chosenTheme)

        // CollectionScreen in Mode Musée hides prices and valuation
        composeRule.onNodeWithText("GALERIE DU COLLECTIONNEUR").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("12,50 €", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `SettingsScreen displays image storage metrics, cache limits, and clear confirmation dialog`() {
        var selectedLimit = com.riftbound.vault.domain.model.ImageCacheSizeLimit.MB_100
        var clearedConfirmed = false
        var clearedOfflineToo = false

        composeRule.setContent {
            RiftboundVaultTheme {
                com.riftbound.vault.ui.screens.SettingsScreen(
                    preferences = com.riftbound.vault.data.local.UserPreferences(imageCacheLimit = selectedLimit),
                    syncState = SyncStatusState(),
                    onSelectCurrency = {},
                    onSelectDefaultLanguage = {},
                    onSavePriceSource = { _, _, _ -> },
                    onSyncCatalog = {},
                    onSyncPrices = {},
                    onPrefetchImages = {},
                    onExportJson = { "" },
                    onImportJson = {},
                    onImportPriceSnapshotJson = {},
                    onNotifyMessage = { _, _ -> },
                    onDismissBanner = {},
                    imageStorageStats = com.riftbound.vault.domain.model.ImageStorageStats(
                        coilCacheBytes = 12L * 1024L * 1024L,
                        offlineVaultBytes = 3L * 1024L * 1024L,
                        offlineFileCount = 42,
                        maxCoilCacheBytes = selectedLimit.bytes
                    ),
                    onSelectImageCacheLimit = { selectedLimit = it },
                    onClearImageCache = { alsoOffline ->
                        clearedConfirmed = true
                        clearedOfflineToo = alsoOffline
                    }
                )
            }
        }

        composeRule.onNodeWithText("STOCKAGE & CACHE IMAGES").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("50 Mo").performScrollTo().performClick()
        assertEquals(com.riftbound.vault.domain.model.ImageCacheSizeLimit.MB_50, selectedLimit)

        composeRule.onNodeWithText("Vider le cache images").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vider le cache images ?").assertIsDisplayed()
        composeRule.onNodeWithText("Vider").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertTrue(clearedConfirmed)
        assertEquals(false, clearedOfflineToo)
    }
}
