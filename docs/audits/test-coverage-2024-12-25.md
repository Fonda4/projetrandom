# Audit de couverture des tests — Riftbound Vault

**Date** : 2024-12-25  
**Version auditée** : 1.3.0  
**Auditeur** : Agent test coverage  
**Mode** : audit statique du dépôt, avec tentatives d’exécution des tests ; aucun fichier de code modifié.

---

## Note globale : 6,0/10

Le seuil de **8,5/10 n’est pas atteint**. La base de tests est utile et plutôt solide pour le domaine et les données, mais la couverture de l’UI, de la DI, de certains workers et de nombreux chemins d’erreur est insuffisante.

Cette note est une **appréciation qualitative de la couverture fonctionnelle**, pas un pourcentage de lignes ou de branches mesuré. Aucun plugin JaCoCo/Kover ni rapport de couverture n’a été détecté dans le dépôt.

### Synthèse

- **92 fichiers Kotlin de production** dans `app/src/main/java` (environ **22 599 lignes**).
- **12 suites de tests**, **58 annotations `@Test`**, environ **3 086 lignes de tests**.
- Tests présents : unitaires JVM, Robolectric, Room en mémoire/migrations, MockWebServer, Compose UI sous Robolectric et WorkManager testing.
- **Aucun source set `app/src/androidTest`** : aucun test instrumenté sur émulateur/appareil n’est présent.
- Points forts : filtrage, calculateurs, parsing réseau, backup Room, migrations, validation de sécurité et contrastes de thèmes.
- Points faibles : screens et composants Compose peu testés, `CardImagePrefetcher`, `ExchangeRateDataSource`, `NetworkMonitor`, `AndroidKeystoreSecretStore`, `WatchlistNotificationHelper`, DI/navigation et nombreux cas d’erreur.
- La CI exécute `testDebugUnitTest lintDebug`, mais ni `connectedCheck` ni une mesure de couverture.

---

## 1. Inventaire des tests existants

Les chemins ci-dessous sont relatifs à `app/src/test/java/com/riftbound/vault/`.

| Suite | Tests | Type principal | Appréciation |
|---|---:|---|---|
| `data/image/ImageStorageOptimizationTest.kt` | 4 | Robolectric | Résolveur d’URL, compression WebP, coffre hors-ligne et cache ; assertion WebP conditionnelle et prefetcher non couvert. |
| `data/local/CollectionDatabaseTest.kt` | 11 | Robolectric + Room | Très bonne couverture fonctionnelle de Room/repository, migrations, backup, decks, prix et préférences ; horloges réelles et tests groupés. |
| `data/remote/CustomProxyAndWorkerTest.kt` | 2 | Robolectric + MockWebServer + Work testing | Requêtes proxy et branches de retry du worker ; le worker utilise une opération injectée, pas la synchronisation réelle complète. |
| `data/remote/RiftcodexAndTcgcsvParsingTest.kt` | 5 | JVM + MockWebServer | Parsing, pagination, fusion et enrichissement bien exercés ; peu de cas malformed/timeout/erreur HTTP. |
| `domain/model/DeckAnalyticsCalculatorTest.kt` | 3 | JVM | Agrégats et cas vide vérifiés avec des assertions chiffrées. |
| `domain/model/DomainEnginesAndSecurityTest.kt` | 8 | JVM + sécurité transversale | Filtres, codecs, encodages et URLs ; quelques noms de tests surestiment les garanties vérifiées. |
| `domain/model/PriceValuationCalculatorTest.kt` | 5 | JVM | Valorisation, variantes, conversion et priorité des sources ; le test du fallback `lowestWithShipping` ne l’exerce pas. |
| `domain/model/RulesTextFormatterTest.kt` | 3 | JVM | Formatage exact, tokens, annotated/spoken forms et sauts de ligne. |
| `domain/model/SetCompletionAndSimulatorTest.kt` | 3 | JVM | Modes de completion et simulateur avec `Random` seedé ; cas limites du simulateur encore limités. |
| `ui/ViewModelsAndUiSmokeTest.kt` | 6 | Robolectric + Compose UI | Smoke tests utiles de screens/composants, mais pas de navigation complète ni de couverture exhaustive. |
| `ui/ViewModelsTest.kt` | 6 | Robolectric + Room/DataStore | Flux des ViewModels testés avec des fakes ; `runBlocking`, dispatcher non confiné et timeouts réels réduisent le déterminisme. |
| `ui/theme/RegionThemeContrastTest.kt` | 2 | JVM | Contrastes WCAG statiques des palettes et badges ; pas de rendu dynamique des thèmes. |
| **Total** | **58** | | |

