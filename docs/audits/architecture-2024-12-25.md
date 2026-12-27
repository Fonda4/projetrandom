# Audit d’architecture — Riftbound Vault

**Date de l’audit** : 2024-12-25  
**Version auditée** : 1.3.0  
**Type d’audit** : revue statique d’architecture, sans modification du code  
**Périmètre** : ViewModels, repositories, `AppContainer`, modèles du domain et configuration Gradle, avec vérifications ciblées dans l’UI et les sources de données.

---

## 1. Synthèse

**Note globale : 5,8/10**

La base est lisible et plusieurs choix sont sains : packages séparés, ViewModels exposant des `StateFlow`, mappers data/domain, sources distantes derrière des interfaces, injection manuelle paresseuse et stratégie de cache déjà présente. En revanche, la règle de dépendances Clean Architecture n’est pas respectée de manière cohérente, des Composables exécutent encore de la logique métier, et plusieurs classes/fonctions concentrent trop de responsabilités.

La note est inférieure au seuil de 8,5/10. Des refactorings sont donc proposés ci-dessous. **Aucun refactoring n’a été appliqué ; une validation est requise avant toute modification du code.**

## 2. Notes par critère

| Critère | Note | Constat principal |
|---|---:|---|
| Separation of Concerns | 5,5/10 | Packages présents, mais UI → data et domain → Compose/UI subsistent. |
| Pattern MVVM / state hoisting | 7,0/10 | États exposés avec Flow et callbacks, mais logique métier encore dans des Composables. |
| Repository Pattern / cache | 6,0/10 | Sources distantes abstraites et cache Room/Flow présents, mais repository concret et trop large. |
| Dependency Injection | 6,5/10 | `AppContainer` paresseux correct, mais scopes et abstractions insuffisants. |
| Clean Code | 4,5/10 | Nommage généralement clair, mais fonctions très longues et duplication importante. |
| Principes SOLID | 5,0/10 | SRP, OCP et DIP sont violés sur plusieurs points structurants. |
| **Moyenne** | **5,8/10** | Base prometteuse, refactoring structurel recommandé. |

## 3. Points forts constatés

- Les packages `domain`, `data`, `ui`, `di` et `worker` rendent l’intention architecturale lisible.
- Les ViewModels n’importent pas directement Compose et exposent des `StateFlow`/`SharedFlow` ; les écrans reçoivent généralement des états et des callbacks (`MainViewModel.kt:78-102`, `DecksViewModel.kt:39-80`, `CardDetailViewModel.kt:40-95`).
- Les mappers entity/domain sont centralisés dans `data/local/EntityMappers.kt`, ce qui évite de dupliquer les conversions dans les écrans.
- `CatalogDataSource`, `PriceDataSource` et `ExchangeRateProvider` définissent des contrats pour les sources distantes.
- Les DAOs Room sont des interfaces, et `CollectionRepository` utilise des flows partagés avec `shareIn`, des mutex de synchronisation et un TTL de prix de 24 h (`CollectionRepository.kt:144-179`, `CollectionRepository.kt:608-669`).
- Le cache images distingue Coil et le coffre hors-ligne persistant, avec une limite configurable et des statistiques (`CardImageCacheManager.kt`, `OfflineCardImageStore.kt`).
- `AppContainer` utilise `applicationContext` et `by lazy` pour les singletons applicatifs (`AppContainer.kt:19-83`).
- La majorité des moteurs du domain sont du Kotlin pur et testable, notamment les calculateurs de prix, decks, completion et simulation.

## 4. Violations et risques détectés

### P1 — Le domain dépend de Compose et de l’UI

`domain/model/RulesTextFormatter.kt:3-12` importe :

- `androidx.compose.ui.graphics.Color` ;
- `androidx.compose.ui.text.AnnotatedString` et les styles Compose ;
- `FoilPurple`, `HextechGoldLight`, `RunicTeal` et `TextSecondary` depuis `ui.theme`.

