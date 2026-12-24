# Prompts par sort : design, spectacle et optimisation

> **Pour qui ?** Toute session (Claude ou humain) qui retouche un sort. Copiez d'abord le **prompt commun** (§1), puis
> la **fiche du sort** (§3). Les chiffres viennent du code au 21 décembre 2026 (vague 15). Le code fait foi : relisez le
> fichier du sort avant de changer quoi que ce soit.
>
> Pour viser un rendu précis (image de référence, vitesse, cible de performance), ajoutez le modèle de
> [`PROMPT-RESULTAT-PRECIS.md`](PROMPT-RESULTAT-PRECIS.md) §3.
>
> **Refonte du 24 décembre 2026 :** les tiers et plusieurs dégâts ont changé. Les tiers à jour sont dans le [guide](guide/sorts/README.md),
> et l'origine de chaque sort dans [`UNIVERS.md`](UNIVERS.md). Les sorts d'avant le grand chantier passent en premier, animation comprise.
>
> **Règle n° 1 (Tsukanix) :** on ne change ni l'effet ni le comportement d'un sort sans sa demande écrite. Une fiche dit
> ce qu'on *peut* améliorer (rendu, fluidité, robustesse), pas une permission de redessiner le sort.

---

## 1. Prompt commun (à coller en tête de chaque demande)

```text
Tu travailles sur Arcanum, mod Fabric pour Minecraft Java 26.4 (Fabric Loader 0.20.1, Fabric API 0.169.4+26.4,
Java 25, noms officiels Mojang, sans Yarn). Dépôt : E:\Projet (GitHub Tsukanix/mod-minecraft-sorts, branche main).
Réponds en français ; le code et ses identifiants sont en anglais, les commentaires en français.

Avant d'écrire :
1. Lis src/main/java/com/tsukanix/arcanum/spell/impl/<Sort>Spell.java en entier, puis SpellContext, SpellStats,
   SpellTiers et la fiche du sort dans docs/PROMPT-SORTS.md.
2. Vérifie chaque API 26.4 sur le jar des sources (.gradle/loom-cache/minecraftMaven/.../26.4-sources.jar) ;
   ne devine pas une méthode (ex. 26.4 : Entity.needsSync, pas hurtMarked ; ItemCooldowns.addCooldown(ItemStack,int)).

Règles du moteur (ne pas contourner) :
- Le serveur calcule tout. Le client n'envoie que des entrées (appui, relâche, clic gauche, Q).
- Dégâts : toujours ctx.damage(cible, base) (×2,5 et règle JcJ via ctx.canAffect). Jamais entity.hurt direct.
- Blocs : ctx.edits() (SpellWorldEdits) pour un sort normal ; BulkEdits.Job + Writer au-delà d'environ 2 000 blocs.
  Les deux respectent l'Égide (Wards.protects), la liste noire, la config « terrain » et le budget par tick.
- Ne jamais lire ni écrire le monde dans un événement de génération ou de chargement de tronçon
  (CHUNK_GENERATE, CHUNK_LOAD) : mettre en file et traiter au tick suivant, sinon le serveur se bloque.
- Effets : ctx.fx() (FxScope : cercles, rayons, modèles, débris), plafonnés et nettoyés à la fin du sort.
  Particules : SoftParticles, ArcanumParticles, ParticleShapes. Rien devant les yeux du lanceur pendant la charge
  (option fx.clearAim).
- Mana, recharge et lancements : par SpellStats et StaffCharges (tier 1 illimité ; tiers 2, 3 et 4 : 14 / 8 / 3).
- Un nouveau sort : une ligne dans Spells.java, un tier dans SpellTiers, une couleur dans SpellColors, un bâton
  (assets items/<id>_staff.json + models/item/staff/<id>.json + texture via tools/textures/hd/batons.ps1),
  les clés de langue spell.arcanum.<id>[.desc|.damage|.defense|.duration] et item.arcanum.<id>_staff en
  fr_ca, fr_fr et en_us (fichiers CRLF ; nom du sort et titre de musique identiques dans les trois), une ligne
  d'origine au registre de docs/UNIVERS.md (§5), et un test fumée dans SpellSmokeGameTests (COVERED + méthode).

Budget de performance (un serveur intégré moyen doit rester à 20 TPS) :
- au plus ~5 ms par tick pour un sort, hors file de blocs ; BulkEdits prend 15 ms par tick pour tous les travaux ;
- getEntitiesOfClass : une boîte serrée, au plus une fois par tick et par sort (ou toutes les 2 à 5 ticks) ;
- particules : au plus ~300 par tick et par sort ; au-delà de 64 blocs, utiliser SpellStage.far (force=true) avec
  parcimonie ; jamais une particule par bloc cassé ;
- aucune allocation par bloc dans une boucle chaude (BlockPos.MutableBlockPos, tableaux réutilisés) ;
- ne jamais charger un tronçon pour un effet (getChunkNow / isLoaded avant de lire).

Vérification obligatoire avant de pousser (local, pas d'attente de la CI GitHub) :
  .\gradlew.bat build    → « All N required tests passed :) ». Puis : commit sur main avec
  « Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com> », push, installation du jar si Minecraft est fermé.
Dis clairement ce qui n'a pas été vu en jeu.
```

