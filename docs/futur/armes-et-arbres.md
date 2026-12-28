# Les armes, les arbres et la mana

[← Le futur d’Arcanum](README.md)

**[Tsukanix]** : Tsukanix l’a décidé. **[Proposé]** : Claude l’a proposé, Tsukanix ne s’est pas encore prononcé. **Codé le 27 décembre 2026**, avec les propositions de cette page comme base : [guide](../guide/14-armes-metiers-et-carte.md). Restent à faire : les gestes animés propres à chaque arme.

## Ce que Tsukanix a décidé

- **[Tsukanix]** Les classes sont liées aux armes : chaque arme a son arbre de compétences, qui grandit quand on l’utilise.
- **[Tsukanix]** La magie s’intègre à chaque arme du jeu : enchaînements, attaques spéciales, combinaisons de sorts, éléments, sortilèges propres à l’arme.
- **[Tsukanix]** Nouvelles armes : épée à deux mains, katana, dague, arc court, arc long, hache à deux mains, baguette magique.
- **[Tsukanix]** Le bouclier a son arbre, et donne des coups : bloquer, puis le bouton d’attaque.
- **[Tsukanix]** Les armes à deux mains peuvent bloquer, mais moins bien.
- **[Tsukanix]** La baguette tient dans une main, attaque instantanément, avec une très courte attente et un peu moins de portée qu’un arc.

**[Proposé]** Dans les trois sections suivantes, tout le reste : le dessin de l’arbre, les chiffres, les gestes et les noms.

## Les classes : une arme et son arbre

La classe d’un joueur est l’arme qu’il maîtrise. Chaque arme a son arbre de compétences, qui grandit quand on se bat avec elle.

```mermaid
flowchart BT
  c1["1. Enchaînement"] --> c2["2. Élément"] --> c3["3. Attaque spéciale"]
  c3 --> t1["Coup de plus"] --> t2["Parade de l'arme"] --> t3["Spéciale améliorée"] --> t4["Maîtrise"]
  c3 --> a1["Sort dans la suite"] --> a2["Marque longue"] --> a3["Retour de mana"] --> a4["Fusion"]
  t2 -.-> m1["Mana +3, facultatif"]
  a3 -.-> m2["Mana +3, facultatif"]
  t4 --> s["Sortilège de l'arme"]
  a4 --> s
```

Le même squelette sert à toutes les armes et au bouclier. À gauche la branche Technique, à droite la branche Arcane ; en finir une suffit pour le sortilège.

- **Progresser** : toucher et vaincre des ennemis avec l’arme donne son expérience. Un raid ou un petit boss en donne beaucoup, une vache n’en donne pas.
- **Choisir** : 10 points pour 12 compétences et 2 options de mana. On ne prend donc jamais tout, et deux joueurs au katana peuvent être différents.
- **Changer** : on peut monter tous les arbres, mais seul celui de l’arme en main agit. Odilon, au Quartier sans nom, fait oublier ses choix sans perdre l’expérience.
- **Soigner et protéger** passent par l’élément : une lame de vie soigne l’allié le plus proche, une lame de force repousse.

## La magie dans chaque arme

L’infusion met déjà un sort dans n’importe quel objet, lancé avec G. L’idée est que ce sort change aussi la façon dont l’arme frappe.

1. **Élément** : l’arme prend l’élément du sort infusé. Avec Ember, ses coups brûlent ; avec Rime, ils gèlent.
2. **Enchaînement** : des clics en rythme donnent une suite propre à l’arme, avec un dernier coup plus fort.
3. **Attaque spéciale** : une nouvelle touche, avec une courte attente et un peu de mana.
4. **Sort dans l’enchaînement** : appuyer sur G au bon moment lance le sort infusé comme dernier coup, plus vite que d’habitude.
5. **Fusion** : l’attaque spéciale, puis G aussitôt. **L’arme donne la forme, l’élément donne l’effet** : un katana de foudre tranche une ligne d’éclairs, une masse de givre fait un cercle de glace.
6. **Sortilège de l’arme** : au sommet de l’arbre, un sort que seule cette arme peut lancer.

La règle de la fusion évite de créer chaque mélange à la main : 15 formes, bouclier compris, et 10 éléments donnent 150 fusions. Les réactions déjà dans le jeu, comme mouillé puis foudre, marchent avec elles.

