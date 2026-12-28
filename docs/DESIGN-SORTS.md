# Arcanum : document de design et consigne de construction

> **TL;DR (EN)** — This file is the single source of truth for *what* we build. Both Claude sessions (team T = Tsukanix, team J = Tommy-Jean) must read it before any work and build exactly what it says.
> It fixes: the casting model, mana, controls, HUD, block-change rules, the Spell API contract, every spell (id, names, mode, numbers, effects), and the build order mapped to GitHub issues.
> Numbers are starting values for playtests; change them only through the decision log (section 11).

*Version 0.1 du 17/12/2026. Proposition de l'équipe J (issue #7), validée par Tommy-Jean, à valider par Tsukanix.*
*Sources : `reference-sorts-small-magic.md`, `plan-mod-sorts.md`, `PLAN-TECHNIQUE.md`, `COORDINATION.md`.*

---

## 0. Consigne pour les Claude (à lire en premier)

Tu travailles sur **Arcanum**, un mod Fabric pour Minecraft Java 26.4. Il ajoute des sorts qu'on charge, lance et canalise avec un bâton, et qui transforment le monde. Les mécaniques sont inspirées du jeu web *Small Magic* ; les **noms, visuels et sons sont les nôtres**.

Avant chaque tâche :
1. Lis ce fichier, `COORDINATION.md`, les issues et les PR ouvertes.
2. Trouve l'issue de ta tâche. Vérifie qu'elle porte le label de ton équipe.
3. Construis **exactement** ce que décrit ce fichier : identifiants, modes de lancement, chiffres, effets. Si une valeur manque ou te semble fausse, ne l'invente pas en silence : écris ton choix dans la PR et propose une ligne pour le journal des décisions (section 11).
4. Respecte les règles transversales (sections 2 à 6) dans chaque sort : serveur seul juge, `SpellWorldEdits` pour toucher aux blocs, valeurs dans `SpellStats`.
5. Un sort est fini seulement s'il coche la « définition de fini » (section 9).
6. Documents et commits en français. Code (noms de classes, variables) en anglais.

---

## 1. Technique (figé)

