# 03 Moteur de sorts

[← Guide](README.md) · précédent : [02 Démarrage et réglages](02-demarrage-et-reglages.md) · suivant : [04 Réseau et entrées](04-reseau-et-entrees.md)

C'est la partie à connaître pour écrire un sort. Le moteur ([`SpellCaster`](../../src/main/java/com/tsukanix/arcanum/spell/SpellCaster.java)) s'occupe de la mana, des touches et du nettoyage ; un sort n'écrit que ce qu'il a de particulier.

## Les pièces

```mermaid
classDiagram
    class Spell {
        id()
        mode() CastMode
        stats() SpellStats
        onPress(ctx)
        onTick(ctx)
        onRelease(ctx)
        onSecondary(ctx)
        onAbility(ctx)
        onEnd(ctx, raison)
    }
    class SpellContext {
        caster() level()
        damage(cible, base)
        canAffect(cible)
        edits() fx()
        state() setState(s)
        keepAlive() end() cancel()
    }
    class SpellStats {
        manaMin manaMax manaPerTick
        chargeTicks castTicks
        maxChannelTicks range
    }
    class SpellCaster {
        press() release()
        tickOne() finish()
    }
    SpellCaster --> SpellContext : un par lancement
    SpellCaster --> Spell : appelle
    Spell --> SpellStats
    SpellContext --> Spell
```

- [`Spell`](../../src/main/java/com/tsukanix/arcanum/spell/Spell.java) : **une seule instance** pour tout le serveur. Ne rangez jamais l'état d'un lancement dans un champ du sort : deux joueurs le partageraient.
- [`SpellContext`](../../src/main/java/com/tsukanix/arcanum/spell/SpellContext.java) : **un par lancement**. C'est là que va l'état, avec `ctx.setState(new State())` puis `State s = ctx.state()`.
- [`SpellStats`](../../src/main/java/com/tsukanix/arcanum/spell/SpellStats.java) : les chiffres du sort. Créez-les avec `tap`, `charge`, `channel` ou `primed`.

## Les six modes