Seuls les sorts de tiers 1 et 2 fusionnent. Ceux de tiers 3 et 4 sont déjà immenses, et partent comme aujourd’hui.

## Les quatorze armes et le bouclier

Sept armes existent dans Minecraft et sept sont nouvelles. Le bouclier a aussi son arbre. Les noms des sortilèges sont en anglais, comme tous ceux du mod.

### Les armes du jeu

| Arme | Style | Enchaînement | Attaque spéciale | Sortilège de l’arme |
| --- | --- | --- | --- | --- |
| Épée | équilibrée | taille, taille, estoc | fente en avant, qui pare pendant le geste | **Returning Edge** : une lame de lumière part, puis revient |
| Hache | brise les défenses | deux coups lourds, le second casse la garde | la hache se lance et revient | **Split Echo** : chaque coup se répète un instant plus tard |
| Lance | garde à distance | trois piques, de plus en plus longues | charge en ligne droite | **Far Point** : la pointe s’allonge et traverse tout sur 20 blocs |
| Masse | frappe d’en haut | coup, coup, choc au sol | bond, puis chute | **Heavy Sky** : les ennemis montent, puis tombent tous ensemble |
| Trident | lancer et rappeler | pique, pique, lancer court | rappel qui ramène la cible | **Drowned Anchor** : planté, il attire tout autour de lui |
| Arc | polyvalent | trois flèches, la dernière chargée d’élément | flèche au sol qui laisse une zone | **Echo Arrow** : la flèche se répète sur chaque ennemi marqué |
| Arbalète | préparer son coup | carreau, coup de crosse, recharge rapide | carreau qui se plante, puis éclate | **Buried Star** : un carreau enfoui explose quand on le décide |

### Les nouvelles armes et le bouclier

| Arme | Style | Enchaînement | Attaque spéciale | Sortilège de l’arme |
| --- | --- | --- | --- | --- |
| Épée à deux mains | lente et large | deux balayages, puis un coup vertical | garde haute : encaisser un coup, puis le rendre | **Falling Gate** : une lame géante tombe devant soi |
| Katana | rapide et précis | quatre coupes, la dernière dans le mouvement | rengainer, puis trancher en traversant | **Silent Draw** : la ligne est coupée, les dégâts arrivent une seconde après |
| Dague | très rapide, courte portée ; **[Tsukanix]** une dans chaque main si on veut | cinq piqûres ; plus fort dans le dos | passer derrière la cible | **Pinned Shadow** : l’ombre est clouée, son maître aussi |
| Hache à deux mains | dévastatrice | grands coups qui accélèrent | tournoiement que l’on maintient | **Quake Line** : une fissure court au sol et soulève les ennemis |
| Arc court | tirer en bougeant | flèches rapides, une de plus après une esquive | trois flèches en éventail | **Swallow Flight** : les flèches tournent et cherchent leur cible |
| Arc long | immobile et puissant | chaque tir réussi de suite porte plus fort | tir perçant, bandé à fond | **Star Road** : la flèche laisse un chemin qui accélère les alliés |
| Baguette magique | une main, tir instantané, un peu moins de portée que l’arc ; lance les sorts de tiers 1 et 2 | tirs presque sans attente, le cinquième chargé d’élément | rafale de trois traits qui suivent la cible | **Skipping Spark** : une étincelle rebondit d’ennemi en ennemi |
| Bouclier | tenir et repousser | en bloquant, clic d’attaque : coup, coup, poussée | charge, bouclier levé | **Full Return** : tout ce qu’il a encaissé repart en une seule onde |

### Les règles communes

- **Deux mains** : l’autre main reste vide, donc ni bouclier ni torche. L’épée et la hache à deux mains peuvent bloquer, mais moins bien : elles arrêtent la moitié des dégâts, là où le bouclier arrête tout [Proposé].
- **Matériaux** : les armes de mêlée se fabriquent dans les mêmes matériaux que les épées, avec leur propre recette. Au chapitre 2, on les retrempe dans la matière du monde.
- **Enchantements** : ceux du jeu marchent aussi sur les nouvelles armes, mais ils ne comptent plus dans les autres mondes : les runes prennent le relais.
- **Parade et esquive** : elles demandent aujourd’hui un bâton en main. Il faut les ouvrir à toutes les armes.
- **Sortilèges d’arme** : ils n’ont pas de bâton et ne s’infusent pas. Chacun aura sa ligne d’origine dans l’histoire, comme les autres sorts.
- **Aucun doublon** : chaque sortilège sera comparé aux 59 sorts avant d’être codé.
- **Baguette** : ses tirs de base ne coûtent pas de mana, donc on n’est jamais désarmé. Chaque tir fait moins mal qu’une flèche. Elle va avec un bouclier, mais ne tire pas pendant qu’on bloque.