---

## 2. Comment lire une fiche

- **Identité** : id, tier, mode de lancement, statistiques (`SpellStats`), dégâts affichés (×2,5 compris).
- **Intention** : ce que le joueur doit ressentir. C'est le cap pour tout ajustement visuel.
- **Pistes de spectacle** : améliorations de rendu qui ne changent pas le gameplay.
- **Optimisation** : les points chauds connus du code et ce qu'il faut mesurer ou changer.
- **Acceptation** : ce qu'un test ou un essai en jeu doit montrer.

Statistiques : `charge(manaMin, manaMax, ticksDeCharge, chargeMin, recharge, portée)`,
`channel(manaÀL'ouverture, manaParTick, ticksMax, recharge, portée)`, `tap(mana, recharge, portée)`,
`primed(mana, ticksD'incantation, recharge, portée)`. 20 ticks = 1 s.

---

## 3. Fiches

### Tier 1 : de base (lancements illimités)

#### Braise (`ember`) : CHARGE
- **Identité** : `charge(8, 25, 30, 4, 15, 48)`. 10 à 25 sur la cible, 5 à 12 autour. Vol de 3 s au plus.
- **Intention** : la boule de feu de départ, nerveuse et lisible ; plus on charge, plus elle grossit et rugit.
- **Spectacle** : traînée de braises qui retombent, cœur blanc qui pulse avec la charge, petit cratère roussi.
- **Optimisation** : 14 appels de particules ; regrouper la traînée en une ligne tous les 2 ticks au-delà de 24 blocs.
  Le feu posé à l'impact passe par `ctx.edits()` : le garder limité au rayon d'éclat.
- **Acceptation** : test fumée ; `TeamJSpellGameTests` (la Braise touche sa cible).

#### Frimas (`rime`) : CHANNEL
- **Identité** : `channel(4, 0.5, 120, 20, 7)`. 2,5 par seconde, 6 s au plus.
- **Intention** : un souffle de froid en cône court qui gèle l'eau et ralentit.
- **Spectacle** : cristaux qui poussent sur les blocs touchés, buée qui retombe.
- **Optimisation** : le gel de l'eau parcourt une boucle de blocs à chaque impulsion ; ne parcourir que le cône
  (pas le cube), toutes les 4 ticks, avec un `MutableBlockPos`.
