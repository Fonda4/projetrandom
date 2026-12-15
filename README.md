# Riftbound Vault — V1.2 (`v1.2.0`)

Application Android (**Kotlin / Jetpack Compose / Material 3 / Room v6 / Coil 3 / Vico 3.4 / WorkManager**) conçue pour les **joueurs, collectionneurs et passionnés de Runeterra** autour de **Riftbound: League of Legends TCG** — alliant personnalisation par région, galerie sans prix (*Mode Musée*), fiche univers & variantes, et suivi complet des cotes et decks.

---

## Galerie des 10 thèmes Runeterra (`v1.2.0`)

<p align="center">
  <img src="docs/images/v12_themes_gallery.png" width="100%" alt="Galerie des 10 thèmes Runeterra (Hextech, Ixtal, Ionia, Freljord, Demacia Clair, Îles Obscures, Noxus, Shurima, Néant, Targon)" />
</p>

## Aperçu des fonctionnalités (`v1.2.0`)

<table>
  <tr>
    <td align="center"><img src="docs/images/v12_collection_musee.png" width="210" alt="Demacia Clair & Mode Musée" /><br /><sub><b>Demacia Clair & Mode Musée</b></sub></td>
    <td align="center"><img src="docs/images/v12_demacia_catalog.png" width="210" alt="Catalogue Demacia Clair (prix visibles)" /><br /><sub><b>Catalogue (prix conservés)</b></sub></td>
    <td align="center"><img src="docs/images/v12_catalog_regions.png" width="210" alt="Exploration par Régions & Champions" /><br /><sub><b>Explorer : Régions & Champions</b></sub></td>
    <td align="center"><img src="docs/images/v12_card_detail_fan.png" width="210" alt="Fiche Carte Fan (Région, Univers, Variantes)" /><br /><sub><b>Fiche Carte : ❤️, Région & Univers</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/v12_card_detail_bottom.png" width="210" alt="Variantes, Prix & Cartes liées" /><br /><sub><b>Variantes, Prix & Cartes liées</b></sub></td>
    <td align="center"><img src="docs/images/v12_settings_themes.png" width="210" alt="Sélecteur de thème Runeterra" /><br /><sub><b>Sélecteur 10 thèmes (Paramètres)</b></sub></td>
    <td align="center"><img src="docs/images/deck-detail.png" width="210" alt="Decks & Analytics" /><br /><sub><b>Decks, Couverture & Analytics</b></sub></td>
    <td align="center"><img src="docs/images/simulator.png" width="210" alt="Simulateur main de départ" /><br /><sub><b>Simulateur hypergéométrique</b></sub></td>
  </tr>
</table>

---

## Nouveautés V1.2 (`v1.2.0`)

### 1. 10 Thèmes régionaux de Runeterra (Paramètres uniquement)
- **9 régions + Hextech (défaut)** : **Hextech**, **Ixtal**, **Ionia**, **Freljord**, **Demacia (Thème Clair — Marbre Pétricite, Bleu Roi & Or)**, **Îles Obscures**, **Noxus**, **Shurima**, **Néant** et **Targon**.
- **Sélecteur exclusif dans `Paramètres`** : grille de vignettes illustrées dynamiquement par les cartes du catalogue Room + **emblèmes officiels Riot Games** (`universe.leagueoflegends.com`, mis en cache disque par Coil 3 avec fallback vectoriel hors-ligne).
- **Contraste WCAG AA vérifié par test unitaire (`RegionThemeContrastTest`)** : `>= 4,5:1` pour tous les textes et `>= 3,0:1` pour les bordures/composants sur chacun des 10 thèmes (y compris **Demacia Clair** et le zoom 3D plein écran sur fond sombre).
- **Transitions fluides & Domaines invariants** : animation des couleurs (`300 ms`) sans recréer l'Activity ni casser les `SharedTransitionLayout` ; les 6 couleurs sémantiques de **Domaine** (*Fury*, *Calm*, *Mind*, *Body*, *Chaos*, *Order*) restent inchangées.
- **Identité d'en-tête** : motif géométrique subtil en `Canvas` (`RegionMotifBackground`) et emblème discret de la région active dans la `TopAppBar`.

### 2. Mode Musée & Refonte « Fan du jeu »
- **Mode Musée (`Masquer les prix et le ROI dans le Classeur`)** : transforme le **Classeur** (`CollectionScreen`, vitrine 3D et barre de complétion) en galerie de collectionneur (*« GALERIE DU COLLECTIONNEUR »*) sans aucune cotation ni P/L, tout en laissant les prix visibles dans le **Catalogue**, les **Decks** et la **Fiche carte**.
- **Coups de cœur ❤️ (Room v6 + Sauvegarde JSON v3)** : bascule ❤️ sur la fiche carte, badge sur la grille, filtre rapide **Favoris**, et migration `MIGRATION_5_6` rétrocompatible.
- **Bannière Classeur illustrée** : met en avant l'artwork de votre coup de cœur ❤️ le plus récent (ou votre pièce maîtresse) — touchez la bannière pour faire défiler vos favoris.
- **Exploration Catalogue par Régions & Champions** : tiroir compact `Explorer : Régions (13) | Champions` illustré par les artworks et emblèmes, plus états vides/synchro illustrés par une carte aléatoire et son texte d'ambiance.
- **Fiche Carte enrichie** : badge de **région** cliquable avec emblème, puces **Champion / Tags / Artiste** cliquables, encart dédié **Univers & Règles** (*flavor text* + illustrateur), **Galerie des Variantes**, et carrousels **Cartes liées** (*Même Champion*, *Même Région*, *Même Artiste*).
- **Decks illustrés** : couverture visuelle automatique basée sur la **Légende** ou le **Champion** principal et badge de **région dominante**.

