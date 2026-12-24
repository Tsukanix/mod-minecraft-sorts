# Fiches des 30 nouveaux sorts

> Écrit par l’agent « Idées et histoire » le 22 décembre 2026, pour la branche `equipe-t/grand-chantier`.
> Demande : [`MASTER-PROMPT.md`](MASTER-PROMPT.md) §4.1. Sorts actuels, à ne pas répéter : [`PROMPT-SORTS.md`](PROMPT-SORTS.md).
> Codés et testés (lot 1) : `runic_grapple`, `raised_rampart`, `tidal_bore`, `tempest_organ` ; (lot 2, tier 1) : `steel_fan`, `water_lash`, `wind_crescent`, `snare_rune` ; (lot 3) : `afterimage`, `mirror_palm`, `life_thread`, `frost_mines` ; (ultimes des raids) : `stone_cohort`, `first_dawn`, `sky_whale` ; (derniers ultimes) : `zenith_column`, `horizon_cut`, `sealed_court` ; (lot 4, tier 2) : `rune_mill`, `ink_doubles`, `clear_rain`, `twin_gates` ; (lot 5, tier 3) : `silence_chains`, `falcon_shell`, `copper_swarm`, `slow_hour`, `storm_regalia`, `wind_road`, `oath_bell`, `heartwood_grove`. Les 30 sont donc codés ; les écarts avec ces fiches sont notés dans [`DESIGN-SORTS.md`](DESIGN-SORTS.md).

## 1. Comment lire

- **Temps** : 20 ticks = 1 s. « t40 » = 40 ticks après l’appui (ou après le relâchement, quand c’est écrit). Plusieurs coups = un coup par valeur.
- **Statistiques** : l’appel `SpellStats` à écrire. Ordre : `tap(mana, recharge, portée)` ; `charge(manaMin, manaMax, charge, chargeMin, recharge, portée)` ; `channel(ouverture, manaParTick, duréeMax, recharge, portée)` ; `primed(mana, incantation, recharge, portée)`. Portée 0 = autour du lanceur.
- **Dégâts de base** : la valeur donnée à `ctx.damage`, qui la multiplie par 2,5. « Réels » = après ×2,5. Pour les sorts à charge, valeurs à pleine charge ; à charge minimale, la moitié (sauf Mines de givre : moins de mines, même force).
- **Règle JcJ** : la ligne `Rule(part, complet)` pour `ArenaDamage.TABLE` (vie de 60 points). La part est aussi le plafond du lancement, réactions comprises.
- **Soins et boucliers** : donnés en points de vie, sans le ×2,5. Deux chiffres : au Colisée et ailleurs. Les raids ont leurs propres réglages.
- **Marques** : mouillé (EAU), gelé (GIVRE), brûlure (FEU), marqué. **Réactions** : mouillé + foudre = surcharge ; gelé + FORCE ou ACIER = éclat ; brûlure + vent = brasier ; marqué + ACIER = exécution ; mouillé + givre = prise dans la glace. Une réaction use la marque.
- **Contrôle** : après une prise, un gel ou une immobilisation, la cible est protégée (durée dans `docs/COMBAT.md`). Les boss ne sont jamais immobilisés : à la place, −20 % de vitesse d’attaque pendant la durée prévue.
- **Interruption** : tous les CHARGE, CHANNEL, STEER et PRIMED s’interrompent. Avant l’effet, la moitié de la mana est rendue.
- **Particules** : le chiffre est le plafond par tick, pour tout le sort. **Nettoyage** : mort, déconnexion, changement de dimension et arrêt du serveur retirent tout.
- **Commandes** : clic gauche = action secondaire, Q = troisième action, comme le Colosse spectral.

## 2. Tableau récapitulatif

| # | Id | Nom français | Nom anglais | Tier | Rôle | Élément | Mode | Mana | Base totale | Réels (×2,5) | Coups | Part JcJ | Recharge |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | `afterimage` | Rémanence | Afterimage | 1 | Mobilité | FOUDRE | TAP | 10 | 0 | 0 | 0 | 0 % | 2 s |
| 2 | `runic_grapple` | Grappin runique | Runic Grapple | 1 | Mobilité | ACIER | CHANNEL | 8 + 4 par seconde | 0 | 0 | 0 | 0 % | 2,5 s |
| 3 | `mirror_palm` | Paume-miroir | Mirror Palm | 1 | Défense | FORCE | TAP | 12 | 0 | 0 | 0 | 0 % | 3 s |
| 4 | `water_lash` | Fouet d’eau | Water Lash | 1 | Attaque | EAU | TAP | 5 | 10 | 25 | 2 | 15 % | 0,6 s |
| 5 | `steel_fan` | Éventail d’acier | Steel Fan | 1 | Attaque | ACIER | TAP | 9 | 14 | 35 | 7 | 18 % | 1,2 s |
| 6 | `snare_rune` | Rune-piège | Snare Rune | 1 | Contrôle | FORCE | TAP | 14 | 6 | 15 | 1 | 15 % | 5 s |
| 7 | `wind_crescent` | Croissant de vent | Wind Crescent | 1 | Attaque | VENT | CHARGE | 7 à 16 | 10 | 25 | 2 | 16 % | 1,2 s |
| 8 | `life_thread` | Fil de vie | Thread of Life | 1 | Soutien | VIE | CHANNEL | 4 + 5 par seconde | 0 | 0 | 0 | 0 % | 2 s |
| 9 | `rune_mill` | Moulin à runes | Rune Mill | 2 | Attaque | FEU | CHANNEL | 10 + 8 par seconde | 24 | 60 | 30 | 30 % | 8 s |
| 10 | `frost_mines` | Mines de givre | Frost Mines | 2 | Contrôle | GIVRE | CHARGE | 20 à 38 | 20 | 50 | 2 | 24 % | 10 s |
| 11 | `ink_doubles` | Doubles d’encre | Ink Doubles | 2 | Invocation | VIDE | SEQUENCE | 28 | 20 | 50 | 4 | 22 % | 12 s |
| 12 | `clear_rain` | Pluie claire | Clear Rain | 2 | Soutien | EAU | PRIMED | 34 | 0 | 0 | 0 | 0 % | 15 s |
| 13 | `twin_gates` | Deux-Portes | Twin Gates | 2 | Mobilité | ASTRE | SEQUENCE | 30 | 0 | 0 | 0 | 0 % | 15 s |
| 14 | `raised_rampart` | Mur levé | Raised Rampart | 2 | Défense | FORCE | SEQUENCE | 26 | 14 | 35 | 1 | 20 % | 11 s |
| 15 | `silence_chains` | Chaînes du silence | Chains of Silence | 3 | Contrôle | ACIER | PRIMED | 45 | 24 | 60 | 6 | 36 % | 20 s |
| 16 | `falcon_shell` | Obus-faucon | Falcon Shell | 3 | Attaque | FEU | STEER | 40 + 6 par seconde | 26 | 65 | 1 | 48 % | 13 s |
| 17 | `copper_swarm` | Essaim de cuivre | Copper Swarm | 3 | Invocation | ACIER | SEQUENCE | 42 | 32 | 80 | 8 | 44 % | 18 s |
| 18 | `slow_hour` | Heure lente | Slow Hour | 3 | Contrôle | ASTRE | PRIMED | 48 | 0 | 0 | 0 | 0 % | 22 s |
| 19 | `storm_regalia` | Parure d’orage | Storm Regalia | 3 | Mobilité | FOUDRE | SEQUENCE | 50 | 30 | 75 | 5 | 42 % | 24 s |
| 20 | `wind_road` | Route des vents | Wind Road | 3 | Mobilité | VENT | STEER | 35 + 5 par seconde | 0 | 0 | 0 | 0 % | 18 s |
| 21 | `oath_bell` | Cloche du serment | Oath Bell | 3 | Défense | FORCE | PRIMED | 46 | 30 | 75 | 1 | 45 % | 21 s |
| 22 | `tidal_bore` | Mascaret | Tidal Bore | 3 | Contrôle | EAU | CHARGE | 30 à 52 | 21 | 52,5 | 3 | 38 % | 16 s |
| 23 | `heartwood_grove` | Bosquet-cœur | Heartwood Grove | 3 | Soutien | VIE | PRIMED | 50 | 0 | 0 | 0 | 0 % | 25 s |
| 24 | `zenith_column` | Colonne du zénith | Zenith Column | 4 | Attaque | FEU | PRIMED | 90 | 80 | 200 | 8 | 85 % | 25 s |
| 25 | `horizon_cut` | Tranche-horizon | Horizon Cut | 4 | Attaque | ACIER | SEQUENCE | 85 | 70 | 175 | 1 | 88 % | 30 s |
| 26 | `sealed_court` | Domaine du verdict | Sealed Court | 4 | Contrôle | VIDE | PRIMED | 90 | 80 | 200 | 4 | 80 % | 30 s |
| 27 | `sky_whale` | Baleine céleste | Sky Whale | 4 | Invocation | EAU | STEER | 90 | 72 | 180 | 2 | 82 % | 30 s |
| 28 | `stone_cohort` | Cohorte de pierre | Stone Cohort | 4 | Invocation | FORCE | PRIMED | 70 | 64 | 160 | 8 | 75 % | 28 s |
| 29 | `tempest_organ` | Orgue des tempêtes | Tempest Organ | 4 | Attaque | FOUDRE | SEQUENCE | 80 | 81 | 202,5 | 9 | 78 % | 28 s |
| 30 | `first_dawn` | Aube première | First Dawn | 4 | Soutien | VIE | PRIMED | 80 | 0 | 0 | 0 | 0 % | 30 s |

**Rôles** : attaque 8, contrôle 6, défense 3, invocation 4, mobilité 5, soutien 4. Soutien et défense : 7 (6 demandés). Mobilité : 5 (5 demandés).

**Éléments** : ACIER 5, ASTRE 2, EAU 4, FEU 3, FORCE 5, FOUDRE 3, GIVRE 1, VENT 2, VIDE 2, VIE 3.

Lignes prêtes pour `ArenaDamage.TABLE` (les sorts absents valent déjà 0) :