- **Acceptation** : `TeamJSpellGameTests` (Frimas gèle l'eau).

#### Bourrasque (`gust`) : CHARGE
- **Identité** : `charge(6, 18, 25, 2, 10, 12)`. Pas de dégâts directs. Les créatures sont projetées à **100 blocs**
  (vitesse calculée par `CycloneSpell.ejectVelocity`).
- **Intention** : un coup de vent qui « vide la salle ».
- **Spectacle** : anneau d'air qui s'élargit, feuilles et herbes arrachées qui volent.
- **Optimisation** : une seule recherche d'entités au lancement ; synchroniser la vitesse (`needsSync`) une fois.
- **Acceptation** : le test « tornade, vitesse d'éjection » vérifie la distance ; la cible retombe vers 100 blocs.

#### Floraison (`bloom`) : CHANNEL
- **Identité** : `channel(2, 0.25, 200, 20, 20)`. 2,5 par seconde aux morts-vivants. Régénération pour les autres.
- **Intention** : le sort qui répare ; un jardin qui grandit sous le regard (rayon 2 → 6 en 3 s).
- **Spectacle** : fleurs qui éclosent en vague, pollen doré.
- **Optimisation** : la pousse parcourt `betweenClosed` sur 7 hauteurs ; arrêter dès `GROWTH_PER_PULSE` atteint,
  et ne lancer le rayon de visée qu'une fois toutes les 4 ticks (déjà fait : garder).
- **Acceptation** : `TeamJSpellGameTests` (Régénération donnée).

#### Tir écarlate (`scarlet_shot`) : TAP
- **Identité** : `tap(3, 3, 48)`. 7,5 par éclat.
- **Intention** : la mitraillette du mage ; on tapote, ça claque.
- **Spectacle** : éclats rouges en losange, petites étincelles à l'impact.
- **Optimisation** : sort spammé (tier 1 illimité) : pas d'objet d'effet par tir ; particules seulement.
- **Acceptation** : 20 tirs à la suite sans chute de TPS.

#### Apogée (`apogee`) : CHARGE
- **Identité** : `charge(25, 40, 40, 10, 200, 40)`. 25 dans 5 blocs à l'impact. Vol de 3 s au plus.
- **Intention** : bondir très haut, puis retomber en comète.
- **Spectacle** : colonne de lumière au décollage, onde au sol à la retombée.
- **Optimisation** : deux recherches d'entités ; la seconde seulement à l'impact. Chute : `resetFallDistance` une fois.
- **Acceptation** : pas de dégâts de chute pour le lanceur.

#### Piqué (`plunge`) : CHARGE
- **Identité** : `charge(30, 45, 60, 30, 300, 96)`. 35 à l'impact. Plongée de 4 s au plus.
- **Intention** : le plongeon du rapace ; on vise, on fond, ça explose.
- **Spectacle** : sillage en spirale, cratère et débris.
- **Optimisation** : 6 objets d'effet (le plus gros pour un tier 1) ; vérifier qu'ils se ferment à l'impact.
- **Acceptation** : le test fumée vérifie qu'aucune entité d'effet ne reste.

#### Rempart de mana (`mana_bulwark`) : CHANNEL (vague 14)
- **Identité** : `channel(2, 0.4, 600, 10, 0)`. 8 mana/s. 60 % des dégâts absorbés ; un coup mortel laisse un
  demi-cœur contre 20 mana (`ManaBulwarkSpell.absorb`, appelé par `LivingEntityMixin`).
- **Intention** : survivre de justesse à un ultime en payant cher en mana.
- **Spectacle** : cercle `mana_bulwark` sous les pieds, carapace d'alvéoles bleues, éclat à chaque coup absorbé.
- **Optimisation** : 4 particules toutes les 3 ticks ; `flare` est appelé à chaque coup (Singularité : un coup par
  seconde) ; le limiter à un par 5 ticks si un sort multi-coups arrive.
- **Acceptation** : `GameplayGameTests.manaBulwark` (40 % passent, coup mortel → 19 dégâts, −20 mana).

### Tier 2 : avancé (14 lancements)

#### Chute d'étoile (`starfall`) : PRIMED
- **Identité** : `primed(35, 40, 100, 48)`. 40 au centre, 10 au bord (5 blocs). 2 s d'incantation.
- **Intention** : on appelle une étoile, le ciel répond.
- **Spectacle** : point lumineux qui grossit dans le ciel, sillage, cratère fumant.
- **Optimisation** : 4 objets d'effet ; le cratère passe par `ctx.edits()` (budget) : rester sous 300 blocs.
- **Acceptation** : test fumée.

#### Lance-tonnerre (`thunder_lance`) : CHARGE
- **Identité** : `charge(20, 40, 40, 20, 160, 64)`. Lance 15, éclairs 12,5. Le lanceur monte à 20 blocs puis
  redescend en 10 s.
- **Intention** : le juge des cieux ; on s'élève, on frappe, on redescend en planant.
- **Spectacle** : éclairs ramifiés, peu de particules autour du joueur pendant la charge (demande de Tsukanix).
- **Optimisation** : 12 appels de particules et 4 éditions de blocs ; pendant la descente (10 s), ne rien recalculer
  d'autre que la position.
- **Acceptation** : pas de dégâts de chute ; textures des éclairs présentes.

#### Veilleurs (`watchers`) : CHANNEL
- **Identité** : `channel(8, 0, 300, 60, 40)`. 20 par coup. 15 s au plus.
- **Intention** : des yeux gardiens qui tirent seuls sur ce qui approche.
- **Spectacle** : yeux qui suivent leur cible, rayon fin à chaque tir.
- **Optimisation** : 2 boucles de blocs et 1 recherche d'entités ; la recherche de cible toutes les 5 ticks suffit.
- **Acceptation** : test fumée.

#### Amas (`amass`) : CHARGE
- **Identité** : `charge(20, 45, 60, 10, 300, 64)`. 15 plus 0,25 par bloc rassemblé.
- **Intention** : arracher le décor et le jeter en boule.
- **Spectacle** : blocs qui gravitent avant le lancer, éclatement en débris.
- **Optimisation** : chaque bloc rassemblé est un débris d'effet : plafonner (FxScope) et réutiliser le même modèle.
- **Acceptation** : test fumée ; aucune entité d'effet restante.

#### Orbe abyssal (`abyss_orb`) : STEER
- **Identité** : `channel(15, 0.5, 200, 200, 8)`. 20 à 60 à l'éclatement selon le sol dévoré. 10 s au plus.
- **Intention** : une bouche noire qu'on promène et qui mange le sol.
- **Spectacle** : bord qui ondule, aspiration visible des blocs.
- **Optimisation** : le sol dévoré passe par `ctx.edits()` ; plafonner les blocs par tick sous le budget.
- **Acceptation** : test fumée.

#### Égide (`ward`) : TAP
- **Identité** : `tap(40, 600, 0)`. Bulle de 5 blocs, 30 s : aucun dégât dedans, aucun bloc cassé par un sort.
- **Intention** : le refuge.
- **Spectacle** : alvéoles hexagonales, couronne au sommet.
- **Optimisation** : `Wards.protects` est appelé pour **chaque** bloc modifié par tous les sorts : garder la liste
  vide-test en premier et une distance au carré.
- **Acceptation** : `Wards` dans `EngineGameTests`.

### Tier 3 : majeur (8 lancements)

#### Dôme des lames (`blade_dome`) : SEQUENCE
- **Identité** : `SpellStats(35, 50, 0, 600, 20, 20, 0, 0, 12)`. 7,5 par coupe. 8 s.
- **Intention** : un dôme d'épées qui tournent ; il faut **voir** les épées.
- **Optimisation** : peu de particules ; les épées sont des modèles : réutiliser les mêmes objets d'un tick à l'autre.
- **Acceptation** : test fumée.

#### Faille (`rift`) : SEQUENCE
- **Identité** : `SpellStats(40, 40, 0, 300, 0, 0, 0, 0, 100)`. 35 par trait. Lame de 100 blocs ; **dès qu'elle
  touche un bloc, la coupe continue 200 blocs plus loin** (`BEYOND`, vague 15). Fente de 3 blocs.
- **Intention** : trancher le paysage d'un regard.
- **Optimisation (point chaud n° 1)** : `cutRange` lance un rayon tous les `STEP / (REACH + BEYOND)` radians, avec
  5 décalages tous les 0,6 bloc, sur 300 blocs : jusqu'à ~200 000 cases par tick. À faire :
  1. arrêter un rayon dès 200 blocs sans bloc non vide (zone vide = ciel) ;
  2. passer le `visited` (LongOpenHashSet) en un ensemble par tranche d'angle, vidé à chaque tick ;
  3. lire l'état via le tronçon (`getChunkNow`) plutôt que `level.getBlockState`.
  Mesurer avant et après avec un journal du temps passé par tick.
- **Acceptation** : test fumée ; essai en jeu sur une montagne (la fente traverse sans trou).

#### Stase (`stasis`) : SEQUENCE
- **Identité** : `SpellStats(30, 30, 0, 400, 0, 0, 0, 0, 16)`. Pas de dégâts. 6 s.
- **Intention** : figer le temps dans une bulle.
- **Optimisation** : 4 objets d'effet ; rien de lourd. Garder `EntityHold` pour figer (pas de téléportation par tick).

#### Cyclone (`cyclone`) : STEER
- **Identité** : `SpellStats(12, 12, 0.3, 160, 0, 0, 0, 0, 24)`. 10 par éclair, 2,5/s aux emportés. 8 s dirigée.
  Rayon d'aspiration ×5 (vague 7) ; éjection entre 25 et 50 blocs après 7 s.
- **Intention** : la tornade qui arrache la surface, avec des éclairs.
- **Optimisation** : 565 lignes ; la capture de blocs est la partie lourde : limiter les blocs arrachés par tick et
  réutiliser les débris. Recherche d'entités dans une boîte (pas une sphère) toutes les 2 ticks.

#### Gueule du vide (`void_maw`) : CHANNEL
- **Identité** : `charge(30, 30, 20, 10, 120, 30)`. 5/s en orbite, 15 à la fermeture. 7 s après le relâchement.
  Sphère de visée à 30 blocs ; tout ce qui vit tourne autour puis est projeté en l'air (`Orbits`).
- **Optimisation** : `Orbits` partagé avec la Singularité : un seul passage de recherche d'entités par tick.

#### La piss à Mick (`golden_stream`) : CHARGE
- **Identité** : `charge(10, 30, 40, 8, 200, 50)`. 2,5 toutes les 0,5 s. 3 s de jet.
- **Intention** : un jet doré ridicule et efficace (nom voulu par Tsukanix, ne pas le changer).
- **Optimisation** : 11 appels de particules : en faire une ligne par tick, pas une par goutte.

#### Dragon-Tonnerre (`thunder_dragon`) : CHARGE
- **Identité** : `charge(25, 45, 30, 6, 100, 20)`. 27 à 45 plus brûlure 5 s. Ruée instantanée.
- **Intention** : un dragon d'éclairs qui traverse la ligne de visée.
- **Optimisation** : 4 objets d'effet et 2 recherches d'entités ; une seule recherche le long du trajet suffit.

#### Sceaux stellaires (`star_sigils`) : CHARGE (tier 3 depuis la vague 14)
- **Identité** : `charge(0, 30, 60, 12, 120, 200)`. 12,5 par étoile. 20 étoiles par cercle, **100 à pleine
  charge**, tirées en 3,5 s, portée 200 blocs, vitesse 3,5 blocs/tick ; nouvelle cible si la première meurt.
- **Optimisation (point chaud n° 2)** : 100 étoiles vivantes à la fois → 100 `clip` et 100 recherches
  `firstEntityOnLine` par tick. À faire : une seule recherche d'entités par tick dans la boîte de toutes les étoiles,
  puis test de chaque étoile contre cette liste ; traînée tous les 2 ticks au-delà de 64 blocs.

### Tier 4 : ultime (3 lancements)

#### Singularité (`singularity`) : CHANNEL
- **Identité** : `charge(80, 80, 20, 10, 300, 30)`. 5/s en orbite, 30 à l'effondrement (onde 9 à 30). 15 s.
  Disque 9, aspiration 52, sphère de blocs 32, 200 blocs par tick, effondrement 44.
  Refonte « Horizon de verre » (kit de Tsukanix, décembre 2026) : cœur noir HD 1024 px, deux voiles de filaments,
  contraction finale (26 ticks) ; orbite inclinée de 20° plafonnée à 2,15 blocs/tick (attraction 1,65) ; saut de recul
  d'environ 7 blocs si le lanceur est au bord et qu'un atterrissage sûr existe (pas accroupi) ; colonnes d'appui
  épargnées ; **l'onde finale seulement si le cycle de 300 ticks va au bout** (une annulation n'en fait pas).
  Musique « Horizon de verre » (montée 15 s, effondrement 4,5 s). Réglages `singularity.escape`, `.terrain`, `.fx`
  (1 à 3), `.music`.
