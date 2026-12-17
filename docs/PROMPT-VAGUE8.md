# Vague 8 : trois attaques « à la manière des animés » (prompt adapté pour Arcanum)

> Adapté par l'équipe T d'un prompt d'un autre projet de Tsukanix (NeoForge 1.21.1 + GeckoLib). Ici : **Arcanum,
> Fabric, Minecraft Java 26.4**, avec notre moteur d'effets. **Thom est en pause (≈ 5 h) : l'équipe T fait toute la
> vague 8 seule** (#51 pour la coordination). L'équipe J ne touche pas aux fichiers listés en fin de document.

## Règle de l'équipe : nos noms, nos visuels, nos sons

Les trois attaques s'**inspirent** d'attaques d'animés (une ruée foudroyante en forme de dragon, une armure spectrale
géante qui grandit en 3 niveaux, un mecha à perceuse géante). Comme pour tout le mod : **noms, modèles, textures et sons
sont les nôtres**. Pas de motif d'œil à trois virgules, pas de casque à long nez, pas de visage sur le torse du mecha
ni de lunettes en pointes : on garde l'esprit, avec un design original.

| id | Nom FR | Nom EN | Mode | Couleur |
|---|---|---|---|---|
| `thunder_dragon` | Dragon-Tonnerre | Thunder Dragon | CHARGE | `#FFD700` |
| `spectral_colossus` | Colosse spectral | Spectral Colossus | CHANNEL (+ clic gauche) | `#B57BFF` |
| `titan_drill` | Foreuse titan | Titan Drill | TAP (séquence automatique) | `#3CFF7A` |

## Ce qui change par rapport au prompt d'origine

| Prompt d'origine | Arcanum |
|---|---|
| NeoForge 1.21.1, GeckoLib (`.geo.json`, `.animation.json`) | Fabric 26.4, **pas de GeckoLib** : les gros modèles sont des **assemblages d'entités d'affichage** (`Display.ItemDisplay`) qui portent nos propres modèles JSON en cubes (style Blockbench), animés par le serveur (transformations interpolées par le client) via le moteur `fx` (nouveau `FxModel`). |
| Objets à tenir (katana, œil, clé) | Ce sont des **sorts** : un livre par sort, lancés au bâton. Le katana existe comme effet (il apparaît puis se rengaine). |
| Commande `/animestrikes <attaque>` | Existe déjà : **`/arcanum cast <sort>`** (op). Et chaque sort a son livre au départ. |
| Script Python (Pillow) pour les textures | Pas de Python sur le poste : scripts **PowerShell (System.Drawing)** dans `tools/textures/`, comme la tornade (`vague8.ps1`). |
| Couche émissive `_glowmask` | Nos effets sont **toujours en pleine lumière** (ils brillent dans le noir) ; le contour lumineux du Colosse utilise le contour natif des entités d'affichage (couleur réglable). |
| Sons à créer | Sons vanilla superposés et retouchés (hauteur, volume), comme tous nos sorts. |
| Fichier de config | `config/arcanum.properties` (nouveau, côté serveur) : multiplicateur de dégâts, destruction de blocs (globale), dégâts des 3 sorts, terrain de la Foreuse. |

## Exigence de qualité (demande de Tsukanix)

