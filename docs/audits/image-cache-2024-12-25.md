# Audit images & cache — Riftbound Vault

**Date du rapport :** 2024-12-25  
**Version auditée :** 1.3.0 (`app/build.gradle.kts`)  
**Auditeur :** agent image cache auditor  
**Mode :** audit statique du code et de son intégration ; aucun fichier de code modifié.

**Fichiers principaux examinés :** `CardImageLoader.kt`, `CardImageCacheManager.kt`, `CardImagePrefetcher.kt`, `CardImageUrlResolver.kt`, `OfflineCardImageStore.kt`, `WebpImageCompressor.kt`, `ImageStorageModels.kt`, `CardArtworkImage.kt` et `CardImageRequestBuilder.kt`. Les appels d’intégration dans `AppContainer`, `RiftboundVaultApp`, `CollectionRepository`, `MainViewModel` et `HybridCatalogDataSource`, ainsi que la configuration Gradle et les tests images, ont été confrontés au code.

---

## Synthèse

**Note globale indicative : 6,3/10.**

La base est correctement structurée : Coil 3 est présent avec des caches mémoire et disque bornés, le Coffre hors-ligne est séparé de `cacheDir`, le préchargement limite sa concurrence et les URL Sanity/TCGplayer sont partiellement spécialisées par niveau de qualité.

La note est toutefois inférieure à 8/10 car plusieurs garanties annoncées ne sont pas effectives :

- le HD Sanity ne fixe pas la largeur 744 px et le TCGplayer reste en JPEG ;
- le mode `dataSaverEnabled=false` transforme une demande `THUMBNAIL` en image HD ;
- les clés mémoire ne distinguent pas les variantes réseau, Hors-ligne, `dataSaver` ou les niveaux de qualité ;
- le chemin de préchargement Coil utilise l’URL brute et une taille 1×1, sans garantir la variante consommée par l’UI ;
- la compression peut retourner les octets d’origine, qui sont ensuite enregistrés avec une extension `.webp` sans validation ;
- aucune instrumentation ne permet de confirmer les tailles, latences ou le taux de hit demandés.

Les optimisations ci-dessous sont **proposées uniquement** et restent soumises à validation avant toute modification.

## Notes par axe

| Axe | Note | Appréciation |
|---|---:|---|
| Stratégie 2 niveaux | 6,0/10 | Niveaux et résolveurs présents, mais dimensions, formats et comportement Hors-ligne incomplets |
| Compression WebP | 6,5/10 | Branches API correctes et downsampling, mais passthrough et fallback non validés |
| Cache mémoire & disque Coil 3 | 8,0/10 | Configuration saine et bornée ; référence du prefetcher à revisiter après redimensionnement |
| Offline store | 6,0/10 | Séparation persistante et pruning utiles, mais quota, atomicité et nettoyage automatique incomplets |
| Prefetcher intelligent | 5,5/10 | Concurrence bornée, mais chemin Coil peu aligné avec les requêtes UI et gestion d’erreurs perfectible |
| Résolution d’URL | 5,5/10 | Sanity/TCGplayer partiels ; pas de fallback runtime Riot/Sanity vers TCGplayer |
| **Moyenne des six axes** | **6,3/10** | Audit statique, non un benchmark de performance |

---

## 1. Stratégie 2 niveaux — 6,0/10

### Points conformes

- `ImageQualityTier` définit bien `THUMBNAIL` et `HD`.
- Les grilles utilisent par défaut `THUMBNAIL`, tandis que le détail et la vue 3D utilisent `HD`.
- Pour Sanity, le thumbnail demande `w=360`, `fm=webp`, `q=78`.
- Pour TCGplayer, les variantes `_in_400x400.jpg` et `_in_1000x1000.jpg` sont reconnues.
- Les paramètres Sanity `w`, `fm` et `q` existants sont remplacés proprement, sans supprimer les autres paramètres de requête.

### Écarts aux objectifs

1. **Le HD Sanity n’impose pas 744×1039.**  
   `CardImageUrlResolver.kt:35` appelle `applySanityParams(width = null, ...)` ; les lignes 73–80 suppriment alors `w` sans en ajouter un nouveau. La source peut donc fournir une image native plus grande ou plus petite que la cible.

2. **Le thumbnail n’est pas toujours compact.**  
   `CardImageUrlResolver.kt:29` conditionne le thumbnail au `dataSaverEnabled`. Avec `false`, une demande `THUMBNAIL` utilise la branche HD. Le test existant documente ce comportement, mais il ne correspond pas à une garantie stricte des deux niveaux demandés.

