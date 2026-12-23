# Équilibrage

Chiffres tirés de la suite d'essais, pas à la main. Pour les refaire : `BalanceGameTests` (les sorts) et `RaidBotGameTests` (les raids,
avec `ARCANUM_BOT=tout` ou une liste de raids, et `ARCANUM_BOT_N=<joueurs>`).

## Les sorts

Calculé à partir des règles de chaque sort (`SpellDamage`, `ArenaDamage`), et non mesuré en combat : un lancer complet qui touche une cible sans
armure, avec toute sa charge et toute la mana qu'il peut boire. « Dégâts par seconde » suppose qu'on n'a que la mana qui
revient. La dernière colonne est la part de vie enlevée en PVP, plafonds compris. « — » : sort de soin, de défense ou de déplacement.

| Tier | Sort | Dégâts | Mana | Dégâts par mana | Dégâts par seconde | PVP |
|---|---|---|---|---|---|---|
| 1 | Rémanence | — | 10 | — | — | — |
| 1 | Apogée | 38 | 40 | 0.94 | 3.0 | 20 % |
| 1 | Floraison | — | 52 | — | — | — |
| 1 | Braise | 38 | 25 | 1.50 | 4.8 | 21 % |
| 1 | Bourrasque | — | 18 | — | — | — |
| 1 | Fil de vie | — | 44 | — | — | — |
| 1 | Rempart de mana | — | 242 | — | — | — |
| 1 | Paume-miroir | — | 12 | — | — | — |
| 1 | Piqué | 53 | 45 | 1.17 | 3.7 | 22 % |
| 1 | Frimas | 23 | 64 | 0.35 | 1.1 | 15 % |
| 1 | Grappin runique | — | 16 | — | — | — |
| 1 | Tir écarlate | 34 | 3 | 11.25 | 36.0 | 15 % |
| 1 | Rune-piège | 15 | 14 | 1.07 | 3.4 | 15 % |
| 1 | Éventail d'acier | 35 | 9 | 3.89 | 12.4 | 18 % |
| 1 | Fouet d'eau | 25 | 5 | 5.00 | 16.0 | 15 % |
| 1 | Croissant de vent | 25 | 16 | 1.56 | 5.0 | 16 % |
| 2 | Orbe abyssal | 60 | 115 | 0.52 | 1.7 | 27 % |
| 2 | Amas | 53 | 45 | 1.17 | 3.7 | 25 % |
| 2 | Pluie claire | — | 34 | — | — | — |
| 2 | Mines de givre | 50 | 38 | 1.32 | 4.2 | 24 % |
| 2 | Doubles d'encre | 50 | 28 | 1.79 | 5.7 | 22 % |
| 2 | Mur levé | 35 | 26 | 1.35 | 4.3 | 20 % |
| 2 | Moulin à runes | 60 | 42 | 1.43 | 4.6 | 30 % |
| 2 | Chute d'étoile | 40 | 35 | 1.14 | 3.7 | 26 % |
| 2 | Lance-tonnerre | 28 | 40 | 0.69 | 2.2 | 28 % |
| 2 | Deux-Portes | — | 30 | — | — | — |
| 2 | Égide | — | 40 | — | — | — |
| 2 | Veilleurs | 90 | 8 | 11.25 | 36.0 | 36 % |
| 3 | Dôme des lames | 60 | 50 | 1.20 | 3.8 | 45 % |
| 3 | Essaim de cuivre | 80 | 42 | 1.90 | 6.1 | 44 % |
| 3 | Cyclone | 20 | 12 | 1.67 | 5.3 | 38 % |
| 3 | Obus-faucon | 65 | 76 | 0.86 | 2.7 | 48 % |
| 3 | La piss à Mick | 23 | 30 | 0.75 | 2.4 | 52 % |
| 3 | Bosquet-cœur | — | 50 | — | — | — |
| 3 | Cloche du serment | 75 | 46 | 1.63 | 5.2 | 45 % |
| 3 | Faille | 158 | 40 | 3.94 | 12.6 | 67 % |
| 3 | Chaînes du silence | 60 | 45 | 1.33 | 4.3 | 36 % |
| 3 | Heure lente | — | 48 | — | — | — |
| 3 | Sceaux stellaires | 750 | 30 | 25.00 | 80.0 | 42 % |
| 3 | Stase | — | 30 | — | — | — |
| 3 | Parure d'orage | 75 | 50 | 1.50 | 4.8 | 42 % |
| 3 | Perce-soleil | 120 | 40 | 3.00 | 9.6 | 48 % |
| 3 | Dragon-Tonnerre | 45 | 45 | 1.00 | 3.2 | 46 % |
| 3 | Mascaret | 53 | 52 | 1.01 | 3.2 | 38 % |
| 3 | Gueule du vide | 45 | 30 | 1.50 | 4.8 | 38 % |
| 3 | Route des vents | — | 55 | — | — | — |
| 4 | Annihilation | 200 | 80 | 2.50 | 8.0 | 85 % |
| 4 | But cosmique | 330 | 60 | 5.50 | 17.6 | 90 % |
| 4 | Aube première | — | 80 | — | — | — |
| 4 | Tranche-horizon | 175 | 85 | 2.06 | 6.6 | 88 % |
| 4 | Domaine du verdict | 200 | 90 | 2.22 | 7.1 | 80 % |
| 4 | Singularité | 105 | 80 | 1.31 | 4.2 | 80 % |
| 4 | Baleine céleste | 180 | 90 | 2.00 | 6.4 | 82 % |
| 4 | Colosse spectral | 150 | 60 | 2.50 | 8.0 | 75 % |
| 4 | Lune volée | 100 | 100 | 1.00 | 3.2 | 80 % |
| 4 | Soleil volé | 1000 | 100 | 10.00 | 32.0 | 90 % |
| 4 | Cohorte de pierre | 160 | 70 | 2.29 | 7.3 | 75 % |
| 4 | Orgue des tempêtes | 203 | 80 | 2.53 | 8.1 | 78 % |
| 4 | Foreuse titan | 150 | 60 | 2.50 | 8.0 | 90 % |
| 4 | Colonne du zénith | 200 | 90 | 2.22 | 7.1 | 85 % |