Même niveau que la **tornade géante** et l'**Annihilation**, ou plus : beaucoup d'effets superposés, du détail, et des
**textures en haute résolution** pour le mod :
- particules en **32 × 32** (animées quand c'est demandé), au lieu de 8 × 8 ;
- modèles : textures de **64 à 256 px** (plaques gravées, rivets, éraflures, flammes, dégradés en 3 à 5 tons) ;
- le client fabrique lui-même les gros effets (corps du dragon, hélices) à partir d'un seul paquet, comme la tornade :
  beaucoup de détail, peu de réseau (règle #29 : ~6 paquets par tick et par effet continu).

## Effets d'écran partagés (déjà là, complétés)

- Secousse (`ScreenFx.shake`), flash coloré (`ScreenFx.flash`, l'alpha décroît en ~5 à 8 ticks), bords colorés
  (`ScreenFx.vignette`), voile (`ScreenFx.veil`).
- **Nouveau : lignes de vitesse** (`ScreenFx.speed`) : traits radiaux depuis les bords de l'écran (« flou de vitesse »).
- Réglage d'accessibilité côté joueur : `config/arcanum-client.properties`, `screenEffects`.

---------------------------------------------------------------

## Sort 1 : Dragon-Tonnerre (`thunder_dragon`)

**Mode CHARGE** (on maintient pour se préparer, on relâche pour frapper).

### Déroulement
1. **Charge** : arcs électriques jaunes qui crépitent autour des jambes du lanceur, étincelles au sol, grésillement qui monte.
2. **Relâché** : le lanceur file en ligne droite, **jusqu'à 20 blocs** dans la direction du regard (arrêt avant un mur),
   en un éclair. Flash jaune pâle (alpha 0,4).
3. Le long du trajet :
   - **dragon de foudre** : un corps d'écailles qui serpente autour de la ligne (courbe sinusoïdale), cœur blanc
     `#FFFFFF`, puis jaune `#FFD700`, puis orange `#FF8C00` sur les bords. Il apparaît de la queue vers la tête,
     reste ~1,5 s, puis se dissout de la queue vers la tête ;
   - **tête de dragon** en 3D (notre modèle) au point d'arrivée, tournée dans le sens de l'attaque : gueule ouverte,
     crocs, deux cornes, yeux blancs brillants ;
   - **4 silhouettes** translucides jaunes du lanceur, en pose de course, le long du trajet ; elles s'effacent en 10 ticks ;
   - **éclairs secondaires** ramifiés, de la traînée vers le sol ;
   - **marques de brûlure** noires aux braises orange au sol, pendant 5 s.
4. **Rengainage** : un katana spectral apparaît dans la main du lanceur et rentre au fourreau 10 ticks après l'arrivée.
   Au « clac », **tous** les mobs du trajet prennent les dégâts en même temps.

### Dégâts et effets
- **18** dégâts de base (× le multiplicateur global, 2,5 par défaut), à 1,8 bloc ou moins de la ligne.
- Projetés **sur le côté** (perpendiculaire au trajet), et **Lenteur II pendant 3 s** (paralysie électrique).
- Légère secousse à l'arrivée.

### Textures et modèles
- Particules : `lightning_spark` (32 × 32, 4 images), `dragon_scale` (32 × 32, écaille en losange, dégradé jaune
  vers orange, bord lumineux).
- Modèles : `fx/dragon_head` (64 × 64), `fx/afterimage` (silhouette du lanceur, 64 × 64), `fx/katana` (lame acier avec
  éclair doré gravé, tsuba noire à bord doré, poignée en losanges jaune et noir, 64 × 64), `fx/burn_mark` (64 × 64).

### Sons
Grésillement qui monte, puis coup de tonnerre sec avec un écho, puis « clac » métallique net du rengainage.

---------------------------------------------------------------

## Sort 2 : Colosse spectral (`spectral_colossus`)

**Mode CHANNEL** : il dure tant qu'on maintient (mana par tick). **Clic gauche** pendant le maintien : l'attaque du niveau.
Il **grandit avec le temps** : niveau 1 au lancement, niveau 2 à 3 s, niveau 3 à 7 s. Couleurs : violet `#7B2FBE`,
violet clair `#B57BFF`, contours `#E6D2FF`, intérieur sombre `#2A0A45` (translucide).

### Niveau 1 : Ossature
- Côtes spectrales autour du lanceur, une colonne vertébrale, un bras squelettique.
- Effets : **Résistance II**, et les **flèches et projectiles rebondissent**.

### Niveau 2 : Buste
- Un torse spectral musclé de ~4 blocs, deux bras, une tête casquée à cornes en croissant (notre design), avec des yeux jaunes brillants.
- Effets : **Résistance III**. Clic gauche : **coup de poing géant**, 8 dégâts de base en zone, à 4 blocs devant.

### Niveau 3 : Armure complète
- Un guerrier de ~7 blocs en armure spectrale : plaques à bordures gravées `#E6D2FF`, casque à croissant et masque aux
  yeux brillants, une **épée de flamme liquide** (dégradé violet vers blanc à la pointe) et un **bouclier rond** à motif circulaire.
- Effets : **Résistance IV** et **aucun recul**. Clic gauche : **coup d'épée en arc de 180°**, 20 dégâts de base, traînée violette.

### Animations (faites par le serveur)
- **Invocation** : les os sortent du sol un par un, puis la chair de flammes recouvre l'ossature (1,5 s).
- **Repos** : la surface ondule doucement (respiration).
- **Coup de poing et coup d'épée** : mouvements amples, avec un temps d'élan et un suivi du geste.
- **Passage de niveau** : explosion de flammes, puis le modèle grandit jusqu'au niveau suivant.
- **Renvoi** (relâché) : le modèle se dissout en braises violettes qui montent.

### Effets visuels
- Flammes violettes qui montent en permanence (`spectral_flame`, 32 × 32, 6 images).
- **Contour lumineux** violet autour de la silhouette.
- Bords de l'écran violets tant que le Colosse est là ; cercle de lumière violette qui pulse au sol.

### Sons
Grondement grave puis souffle de flammes (invocation), crépitement sourd en continu, « woosh » lourd (épée).

---------------------------------------------------------------

## Sort 3 : Foreuse titan (`titan_drill`)

**Mode TAP** : un appui, la séquence se joue seule. Un **mecha original** (trapu et héroïque, ~4 blocs) apparaît à côté du
lanceur et creuse un tunnel dans la direction du regard.

### Le mecha (notre design)
- Carrosserie rouge vif `#D62828`, ombrages `#8E1B1B`, articulations en métal argenté `#B8BCC4` à rivets, éraflures,
  usure, petites taches d'huile.
- **Tête à visière jaune** `#FFD23F` d'une seule pièce, deux ailerons ; **noyau vert** dans la poitrine ; lignes
  d'énergie vertes `#3CFF7A` sur les bras ; réacteurs dans le dos.
- **Bras droit : une perceuse conique** grise à rainures en spirale.

### Déroulement
1. **Invocation** (0,75 s) : flash vert, le mecha s'assemble dans un tourbillon d'énergie.
2. **Phase 1** (1 s) : il lève le bras, la perceuse grossit jusqu'à **3 fois sa taille**, une énergie verte tourbillonne autour.
3. **Phase 2** (1 s) : la perceuse tourne à pleine vitesse et il s'élance.
4. **Phase 3** : il creuse un **tunnel rond de 5 × 5 sur 30 blocs**, puis une **pose héroïque** à la fin, et il disparaît.

### Dégâts et effets
- Mobs touchés : **40** dégâts de base et un fort recul vers l'avant.
- La bedrock et les blocs incassables sont toujours protégés (`SpellWorldEdits`). Le terrain peut être coupé dans la config.

### Effets visuels
- **Double hélice** d'énergie verte à cœur blanc autour de la perceuse (`spiral_energy`, 32 × 32, 4 images).
- **Débris** aux textures des blocs détruits, projetés vers l'arrière ; **étincelles orange** `#FF9F1C` sur la pierre et
  le minerai (`drill_spark`, 16 × 16).
- **Ondes de choc** : des anneaux verts qui s'élargissent à chaque bloc d'avancée.
- Écran : flash vert au départ, forte secousse et **lignes de vitesse** pendant la phase 3.

### Sons
Moteur qui rugit, vrombissement aigu de la perceuse qui accélère, montée d'énergie, puis un impact massif.

---------------------------------------------------------------

## Exigences pour les textures
- Pixel art cohérent avec Minecraft : ombrage en 3 à 5 tons, pas de dégradés lisses sur les objets durs (armure, métal).
- Pour chaque texture, le script donne : la description zone par zone (en commentaire), la palette en hexadécimal, et le
  dessin procédural (version provisoire, à retoucher dans Blockbench ou Aseprite si on veut).
- Modèles JSON en cubes (`models/fx/*.json`), modifiables dans Blockbench.

## Ordre de développement
1. Moteur : `FxModel` (modèle animé), lignes de vitesse, nouvelles particules, `config/arcanum.properties`.
2. Dragon-Tonnerre. 3. Colosse spectral. 4. Foreuse titan.
Chaque sort : test fumée (`SpellSmokeGameTests`), ligne au journal §11 de `docs/DESIGN-SORTS.md`, lancement par `/arcanum cast`.

## Fichiers de la vague 8 (équipe T)
`fx/FxModel.java`, `spell/impl/ThunderDragonSpell.java`, `SpectralColossusSpell.java`, `TitanDrillSpell.java`,
`ArcanumConfig.java`, `tools/textures/vague8.ps1`, `tools/textures/modeles_vague8.ps1`, les modèles et textures `fx/`
de la vague, les particules `lightning_spark`, `dragon_scale`, `dragon`, `afterimage`, `spectral_flame`,
`spiral_energy`, `drill_spark`, et les ajouts (seulement des ajouts) dans `ArcanumParticle`, `ScreenFx*`, `Spells`,
`SpellColors`, les langues.
