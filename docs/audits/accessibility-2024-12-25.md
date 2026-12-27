# Audit d’accessibilité — Riftbound Vault

**Date du rapport :** 2024-12-25  
**Version auditée :** 1.3.0  
**Auditeur :** Agent accessibility checker  
**Périmètre :** `ui/theme/`, `ui/screens/`, `ui/components/`, navigation principale, `AndroidManifest.xml` et `RegionThemeContrastTest.kt`  
**Contrainte respectée :** aucun fichier de code modifié. Le présent rapport est le seul livrable créé.

---

## 1. Synthèse

Note globale indicative : **6,3/10**.

| Aspect | Note | Résultat principal |
|---|---:|---|
| Contrastes WCAG AA | **7,5/10** | Les paires couvertes par le test existant passent dans le calcul indépendant, mais des bordures, couleurs fixes et chips translucides ne respectent pas les seuils. |
| Touch targets — 48 × 48 dp et espacement 8 dp | **4/10** | Plusieurs cibles de 38, 40 ou environ 26 dp et de nombreux espacements de 4–6 dp. |
| TalkBack, descriptions, sémantique et focus | **6/10** | Base riche (descriptions, rôles et états sur plusieurs composants), mais états manquants, actions imbriquées et graphiques sans alternative. |
| Dynamic font / utilisation de `sp` | **8/10** | Aucun `fontSize` ou `lineHeight` en `dp` détecté ; hauteurs fixes et troncatures restent à valider aux grandes échelles. |
| Navigation clavier / D-pad | **5/10** | Les contrôles Compose standard sont focusables, mais le zoom, le panoramique 3D et certains marqueurs sont gesture-only. |
| Support RTL | **7/10** | `supportsRtl`, `start/end` et icônes `AutoMirrored` sont présents ; l’indicateur de la navigation flottante est incorrect en RTL. |

**Conclusion :** l’application ne doit pas être déclarée conforme WCAG AA en l’état. Les corrections sont proposées ci-dessous, mais **aucune correction de code n’a été appliquée**.

> Le critère tactile retenu est celui demandé pour cet audit : 48 × 48 dp avec 8 dp d’espacement. Il est plus strict que le minimum WCAG 2.2 AA de 24 × 24 CSS px, qui comporte par ailleurs des exceptions.

---

## 2. Méthode et limites

### Revues effectuées

- Lecture des 3 fichiers de `ui/theme/`.
- Lecture des 11 fichiers de `ui/screens/`.
- Lecture des 19 fichiers de `ui/components/`.
- Vérification de `MainActivity.kt`, `RiftboundVaultApp.kt`, `AppRoutes.kt` et `AndroidManifest.xml` pour la navigation et le RTL.
- Lecture de `RegionThemeContrastTest.kt` et recherche des autres tests UI/accessibilité.
- Calcul WCAG 2.1 indépendant : luminance relative et ratio `(L1 + 0,05) / (L2 + 0,05)`, avec seuils 4,5:1 pour le texte et 3:1 pour les informations visuelles non textuelles.

### Limites importantes

- Aucun appareil, émulateur, TalkBack, clavier physique ou test RTL/font-scale dynamique n’a été exécuté.
- Les dimensions rendues des composants Material 3 et de Vico peuvent dépendre de leurs contraintes parents ; les cas sans dimension explicite sont signalés comme risques, pas comme des mesures à l’exécution.
- Les fonds d’images, dégrades, blur Haze et transparences composites ne peuvent pas être certifiés par une simple lecture du code.
- Le test Gradle n’a pas abouti : après configuration de `JAVA_HOME` et `ANDROID_HOME`, `compileDebugKotlin` a échoué parce que plusieurs artefacts Kotlin n’ont pas pu être téléchargés depuis `repo.maven.apache.org` (résolution DNS/réseau indisponible). **Aucun résultat JUnit de `RegionThemeContrastTest` n’est donc affirmé.** Les ratios ci-dessous proviennent du calcul indépendant.

---

## 3. Contrastes WCAG AA

### 3.1 Résultat du test existant et calcul indépendant