---

## 2. Couverture par couche

| Couche | Note indicative | Couverture constatée | Principaux manques |
|---|---:|---|---|
| `domain/` | **8,5/10** | Moteurs de filtre, codecs, analytics, valuation, completion, simulateur et formatter bien testés. | Parsers d’enums, modèles computed, cas invalides et branches de valuation/simulateur à compléter. |
| `data/local/` | **8,0/10** | Room, DAO via repository, migrations 1→6, backup, préférences et `SafeJsonFileReader`. | `AndroidKeystoreSecretStore`, requêtes DAO non couvertes, migration de secret legacy, FX et erreurs DataStore. |
| `data/remote/` | **7,0/10** | Riftcodex, TCGCSV, proxy custom, hybrid catalog et liens marketplace avec MockWebServer. | `ExchangeRateDataSource`, `NetworkMonitor`, limites/erreurs/cancellation de `HttpClientHelper`. |
| `data/image/` | **6,0/10** | URL resolver, WebP, offline store et cache manager. | `CardImagePrefetcher` absent ; `CardImageLoaderFactory` partiellement testé. |
| `data/repository/` | **7,5/10** | `CollectionRepository` fortement exercé indirectement ; backup, reconciliation et historique via les tests d’intégration. | Tests isolés des transactions, rollbacks, entrées invalides et cas concurrence/erreur. |
| `ui/viewmodel/` | **7,0/10** | Les trois ViewModels sont instanciés et plusieurs flux testés. | Sync/loading/errors, FX, images, watchlist et CRUD decks dans `CardDetailViewModel`/`DecksViewModel`. |
| `ui/screens/` | **3,0/10** | Smoke tests de `DecksScreen`, `CollectionScreen` et `SettingsScreen`. | Huit screens sans test effectif, dont `CatalogScreen` (branche inaccessible dans le test) et les écrans de détail/deck. |
| `ui/components/` | **3,0/10** | Quelques composants via `SearchAndFilterHeader`, `SetCompletionBottomSheet` et `RegionThemeGridSection`. | La majorité des 19 fichiers de composants n’a aucun test ciblé ; couverture seulement indirecte via les screens. |
| `ui/theme/` | **6,0/10** | Contrastes statiques des 10 thèmes et des badges de domaines. | `Theme.kt`/`DomainTheme.kt`, changement dynamique et rendu Compose non testés. |
| `worker/` | **4,0/10** | Branches success/retry/failure de `PriceSyncWorker` avec opération injectée. | `WatchlistNotificationHelper`, scheduling, factory, erreurs permanentes et synchronisation réelle. |
| `di/`, application et navigation | **1,0/10** | Aucun test ciblé détecté. | `AppContainer`, `RiftboundApplication`, `MainActivity`, `RiftboundVaultApp` et `AppRoutes`. |

### Classes ou fichiers non/peu testés à prioriser

