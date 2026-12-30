# 14 Armes, métiers et carte

[← Guide](README.md) · précédent : [13 Normes et glossaire](13-normes-et-glossaire.md)

Le contenu de la 1.0 : un arbre de compétences par arme et par métier, les armes nouvelles, la mana qui grandit, la carte et la barre du haut.
Le plan d'origine est dans [`futur/`](../futur/README.md). Tous les chiffres sont des constantes nommées en haut de chaque classe.

| Paquet | Rôle |
|---|---|
| [`skill`](../../src/main/java/com/tsukanix/arcanum/skill) | les 21 arbres, l'expérience, les points, la mana maximale |
| [`weapon`](../../src/main/java/com/tsukanix/arcanum/weapon) | les armes, les suites de coups, les attaques spéciales, les fusions, les sortilèges |
| [`job`](../../src/main/java/com/tsukanix/arcanum/job) | les six métiers, et la mémoire des blocs posés |
| [`map`](../../src/main/java/com/tsukanix/arcanum/map) | les repères et les quêtes suivies |
| [`lantern`](../../src/main/java/com/tsukanix/arcanum/lantern) | les lanternes portées, leur lumière et leur bienfait |

## Les touches

| Touche | Action | Classe client |
|---|---|---|
| **K** | arbres de compétences | `client/skill/SkillScreen` |
| **X** | attaque spéciale, ou pouvoir de l'outil ; accroupi : sortilège de l'arme, ou pouvoir « une fois par jour » | `client/weapon/WeaponInput` |
| attaque, bouclier levé | coup de bouclier | `client/weapon/WeaponInput` |
| attaque, baguette en main | trait gratuit | `client/weapon/WeaponInput` |
| **G** | sort infusé, comme avant ; au bon moment, dernier coup ou fusion | `client/input/StaffInput` |
| **M**, **J** | carte, journal des quêtes | `client/map/MapScreen` |
| **B** | lanterne : l'accrocher à la ceinture, la reprendre | `client/lantern/LanternClient` |
| **ALT gauche** | échanger les deux barres d'objets | `client/bar/BarClient` |

Le client n'envoie que l'intention (`ArmsInputPayload`, `SkillPayload`, `MapActionPayload`). Le serveur revérifie l'arme, la compétence, la mana et la recharge.

## Un arbre

```mermaid
flowchart BT
  c1["TRUNK1 : suite de coups"] --> c2["TRUNK2 : élément"] --> c3["TRUNK3 : attaque spéciale"]
  c3 --> l1["LEFT1"] --> l2["LEFT2"] --> l3["LEFT3"] --> l4["LEFT4"]
  c3 --> r1["RIGHT1"] --> r2["RIGHT2"] --> r3["RIGHT3"] --> r4["RIGHT4"]
  l2 -.-> m1["LEFT_MANA, facultatif"]
  r3 -.-> m2["RIGHT_MANA, facultatif"]
  l4 --> s["SUMMIT : le sortilège"]
  r4 --> s
```

- Dix niveaux, donc dix points pour quatorze places. Une seule branche finie suffit pour le sommet.
- `Skills` garde l'expérience et les choix par **nom**, jamais par rang : ajouter un arbre ou une place n'abîme pas une sauvegarde.
- Odilon rend tous les points sans toucher à l'expérience.
- Forgeron : trois places attendent la suite de l'histoire. `Tree.offers` les cache.

### Le menu et les icônes

Le menu reprend l'inventaire et l'écran des progrès de Minecraft, avec les images du jeu : un pack de ressources le change donc aussi.
L'arbre pousse de gauche à droite. Cadre doré : compétence apprise. Halo vert qui bat : un clic la prend. Icône éteinte : pas encore.

![L'arbre de l'épée](../images/menu-competences.png)

Chaque icône est une pile de couches, écrite dans [`skill_icons.json`](../../src/main/resources/assets/arcanum/skill_icons.json) et dessinée par
`client/skill/SkillIcons`. On change une icône sans toucher au Java.