`RegionThemeContrastTest.kt` vérifie, pour chacun des 10 thèmes, les paires principales `onBackground`, `onSurface`, `onSurfaceVariant`, `onPrimary`, `onPrimaryContainer`, `onSecondary`, `onSecondaryContainer`, `primary/surface`, `secondary/surface`, la navigation et `outline/surface`, ainsi que les badges de domaine.

Le calcul indépendant confirme que **toutes les paires couvertes par ce test respectent les seuils demandés**. Les badges de domaine de base passent également.

| Thème | Minimum texte des paires déjà testées | `outline/surface` | Réserve supplémentaire principale |
|---|---:|---:|---|
| Hextech | 6,63:1 | 3,77:1 | `outlineVariant` < 3:1 |
| Ixtal | 7,35:1 | 3,68:1 | `outlineVariant` < 3:1 |
| Ionia | 7,88:1 | 3,29:1 | `outlineVariant` < 3:1 ; `outline/surfaceVariant` = 2,88:1 si utilisé |
| Freljord | 7,46:1 | 3,72:1 | `outlineVariant` < 3:1 |
| Demacia | 5,32:1 | 4,76:1 | Plusieurs couleurs fixes et accents translucides < 4,5:1 |
| Shadow Isles | 7,40:1 | 3,48:1 | `outlineVariant` < 3:1 |
| Noxus | 6,61:1 | 3,20:1 | `outlineVariant` < 3:1 ; `outline/surfaceVariant` = 2,87:1 si utilisé |
| Shurima | 7,81:1 | 3,58:1 | `outlineVariant` < 3:1 |
| The Void | 6,71:1 | 3,14:1 | `outlineVariant` < 3:1 ; `outline/surfaceVariant` = 2,80:1 si utilisé |
| Targon | 7,49:1 | 3,53:1 | `outlineVariant` < 3:1 |

Ces minima ne constituent pas une certification de tous les écrans : le test ne couvre pas les couleurs codées en dur, les fonds composites, les chips avec alpha ni toutes les combinaisons de rôles Material.

### 3.2 Non-conformités confirmées

#### A. `outlineVariant` sous 3:1 sur les 10 thèmes

Sur `surface`, les ratios `outlineVariant/surface` vont de **1,36:1 à 1,61:1**. Sur `surfaceVariant`, ils vont de **1,20:1 à 1,32:1**, donc également sous 3:1.

Exemples d’usages comme bordure de composant ou indication d’état :

- `ui/components/ViewModeBar.kt:58` — bordure du groupe de modes ;
- `ui/components/RegionAndChampionBrowser.kt:211,293,349` — bordures des cartes région/champion ;
- `ui/screens/DeckSimulatorDialog.kt:90-97` — bordure des cartes de main, notamment non sélectionnées ;
- `ui/screens/CardDetailScreen.kt:536,1111` — bordures de badges ;
- `ui/components/CardFilterBottomSheet.kt:287,333` — bordures des contrôles d’énergie/puissance.

Les `HorizontalDivider` purement décoratifs ne sont pas nécessairement soumis au seuil 3:1. En revanche, une bordure qui identifie un composant cliquable, un état sélectionné ou une zone interactive doit atteindre 3:1 avec son fond adjacent.

#### B. Couleurs fixes sur les surfaces claires de Demacia

Demacia est le seul thème clair. Plusieurs couleurs Hextech fixes, destinées aux fonds sombres, sont utilisées sur des conteneurs Material thémés. Les ratios suivants sont calculés sur `surface = #FFFFFF` de Demacia :

| Couleur fixe | Ratio sur `surface` Demacia | Exemples d’usages confirmés sur un conteneur thémé |
|---|---:|---|
| `PositiveGreen` / `#4ADEA7` | **1,71:1** | `CardDetailScreen.kt:378,773`, `DeckCards.kt:404`, `DeckDetailScreen.kt:693,858`, `CollectionAnalyticsSection.kt:361` |
| `DangerRed` / `#FCA5A5` | **1,90:1** | `CardDetailDialogs.kt:339,732`, `CardDetailScreen.kt:685` |
| `FoilPurple` / `#D6B8FF` | **1,73:1** | `CardDetailDialogs.kt:295,364`, `CardPriceComponents.kt:77` sur une variante translucide |
| `#A8B8CE` (TextSecondary) | **2,02:1** | `CollectionAnalyticsSection.kt:354` |

