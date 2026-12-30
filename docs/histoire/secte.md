# Les Héritiers

[← L'histoire d'Arcanum](README.md)

**[Tsukanix]** Une secte veut contrôler tous les sorts et toutes les connaissances des sages. Elle a des avant-postes et des quartiers généraux dans le monde, comme les pillards. Ses coffres contiennent au hasard des sorts de tier 1 à 4, jamais ceux de l'histoire principale.

Tout le reste de cette page est **[Proposé]**. Ce qui est déjà dans le jeu est résumé plus bas, à « Dans le jeu ».

## Ce qu'ils croient

Les sages sont partis sans rien laisser. Alors leur héritage est à prendre, et il revient à celui qui ose.

Ils n'ont pas tort sur tout : Hautaccord cache bien des choses dans sa chambre forte. C'est ce qui les rend difficiles à détester.

## Ce qu'ils veulent

Mettre tous les grands rêves dans une seule personne, pour qu'elle répare le monde. Quelqu'un l'a déjà fait : Ysaure. Elle y a perdu son nom. Ils ne le savent pas.

**L'ironie que le joueur découvre** : à la fin, celui qui porte le plus de rêves à la fois, c'est lui.

## Qui ils sont

| Rang | Ce qu'il fait au combat | Ce qu'il était avant |
| --- | --- | --- |
| Ramasseur | arbalète, et il fuit avec un objet s'il le peut | un paysan dont le champ est devenu une ruine |
| Récitant | lance un sort de tier 1, lentement, en le lisant à voix haute | un copiste renvoyé |
| Porte-cage | protège les autres avec une cage de minerais ; la casser l'étourdit | un mineur |
| Notaire, chef d'un quartier général | un vrai mage, avec deux sorts de tier 2 | un élève de l'Accord |

**[Tsukanix]** Comme tout le monde, ils ont peu de mana et lancent lentement. Ils comptent sur le nombre.

## Où ils sont

- **Avant-poste** : un échafaudage de bois sombre serré autour d'une vieille pierre. En haut, une cage pleine de minerais volés, seule lumière du lieu. Un coffre de tier 1 à 3.
- **Quartier général** : un monument entier d'un des mondes, avec son chef. Un coffre de tier 2 à 4.
- Jamais d'objet de mémoire, jamais de fleur. On doit sentir qu'il manque quelque chose avant de savoir quoi.

Le style complet est au §8 de [`PROMPT-ARCHITECTURE.md`](../PROMPT-ARCHITECTURE.md).

## Le chef : Alaric Sansterre

Il est né dans une ruine, après sa chute. Ses parents cherchaient un trésor dans la tour d'une faction. Ils ne l'ont pas trouvé, et n'en sont pas sortis.

- *Ce qu'il dit en premier* : « Tu fais exactement mon travail. On te dit merci, c'est la seule différence. »
- *Au milieu du combat* : « Ils ont eu douze vies pour partager. Douze ! »
- *Quand il perd* : « Alors porte-les, toi. Et dis-moi, dans cent ans, si tu te souviens encore de mon nom. »

On ne le tue pas. Il lâche sa liste et s'en va. **Sa liste** contient les onze reliques, chacune cochée, sauf une. À la place de la dernière, il a écrit : « maman ».

## Un livre à trouver dans leurs coffres

> Règle un : on ne garde rien pour soi.
> Règle deux : on donne tout au Notaire.
> Règle trois : on ne demande pas ce que garde le Notaire.

## Dans le jeu

Seulement en mode aventure, et seulement dans un monde créé après cet ajout.

**Les gens.** Le sol rougit avant chaque coup. Frapper l'un d'eux prévient les autres.

| Rang | Vie | Attaque | Comment le battre |
| --- | --- | --- | --- |
| Ramasseur | 16 | un carreau, 4 dégâts ; de près, il prend jusqu'à 4 objets au fond du sac et s'enfuit | le rattraper : il rend tout. Il ne prend ni bâton, ni objet du mod, ni ce qu'on a dans la barre |
| Récitant | 14 | lit deux secondes, puis une boule de feu, 6 dégâts | un seul coup pendant la lecture, et il perd sa ligne |
| Porte-cage | 24 | un coup au sol, 6 dégâts ; les siens, à 7 blocs, ne prennent que 30 % des dégâts | casser la cage (14 dégâts) : il reste sonné 5 secondes |
| Notaire | 140 | Thunder Lance, 8 dégâts, puis Starfall, 9 dégâts ; trois étoiles après la moitié | il alterne toujours les deux |

![La garnison d'un avant-poste](../images/histoire/heritiers-avant-poste.jpg)

**Les sept avant-postes.** Leur place est tirée au sort dans chaque nouvelle partie, entre 600 et 2600 blocs de la ville. Trois dessins, tournés vers la ville : une tour de Murval, une tour ronde de Midi, un bout de nef de Blancveille. Six Héritiers dans chacun. Ils ne reviennent jamais.

**[Tsukanix, 28 décembre]** **Les autres, sans fin.** Plus loin que 2700 blocs de la ville, d'autres avant-postes apparaissent partout, comme ceux des pillards. **[Proposé]** Mêmes dessins, même garnison, même coffre, et un avant-poste vaincu le reste.

![La cathédrale occupée](../images/histoire/heritiers-quartier-general.jpg)

**Le quartier général.** Lui aussi change de place à chaque partie. Une cathédrale d'Ondelune, un clocher cassé, dix Héritiers dont Alaric Sansterre. Battu, il parle, s'en va, et chacun autour reçoit sa liste. Son coffre ne s'ouvre qu'après. La mer d'Ondelune y a laissé du corail blanchi, des éponges et une dernière cuvette vivante, contre le mur ouest.

**Les coffres.** Une fois par joueur, un sort au hasard, plutôt un qu'il ne connaît pas. Avant-poste : tier 1 (50 %), 2 (35 %), 3 (15 %). Quartier général : tier 2, 3, 4, mêmes chances. Jamais un des douze grands rêves. Le premier coffre donne aussi le livre des trois règles.

**Pour changer les noms** : clés `entity.arcanum.notaire.siege` (le chef), `npc.arcanum.anselme.heirs` (la secte) et `book.arcanum.heirs.*`, dans les fichiers de langue.

## Ce qui reste à décider par Tsukanix

- Le nom de la secte et celui du chef.
- Laisser le chef partir, ou finir le combat.
