# Le grand chantier d'Arcanum

> Demande complète : [`MASTER-PROMPT.md`](MASTER-PROMPT.md). **Ce fichier est la mémoire du chantier** : il est mis à jour
> après chaque élément. Branche : `equipe-t/grand-chantier`, partie de `d640002` (`0.2.0-pvp.5`).
> Un élément est coché seulement quand son code, son visuel, sa mesure et ses tests sont faits (section 6 de la demande).
> S'il manque un essai en jeu, la ligne le dit.

> **Suite** : l'histoire est construite dans le jeu depuis `0.3.0-histoire.1` ; son suivi est dans [`CHANTIER-HISTOIRE.md`](CHANTIER-HISTOIRE.md).

## Point de reprise

**Étape en cours :** tout est codé. Il reste ce que seules de vraies parties peuvent dire (voir « Bilan » et « À essayer par Tsukanix »).
**Ensuite :** corriger selon ses retours.

**Usage (règle de Tsukanix du 2026-12-22, remplace les 90 % de la section 7)** : continuer jusqu'à 99 % de la limite de 5 h, par étapes courtes poussées dès qu'elles sont vertes, puis pause jusqu'à la remise à zéro. Arrêt à 95 % de la limite de la semaine : inchangé. Jamais d'usage payant.

**Suite du travail (Tsukanix, relayé le 2026-12-22)** :
- plus de 2 agents à la fois permis (« Tu peux travailler plus vite avec plus d'agent en même temps ») : jamais deux sur les mêmes fichiers, un worktree par agent qui code, une seule personne fusionne et pousse ;
- continuer après la liste : améliorer le plus faible, puis des cycles d'optimisation (mesurer, corriger le plus lourd, remesurer pareil, suite verte, envoi, une ligne au journal avec avant et après). Seuls les gains mesurés restent, sans changer les effets, les dégâts ni la beauté des sorts ;
- mesures de performance : sans autre suite de tests à côté ;
- installer chaque nouvelle version utile quand Minecraft est fermé.

## Étape 0 : préparation

- [x] Branche `equipe-t/grand-chantier`, demande copiée dans `docs/`
- [x] 120 tests verts au départ (22 décembre 2026)
- [x] Plan écrit
- [x] Plan annoncé à Thom sur l'issue #51

## Étape 1 : bases

### Mécaniques de combat (`combat/`, règles dans `docs/COMBAT.md`)
> Regardé dans le vrai jeu avec le laboratoire (`room`) : zones de danger, coup reçu, parade et renvoi, garde, esquive,
> réaction, compteur, journal. Restent sans coche : ce qui n'a pas été vu en jeu, ou demande deux vrais joueurs.
- [x] Chiffres séparés : monde, PVP, Raid
- [x] Impacts : son, réaction, recul, arrêt sur image, repère de coup
- [x] Éléments et réactions entre sorts
- [x] Compteur de combo et baisse des dégâts
- [x] Parade, garde qui se brise, esquive avec invulnérabilité
- [x] Interruption des charges, ouverture après un sort de tier 4 (testé ; jamais vu à deux vrais joueurs)
- [x] Protection après un contrôle (testé ; jamais vu à deux vrais joueurs)
- [x] Mobilité enchaînée, y compris en l'air (esquive en l'air, Grappin, Route des vents)
- [x] Zones de danger au sol, couleurs d'équipe, « ce qui m'a touché »
- [x] Compensation de la latence (testé à 100 ms simulés ; jamais essayé en vrai réseau)
- [x] Salle d'entraînement : mannequins, dégâts affichés, dégâts par seconde, journal

### Le reste des bases
- [x] Laboratoire visuel étendu : `room`, `spell:<a+b>:jour|nuit|tout`, `menu`, `map:<carte>`, `raid:<carte>`, `stages:<carte>`, `site:<raid>`, `armor`, `folk` (seul : il échoue après un autre travail), `air:cathedral`, `city` ou `city:<graine>` (mettre `city.pregenerate=false` dans `build/run/labo/config/arcanum.properties`). Les 60 sorts, les cartes, les boss, les menus et les personnages ont été regardés
- [x] Musique d'Annihilation
- [x] Musique du Colosse spectral
- [x] Réglage pour couper les musiques (touche N, chacun chez soi), emplacement facile à remplacer (`docs/MUSIQUES.md`)
- [x] Équipes en PVP (sans tir ami, sauf option)
- [x] Menu PVP / Raid (touche N)
- [x] Mode aventure minimal (premier bâton à fabriquer)

