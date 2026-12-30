# 10 Progression et monde

[← Guide](README.md) · précédent : [09 Colisée et cartes](09-colisee-et-cartes.md) · suivant : [11 Recettes](11-recettes.md)

## Le mode aventure

```mermaid
flowchart TD
    a(["Nouveau monde"]) --> b["Rien en poche, 60 de mana"]
    b --> c["Fabriquer un bâton de tier 1"]
    c --> d["L'améliorer en tier 2"]
    d --> e["Boussole des gardiens : trouver un lieu de raid"]
    e --> f["Gagner le raid"]
    f --> g["Éclats de serment, le sort du gardien, relique, +10 de mana (4 fois au plus)"]
    g --> e
    d --> r["Ruines et camps de la secte"]
    r --> s["Les autres sorts de tiers 3 et 4"]
    g --> z["Après le Général : planter la Graine patiente"]
    z --> w(["L'Arbre du monde"])
```

| Classe | Rôle |
|---|---|
| [`Adventure`](../../src/main/java/com/tsukanix/arcanum/progress/Adventure.java) | mode activé ou non, mana maximale |
| [`Progress`](../../src/main/java/com/tsukanix/arcanum/progress/Progress.java) | raids gagnés et reliques, gardés sur le joueur |
| [`Feats`](../../src/main/java/com/tsukanix/arcanum/progress/Feats.java) | succès |
| [`GuardianCompass`](../../src/main/java/com/tsukanix/arcanum/progress/GuardianCompass.java) | montre le lieu de raid le plus proche |
| [`Relics`](../../src/main/java/com/tsukanix/arcanum/progress/Relics.java) | 11 reliques et leur pouvoir (aucun effet en PVP) |
| [`Tomes`](../../src/main/java/com/tsukanix/arcanum/progress/Tomes.java) | grimoire et 12 livres de l'histoire |
| [`Townsfolk`](../../src/main/java/com/tsukanix/arcanum/progress/Townsfolk.java) | les habitants : quatre personnages partout, et treize autres seulement à Hautaccord |
| [`SpellSources`](../../src/main/java/com/tsukanix/arcanum/progress/SpellSources.java) | d'où viennent les tiers 3 et 4 |

### D'où vient chaque sort

Dans une partie d'aventure qui a ses douze ruines, un bâton de tier 3 ou 4 ne se fabrique plus, et les sanctuaires ne donnent que les tiers 1 et 2. Un monde commencé avant les ruines garde ses anciennes sources : rien n'y devient introuvable.

| Gardien | Son sort |
|---|---|
| Garance, Ildric, Hector, Nadir, Brume | Cosmic Goal, Titan Drill, Stolen Moon, Stolen Sun, Spectral Colossus |
| Odon | Stasis |
| Sébille | Cyclone |
| Corvin | Star Sigils et Sky Whale |
| Ephraïm | Annihilation |
| Liriane | sa relique, la Graine patiente, qui deviendra World Tree |
| Le Général | Singularity |

## Le journal de quêtes

```mermaid
flowchart TD
    a(["Clic droit avec le grimoire"]) --> b["Quests.open : l'étape en cours, et une seule"]
    c["Parler à quelqu'un"] --> e
    d["Lire un livre"] --> e
    f["Une fois par seconde : bâton en main, raids gagnés"] --> e
    e{"C'est l'étape en cours ?"}
    e -->|"non"| n(["Rien : on ne saute aucune étape"])
    e -->|"oui"| g["Étape franchie, gardée sur le joueur"]
    g --> h["Ceux qui en sont à la même étape à moins de 48 blocs avancent aussi"]
```

| Classe | Rôle |
|---|---|
| [`QuestStep`](../../src/main/java/com/tsukanix/arcanum/quest/QuestStep.java) | les étapes dans l'ordre, et ce qui les valide |
| [`Quests`](../../src/main/java/com/tsukanix/arcanum/quest/Quests.java) | la progression de chacun et la fenêtre du journal |

