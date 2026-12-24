# 02 Démarrage et réglages

[← Guide](README.md) · précédent : [01 Architecture](01-architecture.md) · suivant : [03 Moteur de sorts](03-moteur-de-sorts.md)

## Du lancement au premier sort

```mermaid
flowchart TD
    a(["Fabric charge le mod"]) --> b["fabric.mod.json donne les classes d'entrée"]
    b --> c["Mixins appliqués aux classes de Minecraft"]
    c --> d["Arcanum.onInitialize"]
    d --> e{"Un client ?"}
    e -->|"oui"| f["ArcanumClient.onInitializeClient"]
    e -->|"non, serveur dédié"| g["Rien de plus"]
    f --> h(["Menu du jeu"])
    g --> i(["Monde ouvert"])
    h --> i
    i --> j["Connexion : version vérifiée, mana et sorts choisis envoyés"]
```

## L'ordre dans `Arcanum.onInitialize`

L'ordre compte : un système ne peut pas se servir de ce qui n'est pas encore enregistré. Source : [`Arcanum`](../../src/main/java/com/tsukanix/arcanum/Arcanum.java).

```mermaid
flowchart TD
    a["1. Réglages : ArcanumConfig.load"] --> b["2. Bases : effets, mana, sorts choisis, liste des sorts"]
    b --> c["3. Garde-fous : SpellBudget, EntityHold, Fx, SpellMusic"]
    c --> d["4. Contenu : blocs, particules, objets"]
    d --> e["5. Moteur : SpellCaster, SpellControls, BulkEdits, TempBlocks, Ramparts"]
    e --> f["6. Sorts avec leurs propres événements : Rune-piège, Mines, Soleil volé..."]
    f --> g["7. Combat, commandes, réseau, armures"]
    g --> h["8. Modes : aventure, raids, Colisée"]
    h --> i["9. Monde : sanctuaires, sauvegarde douce, Royaume médiéval"]
```

Pourquoi cet ordre :

- les réglages passent en premier, parce que les dégâts en dépendent ;
- `Spells.init` passe avant `ModItems.init` : un bâton est créé pour chaque sort enregistré ;
- les modes de jeu passent à la fin, parce qu'ils se servent de tout le reste.

Côté client, [`ArcanumClient`](../../src/client/java/com/tsukanix/arcanum/client/ArcanumClient.java) branche les touches, les paquets reçus, les affichages et les rendus d'entités.

## Les réglages du serveur

`config/arcanum.properties`, lu par [`ArcanumConfig`](../../src/main/java/com/tsukanix/arcanum/ArcanumConfig.java) au démarrage. Il faut relancer le jeu après une modification.

```mermaid
flowchart TD
    a(["load()"]) --> b{"Le fichier existe ?"}
    b -->|"oui"| c["Lire les valeurs"]
    b -->|"non"| d["Partir de rien"]
    c --> e{"Il manque des clés ?"}
    d --> e
    e -->|"oui"| f["Ajouter les valeurs par défaut et réécrire le fichier"]
    e -->|"non"| g["damageMultiplier transmis à SpellDamage"]
    f --> g
    g --> h(["Prêt"])
    c -.->|"fichier illisible"| i["Avertissement dans le journal"]
    i --> g
```

| Clé | Défaut | Effet |
|---|---|---|
| `damageMultiplier` | 2,5 | multiplie les dégâts de base des sorts, hors Colisée |
| `terrain` | true | `false` : aucun sort ne modifie les blocs |
| `titanDrill.terrain`, `singularity.terrain`, `cosmicGoal.terrain`, `stolenMoon.terrain` | true | la même chose pour un seul sort |
| `stolenSun.wasteland` | true | terre brûlée autour du cratère du Soleil volé |
| `thunderDragon.damage` | 48 | dégâts de base |
| `spectralColossus.slashDamage`, `.breathDamage` | 20 et 6 | épée, souffle |
| `titanDrill.damage`, `cosmicGoal.damage` | 134 et 86 | dégâts de base |
| `stolenMoon.damage`, `.pillarDamage` | 40 et 24 | impact, pilier de la touche Q |
| `spellMusic` | true | `false` coupe toutes les musiques de sorts |
| `stolenSun.music`, `titanDrill.music`, `singularity.music`, `cosmicGoal.music` | true | une musique à la fois |
| `singularity.fx`, `titanDrill.fx` | 2 | densité des effets, de 1 à 3 |
| `singularity.escape` | true | saut de recul du lanceur |
| `fx.clearAim` | true | n'envoie pas au lanceur les particules qui lui cachent la vue |
| `city.pregenerate` | true | génère toute la métropole à la création du monde |

Les réglages **du joueur** (effets d'écran, qualité de la fumée, musique) sont à part, dans `config/arcanum-client.properties`.

## Les commandes

Toutes commencent par `/arcanum` et partent de [`ArcanumCommands`](../../src/main/java/com/tsukanix/arcanum/ArcanumCommands.java). Les groupes ont leur propre classe : [`PvpCommands`](../../src/main/java/com/tsukanix/arcanum/arena/PvpCommands.java), [`RaidCommands`](../../src/main/java/com/tsukanix/arcanum/raid/RaidCommands.java), [`Adventure`](../../src/main/java/com/tsukanix/arcanum/progress/Adventure.java), [`Training`](../../src/main/java/com/tsukanix/arcanum/arena/Training.java).
Les menus en jeu n'ont pas de logique à eux : un bouton exécute la commande qui correspond ([`ArcanumMenu`](../../src/main/java/com/tsukanix/arcanum/arena/ArcanumMenu.java)).
La liste complète est dans le [README](../../README.md#commandes).