| Mode | Quand la mana est payée | Quand l'effet part | Exemple |
|---|---|---|---|
| `TAP` | à l'appui | à l'appui | [`SteelFanSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/SteelFanSpell.java) |
| `CHARGE` | au relâchement, selon la charge | au relâchement | [`EmberSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/EmberSpell.java) |
| `CHANNEL` | à l'appui, puis à chaque tick | tant qu'on tient | [`RimeSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/RimeSpell.java) |
| `STEER` | comme `CHANNEL` | l'effet suit le regard | [`CycloneSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/CycloneSpell.java) |
| `PRIMED` | quand la préparation est finie | tout seul, après `castTicks` | voir les fiches du [tier 4](sorts/tier-4.md) |
| `SEQUENCE` | le sort décide (`ctx.spendMana`) | par phases, avec le clic gauche | [`RiftSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/RiftSpell.java) |

## La vie d'un lancement

```mermaid
stateDiagram-v2
    [*] --> Tenu : press accepté
    Tenu --> Tenu : onTick
    Tenu --> Relache : release, onRelease
    Tenu --> Fini : annulé, plus de mana, temps maximum
    Relache --> Seul : keepAlive
    Relache --> Fini : sinon
    Tenu --> Seul : changement de sort (combo)
    Seul --> Seul : onTick
    Seul --> Fini : ctx.end() ou temps maximum
    Fini --> [*] : onEnd, effets fermés
```

`onEnd` est **toujours** appelé, quelle que soit la raison : c'est le bon endroit pour rendre ce qu'on a pris (vitesse, blocs, créature tenue).

## Appuyer : `press`

```mermaid
flowchart TD
    a(["press(joueur, sort)"]) --> b{"Vivant, pas spectateur, combo permis, recharge finie ?"}
    b -->|"non"| no(["Refus"])
    b -->|"oui"| c{"Permis par le Colisée et par le raid ?"}
    c -->|"non"| no
    c -->|"oui"| d{"Sonné, réduit au silence, ou ciel du Colisée déjà pris ?"}
    d -->|"oui"| no
    d -->|"non"| e{"Ce sort tourne déjà en arrière-plan ?"}
    e -->|"oui, déjà relâché"| no
    e -->|"oui, canalisé qui continue seul"| f["Il sera terminé et repris en main"]
    f --> g
    e -->|"non"| g{"TAP, CHANNEL ou STEER ?"}
    g -->|"oui"| h{"Mana payée ?"}
    g -->|"non"| i{"Assez de mana pour le minimum ?"}
    h -->|"non"| m(["Message : pas assez de mana"])
    i -->|"non"| m
    h -->|"oui"| j["Le sort en cours passe en arrière-plan"]
    i -->|"oui"| j
    j --> k["Nouveau contexte, garde baissée, cercle de lancement"]
    k --> l["onPress"]
    l --> n{"TAP sans keepAlive, ou déjà fini ?"}
    n -->|"oui"| o(["finish"])
    n -->|"non"| p(["Actif : suite au tick"])
```

## Chaque tick : `tickOne`

```mermaid
flowchart TD
    a(["Début du tick"]) --> b{"Lanceur mort ?"}
    b -->|"oui"| died(["Fin : DIED"])
    b -->|"non"| c{"Changé de monde ou spectateur ?"}
    c -->|"oui"| canc(["Fin : CANCELLED"])
    c -->|"non"| d{"Plus de 6000 ticks ?"}
    d -->|"oui"| maxt(["Fin : MAX_TIME"])
    d -->|"non"| e{"Encore tenu ?"}
    e -->|"non"| t["Cercle mis à jour, puis onTick"]
    e -->|"oui"| f{"Bâton toujours en main ?"}
    f -->|"autre bâton, et sort à combo"| bg["Passe en arrière-plan"]
    f -->|"non"| rel["Relâché, annulé"]
    f -->|"oui"| g["heldTicks + 1"]
    g --> h{"Quel mode ?"}
    h -->|"CHANNEL, STEER"| i{"Temps maximum atteint ?"}
    i -->|"oui"| maxr["onRelease, puis MAX_TIME"]
    i -->|"non"| j{"Mana du tick payée ?"}
    j -->|"non"| nom(["Fin : NO_MANA"])
    j -->|"oui"| t
    h -->|"PRIMED prêt"| k["Paie la mana, onRelease"]
    k --> t
    h -->|"autre"| t
    bg --> t
    t --> z{"ctx.end() appelé ?"}
    z -->|"oui"| fin(["finish"])
    z -->|"non"| next(["Au tick suivant"])
```

Sous l'Heure lente d'un ennemi, `heldTicks` monte deux fois moins vite pour les modes `CHARGE` et `PRIMED`.

## Relâcher : `release`

```mermaid
flowchart TD
    a(["release(joueur, annuler)"]) --> b["held = false"]
    b --> c{"Annulé ?"}
    c -->|"oui"| x(["Fin : CANCELLED"])
    c -->|"non"| d{"Mode"}
    d -->|"CHARGE"| e{"Charge minimale atteinte et mana payée ?"}
    e -->|"non"| x
    e -->|"oui"| f["Lancé : onRelease"]
    d -->|"PRIMED trop tôt"| x
    d -->|"CHANNEL, STEER, SEQUENCE"| f
    f --> g{"keepAlive demandé ?"}
    g -->|"oui"| h(["Continue seul"])
    g -->|"non"| i(["Fin : RELEASED"])
```

## Finir : `finish`

```mermaid
flowchart LR
    a(["finish(raison)"]) --> b["Retiré de la liste des sorts actifs"]
    b --> c{"Jamais lancé, et remboursable ?"}
    c -->|"oui"| d["Lancement et recharge du bâton rendus"]
    c -->|"non"| e["Colisée prévenu s'il a été lancé"]
    d --> f["onEnd(ctx, raison)"]
    e --> f
    f --> g["Tous les effets du sort fermés"]
```

**Si un sort lève une exception**, le moteur l'attrape : l'erreur va dans le journal, le joueur voit un message, le sort est annulé et 40 ticks de recharge sont posés. Les autres joueurs ne remarquent rien.

## Les combos : changer de sort sans arrêter le premier

`Spell.combo()` dit si le sort peut continuer en arrière-plan.

```mermaid
flowchart TD
    a(["Le joueur choisit un autre sort"]) --> b{"Un sort est actif ?"}
    b -->|"non"| ok(["Rien à garder"])
    b -->|"oui"| c{"combo() vrai ?"}
    c -->|"non"| no(["Changement refusé"])
    c -->|"oui"| d{"Encore tenu ?"}
    d -->|"non"| bg(["Continue en arrière-plan"])
    d -->|"oui"| e{"CHANNEL, STEER ou TAP qui vit seul ?"}
    e -->|"oui"| bg
    e -->|"non"| no
```

## La mana

Source : [`Mana`](../../src/main/java/com/tsukanix/arcanum/mana/Mana.java). Les chiffres : 1 point toutes les 5 ticks (4 par seconde), 20 ticks sans regain après une dépense.

```mermaid
flowchart TD
    a(["Toutes les 5 ticks, pour chaque joueur"]) --> b["Maximum recalculé (100, ou selon l'aventure)"]
    b --> c{"Créatif ?"}
    c -->|"oui"| d(["Toujours pleine"])
    c -->|"non"| e{"Dépense récente, ou mort ?"}
    e -->|"oui"| f(["Rien"])
    e -->|"non"| g["+1, multiplié par l'armure et par le raid"]
    g --> h(["Synchronisée avec le client"])
```

## Les bâtons et leurs lancements

- Le **bâton maître** ([`StaffItem`](../../src/main/java/com/tsukanix/arcanum/item/StaffItem.java)) lance le sort choisi ([`Loadout`](../../src/main/java/com/tsukanix/arcanum/spell/Loadout.java)), sans limite. Il est réservé au créatif : aucune recette ne le donne.
- Le **bâton des souvenirs** ([`MemoryStaffItem`](../../src/main/java/com/tsukanix/arcanum/item/MemoryStaffItem.java)) est celui de la fin de l'aventure : même recette, même usage, mais seulement les sorts que le Bassin a appris à celui qui le tient.
- Un **bâton de sort** ([`SpellStaffItem`](../../src/main/java/com/tsukanix/arcanum/item/SpellStaffItem.java)) lance toujours le même, avec un nombre de lancements qui dépend du tier ([`StaffCharges`](../../src/main/java/com/tsukanix/arcanum/item/StaffCharges.java), [`SpellTiers`](../../src/main/java/com/tsukanix/arcanum/spell/SpellTiers.java)).

Quelle liste lit un bâton à plusieurs sorts ([`Loadout.held`](../../src/main/java/com/tsukanix/arcanum/spell/Loadout.java)) :

```mermaid
flowchart TD
    a(["Bâton en main"]) --> b{"Bâton des souvenirs ?"}
    b -->|"non"| c["Loadout.DATA : tous les sorts, ou ceux de la partie de Colisée"]
    b -->|"oui"| d["Loadout.MEMORY : les sorts du Bassin de ce joueur"]
    e["Memories.learn : un sort appris"] --> f["Memories.share"]
    g["Connexion, réapparition, changement de dimension"] --> f
    f --> d
    d --> h{"Liste vide ?"}
    h -->|"oui"| i(["Message : le Bassin est vide"])
    h -->|"non"| j(["Le sort choisi part"])
    c --> j
```

| Tier | Sorts | Lancements |
|---|---|---|
| 1 | 16 | illimités |
| 2 | 12 | 14 |
| 3 | 18 | 8 |
| 4 | 14 | 3 |

```mermaid
flowchart LR
    a(["Appui accepté"]) --> b{"Bâton de sort ?"}
    b -->|"non"| c(["Rien à compter"])
    b -->|"oui"| d["Un lancement en moins, recharge posée"]
    d --> e{"Le sort finit sans être parti ?"}
    e -->|"oui"| f(["Lancement et recharge rendus"])
    e -->|"non"| g{"Reste zéro ?"}
    g -->|"oui"| h(["Table de rechargement"])
    g -->|"non"| i(["Prêt après la recharge"])
```

« Rendu » ne vaut que pour les sorts dont `refundsUnused()` est vrai. La recharge visible est celle des objets de Minecraft ; le moteur a aussi sa propre recharge, coupée par défaut (`cooldownsEnabled`).

## Outils à la disposition d'un sort

| Besoin | Appel |
|---|---|
| Savoir si on a le droit de toucher | `ctx.canAffect(entité)` |
| Blesser | `ctx.damage(cible, base)` ou `ctx.blast(...)` pour une explosion |
| Toucher sans blesser | `ctx.touch(cible)` |
| Tenir une cible | [`Control`](../../src/main/java/com/tsukanix/arcanum/combat/Control.java)`.hold(cible, source)` à chaque tick |
| Viser | `ctx.aimHit(portée)` |
| Casser ou poser un bloc | `ctx.edits()` ([06](06-effets-et-monde.md#casser-ou-poser-un-bloc)) |
| Montrer | `ctx.fx()` et `ctx.color()` |
| Continuer après le relâchement | `ctx.keepAlive()`, puis `ctx.end()` |
