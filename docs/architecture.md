# Architecture — Riftbound Vault

## Vue d'ensemble

Riftbound Vault suit le pattern **MVVM** (Model-View-ViewModel) avec une architecture en couches :

```
┌─────────────────────────────────────────┐
│              UI Layer                   │
│  (Compose Screens, Components, Theme)   │
├─────────────────────────────────────────┤
│            ViewModel Layer              │
│  (MainViewModel, DecksViewModel,        │
│   CardDetailViewModel)                  │
├─────────────────────────────────────────┤
│           Domain Layer                  │
│  (Models, Calculateurs, Engines purs)   │
├─────────────────────────────────────────┤
│             Data Layer                  │
│  (Room, Repository, Remote, Image)      │
├─────────────────────────────────────────┤
│           DI Container                  │
│  (AppContainer — injection manuelle)    │
└─────────────────────────────────────────┘
```

## Couches

### 1. UI Layer (`ui/`)
- **Screens** : Écrans Compose (Catalog, Collection, CardDetail, Decks, Settings, etc.)
- **Components** : Composants réutilisables (cartes, graphiques, navigation)
- **Theme** : 10 thèmes Runeterra, tokens d'accessibilité
- **ViewModels** : État et logique de présentation

### 2. Domain Layer (`domain/model/`)
- **Modèles purs** : Cartes, decks, prix, régions
- **Calculateurs** : Valorisation, analytics, completion, simulateur
- **Engines** : Filtrage, tri, formatage (Kotlin pur, testable)

### 3. Data Layer (`data/`)
- **local/** : Room Database (v8), DAO, Entities, Preferences, CardJournalDao
- **remote/** : Sources réseau (Riftcodex, TCGCSV, FX, HttpClient)
- **repository/** : Repository pattern (CollectionRepository, Backup)
- **image/** : Coil 3, cache 2-niveaux, WebP, offline store

### 4. DI (`di/AppContainer.kt`)
- Injection manuelle avec `by lazy`
- Singletons applicatifs (database, httpClient, repositories)

## Flux de données

```
UI Event → ViewModel → Repository → DAO/DataSource → Room/Network
                ↓              ↓
           StateFlow      Entity → Domain Model
                ↓              ↓
           UI State  ←───── Mapper
```

## Patterns utilisés

| Pattern | Implémentation |
|---------|----------------|
| MVVM | ViewModels avec StateFlow |
| Repository | CollectionRepository abstrait les sources |
| Dependency Injection | AppContainer manuel avec lazy |
| Cache 2-niveaux | Coil (mémoire + disque) + Offline Store |
| Migrations Room | MIGRATION_1_2 → MIGRATION_7_8 |

## Sécurité

- **Chiffrement** : AES-256-GCM avec Android Keystore (`SecretKeyStore.kt`)
- **Validation** : SafeJsonFileReader (limite 5 Mio, detection encoding)
- **Réseau** : HTTPS strict, cache HTTP, retry exponentiel
