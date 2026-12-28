# Équilibrage

Chiffres tirés de la suite d'essais, pas à la main. Pour les refaire : `BalanceGameTests` (les sorts) et `RaidBotGameTests` (les raids,
avec `ARCANUM_BOT=tout` ou une liste de raids, `ARCANUM_BOT_N=<joueurs>`, `ARCANUM_BOT_KIT=<baton, epee ou mixte>` et `ARCANUM_BOT_LIMIT=<minutes>`).

## Les sorts

Calculé à partir des règles de chaque sort (`SpellDamage`, `ArenaDamage`), et non mesuré en combat : un lancer complet qui touche une cible sans
armure, avec toute sa charge et toute la mana qu'il peut boire. « Dégâts par seconde » suppose qu'on n'a que la mana qui
revient. La dernière colonne est la part de vie enlevée en PVP, plafonds compris. « — » : sort de soin, de défense ou de déplacement.

Mesuré le 24 décembre 2026, après la refonte des tiers. Un Warden a 500 points de vie : la plupart des tiers 4 l'enlèvent en un lancer complet.

| Tier | Sort | Dégâts | Mana | Dégâts par mana | Dégâts par seconde | PVP |
|---|---|---|---|---|---|---|
| 1 | Rémanence | — | 10 | — | — | — |
| 1 | Apogée | 38 | 40 | 0.94 | 3.0 | 20 % |
| 1 | Braise | 38 | 25 | 1.50 | 4.8 | 21 % |
| 1 | Fil de vie | — | 44 | — | — | — |
| 1 | Rempart de mana | — | 242 | — | — | — |
| 1 | Paume-miroir | — | 12 | — | — | — |
| 1 | Frimas | 23 | 64 | 0.35 | 1.1 | 15 % |
| 1 | Grappin runique | — | 35 | — | — | — |
| 1 | Tir écarlate | 34 | 3 | 11.25 | 36.0 | 15 % |
| 1 | Rune-piège | 15 | 14 | 1.07 | 3.4 | 15 % |
| 1 | Éventail d'acier | 35 | 9 | 3.89 | 12.4 | 18 % |
| 1 | Fouet d'eau | 25 | 5 | 5.00 | 16.0 | 15 % |
| 1 | Croissant de vent | 25 | 9 | 2.78 | 8.9 | 16 % |
| 2 | Orbe abyssal | 60 | 115 | 0.52 | 1.7 | 27 % |
| 2 | Amas | 53 | 45 | 1.17 | 3.7 | 25 % |
| 2 | Floraison | — | 52 | — | — | — |
| 2 | Pluie claire | — | 34 | — | — | — |
| 2 | Essaim de cuivre | 80 | 42 | 1.90 | 6.1 | 36 % |
| 2 | Aube première | — | 45 | — | — | — |
| 2 | Mines de givre | 50 | 38 | 1.32 | 4.2 | 24 % |
| 2 | La piss à Mick | 23 | 30 | 0.75 | 2.4 | 36 % |
| 2 | Bourrasque | — | 24 | — | — | — |
| 2 | Bosquet-cœur | — | 40 | — | — | — |
| 2 | Doubles d'encre | 50 | 28 | 1.79 | 5.7 | 22 % |
| 2 | Cloche du serment | 75 | 45 | 1.67 | 5.3 | 36 % |
| 2 | Piqué | 53 | 45 | 1.17 | 3.7 | 22 % |
| 2 | Mur levé | 35 | 26 | 1.35 | 4.3 | 20 % |
| 2 | Moulin à runes | 60 | 42 | 1.43 | 4.6 | 30 % |
| 2 | Chaînes du silence | 60 | 45 | 1.33 | 4.3 | 36 % |
| 2 | Chute d'étoile | 40 | 35 | 1.14 | 3.7 | 26 % |
| 2 | Lance-tonnerre | 28 | 40 | 0.69 | 2.2 | 28 % |
| 2 | Deux-Portes | — | 30 | — | — | — |
| 2 | Égide | — | 40 | — | — | — |
| 2 | Veilleurs | 90 | 8 | 11.25 | 36.0 | 36 % |
| 2 | Route des vents | — | 45 | — | — | — |
| 3 | Dôme des lames | 120 | 50 | 2.40 | 7.7 | 45 % |
| 3 | Cyclone | 60 | 12 | 5.00 | 16.0 | 38 % |
| 3 | Obus-faucon | 120 | 76 | 1.58 | 5.1 | 48 % |
| 3 | Faille | 158 | 40 | 3.94 | 12.6 | 67 % |
| 3 | Baleine céleste | 180 | 60 | 3.00 | 9.6 | 60 % |
| 3 | Heure lente | — | 48 | — | — | — |
| 3 | Stase | — | 30 | — | — | — |
| 3 | Perce-soleil | 120 | 40 | 3.00 | 9.6 | 48 % |
| 3 | Dragon-Tonnerre | 120 | 45 | 2.67 | 8.5 | 46 % |
| 3 | Mascaret | 105 | 52 | 2.02 | 6.5 | 38 % |
| 3 | Gueule du vide | 100 | 30 | 3.33 | 10.7 | 38 % |
| 4 | Annihilation | 500 | 80 | 6.25 | 20.0 | 85 % |
| 4 | But cosmique | 503 | 60 | 8.38 | 26.8 | 90 % |
| 4 | Domaine du verdict | 500 | 90 | 5.56 | 17.8 | 80 % |
| 4 | Singularité | 500 | 80 | 6.25 | 20.0 | 80 % |
| 4 | Colosse spectral | 150 | 60 | 2.50 | 8.0 | 75 % |
| 4 | Sceaux stellaires | 750 | 90 | 8.33 | 26.7 | 80 % |
| 4 | Arbre du monde (monstres seulement) | 500 | 100 | 5.00 | 16.0 | 0 % |
| 4 | Lune volée | 100 | 100 | 1.00 | 3.2 | 80 % |
| 4 | Soleil volé | 1000 | 100 | 10.00 | 32.0 | 90 % |
| 4 | Cohorte de pierre | 500 | 70 | 7.14 | 22.9 | 75 % |
| 4 | Orgue des tempêtes | 501 | 80 | 6.26 | 20.0 | 78 % |
| 4 | Foreuse titan | 503 | 60 | 8.38 | 26.8 | 90 % |
| 4 | Colonne du zénith | 500 | 80 | 6.25 | 20.0 | 85 % |

