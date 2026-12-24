# 06 Effets et monde

[← Guide](README.md) · précédent : [05 Combat](05-combat.md) · suivant : [07 Raids](07-raids.md)

## Montrer quelque chose

```mermaid
flowchart TD
    a(["Je veux montrer..."]) --> b{"Quoi ?"}
    b -->|"poussière, étincelles, fumée"| c["level.sendParticles avec ArcanumParticles.of"]
    b -->|"cercle magique au sol ou devant soi"| d["ctx.fx().circle ou groundCircle"]
    b -->|"objet en trois dimensions"| e["ctx.fx().model, blade, beam, debris"]
    b -->|"éclair"| f["Lightning"]
    b -->|"tremblement, éclat, voile à l'écran"| g["ScreenFx"]
    b -->|"son"| h["level.playSound"]
    b -->|"musique"| i["SpellMusic"]
    b -->|"menace au sol"| j["Danger"]
```

## La vie d'un effet

Les modèles et les cercles sont des entités d'affichage de Minecraft, étiquetées `arcanum.fx`. [`FxScope`](../../src/main/java/com/tsukanix/arcanum/fx/FxScope.java) garantit qu'il n'en reste jamais.

```mermaid
flowchart TD
    a(["ctx.fx().model(...)"]) --> b{"Place libre ? 48 par sort (128 pour un gros), 400 en tout"}
    b -->|"non"| c(["null : rien n'est affiché, le sort continue"])
    b -->|"oui"| d["Entité créée et inscrite"]
    d --> e["moveTo, pose, color à chaque tick"]
    e --> f{"Le sort est fini ?"}
    f -->|"non"| e
    f -->|"oui"| g["close() : tout est retiré"]
    d -.->|"le serveur s'arrête d'un coup"| h["Au rechargement, l'entité orpheline est supprimée"]
```

> `model(...)` peut rendre `null` : testez-le toujours avant de vous en servir.

## Les musiques

[`SpellMusic`](../../src/main/java/com/tsukanix/arcanum/fx/SpellMusic.java) fait suivre les parties d'un morceau (montée, thème, fin) selon l'état du sort. Les raids et le Colisée ont la même idée dans [`RaidScore`](../../src/main/java/com/tsukanix/arcanum/raid/RaidScore.java).

```mermaid
stateDiagram-v2
    [*] --> Montee : le sort est préparé
    Montee --> Theme : le sort part
    Montee --> [*] : annulé, fondu
    Theme --> Theme : boucle
    Theme --> Final : impact ou fin
    Final --> [*]
```

Seuls les joueurs proches l'entendent, et `spellMusic=false` coupe tout. Les morceaux sont décrits dans [`MUSIQUES.md`](../MUSIQUES.md).

## Casser ou poser un bloc

Un sort ne touche **jamais** au monde directement : il passe par [`SpellWorldEdits`](../../src/main/java/com/tsukanix/arcanum/spell/SpellWorldEdits.java), qui respecte les règles du serveur.

```mermaid
flowchart TD
    a(["ctx.edits() : casser, poser, geler"]) --> b{"Réglage terrain activé ?"}
    b -->|"non"| no(["Refus"])
    b -->|"oui"| c{"Dans le monde, chargé, et le joueur peut construire ici ?"}
    c -->|"non"| no
    c -->|"oui"| d{"Protégé par une Égide ?"}
    d -->|"oui"| no
    d -->|"non"| q{"Déjà dans la file ?"}
    q -->|"oui"| no
    q -->|"non"| e{"Coffre ou bloc interdit ?"}
    e -->|"oui"| no
    e -->|"non"| f{"Trop dur ?"}
    f -->|"oui"| no
    f -->|"non"| g{"Refusé par un autre mod (terrain protégé) ?"}
    g -->|"oui"| no
    g -->|"non"| h{"Moins de 256 blocs ce tick pour ce joueur ?"}
    h -->|"oui"| i(["Bloc changé, noté au journal"])
    h -->|"non"| k["Mis dans la file"]
    k --> l["2000 blocs de file par tick, revérifiés"]
    l --> i
```

Le **journal** garde 5 minutes de changements. La Stase rembobine les 30 dernières secondes, l'Arbre du monde tout. Les très grands sorts passent par `BulkEdits` : ils notent leurs blocs dans `BulkJournal` (`new Writer(joueur).journal()`), que seul l'Arbre du monde relit.

