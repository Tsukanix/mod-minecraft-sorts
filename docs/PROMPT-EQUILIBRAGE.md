# Arcanum : prompt de la phase « calibrage, équilibrage et gameplay »

> ⚠️ **À lire avant de toucher à l'équilibrage ou au gameplay.**
> Ce document rassemble les idées de Tsukanix (17 décembre 2026) pour la prochaine grande phase du mod.
> Si tu lances cette phase, ou si tu veux changer une idée qui s'y rattache, lis-le d'abord. Cela couvre les lancements par bâton, la puissance des sorts, la recharge, les structures, l'arène et les tiers.
> Signale ensuite le changement sur l'issue #51 (labels `équipe-tsukanix` / `équipe-tommy`) **avant** de coder, et mets à jour ce fichier : la section 8 (« Journal des décisions ») sert à ça.
> Une idée qui contredit ce document n'est pas une erreur : elle doit être **dite, discutée et notée ici**, pas appliquée en silence.

---

## 0. Où on en est

> **Vague 13 (17 décembre 2026) : la phase a démarré.** Déjà dans le mod :
> - **Tiers** dans `spell/SpellTiers.java` (seul endroit), lancements par tier : illimité (tier 1, vague 14) / 14 / 8 / 3 ;
> - **table de rechargement** (`block/RechargeTable.java`) ;
> - **sanctuaires** (`world/Sanctuary.java`) ;
> - **bâtons vierges du Colisée** et `/arcanum colisee start|stop|kit` (`arena/`).
>
> Il reste : le banc d'essai chiffré, et la **carte** du Colisée (Thom la cherche). Le score, la réapparition et la fin de partie sont faits (21 décembre, voir §8). Les tableaux ci-dessous décrivent l'état d'origine (vague 11) ; le journal (§8) dit ce qui a été décidé.

### État à la vague 11

| Élément | État | Fichiers |
|---|---|---|
| **Bâton maître** (`arcanum:staff`) | Tous les sorts, choix avec la touche R ou Maj + molette, **sans limite** de lancements. Créatif seulement depuis le 2026-12-28 ; en survie, le bâton des souvenirs (`arcanum:memory_staff`) lance de la même façon les sorts appris dans le Bassin. | `item/StaffItem.java`, `item/ModItems.java` |
| **Bâton de sort** (`arcanum:<sort>_staff`, un par sort) | Remplace les anciens livres. Lance toujours son sort (pas de choix). Chaque bâton a sa propre texture (`tools/textures/hd/batons.ps1`). | `item/SpellStaffItem.java` |
| **Lancements par bâton** | **10 pour tous les sorts.** Un lancement réussi en retire 1 (aussi en créatif). À 0, le bâton refuse de lancer (« Bâton épuisé ») mais reste dans l'inventaire. On voit le nombre dans l'info-bulle et par une barre sous l'objet. | `item/StaffCharges.java` (composants `arcanum:charges` et `arcanum:max_charges`) |
| **Recharge provisoire** | `/arcanum recharge` remet à plein le bâton en main (outil de test, à remplacer par la table). | `ArcanumCommands.java` |
| **Tous les bâtons d'un coup** | `/arcanum staffs` (alias `/arcanum books`) et l'onglet créatif « Arcanum ». | `StarterBooks.java`, `ModItems.java` |
| **Mana** | Toujours là, en plus des lancements. En créatif : mana pleine. | `mana/` |

**Points d'ancrage prévus pour la suite :**
- `StaffCharges.maxFor(Spell)` renvoie aujourd'hui `DEFAULT = 10`. C'est **le seul endroit** où mettre le nombre de lancements par sort.
- Le maximum est **écrit sur chaque bâton** (`max_charges`). Un changement de calibrage ne modifie donc pas les bâtons déjà en jeu ; seuls les nouveaux bâtons l'utilisent.
- `StaffCharges.refill(stack)` est déjà la fonction que la table de rechargement appellera.
- Un lancement est compté au moment où le sort **démarre** (`ArcanumNetwork`, action PRESS). À décider pendant le calibrage : faut-il rendre le lancement quand le sort s'annule de lui-même ? Par exemple Soleil volé sans viser le soleil, qui rend déjà sa mana.