| Couche | Exemple | Sens |
|---|---|---|
| un objet | `minecraft:bow` | l'objet du jeu ou du mod, dans toute la case |
| un geste | `*slash3` | un dessin de 16 x 16 : trois coupes, une charge, un cercle au sol |
| une pastille | `+shield` | un petit signe, en bas à droite s'il n'y a pas de coin |
| un coin | `+shield@tl`, `minecraft:arrow@tr` | `tl`, `tr`, `bl`, `br` ou `c` ; un objet y est plus petit |

Une pastille garde le même sens dans tous les arbres : bouclier = parer ou protéger, flèche verte en rond = la suite repart, losange violet = sort lancé en dernier
coup, cristal de couleurs = élément, horloge = dure plus longtemps, goutte = rend de la mana, éclair = plus vite, dé = de temps en temps, soleil = une fois par jour.
Les dessins sont dans [`tools/textures/competences.py`](../../tools/textures/competences.py). `SkillGameTests.everySkillHasAnIcon` vérifie qu'il n'en manque aucun.

## D'un coup à l'expérience

```mermaid
flowchart TD
  a(["Un coup touche"]) --> b{"Ennemi, hors PVP et entraînement ?"}
  b -->|"non"| z(["Rien"])
  b -->|"oui"| c["Chains.credit : à quelle arme revient ce coup ?"]
  c --> d["Skills.award : l'expérience attend"]
  d --> e["Une demi-seconde plus tard, Skills.flush note tout"]
  e --> f{"Nouveau niveau ?"}
  f -->|"oui"| g["Message, un point, mana recalculée"]
  f -->|"non"| h(["Fin"])
```

## La suite de coups

```mermaid
flowchart TD
  a(["Coup d'arme"]) --> b{"Arme prête, et dans le temps ?"}
  b -->|"non"| r["La suite repart à un"]
  b -->|"oui"| c{"Dernier coup ?"}
  c -->|"non"| s["Finishers.step : le geste de l'arme"]
  c -->|"oui"| d["Finishers.last : coup final, avec l'élément du sort infusé"]
  d --> m{"LEFT4 et sa condition ?"}
  m -->|"oui"| n["La suite repart, un peu plus forte"]
  m -->|"non"| o(["Fin"])
```

Les points sous le viseur (`ChainHud`) montrent où l'on en est. Le dernier clignote quand **G** en ferait un dernier coup runique.

## Le mouvement de chaque coup

Chaque type de coup a son mouvement (`Stroke`) : l'arme elle-même va de gauche à droite, monte, pique ou s'abat. On le voit dans la main, et sur le corps des autres joueurs.

```mermaid
flowchart TD
  a(["Clic qui frappe"]) --> b["MinecraftAttackMixin, puis StrokePlayer.attack"]
  b --> c{"Suite en cours, arme prête ?"}
  c -->|"oui"| d["Strokes.next : le coup suivant, ou le dernier"]
  c -->|"non"| e["Strokes.free : les coups simples alternent"]
  d --> f["StrokePlayer.start : le mouvement part tout de suite"]
  e --> f
  f --> g["StrokePayload au serveur, qui vérifie l'arme"]
  g --> h["Les joueurs autour voient le même mouvement"]
  s(["Attaque spéciale, sortilège, bouclier, baguette"]) --> t["Strokes.play : le serveur choisit et montre à tous"]
```

- **Un mouvement ne change aucun dégât.** Le coup touche au moment du clic, comme avant : l'élan est donc très court.
- Les coups sont nommés dans `Stroke`, rangés par arme dans `Strokes.of`, et dessinés dans `client/weapon/Motions`.
- `Motions` décrit l'arme une seule fois, vue par celui qui la tient. `StrokePlayer` en tire la première personne, puis le bras et l'arme du corps.
- Dans un `Pose` : `yaw` 0 pointe devant et 90 à droite, `pitch` 90 vers le ciel, `roll` donne le côté du tranchant. `arc` oriente le tranchant tout seul.
- Un coup se presse si l'arme frappe plus vite. Un geste `held()` garde sa durée.
- Casser un bloc garde le geste de Minecraft.
- Pour les regarder un par un : `ARCANUM_LAB=coups:katana`, et `ARCANUM_LAB=arcs` pour les arcs. `ARCANUM_LAB=coups:whirl` fait le tournoiement de la hache à deux mains avec la vraie touche.

