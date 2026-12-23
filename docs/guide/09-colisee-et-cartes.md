# 09 Colisée et cartes

[← Guide](README.md) · précédent : [08 Client](08-client.md) · suivant : [10 Progression et monde](10-progression-et-monde.md)

> Le paquet `arena` appartient à l'équipe J. Lisez-le librement, mais voyez avec elle avant de le changer ([`COORDINATION.md`](../../COORDINATION.md)).

## Une partie

```mermaid
stateDiagram-v2
    [*] --> Preparation : pvp start
    Preparation --> Loge : carte prête, affaires mises de côté
    Loge --> Combat : 30 s pour choisir ses sorts
    Combat --> Mort : vie à zéro
    Mort --> Combat : 3 s d'attente, 3 s de bouclier
    Mort --> Spectateur : plus de vies
    Combat --> Victoire : but atteint ou 15 minutes
    Victoire --> [*] : 10 s, puis tout est rendu
```

Les joueurs ont 60 points de vie et 11 bâtons (4, 3, 2 et 2 par tier). Leurs affaires sont copiées avant l'entrée et rendues à la sortie, même après un plantage. Source : [`ArenaMatch`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaMatch.java), [`ArenaKit`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaKit.java), [`ArenaRules`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaRules.java).

| Mode | Équipes | But proposé |
|---|---|---|
| `SOLO` | non | 10 éliminations |
| `DUEL` | non, deux joueurs | 5 éliminations |
| `TEAMS` | deux | 15 éliminations |
| `LAST` | deux | dernière équipe debout, 3 vies |
| `HILL` | deux | 100 points, un par seconde seul sur la colline |
| `FLAG` | deux | 3 drapeaux |

## Les dégâts au Colisée

Ils ne dépendent pas de `damageMultiplier`. [`ArenaDamage`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaDamage.java) donne pour chaque sort **la part de vie d'un lancement complet**, qui est aussi le plafond.

```mermaid
flowchart TD
    a(["Coup d'un sort"]) --> b["Part du coup : pourcentage du sort x base / total du sort"]
    b --> c{"Victime rivale et pas protégée ?"}
    c -->|"non"| no(["Rien"])
    c -->|"oui"| d{"Ce lancement a-t-il déjà pris tout son plafond sur elle ?"}
    d -->|"oui"| no
    d -->|"non"| e["Le coup, limité à ce qui reste"]
    e --> f["hurtServer, puis noté au compte du lancement"]
```

Un nouveau sort doit donc avoir sa ligne dans `ArenaDamage.TABLE`, sinon il n'enlève **rien** au Colisée.

## Préparer une carte

```mermaid
flowchart TD
    a(["ArenaMap.prepare"]) --> b["Remise à zéro : eau, chutes, vents"]
    b --> c["Plan calculé hors du fil du serveur"]
    c --> d["Tronçons demandés, 16 par tick"]
    d --> e{"Tous chargés ?"}
    e -->|"non"| d
    e -->|"oui"| f["Réparation : le monde est comparé au plan"]
    f --> g(["La partie ou le raid commence"])
```

## La réparation pendant la partie

```mermaid
flowchart LR
    a["Un sort casse des blocs"] --> b["Tronçon noté"]
    b --> c{"Plus rien depuis 15 s, ou 45 s en tout ?"}
    c -->|"non"| c2(["On attend"])
    c -->|"oui"| d["ArenaRepair : remet le plan, 6 ms par tick"]
```

## Une carte est une fonction

[`ArenaPlan`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaPlan.java) répond à une seule question : « quels blocs dans cette colonne ? ». La même position donne **toujours** la même réponse. C'est ce qui permet de générer la carte et de la réparer avec le même code.

```mermaid
flowchart TB
    p["ArenaPlan : column(x, z)"] --> g["ColosseumGenerator : construit la dimension"]
    p --> r["ArenaRepair : compare et remet"]
    p --> s["Points d'apparition, colline, drapeaux, loge"]
    c["ArenaCanvas : outils de dessin (murs, escaliers, liaisons)"] --> p
    m1["12 cartes : CitadelPlan, ForgePlan..."] --> c
```

Certaines cartes bougent : [`ArenaTide`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaTide.java) (eau ou lave qui monte, avec 6 s d'avertissement), [`ArenaFalls`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaFalls.java) (îles qui tombent), [`ArenaWinds`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaWinds.java) (courants d'air). [`ArenaRescue`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaRescue.java) agit plus tôt : pendant le dessin d'une carte, il cherche les endroits d'où l'on ne pourrait pas remonter à pied et y pose une échelle.

| Carte | Classe | Particularité |
|---|---|---|
| Colisée | [`ColosseumPlan`](../../src/main/java/com/tsukanix/arcanum/arena/ColosseumPlan.java) | gradins, piste |
| Entraînement | [`TrainingPlan`](../../src/main/java/com/tsukanix/arcanum/arena/TrainingPlan.java) | repères de distance |
| Citadelle | [`CitadelPlan`](../../src/main/java/com/tsukanix/arcanum/arena/CitadelPlan.java) | remparts, brèche, trébuchets |
| Forge | [`ForgePlan`](../../src/main/java/com/tsukanix/arcanum/arena/ForgePlan.java) | lave qui monte |
| Forêt | [`WorldTreesPlan`](../../src/main/java/com/tsukanix/arcanum/arena/WorldTreesPlan.java) | trois étages dans les arbres |
| Cathédrale | [`CathedralPlan`](../../src/main/java/com/tsukanix/arcanum/arena/CathedralPlan.java) | eau qui monte |
| Îles célestes | [`SkyIslesPlan`](../../src/main/java/com/tsukanix/arcanum/arena/SkyIslesPlan.java) | vents, chutes d'îles |
| Nécropole | [`NecropolisPlan`](../../src/main/java/com/tsukanix/arcanum/arena/NecropolisPlan.java) | trois niveaux, lac gelé |
| Temple des sables | [`SandTemplePlan`](../../src/main/java/com/tsukanix/arcanum/arena/SandTemplePlan.java) | galerie, tombeau |
| Pont des titans | [`BridgePlan`](../../src/main/java/com/tsukanix/arcanum/arena/BridgePlan.java) | six chemins au-dessus du vide |
| Bibliothèque | [`LibraryPlan`](../../src/main/java/com/tsukanix/arcanum/arena/LibraryPlan.java) | rayonnages, tours |
| Champ de bataille | [`BattlefieldPlan`](../../src/main/java/com/tsukanix/arcanum/arena/BattlefieldPlan.java) | tranchées, relief |

Chaque carte de raid existe aussi en `_raid` et `_raid_2` (course).

## La salle d'entraînement

`/arcanum training` ouvre la carte `training`. Les mannequins ([`TrainingDummy`](../../src/main/java/com/tsukanix/arcanum/arena/TrainingDummy.java)) suivent au choix les règles du monde, du PVP ou d'un raid, et [`Training`](../../src/main/java/com/tsukanix/arcanum/arena/Training.java) affiche les dégâts par seconde. C'est l'endroit le plus rapide pour vérifier un chiffre.