Pour ajouter une étape : une ligne dans `QuestStep`, et `quest.arcanum.<nom>` avec son `.desc` dans les trois langues. Son lieu doit déjà exister dans le jeu.

## La ville et les ruines

```mermaid
flowchart TD
    a["tools/hautaccord : le dessin"] -->|"construire.py"| b["ville.bin et lieux.json"]
    c(["Nouveau monde en mode aventure"]) --> d["Hautaccord mesure le sol, une seule fois"]
    d --> e["CityGen pose chaque tronçon avant les arbres"]
    b --> e
    e --> f["Hautaccord : rien ne s'y casse"]
    e --> g["Ruin : on y entre, une épreuve attend"]
```

Un monde déjà commencé ne reçoit jamais la ville ni les ruines.

### Où se posent les ruines et les camps

```mermaid
flowchart TD
    a(["Nouveau monde"]) --> b["Tirer une place, selon la graine du monde"]
    b --> c{"À 320 blocs ou plus des autres lieux ?"}
    c -->|"non"| b
    c -->|"oui"| d{"Sol sec et pas trop raide ?"}
    d -->|"non"| b
    d -->|"oui"| e{"Biome demandé ?"}
    e -->|"oui"| f["Place gardée dans la sauvegarde"]
    e -->|"non, après 600 essais"| g["Le premier sol sec trouvé"] --> f
```

Les 300 premiers essais restent entre 600 et 1800 blocs de la ville, les suivants vont jusqu'à 2600. Les Rois-maçons restent au nord-est, car leur flèche vise la ville. La même graine donne toujours les mêmes places, et un monde créé avant le tirage garde les siennes. Dans la map de test, rien n'est tiré.

Pour changer un biome : une ligne dans `tools/hautaccord/lieux.py`, puis lancer ce fichier. Il écrit l'étiquette `arcanum:has_structure/<lieu>`, qu'un pack de données peut aussi remplacer.

| Classe | Rôle |
|---|---|
| [`Hautaccord`](../../src/main/java/com/tsukanix/arcanum/city/Hautaccord.java) | où est la ville, ses lieux nommés, ses interdits |
| [`Citizens`](../../src/main/java/com/tsukanix/arcanum/city/Citizens.java), [`Citizen`](../../src/main/java/com/tsukanix/arcanum/city/Citizen.java) | les villageois qui se promènent dans la ville |
| [`Ruin`](../../src/main/java/com/tsukanix/arcanum/city/Ruin.java) | le dessin de chaque ruine, et sa place dans ce monde |
| [`Places`](../../src/main/java/com/tsukanix/arcanum/city/Places.java) | tire au sort les places d'un monde neuf |
| [`Ruins`](../../src/main/java/com/tsukanix/arcanum/ruin/Ruins.java) | ce que chaque ruine garde (`gift`), donné une fois par joueur (`open`) |
| [`SpellKeeper`](../../src/main/java/com/tsukanix/arcanum/ruin/SpellKeeper.java) | le Garde-sort, le bloc en haut de la tour. [`KeeperRenderer`](../../src/client/java/com/tsukanix/arcanum/client/ruin/KeeperRenderer.java) y montre la récompense tant que ce joueur ne l'a pas prise |

