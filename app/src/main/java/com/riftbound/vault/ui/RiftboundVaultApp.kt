@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.riftbound.vault.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.riftbound.vault.R
import com.riftbound.vault.di.AppContainer
import com.riftbound.vault.domain.model.ExhibitionDetail
import com.riftbound.vault.domain.model.OwnedCopy
import com.riftbound.vault.ui.components.FloatingHextechNavBar
import com.riftbound.vault.ui.components.FloatingNavTab
import com.riftbound.vault.ui.components.ImageStorageUiConfig
import com.riftbound.vault.ui.components.LocalAnimatedVisibilityScope
import com.riftbound.vault.ui.components.LocalImageStorageConfig
import com.riftbound.vault.ui.components.LocalSharedTransitionScope
import com.riftbound.vault.ui.components.RegionCrestBadge
import com.riftbound.vault.ui.components.RegionMotifBackground
import com.riftbound.vault.ui.screens.CardDetailScreen
import com.riftbound.vault.ui.screens.CatalogScreen
import com.riftbound.vault.ui.screens.CollectionScreen
import com.riftbound.vault.ui.screens.DeckDetailScreen
import com.riftbound.vault.ui.screens.DecksScreen
import com.riftbound.vault.ui.screens.ExhibitionDetailScreen
import com.riftbound.vault.ui.screens.ExhibitionEditorScreen
import com.riftbound.vault.ui.screens.ExhibitionsScreen
import com.riftbound.vault.ui.screens.ScanCardScreen
import com.riftbound.vault.ui.screens.SettingsScreen
import com.riftbound.vault.ui.theme.regionChrome
import com.riftbound.vault.ui.viewmodel.CardDetailViewModel
import com.riftbound.vault.ui.viewmodel.DecksViewModel
import com.riftbound.vault.ui.viewmodel.ExhibitionsViewModel
import com.riftbound.vault.ui.viewmodel.MainViewModel
import com.riftbound.vault.ui.viewmodel.ScanCardViewModel
import com.riftbound.vault.ui.viewmodel.UiSnackbarEvent
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

private data class ExhibitionDetailLoadState(val detail: ExhibitionDetail?)