La méthode `formatAnnotated` retourne même un `AnnotatedString` et applique des couleurs (`RulesTextFormatter.kt:85-133`). Le domain ne peut donc pas être utilisé comme un module Kotlin pur sans Compose et sans le theme UI. C’est une violation directe de l’indépendance du domain et du principe DIP.

**Refactoring proposé :** conserver dans le domain un normaliseur de texte pur (`format`/`formatSpoken`), puis déplacer la construction de l’`AnnotatedString` et les styles dans un formatter Compose dédié sous `ui`.

### P1 — Les ViewModels et l’UI dépendent de classes data concretes

Les trois ViewModels dépendent du repository concret `CollectionRepository` :

- `MainViewModel.kt:78-84` ;
- `DecksViewModel.kt:39-42` ;
- `CardDetailViewModel.kt:40-43`.

`MainViewModel` importe également `CardImageCacheManager`, `CardImagePrefetcher`, `UserPreferences`, `NetworkMonitor` et `suspendRunCatching` depuis `data` (`MainViewModel.kt:6-11`). `CardDetailViewModel` expose directement `data.local.UserPreferences` (`CardDetailViewModel.kt:6`, `CardDetailViewModel.kt:48-49`).

Conséquences :

- impossible de remplacer facilement l’implémentation du repository sans modifier les ViewModels ;
- les tests des ViewModels doivent souvent construire une vraie base Room et les vraies classes data, comme le montre `ViewModelsTest` ;
- les modèles de préférences et les services techniques fuient dans la couche UI.

**Refactoring proposé :** introduire des ports/use cases dans le domain ou une couche application (`VaultRepository`, `PreferencesPort`, `NetworkPort`, `ImageStoragePort`), puis mapper les préférences data vers un état UI/domain avant de les exposer aux ViewModels.

### P1 — De la logique métier est exécutée dans les Composables

Les états simples `remember` sont normaux en Compose, mais les exemples suivants exécutent du filtrage, des calculs métier ou une simulation :

- `AddCardToDeckBottomSheet.kt:72-89` : `produceState`, `withContext(Dispatchers.Default)` et `CardFilterEngine.apply` ;
- `DeckDetailScreen.kt:266-281` : filtrage dupliqué dans un fallback Compose, puis `DeckAnalyticsCalculator` à `DeckDetailScreen.kt:403-409` ;
- `DeckSimulatorDialog.kt:52-53`, `137-147` : tirage et mulligan via `OpeningHandSimulator` directement dans l’état Compose ;
- `CardDetailDialogs.kt:444-453` et `CardDetailScreen.kt:647-656` : évaluation des prix/ROI dans les Composables ;
- `CardPriceComponents.kt:52-60`, `190-198` et `CollectionAnalyticsSection.kt:162-170` : conversions de devises dans le rendu.

Les moteurs du domain sont déjà disponibles, mais certains calculs sont dupliqués dans l’UI ; cela fragilise le state hoisting et peut produire des états incohérents.

**Refactoring proposé :** exposer les cartes filtrées, analytics, valorisations et l’état du simulateur depuis les ViewModels/use cases correspondants. Les Composables doivent seulement rendre l’état et émettre des intentions utilisateur.

### P1 — `CollectionRepository` est un god object

`CollectionRepository.kt` fait 1 027 lignes et sa classe concentre les DAO, les sources réseau, les préférences, les decks, les prix, les alertes, les images, les imports/exports et les flows agrégés (`CollectionRepository.kt:90-179`). Les helpers `CollectionBackupManager`, `PriceHistoryRecorder` et `TcgcsvLegacyReconciler` sont bien externalisés, mais le repository reste le point de coordination de presque tous les cas d’usage.

Exemples de blocs de plus de 50 lignes :