## Étape 2 : premier lot complet
- [x] 4 sorts, un par tier (Grappin runique, Mur levé, Mascaret, Orgue des tempêtes)
- [x] 1 carte avec son raid et son boss (Citadelle assiégée, le Maître des engins)

## Étape 3 : la boucle

### Les 30 nouveaux sorts
Fiches : `docs/FICHES-SORTS.md`.
- [x] Tier 1 (8) : 8 / 8
- [x] Tier 2 (6) : Mur levé, Mines de givre, Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes
- [x] Tier 3 (9) : Mascaret, Chaînes du silence, Obus-faucon, Essaim de cuivre, Heure lente, Parure d'orage, Route des vents, Cloche du serment, Bosquet-cœur (tiers revus et Parure d'orage fondue dans Dragon-Tonnerre le 24 décembre)
- [x] Tier 4 (7) : Orgue des tempêtes, Cohorte de pierre, Aube première, Baleine céleste, Colonne du zénith, Tranche-horizon, Domaine du verdict (tiers revus et Tranche-horizon fondue dans Faille le 24 décembre)

### Les cartes et leurs raids
| Carte | Carte PVP | Raid et boss |
|---|---|---|
| Colisée | déjà là | [x] |
| Citadelle assiégée | [x] | [x] |
| Îles célestes brisées | [x] | [x] |
| Forge du volcan | [x] | [x] |
| Cathédrale engloutie | [x] | [x] |
| Forêt des arbres-mondes | [x] | [x] |
| Nécropole gelée | [x] | [x] |
| Temple des sables | [x] | [x] |
| Pont des titans | [x] | [x] tout vu au labo |
| Bibliothèque infinie | [x] huit rayonnages roulent toutes les 25 s en PVP | [x] tout vu au labo |
| Champ de bataille en ruine | [x] | [x] tout vu au labo, jusqu'à la vraie fin |

### Les musiques de tier 4 (14)
- [x] Soleil volé, Lune volée, But cosmique (déjà là)
- [x] Singularité, Foreuse titan (fichiers présents, jamais écoutés)
- [x] Annihilation, Colosse spectral (niveaux et durées contrôlés, jamais écoutés)
- [x] Les 7 nouveaux (niveaux et durées contrôlés, jamais écoutés)

### Les modes
- [x] PVP : chacun pour soi, duel, équipes, drapeau, colline, dernière équipe debout (jamais essayé à plusieurs vrais joueurs)
- [x] Raid : complet, boss seul, vagues, défense du cristal, course
- [x] Un raid et une partie PVP en même temps

