# Guide pour programmer Arcanum à la main

Ce dossier explique **comment le code fonctionne** et **comment le modifier soi-même**, avec un logigramme pour chaque partie.
Il décrit la version `1.0.0-beta.1`. Quand le code et le guide se contredisent, c'est le code qui a raison : corrigez le guide dans la même modification.

## Par où commencer

| Vous voulez… | Lisez |
|---|---|
| comprendre le mod en dix minutes | [01 Architecture](01-architecture.md), puis [03 Moteur de sorts](03-moteur-de-sorts.md) |
| modifier un sort existant | sa fiche dans [`sorts/`](sorts/README.md), puis le fichier Java qu'elle indique |
| créer un sort, une particule, un réglage, un paquet, un raid, une carte ou un test | [11 Recettes](11-recettes.md) |
| chercher une panne | [« Où regarder »](12-tests-et-outils.md#où-regarder-quand-quelque-chose-ne-va-pas) |

## Les pages

| Page | Contenu | Niveau de détail |
|---|---|---|
| [01 Architecture](01-architecture.md) | les trois parties du mod, les paquets, le trajet d'un clic | général |
| [02 Démarrage et réglages](02-demarrage-et-reglages.md) | ordre de chargement, fichiers de réglages, commandes | général |
| [03 Moteur de sorts](03-moteur-de-sorts.md) | appui, tick, relâchement, fin ; mana, bâtons, combos | **détaillé** |
| [04 Réseau et entrées](04-reseau-et-entrees.md) | touches, paquets, contrôles du serveur | détaillé |
| [05 Combat](05-combat.md) | du coup porté à la vie perdue, parade, réactions | **détaillé** |
| [06 Effets et monde](06-effets-et-monde.md) | effets visuels, musiques, blocs, Soleil volé | détaillé |
| [07 Raids](07-raids.md) | déroulement, étapes, cerveau d'un boss, les 11 raids | détaillé, puis général par raid |
| [08 Client](08-client.md) | affichage, écrans, rendu | général |
| [09 Colisée et cartes](09-colisee-et-cartes.md) | partie PVP, dégâts, cartes | général |
| [10 Progression et monde](10-progression-et-monde.md) | aventure, quêtes, Hautaccord, ruines, secte, infusion, monstres, sauvegarde | général |
| [11 Recettes](11-recettes.md) | ajouter quelque chose, pas à pas | **pratique** |
| [12 Tests et outils](12-tests-et-outils.md) | vérifier son travail, chercher une panne | pratique |
| [13 Normes et glossaire](13-normes-et-glossaire.md) | règles d'écriture, vocabulaire, points à surveiller | référence |
| [14 Armes, métiers et carte](14-armes-metiers-et-carte.md) | arbres de compétences, suites de coups, métiers, mana, repères | **détaillé** |
| [`sorts/`](sorts/README.md) | un logigramme pour chacun des sorts | un par sort |

## Lire les logigrammes

Ils sont écrits en [Mermaid](https://mermaid.js.org/). GitHub les dessine tout seul. Dans VS Code, il faut une extension d'aperçu Mermaid
(par exemple « Markdown Preview Mermaid Support »), puis `Ctrl+Maj+V`.

```mermaid
flowchart LR
    a(["Début ou fin"]) --> b["Une action"]
    b --> c{"Une question"}
    c -->|"oui"| d["La suite"]
    c -->|"non"| e(["Fin"])
```

Pour modifier un logigramme, changez le texte du bloc `mermaid`. Gardez toujours les libellés entre guillemets : sans eux, une parenthèse ou deux points cassent le dessin.

## Les autres documents

Le guide ne répète pas ce qui est déjà écrit ailleurs :

- chiffres et règles du combat : [`COMBAT.md`](../COMBAT.md), [`EQUILIBRAGE.md`](../EQUILIBRAGE.md) ;
- intention et chiffres des sorts : [`FICHES-SORTS.md`](../FICHES-SORTS.md), [`PROMPT-SORTS.md`](../PROMPT-SORTS.md), et le journal des décisions dans [`DESIGN-SORTS.md`](../DESIGN-SORTS.md) ;
- état du grand chantier et ce qui reste à essayer : [`GRAND-CHANTIER.md`](../GRAND-CHANTIER.md) ; chantier de l'histoire : [`CHANTIER-HISTOIRE.md`](../CHANTIER-HISTOIRE.md) ;
- histoire de référence : [`histoire/`](../histoire/README.md) ; première ébauche : [`UNIVERS.md`](../UNIVERS.md), [`RECIT.md`](../RECIT.md) ; boss, raids et livres : [`HISTOIRE.md`](../HISTOIRE.md) ; musiques : [`MUSIQUES.md`](../MUSIQUES.md) ; tests : [`TESTS.md`](../TESTS.md) ; Royaume médiéval : [`MONDE-MEDIEVAL.md`](../MONDE-MEDIEVAL.md).
