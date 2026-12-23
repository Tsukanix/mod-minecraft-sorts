# Sorts de tier 3 (majeur)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

8 lancements par bâton. Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Dôme des lames](#blade-dome) · [Faille](#rift) · [Stase](#stasis) · [Cyclone](#cyclone) · [Gueule du vide](#void-maw) · [La piss à Mick](#golden-stream) · [Dragon-Tonnerre](#thunder-dragon) · [Sceaux stellaires](#star-sigils) · [Perce-soleil](#sunpiercer) · [Mascaret](#tidal-bore) · [Chaînes du silence](#silence-chains) · [Obus-faucon](#falcon-shell) · [Essaim de cuivre](#copper-swarm) · [Heure lente](#slow-hour) · [Parure d'orage](#storm-regalia) · [Route des vents](#wind-road) · [Cloche du serment](#oath-bell) · [Bosquet-cœur](#heartwood-grove)

<a id="blade-dome"></a>

## Dôme des lames

[`BladeDomeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/BladeDomeSpell.java) · mode **SEQUENCE** · mana 35 à 50, charge 20 ticks (20 au moins), portée 12, recharge du bâton 30 s

Un dôme de lames qui suit le lanceur huit secondes. Clic gauche pendant la charge : rythme rapide, plus cher.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : anneaux et lames s'élèvent avec la charge"]
    b["Clic gauche : rythme rapide (50 de mana au lieu de 35)"]
    c{"Tenu 1 s, et la mana ?"}
    d["Annulé"]
    e["160 ticks : le dôme suit le lanceur ; ennemis ralentis, sauts bloqués"]
    f{"6 ticks (rapide) ou 20 ticks (lent) passés ?"}
    g["Coupe : 3 dégâts à chaque ennemi à 12 blocs, plantes et bois tranchés"]
    h{"Temps écoulé ?"}
    i["onEnd : tous peuvent de nouveau sauter"]
    p --> a
    a --> b
    b -->|"relâché"| c
    a -->|"relâché"| c
    c -->|"non"| d
    d --> i
    c -->|"oui"| e
    e --> f
    f -->|"oui"| g
    f -->|"non"| h
    g --> h
    h -->|"non"| e
    h -->|"oui"| i
    i --> z
```

<a id="rift"></a>

## Faille

[`RiftSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RiftSpell.java) · mode **SEQUENCE** · combo · mana 40, portée 100, recharge du bâton 15 s

On dessine jusqu'à trois traits avec le regard, puis chaque trait devient une lame qui tranche le monde.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Lanceur immobile, ennemis à 24 blocs ralentis"]
    b["Clic gauche enfoncé : début du trait"]
    c["Clic gauche relâché : fin du trait (3 degrés au moins)"]
    d{"Encore de la place (3 traits) et clic droit tenu ?"}
    e["Relâché, ou 160 ticks : startSweep"]
    f["Pour chaque trait, une lame balaie le secteur : 21 dégâts, fente de 3 blocs sur 100 blocs"]
    g{"La lame a touché un bloc ?"}
    h["La coupe continue 200 blocs plus loin"]
    i["onEnd : Lenteur retirée"]
    p --> a
    a --> b
    b --> c
    c --> d
    d -->|"oui"| b
    d -->|"non"| e
    e --> f
    f --> g
    g -->|"oui"| h
    g -->|"non"| i
    h --> i
    i --> z
```

<a id="stasis"></a>

## Stase

[`StasisSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StasisSpell.java) · mode **SEQUENCE** · mana 30, portée 16, recharge du bâton 20 s

Deux sorts en un, selon la durée de l'appui : figer les créatures, ou rembobiner les blocs changés par les sorts.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Relâché avant 6 ticks ?"}
    b["Payer une fois : créatures à 16 blocs figées (EntityHold)"]
    c["Chaque tick : elles restent sur place, 120 ticks (moins au Colisée)"]
    d["onEnd : EntityHold.release, vitesse d'avant rendue"]
    e{"2 de mana pour ce tick ?"}
    f["SpellWorldEdits.rewind : 64 blocs du journal, à 32 blocs"]
    g{"Toujours tenu ?"}
    p --> a
    a -->|"oui"| b
    b --> c
    c --> d
    d --> z
    a -->|"non"| e
    e -->|"oui"| f
    f --> g
    g -->|"oui"| e
    g -->|"non"| z
    e -->|"non"| z
```

<a id="cyclone"></a>

## Cyclone

[`CycloneSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/CycloneSpell.java) · mode **STEER** · mana 12, puis 0,3 par tick, portée 24, recharge du bâton 8 s

Une tornade suit le regard, puis file seule huit secondes. Elle arrache la surface et emporte les créatures.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Posée au sol, au point visé"]
    b{"Toujours tenu ?"}
    c["Avance vers le regard, 0,35 bloc par tick"]
    d["Continue tout droit, 160 ticks"]
    e["Arrache des blocs tendres (80 en l'air au plus) et la végétation"]
    f{"Passe sur du feu ou de la lave ?"}
    g["Tornade de feu, 80 ticks"]
    h["tickCreatures : aspirées à 15 blocs, tenues, puis éjectées très loin"]
    i["Un éclair toutes les 30 ticks : 4 dégâts"]
    j["onEnd : blocs relâchés, prisonniers éjectés"]
    p --> a
    a --> b
    b -->|"oui"| c
    b -->|"non"| d
    c --> e
    d --> e
    e --> f
    f -->|"oui"| g
    f -->|"non"| h
    g --> h
    h --> i
    i --> b
    d -->|"temps écoulé"| j
    j --> z
```

<a id="void-maw"></a>

## Gueule du vide

[`VoidMawSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/VoidMawSpell.java) · mode **CHANNEL** · mana 30, charge 20 ticks (10 au moins), portée 30, recharge du bâton 6 s

On vise en tenant, le trou s'ouvre au relâchement et capture tout autour, couche par couche.

```mermaid
flowchart TD
    p(["Appui : payé, on vise en tenant"])
    z(["Fin du sort : le moteur nettoie"])
    a["Visée : une sphère suit le regard à 30 blocs, rien ne se passe encore"]
    b{"Annulé pendant la visée ?"}
    c["onRelease : ouvert pour 140 ticks"]
    d["Force qui monte en 2 s : objets avalés, créatures en orbite"]
    e["2 dégâts par seconde aux créatures en orbite"]
    f["24 blocs par tick, du centre vers 7 blocs (edits.take)"]
    g{"140 ticks ?"}
    h["onEnd : créatures projetées très haut (6 dégâts)"]
    i["Blocs rendus en piles d'objets"]
    p --> a
    a --> b
    b -->|"oui"| z
    b -->|"relâché"| c
    c --> d
    d --> e
    e --> f
    f --> g
    g -->|"non"| d
    g -->|"oui"| h
    h --> i
    i --> z
```

<a id="golden-stream"></a>

## La piss à Mick

[`GoldenStreamSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/GoldenStreamSpell.java) · mode **CHARGE** · combo · mana 10 à 30, charge 40 ticks (8 au moins), portée 50, recharge du bâton 10 s

Un jet continu en arc pendant trois secondes, qui creuse là où il insiste.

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

<a id="thunder-dragon"></a>

## Dragon-Tonnerre

[`ThunderDragonSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ThunderDragonSpell.java) · mode **TAP** · mana 45, portée 60, recharge du bâton 5 s

Un éclair de 60 blocs, puis, au claquement du katana, tous les ennemis du trajet prennent le coup ensemble.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["dashEnd : fin du trajet, arrêtée avant un mur"]
    b["Téléporté ; libéré d'une tornade ou d'un trou noir pendant 60 ticks"]
    c["Créatures à 1,8 bloc du trajet marquées"]
    d["Dragon, silhouettes, brûlures au sol (100 ticks)"]
    e["Tick 10 : le katana rentre, dégâts à toutes les cibles, Lenteur"]
    f["Tick 24 : fin"]
    p --> a
    a --> b
    b --> c
    c --> d
    d --> e
    e --> f
    f --> z
```

<a id="star-sigils"></a>

## Sceaux stellaires

[`StarSigilsSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StarSigilsSpell.java) · mode **CHARGE** · mana 0 à 30, charge 60 ticks (12 au moins), portée 200, recharge du bâton 6 s

Un cercle toutes les 12 ticks, puis vingt étoiles par cercle, qui cherchent leur cible.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : un cercle de plus, 5 au plus"]
    b["onRelease : findTarget dans un cône de 30 degrés, à 200 blocs"]
    c["Étoiles réparties sur 70 ticks, tour à tour de chaque cercle"]
    d{"Pour chaque étoile : la cible vit encore ?"}
    e["Une autre cible est cherchée, sinon tout droit"]
    f["Vol 3,5 blocs par tick, 5 dégâts au contact"]
    g{"Encore des étoiles ?"}
    p --> a
    a -->|"relâché"| b
    b --> c
    c --> d
    d -->|"non"| e
    d -->|"oui"| f
    e --> f
    f --> g
    g -->|"oui"| d
    g -->|"non"| z
```

<a id="sunpiercer"></a>

## Perce-soleil

[`SunpiercerSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SunpiercerSpell.java) · mode **SEQUENCE** · mana 40, portée 200, recharge du bâton 12 s

Une lunette et trois balles. Payé au premier tir : relâcher sans tirer ne coûte rien.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["La lunette s'ouvre (ScopePayload)"]
    b{"Clic droit toujours tenu ?"}
    c{"Clic gauche, et 8 ticks depuis le dernier tir ?"}
    d["fire : rayon de 200 blocs, 16 dégâts à chaque créature, tunnel de 2 × 2"]
    e{"Troisième balle ?"}
    f{"Au moins un tir ?"}
    g["Annulé : mana et lancement gardés"]
    h["onEnd : lunette fermée"]
    p --> a
    a --> b
    b -->|"oui"| c
    c -->|"non"| b
    c -->|"oui"| d
    d --> e
    e -->|"non"| b
    e -->|"oui"| h
    b -->|"non"| f
    f -->|"non"| g
    f -->|"oui"| h
    g --> h
    h --> z
```

<a id="tidal-bore"></a>

## Mascaret

[`TidalBoreSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/TidalBoreSpell.java) · mode **CHARGE** · mana 30 à 52, charge 40 ticks (12 au moins), portée 45, recharge du bâton 16 s

Une vague faite de neuf pans indépendants : chacun suit son sol et se brise seul.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : au moins 12 ticks de charge"]
    b["onRelease : neuf pans, largeur et force selon la charge ; couloir de danger"]
    c["6 ticks : la vague se dresse"]
    d["roll : 0,8 bloc par tick, sur 45 blocs"]
    e{"Pour chaque pan : obstacle, Égide ou vide ?"}
    f["Ce pan se brise"]
    g["Créatures touchées : mouillées, portées 30 ticks, 7 dégâts 3 fois au plus"]
    h{"Bout de la course ?"}
    i["spread : l'eau s'étale, créatures lâchées"]
    p --> a
    a -->|"relâché"| b
    b --> c
    c --> d
    d --> e
    e -->|"oui"| f
    e -->|"non"| g
    f --> h
    g --> h
    h -->|"non"| d
    h -->|"oui"| i
    i --> z
```

<a id="silence-chains"></a>

## Chaînes du silence

[`SilenceChainsSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SilenceChainsSpell.java) · mode **PRIMED** · combo · mana 45, préparation 24 ticks, portée 30, recharge du bâton 20 s

Six chaînes sur un cercle. Touché par trois, on est cloué et on ne peut plus lancer de sort.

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

<a id="falcon-shell"></a>

## Obus-faucon

[`FalconShellSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/FalconShellSpell.java) · mode **STEER** · mana 40, puis 0,3 par tick, tenu 120 ticks au plus, portée 110, recharge du bâton 13 s

Un obus qu'on dirige du regard. Clic gauche : il pique et ne tourne plus.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["10 ticks sur l'épaule, lanceur ralenti"]
    b["launch : l'obus part (son corps est un Summon de 6 PV)"]
    c{"Tenu, et pas en piqué ?"}
    d["Tourne vers le regard, 4 degrés par tick"]
    e["Garde son cap"]
    f{"Touché 6 dégâts ?"}
    g["Abattu, sans explosion"]
    h{"Contact ou 130 ticks ?"}
    i["Explosion à 6 blocs, 26 dégâts au centre"]
    p --> a
    a --> b
    b --> c
    c -->|"oui"| d
    c -->|"non"| e
    d --> f
    e --> f
    f -->|"oui"| g
    g --> z
    f -->|"non"| h
    h -->|"non"| c
    h -->|"oui"| i
    i --> z
```

<a id="copper-swarm"></a>

## Essaim de cuivre

[`CopperSwarmSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/CopperSwarmSpell.java) · mode **SEQUENCE** · combo · mana 42, portée 36, recharge du bâton 18 s

Huit insectes qui servent chacun une fois : arrêter un tir, ou piquer une cible.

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

<a id="slow-hour"></a>

## Heure lente

[`SlowHourSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SlowHourSpell.java) · mode **PRIMED** · combo · mana 48, préparation 20 ticks, recharge du bâton 22 s

Une sphère fixe de 12 blocs où tout le camp adverse va au ralenti.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 20 ticks : le cadran grandit, l'aiguille fait un tour"]
    b["onRelease : ajoutée à OPEN, 120 ticks"]
    c["Ennemis plus lents, projectiles au quart, charges deux fois plus longues"]
    d["Personne ne se blesse en tombant"]
    e{"120 ticks ?"}
    f["release : vitesses rendues, cadran effacé en 10 ticks"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c --> d
    d --> e
    e -->|"non"| c
    e -->|"oui"| f
    f --> z
```

<a id="storm-regalia"></a>

## Parure d'orage

[`StormRegaliaSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StormRegaliaSpell.java) · mode **SEQUENCE** · combo · mana 50, portée 14, recharge du bâton 24 s

Pendant dix secondes, cinq bonds au choix, chacun suivi d'un coup à l'arrivée.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Payé ; 12 ticks pour s'habiller"]
    b["Porté : dégâts reçus à 80 %, pas de dégâts de chute"]
    c{"Clic gauche, 12 ticks après le bond d'avant ?"}
    d["Bond vers le point visé en 6 ticks"]
    e["land : 6 dégâts à 3,5 blocs"]
    f{"5 bonds ou 200 ticks ?"}
    g["20 ticks de fatigue : lanceur ralenti"]
    p --> a
    a --> b
    b --> c
    c -->|"oui"| d
    d --> e
    e --> f
    c -->|"non"| f
    f -->|"non"| b
    f -->|"oui"| g
    g --> z
```

<a id="wind-road"></a>

## Route des vents

[`WindRoadSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WindRoadSpell.java) · mode **STEER** · combo · mana 35, puis 0,25 par tick, tenu 80 ticks au plus, portée 64, recharge du bâton 18 s

Une route qu'on dessine du regard, sur laquelle on glisse. Finie, elle reste douze secondes.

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

[`OathBellSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/OathBellSpell.java) · mode **PRIMED** · combo · mana 46, préparation 14 ticks, recharge du bâton 21 s

Une cloche qui retient tout ce qui vient du dehors, puis le rend en une onde.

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

[`HeartwoodGroveSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/HeartwoodGroveSpell.java) · mode **PRIMED** · combo · mana 50, préparation 30 ticks, portée 16, recharge du bâton 25 s

Un arbre qui soigne le camp du lanceur et fait mûrir des fruits de mana, bons pour tous.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 30 ticks : la graine descend, la zone grandit"]
    b["onRelease : l'arbre pousse en 20 ticks (corps Summon, 40 PV)"]
    c["Chaque seconde : alliés à 8 blocs soignés"]
    d["Toutes les 48 ticks : un fruit ; le premier qui passe prend 15 de mana"]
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