### Deux dagues

Une dague dans chaque main : le même clic frappe avec l'une, puis avec l'autre (`Twin`). Aucune compétence n'est demandée. Avec une seule dague, rien ne change.

```mermaid
flowchart TD
  a(["Clic qui touche"]) --> b{"Une dague dans chaque main ?"}
  b -->|"non"| z(["Coup normal"])
  b -->|"oui"| c{"À l'autre main, moins de 30 ticks après ?"}
  c -->|"non"| d["Main principale : coup entier"]
  c -->|"oui"| e["Twin.offHand : la deuxième dague passe dans la main qui frappe"]
  e --> f["Demi-force, avec ses enchantements et son usure"] --> g["Les dagues reprennent leur place"]
```

| Réglage (`Twin`) | Valeur |
|---|---|
| `OFF_PART`, force de la deuxième main | la moitié |
| `SPEED`, vitesse d'attaque | +35 % |
| `GUARD`, dégâts qui traversent la garde | 85 %, au lieu de 75 % |

- Chaque coup d'une arme prête touche : l'immunité laissée par une main n'efface pas le coup de l'autre.
- La suite, l'élément et **G** restent ceux de la dague principale. Le bonus dans le dos est aussi divisé par deux pour l'autre main.
- Le prix : ni bouclier ni totem, une garde plus faible, et deux armes qui s'usent.
- Le client devine la main avec la même règle, seulement pour le mouvement. Le serveur décide des dégâts.
- Pour le regarder : `ARCANUM_LAB=coups:twin`.

### Les arcs

L'arc court et l'arc long reprennent la tenue, la corde, le tremblement et le zoom de l'arc de Minecraft, au rythme où ils se bandent (`LightBowItem.drawTicks`).
Une image d'arc vise **en haut à gauche**, la corde en bas à droite. Dans l'autre sens, l'arc est tenu à l'envers.

L'arc du jeu sert de référence et ne change pas. Portées calculées, à pleine charge :

| | Arc court | Arc | Arc long |
|---|---|---|---|
| Vitesse de la flèche | 75 % | 100 % | 135 % |
| Chute | 130 % | 100 % | 60 % |
| Dégâts par flèche | 90 % | 100 % | 135 % |
| Tir à plat | 17 blocs | 26 | 42 |
| Portée la plus longue | 61 blocs | 115 | 226 |

Les chiffres sont dans `ModWeapons`, et l'infobulle de chaque arc les résume.

## L'arme donne la forme, l'élément donne l'effet

Un `Gesture` décrit un geste : qui, quel arbre, quel sort infusé. `strike` frappe, puis `Elements` ajoute l'effet de l'élément. On n'écrit donc jamais un mélange à la main.

| Pour changer… | Ouvrir |
|---|---|
| la longueur ou le temps d'une suite | `Chains.length`, `Chains.window` |
| le dernier coup d'une arme | `Finishers` |
| une attaque spéciale | `Specials.go` |
| le mouvement d'un coup | `client/weapon/Motions` |
| les deux dagues | `Twin` |
| une fusion (attaque spéciale puis **G**) | `Fusions` |
| ce que fait un élément | `Elements` |
| un sortilège d'arme | `WeaponSpells` |

## Les flèches élémentaires

À la table d'infusion, une flèche et un bâton donnent une flèche élémentaire. Le bâton est détruit, et c'est tout le prix : ni minerai, ni niveaux, ni bibliothèques.

```mermaid
flowchart TD
  a(["Table : flèche et bâton de sort"]) --> b{"Même élément qu'avant ?"}
  b -->|"oui"| z(["Refusé : le bâton serait gâché"])
  b -->|"non"| c["InfusionMenu.fletch : bâton détruit, sort appris"]
  c --> d["ElementArrowItem de cet élément"]
  d --> e["Tir : ProjectileWeaponItemMixin, aucune flèche dépensée"]
  e --> f["ElementArrow vole : sa copie ne se ramasse pas"]
  f --> g{"Touche une créature ?"}
  g -->|"oui"| h["Dégâts d'une flèche, puis Elements.touch et la marque de l'élément"]
  g -->|"non"| i(["Elle reste plantée, puis disparaît"])
```

