# Les minerais des mondes et la table d'infusion

[← L'histoire d'Arcanum](README.md)

Chaque monde a laissé son minerai. Ces minerais servent à fabriquer des choses d'Arcanum, et surtout à mettre un sort dans n'importe quel objet.

**[Tsukanix]** : Tsukanix l'a demandé. **[Proposé]** : Claude l'a inventé pour compléter, Tsukanix peut le changer. Les minerais, la table, le Bassin et les bibliothèques sont dans le jeu depuis la version `0.3.0-histoire.1`. « Les autres usages des minerais » ne sont pas codés.

## Ce que Tsukanix a demandé

- **[Tsukanix]** On peut mettre un sort dans n'importe quel objet, avec une table qui ressemble à la table d'enchantement.
- **[Tsukanix]** Il existe un minerai par monde. Il peut déjà exister dans Minecraft ou être nouveau.
- **[Tsukanix]** Ces minerais servent aux fabrications et aux autres manipulations d'Arcanum.

## D'où viennent ces minerais [Proposé]

Quand les mondes se sont cassés, leurs morceaux sont restés plantés les uns dans les autres. Là où deux mondes se touchent, la crue a coulé dans la roche. Elle y a trouvé les souvenirs de ceux qui vivaient là, et elle a durci autour. Un minerai, c'est donc **la mémoire d'un monde devenue pierre**.

Cela suit la règle de base : un sort se transmet par une rune ou un objet infusé d'un souvenir. Le minerai est le souvenir, et la table fait l'infusion.

## Les douze minerais [Tsukanix pour les noms et les effets]

Onze sont nouveaux. Le douzième est l'améthyste du jeu. On trouve chaque minerai surtout près du lieu de raid de son monde, et un peu dans les terrains qui lui ressemblent.

| Monde | Minerai | À quoi il ressemble | Où on le trouve | Ce qu'il ajoute au sort |
| --- | --- | --- | --- | --- |
| Liesse | Ambre de fête | doré, avec des étincelles rouges | plaines et savanes | vaincre une cible avec ce sort rend un peu de mana |
| Murval | Veilleuse | gris, dur, une ligne claire au milieu | hautes montagnes | un petit bouclier juste après le lancement |
| Braséane | Cœur de forge | noir, fendu de rouge, encore chaud | en profondeur, près de la lave | la cible brûle un moment |
| Haute-Sève | Sève-pierre | vert, translucide, une feuille prise dedans | sous les grandes forêts | rend un peu de vie au lanceur |
| Ondelune | Perle de marée | bleu-vert, elle luit la nuit | fonds de mer et rivières | la cible est mouillée et ralentie |
| Hautes-Brises | Pierre-plume | blanc bleuté, si léger qu'il flotte | sommets et falaises | le sort porte plus loin |
| Blancveille | Larme de veille | bleu pâle, une lueur au centre | neige et glace | la cible est refroidie |
| Midi | Verre de Midi | jaune clair, il garde la lumière | déserts | la cible reste visible à travers les murs |
| Colossie | Os de géant | ivoire, en très gros blocs rares | collines venteuses | la zone du sort est un peu plus grande |
| Marge | Encre dure | noir brillant, des lettres au fond | sous les bois sombres, près des cryptes | le sort coûte moins de mana |
| Cendreval | Fer de cendre | gris sombre, taché de rouille | sous les plaines, avec le fer | plus de dégâts contre les gardiens et la secte |
| Le monde sans nom | Améthyste | celle de Minecraft | géodes, comme aujourd'hui | rien : elle a tout oublié |

**Pourquoi l'améthyste ?** Le mod s'en sert déjà pour les tables de rechargement et les sanctuaires. Ysaure a tout oublié, et la pierre de son monde aussi. Elle est vide, donc elle accepte n'importe quel sort sans rien y ajouter. C'est le minerai du débutant.

## La table d'infusion [Proposé]

Elle ressemble à une table d'enchantement, avec une rune qui tourne au-dessus à la place du livre. Elle a trois places :

1. **L'objet** : épée, pioche, bouclier, lanterne, pain, n'importe quoi, un seul à la fois.
2. **La source** du sort : un sort appris dans le Bassin des souvenirs, un bâton ou un objet déjà infusé. Le sort passe dans le nouvel objet.
3. **Le minerai**, qui donne son effet au sort. La quantité et les niveaux d'expérience augmentent avec le tier.

| Tier du sort | Minerai demandé |
| --- | --- |
| 1 et 2 | n'importe lequel, améthyste comprise |
| 3 et 4 | celui du monde d'où vient le sort |

Un exemple : Rift vient de Marge, donc il faut de l'Encre dure. Pour un sort de ruine, le monde est celui de sa ruine. Pour un sort de l'histoire principale, c'est celui de son sage. Pour avoir le minerai, il faut donc aller voir ce monde.

