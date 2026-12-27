# Audit performance — Riftbound Vault

**Date du rapport :** 2024-12-25  
**Version auditée :** 1.3.0 (`app/build.gradle.kts`)  
**Auditeur :** agent performance tester  
**Mode :** audit statique du code et de son intégration ; aucun benchmark sur appareil et aucun fichier de code modifié.

---

## Synthèse

**Note globale indicative : 6,3/10.**

La base est saine sur plusieurs points : Coil 3 est configuré avec des caches bornés, le stockage hors-ligne est séparé du cache volatile, Room possède des migrations et des index utiles, WorkManager utilise des contraintes réseau/batterie et un backoff exponentiel, et les timeouts HTTP sont explicitement définis. Les grilles Compose sont par ailleurs paginées par le lazy layout.

La note est inférieure à 8/10 car plusieurs goulets d'étranglement peuvent dégrader le startup, la fluidité et la mémoire avec un catalogue de plus de 1 800 cartes :

- de nombreux Flows recalculent et conservent des listes complètes du catalogue ;
- le bootstrap lance une synchronisation réseau dès la création du `MainViewModel` ;
- plusieurs requêtes Room lisent ou trient des tables entières sans pagination ;
- les clés et l'URL du préchargement Coil ne sont pas alignées sur les requêtes réellement affichées ;
- le client HTTP ne possède ni cache applicatif ni politique de retry explicite ;
- aucune instrumentation ne permet de valider les cibles de startup, FPS, latence ou mémoire.

Ce score est une évaluation statique indicative, pas une mesure de performance instrumentée. Les optimisations sont **proposées uniquement** et restent soumises à validation avant toute modification.

## Notes par axe

| Axe | Note | Appréciation |
|---|---:|---|
| Gestion mémoire | 6,5/10 | Caches bornés et bitmaps recyclés, mais listes complètes, cache mémoire relatif et cycle de vie des scopes à surveiller |
| Images & Coil 3 | 6,3/10 | Strategy 2 niveaux présente, mais variantes, clés, préchargement et validation des fichiers perfectibles |
| Base de données Room | 6,5/10 | Index et migrations utiles, mais lectures non paginées, tris complexes et travail full-table répété |
| Workers WorkManager | 7,5/10 | Contraintes et retry corrects ; synchronisation quotidienne encore trop globale et coûteuse |
| Startup & navigation | 5,5/10 | Lazy layouts et DI lazy présents, mais bootstrap eager et initialisations/computations nombreuses au premier écran |
| Réseaux | 5,5/10 | Timeouts et limites de réponse présents ; absence de cache HTTP et de retry applicatif, bufférisation importante |
| **Moyenne** | **6,3/10** | Audit statique, non un benchmark de performance |

## Méthode et limites

Fichiers examinés :

- les 6 fichiers de `data/image/` ;
- les 6 DAO de `data/local/dao/`, `RiftboundDatabase.kt`, les entities et `EntityMappers.kt` ;
- les 2 fichiers de `worker/` ;
- les 9 fichiers de `data/remote/` ;
- pour les chemins d'intégration : `RiftboundApplication.kt`, `MainActivity.kt`, `AppContainer.kt`, `CollectionRepository.kt`, les ViewModels et les composants UI d'images/grilles/navigation.

Limites :

- aucun test Macrobenchmark, Baseline Profile, test de startup ou test de fuite dédié n'a été trouvé ;
- les tests unitaires/Robolectric présents n'ont pas été exécutés pendant cet audit : l'exécutable `java` n'est pas disponible dans le `PATH` ;
- aucune mesure Android Studio Profiler, mémoire native, FPS ou latence réseau n'était disponible ;
- les constats de requêtes SQL sont des analyses de patterns ; les plans `EXPLAIN QUERY PLAN` et les temps réels restent à mesurer.

---

## Métriques cibles