3. **TCGplayer ne respecte pas l’objectif WebP.**  
   Les lignes 40–42 produisent des URL `.jpg` en 400×400 ou 1000×1000. La compression locale WebP du Coffre ne corrige pas les chargements réseau directs.

4. **Le HD Hors-ligne peut être une image compacte.**  
   `CardImageRequestBuilder.kt:53–58` utilise `offlineFile` pour le HD lorsque l’appareil est hors-ligne. Or ce fichier est produit par `resolveOfflineCompact` avec une largeur de 480 px. Le niveau HD n’est donc pas garanti dans ce cas.

5. **Les variantes ne sont pas isolées dans le cache mémoire.**  
   `CardImageUrlResolver.kt:61–63` construit les clés à partir de l’URL brute uniquement. `CardImageRequestBuilder.kt:43–58` réutilise ces clés pour le fichier Hors-ligne ou l’URL réseau, sans inclure la variante résolue, le `dataSaver`, l’état en ligne ou la source des octets. Une image compacte Hors-ligne et une image HD réseau peuvent ainsi partager la même clé `rift_hd:<url>`.

## 2. Compression WebP — 6,5/10

### Points conformes

- `WebpImageCompressor.kt:83–88` utilise `WEBP_LOSSY` sur API 30+ et le fallback `WEBP` sur les versions antérieures.
- `minSdk = 26` dans `app/build.gradle.kts` rend ce fallback pertinent pour API 26–29.
- Le downsampling cible 480 px par défaut avec une qualité de 78 et une lecture réseau bornée à 10 Mo.
- La détection RIFF/WEBP existe.

### Risques et non-conformités

1. **Le passthrough ne garantit ni les dimensions ni la compacité.**  
   `WebpImageCompressor.kt:37–38` retourne directement tout WebP de moins de 96 Kio, sans examiner sa largeur ou sa qualité. Cela peut contredire l’objectif de 20–40 Kio indiqué dans le KDoc et fausser les métriques de thumbnail/Hors-ligne.

2. **Les octets d’origine sont une valeur de fallback acceptée.**  
   Les lignes 45–46, 53–54 et 68 retournent `rawBytes` si le décodage ou la compression échoue. `CardImagePrefetcher.kt:164–165` enregistre ensuite ces octets via `store.saveBytes`, qui leur donne une extension `.webp`.

3. **Aucun contrôle de type ou d’intégrité en amont.**  
   Le téléchargement accepte toute réponse HTTP réussie dont le corps est non vide et sous la limite. Il ne vérifie pas le `Content-Type`, ne valide pas les dimensions avant l’écriture et ne refuse pas explicitement un corps non-image.

4. **La taille de sortie n’est pas contrôlée.**  
   Ni le compresseur ni `OfflineCardImageStore.saveBytes` n’imposent une taille maximale après compression. Les cibles de 27 Kio/109 Kio ne sont donc pas des invariants du code.

## 3. Cache mémoire & disque Coil 3 — 8,0/10

### Points conformes

- La version déclarée est Coil **3.5.0** (`gradle/libs.versions.toml`).
- `CardImageLoader.kt:43–60` configure :
  - le fetcher réseau OkHttp ;
  - un `MemoryCache` avec `maxSizePercent(..., 0.25)` ;
  - un `DiskCache` borné dans `cacheDir/riftbound_card_images` ;
  - une limite disque par défaut de 100 Mo, avec un minimum technique de 1 Mo.
- Le cache disque Coil est borné en LRU ; le Coffre persistant est dans un autre répertoire.
- `CardImageCacheManager` expose les statistiques, redimensionne le cache, vide Coil sans supprimer le Coffre et conserve les fichiers Hors-ligne lors d’une purge Coil.
- Les opérations de mesure et de redimensionnement sont exécutées sur `Dispatchers.IO` avec un mutex.

### Points à corriger ou à valider

1. **Le prefetcher conserve une référence figée à l’ImageLoader.**  
   `AppContainer.kt:50–56` le construit avec `imageLoader = imageLoader`. Lorsque `CardImageCacheManager.kt:65–72` arrête l’ancien loader et en crée un nouveau après changement de limite, le prefetcher peut conserver l’instance arrêtée. L’UI, elle, passe par le getter `currentImageLoader`.

2. **Aucune métrique de hit/miss n’est exposée.**  
   La configuration des caches ne permet pas de démontrer le taux de hit supérieur à 80 %.

3. **Les clés explicites de l’UI doivent être alignées avec les clés disque.**  
   Le préchargement et les requêtes UI n’utilisent pas systématiquement la même URL résolue ; ce point est détaillé dans la section Prefetcher.

## 4. Offline store — 6,0/10

### Points conformes

