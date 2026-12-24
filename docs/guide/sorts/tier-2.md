# Sorts de tier 2 (avancé)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

14 lancements par bâton. Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Chute d'étoile](#starfall) · [Lance-tonnerre](#thunder-lance) · [Veilleurs](#watchers) · [Amas](#amass) · [Orbe abyssal](#abyss-orb) · [Égide](#ward) · [Mur levé](#raised-rampart) · [Mines de givre](#frost-mines) · [Moulin à runes](#rune-mill) · [Doubles d'encre](#ink-doubles) · [Pluie claire](#clear-rain) · [Deux-Portes](#twin-gates)

<a id="starfall"></a>

## Chute d'étoile

[`StarfallSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StarfallSpell.java) · mode **PRIMED** · mana 35, préparation 40 ticks, portée 48, recharge du bâton 5 s

On tient deux secondes pendant qu'un anneau se resserre dans le ciel, puis l'étoile tombe d'un coup.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Chaque tick : la cible suit le regard, l'anneau se resserre à 20 blocs de haut"]
    b{"Tenu 40 ticks ?"}
    c["Annulé"]
    d["onRelease : trait de lumière, onde au sol"]
    e["16 dégâts au centre, moins vers le bord (5 blocs), projection"]
    f["Cratère sans objets, débris visuels"]
    p --> a
    a --> b
    b -->|"lâché avant"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e --> f
    f --> z
```

<a id="thunder-lance"></a>

## Lance-tonnerre

[`ThunderLanceSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ThunderLanceSpell.java) · mode **CHARGE** · mana 20 à 40, charge 40 ticks (20 au moins), portée 64, recharge du bâton 8 s

Le lanceur s'élève, plante une lance d'éclair, puis la foudre remonte la ligne entre lui et la lance.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : montée de 20 blocs, lance au-dessus de la tête"]
    b["onRelease : la lance part, 2,5 blocs par tick"]
    c{"Bloc, créature ou 40 ticks ?"}
    d["Plantée : 6 dégâts"]
    e["3 à 7 éclairs, un toutes les 5 ticks, de la lance vers le lanceur"]
    f["Chacun : 5 dégâts à 2,5 blocs, faits par le sort et pas par l'éclair"]
    g["Descente en chute lente"]
    p --> a
    a -->|"relâché"| b
    a -->|"annulé"| g
    b --> c
    c -->|"non"| b
    c -->|"oui"| d
    d --> e
    e --> f
    f --> g
    g --> z
```

<a id="watchers"></a>

## Veilleurs

[`WatchersSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WatchersSpell.java) · mode **CHANNEL** · combo · mana 8, tenu 300 ticks au plus, portée 40, recharge du bâton 3 s

Deux yeux au-dessus du point visé écrasent la zone. Appui bref : un seul coup. Le sort paie lui-même chaque écrasement.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Les yeux s'ouvrent à 15 blocs de haut et suivent la visée"]
    b{"Relâché avant 6 ticks ?"}
    c["4 de mana en plus, un écrasement"]
    d{"30 ticks passés ?"}
    e{"10 de mana ?"}
    f["Écrasement : 12 dégâts, poussée vers le bas, sol enfoncé d'un bloc"]
    g["Relâché sans aucun écrasement : un écrasement"]
    p --> a
    a --> b
    b -->|"oui"| c
    c --> z
    b -->|"non"| d
    d -->|"oui"| e
    e -->|"oui"| f
    f --> d
    e -->|"non"| z
    d -->|"relâché"| g
    g --> z
```

<a id="amass"></a>

## Amas

[`AmassSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/AmassSpell.java) · mode **CHARGE** · mana 20 à 45, charge 60 ticks (10 au moins), portée 64, recharge du bâton 15 s

De jour et en regardant le ciel, les blocs tendres s'agglomèrent en boule, puis on la lance.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Il fait jour et on regarde à plus de 20 degrés vers le haut ?"}
    b["Annulé"]
    c["Tenu : 4 essais de blocs par tick, 150 au plus (edits.take)"]
    d["onRelease : la boule part vers la visée"]
    e{"Mur, créature, bord des tronçons ou 100 ticks ?"}
    f["impact : 6 dégâts + 1 par 10 blocs, à 3 blocs"]
    g["Les blocs retombent en tas"]
    p --> a
    a -->|"non"| b
    b --> z
    a -->|"oui"| c
    c -->|"relâché"| d
    d --> e
    e -->|"non"| d
    e -->|"oui"| f
    f --> g
    g --> z
```

<a id="abyss-orb"></a>

## Orbe abyssal

[`AbyssOrbSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/AbyssOrbSpell.java) · mode **STEER** · mana 15, puis 0,5 par tick, tenu 200 ticks au plus, portée 8, recharge du bâton 10 s

Un orbe suit le regard à 8 blocs, avale les blocs tendres et explose d'autant plus fort.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["L'orbe avance vers le regard, 0,6 bloc par tick"]
    b["Avale 12 blocs tendres par tick, 400 au plus"]
    c["Attire créatures et objets à 6 blocs"]
    d{"Toujours tenu ?"}
    e{"Annulé ?"}
    f["Explosion : rayon 2 à 10, dégâts 8 à 24 selon les blocs avalés"]
    p --> a
    a --> b
    b --> c
    c --> d
    d -->|"oui"| a
    d -->|"non"| e
    e -->|"oui"| z
    e -->|"non"| f
    f --> z
```

<a id="ward"></a>

## Égide

[`WardSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WardSpell.java) · mode **TAP** · mana 40, recharge du bâton 30 s

Une bulle autour du lanceur, gardée par la classe `Wards`. Le sort finit après l'ouverture : on peut en lancer d'autres depuis l'intérieur.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["Wards.raise : bulle de 60 s qui suit le lanceur"]
    b["20 ticks d'ouverture, puis fin du sort"]
    c["Ailleurs : chaque dégât et chaque bloc demande à Wards"]
    d{"Dans une bulle ?"}
    e["Refusé"]
    f["Normal"]
    p --> a
    a --> b
    b --> z
    a -.-> c
    c --> d
    d -->|"oui"| e
    d -->|"non"| f
```

<a id="raised-rampart"></a>

## Mur levé

[`RaisedRampartSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RaisedRampartSpell.java) · mode **SEQUENCE** · combo · mana 26, portée 10, recharge du bâton 11 s

Sept colonnes de barrières invisibles sous des modèles de pierre. Ce que le mur encaisse est compté par `Ramparts`.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Au moins 3 colonnes possibles, et la mana ?"}
    b["Message, annulé"]
    c["Les colonnes sortent, 2 ticks chacune (TempBlocks)"]
    d["STAND : le mur tient 240 ticks"]
    e{"Clic gauche ?"}
    f["WINDUP : 4 ticks, couloir de danger affiché"]
    g["PUSH : 12 blocs en 10 ticks, 14 dégâts, une fois par victime"]
    h["SINK : il s'enfonce ; les blocs d'avant reviennent"]
    p --> a
    a -->|"non"| b
    b --> z
    a -->|"oui"| c
    c --> d
    d --> e
    e -->|"oui"| f
    f --> g
    g --> h
    e -->|"temps écoulé ou brisé"| h
    h --> z
```

<a id="frost-mines"></a>

## Mines de givre

[`FrostMinesSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/FrostMinesSpell.java) · mode **CHARGE** · mana 20 à 38, charge 40 ticks (8 au moins), portée 24, recharge du bâton 10 s

Une mine toutes les 8 ticks de charge. Le champ vit ensuite seul, dans `FIELDS`.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : les emplacements s'allument au sol, 5 au plus"]
    b{"Au moins un emplacement valable ?"}
    c["Mana rendue, annulé"]
    d["Le plus vieux champ fond s'il y en a déjà deux"]
    e["Champ ajouté à FIELDS"]
    f["Les mines volent, roulent, s'arment au tick 15"]
    g{"Créature à 2 blocs, ou tir ?"}
    h["Carillon, 10 ticks, explosion : 10 dégâts et gel"]
    i["400 ticks ou lanceur parti : le champ fond"]
    p --> a
    a -->|"relâché"| b
    b -->|"non"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e --> z
    e -.-> f
    f --> g
    g -->|"oui"| h
    h -->|"mine suivante"| g
    g -->|"non"| i
```

<a id="rune-mill"></a>

## Moulin à runes

[`RuneMillSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RuneMillSpell.java) · mode **CHANNEL** · mana 10, puis 0,4 par tick, tenu 80 ticks au plus, portée 40, recharge du bâton 8 s

Six tubes qui montent en vitesse, puis trente traits de moins en moins précis.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Lanceur ralenti ; 20 ticks de montée en vitesse"]
    b{"Tenu, et moins de 30 traits ?"}
    c["Un trait toutes les 2 ticks : 0,8 dégât, brûlure au 8e trait reçu"]
    d["Relâché ou vide : les tubes ralentissent 14 ticks"]
    e{"Encore des traits en vol ?"}
    e2["Ils finissent leur vol"]
    p --> a
    a --> b
    b -->|"oui"| c
    c --> b
    b -->|"non"| d
    d --> e
    e -->|"oui"| e2
    e2 --> e
    e -->|"non"| z
```

<a id="ink-doubles"></a>

## Doubles d'encre

[`InkDoublesSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/InkDoublesSpell.java) · mode **SEQUENCE** · combo · mana 28, portée 24, recharge du bâton 12 s

Le lanceur disparaît, deux copies sortent des flaques et courent vers la cible.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Payé ; invisible 10 ticks, deux flaques"]
    b["Tick 10 : les deux doubles sortent"]
    c["think : courir vers la cible, frapper (5 dégâts, 2 fois chacun)"]
    d{"Clic gauche ?"}
    e["Échange de place avec le double visé, 2 fois au plus"]
    f["Double détruit : éclate et aveugle autour"]
    g{"170 ticks, ou plus aucun double ?"}
    p --> a
    a --> b
    b --> c
    c --> d
    d -->|"oui"| e
    e --> c
    d -->|"non"| g
    c -.-> f
    f --> g
    g -->|"non"| c
    g -->|"oui"| z
```

<a id="clear-rain"></a>

## Pluie claire

[`ClearRainSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ClearRainSpell.java) · mode **PRIMED** · combo · mana 34, préparation 30 ticks, portée 32, recharge du bâton 15 s

Un nuage qu'on place en tenant, puis huit secondes de pluie qui soigne les alliés et mouille les ennemis.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 30 ticks : le nuage suit la visée et grandit"]
    b["onRelease : la pluie commence, 160 ticks ; ajoutée à OPEN"]
    c["Chaque seconde : alliés soignés ; feu éteint ; ennemis mouillés"]
    d{"Un sort de vent dans le nuage ?"}
    e["Pluie écourtée de 60 ticks"]
    f{"Pluie finie ?"}
    g["Le nuage s'efface en 20 ticks"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c --> d
    d -->|"oui"| e
    d -->|"non"| f
    e --> f
    f -->|"non"| c
    f -->|"oui"| g
    g --> z
```

<a id="twin-gates"></a>

## Deux-Portes

[`TwinGatesSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/TwinGatesSpell.java) · mode **SEQUENCE** · combo · mana 30, portée 48, recharge du bâton 15 s

Deux portes reliées. Tout le monde peut passer, ennemis et projectiles compris.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a{"De la place devant, et la mana ?"}
    b["Message, annulé"]
    c["Première porte ouverte"]
    d{"Clic gauche sur une surface libre avant 100 ticks ?"}
    e["15 de mana rendus"]
    f["Seconde porte posée"]
    g["Entrer dans l'une fait sortir par l'autre ; élan gardé et tourné"]
    h{"200 ticks, ou 10 dégâts sur une porte ?"}
    p --> a
    a -->|"non"| b
    b --> z
    a -->|"oui"| c
    c --> d
    d -->|"non"| e
    e --> z
    d -->|"oui"| f
    f --> g
    g --> h
    h -->|"non"| g
    h -->|"oui"| z
```