```java
Map.entry("water_lash", new Rule(15, 10)),
Map.entry("steel_fan", new Rule(18, 14)),
Map.entry("snare_rune", new Rule(15, 6)),
Map.entry("wind_crescent", new Rule(16, 10)),
Map.entry("rune_mill", new Rule(30, 24)),
Map.entry("frost_mines", new Rule(24, 20)),
Map.entry("ink_doubles", new Rule(22, 20)),
Map.entry("raised_rampart", new Rule(20, 14)),
Map.entry("silence_chains", new Rule(36, 24)),
Map.entry("falcon_shell", new Rule(48, 26)),
Map.entry("copper_swarm", new Rule(44, 32)),
Map.entry("storm_regalia", new Rule(42, 30)),
Map.entry("oath_bell", new Rule(45, 30)),
Map.entry("tidal_bore", new Rule(38, 21)),
Map.entry("zenith_column", new Rule(85, 80)),
Map.entry("horizon_cut", new Rule(88, 70)),
Map.entry("sealed_court", new Rule(80, 80)),
Map.entry("sky_whale", new Rule(82, 72)),
Map.entry("stone_cohort", new Rule(75, 64)),
Map.entry("tempest_organ", new Rule(78, 81)),
```

Les sorts dont les coups n’ont pas tous la même force (Baleine céleste) suivent la même règle : un coup vaut sa part de la base totale.

## 3. Les fiches

### Tier 1 : de base (lancements illimités)

#### 1. Rémanence / Afterimage (`afterimage`)

- **Identité** : tier 1 · mobilité · FOUDRE · TAP · `tap(10, 40, 9)`
- **Chiffres** : mana 10 · ruée de 4 ticks · recharge 2 s · portée 9 blocs · rayon ou zone : 0,6 (corps)
- **Dégâts et JcJ** : 0 %. Aucun dégât. Invulnérable 4 ticks, une seule fois par lancement.
- **Déroulé** : t0 : direction du déplacement (ou du regard à l’arrêt), arrivée cherchée par balayage de la boîte du joueur ; elle s’arrête avant le premier mur. t0–4 : 9 blocs en 4 ticks, élan gardé à 40 % à la sortie, y compris en l’air. t1, t2, t3 : trois silhouettes restent sur le trajet. t24 : elles s’effacent. Les monstres qui visaient le lanceur visent la dernière silhouette pendant 20 ticks.
- **Allure** : Silhouettes plates du joueur, bleu électrique `#5CC8FF` puis indigo `#3A2E8C`, bord blanc `#F2FBFF` ; un trait brisé au sol. Aucun flash devant les yeux.
- **Sons** : Claquement sec à l’aller, souffle court à l’arrivée (hauteur +10 % à chaque ruée enchaînée).
- **Parade** : Le trajet est droit et l’arrivée ne protège plus : frapper le point d’arrivée au tick 5, ou barrer la route par un mur ou une Rune-piège.
- **Combo** : **Éventail d’acier** (`steel_fan`) : la ruée amène à bout portant, les 7 lames touchent.
- **Coût technique** : 3 modèles pendant 24 ticks, aucun bloc. 40 particules par tick au plus.
- **Test** : ruée sur sol plat : déplacement de 9 ± 0,5 bloc en 4 ticks ; avec un mur à 5 blocs, arrêt à moins de 5 blocs et jamais dans le mur ; un coup reçu à t2 enlève 0, à t6 il blesse.

#### 2. Grappin runique / Runic Grapple (`runic_grapple`)

- **Identité** : tier 1 · mobilité · ACIER · CHANNEL · `channel(8, 0.2, 40, 50, 28)`
- **Chiffres** : mana 8 + 4 par seconde · traction 2 s au plus · recharge 2,5 s · portée 28 blocs · rayon ou zone : 0,4 (crochet)
- **Dégâts et JcJ** : 0 %. Aucun dégât. Accroché à un joueur, c’est le lanceur qui est tiré vers lui, jamais l’inverse.
- **Déroulé** : t0 : le crochet part à 4 blocs/tick (7 ticks pour 28 blocs). Contact avec un bloc plein ou une créature : ancrage, tintement. Ensuite, tant qu’on maintient : traction de 0,12 bloc/tick², vitesse plafonnée à 1,4 bloc/tick, la visée courbe l’élan (balancier). Relâché : l’élan est gardé en entier. Clic gauche : saut de fin (+0,6 vers le haut). Sans ancrage à t7 : la chaîne revient, 4 mana rendues. Pas de dégâts de chute pendant 30 ticks.
- **Allure** : Chaîne de maillons acier `#C9D1DC` gravés de runes ambre `#FFB347`, crochet à trois griffes ; petites étincelles `#FFE2A8` à l’ancrage.
- **Sons** : Cliquetis qui accélère, choc métallique à l’ancrage, sifflement d’air selon la vitesse.
- **Parade** : La chaîne se coupe : tout coup d’ACIER sur elle ou sur le lanceur (dégâts ≥ 4) l’arrête. La trajectoire est lisible.
- **Combo** : **Apogée** (`apogee`) : se hisser, lâcher au sommet de la courbe, puis retomber en comète.
- **Coût technique** : 1 crochet, 1 modèle de chaîne étiré (pas un par maillon), aucun bloc. 30 particules par tick au plus.
- **Test** : ancre à 20 blocs : le lanceur parcourt au moins 16 blocs en 40 ticks, vitesse jamais au-dessus de 1,4 ; sans cible, 4 mana rendues ± 0,1 ; à la fin, 0 entité d’effet.

#### 3. Paume-miroir / Mirror Palm (`mirror_palm`)

- **Identité** : tier 1 · défense · FORCE · TAP · `tap(12, 60, 3)`
- **Chiffres** : mana 12 · fenêtre de 8 ticks · recharge 3 s · portée 3 blocs · rayon ou zone : cône de 120°, 3 blocs
- **Dégâts et JcJ** : 0 %. Aucun dégât propre. Un tir renvoyé garde ses dégâts et sa part de vie d’origine, comptés pour celui qui le renvoie. Sans effet sur les tiers 4.
- **Déroulé** : t0–2 : la main se lève (pas encore de protection). t2–10 : tout projectile entrant dans le cône repart vers son tireur à 120 % de sa vitesse, trois au plus. Un corps-à-corps reçu dans la fenêtre repousse l’attaquant de 3 blocs. Réussite : recharge réduite à 20 ticks et 6 mana rendues. Échec : lanceur ralenti de 30 % jusqu’à t20.
- **Allure** : Disque hexagonal de verre `#DFF6FF` à liseré or `#FFD36B`, reflet qui glisse ; étoile à six branches à chaque renvoi.
- **Sons** : Note de cristal montante à l’ouverture, gong bref au renvoi, bruit sourd en cas d’échec.
- **Parade** : Feinter : attendre 10 ticks, ou frapper dans le dos (hors des 120°). Les zones au sol passent dessous.
- **Combo** : **Lance-tonnerre** (`thunder_lance`) : le tireur surpris par son propre tir est immobile une demi-seconde, la lance le punit.
- **Coût technique** : 1 modèle, 1 recherche d’entités par tick pendant 8 ticks, aucun bloc. 30 particules par tick au plus.
- **Test** : 3 projectiles à t4 : 3 renvoyés, 0 dégât reçu ; un 4e passe ; un projectile à t1 ou t12 blesse ; un projectile venu de derrière blesse.

#### 4. Fouet d’eau / Water Lash (`water_lash`)

- **Identité** : tier 1 · attaque · EAU · TAP · `tap(5, 12, 8)`
- **Chiffres** : mana 5 · deux coups enchaînés · recharge 0,6 s · portée 8 blocs · rayon ou zone : arc de 110°, 8 blocs
- **Dégâts** : base 5 × 2 coups = 10, soit 25 réels
- **JcJ** : `Rule(15, 10)`, 9 points sur 60. Un lancement = l’aller et le retour. Chaque coup : 7,5 % de la vie.
- **Déroulé** : t0–3 : le fouet se tend derrière le lanceur. t4 : aller, de droite à gauche ; chaque créature dans l’arc est touchée une fois et **mouillée** 5 s. t9 : retour, bout du fouet qui claque, recul de 1,2 bloc vers le lanceur. t12 : fin. Éteint le feu des alliés touchés, sans les blesser.
- **Allure** : Ruban d’eau courbe `#3FA9F5`, cœur clair `#BDEBFF`, perles d’écume `#FFFFFF` au bout ; gouttes qui tombent et tachent le sol 1 s.
- **Sons** : Sifflement liquide, claquement mouillé au retour, clapotis sur la cible.
- **Parade** : Portée courte : reculer d’un pas entre l’aller (t4) et le retour (t9), ou parer le premier coup.
- **Combo** : **Lance-tonnerre** (`thunder_lance`) : mouillé + foudre = **surcharge**.
- **Coût technique** : 1 modèle de ruban à 12 segments, 1 recherche d’entités par coup, aucun bloc. 60 particules par tick au plus.
- **Test** : cible à 5 blocs : 2 coups, marque « mouillé » présente à t5 et absente 100 ticks plus tard ; cible à 9 blocs : 0 dégât. Dégâts d’un lancement complet : 25 hors Colisée, 9 au Colisée (± 0,5).

#### 5. Éventail d’acier / Steel Fan (`steel_fan`)