- Les nouveaux sorts donnent 1 à 2,5 dégâts par mana. C'est la mesure visée.
- Quelques anciens sorts dépassent de loin (tir écarlate, veilleurs, sceaux d'étoiles, soleil volé). Ils gardent leurs effets : les changer
  demande l'accord de Tsukanix. En PVP, les plafonds les ramènent au niveau des autres.

## Les raids

Des « faux joueurs » se battent contre chaque boss, en Normal, avec les vraies règles : armure de fer puis de diamant, mana de l'aventure, sorts des
tiers 1 à 3, réflexes de 0,45 s, et trois zones de danger sur dix qu'ils ne remarquent pas. Ils savent se soigner, relever un allié, couper
une attaque, se cacher du regard du Gardien et utiliser ses miroirs, pousser le Roi dans sa tombe et rendre ses souvenirs au Général.

Ils restent moins bons qu'une personne : aucun ultime, aucune parade, 2 à 4 dégâts par seconde. Quand ils ne trouvent pas leur chemin (escalier,
bras du Titan, île voisine), l'essai les pose près de leur cible. **Ces essais montrent qu'un combat peut se gagner, pas qu'il est amusant. Aucun
raid n'a encore été joué en entier par de vraies personnes, et le mode Mythique n'a pas été essayé ainsi.**

Temps total jusqu'à la victoire, et entre parenthèses les essais perdus avant (on en a six) :

