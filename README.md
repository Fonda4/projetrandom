# Riftbound Vault — V1 (`v1.0.0`)

Application Android (**Kotlin / Jetpack Compose / Material 3 / Room / Coil 3 / WorkManager**) conçue pour cataloguer sa collection de cartes **Riftbound: League of Legends TCG**, estimer sa valeur de revente en temps réel et construire ses decks avec des analytics dédiés.

---

## Nouveautés & Fonctionnalités de la V1 (`v1.0.0`)

### 1. Identité visuelle *Arcane Vibrant* & Logo *Éventail Prismatique*
- **Logo & icône adaptative Android** : éventail de 3 cartes aux couleurs des Domaines (*Calm*, *Mind*, *Fury*) avec cristal arcanique, incluant le support `<monochrome>` pour les icônes thématisées Material You (Android 13+).
- **Thème dynamique par Domaine & Rareté** : dégradés, bordures lumineuses et halos radiaux calibrés pour les 6 domaines (`Fury`, `Calm`, `Mind`, `Body`, `Chaos`, `Order`) ainsi que bordures prismatiques pour les cartes `Signature`, `Overnumbered`, `Alternate Art` et `Foil`.
- **Micro-interactions Compose** :
  - Barre de navigation flottante en verre dépoli (**Haze `2.2.0`**) et arrière-plan flouté en mode zoom plein écran.
  - Transitions **Hero** fluides (`SharedTransitionLayout`) entre les grilles et la fiche détaillée 3D.
  - Chargements squelettes animés (**Compose Shimmer `1.5.0`**) et rafraîchissement par glissement (`PullToRefreshBox`).
  - Retours haptiques subtils sur la navigation, le feuilletage et les boutons `+`/`−`.

### 2. Visualisation 3D & Modes d'exploration
- **Carte 3D interactive** : inclinaison gyroscopique et tactile (`Interactive3DCard`), reflet holographique et prise en charge des cartes au format paysage (*Battlefields*).
- **3 modes d'affichage** : Grille détaillée (2 colonnes), Grille compacte (3 colonnes) et **Vitrine Classeur 3D** (`HorizontalPager` 1 carte par page avec effet de rotation perspective).

### 3. Refonte des Filtres & Tris multi-critères
- **Recherche instantanée** (débouncée `150 ms`) sur le nom, le numéro de collectionneur (`SFD-174`), le texte de règles et les tags, avec réaction immédiate (`0 ms`) sur tous les filtres et tris.
- **Barre rapide Domaines 1-tap** + **feuille Filtres avancés** multi-sélection :
  - *Domaines*, *Types de cartes* (`Legend`, `Champion`, `Unit`, `Spell`, `Gear`, `Rune`, `Battlefield`), *Coût d'énergie (`0` à `7+`)*, *Raretés*, *Extensions (Sets)*, *Foil / Alt / Signature*, *Cotées uniquement* et *Possession (`Toutes / Possédées / Manquantes`)*.
- **7 modes de tri déterministes** : Valeur décroissante / croissante, Énergie croissante, Quantité décroissante, Nom (`A → Z`), Extension & Numéro, Ajout récent.