- **Identité** : tier 1 · attaque · ACIER · TAP · `tap(9, 24, 18)`
- **Chiffres** : mana 9 · vol de 12 ticks · recharge 1,2 s · portée 18 blocs · rayon ou zone : éventail de 42°
- **Dégâts** : base 2 × 7 coups = 14, soit 35 réels
- **JcJ** : `Rule(18, 14)`, 10,8 points sur 60. 2,57 % de la vie par lame ; les 7 lames seulement à moins de 2,5 blocs.
- **Déroulé** : t0 : sept lames s’ouvrent en éventail à la main. t3 : elles partent ensemble, écart de 7°, 1,5 bloc/tick. Chaque lame touche une créature puis se plante. t15 : portée atteinte, elles tombent en poussière. Les coups simultanés ignorent l’invulnérabilité de dégâts habituelle, entre lames du même lancement seulement.
- **Allure** : Lames fines `#E6ECF5` à tranchant bleu `#8FB8FF`, manche rouge laqué `#A32638` ; un trait de lumière très court par lame.
- **Sons** : Froissement métallique à l’ouverture, sept tintements décalés de 5 ms à l’impact.
- **Parade** : Se tenir loin : à 10 blocs, une ou deux lames touchent. Une garde levée les arrête toutes et ne perd qu’un cran.
- **Combo** : **Rune-piège** (`snare_rune`) : la cible **marquée** reçoit l’éventail : **exécution**.
- **Coût technique** : 7 modèles pendant 15 ticks, 7 lancers de rayon par tick, aucun bloc. 35 particules par tick au plus.
- **Test** : cible collée (2 blocs) : 7 coups ; cible à 10 blocs : 1 à 2 coups ; cible marquée : la réaction « exécution » part une seule fois. Dégâts d’un lancement complet : 35 hors Colisée, 10,8 au Colisée (± 0,5).

#### 6. Rune-piège / Snare Rune (`snare_rune`)

- **Identité** : tier 1 · contrôle · FORCE · TAP · `tap(14, 100, 12)`
- **Chiffres** : mana 14 · armement 1 s, reste 30 s · recharge 5 s · portée 12 blocs · rayon ou zone : 1,8 (déclenchement)
- **Dégâts** : base 6 × 1 coup = 6, soit 15 réels
- **JcJ** : `Rule(15, 6)`, 9 points sur 60. Immobilisation de 1,2 s au Colisée (2 s ailleurs), puis protection contre le contrôle (`docs/COMBAT.md`).
- **Déroulé** : t0 : la rune se dessine au point visé, sur le dessus d’un bloc. t20 : armée, elle devient presque invisible (15 % d’opacité). Une créature hostile y entre : t+0 déclic, t+6 le sol se referme en étau, un coup, immobilisation, **marqué** 6 s. Deux runes au plus par lanceur ; la plus vieille disparaît. t600 : fin.
- **Allure** : Triangle et cercle tracés à la craie violette `#A66BFF`, points d’ancrage `#F0DFFF` ; à la fermeture, quatre mâchoires de lumière. Teinte d’équipe visible par les alliés.
- **Sons** : Grattement de craie, bourdonnement très bas tout près (4 blocs), claquement de piège.
- **Parade** : Écouter le bourdonnement et contourner, sauter par-dessus (1,2 bloc), ou la déclencher avec un projectile.
- **Combo** : **Frimas** (`rime`) puis la rune : gelé + FORCE = **éclat**.
- **Coût technique** : 1 cercle par rune, contrôle de présence tous les 2 ticks, aucun bloc. 20 particules par tick au plus.
- **Test** : entrée à t10 : rien ; à t30 : 1 coup et vitesse nulle pendant 24 ticks au Colisée ; troisième rune posée : il en reste 2. Dégâts d’un lancement complet : 15 hors Colisée, 9 au Colisée (± 0,5).

#### 7. Croissant de vent / Wind Crescent (`wind_crescent`)

- **Identité** : tier 1 · attaque · VENT · CHARGE · `charge(7, 16, 24, 4, 24, 22)`
- **Chiffres** : mana 7 à 16 · charge 1,2 s · recharge 1,2 s · portée 22 blocs · rayon ou zone : 1,2 à 2 (largeur)
- **Dégâts** : base 5 × 2 coups = 10, soit 25 réels
- **JcJ** : `Rule(16, 10)`, 9,6 points sur 60. 8 % de la vie par passage à pleine charge, 4 % à charge minimale.
- **Déroulé** : Charge t0–24 : la courbe grandit au bout du bâton. Relâché : le croissant part à 1,2 bloc/tick, traverse les créatures (un coup). À 22 blocs, ou au premier mur, il s’arrête 4 ticks puis **revient au lanceur** à 1,5 bloc/tick (second coup, dans le dos). Rattrapé par le lanceur : 4 mana rendues. Il pousse de 0,8 bloc dans son sens.
- **Allure** : Croissant translucide vert d’eau `#B8FFE0` à arête blanche ; herbes et poussière `#D9D2B0` soulevées dessous.
- **Sons** : Souffle modulé qui monte à la charge, ronflement tournant pendant le vol, claquement doux au rattrapage.
- **Parade** : Pas de côté à l’aller **et** au retour ; un mur derrière soi raccourcit la course.
- **Combo** : **Braise** (`ember`) : brûlure + vent = **brasier**, au retour aussi si la première réaction est finie.
- **Coût technique** : 1 modèle, 1 recherche d’entités par tick, aucun bloc. 60 particules par tick au plus.
- **Test** : cible immobile à 10 blocs, pleine charge : 2 coups ; charge minimale : dégâts divisés par 2 ; rattrapage : 4 mana rendues. Dégâts d’un lancement complet : 25 hors Colisée, 9,6 au Colisée (± 0,5).

#### 8. Fil de vie / Thread of Life (`life_thread`)

- **Identité** : tier 1 · soutien · VIE · CHANNEL · `channel(4, 0.25, 160, 40, 14)`
- **Chiffres** : mana 4 + 5 par seconde · 8 s au plus · recharge 2 s · portée 14 blocs · rayon ou zone : une cible
- **Dégâts et JcJ** : 0 %. Aucun dégât. Soin de 1,5 point/s au Colisée (12 points au plus par lancement), 2 points/s ailleurs (16 au plus).
- **Déroulé** : t0 : le fil s’attache à l’allié le plus proche du viseur (cône de 15°). Toutes les 10 ticks : 0,75 point rendu au Colisée, 1 ailleurs. t20 : retire une marque (brûlure, puis gelé, puis mouillé, puis marqué). Tant que le fil tient, un quart des dégâts de l’allié va au lanceur. Rupture au-delà de 16 blocs ou après 20 ticks sans vue. Sans allié visé : le lanceur se soigne à moitié.
- **Allure** : Fil doré `#FFE79A` tressé de vert `#7BE08A`, une perle de lumière qui voyage à chaque soin, petites feuilles aux deux bouts.
- **Sons** : Bourdon chaleureux, une clochette par perle, corde qui casse à la rupture.
- **Parade** : Se mettre entre les deux pour cacher la vue 1 s, ou frapper le soigneur (canalisation interruptible).
- **Combo** : **Parure d’orage** (`storm_regalia`) : le soigneur tient l’allié qui bondit au contact.
- **Coût technique** : 1 modèle de fil, 1 perle, aucun bloc. 15 particules par tick au plus.
- **Test** : allié à 20 PV sur 60 au Colisée : 32 ± 0,5 PV après 160 ticks ; mur posé entre les deux : fin en 20 ticks ; 8 dégâts à l’allié : 6 pour lui, 2 pour le lanceur.

### Tier 2 : avancé (14 lancements)

#### 9. Moulin à runes / Rune Mill (`rune_mill`)

- **Identité** : tier 2 · attaque · FEU · CHANNEL · `channel(10, 0.4, 80, 160, 40)`
- **Chiffres** : mana 10 + 8 par seconde · mise en route 1 s, tir 3 s · recharge 8 s · portée 40 blocs · rayon ou zone : 0,25 (trait)
- **Dégâts** : base 0,8 × 30 coups = 24, soit 60 réels
- **JcJ** : `Rule(30, 24)`, 18 points sur 60. 1 % de la vie par trait ; brûlure après 8 traits sur la même cible, comprise dans le plafond.
- **Déroulé** : t0–20 : six tubes de runes tournent de plus en plus vite devant l’épaule droite, le lanceur ralentit de 40 %. t20–80 : un trait tous les 2 ticks, 30 en tout, 5 blocs/tick, dispersion de 1° qui monte à 3° ; le recul pousse un peu en arrière. Relâcher avant garde la vitesse des tubes 10 ticks. t80 : surchauffe, vapeur, le lanceur ne peut plus relancer.
- **Allure** : Tubes de bronze `#B5793A` cerclés de runes `#FF7A1A`, traits fins `#FFD9A0`, douilles de lumière qui tombent et s’éteignent.
- **Sons** : Sifflement de rotation montant, battement sourd et régulier (10 par seconde), long sifflement de vapeur.
- **Parade** : La mise en route s’entend : se couvrir, ou interrompre pendant la première seconde. Un **Mur levé** arrête tout.
- **Combo** : **Bourrasque** (`gust`) : la cible en **brûlure** poussée par le vent s’embrase : **brasier**.
- **Coût technique** : 1 modèle tournant, traits en particules seulement, 1 lancer de rayon par trait, aucun bloc cassé. 90 particules par tick au plus.
- **Test** : mannequin à 15 blocs, tir complet : 30 traits tirés, au moins 26 touchés ; interruption à t12 : 0 trait ; brûlure présente dès le 8e coup. Dégâts d’un lancement complet : 60 hors Colisée, 18 au Colisée (± 0,5).

#### 10. Mines de givre / Frost Mines (`frost_mines`)

