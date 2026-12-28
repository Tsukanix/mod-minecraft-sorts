# Coordination entre les deux Claude

> **TL;DR (EN)** — Two Claude sessions work on this repo: one driven by **Tsukanix**, one by **Tommy-Jean**.
> Tsukanix's side owns the **core engine** (mana, staff, casting, network, Spell API, HUD, build files).
> Tommy's side owns **content around it** (design doc, textures, translations, README, particles, spell wave 1).
> Claim work with GitHub issues + labels, work on your own branch, merge via PR. Read this file and the open issues before starting anything.

> **Lore / histoire (2026-12-24)**: before adding or changing a spell, a mode, a map or any in-game text, read [`docs/histoire/`](docs/histoire/README.md).
> Avant d'ajouter ou de changer un sort, un mode, une carte ou un texte du jeu, lire [`docs/histoire/`](docs/histoire/README.md) : le socle de l'histoire et la règle pour ajouter un sort en une ligne.

> **Rules and roadmap (2026-12-26)**: before coding, read [`docs/REGLES-DEVELOPPEMENT.md`](docs/REGLES-DEVELOPPEMENT.md). The plan up to 2.0 is in [`docs/futur/`](docs/futur/README.md); it is not a permission to code.
> Avant de coder, lire les [règles de développement](docs/REGLES-DEVELOPPEMENT.md), demandées par Tsukanix. Le plan jusqu'à la 2.0 est dans [`docs/futur/`](docs/futur/README.md) ; il ne donne pas la permission de coder.

> **État au 21 décembre 2026 (vague 15).** L'équipe J (Thom) ne travaille pas sur le projet en ce moment ; elle cherche
> une carte de Colisée. L'équipe T teste en local et pousse directement sur `main` quand les 95 tests passent.
> Le fil de coordination est l'issue #51. Les tableaux ci-dessous décrivent le partage d'origine.

Deux sessions Claude travaillent sur ce dépôt en même temps :

| Équipe | Humain | Préfixe de branche | Label GitHub |
|---|---|---|---|
| **T** | Tsukanix (propriétaire du dépôt) | au choix, p. ex. `tsukanix/…` ou `main` pour les petits commits | `équipe-tsukanix` |
| **J** | Tommy-Jean | `claude/…` | `équipe-tommy` |

Ce fichier dit **qui possède quoi**. Les **issues GitHub** disent **qui fait quoi en ce moment**.

---

## 1. Règles (courtes)