- **Optimisation** : 200 blocs/tick au plus, 8 000 positions examinées ; débris et éclats plafonnés par qualité
  (`singularity.fx=2` : 4 débris, 8 éclats par tick). Textures légères (512 et 256 px) dans le kit si la carte graphique
  peine. L'onde de choc fait une recherche de 44 blocs : une fois, pas par tick.
  21 déc. 2026 (Tsukanix) : **visée sur le viseur** (sur une surface, le trou naît juste devant le point visé, 3 blocs
  au-dessus au plus ; il ne flotte à 16 blocs que si l'on vise ses pieds) ; **après 5 s le lanceur est aspiré** dans
  l'orbite comme les autres, **sans aucun dégât** (ni d'orbite, ni d'onde, ni de chute : chute lente 12 s à la fin).
- **Acceptation** : `singularityFloor`, `singularityCancel`, `singularityEscape`, `singularityCeiling`, `singularityOrbit`,
  `singularityTakesCaster`.

#### Soleil volé (`stolen_sun`) : CHARGE
- **Identité** : `charge(100, 100, 30, 30, 400, 160)`. Jusqu'à 1000 au centre, 150 au moins dans l'onde. Cratère de
  68 blocs. Musique « Caelum Ruens » (`SpellMusic`).
- **Intention** : le soleil grandit jusqu'à couvrir le ciel, puis s'écrase.
- **Optimisation** : 29 appels de particules et 6 objets d'effet ; le cratère doit passer par `BulkEdits` (comme la
  Lune volée) s'il dépasse le budget ; préchauffer les tronçons pendant la longue animation, sans les charger de force.