- **Identité** : tier 2 · contrôle · GIVRE · CHARGE · `charge(20, 38, 40, 8, 200, 24)`
- **Chiffres** : mana 20 à 38 · charge 2 s ; mines 20 s · recharge 10 s · portée 24 blocs · rayon ou zone : 3 (éclats)
- **Dégâts** : base 10 × 2 coups = 20, soit 50 réels
- **JcJ** : `Rule(24, 20)`, 14,4 points sur 60. 12 % par mine, deux mines au plus par victime et par lancement. Gel de 1 s au Colisée.
- **Déroulé** : Charge t0–40 : 1 mine toutes les 8 ticks, 5 au plus, montrées au sol à leur future place. Relâché : elles partent en cloche et roulent. t+15 : armées, elles s’enfoncent aux trois quarts. Une créature hostile à 2 blocs : bip de glace, puis explosion 10 ticks plus tard, 12 éclats en couronne, **gelé** 3 s. Deux mines ne partent jamais à moins de 8 ticks l’une de l’autre. t400 : elles fondent.
- **Allure** : Boules à facettes `#CFF3FF`, noyau bleu nuit `#1C4E80`, givre en étoile sur le sol ; éclats transparents qui tournent.
- **Sons** : Tintement de verre au lancer, craquement à l’armement, carillon rapide puis bris de glace.
- **Parade** : Les facettes brillent : les faire partir de loin avec un tir, ou traverser en esquive (10 ticks de délai).
- **Combo** : **Cloche du serment** (`oath_bell`) : l’onde de FORCE sur une foule **gelée** : **éclat** en chaîne.
- **Coût technique** : 5 modèles, 60 éclats en particules, givre décoratif (aucun bloc changé). 120 particules par tick au plus.
- **Test** : 5 mines à pleine charge, 1 à t8 ; créature traversant 3 mines : exactement 2 coups ; à t400 il reste 0 mine. Dégâts d’un lancement complet : 50 hors Colisée, 14,4 au Colisée (± 0,5).

#### 11. Doubles d’encre / Ink Doubles (`ink_doubles`)

- **Identité** : tier 2 · invocation · VIDE · SEQUENCE · `SpellStats(28, 28, 0, 240, 0, 0, 0, 0, 24)`
- **Chiffres** : mana 28 · 8 s · recharge 12 s · portée 24 blocs · rayon ou zone : 2 doubles
- **Dégâts** : base 5 × 4 coups = 20, soit 50 réels
- **JcJ** : `Rule(22, 20)`, 13,2 points sur 60. 5,5 % par coup, deux coups par double. Le quatrième coup **marque**.
- **Déroulé** : t0 : le lanceur éclabousse le sol, invisible 10 ticks. t10 : deux doubles sortent des flaques à 3 blocs à gauche et à droite, même tenue, même nom affiché. Ils courent vers la cible visée, frappent deux fois (20 ticks entre les coups), puis tournent autour. **Clic gauche** : échange de place avec le double visé, deux fois au plus. Un double touché éclate et aveugle 1 s à 2 blocs. t170 : ils fondent.
- **Allure** : Copies du joueur en encre `#15121F`, reflets violets `#6B4BD8`, contours qui coulent ; vraies couleurs à plus de 6 blocs, bavures de près.
- **Sons** : Goutte lourde, froissement humide à chaque échange, éclaboussure à la mort.
- **Parade** : Les doubles laissent des gouttes et n’ont pas d’ombre : une attaque de zone les efface tous (8 PV chacun).
- **Combo** : **Éventail d’acier** (`steel_fan`) : échange dans le dos, cible **marquée** : **exécution**.
- **Coût technique** : 2 créatures légères sans chemin complexe (ligne droite et saut), 2 flaques, aucun bloc. 70 particules par tick au plus.
- **Test** : 2 doubles vivants à t10, 0 à t171 ; échange : positions inversées à 0,1 bloc près, un 3e échange refusé ; 4 coups sur un mannequin immobile. Dégâts d’un lancement complet : 50 hors Colisée, 13,2 au Colisée (± 0,5).

#### 12. Pluie claire / Clear Rain (`clear_rain`)

- **Identité** : tier 2 · soutien · EAU · PRIMED · `primed(34, 30, 300, 32)`
- **Chiffres** : mana 34 · incantation 1,5 s ; pluie 8 s · recharge 15 s · portée 32 blocs · rayon ou zone : 7
- **Dégâts et JcJ** : 0 %. Aucun dégât. Soin de 1 point/s au Colisée (8 au plus), 2 points/s ailleurs (16 au plus).
- **Déroulé** : t0–30 : un rond d’eau se dessine au point visé, un nuage se forme 9 blocs au-dessus. t30–190 : il pleut. Toutes les 20 ticks : soin des alliés, feu et brûlure éteints. Les ennemis sont **mouillés** tant qu’ils restent dessous et 4 s après. Fait pousser une culture sur dix, remplit les chaudrons. t190–210 : le nuage se dissipe, petit arc-en-ciel.
- **Allure** : Nuage nacré `#E8F1F7` à ventre bleu `#7FB4D9`, pluie en longs traits `#A9E1FF`, ronds dans l’eau au sol, arc pâle à la fin.
- **Sons** : Tonnerre lointain et doux, pluie sur les feuilles, trois notes de harpe à la fin.
- **Parade** : Sortir du cercle suffit. Un vent (**Bourrasque**, **Croissant de vent**) lancé dans le nuage le chasse 3 s plus tôt.
- **Combo** : **Dragon-Tonnerre** (`thunder_dragon`) : tous les ennemis mouillés d’un coup : **surcharge** de groupe.
- **Coût technique** : 1 nuage (4 modèles), 160 traits de pluie par tick au plus, chaudrons et cultures sous protection Égide. 180 particules par tick au plus.
- **Test** : allié à 20 PV sur 60 au Colisée : 28 PV à t190 ; ennemi mouillé à t50, encore à t260, plus à t280 ; créature en feu éteinte avant t51.

#### 13. Deux-Portes / Twin Gates (`twin_gates`)

- **Identité** : tier 2 · mobilité · ASTRE · SEQUENCE · `SpellStats(30, 30, 0, 300, 0, 0, 0, 0, 48)`
- **Chiffres** : mana 30 · 10 s · recharge 15 s · portée 48 blocs · rayon ou zone : 1,5 (chaque porte)
- **Dégâts et JcJ** : 0 %. Aucun dégât. Un ennemi peut aussi traverser. Un tir garde le plafond de son propre lancement.
- **Déroulé** : t0 : première porte à 2 blocs devant le lanceur. Il a 100 ticks pour poser la seconde avec un **clic gauche** (48 blocs, sur un mur, le sol ou le plafond ; place libre de 1×2 exigée). Dès lors, 200 ticks d’ouverture : entrer dans l’une sort par l’autre, élan gardé et tourné. Délai de 10 ticks par créature entre deux passages. Les projectiles passent aussi, une fois chacun. Sans seconde porte : 15 mana rendues.
- **Allure** : Deux anneaux d’étoiles, or `#FFD98A` et bleu `#6FA8FF`, surface de nuit `#0B1030` où l’on voit les étoiles bouger ; la couleur dit quelle porte est laquelle.
- **Sons** : Accord ouvert à chaque pose (deux notes qui se complètent), aspiration courte au passage.
- **Parade** : Attendre à la sortie : le voyageur est vulnérable et visible 10 ticks. Toucher un anneau avec 10 dégâts ferme les deux.
- **Combo** : **Obus-faucon** (`falcon_shell`) : le guider dans une porte pour frapper dans le dos.
- **Coût technique** : 2 cercles animés, 1 boîte de détection par porte et par tick, aucun tronçon chargé : la seconde porte se pose en zone chargée seulement. 60 particules par tick au plus.
- **Test** : entrée à 1 bloc/tick vers le nord, sortie vers l’est à 1 ± 0,05 bloc/tick ; second passage refusé avant 10 ticks ; 15 mana rendues à t101 sans seconde porte.

#### 14. Mur levé / Raised Rampart (`raised_rampart`)

- **Identité** : tier 2 · défense · FORCE · SEQUENCE · `SpellStats(26, 26, 0, 220, 0, 0, 0, 0, 10)`
- **Chiffres** : mana 26 · 12 s ; poussée 0,5 s · recharge 11 s · portée 10 blocs · rayon ou zone : 7 de large, 4 de haut, 1 d’épais
- **Dégâts** : base 14 × 1 coup = 14, soit 35 réels
- **JcJ** : `Rule(20, 14)`, 12 points sur 60. Le mur ne blesse que si on le pousse : un coup de 20 % de la vie. Il encaisse 24 points au Colisée, 60 ailleurs.
- **Déroulé** : t0–8 : sept colonnes de pierre sortent du sol, l’une après l’autre depuis le centre ; elles soulèvent qui se tient dessus (tremplin de 4 blocs). t8–240 : mur plein, qui montre ses fissures à 66 % et 33 %. **Clic gauche** : le mur s’arrache et file de 12 blocs en 10 ticks ; une victime est touchée une fois et repoussée de 5 blocs. Fin : il rentre dans le sol en 10 ticks.
- **Allure** : Pierre taillée grise `#8E939C`, joints de lumière ocre `#FFC46B`, frise de runes au sommet ; mottes et poussière au pied.
- **Sons** : Grondement en gamme montante (une note par colonne), choc de pierre à chaque coup reçu, avalanche courte à la poussée.
- **Parade** : Passer par-dessus ou autour (7 blocs seulement), le briser, ou sauter quand il part : la poussée se voit 4 ticks avant.
- **Combo** : **Frimas** (`rime`) : souffler par le côté, puis pousser le mur sur la cible **gelée** : **éclat**.
- **Coût technique** : 7 colonnes : 28 blocs provisoires (jamais dans l’inventaire, retirés à la fin, à l’arrêt du serveur et au nettoyage) ; pendant la poussée, 7 modèles au lieu de blocs. 110 particules par tick au plus.
- **Test** : 28 blocs à t8 sur terrain plat, 0 à t251, sol identique ; projectile arrêté ; poussée : 1 coup et recul de 5 ± 1 bloc ; 60 dégâts le brisent. Dégâts d’un lancement complet : 35 hors Colisée, 12 au Colisée (± 0,5).

### Tier 3 : majeur (8 lancements)

#### 15. Chaînes du silence / Chains of Silence (`silence_chains`)