| Fichier | Fonction/bloc | Longueur approximative |
|---|---|---:|
| `CollectionRepository.kt` | `observeDecksWithStats` (342-477) | 136 lignes |
| `CollectionRepository.kt` | `observeCollectionSummary` (245-318) | 74 lignes |
| `CollectionRepository.kt` | `syncPrices` (608-669) | 62 lignes |
| `CollectionRepository.kt` | `computePriceMoversFromHistory` (897-947) | 51 lignes |
| `CollectionBackupManager.kt` | `importCollectionJson` (77-199) | 123 lignes |
| `PriceHistoryRecorder.kt` | `recordPricesAndSnapshot` (37-169) | 133 lignes |
| `TcgcsvLegacyReconciler.kt` | `reconcile` (25-131) | 107 lignes |

**Refactoring proposé :** splitter par agrégat (`CatalogRepository`, `CollectionRepository`, `DeckRepository`, `PriceRepository`, `BackupRepository`), avec un coordinateur de transactions si nécessaire. Déplacer les agrégations et règles métier vers des services du domain ou des use cases.

### P1 — Clean Code : fonctions trop longues et duplication

Outre le repository, les fichiers cibles contiennent plusieurs fonctions très au-dessus de la limite de 50 lignes demandée :

| Fichier | Fonction | Longueur approximative |
|---|---|---:|
| `CardFilterEngine.kt` | `apply` (135-415) | 281 lignes |
| `DeckAnalyticsCalculator.kt` | `computeDeckAnalyticsForEntries` (82-223) | 142 lignes |
| `SetCompletionCalculator.kt` | `compute` (57-172) | 116 lignes |
| `DeckTextCodec.kt` | `parse` (107-182) | 76 lignes |
| `CardFilterEngine.kt` | `computeRelatedCards` (458-527) | 70 lignes |
| `PriceValuationCalculator.kt` | `evaluateOwnedCard` (87-150) | 64 lignes |
| `DeckAnalyticsCalculator.kt` | `computeCollectionAnalytics` (239-294) | 56 lignes |

`CardFilterEngine.apply` mélange filtrage et neuf branches de tri, avec une grande duplication du pattern `map → SortEntry → sortedWith → map`. `MainViewModel` (668 lignes) et `RiftboundVaultApp.kt` (471 lignes pour la composable racine, 107-577) concentrent également de nombreuses responsabilités.

Le nommage est globalement clair et les KDoc sont utiles, mais la taille et la duplication réduisent la testabilité et la maintenabilité.

**Refactoring proposé :** séparer `CardFilter` et `CardSorter` avec des stratégies de tri, extraire les étapes de parsing/validation/import, et factoriser les patterns de debounce, snackbar et agrégation des valorisations.

### P2 — DI manuelle partielle, scopes et cycle de vie insufficientment explicités

`AppContainer` est un bon point de départ : contexte applicatif et `lazy` sont utilisés (`AppContainer.kt:21-83`). Cependant :

- aucune abstraction n’est exposée aux ViewModels ;
- les factories des ViewModels sont instanciées dans la composable racine (`RiftboundVaultApp.kt:113-121`, `502`) plutôt que fournies par un scope DI explicite ;
- `CollectionRepository` crée son propre `CoroutineScope` sans annulation liée au container (`CollectionRepository.kt:109`) ;
- `RiftboundApplication` crée également un `startupScope` manuel (`RiftboundApplication.kt:21`, `31`).

L’absence de Hilt/Koin n’est pas un problème en soi, mais le manuel doit alors définir clairement les scopes et la propriété des coroutines.

**Refactoring proposé :** définir un scope applicatif explicite, annuler ou rattacher les scopes à ce cycle de vie, et fournir les ViewModels via des factories/container typés. Hilt ou Koin peuvent être ajoutés seulement si leur complexité est justifiée.

### P2 — Stratégie de cache présente mais dispersée

