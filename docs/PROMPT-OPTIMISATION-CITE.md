# Prompt : optimiser la génération de la métropole (Royaume médiéval)

> **Problème signalé par Tsukanix (21 décembre 2026)** : avec le pack « Royaume médiéval », la création d'un monde
> rame fort et le monde saccade autour de la ville, même sur une machine puissante.
> Ce document est le prompt à donner à la session qui s'en charge. Il décrit l'état actuel, les causes probables
> (par ordre de poids), la méthode de mesure et les leviers. **Mesurer avant de changer.**

---

## 1. Prompt à coller

```text
Tu travailles sur Arcanum (mod Fabric, Minecraft Java 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4,
Java 25, noms Mojang). Dépôt E:\Projet, branche main. Réponds en français, code en anglais.

Mission : rendre la création d'un monde avec le pack intégré « Royaume médiéval » et la traversée de la métropole
fluides, sans changer l'intention : UNE grande métropole (environ 40 quartiers, ~1 900 blocs de large) centrée
sur l'origine, et le joueur qui apparaît en son centre.

Lis d'abord : docs/PROMPT-OPTIMISATION-CITE.md (ce fichier), docs/MONDE-MEDIEVAL.md,
src/main/java/com/tsukanix/arcanum/world/MedievalRealm.java et CityClusterPlacement.java,
src/main/resources/resourcepacks/medieval_realm/ (structure, structure_set, template_pool, processor_list,
density_function), tools/medieval/generer_cite.py (il régénère tout le pack : modifie le générateur, pas
seulement les JSON, sinon le prochain passage écrase tes changements).

Méthode obligatoire :
1. Mesure de référence (section 3), avec et sans le pack, même graine, même distance de rendu.
2. Un seul levier à la fois (section 4), puis re-mesure. Garde ce qui gagne, note les chiffres.
3. .\gradlew.bat build (tous les tests, dont MedievalRealmGameTests et GameplayGameTests.cityCluster).
4. Commit sur main (« Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com> »), push, ligne dans le journal
   de docs/DESIGN-SORTS.md avec les mesures avant/après.

Interdits : toucher au monde dans CHUNK_GENERATE ou CHUNK_LOAD (blocage du serveur) ; charger des tronçons
de force sur le fil du serveur ; accepter l'EULA ; changer les sorts.
Dis clairement ce qui n'a pas été vérifié en jeu.
```

---

## 0. Résultat (21 décembre 2026, équipe T)

Mesuré par le banc d'essai `src/gametest/java/.../world/CityGenBench.java` (vrai générateur « monde normal » avec le
relief du pack ; lancer avec la variable d'environnement `ARCANUM_BENCH=1` puis `.\gradlew.bat runGameTest`).

| Découpage | Quartiers | Pièces | Surface bâtie | Assemblage total | Pire quartier | « Barbe »/tronçon |
|---|---|---|---|---|---|---|
| Avant : profondeur 14, rayon 116, pas 15 | 37 | 14 800 à 16 600 | 13 000 à 14 600 | **37 à 41 s** | **5,4 à 6,4 s** | 0,06 à 0,08 ms |
| **Après : profondeur 5, rayon 40, pas 5** | 341 | 23 200 | 21 700 | **8 à 14 s** | **0,14 à 0,18 s** | 0,05 ms |

- **Cause réelle** : l'assemblage jigsaw (environ 450 pièces par quartier, coût qui croît plus vite que le nombre de
  pièces). Un tronçon voisin attend que son quartier soit assemblé : c'est le « pire quartier » qui fige le monde.
- **Fausse piste** : `beard_box` coûte moins de 0,1 ms par tronçon. Gardé.
- **Relief du pack** : environ 1,6 fois le coût d'une colonne vanilla (0,93 à 1,03 ms contre 0,61 à 0,64 ms). Laissé
  tel quel (les montagnes hautes sont voulues) ; piste suivante si besoin.
- **Fait** : 341 petits quartiers espacés de 80 blocs (aucun chevauchement : rayon 40), même disque de 52 tronçons ;
  la plupart démarrent sur un carrefour (une place avec golem pour ~1 quartier sur 5) ; l'apparition ne force plus la
  génération complète des tronçons (`MedievalRealm.cityCenter`). Générateur Python et JSON à jour.
