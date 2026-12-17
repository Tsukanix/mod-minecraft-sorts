# Prompt : animations, cercles magiques et sorts spectaculaires

> À coller tel quel dans une session Claude Code sur ce dépôt (équipe J ou équipe T).
> Chaque équipe prend **sa partie** (voir « Partage »), annonce sur l'issue « Animations » avant de coder, et fait de petites PR.

---

## Objectif

Tsukanix veut des sorts **spectaculaires** :

1. De **vrais cercles magiques** lumineux, dans l'esprit des jeux de magie « néon » comme Small Magic : anneaux concentriques, runes, géométrie fine, couleurs vives qui brillent dans le noir. Ils apparaissent quand on charge, tournent, grossissent, éclatent au lancement.
2. Des **effets forts pour chaque sort**, avec une vraie mise en scène : préparation → lancement → impact → traces.
3. **Beaucoup plus d'interaction avec le terrain** : le monde doit réagir visiblement à chaque sort.

**Identité propre obligatoire.** On s'inspire du genre, jamais d'éléments copiés : pas de textures, runes, sons ou noms repris d'un autre jeu. Les runes d'Arcanum sont un alphabet inventé pour le mod.

## Ce qui ne change pas

- Règles de `docs/DESIGN-SORTS.md`, budget anti-lag (#29, `SpellBudget`), compatibilité (#35 : `ctx.canAffect`, `ctx.edits()`, rien de client dans `src/main`).
- Chaque PR garde `gradlew build` **et** `gradlew runGameTest` au vert (`docs/TESTS.md`).

## La technique (vérifiée sur Minecraft 26.4)

### 1. Cercles magiques = entités d'affichage (`Display.ItemDisplay`)

- **Rendu.** Un cercle est un `ItemDisplay` côté serveur : un objet affiché sur un **plan plat texturé** (modèle d'objet d'une seule face). Tous les joueurs le voient, sans code client, avec la bonne perspective.
- **API publique en 26.4, sans mixin** : `setTransformation`, `setTransformationInterpolationDuration`, `setBrightnessOverride`, `setViewRange`, `setBillboardConstraints`, `setItemStack`, `setGlowColorOverride`.
- **Texture.** L'objet affiché est n'importe quel `ItemStack` dont le composant `DataComponents.ITEM_MODEL` pointe vers `arcanum:circle/<style>/<couche>`. Pas besoin d'enregistrer d'objet.
  - `assets/arcanum/items/circle/<style>/<couche>.json` → modèle `arcanum:fx/circle_<style>_<couche>` ;
  - ce modèle a pour parent `arcanum:fx/plane` (un plan 16 × 16, deux faces) et sa texture vient de `textures/item/fx/circle/…`. Attention : en 26.4, les textures d'objets doivent être sous `textures/item/` pour entrer dans l'atlas des objets.
- **Lumière** : `setBrightnessOverride(new Brightness(15, 15))` → le cercle brille même la nuit.
- **Animation fluide** : on change la transformation **toutes les 3 à 5 ticks**, avec une durée d'interpolation égale. Le client interpole entre les deux (rotation, échelle). **Jamais à chaque tick** : un paquet par joueur proche à chaque changement.
- **Couches** : un cercle, c'est 2 à 4 `ItemDisplay` superposés (anneau extérieur, bande de runes, motif central, halo), qui tournent à des vitesses et dans des sens différents. C'est ce qui donne l'effet « magie vivante ».
- **Apparition / disparition** : il n'y a pas de transparence animable, donc on joue sur l'échelle (0 → taille finale en 4 à 6 ticks, avec un léger dépassement) et sur la position. L'éclat se fait par un saut d'échelle et un flash de particules.

### 2. Débris de blocs animés = `Display.BlockDisplay`

- **Usage.** Pour les blocs qu'on **voit voler** : arrachés par le Cyclone, aspirés par la Gueule du vide, en orbite autour de l'Orbe abyssal, projetés par un impact, rembobinés par la Stase…
- **C'est purement visuel.** Le vrai changement de bloc passe toujours par `ctx.edits()`. Le `BlockDisplay` n'est qu'une image qui vole, sans risque de duplication ni de lag de `FallingBlockEntity`.
- Mouvement fluide : `setPosRotInterpolationDuration` + transformation interpolée, même règle des 3 à 5 ticks.

### 3. Effets client optionnels (paquet S2C + `src/client`)

- Secousse de caméra aux gros impacts (Chute d'étoile, Piqué, Soleil volé, Orbe abyssal), dosée selon la distance.
- Teinte du ciel pendant le Soleil volé, éclair blanc bref.
- Un **réglage client** permet de les réduire ou de les couper (accessibilité, mal des transports).
- Le serveur reste maître. Sans le mod côté client (impossible aujourd'hui, mais à garder en tête), rien ne casse.

### 4. Particules

`particle/ParticleShapes` + `SpellColors` (#28) restent la base des étincelles, traînées et ondes de choc. Plafond de #29 : ~200 particules par sort et par tick, appels regroupés.

### 5. Terrain

- `ctx.edits()` pour tout changement réel.
- Nouveau **changement temporaire** : `edits().setTemporary(pos, état, ticks)` (ex. bord de cratère en magma qui refroidit en pierre noire, glace qui fond). L'état d'origine revient après le délai si personne n'a touché au bloc, en passant par le budget.

## API disponible (moteur d'effets de l'équipe T)

```java
// Dans n'importe quel crochet du sort :
FxScope fx = ctx.fx();                       // tout ce qui est créé ici est nettoyé à la fin du sort
int color = ctx.color();                     // SpellColors du sort

MagicCircle sky = fx.groundCircle(pos, 6F, color);          // à plat (normale vers le haut)
MagicCircle front = fx.circle(pos, look, 1.2F, color);      // orienté (normale = direction du regard)
sky.setCharge(ctx.charge()).setSpin(4F).moveTo(newPos).setRadius(8F);
sky.flash();                                  // éclat (lancement, impact)
sky.close(10);                                // se referme en 10 ticks

fx.debrisTo(state, from, to, 15, 0.6F).shrink();             // aspiré vers un point
fx.debrisThrown(state, from, velocity, 40, 0.7F);            // projeté (gravité)
BlockDebris d = fx.debrisOrbit(state, center, 2.5, 1.0, 12F, 0.5F);
d.setCenter(orb).setOrbit(3, 1.5); d.launch(velocity, 30);   // suit l'orbe ; puis est projeté

ctx.castCircle();                             // cercle de lancement automatique (null s'il n'existe plus)
```

- **Chaque sort a déjà un cercle de lancement automatique** sous le lanceur : il grandit et accélère avec la charge, puis éclate au relâchement. Un sort peut le modifier, ou le fermer (`ctx.castCircle().close(0)`) s'il fait sa propre mise en scène.
- Les fabriques retournent **null** si le plafond est atteint (48 entités par sort, 400 sur le serveur) : toujours tester.
- **Styles** : `fx.circle("monstyle", …)` utilise `textures/item/fx/circle/monstyle_{ring,runes,core}.png`, plus 3 modèles `models/fx/circle_monstyle_*.json` et 3 définitions `items/circle/monstyle_*.json`. Copier le style `arcane`. Textures **blanches** : la couleur vient du sort.
- Les tests fumée vérifient que chaque sort affiche un cercle et **ne laisse aucune entité d'effet** 60 ticks après sa fin.
## Règles des effets (pour ne pas casser ce qui marche)

1. **Toute entité d'effet est enregistrée** dans `FxEntities` (moteur de l'équipe T) :
   - tag `arcanum.fx` ;
   - supprimée automatiquement à la fin du sort (quelle que soit la raison) ;
   - supprimée au chargement si elle traîne après un arrêt brutal du serveur ;
   - plafonds : 48 par sort actif, 400 sur le serveur.
2. **Jamais de collision ni d'interaction** : les entités d'affichage n'en ont pas ; ne pas utiliser d'armor stands ni de vrais mobs pour les effets.
3. **Distance d'affichage** : `setViewRange` adapté (un grand cercle dans le ciel doit se voir de loin, une étincelle non).
4. **Test** : à la fin de chaque test fumée, **zéro entité `arcanum.fx`** doit rester (test ajouté par l'équipe T). Un effet qui fuit fait échouer la CI.
5. **Son** : chaque phase a son son (préparation en boucle, lancement, impact, traîne). On superpose 2 ou 3 sons vanilla avec des hauteurs variées, en attendant nos propres sons.

## Direction artistique

- **Palette par sort** : `SpellColors` (feu orange/rouge, glace cyan pâle, vent blanc-vert, nature vert vif, étoile or, vide violet-noir, temps or pâle, lames rouge sang…). Une couleur dominante et une couleur d'accent, pas plus.
- **Anatomie d'un cercle** (256 × 256, fond transparent) :
  - anneau extérieur double ;
  - bande de runes inventées ;
  - polygone ou étoile inscrit (le nombre de branches dépend de l'élément : 3 feu, 6 glace, 4 vent, 5 nature, 8 étoile…) ;
  - motif central propre au sort ;
  - lignes fines et nettes avec un halo doux autour.
- **Trois tailles de cercle** :
  - au sol sous le lanceur (préparation) ;
  - devant le bâton, face au regard (lancement) ;
  - sur la cible ou dans le ciel (impact, ultimes).
- **Rythme** : apparition rapide (≤ 6 ticks), rotation qui **accélère** avec la charge, éclat au lancement, fermeture en 6 à 10 ticks. Rien ne doit rester à l'écran sans raison.

## Ce que chaque sort doit devenir

| Sort | Cercles | Moment fort | Terrain |
|---|---|---|---|
| **Braise** | sol rouge-orangé, petit cercle au bout du bâton | boule de feu avec traînée de braises, explosion en couronne | herbe et feuilles qui s'enflamment, neige et glace qui fondent, sol brûlé (temporaire), vapeur sur l'eau |
| **Frimas** | cercle cyan en éventail devant le lanceur | souffle de givre, cibles **gelées** (`setTicksFrozen` : effet de gel vanilla à l'écran) | eau → chemin de glace, couches de neige qui s'empilent, givre sur les feuilles, lave → basalte/magma |
| **Bourrasque** | anneaux de vent verticaux | rafale avec feuilles et pétales | fleurs et herbes arrachées qui **volent** (BlockDisplay), feu attisé ou soufflé, sable et gravier qui s'envolent |
| **Floraison** | grand cercle végétal au sol qui pousse | vague de croissance qui part du lanceur | terre → herbe, herbe → fleurs, jeunes arbres et cultures qui poussent, mousse sur la pierre, lianes ; répare le sol brûlé |
| **Chute d'étoile** | cercle doré **dans le ciel** qui se resserre et accélère, cercle cible au sol | étoile filante éclatante, impact avec flash et secousse | cratère avec **éjecta** (débris qui volent), bord en magma qui refroidit en pierre noire |
| **Gueule du vide** | cercle violet-noir vertical, tourbillon | tout est aspiré **en spirale** | blocs arrachés visibles qui tournent et rétrécissent vers le centre, recrachés à la fin |
| **Cyclone** | cercle au sol qui suit la tornade | colonne de vent avec **débris en orbite** à plusieurs hauteurs | arrache la végétation ; version de feu avec débris incandescents |
| **Orbe abyssal** | petit cercle autour de l'orbe | l'orbe grossit avec ses blocs absorbés **en orbite** visible | explosion qui projette tous les débris absorbés |
| **Stase** | immense cadran doré (rayon 16) avec aiguilles qui tournent | tout se fige ; en maintien, les blocs **reviennent en volant** à leur place | rembobinage visible bloc par bloc |
| **Faille** | petits cercles sur chaque point posé | lignes de lumière, puis tranche nette | blocs au-dessus de la coupe qui **glissent** et tombent |
| **Dôme des lames** | anneaux qui montent en dôme, rouge sang | coupes en croissant qui flashent partout dans le dôme | herbe et fleurs fauchées |
| **Piqué** | cercle sous les pieds qui monte avec le lanceur | flux vert de l'herbe vers le lanceur, plongée en traînée | **onde de choc** qui fait sauter les blocs autour, cratère |
| **Amas** | perles noires qui tournent | blocs arrachés qui **volent jusqu'à la boule**, qui grossit | boule qui s'écrase en tas |
| **Soleil volé** | cercle **géant** dans le ciel, rayon jusqu'au bâton | soleil arraché, lancé, nuit soudaine | onde de choc, cratère à bord incandescent |
| **Vague 3 J** (Tir écarlate, Sceaux stellaires, Lance-tonnerre, Apogée, Veilleurs) | à concevoir sur le même modèle | — | Lance-tonnerre : éclair visuel `LightningBolt.setVisualOnly(true)` |

C'est une direction, pas un contrat : chaque équipe peut proposer mieux sur l'issue.

## Partage

### Équipe T (Tsukanix) : moteur d'effets d'abord, puis ses 9 sorts

1. **PR 1 (débloque tout le monde)** :
   - `fx/FxEntities` (suivi, nettoyage, plafonds, tag) ;
   - `fx/MagicCircle` (couches, apparition, rotation, charge, éclat, fermeture, suivi d'une position) ;
   - `fx/BlockDebris` (voler vers un point, orbite, éjection balistique, saut sur place) ;
   - modèle `arcanum:fx/plane` et **une texture de cercle provisoire** ;
   - test « aucune entité `arcanum.fx` ne reste ».
2. `edits().setTemporary(...)`.
3. Paquet S2C + secousse de caméra côté client, avec réglage pour la réduire.
4. Les 9 sorts de l'équipe T, selon le tableau.

### Équipe J (Tommy) : l'art des cercles, puis ses sorts

1. **Générateur de cercles** `tools/textures/generer_cercles.py`. Il produit des PNG 256 × 256 transparents, procéduraux et reproductibles :
   - alphabet de runes inventé ;
   - couches séparées (anneau / runes / motif / halo) ;
   - un style par sort.
   - Il remplace la texture provisoire, avec la convention de noms `textures/item/fx/circle/<style>_<couche>.png`, en blanc : la couleur est appliquée en jeu par teinte `custom_model_data`.
2. Ses 5 sorts (puis la vague 3 J), selon le tableau, **avec l'API de la PR 1 de l'équipe T**. En attendant, il peut commencer par le terrain et les particules.

## Coordination

- Issue « Animations et cercles magiques » : annoncer ce qu'on prend, poster des **captures** quand un humain a testé.
- Petites PR (une par sort ou par brique), label de l'équipe, CI verte (`build` + `runGameTest`).
- Ne pas modifier les sorts de l'autre équipe. Les fichiers partagés (`lang`, `SpellColors`, `Spells`) : uniquement des ajouts.
- Chaque PR décrit la **séquence** (préparation → lancement → impact → traces) et ce qu'un humain doit regarder en jeu.
