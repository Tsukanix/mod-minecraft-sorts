# 07 Raids

[← Guide](README.md) · précédent : [06 Effets et monde](06-effets-et-monde.md) · suivant : [08 Client](08-client.md)

## De la commande à la récompense

```mermaid
flowchart TD
    a(["Sceau du lieu, menu N (raid déjà gagné), ou /arcanum raid start"]) --> b{"Permis ? (lieu connu, pas déjà en raid ou en PVP)"}
    b -->|"non"| no(["Message"])
    b -->|"oui"| c["Copie de la carte : lieu_raid, et lieu_raid_2 pour la course"]
    c --> d["Préparation : remise à neuf et tronçons chargés"]
    d --> e["Raid créé, joueurs déplacés, affaires et position gardées"]
    e --> f["Étapes, l'une après l'autre"]
    f --> g{"Résultat"}
    g -->|"gagné"| h["Récompenses, succès, relique"]
    g -->|"perdu ou arrêté"| i["Rien"]
    h --> j["Retour chez soi après 12 s"]
    i --> j
```

Source : [`Raids`](../../src/main/java/com/tsukanix/arcanum/raid/Raids.java) (démarrage), [`Raid`](../../src/main/java/com/tsukanix/arcanum/raid/Raid.java) (déroulement), [`RaidReturn`](../../src/main/java/com/tsukanix/arcanum/raid/RaidReturn.java) (retour), [`RaidRewards`](../../src/main/java/com/tsukanix/arcanum/raid/RaidRewards.java).

Un joueur entre en mode aventure, et retrouve son mode de jeu à la sortie. S'il était en **créatif**, il y reste pendant tout le raid : les gardiens le visent, mais ne le blessent pas. C'est la façon rapide d'essayer un raid (`/arcanum raid skip` passe une étape).

## Un tick de raid

```mermaid
flowchart TD
    a(["Raid.tick"]) --> b{"Fini ?"}
    b -->|"oui"| z(["Rien"])
    b -->|"non"| u["Tous les 5 ticks : une créature prise dans le décor réparé revient où elle se tenait"]
    u --> c{"Encore des joueurs ?"}
    c -->|"non"| stop(["Arrêté"])
    c -->|"oui"| d["Chaque joueur : à terre, tombé dans le vide, hors limites"]
    d --> e{"Fin déjà annoncée ?"}
    e -->|"oui, délai passé"| fin(["Retour de tous"])
    e -->|"non"| f{"Pause entre deux étapes ?"}
    f -->|"oui"| g["Compte à rebours, puis stage.start"]
    f -->|"non"| h{"Quelqu'un debout ?"}
    h -->|"non"| i["Essai perdu : l'étape recommence"]
    i --> k{"Encore des essais ?"}
    k -->|"non"| lost(["Perdu"])
    k -->|"oui"| g
    h -->|"oui"| j{"stage.tick() dit fini ?"}
    j -->|"non"| z
    j -->|"oui"| l["stage.clear, puis étape suivante"]
    l --> m{"C'était la dernière ?"}
    m -->|"oui"| won(["Gagné"])
    m -->|"non"| g
```

| Difficulté | Vie des créatures | Dégâts | Essais |
|---|---|---|---|
| Normal | ×1 | ×1 | 6 |
| Héroïque | ×1,6 | ×1,25 | 4 |
| Mythique | ×2,4 | ×1,5 | 3 |

Les cinq variantes : raid complet, boss seul, 10 vagues, 5 vagues de défense, course entre deux équipes.

## Un joueur à terre

```mermaid
stateDiagram-v2
    Debout --> ATerre : coup fatal
    Debout --> Debout : seul, second souffle (2 par essai)
    ATerre --> Debout : allié à moins de 2,5 blocs pendant 3 s, 40 % de vie
    ATerre --> Perdu : plus personne debout
    Perdu --> Debout : l'étape recommence
```

## Les étapes disponibles

