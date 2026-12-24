# Sorts de tier 3 (majeur)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

8 lancements par bâton. De grandes zones ou de gros dégâts, venus des sages. Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Faille](#rift) · [Perce-soleil](#sunpiercer) · [Stase](#stasis) · [Heure lente](#slow-hour) · [Cyclone](#cyclone) · [Gueule du vide](#void-maw) · [Dragon-Tonnerre](#thunder-dragon) · [Mascaret](#tidal-bore) · [Obus-faucon](#falcon-shell) · [Dôme des lames](#blade-dome) · [Baleine céleste](#sky-whale)

<a id="rift"></a>

## Faille

[`RiftSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RiftSpell.java) · mode **SEQUENCE** · combo · mana 40, portée 100, recharge du bâton 15 s

On dessine jusqu'à trois traits avec le regard, puis chaque trait devient une lame qui tranche le monde.

**Origine** : né d'un souvenir : Ephraïm Quill, et le trait de plume qui a séparé deux mondes.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Lanceur immobile, ennemis à 24 blocs ralentis"]
    b["Clic gauche enfoncé : début du trait"]
    c["Clic gauche relâché : fin du trait (3 degrés au moins)"]
    d{"Encore de la place (3 traits) et clic droit tenu ?"}
    e["Relâché, ou 160 ticks : startSweep"]
    f["Pour chaque trait, une lame balaie le secteur : 21 dégâts, fente de 3 blocs sur 100 blocs ; un mur levé adverse l'arrête"]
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

<a id="sunpiercer"></a>

## Perce-soleil

[`SunpiercerSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SunpiercerSpell.java) · mode **SEQUENCE** · mana 40, portée 200, recharge du bâton 12 s

Une lunette et trois balles. Payé au premier tir : relâcher sans tirer ne coûte rien.

**Origine** : né d'une idée : Nadir Sol, qui voulait voir le danger de si loin qu'il n'arrive jamais.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["La lunette s'ouvre (ScopePayload)"]
    b{"Clic droit toujours tenu ?"}
    c{"Clic gauche, et 8 ticks depuis le dernier tir ?"}
    d["fire : rayon de 200 blocs, 16 dégâts à chaque créature, tunnel de 2 × 2 ; un mur levé adverse l'arrête"]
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

<a id="stasis"></a>

## Stase

[`StasisSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StasisSpell.java) · mode **SEQUENCE** · mana 30, portée 16, recharge du bâton 20 s

Deux sorts en un, selon la durée de l'appui : figer les créatures, ou rembobiner les blocs changés par les sorts.

**Origine** : né d'un rêve : Hector Lys, qui voulait garder une minute de plus ceux qui s'en vont.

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

<a id="slow-hour"></a>

## Heure lente

[`SlowHourSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SlowHourSpell.java) · mode **PRIMED** · combo · mana 48, préparation 20 ticks, recharge du bâton 22 s

Une sphère fixe de 48 blocs où tout le camp adverse ralentit jusqu'à l'arrêt complet.

**Origine** : né d'un rêve : Nadir Sol, qui voulait que demain prenne son temps.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 20 ticks : le cadran grandit, l'aiguille fait un tour"]
    b["onRelease : ajoutée à OPEN, 120 ticks"]
    c["Ennemis ralentis de 40 %, puis arrêtés au bout de 80 ticks (un boss est seulement ralenti) ; ni saut ni ruée ; projectiles au quart, charges deux fois plus longues"]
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

<a id="cyclone"></a>

## Cyclone

[`CycloneSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/CycloneSpell.java) · mode **STEER** · mana 12, puis 0,3 par tick, portée 24, recharge du bâton 8 s

Une tornade suit le regard, puis file seule huit secondes. Elle arrache la surface et emporte les créatures.

**Origine** : né d'un souvenir : Sébille Morn, et la première tempête qu'elle n'a pas su calmer.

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
    h["tickCreatures : aspirées à 15 blocs, tenues (3 dégâts par coup), puis éjectées très loin"]
    i["Un éclair toutes les 30 ticks : 12 dégâts"]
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

**Origine** : né d'un cauchemar : Brume Oster, et le vide sous le pont.

```mermaid
flowchart TD
    p(["Appui : payé, on vise en tenant"])
    z(["Fin du sort : le moteur nettoie"])
    a["Visée : une sphère suit le regard à 30 blocs, rien ne se passe encore"]
    b{"Annulé pendant la visée ?"}
    c["onRelease : ouvert pour 140 ticks"]
    d["Force qui monte en 2 s : objets avalés, créatures en orbite"]
    e["4,5 dégâts par seconde aux créatures en orbite"]
    f["24 blocs par tick, du centre vers 7 blocs (edits.take)"]
    g{"140 ticks ?"}
    h["onEnd : créatures projetées très haut (13 dégâts)"]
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

<a id="thunder-dragon"></a>

## Dragon-Tonnerre

[`ThunderDragonSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ThunderDragonSpell.java) · mode **TAP** · mana 45, portée 60, recharge du bâton 5 s

Un éclair de 60 blocs, puis, au claquement du katana, tous les ennemis du trajet prennent le coup ensemble.

**Origine** : né d'un rêve : Corvin Hale, qui voulait une monture assez rapide pour semer l'orage.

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

<a id="tidal-bore"></a>

## Mascaret

[`TidalBoreSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/TidalBoreSpell.java) · mode **CHARGE** · mana 30 à 52, charge 40 ticks (12 au moins), portée 45, recharge du bâton 16 s

Une vague faite de neuf pans indépendants : chacun suit son sol et se brise seul.

**Origine** : né d'un souvenir : Sébille Morn, et l'eau entrant dans la nef.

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
    g["Créatures touchées : mouillées, portées 30 ticks, 14 dégâts 3 fois au plus"]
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

<a id="falcon-shell"></a>

## Obus-faucon

[`FalconShellSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/FalconShellSpell.java) · mode **STEER** · mana 40, puis 0,3 par tick, tenu 120 ticks au plus, portée 110, recharge du bâton 13 s

Un obus qu'on dirige du regard. Clic gauche : il pique et ne tourne plus.

**Origine** : né d'un rêve : Ildric Vane, et une pièce parfaite, au point de s'envoler.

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
    i["Explosion à 6 blocs, 48 dégâts au centre"]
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

<a id="blade-dome"></a>

## Dôme des lames

[`BladeDomeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/BladeDomeSpell.java) · mode **SEQUENCE** · mana 35 à 50, charge 20 ticks (20 au moins), portée 12, recharge du bâton 30 s

Un dôme de lames qui suit le lanceur huit secondes. Clic gauche pendant la charge : rythme rapide, plus cher.

**Origine** : né d'un cauchemar : Garance Rohl, dans une arène où toutes les armes la visaient.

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
    g["Coupe : 6 dégâts à chaque ennemi à 12 blocs, plantes et bois tranchés"]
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

<a id="sky-whale"></a>

## Baleine céleste

[`SkyWhaleSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SkyWhaleSpell.java) · mode **STEER** · mana 60, préparation 60 ticks, tenu 230 ticks au plus, portée 80, recharge du bâton 30 s

Une baleine emporte le lanceur et ses alliés, puis plonge sur un cercle.

**Origine** : né d'un rêve : Corvin Hale, et une amie grande comme une île.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Assez de ciel libre ?"}
    b["Mana rendue, annulé"]
    c{"Appel tenu 60 ticks ?"}
    d["Moitié de la mana rendue"]
    e["rise : la baleine jaillit, les alliés montent"]
    f["fly : elle nage vers le regard, pluie dessous"]
    g{"Clic gauche (après 140 ticks) ou 260 ticks ?"}
    h["dive : cercle au sol, 30 ticks de plongeon"]
    i["impact : 60 dégâts à 14 blocs (moitié si elle a reçu 80 dégâts)"]
    j["Vague en anneau jusqu'à 20 blocs : 12 dégâts"]
    p --> a
    a -->|"non"| b
    b --> z
    a -->|"oui"| c
    c -->|"non"| d
    d --> z
    c -->|"oui"| e
    e --> f
    f --> g
    g -->|"non"| f
    g -->|"oui"| h
    h --> i
    i --> j
    j --> z
```
