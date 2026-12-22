# Le grand chantier d'Arcanum

> Demande complète : [`MASTER-PROMPT.md`](MASTER-PROMPT.md). **Ce fichier est la mémoire du chantier** : il est mis à jour
> après chaque élément. Branche : `equipe-t/grand-chantier`, partie de `d640002` (`0.2.0-pvp.5`).
> Un élément est coché seulement quand son code, son visuel, sa mesure et ses tests sont faits (section 6 de la demande).
> S'il manque un essai en jeu, la ligne le dit.

## Point de reprise

**Étape en cours :** bases (étape 1).
**Ensuite :** voir la première case vide ci-dessous.

## Étape 0 : préparation

- [x] Branche `equipe-t/grand-chantier`, demande copiée dans `docs/`
- [x] 120 tests verts au départ (22 décembre 2026)
- [x] Plan écrit
- [x] Plan annoncé à Thom sur l'issue #51

## Étape 1 : bases

### Mécaniques de combat (`combat/`, règles dans `docs/COMBAT.md`)
> Regardé dans le vrai jeu avec le laboratoire (`room`) : zones de danger, coup reçu, parade et renvoi, garde, esquive,
> réaction, compteur, journal. Restent sans coche : ce qui n'a pas été vu en jeu, ou demande deux vrais joueurs.
- [ ] Chiffres séparés : monde, PVP, Raid
- [ ] Impacts : son, réaction, recul, arrêt sur image, repère de coup
- [x] Éléments et réactions entre sorts
- [x] Compteur de combo et baisse des dégâts
- [x] Parade, garde qui se brise, esquive avec invulnérabilité
- [ ] Interruption des charges, ouverture après un sort de tier 4
- [ ] Protection après un contrôle
- [ ] Mobilité enchaînée, y compris en l'air
- [x] Zones de danger au sol, couleurs d'équipe, « ce qui m'a touché »
- [ ] Compensation de la latence (100 ms)
- [x] Salle d'entraînement : mannequins, dégâts affichés, dégâts par seconde, journal

### Le reste des bases
- [ ] Laboratoire visuel étendu : combat, salle, menus, cartes et sorts (trois vues, jour et nuit) marchent ; tiers 1 et 4 regardés, tiers 2 et 3 à regarder
- [ ] Musique d'Annihilation
- [ ] Musique du Colosse spectral
- [ ] Réglage pour couper les musiques, emplacement facile à remplacer
- [x] Équipes en PVP (sans tir ami, sauf option)
- [x] Menu PVP / Raid (touche N ; la page Raid se remplira avec les raids)
- [ ] Mode aventure minimal (premier bâton à fabriquer)

## Étape 2 : premier lot complet
- [ ] 4 sorts, un par tier
- [ ] 1 carte avec son raid et son boss

## Étape 3 : la boucle

### Les 30 nouveaux sorts
Fiches : `docs/FICHES-SORTS.md`.
- [ ] Tier 1 (8) : 1 / 8 (Grappin runique)
- [ ] Tier 2 (6) : 1 / 6 (Mur levé)
- [ ] Tier 3 (9) : 1 / 9 (Mascaret)
- [ ] Tier 4 (7) : 1 / 7 (Orgue des tempêtes)

### Les cartes et leurs raids
| Carte | Carte PVP | Raid et boss |
|---|---|---|
| Colisée | déjà là | [ ] |
| Citadelle assiégée | [ ] | [ ] |
| Îles célestes brisées | [ ] | [ ] |
| Forge du volcan | [ ] | [ ] |
| Cathédrale engloutie | [ ] | [ ] |
| Forêt des arbres-mondes | [ ] | [ ] |
| Nécropole gelée | [ ] | [ ] |
| Temple des sables | [ ] | [ ] |
| Pont des titans | [ ] | [ ] |
| Bibliothèque infinie | [ ] | [ ] |
| Champ de bataille en ruine | [ ] | [ ] |

### Les musiques de tier 4 (14)
- [x] Soleil volé, Lune volée, But cosmique (déjà là)
- [ ] À vérifier : Singularité, Foreuse titan
- [ ] Annihilation, Colosse spectral
- [ ] Les 7 nouveaux

