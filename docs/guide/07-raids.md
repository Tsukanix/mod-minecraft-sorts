# 07 Raids

[← Guide](README.md) · précédent : [06 Effets et monde](06-effets-et-monde.md) · suivant : [08 Client](08-client.md)

## De la commande à la récompense

```mermaid
flowchart TD
    a(["Sceau du lieu, menu N, ou /arcanum raid start"]) --> b{"Permis ? (lieu connu, pas déjà en raid ou en PVP)"}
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

## Un tick de raid

```mermaid
flowchart TD
    a(["Raid.tick"]) --> b{"Fini ?"}
    b -->|"oui"| z(["Rien"])
    b -->|"non"| c{"Encore des joueurs ?"}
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

Un boss ne perd pas plus de 4 % de sa vie par coup, ni 12 % par lancement : un ultime ne le termine pas d'un coup. Trois coups de force ou de foudre coupent une attaque interruptible.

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
    a["La porte"] --> b["La cour"] --> c["Saboter 2 trébuchets sur 4"] --> d["Boss dans sa tour : casser 3 roues"] --> e["Frapper le dos fragile"] --> f(["Effondrement"])
```

### Forge : Ildric Vane

[`MagmaRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/MagmaRaid.java), [`MagmaBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/MagmaBrain.java), [`AnvilBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/AnvilBrain.java)

```mermaid
flowchart LR
    a["3 soufflets"] --> b["Le chariot de glace"] --> c["L'enclume vivante"] --> d["Boss : armure brûlante"]
    d --> e{"Refroidie ? (eau, givre, bassin)"}
    e -->|"non"| d
    e -->|"oui"| f["Brisée par l'acier ou la force"] --> g["La lave monte"] --> h(["Il boit la lave : dernier assaut"])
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
    a["6 feux"] --> b["Le tombeau"] --> c["Le fossoyeur"] --> d["Boss : garder les braseros allumés"] --> e(["Le pousser 3 fois vers la fosse"])
```

### Temple des sables : Nadir Sol

[`WardenRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/WardenRaid.java), [`WardenBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/WardenBrain.java), [`BeastBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/BeastBrain.java)

```mermaid
flowchart LR
    a["Les dalles"] --> b["3 miroirs"] --> c["La bête des sables"] --> d["Boss : crever ses yeux, se cacher derrière les piliers"] --> e(["Le lui renvoyer 3 fois"])
```

### Pont des titans : Brume Oster

[`TitanRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/TitanRaid.java), [`TitanBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/TitanBrain.java)

```mermaid
flowchart LR
    a["La traversée"] --> b["2 treuils"] --> c["Le geôlier"] --> d["Boss : clouer ses mains"] --> e["3 sceaux"] --> f["Le pont penche"] --> g(["2 chaînes à casser presque ensemble"])
```

### Bibliothèque : Ephraïm Quill

[`ArchivistRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ArchivistRaid.java), [`ArchivistBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/ArchivistBrain.java)

```mermaid
flowchart LR
    a["4 livres"] --> b["Les énigmes"] --> c["L'index"] --> d["Boss : recopie votre dernier sort 6 s plus tard"] --> e["Il emprunte vos sorts : rapporter un livre les libère"] --> f(["Il relit les ultimes"])
```

### Champ de bataille : le Général des cendres

[`GeneralRaid`](../../src/main/java/com/tsukanix/arcanum/raid/boss/GeneralRaid.java), [`GeneralBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/GeneralBrain.java)

```mermaid
flowchart LR
    a["3 fronts"] --> b["2 bannières"] --> c["2 lieutenants"] --> d["Boss : ses porte-bannières"] --> e["Lui rendre 4 souvenirs"] --> f(["L'horizon noir : rester près de lui sans le frapper"])
```

Pour en écrire un nouveau : [recette](11-recettes.md#ajouter-un-raid).