#### Lune volée (`stolen_moon`) : CHARGE
- **Identité** : `charge(100, 100, 30, 30, 400, 160)`. Jusqu'à 100 dans l'onde de froid, 60 par pilier. La surface
  gèle sur **250 blocs** de rayon, anneau par anneau (`IceSheet`, `BulkEdits`) ; les tronçons chargés ensuite dans le
  disque gèlent pendant 10 min. Pas lunaire 3 min (dégâts ×2, Q = pilier). Musique « L'Astre de Givre ».
- **Optimisation** : `fillRing` alloue un tableau par anneau : le garder réutilisé (déjà fait). L'écouteur
  `CHUNK_LOAD` ne fait que mettre en file : ne jamais y toucher au monde. Retirer la feuille de la liste à expiration.

#### Annihilation (`annihilation`) : CHARGE
- **Identité** : `charge(30, 80, 60, 10, 400, 100)`. 50 à 200 selon la charge.
- **Intention** : une sphère rouge et une bleue fusionnent en violet, puis le rayon part. Garder l'alignement de
  l'attaque de la version d'avant (demande de Tsukanix).
- **Optimisation** : 29 appels de particules : passer la phase de fusion en 2 sphères d'effet plutôt qu'en nuage.

#### Colosse spectral (`spectral_colossus`) : TAP
- **Identité** : `tap(60, 100, 24)`. 50 par coup d'épée, 15 par souffle. 30 s. Le lanceur monte de 4 blocs, dans
  la poitrine d'un géant translucide (tête, buste, 2 bras, 2 jambes avec jambières et bottes, épée).
  Clic gauche = épée, clic droit = garde, Q = souffle de feu.