| Métrique cible | Éléments constatés | Verdict |
|---|---|---|
| Startup < 2 s | DI `lazy`, travail Room/réseau sur `Dispatchers.IO`, mais bootstrap automatique et nombreux Flows dérivés | **Non mesuré — risque élevé** |
| Scroll 60 FPS | `LazyVerticalGrid` avec clés et `contentType`, mais haze/blur, shimmer et recompositions de listes complètes | **Non mesuré — risque moyen/élevé** |
| Thumbnail < 500 ms | URL Sanity 360 px, TCGplayer 400 px, caches Coil et stockage hors-ligne | **Non mesuré** |
| HD < 1 s | Placeholder thumbnail et cache Coil ; Sanity sans largeur HD imposée, TCGplayer en JPEG 1000 px | **Non mesuré — variante non garantie** |
| Room query < 100 ms | Clés primaires et plusieurs index composites ; requêtes full-table et tris complexes | **Non mesuré — plusieurs requêtes à optimiser** |
| Memory < 150 Mo typical | Disk cache par défaut de 100 Mo, memory cache Coil à 25 % de la classe mémoire, listes/domain objects en mémoire | **Non mesuré — plafond RAM non démontré** |
| Cache HTTP / retry | Timeouts OK, mais aucun `OkHttpCache` ni retry applicatif explicite | **Non conforme aux bonnes pratiques cibles** |

Aucune mesure « après » n'est fournie : aucune optimisation n'a été appliquée.

---

## 1. Gestion mémoire — 6,5/10

### Points forts

- `CardImageLoaderFactory` configure un `MemoryCache` et un `DiskCache` Coil bornés ; le disk cache utilise un répertoire dédié et une limite par défaut de 100 Mo (`CardImageLoader.kt:43-60`).
- `WebpImageCompressor` recycle les bitmaps décodés et mis à l'échelle dans un `finally` (`WebpImageCompressor.kt:56-75`).
- `NetworkMonitor` annule l'enregistrement du callback dans `awaitClose` (`NetworkMonitor.kt:62-71`) ; pas de fuite de listener évidente sur ce chemin.
- `HttpClientHelper` ferme les réponses avec `response.use` et annule l'appel OkHttp à l'annulation de la coroutine (`HttpClientHelper.kt:51-61`).

### Constats

1. **Listes complètes et objets domain conservés en mémoire.**  
   `CollectionRepository.kt:144-179` combine toutes les cartes, les copies, les prix, les favoris et les préférences, puis reconstruit une liste `CardWithCollection` complète. Les Flows dérivés de `MainViewModel.kt:110-223` ajoutent plusieurs listes triées/filtrées. Avec 1 842+ cartes, cela augmente la pression GC et la mémoire avant même le scroll.

2. **Recalculs répétés lors des émissions.**  
   `sharedAllCardsFlow` dépend de `prefsRepo.preferences` (`CollectionRepository.kt:150-179`). Une emission de préférences, y compris une métadonnée de synchronisation, peut reconstruire toute la liste. Les filtres et tris de `CardFilterEngine.kt:135-415` allouent ensuite des clés de tri pour chaque carte.

3. **Cache mémoire Coil relatif, pas un budget RAM garanti.**  
   `maxSizePercent(appContext, 0.25)` (`CardImageLoader.kt:47-50`) fixe une part de la classe mémoire de l'appareil. Il ne garantit pas le budget de 150 Mo, surtout avec les bitmaps HD, les listes et les réponses JSON simultanées.

4. **Scope du repository sans annulation visible.**  
   `CollectionRepository.repoScope` est créé avec `SupervisorJob()` et utilisé par deux `shareIn` (`CollectionRepository.kt:109,144-179`), sans `close`/annulation dans le code examiné. Un repository intentionnellement applicatif peut être acceptable, mais sa recréation ou ses observers prolongés doivent être vérifiés avec LeakCanary/profiler.

5. **Risque de pic lors de la compression.**  
   Le préchargement accepte jusqu'à 10 Mo compressés (`CardImagePrefetcher.kt:161-187`), puis `WebpImageCompressor` décode en `ARGB_8888`. Le sampling est calculé uniquement à partir de la largeur (`WebpImageCompressor.kt:41-53,93-100`) ; une image très haute ou de dimensions anormalement grandes peut produire un pic mémoire important.

---

## 2. Images & cache Coil 3 — 6,3/10

### Points forts

- Les niveaux `THUMBNAIL` et `HD` sont définis et utilisés par les grilles/détails.
- Sanity reçoit des paramètres `w=360`, `fm=webp`, `q=78` pour les miniatures ; TCGplayer a des variantes 400/1000 px.
- Coil 3.5.0 est déclaré, avec fetcher OkHttp, caches mémoire/disque, `Precision.INEXACT` et crossfade désactivé.
- Le coffre hors-ligne est dans `filesDir/offline_card_images`, séparé de `cacheDir`.
- Le préchargement dédoublonne les URL et limite la concurrence à 4 via un `Semaphore`.
- La compression utilise `WEBP_LOSSY` sur API 30+ et le fallback `WEBP` sur API 26–29.