| Boss | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| Champion sans couronne | 1 min 52 (0) | 1 min 38 (0) | 1 min 28 (0) | 1 min 31 (0) | 1 min 25 (0) | 1 min 37 (0) | 1 min 30 (0) | 1 min 31 (0) |
| Maître des engins | 3 min 40 (0) | 3 min 23 (0) | 3 min 41 (0) | 3 min 25 (0) | 2 min 51 (0) | 2 min 26 (0) | 3 min 01 (0) | 2 min 39 (0) |
| Forgeron de magma | 10 min 13 (0) | 10 min 47 (0) | 9 min 44 (0) | 10 min 23 (0) | 10 min 22 (0) | 10 min 02 (0) | 9 min 34 (0) | 10 min 29 (0) |
| Cœur-racine | 8 min 26 (0) | 8 min 01 (0) | 5 min 29 (0) | 5 min 58 (0) | 5 min 14 (0) | 5 min 42 (0) | 5 min 05 (0) | 4 min 48 (0) |
| Chantre des abysses | 15 min 42 (4) | 18 min 54 (5) | 16 min 03 (3) | 11 min 49 (3) | 16 min 27 (4) | 10 min 39 (2) | 17 min 22 (3) | 14 min 19 (3) |
| Léviathan des nuées | 11 min 27 (2) | 15 min 15 (5) | 12 min 24 (4) | 15 min 41 (5) | 13 min 57 (4) | 8 min 46 (1) | 12 min 32 (4) | 7 min 04 (1) |
| Roi sans tombe | 14 min 43 (3) | 11 min 31 (4) | 15 min 34 (5) | 14 min 02 (5) | 10 min 47 (3) | 15 min 39 (3) | 17 min 03 (3) | 5 min 06 (0) |
| Gardien aux mille yeux | 27 min 13 (3) | 21 min 18 (5) | 13 min 58 (2) | 22 min 43 (4) | 16 min 06 (2) | 22 min 22 (3) | 24 min 27 (3) | 33 min 24 (3) |
| Titan enchaîné | 7 min 45 (0) | 14 min 23 (4) | 13 min 57 (4) | 12 min 57 (4) | 11 min 29 (4) | 9 min 46 (3) | 8 min 48 (2) | 10 min 20 (3) |
| Archiviste | 6 min 01 (0) | 7 min 35 (1) | 7 min 22 (2) | 6 min 57 (1) | 4 min 32 (0) | 5 min 14 (1) | 5 min 18 (1) | 6 min 42 (1) |
| Général des cendres | 18 min 37 (2) | 29 min 56 (5) | 29 min 58 (5) | 30 min 00 (5) | 27 min 42 (4) | 22 min 43 (4) | 16 min 31 (2) | 6 min 09 (0) |

À lire avec prudence :

- Quand il y a des essais perdus, le boss vaincu était affaibli : 10 % de vie et de force en moins par essai, donc moitié moins après cinq.
  Le Chantre, le Titan, le Général, et le Léviathan à deux et à quatre, demandent souvent quatre ou cinq essais sur six : à surveiller en premier.
- **Ces temps datent d'avant la refonte des sorts du 24 décembre 2026** : les tiers 3 et 4 frappent plus fort depuis, ils sont à refaire.
- C'est un seul combat par case, et le hasard compte.
- Les cases ne datent pas toutes du même jour : le Léviathan, et le Roi à six, sept et huit, ont été refaits après leurs dernières corrections.
- **Héroïque, à quatre faux joueurs** : Champion, Maître des engins, Forgeron et Cœur-racine sont battus ; les sept suivants sont perdus. Cela ne
  prouve pas qu'ils sont trop durs pour de vrais joueurs, qui ont les ultimes et la parade, mais rien ne prouve non plus qu'ils sont bien réglés.
- **Mythique** : pas essayé.

### Épée ou bâton (28 décembre 2026)

Un faux joueur seul, en Normal, boss seulement. `ARCANUM_BOT_KIT=epee` : une épée de fer puis de diamant, sans enchantement ni infusion, jamais un
sort. `baton` : les sorts simples des tiers 1 et 2, le Moulin runique et la mana de l'aventure. `mixte` : un joueur sur deux. Quand le cristal du point faible se montre,
sept coups ou sorts sur dix le visent.

| Boss | Épée seule | Bâton seul |
|---|---|---|
| Champion sans couronne | 1 min 14 | 1 min 27 |
| Maître des engins | 2 min 29 | 3 min 11 |
| Forgeron de magma | 8 min 00 | 10 min 47 |
| Cœur-racine | 2 min 57 | 5 min 32 |
| Chantre des abysses | 2 min 09 | 6 min 21 |
| Léviathan des nuées | 6 min 05 | 7 min 44 |
| Roi sans tombe | 2 min 04 à 2 min 11 (trois combats) | 4 min 11 |
| Gardien aux mille yeux | 5 min 12 | 8 min 19 |
| Titan enchaîné | 3 min 56 | 6 min 31 |
| Archiviste | 3 min 30 | 4 min 26 |
| Général des cendres | 4 min 12 | 6 min 54 |