---

## 1. Calibrage de la force des sorts

**But :** qu'aucun sort ne domine tous les autres et que chaque bâton ait un nombre de lancements juste.

À faire :
1. **Mesurer** chaque sort : dégâts réels (en tenant compte du multiplicateur `SpellDamage`, environ ×2,5), zone, blocs détruits, durée, mana, temps de charge. Les gametests peuvent sortir ces chiffres automatiquement : un test « banc d'essai » par sort, sur des mannequins.
2. **Classer** chaque sort dans un des 4 tiers (section 5).
3. **Fixer les lancements par bâton** selon le tier, dans `StaffCharges.maxFor`. Point de départ proposé, à ajuster en jouant :

   | Tier | Lancements par bâton |
   |---|---|
   | 1 (de base) | 20 |
   | 2 | 14 |
   | 3 | 8 |
   | 4 (ultime) | 3 |

4. **Ajuster les sorts eux-mêmes** (dégâts, mana, rayon) seulement si le nombre de lancements ne suffit pas à les équilibrer. Tout changement de comportement d'un sort doit être **demandé ou validé par Tsukanix**. Règle permanente : on ne change pas les effets et interactions des sorts sans demande.

**Garde-fous :**
- La puissance spectaculaire est voulue (vagues 5 à 10 : « chaque sort doit être spectaculaire », « baucoup de déga »). L'équilibrage passe d'abord par la **rareté** (lancements, tiers, structures), pas par un affaiblissement visuel.
- Le **bâton maître** reste illimité : c'est l'outil de test et de création. Décision du 2026-12-28 (Tsukanix) : il est retiré de la survie, le bâton des souvenirs prend sa recette.

---

## 2. Table de rechargement

**Idée de Tsukanix :** un bloc « table de rechargement ». On y pose un bâton de sort et **jusqu'à 8 objets** : cela **réinitialise** le bâton (lancements remis à plein).

**Fabrication de la table (décidée par Tsukanix, 17 décembre 2026) :**

| Ingrédient | Quantité |
|---|---|
| Catalyseur de sculk (`minecraft:sculk_catalyst`) | 1 |
| Étoile du Nether (`minecraft:nether_star`) | 4 |
| Totem d'immortalité (`minecraft:totem_of_undying`) | 1 |

Ces 6 objets entrent dans une recette d'établi : `data/arcanum/recipe/recharge_table.json`. La disposition dans la grille reste à choisir ; on peut aussi faire une recette sans forme. Cette recette coûteuse est voulue : la table est un objet de fin de partie.