### Constats

1. **Le HD Sanity ne fixe pas la taille cible.**  
   `CardImageUrlResolver.kt:35` appelle `applySanityParams(width = null, ...)` ; les paramètres `w` sont supprimés sans être remplacés (`:71-81`). L'image peut donc être native plus grande ou plus petite que la cible 744×1039.

2. **Le thumbnail n'est pas toujours compact.**  
   `CardImageUrlResolver.kt:29-35` ne résout en miniature que si `dataSaverEnabled=true`. Avec `false`, une demande `THUMBNAIL` utilise la branche HD. TCGplayer reste en JPEG (`:38-43`), donc l'objectif WebP n'est pas universel.

3. **Les clés mémoire ne distinguent pas les sources/variantes.**  
   `thumbnailMemoryKey` et `hdMemoryKey` ne contiennent que l'URL brute et un préfixe de niveau (`CardImageUrlResolver.kt:61-63`). `CardImageRequestBuilder.kt:43-58` utilise ces clés pour le fichier hors-ligne ou l'URL réseau. Une image compacte hors-ligne et une image HD réseau peuvent ainsi partager une clé, avec un risque de mauvaise variante ou de donnée obsolète en cache mémoire.

4. **La référence hors-ligne peut devenir obsolète dans Compose.**  
   `offlineFile` est calculé avec `remember(rawUrl, config.offlineStore)` (`CardImageRequestBuilder.kt:37-39`). Il n'est pas recalculé lorsque le fichier apparaît/disparaît ou que la connectivité change. Le request peut donc conserver `null` ou un ancien `File`.

5. **Le prefetcher Coil ne prépare pas nécessairement la variante UI.**  
   `CardImagePrefetcher.kt:127-146` utilise l'URL brute et `Size(1, 1)`, tandis que l'UI utilise une URL résolue et des dimensions réelles. La vérification du disk cache utilise aussi l'URL brute (`:101-110`). Le préchargement peut peupler une entrée inutile ou retélécharger la même ressource.

6. **Référence de loader figée après redimensionnement.**  
   `AppContainer.kt:50-56` construit le prefetcher avec l'`ImageLoader` courant. `CardImageCacheManager.kt:65-72` arrête l'ancien loader et en crée un nouveau lors d'un changement de limite ; le prefetcher peut conserver l'instance arrêtée.

7. **Validation et atomicité des fichiers insuffisantes.**  
   `WebpImageCompressor.kt:37-38,45-68` peut retourner les octets d'origine en passthrough ou en fallback. `CardImagePrefetcher.kt:158-165` accepte toute réponse réussie non vide, puis `OfflineCardImageStore.kt:18,28-42` enregistre le résultat avec l'extension `.webp`, sans validation du type ou de la taille de sortie. Le remplacement supprime la cible avant le renommage et utilise un `.tmp` prévisible, donc n'est pas atomique ni sûr en concurrence.

8. **Pruning et quota.**  
   `CardImagePrefetcher.kt:46-51` appelle `pruneToKeep` avant de tester si la liste est vide : une liste vide peut vider le coffre. Il n'y a pas de quota en nombre/octets du coffre. `measureUsage` ne compte que les `.webp`, pas les `.tmp` ou autres fichiers (`OfflineCardImageStore.kt:76-87`).

---

## 3. Base de données Room — 6,5/10

### Points forts

- La version 6 possède les migrations 1→2→3→4→5→6 et les schémas exportés (`RiftboundDatabase.kt:26-40,51-216`).
- Les clés primaires couvrent les lookups par ID ; des index existent notamment sur `cards(setId, collectorNumber, name)`, `cards(primaryRegion)`, `card_prices(fetchedAt/source)`, `deck_cards(cardId)`, `(deckId, cardCleanName)`, `(deckId, addedAt)` et `price_history(dayEpoch)`.
- Les mutations multiples importantes utilisent `@Transaction` ou `transactionRunner` ; il n'y a pas de `allowMainThreadQueries` en production.
- Un test de migration existe dans `CollectionDatabaseTest.kt:210-270`, mais il n'a pas été exécuté ici.

### Constats