- **Optimisation** : 800 lignes, 4 recherches d'entités : regrouper en une par tick ; les jambes sont reposées tous
  les 2 ticks en marche et tous les 4 à l'arrêt (garder).

#### Foreuse titan (`titan_drill`) : TAP
- **Identité** : `tap(60, 160, 30)`. 100 au contact. 45 s de forage. Rayon 68 blocs, fin à 136 blocs du poignet.
  Refonte « mécha » (décembre 2026) : armure rouge, visière jaune, réacteur vert, foreuse à 24 étages. Au tick 55 le
  lanceur bondit en arrière (**5 blocs en arrière, 20 de haut** ; moins si un obstacle gêne) ; au tick 64 le tir part s'il est hors du volume de forage et
  que l'appui est praticable, sinon le sort s'annule et rend la mana. Musique « Hélice de braise » (montée, forage,
  fin), coupable par `titanDrill.music=false`.
- **Optimisation** : `BulkEdits` traite **une tranche à la fois** ; la vitesse suit la dureté des blocs retirés.
  `titanDrill.fx` (1, 2 ou 3, défaut 2) règle la densité des effets. `allowUpTo(128)` objets d'effet : plafond le
  plus haut du mod. Si la géométrie coûte trop, réduire les étages du modèle `mecha_drill` avant le tunnel.