Sur `surfaceVariant` de Demacia (`#EAE7DC`), ces ratios sont encore plus faibles, par exemple 1,38:1 pour `PositiveGreen` et 1,53:1 pour `DangerRed`. Pour `CardPriceComponents.kt:77`, la composition de `FoilPurple` sur la variante à alpha 0,60 donne environ **1,52:1**.

Les textes clairs placés sur les scrims sombres fixes des cartes ou du hero de `CollectionScreen` ne sont pas inclus dans ce constat ; ils doivent être évalués séparément sur les images réelles.

#### C. Chips positives translucides de Demacia

Le test ne compose pas l’alpha avec le fond. Or :

- `CardFilterBottomSheet.kt:479-480` utilise `positiveAccent` avec alpha 0,20 : ratio calculé **4,11:1** sur le fond composite de Demacia ;
- `CollectionAnalyticsSection.kt:153-154` utilise alpha 0,22 : ratio calculé **3,99:1**.

Les deux sont sous 4,5:1 pour du texte. Le `positiveAccent` de Demacia (`#047857`) atteint 5,48:1 sur `surface`, mais seulement 4,43:1 sur `surfaceVariant` et 4,05:1 sur `surfaceContainerHighest`.

#### D. Accent du hero de collection en Demacia

`CollectionScreen.kt:477-480,543` utilise `chrome.navSelectedContent` sur un scrim sombre fixe. Pour Demacia, cette couleur est `#1E3A8A` et le ratio avec `#0A1020` est **1,83:1**, sous 4,5:1. Le commentaire du hero indique vouloir garantir AA, mais ce couple de couleurs ne le fait pas.

#### E. Secondary sur variante Demacia

`secondary/surfaceVariant` de Demacia est **4,29:1**, et `secondary/surfaceContainerHighest` est **3,93:1**. Le badge cliquable `ClickableFilterChipBadge` de `CardDetailScreen.kt:1128-1148` utilise notamment `surfaceVariant` avec un accent `secondary` pour les tags.

### 3.3 points à ajouter au test de contraste

Le test devrait notamment couvrir :

- la composition alpha sur le fond réel (`glassSurface`, chips positives, surfaces à 55–60 %) ;
- `onTertiary/tertiary`, `error/onError`, `onErrorContainer/errorContainer` et les `surfaceContainerHighest` ;
- les accents sur `surfaceVariant` et `surfaceContainerHighest` ;
- les couleurs fixes `PositiveGreen`, `DangerRed`, `FoilPurple`, `TextSecondary` et les scrims sombres ;
- les bordures `outlineVariant` utilisées comme information d’interaction, sans confondre avec des séparateurs décoratifs.

---

## 4. Touch targets et espacement

### Constats confirmés

| Localisation | Observation |
|---|---|
| `ui/components/ViewModeBar.kt:113-114` | Boutons de mode explicitement limités à **40 × 40 dp**. |
| `ui/components/RiftCardGridItem.kt:334-336` | Bouton compact d’ajout de **38 × 38 dp**. |
| `ui/components/SearchAndFilterHeader.kt:238,275,317,353,518` | `defaultMinSize(minHeight = 40.dp)` pour plusieurs actions. |
| `ui/screens/CardDetailScreen.kt:449,1148` | Surfaces cliquables avec `vertical = 5.dp` ; hauteur approximative de **26 dp** avec la typographie par défaut, sans minimum 48 dp. |
| `ui/screens/DeckDetailScreen.kt:1016,1045` | Contrôles « Zone » et « Variante » avec le même pattern de padding vertical 5 dp. |
| `ui/screens/DeckSimulatorDialog.kt:83-97` | Cartes de main en `weight(1f)`, espacement 6 dp, sans minimum de 48 dp. |