- **Images** : `data/image/CardImagePrefetcher.kt` ; parties de `CardImageLoader.kt` (`readInitialCacheLimit`, `create`).
- **Local/sécurité** : `AndroidKeystoreSecretStore` dans `data/local/SecretKeyStore.kt` ; les nombreux setters et la migration de secret de `UserPreferencesRepository.kt`.
- **Réseau** : `ExchangeRateDataSource.kt`, `NetworkMonitor.kt`, et les chemins d’erreur/limite de `HttpClientHelper.kt`.
- **Workers** : `WatchlistNotificationHelper.kt`, `RiftboundWorkerFactory` et `PriceSyncWorker.schedulePeriodic`.
- **Screens sans test effectif** : `AddCardToDeckBottomSheet`, `CardDetailDialogs`, `CardDetailScreen`, `CardPriceComponents`, `CatalogScreen`, `DeckCards`, `DeckDetailScreen`, `DeckSimulatorDialog`.
- **Composants sans test ciblé** : `BinderFlipPager`, `CardArtworkImage`, `CardImageRequestBuilder`, `CardSkeletonGrid`, `CollectionAnalyticsSection`, `DeckAnalyticsCard`, `DisplayFormatters`, `FloatingHextechNavBar`, `Interactive3DCard`, `RegionAndChampionBrowser`, `RiftCardGridItem`, `SharedTransitionLocals`, `SyncStatusBanner`, `VicoCharts`, `ViewModeBar`. `CardFilterBottomSheet` est seulement exercé indirectement via le header.
- **Application/navigation** : `MainActivity.kt`, `RiftboundApplication.kt`, `di/AppContainer.kt`, `ui/RiftboundVaultApp.kt`, `ui/AppRoutes.kt`.

---

## 3. Qualité des tests

### Points forts

- Nommage en backticks généralement explicite et orienté comportement.
- Assertions souvent précises sur les valeurs, les listes et les états.
- Bonne utilisation des fakes, de Room in-memory, de MockWebServer et de `Random(42)`/`Random(99)` pour les tirages.
- Nettoyage de plusieurs fichiers temporaires et des bases en mémoire.

### Problèmes à corriger

| Emplacement | Constat | Impact |
|---|---|---|
| `data/image/ImageStorageOptimizationTest.kt:87` | La taille WebP n’est assertée que dans `if (isWebpBytes(...))`. | Le test peut passer sans garantir que la sortie est bien un WebP compact. |
| `domain/model/PriceValuationCalculatorTest.kt:187-207` | Le test nommé `falls back to lowestWithShipping...` n’appelle pas `evaluateOwnedCard` avec ce prix ; il teste seulement `isIlliquid`. | Le fallback annoncé n’est pas couvert. |
| `ui/ViewModelsAndUiSmokeTest.kt:265-320` | `CatalogScreen` est dans la branche `currentTab == 2`, jamais atteinte ; le test ne vérifie pas que les prix restent visibles sur Catalog. | Le nom « hides prices on Collection only » est surestimé. |
| `domain/model/DomainEnginesAndSecurityTest.kt:389-392` | Le test « linear time » vérifie seulement `startsWith("vi")`. | Ni la complexité ni le résultat complet de normalisation ne sont démontrés. |
| `domain/model/DomainEnginesAndSecurityTest.kt:303-310` | Le test à 2 000 cartes vérifie seulement que le résultat est non vide et satisfait des prédicats, sans nombre exact attendu. | Des résultats incorrects mais non vides peuvent passer. |
| `data/local/CollectionDatabaseTest.kt:125,290,350,538` | `System.currentTimeMillis()` alimente TTL et historique. | Risque de flakiness aux frontières de 24 h/jour ; une horloge injectée est préférable. |
| `ui/ViewModelsTest.kt:57,93-260` | `runBlocking`, `Dispatchers.Unconfined` et `withTimeout` réels. | Tests moins déterministes et dépendants du temps réel/charge machine. |
| `data/local/CollectionDatabaseTest.kt:565-622` | Les preferences DataStore partagées ne sont pas réinitialisées systématiquement ; les préférences image sont modifiées en fin de test. | Fuite d’état possible entre tests. |
| `data/local/CollectionDatabaseTest.kt:204-273` | Le nom annonce migration 1→4 alors que le test exécute les migrations jusqu’à la version 6 ; nettoyage sans `finally`. | Nommage trompeur et état fichier potentiellement résiduel en cas d’échec. |
| `ui/theme/RegionThemeContrastTest.kt:9,49` | Style de nommage avec underscores différent des autres suites. | Cohérence de nommage à améliorer, sans impact fonctionnel. |