À concevoir :
- **Bloc** `arcanum:recharge_table` : modèle et texture dans le style lisse de la vague 11, une recette, et un écran avec 1 case pour le bâton, 8 cases pour les ingrédients et 1 bouton ou 1 case de sortie.
- **La liste des ingrédients** (jusqu'à 8) dépend du sort ou du tier. Proposition de départ, à valider :
  - Tier 1 : 2 à 3 objets communs (cristal d'améthyste, poudre de redstone, lapis…).
  - Tier 4 : jusqu'à 8 objets dont un rare (étoile du Nether, écho de sculk, fragment ancien…).
  - Chaque sort peut avoir un ingrédient « signature » lié à son thème (Soleil volé : poudre de blaze ; Lune volée : glace bleue ; Égide : carapace de tortue…).
- **Données :** une recette par sort ou par tier dans un fichier JSON de données (`data/arcanum/recharge/<sort>.json`), pas dans le code. On veut pouvoir calibrer sans recompiler.
- **Règles à décider :** la recharge est-elle totale ou partielle ? Un bâton peut-il être rechargé à l'infini, ou s'use-t-il (maximum qui baisse à chaque recharge) ?
- Le code doit appeler `StaffCharges.refill(stack)`, ou une version partielle à ajouter dans la même classe.

---

## 3. Nouvelle structure : sanctuaire de sorts

**Idée de Tsukanix :** un nouveau type de structure, générée dans le monde, où l'on trouve **au hasard de 1 à 4 sorts**, c'est-à-dire des bâtons de sort.

À concevoir :
- **Structure** de worldgen (`data/arcanum/worldgen/structure/…`, `structure_set`, `template_pool`, NBT). Fréquence et biomes à définir : assez rare pour que les bâtons gardent leur valeur.
- **Butin** : table de loot `data/arcanum/loot_table/chests/sanctuary.json` qui donne **1 à 4 bâtons de sort**, pondérés par tier (les tiers 3 et 4 très rares). Les bâtons sortent **pleins** (composant `charges` = maximum).
- Visuel : notre style (cercles magiques, pierres runiques), **aucun asset copié** d'un autre mod ou jeu.
- Attention : les structures se chargent au démarrage du monde, et une erreur de JSON n'apparaît qu'à ce moment-là. Il faut tester avec un monde neuf et un gametest de génération.

---

## 4. Arène : le Colisée (carte intégrée, mode de jeu)

**Idée de Tsukanix :**
- Une **carte intégrée** du genre colisée, fournie avec le mod.
- Les joueurs **apparaissent au hasard** dans un certain rayon.
- Chaque joueur reçoit **10 bâtons vierges**. Sur chaque bâton, il **choisit un sort**, et **une fois choisi, il ne peut plus le changer**.
- Ces bâtons ont **les mêmes limites** que le bâton dédié au sort : même nombre de lancements, même mana.
- Les bâtons vierges sont **séparés en 4 tiers**, pour que les joueurs ne prennent pas tous les sorts les plus puissants.

Proposition de fonctionnement (à valider) :
- **Bâton vierge** `arcanum:blank_staff_t1` à `_t4` (ou un seul objet avec un composant `tier`). Au clic droit, il ouvre un écran qui ne montre **que les sorts de son tier**. Le choix transforme l'objet en `<sort>_staff` plein. C'est définitif : on réutilise exactement le bâton dédié, donc mêmes limites par construction.
- **Répartition des 10 bâtons** proposée : 4 × tier 1, 3 × tier 2, 2 × tier 3, 1 × tier 4. À régler pendant le calibrage.
- **La carte** : une dimension à part (`data/arcanum/dimension/colosseum.json`) ou un modèle NBT posé à la demande. Une commande `/arcanum arena start` téléporte les joueurs à des points au hasard dans le rayon et donne les 10 bâtons.
- **Fin de partie, score, réapparition, protection de l'arène** : l'arène ne doit pas être détruite par les sorts, ou alors elle est restaurée après chaque partie. On peut réutiliser le principe de `Wards.protects`, qui fait déjà refuser les modifications de blocs par les sorts.
- À trancher : en arène, les blocs détruits par les sorts sont-ils restaurés à la fin ? La mana est-elle normale ou pleine ?

---

## 5. Les 4 tiers (proposition à valider par Tsukanix)

Classement de départ selon la puissance actuelle (dégâts, zone, destruction, effet sur le monde) :

| Tier | Sorts |
|---|---|
| **1 : de base** | Braise (`ember`), Frimas (`rime`), Bourrasque (`gust`), Floraison (`bloom`), Piqué (`plunge`), Tir écarlate (`scarlet_shot`), Apogée (`apogee`) |
| **2 : avancé** | Chute d'étoile (`starfall`), Lance-tonnerre (`thunder_lance`), Sceaux stellaires (`star_sigils`), Veilleurs (`watchers`), Amas (`amass`), Orbe abyssal (`abyss_orb`), Égide (`ward`) |
| **3 : majeur** | Dôme des lames (`blade_dome`), Faille (`rift`), Stase (`stasis`), Cyclone (`cyclone`), Gueule du vide (`void_maw`), La piss à Mick (`golden_stream`), Dragon-Tonnerre (`thunder_dragon`) |
| **4 : ultime** | Singularité (`singularity`), Soleil volé (`stolen_sun`), Lune volée (`stolen_moon`), Annihilation (`annihilation`), Colosse spectral (`spectral_colossus`), Foreuse titan (`titan_drill`) |

*Vague 13 : classement appliqué dans `SpellTiers`.*
- Dragon-Tonnerre passe en tier 3 : une ligne de 20 blocs, 45 dégâts au plus.
- Colosse spectral passe en tier 4 : 30 s, 50 par coup, et une garde.
- Cataclysme n'existe pas comme sort : il est retiré.

- Le tier doit vivre **à un seul endroit** du code, par exemple un champ dans `SpellStats` ou une table `SpellTiers`. Lancements, ingrédients de recharge, butin des structures et bâtons vierges de l'arène le liront tous.
- Tout nouveau sort doit recevoir un tier dès sa création. Le test `SpellSmokeGameTests.spellStaffs` vérifie déjà que chaque sort a son bâton ; ajouter la même vérification pour le tier.

---

## 6. Ordre de travail conseillé

1. Ajouter le tier des sorts et un test qui l'exige pour chaque sort.
2. Faire le banc d'essai (gametests de mesure), puis le calibrage des lancements dans `StaffCharges.maxFor`.
3. Construire la table de rechargement (bloc, écran, recettes JSON).
4. Ajouter le sanctuaire (structure et butin).
5. Monter l'arène (bâtons vierges par tier, carte, commande de partie).

Chaque étape fait une PR à part, avec un gametest. On ne fusionne qu'avec une CI verte, et on ajoute une ligne au journal de `docs/DESIGN-SORTS.md`.

## 7. Règles qui restent valables

- **Assets maison seulement** : aucun nom, visuel ou son copié de Small Magic, d'autres mods ou d'animes.
- **Ne pas changer les effets et interactions des sorts** sans demande de Tsukanix. L'équilibrage se fait par les lancements, les tiers et la rareté.
- Le style graphique est celui de la vague 11 : textures lisses, halos doux, particules maison (`particle/SoftParticles.java` à la place de `ParticleTypes` dans les sorts).
- Coordination entre les équipes T et J : issue #51.

## 8. Journal des décisions

| Date | Décision | Par |
|---|---|---|
| 2026-12-22 | **Dragon-Tonnerre** : instantané (plus de charge), 60 blocs, libère d'une Tornade ou d'une Gueule du vide et protège 3 s contre elles. **Colisée** : Vitesse V pour tous les combattants. | Tsukanix (demande), équipe T |
| 2026-12-22 | **Foreuse titan** : départ instantané, 60 de base (40 avant). Au Colisée : 90 %, plein effet sur toute la largeur du tunnel ; elle ne s'arrête plus si le lanceur avance dedans. **Dôme des lames** : bloque aussi le double saut et l'esquive de l'armure d'archimage. | Tsukanix (demande), équipe T |
| 2026-12-22 | **Combos** : Soleil volé et Lune volée aussi, dès que l'astre est jeté. Un même lanceur ne peut pas avoir les deux en cours. | Tsukanix (demande), équipe T |
| 2026-12-22 | **Combos** (`Spell.combo()`) : les sorts de tier 1, Faille, La piss à Mick, Veilleurs et But cosmique continuent pendant qu'on en lance un autre ; +50 % de dégâts pour ces sorts. Colosse : saut de 20 blocs, épée jusqu'à 50 de haut. Dôme : suit le lanceur, ralentit, bloque le saut. Floraison : 3 points de vie par seconde. Égide : 60 s. Tir écarlate à tête chercheuse. Pilier de glace plus gros, fond après 7 s. Rempart : 80 %, effets négatifs bloqués. Lance-tonnerre : zone de 5 × 5 éclairs. JcJ : 2 pommes d'or par vie, bâton impossible à perdre. | Tsukanix (demande), équipe T |
| 2026-12-21 | **Grand Colisée** (`/arcanum pvp`, `arena/ArenaLevel`, `ColosseumPlan`, `ArenaRepair`) : arène de 240 × 200 dans sa propre dimension, qui se répare 15 s après les dégâts. Une seule règle du jeu, accord de Tsukanix et Tommy-Jean (`/arcanum colisee` = `/arcanum pvp`), nombres dans `ArenaRules` : réapparitions sans fin, premier à 10 éliminations ou meilleur score après 15 min, équipement de Tsukanix, 60 de vie (l'armure ne double plus), esquive de 20 blocs, retour possible en cours de partie. Remplace les 3 vies. L'expérience, la vie, la faim, les effets, la mana, la position et la dimension sont aussi rendus, même après un plantage. start et stop : l'hôte, même sans triche ; join et leave : tout le monde. | Tommy-Jean (demande), équipe J |
| 2026-12-21 | **Ciel du grand Colisée** : horloge à part (`arcanum:colosseum`), toujours le matin. Le soleil revient 20 s après un Soleil volé ; un seul sort du ciel à la fois. L'heure du monde de l'hôte ne bouge pas. | Tommy-Jean |
| 2026-12-21 | **Colisée, équipement** : 2 bâtons de tier 4 (11 bâtons : 4 / 3 / 2 / 2), armure d'archimage portée d'office qui double la vie (seulement pendant une partie), 64 pommes d'or ; tout est rendu à chaque réapparition. | Tsukanix |
| 2026-12-21 | **Colisée, règles** (`arena/ArenaMatch`) : 30 s de préparation sans dégâts, 3 vies (réglable), 3 s de protection après une réapparition, éliminé = spectateur, dernier en vie gagnant, 10 min au plus puis classement vies, éliminations. Seul : entraînement sans perte de vie. Inventaire, mode de jeu et position rendus à la fin, même après un plantage (inventaire et mode). | équipe T |
| 2026-12-17 | Bâton par sort à la place des livres, bâton maître gardé ; 10 lancements par bâton pour tous les sorts en attendant le calibrage. | Tsukanix (demande), équipe T (mise en œuvre) |
| 2026-12-17 | Recette de la table de rechargement : 1 catalyseur de sculk, 4 étoiles du Nether, 1 totem d'immortalité. | Tsukanix |
| 2026-12-17 | Vague 12 : temps de recharge sur les bâtons de sort (pas sur le bâton maître), visibles dans la barre d'objets ; descriptions avec dégâts, défense, durée et recharge. Les temps sont ceux de `SpellStats.cooldownTicks()` (Égide : 30 s). | Tsukanix (demande), équipe T |
| 2026-12-17 | **Vague 13, mise en place de la phase** : tiers selon zone d'effet et dégâts (`SpellTiers`) ; lancements 20 / 14 / 8 / 3. | Tsukanix (demande), équipe T |
| 2026-12-18 | **Vague 14** : tier 1 illimité ; Sceaux stellaires (100 étoiles) passent en tier 3 ; nouveau sort de tier 1 Rempart de mana (défense payée en mana, coup mortel évité). | Tsukanix (demande), équipe T |
| 2026-12-17 | **Table de rechargement** : l'écran 3 × 3 du distributeur. On y pose le bâton et les ingrédients de son tier, et la recharge se fait dès que tout y est. Recharge totale et illimitée. Ingrédients par tier, dans `RechargeTable` (en Java pour l'instant, pas encore en JSON) : T1 2 améthystes + 2 lapis · T2 4 améthystes + 4 poudres lumineuses + 1 lingot d'or · T3 2 diamants + 4 perles de l'Ender + 4 poudres de blaze + 1 bloc d'améthyste · T4 1 étoile du Nether + 2 éclats d'écho + 4 diamants + 4 perles + 2 blocs d'améthyste. | équipe T |
| 2026-12-17 | **Sanctuaire** : autel de 7 × 7 posé par le code à la génération d'un tronçon, à raison d'1 sur 450, sur sol sec. Il ne passe pas par le format des « features » JSON, qui a changé en 26.4. Son coffre contient de 1 à 4 bâtons pleins, tirés avec les poids T1 50 / T2 30 / T3 15 / T4 5. | équipe T |
| 2026-12-17 | **Colisée** : la carte est trouvée par Thom. Les bâtons vierges `blank_staff_t1..t4` deviennent, au clic droit, le bâton dédié du sort choisi (choix définitif). `/arcanum colisee start [rayon]` téléporte les joueurs et donne le kit 4 / 3 / 2 / 1, avec vie et mana pleines. **Pas de protection des blocs dans l'arène** (décision de Tsukanix). | Tsukanix, équipe T |
| 2026-12-17 | Idées de la phase suivante notées ici : table de rechargement (8 objets au plus), sanctuaire (1 à 4 sorts), Colisée (10 bâtons vierges, choix définitif, 4 tiers). Tiers et chiffres ci-dessus = **propositions** à valider. | Tsukanix (idées), équipe T (rédaction) |