| Monde | Le jeu de sa quête | Sa ruine | L'épreuve | Le sort gardé |
|---|---|---|---|---|
| Braséane | [`ColdHearth`](../../src/main/java/com/tsukanix/arcanum/quest/ColdHearth.java) | Fauconniers | [`FalconNest`](../../src/main/java/com/tsukanix/arcanum/ruin/FalconNest.java) | Falcon Shell |
| Liesse | [`LastRound`](../../src/main/java/com/tsukanix/arcanum/quest/LastRound.java) | Lames jurées | [`SwornBlades`](../../src/main/java/com/tsukanix/arcanum/ruin/SwornBlades.java) | Blade Dome |
| Murval | [`SmallWall`](../../src/main/java/com/tsukanix/arcanum/quest/SmallWall.java) | Rois-maçons | [`StoneMarch`](../../src/main/java/com/tsukanix/arcanum/ruin/StoneMarch.java) | Stone Cohort |
| Haute-Sève | [`SlowBranch`](../../src/main/java/com/tsukanix/arcanum/quest/SlowBranch.java) | Puisatiers | [`BreathingWell`](../../src/main/java/com/tsukanix/arcanum/ruin/BreathingWell.java) | Void Maw |
| Ondelune | [`HighTide`](../../src/main/java/com/tsukanix/arcanum/quest/HighTide.java) | Éclusiers | [`HarbourWave`](../../src/main/java/com/tsukanix/arcanum/ruin/HarbourWave.java) | Tidal Bore |
| Hautes-Brises | [`WindMail`](../../src/main/java/com/tsukanix/arcanum/quest/WindMail.java) | Cavaliers d'orage | [`NoonStorm`](../../src/main/java/com/tsukanix/arcanum/ruin/NoonStorm.java) | Thunder Dragon |
| Blancveille | [`LastVigil`](../../src/main/java/com/tsukanix/arcanum/quest/LastVigil.java) | Horlogers | [`StoppedHour`](../../src/main/java/com/tsukanix/arcanum/ruin/StoppedHour.java) | Slow Hour |
| Midi | [`Horizon`](../../src/main/java/com/tsukanix/arcanum/quest/Horizon.java) | Vigies | [`ReturnedRay`](../../src/main/java/com/tsukanix/arcanum/ruin/ReturnedRay.java) | Sunpiercer |
| Colossie | [`GiantSeesaw`](../../src/main/java/com/tsukanix/arcanum/quest/GiantSeesaw.java) | Géomètres | [`SlidingCut`](../../src/main/java/com/tsukanix/arcanum/ruin/SlidingCut.java) | Rift |
| Marge | [`FadingPage`](../../src/main/java/com/tsukanix/arcanum/quest/FadingPage.java) | Juges | [`WrittenLaw`](../../src/main/java/com/tsukanix/arcanum/ruin/WrittenLaw.java) | Sealed Court |
| Cendreval | [`GardenMortar`](../../src/main/java/com/tsukanix/arcanum/quest/GardenMortar.java) | Maîtres de chœur | [`OldTune`](../../src/main/java/com/tsukanix/arcanum/ruin/OldTune.java) | Tempest Organ |
| Le monde sans nom | [`ByHeart`](../../src/main/java/com/tsukanix/arcanum/quest/ByHeart.java) | Porte-lumière | [`TurningShadows`](../../src/main/java/com/tsukanix/arcanum/ruin/TurningShadows.java) | Zenith Column |

### Les avant-postes sans fin

![Un avant-poste de la secte dans un désert, loin de la ville](../images/nuit-de-crue/avant-poste-loin.jpg)

À plus de 2700 blocs de la ville, la secte a d'autres avant-postes, à peu près aussi rares que ceux des pillards. Ils reprennent les trois dessins des camps de la quête, qui ne bougent pas.

```mermaid
flowchart TD
    a(["Nouveau tronçon"]) --> b["Outpost : une structure du jeu, semée par random_spread"]
    b --> c{"Assez loin, sol sec et plat, pas de village ni de raid à côté ?"}
    c -->|"non"| z(["Rien"])
    c -->|"oui"| d["Dessin et sens tirés au sort, gardés avec la structure"]
    d --> e["CityGen pose le sol et les murs avant les arbres"]
    e --> f["Camps poste six Héritiers à l'arrivée du premier joueur"]
    f --> g(["Vaincu, il le reste ; un coffre par joueur"])
```

[`Outpost`](../../src/main/java/com/tsukanix/arcanum/city/Outpost.java) est aussi un [`Lair`](../../src/main/java/com/tsukanix/arcanum/city/Lair.java), comme [`Camp`](../../src/main/java/com/tsukanix/arcanum/city/Camp.java) : la garnison et le coffre marchent pareil. Le jeu se souvient de chacun par sa place (`outpost_x_z`). La rareté et les biomes sont à la fin de `tools/hautaccord/lieux.py`. Pour en trouver un : `/locate structure arcanum:sect_outpost`.