1. **Lectures non paginées de tables entières.**  
   `CatalogDao.kt:20-21,56-57`, `CollectionDao.kt:13-17`, `PriceDao.kt:12-16` et `DeckDao.kt:40-44` exposent des `SELECT *` ou des Flows sans limite. Ils alimentent les listes complètes du repository et des ViewModels.

2. **Tris régionaux coûteux.**  
   `CatalogDao.kt:23-48` filtre sur `primaryRegion` mais trie par `CASE`, `isAlternateArt`, `isOvernumbered` et `collectorNumber`. L'index `primaryRegion` seul ne garantit pas un tri sans table temporaire. `observeRegionTaggedCards` retourne en outre toutes les cartes taguées, sans pagination.

3. **Requête corrélée avant le fast-path TTL.**  
   `CollectionRepository.kt:613-624` appelle `getCompletelyUnpricedSetIds()` avant de décider si les prix sont dans le TTL de 24 h. La requête `NOT EXISTS` de `CatalogDao.kt:62-72` peut donc être exécutée même lorsqu'une sortie immédiate serait possible.

4. **Agrégations et écritures par lots.**  
   `DeckDao.kt:52-66` fait un `LEFT JOIN` puis un `GROUP BY` sur les decks/cartes à chaque emission de membership. `DeckDao.kt:235-293` effectue les upserts un par un dans une transaction pour un import par lot. `TcgcsvLegacyReconciler.kt:39-119` enchaîne plusieurs appels DAO par carte legacy dans la transaction de reconciliation.

5. **Rechargement full-table après sync des prix.**  
   `PriceHistoryRecorder.kt:69-75` recharge toutes les cartes, toutes les copies et tous les prix après chaque synchronisation non vide, même si aucune alerte ou aucune copie n'est concernée. Cela ajoute du CPU, de l'allocation et des I/O au worker.

6. **Migration 5→6 potentiellement coûteuse au premier upgrade.**  
   `RiftboundDatabase.kt:184-205` crée l'index `primaryRegion` avant d'exécuter une mise à jour de toute la table avec 13 tests `LIKE '%...%'`. Cette mise à jour maintient l'index pendant son exécution ; une migration par lots ou la création de l'index après la mise à jour pourrait réduire le coût de la migration.

---

## 4. Workers WorkManager — 7,5/10

### Points forts

- `PriceSyncWorker.schedulePeriodic` utilise un work unique périodique avec `ExistingPeriodicWorkPolicy.KEEP` (`PriceSyncWorker.kt:61-79`).
- Les contraintes `NetworkType.CONNECTED` et `setRequiresBatteryNotLow(true)` sont pertinentes.
- Le backoff exponentiel de 15 minutes et la limite de 3 tentatives sont définis (`:62,70-73`).
- `CancellationException` est relancée et les erreurs HTTP permanentes sont distinguées des erreurs transitoires (`:42-57`).
- `WatchlistNotificationHelper` utilise un `PendingIntent` immutable, vérifie la permission et limite le corps à 3 alertes (`:35-85`).

### Constats

1. **Synchronisation quotidienne trop globale.**  
   Le worker appelle `syncCatalogIfEmpty()` puis `syncPrices(force=false, onlyOwnedSets=false)` (`PriceSyncWorker.kt:33-39`). Cela peut charger tout le catalogue et tous les prix pertinents, puis écrire l'historique, un snapshot et évaluer les alertes.

2. **Pas d'isolation des échecs par groupe.**  
   Dans `TcgcsvPriceDataSource.kt:89-175`, les requêtes de prix d'un groupe ne sont pas protégées individuellement comme le fallback products. Une erreur peut faire échouer le lot et provoquer un retry global du worker.

3. **Retry applicatif absent hors WorkManager.**  
   Le bootstrap et les synchronisations manuelles passent par `HttpClientHelper` sans politique exponentielle propre. Le retry WorkManager ne couvre que le chemin planifié.

4. **Tests de performance absents.**  
   Les tests existants couvrent surtout la logique fonctionnelle ; aucun test ne mesure la durée, la mémoire ou la contention du worker avec l'UI.

---

## 5. Startup & navigation — 5,5/10

### Points forts

- `AppContainer` utilise des propriétés `lazy` pour la base, le réseau, les images et les repositories (`AppContainer.kt:19-84`).
- Les accès Room métier sont placés sur `Dispatchers.IO` dans le repository.
- Les grilles principales utilisent `LazyVerticalGrid`, des clés stables et des `contentType` (`CatalogScreen.kt:116-127,231-250`, `CollectionScreen.kt:177-180,337-357`).
- La navigation compose conserve/restaure l'état des tabs (`RiftboundVaultApp.kt:151-159`).