- Le répertoire persistant est `filesDir/offline_card_images`, distinct du cache volatile Coil.
- Les noms de fichiers sont des empreintes SHA-256 de l’URL nettoyée, ce qui évite d’exposer les URL dans les noms.
- `getExistingFile`, `pruneToKeep`, `clearAll` et `measureUsage` sont présents.
- Le pruning est appelé lors du prefetch par défaut (`pruneStale=true`) et après certaines mutations de la collection dans `CollectionRepository`.

### Risques et non-conformités

1. **Nettoyage automatique partiel.**  
   Il n’y a pas de planification ou de purge au démarrage dans le chemin examiné. Le nettoyage dépend du prefetch manuel et de mutations particulières. De plus, `CardImagePrefetcher.kt:46–51` exécute `pruneToKeep` avant de tester si la liste est vide : une liste active vide peut supprimer tout le Coffre.

2. **Aucun quota du Coffre.**  
   Il n’y a ni limite de nombre de fichiers ni limite d’octets totale. Avec un passthrough jusqu’à 96 Kio, un fallback sur les octets bruts et une entrée réseau acceptant jusqu’à 10 Mo, la croissance n’est pas bornée par ce composant.

3. **Écriture de remplacement non atomique.**  
   `OfflineCardImageStore.kt:32–42` utilise un nom `.tmp` prévisible, supprime la cible existante avant le renommage, puis peut faire une copie de secours. En cas d’échec ou de concurrence sur une même URL, l’ancienne image peut être perdue ou le temporaire partagé.

4. **Les fichiers existants ne sont pas validés.**  
   `getExistingFile` ne vérifie que l’existence et une taille non nulle. Un fichier corrompu ou non-WebP est considéré comme disponible.

5. **Statistiques incomplètes.**  
   `measureUsage` ne compte que les fichiers `.webp`, pas les `.tmp` ou autres fichiers présents dans le répertoire.

## 5. Prefetcher intelligent — 5,5/10

### Points conformes

- Dédoublonnage des URL et semaphore borné entre 1 et 4 exécutions concurrentes.
- Progression et comptage des éléments déjà présents.
- Chemin Hors-ligne utilisant `resolveOfflineCompact`, la compression puis le Coffre persistant.
- Lecture réseau bornée à 10 Mo.

### Écarts et risques

1. **Le fallback Coil ne prépare pas nécessairement la variante affichée.**  
   `CardImagePrefetcher.kt:130–135` construit la requête avec `.data(url)` et `.size(Size(1, 1))`. L’UI utilise en revanche `CardImageUrlResolver.resolve(...)` aux lignes 46 et 53 du `CardImageRequestBuilder`. Pour Sanity et TCGplayer, l’URL brute et l’URL résolue diffèrent.

2. **La vérification du cache disque utilise également l’URL brute.**  
   `CardImagePrefetcher.kt:107–110` appelle `diskCache.openSnapshot(url)`. Elle ne garantit pas la présence de l’entrée produite par la requête UI résolue. Le préchargement peut donc retélécharger ou peupler une variante inutile.

3. **Le repli silencieux change la destination du cache.**  
   Si `offlineStore` ou `okHttpClient` est nul, `prefetchToOfflineVault` délègue à `prefetchUrls` (lignes 42–44). L’appelant peut croire que le Coffre est rempli alors que seul le cache Coil est sollicité.

4. **Gestion d’erreurs du lot perfectible.**  
   Le chemin Hors-ligne intercepte les erreurs par image avec `runCatching`, mais `prefetchUrls` n’intercepte pas les exceptions de `imageLoader.execute`. Une exception non interceptée peut interrompre l’ensemble du `awaitAll`.

5. **Déclenchement manuel dans le chemin examiné.**  
   `MainViewModel.prefetchOwnedImages` appelle le prefetch à la demande. Aucun déclenchement automatique récurrent n’est visible dans ce flux.

## 6. Résolution d’URL — 5,5/10

### Points conformes

- Résolution spécifique Sanity et TCGplayer pour les deux niveaux.
- Conservation des paramètres Sanity non concernés.
- Les suffixes TCGplayer connus sont remplacés de manière insensible à la casse.
- `HybridCatalogDataSource.upgradeTcgplayerImageUrl` fournit une URL TCGplayer pour certaines cartes TCGCSV ou en l’absence d’URL.

### Écarts

1. **Pas de fallback runtime en cas d’échec Sanity.**  
   `CardImageUrlResolver.kt:45` retourne les hôtes inconnus tels quels. Il n’existe pas de bascule vers TCGplayer lorsque Sanity/Riot échoue ou lorsqu’une URL Riot n’est pas reconnue. Le fallback TCGCSV est une étape d’ingestion du catalogue, pas un fallback réseau de l’image.

