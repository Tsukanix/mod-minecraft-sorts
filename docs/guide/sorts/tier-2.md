# Sorts de tier 2 (avancé)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

14 lancements par bâton. Des zones moyennes et le soutien de groupe : aucun soutien au-dessus de ce tier, l'Égide les dépasse tous. Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Chute d'étoile](#starfall) · [Lance-tonnerre](#thunder-lance) · [Veilleurs](#watchers) · [Amas](#amass) · [Égide](#ward) · [Orbe abyssal](#abyss-orb) · [Mur levé](#raised-rampart) · [Mines de givre](#frost-mines) · [Moulin à runes](#rune-mill) · [Doubles d'encre](#ink-doubles) · [Pluie claire](#clear-rain) · [Deux-Portes](#twin-gates) · [Bourrasque](#gust) · [Floraison](#bloom) · [Piqué](#plunge) · [Route des vents](#wind-road) · [Cloche du serment](#oath-bell) · [Bosquet-cœur](#heartwood-grove) · [Essaim de cuivre](#copper-swarm) · [Chaînes du silence](#silence-chains) · [La piss à Mick](#golden-stream) · [Aube première](#first-dawn)

<a id="starfall"></a>

## Chute d'étoile

[`StarfallSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StarfallSpell.java) · mode **PRIMED** · mana 35, préparation 40 ticks, portée 48, recharge du bâton 5 s

On tient deux secondes pendant qu'un anneau se resserre dans le ciel, puis l'étoile tombe d'un coup.

**Origine** : né d'un souvenir : un village qui a vu tomber une étoile et l'a rappelée.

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

**Origine** : né d'une idée : des guetteurs de clocher, lassés de recevoir la foudre sans la rendre.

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

**Origine** : né d'un cauchemar : des enfants punis, sûrs qu'on les regardait.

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

**Origine** : né d'une idée : des carriers, qui trouvaient la montagne trop loin du chantier.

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

<a id="ward"></a>

## Égide

[`WardSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WardSpell.java) · mode **TAP** · mana 40, recharge du bâton 30 s

Une bulle autour du lanceur, gardée par la classe `Wards`. Le sort finit après l'ouverture : on peut en lancer d'autres depuis l'intérieur.

**Origine** : né d'un souvenir : tout un quartier serré sous le même toit, une nuit de crue.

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

<a id="abyss-orb"></a>

## Orbe abyssal

[`AbyssOrbSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/AbyssOrbSpell.java) · mode **STEER** · mana 15, puis 0,5 par tick, tenu 200 ticks au plus, portée 8, recharge du bâton 10 s

Un orbe suit le regard à 8 blocs, avale les blocs tendres et explose d'autant plus fort.

**Origine** : né d'un cauchemar : un puisatier qui a creusé trop bas.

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

<a id="raised-rampart"></a>

## Mur levé

[`RaisedRampartSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RaisedRampartSpell.java) · mode **SEQUENCE** · combo · mana 26, portée 10, recharge du bâton 11 s

Sept colonnes de barrières invisibles sous des modèles de pierre. Ce que le mur encaisse est compté par `Ramparts`.

**Origine** : né d'un souvenir : Odon Brack, et le premier mur qui a tenu ; les maçons l'ont appris de lui.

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

**Origine** : né d'un souvenir : des trappeurs, et un lac qui ne pardonnait pas.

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

**Origine** : né d'une idée : une meunière qui a gravé ses ailes pour chasser les corbeaux.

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

Le lanceur disparaît, deux copies sortent des flaques et courent vers la cible, puis vers les ennemis proches. Sans ennemi, elles se promènent comme des joueurs.

**Origine** : né d'un rêve : un copiste qui voulait finir plus tôt.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Payé ; invisible 10 ticks, deux flaques"]
    b["Tick 10 : les deux doubles sortent"]
    c["think : courir vers la cible, frapper (5 dégâts, 2 fois chacun), puis chercher la suivante à 12 blocs"]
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

Un nuage qu'on place en tenant, puis huit secondes de pluie qui soigne et purifie les alliés, mouille les ennemis et ronge les morts-vivants.

**Origine** : né d'un rêve : une vallée sèche, qui a rêvé la même nuit.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 30 ticks : le nuage suit la visée et grandit"]
    b["onRelease : la pluie commence, 160 ticks ; ajoutée à OPEN"]
    c["Chaque seconde : alliés soignés, toutes leurs marques retirées ; ennemis mouillés ; morts-vivants : 2 dégâts"]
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

**Origine** : né d'un rêve : deux amoureux, chacun d'un côté de la montagne.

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

<a id="gust"></a>

## Bourrasque

[`GustSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/GustSpell.java) · mode **CHARGE** · combo · mana 10 à 24, charge 25 ticks (2 au moins), portée 12, recharge du bâton 0,5 s

Un souffle en cône qui repousse les créatures, renvoie les projectiles et arrache les feuilles. Visé vers le sol, il lance le lanceur en l'air.

**Origine** : né d'un rêve : un enfant qui voulait que le vent l'écoute.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : le vent s'enroule autour du lanceur"]
    b["onRelease : portée 6 à 12, ouverture 10 à 30 degrés, force selon la charge"]
    c{"Regard à plus de 60 degrés vers le bas ?"}
    d["Lanceur projeté vers le haut, chute lente 60 ticks"]
    e["Créatures du cône : touch (ravive une brûlure), projetées très loin"]
    f["Projectiles renvoyés vers le regard, objets poussés"]
    g["Blocs du cône : plantes et torches arrachées, feu attisé"]
    p --> a
    a -->|"relâché"| b
    b --> c
    c -->|"oui"| d
    c -->|"non"| e
    d --> e
    e --> f
    f --> g
    g --> z
```

<a id="bloom"></a>

## Floraison

[`BloomSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/BloomSpell.java) · mode **CHANNEL** · combo · mana 2, puis 0,25 par tick, tenu 200 ticks au plus, portée 20, recharge du bâton 1 s

Une zone verte au point visé, qui grandit de 2 à 6 blocs en 3 secondes, soigne et fait repousser.

**Origine** : né d'un souvenir : des paysans, le premier printemps après la crue.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Point visé à portée ?"}
    b["Rayon de 2 à 6 selon le temps tenu ; pétales"]
    c{"Une fois par seconde ?"}
    d["Soin et Régénération pour les alliés, 1,5 dégât aux morts-vivants"]
    e["Terre en herbe, neige et feu retirés, pousse d'une plante"]
    f{"Toujours tenu ?"}
    p --> a
    a -->|"oui"| b
    a -->|"non"| f
    b --> c
    c -->|"oui"| d
    d --> e
    e --> f
    c -->|"non"| f
    f -->|"oui"| a
    f -->|"non"| z
```

<a id="plunge"></a>

## Piqué

[`PlungeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/PlungeSpell.java) · mode **CHARGE** · combo · mana 30 à 45, charge 60 ticks (30 au moins), portée 96, recharge du bâton 15 s

Le lanceur puise dans l'herbe, monte jusqu'à 40 blocs, puis plonge sur le point visé.

**Origine** : né d'un souvenir : des bergers des falaises, qui sautaient pour descendre plus vite.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : herbe changée en terre autour, montée vers +40 blocs"]
    b["onRelease : cible notée, cercle d'impact ; keepAlive"]
    c["Plongée, 2,5 blocs par tick"]
    d{"Près de la cible, au sol, ou 80 ticks ?"}
    e["impact : 21 dégâts à 6 blocs, projection, onde"]
    f["Cratère de 5 blocs, blocs de surface qui sautent"]
    g["Annulé en l'air : chute lente"]
    p --> a
    a -->|"relâché"| b
    a -->|"annulé"| g
    g --> z
    b --> c
    c --> d
    d -->|"non"| c
    d -->|"oui"| e
    e --> f
    f --> z
```

<a id="wind-road"></a>

## Route des vents

[`WindRoadSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WindRoadSpell.java) · mode **STEER** · combo · mana 25, puis 0,25 par tick, tenu 80 ticks au plus, portée 64, recharge du bâton 18 s

Une route qu'on dessine du regard, sur laquelle on glisse. Finie, elle reste douze secondes.

**Origine** : né d'un souvenir : Corvin Hale, et le chemin du retour ; les messagers ont appris à le tracer.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Chaque tick : la tête avance de 0,8 bloc et tourne de 6 degrés au plus"]
    b["Un morceau de route tous les 2 blocs, 32 au plus (corps Summon)"]
    c{"Toujours tenu ?"}
    d["ride : dans le sens de la route, 1,1 bloc par tick ; ennemi à contresens freiné"]
    e["Un morceau touché 12 dégâts se rompt"]
    f{"240 ticks depuis la fin du tracé ?"}
    g["Elle s'efface du début vers la fin, 40 ticks ; chute douce"]
    p --> a
    a --> b
    b --> c
    c -->|"oui"| a
    c -->|"non"| d
    d --> e
    e --> f
    f -->|"non"| d
    f -->|"oui"| g
    g --> z
```

<a id="oath-bell"></a>

## Cloche du serment

[`OathBellSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/OathBellSpell.java) · mode **PRIMED** · combo · mana 45, préparation 14 ticks, recharge du bâton 21 s

Une cloche qui retient tout ce qui vient du dehors, puis le rend en une onde.

**Origine** : né d'un souvenir : Odon Brack, et la cloche qu'on sonnait quand la porte tenait ; les veilleurs la sonnent encore.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 14 ticks : la cloche descend"]
    b["onRelease : ajoutée à BELLS, ennemis poussés dehors"]
    c["Un coup du dehors : OathBell.take (LivingEntityMixin)"]
    d["Compté dans la cloche, arrêté"]
    e{"Pleine (150, ou 40 au Colisée) ou 80 ticks ?"}
    f["rise : elle se lève"]
    g["Onde jusqu'à 12 blocs, 30 dégâts au plus selon ce qu'elle a reçu ; on peut la sauter"]
    b2["Elle attend"]
    p --> a
    a -->|"préparé"| b
    b --> e
    c --> d
    d --> e
    e -->|"non"| b2
    b2 --> e
    e -->|"oui"| f
    f --> g
    g --> z
```

<a id="heartwood-grove"></a>

## Bosquet-cœur

[`HeartwoodGroveSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/HeartwoodGroveSpell.java) · mode **PRIMED** · combo · mana 40, préparation 30 ticks, portée 16, recharge du bâton 25 s

Un arbre qui rend surtout de la mana : ses fruits sont bons pour tous. Il soigne aussi un peu le camp du lanceur.

**Origine** : né d'un rêve : Liriane Aube, et un arbre qui soigne pendant qu'elle dort ; les herboristes en ont gardé des boutures.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 30 ticks : la graine descend, la zone grandit"]
    b["onRelease : l'arbre pousse en 20 ticks (corps Summon, 40 PV)"]
    c["Chaque seconde : alliés à 8 blocs soignés de 1,5 (0,75 au Colisée)"]
    d["Toutes les 40 ticks : un fruit ; le premier qui passe prend 15 de mana"]
    e{"Arbre abattu, ou 240 ticks ?"}
    f["fell : il tombe en 40 ticks, plus de soin"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c --> d
    d --> e
    e -->|"non"| c
    e -->|"oui"| f
    f --> z
```

<a id="copper-swarm"></a>

## Essaim de cuivre

[`CopperSwarmSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/CopperSwarmSpell.java) · mode **SEQUENCE** · combo · mana 42, portée 36, recharge du bâton 18 s

Huit insectes qui servent chacun une fois : arrêter un tir, ou piquer une cible.

**Origine** : né d'une idée : Ildric Vane, qui voulait des apprentis infatigables ; les chaudronniers les ont refaits en plus petit.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Payé ; les huit éclosent en 16 ticks"]
    b["Ils tournent autour du lanceur"]
    c{"Un projectile arrive à 4 blocs ?"}
    d["Un insecte se jette dessus, tir arrêté"]
    e{"Clic gauche ou Q ?"}
    f["Deux (clic) ou tous (Q) partent piquer : 4 dégâts chacun"]
    g{"256 ticks, ou plus d'insecte ?"}
    h["Ceux qui restent tombent"]
    p --> a
    a --> b
    b --> c
    c -->|"oui"| d
    c -->|"non"| e
    d --> g
    e -->|"oui"| f
    e -->|"non"| g
    f --> g
    g -->|"non"| b
    g -->|"oui"| h
    h --> z
```

<a id="silence-chains"></a>

## Chaînes du silence

[`SilenceChainsSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SilenceChainsSpell.java) · mode **PRIMED** · combo · mana 45, préparation 24 ticks, portée 30, recharge du bâton 20 s

Six chaînes sur un cercle. Touché par trois, on est cloué et on ne peut plus lancer de sort.

**Origine** : né d'un cauchemar : Brume Oster, le jour où on l'a enchaînée ; les geôliers ont appris le geste, puis en ont eu honte.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : les sceaux suivent la cible jusqu'au tick 14, puis se figent"]
    b["onRelease (24 ticks) : une chaîne toutes les 2 ticks, 4 dégâts"]
    c{"Touché par au moins 3 chaînes ?"}
    d["Tick 12 : cloué, ajouté à SILENT, cadenas au-dessus"]
    e{"15 dégâts d'un allié ou un coup d'acier sur le cadenas ?"}
    f["Libre plus tôt"]
    g["Tick 62 : les chaînes éclatent, cible marquée"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c -->|"non"| z
    c -->|"oui"| d
    d --> e
    e -->|"oui"| f
    e -->|"non"| g
    f --> z
    g --> z
```

<a id="golden-stream"></a>

## La piss à Mick

[`GoldenStreamSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/GoldenStreamSpell.java) · mode **CHARGE** · combo · mana 10 à 30, charge 40 ticks (8 au moins), portée 50, recharge du bâton 10 s

Un jet continu en arc pendant trois secondes, qui creuse là où il insiste.

**Origine** : né d'une idée : un certain Mick, qu'aucun sage n'a jamais reconnu avoir formé.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : spirale jaune vers le bâton"]
    b["onRelease : 16 segments de jet, charge gardée"]
    c["Chaque tick : l'arc suit le regard, jusqu'à 50 blocs"]
    d["Ce qu'il touche est mouillé et repoussé (1,5 dégât, 2 fois par seconde) ; feu éteint"]
    e["Au bout : sphère de blocs effacée, rayon 1 à 3,5"]
    f{"60 ticks ?"}
    p --> a
    a -->|"relâché"| b
    b --> c
    c --> d
    d --> e
    e --> f
    f -->|"non"| c
    f -->|"oui"| z
```

<a id="first-dawn"></a>

## Aube première

[`FirstDawnSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/FirstDawnSpell.java) · mode **PRIMED** · mana 45, préparation 80 ticks, recharge du bâton 30 s

Quatre secondes de prière immobile, puis un grand bouclier (20 points, 6 au Colisée) pour tous les alliés à 24 blocs. Ne soigne pas et ne blesse personne.

**Origine** : né d'un rêve : Liriane Aube, et le matin d'après la maladie ; ceux qu'elle a guéris se le sont transmis.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["night : la nuit tombe, ligne claire derrière le lanceur"]
    b{"Lanceur à plus de 1,6 bloc de son point ?"}
    c["Annulé"]
    d["onRelease (80 ticks) : le soleil se lève"]
    e["Alliés : marques retirées, bouclier ; en raid, deux alliés relevés"]
    f["Dix battements, un par seconde : la lumière reste sur ceux qui ont encore leur bouclier"]
    g["Tick 280 : boucliers retirés, crépuscule"]
    h["Tick 340 : fin"]
    p --> a
    a --> b
    b -->|"oui"| c
    c --> z
    b -->|"préparé"| d
    d --> e
    e --> f
    f --> g
    g --> h
    h --> z
```