- **Pas vu en jeu** : temps réel de création d'un monde, aspect de la ville (plus de rues, moins de grandes places).
  Les écarts entre deux mesures viennent de la charge de la machine (Minecraft ouvert pendant la mesure).

### Étape 2 : prégénération (même jour, demande de Tsukanix)

Les performances en jeu restaient mauvaises. Désormais **toute la métropole est générée pendant l'écran de chargement
d'un monde neuf** (`world/CityPregen.java`, appelé par `mixin/MinecraftServerMixin` à la fin de `prepareLevels`) :
disque de 56 tronçons de rayon (~9 800 tronçons), par lots de 16 × 16 du centre vers l'extérieur, chaque lot relâché,
déchargé et sauvegardé (mémoire basse). La barre de chargement montre la progression ; le journal donne le temps
restant. Fichiers `arcanum_city_pregen.started` / `.done` dans le dossier du monde : une seule fois, reprise si le jeu
est fermé pendant la génération. Seulement pour un monde neuf qui génère vraiment la métropole (pack actif, pas un monde
plat). Réglage `city.pregenerate` (vrai par défaut). Non vu en jeu : la durée réelle de création (attendue de l'ordre
de quelques minutes selon la machine).

## 2. État avant l'optimisation (vague 15)

| Élément | Valeur | Où |
|---|---|---|
| Placement | `arcanum:city_cluster`, `single: true` : un départ de quartier tous les **15 tronçons** dans un disque de **52 tronçons** autour de (0, 0) → **37 départs de jigsaw** | `structure_set/medieval_cities.json`, `CityClusterPlacement` |
| Chaque quartier | jigsaw `size: 14` (profondeur), `max_distance_from_center: 116`, `terrain_adaptation: beard_box`, `project_start_to_heightmap: WORLD_SURFACE_WG` | `structure/medieval_city.json` |
| Pièces | 36 gabarits `.nbt` ; pools : 3 centres, 20 maisons, 9 rues, 4 bouts | `template_pool/medieval/*` |
| Processeur | `medieval_street` : règle bloc par bloc (pavés → planches sur l'eau, 8 % de terre) | `processor_list/` |
| Relief | `offset`, `factor`, `jaggedness` remplacés (95 Ko de splines) pour des montagnes plus hautes | `data/minecraft/worldgen/density_function/overworld/` |
| Apparition | `SERVER_STARTED` : `level.getChunk(0, 0)` puis `getChunk` du centre, sur le fil du serveur | `MedievalRealm.spawnInCity` |

Les 37 quartiers se touchent presque (240 blocs entre départs, 232 de diamètre chacun) : toute la zone
d'apparition est couverte de pièces.

---

## 3. Mesurer

1. **Temps de création** : chronométrer de « Créer le monde » à la main du joueur visible, même graine, distance
   de rendu 12, pack activé puis désactivé.
2. **Coût par tronçon** : ajouter temporairement (derrière une propriété système `-Darcanum.profileGen=true`) un
   compteur qui note le temps entre les étapes `STRUCTURE_STARTS`, `NOISE` et `FEATURES` des tronçons près de
   l'origine (mixin léger sur `ChunkStatus`/`ChunkStep` ou chronomètre autour de `ChunkGenerator.createStructures`,
   `fillFromNoise` et `applyBiomeDecoration`). Journaliser moyenne et maximum toutes les 200 tronçons.
3. **Profil** : `JFR` (`-XX:StartFlightRecording=duration=120s,filename=gen.jfr`) sur `runClient`, lire les méthodes
   chaudes des fils `Worker-Main-*`. Chercher `JigsawPlacement`, `Beardifier`, `StructureTemplate.placeInWorld`,
   `NoiseChunk`, `DensityFunctions$Spline`.
4. **En jeu** : `F3` (ms par tick), voler en ligne droite à travers la ville en élytres ; noter les « Can't keep up! »
   du journal.

Garder les chiffres dans le journal ; sans mesure, un changement n'est pas une optimisation.

---

