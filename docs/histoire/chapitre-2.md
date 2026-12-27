# Le chapitre 2 : arrêter la crue

[← L’histoire d’Arcanum](README.md) · [Le futur d’Arcanum](../futur/README.md)

**[Tsukanix]** : Tsukanix l’a décidé. **[Proposé]** : Claude l’a proposé, Tsukanix ne s’est pas encore prononcé. **Rien n’est codé.**

La campagne actuelle devient le chapitre 1. Après le Général, on part dans les autres mondes gagner assez de puissance pour battre l’entité qui a provoqué la crue.

**[Tsukanix]** :

- Chaque monde a une entité très puissante à vaincre, et la dernière est celle qui a provoqué la crue.
- Vaincre le Général donne la recette du premier portail.
- Chaque monde a ses minerais, son fourneau et ses matières, comme un nouveau Minecraft.
- La puissance repart de zéro à chaque nouveau monde.
- Un monde vaincu reste ouvert.

**À coder après la 1.0.** Les règles à suivre sont dans [`REGLES-DEVELOPPEMENT.md`](../REGLES-DEVELOPPEMENT.md).

## Qui a provoqué la crue ? [Proposé]

Le récit dit déjà que la crue ne brûle pas et ne noie pas : **elle écoute**. Si elle écoute, c’est que quelqu’un est au bout.

**Celui qui écoute** n’a jamais su rêver. Il a cogné les univers les uns contre les autres pour entendre les rêves des autres. Dans chaque monde, il a laissé un **Écho** : la plus grande peur de ce monde, à qui il a donné un corps.

Le premier monde qu’il a vidé est celui d’Ysaure. C’est pour cela que son quartier est blanc, et qu’elle promettait toujours de raconter son monde plus tard. C’est là qu’on l’affronte, en dernier.

Une question reste ouverte : les sorts viennent de la crue. Si on l’arrête, la magie meurt-elle ? La piste de Claude : la crue cesse de monter, et ce qui est déjà là reste.

## Les portails

**[Tsukanix]** :

- On construit un portail seulement dans le monde de base, sous la couche -32, là où la crue est la plus intense.
- Il marche comme celui du Nether : on va et on vient quand on veut.
- Aucun portail ne se construit depuis un autre monde. Pour repartir, il faut retrouver le sien ou celui d’un autre joueur.

**[Proposé]**, pour que personne ne reste coincé ni ne contourne la règle :

- Côté arrivée, le portail est incassable, même si celui de départ est détruit.
- Mourir dans un monde ne ramène pas à la maison : on se réveille à son lit de ce monde, sinon à son portail d’arrivée.
- Le portail d’arrivée se marque tout seul sur la carte de ce monde. Celui d’un autre joueur apparaît quand on le trouve.
- Allumer un portail attire une vague de monstres rouges. On le défend le temps qu’il s’ouvre.
- Chaque Écho vaincu donne la recette du portail suivant, qui demande la meilleure matière du monde d’où l’on vient.

## La puissance qui repart de zéro

![La puissance monte avec les quatre matières d’un monde, puis retombe à zéro au portail suivant](../images/futur/puissance.png)

C’est un schéma, pas une mesure.

**[Tsukanix]** : la meilleure armure du monde précédent est le minimum pour survivre dans le nouveau. Un monstre commun y frappe comme si on n’avait rien.

**[Proposé]** : au lieu de monstres aux chiffres toujours plus grands, chaque équipement porte le rang de son monde. Les cœurs et les dégâts restent lisibles jusqu’au bout.

| Dans le deuxième monde, avec… | Un coup de monstre commun |
| --- | --- |
| une armure de netherite | mortel : 16 cœurs |
| la meilleure armure du premier monde | 4 cœurs, comme sans armure |
| une armure du deuxième monde | réduit, comme le fer, l’or, le diamant ou la netherite chez nous |

La règle tient en une ligne : **chaque monde de retard multiplie par quatre les dégâts reçus, et divise par quatre les dégâts donnés**. Quatre, c’est à peu près l’écart entre un joueur nu et un joueur en netherite. De retour dans un ancien monde, on y est donc très fort.

- **Outils** : un outil en retard casse la terre, le bois et la pierre tendre du monde, mais ni la roche dure ni les minerais.
- **Enchantements** : ceux d’un équipement en retard ne comptent pas. Sinon, une netherite bien enchantée casserait la règle.
- **Élytres** : à décider. Elles permettraient de survoler tout un monde dès l’arrivée.

## Les runes

**[Tsukanix]** : traverser le premier portail débloque la gravure de runes sur les bâtons et l’équipement, pour les rendre plus puissants.

**[Proposé]** : une table de gravure, et des runes trouvées sur les monstres et dans les villes brisées. Chaque pièce a de une à trois places selon sa matière. Une rune se retire et se replace, donc elle suit le joueur de monde en monde.