**Le plus gros travail sera les animations.** Quatorze armes et un bouclier demandent des gestes différents, visibles à la première personne et par les autres joueurs. C’est pourquoi on finit d’abord l’épée et le katana, du premier coup au sortilège.

## Les métiers : un arbre pour les outils

**[Tsukanix]** : les outils ont aussi leur arbre, et répéter une action donne de l’expérience. **[Proposé]** : la liste et les compétences.

| Métier | Outil | Ce qui donne de l’expérience | Exemples de compétences |
| --- | --- | --- | --- |
| Mineur | pioche | casser de la pierre et des minerais | tout le filon d’un coup ; une onde qui fait briller les minerais proches |
| Bûcheron | hache | couper des arbres | l’arbre entier tombe ; il se replante seul |
| Terrassier | pelle | creuser la terre, le sable, la neige | creuser en 3 x 3 ; trouver des objets enfouis |
| Fermier | houe | récolter des plantes mûres | récolter et replanter d’un geste ; des repas qui rendent de la mana |
| Pêcheur | canne à pêche | attraper quelque chose | prises propres à chaque monde ; ramener un trésor |
| Forgeron | table et fourneau | fabriquer, fondre, graver | moins de matière perdue ; une place de rune en plus |

- Un bloc posé par un joueur ne donne rien quand on le casse, sinon on monterait sans bouger.
- La hache a deux arbres : combattre fait monter l’arme, couper du bois fait monter le métier.
- Les arbres donnent des techniques, pas des dégâts bruts. On les garde donc entiers d’un monde à l’autre.

## Le niveau global et la mana

**[Tsukanix]** : la mana monte avec le niveau global, qui est le total de tous les arbres. Chaque arbre propose aussi des options de mana, placées sur le côté. Elles ne bloquent jamais la progression.

Aujourd’hui, on commence à 60 de mana et les quatre premiers raids mènent à 100. Les sorts les plus chers demandent justement 100. Le nouveau calcul doit donc permettre d’atteindre 100 pendant l’histoire.

**[Proposé]** :

| Source | Mana |
| --- | --- |
| Départ | 60 |
| Niveaux globaux 1 à 40 | +1 par niveau, donc 100 au niveau 40 |
| Niveaux suivants | +1 tous les 4 niveaux |
| Option de mana dans un arbre | +3 chacune, deux par arbre |
| Plafond | 200, soit deux des sorts les plus chers |

- Les niveaux remplacent les +10 par raid. Un raid gagné donne beaucoup d’expérience à la place.
- Une option de mana compte toujours, même quand l’arme de cet arbre est rangée.
- Au Colisée, tout le monde garde 100 de mana, comme aujourd’hui.

### Le bâton n’a pas d’arbre

**[Tsukanix]** : le menu du bâton propose seulement les gemmes. Comme elles arrivent avec les autres mondes, cette page reste cachée dans la 1.0. Les deux petites améliorations actuelles du bâton, payées en éclats de serment, restent jusque-là [Proposé].

**[Tsukanix]** : la baguette peut lancer les sorts de tiers 1 et 2, et seuls les gros sorts, de tiers 3 et 4, exigent un bâton. Personne ne joue donc uniquement au bâton, et il ne compte pas dans le niveau global.

**[Proposé]** :

- Une baguette porte un seul sort, placé à la table d’infusion. Clic gauche pour les tirs de base, clic droit pour le sort.
- Ses tirs et ses sorts font monter l’arbre de la baguette. C’est donc l’arme naturelle d’un mage, qui sort son bâton pour les grands moments.
- Les bâtons de tiers 1 et 2 restent utilisables, car la quête commence par en fabriquer un.
- Un sort de tiers 3 ou 4 infusé dans une autre arme marche toujours avec G, comme Tsukanix l’a décidé. Seule la baguette le refuse.
