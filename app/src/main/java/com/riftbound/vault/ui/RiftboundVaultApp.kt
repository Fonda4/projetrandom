@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.riftbound.vault.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.riftbound.vault.R
import com.riftbound.vault.di.AppContainer
import com.riftbound.vault.ui.components.FloatingHextechNavBar
import com.riftbound.vault.ui.components.FloatingNavTab
import com.riftbound.vault.ui.components.LocalAnimatedVisibilityScope
import com.riftbound.vault.ui.components.LocalSharedTransitionScope
import com.riftbound.vault.ui.screens.CardDetailScreen
import com.riftbound.vault.ui.screens.CatalogScreen
import com.riftbound.vault.ui.screens.CollectionScreen
import com.riftbound.vault.ui.screens.DeckDetailScreen
import com.riftbound.vault.ui.screens.DecksScreen
import com.riftbound.vault.ui.screens.SettingsScreen
import com.riftbound.vault.ui.theme.HextechGlassSurface
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.HextechNavy
import com.riftbound.vault.ui.viewmodel.CardDetailViewModel
import com.riftbound.vault.ui.viewmodel.DecksViewModel
import com.riftbound.vault.ui.viewmodel.MainViewModel
import com.riftbound.vault.ui.viewmodel.UiSnackbarEvent
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.merge