- Une flèche par [`Element`](../../src/main/java/com/tsukanix/arcanum/combat/Element.java), donc dix. Le tier du bâton ne change rien.
- Avec l'arc, l'arc court, l'arc long et l'arbalète. Le jeu prend d'abord la flèche de l'autre main, puis la première de l'inventaire.
- Avec un autre bâton, une flèche élémentaire change d'élément.
- L'effet est celui des armes (`Elements`) : un changement là change aussi les flèches.
- Textures et modèles : [`tools/textures/fleches.py`](../../tools/textures/fleches.py).

## La mana

`Skills.mana()` : 60 au départ, +1 par niveau jusqu'à 40, puis +1 tous les 4 niveaux, +3 par option, 200 au plus. Un ancien monde garde la mana gagnée par ses raids
(`kept`) : la plus haute des deux compte. Au Colisée, tout le monde a 100, et `Skills.active` éteint les arbres.

## Les métiers

```mermaid
flowchart TD
  a(["Bloc cassé"]) --> b{"Outil d'un métier, hors créatif ?"}
  b -->|"non"| z(["Rien"])
  b -->|"oui"| c{"Placed : posé par un joueur ?"}
  c -->|"oui"| d["Aucune expérience, aucun geste large sur lui"]
  c -->|"non"| e["Expérience du métier"]
  e --> f{"Premier bloc du geste, pas accroupi ?"}
  f -->|"oui"| g["Filon, arbre entier, 3 x 3 ou récolte large"]
  f -->|"non"| z
```

Chaque bloc de plus passe par `gameMode.destroyBlock` : usure, butin et protections restent ceux du jeu. **Accroupi, on casse un seul bloc.**
Un arbre dont une bûche a été posée par un joueur ne tombe pas : c'est peut-être une maison.

Le bûcheron fait aussi tomber les feuilles de l'arbre, avec leur butin, 48 par tick. Celles qu'un joueur a posées et celles d'un arbre voisin restent.

## Les animaux

Les coups larges, les compétences, les éléments et les sorts touchent les animaux comme les monstres ([`Beasts`](../../src/main/java/com/tsukanix/arcanum/combat/Beasts.java)). Restent à l'abri : un animal apprivoisé, monté, nommé ou tenu en laisse, et les villageois. Un animal ne donne pas d'expérience d'arme.

## La carte et la barre

- **Le terrain est dessiné par le client** (`MapTiles`), à partir des tronçons qu'il a reçus : deux par tick, en carreaux de 256 blocs gardés dans
  `arcanum/cartes/<monde>/`. La carte ne montre donc que ce que le joueur a vu.
