# Obtenir un résultat précis : la méthode, avec le Soleil volé en exemple

> **Pour qui ?** Toute session (Claude ou humain) qui doit atteindre un rendu ou un comportement **précis** : « comme
> cette image », « à telle vitesse », « sans lag ». Demande de Tommy-Jean (équipe J), 21 décembre 2026.
>
> Ce fichier s'ajoute au **prompt commun** de [`PROMPT-SORTS.md`](PROMPT-SORTS.md) §1, qui reste valable. Ici : comment
> la demande et le sort ont été ajustés tour après tour (§1), ce qu'on en retient (§2), un modèle à remplir (§3) et les
> deux prompts d'origine (§4).

---

## 1. Le Soleil volé, tour par tour

| Tour | Demande de Tommy-Jean | Ajustement du prompt | Ajustement du sort | Résultat |
|---|---|---|---|---|
| 1 | Allure d'une explosion nucléaire réaliste, 1000 blocs désolés, du feu partout | Demande vague changée en liste : visuel, terrain, tests, livraison. Mod cité pour l'allure seulement, sans rien copier | Aucun, le prompt d'abord | Prompt relu avant de coder |
| 2 | « Un peu de feu », assez pour que ce soit beau, sans lag | Limite écrite : quelques petits feux par tronçon, sans propagation | Aucun | Claude rend un plan chiffré et 4 questions |
| 3 | Bâtiments détruits à 90 % près du centre, 10 % au bord, puis « go » | La règle « blocs naturels seulement » est remplacée par un dégradé | `NukeBlast`, `Wasteland` (`ea99198`) | 69 tests verts ; mesuré 96 % / 18 % |
| 4 | Essai en jeu : nuage en cubes, feu trop étendu, onde de choc invisible (capture à l'appui) | Le nuage reçoit son propre prompt, écrit d'après la capture | Feu limité à 100 blocs du centre ; cause de l'onde invisible cherchée avant de la refaire | Un voile blanc de la vague 7 cachait l'onde pendant ~11 s |
| 5 | Moins de lag, aucun objet au sol | Sections NO DROPS et PERFORMANCE, avec mesures avant / après | `NoDrops`, cratère creusé derrière le front (`3ea6f8a`) | Pire tick 903 → 42 ms en forêt, 970 → 25 ms au village |
| 6 | Onde visible dès l'impact, 50 blocs/s, la terre brûle à son passage | Section TIMELINE et une formule commune : rayon = 50 × secondes | Voile retiré, front à 2,5 blocs/tick, `Wasteland.Wave` (`9730679`) | 73 tests verts ; pas encore vu en jeu |
| 7 | « go » sur le prompt complet | Version finale (§4.2) | Nuage de fumée et mur de poussière dessinés par le client, un paquet par explosion (`3ea6f8a`) | 78 tests verts ; cible de FPS manquée (−41 % près du nuage au village, but : −20 %) ; pas encore vu en jeu par Tommy-Jean |

Le tour 4 est le plus instructif : **69 tests verts, et pourtant trois défauts visibles dès le premier essai**. Les tests
prouvent les règles (dégâts, blocs, durée), pas l'allure.

Le tour 7 montre l'intérêt des cibles chiffrées : celle des ticks est atteinte, celle des FPS ne l'est pas, et on le sait
avant l'essai en jeu.

## 2. Ce qu'on en retient

| Au lieu de… | Écrire… | Pourquoi |
|---|---|---|
| « une onde de choc réaliste » | « 50 blocs/s, 40 blocs de haut près du cratère, 12 à 1000 blocs » | Un chiffre se code et se teste |
| « un beau nuage » | Une image, plus sa description : proportions, couleurs, ce qu'on ne veut **pas** voir | L'image seule laisse trop de place à l'interprétation |
| « du feu partout » | Une densité, une limite et « ne se propage pas » | Évite le lag et le malentendu |
| « l'onde puis la terre brûlée » | Une seule formule pour les deux | Deux minuteries finissent par se décaler |
| « refais l'onde, on ne la voit pas » | « Trouve d'abord pourquoi on ne la voit pas » | La cause était ailleurs (le voile) |
| « sans lag » | Une cible (« aucun tick au-dessus de 50 ms ») et un tableau avant / après | On sait si c'est atteint |
| « vérifie que ça marche » | « Prends des captures à 3, 10 et 30 s, compare, dis ce qui diffère » | Les tests ne voient pas l'image |

Trois habitudes complètent le tout :

1. **Dire ce qui ne change pas.** Une ligne KEEP protège la charge, les dégâts, le cratère et les sons.
2. **Un plan avant le code.** Claude rend un court plan chiffré et ses questions, et attend « go ».
3. **Une retouche = une ligne modifiée dans le prompt.** On corrige le prompt puis on le relit en entier, au lieu
   d'empiler des messages qui se contredisent.

### Le déroulé à reproduire (tours 4 à 7)

C'est la façon de faire que Tommy-Jean veut garder :

1. Il essaie en jeu, puis envoie une **capture de ce qu'il vise** et ce qui ne va pas, en une ou deux phrases.
2. Claude **lit le code en cause**, puis écrit un **prompt complet**. Il ne touche pas encore au sort.
3. Tommy-Jean relit et demande ses retouches (« moins de lag, rien au sol », « et l'onde de choc ? »). Claude
   **met à jour le même prompt** et redonne la version entière.
4. Tommy-Jean dit **« go »**. Le prompt final est enregistré dans un fichier, avec l'image à côté.
5. Claude travaille par phases : d'abord les fichiers nouveaux, ensuite le branchement au sort, puis le lag.
6. Il montre des **captures du vrai jeu** en cours de route, tant que c'est facile à changer.

## 3. Modèle à remplir

Remplacer les `<…>` et supprimer les sections inutiles. Coller le prompt commun de `PROMPT-SORTS.md` §1 avant.

```text
<Refaire / ajouter / corriger> <élément> du sort <id>, pour que <résultat visible en une phrase>.
Lis d'abord : <fichiers>. Pars de <branche ou commit>.
Référence : <image ou vidéo jointe>. Pour l'allure seulement : notre code et nos textures, rien de copié.

DÉROULÉ (temps depuis le déclenchement)
- 0 s : <ce qui démarre, et ce qui démarre en même temps>
- <t1> à <t2> : <étape>
- Fin : <durée du fondu, ce qui reste>

ALLURE
- Forme et proportions : <hauteur en blocs, largeurs en fraction de la hauteur>
- Couleurs et lumière : <de … à …, jour et nuit>
- On ne doit pas voir : <cubes, carrés plats, bords nets…>
- Visible jusqu'à <distance> blocs.

COMPORTEMENT
- <vitesse, rayon, dégâts, moment exact où chaque cible est touchée>
- Éléments liés : <une seule formule commune>
- Tronçons non chargés, redémarrage, Égide et sanctuaires : <règle>

NE CHANGE PAS
- <charge, coût, dégâts, sons, autres sorts…>

PERFORMANCE
- Mesure avant de modifier : <scène fixe>, pire tick, tick moyen, FPS, nombre d'entités.
- Cible : <ex. aucun tick au-dessus de 50 ms>. Si deux cibles se contredisent, garde <priorité> et dis-le.
- Rends un tableau avant / après.

TESTS
- <une règle chiffrée = un test, ex. « à 2 s, le front est à 100 blocs »>
- Tous les tests existants passent.

VÉRIFICATION À L'ŒIL
- Captures dans le vrai client : <distances>, <instants>, jour et nuit.
- Compare avec la référence, liste les écarts, corrige, <n> tours au plus.
- Dis honnêtement ce qui ne correspond pas encore.

Avant de coder : un court plan chiffré et tes questions. Attends « go ».
```

Après l'essai en jeu, un bon retour tient en trois points : **ce que je vois**, **ce que je veux voir**, **où et quand**
(« le feu couvre tout le rayon ; je le veux seulement dans le cratère et juste autour »).

## 4. Les prompts d'origine

Recopiés tels quels, en anglais. Seul le chemin du dossier local a été retiré.

### 4.1 Première version (tours 1 et 2)

Le tour 3 a ensuite remplacé « natural blocks only » par la destruction graduelle des bâtiments, et le tour 4 a
limité le feu aux abords du cratère.

<details>
<summary>Afficher le prompt</summary>

```text
Stolen Sun rework, LOCAL ONLY (local clone,
branch local/tommy-changes). Don't push. Rebuild, swap the jar into my mods folder
(remind me to quit Minecraft first), commit locally, then tell me what to test.

GOAL: make the Stolen Sun impact look and feel like a real nuclear blast, and leave a
1000-block wasteland around the crater.

1. EXPLOSION VISUALS (inspired by the look of the "Kiloton" nuke mod, but don't copy its
   code, textures or sounds; write our own):
   - Blinding white flash at impact, visible from very far away.
   - A ground-hugging dust shockwave ring: a thick wall of dust and debris that sweeps
     outward along the terrain, following the ground height. It knocks back mobs and
     players as it passes.
   - A condensation ring (thin white halo) that expands in the air just after the flash.
   - A rising fireball that cools from white to orange to dark red to grey smoke.
   - A proper MUSHROOM CLOUD: a thick stem, plus a wide cap that rolls inward like a ring
     vortex as it rises to around 150 blocks. It stays in the sky for about 45 seconds,
     then slowly fades.
   - The sound arrives late for far-away players, based on distance, and the ground
     shakes for players near the blast.
   - Use large far-visible particles and BlockDisplay/ItemDisplay entities for volume.
     Keep it smooth; cap the entity and particle counts.
   - Keep the current charge, throw, 68-block crater, night, and the 136-block
     shockwave damage. Only the terrain effect goes out to 1000 blocks.

2. 1000-BLOCK WASTELAND around the crater (crater rim included). NATURAL BLOCKS ONLY:
   ores, chests, water and player builds stay untouched.
   - No grass: grass blocks, podzol and mycelium become coarse dirt or dirt, with some
     patches of ash (gray/black concrete powder). Remove short and tall grass, ferns,
     flowers, crops, bushes, vines and snow layers.
   - Trees: all leaves gone. Logs cut down to burnt stumps 1 to 3 blocks tall, with a few
     fallen logs lying on the ground. Use a charred-looking wood (stripped dark oak or
     similar).
   - FIRE, GO LIGHT: just a little scattered fire across the whole zone, enough to look
     cool, never a sea of fire. Something like a few small fires per chunk, a bit more
     near the crater. Fire must NOT spread: it burns out on its own or sits on a block it
     can't spread from. No lag from fire, ever.
   - Gradient: closer to the crater means more destroyed (sand turned to glass,
     blackstone and magma near the rim). Near 1000 blocks it's mostly dead ground and
     stumps. The outer edge fades irregularly with noise, not as a perfect circle.
   - Do it progressively from the center outward with a per-tick block budget (reuse
     BulkEdits / SpellWorldEdits like Stolen Moon's IceSheet). Chunks that aren't loaded
     yet get scorched when they first load. Save the zone so it survives a restart and
     the wasteland stays permanent. The server must never freeze: measure and log it.
   - Respect Aegis and Sanctuary zones (no edits inside them).
   - Stasis rewind does NOT undo the wasteland (only the crater, as today).

3. TESTS: add gametests for the wasteland (grass gone, leaves gone, stumps short, a little
   fire present and not spreading, Aegis bubble protected) plus a performance log, and
   make sure all existing tests still pass with gradlew build.

4. DELIVERY: update the Stolen Sun description in en_us.json, fr_fr.json and fr_ca.json.

Before coding, show me a short plan (zone layers, block conversions, fire density,
performance limits) and ask me about anything unclear.
```

</details>

### 4.2 Version finale (tours 4 à 7)

La capture jointe n'est pas dans le dépôt, car elle vient d'une vidéo qui n'est pas à nous. Elle montre, de jour et de
très loin, un champignon crème et pêche : large chapeau arrondi en chou-fleur aux bords clairs, lueur orangée là où la
tige entre dans le chapeau, tige brune et bosselée qui s'évase au sol.

<details>
<summary>Afficher le prompt</summary>

```text
Rebuild the Stolen Sun mushroom cloud and shockwave so the cloud matches the attached screenshot
as closely as possible, and make the whole explosion less laggy. LOCAL ONLY, no push. Start from
the latest commit on local/tommy-changes, after the current fire and shockwave work is committed.
Read NukeBlast.java, Wasteland.java, StolenSunSpell.java, FxModel.java and ScreenFx.java first.
The screenshot is a visual reference only: write our own code and textures, and don't copy any mod.

TIMELINE (everything starts on the same tick)
- The current shockwave work already adds the 50 blocks per second wave and the wasteland that
  follows it. Keep what works, check it against the rules below, and fix or upgrade what doesn't
  match. Don't rebuild it from zero. The new cloud must stay in sync with it.
- The moment the sun hits: flash, fireball, cloud and shockwave all start together. The shockwave
  is visible from that first moment. It never waits for the cloud, the crater or the wasteland.
- The shockwave leaves the center at 50 blocks per second (2.5 blocks per tick), at constant speed.
  It passes the crater rim (68 blocks) after about 1.4 s and reaches 1000 blocks after 20 s.
- The crater is carved outward behind the front, so it is finished as the wave leaves the rim.

SHOCKWAVE LOOK
- A full, unbroken ring: a tall, thick wall of tan-grey dust and debris that rolls outward along
  the ground and follows hills and valleys. It must be obvious from the ground and from the air.
- About 40 blocks tall and 25 thick near the crater, shrinking slowly to about 12 tall at 1000.
  Bright, sharp leading edge, billowing dust behind it that settles over about 3 s.
- For the first 3 seconds, add a thin white pressure ring expanding just above the dust wall.
- Draw it on the client with the same soft smoke sprites as the cloud. No cubes, no Display
  entities. It must be visible from 1000 blocks away, like the cloud.
- When it reaches a player: a short camera shake and a gust of dust across the view, weaker with
  distance. Keep the current damage and its 136-block range, but apply damage and knockback to each
  creature when the front reaches it, not all at once.

WASTELAND FOLLOWS THE SHOCKWAVE
- The land dies exactly as the front passes: ahead of the wave everything is still green, behind it
  everything is already barren. Grass, leaves, trees and building damage all change at the front,
  hidden inside the dust wall. The land must never change ahead of the wave.
- One shared formula for both, radius = 50 x seconds since impact, so they can't drift apart.
- Work out the changes ahead of time for the chunks the wave will reach next, then apply them when
  the front arrives. The visible wave never slows down or stops if the server is busy. The land may
  lag behind it by 1 second at most.
- Chunks that aren't loaded are not force-loaded. If they load after the wave has passed, scorch
  them as they load, before the player can see them green. If they load before it, wait for the wave.
- Save the impact time with the zone, so a restart in the middle finishes correctly.
- Keep the current wasteland look and gradient, and its irregular edge near 1000 blocks. Fire stays
  only inside and near the crater.

NO DROPS
- Nothing destroyed or killed by Stolen Sun may leave items or XP orbs on the ground. This covers
  the crater, shockwave and wasteland, including chunks that get scorched later.
- Blocks: remove them without drops. This includes blocks that pop off because their support is
  gone: torches, plants, doors, beds, rails, carpets, signs, vines.
- Containers that get destroyed (chests, barrels, furnaces, hoppers, shulkers): delete their
  contents too, nothing spills out. Containers the wasteland protects today stay protected.
- Mobs killed by it: no loot, no XP, no dropped equipment. Same for destroyed item frames,
  paintings, armor stands, boats and minecarts.
- Sand and gravel must not turn into hundreds of falling blocks: remove or settle them directly.
- Prevent the drops from being created. Don't spawn them and clean them up afterwards.
- Exception: players who die keep the normal Minecraft death drops.
- Only Stolen Sun changes. Normal mining, normal mob kills and other spells still drop as before.

CLOUD LOOK
- One soft, continuous volume of smoke. No visible cubes, flat squares, pixels or hard edges.
- Cap: a big rounded cauliflower dome with many overlapping billows, large ones with smaller ones
  on top. Creamy white, sunlit edges, warm peach and tan in the middle, darker underneath.
- A dim orange-red glow where the stem enters the cap, fading as the cloud cools.
- Stem: a thick, rough tan-brown column, lumpy like rising dust, flaring into a wide dust skirt.
- Proportions, for a total height of 1: cap 0.7 wide and 0.55 tall, stem 0.2 wide at the top,
  skirt 0.5 wide. Total height 300 blocks, as one constant I can change.
- Far away it picks up a little sky haze, but it stays clearly visible.

CLOUD MOTION
- 0 to 2 s: white-orange fireball. 2 to 12 s: it rises, pulls up the stem and cools from orange to
  tan to cream. 12 to 45 s: the cap widens slowly and keeps rolling, up through the middle, outward
  over the top, down the sides and back in underneath. Then it thins and drifts away over 15 s.
- Cloud and shockwave move smoothly on every frame, not once per tick.

HOW TO BUILD THE CLOUD AND SHOCKWAVE
- Remove the nuke_puff cubes and the particle versions. Don't use Display entities.
- The server sends ONE packet per blast (position, seed, start time, size) to every player within
  1500 blocks, and again to players who arrive while it is active. The client animates and draws
  everything from the seed, so all players see the same thing.
- Cloud: 600 to 900 large, overlapping, camera-facing smoke sprites. Shockwave: at most 500 more,
  placed around the ring and spaced so no gaps show. Sort back to front, smooth transparency, depth
  test on, depth write off. Rotate and size each one differently.
- Textures: write a script that generates at least 4 different smoke billows, 512x512, with
  detailed cauliflower relief, soft wispy edges and real transparency. Make each one a 16+ frame
  animation of churning smoke, and blend between frames. Use smooth filtering and mipmaps.
- Lighting: color each sprite from the real sun direction (bright cream towards the sun, brown-grey
  in shadow), darken the inside and underside, and add the heat glow. At night, keep it dark and
  lit by its own glow. No custom shader required, so it still works with shader packs.
- Distance: visible from 1000 blocks even at 12 chunks of render distance. If it is past the far
  plane, draw it closer and scaled down so it looks the same size. Keep it out of terrain fog.
  Hills in front must still hide it. Where the terrain isn't loaded, keep the dust ring at the last
  known ground height.
- Fade sprites that get close to the camera or touch the ground, so there are no hard cut lines.

PERFORMANCE
- Before changing anything, measure one explosion in a forest and one in a village: worst and
  average server tick time, FPS, and the number of item, falling-block and effect entities. Find
  what costs the most and fix that first.
- Avoid block-by-block neighbor, light and client updates where a grouped update does the same job.
- Draw fewer, larger smoke sprites when far away. Client setting: low, medium, high.
- Targets: no server tick over 50 ms, and at most 20% FPS loss from the cloud and shockwave on
  medium. If the 50 blocks per second and the 50 ms target can't both be met, keep the speed, tell
  me, and give me the numbers.
- Give me a before/after table with all these numbers.

TESTS
- No drops: after a blast on a full chest, torches on a wall, sand, a tree and a few mobs, there are
  0 item entities and 0 XP orbs. A mob killed normally still drops its loot.
- Shockwave: at 1, 2 and 4 seconds the front is at 50, 100 and 200 blocks. Grass just ahead of the
  front is still grass, and grass more than 50 blocks behind it is gone. A mob takes no damage
  before the front reaches it.
- All existing tests must pass. Update an old test only if it checks the old timing, and tell me.

CHECK IT WITH YOUR EYES
- Run the real client and take screenshots of the cloud at 150, 300 and 1000 blocks, at 3, 10 and 30
  seconds, in daylight, plus one at night. Compare them with my reference side by side: outline,
  softness, color, lighting. List what differs, fix it, and repeat, up to 5 rounds.
- Also take screenshots of the shockwave at 0.2, 1, 2, 4 and 10 seconds, from the ground and from
  above. The ring must be clearly visible in every one, with green land ahead and barren land behind.
- Don't tell me it's done from passing tests alone. Show me the final screenshots, and say honestly
  what still doesn't match.

KEEP: charge, throw, crater size, damage, night, flash and sound.
Swap the jar only when Minecraft is closed, and commit locally.
```

</details>