2. **Pas de résolution Riot explicite.**  
   Seuls les marqueurs `cmsassets.rgpub.io/sanity/images/` et `tcgplayer-cdn.tcgplayer.com/product/` sont traités.

3. **Les variantes TCGplayer non reconnues restent inchangées.**  
   `replaceTcgplayerVariant` ne connaît que quatre suffixes ; une autre variante peut donc contourner la stratégie 2 niveaux.

4. **Les clés mémoire ne reflètent pas la résolution effective.**  
   Comme indiqué précédemment, les clés sont fondées sur l’URL brute et le seul préfixe de niveau, ce qui ne suffit pas à distinguer toutes les sources et variantes.

---

## Métriques cibles

| Métrique cible | Éléments du code | Verdict |
|---|---|---|
| Thumbnail ~27 Kio | Sanity `w=360&q=78&fm=webp` ; TCGplayer 400×400 JPEG | **Non validé** : aucun benchmark d’octets et format TCGplayer différent |
| HD 744×1039 ~109 Kio | Sanity sans largeur imposée ; TCGplayer 1000×1000 JPEG ; Hors-ligne 480 px | **Non validé** : dimensions et format non garantis |
| Thumbnail < 500 ms | Cache Coil configuré, shimmer et crossfade désactivé | **Non mesuré** : aucune latence instrumentée |
| HD < 1 s | Cache Coil et placeholder mémoire thumbnail | **Non mesuré** : aucune latence instrumentée |
| Hit rate cache > 80 % | Caches mémoire/disque bornés | **Non mesuré** : aucun compteur hit/miss |

Les tests `ImageStorageOptimizationTest` vérifient principalement les paramètres d’URL, une compression conditionnelle, le store et le manager sous Robolectric SDK 35. Ils ne démontrent ni les tailles cibles, ni les latences, ni le hit rate, ni les comportements API 26–29. Les tests n’ont pas été exécutés pendant cet audit : l’exécutable `java` n’est pas disponible dans l’environnement (`java: command not found`).

---

## Optimisations proposées — aucune appliquée

### Priorité haute

1. **Rendre les clés de cache sensibles aux variantes.**  
   Inclure au minimum le niveau, l’URL résolue et la source des données (réseau ou fichier Hors-ligne) dans les clés mémoire/disque. Définir explicitement si une image Hors-ligne 480 px peut servir de HD.

2. **Aligner le prefetch sur les requêtes UI.**  
   Résoudre l’URL selon le niveau avant la requête Coil, utiliser les dimensions réelles attendues et vérifier la même clé disque. Remplacer la requête 1×1 par une stratégie de préchargement cohérente avec l’affichage.

3. **Actualiser la référence de l’ImageLoader après redimensionnement.**  
   Fournir au prefetcher un fournisseur ou un accesseur vers `currentImageLoader`, ou recréer le prefetcher avec le nouveau loader.

4. **Valider les images avant écriture.**  
   Contrôler le type MIME et le décodage, refuser les octets bruts en cas d’échec de compression, vérifier la taille de sortie et ne jamais enregistrer un contenu non-image avec l’extension `.webp`.

5. **Sécuriser les écritures et le pruning.**  
   Utiliser un temporaire unique et un remplacement atomique qui préserve l’ancienne image en cas d’échec. Ne pas pruner sur une liste vide non validée ; planifier une purge après snapshot réussi des URL actives.

### Priorité moyenne

6. **Définir et tester la sémantique des deux niveaux.**  
   Imposer les dimensions Sanity supportées par le CDN, choisir un format TCGplayer compatible ou réviser la cible WebP, et clarifier le comportement quand `dataSaverEnabled=false`.

7. **Ajouter un quota au Coffre Hors-ligne.**  
   Limiter le nombre et/ou le volume total, avec une politique LRU ou une expiration explicite pour les images non actives.

8. **Instrumenter les métriques.**  
   Mesurer les octets par variante, les latences mémoire/réseau/décodage, les hits/miss mémoire et disque, et le volume Hors-ligne. Définir une fenêtre de mesure et des percentiles avant de revendiquer les cibles.

9. **Étendre les tests.**  
   Couvrir API 26, 29 et 30+, les WebP volumineux, les contenus invalides, les URL Riot/inconnues, les transitions en ligne/Hors-ligne, l’isolation des clés, le prefetch vide et le redimensionnement du loader.

---

## Conclusion

Le système possède une architecture de base saine, mais il ne satisfait pas encore les garanties fonctionnelles et mesurables demandées. **Note : 6,3/10.** Les optimisations sont listées à titre de propositions ; **aucun fichier de code n’a été modifié pendant cet audit**. Seul le présent rapport a été généré.