- **Les repères sont au serveur** (`Markers`) : point à rejoindre (effacé à l'arrivée), repère nommé, trouvaille, chêne, ville, ruine visitée.
- **La barre du haut** (`GoalBar`) montre les quêtes suivies, trois au plus, et les repères qui guident. Un losange plein est un lieu exact, un losange creux une zone.
  Jamais un joueur, jamais dans une arène. Elle fait descendre la barre des boss.
- Une nouvelle étape de quête déclare son lieu dans `QuestPlaces`.

## Les lanternes

Toute lanterne du jeu éclaire celui qui la porte : en main, dans l'autre main ou à la ceinture (**B**). Un sort infusé change la couleur de la lumière et
donne un bienfait. Une seule lanterne compte à la fois ; l'infusée passe avant l'ordinaire.

```mermaid
flowchart TD
  a(["Une fois par seconde, pour chaque joueur"]) --> b{"Lanterne infusée portée ?"}
  b -->|"non"| z["Retirer le bienfait de la lanterne d'avant"]
  b -->|"oui"| c{"Infusion.ready : hors PVP, souvenir encore vivant ?"}
  c -->|"non"| z
  c -->|"oui"| d["Glow.of : l'élément du sort choisit la couleur et le bienfait"]
  d --> e["Redonner l'effet, s'il est l'heure"]
```

| Élément | Lumière | Bienfait, toujours au premier niveau |
|---|---|---|
| Feu | orange | résistance au feu |
| Givre | bleu pâle | deux cœurs de protection, refaits toutes les 30 secondes |
| Vent | vert d'eau | vitesse |
| Foudre | jaune | célérité |
| Eau | bleu | respiration sous l'eau |
| Vie | verte | un demi-cœur toutes les 8 secondes |
| Étoile | blanc bleuté | vision nocturne |
| Vide | violette | chute lente |
| Acier | blanche | résistance |
| Force | dorée | force |

La portée est de 13 blocs, 10 pour la lanterne des âmes, et monte jusqu'à 19 avec un grand sort. Tout se règle dans `Glow` et en haut de `Lanterns`.

**Pourquoi c'est léger.** La lumière n'existe que chez le client : aucun bloc ne change, aucun tronçon n'est reconstruit, les monstres apparaissent comme avant.
`LanternLights` écrit huit lanternes au plus à la suite des réglages que le jeu envoie déjà à la carte graphique à chaque image, et complète le nuanceur du
terrain au chargement. Deux limites : cette lumière traverse les murs, et un pack de ressources ou un mod qui remplace le nuanceur du terrain peut l'éteindre au
sol (le journal le dit). Les créatures, les coffres et la main restent éclairés, sans la couleur.

Une lanterne infusée ne se pose pas : posée, elle perdrait son sort. Celle de la ceinture tombe à la mort, sauf avec `keepInventory`. La touche **B** ne fait rien
sur une carte de raid ou du Colisée, où l'équipement est prêté.

Dans l'inventaire, la lanterne de la ceinture a sa propre case, au-dessus du bouclier.

## La deuxième barre

![La deuxième barre sous l'inventaire, et la case de la lanterne](../images/nuit-de-crue/inventaire.jpg)

Neuf cases de plus, sous l'inventaire. **ALT gauche** les échange d'un coup avec la barre du jeu : une pour le combat, une pour les outils. Un petit « 1 / 2 » à gauche de la barre dit laquelle est en main.

```mermaid
flowchart LR
  a(["ALT gauche"]) --> b["SwapPayload"]
  b --> c{"Vivant, hors arène et raid, aucun coffre ouvert ?"}
  c -->|"non"| z(["Rien"])
  c -->|"oui"| d["SecondBar.swap : le serveur échange les neuf objets"]
  d --> e(["Le client les reçoit comme tout objet de l'inventaire"])
```

Les objets vivent sur le joueur ([`SecondBar`](../../src/main/java/com/tsukanix/arcanum/bar/SecondBar.java)) et tombent à la mort, sauf avec `keepInventory`. Les cases sont ajoutées à la fin du menu du jeu ([`ExtraSlots`](../../src/main/java/com/tsukanix/arcanum/bar/ExtraSlots.java)) : les numéros des autres ne changent pas.

## Ajouter une arme

1. Une ligne dans `Tree`, avec sa façon de se jouer et sa couleur.
2. L'objet dans `ModWeapons`, et son dessin dans [`tools/textures/armes.py`](../../tools/textures/armes.py), qui écrit aussi modèle, recette et étiquettes.
3. Sa suite (`Chains.length`, `Finishers`), son attaque spéciale (`Specials`), sa fusion (`Fusions`) et son sortilège (`WeaponSpells`). Ses mouvements : `Stroke`, `Strokes.of`, `Motions`.
4. Les textes `skill.arcanum.<arbre>.*` dans les trois langues, et la ligne d'origine dans [`origines.md`](../histoire/origines.md).
5. Son objet, son fond et ses douze icônes dans `skill_icons.json`.
6. Une ligne dans `WeaponGameTests`.

## Essayer

`/arcanum tout` met tout au maximum d'un coup : histoire, succès, sorts, raids et arbres (opérateur). `/arcanum tout annuler` remet à zéro.

`/arcanum skills set <arbre> <niveau>` donne un niveau (opérateur). `/arcanum skills forget` rend les points, chez Odilon.

## Ce qui n'existe pas encore

- Les armes nouvelles n'entrent pas au Colisée, qui a son propre équipement.