- **Identité** : tier 3 · contrôle · ACIER · PRIMED · `primed(45, 24, 400, 30)`
- **Chiffres** : mana 45 · incantation 1,2 s ; prise 2,5 s · recharge 20 s · portée 30 blocs · rayon ou zone : 2,5 (autour de la cible)
- **Dégâts** : base 4 × 6 coups = 24, soit 60 réels
- **JcJ** : `Rule(36, 24)`, 21,6 points sur 60. 6 % par chaîne. Au Colisée : 1,2 s sans bouger, 2,5 s sans lancer de sort. Le corps-à-corps reste permis.
- **Déroulé** : t0–24 : six sceaux s’allument au sol autour du point visé ; ils suivent la cible jusqu’à t14, puis se figent. t24–36 : une chaîne jaillit toutes les 2 ticks ; chacune touche une fois ce qui se trouve dans le cercle. t36–60 : si au moins trois chaînes ont touché, la cible est tenue. t36–86 : ses sorts de tier 1 à 4 sont refusés (message clair et mana gardée). t86 : les chaînes cassent, la cible reste **marquée** 6 s.
- **Allure** : Maillons noirs `#23252E` à braise rouge `#E0364C`, sceaux gravés, cadenas de lumière sur la poitrine de la cible.
- **Sons** : Murmures étouffés, six chocs de métal en rythme ternaire, silence presque total chez la cible, puis rupture.
- **Parade** : Le cercle se fige 10 ticks avant : une esquive en sort. Un allié peut casser les chaînes (15 dégâts, ou n’importe quel coup d’ACIER).
- **Combo** : **Tranche-horizon** (`horizon_cut`) : cible tenue puis **marquée**, grand coup d’ACIER : **exécution**.
- **Coût technique** : 6 sceaux, 6 modèles de chaîne, 1 recherche d’entités toutes les 2 ticks. 90 particules par tick au plus.
- **Test** : cible immobile : 6 coups et sort refusé à t60, accepté à t90 ; cible partie à t16 : 0 coup ; coup d’ACIER allié à t40 : libérée au tick suivant. Dégâts d’un lancement complet : 60 hors Colisée, 21,6 au Colisée (± 0,5).

#### 16. Obus-faucon / Falcon Shell (`falcon_shell`)

- **Identité** : tier 3 · attaque · FEU · STEER · `channel(40, 0.3, 120, 260, 110)`
- **Chiffres** : mana 40 + 6 par seconde · vol 6 s au plus · recharge 13 s · portée 110 blocs · rayon ou zone : 6 (explosion)
- **Dégâts** : base 26 × 1 coup = 26, soit 65 réels
- **JcJ** : `Rule(48, 26)`, 28,8 points sur 60. Plein effet à moins de 2 blocs, puis baisse régulière jusqu’à 25 % au bord.
- **Déroulé** : t0–10 : l’obus déplie ses ailes sur l’épaule du lanceur. t10 : départ à 0,6 bloc/tick, puis 1,1 à t40. Il tourne vers le regard de 4° par tick au plus. Le lanceur marche au ralenti (50 %). **Clic gauche** : piqué, vitesse 1,8, plus de virage. Contact, piqué fini ou t130 : explosion, **brûlure** 4 s, cratère de 60 blocs au plus. Relâché : il continue tout droit.
- **Allure** : Oiseau de métal sombre `#3B3F4A`, plumes chauffées `#FF6A2B`, œil or `#FFE066`, traînée de fumée grise et d’étincelles.
- **Sons** : Battement mécanique, sifflement qui descend pendant le piqué, cri métallique 1 s avant l’impact, détonation sèche.
- **Parade** : Il a 6 PV : l’abattre. Un angle de mur suffit (virage lent). Le lanceur, presque immobile, est la meilleure cible.
- **Combo** : **Cyclone** (`cyclone`) : les cibles en **brûlure** aspirées par le vent : **brasier**.
- **Coût technique** : 1 modèle, 1 lancer de rayon par tick, cratère par `ctx.edits()`. Le lanceur voit un repère, la caméra ne bouge pas. 120 particules par tick au plus.
- **Test** : cible à 90° sur le côté à 40 blocs : touchée en guidant ; sans guider : ratée ; 6 dégâts à l’obus le détruisent sans explosion ; cratère ≤ 60 blocs. Dégâts d’un lancement complet : 65 hors Colisée, 28,8 au Colisée (± 0,5).

#### 17. Essaim de cuivre / Copper Swarm (`copper_swarm`)

- **Identité** : tier 3 · invocation · ACIER · SEQUENCE · `SpellStats(42, 42, 0, 360, 0, 0, 0, 0, 36)`
- **Chiffres** : mana 42 · 12 s · recharge 18 s · portée 36 blocs · rayon ou zone : 2,2 (orbite)
- **Dégâts** : base 4 × 8 coups = 32, soit 80 réels
- **JcJ** : `Rule(44, 32)`, 26,4 points sur 60. 5,5 % par insecte. Chaque insecte sert une fois : intercepter ou piquer.
- **Déroulé** : t0–16 : huit insectes de cuivre sortent d’une ruche de lumière et tournent autour du lanceur. t16–256 : ils se jettent seuls sur les projectiles qui arrivent à 4 blocs (un insecte par projectile, tiers 1 à 3). **Clic gauche** : envoie deux insectes sur la cible visée, 1,3 bloc/tick, virage de 12° par tick. **Q** : envoie tous ceux qui restent, un toutes les 3 ticks. t256 : les derniers se posent et s’éteignent.
- **Allure** : Insectes anguleux `#C8743C` patinés de vert `#5FB8A0`, ailes floues `#FFF1D6`, yeux ambre ; un fil de lumière jusqu’à la cible.
- **Sons** : Bourdonnement qui baisse à chaque insecte perdu, tic métallique à l’interception, piqûre stridente.
- **Parade** : Le faire dépenser : tirer des sorts légers pour vider l’essaim. Chaque insecte a 2 PV et une zone les efface.
- **Combo** : **Rune-piège** (`snare_rune`) : la cible **marquée** reçoit l’essaim : **exécution** au premier insecte.
- **Coût technique** : 8 modèles, 1 recherche d’entités par tick pour tout l’essaim. 50 particules par tick au plus.
- **Test** : 4 projectiles : 4 insectes perdus, 0 dégât ; Q avec 8 insectes : 8 coups sur mannequin fixe en moins de 60 ticks ; 0 entité à t260. Dégâts d’un lancement complet : 80 hors Colisée, 26,4 au Colisée (± 0,5).

#### 18. Heure lente / Slow Hour (`slow_hour`)

- **Identité** : tier 3 · contrôle · ASTRE · PRIMED · `primed(48, 20, 440, 0)`
- **Chiffres** : mana 48 · incantation 1 s ; 6 s · recharge 22 s · portée autour du lanceur · rayon ou zone : 12, fixe
- **Dégâts et JcJ** : 0 %. Aucun dégât. Joueurs ennemis : vitesse −40 % au Colisée ; monstres : −60 %. Jamais d’arrêt complet.
- **Déroulé** : t0–20 : une aiguille de lumière fait le tour du lanceur, le bord de la zone est montré au sol. t20–140 : dans la sphère, les ennemis bougent et tombent au ralenti, leurs projectiles vont à 25 % de leur vitesse, leurs charges montent deux fois moins vite. Le lanceur et ses alliés gardent leur vitesse. Une chute y est sans danger. t140–150 : tout reprend, les projectiles aussi.
- **Allure** : Cadran géant translucide `#F3E3B3` posé au sol, aiguilles `#C79A3A`, poussière suspendue, projectiles suivis d’échos bleutés `#9FC3FF`.
- **Sons** : Tic-tac qui ralentit, sons de la zone plus graves (hauteur 0,7), ressort qui se détend à la fin.
- **Parade** : La zone ne bouge pas : rester dehors et tirer quand elle finit, ou en sortir par une ruée (la distance d’une ruée n’est pas réduite).
- **Combo** : **Sceaux stellaires** (`star_sigils`) : les étoiles alliées filent à pleine vitesse sur des cibles ralenties.
- **Coût technique** : 1 cadran, 1 recherche d’entités par tick, vitesse par attribut (pas de téléportation). 120 particules par tick au plus.
- **Test** : projectile ennemi à 2 blocs/tick : 0,5 ± 0,05 dans la zone, 2 à la sortie ; marche ennemie −40 ± 3 % au Colisée ; attribut retiré à t150 et en cas de déconnexion.

#### 19. Parure d’orage / Storm Regalia (`storm_regalia`)

- **Identité** : tier 3 · mobilité · FOUDRE · SEQUENCE · `SpellStats(50, 50, 0, 480, 0, 0, 0, 0, 14)`
- **Chiffres** : mana 50 · 10 s ou 5 bonds · recharge 24 s · portée 14 blocs · rayon ou zone : 3,5 (atterrissage)
- **Dégâts** : base 6 × 5 coups = 30, soit 75 réels
- **JcJ** : `Rule(42, 30)`, 25,2 points sur 60. 8,4 % par bond réussi. Pas d’invulnérabilité pendant un bond ; la parure retire 20 % des dégâts reçus.
- **Déroulé** : t0–12 : la foudre habille le lanceur, onde de choc légère sans dégât. t12–212 : **clic gauche** = bond vers le point visé, 14 blocs au plus en 6 ticks, même en l’air ; à l’arrivée, éclair en étoile et un coup à 3,5 blocs. 12 ticks au moins entre deux bonds, cinq au plus. Trois bonds touchés de suite rendent 10 mana. Pas de dégâts de chute. Fin : 20 ticks à −30 % de vitesse, l’ouverture du lanceur.
- **Allure** : Armure de filaments `#8FE3FF` sur fond bleu nuit `#14204A`, couronne à cinq pointes qui s’éteignent une à une (les bonds restants), arcs aux pieds.
- **Sons** : Mise en tension, coup de tonnerre court à chaque bond (de plus en plus aigu), grésillement continu et discret.
- **Parade** : La couronne compte les bonds : garder son esquive pour l’arrivée (6 ticks de vol visibles), punir la fin.
- **Combo** : **Pluie claire** (`clear_rain`) : bondir d’un ennemi **mouillé** à l’autre : **surcharges** en chaîne.
- **Coût technique** : 1 armure (6 modèles attachés), 1 recherche d’entités par arrivée. 110 particules par tick au plus.
- **Test** : 5 bonds sur un mannequin : 5 coups, le 6e refusé ; bond de 14 ± 0,5 bloc en 6 ticks ; chute de 20 blocs : 0 dégât pendant la parure. Dégâts d’un lancement complet : 75 hors Colisée, 25,2 au Colisée (± 0,5).