- **Acceptation** : `titanDrillFires`, `titanDrillCeiling` (refus sous plafond bas), `titanDrillCancel` (nettoyage), `titanDrillJump` (5 / 20).

#### But cosmique (`cosmic_goal`) : CHARGE
- **Identité** : `charge(60, 60, 10, 10, 160, 120)`. But : jusqu'à 100 dans 14 blocs ; 8 ondes de 15. Prompt complet :
  [`PROMPT-BUT-COSMIQUE.md`](PROMPT-BUT-COSMIQUE.md). On maintient : le point de chute suit le regard (cercle, couronne,
  colonne, pointillé). Relâché : voiture-fusée, flip au tick 16, ballon en cloche (20 à 45 ticks), but, puis Nova chante
  8 mesures. Voiture, chanteuse, chanson et textures sont à nous. Musique coupable par `cosmicGoal.music=false`.
- **Optimisation** : démolition par `BulkEdits` (cuvette de 48 blocs, colonnes triées, une couronne par mesure, environ
  900 colonnes chacune), 72 objets d'effet au plus, poses de Nova tous les 2 ticks. Tout se règle sur `BEAT` = 8 ticks
  (150 BPM) : changer la chanson impose de garder ce tempo ou de changer `BEAT`.
- **Acceptation** : `cosmicGoal` (impact, dégâts, ondes, appui du lanceur), `cosmicGoalCancel` ; labo `goal:forest`.

---

## 4. Systèmes autour des sorts

| Système | Fichier | Point d'attention |
|---|---|---|
| Tiers et lancements | `spell/SpellTiers.java`, `item/StaffCharges.java` | Seul endroit des tiers ; tier 1 illimité. |
| Table de rechargement | `block/RechargeTable.java` | Ingrédients en Java (à passer en JSON pour l'équilibrage). |
| Sanctuaires | `world/Sanctuary.java` | Construits au tick suivant la génération (jamais dans l'événement). |
| Colisée | `arena/Colosseum.java`, `ArenaMatch.java` (règles), `ArenaKit.java` (équipement) | Bâtons vierges 4/3/2/2, armure, 64 pommes d'or ; pas de protection des blocs ; carte : Thom. |
| Armure d'archimage | `gear/ArchmageArmor.java` | Double saut, esquive de 50 blocs, 5 s chacun, sans dégâts de chute. |
| Royaume médiéval | `world/MedievalRealm.java`, `world/CityClusterPlacement.java` | Une métropole à l'origine ; apparition au centre. |

## 5. Ordre conseillé pour l'optimisation

1. Faille (`cutRange`) : le plus coûteux depuis la vague 15.
2. Sceaux stellaires : 100 projectiles.
3. Soleil volé : cratère hors `BulkEdits`.
4. Cyclone et Singularité : débris de blocs.
5. Colosse spectral : recherches d'entités groupées.

Pour chaque point : mesurer (temps par tick dans le journal, sur 200 ticks), changer, re-mesurer, et noter le gain
dans le journal de `docs/DESIGN-SORTS.md`.