### Les modes
- [x] PVP : chacun pour soi, duel, équipes, drapeau, colline, dernière équipe debout (jamais essayé à plusieurs vrais joueurs)
- [ ] Raid : complet, boss seul, vagues, défense du cristal, course
- [ ] Un raid et une partie PVP en même temps

### La progression et l'histoire
- [ ] Grimoire, succès, mana qui augmente, armures, recettes pour tout
- [ ] Histoire (`docs/HISTOIRE.md`), livres, lieux, personnages
- [ ] Partie complète sans commande

## Étape 4 : finition
- [ ] Équilibrage, traductions, README, partie complète du début à la fin

## Décisions prises
| Date | Décision | Pourquoi |
|---|---|---|
| 2026-12-22 | Les règles de combat vivent dans un paquet neuf, `combat/`, appelé par `SpellContext.damage` | Tous les sorts, anciens et nouveaux, en profitent sans être réécrits |
| 2026-12-22 | Les réactions et les combos restent sous les plafonds du Colisée (`ArenaDamage`) | Règle à garder |
| 2026-12-22 | Garde et parade sur V, esquive sur C, bâton en main obligatoire | Touches libres, modifiables dans les options |
| 2026-12-22 | Le boss du Colisée s'appelle « Champion sans couronne » | L'autre nom était trop proche d'un titre existant |
| 2026-12-22 | En mode aventure, les coffres des sanctuaires ne donneront plus de sorts de tier 4 | Sinon les raids perdent leur récompense |
| 2026-12-22 | En mode aventure, mana de départ 60, puis +10 à chacun des 4 premiers raids | La mana grandit avec l'histoire et finit à 100, comme aujourd'hui |
| 2026-12-22 | Une petite table de recharge de début de partie sera ajoutée | L'actuelle coûte 4 étoiles du Nether, trop tard pour les sorts de tier 2 |
| 2026-12-22 | Base commune pour toutes les cartes (`ArenaPlan`, `ArenaMap`, `ArenaMaps`) : une dimension, un ciel et une réparation par carte | Les 10 nouvelles cartes n'auront qu'un plan à écrire ; un raid et une partie PVP peuvent vivre en même temps |
| 2026-12-22 | Colosse spectral : ses jambes manquaient (créées au tick 0, qui n'arrive jamais), corrigé | C'était un défaut d'affichage, pas un réglage |
| 2026-12-22 | Variantes PVP : le duel prend les deux premiers joueurs ; un joueur parti garde sa place 1 minute quand les vies sont comptées | Une coupure de connexion ne doit pas faire perdre tout de suite |
| 2026-12-22 | Menu sur la touche N ; ses boutons passent par les commandes | Mêmes droits et mêmes règles partout |

## En attente de Tsukanix
- La salle d'entraînement est réservée à l'hôte, comme `pvp start` (sans triche). L'ouvrir aussi aux invités ?

## À essayer par Tsukanix
- Menu (touche N) et variantes PVP à plusieurs : équipes, drapeau, colline, dernière équipe debout, duel.
- Salle d'entraînement : `/arcanum training`, puis `/arcanum training attack` pour la parade (V) et l'esquive (C).
- Musiques d'Annihilation et du Colosse spectral : personne ne les a encore écoutées.
- `0.2.0-pvp.5` à deux joueurs : Dragon-Tonnerre, combos, 2 pommes d'or par vie.

## Journal
| Date | Fait | Tests | Mesures |
|---|---|---|---|
| 2026-12-22 | Plan écrit | 120 verts, 51 s | |
| 2026-12-22 | Mécaniques de combat codées (pas encore vues en jeu) | 129 verts | |
| 2026-12-22 | Fiches des 30 sorts, histoire, musiques d'Annihilation et du Colosse (pas encore écoutées) | voir la ligne suivante | |
| 2026-12-22 | Fusion des musiques et des fiches ; le test de la Lune volée dépendait de l'heure laissée par les autres tests, corrigé | 131 sur 132, puis corrigé | |
| 2026-12-22 | Salle d'entraînement, base commune des cartes, combat vu en jeu ; les coups de monstres s'affichent aussi chez la victime | 133 verts, 64 s | |
| 2026-12-22 | Équipes, six variantes PVP, menu ; tier 1 regardé au laboratoire : rien de cassé, au pire 18 ms par tick ; Floraison, Rempart et Frimas se voient mal de loin (à reprendre à la finition) | 137 verts, 80 s | |