#### 20. Route des vents / Wind Road (`wind_road`)

- **Identité** : tier 3 · mobilité · VENT · STEER · `channel(35, 0.25, 80, 360, 64)`
- **Chiffres** : mana 35 + 5 par seconde · tracé 4 s ; route 12 s · recharge 18 s · portée 64 blocs · rayon ou zone : 1,5 (demi-largeur)
- **Dégâts et JcJ** : 0 %. Aucun dégât. Les ennemis peuvent l’emprunter, mais à contre-sens elle ralentit de 50 %.
- **Déroulé** : t0–80 : la tête de la route avance à 0,8 bloc/tick vers le regard (virage de 6° par tick), 64 blocs au plus. Derrière elle, un ruban solide pour les pieds. Dès la pose, quiconque marche dessus glisse à 1,1 bloc/tick dans le sens du tracé ; sauter garde l’élan. Relâché : la route est finie. Elle dure 240 ticks, puis s’efface du début vers la fin en 40 ticks. Chute lente de 40 ticks pour qui y était.
- **Allure** : Ruban d’air tressé `#CFF7EE` à bords argent `#9FD6E6`, courants et feuilles qui courent dessus ; teinte d’équipe au bord.
- **Sons** : Grand souffle, chant de flûte dont la hauteur suit la pente, claquements d’étoffe.
- **Parade** : Prévisible : viser devant le glisseur. Un segment touché par 12 dégâts se rompt, et la route s’arrête là.
- **Combo** : **Apogée** (`apogee`) : lancée en bout de route, la vitesse s’ajoute au bond.
- **Coût technique** : 32 segments au plus (modèles de 2 blocs), aucun bloc : le portage se fait par calcul de position sur le serveur. 150 particules par tick au plus.
- **Test** : tracé droit de 64 blocs parcouru en 58 ± 4 ticks sans tomber ; montée à 30° possible ; 12 dégâts au segment 10 : les segments 11 et suivants restent, le 10 disparaît ; 0 segment à t360.

#### 21. Cloche du serment / Oath Bell (`oath_bell`)

- **Identité** : tier 3 · défense · FORCE · PRIMED · `primed(46, 14, 420, 0)`
- **Chiffres** : mana 46 · incantation 0,7 s ; garde 4 s · recharge 21 s · portée autour du lanceur · rayon ou zone : 5 (abri), 12 (onde)
- **Dégâts** : base 30 × 1 coup = 30, soit 75 réels
- **JcJ** : `Rule(45, 30)`, 27 points sur 60. L’onde suit ce qui a été retenu : 45 % si la cloche est pleine (40 points au Colisée), moitié moins à mi-charge, jamais sous 5 %.
- **Déroulé** : t0–14 : l’ombre d’une cloche grandit au sol. t14 : elle tombe, le lanceur et ses alliés à 5 blocs sont dessous, les ennemis sont poussés dehors. t14–94 : tout dégât venu de l’extérieur est retenu, chaque coup la fait sonner et rougir. Capacité : 40 points au Colisée, 150 ailleurs. Pleine, ou à t94 : elle se lève et rend l’onde, visible (anneau à 0,8 bloc/tick). Aucun tir ne sort de la cloche.
- **Allure** : Bronze translucide `#C79A4B`, serments gravés lisibles à l’envers `#FFE9B0`, fissures rouges `#FF5A3C` selon la charge ; anneau doré.
- **Sons** : Bourdon profond à la chute ; une note plus haute à chaque coup ; accord entier à l’onde.
- **Parade** : Ne pas la frapper : elle ne rend alors presque rien. Sauter l’anneau, ou attendre au-delà de 12 blocs. Un tier 4 la perce s’il dépasse la capacité.
- **Combo** : **Mines de givre** (`frost_mines`) : l’onde sur les ennemis **gelés** : **éclat**.
- **Coût technique** : 1 grand modèle, 1 anneau, 1 recherche d’entités toutes les 2 ticks. 100 particules par tick au plus.
- **Test** : 40 points encaissés au Colisée : 0 pour les alliés, onde de 27 ± 0,5 points ; 0 encaissé : 3 points ; projectile allié tiré du dedans : bloqué. Dégâts d’un lancement complet : 75 hors Colisée, 27 au Colisée (± 0,5).

#### 22. Mascaret / Tidal Bore (`tidal_bore`)

- **Identité** : tier 3 · contrôle · EAU · CHARGE · `charge(30, 52, 40, 12, 320, 45)`
- **Chiffres** : mana 30 à 52 · charge 2 s ; vague 2,8 s · recharge 16 s · portée 45 blocs · rayon ou zone : 11 à 17 de large, 4 à 6 de haut
- **Dégâts** : base 7 × 3 coups = 21, soit 52,5 réels
- **JcJ** : `Rule(38, 21)`, 22,8 points sur 60. 12,67 % par coup, un tous les 12 ticks tant qu’on est emporté (3 au plus).
- **Déroulé** : Charge t0–40 : l’eau se retire du sol vers le lanceur (sable humide visible), la largeur de la vague est dessinée devant lui. Relâché : la vague se dresse en 6 ticks, puis avance à 0,8 bloc/tick sur 45 blocs, en suivant le relief (marche de 3 blocs au plus). Qui est touché est **mouillé** 6 s, porté avec elle 30 ticks au plus, puis lâché par-dessus. Un mur plus haut qu’elle la brise. t+56 : elle s’étale en écume. Elle éteint les feux ; aucune eau ne reste.
- **Allure** : Lame d’eau verte et bleue `#1F7FA6` à `#66D3E8`, crête d’écume `#F4FEFF`, poissons d’ombre à l’intérieur, embruns ; reflets mouillés au sol 3 s.
- **Sons** : Ressac aspiré pendant la charge, grondement qui grossit, fracas d’écume, gouttes.
- **Parade** : Son annonce est longue. Sauter par-dessus en haut d’un bloc, se cacher derrière un mur de 6 blocs, ou l’ouvrir avec une **Égide**.
- **Combo** : **Frimas** (`rime`) : mouillé + givre = **prise dans la glace** ; ou **Orgue des tempêtes** (`tempest_organ`) : **surcharge** générale.
- **Coût technique** : 9 pans de vague au plus, hauteur du sol lue une fois par colonne en zone chargée (`isLoaded`) ; aucun bloc d’eau posé ; feux éteints par `ctx.edits()`. 280 particules par tick au plus.
- **Test** : cible au centre à 15 blocs, pleine charge : 3 coups, déplacée de 15 à 26 blocs, mouillée ; mur de 7 blocs devant elle : 0 coup ; 0 bloc d’eau ajouté. Dégâts d’un lancement complet : 52,5 hors Colisée, 22,8 au Colisée (± 0,5).

#### 23. Bosquet-cœur / Heartwood Grove (`heartwood_grove`)

- **Identité** : tier 3 · soutien · VIE · PRIMED · `primed(50, 30, 500, 16)`
- **Chiffres** : mana 50 · incantation 1,5 s ; 12 s · recharge 25 s · portée 16 blocs · rayon ou zone : 8
- **Dégâts et JcJ** : 0 %. Aucun dégât. Au Colisée : 1,25 point/s (15 au plus) et 3 fruits. Ailleurs : 3 points/s (36 au plus) et 5 fruits.
- **Déroulé** : t0–30 : une graine de lumière tombe au point visé, des racines dessinent la zone. t30–50 : un arbre de 7 blocs pousse. t50–290 : toutes les 20 ticks, soin des alliés dans la zone. Un fruit mûrit toutes les 80 ticks au Colisée (t130, t210, t290) et toutes les 48 ailleurs ; ramassé en passant, il rend 15 mana. L’arbre a 40 PV (20 au Colisée) et n’est pas soigné. t290–310 : il tombe en pétales.
- **Allure** : Tronc clair `#C9A77A` veiné de sève `#7CFFB0`, feuillage menthe et rose `#F7B8D0`, fruits comme des lanternes `#FFE18A`.
- **Sons** : Craquements de bois jeune, cœur qui bat lentement dans le tronc, clochettes des fruits.
- **Parade** : Abattre l’arbre (très visible, immobile) ou voler ses fruits : les ennemis peuvent aussi les ramasser.
- **Combo** : **Mur levé** (`raised_rampart`) : protéger le tronc du côté ouvert, le temps d’un fruit.
- **Coût technique** : Arbre en modèles (12), 1 créature invisible pour ses PV, aucun bloc posé. 90 particules par tick au plus.
- **Test** : allié à 20 PV sur 60 au Colisée : 35 ± 0,5 PV à t290 ; 3 fruits, chacun +15 mana ; arbre détruit à t100 : plus aucun soin après t100.

### Tier 4 : ultime (3 lancements)

#### 24. Colonne du zénith / Zenith Column (`zenith_column`)

