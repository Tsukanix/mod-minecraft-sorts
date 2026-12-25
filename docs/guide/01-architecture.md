# 01 Architecture

[← Guide](README.md) · suivant : [02 Démarrage et réglages](02-demarrage-et-reglages.md)

## La règle d'or

Le client envoie **ce que le joueur fait** (« j'appuie », « je relâche »). Le serveur décide **de tout le reste** : mana, cible, dégâts, blocs.
Un client modifié ne peut donc pas s'inventer des dégâts. Même en solo, Minecraft fait tourner un serveur : la règle vaut toujours.

## Les trois parties du code

```mermaid
flowchart TB
    subgraph main["src/main : jeu et serveur"]
        eng["spell : le moteur"]
        impl["spell/impl : un fichier par sort"]
        rules["combat, mana, item, gear"]
        modes["raid, arena, progress, world"]
        show["fx, particle, summon"]
        net["network : les paquets"]
    end
    subgraph client["src/client : seulement chez le joueur"]
        input["input : touches"]
        hud["hud, combat, pvp, screen"]
        render["fx, particle, raid, summon, scope"]
    end
    subgraph gametest["src/gametest : jamais livré"]
        tests["tests automatiques et laboratoire"]
    end
    input -->|"ce que fait le joueur"| net
    net --> eng
    eng --> impl
    impl --> rules
    impl --> show
    modes --> eng
    modes --> rules
    net -->|"ce qu'il faut montrer"| hud
    show -->|"particules, entités, sons"| render
    tests --> eng
    tests --> modes
```

`src/main` ne doit **jamais** importer une classe de `src/client` : un serveur dédié n'a pas ces classes et planterait au démarrage. Loom sépare les deux dossiers, donc l'erreur se voit à la compilation.

## Un clic, du début à la fin

```mermaid
sequenceDiagram
    actor J as Joueur
    participant I as StaffInput (client)
    participant N as ArcanumNetwork (serveur)
    participant C as SpellCaster
    participant S as Le sort
    participant K as Combat
    participant V as Client de chacun
    J->>I: maintient le clic droit
    I->>N: CastInputPayload PRESS
    N->>N: bon bâton, lancements restants, recharge
    N->>C: press(joueur, sort)
    C->>C: vérifie et paie la mana
    C->>S: onPress(ctx)
    loop chaque tick (20 par seconde)
        C->>S: onTick(ctx)
        S->>V: effets
    end
    J->>I: relâche
    I->>N: CastInputPayload RELEASE
    N->>C: release
    C->>S: onRelease(ctx)
    S->>K: ctx.damage(cible, base)
    K->>V: impact, compteur, secousse
    C->>S: onEnd(ctx, raison)
```

Le détail de chaque étape est dans [03](03-moteur-de-sorts.md), [04](04-reseau-et-entrees.md) et [05](05-combat.md).

## Les paquets Java

Chaque dossier contient un `package-info.java` qui dit à quoi il sert, sauf `arena`, dont les fichiers appartiennent à l'autre équipe.

| Paquet | Rôle | Classe à lire en premier |
|---|---|---|
| racine | entrée, réglages, commandes | [`Arcanum`](../../src/main/java/com/tsukanix/arcanum/Arcanum.java) |
| `spell` | moteur des sorts et outils pour toucher au terrain | [`SpellCaster`](../../src/main/java/com/tsukanix/arcanum/spell/SpellCaster.java) |
| `spell.impl` | un fichier par sort | [`EmberSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/EmberSpell.java) |
| `combat` | coups, parade, garde, esquive, éléments | [`Combat`](../../src/main/java/com/tsukanix/arcanum/combat/Combat.java) |
| `mana`, `item`, `block`, `gear` | mana, bâtons, table de rechargement, armures | [`Mana`](../../src/main/java/com/tsukanix/arcanum/mana/Mana.java), [`StaffCharges`](../../src/main/java/com/tsukanix/arcanum/item/StaffCharges.java) |
| `network` | paquets entre client et serveur | [`ArcanumNetwork`](../../src/main/java/com/tsukanix/arcanum/network/ArcanumNetwork.java) |
| `fx`, `particle` | cercles, modèles, éclairs, musiques, particules | [`FxScope`](../../src/main/java/com/tsukanix/arcanum/fx/FxScope.java) |
| `summon` | créatures invoquées par les sorts | [`Summon`](../../src/main/java/com/tsukanix/arcanum/summon/Summon.java) |
| `raid`, `raid.boss` | déroulement des raids, boss | [`Raid`](../../src/main/java/com/tsukanix/arcanum/raid/Raid.java), [`RaidBrain`](../../src/main/java/com/tsukanix/arcanum/raid/RaidBrain.java) |
| `arena` | Colisée, modes PVP, cartes, entraînement | [`Colosseum`](../../src/main/java/com/tsukanix/arcanum/arena/Colosseum.java), [`ArenaPlan`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaPlan.java) |
| `quest` | journal et étapes de la quête principale | [`Quests`](../../src/main/java/com/tsukanix/arcanum/quest/Quests.java) |
| `city` | Hautaccord et les ruines : les poser, les protéger, nommer leurs lieux | [`Hautaccord`](../../src/main/java/com/tsukanix/arcanum/city/Hautaccord.java) |
| `ore` | minerais des mondes et leurs terrains | [`WorldOre`](../../src/main/java/com/tsukanix/arcanum/ore/WorldOre.java) |
| `infusion` | sort dans un objet, Bassin des souvenirs, bibliothèques | [`Infusion`](../../src/main/java/com/tsukanix/arcanum/infusion/Infusion.java) |
| `creature` | la crue et les monstres venus des mondes | [`WorldCreature`](../../src/main/java/com/tsukanix/arcanum/creature/WorldCreature.java) |
| `ruin` | épreuve et Garde-sort de chaque ruine | [`Ruins`](../../src/main/java/com/tsukanix/arcanum/ruin/Ruins.java) |
| `progress` | aventure, succès, reliques, livres, personnages | [`Adventure`](../../src/main/java/com/tsukanix/arcanum/progress/Adventure.java) |
| `world` | lieux de raid, sanctuaires, métropole, sauvegarde | [`RaidSites`](../../src/main/java/com/tsukanix/arcanum/world/RaidSites.java) |
| `effect`, `mixin` | effets d'état, crochets dans Minecraft | [`LivingEntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LivingEntityMixin.java) |

## Trois idées qui reviennent partout

1. **`init()`** : chaque système a une méthode statique `init()` qui branche ses événements Fabric. Rien ne se lance tout seul ; tout part de `Arcanum.onInitialize`.
2. **Le tick** : le serveur avance par pas de 1/20 de seconde. Un système qui dure compte des ticks, il n'attend jamais (`Thread.sleep` gèlerait le jeu).
3. **Le budget** : tout travail lourd (blocs, chemins, sauvegarde) a une limite par tick et continue au tick suivant.