### 4. Classeur, Valorisation & Analytics (**Vico `3.4.0`**)
- Suivi détaillé par **finition** (*Normal / Foil*), **état** (`NM → PO`), **langue** (`FR / EN / CN`), **prix d'achat**, **P/L** et **ROI**.
- Graphiques interactifs **Vico `3.4.0`** dans le Classeur (*répartition de la valeur par Set ou par Domaine* + **Top 5 cartes les plus cotées**).
- **Multi-Decks** :
  - **Deck Général** regroupant automatiquement tout le catalogue.
  - **Decks Spécialisés** sans doublon (avec option stricte par nom de carte, mini-éventail de cartes, barre de complétion, coût restant à acquérir, courbe d'énergie **Vico**, répartition Domaines/Types et repères indicatifs Construit Riftbound `40 Main / 12 Runes / 3 Battlefields / 1 Legend`).
  - Import / Export decklist texte au format `1x Nom (SET-NNN)`.

### 5. Données hybrides, Sauvegarde & Sécurité
- **Sources catalogue & prix** : synchronisation **Riftcodex API** + complétion **TCGCSV** (catégorie 89), mise en cache **Room** (v4, migrations `1→4`), préchargement **Coil 3** et tâche périodique **WorkManager**.
- **Sources complémentaires** : import JSON de collection complète, import de snapshots prix live (`CustomProxyPricesResponse` / CDP) et support optionnel d'un proxy HTTPS Cardmarket / JustTCG.
- **Sécurité vérifiée** : chiffrement matériel **AES-256-GCM (Android Keystore)** de la clé API proxy, HTTPS strict (`network_security_config.xml`), lecture JSON bornée (`SafeJsonFileReader`, max `5 Mio`), validation stricte des URLs et identifiants.
- **Qualité** : score d'audit **`9,0 / 10`** (`0` erreur Lint, `39/39` tests unitaires & Compose UI verts).

---

## Installer l'application (V1)

1. Rendez-vous dans l'onglet [**Releases**](../../releases/tag/v1.0.0) du dépôt GitHub.
2. Téléchargez l'APK signé **`RiftboundVault-v1.0.0.apk`** sur votre appareil Android (Android 8.0 / API 26 minimum).
3. Autorisez l'installation depuis cette source si demandé par Android, puis ouvrez **Riftbound Vault**.
4. Au premier lancement, laissez le catalogue se synchroniser (Riftcodex + TCGCSV), puis parcourez le **Catalogue** pour ajouter vos cartes au **Classeur**.

---

## Compiler depuis les sources

Prérequis : JDK 17+, Android SDK (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`).

```powershell
# Compiler l'APK Debug
.\gradlew.bat assembleDebug --no-daemon

# Compiler l'APK Release minifié (R8 + shrinkResources)
.\gradlew.bat assembleRelease --no-daemon

# Exécuter les 39 tests unitaires & Compose UI (Robolectric)
.\gradlew.bat testDebugUnitTest --no-daemon

# Vérifier Android Lint
.\gradlew.bat lintDebug --no-daemon
```

---

## Architecture du code

```text
app/src/main/java/com/riftbound/vault/
├── domain/model/        # Modèles purs, CardFilterEngine, DeckAnalyticsCalculator,
│                        # PriceValuationCalculator, DeckTextCodec, RulesTextFormatter
├── data/
│   ├── local/           # Room Database (v4), DAOs, Entities, SecretKeyStore (AES-256-GCM),
│   │                    # SafeJsonFileReader, UserPreferencesRepository
│   ├── remote/          # HybridCatalogDataSource (Riftcodex + TCGCSV), PriceDataSource,
│   │                    # ExchangeRateDataSource, MarketplaceLinks
│   ├── repository/      # CollectionRepository (sync, réconciliation, backup/import JSON)
│   └── image/           # CardImageLoader & CardImagePrefetcher (Coil 3)
├── worker/              # PriceSyncWorker (WorkManager)
└── ui/
    ├── theme/           # Theme.kt (Hextech) & DomainTheme.kt (Arcane Vibrant)
    ├── components/      # FloatingHextechNavBar (Haze), Interactive3DCard, BinderFlipPager,
    │                    # CardFilterBottomSheet, AnalyticsCharts (Vico), CardSkeletonGrid
    ├── screens/         # CollectionScreen, CatalogScreen, DecksScreen, DeckDetailScreen,
    │                    # CardDetailScreen, SettingsScreen
    └── viewmodel/       # MainViewModel, DecksViewModel, CardDetailViewModel
```

---

## Mention légale (Riot Games)

*Riftbound Vault* est un projet communautaire non officiel créé conformément à la politique **Legal Jibber Jabber** de Riot Games. Riot Games ne cautionne ni ne sponsorise ce projet. *Riftbound*, *League of Legends* et tous les visuels associés sont des marques déposées ou droits d'auteur de Riot Games, Inc.