private enum class TopLevelTab(
    val route: AppRoute,
    val routeKey: String,
    val title: String,
    @param:DrawableRes val iconRes: Int? = null
) {
    COLLECTION(CollectionRoute, "collection", "Classeur", R.drawable.ic_collections_bookmark),
    DECKS(DecksRoute, "decks", "Decks", R.drawable.ic_layers),
    CATALOG(CatalogRoute, "catalog", "Catalogue", R.drawable.ic_catalog_grid),
    MUSEUM(ExhibitionsRoute, "museum", "Musée", R.drawable.ic_auto_awesome),
    SETTINGS(SettingsRoute, "settings", "Paramètres", null)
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
            imagePrefetcher = container.imagePrefetcher,
            networkMonitor = container.networkMonitor,
            imageCacheManager = container.imageCacheManager
        )
    )
    val decksViewModel: DecksViewModel = viewModel(
        factory = DecksViewModel.Factory(container.collectionRepository)
    )
    val exhibitionsViewModel: ExhibitionsViewModel = viewModel(
        factory = ExhibitionsViewModel.Factory(
            exhibitionRepository = container.exhibitionRepository,
            collectionRepository = container.collectionRepository
        )
    )
    val appPrefs by mainViewModel.preferences.collectAsStateWithLifecycle()
    val appOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val imageStorageConfig = remember(appPrefs.imageDataSaverEnabled, container.offlineCardImageStore, appOnline) {
        ImageStorageUiConfig(
            dataSaverEnabled = appPrefs.imageDataSaverEnabled,
            offlineStore = container.offlineCardImageStore,
            isOnline = appOnline
        )
    }

    LaunchedEffect(mainViewModel, decksViewModel, exhibitionsViewModel) {
        merge(
            mainViewModel.snackbarEvents,
            decksViewModel.snackbarEvents,
            exhibitionsViewModel.snackbarEvents
        ).collect { event ->
            showAppSnackbar(snackbarHostState, event) { copy ->
                mainViewModel.restoreOwnedCopy(copy)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val destination = navBackStackEntry?.destination
    val currentTab = TopLevelTab.entries.firstOrNull { tab ->
        destination?.hasRoute(tab.route::class) == true
    } ?: if (destination == null) TopLevelTab.COLLECTION else null

    val floatingTabs = remember {
        TopLevelTab.entries.map { FloatingNavTab(it.routeKey, it.title, it.iconRes) }
    }

    fun navigateToTab(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToTabKey(routeKey: String) {
        val target = TopLevelTab.entries.firstOrNull { it.routeKey == routeKey } ?: return
        navigateToTab(target.route)
    }

    fun goBackOrMuseums() {
        if (!navController.popBackStack()) {
            navController.navigate(ExhibitionsRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val useNavigationRail = with(density) { windowInfo.containerSize.width.toDp() } >= 600.dp
    val showTabChrome = currentTab != null

    CompositionLocalProvider(LocalImageStorageConfig provides imageStorageConfig) {
    Row(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = showTabChrome && useNavigationRail) {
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
                        selected = currentTab == tab,
                        onClick = { navigateToTab(tab.route) },
                        icon = { TabIcon(tab) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }

        Scaffold(
            topBar = {
                if (currentTab != null) {
                    val rootPrefs by mainViewModel.preferences.collectAsStateWithLifecycle()
                    val activeTheme = rootPrefs.regionTheme
                    val chrome = MaterialTheme.regionChrome
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .hazeBlur(
                                input = HazeInput.Sources(chromeHazeState),
                                style = HazeMaterials.thin(containerColor = chrome.headerGradientTop)
                            )
                            .background(chrome.glassSurface.copy(alpha = 0.72f))
                    ) {
                        RegionMotifBackground(
                            motifKind = chrome.motifKind,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.matchParentSize()
                        )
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
                                            TopLevelTab.MUSEUM -> "Musée"
                                            TopLevelTab.SETTINGS -> "Paramètres"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            actions = {
                                RegionCrestBadge(
                                    crestUrl = activeTheme.crestUrl,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                    size = 24.dp,
                                    contentDescription = "Emblème ${activeTheme.displayName}",
                                    modifier = Modifier.padding(end = 14.dp)
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            )
                        )
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(
                        bottom = if (showTabChrome) {
                            if (useNavigationRail) 12.dp else 94.dp
                        } else {
                            24.dp
                        }
                    )
                )
            },
            contentWindowInsets = if (showTabChrome) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
            modifier = Modifier.weight(1f)
        ) { innerPadding ->
            val topPad = if (showTabChrome) innerPadding.calculateTopPadding() else 0.dp
            val bottomPad = when {
                !showTabChrome -> 24.dp
                useNavigationRail -> innerPadding.calculateBottomPadding().coerceAtLeast(24.dp)
                else -> innerPadding.calculateBottomPadding() + 92.dp
            }

            Box(modifier = Modifier.fillMaxSize()) {
                // Single persistent SharedTransitionLayout across tabs and detail screens so hero animations always resolve
                SharedTransitionLayout(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(chromeHazeState)
                ) {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavHost(
                            navController = navController,
                            startDestination = CollectionRoute,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<CollectionRoute> {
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
                                    val setCompletion by mainViewModel.setCompletionSummary.collectAsStateWithLifecycle()
                                    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
                                    val selectedIds by mainViewModel.selectedCardIds.collectAsStateWithLifecycle()
                                    val spotlightCard by mainViewModel.spotlightCard.collectAsStateWithLifecycle()

                                    CollectionScreen(
                                        summary = summary,
                                        cards = collectionCards,
                                        filter = collectionFilter,
                                        sets = sets,
                                        domains = domains,
                                        rarities = rarities,
                                        cardTypes = cardTypes,
                                        syncState = syncState,
                                        setCompletionSummary = setCompletion,
                                        isOnline = isOnline,
                                        selectedCardIds = selectedIds,
                                        spotlightCard = spotlightCard,
                                        onToggleSelectCard = mainViewModel::toggleCardSelection,
                                        onClearSelection = mainViewModel::clearSelection,
                                        onBulkAdjustSelected = { delta -> mainViewModel.bulkAdjustSelected(delta) },
                                        onSetCompletionModeChange = mainViewModel::setSetCompletionMode,
                                        onSelectMissingSet = { setId ->
                                            mainViewModel.filterCatalogForMissingInSet(setId)
                                            navigateToTab(CatalogRoute)
                                        },
                                        onFilterChange = mainViewModel::updateCollectionFilter,
                                        onCardClick = { cardId -> navController.navigate(CardDetailRoute(cardId)) },
                                        onIncrementCard = { card -> mainViewModel.adjustCardQuantity(card, +1) },
                                        onDecrementCard = { card -> mainViewModel.adjustCardQuantity(card, -1) },
                                        onRefreshPrices = { mainViewModel.syncPricesNow(force = true) },
                                        onGoToCatalog = { navigateToTab(CatalogRoute) },
                                        onDismissBanner = mainViewModel::clearBanner,
                                        onScanCard = { navController.navigate(ScanCardRoute) },
                                        topContentPadding = topPad,
                                        bottomContentPadding = bottomPad
                                    )
                                }
                            }

                            composable<ExhibitionsRoute> {
                                val exhibitions by exhibitionsViewModel.exhibitions.collectAsStateWithLifecycle()
                                val exhibitionsLoaded by exhibitionsViewModel.exhibitionsLoaded.collectAsStateWithLifecycle()
                                ExhibitionsScreen(
                                    exhibitions = exhibitions,
                                    isLoading = !exhibitionsLoaded,
                                    onCreate = { navController.navigate(ExhibitionCreateRoute) },
                                    onOpen = { exhibitionId ->
                                        navController.navigate(ExhibitionDetailRoute(exhibitionId))
                                    },
                                    topContentPadding = topPad,
                                    bottomContentPadding = bottomPad
                                )
                            }

                            composable<ExhibitionDetailRoute> { backStackEntry ->
                                val args = backStackEntry.toRoute<ExhibitionDetailRoute>()
                                val detailFlow = remember(args.exhibitionId, exhibitionsViewModel) {
                                    exhibitionsViewModel.observeExhibition(args.exhibitionId)
                                }
                                val detailState by remember(detailFlow) {
                                    detailFlow.map { ExhibitionDetailLoadState(it) }
                                }.collectAsStateWithLifecycle(initialValue = null)
                                val detail = detailState?.detail
                                if (detailState == null) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    ExhibitionDetailScreen(
                                        detail = detail,
                                        onBack = ::goBackOrMuseums,
                                        onEdit = {
                                            navController.navigate(ExhibitionEditRoute(args.exhibitionId))
                                        },
                                        onDelete = {
                                            exhibitionsViewModel.deleteExhibition(args.exhibitionId) {
                                                goBackOrMuseums()
                                            }
                                        }
                                    )
                                }
                            }

                            composable<ExhibitionCreateRoute> {
                                val catalogCards by exhibitionsViewModel.catalogCards.collectAsStateWithLifecycle()
                                val isSaving by exhibitionsViewModel.isSaving.collectAsStateWithLifecycle()
                                ExhibitionEditorScreen(
                                    exhibitionId = null,
                                    exhibition = null,
                                    catalogCards = catalogCards,
                                    isSaving = isSaving,
                                    onBack = ::goBackOrMuseums,
                                    onSave = { title, description, cardIds, coverCardId ->
                                        exhibitionsViewModel.createExhibition(
                                            title = title,
                                            description = description,
                                            cardIds = cardIds,
                                            coverCardId = coverCardId,
                                            onCreated = { goBackOrMuseums() }
                                        )
                                    }
                                )
                            }

                            composable<ExhibitionEditRoute> { backStackEntry ->
                                val args = backStackEntry.toRoute<ExhibitionEditRoute>()
                                val detailFlow = remember(args.exhibitionId, exhibitionsViewModel) {
                                    exhibitionsViewModel.observeExhibition(args.exhibitionId)
                                }
                                val detailState by remember(detailFlow) {
                                    detailFlow.map { ExhibitionDetailLoadState(it) }
                                }.collectAsStateWithLifecycle(initialValue = null)
                                val detail = detailState?.detail
                                val catalogCards by exhibitionsViewModel.catalogCards.collectAsStateWithLifecycle()
                                val isSaving by exhibitionsViewModel.isSaving.collectAsStateWithLifecycle()
                                if (detailState == null) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else if (detail != null) {
                                    ExhibitionEditorScreen(
                                        exhibitionId = args.exhibitionId,
                                        exhibition = detail,
                                        catalogCards = catalogCards,
                                        isSaving = isSaving,
                                        onBack = ::goBackOrMuseums,
                                        onSave = { title, description, cardIds, coverCardId ->
                                            exhibitionsViewModel.updateExhibition(
                                                exhibitionId = args.exhibitionId,
                                                title = title,
                                                description = description,
                                                cardIds = cardIds,
                                                coverCardId = coverCardId,
                                                onUpdated = { goBackOrMuseums() }
                                            )
                                        }
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Exposition introuvable.")
                                        TextButton(onClick = ::goBackOrMuseums) {
                                            Text("Retour")
                                        }
                                    }
                                }
                            }

                            composable<DecksRoute> {
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    val decks by decksViewModel.decks.collectAsStateWithLifecycle()

                                    DecksScreen(
                                        decks = decks,
                                        onOpenDeck = { deckId -> navController.navigate(DeckDetailRoute(deckId)) },
                                        onCreateDeck = { name, desc, uniqueByName, fmt ->
                                            decksViewModel.createDeck(name, desc, uniqueByName, fmt)
                                        },
                                        onRenameDeck = { deckId, name, desc, uniqueByName, fmt ->
                                            decksViewModel.renameDeck(deckId, name, desc, uniqueByName, fmt)
                                        },
                                        onDeleteDeck = decksViewModel::deleteDeck,
                                        topContentPadding = topPad,
                                        bottomContentPadding = bottomPad
                                    )
                                }
                            }

                            composable<CatalogRoute> {
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    val catalogCards by mainViewModel.catalogCards.collectAsStateWithLifecycle()
                                    val catalogFilter by mainViewModel.catalogFilter.collectAsStateWithLifecycle()
                                    val sets by mainViewModel.sets.collectAsStateWithLifecycle()
                                    val domains by mainViewModel.availableDomains.collectAsStateWithLifecycle()
                                    val rarities by mainViewModel.availableRarities.collectAsStateWithLifecycle()
                                    val cardTypes by mainViewModel.availableCardTypes.collectAsStateWithLifecycle()
                                    val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()
                                    val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
                                    val setCompletion by mainViewModel.setCompletionSummary.collectAsStateWithLifecycle()
                                    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
                                    val selectedIds by mainViewModel.selectedCardIds.collectAsStateWithLifecycle()
                                    val regionShowcases by mainViewModel.regionShowcases.collectAsStateWithLifecycle()
                                    val championShowcases by mainViewModel.championShowcases.collectAsStateWithLifecycle()
                                    val spotlightCard by mainViewModel.spotlightCard.collectAsStateWithLifecycle()

                                    CatalogScreen(
                                        cards = catalogCards,
                                        filter = catalogFilter,
                                        sets = sets,
                                        domains = domains,
                                        rarities = rarities,
                                        cardTypes = cardTypes,
                                        syncState = syncState,
                                        setCompletionSummary = setCompletion,
                                        isOnline = isOnline,
                                        selectedCardIds = selectedIds,
                                        regionShowcases = regionShowcases,
                                        championShowcases = championShowcases,
                                        spotlightCard = spotlightCard,
                                        onToggleSelectCard = mainViewModel::toggleCardSelection,
                                        onClearSelection = mainViewModel::clearSelection,
                                        onBulkAdjustSelected = { delta -> mainViewModel.bulkAdjustSelected(delta) },
                                        onSetCompletionModeChange = mainViewModel::setSetCompletionMode,
                                        onSelectMissingSet = mainViewModel::filterCatalogForMissingInSet,
                                        onQuickAddBoosterNumbers = mainViewModel::quickAddBoosterCardNumbers,
                                        onFilterChange = mainViewModel::updateCatalogFilter,
                                        onCardClick = { cardId -> navController.navigate(CardDetailRoute(cardId)) },
                                        onIncrementCard = { card -> mainViewModel.adjustCardQuantity(card, +1) },
                                        onDecrementCard = { card -> mainViewModel.adjustCardQuantity(card, -1) },
                                        onRetrySync = mainViewModel::syncCatalogNow,
                                        onDismissBanner = mainViewModel::clearBanner,
                                        onScanCard = { navController.navigate(ScanCardRoute) },
                                        topContentPadding = topPad,
                                        bottomContentPadding = bottomPad
                                    )
                                }
                            }

                            composable<SettingsRoute> {
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
                                    val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()
                                    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
                                    val regionArtworks by mainViewModel.regionRepresentativeArtworks.collectAsStateWithLifecycle()
                                    val storageStats by mainViewModel.imageStorageStats.collectAsStateWithLifecycle()

                                    SettingsScreen(
                                        preferences = prefs,
                                        syncState = syncState,
                                        isOnline = isOnline,
                                        regionRepresentativeArtworks = regionArtworks,
                                        onSelectRegionTheme = mainViewModel::updateRegionTheme,
                                        imageStorageStats = storageStats,
                                        onRefreshImageStorageStats = mainViewModel::refreshImageStorageStats,
                                        onSelectImageCacheLimit = mainViewModel::updateImageCacheLimit,
                                        onToggleImageDataSaver = mainViewModel::updateImageDataSaverEnabled,
                                        onClearImageCache = mainViewModel::clearImageCache,
                                        onSelectCurrency = mainViewModel::setCurrency,
                                        onSelectDefaultLanguage = mainViewModel::setDefaultCardLanguage,
                                        onSelectValuationBasis = mainViewModel::setValuationBasis,
                                        onSetManualFxRate = mainViewModel::setManualFxRate,
                                        onResetManualFxRate = mainViewModel::resetManualFxRate,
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

                            composable<DeckDetailRoute> { backStackEntry ->
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    val args = backStackEntry.toRoute<DeckDetailRoute>()
                                    val deckId = args.deckId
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
                                        onCardClick = { cardId -> navController.navigate(CardDetailRoute(cardId)) },
                                        onAddCardToDeck = { card, zone -> decksViewModel.addCardToDeck(deckId, card, zone) },
                                        onRemoveCardFromDeck = { entry -> decksViewModel.removeCardFromDeck(deckId, entry) },
                                        onSetDeckCardQuantityOrZone = { cid, qty, zone ->
                                            decksViewModel.setDeckCardQuantityOrZone(deckId, cid, qty, zone)
                                        },
                                        onSwitchCardVariant = { oldId, newCard ->
                                            decksViewModel.switchCardVariantInDeck(deckId, oldId, newCard)
                                        },
                                        onExportMissingShoppingList = decksViewModel::exportMissingShoppingList,
                                        onIncrementOwned = { item -> mainViewModel.adjustCardQuantity(item, +1) },
                                        onDecrementOwned = { item -> mainViewModel.adjustCardQuantity(item, -1) },
                                        onExportDeckText = { decksViewModel.exportDeckAsText(deckId) },
                                        onImportDeckText = { rawText -> decksViewModel.importDeckFromText(deckId, rawText) },
                                        onNotifyMessage = { msg, isErr -> decksViewModel.showFeedback(msg, isErr) },
                                        snackbarHostState = snackbarHostState
                                    )
                                }
                            }

                            composable<ScanCardRoute> {
                                val scanViewModel: ScanCardViewModel = viewModel(
                                    factory = ScanCardViewModel.Factory(
                                        repository = container.collectionRepository,
                                        recognizer = container.cardScanImageProcessor
                                    )
                                )
                                ScanCardScreen(
                                    viewModel = scanViewModel,
                                    onBack = { navController.popBackStack() },
                                    onCardSelected = { cardId -> navController.navigate(CardDetailRoute(cardId)) }
                                )
                            }

                            composable<CardDetailRoute> { backStackEntry ->
                                CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                                    val args = backStackEntry.toRoute<CardDetailRoute>()
                                    val cardId = args.cardId
                                    val detailViewModel: CardDetailViewModel = viewModel(
                                        key = "detail_$cardId",
                                        factory = CardDetailViewModel.Factory(cardId, container.collectionRepository)
                                    )
                                    val detail by detailViewModel.cardDetail.collectAsStateWithLifecycle()
                                    val detailPrefs by detailViewModel.preferences.collectAsStateWithLifecycle()
                                    val sets by detailViewModel.sets.collectAsStateWithLifecycle()
                                    val priceHistory by detailViewModel.priceHistory.collectAsStateWithLifecycle()
                                    val watchlistAlerts by detailViewModel.watchlistAlerts.collectAsStateWithLifecycle()
                                    val specializedDecks by detailViewModel.specializedDecks.collectAsStateWithLifecycle()
                                    val relatedCards by detailViewModel.relatedCards.collectAsStateWithLifecycle()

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
                                        sets = sets,
                                        priceHistory = priceHistory,
                                        watchlistAlerts = watchlistAlerts,
                                        relatedCards = relatedCards,
                                        onBack = { navController.popBackStack() },
                                        onToggleFavorite = detailViewModel::toggleFavorite,
                                        onUpdateJournalNote = detailViewModel::updateJournalNote,
                                        onAdjustCopy = { p, c, l, d -> detailViewModel.adjustCopy(p, c, l, d) },
                                        onSaveCopy = { p, c, l, q, price, currency ->
                                            detailViewModel.saveCopy(p, c, l, q, price, currency)
                                        },
                                        onUpsertWatchlistAlert = detailViewModel::upsertWatchlistAlert,
                                        onDeleteWatchlistAlert = detailViewModel::deleteWatchlistAlert,
                                        onSearchTagOrArtist = { query ->
                                            mainViewModel.searchCatalogByTagOrArtist(query)
                                            navController.popBackStack(CollectionRoute, inclusive = false)
                                            navigateToTab(CatalogRoute)
                                        },
                                        onFilterByRegion = { region ->
                                            mainViewModel.filterCatalogByRegion(region)
                                            navController.popBackStack(CollectionRoute, inclusive = false)
                                            navigateToTab(CatalogRoute)
                                        },
                                        onFilterByChampion = { champ ->
                                            mainViewModel.filterCatalogByChampion(champ)
                                            navController.popBackStack(CollectionRoute, inclusive = false)
                                            navigateToTab(CatalogRoute)
                                        },
                                        onOpenCard = { targetId -> navController.navigate(CardDetailRoute(targetId)) },
                                        onAddToDeck = { did, dname -> detailViewModel.addToSpecializedDeck(did, dname) },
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

                if (currentTab != null && !useNavigationRail) {
                    FloatingHextechNavBar(
                        tabs = floatingTabs,
                        selectedRoute = currentTab.routeKey,
                        hazeState = chromeHazeState,
                        onSelectTab = ::navigateToTabKey,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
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
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.secondary
                        )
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
    onUndoCopy: (OwnedCopy) -> Unit
) {
    val result = snackbarHostState.showSnackbar(
        message = event.message,
        actionLabel = event.actionLabel,
        withDismissAction = true,
        duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed) {
        if (event.undoCopy != null) {
            onUndoCopy(event.undoCopy)
        } else {
            event.onAction?.invoke()
        }
    }
}
