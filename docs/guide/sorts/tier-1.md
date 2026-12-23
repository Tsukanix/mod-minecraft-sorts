# Sorts de tier 1 (de base)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

Bâtons sans limite de lancements. Tous continuent en arrière-plan quand on change de sort (combo). Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Braise](#ember) · [Frimas](#rime) · [Bourrasque](#gust) · [Floraison](#bloom) · [Tir écarlate](#scarlet-shot) · [Apogée](#apogee) · [Piqué](#plunge) · [Rempart de mana](#mana-bulwark) · [Grappin runique](#runic-grapple) · [Éventail d'acier](#steel-fan) · [Fouet d'eau](#water-lash) · [Croissant de vent](#wind-crescent) · [Rune-piège](#snare-rune) · [Rémanence](#afterimage) · [Paume-miroir](#mirror-palm) · [Fil de vie](#life-thread)

<a id="ember"></a>

## Braise

[`EmberSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/EmberSpell.java) · mode **CHARGE** · combo · mana 8 à 25, charge 30 ticks (4 au moins), portée 48, recharge du bâton 0,75 s

Une boule de feu, plus grosse avec la charge, éclate à l'impact et enflamme ce qui est sec. Elle n'est pas une entité : le sort la déplace lui-même à chaque tick.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu : la boule grossit au bout du bâton"]
    b["onRelease : position, vitesse 1,6, charge gardée ; keepAlive"]
    c{"Tronçon suivant chargé ?"}
    d{"Bloc ou créature sur le trajet du tick ?"}
    e["Avance, gravité 0,01, traînée"]
    f{"Plus de 60 ticks de vol ?"}
    g["explode : dégâts, feu sur le sec"]
    p --> a
    a -->|"relâché"| b
    b --> c
    c -->|"non"| z
    c -->|"oui"| d
    d -->|"oui"| g
    g --> z
    d -->|"non"| e
    e --> f
    f -->|"non"| c
    f -->|"oui"| z
```

<a id="rime"></a>

## Frimas

[`RimeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RimeSpell.java) · mode **CHANNEL** · combo · mana 4, puis 0,5 par tick, tenu 120 ticks au plus, portée 7, recharge du bâton 1 s

Un cône de froid de 7 blocs, tant qu'on tient. Trois rythmes différents pour ne pas tout calculer à chaque tick.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Chaque tick : particules dans le cône"]
    b{"Un tick sur 2 ?"}
    c["Créatures du cône : Lenteur, gel qui monte, feu éteint ; 1,5 dégât par seconde"]
    d{"Un tick sur 4 ?"}
    e["Blocs du cône : eau en glace, lave figée, feu éteint, herbe en neige"]
    f{"Toujours tenu, mana suffisante, moins de 120 ticks ?"}
    p --> a
    a --> b
    b -->|"oui"| c
    b -->|"non"| d
    c --> d
    d -->|"oui"| e
    d -->|"non"| f
    e --> f
    f -->|"oui"| a
    f -->|"non"| z
```

<a id="gust"></a>

## Bourrasque

[`GustSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/GustSpell.java) · mode **CHARGE** · combo · mana 6 à 18, charge 25 ticks (2 au moins), portée 12, recharge du bâton 0,5 s

Un souffle en cône qui repousse les créatures, renvoie les projectiles et arrache les feuilles. Visé vers le sol, il lance le lanceur en l'air.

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

<a id="scarlet-shot"></a>

## Tir écarlate

[`ScarletShotSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ScarletShotSpell.java) · mode **TAP** · combo · mana 3, portée 48, recharge du bâton 0,15 s

Un éclat rouge à tête chercheuse par appui, en rafale de trois. L'éclat vit dans une liste à part (`BOLTS`) : le sort se termine tout de suite, sinon le moteur refuserait l'appui suivant.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Plus de 20 ticks depuis le dernier tir ?"}
    b["Nouvelle rafale"]
    c["fire : éclat ajouté à BOLTS"]
    d{"Troisième tir de la rafale ?"}
    e{"En partie au Colisée ?"}
    f["Pause de 20 ticks, anneau rouge qui se recharge ; keepAlive"]
    v["Tick serveur, hors du sort : l'éclat vire vers sa cible, touche (4,5) ou s'éteint"]
    p --> a
    a -->|"oui"| b
    a -->|"non"| c
    b --> c
    c --> d
    c -.-> v
    d -->|"non"| z
    d -->|"oui"| e
    e -->|"oui"| z
    e -->|"non"| f
    f --> z
```

<a id="apogee"></a>

## Apogée

[`ApogeeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ApogeeSpell.java) · mode **CHARGE** · combo · mana 25 à 40, charge 40 ticks (10 au moins), portée 40, recharge du bâton 10 s

Un soleil soulève le lanceur, puis le projette vers le point visé. Jamais de dégâts de chute.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["onPress : hauteur de départ notée"]
    b["Tenu : soleil au bout du bâton, montée jusqu'à 12 blocs"]
    c["onRelease : cible à 40 blocs au plus, cercle d'atterrissage ; keepAlive"]
    d["Vol vers la cible, 2 blocs par tick"]
    e{"Arrivé, au sol, ou 60 ticks ?"}
    f["impact : 15 dégâts et feu à 5 blocs, projection"]
    g{"Tombé dans l'eau ?"}
    h["Nuage de vapeur : cécité 3 s"]
    i["Cratère de 3 blocs"]
    j["Annulé en l'air : chute lente"]
    p --> a
    a --> b
    b -->|"relâché"| c
    b -->|"annulé"| j
    j --> z
    c --> d
    d --> e
    e -->|"non"| d
    e -->|"oui"| f
    f --> g
    g -->|"oui"| h
    g -->|"non"| i
    h --> i
    i --> z
```

<a id="plunge"></a>

## Piqué

[`PlungeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/PlungeSpell.java) · mode **CHARGE** · combo · mana 30 à 45, charge 60 ticks (30 au moins), portée 96, recharge du bâton 15 s

Le lanceur puise dans l'herbe, monte jusqu'à 40 blocs, puis plonge sur le point visé.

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

<a id="mana-bulwark"></a>

## Rempart de mana

[`ManaBulwarkSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ManaBulwarkSpell.java) · mode **CHANNEL** · combo · mana 2, puis 0,4 par tick, tenu 600 ticks au plus, recharge du bâton 0,5 s

Une carapace tant qu'on tient. Le sort ne fait que marquer le lanceur comme protégé ; c'est `LivingEntityMixin` qui appelle `absorb` au moment du coup.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Chaque tick : ACTIVE note le temps de jeu ; coque dessinée"]
    h["Un coup arrive (LivingEntityMixin)"]
    i{"Rempart noté dans les 2 derniers ticks ?"}
    j["20 % des dégâts passent"]
    k{"Mortel, et 20 de mana ?"}
    l["Il reste un demi-cœur, 20 de mana en moins"]
    m["Dégâts normaux"]
    n{"Toujours tenu ?"}
    p --> a
    a --> n
    n -->|"oui"| a
    n -->|"non"| z
    h --> i
    i -->|"non"| m
    i -->|"oui"| j
    j --> k
    k -->|"oui"| l
```

<a id="runic-grapple"></a>

## Grappin runique

[`RunicGrappleSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/RunicGrappleSpell.java) · mode **CHANNEL** · combo · mana 8, puis 0,2 par tick, tenu 40 ticks au plus, portée 28, recharge du bâton 2,5 s

Un crochet part tout droit, s'ancre et tire le lanceur. Le regard courbe la trajectoire, comme un balancier.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a["Le crochet file, 4 blocs par tick, 7 ticks au plus"]
    b{"Ancré dans un bloc ou une créature ?"}
    c["Raté : le crochet revient en 5 ticks"]
    d["Traction : +0,12 par tick, 1,4 au plus, courbée par le regard"]
    e{"Chaîne coupée par un coup d'acier ?"}
    f["Clic gauche : bond de fin"]
    g["Pas de dégâts de chute pendant 30 ticks"]
    p --> a
    a --> b
    b -->|"en vol"| a
    b -->|"non"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e -->|"oui"| z
    e -->|"non"| d
    d -->|"clic gauche"| f
    d -->|"relâché"| g
    f --> g
    g --> z
```

<a id="steel-fan"></a>

## Éventail d'acier

[`SteelFanSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SteelFanSpell.java) · mode **TAP** · combo · mana 9, portée 18, recharge du bâton 1,2 s

Sept lames ouvertes en éventail partent ensemble, écartées de 7 degrés. Elles ne portent toutes que de près.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["Ticks 0 à 2 : l'éventail s'ouvre dans la main"]
    b["Tick 3 : les sept lames partent"]
    c{"Pour chaque lame : touche une créature ?"}
    d["2 dégâts, la lame reste plantée"]
    e["Continue 12 ticks, ou s'arrête dans un mur"]
    f{"Tick 22 ?"}
    p --> a
    a --> b
    b --> c
    c -->|"oui"| d
    c -->|"non"| e
    d --> f
    e --> f
    f -->|"non"| c
    f -->|"oui"| z
```

<a id="water-lash"></a>

## Fouet d'eau

[`WaterLashSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WaterLashSpell.java) · mode **TAP** · combo · mana 5, portée 8, recharge du bâton 0,6 s

Deux coups de fouet dans un arc de 110 degrés : l'aller mouille, le retour ramène vers soi.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["Le ruban d'eau se déplie"]
    b["Tick 4, aller : 5 dégâts, cible mouillée, feu des alliés éteint"]
    c["Tick 9, retour : 5 dégâts, cible tirée vers le lanceur"]
    d["Tick 12 : le ruban disparaît"]
    p --> a
    a --> b
    b --> c
    c --> d
    d --> z
```

<a id="wind-crescent"></a>

## Croissant de vent

[`WindCrescentSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WindCrescentSpell.java) · mode **CHARGE** · combo · mana 7 à 16, charge 24 ticks (4 au moins), portée 22, recharge du bâton 1,2 s

Une lame d'air qui va, s'arrête, puis revient et frappe une seconde fois.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["CHARGE : la lame grandit (4 à 24 ticks)"]
    b["OUT : 1,2 bloc par tick, traverse les créatures (5 dégâts)"]
    c{"Bout de portée ou mur ?"}
    d["HANG : tourne sur place 4 ticks ; victimes oubliées"]
    e["BACK : revient vers le lanceur, frappe de nouveau"]
    f{"Rattrapée ?"}
    g["4 de mana rendus"]
    h["Dispersée par un mur ou après 60 ticks"]
    p --> a
    a -->|"relâché"| b
    b --> c
    c -->|"non"| b
    c -->|"oui"| d
    d --> e
    e --> f
    f -->|"oui"| g
    f -->|"non"| h
    g --> z
    h --> z
```

<a id="snare-rune"></a>

## Rune-piège

[`SnareRuneSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SnareRuneSpell.java) · mode **TAP** · combo · mana 14, portée 12, recharge du bâton 5 s

La rune vit seule, dans la liste `RUNES` : le lancement est déjà fini. Deux runes par lanceur.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Un sol visé à portée ?"}
    b["Mana rendue, message, annulé"]
    c["La plus vieille rune s'efface s'il y en a déjà deux"]
    d["Rune ajoutée à RUNES"]
    e["20 ticks pour s'armer, puis presque invisible"]
    f{"Créature hostile dedans, ou projectile ?"}
    g["Déclic, 6 ticks"]
    h["Le sol se referme : 6 dégâts, clouée, marquée"]
    i["600 ticks, ou lanceur mort ou parti : effacée"]
    p --> a
    a -->|"non"| b
    b --> z
    a -->|"oui"| c
    c --> d
    d --> z
    d -.-> e
    e --> f
    f -->|"oui"| g
    g --> h
    f -->|"non"| i
```

<a id="afterimage"></a>

## Rémanence

[`AfterimageSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/AfterimageSpell.java) · mode **TAP** · combo · mana 10, portée 9, recharge du bâton 2 s

Une ruée droite dont le chemin est mesuré d'avance, avec la boîte du joueur. Intouchable pendant la ruée seulement.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["measure : longueur libre dans le sens des touches"]
    b{"Au moins 0,6 bloc, et libre de bouger ?"}
    c["Mana rendue, annulé"]
    d["Defense.untouchable, 5 ticks"]
    e["Ticks 1 à 4 : vitesse renvoyée à chaque tick"]
    f{"Le client a-t-il fait tout le chemin ?"}
    g["Petites poussées de rattrapage, jusqu'au tick 11"]
    h["Arrêt ; trois silhouettes, monstres trompés 20 ticks"]
    i["Tick 24 : fin ; les monstres reprennent leur cible"]
    p --> a
    a --> b
    b -->|"non"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e --> f
    f -->|"non"| g
    g --> f
    f -->|"oui"| h
    h --> i
    i --> z
```

<a id="mirror-palm"></a>

## Paume-miroir

[`MirrorPalmSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/MirrorPalmSpell.java) · mode **TAP** · combo · mana 12, portée 3, recharge du bâton 3 s

Une courte fenêtre qui renvoie ce qui arrive de face. Les tirs de nos sorts ne sont pas des entités : `SpellContext.damage` demande à `catches` s'ils sont renvoyés.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["Ticks 2 à 10 : le miroir est ouvert"]
    b{"Quelque chose arrive de face, à moins de 3 blocs ?"}
    c["Projectile du jeu : retourné"]
    d["Tir d'un sort : coup arrêté, une étoile rapporte les mêmes dégâts"]
    e["Corps à corps : il blesse, mais l'attaquant est repoussé"]
    f{"Réussi au moins une fois ?"}
    g["Recharge ramenée à 20 ticks"]
    h["Raté : lanceur ralenti jusqu'au tick 20"]
    p --> a
    a --> b
    b -->|"flèche"| c
    b -->|"sort"| d
    b -->|"mêlée"| e
    c --> f
    d --> f
    e --> f
    b -->|"rien"| f
    f -->|"oui"| g
    f -->|"non"| h
    g --> z
    h --> z
```

<a id="life-thread"></a>

## Fil de vie

[`LifeThreadSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/LifeThreadSpell.java) · mode **CHANNEL** · combo · mana 4, puis 0,25 par tick, tenu 160 ticks au plus, portée 14, recharge du bâton 2 s

Un fil attache un allié : il le soigne et prend un quart de ses dégâts. Le partage est appelé par `LivingEntityMixin`.

```mermaid
flowchart TD
    p(["Appui : payé, puis un coût par tick"])
    z(["Fin du sort : le moteur nettoie"])
    a{"Un allié près du viseur ?"}
    b["Seul : le fil tourne autour du lanceur, soin de moitié"]
    c["TIED : l'allié est lié au lanceur"]
    d{"Trop loin (16 blocs) ou caché 20 ticks ?"}
    e["Le fil casse"]
    f["Toutes les 10 ticks : soin ; au tick 20 : une marque retirée"]
    g["L'allié est blessé : 25 % pour le lanceur"]
    h{"Toujours tenu ?"}
    p --> a
    a -->|"non"| b
    a -->|"oui"| c
    b --> h
    c --> d
    c -.-> g
    d -->|"oui"| e
    e --> z
    d -->|"non"| f
    f --> h
    h -->|"oui"| d
    h -->|"non"| z
```