| Élément | Valeur |
|---|---|
| Minecraft | Java 26.4 |
| Loader | Fabric Loader 0.20.1, Fabric API 0.169.4+26.4 |
| Noms | Noms officiels Mojang (`Identifier`, `ServerPlayer`, `Level`…) |
| Java | 25 |
| Mod id / package | `arcanum` / `com.tsukanix.arcanum` (le nom peut changer, l'id aussi avant la 1.0) |
| Sources | `src/main` (commun/serveur), `src/client` (client seulement) |

Unités : 1 seconde = **20 ticks**. Dégâts en **points de vie** (2 PV = 1 cœur). Distances en blocs.

---

## 2. Modèle de lancement

### 2.1 Le bâton
- Objet `arcanum:staff` (« Bâton d'arcaniste » / « Arcanist's Staff »). Non empilable, sans durabilité. Créatif seulement depuis le 2026-12-28 ; en survie, `arcanum:memory_staff` (« Bâton des souvenirs ») le remplace, avec la même recette.
- Recette (provisoire) : 1 éclat d'améthyste en haut, 2 bâtons en dessous (colonne).
- On lance **uniquement** avec le bâton en main principale.

### 2.2 Les entrées
| Action | Touche par défaut | Envoyé au serveur |
|---|---|---|
| Lancer | Clic droit (maintenu ou bref) | `PRESS`, puis `RELEASE` |
| Action secondaire pendant un sort | Clic gauche | `SECONDARY` |
| Roue des sorts | Maintenir `R`, viser un secteur, relâcher | `SELECT(spellId)` |
| Sort suivant / précédent | Accroupi + molette | `SELECT(spellId)` |
| Annuler le sort en cours | Changer d'objet en main | `RELEASE` avec `cancel=true` |

Toutes les touches sont configurables (Contrôles > Arcanum). Pendant la charge ou la canalisation, le joueur se déplace à **vitesse normale** (pas de ralentissement comme avec l'arc).

### 2.3 Les six modes de lancement (`CastMode`)
| Mode | Comportement | Exemple |
|---|---|---|
| `TAP` | Part à l'appui. Le relâchement ne fait rien. | Tir écarlate |
| `CHARGE` | Maintenir fait monter la charge de 0 à 1 en `chargeTicks`. Le sort part au relâchement, avec cette charge. Relâché avant `minChargeTicks` : le sort échoue sans coût. | Braise, Bourrasque |
| `CHANNEL` | Actif tant qu'on maintient. Coûte de la mana à chaque tick. S'arrête au relâchement, à mana vide ou après `maxChannelTicks`. | Frimas, Floraison |
| `STEER` | Comme `CHANNEL`, mais l'effet (entité) suit le regard. Au relâchement, il continue seul sa route. | Cyclone, Orbe abyssal |
| `PRIMED` | Il faut maintenir pendant tout le `castTicks`. Le sort part tout seul à la fin. Relâcher avant = annulation, 75 % de la mana rendue. | Chute d'étoile |
| `SEQUENCE` | Plusieurs phases. Le sort utilise `SECONDARY` (clic gauche) pour ses étapes. | Faille, Dôme des lames |

### 2.4 Règle d'or réseau
Le client envoie seulement les entrées (`PRESS`, `RELEASE`, `SECONDARY`, `SELECT`). **Le serveur calcule tout** : charge, mana, cooldown, dégâts, blocs. Le client ne fait que de l'affichage (HUD, particules, sons) à partir des paquets du serveur.

Paquets :
- C2S `CastInputPayload(action, cancel)` et `SelectSpellPayload(spellId)`.
- S2C `ManaSyncPayload(current, max)`, `CastStatePayload(spellId, phase, heldTicks)`, `CooldownSyncPayload(spellId, endTick)`, `LoadoutSyncPayload(slots)`.

---

## 3. Mana et temps de recharge

| Règle | Valeur |
|---|---|
| Mana max | 100 |
| Régénération | 4 / s (0,2 / tick) |
| Délai avant régénération | 1 s (20 ticks) après la dernière dépense |
| Stockage | Data Attachment sur le joueur, persistant, copié à la réapparition |
| Mana insuffisante | `TAP`, `CHARGE`, `PRIMED` : le sort ne part pas, son d'échec. `CHANNEL`, `STEER` : le sort s'arrête proprement. |
| Paiement | `TAP`, `PRIMED` : au lancement. `CHARGE` : au relâchement, `cost = min + (max − min) × charge`. `CHANNEL`, `STEER` : coût d'ouverture + coût par tick. |
| Cooldown | Un par sort, démarre quand le sort se termine. Un seul sort actif à la fois par joueur. |
| Commande de test | `/arcanum mana set <n>` et `/arcanum mana infinite` (op seulement) |

Progression (plus tard, phase D) : la mana max pourra monter avec des objets. En v0.1, rien.

---

## 4. Choix et obtention des sorts

- **État actuel (PR #15, API v0)** : un livre `arcanum:<id>_book` par sort, donné au premier spawn ; clic droit avec le livre = lance le sort tout de suite. C'est un **outil de test**. Quand le bâton et la roue arrivent (#4), ces livres deviennent les **tomes** décrits plus bas : clic droit = apprendre le sort, et on lance avec le bâton.
- **Grimoire** : chaque joueur a une liste de **sorts connus** et un **équipement de 8 emplacements** (la roue). Stockés en Data Attachment.
- **v0.1 (phases A à C) :** tous les sorts sont connus et les 8 premiers sont équipés. Commande `/arcanum learn <spell|all>`.
- **Phase D :** un « Tome » par sort (`arcanum:tome_<id>`), à lire avec clic droit pour apprendre le sort. Obtention : coffres de structures (vague 1 et 2), craft avancé (vague 3). Le Cataclysme ne s'obtient jamais en survie.
- Un écran de grimoire (touche `G`) permet de choisir les 8 sorts équipés.

---

## 5. Effets sur le monde

Toute modification de bloc passe par **`SpellWorldEdits`** (API de l'équipe T). Jamais de `level.setBlock` directement dans un sort.

`SpellWorldEdits` garantit :
1. **Protection** : refuse si le joueur ne peut pas construire à cet endroit (`mayInteract`, protection du spawn, mode aventure).
2. **Liste noire** : jamais de bloc avec block entity (coffres, fours…), ni bedrock, obsidienne, obsidienne pleureuse, deepslate renforcée, portails, blocs de structure/commande. Dureté maximale cassable : 5 (bloc de fer) sauf indication contraire.
3. **Budget** : 256 changements de blocs par tick et par sort actif, le reste est mis en file d'attente.
4. **Journal** : chaque changement est noté (position, ancien état, nouvel état, tick) pendant 30 s. La Stase s'en sert pour rembobiner.
5. **Config** `blockEffects` : `FULL` (défaut), `TEMPORARY` (tout revient à l'état d'origine après 30 s), `NONE` (aucun bloc touché, seulement les entités).
6. Le feu respecte la règle `doFireTick`. Les objets des blocs détruits ne tombent pas (pas de duplication), sauf mention contraire.

Changements temporaires (glace, murs) : marqués `temporary(ticks)` et remis à l'état d'origine automatiquement.

Dégâts : type de dégât `arcanum:spell` (magique, ignore l'armure à 50 %). Les joueurs ne sont touchés que si `pvp=true`. Le lanceur n'est jamais touché par ses propres sorts, sauf le Cataclysme.

---

## 6. Interface et rendu

- **Barre de mana** : bleue, 9 segments, à droite au-dessus de la barre de faim (comme l'air). Valeur exacte au survol dans l'écran d'inventaire.
- **Sort choisi** : icône 16×16 + nom à gauche de la hotbar. Voile gris qui se vide pendant le cooldown.
- **Jauge de charge** : anneau autour du réticule, rempli selon `heldTicks / chargeTicks` (ou `castTicks`). Clignote quand la charge est pleine.
- **Roue** : 8 secteurs autour du centre de l'écran, icône + nom, le secteur visé est éclairé.
- **Couleur de chaque sort** : voir la colonne « Couleur » en section 7. Elle sert aux particules, à l'anneau de charge et à l'icône.
- **Traductions** : clés `spell.arcanum.<id>`, `spell.arcanum.<id>.desc`, `item.arcanum.<item>`, `key.arcanum.<action>`, en `en_us`, `fr_fr`, `fr_ca`.
- **Sons** : provisoirement des sons vanilla (liste dans chaque sort) ; nos propres sons plus tard (étape 18).

---

## 7. Les sorts

Chaque sort = un fichier `spell/impl/<Nom>Spell.java`. Les chiffres sont des valeurs de départ, regroupées dans un `SpellStats` par sort (section 8).

### Vue d'ensemble
| # | id | EN / FR | Inspiré de | Mode | Vague | Équipe | Couleur |
|---|---|---|---|---|---|---|---|
| 1 | `ember` | Ember / Braise | Fire | `CHARGE` | 1 | J (#12) | `#FF7A1A` |
| 2 | `rime` | Rime / Frimas | Frost | `CHANNEL` | 1 | J (#12) | `#9FE7FF` |
| 3 | `gust` | Gust / Bourrasque | Wind | `CHARGE` | 1 | J (#12) | `#DDEFE6` |
| 4 | `bloom` | Bloom / Floraison | Growth | `CHANNEL` | 1 | J (#12) | `#6BD66B` |
| 5 | `starfall` | Starfall / Chute d'étoile | Explosion | `PRIMED` | 2 | T (#6) | `#FFD95A` |
| 6 | `void_maw` | Void Maw / Gueule du vide | Singularity | `CHANNEL` | 2 | T (#6) | `#2B0F3A` |
| 7 | `cyclone` | Cyclone / Cyclone | Tornado | `STEER` | 2 | T (#6) | `#B8C7CC` |
| 8 | `abyss_orb` | Abyss Orb / Orbe abyssal | Blue | `STEER` | 2 | T (#6) | `#2F6BFF` |
| 9 | `stasis` | Stasis / Stase | Time | `TAP` + maintien | 3 | à réclamer (#13) | `#E8E0C8` |
| 10 | `rift` | Rift / Faille | Cleave | `SEQUENCE` | 3 | à réclamer (#13) | `#D0101C` |
| 11 | `blade_dome` | Blade Dome / Dôme des lames | Shrine | `SEQUENCE` | 3 | à réclamer (#13) | `#7A0F1E` |
| 12 | `watchers` | Watchers / Veilleurs | Gaze | `CHANNEL` (appui bref = 1 coup) | 3 | à réclamer (#13) | `#C9A6FF` |
| 13 | `thunder_lance` | Thunder Lance / Lance-tonnerre | Zeus's Spear | `CHARGE` | 3 | à réclamer (#13) | `#F4F07A` |
| 14 | `apogee` | Apogee / Apogée | Zenith | `CHARGE` | 3 | à réclamer (#13) | `#FFB347` |
| 15 | `plunge` | Plunge / Piqué | Nadir | `CHARGE` | 3 | à réclamer (#13) | `#8CD3A0` |
| 16 | `star_sigils` | Star Sigils / Sceaux stellaires | Constellation | `CHARGE` | 3 | à réclamer (#13) | `#AFC8FF` |
| 17 | `scarlet_shot` | Scarlet Shot / Tir écarlate | Vermilion | `TAP` | 3 | à réclamer (#13) | `#E0203A` |
| 18 | `amass` | Amass / Amas | Gather | `CHARGE` | 3 | à réclamer (#13) | `#5A4A3A` |
| 19 | `cataclysm` | Cataclysm / Cataclysme | Doom | `TAP` | 4 (option) | à réclamer | `#000000` |
| 20 | `stolen_sun` | Stolen Sun / Soleil volé | idée de Tommy-Jean | `CHARGE` | ultime | J | `#FFB000` |
| 21 | `annihilation` | Annihilation / Annihilation | idée de Tommy-Jean | `CHARGE` | 4 | J | `#9B30FF` |
| 22 | `golden_stream` | Golden Stream / Jet doré | idée de Tommy-Jean | `CHARGE` | 2 | J | `#F5DC3C` |

### 7.1 Vague 1 : élémentaires (équipe J, issue #12)

**1. Braise (`ember`)** — `CHARGE`
- Charge : `chargeTicks` 30, `minChargeTicks` 4. Mana : 8 → 25. Cooldown : 15 ticks.
- Une boule de feu grossit au bout du bâton (rayon visuel 0,3 → 1,2). Au relâchement : projectile, vitesse 1,6 bloc/tick, légère gravité (0,01).
- Impact : 4 → 10 dégâts à la cible touchée, 2 → 5 dans un rayon de 1,5 → 3,5 blocs. Met le feu aux entités (3 → 6 s).
- Monde : allume du feu sur les blocs inflammables du rayon (1 bloc sur 3). Herbe → terre stérile (`coarse_dirt`) : « sol brûlé ». Feuilles touchées → détruites. Neige / glace fondues (glace → eau).
- Sons : `fire_charge.use` au lancement, `generic.explode` (volume bas) à l'impact.

**2. Frimas (`rime`)** — `CHANNEL`
- Ouverture : 4 mana, puis 0,5 / tick (10 / s). `maxChannelTicks` 120. Cooldown : 20 ticks.
- Un cône de froid (portée 7, angle 35°) part du bâton.
- Entités dans le cône : Lenteur II tant qu'elles y sont, compteur de gel vanilla (`ticksFrozen`) +4 / tick, 1 dégât / s.
- Monde (dans le cône, au sol) : eau source → glace givrée (`frosted_ice`, fond seule) ; si on canalise 3 s au même endroit → `ice` temporaire 60 s. Feu → éteint. Lave source → obsidienne ; lave qui coule → pierre. Herbe → couche de neige. Herbe haute et fleurs → détruites (« blanchies »).
- Sons : `powder_snow.step` en boucle, `glass.break` (bas) quand l'eau gèle.

**3. Bourrasque (`gust`)** — `CHARGE`
- Charge : `chargeTicks` 25, `minChargeTicks` 2. Mana : 6 → 18. Cooldown : 10 ticks.
- Un souffle en cône : portée 6 → 12, angle 20° → 60° selon la charge.
- Entités : poussées dans la direction du regard (force 0,8 → 2,4), 0 dégât. Projectiles renvoyés. Objets au sol emportés.
- Monde : herbes hautes, fleurs et feuilles touchées : 30 % → 60 % de chances d'être arrachées (objet lâché). Feu dans le cône : attisé (le feu se propage sur 1 à 2 blocs voisins). Bougies et torches au sol : éteintes / cassées.
- Bonus : si on vise à plus de 60° vers le bas, le lanceur est propulsé vers le haut (force 0,6 → 1,4) et ne prend pas de dégâts de chute pendant 3 s.
- Sons : `breeze.wind_burst` (ou `elytra.flying` court).

**4. Floraison (`bloom`)** — `CHANNEL`
- Ouverture : 2 mana, puis 0,25 / tick (5 / s). `maxChannelTicks` 200. Cooldown : 20 ticks.
- Une zone de rayon 2 → 6 (grandit pendant 3 s) au point visé (portée 20).
- Monde, répare ce que les autres sorts abîment : terre stérile, terre et sentier → herbe ; neige en couche → retirée ; glace temporaire → eau ; feu → éteint ; cratères : rien (pas de remplissage de trous). Puis, sur l'herbe : herbe haute et fleurs (5 % / bloc / s), effet poudre d'os sur cultures et pousses (1 par seconde).
- Entités vivantes alliées dans la zone (joueurs, animaux, lanceur compris) : Régénération I tant qu'elles y sont. Morts-vivants : 1 dégât / s.
- Sons : `bone_meal.use`, `azalea_leaves.place`.

### 7.2 Vague 2 : zone et gravité (équipe T, issue #6)

**5. Chute d'étoile (`starfall`)** — `PRIMED`
- `castTicks` 40. Mana : 35. Cooldown : 100 ticks. Portée de visée : 48.
- Un anneau doré apparaît 20 blocs au-dessus du point visé et se resserre pendant 2 s. On peut bouger le point visé pendant la préparation. Relâcher trop tôt : annulé, 75 % rendu.
- À la fin : explosion au point visé, rayon 4, 16 dégâts au centre (décroissant). Cratère creusé (sphère aplatie rayon 4, profondeur 3), sans objets lâchés. Ne déclenche pas le TNT en chaîne au-delà de la vanilla.
- Sons : `beacon.activate` pendant la charge, `generic.explode` + `lightning_bolt.thunder` à l'impact.

**6. Gueule du vide (`void_maw`)** — `CHANNEL`
- Ouverture : 10, puis 0,6 / tick. `maxChannelTicks` 160. Cooldown : 120 ticks.
- Un trou noir s'ouvre 6 blocs devant le lanceur (fixe une fois ouvert).
- Pendant l'ouverture : attire entités et objets dans un rayon de 10 (force croissante vers le centre). Les entités au centre sont « avalées » (invisibles, immobiles, 1 dégât / s). Blocs non solides (herbe, fleurs, neige, feuilles) dans un rayon de 5 : arrachés et avalés.
- À la fermeture (relâchement, mana vide ou fin) : tout ce qui a été avalé est recraché dans des directions aléatoires (force 2,0, 6 dégâts) ; les blocs avalés redeviennent des blocs qui tombent (`FallingBlockEntity`).
- Sons : `portal.ambient` en boucle, `wither.shoot` à la fermeture.

**7. Cyclone (`cyclone`)** — `STEER`
- Ouverture : 12, puis 0,3 / tick. Cooldown : 160 ticks.
- Une tornade (entité, hauteur 8, rayon 2) naît au sol au point visé (portée 24). Tant qu'on maintient, elle se dirige vers le point visé (vitesse 0,35 bloc/tick). Au relâchement, elle continue tout droit pendant 8 s puis se dissipe.
- Elle soulève et fait tourner les entités (montée jusqu'à 8 blocs, puis éjectées) ; 2 dégâts / s. Arrache herbe, fleurs, feuilles, neige sur son passage. Éteint le feu… ou le répand si elle a traversé du feu (devient tornade de feu pendant 4 s : met le feu aux entités).
- Sons : `elytra.flying` en boucle (pitch bas).

**8. Orbe abyssal (`abyss_orb`)** — `STEER`
- Ouverture : 15, puis 0,5 / tick. `maxChannelTicks` 200. Cooldown : 200 ticks.
- Un orbe bleu suit le regard à 8 blocs du lanceur (vitesse max 0,6 bloc/tick).
- Il absorbe les blocs dans un rayon de 2,5 (dureté ≤ 3 : terre, pierre, bois, feuilles… y compris de petites constructions), jusqu'à 400 blocs, et attire les entités proches (rayon 6).
- Au relâchement : explosion de rayon `2 + blocs absorbés / 40` (max 10), dégâts 8 + 1 par 20 blocs (max 24). Pas de bloc restitué.
- Sons : `conduit.ambient` en boucle, `generic.explode` à la fin.

### 7.3 Vague 3 : avancés (à découper sort par sort, issue #13)

**9. Stase (`stasis`)** — appui bref ou maintien
- Appui bref (< 6 ticks) : **figer** 6 s, rayon 16. Mana 30, cooldown 400 ticks. Toutes les entités sauf le lanceur : IA arrêtée, mouvement nul, gravité nulle, projectiles suspendus en l'air. Ils reprennent à la fin, avec leur vitesse d'origine. Teinte sépia légère côté client pour le lanceur.
- Maintien : **rembobiner**. 2 mana / tick. Annule les entrées du journal `SpellWorldEdits` (section 5) dans un rayon de 32, de la plus récente à la plus ancienne, 64 blocs par tick. Ne touche qu'aux changements faits par les sorts.

**10. Faille (`rift`)** — `SEQUENCE`
- Mana 40, cooldown 300 ticks.
- Appui : le lanceur entre en phase de tracé (8 s max ; il ne peut plus bouger, les entités dans un rayon de 24 sont ralenties à Lenteur IV). On trace avec le **regard** : clic gauche enfoncé = début d'un trait là où l'on regarde, on tourne la tête, relâché = fin (deux clics marchent aussi) ; **3 traits max**, dans n'importe quelle direction (ciel, horizon, sol ; horizontal ou vertical). Les traits sont dessinés en traits pleins rouges sur une sphère de 12 blocs autour du lanceur.
- Relâchement : pour chaque trait, une **lame rouge pleine** (blocs d'affichage lumineux) jaillit du corps du lanceur jusqu'à **100 blocs** et balaie le trait. Le secteur balayé est tranché : fente de **3 blocs de large** (dégâts sur la même largeur), de 2 à 100 blocs du lanceur (arbres, montagnes…). Entités traversées : 14 dégâts par coupe. Blocs traversés (dureté ≤ 5) : détruits (sans objets, budget anti-lag). Le trait reste dessiné en rouge à 100 blocs (dans le ciel) 1,5 s après la dernière coupe.

**11. Dôme des lames (`blade_dome`)** — `SEQUENCE`
- Maintien 20 ticks pour élever un dôme rouge sombre de rayon 12 centré sur le lanceur. Pendant qu'on maintient : clic gauche = rythme **rapide**, sinon rythme **lent**. Relâcher = valider.
- Lent : 35 mana, une coupe toutes les 20 ticks. Rapide : 50 mana, toutes les 6 ticks. Dure 8 s. Cooldown : 600 ticks.
- Chaque coupe : 3 dégâts à toute entité dans le dôme (sauf lanceur) ; blocs non solides (herbe, fleurs, feuilles, cultures) tranchés.

**12. Veilleurs (`watchers`)** — `CHANNEL`, appui bref = un seul coup
- Deux grands yeux s'ouvrent 15 blocs au-dessus du point visé (portée 40), zone de rayon 5.
- Appui bref : 1 écrasement, 12 mana, cooldown 60 ticks. Maintien : 8 mana à l'ouverture, puis un écrasement toutes les 30 ticks à 10 mana chacun.
- Écrasement : 8 dégâts + poussée vers le bas ; feuilles, herbe, fleurs, verre détruits ; la surface de la zone s'enfonce d'1 bloc (terre/herbe/sable seulement).

**13. Lance-tonnerre (`thunder_lance`)** — `CHARGE`
- `chargeTicks` 40, `minChargeTicks` 20. Mana 20 → 40. Cooldown 160 ticks.
- Une lance d'éclair se forme au-dessus du lanceur. Au relâchement, lancée comme un trident (vitesse 2,5). Elle se plante dans le premier bloc ou entité.
- Puis 3 → 7 éclairs (vrais `LightningBolt`, sans feu si `blockEffects=NONE`) tombent à intervalles réguliers le long de la ligne lanceur → lance, en commençant par la lance.

**14. Apogée (`apogee`)** — `CHARGE`
- `chargeTicks` 40, `minChargeTicks` 10. Mana 25 → 40. Cooldown 200 ticks.
- Pendant la charge : un petit soleil grossit au bout du bâton et soulève le lanceur (jusqu'à 12 blocs, il plane). Relâchement : le lanceur est projeté vers le point visé (portée 40) ; pas de dégâts de chute.
- Impact : cratère de rayon 3, 10 dégâts autour, feu sur l'herbe. Si le cratère touche de l'eau, il s'en remplit ; une deuxième Apogée qui atterrit dans l'eau fait un nuage de vapeur (cécité 3 s autour).

**15. Piqué (`plunge`)** — `CHARGE`
- `chargeTicks` 60, `minChargeTicks` 30. Mana 30 → 45. Cooldown 300 ticks.
- Le lanceur puise dans l'herbe autour de lui (rayon 6 : herbe → terre) et s'élève très haut (jusqu'à y+40). Il vise d'en haut ; au relâchement, il fonce sur le point visé (il est le projectile).
- Impact : cratère de rayon 4, 14 dégâts, grosse projection vers l'extérieur. Pas de dégâts de chute.

**16. Sceaux stellaires (`star_sigils`)** — `CHARGE`
- Pendant le maintien, un cercle lumineux apparaît autour du lanceur toutes les 12 ticks (5 max). 6 mana par cercle. Cooldown 120 ticks.
- Relâchement : chaque cercle tire un projectile à tête chercheuse (5 dégâts) vers la créature hostile ou le joueur visé le plus proche du réticule (portée 32). Sans cible, ils partent tout droit.

**17. Tir écarlate (`scarlet_shot`)** — `TAP`
- 3 mana par tir. Rafales de 3 tirs max, au moins 3 ticks entre deux tirs ; après une rafale, pause de 20 ticks.
- Petit projectile rouge très rapide (vitesse 3, sans gravité, portée 48) : 3 dégâts, pas d'effet sur les blocs.

**18. Amas (`amass`)** — `CHARGE`
- Ne marche que de jour et si le lanceur regarde à moins de 30° du soleil ; sinon, échec avec son.
- `chargeTicks` 60. Mana 20 → 45. Cooldown 300 ticks.
- Pendant la charge, de petites perles noires apparaissent et arrachent herbe, terre, pierre et bois (dureté ≤ 2, rayon 10, 150 blocs max) qui s'agglomèrent en une boule au-dessus du lanceur. Relâchement : la boule est lancée vers le point visé et s'écrase (dégâts 6 + 1 par 10 blocs, les blocs retombent en tas).

### 7.4 Vague 4 : ultime (optionnelle)

**19. Cataclysme (`cataclysm`)** — `TAP`
- **Désactivé par défaut** (config `enableCataclysm=false`), op seulement, jamais obtenable en survie.
- Toute la mana (100 requis). Cooldown 1 h. Après 3 s d'avertissement (ciel noir, son grave), le ciel « s'ouvre » : rayon 24 autour du lanceur, tous les blocs non protégés sont arrachés vers le haut et disparaissent, toutes les entités (lanceur compris) prennent 40 dégâts. Ne peut pas être annulé.

**20. Soleil volé (`stolen_sun`)** — `CHARGE` — *idée de Tommy-Jean, pas inspirée de Small Magic*
- On arrache le vrai soleil de Minecraft du ciel et on le jette.
- Conditions : Surface (Overworld), soleil au-dessus de l'horizon, et le lanceur **regarde le soleil** (à moins de 25°). Sinon, message `message.arcanum.need_sun` et la charge n'avance pas.
- Mana : **100** (toute la barre), payée au relâchement. `chargeTicks` 60, `minChargeTicks` 60 : il faut tenir 3 s face au soleil. Cooldown : 1200 ticks (1 min). Si on relâche sans avoir tenu 3 s face au soleil : rien ne part et la mana est rendue.
- Pendant la charge : un rayon de lumière descend du soleil jusqu'au bâton, et un soleil miniature grossit au bout du bâton.
- Relâchement : le soleil part (vitesse 1,5 bloc/tick, sans gravité, portée 160). Il suit la créature ou le joueur visé au moment du relâchement, s'il y en a un.
- Impact :
  - **Nuit immédiate** : l'heure passe à minuit (18000) du jour en cours, puisque le soleil n'est plus là. Le jour revient normalement à l'aube suivante.
  - **Onde de choc** : rayon 136 blocs. Jusqu'à 68 blocs : 100 dégâts. De 68 à 136 : les dégâts baissent jusqu'à 0. Toutes les entités sont projetées vers l'extérieur et enflammées 10 s. Le lanceur n'est jamais touché.
  - **Cratère géant** : une sphère de rayon **68 blocs**, environ **5000 fois** le volume du trou d'une TNT. Elle est creusée de l'intérieur vers l'extérieur, au plus 2 000 blocs cassés et 16 000 positions lues par tick (environ 15 à 35 s au total selon la quantité de terrain), en `destroyQuiet` et seulement dans les chunks chargés, avec un anneau de particules qui suit l'onde. Tous les blocs passent par `ctx.edits()` (protection, liste noire, dureté ≤ 5 : bedrock et obsidienne restent). Aucun objet ne tombe.
- Sons : `block.beacon.activate` pendant la charge ; au relâchement, `entity.blaze.shoot` ; à l'impact, `entity.generic.explode` et `entity.lightning_bolt.thunder` très forts.
- ⚠️ Détruit une énorme partie du monde. Comme le Cataclysme, il devra être désactivable par la config (`enableStolenSun`) quand la config existera (phase D).

### 7.5 Idées en réserve (mode duel de Small Magic, pas encore planifiées)
`spark` (éclair rapide, `TAP`), `ward` (bouclier qui bloque les projectiles, `CHANNEL`), `rampart` (mur de pierre temporaire 5×3, `TAP`). À ajouter seulement après décision (section 11).

---

## 8. Contrat de l'API des sorts (issue #2, équipe T)

**Déjà fusionné (PR #15)** : `Spell` v0 avec `cast(ServerLevel, ServerPlayer)`, `SpellRegistry`, `Spells` (une ligne par sort), et les livres de test. Les sorts de la vague 1 peuvent commencer dessus.

Ci-dessous, la **cible v1** pour que les deux équipes codent pareil. L'équipe T peut changer les détails, mais doit garder ces capacités. Pour rester compatible, un sort v0 qui n'a que `cast(...)` peut être traité comme un sort `TAP`.

```java
public abstract class Spell {
    public abstract Identifier id();            // arcanum:<id>
    public abstract CastMode mode();
    public abstract SpellStats stats();          // tous les chiffres du sort

    public void onPress(SpellContext ctx) {}     // PRESS reçu, mana/cooldown déjà vérifiés
    public void onTick(SpellContext ctx) {}      // chaque tick tant que le sort est actif
    public void onSecondary(SpellContext ctx) {} // clic gauche pendant le sort
    public void onRelease(SpellContext ctx) {}   // RELEASE ; ctx.charge() ∈ [0,1]
    public void onEnd(SpellContext ctx, EndReason reason) {} // RELEASED, NO_MANA, MAX_TIME, CANCELLED, DIED
}

public enum CastMode { TAP, CHARGE, CHANNEL, STEER, PRIMED, SEQUENCE }

public record SpellStats(
    float manaMin, float manaMax, float manaPerTick,
    int cooldownTicks, int chargeTicks, int minChargeTicks,
    int castTicks, int maxChannelTicks, double range) {}
```

`SpellContext` donne : `caster()` (`ServerPlayer`), `level()`, `heldTicks()`, `charge()`, `aimHit(range)`, `spendMana(x)` (retourne false si insuffisante), `edits()` (`SpellWorldEdits`), `state()` (données propres au sort pendant qu'il est actif), `end()`.

Le **moteur** (pas les sorts) gère : vérification de mana et cooldown, calcul de la charge, paiement selon le mode (section 3), arrêt à mana vide, synchronisation HUD.

Chaque sort est enregistré par une ligne dans `spell/Spells.java` (`SpellRegistry.register(new XSpell())`), ajout seulement.

**Prochaine étape de #2** : ajouter `CastMode`, `SpellStats`, `SpellContext` (même avec `edits()` qui écrit directement), puis la commande `/arcanum cast <id>`. En attendant, l'équipe J écrit la vague 1 sur `cast(...)` et range ses chiffres dans des constantes regroupées en haut de chaque fichier, pour les déplacer facilement dans `SpellStats`.

---

## 9. Définition de « fini » pour un sort

- [ ] Fichier `spell/impl/<Nom>Spell.java`, enregistré dans `Spells.java`, modèle de livre `assets/arcanum/items/<id>_book.json`, chiffres dans son `SpellStats`, identiques à la section 7.
- [ ] Toutes les modifications de blocs passent par `SpellWorldEdits` ; le sort marche avec `blockEffects` = `FULL`, `TEMPORARY` et `NONE`.
- [ ] Aucun code client dans `src/main` ; particules et sons envoyés par le serveur.
- [ ] Particules et son provisoire (section 7), couleur du sort respectée.
- [ ] Clés de traduction (`spell.arcanum.<id>`, `spell.arcanum.<id>.desc`, `item.arcanum.<id>_book`) en `en_us`, `fr_fr`, `fr_ca`. Icône 16×16 `textures/spell/<id>.png`.
- [ ] `./gradlew build` passe. Testé avec son livre (ou `/arcanum cast <id>`) en solo, et sur serveur dédié (`runServer`) si possible.
- [ ] Ligne ajoutée dans la PR : « à tester en jeu par un humain : … » (ce qu'il faut regarder).

---

## 10. Ordre de construction

| Phase | Équipe T (Tsukanix) | Équipe J (Tommy-Jean) | Bloqué par |
|---|---|---|---|
| **A. Fondations** | #2 API des sorts (version minimale d'abord) → #3 mana → #4 bâton, lancement, réseau, roue → #5 HUD | #7 ce document → #8 README → #10 traductions (clés de tous les sorts) → #9 textures (bâton + 19 icônes) → #11 particules de base (anneau, cône, dôme, traînée) | J : rien |
| **🧑 Test 1** | Tommy et Tsukanix testent bâton + mana + HUD avec un sort de debug | | A |
| **B. Vagues 1 et 2** | #6 vague 2 (Chute d'étoile, Gueule du vide, Cyclone, Orbe abyssal) + `SpellWorldEdits` complet (journal, budget, config) | #12 vague 1 (Braise, Frimas, Bourrasque, Floraison) | #2 |
| **🧑 Test 2** | Équilibrage des vagues 1 et 2, mise à jour des chiffres ici | | B |
| **C. Vague 3** | #13 découpée en une issue par sort ; chaque équipe réclame à tour de rôle. Stase après le journal de `SpellWorldEdits`. | | B |
| **D. Finition** | Config, recettes, tomes, grimoire, test multijoueur, .jar (étapes 20 à 22) ; #14 datagen | Livre/guide en jeu, textures et sons finaux intégrés | C |
| **E. Option** | Cataclysme, sorts en réserve | | D |

---

## 11. Journal des décisions de design

| Date | Décision | Par |
|---|---|---|
| 2026-12-17 | Version 0.1 de ce document proposée | Tommy-Jean (équipe J) |
| 2026-12-17 | Validé par Tommy-Jean : roue (R) **et** accroupi + molette ; tous les sorts débloqués pendant le développement, tomes en phase D ; effets sur les blocs `FULL` par défaut (`TEMPORARY` en option) ; Cataclysme ajouté en dernier, désactivé par défaut, op seulement ; sorts du mode duel gardés en réserve ; noms des sorts acceptés tels quels | Tommy-Jean |
| 2026-12-17 | Ajout du sort n° 20 **Soleil volé** (`stolen_sun`), idée de Tommy-Jean : arracher le soleil, le jeter, onde de choc, cratère de rayon 68 (≈ 5000 TNT), nuit immédiate | Tommy-Jean |
| 2026-12-17 | Soleil volé, anti-lag (issue #29) : cratère à 2 000 blocs/tick au lieu de 6 000 (≈ 15–35 s au lieu de 10 s), `destroyQuiet`, jamais dans un chunk non chargé ; lancement raté sans cooldown | Tommy-Jean (équipe J) |
| 2026-12-17 | Soleil volé, vague 5 + demande de Tommy-Jean : charge 1,5 s, vol 5 s max à vitesse 3, recharge 20 s ; dégâts de base 400 (×2,5) ; sphère de choc qui grandit jusqu'à 136 blocs, flash et secousse d'écran ; **cratère creusé d'un seul coup** (`SpellWorldEdits.destroyNow`, hors budget, essai demandé par Tommy-Jean : « on verra si ça plante ») | Tommy-Jean |
| 2026-12-17 | Annihilation : rayon effacé 1,5 → 7 blocs selon la charge, sphère visible qui grossit pendant la charge (0,3 → 3,5), bord du trou marqué par un cercle ; Jet doré : efface une sphère de rayon 1 → 3,5 au point d'impact (comme la 1re version d'Annihilation), durée 3 s inchangée | Tommy-Jean |
| 2026-12-17 | Soleil volé, vague 6 (#46) : pendant la charge, un disque solaire (style de cercle `sun_disc`, texture générée) grandit à 90 blocs jusqu'à couvrir tout le ciel, bords d'écran orangés ; flash blanc au lancement | Tommy-Jean (équipe J) |
| 2026-12-17 | Vague 3, moitié J (#13), valeurs manquantes choisies : Tir écarlate, éclats gérés hors du sort (le sort finit tout de suite, cooldown 3 ticks entre deux tirs ; après le 3e tir, le sort reste actif 20 ticks = pause) ; Sceaux stellaires en `CHARGE` 0 → 30 mana sur 60 ticks (6 par cercle), cible dans un cône de 30° autour du réticule, étoiles qui cassent verre/feuilles/plantes touchés ; Lance-tonnerre : 6 dégâts si la lance se plante dans une créature, éclairs vanilla en visuel seulement, dégâts faits par le sort (5 par éclair, rayon 2,5, feu 5 s) pour ne jamais toucher le lanceur, herbe brûlée, sable → verre, feu autour ; Apogée : dégâts dans un rayon de 5, vol à 2 blocs/tick ; Veilleurs : maintien de 15 s au plus, relâché après 6 ticks sans écrasement = un écrasement (10 mana), la zone suit le regard en douceur | Tommy-Jean (équipe J) |
| 2026-12-17 | Demande de Tommy-Jean : au premier spawn, **seulement le bâton** (plus de livre par sort ; `/arcanum books` les donne toujours) ; bâton en main, touche **R** = écran de choix des sorts (tous les sorts sauf `test`, clic = sort choisi) ; la molette accroupi parcourt tous les sorts | Tommy-Jean (équipe J) |
| 2026-12-17 | Vague 7 (#51), demande de Tsukanix : nouveau sort **Singularité** (`singularity`, CHANNEL, équipe T), le « grand trou noir ». Il s'ouvre 8 blocs au-dessus du point visé (portée 40) ; disque noir + 2 anneaux toujours face au joueur (`BlackHoleDisc`) ; attire à 26 blocs ; arrache tous les blocs d'une sphère qui grandit jusqu'à r16 en 6 s (96 blocs/tick ; blocs protégés et sol sous les pieds du lanceur épargnés). **Rien ne ressort** (blocs détruits, objets avalés supprimés), contrairement à la Gueule du vide. Effondrement au relâchement : 12 dégâts (×2,5) à r22. Mana : 30 + 0,5/tick, 20 s max. |
| 2026-12-17 | Soleil volé, vague 7 (#51) : à l'impact, **voile de lumière** plein écran (`ScreenFx.veil`), au moins 2 s, puis tenu tant que le jeu du joueur reconstruit l'affichage des blocs (8 s de plus au plus) ; onde de choc (1,8 bloc/tick) et anneau au sol (2,4) plus lents, champignon 11 s au lieu de 8, joués après le voile. |
| 2026-12-17 | Cyclone, vague 7 (#51), demande de Tsukanix (image `tornade-geante.webp`) : **tornade géante**, entonnoir de 34 blocs (pointe r1,2, haut r13, plafond de nuages r26) fait de petits morceaux (particules `twister`, 5 émetteurs/tick, le client crée les morceaux) ; créatures soulevées jusqu'à 10 blocs dans un rayon de 3 ; végétation arrachée jusqu'à 8 blocs de haut (cimes des arbres) ; sillon r3 (3 blocs / 3 ticks) ; 16 débris en orbite + 24 blocs portés. |
| 2026-12-17 | Demande de Tsukanix : `golden_stream` s'affiche **« La pisse à Mick »** (FR) / « Mick's Piss » (EN). L'identifiant ne change pas (les mondes existants gardent le sort). |
| 2026-12-17 | Faille, demande de Tommy-Jean : coupe de 6 blocs au-dessus du sol jusqu'à **50 blocs de profondeur** ; tracé en glissant (clic gauche enfoncé = début, relâché = fin ; le clic-clic marche toujours ; nouvelle entrée moteur `SECONDARY_RELEASE` / `Spell.onSecondaryRelease`) ; coupes visibles en rouge pendant le tracé ; tracé 8 s au lieu de 5 ; au relâchement, une ligne rouge part du lanceur et parcourt chaque coupe en tranchant au passage (1,2 bloc/tick) ; couleur `#FFFFFF` → rouge `#D0101C` | Tommy-Jean (équipe J) |
| 2026-12-17 | Annihilation, vague 7 (#51), demande de Tsukanix (reprise par l'équipe T) : la charge commence par une **sphère rouge et une sphère bleue** qui tournent l'une autour de l'autre en se rapprochant et **fusionnent en mauve** à 60 % de la charge (flash, anneaux des deux couleurs) ; la sphère mauve grossit ensuite de 1,4 à 3,5. Relâché avant la fusion : les sphères se rejoignent en 6 ticks, puis le tir. Dégâts, rayons et portée inchangés. |
| 2026-12-17 | Cyclone, vague 7b : **beaucoup plus de blocs emportés** : sillon r4, jusqu'à 4 blocs tous les 2 ticks, 80 en l'air (au lieu de 24), végétation 24 ; plafond d'effets de ce sort relevé à 112 (nouveau `FxScope.allowUpTo`, 128 au plus) ; planches, laine, boue, mousse, foin, citrouilles et melons arrachés aussi ; les 40 derniers ticks, plus d'arrachage et les blocs retombent peu à peu (4/tick au plus). |
| 2026-12-17 | Faille, demande de Tommy-Jean : la coupe suit le **regard** et non plus le sol. Les traits se dessinent avec le regard (n'importe quelle direction), la lame tranche tout le secteur jusqu'à **100 blocs** du lanceur (fente de 3 blocs de large, plus de coupe verticale de 50 blocs de profondeur ni de chute de blocs) ; la ligne rouge devient une **lame pleine** (nouvel effet moteur `Beam` / `FxScope.beam` : bloc d'affichage étiré, lumineux) ; portée 48 → 100 | Tommy-Jean (équipe J) |
| 2026-12-17 | Vague 8 (docs/PROMPT-VAGUE8.md), demande de Tsukanix, équipe T seule (pause de Thom) : 3 nouveaux sorts, nos noms et nos designs. **Dragon-Tonnerre** (`thunder_dragon`, CHARGE, mana 25 à 45, charge 30 ticks) : ruée de 8 à 20 blocs selon la charge, dragon d'écailles de foudre fait par le client, tête 3D, 4 silhouettes, brûlures 5 s ; au rengainage (10 ticks après l'arrivée) **18** de base × (0,6 + 0,4 × charge) à 1,8 bloc du trajet, projection sur le côté, Lenteur II 3 s. **Colosse spectral** (`spectral_colossus`, CHANNEL, 20 puis 0,3/tick, 30 s max) : niveaux à 0, 3 et 7 s (Résistance II, III, IV ; projectiles renvoyés ; niveau 3 sans recul) ; clic gauche : poing **8** de base (zone 3 blocs à 4 blocs devant, sol meuble creusé), épée **20** de base (arc de 180°, 7 blocs, végétation fauchée). Le colosse se tient autour et derrière le lanceur : rien devant les yeux en vue à la première personne. **Foreuse titan** (`titan_drill`, TAP, mana 60) : mecha original, perceuse ×3, tunnel rond de rayon 2,5 sur **30 blocs** (inclinaison ±40°), **40** de base et fort recul. Réglages serveur : `config/arcanum.properties` (multiplicateur, `terrain`, dégâts des 3 sorts, `titanDrill.terrain`). |
| 2026-12-17 | Vague 8b, demande de Tsukanix (Thom en vacances). **Dragon-Tonnerre** : modèles réparés (tête hors limites -16..32, UV > 16 : le modèle entier ne chargeait pas) ; charge : quelques arcs au sol seulement, rien à hauteur des yeux. **Colosse spectral** refait : TAP, **30 s**, le lanceur monte de **4 blocs** au cœur d'un géant de 12 blocs aux proportions d'un personnage ; clic gauche : épée (**20** de base, demi-disque de 11 blocs) ; clic droit maintenu : garde (épée levée, bouclier, aucun dégât, Résistance V, repousse) ; **Q** : souffle de feu (**6** de base + feu, 18 blocs). Moteur : clic droit / Q transmis au sort actif (`Spell.onUse/onUseRelease/onAbility`, `SpellControls`). **Foreuse titan** : perceuse géante aussi large que le cratère du Soleil volé (rayon **68**), entonnoir à 45° puis tunnel (~136 blocs) ; creusement par `BulkEdits` (15 ms/tick, sections vides sautées, sans mise à jour des voisins), la perceuse avance au rythme du creusement. **Lune volée** (`stolen_moon`, CHARGE, mana 100) : nouveau sort, pendant du Soleil volé ; s'il fait jour, minuit d'un coup ; à l'impact, voile de givre, onde de froid (**40** de base, gel, Lenteur III), les **3 couches** de surface sur 68 blocs deviennent glace compacte (veines de glace bleue), sauf si la surface est à plus de 40 blocs de l'impact en hauteur ; effet **Pas lunaire** 3 min : pas de glissade sur la glace, **Q** = pilier de glace (**24** de base, 16 ticks entre deux). Réglages : `stolenMoon.damage`, `stolenMoon.pillarDamage`, `stolenMoon.terrain`, `spectralColossus.breathDamage` (remplace `punchDamage`). |
| 2026-12-17 | Vague 9, demande de Tsukanix. **Lune volée** : Pas lunaire donne aussi **+40 % de vitesse** et un **saut plus haut** (+0,2 de force de saut, +3 blocs de chute sans dégâts), sur la même icône. **Colosse spectral** : le lanceur **se déplace** (vol lent 0,03, entre 3 et 6 blocs au-dessus du sol) et le géant marche avec lui (pieds au sol, relief lissé, jambes qui balancent) ; corps **translucide** (`giant_ghost_*`). **Visée libre pendant la charge** (tous les sorts) : le bout du bâton passe en bas à droite de l'écran ; pendant qu'un sort est maintenu, les particules qui naîtraient à moins de 5 blocs dans un cône de 12° autour du regard ne sont pas envoyées au lanceur (`SpellViewGuard`, réglage `fx.clearAim`) ; sphères d'Annihilation levées au-dessus de la ligne de visée (elles partent vers le point visé) ; petits cercles d'Apogée et de Frimas dans la main. **Soleil volé** : musique « Caelum Ruens » (piste de Tsukanix) en deux parties, la montée pendant la saisie, la chute à l'impact (reprise forte sur l'explosion, silence avec la nuit, dernier coup 16,2 s après l'impact avec une ultime onde de lumière) ; canal Juke-box, réglage `stolenSun.music`. |
| 2026-12-17 | Vague 10, demande de Tsukanix. **Lune volée** : le jour revient à la fin (le soleil remonte en 3 s jusqu'à l'heure d'avant la nuit forcée, ou jusqu'au matin si la lune était déjà levée ; d'un coup si le sort s'arrête avant). **Cyclone** : aspire toutes les créatures (joueurs, monstres, animaux) jusqu'à **15 blocs** (×5, cercle au sol = la zone), les fait tourner dans l'entonnoir avec **1** de dégâts de base par seconde, puis les **éjecte entre 25 et 50 blocs** au bout de **7 s** (ou quand la tornade s'éteint) ; pas reprises pendant 4 s. **Lance-tonnerre** : le lanceur monte de **20 blocs** au lancement et reste immobile en l'air pendant la charge, puis redescend en chute lente une fois la lance partie (ou si le sort est annulé). **Jet doré** renommé « La piss à Mick » (toutes les langues). **Annihilation** : l'animation de charge de la vague 9 reste, mais l'attaque reprend l'alignement d'avant (départ devant les yeux, direction du regard). **Égide** (`ward`, TAP, mana 40) : nouveau sort, bulle de **5 blocs** de rayon qui suit le lanceur **30 s** ; dedans, aucune créature ne subit de dégâts (sauf `/kill` et le vide) et aucun sort ne casse ni ne change de bloc (`Wards`, vérifié dans `SpellWorldEdits` et `BulkEdits`) ; la bulle n'est pas un sort actif, on peut lancer d'autres sorts depuis l'intérieur. **Écran des sorts** : plusieurs pages (6 colonnes et 3 rangées au plus), flèches, molette, touches ← →. |
| 2026-12-17 | Vague 11, demande de Tsukanix (vidéos de référence : « textures plus lisses et moins cubiques », **sans changer les effets ni les interactions**). **Particules** : les particules de Minecraft utilisées par les sorts (poussière colorée, nuages, fumées, flammes, baguette de l'End, flocons, étincelles, explosions, portails, rafale…) sont des dessins de 8 px agrandis, d'où l'aspect cubique ; elles sont remplacées par 12 particules maison lisses (`SoftParticles`, `ArcanumParticles.GLOW`…`GUST`) qui reproduisent leur mouvement (même usage de la vitesse, durée et taille proches). Seules restent celles de Minecraft pour les éclats de blocs, le miel et les éclaboussures. Toutes les textures de particules sont redessinées en 128 ou 256 px avec bords adoucis et halo (`tools/textures/hd/lisse.ps1`, `Hd.Soften`) ; les petites textures des modèles d'effets (16 à 64 px) sont agrandies et lissées à 128 px. **Bâtons** : un bâton par sort (`<sort>_staff`, `SpellStaffItem`) à la place des livres, chacun avec sa texture de 64 px (forme de tête, matière du manche, couleur du sort : `batons.ps1`, `Hd.Staff`) ; le bâton maître est gardé (tous les sorts, sans limite) et redessiné. **Lancements** : 10 par bâton de sort (`StaffCharges`, composants `charges` / `max_charges`), affichés dans l'info-bulle et par une barre ; un lancement réussi en retire un, à 0 le bâton refuse de lancer. `/arcanum staffs` (alias `books`), `/arcanum recharge`, onglet créatif « Arcanum ». La phase suivante (calibrage, table de rechargement, sanctuaire, Colisée, 4 tiers) est décrite dans `docs/PROMPT-EQUILIBRAGE.md`. |
| 2026-12-17 | Vague 12, demande de Tsukanix. **Gueule du vide et Singularité** : on vise ; une sphère suit le regard à 30 blocs tant qu'on maintient (mode CHARGE), le trou noir s'ouvre au relâchement à cet endroit et vit seul (7 s / 15 s). Les créatures ne sont plus avalées : elles tournoient autour (`Orbits.orbit`) en souffrant chaque seconde, puis sont projetées très haut à la fin (`Orbits.launch`). Les objets sont toujours avalés. **Singularité deux fois plus grosse** : disque 2,4→9, aspiration 52, sphère de blocs 32 (200 blocs/tick), onde de choc 44, flotte 16 blocs au-dessus du sol. **Bourrasque** : les créatures touchées sont projetées à 50 blocs (`CycloneSpell.ejectVelocity`). **Lune volée** : sous Pas lunaire, les dégâts infligés par le lanceur sont doublés (`LivingEntityMixin`). **Bâtons de sort** : temps de recharge = `SpellStats.cooldownTicks()` (Égide : 30 s), en `ItemCooldowns` de Minecraft, visible sur l'objet dans la barre ; pas sur le bâton maître. Info-bulle : description détaillée, dégâts (valeurs ×2,5 déjà appliquées), défense, durée, recharge (clés `spell.arcanum.<id>.damage/.defense/.duration`). |
| 2026-12-17 | Vague 13, demande de Tsukanix. **Bourrasque** : projection à 100 blocs. **Armure d'archimage** (`gear/ArchmageArmor`, 4 pièces, recette : pièce en diamant entourée d'améthystes et de perles de l'Ender). Avec la panoplie complète : deux appuis rapides sur Sauter font bondir très haut, deux appuis rapides sur une touche de déplacement font esquiver de 50 blocs dans cette direction. Les deux se combinent, chacun a 5 s de recharge, et l'armure supprime les dégâts de chute. **Lune volée** : musique « Lune dérobée » (piste de Tsukanix, `tools/audio/lune_volee_musique.ps1`) ; la montée joue pendant qu'on arrache la lune, le temps fort de la piste (30 s) tombe sur l'impact. **Équilibrage et gameplay** : tiers, table de rechargement, sanctuaires, bâtons vierges du Colisée (voir `docs/PROMPT-EQUILIBRAGE.md`, §8). |
| 2026-12-18 | Vague 14, demande de Tsukanix. **Sceaux stellaires** : 20 étoiles par cercle (100 à pleine charge) en 3,5 s, portée 200 blocs, passent en tier 3. **Tier 1** : lancements illimités. **Nouveau sort Rempart de mana** (tier 1, maintenu, 8 mana/s) : 60 % des dégâts absorbés, coup mortel évité contre 20 mana. **Colosse spectral** : jambières, cuissards et bottes opaques. **Royaume médiéval** : métropole en grappe d'environ 40 quartiers (`CityClusterPlacement`). **Lune volée** : musique « L'Astre de Givre ». **Sanctuaires** : construits au tick suivant (la version d'avant bloquait le serveur). |
| 2026-12-21 | Vague 15, demande de Tsukanix. **Lune volée** : glace sur 250 blocs de rayon. **Faille** : dès que la lame touche un bloc, la coupe continue 200 blocs plus loin (même fente, mêmes dégâts). **Rempart de mana** : cercle HD, icône (écu et goutte), carapace d'alvéoles. **Royaume médiéval** : une seule métropole, centrée sur l'origine, apparition en son centre ; ses quartiers se posent sur tous les biomes. Fiches par sort : `docs/PROMPT-SORTS.md`. |
| 2026-12-21 | **Foreuse titan, refonte « mécha »** livrée par Tsukanix (kit Titan-Drill) : nouveaux modèles et textures HD, saut arrière du lanceur avant le tir (annulé avec remboursement s'il n'y a pas de trajectoire sûre), creusement tranche par tranche selon la dureté, musique « Hélice de braise » en trois parties, réglages `titanDrill.music` et `titanDrill.fx`. Rayon, longueur, coût et dégâts inchangés. |
| 2026-12-21 | **Métropole optimisée** (demande de Tsukanix : le monde rame à la création). Mesure : l'assemblage jigsaw coûtait 37 à 41 s (pire quartier 5 à 6 s) ; `beard_box` négligeable. Nouveau découpage : 341 petits quartiers (profondeur 5, rayon 40, pas 5) → 8 à 14 s au total, pire quartier 0,15 s, surface bâtie +50 %. Une place pour ~1 quartier sur 5. Apparition calculée sans générer les tronçons. |
| 2026-12-21 | **Métropole prégénérée** (demande de Tsukanix : mieux vaut une création de monde plus longue que du lag en jeu). Toute la ville est générée sous l'écran de chargement d'un monde neuf, par lots relâchés et sauvegardés ; une seule fois par monde ; réglage `city.pregenerate`. |
| 2026-12-21 | **Singularité, refonte « Horizon de verre »** livrée par Tsukanix (kit Singularite) : textures HD du cœur et des voiles, orbite inclinée et plafonnée, saut de recul conditionnel avec atterrissage vérifié, appuis du lanceur épargnés, contraction finale, onde de choc seulement au bout des 300 ticks (pas après une annulation), écran moins assombri et secoué, musique en deux parties, réglages `singularity.*`. Coût, recharge, rayons et dégâts de base inchangés. |
| 2026-12-21 | **Métropole : îlots et moins de villageois** (demande de Tsukanix) : six îlots de 3-4 maisons accolées prioritaires, un villageois au plus par îlot, aucun dans les maisons seules ni les rues, plus de golems aux portes. Créatures 9 378 → 1 349, pièces −46 %. Les 5 tests de la Singularité ont chacun leur lot (ils se gênaient entre eux). |
| 2026-12-21 | **Singularité : visée et lanceur** (demande de Tsukanix) : le trou naît sur le viseur (avant : 16 blocs au-dessus du point visé dès qu'on regardait le sol) ; après 5 s le lanceur est aspiré lui aussi, sans aucun dégât, et redescend en chute lente. Test `singularityTakesCaster`. |
| 2026-12-21 | Soleil volé, demande de Tommy-Jean (inspiré de l'allure des mods d'explosion nucléaire, code et textures à nous) : **flash** blanc vu jusqu'à 1500 blocs, **halo de condensation**, **mur de poussière** au ras du sol (suit le relief, 260 blocs), **boule de feu** qui refroidit (blanc → orange → rouge → gris) et **champignon** de ~150 blocs (tige + chapeau en anneau qui s'enroule, 28 modèles `nuke_puff`) qui tient 45 s puis s'efface en 10 s ; bruit et secousse en retard selon la distance (8,5 blocs/tick). Onde de choc : mêmes dégâts (400, 136 blocs) mais frappe quand le mur de poussière arrive (cratère : tout de suite). **Terre brûlée sur 1000 blocs** (`Wasteland`, option `stolenSun.wasteland`) : sol vitrifié jusqu'à 130 blocs, terre grossière et cendre jusqu'à 450, terre morte au-delà, bord irrégulier 900–1000 ; plus d'herbe, feuilles, fleurs, neige ; souches 0 / 1 / 1–3 blocs, troncs couchés ; 3 feux par tronçon près du cratère, 1 plus loin, jamais à moins de 2 blocs de ce qui brûle, 1 sur 5 permanent sur magma ; **bâtiments en ruine** par grappes de 3 × 3 × 3, ~90 % près du cratère → ~10 % au bord (ce qui brûle et le haut d'abord) ; coffres, minerais, eau, Égide et sanctuaires intacts. Tronçons chargés tout de suite (budget BulkEdits), les autres à leur premier chargement, zones sauvegardées ; la Stase ne la rembobine pas. | Tommy-Jean (équipe J) |
| 2026-12-21 | Soleil volé, retour de Tommy-Jean après essai. **Onde de choc** : visible dès l'explosion, front à **50 blocs/s** (2,5 blocs/tick) du centre jusqu'à 1000 blocs (~20 s) : mur de poussière de sprites (`dust_wall`, textures puff, ~15 blocs de haut, éclairé au moins à 10 la nuit) envoyé à chaque joueur sur la partie du cercle à moins de 300 blocs de lui, et anneau de pression pâle dans l'air (`pressure_ring`, texture à nous). Dégâts : frappe au passage du même front, toujours jusqu'à 136 blocs. **Voile de lumière de la vague 7 retiré** (il restait jusqu'à ~11 s pendant la reconstruction des tronçons et cachait l'onde) ; flash de l'explosion ramené à 0,5 (~5 ticks). **Terre brûlée au passage du front** (`Wasteland.Wave`) au lieu d'une passe du centre vers l'extérieur ; un tronçon chargé devant le front l'attend. **Feu** (feux, braises de magma, feux de camp) seulement jusqu'à 100 blocs du centre, de moins en moins après le bord du cratère. | Tommy-Jean (équipe J) |
| 2026-12-21 | Soleil volé, demande de Tommy-Jean (image de référence, code et textures à nous). **Champignon** de 300 blocs dessiné par le client à partir d'un seul paquet (`BlastPayload`, `client/fx/blast`, textures `billow_*` de `tools/textures/FumeeSoleil.java`), 60 s ; réglage client `smokeQuality=low/medium/high`. Remplace les 28 modèles `nuke_puff`, les particules `dust_wall` et `pressure_ring`, le halo, les blocs projetés et les particules de l'impact. **Onde** : mur de poussière sur tout le cercle (40 blocs de haut, 12 à 1000 blocs, 500 sprites au plus), anneau de pression 3 s, secousse et poussière quand elle atteint le joueur. **Cratère** creusé derrière le front (~1,4 s, `Crater`) au lieu d'un seul tick ; la Stase ne le rembobine plus. **Dégâts** : au passage du front partout, cratère compris (400, 136 blocs : inchangé). **Rien ne tombe** (`NoDrops`) : ni objet, ni expérience, ni bloc qui tombe ; les coffres du cratère disparaissent avec leur contenu (sauf sanctuaires et Égide), ceux de la terre brûlée restent ; le butin de mort des joueurs est normal. Heure de l'impact sauvegardée : l'onde reprend après un redémarrage. | Tommy-Jean (équipe J) |
| 2026-12-21 | **Foreuse titan : saut de 5 blocs en arrière et 20 de haut** (demande de Tsukanix ; avant : environ 4 et 12). Atterrissage accepté jusqu'à 3 blocs plus haut ou plus bas ; aucun dégât de chute, même si le sort est interrompu en l'air. Test `titanDrillJump`. |
| 2026-12-21 | **But cosmique** (`cosmic_goal`, tier 4), nouveau sort demandé par Tsukanix : on vise avec un point de chute en particules, une voiture-fusée fait un flip dans le ballon, le but explose (100 au centre, 14 blocs), puis une chanteuse hologramme chante 8 mesures et chaque mesure démolit plus loin (14 à 48 blocs, 15 par onde). Bâton 3D avec la voiture pour tête. Voiture, chanteuse, chanson et voix originales (`tools/textures/but_cosmique.py`, `tools/audio/but_cosmique.py`). Tests `cosmicGoal`, `cosmicGoalCancel`. |
| 2026-12-22 | **Premier lot des nouveaux sorts** (`docs/FICHES-SORTS.md`) : Grappin runique (tier 1), Mur levé (tier 2), Mascaret (tier 3), Orgue des tempêtes (tier 4). Choix faits en codant : le Mur levé est fait de barrières invisibles (`TempBlocks`, remises même après un arrêt brutal) sous des modèles de pierre, et `Ramparts` compte ses dégâts ; l'Orgue lâché avant 1,5 s est annulé sans rien coûter ; une vague se brise pan par pan contre un obstacle plus haut qu'elle. Textures : `tools/textures/lot1.py` ; sons : `tools/audio/orgue_tempetes.py`. |
| 2026-12-22 | **Deuxième lot, tier 1** (`docs/FICHES-SORTS.md`) : Éventail d'acier, Fouet d'eau, Croissant de vent, Rune-piège. Choix faits en codant : une garde levée encaisse la première lame de l'éventail (à moitié, comme tout coup) et fait ricocher les autres ; le ruban du fouet est fait de 12 modèles, pour qu'il se courbe vraiment ; un mur entre le croissant et son lanceur le disperse sans rien rendre ; la Rune-piège finit son lancement tout de suite et vit à part (`SnareRuneSpell.Rune`), ne réagit ni aux bêtes paisibles ni aux alliés, et tient celle qui l'a déclenchée jusqu'à 3,3 blocs. Textures : `tools/textures/lot2.py` ; sons : `tools/audio/lot2.py`. |
| 2026-12-22 | **Troisième lot** (`docs/FICHES-SORTS.md`) : Rémanence, Paume-miroir, Fil de vie (tier 1), Mines de givre (tier 2). Choix faits en codant : la ruée est mesurée d'avance avec la boîte du joueur et reste à plat (elle monte une marche, jamais un mur) ; chaque silhouette naît quand le lanceur l'a dépassée de 1,3 bloc, pour ne pas cacher sa vue ; un client en retard est encore poussé jusqu'au bout de sa ruée ; la Paume-miroir retourne les projectiles du jeu et, de nos sorts, seulement Braise, Tir écarlate et Éventail d'acier (leur coup est pris avant les dégâts et une étoile le rapporte) ; un trident renvoyé reste à son propriétaire ; le Fil de vie accepte joueurs du même camp, bêtes apprivoisées, villageois et golems ; deux champs de mines au plus par lanceur, 60 ticks de gel hors Colisée, 20 dedans. |
| 2026-12-22 | **Cohorte de pierre** (tier 4, `docs/FICHES-SORTS.md` n° 28), donnée par le raid de la Citadelle. Choix faits en codant : les soldats sont une vraie créature à nous (`summon.Summon`), sans cerveau, que le sort place à chaque tick et qui disparaît avec lui ; on peut lancer d'autres sorts pendant la marche, Q ordonne alors toujours la charge ; leurs boucliers arrêtent flèches et boules de feu adverses et, de nos sorts, les tirs droits (Braise, Tir écarlate, Éventail d'acier, Croissant de vent, Lance-foudre, Perce-soleil), mais ni les zones ni les ultimes ; un coup de face est à moitié absorbé ; pendant la charge chacun se rabat sur l'ennemi le plus proche de sa ligne, et un mur les brise. Modèles : `tools/invocations/modeles.py` ; textures : `tools/textures/ultimes.py` ; sons : `tools/audio/cohorte_pierre.py`. |
| 2026-12-22 | **Aube première** (tier 4, `docs/FICHES-SORTS.md` n° 30), donnée par le raid des Arbres-mondes. Choix faits en codant : la nuit et l'aurore sont un voile de modèles au bord de la zone (jamais un effet plein écran), ouvert derrière le soleil ; la prière se fait sur place (à plus de 1,6 bloc du départ, elle est rompue sans rien coûter) ; dix soins, un toutes les 20 ticks après le lever ; le bouclier passe par un plafond d'absorption temporaire et rend à la fin celui que l'allié avait déjà ; les morts-vivants ralentissent, jamais un boss ; en raid, `Raids.raise` relève les deux alliés à terre les plus proches. Textures : `tools/textures/ultimes.py` ; sons : `tools/audio/aube_premiere.py`. |
| 2026-12-22 | **Baleine céleste** (tier 4, `docs/FICHES-SORTS.md` n° 27). Choix faits en codant : c'est une vraie créature (`summon.Summon`, 8 places), que ses passagers montent pour de bon ; s'accroupir la quitte, en chute lente ; les passagers sont lâchés juste avant qu'elle bascule ; elle garde 20 blocs de hauteur (moins si la carte a un plafond) et contourne ce qu'elle ne peut pas franchir ; le plongeon vise le regard, à 16 blocs au plus de son aplomb ; il faut 14 blocs de ciel libre, sinon la mana revient ; un appel coupé rend la moitié de la mana ; 80 dégâts reçus affaiblissent le plongeon et la vague. La nage est un morceau de 8 s (quatre mesures à trois temps) plutôt qu'une boucle de 2 s. Modèle : `tools/invocations/modeles.py` ; textures : `tools/textures/ultimes.py` ; sons : `tools/audio/baleine_celeste.py`. |
| 2026-12-22 | **Colonne du zénith** (tier 4, n° 24). Choix faits en codant : elle se coupe par des coups jusqu'à la fin de la colonne (`Spell.exposed`), pas seulement pendant l'incantation ; elle vitrifie en verre teinté, noir et brun ; sous un plafond très haut, c'est le sol visé qui change, pas le plafond. |
| 2026-12-22 | **Tranche-horizon** (tier 4, n° 25). Choix faits en codant : deux secondes de clic suffisent, la suite se fait seule ; la direction est fixée avec la hauteur ; la tranche retirée suit le sol colonne par colonne, les blocs du dessus restent en l'air ; portes, lits et coffres sont épargnés ; une Égide abrite tout son dos, vu d'en haut. |
| 2026-12-22 | **Domaine du verdict** (tier 4, n° 26). Choix faits en codant : une créature qui ne lance pas de sort reçoit une lame par coup porté (une par seconde au plus) ; les boss de raid ne sont pas retenus par les murs ; les alliés du lanceur sont enfermés aussi ; les lames tombent à 3 ticks d'écart, donc une garde n'en arrête qu'une. |
| 2026-12-22 | **Quatrième lot** (tier 2) : Moulin à runes, Doubles d'encre, Pluie claire, Deux-Portes. Choix faits en codant : le sort fait bouger lui-même les doubles (au Colisée, un mannequin de Minecraft ne bouge pas) ; la pluie vise l'ennemi en vue, sinon le point regardé ; les traits du moulin sont dessinés étirés sur leur chemin, car ils vont trop vite pour être vus. |
| 2026-12-22 | **Cinquième lot** (tier 3) : Chaînes du silence, Obus-faucon, Essaim de cuivre, Heure lente, Parure d'orage, Route des vents, Cloche du serment, Bosquet-cœur. Choix faits en codant : le faucon tourne vers ce que le lanceur regarde (la cible en vue d'abord), pas dans une direction parallèle ; collé à sa cible, le porteur de la parure bondit derrière elle ; sauter sur la route garde l'élan et libère 12 ticks ; la route n'a pas de teinte d'équipe ; la cloche retient aussi les sorts lancés de dessous ; l'arbre fait six modèles au lieu de douze ; les joueurs ennemis perdent 40 % de vitesse dans l'Heure lente même hors du Colisée, les monstres 60 %. |
| 2026-12-24 | **Refonte des tiers** (demande de Tsukanix). Règle : tier 1 rapide et petit ; tier 2 zone moyenne et soutien de groupe ; tier 3 grande zone ou gros dégâts ; tier 4 destruction massive, un lancer peut tuer un Warden. Changent de tier : Bourrasque, Floraison, Piqué (1 vers 2, combo gardé) ; Route des vents, Cloche du serment, Bosquet-cœur, Essaim de cuivre, Chaînes du silence, La piss à Mick (3 vers 2) ; Aube première (4 vers 2) ; Baleine céleste (4 vers 3) ; Sceaux stellaires (3 vers 4, avec musique). Résultat : 13, 22, 11 et 12 sorts. |
| 2026-12-24 | **Deux sorts fondus** : Tranche-horizon dans Faille, Parure d'orage dans Dragon-Tonnerre. Les sorts d'avant le grand chantier passent en premier et ne changent pas. Les anciens bâtons deviennent ceux du sort gardé (`SpellRegistry.RENAMED`). |
| 2026-12-24 | **Demandes par sort** : Rémanence 20 blocs ; Éventail d'acier 36 blocs ; Grappin 224 blocs, plus rapide de loin ; Croissant de vent à pleine taille sans charge ; Paume-miroir ouverte plus longtemps ; Rune-piège 7,2 blocs ; Heure lente 48 blocs, jusqu'à l'arrêt complet ; Pluie claire purifie les alliés et ronge les morts-vivants ; Mur levé arrête Perce-soleil et Faille ; Doubles d'encre autonomes ; Cohorte de cinquante soldats ; chaleur du Zénith à 250 blocs (40 au Colisée) ; sceaux du Domaine visibles de partout. |
| 2026-12-24 | **Dégâts au niveau du tier** (base) : Obus-faucon 48, Dôme des lames 6 par coupe, Mascaret 14, Gueule du vide 4,5 et 13, Cyclone 12 et 3, Singularité 8 et 80, Annihilation 50 à 200, Domaine du verdict 50 par lame, Dragon-Tonnerre 48, Foreuse titan 134, But cosmique 86, Orgue 22,25 par note et orage à neuf notes justes. Aube première ne soigne plus : bouclier de 20 (6 au Colisée). Bosquet-cœur soigne moins et donne plus de fruits. |
| 2026-12-24 | **Coups perdus réparés** (Tir écarlate, Lance-tonnerre, Dôme des lames, Sceaux stellaires) : `damageCooldownTime = 0` à la place de `setInvulnerableTime(0)`, qui ne suffisait pas contre les monstres. |
| 2026-12-24 | **Arbre du monde** (`world_tree`, tier 4, demande de Tsukanix) : arbre permanent de 200 blocs, zone de 100 blocs, monstres brûlés, joueurs soignés et invulnérables, blocs réparés, cultures accélérées. Choix faits en codant, à confirmer : 15 s de protection (5 s en raid, 3 s au Colisée) et seulement dans la zone ; réparation des 5 dernières minutes, sans les blocs à inventaire ; un seul arbre par 100 blocs, relancer le complète ; ciel ouvert et 60 blocs de hauteur au moins ; petit arbre provisoire sur les cartes de combat ; `/arcanum worldtree remove` pour le retirer. |
| 2026-12-24 | **Terme « bêta »** (demande de Tsukanix) : un sort de `SpellTiers.BETA` affiche « (bêta) » après son nom et celui de son bâton. World Tree est le seul. Devenir officiel = quitter la liste, une fois l'histoire et les structures dans le mod |

Toute modification d'un chiffre, d'un nom ou d'un mode passe par une ligne ici, dans la même PR.
