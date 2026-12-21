# Arcanum : mod de sorts pour Minecraft

> **EN** : Arcanum is a Fabric mod for Minecraft Java 26.4 with 30 spells that you charge, cast, channel or steer,
> and that reshape the world (craters, ice fields, cut mountains, black holes). Spells are cast with staves, split
> into 4 tiers, and use mana. It also adds an archmage armor, a recharge table, spell sanctuaries, a Colosseum battle
> mode and an optional "Medieval Realm" world with one huge city. Mechanics are inspired by the web game *Small Magic*;
> names, visuals and sounds are our own. Quick start: Java 25, clone, `./gradlew runClient`.

Arcanum ajoute **30 sorts** qu'on **charge en maintenant**, qu'on **lance en relÃ¢chant**, qu'on **canalise** ou qu'on
**dirige du regard**. Ils **transforment le dÃ©cor** : cratÃ¨res, champs de glace, montagnes tranchÃ©es, trous noirs.
Les mÃ©caniques s'inspirent du jeu web *Small Magic* ; les noms, les visuels et les sons sont les nÃ´tres.

**Ã‰tat : en dÃ©veloppement, version 0.1.0 (vague 15, dÃ©cembre 2026).** Jouable en solo et en multijoueur. 66 tests
automatiques passent. L'Ã©quilibrage chiffrÃ© reste Ã  faire (voir [`docs/PROMPT-EQUILIBRAGE.md`](docs/PROMPT-EQUILIBRAGE.md)).

---

## Ce qu'il y a dans le mod