### Constats

1. **Bootstrap réseau eager au premier écran.**  
   `MainViewModel.init` appelle `bootstrapSync()` par défaut (`:225-249`), qui enchaîne `syncCatalogIfEmpty()` et `syncPrices()`. Au premier lancement ou sur base vide, le premier écran démarre donc aussi une chaîne réseau/DB lourde.

2. **Nombreux Flows dérivés collectés au startup.**  
   `RiftboundVaultApp.kt:282-297` collecte simultanément summary, cards, filtres, sets, domains, rarities, types, analytics, completion, snapshots, price movers et spotlight. Cela active plusieurs pipelines qui parcourent le catalogue complet.

3. **Initialisations lazy déclenchées depuis la composition principale.**  
   `MainActivity.kt:27-50` accède au repository dans `setContent`; `RiftboundVaultApp.kt:112-118` demande au factory le prefetcher et le cache manager. La création lazy de Coil/Room/HTTP peut ajouter du travail au chemin de première composition ; son coût doit être mesuré.

4. **Effets GPU potentiellement coûteux pendant le scroll.**  
   `RiftboundVaultApp.kt:194-213,268-274` combine haze blur/source avec `SharedTransitionLayout` autour du `NavHost`. Les images affichent aussi un shimmer par élément visible (`CardArtworkImage.kt:82-95`). Sans profilage, impossible de conclure à 60 FPS, mais c'est un candidat prioritaire pour les drops de frames.

5. **Pas de Baseline Profile ou de benchmark de startup.**  
   Aucun module/configuration Macrobenchmark ou Baseline Profile n'a été trouvé dans le projet.

---

## 6. Réseaux — 5,5/10

### Points forts

- Timeouts connect/read/write/call de 15/30/15/45 s (`HttpClientHelper.kt:153-158`).
- Réponses bornées à 15 MiB avec vérification du `Content-Length` et du flux (`HttpClientHelper.kt:82-113,138-140`).
- Annulation de l'appel OkHttp lorsque la coroutine est annulée et fermeture des réponses.
- Concurrence bornée par batches dans le catalogue/prix et par semaphore pour les images.

### Constats

1. **Aucun cache HTTP OkHttp.**  
   `defaultOkHttpClient()` ne configure pas de `Cache` (`HttpClientHelper.kt:153-158`). Le disk cache Coil ne concerne que les images. Les API JSON sont donc rejouées au réseau malgré le TTL applicatif des prix.

2. **Pas de retry applicatif explicite.**  
   Aucun interceptor ou boucle de retry exponentiel n'est présent dans `data/remote`. Le retry interne possible d'OkHttp ne couvre pas une politique applicative pour les erreurs HTTP transitoires ou les synchronisations manuelles.

3. **Bufférisation complète des réponses.**  
   `HttpClientHelper.getBytes` accumule tout le corps dans un `ByteArrayOutputStream`, puis `getString` crée une `String` et `getJson` repart d'un `ByteArrayInputStream` (`HttpClientHelper.kt:92-135`). Avec jusqu'à 15 MiB par réponse et plusieurs requêtes concurrentes, les pics mémoire peuvent être multipliés.

4. **Fallback FX séquentiel potentiellement long.**  
   `ExchangeRateDataSource.kt:20-26` essaie Frankfurter puis, seulement en cas d'échec, une seconde API. Avec le call timeout de 45 s, le pire cas théorique peut atteindre environ 90 s avant de considérer l'échec.

5. **État réseau incohérent.**  
   `NetworkMonitor.isCurrentlyOnline()` exige `INTERNET` et `VALIDATED` (`NetworkMonitor.kt:20-26`), alors que les callbacks du Flow émettent sur la seule présence d'`INTERNET` (`:36-59`). Cela peut déclencher des tentatives réseau ou des replis images incorrects derrière un captive portal.

---

## Problèmes priorisés

