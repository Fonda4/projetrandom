package com.riftbound.vault.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.riftbound.vault.R
import com.riftbound.vault.data.local.ProxyConfigValidator
import com.riftbound.vault.data.local.SafeJsonFileReader
import com.riftbound.vault.data.local.UserPreferences
import com.riftbound.vault.data.remote.suspendRunCatching
import com.riftbound.vault.domain.model.CardLanguage
import com.riftbound.vault.domain.model.CurrencyPreference
import com.riftbound.vault.domain.model.ImageCacheSizeLimit
import com.riftbound.vault.domain.model.ImageStorageStats
import com.riftbound.vault.domain.model.PriceSourceMode
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.domain.model.ValuationBasis
import com.riftbound.vault.domain.model.formatByteSize
import com.riftbound.vault.ui.components.RegionThemeGridSection
import com.riftbound.vault.ui.components.SyncStatusBanner
import com.riftbound.vault.ui.components.formatTimestamp
import com.riftbound.vault.ui.theme.regionChrome
import com.riftbound.vault.ui.viewmodel.SyncStatusState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    syncState: SyncStatusState,
    onSelectCurrency: (CurrencyPreference) -> Unit,
    onSelectDefaultLanguage: (CardLanguage) -> Unit,
    onSavePriceSource: (PriceSourceMode, String, String) -> Unit,
    onSyncCatalog: () -> Unit,
    onSyncPrices: () -> Unit,
    onPrefetchImages: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onImportPriceSnapshotJson: (String) -> Unit,
    onNotifyMessage: (message: String, isError: Boolean) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true,
    onSelectValuationBasis: (ValuationBasis) -> Unit = {},
    onSetManualFxRate: (String) -> Unit = {},
    onResetManualFxRate: () -> Unit = {},
    regionRepresentativeArtworks: Map<RegionTheme, RiftCard> = emptyMap(),
    onSelectRegionTheme: (RegionTheme) -> Unit = {},
    onToggleHideCollectionPrices: (Boolean) -> Unit = {},
    imageStorageStats: ImageStorageStats = ImageStorageStats(),
    onRefreshImageStorageStats: () -> Unit = {},
    onSelectImageCacheLimit: (ImageCacheSizeLimit) -> Unit = {},
    onToggleImageDataSaver: (Boolean) -> Unit = {},
    onClearImageCache: (Boolean) -> Unit = {},
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 104.dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }

    var selectedMode by remember { mutableStateOf(preferences.priceSourceMode) }
    var proxyUrl by remember { mutableStateOf(preferences.customProxyBaseUrl) }
    var proxyApiKey by remember { mutableStateOf(preferences.customProxyApiKey) }
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var showAdvancedImport by rememberSaveable { mutableStateOf(false) }
    var showFxDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshImageStorageStats()
    }

    LaunchedEffect(
        preferences.priceSourceMode,
        preferences.customProxyBaseUrl,
        preferences.customProxyApiKey
    ) {
        selectedMode = preferences.priceSourceMode
        proxyUrl = preferences.customProxyBaseUrl
        proxyApiKey = preferences.customProxyApiKey
    }

    val proxyUrlError = remember(proxyUrl, selectedMode) {
        if (selectedMode == PriceSourceMode.CUSTOM_PROXY && proxyUrl.isBlank()) {
            "Saisissez l'URL HTTPS de votre proxy."
        } else if (selectedMode == PriceSourceMode.CUSTOM_PROXY && proxyUrl.isNotBlank()) {
            runCatching { ProxyConfigValidator.validateBaseUrl(proxyUrl) }
                .exceptionOrNull()?.localizedMessage
        } else {
            null
        }
    }

    val hasUnsavedProxyChanges = selectedMode != preferences.priceSourceMode ||
        proxyUrl.trim().trimEnd('/') != preferences.customProxyBaseUrl ||
        proxyApiKey.trim() != preferences.customProxyApiKey

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                suspendRunCatching {
                    val json = onExportJson()
                    SafeJsonFileReader.writeUtf8ToUri(context, uri, json)
                }.onSuccess {
                    onNotifyMessage("Sauvegarde JSON enregistrée avec succès.", false)
                }.onFailure { e ->
                    onNotifyMessage("Échec de l'export : ${e.localizedMessage ?: "erreur d'écriture"}", true)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                suspendRunCatching {
                    SafeJsonFileReader.readTextFromUri(context, uri)
                }.onSuccess { content ->
                    if (content.isNotBlank()) {
                        onImportJson(content)
                    } else {
                        onNotifyMessage("Le fichier sélectionné est vide.", true)
                    }
                }.onFailure { e ->
                    onNotifyMessage("Lecture impossible : ${e.localizedMessage ?: "erreur fichier"}", true)
                }
            }
        }
    }

    val importPriceSnapshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                suspendRunCatching {
                    SafeJsonFileReader.readTextFromUri(context, uri)
                }.onSuccess { content ->
                    if (content.isNotBlank()) {
                        onImportPriceSnapshotJson(content)
                    } else {
                        onNotifyMessage("Le fichier snapshot est vide.", true)
                    }
                }.onFailure { e ->
                    onNotifyMessage("Lecture snapshot impossible : ${e.localizedMessage ?: "erreur fichier"}", true)
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = topContentPadding, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SyncStatusBanner(syncState = syncState, onDismiss = onDismissBanner, isOnline = isOnline)

            // Regional Runeterra Theme (Settings-only entry point)
            SettingsCard(title = "THÈME DE RÉGION (RUNETERRA)") {
                Text(
                    text = "Personnalisez l'interface selon votre région favorite. Les couleurs des Domaines (Fury, Calm, Mind, Body, Chaos, Order) restent identiques.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RegionThemeGridSection(
                    selectedTheme = preferences.regionTheme,
                    representativeArtworks = regionRepresentativeArtworks,
                    onSelectTheme = onSelectRegionTheme
                )
            }

            // Mode Musée (Collection-only price hiding)
            SettingsCard(title = "MODE MUSÉE SUR LE CLASSEUR") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Masquer les prix et le ROI dans le Classeur",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Transforme votre Classeur en galerie de collectionneur sans cotations ni P/L. Les prix restent affichés dans le Catalogue, les Decks et la Fiche carte.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.hideCollectionPrices,
                        onCheckedChange = onToggleHideCollectionPrices,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // Currency & Valuation Basis
            SettingsCard(title = "DEVISE, CHANGE & VALORISATION") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurrencyPreference.entries.forEach { currency ->
                        FilterChip(
                            selected = preferences.currency == currency,
                            onClick = { onSelectCurrency(currency) },
                            label = { Text("${currency.code} (${currency.symbol})") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "1 USD = ${String.format(locale, "%.4f", preferences.eurPerUsdRate)} EUR" +
                                if (preferences.manualFxOverride) " (manuel)" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "MàJ taux : ${formatTimestamp(preferences.lastFxSyncAt.takeIf { it > 0L }, locale)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showFxDialog = true }) {
                        Text("Régler taux")
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Base de calcul du portefeuille",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ValuationBasis.entries.forEach { basis ->
                        FilterChip(
                            selected = preferences.valuationBasis == basis,
                            onClick = { onSelectValuationBasis(basis) },
                            label = { Text(basis.label) }
                        )
                    }
                }
            }

            // Default Card Language
            SettingsCard(title = "LANGUE PAR DÉFAUT DES CARTES") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = preferences.defaultCardLanguage == lang,
                            onClick = { onSelectDefaultLanguage(lang) },
                            label = { Text("${lang.code} (${lang.label})") }
                        )
                    }
                }
                Text(
                    text = "Utilisée automatiquement lors des ajouts rapides (+1) et pré-sélectionnée dans le formulaire de variante.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Sync & Cache
            SettingsCard(title = "SYNCHRONISATION & CACHE HORS-LIGNE") {
                Text(
                    text = "Catalogue des cartes : ${formatTimestamp(preferences.lastCatalogSyncAt.takeIf { it > 0L }, locale)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Dernière mise à jour des prix : ${formatTimestamp(preferences.lastPriceSyncAt.takeIf { it > 0L }, locale)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSyncCatalog,
                        enabled = !syncState.isSyncingCatalog,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sync Catalogue")
                    }
                    Button(
                        onClick = onSyncPrices,
                        enabled = !syncState.isSyncingPrices,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Actualiser Prix")
                    }
                }
                OutlinedButton(
                    onClick = onPrefetchImages,
                    enabled = !syncState.isPrefetchingImages,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Télécharger mon classeur & favoris (hors-ligne)")
                }
            }

            // Image Storage & Cache Optimization
            SettingsCard(title = "STOCKAGE & CACHE IMAGES") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cache images",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${formatByteSize(imageStorageStats.coilCacheBytes, locale)} / ${preferences.imageCacheLimit.label}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { imageStorageStats.coilUsageFraction },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Coffre hors-ligne (classeur & favoris) : ${formatByteSize(imageStorageStats.offlineVaultBytes, locale)} (${imageStorageStats.offlineFileCount} image(s) WebP)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Mode économie de stockage",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Charge des miniatures WebP (~27 Ko) dans les grilles tout en conservant la HD WebP en Fiche carte & 3D.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.imageDataSaverEnabled,
                        onCheckedChange = onToggleImageDataSaver,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Text(
                    text = "Plafond du cache disque",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImageCacheSizeLimit.entries.forEach { limit ->
                        FilterChip(
                            selected = preferences.imageCacheLimit == limit,
                            onClick = { onSelectImageCacheLimit(limit) },
                            label = { Text(limit.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showClearCacheDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Vider le cache images")
                }
            }

            // Price Source & Advanced Manual Import
            SettingsCard(title = "SOURCE DES PRIX DE REVENTE") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PriceSourceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (selectedMode == PriceSourceMode.CUSTOM_PROXY) {
                    OutlinedTextField(
                        value = proxyUrl,
                        onValueChange = { proxyUrl = it },
                        label = { Text("URL HTTPS du proxy (ex. https://api.mondomaine.com)") },
                        isError = proxyUrlError != null,
                        supportingText = proxyUrlError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proxyApiKey,
                        onValueChange = { proxyApiKey = it },
                        label = { Text("Clé API x-api-key (chiffrée via Android Keystore)") },
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    painter = painterResource(
                                        if (showApiKey) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                                    ),
                                    contentDescription = if (showApiKey) "Masquer la clé API" else "Afficher la clé API"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Récupère gratuitement les cours quotidiens TCGplayer (Catégorie 89 - Riftbound) sans aucune clé API.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasUnsavedProxyChanges) {
                    Text(
                        text = "Modifications non enregistrées",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = { onSavePriceSource(selectedMode, proxyUrl, proxyApiKey) },
                    enabled = proxyUrlError == null && hasUnsavedProxyChanges,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enregistrer la source")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvancedImport = !showAdvancedImport }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avancé : import manuel de cotations",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { showAdvancedImport = !showAdvancedImport }) {
                        Text(if (showAdvancedImport) "Masquer" else "Afficher")
                    }
                }

                if (showAdvancedImport) {
                    OutlinedButton(
                        onClick = { importPriceSnapshotLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Importer un relevé de prix (.json)")
                    }
                    Text(
                        text = "Compatible avec les exports JSON au format proxy (frais de port inclus, annonces actives et dernière vente ; limite 5 Mo, UTF-8 / UTF-16).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Backup
            SettingsCard(title = "SAUVEGARDE DE LA COLLECTION") {
                Text(
                    text = "Exportez ou restaurez votre classeur et vos decks au format JSON (fichier local, limite 5 Mo).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("riftbound_vault_backup.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Exporter JSON")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Importer JSON")
                    }
                }
            }

            // Legal (Riot Games Legal Jibber Jabber + Third-Party Attributions)
            SettingsCard(title = "MENTIONS LÉGALES & SOURCES") {
                Text(
                    text = "Riftbound Vault a été créé conformément à la politique « Legal Jibber Jabber » de Riot Games en utilisant des éléments appartenant à Riot Games. Riot Games ne cautionne ni ne sponsorise ce projet. League of Legends, Riftbound et Riot Games sont des marques déposées de Riot Games, Inc.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Données de catalogue, cours de marché et taux de change issus de Riftcodex, TCGCSV (TCGplayer), Frankfurter (BCE) et ExchangeRate-API. Les emblèmes régionaux de Runeterra proviennent de universe.leagueoflegends.com (usage non commercial).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showFxDialog) {
        var rateInput by remember { mutableStateOf(preferences.eurPerUsdRate.toString()) }
        AlertDialog(
            onDismissRequest = { showFxDialog = false },
            title = { Text("Taux de change USD → EUR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saisissez un taux personnalisé ou rétablissez la mise à jour automatique.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it },
                        label = { Text("1 USD en EUR (ex. 0.92)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetManualFxRate(rateInput)
                        showFxDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Appliquer")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (preferences.manualFxOverride) {
                        TextButton(
                            onClick = {
                                onResetManualFxRate()
                                showFxDialog = false
                            }
                        ) {
                            Text("Auto")
                        }
                    }
                    TextButton(onClick = { showFxDialog = false }) { Text("Fermer") }
                }
            }
        )
    }

    if (showClearCacheDialog) {
        var alsoClearOffline by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("Vider le cache images ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Supprime les miniatures et images HD temporaires (${formatByteSize(imageStorageStats.coilCacheBytes, locale)}). Elles seront re-téléchargées à la demande.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (imageStorageStats.offlineFileCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoClearOffline = !alsoClearOffline }
                        ) {
                            Checkbox(
                                checked = alsoClearOffline,
                                onCheckedChange = { alsoClearOffline = it }
                            )
                            Text(
                                text = "Vider aussi le coffre hors-ligne (${formatByteSize(imageStorageStats.offlineVaultBytes, locale)})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearImageCache(alsoClearOffline)
                        showClearCacheDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Vider")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.regionChrome.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
            content()
        }
    }
}