| Classe | Ce que l'équipe doit faire |
|---|---|
| [`WaveStage`](../../src/main/java/com/tsukanix/arcanum/raid/WaveStage.java) | vaincre des vagues |
| [`DefenseStage`](../../src/main/java/com/tsukanix/arcanum/raid/DefenseStage.java) | protéger un cristal au milieu de la carte |
| [`EscortStage`](../../src/main/java/com/tsukanix/arcanum/raid/EscortStage.java) | faire avancer un chargement : un joueur debout près de lui, aucun ennemi devant |
| [`PointStage`](../../src/main/java/com/tsukanix/arcanum/raid/PointStage.java), [`PointsStage`](../../src/main/java/com/tsukanix/arcanum/raid/PointsStage.java) | tenir un endroit, ou en remettre plusieurs en marche |
| [`SequenceStage`](../../src/main/java/com/tsukanix/arcanum/raid/SequenceStage.java) | repasser par des lieux dans l'ordre où ils se sont allumés |
| [`BossStage`](../../src/main/java/com/tsukanix/arcanum/raid/BossStage.java) | vaincre le gardien |
| Étapes propres à un raid | [`ChoiceStage`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ChoiceStage.java) (choisir le maître d'armes), et des classes internes : les treuils de [`SiegeRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/SiegeRaid.java), les miroirs de [`WardenRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/WardenRaid.java), les énigmes de [`ArchivistRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ArchivistRaid.java), les tombes de [`KingRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/KingRaid.java), les bannières de [`GeneralRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/GeneralRaid.java) |

Pour une étape nouvelle, héritez de [`RaidStage`](../../src/main/java/com/tsukanix/arcanum/raid/RaidStage.java) : `title`, `start`, `tick` (vrai quand c'est fini), `progress`, `clear`.

## Le cerveau d'une créature

Toutes les créatures suivent [`RaidBrain`](../../src/main/java/com/tsukanix/arcanum/raid/RaidBrain.java) : **une attaque à la fois**, toujours annoncée.

```mermaid
flowchart TD
    a(["step, à chaque tick"]) --> b["Actions prévues pour plus tard (later)"]
    b --> c{"Sonnée ?"}
    c -->|"oui"| d(["Ne fait rien, prend 25 % de plus"])
    c -->|"non"| e["always()"]
    e --> f{"Une attaque en cours ?"}
    f -->|"non"| g["idle() : marcher, ou choisir avec start(...)"]
    f -->|"oui"| h{"Attaque finie ?"}
    h -->|"oui"| i(["Repos, pose neutre"])
    h -->|"non"| j["act(t) : t va de 0 à la durée"]
```

```mermaid
sequenceDiagram
    participant B as Le boss
    participant S as Le sol
    participant J as Les joueurs
    B->>B: t = 0, geste d'annonce
    B->>S: dangerDisc ou dangerLane
    Note over J: 0,8 s ou plus pour réagir
    B->>B: t = 28, geste du coup et son
    B->>J: hitDisc ou hitLane, même forme
    Note over B: repos : le moment de frapper
```

Un boss ne perd pas plus de 4 % de sa vie par coup, ni 12 % par lancement : un ultime ne le termine pas d'un coup. Trois coups de force ou de foudre coupent une attaque interruptible, et trois coups d'arme sur son point faible aussi.

## Le point faible

Presque chaque gardien porte un cristal rose ([`WeakPoint`](../../src/main/java/com/tsukanix/arcanum/raid/WeakPoint.java)). Il existe pour que l'épée vaille le bâton : on le touche en visant, et une arme y gagne plus qu'un sort. Le serveur décide de tout ; le client dessine seulement le cristal sur le bon os ([`RaidCreatureRenderer`](../../src/client/java/com/tsukanix/arcanum/client/raid/RaidCreatureRenderer.java)).

```mermaid
flowchart TD
    a(["RaidCreature.hurtServer"]) --> b{"Le cristal se montre ?"}
    b -->|"non : armure, palier, intouchable"| n["Dégâts normaux"]
    b -->|"oui"| c{"Le regard, ou la flèche, passe par le cristal, du bon côté ?"}
    c -->|"non"| n
    c -->|"oui"| d{"Arme ou magie ?"}
    d -->|"arme"| e["Dégâts × WEAPON"]
    d -->|"sort ou baguette"| f["Dégâts × SPELL"]
    e --> g{"Cristal doré : l'attaque peut être coupée ?"}
    g -->|"oui"| h["1 coup compté, 2 pour une arme lente ; à 3, l'attaque s'arrête"]
    g -->|"non"| i(["Étincelles et tintement"])
    f --> i
    h --> i
    n --> j(["Plafond de 4 % par coup"])
    i --> j
```

| Ce que voit le joueur | Sens |
|---|---|
| Cristal rose qui bat lentement | point faible ouvert |
| Cristal doré qui clignote | l'attaque en cours peut être coupée |
| Pas de cristal | armure ou palier : il faut d'abord faire ce que demande le combat |

Un « coup d'arme » compte s'il est donné presque à fond (80 % de sa force) : cliquer vite ne coupe rien. Le cristal d'Odon est dans son dos, celui du nid d'orage sur ses quatre côtés.

La **boîte de coups** de chaque corps est dans `RaidCreature.getDefaultDimensions`, et `makeBoundingBox` décale les trois corps qui ne sont pas autour de leurs pieds : le Léviathan (vers la tête), la Chantre (vers le bas de sa robe) et le Titan (un mur). Pour un nouveau boss : mesurer son modèle, donner sa boîte, puis ajouter son point faible dans `WeakPoint`. Le test `boxesHoldTheirCrystals` vérifie que le cristal est bien sur la boîte, et `ARCANUM_LAB=faiblesses` photographie tous les cristaux et toutes les boîtes.

## Les paliers et les parades

Un boss s'arrête à un palier de vie (`body.floor`) : il ne descend pas plus bas avant d'avoir changé de phase. Pour changer la durée d'un combat, ce sont ces nombres qu'il faut régler.

| Boss | Paliers (vie) | Ce qui ouvre la garde |
|---|---|---|
| Le Champion | 70 %, 40 %, 10 % | de près, il pique au lieu de tourner autour ; le faire charger dans un mur : il est sonné 3 s ; couper son appel à la foule |
| Odon Brack | 3 roues à 8 % de vie chacune, puis 35 % | le dos : ×1,3, contre ×0,35 de face (×0,65 si l'on est seul) ; il répare deux roues au plus |
| Ildric Vane | 65 %, 30 % | 5 marques d'eau, de givre ou de bassin le refroidissent 10 s ; 6 coups (un coup d'arme sur le cristal compte 3), ou un seul sort d'acier ou de force, brisent l'armure 12 s |
| Liriane Aube | 66 %, 33 % | fermée, elle ne prend que 12 % ; racines coupées, son cœur prend ×2 pendant 20 s |
| Sébille Morn | 66 %, 33 % | couper sa note ; briser les vitraux à la fin |
| Le Léviathan | 68 %, 36 %, puis 3 chaînes | après un plongeon, il reste essoufflé 5 s, la tête à portée d'épée : ×1,6 ; les raies d'orage descendent souffler 2 s après leur foudre |
| Hector Lys | 66 %, 33 %, puis 3 chutes dans la fosse | un mort tombé à moins de 7 blocs d'un brasero allumé ne se relève pas ; un coup d'arme sur son cristal le pousse autant qu'un sort de force |
| Nadir Sol | 66 %, 33 %, puis 3 regards | chaque œil crevé coûte 0,8 % de vie, et un œil allumé descend à hauteur d'épée ; le regard final se renvoie par une parade ou près d'un miroir |
| Brume Oster | 76 %, 3 sceaux de 12 %, 12 %, puis 2 chaînes | la main reste 6 s au sol ; frapper une main ou un sceau ouvert gêne aussi son cri ; les deux chaînes cèdent à moins de 8 s d'écart (15 s à deux ou trois, sans limite seul) |
| Ephraïm Quill | 66 %, 33 % | l'eau efface les flaques d'encre ; chaque ultime relu a sa parade |
| Le Général | 78 %, 52 %, 12 % | un ultime ou une lueur au sol lui rend un souvenir : il est affaibli 8 s |

## Les 11 raids

Chaque raid est une classe de `raid/boss/` qui tient sa liste d'étapes (`DEF`) ; le boss a son propre cerveau.

### Colisée : le Champion sans couronne

[`ChampionRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ChampionRaid.java), [`ChampionBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ChampionBrain.java)

```mermaid
flowchart LR
    a["2 vagues de statues"] --> b["Choisir le maître d'armes"] --> c["Le Champion : lance"] --> d["Deux lames"] --> e["Marteau"] --> f(["Mains nues"])
```

L'arme du maître d'armes choisi par le groupe vient en premier.

### Citadelle : Odon Brack

[`SiegeRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/SiegeRaid.java), [`SiegeBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/SiegeBrain.java)

```mermaid
flowchart LR
    a["La porte"] --> b["La cour"] --> c["Saboter 2 trébuchets sur 4"] --> d["Boss dans sa tour : casser 3 roues"] --> e["À pied : frapper dans le dos"] --> f(["La tour s'effondre et coupe la cour en deux"])
```

### Forge : Ildric Vane

[`MagmaRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/MagmaRaid.java), [`MagmaBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/MagmaBrain.java), [`AnvilBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/AnvilBrain.java)

```mermaid
flowchart LR
    a["3 soufflets"] --> b["Le chariot de glace"] --> c["L'enclume vivante"] --> d["Boss : armure brûlante"]
    d --> e{"Refroidie ? (eau, givre, bassin)"}
    e -->|"non"| d
    e -->|"oui"| f["Brisée par l'acier ou la force : il est à nu"]
    f -->|"il la refait"| d
    f -->|"sous 65 %"| g["En plus, la lave monte : quatre îlots sûrs"]
    g -->|"sous 30 %"| h(["Sans armure, il boit la lave des bassins"])
```

### Forêt : Liriane Aube

[`RootRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/RootRaid.java), [`RootBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/RootBrain.java)

```mermaid
flowchart LR
    a["Les sources"] --> b["Défendre contre 3 vagues"] --> c["Les lanternes"] --> d["Boss : couper toutes ses racines"] --> e["Son cœur s'ouvre un moment"]
    e --> d
    e --> f(["Tout fleurit : ses fleurs soignent tout le monde"])
```

### Cathédrale : Sébille Morn

[`CantorRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/CantorRaid.java), [`CantorBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/CantorBrain.java)

```mermaid
flowchart LR
    a["3 vannes"] --> b["Les noyés"] --> c["5 cloches dans l'ordre"] --> d["Boss : couper sa note, sinon l'eau monte"] --> e(["Tout est noyé : briser les vitraux fait redescendre l'eau"])
```

### Îles célestes : le Léviathan et Corvin Hale

[`SkyRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/SkyRaid.java), [`LeviathanBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/LeviathanBrain.java), [`NestBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/NestBrain.java), [`RayBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/RayBrain.java)

```mermaid
flowchart LR
    a["Les girouettes"] --> b["2 ancres"] --> c["Le nid"] --> d["Boss : une île tombe toutes les 40 s"] --> e(["Sur son dos : briser 3 chaînes"])
```

### Nécropole : Hector Lys

[`KingRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/KingRaid.java), [`KingBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/KingBrain.java), [`DiggerBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/DiggerBrain.java)

```mermaid
flowchart LR
    a["6 feux"] --> b["Choisir une tombe sur trois"] --> c["Le fossoyeur"] --> d["Boss : garder les braseros allumés"] --> e(["Le pousser 3 fois vers la fosse"])
```

### Temple des sables : Nadir Sol

[`WardenRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/WardenRaid.java), [`WardenBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/WardenBrain.java), [`BeastBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/BeastBrain.java)

```mermaid
flowchart LR
    a["Les dalles"] --> b["3 miroirs"] --> c["La bête des sables"] --> d["Boss : crever ses yeux, se cacher derrière les piliers"] --> e(["Un seul œil : lui renvoyer son regard 3 fois"])
```

### Pont des titans : Brume Oster

[`TitanRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/TitanRaid.java), [`TitanBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/TitanBrain.java)

```mermaid
flowchart LR
    a["La traversée"] --> b["2 treuils"] --> c["Le geôlier"] --> d["Boss : clouer une main au sol"] --> e["3 sceaux"] --> f["Le pont penche"] --> g(["2 chaînes à casser presque ensemble"])
```

### Bibliothèque : Ephraïm Quill

[`ArchivistRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ArchivistRaid.java), [`ArchivistBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ArchivistBrain.java)

```mermaid
flowchart LR
    a["4 livres"] --> b["Les énigmes"] --> c["L'index"] --> d["Boss : recopie votre dernier sort 6 s plus tard"] --> e["Il emprunte vos sorts : rejoindre un pupitre les libère"] --> f(["Il relit les ultimes"])
```

### Champ de bataille : le Général des cendres

[`GeneralRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/GeneralRaid.java), [`GeneralBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/GeneralBrain.java)

```mermaid
flowchart LR
    a["3 fronts"] --> b["2 bannières"] --> c["2 lieutenants"] --> d["Boss : ses porte-bannières"] --> e["Lui rendre 4 souvenirs"] --> f(["L'horizon noir : rester près de lui sans le frapper"])
```

Pour en écrire un nouveau : [recette](11-recettes.md#ajouter-un-raid).