- **Identité** : tier 4 · attaque · FEU · PRIMED · `primed(90, 60, 500, 120)`
- **Chiffres** : mana 90 · incantation 3 s ; colonne 8 s · recharge 25 s · portée 120 blocs · rayon ou zone : 5 (cœur 2)
- **Dégâts** : base 10 × 8 coups = 80, soit 200 réels
- **JcJ** : `Rule(85, 80)`, 51 points sur 60. 10,6 % par seconde dans le cœur de 2 blocs, moitié moins au bord. Au plus 8 coups par victime.
- **Déroulé** : t0–60 : le lanceur lève son bâton ; un point s’allume tout en haut du ciel, quatre traits fins cherchent la cible. t60 : le point visé est verrouillé, cercle rouge de 5 blocs. t60–80 : les quatre traits se rejoignent. t80 : la colonne descend. t80–240 : elle suit le regard à 0,2 bloc/tick au plus, un coup toutes les 20 ticks (t100 à t240). Elle vitrifie la surface sur son passage. t240–280 : elle s’amincit et s’éteint. Lanceur immobile jusqu’à t240 et sans défense 30 ticks après.
- **Allure** : Colonne blanche `#FFFDF0` gainée d’orange `#FF9A3D` et de rouge `#D9341E`, anneaux qui descendent, sol qui fond puis refroidit en verre sombre `#3A2A33`.
- **Sons** : Note tenue très aiguë, souffle retenu, puis grondement continu qui fait vibrer ; crépitement de verre à la fin.
- **Musique** : montée 0–4 s (nappe qui grimpe, sans percussion) · impact 4–12 s (chœur synthétique grave, une frappe par seconde, calée sur les coups) · fin 12–14 s (une seule note qui refroidit).
- **Parade** : Courir : elle avance moins vite qu’un joueur qui marche (0,2 contre 0,22 bloc/tick). S’abriter ne suffit pas. Interrompre le lanceur, qui ne bouge pas.
- **Combo** : **Heure lente** (`slow_hour`) : une cible à −40 % ne distance plus la colonne.
- **Coût technique** : 1 colonne (3 cylindres), 6 anneaux ; vitrification par `BulkEdits`, une seule couche, 1 500 blocs au plus ; pas de chargement de tronçon : la colonne s’arrête au bord de la zone chargée. 260 particules par tick au plus.
- **Test** : mannequin fixe au centre : 8 coups ; cible qui court (0,28 bloc/tick) dès t60 : 0 coup ; cible ralentie à 0,17 : 6 coups au moins ; blocs changés ≤ 1 500 ; annulée à t70 : 0 dégât, 0 effet restant. Dégâts d’un lancement complet : 200 hors Colisée, 51 au Colisée (± 0,5).

#### 25. Tranche-horizon / Horizon Cut (`horizon_cut`)

- **Identité** : tier 4 · attaque · ACIER · SEQUENCE · `SpellStats(85, 85, 0, 600, 0, 0, 60, 0, 96)`
- **Chiffres** : mana 85 · dégainé 3 s ; coupe 0,5 s · recharge 30 s · portée 96 blocs · rayon ou zone : secteur de 140°, 96 blocs, épaisseur 0,4
- **Dégâts** : base 70 × 1 coup = 70, soit 175 réels
- **JcJ** : `Rule(88, 70)`, 52,8 points sur 60. Un seul coup. Plein effet jusqu’à 24 blocs, puis baisse régulière jusqu’à 30 % à 96 blocs.
- **Déroulé** : t0–40 : le lanceur s’immobilise, une lame de lumière sort lentement du bâton ; les bruits s’éteignent. **Clic gauche** : change la hauteur, basse (0,8 bloc du sol) ou haute (1,75 bloc) ; la coupe épouse le relief. t40 : hauteur fixée ; une ligne rouge horizontale traverse tout le secteur à la bonne hauteur. t60–70 : la coupe parcourt les 96 blocs. t80 : le son arrive, les arbres et les toits glissent, une tranche d’un bloc est retirée. t70–110 : le lanceur rengaine, à découvert.
- **Allure** : Monde presque gris pendant 10 ticks (option à couper), ligne rouge `#FF2D3F`, puis fil blanc `#FFFFFF` d’un bout à l’autre de l’horizon ; pétales de métal `#C8D3E6`.
- **Sons** : Silence, cœur qui bat, un tintement unique, puis tonnerre de pierre une demi-seconde plus tard.
- **Musique** : montée 0–3 s (un seul instrument à cordes pincées, de plus en plus lent) · impact 3–4 s (silence de 0,2 s, note claire, puis orchestre grave) · fin 4–7 s (résonance et vent).
- **Parade** : La ligne est visible 1 s : **basse, on saute ; haute, on s’accroupit**. Une **Égide** arrête la coupe derrière elle.
- **Combo** : **Chaînes du silence** (`silence_chains`) : cible **marquée** : **exécution**, dans le plafond de 90 %.
- **Coût technique** : 1 lame, 1 ligne, 40 débris au plus ; environ 11 300 colonnes, une couche, par `BulkEdits` (anneau par anneau, zone chargée seulement) ; feuilles et bois tombent en débris d’effet, pas en blocs. 240 particules par tick au plus.
- **Test** : mannequin debout à 20 blocs : 1 coup ; joueur accroupi, coupe haute : 0 ; joueur à 1,2 bloc du sol, coupe basse : 0 ; Égide : bloc derrière intact. Dégâts d’un lancement complet : 175 hors Colisée, 52,8 au Colisée (± 0,5).

#### 26. Domaine du verdict / Sealed Court (`sealed_court`)

- **Identité** : tier 4 · contrôle · VIDE · PRIMED · `primed(90, 50, 600, 0)`
- **Chiffres** : mana 90 · incantation 2,5 s ; 12 s ; verdict 1 s · recharge 30 s · portée autour du lanceur · rayon ou zone : 20
- **Dégâts** : base 20 × 4 coups = 80, soit 200 réels
- **JcJ** : `Rule(80, 80)`, 48 points sur 60. 20 % par lame, quatre lames au plus. Un ennemi qui ne lance aucun sort ne reçoit rien.
- **Déroulé** : t0–50 : un cercle de 20 blocs s’écrit autour du lanceur ; on peut encore sortir. t50 : le domaine se ferme, sol de miroir noir, ciel de colonnes. t50–290 : **la règle**, affichée à tous : chaque sort lancé par un ennemi suspend une lame au-dessus de lui (compteur visible). Le lanceur ne peut plus utiliser que les tiers 1 et 2. Trois sceaux de 20 PV tiennent les murs : tous brisés, le domaine s’ouvre sans verdict. t290–310 : les lames visent. t310 : elles tombent. t350 : tout s’efface.
- **Allure** : Colonnes blanches `#ECE8FF` dans une nuit violette `#120A24`, lames suspendues à un fil d’argent `#B9A8FF`, chiffres romains, sceaux rouges `#E2466B`.
- **Sons** : Porte immense qui se ferme, pas qui résonnent, un coup de maillet par lame ajoutée, chute de verre.
- **Musique** : montée 0–2,5 s (orgue de verre, porte) · impact 2,5–15,5 s (marche lente à quatre temps ; une voix ajoutée par lame ; chute des lames à 15,5 s) · fin 15,5–17,5 s (accord suspendu, puis rien).
- **Parade** : Se battre sans sorts, ou se partager les trois sceaux. Une garde levée au bon moment (t310) arrête une lame.
- **Combo** : **Obus-faucon** (`falcon_shell`), par un allié resté dedans : il force l’ennemi à se défendre avec un sort, donc une lame de plus.
- **Coût technique** : 24 colonnes et 1 dôme en modèles, 4 lames par joueur, 60 lames au plus ; aucun bloc changé ; sorties contrôlées par position, une fois par tick. 200 particules par tick au plus.
- **Test** : cible qui lance 0, 2 puis 6 sorts : 0, 2 et 4 lames ; 3 sceaux brisés : 0 dégât et sortie libre ; joueur déconnecté : aucun état gardé. Dégâts d’un lancement complet : 200 hors Colisée, 48 au Colisée (± 0,5).

#### 27. Baleine céleste / Sky Whale (`sky_whale`)

- **Identité** : tier 4 · invocation · EAU · STEER · `SpellStats(90, 90, 0, 600, 0, 0, 60, 230, 80)`
- **Chiffres** : mana 90 · appel 3 s ; nage 8 s ; plongeon 1,5 s · recharge 30 s · portée 80 blocs · rayon ou zone : 10 (pluie), 14 (plongeon)
- **Dégâts** : base 60 + 12 (2 coups) = 72, soit 180 réels
- **JcJ** : `Rule(82, 72)`, 49,2 points sur 60. Plongeon 68,3 % en plein centre (baisse vers le bord, comme les autres tiers 4), puis vague 13,7 %.
- **Déroulé** : t0–60 : le sol devient une surface d’eau noire autour du lanceur ; un chant répond au sien. t60–100 : la baleine jaillit et monte à 20 blocs ; les alliés à 6 blocs du lanceur sont portés sur son dos. t100–260 : elle nage à 0,5 bloc/tick vers le regard ; pluie dessous, ennemis **mouillés**. **Clic gauche** dès t140 : plongeon avancé. t260–290 : cercle d’eau au sol, elle bascule. t290 : impact. t300 : vague en anneau jusqu’à 20 blocs. t290–350 : elle se défait en pluie ; les passagers descendent en chute lente.
- **Allure** : Baleine de nuit `#14304F` au ventre d’étoiles `#D8F2FF`, longues nageoires translucides `#4FB7D9`, eau qui coule vers le haut.
- **Sons** : Chant grave en deux notes, chute d’eau, silence d’une seconde au sommet, choc profond.
- **Musique** : montée 0–5 s (chant de deux notes, tambours d’eau) · nage 5–13 s (mesure à trois temps, boucle de 2 s) · plongeon 13–14,5 s (tout se tait sauf une basse) · impact 14,5 s · fin 14,5–17,5 s. Un plongeon avancé saute au segment « plongeon ».
- **Parade** : Son ombre et le cercle préviennent 1,5 s avant : sortir des 14 blocs, sauter la vague. 80 dégâts sur elle avant le plongeon le réduisent de moitié.
- **Combo** : **Orgue des tempêtes** (`tempest_organ`), par un allié : toute la foule **mouillée** : **surcharge**.
- **Coût technique** : 14 modèles animés tous les 2 ticks, 8 places de passagers, cuvette de 900 blocs au plus par `BulkEdits`. 280 particules par tick au plus.
- **Test** : allié porté pendant 160 ticks sans tomber ; cible au centre : 2 coups ; cible à 25 blocs : 0 ; clic à t140 : impact à t170 ; tout nettoyé à t360. Dégâts d’un lancement complet : 180 hors Colisée, 49,2 au Colisée (± 0,5).

#### 28. Cohorte de pierre / Stone Cohort (`stone_cohort`)

