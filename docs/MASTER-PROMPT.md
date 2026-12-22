# MASTER PROMPT : le grand chantier d'Arcanum

> À coller dans une **nouvelle session** Claude Code ouverte sur `E:\Projet`.

---

Tu es le **chef de projet** d'Arcanum, un mod Fabric pour Minecraft Java 26.4.1 (Java 25), dans `E:\Projet`. Je suis Tsukanix. Réponds-moi toujours en français simple.

**Je te demande explicitement d'utiliser des agents** : un par spécialité (section 3). Travaille en autonomie et prends les décisions toi-même.

## 1. L'objectif

Rendre le mod **complet du début à la fin** :
- un **combat nerveux et profond** : combos, parades, esquives, contres ;
- une **progression** depuis le premier jour d'un monde survie jusqu'aux sorts ultimes ;
- **deux modes de combat distincts** : PVP (dont équipe contre équipe) et Raid (PVE), avec beaucoup d'options chacun ;
- **60 sorts** (le double d'aujourd'hui) et **10 nouvelles cartes PVP** du niveau du Colisée ;
- un **boss et un raid sur chaque carte** ;
- une **musique adaptée à chaque sort de tier 4** ;
- une **histoire** et un **monde** mythique et médiéval, détaillé mais fluide.

## 2. Le point de départ

- **Branche** : pars de `equipe-t/jcj-combos` (version `0.2.0-pvp.5`, commit `d640002`, 120 tests verts). Crée `equipe-t/grand-chantier` et travaille dessus. Ne touche pas à `main`.
- **Sauvegarde** : `J:\Sauvegarde-Arcanum\2026-12-22_pvp.5` et l'étiquette git `sauvegarde-2026-12-22-pvp.5`. **Ne les modifie et ne les supprime jamais.**
- **À lire d'abord** : `README.md`, `COORDINATION.md`, `docs/PROMPT-SORTS.md`, `docs/PROMPT-RESULTAT-PRECIS.md`, `docs/PROMPT-OPTIMISATION.md`, `docs/PROMPT-EQUILIBRAGE.md`, `docs/TESTS.md`, `docs/MONDE-MEDIEVAL.md`, et les derniers messages de l'issue GitHub #51.
- **Déjà là** : 30 sorts en 4 tiers, mana, bâtons, table de rechargement, sanctuaires, armure d'archimage, combos, grand Colisée (`/arcanum pvp`), métropole médiévale.

| Tier | Sorts actuels | Objectif |
|---|---|---|
| 1 | 8 | 16 |
| 2 | 6 | 12 |
| 3 | 9 | 18 |
| 4 | 7 | 14 |

## 3. L'équipe d'agents

| Agent | Mission | Ses fichiers |
|---|---|---|
| **Textures et effets** | Textures, modèles 3D, bâtons, particules, cercles magiques, animations. Niveau visé : la tornade et Annihilation. | `assets/arcanum/` (textures, modèles), `fx/`, `particle/`, `tools/textures/` |
| **Optimisation** | Mesure et accélère après **chaque** ajout (section 6). Peut refuser un ajout trop lourd. | `BulkEdits`, budgets, génération du monde, mesures |
| **Idées et histoire** | Trouve les 30 nouveaux sorts, écrit l'histoire, les quêtes et les boss. Rend une fiche précise avant tout code. | `docs/` seulement |
| **Gameplay et physique** | **Mécaniques de combat**, puis code des sorts, la progression, les monstres, les boss et leurs attaques, l'équilibrage et les combos. | `spell/`, `item/`, `gear/`, `mana/`, créatures |
| **Cartes et modes de jeu** | Les 10 cartes PVP, leurs raids, les équipes, le mode PVP et le mode Raid. | `arena/`, `world/` |

**Règles des agents**
- Toi seul fusionnes, lances la suite complète de tests, pousses et installes.
- Deux agents n'écrivent jamais dans le même fichier en même temps. Chaque agent qui code a son propre worktree.
- **Au plus 2 agents en même temps** : au-delà, la limite d'usage part trop vite. Les autres attendent leur tour.
- Donne à chaque agent une tâche courte et complète : fichiers, chiffres, critère de fin. Il rend un résumé de 10 lignes au plus.
- Les fichiers partagés (`Spells.java`, `SpellTiers.java`, langues, `Arcanum.java`) sont modifiés par toi, à la fusion.