private enum class TopLevelTab(
    val route: String,
    val title: String,
    @param:DrawableRes val iconRes: Int? = null
) {
    COLLECTION("collection", "Classeur", R.drawable.ic_collections_bookmark),
    DECKS("decks", "Decks", R.drawable.ic_layers),
    CATALOG("catalog", "Catalogue", R.drawable.ic_catalog_grid),
    SETTINGS("settings", "Paramètres", null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiftboundVaultApp(container: AppContainer) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val chromeHazeState = rememberHazeState()

    val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(
            repository = container.collectionRepository,
            imagePrefetcher = container.imagePrefetcher
        )
    )
    val decksViewModel: DecksViewModel = viewModel(
        factory = DecksViewModel.Factory(container.collectionRepository)
    )

    LaunchedEffect(mainViewModel, decksViewModel) {
        merge(mainViewModel.snackbarEvents, decksViewModel.snackbarEvents).collect { event ->
            showAppSnackbar(snackbarHostState, event) { copy ->
                mainViewModel.restoreOwnedCopy(copy)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTab = TopLevelTab.entries.firstOrNull { it.route == currentRoute }

    val floatingTabs = remember {
        TopLevelTab.entries.map { FloatingNavTab(it.route, it.title, it.iconRes) }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        val navHostContent: @Composable (Modifier, Dp, Dp) -> Unit = { hostModifier, topPad, bottomPad ->
            SharedTransitionLayout(modifier = hostModifier) {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = TopLevelTab.COLLECTION.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(TopLevelTab.COLLECTION.route) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val summary by mainViewModel.collectionSummary.collectAsStateWithLifecycle()
                                val collectionCards by mainViewModel.collectionCards.collectAsStateWithLifecycle()
                                val collectionFilter by mainViewModel.collectionFilter.collectAsStateWithLifecycle()
                                val sets by mainViewModel.sets.collectAsStateWithLifecycle()
                                val domains by mainViewModel.availableDomains.collectAsStateWithLifecycle()
                                val rarities by mainViewModel.availableRarities.collectAsStateWithLifecycle()
                                val cardTypes by mainViewModel.availableCardTypes.collectAsStateWithLifecycle()
                                val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()
                                val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()

                                CollectionScreen(
                                    summary = summary,
                                    eurPerUsdRate = prefs.eurPerUsdRate,
                                    cards = collectionCards,
                                    filter = collectionFilter,
                                    sets = sets,
                                    domains = domains,
                                    rarities = rarities,
                                    cardTypes = cardTypes,
                                    syncState = syncState,
                                    onFilterChange = mainViewModel::updateCollectionFilter,
                                    onCardClick = { cardId -> navController.navigate("card/$cardId") },
                                    onIncrementCard = { card -> mainViewModel.adjustCardQuantity(card, +1) },
                                    onDecrementCard = { card -> mainViewModel.adjustCardQuantity(card, -1) },
                                    onRefreshPrices = { mainViewModel.syncPricesNow(force = true) },
                                    onGoToCatalog = { navigateToTab(TopLevelTab.CATALOG.route) },
                                    onDismissBanner = mainViewModel::clearBanner,
                                    topContentPadding = topPad,
                                    bottomContentPadding = bottomPad
                                )
                            }
                        }

                        composable(TopLevelTab.DECKS.route) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val decks by decksViewModel.decks.collectAsStateWithLifecycle()

                                DecksScreen(
                                    decks = decks,
                                    onOpenDeck = { deckId -> navController.navigate("deck/$deckId") },
                                    onCreateDeck = { name, desc, uniqueByName ->
                                        decksViewModel.createDeck(name, desc, uniqueByName)
                                    },
                                    onRenameDeck = decksViewModel::renameDeck,
                                    onDeleteDeck = decksViewModel::deleteDeck,
                                    topContentPadding = topPad,
                                    bottomContentPadding = bottomPad
                                )
                            }
                        }

                        composable(TopLevelTab.CATALOG.route) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val catalogCards by mainViewModel.catalogCards.collectAsStateWithLifecycle()
                                val catalogFilter by mainViewModel.catalogFilter.collectAsStateWithLifecycle()
                                val sets by mainViewModel.sets.collectAsStateWithLifecycle()
                                val domains by mainViewModel.availableDomains.collectAsStateWithLifecycle()
                                val rarities by mainViewModel.availableRarities.collectAsStateWithLifecycle()
                                val cardTypes by mainViewModel.availableCardTypes.collectAsStateWithLifecycle()
                                val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()

                                CatalogScreen(
                                    cards = catalogCards,
                                    filter = catalogFilter,
                                    sets = sets,
                                    domains = domains,
                                    rarities = rarities,
                                    cardTypes = cardTypes,
                                    syncState = syncState,
                                    onFilterChange = mainViewModel::updateCatalogFilter,
                                    onCardClick = { cardId -> navController.navigate("card/$cardId") },
                                    onIncrementCard = { card -> mainViewModel.adjustCardQuantity(card, +1) },
                                    onDecrementCard = { card -> mainViewModel.adjustCardQuantity(card, -1) },
                                    onRetrySync = mainViewModel::syncCatalogNow,
                                    onDismissBanner = mainViewModel::clearBanner,
                                    topContentPadding = topPad,
                                    bottomContentPadding = bottomPad
                                )
                            }
                        }

                        composable(TopLevelTab.SETTINGS.route) {
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
                                val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()

                                SettingsScreen(
                                    preferences = prefs,
                                    syncState = syncState,
                                    onSelectCurrency = mainViewModel::setCurrency,
                                    onSelectDefaultLanguage = mainViewModel::setDefaultCardLanguage,
                                    onSavePriceSource = mainViewModel::savePriceSourceConfig,
                                    onSyncCatalog = mainViewModel::syncCatalogNow,
                                    onSyncPrices = { mainViewModel.syncPricesNow(force = true) },
                                    onPrefetchImages = mainViewModel::prefetchOwnedImages,
                                    onExportJson = { mainViewModel.exportCollectionJson() },
                                    onImportJson = { json -> mainViewModel.importCollectionJson(json) },
                                    onImportPriceSnapshotJson = { json -> mainViewModel.importPriceSnapshotJson(json) },
                                    onNotifyMessage = mainViewModel::emitMessage,
                                    onDismissBanner = mainViewModel::clearBanner,
                                    topContentPadding = topPad,
                                    bottomContentPadding = bottomPad
                                )
                            }
                        }

                        composable(
                            route = "deck/{deckId}",
                            arguments = listOf(navArgument("deckId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val deckId = backStackEntry.arguments?.getString("deckId") ?: return@CompositionLocalProvider
                                val deckFlow = remember(deckId, decksViewModel) { decksViewModel.observeDeck(deckId) }
                                val deckStats by deckFlow.collectAsStateWithLifecycle(initialValue = null)
                                val allCardsForDecks by decksViewModel.allCatalogCards.collectAsStateWithLifecycle()
                                val sets by mainViewModel.sets.collectAsStateWithLifecycle()
                                val domains by mainViewModel.availableDomains.collectAsStateWithLifecycle()
                                val rarities by mainViewModel.availableRarities.collectAsStateWithLifecycle()
                                val cardTypes by mainViewModel.availableCardTypes.collectAsStateWithLifecycle()
                                val generalFilter by decksViewModel.generalDeckFilter.collectAsStateWithLifecycle()
                                val onlyOwnedInGeneral by decksViewModel.onlyOwnedInGeneral.collectAsStateWithLifecycle()
                                val generalDeckCards by decksViewModel.generalDeckCards.collectAsStateWithLifecycle()

                                DeckDetailScreen(
                                    deckStats = deckStats,
                                    allCatalogCards = allCardsForDecks,
                                    sets = sets,
                                    domains = domains,
                                    rarities = rarities,
                                    cardTypes = cardTypes,
                                    generalVisibleCards = generalDeckCards,
                                    generalFilter = generalFilter,
                                    onlyOwnedInGeneral = onlyOwnedInGeneral,
                                    onGeneralFilterChange = decksViewModel::updateGeneralDeckFilter,
                                    onOnlyOwnedInGeneralChange = decksViewModel::setOnlyOwnedInGeneral,
                                    onBack = { navController.popBackStack() },
                                    onCardClick = { cardId -> navController.navigate("card/$cardId") },
                                    onAddCardToDeck = { card -> decksViewModel.addCardToDeck(deckId, card) },
                                    onRemoveCardFromDeck = { cardId -> decksViewModel.removeCardFromDeck(deckId, cardId) },
                                    onIncrementOwned = { item -> mainViewModel.adjustCardQuantity(item, +1) },
                                    onDecrementOwned = { item -> mainViewModel.adjustCardQuantity(item, -1) },
                                    onExportDeckText = { decksViewModel.exportDeckAsText(deckId) },
                                    onImportDeckText = { rawText -> decksViewModel.importDeckFromText(deckId, rawText) },
                                    onNotifyMessage = { msg, isErr -> decksViewModel.showFeedback(msg, isErr) },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        composable(
                            route = "card/{cardId}",
                            arguments = listOf(navArgument("cardId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                val cardId = backStackEntry.arguments?.getString("cardId") ?: return@CompositionLocalProvider
                                val detailViewModel: CardDetailViewModel = viewModel(
                                    key = "detail_$cardId",
                                    factory = CardDetailViewModel.Factory(cardId, container.collectionRepository)
                                )
                                val detail by detailViewModel.cardDetail.collectAsStateWithLifecycle()
                                val detailPrefs by detailViewModel.preferences.collectAsStateWithLifecycle()
                                val specializedDecks by detailViewModel.specializedDecks.collectAsStateWithLifecycle()

                                LaunchedEffect(detailViewModel) {
                                    detailViewModel.snackbarEvents.collect { event ->
                                        showAppSnackbar(snackbarHostState, event) { copy ->
                                            detailViewModel.restoreCopy(copy)
                                        }
                                    }
                                }

                                CardDetailScreen(
                                    detail = detail,
                                    defaultCardLanguage = detailPrefs.defaultCardLanguage,
                                    specializedDecks = specializedDecks,
                                    onBack = { navController.popBackStack() },
                                    onAdjustCopy = { p, c, l, d -> detailViewModel.adjustCopy(p, c, l, d) },
                                    onSaveCopy = { p, c, l, q, price, currency ->
                                        detailViewModel.saveCopy(p, c, l, q, price, currency)
                                    },
                                    onAddToDeck = detailViewModel::addToSpecializedDeck,
                                    onRemoveFromDeck = detailViewModel::removeFromSpecializedDeck,
                                    onCreateAndAddDeck = detailViewModel::createDeckAndAddCard,
                                    onNotifyMessage = { msg, isErr -> mainViewModel.emitMessage(msg, isErr) },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }
                    }
                }
            }
        }

        if (currentTab != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            BrandLogoBadge(
                                size = 40.dp,
                                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                            )
                        }
                    ) {
                        TopLevelTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateToTab(tab.route) },
                                icon = { TabIcon(tab) },
                                label = { Text(tab.title) }
                            )
                        }
                    }
                }
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BrandLogoBadge(size = 32.dp)
                                    Text(
                                        text = when (currentTab) {
                                            TopLevelTab.COLLECTION -> "Riftbound Vault"
                                            TopLevelTab.DECKS -> "Mes Decks"
                                            TopLevelTab.CATALOG -> "Catalogue Riftbound"
                                            TopLevelTab.SETTINGS -> "Paramètres"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = HextechGoldLight
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .hazeBlur(
                                    input = HazeInput.Sources(chromeHazeState),
                                    style = HazeMaterials.thin(containerColor = HextechNavy)
                                )
                                .background(HextechGlassSurface.copy(alpha = 0.5f))
                        )
                    },
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (useNavigationRail) 12.dp else 90.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        navHostContent(
                            Modifier
                                .fillMaxSize()
                                .hazeSource(chromeHazeState),
                            innerPadding.calculateTopPadding(),
                            if (useNavigationRail) 24.dp else 108.dp
                        )

                        if (!useNavigationRail) {
                            FloatingHextechNavBar(
                                tabs = floatingTabs,
                                selectedRoute = currentRoute,
                                hazeState = chromeHazeState,
                                onSelectTab = ::navigateToTab,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        } else {
            // Detail routes manage their own TopAppBar, WindowInsets, and SnackbarHost without double Scaffold padding
            navHostContent(Modifier.fillMaxSize(), 0.dp, 24.dp)
        }
    }
}

@Composable
private fun BrandLogoBadge(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Image(
        painter = painterResource(R.drawable.ic_brand_emblem),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(HextechGoldLight.copy(alpha = 0.85f), Color(0xFF3EC6C1))
                    )
                ),
                shape
            )
    )
}

@Composable
private fun TabIcon(tab: TopLevelTab) {
    val res = tab.iconRes
    if (res != null) {
        Icon(painter = painterResource(res), contentDescription = null)
    } else {
        Icon(imageVector = Icons.Default.Settings, contentDescription = null)
    }
}

private suspend fun showAppSnackbar(
    snackbarHostState: SnackbarHostState,
    event: UiSnackbarEvent,
    onUndoCopy: (com.riftbound.vault.domain.model.OwnedCopy) -> Unit
) {
    val result = snackbarHostState.showSnackbar(
        message = event.message,
        actionLabel = event.actionLabel,
        withDismissAction = true,
        duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed && event.undoCopy != null) {
        onUndoCopy(event.undoCopy)
    }
}