Le cache est réellement implémenté : Room/DataStore, flows partagés, TTL prix, Coil et coffre hors-ligne. Mais les limites et invalidations sont réparties entre `CollectionRepository`, `MainViewModel`, `CardImageCacheManager` et `OfflineCardImageStore`. Les ViewModels recevant directement le manager de cache et le prefetcher accentue ce couplage.

**Refactoring proposé :** exposer un port de cache/stockage images et, si utile, un décorateur de cache pour catalogue/prix. Centraliser TTL, invalidation et pruning derrière ces ports.

### P2 — Frontières de modules non imposables

`settings.gradle.kts:24` n’inclut que `:app`. Les packages peuvent être respectés manuellement, mais rien n’empêche une nouvelle dépendance `domain → ui` comme celle de `RulesTextFormatter`. `app/build.gradle.kts` ne déclare pas de framework DI et regroupe Compose, Room, DataStore, WorkManager, Coil, OkHttp et coroutines dans le même module ; ce choix n’est pas une violation en soi, mais il ne protège pas les frontières.

**Refactoring proposé :** soit introduire progressivement des modules `:domain`, `:data` et `:app`, soit ajouter des tests/règles d’architecture qui interdisent les imports interdits entre packages.

## 5. Matrice SOLID

| Principe | Évaluation | Preuves |
|---|---|---|
| SRP — Single Responsibility | **Non respecté partiellement** | `CollectionRepository`, `MainViewModel`, `CardFilterEngine.apply` et la composable racine ont trop de responsabilités. |
| OCP — Open/Closed | **Partiel** | Les sources distantes sont extensibles via interfaces, mais les tris sont des branches `when` à modifier dans `CardFilterEngine` et le repository est concret. |
| LSP — Substitution | **Pas de violation majeure identifiée** | Les implémentations des sources distantes respectent leurs contrats, malgré des types data dans les signatures. |
| ISP — Segregation of Interfaces | **Non respecté partiellement** | L’API large du repository force les clients à dépendre de nombreuses opérations sans rapport avec leur besoin. |
| DIP — Dependency Inversion | **Non respecté** | UI/ViewModels → repository/data concretes ; domain → Compose/UI dans `RulesTextFormatter`. |

## 6. Plan de refactoring recommandé

Les étapes suivantes sont des **propositions uniquement**, à valider avant implémentation :

1. **Rétablir les dépendances** : splitter `RulesTextFormatter`, déplacer les modèles data exposés à l’UI et introduire des ports pour repository, préférences, réseau et images.
2. **Restaurer le state hoisting** : sortir filtrage, simulations, analytics et valorisations des Composables vers les ViewModels/use cases ; alléger la composable racine.
3. **Décomposer le repository** : repositories par agrégat et use cases pour les opérations complexes, sans changer le comportement fonctionnel.
4. **Réduire la complexité** : splitter les fonctions listées, factoriser les tris et les patterns dupliqués, puis ajouter des tests unitaires autour des nouveaux unités.
5. **Clarifier DI et cache** : scopes applicatifs explicites, cycle de vie des coroutines, ports de cache et invalidation centralisée.
6. **Protéger l’architecture** : tests de dépendances ou modules Gradle séparés pour empêcher les régressions de direction des dépendances.

## 7. Méthode et limites

Revue statique des fichiers demandés :

- `ui/viewmodel/MainViewModel.kt`, `DecksViewModel.kt`, `CardDetailViewModel.kt` ;
- `data/repository/CollectionRepository.kt`, `CollectionBackupManager.kt` et helpers associés ;
- `di/AppContainer.kt` ;
- tous les fichiers de `domain/model/` ;
- `app/build.gradle.kts`, `settings.gradle.kts` et catalogue de versions.

Vérifications ciblées supplémentaires dans `MainActivity`, `RiftboundApplication`, `RiftboundVaultApp`, les écrans/composants concernés, les sources distantes, les DAOs/mappers et les gestions de cache images.

Cet audit ne valide pas le comportement à l’exécution et n’a pas modifié de fichier de code. Seule la présente documentation d’audit a été ajoutée.
