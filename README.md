# Arcanum : mod de sorts pour Minecraft

> **EN** : Arcanum is a Fabric mod for Minecraft Java 26.4.1 with 59 spells that you charge, cast, channel or steer,
> and that reshape the world (craters, ice fields, cut mountains, black holes). Spells are cast with staves, split
> into 4 tiers, and use mana. It has parries, dodges, combos and elemental reactions, 11 raids for 1 to 8 players with
> 11 bosses, PVP maps with six modes, a full survival adventure (the city of Highaccord, twelve world quests, twelve ruins, a sect, world ores, spell infusion, 36 monsters), mage armours, a recharge table,
> a training room and an optional "Medieval Realm" world with one huge city. Mechanics are inspired by the web game *Small Magic*;
> names, visuals and sounds are our own. Quick start: Java 25, clone, `./gradlew runClient`.

Arcanum ajoute **59 sorts** qu'on **charge en maintenant**, qu'on **lance en relâchant**, qu'on **canalise** ou qu'on
**dirige du regard**. Ils **transforment le décor** : cratères, champs de glace, montagnes tranchées, trous noirs.
Les mécaniques s'inspirent du jeu web *Small Magic* ; les noms, les visuels et les sons sont les nôtres.

**État : en développement** (version `1.0.0-beta.1`, décembre 2026). Vérifié par 438 tests automatiques. L'histoire se joue du réveil à l'Arbre du monde, mais
personne ne l'a encore jouée d'un bout à l'autre. Ce qui reste à faire et à essayer : [`docs/CHANTIER-HISTOIRE.md`](docs/CHANTIER-HISTOIRE.md) pour l'histoire,
[`docs/GRAND-CHANTIER.md`](docs/GRAND-CHANTIER.md) pour le reste.

## En images

| | |
|---|---|
| ![Temple des sables](docs/images/temple.jpg) | ![Pont des titans](docs/images/pont.jpg) |
| Temple des sables | Pont des titans |
| ![Bibliothèque infinie](docs/images/bibliotheque.jpg) | ![Champ de bataille en ruine](docs/images/bataille.jpg) |
| Bibliothèque infinie | Champ de bataille en ruine |
| ![Îles célestes brisées](docs/images/iles.jpg) | ![Nécropole gelée](docs/images/necropole.jpg) |
| Îles célestes brisées | Nécropole gelée |
| ![Cathédrale engloutie](docs/images/cathedrale.jpg) | ![Forêt des arbres-mondes](docs/images/foret.jpg) |
| Cathédrale engloutie | Forêt des arbres-mondes |

Les images viennent du jeu, prises par le laboratoire du projet.

---

## Ce qu'il y a dans le mod

