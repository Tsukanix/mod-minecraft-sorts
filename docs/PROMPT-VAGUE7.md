# Vague 7 : grand trou noir, Soleil volé plus long, tornade géante

Demandes de Tsukanix (2026-12-17) :
1. « Fais un deuxième sort trou noir, mais plus large. »
2. « Fais une animation plus longue pour le Soleil volé, le temps que le jeu charge les blocs manquants. »
3. L'inspiration mise en attente dans `docs/inspiration/` se fait maintenant, avec ces demandes.

Déjà fait : le plantage de l'écran des sorts (touche R) est corrigé par #50, fusionnée et installée chez Tsukanix.

## Partage

| Équipe | Travail | Fichiers |
|---|---|---|
| **T** (Tsukanix) | **Singularité** (`singularity`) : un nouveau sort de trou noir, bien plus large que la Gueule du vide. Disque noir face au joueur, double anneau lumineux, le terrain aspiré en spirale (image `trou-noir-anneau.png`). | nouveau `SingularitySpell`, ses textures, `Spells.java` (section T), langues, `SpellColors` |
| **T** | **Soleil volé** : à l'impact, un voile de lumière couvre l'écran et **reste tant que le jeu du joueur reconstruit les blocs** (file de compilation des sections du client), puis se lève. Onde de choc et champignon décalés pour être vus après le voile. | `ScreenFx`, `ScreenFxPayload`, `ScreenFxClient`, `StolenSunSpell` |
| **J** (Tommy-Jean) | **Tornade géante** : le Cyclone d'après l'image `tornade-geante.webp`. Voir la fiche `docs/inspiration/README.md`, section 1. | `CycloneSpell` (+ ajout seulement dans `ArcanumParticles` et les outils de textures s'il faut une particule) |

Pendant cette vague :
- l'équipe J ne touche pas `StolenSunSpell`, même si c'est son sort : on y fait le voile ;
- l'équipe T ne touche pas `CycloneSpell`.

## Tornade géante (équipe J) : ce qui est attendu
- Bien plus grande : 30 à 40 blocs de haut, 12 à 15 de rayon au sommet, une pointe étroite au sol.
- Un entonnoir dense de petits morceaux gris, plus sombres au cœur, et un chapeau de nuages en haut qui pâlit vers les bords.
- Des débris et des arbres arrachés qui tournent le long de l'entonnoir (`BlockDebris` avec `swirl`), et un sillon au sol plus large.
- On **garde** l'orage de la vague 6 : arcs dans l'entonnoir et éclair du ciel avec dégâts.

## Règles (inchangées)
- Fx : 48 objets par sort, 400 au total. Particules : environ 200 par tick au plus.
- Blocs via `ctx.edits()`, entités via `ctx.canAffect`, dégâts via `ctx.damage`.
- Le test fumée du Cyclone vise droit vers le bas (`run(helper, "cyclone", -1, 90)`) : la tornade doit rester dans la zone de son test.
- Nos propres textures (générées par script), rien de copié de l'image ou d'un autre jeu.
- Une PR par équipe, label de l'équipe. On annonce le début et la PR sur l'issue de la vague.

## Mise à jour du partage (nouvelles demandes de Tsukanix, 2026-12-17)

Demandes :
1. « Change les textures du vortex pour l'image que je t'ai envoyée » : le Cyclone d'après `tornade-geante.webp`.
2. « Pour l'Annihilation, je veux que l'animation soit une sphère rouge et une sphère bleue qui fusionnent pour donner le mauve, et ensuite on lance le sort. »
3. « Pour Golden Stream, change le nom pour "la pisse à Mick". »

L'équipe J n'avait pas encore commencé la tornade, et le Cyclone est à l'origine un sort de l'équipe T. On échange donc :

| Équipe | Travail | Fichiers |
|---|---|---|
| **T** | **Tornade géante** (remplace la ligne J du tableau ci-dessus) : entonnoir immense de petits morceaux, cœur sombre, plafond de nuages, débris et arbres arrachés. | `CycloneSpell`, nouvelles particules `twister` (ajout dans `ArcanumParticles` et `ArcanumParticle`), textures générées |
| **T** | **Renommage** : `golden_stream` s'affiche « La pisse à Mick » (FR) / « Mick's Piss » (EN). L'identifiant `arcanum:golden_stream` ne change pas. | les 3 fichiers de langue |
| **J** | **Annihilation** (votre sort) : pendant la charge, une sphère **rouge** et une sphère **bleue** apparaissent de chaque côté du bâton, tournent l'une autour de l'autre en se rapprochant, puis **fusionnent en une sphère mauve**. Ensuite seulement le sort se lance (la sphère violette actuelle). | `AnnihilationSpell` (+ ajouts si besoin) |

Pendant ce temps, l'équipe T ne touche pas `AnnihilationSpell`, et l'équipe J ne touche pas `CycloneSpell` ni les fichiers de langue.
Pour les sphères, vous pouvez reprendre la sphère violette actuelle, en rouge et en bleu.