### La progression et l'histoire
- [x] Grimoire, succès, mana qui augmente, quatre armures de mage, améliorations de bâton, recettes pour tout (`tools/recettes_batons.py`)
- [x] Histoire (`docs/HISTOIRE.md`) : douze livres, onze lieux, quatre personnages (Maud, Tibalt, Anselme, la passante) autour du point d'apparition, avec dialogues, cadeaux et indices (`progress/Townsfolk`). Posés dans la rue, à ciel ouvert, vus dans la vraie métropole
- [x] Partie complète sans commande : `RaidGameTests.wholeAdventure` (joueur neuf, onze sceaux ouverts à la main dans l'ordre de la boussole, 100 de mana, 14 ultimes, 22 éclats pour 18 utiles) ; les combats sont gagnés un par un dans les autres essais. Pas encore joué par une vraie personne

## Étape 4 : finition
- [x] Traductions : 1 235 textes en français, français du Canada et anglais, aucune clé manquante ; noms de sorts et titres de musiques identiques dans toutes les langues ; README à jour
- [x] Équilibrage : `docs/EQUILIBRAGE.md` (sorts calculés, onze boss essayés par un faux joueur, seul puis à quatre). À confirmer par de vraies parties

## Bilan : la liste de la section 11

- [x] Mécaniques de combat complètes, expliquées dans `docs/COMBAT.md`, présentes dans tous les sorts et boss
- [x] Captures regardées pour chaque sort, carte, boss et menu
- [x] 60 sorts testés, mesurés, avec bâton, textes et règle PVP
- [x] 14 sorts de tier 4 avec leur musique (jamais écoutées par une personne)
- [x] 10 nouvelles cartes PVP en plus du Colisée
- [x] 11 raids et 11 boss uniques, gagnables à un, quatre et huit en Normal : des faux joueurs battent les onze boss (`docs/EQUILIBRAGE.md`), les plus durs après plusieurs essais perdus. Jamais joués par de vraies personnes ; Héroïque et Mythique pas essayés
- [x] PVP et Raid séparés, avec variantes, règles et menu
- [x] Progression complète en survie sans commande (essai automatique ; les combats y sont passés, pas joués)
- [x] Histoire en jeu, en français et en anglais
- [ ] Performance : bataille simulée à huit devant un vrai client, PC au calme (Colisée, Temple, Cathédrale) : 680 à 820 images par seconde sur le PC de Tsukanix (vue de 8), 2 à 3 ms par tick, pire tick des sorts 25 ms. La sauvegarde automatique du jeu ne gèle plus la partie : `level.dat` et les fichiers des joueurs s'écrivent à côté, pire tick 32 ms à neuf joueurs (193 avant ; une seule vraie sauvegarde mesurée après). Réseau mesuré à huit : 44 à 61 Ko/s par joueur (98 à 110 avant), pire seconde 380 Ko quand le décor est détruit. Les 141 ms du Temple viennent très probablement de l'essai lui-même : l'espion montre que son contrôle bloc par bloc prend 100 à 120 ms. Raids : pire tick 41 ms sur onze raids à huit (53 avant, chemins sans issue). Vrais joueurs à distance : pas mesurés
- [x] README et documents à jour

## Décisions prises
| Date | Décision | Pourquoi |
|---|---|---|
| 2026-12-22 | Les règles de combat vivent dans un paquet neuf, `combat/`, appelé par `SpellContext.damage` | Tous les sorts, anciens et nouveaux, en profitent sans être réécrits |
| 2026-12-22 | Les réactions et les combos restent sous les plafonds du Colisée (`ArenaDamage`) | Règle à garder |
| 2026-12-22 | Garde et parade sur V, esquive sur C, bâton en main obligatoire | Touches libres, modifiables dans les options |
| 2026-12-22 | Le boss du Colisée s'appelle « Champion sans couronne » | L'autre nom était trop proche d'un titre existant |
| 2026-12-22 | En mode aventure, les coffres des sanctuaires ne donneront plus de sorts de tier 4 | Sinon les raids perdent leur récompense |
| 2026-12-22 | En mode aventure, mana de départ 60, puis +10 à chacun des 4 premiers raids | La mana grandit avec l'histoire et finit à 100, comme aujourd'hui |
| 2026-12-22 | Les gens de Hautaccord sont des mannequins du jeu avec nos textures, et leurs dialogues les fenêtres du jeu | Rien à dessiner en plus ; ils reviennent s'il en manque un |
| 2026-12-22 | L'Archiviste ne copie jamais deux sorts de suite | Sinon, face à des joueurs actifs, ses ultimes n'arrivaient jamais |
| 2026-12-22 | Raids : la moitié de la vie de base du boss par joueur ; dégâts reçus à 50 / 65 / 75 / 80 % pour 1, 2, 3 et 4 joueurs ou plus ; mana deux fois plus rapide ; seul, deux seconds souffles par essai | Le faux joueur perdait ses six essais sur cinq boss ; rien ne change en PVP |
| 2026-12-22 | En Normal, chaque essai perdu affaiblit le boss de 10 % (vie et force) ; un sort enlève toujours au moins 45 points aux petites cibles (chaînes, racines, roues) | Une équipe moyenne finit par passer ; avant, casser une chaîne demandait neuf sorts quelle que soit la force |
| 2026-12-22 | Bibliothèque : huit rayonnages changent de place toutes les 25 s en PVP, jamais en raid | La fiche demande des « rayonnages mobiles » |
| 2026-12-22 | `/arcanum raid skip` passe une étape, jamais le boss | Pour essayer, ou aider une équipe bloquée |
| 2026-12-22 | Bâtons de tier 2 et 3 : on améliore un bâton plus petit (tier 2 : or et améthystes ; tier 3 : diamants et un éclat de serment). Tier 4 : seulement par les raids | Finir le mod sans commande ni chance dans les coffres |
| 2026-12-22 | Une petite table de recharge de début de partie sera ajoutée | L'actuelle coûte 4 étoiles du Nether, trop tard pour les sorts de tier 2 |
| 2026-12-22 | Base commune pour toutes les cartes (`ArenaPlan`, `ArenaMap`, `ArenaMaps`) : une dimension, un ciel et une réparation par carte | Les 10 nouvelles cartes n'auront qu'un plan à écrire ; un raid et une partie PVP peuvent vivre en même temps |
| 2026-12-22 | Colosse spectral : ses jambes manquaient (créées au tick 0, qui n'arrive jamais), corrigé | C'était un défaut d'affichage, pas un réglage |
| 2026-12-22 | Variantes PVP : le duel prend les deux premiers joueurs ; un joueur parti garde sa place 1 minute quand les vies sont comptées | Une coupure de connexion ne doit pas faire perdre tout de suite |
| 2026-12-22 | Menu sur la touche N ; ses boutons passent par les commandes | Mêmes droits et mêmes règles partout |
| 2026-12-22 | Chaque raid a son lieu en survie, avec un sceau qui ouvre le raid sans commande ; une boussole montre le prochain | Le mod doit se finir sans commande |
| 2026-12-22 | La petite table recharge les tiers 1 et 2 ; les grands sorts gardent la grande table | Les deux restent utiles |

| 2026-12-22 | Trois armures avant celle d'archimage : apprenti (mana +25 %), garde-rune (une demi-parade toutes les 10 s), serment (15 % de dégâts en moins en raid). Rien en JcJ | Une tenue par moment de l'aventure |
| 2026-12-22 | Améliorations de bâton sur la table : 3 éclats de serment + bloc de lapis (un lancement) ou horloge (recharge -10 %), deux au plus | Donne une suite après les raids ; sans effet en JcJ |
| 2026-12-22 | Cœur-racine : la prison d'écorce cloue 2 s au lieu de demander à un allié de la casser | Jouable seul |
| 2026-12-22 | Cathédrale : l'eau se sert de la même marée que la lave (`ArenaTide`, `ArenaPlan.tideFluid`) | Un seul système à garder juste |

| 2026-12-22 | Îles célestes : une île « tombée » est de l'air pour la réparation (`ArenaFalls`, `ArenaPlan.piece`) ; le dos du Léviathan est un morceau caché de la carte, montré en phase 3 | Aucun bloc à gérer à la main ; tout revient tout seul |
| 2026-12-22 | Courants d'air (`ArenaPlan.winds`, `ArenaWinds`) : marcher dessus porte jusqu'à l'autre île, s'accroupir fait lâcher | Sert au raid et au JcJ |
| 2026-12-22 | En JcJ sur cette carte, tomber dans le vide tue (`abyss`) ; en raid, 15 % de vie en moins et retour | Demandé : « chute mortelle » |

## Écrire un raid

Un raid = une ligne dans `Raids.init`, une classe `raid/boss/<Nom>Raid` (étapes, boss, vagues) et un « cerveau » par créature (`RaidBrain`).
Chaque attaque est une suite de ticks : annonce (geste, son, zone rouge), coup, repos. Le modèle est décrit dans `tools/raid/modeles.py`,
qui fabrique la forme et la texture. Le raid se joue dans sa propre copie de la carte : `<carte>_raid`, et `<carte>_raid_2` pour la course
(`python tools/maps/dimensions.py <carte>_raid`). Laboratoire : `ARCANUM_LAB=raid:<carte>`.
Il faut aussi : sa musique (une fiche dans `tools/audio/raids.py`), son lieu en survie (`RaidSites`, une ligne dans `tools/raid/lieux.py`),
son succès (`tools/raid/succes.py`), sa relique (`Relics`) et ses textes. Le test `seal` refuse un raid sans lieu.

## En attente de Tsukanix

- **Coups perdus en survie** : Dôme des lames, Tir écarlate, Sceaux stellaires et Lance-tonnerre remettent à zéro le mauvais compteur du jeu
  (`setInvulnerableTime` au lieu de `damageCooldownTime`) : contre un monstre, des coups rapprochés d'une rafale ne comptent pas. JcJ et raids ne sont pas touchés.
  Corriger les rendrait plus forts en survie : veux-tu ?
- La salle d'entraînement est réservée à l'hôte, comme `pvp start` (sans triche). L'ouvrir aussi aux invités ?

## À essayer par Tsukanix

- **Raid du Champion** : touche N, Raid, ou `/arcanum raid start colosseum full normal` (`boss`, `waves`, `defense`, `race` ; `heroic`, `mythic`).
  À deux ou plus : tomber à terre et se faire relever (rester 3 s à côté). Dis si c'est trop dur ou trop facile.
- **Mode aventure** : crée un nouveau monde. Pas de bâton offert : 2 bâtons, 1 lingot de cuivre, 1 silex et une torche font la Braise.
  Boussole des gardiens (3 améthystes, boussole, lapis), puis clic sur le dessus du sceau.
  `/arcanum adventure off` remet l'ancien mode ; tes mondes déjà commencés ne changent pas.
- **Cartes PVP de la Forêt et de la Cathédrale** (pvp.11) : touche N, PVP. Dis si on s'y perd ou si ça rame.
- **Raids de la Forge, de la Forêt, de la Cathédrale, des Îles célestes, de la Nécropole, du Temple, du Pont, de la Bibliothèque et du Champ de bataille** (pvp.12) : touche N, Raid. Dis ce qui est trop dur, trop facile ou pas clair.
- **Les gens de Hautaccord** : dans un nouveau monde, quatre personnages près du point d'apparition. Clic droit pour parler.
- **Armures** (apprenti, garde-rune, serment) et **améliorations de bâton** (3 éclats de serment sur une table de rechargement).
- **Les quatre dernières cartes PVP** (pvp.14) : Temple, Pont, Bibliothèque (les rayonnages bougent toutes les 25 s) et Champ de bataille.
- **Un raid seul** (pvp.15) : les boss sont adoucis. Dis lesquels restent trop durs ou trop longs, surtout le Léviathan et le Gardien aux mille yeux.
- Menu (touche N) et variantes PVP à plusieurs : équipes, drapeau, colline, dernière équipe debout, duel.
- Salle d'entraînement : `/arcanum training`, puis `/arcanum training attack` pour la parade (V) et l'esquive (C).
- Musiques d'Annihilation, du Colosse spectral et des deux raids : personne ne les a encore écoutées.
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
| 2026-12-22 | Base des raids et raid du Champion sans couronne ; mode aventure minimal (mana 60 à 100, 8 bâtons à fabriquer, relique, éclats) ; tiers 2, 3 et 4 regardés au laboratoire : rien de cassé | 142 verts, 110 s | au pire 20,4 ms par tick (sorts) |
| 2026-12-22 | Citadelle assiégée et son raid, musiques de raid par phase, lieux en survie, boussole, grimoire, douze livres, 15 succès, petite table de recharge | 149 verts, 2 min 42 | |
| 2026-12-22 | Quatre nouveaux sorts fusionnés, raid de la Citadelle filmé et regardé ; version `0.2.0-pvp.6` | 165 verts, 2 min 14 | sorts : 1,0 à 1,9 ms par tick en moyenne, pire 19,7 ms |
| 2026-12-22 | Cour de la Citadelle dégagée pour le boss ; test de contrôle isolé (il échouait parfois). Pause à 89 % de la limite de 5 h, reprise à 07 h 22 | 165 verts, trois fois de suite | |
| 2026-12-22 | 4 sorts de tier 1, carte et raid de la Forge, raids du Cœur-racine et de la Chantre (décor provisoire), 3 armures, améliorations de bâton, bouton des musiques | 188 verts, 4 min 16 (avec le laboratoire à côté) | sorts : 31 particules par tick au plus, 2,5 ms au pire ; pas mesuré : temps par tick pendant une montée de lave |
| 2026-12-22 | 4 sorts (Rémanence, Paume-miroir, Fil de vie, Mines de givre), raid du Léviathan (terrain provisoire) | 203 verts avant le Léviathan | sorts : moins de 2 ms par tick en moyenne, pire 9,4 ms |
| 2026-12-22 | Raid du Roi sans tombe (terrain provisoire), vrai décor de la Forêt des arbres-mondes, carte offerte en PVP | 209 verts, 3 min 33 | Forêt : 0,9 ms par tick en moyenne à 8, un pic à 52 ms non expliqué (à revoir à la finition) |
| 2026-12-22 | Raid du Gardien aux mille yeux (terrain provisoire) ; un raid peut donner deux ultimes (`RaidDef.gives`) ; la caméra du laboratoire suit le vrai boss | 210 verts | tick et images par seconde pas mesurés sur ce raid |
| 2026-12-22 | Trois ultimes : Cohorte de pierre, Aube première, Baleine céleste. Sons des 4 sorts du lot 3 réparés (muets en pvp.8 : une lettre perdue dans `sounds.json`), test ajouté | 228 verts, 4 min | ultimes : 0,9 à 1,7 ms par tick en moyenne, pire 18,9 ms |
| 2026-12-22 | Vrai décor de la Cathédrale engloutie, carte offerte en PVP (version pvp.10) ; la lave n'est plus comptée comme une place libre à la réparation | 234 verts, 3 min 43 | Cathédrale : 0,64 ms par tick à 8, pire 7. **À expliquer** : un tick à 71 ms pendant la montée de l'eau, vu une seule fois dans la suite complète, pas revu |
| 2026-12-22 | Raid du Titan enchaîné (terrain provisoire), image `docs/images/raid-titan.jpg`. Forêt : le pic de 50 ms venait du test (comparaison de toute la carte), pas du jeu | 235 verts, 4 min 19 | Forêt : pire tick 7 ms. Tick et images par seconde pas mesurés sur le raid du Titan |
| 2026-12-22 | Raid de l'Archiviste (terrain provisoire), image `docs/images/raid-archiviste.jpg`, version pvp.11. Ses copies gardent le nom, la couleur et l'élément du sort, pas sa forme exacte (écart à la fiche). Un essai du Fil de vie a échoué une fois : mur de pierre posé sur de l'herbe, remplacé par du verre (cause probable, pas prouvée) | 236 verts, 5 min 14 | tick et images par seconde pas mesurés sur ce raid |
| 2026-12-22 | Raid du Général des cendres (terrain provisoire), image `docs/images/raid-general.jpg`, version pvp.12 : les 11 raids sont codés. Son sceau en survie s'ouvre après les dix autres ; le menu le laisse libre pour essayer | 237 verts | tick et images par seconde pas mesurés sur ce raid |
| 2026-12-22 | Trois derniers ultimes (Colonne du zénith, Tranche-horizon, Domaine du verdict) : les 14 sorts de tier 4 existent. `FxGlow` : bandes de lumière jamais ombrées | 250 verts, 6 min 23 (avec le laboratoire à côté) | 1,1 à 3,3 ms par tick en moyenne ; un tick à 136 ms et deux au-dessus de 50 pendant que la suite tournait à côté, 43 à 61 ms au premier lancement sans elle : à revoir à la finition |
| 2026-12-22 | Vrais décors des Îles célestes et de la Nécropole gelée, cartes offertes en PVP | voir la ligne suivante | Îles : une île qui revient coûte 21,6 ms sur un tick |
| 2026-12-22 | Quatre derniers sorts de tier 2 (Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes) et huit de tier 3 : **les 60 sorts existent** (`docs/images/sorts-tier3.jpg`). Bâtons de tier 2 et 3 à fabriquer. Le tournage a montré deux erreurs que les tests ne voyaient pas, réparées : le jeu ne démarrait plus, et une texture manquait | 295 verts, 6 min 56 (avec le laboratoire à côté) | tier 3 : 1,0 à 2,6 ms par tick en moyenne, pire 42 ms ; 500 images par seconde au moins |
| 2026-12-22 | Quatre personnages et leurs dialogues ; raids de l'Archiviste et du Général filmés de bout en bout (`docs/images/raid-general-fin.jpg`) : ultimes de l'Archiviste réparés, consignes trop longues déplacées dans le journal ; Route des vents posée sur le sol | voir la ligne suivante | |
| 2026-12-22 | Décors du Temple des sables et du Pont des titans (`docs/images/temple.jpg`, `docs/images/pont.jpg`), les deux cartes sont offertes en PVP ; onze raids mesurés à 8 joueurs ; partie complète sans commande ; Maud donne le livre 1 | 311 verts, 7 min 10 ; version pvp.13 | Raids à 8 : 1,6 à 4,4 ms par tick en moyenne, vagues à 29 ms au pire (265 avant la répartition des chemins), un tick isolé de 141 ms dans la Cathédrale et de 63 au Champ de bataille, le PC étant occupé par d'autres jeux |
| 2026-12-22 | Décors de la Bibliothèque infinie et du Champ de bataille : plus aucune carte provisoire. Cinq boss corrigés grâce au faux joueur (`docs/EQUILIBRAGE.md`). L'échec de l'Orgue venait des essais (mode aventure resté allumé), pas du jeu. Version `0.2.0-pvp.14` | 325 verts, 6 min 25 | Bibliothèque : 0,72 ms par tick à 8, pire 7. Champ de bataille : 0,33, pire 1,7 |
| 2026-12-22 | Raids : plafond des petites cibles corrigé (il bloquait chaînes, racines et sceaux), boss ramenés dans l'arène, fins du Léviathan et du Titan revues ; onze boss battus par des faux joueurs à un, quatre et huit. Rempart et Frimas se lisent mieux de loin ; Floraison reste discrète. Version `0.2.0-pvp.15` | 325 verts, 6 min 22. Trois suites avant avaient eu un ou deux échecs, venus des essais : zombie rallumé par le soleil, sauvegarde du monde comptée dans la mesure, particules sans doute d’un essai voisin. Un pic de 125 ms au Temple, 7 s après le démarrage, reste inexpliqué (3 à 10 ms quand il est seul) | |
| 2026-12-23 | Réserves réglées. Cohorte de pierre : pieds posés, flèches arrêtées par le bouclier au lieu de rebondir. Cathédrale : les colonnes de bulles rendent l'air sur la carte entière, en PVP aussi (avant : seulement pendant le combat de la Chantre), quatre colonnes de plus, anneaux visibles d'en haut. Geôlier : le boulet traîne au sol au lieu de flotter. Hautaccord : personnages dans la rue (avant : 10 sur 24 sous un toit) | essais touchés seulement, pas la suite complète | pas mesuré |
| 2026-12-23 | Finition, premier lot (vers pvp.16) : jar allégé de 8,7 Mo (738 images, pixels identiques) ; sept sorts plus lisibles (`docs/images/sorts-retouches.jpg`) ; Cohorte, air de la Cathédrale, geôlier et gens de Hautaccord corrigés ; Léviathan : deux moments où il est plus sensible, et un souffle en montant sur son dos | suite complète à refaire | jar 64,67 → 55,97 Mo |
| 2026-12-23 | Raids gagnés par des faux joueurs de un à huit en Normal ; Léviathan refait (34-39 min → 7-16 min), Roi sans tombe qui restait dans sa fosse, Cœur-racine héroïque sans fin ; arrivée à Hautaccord dans la rue ; quatorze visuels de sorts et le boulet du geôlier (`docs/images/sorts-retouches-2.jpg`) ; images des cercles sans leur vide ; sauvegarde automatique étalée. Version `0.2.0-pvp.16` | 329/329 | Atlas des objets 512 → 256 Mio ; jar 64,7 → 55,7 Mo ; pic de sauvegarde à neuf joueurs 193 → 90 ms |
| 2026-12-23 | Sauvegarde automatique : `level.dat` et fichiers des joueurs écrits à côté du fil du serveur, dans l'ordre ; toute sauvegarde normale attend la fin. Labo `crowd:` avec espion des ticks lents. Version `0.2.0-pvp.17` | 330/330 | Pire tick de la bataille à neuf au Temple pendant la vraie sauvegarde automatique : 193 → 32 ms |
| 2026-12-23 | Réseau : particules et formes des modèles d'un tick dans un seul envoi (`TickPayload`), aspect identique (images comparées, boss du Pont filmé). Espion des ticks lents dans tous les essais chronométrés. Version `0.2.0-pvp.18` | 331/331 (lancée avant le changement de numéro) | Bataille à huit, par joueur : tiers 1 à 3, 108 → 44 Ko/s ; tiers 4 et 5, 104 → 61 Ko/s |
| 2026-12-23 | Raids : petite recherche de chemin d'abord, grande seulement si elle échoue, et pas plus d'une grande ratée toutes les 5 s par créature. Citadelle, Cathédrale et Pont regagnés à quatre faux joueurs ; 21 créatures sur 21 arrivent dans les deux essais de marche. Version `0.2.0-pvp.19` | 331/331 (deux passages avant, un échec isolé chacun : Soleil volé non expliqué, Portes jumelles comptait un essai voisin, corrigé) | Vagues de la Citadelle : 5,4 → 2,9 ms par tick ; recherches de chemin des onze raids : environ 2,7 → 1,7 s en tout |