| Élément | En bref |
|---|---|
| **Mode aventure** | Un nouveau monde commence dans la Tour de l'Accord, à **Hautaccord**, une ville indestructible, la même dans chaque partie. On fabrique ses bâtons de tiers 1 et 2 ; les tiers 3 et 4 se gagnent auprès des gardiens, dans les ruines, chez la secte et avec la graine. La mana grandit de 60 à 200, avec le niveau global. |
| **Quêtes** | Sept chapitres et une quête par monde. Clic droit avec le grimoire : le journal. |
| **Ruines et secte** | Douze ruines, chacune avec son épreuve et son sort ; sept avant-postes et le quartier général des Héritiers. |
| **Minerais et infusion** | Un minerai par monde. La table d'infusion met un sort dans n'importe quel objet (touche **G**) ; le Bassin des souvenirs garde les sorts appris ; douze bibliothèques enchantées débloquent les tiers. |
| **Monstres** | La crue renforce les monstres du jeu en profondeur (violet, puis rouge). Trois monstres par monde, dont un petit boss. |
| **Armes et arbres** | Épée et hache à deux mains, katana, dague, arc court, arc long, baguette magique. Chaque arme et le bouclier ont une suite de coups, une attaque spéciale (**X**), un sortilège et un arbre de compétences (**K**). |
| **Métiers** | Mineur, bûcheron, terrassier, fermier, pêcheur, forgeron : on progresse en répétant le geste. |
| **Carte** | **M** : le terrain déjà vu, des repères à nommer et à partager. Une barre en haut de l'écran mène aux quêtes suivies. |
| **Raids** | 11 lieux à trouver dans le monde (la boussole des gardiens les montre), 11 boss, de 1 à 8 joueurs, trois difficultés, cinq variantes. |
| **PVP** | Colisée et nouvelles cartes : chacun pour soi, duel, équipes, drapeau, colline, dernière équipe debout. Menu : touche **N**. |
| **Combat** | Parade et garde (**V**), esquive (**C**), réactions entre éléments, suites de coups, zones de danger au sol. Règles : [`docs/COMBAT.md`](docs/COMBAT.md). |
| **Histoire** | Douze livres à trouver, en français et en anglais. |
| **Bâton maître** | Créatif seulement. Lance n'importe quel sort, sans limite de lancements ni recharge. **R** ouvre l'écran des sorts. |
| **Bâton des souvenirs** | L'objet de fin d'aventure : il se fabrique avec des éclats de serment et lance tous les sorts appris dans ton Bassin des souvenirs, sans limite de lancements ni recharge. **R** ouvre l'écran des sorts. |
| **Bâtons de sort** | Un par sort, avec sa propre texture. Lancements limités selon le tier (tier 1 illimité), recharge visible dans la barre d'objets. |
| **Mana** | Barre collée à celle d'expérience. Toujours pleine en créatif. |
| **Tiers** | 4 tiers selon la zone d'effet et les dégâts. Lancements : illimité / 14 / 8 / 3. |
| **Table de rechargement** | Bâton + ingrédients de son tier dans l'écran 3 × 3 : recharge complète. Recette : catalyseur de sculk, 4 étoiles du Nether, totem d'immortalité. |
| **Sanctuaires** | Petits autels d'améthyste générés dans le monde, avec un coffre de 1 à 4 bâtons. |
| **Colisée** | `/arcanum colisee start [rayon] [vies]` : partie JcJ. 30 s de préparation sans dégâts, puis 3 vies chacun ; le dernier en vie gagne (10 min au plus). Équipement : 11 bâtons vierges (4 / 3 / 2 / 2 par tier) dont on choisit le sort une seule fois, armure d'archimage portée (vie doublée), 2 pommes d'or par vie, bâton impossible à jeter ; rendu au complet à chaque réapparition. Les affaires des joueurs leur sont rendues à la fin. La carte est cherchée par l'équipe J. |
| **Armure d'archimage** | 4 pièces. Panoplie complète : double appui sur Sauter = saut très haut ; double appui sur une flèche = esquive de 50 blocs ; 5 s de recharge chacun, pas de dégâts de chute. |
| **Royaume médiéval** | (Sa métropole ne se génère plus quand Hautaccord existe : nouveau monde en mode aventure.) Pack de données à activer à la création du monde : montagnes plus hautes et **une** métropole d'environ 340 petits quartiers (~1 700 blocs de large) faite surtout de grands îlots de maisons accolées, avec peu de villageois, centrée sur l'origine ; on y apparaît. Elle est **entièrement générée pendant le chargement d'un monde neuf** (plus long à créer, fluide ensuite ; `city.pregenerate=false` pour couper). |
| **Musiques** | Soleil volé (« Caelum Ruens »), Lune volée (« L'Astre de Givre ») et Foreuse titan (« Hélice de braise »), Singularité (« Horizon de verre »), pistes de Tsukanix ; But cosmique (chanson et voix synthétisées dans `tools/audio`), calées sur l'impact. |

### Les sorts par tier
| Tier | Sorts |
|---|---|
| **1 : de base** (illimité) | Braise, Frimas, Tir écarlate, Rempart de mana, Apogée, Grappin runique, Éventail d'acier, Fouet d'eau, Croissant de vent, Rune-piège, Rémanence, Paume-miroir, Fil de vie |
| **2 : avancé** (14) | Chute d'étoile, Lance-tonnerre, Veilleurs, Amas, Égide, Orbe abyssal, Mur levé, Mines de givre, Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes, Bourrasque, Floraison, Piqué, Route des vents, Cloche du serment, Bosquet-cœur, Essaim de cuivre, Chaînes du silence, La piss à Mick, Aube première |
| **3 : majeur** (8) | Faille, Perce-soleil, Stase, Heure lente, Cyclone, Gueule du vide, Dragon-Tonnerre, Mascaret, Obus-faucon, Dôme des lames, Baleine céleste |
| **4 : ultime** (3) | Soleil volé, Lune volée, Singularité, Annihilation, Colosse spectral, Foreuse titan, But cosmique, Cohorte de pierre, Colonne du zénith, Orgue des tempêtes, Domaine du verdict, Sceaux stellaires, Arbre du monde |

Chaque bâton affiche dans son info-bulle : description, dégâts, défense, durée, recharge, lancements restants et
ingrédients de recharge. Fiches détaillées : [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md).

### Commandes
| Contrôle | Effet |
|---|---|
| Clic droit (maintenu) | Charger, canaliser ou lancer le sort du bâton |
| Clic gauche | Action secondaire (Faille, Dôme des lames, Colosse spectral, poussée du Mur levé, notes de l'Orgue…) |
| Changer de sort sans relâcher (accroupi + molette, ou **R**) | Combo : Frimas, Floraison, Rempart de mana et Veilleurs continuent seuls pendant qu'on lance un autre sort. Les autres sorts de tier 1, la Faille, La piss à Mick, But cosmique, Soleil volé et Lune volée continuent dès qu'ils sont lancés. |
| **N** | Menu PVP, Raid et musiques |
| **V** · **C** | Parade et garde · esquive |
| **G** | Lancer le sort de l'objet infusé en main |
| **Q** | Capacité du sort actif (souffle du colosse, pilier de glace de la Lune volée) |
| **R** | Écran des sorts du bâton maître ou du bâton des souvenirs |

| Commande (opérateur) | Effet |
|---|---|
| `/arcanum cast <sort>` | Lance un sort |
| `/arcanum staffs` | Donne le bâton maître et tous les bâtons de sort |
| `/arcanum recharge` | Remet le bâton en main à plein |
| `/arcanum mana set <n>` · `full` · `half` · `empty` · `infinite` | Règle la mana |
| `/arcanum worldtree remove` | Retire l'arbre du monde le plus proche (100 blocs) |
| `/arcanum colisee …` | Comme `/arcanum pvp` ; `kit` donne l'équipement, à garder (opérateurs) |
| `/arcanum pvp start [éliminations]` · `stop` | Grand Colisée, dans sa propre dimension (l'hôte du monde, même sans triche) |
| `/arcanum raid start <lieu> [variante] [difficulté]` · `stop` · `skip` | Lance, arrête, ou passe une étape d'un raid (l'hôte du monde) |
| `/arcanum raid join` · `leave` | Rejoindre ou quitter un raid (tout le monde) |
| `/arcanum training` · `training attack` | Salle d'entraînement : mannequins, journal des dégâts, attaques à parer |
| `/arcanum adventure on` · `off` | Active ou coupe le mode aventure |
| `/arcanum pvp join` · `leave` | Rejoindre ou quitter le grand Colisée (tout le monde) |

### Réglages du serveur
`config/arcanum.properties`, créé au premier lancement : multiplicateur de dégâts (`damageMultiplier`, 2,5),
destruction du terrain (`terrain`, `titanDrill.terrain`, `stolenMoon.terrain`, `cosmicGoal.terrain`), dégâts de quelques ultimes,
toutes les musiques de sorts (`spellMusic`), musiques (`stolenSun.music`, `titanDrill.music`, `singularity.music`, `cosmicGoal.music`), saut de recul de la Singularité (`singularity.escape`), densité des effets (`singularity.fx`), densité des effets de la Foreuse (`titanDrill.fx`), vue dégagée pendant la charge (`fx.clearAim`).

---

## Installer le mod pour jouer
1. Installer [Fabric Loader 0.20.1](https://fabricmc.net/use/) pour Minecraft 26.4.1.
2. Mettre dans `%APPDATA%\.minecraft\mods` : **Fabric API 0.170.0+26.4.1** ([Modrinth](https://modrinth.com/mod/fabric-api/versions?g=26.4.1)) et `arcanum-<version>.jar`
   (**[télécharger le mod](https://github.com/Tsukanix/mod-minecraft-sorts/releases/latest)**, ou compilé dans `build/libs/`).
3. Lancer le profil Fabric. Remplacer le jar seulement **jeu fermé**.

## Versions
| Élément | Version |
|---|---|
| Minecraft Java | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.4.1 |
| Java | 25 (Temurin conseillé) |
| Gradle | fourni par `gradlew`, rien à installer |

Pas de mappings Yarn : depuis la 26.1, Minecraft est livré avec ses noms officiels (Mojang).

---

## Développer
### Installer le poste (une seule fois)
1. **Java 25** : `winget install EclipseAdoptium.Temurin.25.JDK`, puis vérifier avec `java -version`.
2. **Git** : `winget install Git.Git`.
3. **VS Code** et l'extension **Extension Pack for Java** (IntelliJ IDEA marche aussi).

> Mettez le projet dans un dossier **sans espaces ni accents** et **hors de OneDrive**.

### Compiler, tester, lancer
```bash
git clone https://github.com/Tsukanix/mod-minecraft-sorts.git
cd mod-minecraft-sorts
./gradlew build          # compile ET lance les 438 tests automatiques (Windows : .\gradlew.bat build)
./gradlew runClient      # Minecraft avec le mod (créez un monde créatif plat pour tester)
./gradlew runGameTest    # seulement les tests
```
Le premier build télécharge Minecraft (5 à 15 min). Le mod compilé est dans `build/libs/arcanum-<version>.jar` (la version est dans `gradle.properties`).
`runServer` demande d'accepter l'EULA de Minecraft dans `run/eula.txt` : c'est à la personne qui lance de le faire.

**Règle de l'équipe T (décembre 2026) :** on teste en local (`build`), et on pousse dès que tout passe, sans attendre
la CI GitHub (`.github/workflows/build.yml` la relance quand même à chaque push).

### Organisation du code
**Pour programmer à la main : [`docs/guide/`](docs/guide/README.md)**, avec un logigramme pour chaque partie du mod et pour chacun des sorts.

```
src/main/java/com/tsukanix/arcanum/
  Arcanum.java, ArcanumCommands.java, ArcanumConfig.java   entrée, commandes /arcanum, réglages
  spell/            moteur : Spell, SpellContext, SpellCaster, SpellTiers, SpellWorldEdits, BulkEdits, Wards…
  spell/impl/       un fichier par sort
  combat/           coups, parade, garde, esquive, éléments et réactions, zones de danger
  item/  mana/      bâtons et lancements ; mana
  block/  gear/     table de rechargement ; armures
  network/          paquets entre client et serveur
  fx/  particle/    cercles magiques, modèles, musiques, effets d'écran ; particules et couleurs
  effect/  summon/  effets d'état ; créatures invoquées par les sorts
  raid/  raid/boss/ déroulement des raids ; les 11 raids et leurs boss
  arena/            Colisée, modes PVP, cartes, salle d'entraînement
  quest/            journal et étapes de la quête principale
  city/             Hautaccord et les ruines, posées à la création du monde
  ore/              minerais des mondes
  infusion/         table d'infusion, Bassin des souvenirs, bibliothèques
  creature/         la crue et les monstres des mondes
  ruin/             l'épreuve de chaque ruine
  progress/         aventure, succès, reliques, livres, personnages
  world/            lieux de raid, sanctuaires, Royaume médiéval, sauvegarde
  mixin/            crochets dans Minecraft
src/client/java/…/client/    touches, affichages, écrans, rendu (code client seulement)
src/gametest/java/…          tests automatiques (GameTest) et laboratoire
src/main/resources/          langues (fr_ca, fr_fr, en_us), modèles, textures, sons, données, pack medieval_realm
tools/                       scripts qui fabriquent textures, sons, modèles, cartes et recettes
```
**Règle d'or :** le client n'envoie que les entrées du joueur ; **le serveur calcule tout** (mana, dégâts, blocs).

### Ajouter ou modifier un sort
Suivre le **prompt commun** de [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md) §1. En résumé :
1. `spell/impl/<Nom>Spell.java` (hérite de `Spell`), une ligne dans `spell/Spells.java` ;
2. un tier dans `SpellTiers`, une couleur dans `SpellColors` ;
3. le bâton : `items/<id>_staff.json`, `models/item/staff/<id>.json`, texture par `tools/textures/hd/batons.ps1` ;
4. les clés `spell.arcanum.<id>` (+ `.desc`, `.damage`, `.defense`, `.duration`) et `item.arcanum.<id>_staff`
   dans les 3 langues (le nom du sort ne se traduit pas) ;
5. un test fumée dans `SpellSmokeGameTests` (sinon `everySpellIsCovered` échoue).

Pas à pas, avec un exemple complet : [`docs/guide/11-recettes.md`](docs/guide/11-recettes.md#ajouter-un-sort).

### Construire un lieu
**Toujours** suivre le [master prompt d'architecture](docs/PROMPT-ARCHITECTURE.md), pour tout bâtiment, ville, ruine, carte ou
intérieur, neuf ou modifié. Remplir sa liste de contrôle (§10) dans la pull request.

---

## Documents du projet
| Fichier | Contenu |
|---|---|
| [`docs/guide/`](docs/guide/README.md) | **Guide pour programmer à la main** : architecture, logigrammes de chaque système et de chaque sort, recettes, normes |
| [`docs/GRAND-CHANTIER.md`](docs/GRAND-CHANTIER.md) | État du grand chantier, ce qui reste à faire et à essayer |
| [`docs/CHANTIER-HISTOIRE.md`](docs/CHANTIER-HISTOIRE.md) | État du chantier de l'histoire : ce qui est en jeu, décisions, mesures, ce qui reste à essayer |
| [`docs/COMBAT.md`](docs/COMBAT.md), [`docs/EQUILIBRAGE.md`](docs/EQUILIBRAGE.md) | Règles et chiffres du combat |
| [`docs/FICHES-SORTS.md`](docs/FICHES-SORTS.md) | Fiches des nouveaux sorts |
| [`docs/REGLES-DEVELOPPEMENT.md`](docs/REGLES-DEVELOPPEMENT.md) | **Règles de développement**, à lire avant de coder : histoire, plan, jeu, technique, liste de contrôle |
| [`docs/futur/`](docs/futur/README.md) | **Le futur du mod** : feuille de route jusqu'à la 2.0, armes et arbres, métiers, carte, mods existants |
| [`docs/histoire/`](docs/histoire/README.md) | **L'histoire du mod** (référence) : le récit, les mondes, le monde actuel, les minerais, les monstres, les règles, l'origine de chaque sort. Première ébauche : [`docs/RECIT.md`](docs/RECIT.md), [`docs/UNIVERS.md`](docs/UNIVERS.md) |
| [`docs/HISTOIRE.md`](docs/HISTOIRE.md), [`docs/MUSIQUES.md`](docs/MUSIQUES.md) | Boss, raids, progression et livres en jeu ; musiques |
| [`docs/PROMPT-ARCHITECTURE.md`](docs/PROMPT-ARCHITECTURE.md) | **Master prompt d'architecture**, obligatoire pour tout ce qui se construit : style, chiffres, images des douze mondes, liste de contrôle |
| [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md) | **Prompt par sort** : chiffres actuels, intention, spectacle, optimisation, tests |
| [`docs/PROMPT-RESULTAT-PRECIS.md`](docs/PROMPT-RESULTAT-PRECIS.md) | **Obtenir un résultat précis** : modèle de prompt à remplir, avec le Soleil volé en exemple |
| [`docs/DESIGN-SORTS.md`](docs/DESIGN-SORTS.md) | Design des sorts et **journal des décisions** (une ligne par changement) |
| [`docs/PROMPT-EQUILIBRAGE.md`](docs/PROMPT-EQUILIBRAGE.md) | Phase équilibrage et gameplay : tiers, recharge, sanctuaires, Colisée |
| [`docs/PROMPT-OPTIMISATION.md`](docs/PROMPT-OPTIMISATION.md) | Règles de performance (budget de blocs, plafonds d'effets) |
| [`docs/TESTS.md`](docs/TESTS.md) | Tests automatiques : quoi, comment en ajouter |
| [`docs/MAP-DE-TEST.md`](docs/MAP-DE-TEST.md) | **Map de test** : un type de monde plat, avec tous les lieux du mod près du point d'apparition |
| [`docs/MONDE-MEDIEVAL.md`](docs/MONDE-MEDIEVAL.md) | Pack « Royaume médiéval » |
| [`docs/PROMPT-OPTIMISATION-CITE.md`](docs/PROMPT-OPTIMISATION-CITE.md) | Prompt : rendre fluide la génération de la métropole |
| [`docs/PROMPT-ANIMATIONS.md`](docs/PROMPT-ANIMATIONS.md), [`docs/PROMPT-SPECTACLE.md`](docs/PROMPT-SPECTACLE.md) | Cercles magiques, effets visuels |
| [`COORDINATION.md`](COORDINATION.md) | Qui fait quoi entre les équipes T (Tsukanix) et J (Tommy-Jean) |
| [`PLAN-TECHNIQUE.md`](PLAN-TECHNIQUE.md), [`plan-mod-sorts.md`](plan-mod-sorts.md) | Architecture et étapes d'origine (historique) |
| [`reference-sorts-small-magic.md`](reference-sorts-small-magic.md) | Les sorts de *Small Magic* qui nous inspirent |

## Contribuer
Deux équipes, chacune avec son Claude, travaillent sur ce dépôt : lire [`COORDINATION.md`](COORDINATION.md) et
l'issue #51 (fil de coordination) avant de commencer.
- Changer un chiffre, un nom ou un mode de sort : seulement à la demande de Tsukanix, et une ligne dans le journal
  de `docs/DESIGN-SORTS.md`.
- Documents et commits en **français**, code en **anglais**.
- Fichiers partagés (`build.gradle`, `fabric.mod.json`, `Arcanum.java`, langues) : ajouts minimaux.

## Licence
Tous droits réservés (pour l'instant). Les noms, visuels et sons de *Small Magic* ne sont pas utilisés.
