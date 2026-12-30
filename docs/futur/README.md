# Le futur d’Arcanum

> **TL;DR (EN)**: roadmap after `0.3.0`. Chapter 1 ships as 1.0 with weapon skill trees, jobs, a map and all weapons; chapter 2 (other worlds) comes after. **The 1.0 content (weapons, trees, jobs, map) is coded, see [`../guide/14-armes-metiers-et-carte.md`](../guide/14-armes-metiers-et-carte.md); chapter 2 is not, and needs Tsukanix's approval.** Rules: [`../REGLES-DEVELOPPEMENT.md`](../REGLES-DEVELOPPEMENT.md).

Le plan tient en deux chapitres. Le chapitre 1 est l’histoire actuelle, enrichie d’armes magiques, d’arbres de compétences et de métiers. Le chapitre 2 envoie le joueur dans les autres mondes, un par un, pour arrêter la crue.

**[Tsukanix]** : Tsukanix l’a décidé. **[Proposé]** : Claude l’a proposé, Tsukanix ne s’est pas encore prononcé. **Codé le 27 décembre 2026, à la demande de Tsukanix : les armes, les arbres, les métiers, la mana, la carte et la barre du haut** ([guide](../guide/14-armes-metiers-et-carte.md)), en une seule fois au lieu des étapes 0.4 à 0.6. Le chapitre 2 n’est pas codé.

| Fichier | Ce qu’on y trouve |
| --- | --- |
| [`armes-et-arbres.md`](armes-et-arbres.md) | les classes, les quatorze armes, le bouclier, les métiers, la mana, le bâton et la baguette |
| [`carte-et-orientation.md`](carte-et-orientation.md) | la carte (M), la barre du haut, les quêtes suivies |
| [`../histoire/chapitre-2.md`](../histoire/chapitre-2.md) | l’entité, les portails, la puissance qui repart de zéro, les runes, les gemmes, les douze mondes |
| [`mods-existants.md`](mods-existants.md) | les autres mods : lesquels essayer, intégrer ou éviter |
| [`../REGLES-DEVELOPPEMENT.md`](../REGLES-DEVELOPPEMENT.md) | **les règles à suivre** pendant le développement |

## La feuille de route

**[Tsukanix]** La 1.0 contient le chapitre 1, les arbres, les métiers et toutes les armes. Braséane et les autres mondes viennent après. **[Proposé]** Le découpage en étapes et leurs conditions.

```mermaid
flowchart TB
  v03["0.3 Jouer et stabiliser"] -->|"la quête se finit sans blocage"| v04["0.4 La carte, la barre et le confort"]
  v04 -->|"on trouve toujours où aller sans menu"| v05["0.5 L'épée, le katana et le bouclier"]
  v05 -->|"le katana est aussi magique que le bâton"| v06["0.6 Toutes les armes et les métiers"]
  v06 -->|"deux armes ne se jouent jamais pareil"| v10["1.0 La sortie du chapitre 1"]
  v10 -->|"des inconnus finissent le chapitre 1 sans aide"| v11["1.1 Le premier portail et Braséane"]
  v11 -->|"Braséane est fluide et donne envie d'en voir un autre"| v12["1.2 Murval, l'épreuve du moule"]
  v12 -->|"repartir de zéro amuse encore, et coûte moins de travail"| v13["1.3 et suivantes : un monde à la fois"]
  v13 -->|"les onze Échos sont vaincus"| v20["2.0 La fin de la crue"]
```

La phrase sur chaque flèche est la condition à remplir avant l’étape suivante.

## Ce que Tsukanix doit encore trancher

La réponse après chaque question est la recommandation de Claude, pas une décision.

1. **Combien de sorts dans une baguette ?** Un seul, de tiers 1 ou 2. On en porte plusieurs pour varier, comme les bâtons.
2. **« Celui qui écoute » et ses Échos ?** À valider : c’est le cœur de l’histoire du chapitre 2.
3. **La magie survit-elle à la fin de la crue ?** Oui : la crue ne monte plus, et ce qu’elle a donné reste.
4. **Mourir dans un monde ramène-t-il à la maison ?** Non, sinon mourir serait la sortie la plus rapide.
5. **Les élytres dans les nouveaux mondes ?** Fermées jusqu’à la victoire sur l’Écho du monde.
6. **Refaire son arme à chaque monde, ou la retremper ?** La retremper : la même arme prend la nouvelle matière et garde son sort et ses runes.
7. **Les armes contre les monstres des mondes ?** Dégâts complets si l’arme est infusée, moitié sinon. Aujourd’hui, toute arme y fait moitié moins mal.
8. **Les arbres, runes et gemmes en PVP ?** Éteints au début, comme les reliques.