Des espacements de **4 ou 6 dp** au lieu de 8 dp sont présents dans de nombreux groupes, notamment :

- `CardDetailDialogs.kt:336,491` ;
- `CardDetailScreen.kt:481-482` ;
- `CardPriceComponents.kt:222` ;
- `CatalogScreen.kt:312-313` ;
- `CollectionScreen.kt:417` ;
- `DeckCards.kt:369-382,511` ;
- `DeckDetailScreen.kt:1004` ;
- `DeckSimulatorDialog.kt:83` ;
- `SettingsScreen.kt:281,321,337,468,491` ;
- `SearchAndFilterHeader.kt:393` ;
- plusieurs `FlowRow` de `CardFilterBottomSheet.kt`, `CollectionAnalyticsSection.kt` et `SetCompletionComponents.kt`.

Les `FilterChip` et `Button` Material 3 sans contrainte explicite peuvent avoir une hauteur de conteneur inférieure à 48 dp (par exemple 32 dp pour une chip standard et 40 dp pour un bouton standard). Ils sont donc signalés comme **risque à mesurer**, et non comme une dimension à l’exécution affirmée.

### Points positifs

- `FloatingHextechNavBar.kt:160-166` impose `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)` aux onglets.
- `CardFilterBottomSheet.kt:291-294,337-340` impose 48 × 48 dp aux contrôles d’énergie et de puissance.
- Les tuiles de `RegionThemeSelector` et plusieurs cartes complètes sont naturellement plus grandes que 48 dp.

---

## 5. TalkBack, semantics et ordre de focus

### Base positive

Le code utilise de nombreuses descriptions et sémantiques dans les écrans et composants (107 occurrences de `contentDescription` et 30 lignes contenant `semantics`, hors imports). Exemples positifs :

- onglets avec `Role.Tab` et `selected` dans `FloatingHextechNavBar.kt:161-166` ;
- thème avec `Role.RadioButton`, `selected` et description dans `RegionThemeSelector.kt:230-244` ;
- contrôles d’énergie/puissance avec `toggleable` et descriptions dans `CardFilterBottomSheet.kt:291-294,337-340` ;
- `SyncStatusBanner` avec `liveRegion = LiveRegionMode.Polite` ;
- plusieurs titres avec `heading()`.

### Défauts et risques

| Localisation | Constat |
|---|---|
| `RegionAndChampionBrowser.kt:217-220,288-298` | La sélection région/champion modifie surtout la bordure ; `selected` sémantique n’est pas exposé. La description de région ne donne pas l’état sélectionné. |
| `CollectionAnalyticsSection.kt:89-93`, `DeckAnalyticsCard.kt:72-75` | En-têtes cliquables d’extension sans `expanded` ou `stateDescription`. |
| `DeckSimulatorDialog.kt:90-97` | Le marquage pour le mulligan est seulement visuel (bordure/couleur), sans `selected`, `toggleableState` ou description d’état. |
| `SettingsScreen.kt:566-576,707-711` | Une `Row` cliquable contient aussi un `TextButton` ou une `Checkbox` avec la même bascule. |
| `CollectionScreen.kt:524,596` | Une bannière cliquable contient un bouton « Actualiser ». |
| `RiftCardGridItem.kt:106-137,331-336,388-408` | Une carte cliquable contient des boutons d’action distincts. Risque de doubles actions ou d’ordre de focus ambigu. |
| `AddCardToDeckBottomSheet.kt:111-124`, `DeckDetailScreen.kt:615-621` | Champs avec `placeholder` seul et sans `label` explicite ; le nom accessible doit être vérifié avec TalkBack. |
| `VicoCharts.kt:62-65,104,118,207,212` | Libellés abrégés avec `take(7)`, marqueurs activés au tap et aucun `contentDescription`/alternative textuelle fournie pour le graphique dans ce composant. |

Aucun `focusable`, `focusProperties`, `focusRequester` ou `traversalIndex` explicite n’a été trouvé dans `ui/`. Cela ne signifie pas que les contrôles standard sont inertiles : Compose les rend focusables. En revanche, l’ordre de parcours et la gestion des actions imbriquées doivent être validés dynamiquement.

