# Riftbound Vault — V1.1 (`v1.1.0`)

Application Android (**Kotlin / Jetpack Compose / Material 3 / Room v5 / Coil 3 / Vico 3.4 / WorkManager**) conçue pour cataloguer sa collection de cartes **Riftbound: League of Legends TCG**, estimer sa valeur de revente en temps réel et construire ses decks avec des analytics dédiés.

---

## Aperçu visuel (`v1.1.0`)

<table>
  <tr>
    <td align="center"><img src="docs/images/collection.png" width="210" alt="Classeur & Valeur" /><br /><sub><b>Classeur & Valorisation</b></sub></td>
    <td align="center"><img src="docs/images/catalog.png" width="210" alt="Catalogue 1 842 cartes" /><br /><sub><b>Catalogue (1 842+ cartes)</b></sub></td>
    <td align="center"><img src="docs/images/card-detail.png" width="210" alt="Fiche 3D & Watchlist" /><br /><sub><b>Fiche 3D & Quick Actions</b></sub></td>
    <td align="center"><img src="docs/images/set-completion.png" width="210" alt="Complétion par extension" /><br /><sub><b>Complétion par extension</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/deck-detail.png" width="210" alt="Decks & Analytics" /><br /><sub><b>Decks, Zones & Analytics</b></sub></td>
    <td align="center"><img src="docs/images/simulator.png" width="210" alt="Simulateur main de départ" /><br /><sub><b>Simulateur hypergéométrique</b></sub></td>
    <td align="center"><img src="docs/images/settings.png" width="210" alt="Paramètres & Base de prix" /><br /><sub><b>Paramètres & Valorisation</b></sub></td>
    <td align="center"></td>
  </tr>
</table>

---

## Nouveautés V1.1 (`v1.1.0`)

### 1. Catalogue complet, Fusion TCGCSV multi-sets & Saisie rapide
- **Catalogue unifié (`1 842+` cartes / `15` extensions)** : synchronisation **Riftcodex API** + fusion **par carte** sur l'ensemble des groupes **TCGCSV** (catégorie `89`) incluant la résolution des `tcgplayerId` sur *Vendetta (`VEN`)* et la détection fine des variantes (`Signature`, `Overnumbered`, `Alternate Art`).
- **Suivi de complétion par extension** : modes **Standard**, **Master Set** et **Playset 3x** avec calcul du coût restant et filtre 1-tap vers les cartes manquantes.
- **Sélection multiple & Saisie Booster** : appui long pour sélectionner plusieurs cartes et ajuster par lot (`+1`/`−1` Normal ou Foil), et dialogue **Saisie rapide par n° (Booster)** sur le catalogue complet.
- **Filtres & tris avancés enrichis** : recherche sur le nom, numéro, **artiste** et **texte d'ambiance (*flavor*)**, filtres **Might**, **Power**, **Mots-clés** canoniques, **Surplus 3x+**, et tris **Might ↓** / **ROI % ↓**.

### 2. Valorisation pro, Historique 90 jours & Alertes Watchlist
- **Base de valorisation & Liquidité** : choix entre **Prix marché**, **Prix minimum**, **Dernière vente** ou **Livré (avec port)** (`directLowPrice` inclus), calcul P/L & ROI par variante, et badge d'alerte sur les cartes peu liquides.
- **Historique & Snapshots locaux (Room v5)** : courbe Vico d'évolution des prix sur 90 jours par carte, historique de valeur du portefeuille, et tendances **7 jours** (*same-printing* & multi-jours).
- **Alertes de prix (Watchlist)** : seuils configurables par finition (`Normal` / `Foil`) et direction (`≤` / `≥`), vérifiés à chaque synchro avec notification locale (**Android 13+ `POST_NOTIFICATIONS`** à la demande).
- **Résilience hors-ligne & Taux de change** : bannière d'état réseau (`NetworkMonitor`), double source FX (**Frankfurter API** + repli **open.er-api.com**), et barre d'actions rapides portrait (`− / xN / +`) sous la carte 3D.

### 3. Decks Hybrides, Zones, Simulateur & Performance
- **Formats & Zones (repères indicatifs)** : prise en charge **Singleton** et **Construit** (`1–3x+`) avec **6 zones** (*Main Deck*, *Legend*, *Champion*, *Runes*, *Battlefields*, *Sideboard*), export/import `# Zone:` et export **Liste d'achats** des cartes manquantes.
- **Simulateur de main de départ** : tirage d'échantillon interactif avec mulligan et probabilités **hypergéométriques** indicatives.
- **Confort de deckbuilding** : sélecteur rapide de variante en place, badge de partage entre decks, Snackbar *Annuler* au retrait, et précalculs optimisés hors thread principal.