## Quel outil pour quel travail

```mermaid
flowchart TD
    a(["Changer des blocs"]) --> b{"Combien ?"}
    b -->|"quelques centaines"| c{"Pour combien de temps ?"}
    c -->|"pour toujours"| d["SpellWorldEdits"]
    c -->|"quelques secondes"| e["TempBlocks"]
    c -->|"un mur qu'on peut casser"| f["Ramparts"]
    b -->|"des milliers"| g["BulkEdits : un Job, 15 ms par tick"]
```

| Classe | Ce qu'elle garantit |
|---|---|
| [`SpellBudget`](../../src/main/java/com/tsukanix/arcanum/spell/SpellBudget.java) | aucun joueur ne fige le serveur avec un sort |
| [`BulkEdits`](../../src/main/java/com/tsukanix/arcanum/spell/BulkEdits.java) | gros travaux étalés, écrits directement dans les tronçons |
| [`TempBlocks`](../../src/main/java/com/tsukanix/arcanum/spell/TempBlocks.java) | les blocs provisoires sont toujours remis, même après un redémarrage |
| [`Ramparts`](../../src/main/java/com/tsukanix/arcanum/spell/Ramparts.java) | murs avec des points de vie |
| [`Wards`](../../src/main/java/com/tsukanix/arcanum/spell/Wards.java) | bulle de l'Égide : 5 blocs de rayon, 60 s |
| [`EntityHold`](../../src/main/java/com/tsukanix/arcanum/spell/EntityHold.java) | une créature tenue est toujours relâchée |
| [`FallGuard`](../../src/main/java/com/tsukanix/arcanum/spell/FallGuard.java) | pas de dégâts de chute après un élan |
| [`NoDrops`](../../src/main/java/com/tsukanix/arcanum/spell/NoDrops.java) | rien ne tombe au sol pendant une grande destruction |

## Les invocations

```mermaid
flowchart LR
    a["Le sort appelle Summon"] --> b["Entité créée, jamais sauvegardée"]
    b --> c["Le sort la conduit à chaque tick"]
    c --> d{"Conduite depuis moins de 5 ticks ?"}
    d -->|"oui"| c
    d -->|"non"| e(["Elle disparaît toute seule"])
```

Une invocation ([`Summon`](../../src/main/java/com/tsukanix/arcanum/summon/Summon.java)) n'a donc pas d'intelligence à elle : c'est le sort qui la déplace. Si le sort s'arrête, elle s'efface.

## Le Soleil volé, du serveur au client

L'effet le plus lourd du mod, et le seul qui traverse autant de systèmes. Ses étapes côté sort sont dans la [fiche](sorts/tier-4.md#stolen-sun).

```mermaid
flowchart TD
    a(["Impact : StolenSunSpell"]) --> b["Dégâts et recul, au passage du front"]
    a --> c["Crater : cratère creusé derrière le front"]
    a --> d["Wasteland : terre brûlée, 50 blocs par seconde"]
    a --> e["BlastPayload : un seul paquet pour tout le nuage"]
    c --> f["BulkEdits, 15 ms par tick"]
    d --> f
    d --> g["Zone sauvegardée : les tronçons chargés plus tard brûlent aussi"]
    e --> h["BlastRenderer chez chaque client"]
    h --> i["Fil arcanum-smoke : calcule la fumée"]
    i --> j["MushroomCloud et ShockRing"]
    j --> k["SmokeBatch : tout dessiné d'un coup"]
```

Pourquoi c'est découpé ainsi : le serveur n'envoie que le point de départ, et chaque client dessine le nuage tout seul. Le réseau ne porte presque rien.
Fichiers : [`StolenSunSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/StolenSunSpell.java), [`Crater`](../../src/main/java/com/tsukanix/arcanum/spell/Crater.java), [`Wasteland`](../../src/main/java/com/tsukanix/arcanum/spell/Wasteland.java), [`BlastRenderer`](../../src/client/java/com/tsukanix/arcanum/client/fx/blast/BlastRenderer.java), [`MushroomCloud`](../../src/client/java/com/tsukanix/arcanum/client/fx/blast/MushroomCloud.java), [`ShockRing`](../../src/client/java/com/tsukanix/arcanum/client/fx/blast/ShockRing.java), [`SmokeBatch`](../../src/client/java/com/tsukanix/arcanum/client/fx/blast/SmokeBatch.java).