### Les règles de l'objet infusé

- Un objet porte un seul sort. L'infuser de nouveau remplace l'ancien, qui suit les mêmes règles que si l'objet était détruit.
- L'objet garde son usage normal : l'épée frappe, la pioche creuse, le pain se mange.
- Le sort se lance avec **une touche à part**, pour ne pas gêner le clic droit de l'objet.
- Les lancements, la recharge et la mana sont ceux du bâton. L'objet se recharge à la même table que lui.
- Si l'objet est détruit, le sort n'est pas oublié : il reste dans le Bassin des souvenirs, et on peut l'infuser de nouveau.
- Au Colisée, les objets infusés sont désactivés, comme les reliques.

### Les lanternes

- **[Tsukanix]** Une lanterne ordinaire peut être portée, et elle éclaire autour du joueur.
- **[Tsukanix]** N'importe quel sort peut être infusé dans une lanterne. Elle donne alors une lumière selon l'élément du sort, et un bienfait.
- **[Proposé]** On la tient en main ou on l'accroche à la ceinture. Les bienfaits et les couleurs sont dans le [guide](../guide/14-armes-metiers-et-carte.md#les-lanternes).
- **[Proposé]** Une lanterne infusée ne se pose pas, pour ne pas perdre son sort.

### Passer un sort d'un objet à un autre

- **[Tsukanix]** Le bâton est consommé par l'infusion.
- **[Tsukanix]** L'objet créé peut servir à son tour à infuser un nouvel objet.
- **[Proposé]** Dans ce cas, l'ancien objet perd son sort mais n'est pas détruit : l'épée redevient une épée normale.
- **[Proposé]** Il faut un nouveau minerai à chaque passage, et c'est lui qui choisit le nouvel effet.

### Une flèche et un bâton

- **[Tsukanix]** À une table déjà créée, une flèche se combine à un bâton. Le bâton est détruit, et la flèche prend son élément. Elle devient infinie.
- **[Proposé]** C'est la table d'infusion. Le bâton est tout le prix : ni minerai, ni niveaux, ni bibliothèques. Son sort reste appris, comme après une infusion.
- **[Proposé]** Chaque élément a son effet : le feu enflamme, le givre ralentit, le vent repousse, l'orage saute sur le voisin, l'eau mouille, la vie soigne le tireur, l'étoile révèle, le vide attire, l'acier blesse plus, la force soulève.

## Les bibliothèques enchantées

**[Tsukanix]** La table s'améliore avec des bibliothèques enchantées, qui permettent d'infuser des sorts plus puissants. On peut aussi infuser les sorts de l'histoire principale.

**[Tsukanix]** Chaque bibliothèque enchantée se fabrique avec des matériaux et des objets liés à un monde différent, et aux raids.

**[Proposé]** Il y en a donc douze, une par monde, toutes différentes. On les pose autour de la table, et la même ne compte qu'une fois. Chacune demande une bibliothèque normale, le minerai du monde, deux matériaux de son architecture et la relique de son gardien. **La relique n'est pas consommée** : elle prouve que le raid est gagné, et on la garde.

| Bibliothèque de [Proposé] | Minerai | Matériaux | Relique du raid |
| --- | --- | --- | --- |
| Liesse | Ambre de fête | grès, bannière | Ruban de Garance |
| Murval | Veilleuse | briques de pierre, chêne noir | Clou de voûte |
| Braséane | Cœur de forge | pierre noire polie, cuivre | Pince d'Ildric |
| Haute-Sève | Sève-pierre | mousse, fleurs | Graine patiente |
| Ondelune | Perle de marée | prismarine, vitrail bleu | Bouche d'argent |
| Hautes-Brises | Pierre-plume | bouleau, laine blanche | Plume d'ancre |
| Blancveille | Larme de veille | glace bleue, lanterne des âmes | Clé de fosse |
| Midi | Verre de Midi | terre cuite, or | Paupière d'or |
| Colossie | Os de géant | pierre taillée, chaînes | Maillon rompu |
| Marge | Encre dure | livres, bougies | Page arrachée |
| Cendreval | Fer de cendre | tuf, fer | Casque fendu |
| Le monde sans nom | Améthyste | quartz blanc | aucune : le livre « L'Accord », trouvé à Hautaccord |

Celle du monde sans nom se fabrique donc avant le premier raid.

| Bibliothèques différentes [Proposé] | Ce que la table permet |
| --- | --- |
| aucune | tier 1 |
| 1 | tier 2 |
| 5 | tier 3 |
| 8 | tier 4 |

Pour un sort de l'histoire principale, il faut aussi la bibliothèque du monde de son sage.

## Le Bassin des souvenirs

**[Tsukanix]** Le Bassin se fabrique tôt dans l'histoire, comme la table d'enchantement. Les sorts y sont en quelque sorte **appris**, selon les raids faits et les sorts découverts.