| Priorité | Problème | Impact potentiel |
|---|---|---|
| P1 | Bootstrap et Flows full-catalog au premier écran | Startup lent, allocations et recompositions |
| P1 | Lectures Room sans pagination et tris régionaux complexes | Latence >100 ms possible, mémoire et I/O |
| P1 | Clés/prefetch Coil non alignés sur les variantes UI | Réseau inutile, mauvaise variante, latence thumbnail/HD |
| P1 | Absence de cache/retry HTTP et bufférisation 15 MiB | Latence et pics mémoire sous réseau dégradé |
| P2 | Sync worker globale et rechargement full-table | Contention IO/CPU avec l'UI |
| P2 | Haze/shimmer/shared transitions pendant le scroll | Risque de frames <60 FPS |
| P2 | Migration 5→6 sur table entière avec index avant mise à jour | Migration lente sur gros catalogue |
| P2 | Scope du repository sans annulation visible | Risque de rétention à vérifier |

---

## Optimisations proposées — aucune appliquée

### Priorité haute

1. **Instrumenter avant d'optimiser.**  
   Ajouter des Macrobenchmark pour cold start, scroll et requêtes Room, un test de mémoire avec LeakCanary en debug, et des mesures p50/p95. Exporter les plans `EXPLAIN QUERY PLAN` pour les requêtes régionales et la requête `NOT EXISTS`.

2. **Différer le bootstrap lourd.**  
   Afficher d'abord les données Room existantes, puis planifier la synchronisation après la première frame ou via un workflow explicite. Ne lancer les analytics/showcases que lorsque leur écran est visible.

3. **Réduire les Flows full-catalog.**  
   Paginer les listes, projeter uniquement les colonnes nécessaires et splitter les analytics/showcases en flows à la demande. Éviter de reconstruire toute la liste pour les changements de préférences sans impact sur les cartes.

4. **Optimiser Room.**  
   Déplacer le calcul `unpricedSets` après le fast-path TTL, paginer les requêtes régionales, précalculer les representatives ou ajouter des index composites adaptés aux tris, et batcher les écritures/reconciliations.

5. **Aligner Coil sur l'UI.**  
   Inclure niveau, URL résolue et source dans les clés ; recalculer le fichier hors-ligne à chaque changement pertinent ; fournir au prefetcher un fournisseur du loader courant ; précharger la variante et les dimensions réellement utilisées.

6. **Sécuriser le stockage images.**  
   Refuser les contenus non-images ou non compressés, imposer une taille de sortie, utiliser des fichiers temporaires uniques et un remplacement atomique, ajouter un quota et ne jamais pruner sur une liste vide non validée. Borner aussi les pixels décodés, pas seulement les octets réseau.

### Priorité moyenne

7. **Améliorer le réseau.**  
   Ajouter un cache HTTP borné pour les GET JSON éligibles, une politique de retry exponentiel pour les erreurs transitoires (en respectant 408/429), un parsing en flux ou des tamponnements plus petits, une isolation des échecs par groupe et un cache FX avec fallback borné.

8. **Alléger les workers.**  
   Limiter la synchronisation aux sets nécessaires, chunk les écritures d'historique/snapshot et éviter le rechargement full-table lorsqu'il n'y a ni copies ni alertes à évaluer.

9. **Réduire le coût UI.**  
   Désactiver ou simplifier haze/shimmer pendant le scroll sur les appareils contraints, puis valider les gains avec des mesures de frames plutôt que des impressions.

10. **Couvrir les cas limites.**  
    Tester API 26/29/30+, les images invalides/volumineuses, le passage en ligne/hors-ligne, le redimensionnement du loader, le prefetch vide, les migrations sur gros catalogue et les réseaux captifs.

---

## Plan de validation recommandé

| Scénario | Critère à mesurer |
|---|---|
| Cold start, 10 lancements | p50 et p95 < 2 s |
| Scroll catalogue/collection, 1 842 cartes | 60 FPS constant ou p95 frame time < 16,7 ms |
| Thumbnail mémoire/disque/réseau | p95 < 500 ms |
| HD mémoire/disque/réseau | p95 < 1 s |
| Requêtes Room représentatives | p95 < 100 ms |
| Navigation répétée et prefetch | Memory typical < 150 Mo et absence de fuite après GC |
| Réseau lent, 408/429/503 et captive portal | Retry borné, pas de blocage UI, fallback correct |

---

## Conclusion

Riftbound Vault possède de bonnes fondations d'architecture et plusieurs optimisations images/Room/WorkManager, mais les cibles de performance ne sont pas démontrées et plusieurs chemins full-catalog/full-table restent coûteux. **Note indicative : 6,3/10.** Les optimisations listées doivent être validées puis ré-mesurées avant toute modification du code.

**Aucune modification de code effectuée. Seul le présent rapport a été généré.**
