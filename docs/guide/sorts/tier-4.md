# Sorts de tier 4 (ultime)

[← Guide](../README.md) · [Comment lire ces logigrammes](README.md)

3 lancements par bâton. La destruction massive : un seul lancement peut abattre un Warden. Presque tous sont donnés par les raids. Les dégâts sont les valeurs de base du code, avant `damageMultiplier` (2,5) ; le Colisée a ses propres chiffres (`ArenaDamage`).

[Soleil volé](#stolen-sun) · [Lune volée](#stolen-moon) · [Singularité](#singularity) · [Annihilation](#annihilation) · [Colosse spectral](#spectral-colossus) · [Foreuse titan](#titan-drill) · [But cosmique](#cosmic-goal) · [Cohorte de pierre](#stone-cohort) · [Colonne du zénith](#zenith-column) · [Orgue des tempêtes](#tempest-organ) · [Domaine du verdict](#sealed-court) · [Sceaux stellaires](#star-sigils) · [Arbre du monde](#world-tree)

<a id="stolen-sun"></a>

## Soleil volé

[`StolenSunSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StolenSunSpell.java) · mode **CHARGE** · combo · mana 100, charge 30 ticks (30 au moins), portée 160, recharge du bâton 20 s

On arrache le soleil, on le jette, et le monde change sur mille blocs. C'est le sort qui touche le plus de systèmes : voir aussi [la terre brûlée](../06-effets-et-monde.md#le-soleil-volé-du-serveur-au-client).

**Origine** : né d'un cauchemar : Nadir Sol, et le soleil qu'il avait trop regardé.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["GRABBING : face au soleil, à 25 degrés près, il grossit"]
    b{"Tenu 30 ticks face au soleil ?"}
    c["Mana rendue, message, annulé"]
    d["FLYING : 3 blocs par tick, un peu guidé, 100 ticks au plus"]
    e["impact : il fait nuit (ArenaLevel.sunFell)"]
    f["NukeBlast : flash et explosion dessinée par le client"]
    g["Wasteland.create : terre brûlée ; Crater.open : cratère de 68 blocs"]
    h["CRATER : l'onde avance ; elle blesse quand elle arrive, jusqu'à 136 blocs"]
    i["Dernier coup de la musique, puis fin"]
    p --> a
    a -->|"relâché"| b
    b -->|"non"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e --> f
    f --> g
    g --> h
    h --> i
    i --> z
```

<a id="stolen-moon"></a>

## Lune volée

[`StolenMoonSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StolenMoonSpell.java) · mode **CHARGE** · combo · mana 100, charge 30 ticks (30 au moins), portée 160, recharge du bâton 20 s

Le pendant du Soleil volé : la glace au lieu du cratère, et un pouvoir pour trois minutes.

**Origine** : né d'un souvenir : Hector Lys, et la lune de son premier deuil.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["GRABBING : la nuit tombe s'il fait jour ; face à la lune"]
    b{"Tenu 30 ticks face à la lune ?"}
    c["Mana rendue, message, annulé"]
    d["FLYING : la lune file vers la cible"]
    e["impact : onde de froid à 102 blocs, gel et lenteur"]
    f["IceSheet confiée à BulkEdits : surface en glace, du centre vers le bord"]
    g["Pas lunaire 3 minutes : touche Q, un pilier de glace"]
    h["FROST : le jour revient en 60 ticks"]
    i["onEnd : coupé avant ? le jour revient d'un coup"]
    p --> a
    a -->|"relâché"| b
    b -->|"non"| c
    c --> i
    b -->|"oui"| d
    d --> e
    e --> f
    f --> g
    g --> h
    h --> i
    i --> z
```

<a id="singularity"></a>

## Singularité

[`SingularitySpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SingularitySpell.java) · mode **CHANNEL** · mana 80, charge 20 ticks (10 au moins), portée 30, recharge du bâton 15 s

Le grand trou noir. Seul un cycle complet de 300 ticks produit l'onde finale.

**Origine** : né d'un souvenir : Ysaure Venn, et le vide laissé par tous les autres.

```mermaid
flowchart TD
    p(["Appui : payé, on vise en tenant"])
    z(["Fin du sort : le moteur nettoie"])
    a["Visée à 30 blocs, rien ne se passe encore"]
    b["onRelease : ouvert ; saut de recul du lanceur si c'est possible (escape)"]
    c["Le disque grandit, créatures à 52 blocs attirées puis en orbite (8 dégâts par coup)"]
    d["devourBlocks : 200 blocs par tick au plus, jusqu'à 32 blocs"]
    e{"100 ticks passés ?"}
    f["Le lanceur est aspiré aussi, sans dégât"]
    g{"300 ticks passés ?"}
    h{"Cycle complet, non coupé ?"}
    i["Se referme en silence"]
    j["Effondrement : orbites projetées, onde à 44 blocs, 80 dégâts au centre"]
    p --> a
    a -->|"relâché"| b
    a -->|"annulé"| z
    b --> c
    c --> d
    d --> e
    e -->|"oui"| f
    e -->|"non"| g
    f --> g
    g -->|"non"| c
    g -->|"oui"| h
    c -->|"coupé"| h
    h -->|"non"| i
    h -->|"oui"| j
    i --> z
    j --> z
```

<a id="annihilation"></a>

## Annihilation

[`AnnihilationSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/AnnihilationSpell.java) · mode **CHARGE** · mana 30 à 80, charge 60 ticks (10 au moins), portée 100, recharge du bâton 20 s

Deux sphères, une rouge et une bleue, fusionnent puis effacent tout sur cent blocs.

**Origine** : né d'un cauchemar : Ephraïm Quill, et la faute qu'il voudrait effacer, avec tout le reste.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["tickCharge : les deux sphères tournent et se rapprochent"]
    b{"Charge de 60 % ?"}
    c["Fusion : sphère mauve, qui grossit"]
    d{"Relâché avant la fusion ?"}
    e["tickRush : elles se rejoignent en 6 ticks"]
    f["launch : rayon 1,5 à 7, dégâts 50 à 200 selon la charge"]
    g["tickFlight : 2,5 blocs par tick, efface blocs et créatures sans s'arrêter"]
    h{"100 blocs parcourus ?"}
    p --> a
    a --> b
    b -->|"oui"| c
    b -->|"non"| d
    c -->|"relâché"| f
    d -->|"non"| a
    d -->|"oui"| e
    e --> f
    f --> g
    g --> h
    h -->|"non"| g
    h -->|"oui"| z
```

<a id="spectral-colossus"></a>

## Colosse spectral

[`SpectralColossusSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SpectralColossusSpell.java) · mode **TAP** · mana 60, portée 24, recharge du bâton 5 s

Trente secondes dans la poitrine d'un géant. Un sort « à contrôles » : le moteur lui envoie les clics et la touche Q.

**Origine** : né d'un rêve : Brume Oster, qui voulait être grande, une fois.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["keepAlive et useControls ; vol lent donné au lanceur"]
    b["Chaque tick : hauteur, pas du géant, pose des morceaux"]
    c{"Quelle entrée ? (après 22 ticks)"}
    d["Clic gauche : coup d'épée, 16 ticks, 11 blocs"]
    e["Clic droit tenu : garde, projectiles renvoyés"]
    f["Q : souffle de feu, 50 ticks, puis 30 ticks d'attente"]
    j["Saut : le géant bondit"]
    g{"600 ticks ?"}
    h["onEnd : vol, résistance et musique remis comme avant ; chute lente"]
    p --> a
    a --> b
    b --> c
    c --> d
    c --> e
    c --> f
    c --> j
    d --> g
    e --> g
    f --> g
    j --> g
    c -->|"rien"| g
    g -->|"non"| b
    g -->|"oui"| h
    h --> z
```

<a id="titan-drill"></a>

## Foreuse titan

[`TitanDrillSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/TitanDrillSpell.java) · mode **TAP** · mana 60, portée 30, recharge du bâton 8 s

Un robot lance une foreuse aussi large que le cratère du Soleil volé. La foreuse n'avance pas plus vite que le chantier de blocs.

**Origine** : né d'une idée : Ildric Vane, qui voulait percer le monde d'un seul trait droit.

```mermaid
flowchart TD
    p(["Appui : vérifié et payé"])
    z(["Fin du sort : le moteur nettoie"])
    a["BUILD : robot assemblé, le lanceur bondit en arrière"]
    b{"Place sûre pour le lanceur ?"}
    c["abortJump : mana rendue, annulé"]
    d["launch : tunnel confié à BulkEdits"]
    e["DRIVE : la foreuse avance avec le chantier et blesse ce qu'elle touche"]
    f{"Tunnel fini ?"}
    g{"Plus de 900 ticks ?"}
    h["POSE : le robot pose, puis disparaît"]
    i["onEnd : chantier arrêté s'il restait du travail ; chute protégée"]
    p --> a
    a --> b
    b -->|"non"| c
    c --> i
    b -->|"oui"| d
    d --> e
    e --> f
    f -->|"oui"| h
    f -->|"non"| g
    g -->|"non"| e
    g -->|"oui"| i
    h --> i
    i --> z
```

<a id="cosmic-goal"></a>

## But cosmique

[`CosmicGoalSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/CosmicGoalSpell.java) · mode **CHARGE** · combo · mana 60, charge 10 ticks (10 au moins), portée 120, recharge du bâton 8 s

Une voiture-fusée tape un ballon ; chaque mesure de la chanson agrandit la zone démolie. Tout est calé sur 8 ticks par temps.

**Origine** : né d'un rêve : Garance Rohl, et une fête que tous les mondes entendraient.

```mermaid
flowchart TD
    p(["Appui : on tient, la charge monte"])
    z(["Fin du sort : le moteur nettoie"])
    a["tickAim : repère au sol, trajectoire annoncée"]
    b["onRelease : la voiture saute (kick = 0)"]
    c["Tick 16 : elle touche le ballon"]
    d["tickBall : 20 à 45 ticks de vol, exactement sur la trajectoire"]
    e["But : explosion à 14 blocs, l'hymne commence"]
    f["tickShow : huit mesures de 32 ticks ; à chacune, une onde (9 dégâts) et un chantier plus large"]
    g["Final, puis 50 ticks"]
    h["onEnd : coupé avant ? chantier et chanson arrêtés"]
    p --> a
    a -->|"relâché"| b
    b --> c
    c --> d
    d --> e
    e --> f
    f --> g
    g --> h
    h --> z
```

<a id="stone-cohort"></a>

## Cohorte de pierre

[`StoneCohortSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StoneCohortSpell.java) · mode **PRIMED** · combo · mana 70, préparation 50 ticks, portée 28, recharge du bâton 28 s

Cinquante soldats, en cinq rangs de dix, marchent devant le lanceur puis chargent. Les boucliers arrêtent les tirs venus de face (`covers`).

**Origine** : né d'une idée : Odon Brack, et une armée qui ne dort jamais.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 50 ticks : quadrillage au sol"]
    b["onRelease : cinquante soldats (Summon, 40 PV) ; ajoutée à STANDING"]
    c["Tick 90 : ils marchent vers le regard"]
    d{"Clic gauche ?"}
    e["Halte, ou reprise de la marche"]
    f{"Q, ou 410 ticks ?"}
    g["Lances baissées 10 ticks, puis charge de 30 ticks : 8 dégâts par soldat, une fois chacun, 25 coups au plus par victime"]
    h["Tous brisés avant : fin de la musique"]
    i["Poussière, fin 34 ticks plus tard"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c --> d
    d -->|"oui"| e
    e --> f
    d -->|"non"| f
    f -->|"non"| c
    f -->|"oui"| g
    c -->|"aucun debout"| h
    g --> i
    h --> i
    i --> z
```

<a id="zenith-column"></a>

## Colonne du zénith

[`ZenithColumnSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/ZenithColumnSpell.java) · mode **PRIMED** · mana 80, préparation 60 ticks, portée 120, recharge du bâton 25 s

Une colonne de lumière suit le regard huit secondes. Sa chaleur porte jusqu'à 250 blocs à ciel ouvert, de moins en moins fort (40 au Colisée). Le lanceur est cloué, et peut être coupé jusqu'à la fin.

**Origine** : né d'un souvenir : Liriane Aube, et la lumière d'un autre monde, qu'elle n'a vue qu'une fois.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 60 ticks : étoile au zénith, quatre fils"]
    b["onRelease : point fixé, zone de danger affichée"]
    c["Tick 80 : land, la colonne touche le sol"]
    d["follow : elle suit le regard, 0,2 bloc par tick ; sol vitrifié"]
    e["Toutes les 20 ticks : 25 dégâts à 5 blocs ; plus loin, moins fort et seulement à découvert"]
    f{"Coupé par des coups ?"}
    g{"Tick 240 ?"}
    h["fade, fin au tick 280"]
    i["onEnd : lanceur libéré"]
    p --> a
    a -->|"préparé"| b
    b --> c
    c --> d
    d --> e
    e --> f
    f -->|"oui"| i
    f -->|"non"| g
    g -->|"non"| d
    g -->|"oui"| h
    h --> i
    i --> z
```

<a id="tempest-organ"></a>

## Orgue des tempêtes

[`TempestOrganSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/TempestOrganSpell.java) · mode **SEQUENCE** · mana 80, préparation 40 ticks, portée 48, recharge du bâton 28 s