### Apprendre un sort

- **[Proposé]** Vaincre un gardien grave son sort dans le Bassin.
- **[Proposé]** Un bâton trouvé dans une ruine, un sanctuaire ou chez la secte se pose dans le Bassin. Il est consommé, et son sort est appris pour toujours. Un bâton posé directement dans la table d'infusion apprend aussi son sort.
- **[Proposé]** Chaque joueur a sa propre mémoire. Deux joueurs devant le même Bassin n'y voient pas les mêmes sorts.
- **[Proposé]** Les sorts pas encore appris y apparaissent comme des formes floues, avec un indice : le monde où les chercher.
- **[Proposé]** Il se fabrique avec un chaudron, quatre blocs d'améthyste et un diamant. Un Bassin public attend aussi dans la Tour de l'Accord.

### Se servir d'un sort appris

- **[Proposé]** Posé près de la table d'infusion, le Bassin lui prête les sorts appris. Il faut payer le minerai à chaque infusion.
- **[Proposé]** Tiers 1 et 2 : on peut infuser autant d'objets qu'on veut.
- **[Tsukanix]** Tiers 3 et 4 : un seul objet à la fois par sort et par joueur, grâce au numéro unique.

### Le bâton des souvenirs

- **[Tsukanix]** À la fin de l'aventure, un bâton permet d'utiliser tout ce que contient le Bassin du joueur. Il a la recette de l'ancien bâton d'arcaniste, qui n'existe plus qu'en créatif.
- **[Proposé]** Il s'appelle **le bâton des souvenirs**. Il ne garde rien lui-même : dans d'autres mains, il suit la mémoire de l'autre joueur.
- **[Proposé]** Un grand souvenir déjà placé dans un objet reste utilisable avec ce bâton.

### Quand un objet est détruit

- **[Tsukanix]** Chaque objet qui porte un sort de tier 3 ou 4 a un numéro unique.
- **[Tsukanix]** Quand le jeu détecte que l'objet est détruit, le sort retourne dans un bassin de souvenirs. Il peut alors resservir dans la table d'infusion.
- **[Tsukanix]** Ce retour des souvenirs peut être ajouté après le reste.

**[Proposé]** Le nom et le fonctionnement :

- Il s'appelle **le Bassin des souvenirs**.
- C'est une vasque d'améthyste remplie d'une eau claire. La pierre d'Ysaure est vide, donc un souvenir peut y dormir sans se mélanger aux autres.
- Le souvenir revient au joueur qui a infusé l'objet. S'il n'a pas encore de Bassin, le souvenir l'attend : rien n'est perdu.
- L'effet du minerai, lui, est perdu avec l'objet. Il faut donc un nouveau minerai, et une recharge.
- Le jeu doit voir un objet qui s'use, est mangé, brûle, explose, tombe dans le vide ou disparaît au sol. S'il manque un cas, le joueur peut **rappeler** le souvenir depuis le Bassin.
- Rappeler un souvenir éteint l'ancien objet, même s'il est encore dans un coffre ou chez un autre joueur. Grâce au numéro unique, un joueur n'a donc jamais deux fois le même sort de tier 3 ou 4 en service.

**[Proposé]** Dans l'histoire, un grand souvenir ne meurt pas avec l'objet qui le porte. C'est ce que les factions n'ont jamais compris : elles ont perdu leurs villes, mais leurs sorts y sont encore.

## Les autres usages des minerais [Proposé]

- **Recharger** : le minerai du bon monde remplace les ingrédients les plus chers pour un bâton de tier 3 ou 4.
- **Renforcer une armure de mage** : une pièce sertie reçoit une petite protection liée au monde, par exemple contre le feu pour Braséane.
- **Régler la boussole des gardiens** : avec un minerai, elle montre une ruine de ce monde.
- **Fondre deux minerais** ensemble, pour donner deux effets plus faibles au lieu d'un seul.
- **Bâtir** : chaque minerai donne des blocs dans le style de son monde, les mêmes que dans son quartier de Hautaccord.

## Le lien avec l'histoire [Proposé]

- **À Hautaccord**, chaque quartier achète et travaille son propre minerai. La table d'infusion se découvre dans la Tour de l'Accord.
- **Les factions effondrées** infusaient sans mesure, sans jamais donner de souvenir en échange. C'est une des causes de leur chute, et leurs ruines gardent encore de gros filons.
- **La secte** creuse les mêmes filons. Ses avant-postes sont donc souvent posés près d'un minerai.
- **Un monde ajouté plus tard** arrive avec son peuple, son architecture, ses sorts et son minerai.

**[Tsukanix]** Hautaccord ne peut pas être détruite : les minerais et les blocs importants qui décorent la ville ne se récoltent pas. Il faut aller les chercher dans le monde.