Plusieurs tests regroupent de nombreux comportements dans une seule méthode. Ils sont utiles comme tests d’intégration, mais il serait préférable de les splitter pour isoler les régressions et améliorer les messages d’échec.

---

## 4. Tests manquants proposés

Ces propositions sont **uniquement des recommandations** ; aucune implémentation n’est faite sans validation.

| Priorité | Couche | Tests à ajouter |
|---|---|---|
| **P0** | UI/navigation | Tests Compose des screens de détail carte/deck, ajout à un deck, simulateur, Catalog et navigation `RiftboundVaultApp` : états vide/loading/erreur, callbacks, accessibilité et préservation de l’état. |
| **P0** | Sécurité locale | Tests instrumentés de `AndroidKeystoreSecretStore` : chiffrement/déchiffrement, suppression, corruption du fichier, absence de clair dans le fichier et persistance après recréation. |
| **P0** | Réseau | Tests `HttpClientHelper` pour HTTP error, declared/chunked `maxBytes`, cancellation et sanitization des URLs ; tests `ExchangeRateDataSource` pour fallback et taux invalides ; tests `NetworkMonitor` pour callbacks. |
| **P1** | Images | Tests `CardImagePrefetcher` : déduplication, URLs vides, cache hit, concurrence bornée, progression, HTTP error, corps vide/oversize et pruning. |
| **P1** | Préférences/repository | Tests de tous les setters `UserPreferencesRepository`, FX manuel/auto, migration de secret legacy, erreurs DataStore ; tests de rollback et inputs invalides de `CollectionBackupManager`. |
| **P1** | Workers/notifications | Tests des erreurs HTTP 400/408/429, `CancellationException`, scheduling/factory, synchronisation réelle et notifications selon permission/API level. |
| **P1** | ViewModels | Tests des états sync/error/prefetch, FX, cache images et watchlist dans `MainViewModel` ; CRUD decks, zones, export/import et feedback dans `DecksViewModel`/`CardDetailViewModel`. |
| **P2** | Domain/DAO/theme | Parsers d’enums et valeurs par défaut, entrées invalides du codec/simulateur, bases `LAST_SALE`/`LANDED_WITH_SHIPPING`, requêtes DAO/contraintes, rendu dynamique des thèmes et paires de couleurs restantes. |

---

## 5. Exécution et CI

- `.github/workflows/ci.yml` exécute `./gradlew testDebugUnitTest lintDebug --no-daemon` avec JDK 21 sur push/PR.
- Les tentatives locales de `./gradlew testDebugUnitTest --no-daemon` ont été bloquées par la configuration de l’environnement : absence de `JAVA_HOME`, verrou de configuration cache détenu par un autre processus, puis absence de `ANDROID_HOME`.
- Une dernière tentative avec le JDK et le SDK Android fournis via l’environnement, sans configuration cache ni build cache, a été arrêtée pendant la résolution des dépendances Gradle, après plusieurs minutes, sans produire de résultat de tests. **Aucun résultat de tests verts n’est utilisé pour justifier la note.**
- Le rapport repose donc sur l’analyse statique des sources et des tests, pas sur un taux de couverture mesuré.

---

## Conclusion

La couverture est **solide sur le domain et partiellement solide sur data**, mais trop faible sur l’UI, la DI/navigation, les workers et les chemins d’erreur pour atteindre le seuil de **8,5/10**. La note globale retenue est **6,0/10**.

Les tests manquants sont listés ci-dessus comme propositions à valider avant toute modification. **Aucun fichier de code n’a été modifié.**