### Une ruine n'est jamais vide

[`Infestation`](../../src/main/java/com/tsukanix/arcanum/ruin/Infestation.java) garde jusqu'à 14 monstres dans une ruine, plus 4 par joueur en plus, de jour comme de nuit. Six sur dix viennent du monde du sort gardé, les autres sont des monstres du jeu touchés par la crue, que le soleil ne brûle pas tant qu'ils restent là. Ils apparaissent hors de vue, à 14 blocs ou plus d'un joueur, et jamais à moins de 7 blocs du Garde-sort.

### Les villageois de Hautaccord

```mermaid
flowchart TD
    a["Citizens, une fois par seconde"] --> b{"Mode aventure et ville ?"}
    b -->|"non"| z["Personne"]
    b -->|"oui"| c["Retirer ceux à plus de 64 blocs de tout joueur"]
    c --> d{"Tick moyen au-dessus de 38 ms ?"}
    d -->|"oui"| y["N'en poser aucun"]
    d -->|"non"| e["Compléter autour de chaque joueur : 14 le jour, 4 la nuit, 48 en tout"]
    e --> f["Dans une rue, hors de sa vue, habillé selon le quartier"]
    f --> g["Citizen : choisir une direction, vérifier la ligne une fois, marcher, s'arrêter"]
    g --> g
```

Un villageois du jeu coûte cher parce qu'il réfléchit : lit, métier, recherche de chemin. `Citizen` en garde le modèle et la voix, et coupe tout le reste. Il n'est jamais sauvegardé, rien ne le blesse, il ne vend rien, et il laisse quatre blocs autour des personnages et des objets de quête. Un clic droit lui fait dire une des trois phrases de son quartier.

Pour ajouter une phrase : `citizen.arcanum.<quartier>.<n>` dans les trois langues, pour chaque quartier, et `Citizens.WORDS`. Les nombres sont en haut de `Citizens`. `ARCANUM_LAB=passants` montre chaque quartier et mesure la ville avec et sans eux.

Les camps des Héritiers sont dans [`Camp`](../../src/main/java/com/tsukanix/arcanum/city/Camp.java) (sept avant-postes et le quartier général, tournés vers la ville) et [`Camps`](../../src/main/java/com/tsukanix/arcanum/ruin/Camps.java) (garnison qui ne revient pas, un coffre par joueur). Leurs membres : `Ramasseur`, `Recitant`, `PorteCage` et `Notaire`, dans `creature`. Détails : [`secte.md`](../histoire/secte.md).

[`LastSeed`](../../src/main/java/com/tsukanix/arcanum/quest/LastSeed.java) termine l'histoire : la graine posée dans la plaine noire fait pousser l'Arbre du monde.

Pour ajouter une ruine : un dessin comme `tools/hautaccord/fauconniers.js`, une ligne dans `Ruin`, ses biomes dans `tools/hautaccord/lieux.py`, une classe dans `ruin`.

## L'infusion

```mermaid
flowchart LR
    a["Apprendre un sort"] --> b["Memories : gardé pour toujours"]
    b --> c["Table d'infusion : objet, minerai, niveaux, bibliothèques"]
    c --> d["Infusion : le sort est dans l'objet"]
    d -->|"touche G"| e(["Le sort part"])
    d -->|"objet détruit"| f["Losses : le souvenir redevient libre"]
    f --> b
```

Un sort de tier 3 ou 4 n'habite qu'un seul objet à la fois par joueur. L'infuser ailleurs éteint l'ancien objet : tout de suite, avec un message, s'il est dans l'inventaire ou la deuxième barre (`Infusion.leave`) ; sinon au moment où il sert (`Infusion.ready`).