### 3. Qualité & Vérifications
- **Tests & Lint** : **53/53** tests unitaires, Room (`MIGRATION_1_6`) & Compose UI (Robolectric) répartis sur **11 suites**, **`0`** erreur Android Lint, **`0`** warning Kotlin.
- **Audit Qualité (`/app-quality-auditor`)** : score **`9,2 / 10`**, **`0`** blocant P0, **`0`** problème majeur P1.

<details>
<summary>Socle V1.0 & V1.1 conservé (Catalogue 1 842+ cartes, 3D, Valorisation, Decks & Sécurité)</summary>

- **Catalogue unifié (`1 842+` cartes / `15` extensions)** : synchronisation **Riftcodex API** + fusion **TCGCSV** (catégorie `89`), résolution des variantes (*Signature*, *Overnumbered*, *Alternate Art*), complétion **Standard / Master Set / Playset 3x**, sélection multiple et saisie rapide Booster.
- **Valorisation pro, Historique 90j & Watchlist** : 4 bases de valorisation, P/L & ROI par variante, courbes **Vico 3.4**, alertes de prix locales (**WorkManager** + notifications), et double source FX (**Frankfurter** / **open.er-api.com**).
- **Decks Hybrides & Simulateur** : formats **Singleton** & **Construit** (`6` zones), import/export `# Zone:`, liste d'achats manquante, et simulateur hypergéométrique.
- **Sécurité & 3D** : carte 3D gyroscopique/tactile (`60 Hz`), **AES-256-GCM (Android Keystore)**, HTTPS strict, `SafeJsonFileReader` (`5 Mio`), `targetSdk = 37`, navigation 3 boutons compatible.

</details>

---

## Installer l'application (`v1.2.0`)

1. Rendez-vous dans l'onglet [**Releases**](../../releases/tag/v1.2.0) du dépôt GitHub.
2. Téléchargez **`RiftboundVault-v1.2.0.apk`** sur votre appareil Android (Android 8.0 / API 26 minimum — mise à niveau sans perte depuis V1.0/V1.1 grâce aux migrations Room `1 → 6`).
3. Autorisez l'installation depuis cette source si demandé par Android, puis ouvrez **Riftbound Vault**.

---

## Compiler depuis les sources

Prérequis : JDK 17+, Android SDK (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`).

```powershell
# Compiler l'APK Debug
.\gradlew.bat assembleDebug --no-daemon

# Compiler l'APK Release minifié (R8 + shrinkResources)
.\gradlew.bat assembleRelease --no-daemon

# Exécuter les 53 tests unitaires, Room & Compose UI (Robolectric)
.\gradlew.bat testDebugUnitTest --no-daemon

# Vérifier Android Lint
.\gradlew.bat lintDebug --no-daemon
```

---

## Architecture du code

```text
app/src/main/java/com/riftbound/vault/
├── domain/model/        # Modèles purs, RegionTheme & RuneterraRegionCatalog,
│                        # CardFilterEngine (Régions/Champions/Favoris/Liées),
│                        # DeckAnalyticsCalculator, PriceValuationCalculator, etc.
├── data/
│   ├── local/           # Room Database (v6, MIGRATION_1_2 → MIGRATION_5_6), FavoriteDao,
│   │                    # SecretKeyStore (AES-256-GCM), SafeJsonFileReader, Prefs
│   ├── remote/          # HybridCatalogDataSource (Riftcodex + TCGCSV multi-sets),
│   │                    # PriceDataSource, ExchangeRateDataSource, NetworkMonitor
│   ├── repository/      # CollectionRepository, CollectionBackupManager (v3 + favoris),
│   │                    # PriceHistoryRecorder, TcgcsvLegacyReconciler
│   └── image/           # CardImageLoader & CardImagePrefetcher (Coil 3 + emblèmes)
├── worker/              # PriceSyncWorker (WorkManager), WatchlistNotificationHelper
└── ui/
    ├── AppRoutes.kt     # Routes Compose @Serializable & RiftboundVaultApp
    ├── theme/           # RegionPalettes (10 thèmes AA), Theme.kt, DomainTheme.kt
    ├── components/      # RegionThemeSelector, RegionAndChampionBrowser,
    │                    # FloatingHextechNavBar (Haze), Interactive3DCard, BinderFlipPager,
    │                    # CardFilterBottomSheet, VicoCharts, DeckAnalyticsCard, etc.
    ├── screens/         # CollectionScreen (Hero + Mode Musée), CatalogScreen, DecksScreen,
    │                    # DeckDetailScreen, CardDetailScreen, SettingsScreen
    └── viewmodel/       # MainViewModel, DecksViewModel, CardDetailViewModel
```

---

## Mention légale (Riot Games)

*Riftbound Vault* est un projet communautaire non officiel créé conformément à la politique **Legal Jibber Jabber** de Riot Games. Riot Games ne cautionne ni ne sponsorise ce projet. *Riftbound*, *League of Legends* et tous les visuels associés (dont les emblèmes de régions issus de `universe.leagueoflegends.com`) sont des marques déposées ou droits d'auteur de Riot Games, Inc.
