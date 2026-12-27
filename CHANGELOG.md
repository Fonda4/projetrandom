# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Added
- Scan de carte par photo ou galerie avec OCR ML Kit local et ouverture de la Fiche carte correspondante
- Système de 10 agents d'audit spécialisés (`.vibe/agents/`)
- Tokens d'accessibilité WCAG AA (`AccessibilityTokens.kt`)
- Cache HTTP OkHttp avec retry exponentiel
- Méthodes paginées Room (CatalogDao, CollectionDao)
- Tests manquants : ExchangeRateDataSource, NetworkMonitor, CardImagePrefetcher

### Changed
- Touch targets augmentés à 48dp minimum (ViewModeBar, RiftCardGridItem, SearchAndFilterHeader, DeckSimulatorDialog)
- Thème Demacia : contrastes WCAG AA corrigés (tertiaryContainer, outlineVariant, surfaceContainer)
- Hero Collection : couleur d'accent fixe pour contraste sur scrim sombre
- Clés mémoire images incluant URL résolue (évite collisions)
- Bootstrap réseau différé de 500ms pour améliorer le startup
- Indicateur navigation corrigé pour RTL

### Fixed
- Contrastes Demacia non conformes WCAG AA (PositiveGreen, DangerRed sur surfaces claires)
- Sémantiques TalkBack pour mulligan simulateur (toggleable/selected)
- Chips translucides Demacia avec alpha insuffisant
- Badges et contrôles DeckDetail avec touch targets < 48dp

## [1.4.0] - 2026-12-27
### Added
- Journal de collection : note unique par carte et date d'acquisition automatique dans la Fiche carte
- Sauvegarde JSON v5 avec notes de journal et dates d'acquisition, lecture des versions antérieures conservée

### Changed
- Prix, valorisations, ROI et P/L visibles uniquement dans la Fiche carte ; suppression du toggle Mode Musée et de la preference hideCollectionPrices
- Room v8 avec migration 7 → 8 pour card_journal et acquiredAt

## [1.3.0] - 2024-12-23
### Added
- 2-tier WebP image storage optimization (THUMBNAIL 360px / HD 744×1039)
- Offline vault for card images with automatic cleanup
- Storage dashboard in Settings with cache controls
- "Mode économie de stockage" toggle (50 Mo / 100 Mo / 250 Mo)

## [1.2.0] - 2024-12-20
### Added
- 10 Runeterra regional themes (Hextech, Ixtal, Ionia, Freljord, Demacia Clair, Îles Obscures, Noxus, Shurima, Néant, Targon)
- Mode Musée (hide prices in Collection)
- Favorite cards (❤️) with Room v6 migration
- Region & Champion browser in Catalog
- Enhanced card detail with variants gallery and related cards

## [1.1.0] - 2024-12-15
### Added
- Catalog 1842+ cards / 15 extensions
- Set completions (Standard / Master Set / Playset 3x)
- Watchlist with price alerts
- Deck zones & hypergeometric simulator

## [1.0.0] - 2024-12-10
### Added
- Initial release
- Riftcodex + TCGCSV catalog sync
- 3D card viewer
- Price valuation with 4 sources
- AES-256-GCM security