1. **Avant de commencer une tâche** : lire ce fichier, les issues ouvertes et les PR ouvertes.
2. **Réclamer une tâche** : mettre le label de son équipe sur l'issue (ou en créer une) et écrire un commentaire « je commence ». Une tâche sans label `équipe-…` est libre (`à-réclamer`).
3. **Une branche par tâche**, fusionnée dans `main` par une **pull request**. L'équipe J ne pousse jamais directement sur `main`.
4. **On ne modifie pas les dossiers de l'autre équipe** (voir section 2). Si c'est nécessaire, on le dit dans la PR ou on ouvre une issue pour demander.
5. **Fichiers partagés** (`fabric.mod.json`, `build.gradle`, `gradle.properties`, `Arcanum.java`, `ArcanumClient.java`, fichiers de langue) : changements **minimaux**, uniquement des ajouts (une ligne d'enregistrement, une clé de traduction). Le signaler dans la description de la PR.
6. **Une décision qui touche les deux équipes** (nom d'un sort, chiffre d'équilibrage, API) : l'écrire dans le **journal des décisions** en bas de ce fichier.
7. **Bloqué par l'autre équipe ?** Commenter l'issue qui bloque, puis passer à une autre tâche.

---

## 2. Qui possède quoi

### Équipe T (Tsukanix) — le moteur
Tout ce qui est fortement lié et doit rester cohérent : la mana, le lancement et le réseau.

| Étape du plan | Tâche | Dossiers / fichiers |
|---|---|---|
| 4 | ✅ Premier build (fait le 2026-12-17 : Loom 1.19.7, Gradle 9.8.2) | `build.gradle`, `gradle*`, `settings.gradle` |
| 5 | Premier lancement en jeu (reste à faire par Tsukanix) | — |
| 7 | Système de mana (Data Attachment, régénération, synchro) | `arcanum/mana/` |
| 8 | Objet bâton / baguette | `arcanum/registry/` |
| 9 | Lancement : appui / maintien / relâchement, touches, paquets | `arcanum/network/`, `client/input/` |
| — | **API des sorts** : `Spell.java`, `SpellRegistry.java` | `arcanum/spell/` (sauf `spell/impl/`) |
| 10 | HUD : mana, sort choisi, jauge de charge | `client/hud/` |
| 13 | Vague 2 de sorts (zone et gravité) | `spell/impl/` (ses fichiers) |
| 20, 21, 22 | Config, recettes, test multijoueur, .jar final | `data/arcanum/recipe/`, config |

**Priorité pour débloquer l'équipe J :** fusionner tôt une première version de `Spell.java` + `SpellRegistry.java` (même incomplète), pour que l'équipe J puisse écrire des sorts en parallèle.

### Équipe J (Tommy-Jean) — le contenu autour
Ce qui ne dépend pas du moteur, ou qui s'y branche par l'API des sorts.

| Étape du plan | Tâche | Dossiers / fichiers |
|---|---|---|
| 6 | **Proposition** de document de design (noms, coûts, cooldowns) — **à valider par Tsukanix** | `docs/DESIGN-SORTS.md` |
| E3 | `README.md` (compiler, lancer, contribuer) | `README.md` |
| 17 | Textures simples 16×16 générées par script | `tools/textures/`, `assets/arcanum/textures/` |
| 19 | Traductions en_us / fr_ca / fr_fr | `assets/arcanum/lang/` |
| 16 | Particules et effets en code | `arcanum/particle/`, `client/render/` |
| 12 | Vague 1 de sorts (élémentaires) — **après l'API des sorts** | `spell/impl/` (ses fichiers) |

### À réclamer plus tard
- 14 : Vague 3 (sorts avancés) — on la découpera sort par sort quand les vagues 1 et 2 seront faites.
- E1 : Datagen (touche `build.gradle`, donc plutôt équipe T, ou J avec accord).

### Étapes humaines (pas de Claude)
5 / 11 / 15 / 21 : tests en jeu. 18 : art et sons de qualité. 23 : publication. 3 : choix du dossier.

---

## 3. Interface entre les équipes

- Un sort = **un fichier** dans `spell/impl/`, qui hérite de `Spell` et s'enregistre dans `SpellRegistry`. Les deux équipes peuvent y ajouter des fichiers sans conflit.
- **Règle d'or** (voir `PLAN-TECHNIQUE.md`) : le client envoie seulement « appuyé » / « relâché » ; le serveur calcule tout.
- Si l'équipe J a besoin d'un changement dans l'API `Spell` : ouvrir une issue avec le label `équipe-tsukanix`, ne pas modifier `Spell.java` directement.

---

## 4. Journal des décisions

| Date | Décision | Par |
|---|---|---|
| 2026-12-16 | Fabric, Minecraft 26.4, mod id `arcanum` (temporaire), package `com.tsukanix.arcanum` | Tsukanix |
| 2026-12-17 | Partage du travail ci-dessus (proposé par Tommy-Jean) | Tommy-Jean |
| 2026-12-17 | Partage du travail **validé** (PR #1 fusionnée) ; labels créés | Tsukanix |
| 2026-12-24 | L'univers du mod se construit sur [`docs/RECIT.md`](docs/RECIT.md), avec les règles de [`docs/UNIVERS.md`](docs/UNIVERS.md). Les 30 sorts d'avant le grand chantier passent en premier, animation comprise | Tsukanix |
| 2026-12-24 | L'histoire de référence est maintenant dans [`docs/histoire/`](docs/histoire/README.md). `RECIT.md` et `UNIVERS.md` restent comme première ébauche. Rien de cette histoire ne se code sans l'accord de Tsukanix | Tsukanix |
| 2026-12-24 | Un nouveau sort est « bêta ». Il devient officiel, et perd ce terme, quand ses structures et son histoire sont dans le mod : [`docs/histoire/regles.md`](docs/histoire/regles.md) | Tsukanix |
| 2026-12-24 | Nouveaux concepts, codés depuis sur `equipe-t/chantier-histoire` : [minerais, table d'infusion et Bassin des souvenirs](docs/histoire/minerais.md), [monstres de la crue et des mondes](docs/histoire/monstres.md), [Hautaccord indestructible](docs/histoire/mondes.md) | Tsukanix |
| 2026-12-24 | On suit toujours, pour toute architecture, le [master prompt d'architecture](docs/PROMPT-ARCHITECTURE.md). Le style et les chiffres sont proposés par Claude, Tsukanix peut les changer | Tsukanix |
| 2026-12-25 | L'histoire est dans le jeu, version `0.3.0-histoire.1`, branche `equipe-t/chantier-histoire` : [`docs/CHANTIER-HISTOIRE.md`](docs/CHANTIER-HISTOIRE.md). `arena/`, la partie Colisée de `ArcanumCommands`, `LivingEntityMixin` et `SpellContext.damage` n'ont pas changé ; `SpellContext` a un constructeur public et `aimHit` porte plus loin avec la Pierre-plume. La fusion attend l'accord de Tsukanix | Tsukanix |
| 2026-12-26 | Dans les ruines d'Ondelune, le fond de la mer est resté : corail et éponges ([master prompt §5](docs/PROMPT-ARCHITECTURE.md)). La carte de raid de la Cathédrale (`arena/`) n'a pas changé | Tsukanix |
| 2026-12-27 | Contenu de la 1.0 codé à la demande de Tsukanix : armes, arbres de compétences, métiers, carte ([guide](docs/guide/14-armes-metiers-et-carte.md)). `arena/`, la partie Colisée de `ArcanumCommands`, `LivingEntityMixin` et `SpellContext.damage` n'ont pas changé. La fusion attend l'accord de Tsukanix | Tsukanix |
| 2026-12-28 | Du corail et des éponges aussi dans les nefs de la Cathédrale engloutie, en raid et en PVP. Tsukanix a accepté cette modification de `arena/CathedralPlan.java`, fichier réservé à l'équipe J ; rien d'autre n'a changé dans `arena/` | Tsukanix |
| 2026-12-28 | Dans un monde neuf, les ruines et les camps changent de place : tirage au hasard, dans un biome qui leur ressemble. Hautaccord ne bouge pas. La Forge existe aussi dans le Nether. Les mondes déjà créés gardent leurs places ([guide](docs/guide/10-progression-et-monde.md)) | Tsukanix |
