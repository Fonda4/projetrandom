# Agents d'audit & amélioration — Riftbound Vault

Cet répertoire contient 10 agents IA spécialisés pour auditer, noter, corriger et ré-auditer l'application Riftbound Vault.

## Liste des agents

| # | Agent | Fichier | Spécialisation |
|---|-------|---------|----------------|
| 1 | Audit global | `audit-global.md` | Qualité globale, 6 axes, notation /10 |
| 2 | UI/UX Tester | `ui-ux-tester.md` | Material 3, accessibilité, 10 thèmes |
| 3 | Performance Tester | `performance-tester.md` | Mémoire, images, Room, workers |
| 4 | Security Auditor | `security-auditor.md` | Chiffrement, permissions, réseau |
| 5 | Test Coverage | `test-coverage-agent.md` | Couverture de tests, tests manquants |
| 6 | Architecture Reviewer | `architecture-reviewer.md` | Patterns MVVM, clean code, SOLID |
| 7 | Room DBA | `room-dba.md` | Entities, DAO, migrations, requêtes |
| 8 | Image Cache Auditor | `image-cache-auditor.md` | Coil 3, WebP, cache 2-niveaux |
| 9 | Accessibility Checker | `accessibility-checker.md` | WCAG, TalkBack, touch targets |
| 10 | Docs Maintainer | `docs-maintainer.md` | README, docs techniques, comments |

## Workflow type

Chaque agent suit ce processus :

```
1. RECEVOIR la demande d'audit
2. LIRE le code cible
3. EXÉCUTER les tests/analyses
4. NOTER sur /10 avec justification
5. SI note >= seuil : GENERER rapport final
6. SI note < seuil : PROPOSER corrections → ATTENDRE validation → APPLIQUER → RÉ-AUDITER
7. ARCHIVER le rapport dans docs/audits/
```

## Seuils de notation

| Agent | Seuil par défaut |
|-------|------------------|
| Audit global | 8.5/10 |
| UI/UX | 8.5/10 |
| Performance | 8.0/10 |
| Sécurité | 9.0/10 (seuil élevé) |
| Tests | 8.5/10 |
| Architecture | 8.5/10 |
| Room | 8.5/10 |
| Images/Cache | 8.0/10 |
| Accessibilité | 8.5/10 |
| Docs | 8.0/10 |

## Utilisation

Pour lancer un audit avec un agent, demandez à votre assistant IA :

```
"Lance un audit avec l'agent audit-global sur le dossier data/local/"
"Lance un audit UI/UX sur les 10 thèmes Runeterra"
"Lance un audit de sécurité sur SecretKeyStore.kt"
"Lance un audit de performance sur les images Coil"
```

## Rapports d'audit

Les rapports sont stockés dans `docs/audits/` avec le format :
```
[agent-name]-[timestamp].md
```

Exemples :
- `audit-global-2024-12-23T10-30-00.md`
- `ui-ux-2024-12-23T14-20-00.md`
- `security-2024-12-23T16-45-00.md`

## Configuration

Les agents sont configurés via leur frontmatter YAML :
- `name` : Nom de l'agent
- `description` : Description de la spécialisation
- `tools` : Outils autorisés
- `model` : Modèle IA à utiliser

## Ajout d'un nouvel agent

1. Créez un nouveau fichier `.vibe/agents/[nom-agent].md`
2. Ajoutez le frontmatter YAML
3. Décrivez le rôle, le processus et le format de rapport
4. Mettez à jour ce README

## Notes

- Les agents ne modifient JAMAIS le code sans validation explicite
- Tous les rapports sont archivés pour traçabilité
- Les seuils peuvent être ajustés par agent
- De nouveaux agents peuvent être ajoutés à tout moment