### 4. Architecture, UI WCAG AA & Qualité technique
- **SDK 37 & Navigation Type-Safe** : `targetSdk = 37`, Navigation Compose typée (`@Serializable AppRoute`), transitions *SharedElement* persistantes, contraste **WCAG AA ≥ 4,5:1**, gestes 3 boutons pris en charge, et défilement fluide (`60 Hz` conflated sur `Interactive3DCard`, préchargement Coil ciblant le disque).
- **CI & Vérifications** : workflow [Android CI](.github/workflows/ci.yml), **47/47** tests unitaires / Room / Compose UI (**10** suites, `0` échec), **`0`** erreur Android Lint, APK Release minifié R8 (`~2,91 Mio`).

<details>
<summary>Socle V1 conservé (Logo Arcane Vibrant, 3D, Filtres & Sécurité)</summary>

- **Identité visuelle & 3D** : éventail de 3 cartes aux couleurs des Domaines (*Calm*, *Mind*, *Fury*), carte 3D gyroscopique/tactile, vitrine Classeur 3D, verre dépoli **Haze 2.2** et shimmers **Compose Shimmer 1.5**.
- **Données & Sécurité** : chiffrement **AES-256-GCM (Android Keystore)** de la clé proxy, HTTPS strict (`network_security_config.xml`), validation stricte des URLs (`ProxyConfigValidator`, `MarketplaceLinks`), lectures bornées (`SafeJsonFileReader` `5 Mio`, `HttpClientHelper` `15 Mio`) et snapshots JSON/CDP.

</details>

---

## Installer l'application (`v1.1.0`)

1. Rendez-vous dans l'onglet [**Releases**](../../releases/tag/v1.1.0) du dépôt GitHub.
2. Téléchargez **`RiftboundVault-v1.1.0.apk`** sur votre appareil Android (Android 8.0 / API 26 minimum — mise à niveau sans perte depuis la V1.0 grâce à la migration Room `4 → 5`).
3. Autorisez l'installation depuis cette source si demandé par Android, puis ouvrez **Riftbound Vault**.

---

## Compiler depuis les sources

Prérequis : JDK 17+, Android SDK (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`).

```powershell
# Compiler l'APK Debug
.\gradlew.bat assembleDebug --no-daemon

# Compiler l'APK Release minifié (R8 + shrinkResources)
.\gradlew.bat assembleRelease --no-daemon

# Exécuter les 47 tests unitaires, Room & Compose UI (Robolectric)
.\gradlew.bat testDebugUnitTest --no-daemon

# Vérifier Android Lint
.\gradlew.bat lintDebug --no-daemon
```

---

## Architecture du code

```text
app/src/main/java/com/riftbound/vault/
├── domain/model/        # Modèles purs, CardFilterEngine, DeckAnalyticsCalculator,
│                        # PriceValuationCalculator, SetCompletionCalculator,
│                        # OpeningHandSimulator, DeckTextCodec, RulesTextFormatter
├── data/
│   ├── local/           # Room Database (v5, migrations 1→5), DAOs, Entities,
│   │                    # SecretKeyStore (AES-256-GCM), SafeJsonFileReader, Prefs
│   ├── remote/          # HybridCatalogDataSource (Riftcodex + TCGCSV multi-sets),
│   │                    # PriceDataSource, ExchangeRateDataSource, NetworkMonitor
│   ├── repository/      # CollectionRepository, CollectionBackupManager,
│   │                    # PriceHistoryRecorder, TcgcsvLegacyReconciler
│   └── image/           # CardImageLoader & CardImagePrefetcher (Coil 3)
├── worker/              # PriceSyncWorker (WorkManager), WatchlistNotificationHelper
└── ui/
    ├── AppRoutes.kt     # Routes Compose @Serializable & RiftboundVaultApp
    ├── theme/           # Theme.kt (Hextech AA) & DomainTheme.kt (Arcane Vibrant)
    ├── components/      # FloatingHextechNavBar (Haze), Interactive3DCard, BinderFlipPager,
    │                    # CardFilterBottomSheet, VicoCharts, DeckAnalyticsCard,
    │                    # SetCompletionComponents, CardArtworkImage, CardSkeletonGrid
    ├── screens/         # CollectionScreen, CatalogScreen, DecksScreen, DeckDetailScreen,
    │                    # CardDetailScreen (+ Dialogs / PriceComponents), SettingsScreen
    └── viewmodel/       # MainViewModel, DecksViewModel, CardDetailViewModel
```

---

## Mention légale (Riot Games)

*Riftbound Vault* est un projet communautaire non officiel créé conformément à la politique **Legal Jibber Jabber** de Riot Games. Riot Games ne cautionne ni ne sponsorise ce projet. *Riftbound*, *League of Legends* et tous les visuels associés sont des marques déposées ou droits d'auteur de Riot Games, Inc.
