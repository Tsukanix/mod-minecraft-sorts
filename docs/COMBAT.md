# Le combat d'Arcanum

> Règles communes à tous les sorts, monstres et boss. Code : `src/main/java/com/tsukanix/arcanum/combat/`.
> Les chiffres sont dans `CombatRules`, avec **un jeu par mode** : monde, PVP, Raid. Changer un mode ne change jamais l'autre.
> Le serveur décide de tout ; le client ne fait qu'afficher.

## Les touches (bâton ou arme en main, réglables dans Options → Contrôles)

| Touche | Action |
|---|---|
| **V**, juste avant un coup | **Parade** : le coup est annulé et une part repart vers l'attaquant |
| **V**, maintenue | **Garde** : les coups de face sont réduits, jusqu'à ce que la garde se brise |
| **C** | **Esquive** dans la direction des touches de marche (en arrière sans touche), une fois aussi en l'air |

| **X** | **Attaque spéciale** de l'arme ou pouvoir de l'outil ; accroupi, le **sortilège de l'arme** |
| **Attaque**, en bloquant au bouclier | **Coup de bouclier** |

Une arme garde moins bien qu'un bâton : 65 % des dégâts passent avec une arme à une main, 75 % avec un katana, une dague ou un arc, 85 % avec deux dagues, 50 % avec une arme à deux
mains (35 % avec Lame-rempart). Les suites de coups et les arbres : [guide, page 14](guide/14-armes-metiers-et-carte.md).

On ne peut ni parer ni garder pendant qu'on prépare un sort. Lancer un sort baisse la garde.

## Les chiffres

| Règle | Monde | PVP | Raid |
|---|---|---|---|
| Fenêtre de parade | 0,4 s | 0,3 s | 0,4 s |
| Attente après une parade ratée | 2 s | 3 s | 2 s |
| Tier 4 paré : dégâts qui passent | 40 % | 50 % | 40 % |
| Dégâts renvoyés (maximum) | 30 % (25 % de la vie) | 30 % (10 %) | 30 % (2 %) |
| Garde : dégâts qui passent | 50 % | 50 % | 40 % |
| Garde brisée après avoir absorbé | 60 % de la vie | 40 % | 70 % |
| Sans défense après une garde brisée | 3 s | 4 s | 3 s |
| Esquive : invulnérable | 0,4 s | 0,35 s | 0,45 s |
| Attente entre deux esquives | 1,5 s | 2 s | 1,5 s |
| Protection après un contrôle | 3 s | 4 s | 3 s |
| Interruption (tier 1 ; +50 % par tier) | 30 % de la vie | 12 % | 25 % |
| Sans sort après une interruption | 0,75 s | 0,75 s | 0,75 s |
| Ouverture après un tier 4 | 1 s, +10 % reçus | 1,25 s, +15 % | 1 s, +10 % |
| Sorts différents avant que la suite change les dégâts | 6 | 3 | 2 |
| Effet par sort en plus | −5 % (min. 70 %) | −12 % (min. 50 %) | **+5 %** (max. 130 %) |
| Réaction | +25 % | +20 % | +30 % |

En raid, une petite équipe est ménagée (`Raid.SMALL_CREW`) : seul, on reçoit 50 % des dégâts ; à deux 65 % ; à trois 75 % ; à quatre et plus 80 %. Un joueur seul a aussi
deux « seconds souffles » par essai : le coup fatal le laisse debout, protégé 3 s. En Normal, chaque essai perdu
laisse le gardien blessé : 10 % de vie et de force en moins (rien en Héroïque ni en Mythique). La vie d'un boss suit aussi l'équipe : la moitié de sa vie de base par joueur, donc la même part de travail pour chacun. La mana y revient deux fois plus vite. Rien de cela en PVP.