Un sort de rythme : neuf notes, neuf éclairs. Cliquer juste agrandit le cercle ; neuf notes justes déchaînent l'orage.

**Origine** : né d'un souvenir : Sébille Morn, et la chanson de sa mère, jouée par la foudre.

```mermaid
flowchart TD
    p(["Appui : le sort paie lui-même"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 40 ticks : les tuyaux sortent, le lanceur s'élève"]
    b{"Lâché avant 30 ticks, ou coupé ?"}
    c["Rien n'est payé"]
    d["Tick 40 : payé ; neuf notes, une toutes les 12 ticks"]
    e["play : cercle au point regardé, éclair 16 ticks plus tard"]
    f{"Clic gauche à 3 ticks près ?"}
    g["Cercle de 5 blocs au lieu de 4"]
    h["strike : 22,25 dégâts, et 30 % jusqu'à 10 blocs"]
    i{"Neuf notes justes ?"}
    j["Accord final : repousse tout à 24 blocs ; l'orage frappe à 48 blocs les ennemis à découvert (20 dégâts, 40 cibles au plus)"]
    k["Le lanceur redescend, à découvert"]
    p --> a
    a --> b
    b -->|"oui"| c
    c --> z
    b -->|"non"| d
    d --> e
    e --> f
    f -->|"oui"| g
    f -->|"non"| h
    g --> h
    h -->|"note suivante"| d
    h -->|"dernière"| i
    i -->|"oui"| j
    i -->|"non"| k
    j --> k
    k --> z
```

