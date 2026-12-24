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
    f --> g["Éclats de serment, ultime, relique, +10 de mana (4 fois au plus)"]
    g --> h["Tier 3, bâton maître"]
    h --> e
```

| Classe | Rôle |
|---|---|
| [`Adventure`](../../src/main/java/com/tsukanix/arcanum/progress/Adventure.java) | mode activé ou non, mana maximale |
| [`Progress`](../../src/main/java/com/tsukanix/arcanum/progress/Progress.java) | raids gagnés et reliques, gardés sur le joueur |
| [`Feats`](../../src/main/java/com/tsukanix/arcanum/progress/Feats.java) | succès |
| [`GuardianCompass`](../../src/main/java/com/tsukanix/arcanum/progress/GuardianCompass.java) | montre le lieu de raid le plus proche |
| [`Relics`](../../src/main/java/com/tsukanix/arcanum/progress/Relics.java) | 11 reliques et leur pouvoir (aucun effet en PVP) |
| [`Tomes`](../../src/main/java/com/tsukanix/arcanum/progress/Tomes.java) | grimoire et 12 livres de l'histoire |
| [`Townsfolk`](../../src/main/java/com/tsukanix/arcanum/progress/Townsfolk.java) | quatre personnages près du point d'apparition |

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

| Classe | Rôle |
|---|---|
| [`Hautaccord`](../../src/main/java/com/tsukanix/arcanum/city/Hautaccord.java) | où est la ville, ses lieux nommés, ses interdits |
| [`Ruin`](../../src/main/java/com/tsukanix/arcanum/city/Ruin.java) | la place de chaque ruine |
| [`FalconNest`](../../src/main/java/com/tsukanix/arcanum/ruin/FalconNest.java) | l'épreuve du nid des Fauconniers |
| [`SwornBlades`](../../src/main/java/com/tsukanix/arcanum/ruin/SwornBlades.java) | l'épreuve du cercle des Lames jurées |
| [`LastRound`](../../src/main/java/com/tsukanix/arcanum/quest/LastRound.java) | la dernière manche, dans l'arène de Liesse |
| [`Ruins`](../../src/main/java/com/tsukanix/arcanum/ruin/Ruins.java) | le coffre de la tour, une fois par joueur |

Pour ajouter une ruine : un dessin comme `tools/hautaccord/fauconniers.js`, une ligne dans `Ruin`, une classe dans `ruin`.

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

## La crue et les monstres des mondes

```mermaid
flowchart TD
    a["Un monstre du jeu apparaît"] --> b["Flood.born, en mode aventure"]
    b --> c{"À quelle hauteur ?"}
    c -->|"surface"| d["3 % : violet"]
    c -->|"sous 0"| e["violet : vie +50 %, dégâts +25 %"]
    c -->|"sous -32"| f["rouge : vie +100 %, dégâts +50 %"]
    b --> g{"De la lave tout près, sous 0 ?"}
    g -->|"16 %"| h["Scorion ou Souffleur"]
    g -->|"un jour sur cinq, une fois par région"| i["Le Haut-Fourneau"]
```

Une arme fait moitié moins de dégâts à un monstre des mondes. Le premier sort qui touche un petit boss lui enlève au plus 80 % de sa vie ([`MiniBoss`](../../src/main/java/com/tsukanix/arcanum/creature/MiniBoss.java)).

## Commencer un raid depuis le monde

```mermaid
flowchart LR
    a["RaidSite : structure générée"] --> b["RaidSeal : le bloc du sceau"]
    b -->|"clic sur un côté"| c["Difficulté"]
    b -->|"clic sur le dessus"| d["5 s d'attente ; un second clic annule"]
    d -->|"joueurs à moins de 10 blocs"| e(["Raids.start"])
```

Le sceau du Champ de bataille ne s'ouvre qu'à un joueur qui a déjà gagné les dix autres raids. La forme de chaque lieu est dans [`RaidSites`](../../src/main/java/com/tsukanix/arcanum/world/RaidSites.java) ; ses fichiers de données sont écrits par `tools/raid/lieux.py`.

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
    a["Bâton et ingrédients dans la grille"] --> b{"Tous les ingrédients de son tier ?"}
    b -->|"non"| c(["Rien ne se passe"])
    b -->|"oui"| d["Ingrédients consommés aussitôt"]
    d --> e(["Bâton rechargé à plein"])
```

Source : [`RechargeTable`](../../src/main/java/com/tsukanix/arcanum/block/RechargeTable.java).

## La métropole du Royaume médiéval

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
| [`PvpStaffDropMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/PvpStaffDropMixin.java) | bâton du Colisée impossible à jeter |