---

## 6. Dynamic font

### Points positifs

- `ui/theme/Theme.kt:46-71` définit les tailles et hauteurs de ligne en `sp`.
- Les surcharges explicites dans `FloatingHextechNavBar.kt`, `RiftCardGridItem.kt` et `SearchAndFilterHeader.kt` utilisent aussi `sp`.
- Aucun `fontSize` ou `lineHeight` en `dp` n’a été détecté dans `ui/`.

### Risques à valider

- `FloatingHextechNavBar.kt:101,198-203` : hauteur fixe de 66 dp et libellé `maxLines = 1` avec ellipsis.
- `RegionAndChampionBrowser.kt:215,265-272` : hauteur fixe de 76 dp et textes à une ligne.
- `BinderFlipPager.kt:250-258`, `CardArtworkImage.kt:119-129` et de nombreux autres textes avec `maxLines = 1` ou 2.

À 200 %/300 % de taille de police, ces zones peuvent tronquer le contenu ou déborder. Elles nécessitent des tests visuels et TalkBack, et idéalement des hauteurs minimales plutôt que des hauteurs fixes.

---

## 7. Navigation clavier / D-pad

- Les `Button`, `IconButton`, `FilterChip` et `clickable` Compose standard fournissent une base de focus et d’activation.
- Aucun ordre de focus explicite n’est défini ; les actions imbriquées listées précédemment doivent être testées avec une manette/D-pad.
- `CardDetailDialogs.kt:174-205` implémente le zoom/panoramique avec `detectTapGestures` et `transformable`, sans gestionnaire clavier/D-pad visible.
- `Interactive3DCard.kt:293-337` implémente l’inclinaison par drag/gyroscope, sans alternative clavier visible.
- Les marqueurs Vico sont activés au tap (`VicoCharts.kt:104,207,212`) et le `HorizontalPager` de `BinderFlipPager.kt` doit être testé au clavier.
- La sélection par appui long dans `CatalogScreen.kt:246` et `CollectionScreen.kt:353` est déléguée à `RiftCardGridItem` ; une alternative clavier doit être vérifiée.

**Conclusion :** base Compose utilisable, mais parcours clavier/D-pad non validé et alternatives manquantes pour plusieurs interactions uniquement gestuelles.

---

## 8. Support RTL

### Points positifs

- `AndroidManifest.xml:18` : `android:supportsRtl="true"`.
- Les layouts utilisent largement `start`/`end` et `Alignment.Start/End`.
- Les flèches directionnelles pertinentes utilisent `Icons.AutoMirrored` (`CardDetailScreen.kt:175`, `DeckCards.kt:154`, `DeckDetailScreen.kt:178`).
- Aucun `layoutDirection` forcé n’a été détecté.

### Défaut confirmé

`FloatingHextechNavBar.kt:116-128` dispose les onglets dans une `Row` sensible au RTL, mais l’indicateur utilise :

```kotlin
.offset { IntOffset(indicatorOffset.roundToPx(), 0) }
```

avec `indicatorOffset = tabWidth * selectedIndex`. Le décalage physique positif ne change pas de signe en RTL, alors que l’ordre des onglets s'inverse. L’indicateur ne suit donc pas correctement l’onglet sélectionné en mode droit-à-gauche.

Une validation avec une locale arabe est également nécessaire pour le pager, les graphiques, les dialogues et les transitions partagées.

---

## 9. Corrections proposées — non appliquées

### Priorité haute