| Ã‰lÃ©ment | En bref |
|---|---|
| **BÃ¢ton maÃ®tre** | DonnÃ© Ã  la premiÃ¨re connexion. Lance n'importe quel sort, sans limite de lancements ni recharge. **R** ouvre l'Ã©cran des sorts. |
| **BÃ¢tons de sort** | Un par sort, avec sa propre texture. Lancements limitÃ©s selon le tier (tier 1 illimitÃ©), recharge visible dans la barre d'objets. |
| **Mana** | Barre collÃ©e Ã  celle d'expÃ©rience. Toujours pleine en crÃ©atif. |
| **Tiers** | 4 tiers selon la zone d'effet et les dÃ©gÃ¢ts. Lancements : illimitÃ© / 14 / 8 / 3. |
| **Table de rechargement** | BÃ¢ton + ingrÃ©dients de son tier dans l'Ã©cran 3 Ã— 3 : recharge complÃ¨te. Recette : catalyseur de sculk, 4 Ã©toiles du Nether, totem d'immortalitÃ©. |
| **Sanctuaires** | Petits autels d'amÃ©thyste gÃ©nÃ©rÃ©s dans le monde, avec un coffre de 1 Ã  4 bÃ¢tons. |
| **ColisÃ©e** | `/arcanum colisee start [rayon]` : joueurs dispersÃ©s, 10 bÃ¢tons vierges chacun (4 / 3 / 2 / 1 par tier), dont on choisit le sort une seule fois. La carte est cherchÃ©e par l'Ã©quipe J. |
| **Armure d'archimage** | 4 piÃ¨ces. Panoplie complÃ¨te : double appui sur Sauter = saut trÃ¨s haut ; double appui sur une flÃ¨che = esquive de 50 blocs ; 5 s de recharge chacun, pas de dÃ©gÃ¢ts de chute. |
| **Royaume mÃ©diÃ©val** | Pack de donnÃ©es Ã  activer Ã  la crÃ©ation du monde : montagnes plus hautes et **une** mÃ©tropole d'une quarantaine de quartiers, centrÃ©e sur l'origine ; on y apparaÃ®t. |
| **Musiques** | Soleil volÃ© (Â« Caelum Ruens Â»), Lune volÃ©e (Â« L'Astre de Givre Â») et Foreuse titan (Â« HÃ©lice de braise Â»), pistes de Tsukanix, calÃ©es sur l'impact. |

### Les sorts par tier
| Tier | Sorts |
|---|---|
| **1 : de base** (illimitÃ©) | Braise, Frimas, Bourrasque, Floraison, Tir Ã©carlate, ApogÃ©e, PiquÃ©, Rempart de mana |
| **2 : avancÃ©** (14) | Chute d'Ã©toile, Lance-tonnerre, Veilleurs, Amas, Orbe abyssal, Ã‰gide |
| **3 : majeur** (8) | DÃ´me des lames, Faille, Stase, Cyclone, Gueule du vide, La piss Ã  Mick, Dragon-Tonnerre, Sceaux stellaires |
| **4 : ultime** (3) | SingularitÃ©, Soleil volÃ©, Lune volÃ©e, Annihilation, Colosse spectral, Foreuse titan |

Chaque bÃ¢ton affiche dans son info-bulle : description, dÃ©gÃ¢ts, dÃ©fense, durÃ©e, recharge, lancements restants et
ingrÃ©dients de recharge. Fiches dÃ©taillÃ©es : [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md).

### Commandes
| ContrÃ´le | Effet |
|---|---|
| Clic droit (maintenu) | Charger, canaliser ou lancer le sort du bÃ¢ton |
| Clic gauche | Action secondaire (Faille, DÃ´me des lames, Colosse spectralâ€¦) |
| **Q** | CapacitÃ© du sort actif (souffle du colosse, pilier de glace de la Lune volÃ©e) |
| **R** | Ã‰cran des sorts du bÃ¢ton maÃ®tre |

| Commande (opÃ©rateur) | Effet |
|---|---|
| `/arcanum cast <sort>` | Lance un sort |
| `/arcanum staffs` | Donne le bÃ¢ton maÃ®tre et tous les bÃ¢tons de sort |
| `/arcanum recharge` | Remet le bÃ¢ton en main Ã  plein |
| `/arcanum mana set <n>` Â· `full` Â· `half` Â· `empty` Â· `infinite` | RÃ¨gle la mana |
| `/arcanum colisee start [rayon]` Â· `stop` Â· `kit` | Partie de ColisÃ©e |

### RÃ©glages du serveur
`config/arcanum.properties`, crÃ©Ã© au premier lancement : multiplicateur de dÃ©gÃ¢ts (`damageMultiplier`, 2,5),
destruction du terrain (`terrain`, `titanDrill.terrain`, `stolenMoon.terrain`), dÃ©gÃ¢ts de quelques ultimes,
musiques (`stolenSun.music`, `titanDrill.music`), densitÃ© des effets de la Foreuse (`titanDrill.fx`), vue dÃ©gagÃ©e pendant la charge (`fx.clearAim`).

---

## Installer le mod pour jouer
1. Installer [Fabric Loader 0.20.1](https://fabricmc.net/use/) pour Minecraft 26.4.
2. Mettre dans `%APPDATA%\.minecraft\mods` : **Fabric API 0.169.4+26.4** et `arcanum-0.1.0.jar`
   (compilÃ© dans `build/libs/`).
3. Lancer le profil Fabric. Remplacer le jar seulement **jeu fermÃ©**.

## Versions
| Ã‰lÃ©ment | Version |
|---|---|
| Minecraft Java | 26.4 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.4+26.4 |
| Java | 25 (Temurin conseillÃ©) |
| Gradle | fourni par `gradlew`, rien Ã  installer |

Pas de mappings Yarn : depuis la 26.1, Minecraft est livrÃ© avec ses noms officiels (Mojang).

---

## DÃ©velopper
### Installer le poste (une seule fois)
1. **Java 25** : `winget install EclipseAdoptium.Temurin.25.JDK`, puis vÃ©rifier avec `java -version`.
2. **Git** : `winget install Git.Git`.
3. **VS Code** et l'extension **Extension Pack for Java** (IntelliJ IDEA marche aussi).

> Mettez le projet dans un dossier **sans espaces ni accents** et **hors de OneDrive**.

### Compiler, tester, lancer
```bash
git clone https://github.com/Tsukanix/mod-minecraft-sorts.git
cd mod-minecraft-sorts
./gradlew build          # compile ET lance les 66 tests automatiques (Windows : .\gradlew.bat build)
./gradlew runClient      # Minecraft avec le mod (crÃ©ez un monde crÃ©atif plat pour tester)
./gradlew runGameTest    # seulement les tests
```
Le premier build tÃ©lÃ©charge Minecraft (5 Ã  15 min). Le mod compilÃ© est dans `build/libs/arcanum-0.1.0.jar`.
`runServer` demande d'accepter l'EULA de Minecraft dans `run/eula.txt` : c'est Ã  la personne qui lance de le faire.

**RÃ¨gle de l'Ã©quipe T (dÃ©cembre 2026) :** on teste en local (`build`), et on pousse dÃ¨s que tout passe, sans attendre
la CI GitHub (`.github/workflows/build.yml` la relance quand mÃªme Ã  chaque push).

### Organisation du code
```
src/main/java/com/tsukanix/arcanum/
  Arcanum.java, ArcanumCommands.java, ArcanumConfig.java   entrÃ©e, commandes /arcanum, rÃ©glages
  spell/            moteur : Spell, SpellContext, SpellStats, SpellTiers, SpellWorldEdits, BulkEdits, Wardsâ€¦
  spell/impl/       un fichier par sort
  item/             bÃ¢tons (maÃ®tre, par sort), lancements (StaffCharges)
  mana/             mana (attachement de donnÃ©es, rÃ©gÃ©nÃ©ration, synchro)
  network/          paquets (appui, relÃ¢che, clic gauche, Q)
  fx/               cercles magiques, modÃ¨les et rayons d'effet, musique, effets d'Ã©cran
  particle/         particules et couleurs des sorts
  block/            table de rechargement
  gear/             armure d'archimage
  arena/            ColisÃ©e, bÃ¢tons vierges
  world/            sanctuaires, Royaume mÃ©diÃ©val (placement en grappe)
  mixin/            crochets dans Minecraft (dÃ©gÃ¢ts, glace, effets)
src/client/java/â€¦/client/    touches, HUD, Ã©crans, rendu (code client seulement)
src/gametest/java/â€¦          tests automatiques (GameTest)
src/main/resources/          langues (fr_ca, fr_fr, en_us), modÃ¨les, textures, sons, pack medieval_realm
tools/                       scripts : textures HD (tools/textures/hd), audio, gÃ©nÃ©ration de la citÃ©
```
**RÃ¨gle d'or :** le client n'envoie que les entrÃ©es du joueur ; **le serveur calcule tout** (mana, dÃ©gÃ¢ts, blocs).

### Ajouter ou modifier un sort
Suivre le **prompt commun** de [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md) Â§1. En rÃ©sumÃ© :
1. `spell/impl/<Nom>Spell.java` (hÃ©rite de `Spell`), une ligne dans `spell/Spells.java` ;
2. un tier dans `SpellTiers`, une couleur dans `SpellColors` ;
3. le bÃ¢ton : `items/<id>_staff.json`, `models/item/staff/<id>.json`, texture par `tools/textures/hd/batons.ps1` ;
4. les clÃ©s `spell.arcanum.<id>` (+ `.desc`, `.damage`, `.defense`, `.duration`) et `item.arcanum.<id>_staff`
   dans les 3 langues ;
5. un test fumÃ©e dans `SpellSmokeGameTests` (sinon `everySpellIsCovered` Ã©choue).

---

## Documents du projet
| Fichier | Contenu |
|---|---|
| [`docs/PROMPT-SORTS.md`](docs/PROMPT-SORTS.md) | **Prompt par sort** : chiffres actuels, intention, spectacle, optimisation, tests |
| [`docs/DESIGN-SORTS.md`](docs/DESIGN-SORTS.md) | Design des sorts et **journal des dÃ©cisions** (une ligne par changement) |
| [`docs/PROMPT-EQUILIBRAGE.md`](docs/PROMPT-EQUILIBRAGE.md) | Phase Ã©quilibrage et gameplay : tiers, recharge, sanctuaires, ColisÃ©e |
| [`docs/PROMPT-OPTIMISATION.md`](docs/PROMPT-OPTIMISATION.md) | RÃ¨gles de performance (budget de blocs, plafonds d'effets) |
| [`docs/TESTS.md`](docs/TESTS.md) | Tests automatiques : quoi, comment en ajouter |
| [`docs/MONDE-MEDIEVAL.md`](docs/MONDE-MEDIEVAL.md) | Pack Â« Royaume mÃ©diÃ©val Â» |
| [`docs/PROMPT-ANIMATIONS.md`](docs/PROMPT-ANIMATIONS.md), [`docs/PROMPT-SPECTACLE.md`](docs/PROMPT-SPECTACLE.md) | Cercles magiques, effets visuels |
| [`COORDINATION.md`](COORDINATION.md) | Qui fait quoi entre les Ã©quipes T (Tsukanix) et J (Tommy-Jean) |
| [`PLAN-TECHNIQUE.md`](PLAN-TECHNIQUE.md), [`plan-mod-sorts.md`](plan-mod-sorts.md) | Architecture et Ã©tapes d'origine (historique) |
| [`reference-sorts-small-magic.md`](reference-sorts-small-magic.md) | Les sorts de *Small Magic* qui nous inspirent |

## Contribuer
Deux Ã©quipes, chacune avec son Claude, travaillent sur ce dÃ©pÃ´t : lire [`COORDINATION.md`](COORDINATION.md) et
l'issue #51 (fil de coordination) avant de commencer.
- Changer un chiffre, un nom ou un mode de sort : seulement Ã  la demande de Tsukanix, et une ligne dans le journal
  de `docs/DESIGN-SORTS.md`.
- Documents et commits en **franÃ§ais**, code en **anglais**.
- Fichiers partagÃ©s (`build.gradle`, `fabric.mod.json`, `Arcanum.java`, langues) : ajouts minimaux.

## Licence
Tous droits rÃ©servÃ©s (pour l'instant). Les noms, visuels et sons de *Small Magic* ne sont pas utilisÃ©s.