<a id="sealed-court"></a>

## Domaine du verdict

[`SealedCourtSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/SealedCourtSpell.java) · mode **PRIMED** · combo · mana 90, préparation 50 ticks, recharge du bâton 30 s

Un domaine fermé avec une règle : chaque sort d'un adversaire suspend une lame au-dessus de lui.

**Origine** : né d'un cauchemar : Ephraïm Quill, et le procès qu'il se fait chaque nuit.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de la préparation"])
    z(["Fin du sort : le moteur nettoie"])
    a["Tenu 50 ticks : le cercle s'écrit, danger affiché"]
    b{"Le lanceur est encore dedans ?"}
    c["Annulé"]
    d["onRelease : murs, trois sceaux de 20 PV, règle affichée à tous"]
    e["Un adversaire lance un sort : noted, une lame de plus (4 au plus)"]
    f["Le lanceur n'a plus droit qu'aux tiers 1 et 2 (forbids)"]
    g{"Les trois sceaux brisés ?"}
    h["Ouvert, sans verdict"]
    i["Tick 310 : les lames tombent, une vague toutes les 3 ticks, 50 dégâts chacune"]
    p --> a
    a -->|"préparé"| b
    b -->|"non"| c
    c --> z
    b -->|"oui"| d
    d --> e
    e --> f
    f --> g
    g -->|"oui"| h
    h --> z
    g -->|"non"| e
    g -->|"temps écoulé"| i
    i --> z
```

<a id="star-sigils"></a>

## Sceaux stellaires

[`StarSigilsSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/StarSigilsSpell.java) · mode **CHARGE** · mana 18 par cercle, 90 au plus, charge 60 ticks (12 au moins), portée 200, recharge du bâton 6 s

Un cercle toutes les 12 ticks, puis vingt étoiles par cercle, qui cherchent leur cible. Sa musique suit : une note par cercle, puis la rafale.

**Origine** : né d'un souvenir : Corvin Hale, et les constellations de tous ses voyages.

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

<a id="world-tree"></a>

## Arbre du monde

[`WorldTreeSpell.java`](../../../src/main/java/com/tsukanix/arcanum/spell/impl/WorldTreeSpell.java) · mode **PRIMED** · mana 100, incantation 60 ticks, portée 48, recharge du bâton 60 s · combo

Un arbre de 200 blocs de haut pousse en dix secondes et reste pour toujours. Pendant 15 s, dans 100 blocs, il brûle les monstres, soigne et protège les joueurs, répare ce que des sorts ont cassé et fait grandir ce qui est planté.

- [`WorldTreeShape`](../../../src/main/java/com/tsukanix/arcanum/spell/WorldTreeShape.java) : le dessin, sans aucune classe du jeu. Même graine, même arbre.
- [`WorldTree`](../../../src/main/java/com/tsukanix/arcanum/spell/WorldTree.java) : les arbres plantés, gardés avec le monde ; la pousse et le retrait.
- [`BulkJournal`](../../../src/main/java/com/tsukanix/arcanum/spell/BulkJournal.java) : ce que les très grands sorts ont changé depuis cinq minutes.
- [`WorldTreeBlocks`](../../../src/main/java/com/tsukanix/arcanum/block/WorldTreeBlocks.java) : bois, sève, feuilles et fleur ; ils ne brûlent pas et ne laissent rien.

**Origine** : à raconter.

```mermaid
flowchart TD
    p(["Appui : payé seulement au bout de l'incantation"])
    z(["Fin du sort : le moteur nettoie, l'arbre reste"])
    a{"Relâché, 60 ticks tenus"}
    m{"Carte de combat (ArenaMaps.is) ?"}
    t["Petit arbre de 40 blocs, en blocs provisoires ; soin et protection réduits"]
    n{"Un arbre à moins de 100 blocs ?"}
    o{"Sol ferme, ciel ouvert, 60 blocs de haut ?"}
    x["Annulé, mana rendue"]
    g["WorldTree.plant : gardé avec le monde"]
    r["WorldTree.grow : une étape du dessin par tick, 200 étapes, seulement dans les places vides"]
    w["Onde de 2,5 blocs par tick, jusqu'à 100 blocs"]
    b["Joueurs : vie, mana, faim, effets négatifs retirés ; Wards.bless tant qu'ils restent"]
    c["Monstres : 10 brûlures de 20 (base), une par seconde"]
    d["Blocs : SpellWorldEdits.rewind et BulkJournal.repair ; feux éteints, givre fondu"]
    e["Cultures et pousses : poudre d'os tous les 40 ticks"]
    p --> a
    a --> m
    m -->|"oui"| t
    t --> w
    m -->|"non"| n
    n -->|"oui : le même arbre est complété"| r
    n -->|"non"| o
    o -->|"non"| x
    x --> z
    o -->|"oui"| g
    g --> r
    r --> w
    w --> b
    w --> c
    w --> d
    w --> e
    b --> z
    c --> z
    d --> z
    e --> z
```