1. **Créer des tokens de contraste dépendants du thème** pour les textes positifs, négatifs, d’accent et secondaires. Remplacer les usages de `PositiveGreen`, `DangerRed`, `FoilPurple` et `#A8B8CE` sur des surfaces Material claires par des couleurs thémées dont le ratio est >= 4,5:1. Conserver les couleurs claires uniquement sur des scrims sombres explicitement garantis.
2. **Corriger les chips translucides de Demacia** : utiliser un conteneur opaque ou une paire de couleurs validée après composition alpha. Vérifier aussi `positiveAccent` sur `surfaceVariant` et `surfaceContainerHighest`.
3. **Remplacer `outlineVariant` par un token de bordure accessible** lorsqu’il identifie un composant interactif ou un état. Réserver `outlineVariant` aux séparateurs décoratifs. Ajouter les cas `outline/surfaceVariant` au test pour Ionia, Noxus et The Void.
4. **Corriger le hero de `CollectionScreen` en Demacia** : ne pas utiliser `navSelectedContent` sombre sur le scrim sombre ; choisir une couleur claire validée >= 4,5:1.

### Priorité moyenne

5. **Uniformiser les cibles tactiles** : appliquer `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)` ou `minimumInteractiveComponentSize` aux surfaces personnalisées, corriger les 38/40 dp et les paddings verticaux de 5 dp, puis porter les espacements de 4–6 dp à 8 dp.
6. **Compléter la sémantique TalkBack** : libellés pour les champs avec placeholder seul, `selected`/`expanded`/`stateDescription` pour les cartes, extensions et mulligan, et suppression ou restructuration des actions cliquables imbriquées.
7. **Ajouter une alternative textuelle aux graphiques Vico** et une manière d’accéder aux valeurs/marqueurs sans tap.
8. **Ajouter des alternatives clavier/D-pad** pour le zoom, le panoramique, l’inclinaison 3D et les interactions de cartes/graphiques ; définir un ordre de focus explicite lorsque le parcours naturel est ambigu.
9. **Corriger l’indicateur RTL** en inversant son décalage selon `LocalLayoutDirection.current`, puis tester tous les onglets en arabe.
10. **Remplacer les hauteurs fixes de texte par des hauteurs minimales ou un contenu extensible**, et assouplir les troncatures lorsque l’échelle de police est élevée.

### Tests à ajouter

- Étendre `RegionThemeContrastTest` avec la composition alpha, les couleurs fixes et toutes les paires de rôles utilisées par l’UI.
- Ajouter des tests Compose pour les dimensions 48 dp, les descriptions, les états `selected`/`expanded`, l’échelle de police et le RTL.
- Ajouter une validation manuelle TalkBack et D-pad sur chaque écran, ainsi que des captures sur images/blur pour les 10 thèmes.
- Rejouer :

```bash
./gradlew testDebugUnitTest --tests 'com.riftbound.vault.ui.theme.RegionThemeContrastTest'
```

lorsque les dépendances Maven sont accessibles.

---

## 10. Fichiers examinés

- **Thèmes :** `DomainTheme.kt`, `RegionPalettes.kt`, `Theme.kt`.
- **Screens :** `AddCardToDeckBottomSheet.kt`, `CardDetailDialogs.kt`, `CardDetailScreen.kt`, `CardPriceComponents.kt`, `CatalogScreen.kt`, `CollectionScreen.kt`, `DeckCards.kt`, `DeckDetailScreen.kt`, `DeckSimulatorDialog.kt`, `DecksScreen.kt`, `SettingsScreen.kt`.
- **Composants :** `BinderFlipPager.kt`, `CardArtworkImage.kt`, `CardFilterBottomSheet.kt`, `CardImageRequestBuilder.kt`, `CardSkeletonGrid.kt`, `CollectionAnalyticsSection.kt`, `DeckAnalyticsCard.kt`, `DisplayFormatters.kt`, `FloatingHextechNavBar.kt`, `Interactive3DCard.kt`, `RegionAndChampionBrowser.kt`, `RegionThemeSelector.kt`, `RiftCardGridItem.kt`, `SearchAndFilterHeader.kt`, `SetCompletionComponents.kt`, `SharedTransitionLocals.kt`, `SyncStatusBanner.kt`, `VicoCharts.kt`, `ViewModeBar.kt`.
- **Navigation/configuration :** `MainActivity.kt`, `RiftboundVaultApp.kt`, `AppRoutes.kt`, `AndroidManifest.xml`.
- **Test existant :** `RegionThemeContrastTest.kt`.

Aucun autre fichier de code n’a été modifié pendant cet audit.