- Les nouveaux sorts donnent 1 à 2,5 dégâts par mana. C'est la mesure visée.
- Quelques anciens sorts dépassent de loin (tir écarlate, veilleurs, sceaux d'étoiles, soleil volé). Ils gardent leurs effets : les changer
  demande l'accord de Tsukanix. En PVP, les plafonds les ramènent au niveau des autres.

## Les raids

Un « faux joueur » se bat seul contre chaque boss, en Normal, dans les vraies règles : armure de fer puis de diamant, mana de l'aventure, sorts
des tiers 1 à 3, réflexes de 0,45 s, et trois zones de danger sur dix qu'il ne remarque pas.

**C'est un mauvais joueur, exprès.** Il ne se cache pas derrière un pilier, ne coupe pas les attaques, ne pare pas, ne relève personne, ne grimpe
pas sur le Titan et ne lance aucun ultime. Il fait 2 à 4 dégâts par seconde ; un vrai joueur devrait en faire à peu près le double (estimation, pas une mesure). Il sert à trouver ce
qui est impossible, pas à dire si un combat est amusant. **Aucun raid n'a encore été joué en entier par de vraies personnes.**

| Boss | Un faux joueur | Quatre faux joueurs |
|---|---|---|
| Champion sans couronne | gagné en 1 min 58, 0 dégâts reçus par minute | gagné en 1 min 28, 0 dégâts reçus par minute |
| Maître des engins | gagné en 4 min 44, 15 dégâts reçus par minute | six essais perdus en 8 min 17, 20 dégâts reçus par minute |
| Forgeron de magma | pas fini en 12 min (41 % de vie restante), 4 dégâts reçus par minute | pas fini en 12 min (27 % de vie restante), 7 dégâts reçus par minute |
| Cœur-racine | pas fini en 12 min (53 % de vie restante), 7 dégâts reçus par minute | pas fini en 12 min (33 % de vie restante), 11 dégâts reçus par minute |
| Chantre des abysses | six essais perdus en 5 min 44, 37 dégâts reçus par minute | six essais perdus en 5 min 34, 28 dégâts reçus par minute |
| Léviathan des nuées | pas fini en 12 min (53 % de vie restante), 16 dégâts reçus par minute | six essais perdus en 11 min 48, 14 dégâts reçus par minute |
| Roi sans tombe | pas fini en 12 min (78 % de vie restante), 20 dégâts reçus par minute | six essais perdus en 10 min 05, 17 dégâts reçus par minute |
| Gardien aux mille yeux | six essais perdus en 9 min 03, 27 dégâts reçus par minute | six essais perdus en 3 min 24, 34 dégâts reçus par minute |
| Titan enchaîné | pas fini en 12 min (99 % de vie restante), 17 dégâts reçus par minute | six essais perdus en 10 min 13, 18 dégâts reçus par minute |
| Archiviste | gagné en 6 min 42, 8 dégâts reçus par minute | pas fini en 12 min (42 % de vie restante), 5 dégâts reçus par minute |
| Général des cendres | pas fini en 12 min (91 % de vie restante), 13 dégâts reçus par minute | pas fini en 12 min (67 % de vie restante), 11 dégâts reçus par minute |

La colonne « un faux joueur » mêle trois passages, faits à mesure des réglages : les conditions changent un peu d'une ligne à l'autre. Après ces
mesures, les coups ont encore été adoucis (à deux 65 %, à trois 75 %, à quatre et plus 80 %).

### Ce que ces combats ont fait corriger

- **Cœur-racine** : d'après le calcul, il se soignait plus vite qu'une équipe, même à huit, ne le blessait. Ses racines ont deux fois moins de vie, son cœur reste ouvert
  20 s et y reçoit le double, et un tronc refermé ne regagne jamais plus de 5 %.
- **Maître des engins** : il réparait ses roues sans fin. Il a deux roues de rechange, à moitié solides.
- **Général des cendres** : après le quatrième souvenir, il redevenait presque invulnérable. Il ne se protège plus.
- **Léviathan** : il pouvait se figer loin d'un camp, hors de la zone active de la carte. La zone est plus grande.
- **Titan enchaîné** : sa main reste clouable 6 s au lieu de 4 ; à moins de quatre joueurs, les deux dernières chaînes laissent 15 s d'écart.
- **Tous** : la vie d'un boss vaut la moitié de sa vie de base par joueur, la mana revient deux fois plus vite en raid, et un joueur seul a deux
  seconds souffles par essai.