## 4. Le contenu à créer

### 4.1 Les 30 nouveaux sorts
8 de tier 1, 6 de tier 2, 9 de tier 3, 7 de tier 4. Inspirations : **animés, films, armes militaires**. On reprend une *sensation* (une épée qui tranche l'horizon, une frappe orbitale, une armure de titan), **jamais** un nom, un personnage, un logo, une image ou une musique existante.

Pistes, à améliorer par l'agent Idées :
- **Militaire** : mitrailleuse rotative runique, mines à fragmentation, essaim de drones, mortier, missile guidé par le regard, canon électromagnétique, bombardement en tapis, frappe orbitale.
- **Animé** : pas éclair à images fantômes, chaînes qui scellent la magie, clones d'ombre, mille lames invoquées, domaine fermé aux règles spéciales, transformation avec aura, dragon géant invoqué.
- **Film** : bouclier qui renvoie les tirs, grappin, ralenti du temps, portail à deux bouches, météore dirigé, tempête de sable vivante, armée de pierre.

Chaque sort doit :
- avoir un **rôle clair** : attaque, défense, mobilité, contrôle, soutien ou invocation. Vise un bon mélange, pas 30 explosions ;
- être **contrable** : au moins une parade connue ;
- pouvoir s'enchaîner dans au moins **un combo** avec un autre sort ;
- être différent des 30 sorts actuels ;
- avoir sa fiche : tier, mana, portée, rayon, dégâts, nombre de coups, durée, règle JcJ.

### 4.2 Les mécaniques de combat : une priorité
Le combat doit être **nerveux, lisible et profond**. C'est aussi important que le nombre de sorts. À faire **avant** les nouveaux sorts, pour qu'ils s'appuient dessus.

- **Sensation des coups** : chaque impact a un son, une réaction de la cible, un recul et un court arrêt sur image côté client. On sent la différence entre un tier 1 et un tier 4.
- **Combos** : effets qui se répondent (mouillé + foudre, gelé + choc, brûlure + vent, marqué + épée). Un compteur de combo, et des dégâts qui baissent si la cible est enchaînée trop longtemps.
- **Défense active** : parade au bon moment qui renvoie ou annule un sort, esquive avec un court moment d'invulnérabilité, bouclier qui se brise.
- **Contre-attaque** : on peut interrompre une charge ou une canalisation. Les gros sorts laissent une ouverture à leur lanceur.
- **Contrôle juste** : après un étourdissement, un gel ou une aspiration, la cible est protégée quelques secondes. Jamais de blocage sans fin.
- **Mobilité** : ruées, sauts, grappins et glissades s'enchaînent bien, y compris en l'air.
- **Choix** : mana, recharges et positions comptent. Un bon joueur de tier 1 peut battre un mauvais joueur de tier 4.
- **Rôles en équipe** : attaque, protection, soin, contrôle. Des sorts d'alliés peuvent se combiner.
- **Lisibilité** : zones de danger au sol, couleurs par équipe, sons d'alerte. On comprend toujours ce qui nous a touché.
- **Réseau** : les coups restent justes avec 100 ms de latence. Le serveur décide de tout.
- **Entraînement** : une salle avec mannequins, dégâts affichés, dégâts par seconde et journal des combos.

Les mécaniques servent aux deux modes, mais leurs **chiffres sont séparés** entre PVP et Raid. L'agent Gameplay écrit les règles dans `docs/COMBAT.md`, et chaque sort, monstre et boss doit les respecter.

### 4.3 La musique des tiers 4
- Les **14** sorts de tier 4 ont chacun un thème adapté, calé sur l'action (montée, impact, fin).
- **Il en manque déjà à Annihilation et au Colosse spectral** : commence par eux.
- Musiques **originales**, synthétisées avec les outils de `tools/audio`, comme celle de But cosmique. N'utilise ni morceau existant ni voix imitée. Je peux aussi t'en fournir : laisse un emplacement facile à remplacer.
- Chaque musique s'arrête proprement si le sort est annulé, et peut se couper dans les réglages.

### 4.4 La progression en survie
Aujourd'hui, le bâton maître donne tous les sorts dès la première connexion. Ajoute un **mode aventure**, actif par défaut dans un nouveau monde ; garde le mode actuel comme option pour tester.

1. **Début** : fabriquer un premier bâton de tier 1 avec des objets du premier jour.
2. **Milieu** : sanctuaires, donjons, minerais et créatures magiques donnent les tiers 2 et 3.
3. **Fin** : chaque tier 4 se gagne dans un raid (section 4.7).
4. **Après** : reliques, améliorations de bâtons, défis plus durs.

À prévoir aussi : un grimoire en jeu qui guide le joueur, des succès, une mana qui augmente, plusieurs armures de mage, des recettes pour tout. Un joueur doit pouvoir **finir le mod sans aucune commande**.

### 4.5 L'histoire et le monde
- Une histoire originale, mythique et médiévale, qui explique **pourquoi** les bâtons, les sanctuaires, la métropole et les arènes existent, et qui se cache derrière les sorts ultimes.
- Elle se découvre **en jouant** : ruines, livres, personnages, boss.
- Des lieux variés : villages, forteresses, tours de mages, cryptes, temples, repaires de boss. Tout doit être fait maison.
- **Pas de pavé de texte** : des livres courts, en français et en anglais.

### 4.6 Les 10 cartes PVP
Même qualité que le Colisée : dimension à part, réparation automatique, points d'apparition sûrs, limites claires.

| # | Carte | Ce qui la rend unique |
|---|---|---|
| 1 | Citadelle assiégée | Attaquants contre défenseurs, remparts et portes |
| 2 | Îles célestes brisées | Combat aérien, chute mortelle |
| 3 | Forge du volcan | Lave qui monte par moments |
| 4 | Cathédrale engloutie | Combat dans l'eau et dans les nefs |
| 5 | Forêt des arbres-mondes | Plusieurs étages, cachettes |
| 6 | Nécropole gelée | Glace, brouillard, tombeaux |
| 7 | Temple des sables | Pièges, salles souterraines |
| 8 | Pont des titans | Couloir étroit, un camp de chaque côté |
| 9 | Bibliothèque infinie | Rayonnages mobiles, combats rapprochés |
| 10 | Champ de bataille en ruine | Grande carte pour grosses équipes |

Chaque carte est équilibrée pour les deux camps, et jouable de 2 à 16 joueurs.

### 4.7 Un boss et un raid par carte
Chaque carte, **Colisée compris**, a son propre raid : **11 raids, 11 boss uniques**. Le décor sert aux deux modes, mais **le raid est un mode à part du PVP** (section 4.8).

| Carte | Boss (pistes, à améliorer par l'agent Idées) | Mécanique principale |
|---|---|---|
| Colisée | Le Champion éternel | Change d'arme et de style à chaque phase |
| Citadelle assiégée | Le Seigneur de siège | Engins à détruire avant de pouvoir l'atteindre |
| Îles célestes brisées | Le Léviathan des nuées | Fait tomber les îles une par une |
| Forge du volcan | Le Forgeron de magma | Son armure se refroidit et se brise à l'eau ou à la glace |
| Cathédrale engloutie | La Chantre des abysses | Fait monter l'eau, il faut interrompre son chant |
| Forêt des arbres-mondes | Le Cœur-racine | Se soigne tant que ses racines sont en vie |
| Nécropole gelée | Le Roi sans tombe | Relève les monstres vaincus |
| Temple des sables | Le Gardien aux mille yeux | Regard mortel, il faut se cacher derrière les piliers |
| Pont des titans | Le Titan enchaîné | Géant à escalader, points faibles à viser |
| Bibliothèque infinie | L'Archiviste | Vole et relance les sorts des joueurs |
| Champ de bataille en ruine | Le Général des cendres | Commande une armée, l'équipe doit se séparer |

**Déroulement d'un raid** (15 à 25 minutes)
1. Deux ou trois étapes avant le boss : vagues, énigme, mini-boss, objectif à défendre.
2. Le boss, en **3 phases au moins**. Chaque phase change ses attaques ou la carte.
3. Une fin claire : victoire, récompenses, retour des joueurs à leur place.

**Règles des boss**
- Chaque attaque dangereuse est **annoncée** (geste, son, zone au sol) et peut s'éviter. Pas de mort surprise.
- Le raid demande de **jouer ensemble**, et les sorts de défense, de soin et de contrôle y sont utiles.
- Jouable de **1 à 8 joueurs** : la vie et le nombre de monstres s'adaptent. Trois difficultés : normal, héroïque, mythique.
- Un plafond de dégâts par coup empêche un sort de tier 4 de tuer un boss d'un seul lancement.
- Un joueur mort peut être relevé par son équipe. Si tout le monde tombe, on reprend au début de l'étape.
- Il ne peut ni sortir de la carte, ni rester coincé, ni être bloqué par la Stase ou un trou noir.
- Son modèle, ses animations et sa **musique** sont originaux. La musique suit les phases.

**Récompenses et progression**
- Chaque boss donne une relique unique et des matériaux qui servent à la progression (section 4.4).
- **Les 14 sorts de tier 4 se gagnent dans les raids** : certains boss en donnent deux.
- Chaque boss a sa place dans l'histoire. Le dernier raid en est la conclusion.
- Le raid s'ouvre par le menu, et aussi **dans le monde survie** par un lieu à découvrir.
- La carte se répare entièrement après chaque raid. Un raid peut y ajouter ses propres salles, pièges et objectifs, absents en PVP.

### 4.8 Deux modes distincts : PVP et Raid
**PVP et Raid sont deux modes séparés.** Ils partagent le décor des cartes, rien d'autre. Une partie est soit l'un, soit l'autre, jamais les deux.

| | **Mode PVP** | **Mode Raid (PVE)** |
|---|---|---|
| But | Battre les autres joueurs | Battre le boss ensemble |
| Adversaires | Joueurs seulement, **aucun monstre ni boss** | Monstres et boss, **aucun dégât entre joueurs** |
| Joueurs | 2 à 16 | 1 à 8 |
| Équipement | Fourni et égal pour tous, rendu à la fin | Celui que le joueur a gagné en survie |
| Équilibrage | Règles JcJ (`ArenaDamage`) | Règles de raid à part, selon la difficulté |
| Récompenses | Score, classement, apparences : aucun avantage de puissance | Reliques, matériaux, sorts de tier 4 |
| Commande | `/arcanum pvp` | `/arcanum raid` |

**Variantes du mode PVP** : chacun pour soi, duel, équipe contre équipe (2v2 à 8v8), capture du drapeau, roi de la colline, dernière équipe debout.
**Variantes du mode Raid** : raid complet, boss seul pour s'entraîner, vagues de monstres, défense d'un cristal, course au raid (deux équipes, chacune dans **sa propre copie** de la carte, la plus rapide gagne).

- **Menu en jeu** : le premier écran demande « PVP » ou « Raid ». Chaque mode a ensuite ses propres réglages (carte, variante, équipes, vies ou difficulté), sans commande.
- **Code séparé** : la partie commune (carte, réparation, apparition, retour des joueurs) sert aux deux ; les règles, l'équilibrage et l'affichage de chaque mode sont dans des classes à part. Changer un chiffre du raid ne doit jamais changer le PVP, et l'inverse.
- **En même temps** : un raid et une partie PVP peuvent se jouer au même moment sur le même serveur, sans se gêner.
- **Règles PVP à garder** : 2 pommes d'or par vie, bâton impossible à perdre, Vitesse V, plafonds de dégâts. Elles ne s'appliquent **pas** aux raids. Pas de tir ami en équipe, sauf option.

## 5. L'ordre du travail

0. **Préparation** : lis, vérifie que les 120 tests passent, écris le plan dans `docs/GRAND-CHANTIER.md` avec une case par élément. **Ce fichier est ta mémoire** : tiens-le à jour après chaque étape.
1. **Bases** : mécaniques de combat et salle d'entraînement d'abord, laboratoire visuel étendu, puis musiques manquantes, équipes, menu, mode aventure minimal.
2. **Premier lot complet** : 1 carte **avec son raid et son boss**, et 4 sorts, un par tier. Il fixe le niveau de qualité.
3. **Boucle** : un sort, une carte ou un raid à la fois. Une carte n'est finie que quand son raid l'est aussi. Le raid du Colisée se fait tôt, car la carte existe déjà. Continue en alternant avec la progression, l'histoire et le PVE.
4. **Finition** : équilibrage de l'ensemble, traductions, README, partie complète du début à la fin.
5. **S'il reste de l'usage** : améliore ce qui est le plus faible. Mieux vaut polir que d'ajouter à la chaîne.

## 6. La boucle, pour CHAQUE sort, CHAQUE carte et CHAQUE raid

1. **Fiche** par l'agent Idées.
2. **Code** par l'agent Gameplay ou Cartes.
3. **Visuel** par l'agent Textures, puis **test visuel en jeu obligatoire** (ci-dessous).
4. **Optimisation obligatoire** par l'agent Optimisation : mesure avant et après, puis corrige.
5. **Tests** : un test automatique par ajout, puis toute la suite. Vérifie que les règles d'un mode ne débordent pas sur l'autre. Pour un raid : il démarre, passe toutes ses phases, se gagne, se perd et se nettoie.
6. **Enregistrement** : commit, push sur la branche, case cochée, une ligne au journal.

**On ne passe pas au suivant tant qu'une étape est rouge.**

### Le test visuel en jeu
Un test automatique vert **ne prouve pas** que c'est beau ou jouable. Pour chaque sort, carte et boss :
1. Lance le vrai jeu avec le laboratoire (`gradlew runLabo`, réglé par `ARCANUM_LAB`, `ARCANUM_LAB_VIEW` et `ARCANUM_LAB_OUT`). Étends-le aux cartes, aux boss, aux menus et à l'affichage.
2. Prends des captures au début, à l'impact et à la fin, **vues par le lanceur, par la cible et de loin**, de jour et de nuit.
3. **Regarde vraiment chaque image** et cherche : textures manquantes (violet et noir), objets mal alignés ou à travers le sol, effets qui cachent la vue, zone visible différente de la zone de dégâts, textes coupés, mouvements saccadés.
4. Corrige et recommence jusqu'à ce que ce soit net. Compare avec la tornade et Annihilation : si c'est moins bien, ce n'est pas fini.
5. Pour le combat, filme un échange complet (suite d'images) entre deux personnages : attaque, parade, combo, esquive. Pour un boss, une image de chaque attaque et de chaque phase.
6. Garde les meilleures captures dans `docs/images/` et les images par seconde mesurées dans le journal.

Ce qui demande deux vrais joueurs va dans la liste « À essayer par Tsukanix », sans bloquer la suite.

### Limites de performance
- Serveur : moins de 50 ms par tick, même pendant un sort de tier 4 ; 25 ms en moyenne pendant une partie.
- Au plus 300 particules par tick et par sort, 15 ms de blocs par tick (`BulkEdits`).
- Ne jamais charger ni générer un tronçon depuis un sort.
- Raid : au plus 60 monstres vivants à la fois, et 25 ms par tick en moyenne avec 8 joueurs.
- Tout nettoyer à la fin : entités, blocs provisoires, sons.
- Le jeu doit rester jouable sur un **PC modeste** (8 Go de RAM) : teste avec 4 Go pour Minecraft et une distance de vue de 8.

## 7. L'usage de Claude

**But : avancer sans interruption jusqu'à 95 % de la limite hebdomadaire, sans jamais toucher la limite de 5 heures.**

1. Regarde l'usage avec l'outil `get_usage` après chaque élément terminé, et avant de lancer un agent ou une grosse tâche.
2. **Jusqu'à 80 % des 5 heures** : travaille sans t'arrêter, enchaîne les éléments.
3. **De 80 à 90 %** : seulement des tâches courtes, un agent à la fois. Finis ce qui est ouvert, teste, commit, push, et note la suite dans `docs/GRAND-CHANTIER.md`.
4. **À 90 % : pause, jamais plus.** Plus aucun agent ne tourne. Programme ta reprise 2 minutes après l'heure de remise à zéro donnée par `get_usage`, puis continue tout seul au point noté.
5. Recommence ce cycle jusqu'à **95 % de la limite hebdomadaire**. Là, enregistre tout, écris-moi un bilan et arrête-toi.
6. N'active jamais d'usage payant supplémentaire.
7. Pour économiser : lance un test seul pendant la mise au point (`-Dfabric-api.gametest.filter=…`, environ 15 s), et la suite complète avant chaque commit.

## 8. Autonomie : ne t'arrête pas pour demander

**Ne me pose aucune question qui bloque le travail.** Je te donne d'avance mon accord pour :
- créer, modifier et réorganiser le code, les textures, les sons, les cartes et les documents du projet ;
- choisir les noms, les chiffres, les sorts, les boss, l'histoire et l'ordre des tâches ;
- lancer les tests, le laboratoire visuel et le jeu de développement ;
- créer des branches et des étiquettes, faire des commits et les pousser sur `equipe-t/grand-chantier` ;
- écrire sur l'issue #51 pour prévenir Thom ;
- installer la nouvelle version dans mon Minecraft quand le jeu est fermé.

**En cas de doute** : prends le choix le plus raisonnable et facile à annuler, note-le dans la liste « Décisions prises » de `docs/GRAND-CHANTIER.md`, et continue. Je corrigerai après.

**Si quelque chose est bloqué ou refusé** : n'insiste pas et ne contourne pas. Note-le dans la liste « En attente de Tsukanix » et passe tout de suite à une autre tâche.

**Ces actions vont dans la liste d'attente, sans arrêter le reste** : publier une version au public, fusionner dans `main`, supprimer des données que tu n'as pas créées, télécharger un programme, accepter une licence, dépenser de l'argent.

## 9. Les règles à ne pas casser

- **Création originale** : aucun nom, image, son ou modèle copié d'un animé, d'un film, d'un jeu ou d'un autre mod.
- **Les 30 sorts actuels** : leurs effets restent comme ils sont. Tu peux les optimiser, leur ajouter une musique et les relier aux nouvelles mécaniques de combat (impacts, parades, combos). Leurs changements d'équilibrage vont dans la liste « En attente de Tsukanix ».
- **Thom (équipe J)** travaille sur le JcJ : annonce ton plan sur l'issue #51 avant de toucher à `arena/`, lis ses réponses, ne pousse jamais sur sa branche.
- **Dépôt public** : aucune information personnelle. Aucune version publiée au public sans mon accord.
- **Mon Minecraft** : installe une version seulement quand le jeu est fermé, garde un seul jar Arcanum, et change le numéro de version à chaque fois. Ne ferme jamais mon jeu et ne supprime aucun monde.
- **Sauvegarde** : avant tout gros changement du monde ou des arènes, crée une étiquette git.
- **Honnêteté** : si un test échoue ou si quelque chose n'a pas été essayé en jeu, dis-le.

## 10. Ce que tu m'envoies

Après chaque lot, un message court : ce qui est nouveau, comment l'essayer, ce qui reste à vérifier en jeu, l'usage consommé. Joins des captures d'écran. N'attends pas ma réponse pour continuer.

## 11. C'est fini quand

- [ ] Mécaniques de combat complètes, expliquées dans `docs/COMBAT.md` et présentes dans tous les sorts et boss
- [ ] Captures vérifiées pour chaque sort, carte, boss et menu
- [ ] 60 sorts, tous testés, optimisés, avec leur bâton, leurs textes et leur règle JcJ
- [ ] 14 sorts de tier 4 avec leur musique
- [ ] 10 nouvelles cartes PVP en plus du Colisée
- [ ] 11 raids avec 11 boss uniques, un par carte, Colisée compris, gagnables de 1 à 8 joueurs
- [ ] Mode PVP et mode Raid bien séparés, chacun avec ses variantes, ses règles et son entrée dans le menu
- [ ] Une progression complète en survie, sans commande, jusqu'au dernier boss
- [ ] Une histoire à découvrir en jeu, en français et en anglais
- [ ] Limites de performance respectées partout, mesures notées
- [ ] README et documents à jour

**Commence maintenant par l'étape 0, puis enchaîne sans attendre.**