Aucun essai perdu. Équipe mixte de quatre : Chantre 2 min 50, Léviathan 5 min 49, Général 4 min 41, sans essai perdu non plus.

- **Tous les raids se gagnent sans un seul sort**, et l'épée n'y est pas désavantagée. Elle reçoit plus de coups sur plusieurs boss, car elle reste au contact.
- L'épée finit même plus vite que ce bâton-là. Il n'a ni tier 3 ni tier 4, qui frappent plus fort ; et le faux joueur ne perd presque jamais le contact, ce
  qu'une vraie personne ne fait pas. À régler après de vraies parties : `WeakPoint.WEAPON` (1,4) et `WeakPoint.SPELL` (1,15).
- Le gain d'une arme sur le cristal a d'abord été de 60 %, puis ramené à 40 % après une première série : l'épée prenait trop d'avance.
- **Ces temps ne se comparent pas au tableau du dessus** : avant, l'armure et l'arme que porte un faux joueur ne comptaient pas (sans client, le jeu ne les
  regarde pas). Corrigé ici.
- Avec les anciennes règles et le même faux joueur, l'épée gagnait déjà le Champion, le Chantre, le Léviathan et le Titan. Ce qui lui manquait : couper une
  attaque, briser vite l'armure du Forgeron, pousser le Roi, toucher les yeux et les raies en l'air.

### Les règles qui en sortent

- La vie d'un boss vaut la moitié de sa vie de base par joueur. La mana revient deux fois plus vite qu'ailleurs.
- On reçoit 50 % des dégâts seul, 65 % à deux, 75 % à trois, 80 % à quatre et plus. Seul, on a deux seconds souffles par essai.
- En Normal, chaque essai perdu laisse le gardien blessé : 10 % de vie et de force en moins. Rien en Héroïque ni en Mythique.

### Ce que ces combats ont fait corriger

- **Petites cibles** (chaînes, racines, roues, sceaux, braseros, mains) : le plafond des boss, 12 % de la vie par sort, valait aussi pour elles. Il
  fallait donc au moins neuf sorts pour casser la moindre chaîne. Un sort peut maintenant toujours enlever 45 points de vie, et un coup 15.
- **Cœur-racine** : il se soignait plus vite qu'on ne le blessait, au début comme à la fin. Racines deux fois plus fragiles, cœur ouvert 20 s et
  deux fois plus sensible, soins de la fin réduits.
- **Maître des engins** : il réparait ses roues sans fin. Il a deux roues de rechange, à moitié solides.
- **Forgeron** : il pouvait sortir de l'arène et tomber dans un trou. Un boss qui marche est maintenant ramené au milieu.
- **Général des cendres** : après le quatrième souvenir, il redevenait presque invulnérable. Il ne se protège plus.
- **Léviathan** : à la fin, il ne se soigne plus tant que ses chaînes le protègent. Il pouvait se figer loin d'un camp, hors de la zone active de la carte. Zone agrandie, vie de base de 3 200 à 2 000, chaînes de 200 à 110, et une
  chute dans le vide coûte 15 % de vie au lieu de 30, puis protège 3 s : on retombait aussitôt du bord, aspiré.
- **Léviathan, suite** : essoufflé 5 s après sa plongée, il subit 60 % de dégâts de plus, comme pendant l'aspiration. Monter sur son dos rend la
  moitié de la vie. Ses raies ne s'accumulent plus : une par joueur, plus une. En Normal, une équipe qui a atteint son dos y reprend à l'essai suivant.
- **Roi sans tombe** : après un essai perdu à la dernière partie, il pouvait rester enfermé sous la dalle de sa fosse (39 minutes de combat). Il en ressort.
- **Cœur-racine, suite** : tout à la fin, elle regagnait sa vie sans limite et le combat héroïque ne finissait pas. Elle ne reprend plus que 2 %.
- **Titan enchaîné** : sa main reste clouable 6 s au lieu de 4. Les deux dernières chaînes laissent 15 s d'écart à deux ou
  trois, 8 s au lieu de 5 à quatre et plus ; pour un joueur seul, une chaîne coupée reste coupée.