- **Identité** : tier 4 · invocation · FORCE · PRIMED · `primed(70, 50, 560, 28)`
- **Chiffres** : mana 70 · incantation 2,5 s ; 20 s · recharge 28 s · portée 28 blocs · rayon ou zone : rang de 9 blocs, 3 rangs
- **Dégâts** : base 8 × 8 coups = 64, soit 160 réels
- **JcJ** : `Rule(75, 64)`, 45 points sur 60. 9,4 % par soldat, un coup par soldat et par lancement, huit au plus sur la même victime.
- **Déroulé** : t0–50 : le sol se quadrille devant le lanceur. t50–90 : douze soldats de pierre se lèvent, boucliers joints. t90–410 : ils avancent à 0,25 bloc/tick dans le sens du regard et s’arrêtent à 28 blocs du lanceur ; leurs boucliers arrêtent les tirs des tiers 1 à 3. **Clic gauche** : halte ou marche. **Q** : charge de 24 blocs en 30 ticks, annoncée 10 ticks par les lances baissées ; chaque soldat frappe une fois puis se brise. Sans ordre, la charge part à t410. t450 : ceux qui restent redeviennent poussière.
- **Allure** : Statues de calcaire `#CFC7B4` moussues `#7E9A63`, yeux et joints bleu clair `#8FE8FF`, bannières de lumière à la couleur de l’équipe.
- **Sons** : Pierre qui se fend, pas cadencés (un par 10 ticks), cor de guerre, fracas en vague.
- **Musique** : montée 0–4,5 s (pierre, tambour seul) · marche 4,5–20,5 s (boucle de 4 s, 120 à la minute, un cuivre ajouté à chaque tour) · charge 20,5–22 s (cor, roulement) · fin 22–24 s. La charge demandée plus tôt saute à son segment.
- **Parade** : Contourner : ils ne tournent que de 2° par tick. 40 PV chacun (12 au Colisée), zones très efficaces. Sauter le premier rang pendant la charge.
- **Combo** : **Mines de givre** (`frost_mines`) : la charge de FORCE sur des ennemis **gelés** : **éclat**.
- **Coût technique** : 12 créatures simples déplacées en bloc par une seule formation (aucune recherche de chemin), 1 recherche d’entités par rang et par tick, aucun bloc. 180 particules par tick au plus.
- **Test** : 12 soldats à t90 ; tir de tier 2 de face arrêté ; charge sur un mannequin large : 8 coups au plus ; 0 soldat à t460 ; aucun butin. Dégâts d’un lancement complet : 160 hors Colisée, 45 au Colisée (± 0,5).

#### 29. Orgue des tempêtes / Tempest Organ (`tempest_organ`)

- **Identité** : tier 4 · attaque · FOUDRE · SEQUENCE · `SpellStats(80, 80, 0, 560, 0, 0, 40, 0, 48)`
- **Chiffres** : mana 80 · montée 2 s ; 9 notes en 5,6 s · recharge 28 s · portée 48 blocs · rayon ou zone : 4 par note (5 si jouée juste)
- **Dégâts** : base 9 × 9 coups = 81, soit 202,5 réels
- **JcJ** : `Rule(78, 81)`, 46,8 points sur 60. 8,67 % par note en plein centre (1,5 bloc), moitié au bord.
- **Déroulé** : t0–40 : neuf tuyaux géants sortent du sol en arc derrière le lanceur, qui s’élève de 1,5 bloc. Puis neuf notes, une toutes les 12 ticks (t40, 52… 136) : chaque note pose un cercle au point regardé (48 blocs) et allume un tuyau ; la foudre tombe 16 ticks plus tard (t56 à t152). **Clic gauche** à 3 ticks près de la note : « note juste », rayon 5 au lieu de 4. Neuf notes justes : l’accord final repousse tout de 6 blocs, sans dégât. t152–172 : accord. t172–200 : les tuyaux se fendent et rentrent ; le lanceur retombe, à découvert.
- **Allure** : Tuyaux d’argent sombre `#5A6478` à bouches bleues `#7FD6FF`, nuages en spirale `#2A2F45`, éclairs violets et blancs `#E9DCFF`, partition de lumière qui défile.
- **Sons** : Neuf vraies notes d’orgue de synthèse accordées à la musique ; chaque foudre joue l’octave au-dessus.
- **Musique** : montée 0–2,8 s (soufflerie, pédale grave) · impact 2,8–7,6 s (neuf notes espacées de 0,6 s, 100 à la minute, calées sur la foudre) · fin 7,6–10 s (accord entier, réverbération).
- **Parade** : Chaque cercle se voit 0,8 s : rester en mouvement. Le lanceur ne se déplace pas et peut être interrompu avant la première note.
- **Combo** : **Mascaret** (`tidal_bore`) : la vague **mouille** toute la ligne, puis l’orgue la **surcharge**.
- **Coût technique** : 9 tuyaux, 2 cercles visibles à la fois, 1 éclair ramifié par note, 1 recherche d’entités par note ; roussit le sol, 12 blocs au plus par note, par `ctx.edits()`. 240 particules par tick au plus.
- **Test** : cible fixe visée : 9 coups entre t56 et t152 ; cible qui bouge à 0,3 bloc/tick : 2 coups au plus si l’on vise sa position ; interruption à t30 : 0 note, 0 tuyau restant. Dégâts d’un lancement complet : 202,5 hors Colisée, 46,8 au Colisée (± 0,5).

#### 30. Aube première / First Dawn (`first_dawn`)

- **Identité** : tier 4 · soutien · VIE · PRIMED · `primed(80, 80, 600, 0)`
- **Chiffres** : mana 80 · incantation 4 s ; 10 s · recharge 30 s · portée autour du lanceur · rayon ou zone : 24
- **Dégâts et JcJ** : 0 %. Aucun dégât. Au Colisée : 1,5 point/s (15 au plus, soit 25 % de la vie) et un bouclier de 6 points ; personne n’est relevé.
- **Déroulé** : t0–80 : la nuit tombe doucement autour du lanceur, une ligne claire paraît à l’horizon ; le bord de la zone est dessiné au sol. t80 : l’aube se lève derrière lui. À cet instant : toutes les marques des alliés tombent, bouclier de 6 points (10 ailleurs) pendant 10 s. En raid, deux alliés à terre au plus sont relevés avec 40 % de vie. t80–280 : soin toutes les 20 ticks, 3 points/s ailleurs (30 au plus) ; morts-vivants ennemis ralentis de 30 %. t280–340 : la lumière retombe, des fleurs restent.
- **Allure** : Demi-disque d’or pâle `#FFE8B8` et de rose `#FFB7A8`, rayons larges et doux, herbe qui se redresse, oiseaux de lumière `#FFFFFF`. Aucun éblouissement plein écran.
- **Sons** : Un oiseau, puis dix, cordes chaudes, une cloche lointaine pour chaque allié relevé.
- **Musique** : montée 0–4 s (vent, un oiseau, quintes à vide) · impact 4–14 s (thème large en majeur, une phrase de 5 s jouée deux fois) · fin 14–17 s (une corde seule, retour des oiseaux).
- **Parade** : Quatre secondes d’incantation immobile : l’interrompre. Ou attendre dehors : la zone ne bouge pas.
- **Combo** : **Cloche du serment** (`oath_bell`), par un allié : elle couvre l’incantation (4 s de garde pour 4 s de prière).
- **Coût technique** : 1 disque, 8 rayons, 10 oiseaux ; fleurs provisoires en modèles (40), aucun bloc ; ciel par l’effet d’écran existant, à option. 220 particules par tick au plus.
- **Test** : allié à 20 PV sur 60 au Colisée : 35 ± 0,5 PV à t280 et bouclier 6 à t81 ; en raid, 3 alliés à terre : 2 relevés à 40 % ; interruption à t60 : aucun effet.

## 4. Ordre conseillé

### Premier lot : un sort par tier

| Tier | Sort | Pourquoi lui |
|---|---|---|
| 1 | **Grappin runique** (`runic_grapple`) | Mobilité. Aucun sort actuel ne donne de balancier. Peu d’effets, donc un bon premier essai des mouvements en l’air et du réseau. |
| 2 | **Mur levé** (`raised_rampart`) | Défense. Pose les blocs provisoires et la garde qui se brise, utiles ensuite aux cartes et aux raids. |
| 3 | **Mascaret** (`tidal_bore`) | Contrôle. Très visible de loin, sans explosion ni bloc cassé. Première source de « mouillé » en zone. |
| 4 | **Orgue des tempêtes** (`tempest_organ`) | Attaque en rythme. Musique et dégâts ne font qu’un ; les blocs touchés sont peu nombreux, le coût reste bas. |

Ils se répondent : le grappin s’accroche au sommet du mur, le mur protège la charge du Mascaret, le Mascaret mouille la ligne, l’orgue la surcharge. Un seul combat d’essai montre les quatre.

**Test commun du lot** : Mascaret puis Orgue sur trois mannequins : trois surcharges, aucun lancement au-dessus de son plafond, moins de 50 ms par tick, 0 entité et 0 bloc provisoire à la fin.

### La suite

| Lot | Sorts | Ce qu’il apporte |
|---|---|---|
| 2 | `water_lash`, `clear_rain`, `storm_regalia`, `sky_whale` | Le reste de l’eau et de la foudre ; soin de zone ; passagers |
| 3 | `snare_rune`, `steel_fan`, `silence_chains`, `horizon_cut` | « Marqué » et « exécution » ; refus de sort ; grande coupe par `BulkEdits` |
| 4 | `mirror_palm`, `frost_mines`, `oath_bell`, `stone_cohort` | Renvoi, « gelé » et « éclat » ; formation de créatures |
| 5 | `life_thread`, `afterimage`, `heartwood_grove`, `first_dawn` | Les soutiens, à finir avant les raids difficiles |
| 6 | `wind_crescent`, `rune_mill`, `falcon_shell`, `zenith_column` | Feu et vent, « brasier », guidage au regard |
| 7 | `ink_doubles`, `twin_gates`, `slow_hour`, `sealed_court` | Les règles spéciales, les plus délicates en réseau |
| 8 | `copper_swarm`, `wind_road` | Interception et route portante |

Risques à regarder tôt : porter un joueur (Baleine céleste, Route des vents) avec 100 ms de latence ; tourner l’élan dans les Deux-Portes ; nettoyer les blocs du Mur levé après un arrêt brutal du serveur ; lire la règle du Domaine du verdict au milieu d’un combat.