## 4. Causes probables et leviers (du plus probable au moins probable)

### 4.1 `beard_box` sur 37 quartiers denses (suspect n° 1)
`beard_box` fait calculer au `Beardifier` une contribution de chaque pièce proche **pour chaque point de bruit** de
chaque tronçon voisin. Avec des centaines de pièces sur toute la zone et un relief très accidenté, `fillFromNoise`
explose.
- Essayer `beard_thin` (beaucoup moins cher), ou `none` + fondations dans les gabarits (pilotis, socle en pierre).
- Garder `beard_box` seulement pour les pièces de centre (structure séparée si besoin).

### 4.2 Assemblage jigsaw trop profond
`size: 14` avec 116 blocs de rayon : l'assemblage teste les collisions de chaque nouvelle pièce contre les
précédentes (formes voxel), au moment de `STRUCTURE_STARTS`, pour 37 départs à la fois au démarrage.
- Baisser `size` à 7–10 et compenser par des **gabarits plus grands** (îlots de 3–4 maisons dans un seul `.nbt`) :
  moins de pièces pour la même ville.
- Réduire le poids des bouts de rue « vides » qui relancent des branches pour rien.

### 4.3 Les 37 départs sont tous dans la zone de démarrage
Le joueur apparaît au centre : la préparation de la zone d'apparition et la distance de rendu demandent tout de
suite les quartiers centraux, et chaque tronçon doit lire les références des départs voisins.
- Passer `step` de 15 à 18–20 avec des quartiers un peu plus grands (moins de départs, même surface).
- Option plus lourde : un **seul** départ jigsaw de ville et des quartiers en sous-pools ; à comparer en mesure.

### 4.4 Relief modifié (95 Ko de splines)
Les fonctions de densité remplacées gardent-elles les enveloppes `cache_2d` / `flat_cache` / `cache_once` de la
version vanilla ? Une spline sans cache est recalculée à chaque point.
- Comparer temps de bruit pack activé vs relief vanilla (pack sans `density_function`).
- Montagnes plus hautes = plus de blocs à éclairer : mesurer la part de l'éclairage.

### 4.5 Processeur et gabarits
`rule` avec `location_predicate` sur l'eau teste chaque bloc posé. Coût modeste mais multiplié par toutes les rues.
- Vérifier la taille des `.nbt` (blocs d'air inutiles enregistrés : les retirer, ou utiliser `structure_void`).
- Pas d'entités ni de coffres à table de butin superflus dans les gabarits de rue.

### 4.6 Apparition (`MedievalRealm.spawnInCity`)
`level.getChunk(0, 0)` est **bloquant** sur le fil du serveur. Normalement déjà généré par la zone d'apparition,
mais à vérifier :
- utiliser `getChunkNow` ; si absent, demander le tronçon sans bloquer (ticket) et poser l'apparition au tick où il
  arrive ;
- calculer le centre **directement** depuis `CityClusterPlacement` (le premier quartier est au tronçon 0, 0) et la
  hauteur via `ChunkGenerator.getBaseHeight`, sans attendre le tronçon complet.

### 4.7 Ce qui n'est PAS en cause (déjà vérifié)
- `CityClusterPlacement.isCityChunk` : quelques opérations entières, négligeable (`single` → centre fixe).
- `Sanctuary` : construit au tick suivant, hors génération (corrigé en vague 14).
- `StolenMoonSpell.IceSheet` : son écouteur `CHUNK_LOAD` ne fait que mettre en file, et seulement pendant le sort.

---

## 5. Critères d'acceptation

- Création d'un monde avec le pack : **au plus 1,5 ×** le temps d'un monde vanilla même graine (aujourd'hui à mesurer).
- Vol en élytres à travers la ville : ms par tick sous 50 en moyenne, pas de « Can't keep up! » en continu.
- La ville garde ~1 900 blocs de large, une place centrale, le joueur au centre.
- `MedievalRealmGameTests` et `GameplayGameTests.cityCluster` passent (adapter le compte de quartiers si `step`
  change, en gardant l'intention « une seule grande métropole »).
- `tools/medieval/generer_cite.py` et `docs/MONDE-MEDIEVAL.md` à jour.
