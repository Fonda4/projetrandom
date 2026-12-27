# Riftbound Vault — V1.4 (`v1.4.0`)

![Android](https://img.shields.io/badge/Android-8.0%2B-green)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9-blue)
![Compose](https://img.shields.io/badge/Jetpack-Compose-purple)
![Room](https://img.shields.io/badge/Room-v8-orange)
![License](https://img.shields.io/badge/License-Community-yellow)

📚 **Documentation** : [Architecture](docs/architecture.md) | [Releases](docs/releases.md) | [Changelog](CHANGELOG.md) | [Audits](docs/audits/)

Application Android (**Kotlin / Jetpack Compose / Material 3 / Room v8 / Coil 3 / Vico 3.4 / WorkManager**) conçue pour les **joueurs, collectionneurs et passionnés de Runeterra** autour de **Riftbound: League of Legends TCG** — alliant personnalisation par région, galerie collectionneur permanente (prix visibles **uniquement dans la fiche carte**), journal de collection, fiche univers & variantes, et suivi complet des cotes et decks.

---

## Galerie des 10 thèmes Runeterra (`v1.2.0`)

<p align="center">
  <img src="docs/images/v12_themes_gallery.png" width="100%" alt="Galerie des 10 thèmes Runeterra (Hextech, Ixtal, Ionia, Freljord, Demacia Clair, Îles Obscures, Noxus, Shurima, Néant, Targon)" />
</p>

## Aperçu des fonctionnalités (`v1.3.0`)

<table>
  <tr>
    <td align="center"><img src="docs/images/v13_storage_settings.png" width="210" alt="Stockage & Cache Images WebP" /><br /><sub><b>Stockage & Cache Images (v1.3)</b></sub></td>
    <td align="center"><img src="docs/images/v12_collection_musee.png" width="210" alt="Demacia Clair & Galerie du collectionneur" /><br /><sub><b>Demacia Clair & Galerie du collectionneur</b></sub></td>
    <td align="center"><img src="docs/images/v12_demacia_catalog.png" width="210" alt="Catalogue Demacia Clair" /><br /><sub><b>Catalogue (sans prix)</b></sub></td>
    <td align="center"><img src="docs/images/v12_catalog_regions.png" width="210" alt="Exploration par Régions & Champions" /><br /><sub><b>Explorer : Régions & Champions</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/v12_card_detail_fan.png" width="210" alt="Fiche Carte Fan (Région, Univers, Variantes)" /><br /><sub><b>Fiche Carte : ❤️, Région & Univers</b></sub></td>
    <td align="center"><img src="docs/images/v12_card_detail_bottom.png" width="210" alt="Variantes, Prix & Cartes liées" /><br /><sub><b>Variantes, Prix & Cartes liées</b></sub></td>
    <td align="center"><img src="docs/images/v12_settings_themes.png" width="210" alt="Sélecteur de thème Runeterra" /><br /><sub><b>Sélecteur 10 thèmes (Paramètres)</b></sub></td>
    <td align="center"><img src="docs/images/simulator.png" width="210" alt="Simulateur main de départ" /><br /><sub><b>Simulateur hypergéométrique</b></sub></td>
  </tr>
</table>

---

## Nouveautés V1.4 (`v1.4.0`) — Journal de collection
- **Journal de la carte** : une note libre unique par carte, une date d’acquisition automatique et une édition dédiée dans la Fiche carte.
- **Persistance & sauvegarde** : Room v8 avec `MIGRATION_7_8`, table `card_journal` et backup JSON v5 incluant notes et dates d’acquisition ; les sauvegardes v1 à v4 restent lisibles.
- **Galerie collectionneur permanente** : les prix et valorisations restent visibles uniquement dans la Fiche carte, sans toggle Mode Musée.
- **Qualité** : 87 tests unitaires, Room & Compose UI passent ; `lintDebug` ne signale aucune erreur.

---

## Nouveautés V1.3 (`v1.3.0`) — Optimisation Stockage & Cache Images

### 1. Stratégie hybride 2 niveaux (`THUMBNAIL` vs `HD`)
- **Grilles, Carrousels & Couvertures (~27 Ko/carte)** : chargement de miniatures **WebP `360px`** sur le CDN Riot/Sanity (`−97,1 %` vs PNG brut `921 Ko`, soit **~47,7 Mo** pour **1 800 cartes** au lieu de ~1,62 Go) et `_in_400x400.jpg` (`~31 Ko`) sur TCGplayer.
- **Fiche Carte 3D & Zoom plein écran** : chargement **HD WebP (`744×1039`, ~109 Ko, −88 %)** / `_in_1000x1000.jpg` avec transition instantanée sans flash (`placeholderMemoryCacheKey`) depuis la miniature en mémoire et repli hors-ligne automatique (`NetworkMonitor`).

### 2. Coffre hors-ligne WebP & Contrôle dans `Paramètres`
- **Coffre hors-ligne dédié (`filesDir/offline_card_images`)** : compresse les cartes du **Classeur**, les **Favoris ❤️** et les **13 emblèmes** en WebP (`WEBP_LOSSY` API 30+ / `WEBP` API 26–29), avec **nettoyage automatique** dès qu'une carte est retirée du classeur/favoris.
- **Tableau de bord Stockage (`SettingsScreen`)** : affichage temps réel du **Cache images** et du **Coffre hors-ligne**, toggle **« Mode économie de stockage »**, paliers appliqués à chaud (**`50 Mo` / `100 Mo` par défaut / `250 Mo`**), et purge **« Vider le cache images »** avec dialogue de confirmation (préservant le coffre hors-ligne par défaut).
- **Qualité & Vérifications** : **58/58** tests unitaires, Room & Compose UI (**12 suites**), **`0`** erreur Android Lint, **`0`** warning Kotlin, audit qualité **`9,0 / 10`**.

---

## Nouveautés V1.2 (`v1.2.0`)

### 1. 10 Thèmes régionaux de Runeterra (Paramètres uniquement)
- **9 régions + Hextech (défaut)** : **Hextech**, **Ixtal**, **Ionia**, **Freljord**, **Demacia (Thème Clair — Marbre Pétricite, Bleu Roi & Or)**, **Îles Obscures**, **Noxus**, **Shurima**, **Néant** et **Targon**.
- **Sélecteur exclusif dans `Paramètres`** : grille de vignettes illustrées dynamiquement par les cartes du catalogue Room + **emblèmes officiels Riot Games** (`universe.leagueoflegends.com`, mis en cache disque par Coil 3 avec fallback vectoriel hors-ligne).
- **Contraste WCAG AA vérifié par test unitaire (`RegionThemeContrastTest`)** : `>= 4,5:1` pour tous les textes et `>= 3,0:1` pour les bordures/composants sur chacun des 10 thèmes (y compris **Demacia Clair** et le zoom 3D plein écran sur fond sombre).
- **Transitions fluides & Domaines invariants** : animation des couleurs (`300 ms`) sans recréer l'Activity ni casser les `SharedTransitionLayout` ; les 6 couleurs sémantiques de **Domaine** (*Fury*, *Calm*, *Mind*, *Body*, *Chaos*, *Order*) restent inchangées.
- **Identité d'en-tête** : motif géométrique subtil en `Canvas` (`RegionMotifBackground`) et emblème discret de la région active dans la `TopAppBar`.

### 2. Galerie collectionneur permanente & Refonte « Fan du jeu »
- **Prix réservés à la Fiche carte** : les prix, valorisations, ROI et P/L ne sont affichés **que dans la Fiche carte** (avec l'historique des prix). Les grilles du **Catalogue** et du **Classeur**, les **Decks** et la **completion des sets** n'affichent aucune cotation. Le **Classeur** est en permanence une galerie de collectionneur (*« GALERIE DU COLLECTIONNEUR »*), sans toggle.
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

## Scan de carte par photo
- **Photo ou galerie** : capture avec l’application caméra externe ou sélection d’une image existante, sans permission caméra dans Vault.
- **OCR local** : ML Kit Text Recognition sur l’appareil, avec décodage borné et prise en charge de la rotation EXIF.
- **Identification conservatrice** : noms normalisés et identifiants de carte ; une correspondance unique ouvre la Fiche carte, plusieurs variantes affichent des candidats.
- **Collection protégée** : le scan ne modifie ni les exemplaires, ni le journal, ni les decks.

---

## Installer l'application (`v1.4.0`)

1. Rendez-vous dans l'onglet [**Releases**](../../releases/tag/v1.4.0) du dépôt GitHub.
2. Téléchargez **`RiftboundVault-v1.4.0-unsigned.apk`** sur votre appareil Android (Android 8.0 / API 26 minimum — migrations Room `1 → 8`).
3. **Attention : cet APK est non signé** et ne peut pas être installé comme mise à niveau d’une version signée.
4. Autorisez l'installation depuis cette source si demandé par Android, puis ouvrez **Riftbound Vault**.

---

## Compiler depuis les sources

Prérequis : JDK 17+, Android SDK (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 26`).

```powershell
# Compiler l'APK Debug
.\gradlew.bat assembleDebug --no-daemon

# Compiler l'APK Release minifié (R8 + shrinkResources)
.\gradlew.bat assembleRelease --no-daemon

# Exécuter les tests unitaires, Room & Compose UI (Robolectric)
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
│   ├── local/           # Room Database (v8, MIGRATION_1_2 → MIGRATION_7_8), FavoriteDao & CardJournalDao,
│   │                    # SecretKeyStore (AES-256-GCM), SafeJsonFileReader, Prefs
│   ├── remote/          # HybridCatalogDataSource (Riftcodex + TCGCSV multi-sets),
│   │                    # PriceDataSource, ExchangeRateDataSource, NetworkMonitor
│   ├── repository/      # CollectionRepository, CollectionBackupManager (v5 + journal, favoris & expositions),
│   │                    # PriceHistoryRecorder, TcgcsvLegacyReconciler
│   └── image/           # CardImageLoader & CardImagePrefetcher (Coil 3 + emblèmes)
├── worker/              # PriceSyncWorker (WorkManager), WatchlistNotificationHelper
└── ui/
    ├── AppRoutes.kt     # Routes Compose @Serializable & RiftboundVaultApp
    ├── theme/           # RegionPalettes (10 thèmes AA), Theme.kt, DomainTheme.kt
    ├── components/      # RegionThemeSelector, RegionAndChampionBrowser,
    │                    # FloatingHextechNavBar (Haze), Interactive3DCard, BinderFlipPager,
    │                    # CardFilterBottomSheet, VicoCharts, DeckAnalyticsCard, etc.
    ├── screens/         # CollectionScreen (Hero galerie collectionneur), CatalogScreen, DecksScreen,
    │                    # DeckDetailScreen, CardDetailScreen, SettingsScreen
    └── viewmodel/       # MainViewModel, DecksViewModel, CardDetailViewModel
```

---

## Mention légale (Riot Games)

*Riftbound Vault* est un projet communautaire non officiel créé conformément à la politique **Legal Jibber Jabber** de Riot Games. Riot Games ne cautionne ni ne sponsorise ce projet. *Riftbound*, *League of Legends* et tous les visuels associés (dont les emblèmes de régions issus de `universe.leagueoflegends.com`) sont des marques déposées ou droits d'auteur de Riot Games, Inc.