| Rune | Sur | Effet |
| --- | --- | --- |
| Force | arme, bâton | plus de dégâts |
| Garde | armure | moins de dégâts reçus |
| Veine | bâton, armure | la mana revient plus vite |
| Hâte | bâton, outil | moins d’attente, travail plus rapide |
| Portée | arme, bâton | touche plus loin |
| Filon | outil | plus de minerai |

Chaque monde ajoute une rune que l’on ne trouve que chez lui.

## Les gemmes des bâtons

**[Tsukanix]** : les bâtons ne se refont pas à chaque monde. Des gemmes montent leur niveau, et le joueur peut les consommer pour que le gain touche tous ses bâtons.

**[Proposé]** : quatre gemmes par monde, à la même cadence que le fer, l’or, le diamant et la netherite. Les quatre ensemble multiplient la puissance par quatre, donc un mage rattrape exactement le retard du nouveau monde.

- Le niveau reste après la mort, et vaut aussi pour les sorts infusés dans les armes.
- Sans gemme, même un grand sort est faible en arrivant. Aucun ultime ne vide donc un monde neuf.
- Au Colisée, les niveaux ne comptent pas.

## Ce que chaque système apporte

Le mod aura cinq façons de progresser. Chacune doit garder un seul rôle, sinon le joueur s’y perd.

| Système | Son seul rôle |
| --- | --- |
| Matière du monde | survivre et miner dans ce monde |
| Gemme | la puissance de tous les bâtons |
| Rune | personnaliser une pièce |
| Arbre d’arme ou de métier | la façon de jouer |
| Infusion | quel sort porte l’objet |

## Les mondes du chapitre 2 [Proposé]

| Ordre | Monde | Sa règle | Son Écho |
| --- | --- | --- | --- |
| 1 | Braséane | pas de soleil : loin d’un feu, on gèle | **le Grand Froid**, qui éteint les foyers un par un |
| 2 | Murval | la nuit, une tempête de pierre : il faut un mur entre elle et soi | **Celle qui frappe**, qu’on entend de l’autre côté du mur |
| 3 | Haute-Sève | les grands arbres ne se coupent pas ; ils s’ouvrent à qui sait attendre | **la Première Cognée**, la hache qui a coupé le premier arbre |
| 4 | Ondelune | la mer monte chaque soir jusqu’aux toits | **la Marée sans fin**, qui ne redescend plus |
| 5 | Liesse | la grande finale recommence sans cesse | **la Foule**, cent mille voix dans un seul corps |
| 6 | Midi | jamais de nuit : on est vu de très loin | **l’Œil sans paupière** |
| 7 | Hautes-Brises | pas de sol, seulement des îles et des courants d’air | **le Fond**, ce qui attend tout en bas |
| 8 | Blancveille | une nuit d’hiver sans fin, où les morts montrent la route | **le Non-Veillé**, le mort que personne n’a pleuré |
| 9 | Colossie | tout est à la taille des géants | **le Dernier Géant**, celui qui n’est pas parti |
| 10 | Marge | ce qui n’est pas écrit s’efface, même le sol | **la Rature** |
| 11 | Cendreval | la guerre continue sans soldats | **l’Ordre**, donné un jour et jamais annulé |
| 12 | Le monde sans nom | tout est blanc et vide | **Celui qui écoute** |

### Braséane, le premier monde

C’est le monde le plus avancé dans le jeu, et celui des forges : un bon endroit pour réapprendre à fondre.

| Étape | Matière | Comment on l’obtient |
| --- | --- | --- |
| Arrivée | pierre tendre, bois de suie | à la main ou avec un outil de chez nous |
| Comme le fer | Cuivre-suie | dans les parois, fondu au **fourneau de foyer** |
| Comme l’or | Or de braise | au bord de la lave ; fragile, mais trois places de rune |
| Comme le diamant | Verre-volcan | en profondeur, avec un outil en Cuivre-suie |
| Comme la netherite | Acier de foyer | Verre-volcan et Cœur de forge, fondus ensemble |

- Un fourneau de chez nous n’y prend pas : la pierre est trop froide. Celui de Braséane se nourrit de charbon de basalte.
- Un foyer rallumé crée une zone où l’on peut vivre. On avance donc de feu en feu jusqu’à la haute cheminée, visible de partout.
- Il y a déjà deux monstres communs et un petit boss. Il en faut quelques-uns de plus, dont l’équivalent du zombie.

### Le vrai coût

Quatre matières pour vingt pièces, armures, outils et armes, font 80 objets par monde. Pour onze mondes, c’est près de 900 objets, plus les terrains, les villes et les boss.

La seule façon d’y arriver : construire un **moule** avec Braséane. Un nouveau monde devient alors une liste à remplir (sol, bois, nourriture, combustible, fourneau, quatre matières, gemmes, monstres, Écho). On garde le travail à la main pour ce qui le rend unique : sa règle, sa ville et son Écho.

Tout ce qui s’y bâtit suivra le master prompt d’architecture.