## Les étapes en détail

Chaque étape finit par une version que l’on peut jouer. On ne commence pas la suivante tant que sa condition n’est pas remplie.

### 0.3 : jouer et stabiliser

Personne n’a encore joué la quête entière, ni un raid complet à plusieurs. C’est le plus grand risque du projet, avant toute nouveauté.

- Jouer du réveil dans la tour jusqu’à l’Arbre du monde, et noter ce qui bloque ou ennuie.
- Jouer un raid et une partie PVP à au moins deux vraies personnes.
- Fusionner les demandes en attente (81 à 84), quand Tsukanix le décide.
- Corriger ce que Tsukanix rapporte, puis mesurer la fluidité en plein écran et à plusieurs.

### 0.4 : la carte, la barre et le confort

- La carte sur M, la barre du haut et le journal où l’on choisit ses quêtes.
- Essais avec Sodium, Lithium et Iris, et corrections.
- Recettes et infusion visibles dans JEI.
- Un reliquaire, pour ne plus porter les reliques dans l’inventaire.
- Les dix premières minutes : comprendre la mana, la parade et le grimoire sans lire de guide.

### 0.5 : l’épée, le katana et le bouclier

- Une arme du jeu et une nouvelle, complètes : enchaînement, élément, attaque spéciale, fusion, arbre et sortilège.
- Le bouclier et ses coups, le niveau global et la nouvelle mana.
- La parade, l’esquive et la règle des dégâts ouvertes aux armes.
- Tsukanix les essaie avant qu’on fasse les douze autres armes.

### 0.6 : toutes les armes et les métiers

- D’abord la mêlée : dague, épée et hache à deux mains, hache, masse, lance.
- Puis la distance : trident, arc, arc court, arc long, arbalète, baguette magique.
- Les six métiers, sur le même squelette d’arbre.
- Écran des arbres, textes dans les trois langues, équilibrage face aux sorts et aux raids.

### 1.0 : la sortie du chapitre 1

- Une licence choisie, une page de téléchargement, des captures et une vidéo.
- Vérifier nos droits sur chaque musique et chaque image avant de publier.
- Une partie complète sans blocage, sur un serveur, avec des gens qui ne connaissent pas le mod.
- Les armes en PVP peuvent suivre, avec leurs propres chiffres. `arena/` appartient à l’équipe J : à décider avec elle.

### 1.1 : le premier portail et Braséane

- Les fondations du chapitre 2 : portail, rang des mondes, runes, gemmes et leur page dans le menu du bâton.
- Braséane complète, du premier Cuivre-suie au Grand Froid.
- La fluidité mesurée avec une dimension de plus, seul et à plusieurs.

### 1.2 : Murval, l’épreuve du moule

- Le deuxième monde montre si la remise à zéro marche une seconde fois sans lasser.
- On compare le travail demandé avec celui de Braséane, puis on fixe le rythme des suivants.

### 1.3 et suivantes : un monde à la fois

- Neuf mondes, de Haute-Sève à Cendreval. Chaque version en ajoute un et se joue tout de suite.

### 2.0 : la fin de la crue

- Le monde sans nom, le combat contre Celui qui écoute, et la vraie fin.

## Gardé pour le chapitre 2

**[Tsukanix, 28 décembre 2026]** Deux idées acceptées, à ne pas coder avant l'arrivée du chapitre 2 et du nouveau monde.

- **Les rêves du joueur.** Dormir peut mener dans un petit rêve, fait de ce que le joueur a vécu. Selon la nuit, une récompense ou un cauchemar.
- **Les sorts à deux.** Deux joueurs lancent chacun leur sort en même temps, et un troisième sort, secret, en naît.

## Gardé pour plus tard

Ces idées sont bonnes mais n’ont pas leur place avant la 1.0. Tsukanix peut remonter celle qu’il faut.

- **Des attaques de la secte** contre un convoi ou un quartier, que l’on peut repousser.
- **Des contrats courts** chez les donneurs de quêtes de la tour.
- **Un atelier à soi** dans Hautaccord, avec sa table, son Bassin et ses trophées de raid.
- **Un bestiaire** dans le grimoire, rempli en battant les 36 monstres des mondes.
- **Des saisons PVP**, avec un classement entre amis.

De nouveaux sorts de bâton n’y sont pas : il y en a déjà 59, et les fusions en renouvellent déjà l’usage.
