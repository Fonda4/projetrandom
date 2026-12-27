# Procédure de Release — Riftbound Vault

## Prérequis

- JDK 17+ (recommandé : JDK 21)
- Android SDK (compileSdk = 37, targetSdk = 37, minSdk = 26)
- Comptes GitHub et Google Play Developer

## Étapes

### 1. Mise à jour de la version

Modifier `app/build.gradle.kts` :
```kotlin
defaultConfig {
    versionCode = X    // Incrémenter de 1
    versionName = "X.Y.Z"  // Semantic versioning
}
```

### 2. Mise à jour du CHANGELOG

Ajouter une section dans `CHANGELOG.md` :
```markdown
## [X.Y.Z] - YYYY-MM-DD
### Added
- Nouvelles fonctionnalités

### Changed
- Modifications

### Fixed
- Corrections de bugs
```

### 3. Exécution des tests

```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew lintDebug --no-daemon
```

### 4. Build Release

```bash
# APK Release minifié (R8 + shrinkResources)
./gradlew assembleRelease --no-daemon
```

L'APK est généré dans `app/build/outputs/apk/release/`.

### 5. Signature

L'APK release est automatiquement signé avec le keystore de release configuré dans `gradle.properties`.

### 6. Tag Git

```bash
git tag -a vX.Y.Z -m "Release vX.Y.Z"
git push origin vX.Y.Z
```

### 7. Publication GitHub

1. Aller sur https://github.com/[user]/[repo]/releases/new
2. Choisir le tag `vX.Y.Z`
3. Copier le contenu du CHANGELOG dans les release notes
4. Joindre l'APK signé
5. Publier la release

### 8. Publication Google Play (optionnel)

1. Aller sur https://play.google.com/console
2. Créer une nouvelle release
3. Uploader l'AAB ou APK signé
4. Remplir les release notes
5. Soumettre pour revue

## Checklist

- [ ] Version incrémentée dans `build.gradle.kts`
- [ ] CHANGELOG.md mis à jour
- [ ] Tests unitaires passés (58+ tests)
- [ ] Lint Android : 0 erreur
- [ ] APK Release buildé et signé
- [ ] Tag Git créé et pushé
- [ ] Release GitHub publiée avec APK
- [ ] (Optionnel) Release Google Play soumise