En raid, un gardien porte un **point faible** : un cristal rose, à viser. Une arme y fait 40 % de dégâts en plus, un sort 15 %. Quand il clignote en doré, trois coups d'arme (deux pour une arme lente) y coupent l'attaque, comme trois sorts de force ou de foudre. Détails : [guide 07](guide/07-raids.md#le-point-faible).

Au Colisée, les plafonds d'`ArenaDamage` passent toujours après : une réaction n'enlève jamais plus que le maximum du sort.

## Les éléments et leurs réactions

Chaque sort a un élément (`Element`). Certains laissent une **marque** ; un autre sort peut la faire réagir, ce qui la consomme.

| Marque | Laissée par | Puis | Réaction |
|---|---|---|---|
| Brûlure (4 s) | feu | vent | **Brasier** : le feu reprend 3 s |
| Gelé (4 s) | givre | force ou acier | **Éclat** : compte double pour interrompre |
| Mouillé (5 s, ou sous la pluie et dans l'eau) | eau | foudre | **Surcharge** : cloué 0,4 s |
| Mouillé | eau | givre | **Pris dans la glace** : cloué 1,25 s |
| Marqué (5 s) | astre | acier | **Exécution** |

- Une réaction au plus par seconde et par cible. Elle marche entre alliés : l'un mouille, l'autre foudroie.
- L'eau éteint la brûlure.
- Un sort sans dégâts (Bourrasque) peut aussi faire réagir : 5 % de la vie de la cible, 6 points au plus.

## La suite de coups (combo)

- Le compteur monte d'un par **lancement** qui touche, pas par coup. Il s'arrête après 3 s sans toucher.
- Tous les coups d'un même lancement gardent le multiplicateur du premier.
- En PVP les dégâts baissent, pour qu'une cible enchaînée puisse survivre. En raid ils montent, pour récompenser l'équipe.

## Contrôle juste

Un sort qui tient sa cible (gel, tornade, orbite, enracinement) appelle `Control.hold` à chaque tick. Un seul contrôle à la fois,
puis la cible est protégée. Cela vaut pour les joueurs et les boss ; les monstres ordinaires restent contrôlables sans limite.
Déjà branchés : Stase, Cyclone, Gueule du vide, Singularité. Le Dôme des lames garde sa règle propre.

## Interrompre

Un sort **encore tenu** est coupé quand sa cible perd assez de vie en moins de 2 s d'affilée. Il n'est pas payé, et son lanceur
reste un instant sans sort. Le Rempart de mana ne se coupe pas : c'est une protection.

## Ce qu'on voit et entend

- **Impact** : un son par élément, plus grave quand le tier monte ; la cible se fige de 45 ms (tier 1) à 140 ms (tier 4), à l'écran
  seulement ; repère autour du viseur ; légère secousse.
- **Compteur** à droite du viseur, avec le total et le multiplicateur. Nom de la réaction au-dessus.
- **Ce qui m'a touché** : sort, auteur et dégâts, à gauche de l'écran.
- **Zones de danger** (`Danger.disc`, `Danger.lane`) : rouges si elles peuvent me blesser, bleues si elles viennent de moi ou d'un
  allié. Elles se remplissent, clignotent, puis l'attaque tombe. **Obligatoires pour toute attaque de boss.**

## La latence

Une parade ou une esquive arrivée juste après le coup compte encore, dans la limite de la latence du joueur (3 ticks au plus) :
les dégâts sont rendus. Un coup déjà mortel ne se rattrape pas.

## Pour écrire un sort, un monstre ou un boss

1. `ctx.canAffect(cible)` puis `ctx.damage` ou `ctx.blast` : impacts, suite, réactions et interruption viennent tout seuls.
2. Élément : redéfinir `Spell.element()`. Sort sans dégâts qui touche : `ctx.touch(cible)`.
3. Tout contrôle passe par `Control.hold` (à chaque tick) ou `Control.root` ; s'il rend faux, laisser la cible.
4. Attaque annoncée : `Danger` au moins 0,8 s avant, 1,2 s pour une grosse attaque.
5. Mobilité : `Defense.untouchable` pour un court passage intouchable, et garder l'élan du joueur.
6. Un boss et ses monstres portent l'étiquette `CombatRules.RAID_TAG`.

## Salle d'entraînement

`/arcanum training` (ou `entrainement`), pour l'hôte, même sans triche. Les affaires sont mises de côté et rendues avec `/arcanum training leave`.

- **Joueur du Colisée** : 60 de vie, règles PVP, dégâts et plafonds d'`ArenaDamage`. **Créature** : règles du monde. **Créature de raid** : règles du Raid. **Cible mobile**. **Attaquant** : `/arcanum training attack`.
- En haut : dégâts par seconde (sur 5 s), combo en cours, record. Au-dessus des cibles : chaque coup. Sur le panneau : le journal.
- `/arcanum training reset` : mannequins neufs, journal vide, décor réparé.

## Pas encore fait

- Soins et combinaisons entre alliés : avec les équipes et les nouveaux sorts de soutien.
- Essai à deux vrais joueurs, avec une vraie latence : à faire par Tsukanix.
