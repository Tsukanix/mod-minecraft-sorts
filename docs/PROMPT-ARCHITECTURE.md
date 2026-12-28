# Master prompt d'architecture

> **TL;DR (EN)**: mandatory building rules for everyone (human or Claude) who builds anything in Arcanum. Paste §1, open the images of the world you build, follow the numbers of §3, and pass the checklist of §10.

**[Tsukanix]** : on suit **toujours** ce prompt quand on fait de l'architecture. Toute personne et toute session Claude qui construit ou modifie un lieu d'Arcanum respecte ce document. Il vaut pour Hautaccord, les ruines, les avant-postes, les lieux de raid et les cartes à venir.

**[Proposé]** : le style décrit ici et tous ses chiffres. Claude les a inventés à partir de l'histoire du mod, Tsukanix peut les changer. Ce document dit *comment* bâtir. Il ne donne pas la permission de coder un lieu de l'histoire : cela demande toujours l'accord de Tsukanix.

![Hautaccord au coucher du soleil : la Tour de l'Accord domine onze quartiers, chacun dans son style](images/architecture/hautaccord-1.jpg)

*Toutes les images de `images/architecture/` sont des créations originales du projet, calculées hors du jeu. Elles montrent l'intention, pas une capture du mod. Si une image et un chiffre de ce document se contredisent, le chiffre l'emporte.*

| Aller à | |
| --- | --- |
| [1. Le prompt à coller](#1-le-prompt-à-coller) | [6. Hautaccord](#6-hautaccord) |
| [2. Notre style en quatre idées](#2-notre-style-en-quatre-idées) | [7. Les ruines](#7-les-ruines) |
| [3. Les règles, avec leurs chiffres](#3-les-règles-avec-leurs-chiffres) | [8. Les Héritiers](#8-les-héritiers) |
| [4. La recette en cinq étapes](#4-la-recette-en-cinq-étapes) | [9. Limites techniques](#9-limites-techniques) |
| [5. Les douze mondes](#5-les-douze-mondes) | [10. Liste de contrôle](#10-liste-de-contrôle) |
| [11. Les vidéos étudiées](#11-les-vidéos-étudiées) | [12. Refaire ou ajouter une image](#12-refaire-ou-ajouter-une-image) |

---

## 1. Le prompt à coller

Remplir les quatre lignes du début, puis tout coller. Joindre les images du monde choisi (§5) et `recette.jpg`.

```text
Tu construis un lieu d'Arcanum, mod Fabric pour Minecraft Java 26.4.
Lieu : <nom et rôle>
Monde d'origine : <un des douze mondes de docs/histoire/mondes.md>
Classe : <maison, demeure, monument, grand monument ou merveille>
État : <habité, en ruine à cause du sort X, ou tenu par les Héritiers>

Avant de construire :
1. Lis docs/PROMPT-ARCHITECTURE.md en entier et la fiche du monde dans docs/histoire/mondes.md.
2. Ouvre les images de ce monde dans docs/images/architecture/. C'est le niveau de détail attendu.
3. Si le lieu appartient à l'histoire, vérifie que Tsukanix a dit oui avant d'écrire du code.
4. Écris en trois phrases : qui vivait ici, ce que le lieu servait à faire, ce que la collision lui a pris.
   Chaque choix de forme doit pouvoir s'expliquer par ces trois phrases.

Construis dans cet ordre, sans sauter d'étape :
A. Le relief : falaise, terrasse, eau ou île. Jamais de grand bâtiment sur un sol plat et vide.
B. Le tracé : le monument, l'axe qui y mène, les rues, puis seulement les maisons.
C. Chaque bâtiment : masse, ossature, profondeur, toit, vie.
D. L'intérieur des lieux où le joueur entre, aussi soigné que la façade.

Règles obligatoires :
- Un seul point dominant par lieu, au moins 2 fois plus haut que ce qui l'entoure, visible depuis chaque rue principale.
- Trois plans de profondeur sur chaque façade : poteaux en saillie d'un bloc, mur, fenêtres en retrait d'un bloc.
- Aucun mur nu de plus de 7 blocs de large ou 6 de haut sans relief.
- Le toit déborde d'au moins un bloc. Il occupe entre un tiers et la moitié de la hauteur d'une maison.
- Trois âges dans le mur : fondations anciennes en bas, corps du bâtiment, réparation récente dans un autre matériau.
- Les matériaux changent par plaques et par hauteur, jamais bloc par bloc au hasard.
- Une couture : une seule fissure réparée avec le minerai du monde, sur chaque demeure, monument et merveille.
- Un objet qui raconte qui vivait là, un seul, placé là où le regard se pose.
- La palette du monde et rien d'autre : 1 matériau dominant, 2 secondaires, 1 accent.
- Deux maisons voisines ne sont jamais identiques et ne s'alignent jamais parfaitement.
- Des portes de 2 blocs, des étages de 4 : le joueur sert toujours de mesure.
- Rien de copié : aucun nom, plan ou visuel venu d'une autre œuvre ou d'un autre créateur.

Dans le code : tout est reproductible (graine fixe), rien ne flotte sans le vouloir, peu d'entités
et peu de blocs animés. Respecte les limites du §9.

À la fin, passe la liste de contrôle du §10 et donne-la remplie, avec trois vues : de loin, depuis la rue,
de l'intérieur. Dis clairement ce qui n'a pas été vu en jeu.
```

---

## 2. Notre style en quatre idées

### La couture

Les douze mondes « se sont cassés comme de la vaisselle ». Ceux qui ont survécu ont recollé leurs murs avec ce que la collision avait laissé : le minerai de leur monde. **Chaque bâtiment important porte donc une cicatrice lumineuse.** C'est la signature d'Arcanum, celle qui permet de reconnaître le mod sur une seule capture.

- Une seule couture par bâtiment. Deux coutures, c'est un motif ; une seule, c'est une histoire.
- Elle monte en biais, large de 1 à 2 blocs, et traverse les étages sans suivre les joints.
- Elle part d'une vraie blessure : un angle refait, un mur décalé d'un bloc, une pierre d'un autre âge.
- Elle garde la même direction dans toute une rue, comme si un seul choc l'avait traversée.

### Les trois âges

Un bâtiment d'Arcanum n'a jamais été construit en une fois. En bas, les fondations d'avant. Au milieu, le bâtiment. Quelque part, une réparation récente faite avec ce qu'on avait sous la main.

![Quatre murs : plat, bruit au hasard, trois plans, trois âges et couture](images/architecture/murs.jpg)

Le deuxième mur est l'erreur la plus fréquente : mélanger les blocs au hasard ne donne pas du détail, seulement du bruit. Les deux de droite utilisent presque les mêmes blocs, mais rangés.

### L'objet de mémoire

Dans Arcanum, la magie se paie en souvenirs. Chaque lieu garde donc **un** objet qui dit qui vivait là : une chaise vide à table (Blancveille), un siège sur un toit (Liesse), une toute petite porte dans une très grande (Colossie). On ne l'explique pas par un panneau. Le joueur doit le remarquer seul.

### La grandeur se mesure au joueur

![Les cinq classes de taille, avec des personnages au pied](images/architecture/echelle.jpg)

| Classe | Hauteur | Emprise | Où |
| --- | --- | --- | --- |
| Maison | 10 à 20 blocs | 9 à 13 de côté | partout, en nombre |
| Demeure | 20 à 35 | 13 à 18 | coins de rue et places, environ une pour six maisons |
| Monument | 40 à 55 | 25 à 45 | un par village ou petit quartier |
| Grand monument | 55 à 90 | 40 à 70 | un par grand quartier ou par ruine |
| Merveille | 150 à 190 | 60 et plus | une seule dans tout le monde : la Tour de l'Accord |

L'Arbre du monde fait 200 blocs. Aucun bâtiment ne le dépasse.

Un grand bâtiment ne paraît grand que s'il y a du petit à côté. Placer au pied de chaque monument des maisons, des étals, des lanternes et des passants.

---

## 3. Les règles, avec leurs chiffres

![À gauche une boîte de briques refusée, à droite la même maison acceptée](images/architecture/avantapres.jpg)

*Les deux maisons ont presque la même surface au sol. Celle de gauche est refusée, celle de droite est acceptée.*

### Le lieu

1. **Le relief d'abord.** On sculpte la falaise, la terrasse ou le port avant de poser une seule maison. Le terrain a au moins 8 blocs de dénivelé à l'échelle d'un quartier.
2. **Un seul point dominant**, au moins deux fois plus haut que le reste. Il se voit depuis chaque rue principale.
3. **Un axe d'arrivée.** Le joueur voit le monument, le perd, puis le retrouve en entier.
4. **Des rues de trois tailles** : 7 à 9 blocs pour l'axe, 4 à 5 pour une rue, 2 à 3 pour une ruelle.
5. **Un tapis serré de maisons.** Entre deux façades voisines, 0 à 2 blocs. Une ville clairsemée paraît vide même si chaque maison est belle.
6. **Une couleur de toit par quartier.** De loin, on reconnaît le monde à ses toits.
7. **Des liens** : pont, arche, aqueduc, passerelle ou guirlande au moins tous les 40 blocs d'une rue principale.
8. **Une grande forme simple** par quartier (cercle, croix, spirale), lisible vue du ciel.

### Le bâtiment

9. **Trois plans de profondeur** : poteaux à +1, mur à 0, fenêtres à −1.
10. **Une travée tous les 3 à 5 blocs.** Aucun mur nu de plus de 7 blocs de large ou 6 de haut.
11. **Un socle, un corps, un couronnement.** Le socle est plus large d'un bloc, et toujours plus sombre ou plus rugueux.
12. **Une silhouette irrégulière** : une cheminée, une lucarne, une tourelle ou un étage décalé. Noircie, elle doit rester reconnaissable.
13. **Un toit qui déborde** d'un bloc ou plus, avec une bordure d'un autre matériau.
14. **Une famille de modèles.** Pour une rue, partir de trois modèles au moins, et varier largeur, étages, toit et côté de la cheminée.

### La matière

15. **Une palette courte** : 1 dominant (60 %), 2 secondaires (30 %), 1 accent (10 %). La couture n'est pas comptée.
16. **Un dégradé vertical** : humide et sombre en bas, propre et clair en haut, par plaques d'au moins 3 blocs.
17. **Des formes fines** : escaliers, dalles, murets, trappes et barrières comptent autant que les blocs pleins.
18. **La lumière a une source.** Une lanterne tous les 8 à 10 blocs dans la rue, des fenêtres chaudes, et un seul lieu très éclairé : le monument.

### La vie

19. **Un signe de vie par façade** : bannière, étal, linge, jardinière, bois empilé, enseigne.
20. **Un objet de mémoire par lieu**, et une seule couture par bâtiment important.
21. **Un dedans qui vaut le dehors.** Si le joueur peut entrer, il trouve un plafond travaillé, une lumière principale et un point à regarder.

![Intérieur de la bibliothèque de Marge : galeries dorées, grand lustre, pages en vol et couture violette](images/architecture/interieur.jpg)

---

## 4. La recette en cinq étapes

![La même maison en cinq étapes : masse, ossature, profondeur, toit, vie](images/architecture/recette.jpg)

| Étape | On fait | On s'arrête quand |
| --- | --- | --- |
| 1. Masse | les volumes, avec un seul bloc blanc | la silhouette est belle sans aucune couleur |
| 2. Ossature | poteaux, poutres, bandeaux, socle | on comprend ce qui porte le poids |
| 3. Profondeur | murs, fenêtres en retrait, dégradé | l'ombre dessine la façade |
| 4. Toit | pente, débord, bordure, cheminée | le quartier se reconnaît de loin |
| 5. Vie | couture, objet de mémoire, étals, lumière | on devine qui habite là |

Si la masse n'est pas belle en blanc, aucun détail ne la sauvera. On recommence l'étape 1.

---

## 5. Les douze mondes

Leur histoire est dans [`histoire/mondes.md`](histoire/mondes.md), qui fait foi. Voici comment la bâtir.

La colonne « couture » donne le minerai du monde et le bloc du jeu qui le remplace, tant que les nouveaux minerais ne sont pas codés.

| Monde | Couture | En attendant |
| --- | --- | --- |
| Liesse | Ambre de fête | `ochre_froglight` |
| Murval | Veilleuse | `calcite` |
| Braséane | Cœur de forge | `magma_block` |
| Haute-Sève | Sève-pierre | `verdant_froglight` |
| Ondelune | Perle de marée | `sea_lantern` |
| Hautes-Brises | Pierre-plume | `pearlescent_froglight` |
| Blancveille | Larme de veille | `blue_ice` |
| Midi | Verre de Midi | `yellow_stained_glass` |
| Colossie | Os de géant | `bone_block` |
| Marge | Encre dure | `crying_obsidian` |
| Cendreval | Fer de cendre | `raw_iron_block` |
| Le monde sans nom | Améthyste | `amethyst_block` |

### Liesse, le monde de la fête

![Liesse : rue pavoisée de rouge et d'or qui mène à une arène ronde](images/architecture/monde-liesse.jpg)

*Tout est rond et tourné vers une scène.*

- **Matériaux** : `smooth_sandstone`, `cut_sandstone`, `orange_terracotta`, accents `red_wool` et `yellow_wool`.
- **Formes** : arcades au rez-de-chaussée, gradins sur les toits, guirlandes d'une façade à l'autre.
- **Monument** : l'arène, sous un voile rouge et or.
- **Objet de mémoire** : un siège vide sur un toit, tourné vers l'arène.
- **Interdit** : un toit pointu, une rue sans vue sur une scène.

### Murval, le monde des murs

![Murval : rue étroite entre des maisons-tours épaisses, donjon au fond](images/architecture/monde-murval.jpg)

*On mesurait l'amour d'un parent à l'épaisseur de ses murs.*

- **Matériaux** : `tuff_bricks`, `stone_bricks`, `cobblestone` moussue en bas, `polished_andesite`, toits `dark_oak`.
- **Formes** : murs de 2 blocs ou plus, tours carrées évasées au pied, fenêtres étroites, mâchicoulis.
- **Monument** : la citadelle carrée.
- **Objet de mémoire** : une niche creusée dans le mur, à hauteur d'enfant.
- **Interdit** : une grande baie vitrée, un mur mince.

### Braséane, le monde sans soleil

![Braséane : rue noire bordée de rigoles de lave, cheminées cerclées de cuivre](images/architecture/monde-braseane.jpg)

*Une forge éteinte, c'était une famille morte de froid.*

- **Matériaux** : `polished_blackstone_bricks`, `polished_basalt`, toits `cut_copper`, accent lave.
- **Formes** : maisons basses serrées contre une cheminée géante, rigoles de lave bordées, cercles de cuivre.
- **Monument** : la haute cheminée, avec le feu au sommet.
- **Objet de mémoire** : un foyer encore allumé dans une maison vide.
- **Interdit** : de la lave que le joueur touche sans la voir, un bâtiment sans feu.

### Haute-Sève, le monde vivant

![Haute-Sève : maisons creusées dans des troncs, toits de mousse et de fleurs](images/architecture/monde-seve.jpg)

*On n'y coupait pas un arbre, on lui demandait de pousser autrement.*

- **Matériaux** : `oak_wood`, `stripped_oak_wood`, `moss_block`, `azalea_leaves` fleuries.
- **Formes** : troncs évasés aux racines, fenêtres rondes, passerelles, toits en couronne de feuillage.
- **Monument** : l'arbre-maison, plus grand que les autres.
- **Objet de mémoire** : les tailles d'une famille marquées dans l'écorce.
- **Interdit** : des planches bien droites, un angle carré, une souche coupée.

### Ondelune, le monde des marées

![Ondelune : canal bordé de hautes maisons aux toits verts, cathédrale au fond](images/architecture/monde-ondelune.jpg)

*La mer montait chaque soir jusqu'aux toits.*

- **Matériaux** : `calcite`, `prismarine_bricks`, `dark_prismarine`, `polished_tuff`, toits `oxidized_cut_copper`.
- **Formes** : rez-de-chaussée fait pour être inondé, ligne d'eau visible sur les murs, clochers, vitraux bleus et verts.
- **Monument** : la cathédrale aux deux clochers.
- **Objet de mémoire** : une barque attachée à un balcon du deuxième étage.
- **Interdit** : du mobilier précieux au rez-de-chaussée, un toit plat.
- **En ruine, le fond de la mer est resté [Tsukanix]** : du corail et des éponges, comme si l'eau était passée par là. Les chiffres qui suivent sont [Proposé].
  - Deux coraux seulement : `tube_coral_block` (bleu) et `brain_coral_block` (rose), avec leurs branches. L'éponge est l'accent.
  - Vivants dans les cuvettes d'eau, blanchis partout ailleurs : dans le jeu, un corail qui ne touche pas l'eau meurt.
  - Par plaques, serrés sous la ligne de sel (4 blocs), rares jusqu'à 14 blocs, puis seulement dans les barques des toits.
  - Rien ne dépasse du sol sur le chemin du joueur. Outil : `fondDeMer()` dans `tools/hautaccord/fonddemer.js`.
  - Dans la carte de raid et de PVP, la Cathédrale engloutie, la même règle s'applique aux nefs (`seabed()` dans `CathedralPlan`) : jusqu'à la marque des eaux, 11 blocs au-dessus du sol. L'éponge y est toujours mouillée, car une éponge sèche boirait la marée. Le sol du cœur reste net, pour lire les attaques.

### Hautes-Brises, le monde sans sol

![Hautes-Brises : maisons de bois clair sur pilotis sous des voiles blanches et bleues](images/architecture/monde-brises.jpg)

*On apprenait à tomber avant d'apprendre à marcher.*

- **Matériaux** : `birch_planks`, `stripped_birch_wood`, `white_wool`, `light_blue_wool`, `weathered_cut_copper`.
- **Formes** : pilotis de 7 blocs ou plus, ponts suspendus, voiles tendues, moulins.
- **Monument** : le grand moulin porté par ses pilotis.
- **Objet de mémoire** : une échelle qui s'arrête à un bloc du sol.
- **Interdit** : un mur posé par terre, de la pierre lourde.

### Blancveille, le monde de l'hiver

![Blancveille : rue enneigée la nuit, toits très raides et lanternes bleues](images/architecture/monde-blancveille.jpg)

*Les morts restaient des voisins.*

- **Matériaux** : `deepslate_bricks`, `polished_deepslate`, `deepslate_tiles`, `packed_ice`, `soul_lantern`.
- **Formes** : petites maisons aux allures de mausolée, toits deux fois plus hauts que les murs, neige sur les corniches.
- **Monument** : le mausolée, éclairé de bleu.
- **Objet de mémoire** : une chaise vide à table.
- **Interdit** : une couleur vive, une rue bruyante.

### Midi, le monde du jour sans fin

![Midi : rue claire tendue de toiles, tour de guet percée d'yeux dorés](images/architecture/monde-midi.jpg)

*On y voyait venir un ami trois jours à l'avance.*

- **Matériaux** : `smooth_sandstone`, `white_terracotta`, `terracotta`, accent `gold_block`.
- **Formes** : murs épais, ouvertures rondes comme des yeux, cours à l'ombre, toiles tendues, toits plats.
- **Monument** : la tour de guet, avec son soleil captif au sommet.
- **Objet de mémoire** : un lit tourné dos à la fenêtre.
- **Interdit** : une fenêtre carrée sur la rue, un toit en pente.

### Colossie, le monde des géants

![Colossie : rue de maisons bâties dans des meubles géants, porte colossale au fond](images/architecture/monde-colossie.jpg)

*Les géants sont partis, leurs meubles sont restés.*

- **Matériaux** : `polished_andesite`, `andesite`, `spruce_planks`, `stripped_spruce_wood`, chaînes de fer.
- **Formes** : meubles géants devenus maisons, portes de 10 blocs avec une petite porte dedans, escaliers taillés dans les marches, échafaudages.
- **Monument** : la porte des géants.
- **Objet de mémoire** : une minuscule porte dans la grande.
- **Interdit** : un détail à l'échelle humaine sur la partie bâtie par les géants.

### Marge, le monde écrit

![Marge : rue de brique et de bois sombre, murs de livres et coupoles vertes](images/architecture/monde-marge.jpg)

*Ce qui n'était pas écrit n'avait pas eu lieu.*

- **Matériaux** : `bricks`, `dark_oak_planks`, `dark_oak_wood`, `bookshelf`, coupoles de cuivre vert.
- **Formes** : étages comme des rayonnages, échelles extérieures, coupoles, bougies.
- **Monument** : la coupole des pages.
- **Objet de mémoire** : un livre resté ouvert sur un pupitre.
- **Interdit** : une façade sans bois, un livre lisible qui parle de tiers ou de nombre de sorts.

### Cendreval, le monde de la guerre

![Cendreval : casernes aux toits bruns au milieu de collines brûlées](images/architecture/monde-cendreval.jpg)

*On n'y rêvait pas, on dormait.*

- **Matériaux** : `tuff_bricks`, `stone_bricks`, `mud_bricks`, `spruce_planks`, `coarse_dirt`, accents de fer.
- **Formes** : longues casernes, murs réparés avec des morceaux d'autres murs, tranchées devenues des rues.
- **Monument** : la caserne et sa tour de veille.
- **Objet de mémoire** : un potager dans une tranchée.
- **Interdit** : un ornement gratuit, un mur d'un seul matériau.

### Le monde sans nom, celui d'Ysaure

![Vue du ciel : les maisons blanches et lisses entourent la Tour de l'Accord](images/architecture/hautaccord-2.jpg)

*Des maisons bâties en attendant qu'elle dise à quoi ressemblait chez elle.*

- **Matériaux** : `white_concrete`, `smooth_quartz`, `calcite`. Rien d'autre.
- **Formes** : volumes simples et lisses, sans ornement. C'est la seule exception aux règles 9 à 14 et 19.
- **Monument** : aucun. La Tour de l'Accord en tient lieu.
- **Objet de mémoire** : un clou au mur, sans tableau.
- **Couture** : une seule pour tout le quartier, le cercle d'améthyste qui l'entoure.
- **À prévoir** : les couleurs reviennent à la fin de l'histoire. Les murs doivent pouvoir changer de matériau sans changer de forme.

---

## 6. Hautaccord

![Depuis une rue de Murval, la Tour de l'Accord apparaît entre les maisons](images/architecture/hautaccord-3.jpg)

La ville est la même dans chaque partie, et on ne peut pas la détruire. Son plan est dans [`histoire/mondes.md`](histoire/mondes.md).

- **La Tour de l'Accord** est la seule merveille. Onze contreforts montent le long de son pied, un par monde, chacun dans son matériau. Plus haut, tout devient clair et commun : c'est l'Accord, écrit dans la pierre. Sa couture d'améthyste monte jusqu'au sommet.
- **Onze rues droites** partent de la tour. Du bout de chacune, on doit la voir sans obstacle.
- **Un quartier, un style, un toit.** Aux frontières, les deux styles se mélangent sur deux ou trois maisons.
- **Le rempart change de matériau** en passant d'un quartier à l'autre.
- **Le relief** : les montagnes au nord, la mer au sud.
- **Repère de taille** : sur les images, la ville mesure environ 530 blocs de large et compte 570 maisons. C'est une base de travail, pas une taille décidée.
- **La ville est protégée, donc sans butin.** Les blocs précieux du décor sont permis, les coffres du décor restent vides ou fermés.

![Depuis la tour : l'arène de Liesse, les casernes de Cendreval et les toits verts d'Ondelune](images/architecture/hautaccord-4.jpg)

---

## 7. Les ruines

![Ruine de Sunpiercer : le même trou rond dans chaque mur, aligné jusqu'à la tour](images/architecture/ruine-1.jpg)

Une ruine d'Arcanum n'est pas un bâtiment usé. C'est un bâtiment **frappé par un sort**, et on doit deviner lequel avant d'entrer. Les douze ruines et leurs sorts sont dans [`histoire/monde-actuel.md`](histoire/monde-actuel.md).

1. **Bâtir le lieu entier**, avec toutes les règles d'habitation.
2. **Rejouer le sort** : une seule forme claire, répétée partout. Pour Sunpiercer, un même cylindre traverse tous les murs et pointe vers la tour.
3. **Montrer la matière touchée** : bord fondu, tranché net, gelé ou brûlé, sur 1 à 3 blocs.
4. **Faire tomber ce qui n'est plus porté**, et poser les gravats au pied, du côté où ils seraient tombés.
5. **Laisser passer le temps** : sable, mousse, arbres. Le temps adoucit tout sauf la trace du sort.
6. **Garder la tour lisible.** Elle est au centre, abîmée, et reste le point dominant.

Un sort de tier 3 détruit un bourg ou un fort. Un sort de tier 4 détruit une ville entière. Il reste toujours un chemin praticable jusqu'à la tour, et au moins un tiers des murs debout pour que le style se reconnaisse.

![La même ruine vue d'en haut : la trouée traverse le bourg jusqu'à la tour](images/architecture/ruine-2.jpg)

---

## 8. Les Héritiers

![Avant-poste des Héritiers : un échafaudage sombre posé sur une ruine, des pierres volées en cage au sommet](images/architecture/heritiers.jpg)

La secte ne construit pas, elle s'accroche. Son style est **le contraire du nôtre**.

- **Un parasite** : un échafaudage de bois sombre serré autour d'une ruine plus ancienne, qui reste visible dedans.
- **La couture arrachée** : là où le mur avait une cicatrice lumineuse, il n'y a plus qu'une entaille vide.
- **La cage** : les minerais volés sont enfermés au sommet, tous ensemble. C'est la seule lumière vive du lieu, et on la voit de loin.
- **Matériaux** : `dark_oak`, `spruce`, chaînes, toile noire et rouge.
- **Aucun objet de mémoire**, aucune fleur, aucun signe de vie familiale.
- **Tailles** : 25 à 40 blocs pour un avant-poste. Un quartier général occupe un monument entier, d'un des douze mondes.

---

## 9. Limites techniques

La beauté ne doit pas coûter la fluidité. Les règles complètes sont dans [`PROMPT-OPTIMISATION.md`](PROMPT-OPTIMISATION.md) et [`PROMPT-OPTIMISATION-CITE.md`](PROMPT-OPTIMISATION-CITE.md).

- **Cartes de raid et d'arène** : elles passent par `ArenaCanvas` et `ArenaPlan`. Une carte accepte **127 états de blocs différents au plus**, escaliers et dalles tournés compris. Compter sa palette avant de commencer.
- **Dimensions des cartes actuelles** : environ 200 blocs de côté et 54 à 78 de haut. Au-delà, mesurer d'abord.
- **Rien ne flotte par accident** : `settle()` retire les blocs sans appui. Déclarer avec `roots()` ce qui doit vraiment flotter.
- **Tout est reproductible** : bruit à graine fixe, aucun hasard sans graine.
- **Génération du monde** : le nombre de pièces coûte plus cher que leur taille. Préférer quelques grandes pièces à des centaines de petites, puis mesurer avec `CityGenBench`.
- **Blocs animés** (coffres, bannières, panneaux, cloches) : une bannière peut souvent devenir de la laine, un coffre un tonneau de décor en blocs simples. Viser moins de 10 par bâtiment.
- **Entités** : peu d'habitants, jamais de porte-armure ou de cadre en série pour décorer.
- **Eau et lave** : toujours bordées, jamais une source qui coule à la génération.
- **Lumière** : préférer quelques blocs lumineux bien placés à des centaines de torches.
- **Fichiers réservés** : `arena/*` appartient à l'équipe J. Demander avant d'y toucher.

---

## 10. Liste de contrôle

À recopier remplie dans la pull request. Une seule réponse « non » suffit pour revenir en arrière.

```text
[ ] Le lieu a un relief, un point dominant et un axe d'arrivée.
[ ] En silhouette noire, on reconnaît le bâtiment et son monde.
[ ] Chaque façade a trois plans de profondeur, et aucun mur nu ne dépasse 7 x 6.
[ ] La palette du monde est respectée : 1 dominant, 2 secondaires, 1 accent.
[ ] Les matériaux changent par plaques et par hauteur, pas au hasard.
[ ] On voit les trois âges et une seule couture.
[ ] Il y a un objet de mémoire, sans panneau pour l'expliquer.
[ ] Deux voisins ne sont pas identiques.
[ ] Le joueur sert de mesure : portes de 2, étages de 4, du petit au pied du grand.
[ ] L'intérieur visitable vaut l'extérieur.
[ ] Ruine : on devine le sort avant d'entrer. Héritiers : la couture est arrachée.
[ ] Moins de 127 états (carte), rien qui flotte par accident, graine fixe, temps mesuré.
[ ] Trois vues jointes : de loin, depuis la rue, de l'intérieur.
[ ] Rien n'est copié d'une autre œuvre.
[ ] Tsukanix a dit oui, si le lieu fait partie de l'histoire.
[ ] Ce qui n'a pas été vu en jeu est écrit clairement.
```

---

## 11. Les vidéos étudiées

**[Tsukanix]** a demandé d'étudier les 30 dernières vidéos de Minecraft de [Timtenth_Buildings](https://www.youtube.com/@timtenth_buildings8113) pour viser la même grandeur et le même niveau de détail, avec notre propre style.

**Ce qui a été fait, exactement** : les 30 vidéos ont été ouvertes le 24 décembre 2026. Claude a regardé des images prises du début à la fin de chacune : une dizaine par vidéo courte, et 15 à 50 environ pour les trois longues. Elles n'ont pas été regardées en continu, et le son n'a pas été écouté.

**Ce qu'on en retient** : des méthodes, pas des formes. Le relief avant les murs, un seul monument qui domine, un tapis serré de maisons sous une même couleur de toit, des modèles qu'on décline, des ponts qui relient, des intérieurs aussi grands que les façades, et la brume pour donner la distance.

**Ce qu'on ne prend pas** : aucun plan, bâtiment, nom ou image. La couture, les trois âges, l'objet de mémoire et les douze styles viennent de l'histoire d'Arcanum.

<details>
<summary>Les 30 vidéos, de la plus récente à la plus ancienne</summary>

| | Date | Sujet (décrit par nous) |
| --- | --- | --- |
| 1 | 2026-12-15 | [Nouvelle partie du grand projet](https://www.youtube.com/watch?v=AB_EspNTs3E) |
| 2 | 2026-12-05 | [Grand projet](https://www.youtube.com/watch?v=T7yQQtbgbCM) |
| 3 | 2026-12-04 | [Royaume en 1300 heures (longue)](https://www.youtube.com/watch?v=HRiYA2Ptbw4) |
| 4 | 2026-11-30 | [Grand royaume antique](https://www.youtube.com/watch?v=WYsFf1CQyuw) |
| 5 | 2026-11-25 | [Idées de maisons médiévales](https://www.youtube.com/watch?v=NB3CB6jjIM0) |
| 6 | 2026-11-17 | [25 modèles de temples](https://www.youtube.com/watch?v=yMSPWzGPAEc) |
| 7 | 2026-11-13 | [Grand projet](https://www.youtube.com/watch?v=-9kS1Ub1SEg) |
| 8 | 2026-10-01 | [Constructions avec shaders](https://www.youtube.com/watch?v=WHF4B9lHGvc) |
| 9 | 2026-09-27 | [Forteresse en 60 heures](https://www.youtube.com/watch?v=BnexczX4dJ8) |
| 10 | 2026-09-25 | [Constructions avec shaders](https://www.youtube.com/watch?v=fwaa5RGm2Ak) |
| 11 | 2026-09-21 | [Royaume marin d'Asie de l'Est](https://www.youtube.com/watch?v=RkUJk1zh2Sk) |
| 12 | 2026-09-15 | [Temple d'Asie de l'Est](https://www.youtube.com/watch?v=b67cSmQvLpc) |
| 13 | 2026-09-11 | [Constructions avec shaders](https://www.youtube.com/watch?v=GnxwFOlacVE) |
| 14 | 2026-09-03 | [Royaume antique en 500 heures](https://www.youtube.com/watch?v=GCYyy5cs-AE) |
| 15 | 2026-09-02 | [Maisons du désert](https://www.youtube.com/watch?v=9ZgjlXCH2Oo) |
| 16 | 2026-08-12 | [Cité d'inspiration égyptienne](https://www.youtube.com/watch?v=3j5yJqVzihc) |
| 17 | 2026-07-23 | [Village transformé](https://www.youtube.com/watch?v=4WX5gH1yoAg) |
| 18 | 2026-07-01 | [Village transformé en ville médiévale](https://www.youtube.com/watch?v=pnrFmd89WnY) |
| 19 | 2026-06-02 | [Ville du désert de science-fiction](https://www.youtube.com/watch?v=JcPbydm8A8s) |
| 20 | 2026-05-29 | [Très grand vaisseau (longue)](https://www.youtube.com/watch?v=SLshNWUwQdg) |
| 21 | 2026-05-17 | [Ville dans la forêt](https://www.youtube.com/watch?v=ZYTBczyA-7Y) |
| 22 | 2026-03-30 | [Babylone](https://www.youtube.com/watch?v=Stci_EEmBsE) |
| 23 | 2026-02-08 | [Royaume du ciel](https://www.youtube.com/watch?v=9lfmd5rGlWQ) |
| 24 | 2026-01-20 | [Petite pyramide](https://www.youtube.com/watch?v=YIBdDRpjrf4) |
| 25 | 2026-01-12 | [Empire antique](https://www.youtube.com/watch?v=qixiyIlZ2bw) |
| 26 | 2025-12-26 | [Cité en 600 heures (longue)](https://www.youtube.com/watch?v=ehZiWnOFh5w) |
| 27 | 2025-12-16 | [Temple maya transformé](https://www.youtube.com/watch?v=p8ck4-qI3Kg) |
| 28 | 2025-12-05 | [Intérieur de pyramide](https://www.youtube.com/watch?v=ybC06tsMngI) |
| 29 | 2025-11-24 | [Château](https://www.youtube.com/watch?v=tiBnG_ZLM0A) |
| 30 | 2025-11-14 | [Port](https://www.youtube.com/watch?v=ixvgMr_QSSo) |

</details>

Les cartes déjà bâties dans le mod restent de bonnes références de volume, en captures du jeu : [citadelle](images/citadelle.jpg), [cathédrale](images/cathedrale.jpg), [forge](images/forge.jpg), [bibliothèque](images/bibliotheque.jpg), [temple](images/temple.jpg), [nécropole](images/necropole.jpg).

---

## 12. Refaire ou ajouter une image

Les images sont calculées par trois fichiers : le moteur, les pièces d'architecture et les scènes. Changer une palette ou une maison, puis relancer, met toutes les images à jour.

```text
cd tools/architecture
node rendre.mjs                      toutes les scènes (Playwright et Chromium nécessaires)
node rendre.mjs monde-midi ruine     seulement celles-là
python3 finir.py                     réduit, légende et range dans docs/images/architecture (Pillow nécessaire)
```

- `batir.js` contient les palettes des mondes (`KIT`), leurs maisons (`HOUSE`) et leurs monuments (`MONUMENT`). C'est aussi un exemple de code pour suivre ces règles.
- Une image ajoutée ici est toujours une création du projet. On ne dépose jamais la capture d'un autre créateur : on met un lien.