Une flèche et un bâton font autre chose à la même table : une [flèche élémentaire](14-armes-metiers-et-carte.md#les-flèches-élémentaires), qui ne s'épuise jamais.

## La crue et les monstres des mondes

```mermaid
flowchart TD
    a["Un monstre du jeu apparaît"] --> b["Flood.born, en mode aventure"]
    b --> c{"À quelle hauteur ?"}
    c -->|"surface"| d["3 % : violet"]
    c -->|"sous 0"| e["violet : vie +50 %, dégâts +25 %"]
    c -->|"sous -32"| f["rouge : vie +100 %, dégâts +50 %"]
    b --> g{"Dans le pays d'un des douze mondes ?"}
    g -->|"parfois"| h["Un de ses deux monstres communs"]
    g -->|"un jour sur cinq environ, une fois par région"| i["Son petit boss"]
```

Les douze pays (terrain, hauteur, lumière) sont dans la liste `LANDS` de [`CreatureSpawns`](../../src/main/java/com/tsukanix/arcanum/creature/CreatureSpawns.java). Exemple : près de la lave et sous 0, 16 % de chances d'amener un Scorion ou un Souffleur.

### La nuit de crue

![Hautaccord pendant la nuit de crue](../images/nuit-de-crue/nuit-ville.jpg)

```mermaid
flowchart TD
    a(["Crépuscule"]) --> b{"Cinq jours depuis la dernière ?"}
    b -->|"non"| z(["Nuit ordinaire"])
    b -->|"oui"| c{"Une chance sur trois"}
    c -->|"non"| z
    c -->|"oui"| d["FloodNight.begin : message, son, ciel et lune rouges"]
    d --> e["Tout monstre qui apparaît dehors est touché ; le lit refuse, mais retient le point de retour"]
    e --> f(["Aube : FloodNight.end"])
```

[`FloodNight`](../../src/main/java/com/tsukanix/arcanum/creature/FloodNight.java) teinte le ciel, le brouillard et la lumière par les attributs d'environnement du jeu : aucun tronçon n'est reconstruit. `/arcanum crue` la lance tout de suite, `/arcanum crue stop` l'arrête (hôte).

**Un monstre touché n'oublie pas un joueur caché**, même une autre nuit ([`BreachGoal`](../../src/main/java/com/tsukanix/arcanum/creature/BreachGoal.java)). Il ouvre les portes de bois. Sans chemin, il casse au plus deux blocs dans toute sa vie. Une porte de fer entière compte pour un bloc, tient 12 secondes et s'entend de loin. Il ne touche ni à un bloc qui contient quelque chose, ni à l'obsidienne, ni aux lieux du mod, et la règle `mobGriefing` l'arrête.

Une arme fait moitié moins de dégâts à un monstre des mondes. Le premier sort qui touche un petit boss lui enlève au plus 80 % de sa vie ([`MiniBoss`](../../src/main/java/com/tsukanix/arcanum/creature/MiniBoss.java)).

En créatif, chaque monstre et chaque Héritier a son œuf d'apparition ([`SpawnEggs`](../../src/main/java/com/tsukanix/arcanum/creature/SpawnEggs.java)), dans l'onglet Arcanum et dans celui des œufs du jeu. Le nom d'un petit boss y est en bleu. La racine, le cierge, le rocher et le boulet n'en ont pas : ils disparaissent sans leur maître. Les gardiens de raid non plus : ils n'existent que pendant un raid.

## Commencer un raid depuis le monde

```mermaid
flowchart LR
    a["RaidSite : structure générée"] --> b["RaidSeal : le bloc du sceau"]
    b -->|"clic sur un côté"| c["Difficulté"]
    b -->|"clic sur le dessus"| d["5 s d'attente ; un second clic annule"]
    d -->|"joueurs à moins de 10 blocs"| e(["Raids.start"])
```

Le sceau du Champ de bataille ne s'ouvre qu'à un joueur qui a déjà gagné les dix autres raids. La forme de chaque lieu est dans [`RaidSites`](../../src/main/java/com/tsukanix/arcanum/world/RaidSites.java) ; ses fichiers de données sont écrits par `tools/raid/lieux.py`.

Chaque lieu de raid est déjà semé au hasard, dans ses biomes. La Forge existe aussi dans le Nether (`raid_forge_nether`), en plus du monde de départ : avec `cave`, `RaidSite` cherche un sol presque plat sous une voûte, au-dessus de la lave. La boussole des gardiens l'y montre quand Ildric est le prochain gardien. Pour un autre raid dans le Nether : une ligne dans `NETHER`.

## Les sanctuaires

[`Sanctuary`](../../src/main/java/com/tsukanix/arcanum/world/Sanctuary.java) pose un petit autel dans environ un tronçon neuf sur 450, seulement sur un sol ferme et sec. Son coffre contient un livre et 1 à 4 bâtons.

```mermaid
flowchart TD
    a(["Tronçon généré"]) --> b{"Tirage : 1 sur 450 ?"}
    b -->|"non"| no(["Rien"])
    b -->|"oui"| c{"Sol plein, sec, pas trop haut ?"}
    c -->|"non"| no
    c -->|"oui"| d["Noté dans une file : on ne touche pas au monde pendant la génération"]
    d --> e["Tick suivant : autel et coffre"]
    e --> f{"Mode aventure ?"}
    f -->|"oui"| g["Tiers 1 à 3, le tier 3 très rare"]
    f -->|"non"| h["Tiers 1 à 4 : poids 50, 30, 15, 5"]
```

## Les armures

| Classe | Pouvoirs |
|---|---|
| [`MageArmor`](../../src/main/java/com/tsukanix/arcanum/gear/MageArmor.java) | apprenti : mana ×1,25 ; garde-rune : la moitié d'un coup toutes les 10 s ; serment : 15 % de dégâts de raid en moins |
| [`ArchmageArmor`](../../src/main/java/com/tsukanix/arcanum/gear/ArchmageArmor.java) | grand saut, esquive de 50 blocs, pas de dégâts de chute |

## La table de rechargement

```mermaid
flowchart LR
    a["Clic sur la table"] --> b["L'écran montre la recette de chaque tier"]
    b --> c["Poser un bâton : sa recette, et ce qu'on en a"]
    c --> d{"Tout y est ?"}
    d -->|"non"| c
    d -->|"oui"| e["Un bouton remplit la grille et recharge"]
    e --> f(["Bâton plein"])
```

Source : [`RechargeTable`](../../src/main/java/com/tsukanix/arcanum/block/RechargeTable.java), [`RechargeMenu`](../../src/main/java/com/tsukanix/arcanum/block/RechargeMenu.java) et [`RechargeScreen`](../../src/client/java/com/tsukanix/arcanum/client/infusion/RechargeScreen.java). La table d'infusion montre aussi ses prix, avec ce qu'on a en poche. Tout se lit sur place : aucune recette n'est à chercher ailleurs.

## La métropole du Royaume médiéval

Elle ne se génère plus quand Hautaccord existe, donc plus dans un nouveau monde en mode aventure.

```mermaid
flowchart TD
    a(["Monde neuf avec le pack activé"]) --> b["CityClusterPlacement : une seule ville, centrée sur l'origine"]
    b --> c{"city.pregenerate ?"}
    c -->|"oui"| d["CityPregen : tout est généré pendant l'écran de chargement"]
    c -->|"non"| e["Généré quand on s'approche"]
    d --> f(["Apparition au centre"])
    e --> f
```

Environ 340 petits quartiers dans un rayon de 52 tronçons. Détails : [`MONDE-MEDIEVAL.md`](../MONDE-MEDIEVAL.md).

## La sauvegarde sans à-coup

Par défaut, Minecraft écrit tous les joueurs dans le même tick : 193 ms mesurées à neuf joueurs. [`SoftSave`](../../src/main/java/com/tsukanix/arcanum/world/SoftSave.java) étale ce travail.

```mermaid
flowchart TD
    a(["Sauvegarde automatique"]) --> b["Un joueur préparé par tick"]
    b --> c["Écrit par un autre fil, dans l'ordre"]
    d(["save-all, pause, départ, fermeture"]) --> e["Attend la fin de ces écritures"]
    c --> e
    e --> f["Puis sauvegarde tout de suite, comme le jeu"]
```

## Les mixins

Un mixin modifie une classe de Minecraft. C'est le code le plus fragile à chaque mise à jour du jeu : n'en ajoutez un que si aucun événement Fabric ne convient.

| Mixins | Pourquoi |
|---|---|
| [`LivingEntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LivingEntityMixin.java) | tous les dégâts, objets laissés par une créature tuée |
| [`PlayerHurtMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerHurtMixin.java) | Fil de vie : partage des dégâts d'un joueur |
| [`ServerPlayerMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ServerPlayerMixin.java) | qui peut toucher qui, au Colisée et en raid |
| [`LivingEntityEffectMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LivingEntityEffectMixin.java) | Rempart de mana : pas d'effet négatif |
| [`PlayerPoseMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerPoseMixin.java) | joueur à terre, allongé aux yeux des autres |
| [`EntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/EntityMixin.java) | Soleil volé : rien ne tombe des créatures tuées par l'onde |
| [`PlayerChunkSenderMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerChunkSenderMixin.java) | Soleil volé : un tronçon est brûlé avant d'être montré |
| [`FlowingFluidMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/FlowingFluidMixin.java), [`LavaFluidMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LavaFluidMixin.java) | cartes à marée : rien ne coule ni n'allume de feu tout seul |
| [`LevelMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LevelMixin.java) | cartes : chaque bloc changé est noté pour la réparation, pas de météo |
| [`ServerLevelMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ServerLevelMixin.java), [`TrackedEntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/TrackedEntityMixin.java) | particules et modèles groupés en un paquet, vue dégagée du lanceur |
| [`MinecraftServerMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/MinecraftServerMixin.java), [`PlayerListMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerListMixin.java), [`PlayerDataStorageMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerDataStorageMixin.java), [`LevelStorageAccessMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LevelStorageAccessMixin.java) | sauvegarde sans à-coup |
| [`ProjectileMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ProjectileMixin.java), [`AbstractArrowAccessor`](../../src/main/java/com/tsukanix/arcanum/mixin/AbstractArrowAccessor.java) | tirs et invocations du même camp, données des flèches |
| [`ChunkGeneratorMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ChunkGeneratorMixin.java) | Hautaccord se pose avant les arbres, les minerais des mondes en dernier |
| [`PlayerSpawnFinderMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PlayerSpawnFinderMixin.java) | on s'éveille dans le hall de la tour, pas sur son toit |
| [`ServerExplosionMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ServerExplosionMixin.java), [`PistonBaseBlockMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PistonBaseBlockMixin.java), [`ServerPlayerGameModeMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ServerPlayerGameModeMixin.java), [`SpawnPlacementsMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/SpawnPlacementsMixin.java) | Hautaccord : ni explosion, ni piston, ni bloc cassé, ni monstre ; un bloc refusé reste en main |
| [`ShapedRecipeMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ShapedRecipeMixin.java) | un bâton de tier 3 ou 4 ne se fabrique pas en aventure |
| [`ItemStackMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ItemStackMixin.java), [`ConsumableMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/ConsumableMixin.java), [`BlockItemMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/BlockItemMixin.java) | un objet infusé cassé, mangé ou posé rend son souvenir |
| [`MobSpawnMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/MobSpawnMixin.java), [`FloodMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/FloodMixin.java) | la crue : monstres plus forts |
| [`MobAccessor`](../../src/main/java/com/tsukanix/arcanum/mixin/MobAccessor.java), [`FloodSkyMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/FloodSkyMixin.java), [`SunburnMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/SunburnMixin.java) | nuit de crue : gestes des monstres, couleurs du ciel ; une ruine protège ses monstres du soleil |
| [`InventoryMenuMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/InventoryMenuMixin.java), [`CreativeSlotMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/CreativeSlotMixin.java) | places de la lanterne et de la deuxième barre |
| [`AbstractArrowMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/AbstractArrowMixin.java) | la chute de la flèche change avec l'arc |
| [`PvpStaffDropMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PvpStaffDropMixin.java) | bâton du Colisée impossible à jeter |
