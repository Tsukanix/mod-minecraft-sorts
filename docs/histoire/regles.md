# Les règles et les modes

[← L'histoire d'Arcanum](README.md)

**[Tsukanix]** : Tsukanix l'a demandé. **[Gardé]** : Claude l'a inventé, et Tsukanix a choisi de le garder.

## Le socle : ce qui ne change jamais

1. **[Tsukanix]** Plusieurs univers sont entrés en collision. Une énergie mystique, **la crue**, est entrée par la déchirure.
2. **[Tsukanix]** La crue donne vie à ce qu'on imagine : **idées, rêves, souvenirs et cauchemars**.
3. **[Tsukanix]** De **grands sages**, venus d'univers différents, ont appris à tenir leur imagination. C'est ainsi que les sorts sont nés.
4. **[Tsukanix]** Un sort se transmet par une **rune** ou un objet puissant, infusé du souvenir ou du trésor d'un mage. Un bâton porte une rune.
5. **[Tsukanix]** Les sorts communs (tiers 1 et 2) viennent du **peuple**, grâce à l'héritage des sages. Les sorts rares (tiers 3 et 4) viennent des sages, ou des factions qui ont voulu les égaler.
6. **[Gardé]** Les sages sont douze : Ysaure Venn et les onze autres, ceux qu'on affronte dans les raids. Ils ont fondé **Hautaccord**.
7. **[Gardé]** Ysaure a arrêté la seconde crue en portant les grands rêves de tous, et y a perdu la mémoire. Le Général des cendres est son corps, dans l'armure d'Aurel.
8. **[Gardé]** À la fin, elle retrouve son nom, pose son bâton et laisse les grands rêves au joueur.

**[Tsukanix]** Les grands rêves racontés dans le récit sont ceux d'avant le grand chantier. Seules exceptions : la baleine et l'arbre.

**[Tsukanix]** Plusieurs siècles séparent la seconde crue du présent. Les sorts de tier 3 et 4 hors de l'histoire principale se trouvent dans les ruines des factions effondrées et chez la secte. Ceux de l'histoire principale n'y sont jamais.

**[Tsukanix]** La campagne actuelle est le **chapitre 1**. Au chapitre 2, on part dans les autres mondes pour battre l'entité qui a provoqué la crue. Voir [`chapitre-2.md`](chapitre-2.md).

Pour changer un de ces points, il faut l'accord de Tsukanix.

## La règle des deux âges **[Tsukanix pour la règle, Gardé pour les noms]**

|  | L'Âge des sages | Le Réveil |
| --- | --- | --- |
| Sorts | ceux d'**avant** le grand chantier (30, liste fermée, version `0.2.0-pvp.5`) | ceux du grand chantier, et **tous les prochains** (liste ouverte) |
| Dans l'histoire | runes connues à Hautaccord depuis toujours | runes qui se sont **réveillées** depuis, sans que personne ne les ait jamais vues |
| Priorité | **ils passent en premier**, animation comprise : ils ont déjà toute leur personnalité | si un sort ressemble à un ancien, c'est lui qui change |
| Leur origine | on ne la change plus une fois validée | une ligne écrite avec le sort |

**Pourquoi ça marche.** L'âge dit quand le monde a *découvert* la rune, pas quand elle a été imaginée. Une rune du Réveil peut donc :

- **avoir dormi** depuis les sages, dans leurs trésors ou dans un lieu oublié ;
- avoir été créée par une faction effondrée, et attendre dans sa tour (c'est le cas des tiers 3 et 4) ;
- **venir de naître**, du rêve de quelqu'un d'aujourd'hui, car la crue écoute encore ;
- **venir d'un autre univers**, car les mondes se touchent toujours.

Il y a toujours une bonne raison pour qu'un sort de plus apparaisse, et le récit n'a pas à changer.

## Ajouter ou changer un sort

**Ajouter un sort, c'est une ligne dans [`origines.md`](origines.md), âge du Réveil :**

1. **Né de** : une idée, un rêve, un souvenir ou un cauchemar. Un seul.
2. **Origine** : qui l'a imaginé, en une phrase. Le peuple pour un tier 1 ou 2 (un métier, un lieu, quelqu'un d'ordinaire), une faction effondrée pour un tier 3 ou 4, avec sa ruine détruite selon le sort.
3. **Vérifier** qu'aucun autre sort n'a la même origine ni le même geste. Sinon, on change le nouveau.
4. **En jeu** : écrire l'origine dans la clé `spell.arcanum.<sort>.origin`, dans les trois langues.

### Du sort bêta au sort officiel

**[Tsukanix]** Quand un sort est ajouté officiellement au mod, on retire le terme « bêta ». On ajoute aussi les structures et l'histoire autour de lui, pour qu'il soit cohérent avec tout le mod.

**[Proposé]** Un nouveau sort est donc « bêta » tant qu'il manque un de ces points, et c'est Tsukanix qui le déclare officiel :

1. **Son histoire** : sa ligne d'origine, sans contradiction avec le récit, les mondes et le monde actuel.
2. **Son lieu** :
   - tier 1 ou 2 : le métier ou le quartier de Hautaccord d'où il vient ;
   - tier 3 ou 4 : la faction, la ville en ruine et la tour, dans le style de son monde, détruites selon le sort ;
   - sort de l'histoire principale : le sage et le raid qui le donnent.
3. **La façon de l'obtenir** : elle suit son lieu. Un sort de l'histoire principale n'est jamais dans une ruine ni chez la secte.
4. **Ses textes en jeu** : l'origine et la description, dans les trois langues.
5. **Le terme « bêta » retiré**, en dernier : dans le jeu, on enlève le sort de la liste `SpellTiers.BETA`.

### Quand un sort existant change

| Ce qui arrive | Ce qu'on écrit |
| --- | --- |
| Il descend au tier 1 ou 2 | le sage l'a rêvé, **le peuple a appris à le refaire** |
| Il monte au tier 3 ou 4 | le peuple l'a trouvé, **un sage est allé plus loin** |
| Il est absorbé par un autre | sa rune **s'est fondue** dans l'autre ; on retire sa ligne |
| Il est retiré | sa rune **s'est rendormie** ; on retire sa ligne |
| Un raid donne un autre sort ultime | on change le registre et le raid, **pas le récit** : chaque sage avait plusieurs trésors |

**À ne jamais écrire** dans un livre, un dialogue ou le récit :

- un nombre de sorts, de gestes ou de souvenirs (« les quatorze gestes ») : écrire « les grands rêves » ;
- un numéro de tier : écrire « les petits sorts » et « les grands rêves » ;
- le nom d'un sort dans la grande histoire, sauf Ember, Rime, Mana Bulwark et l'Arbre du monde (World Tree), qui y sont déjà ;
- « tous les sorts sont connus », ou toute phrase qui ferme la liste ;
- un nom, un visuel ou un son pris à une autre œuvre.

## L'histoire selon les modes

**[Tsukanix]** L'histoire change un peu selon le mode. **[Gardé]** pour le détail ci-dessous.

La règle : un mode choisit **qui est le joueur, quand cela se passe et ce qu'il apprend**. Il ne contredit jamais le socle.

| Mode | Ce que l'histoire raconte | Ce qui change | Ce qu'on n'y met pas |
| --- | --- | --- | --- |
| **Aventure** (survie) | l'histoire complète, dans l'ordre : premier bâton, Hautaccord, les gardiens, Ysaure | rien : c'est la version de référence |  |
| **Raid** | le **souvenir** d'un gardien, gardé par la pierre-mémoire. On peut le revivre autant qu'on veut | les difficultés héroïque et mythique sont des souvenirs plus anciens, donc plus forts. Vagues, défense et course sont d'autres moments du même souvenir | la mort définitive d'un gardien |
| **PVP** | les **joutes de Hautaccord**, où les mages règlent leurs querelles sans abîmer le monde | la pierre-mémoire répare l'arène et relève les vaincus. Elle se souvient de toutes les runes, donc tous les sorts sont permis | les gardiens et la fin de l'histoire |
| **Salle d'entraînement** | la cour d'école de Hautaccord, et ses mannequins | aucun enjeu |  |
| **Royaume médiéval** | le monde d'aujourd'hui, autour de Hautaccord, après la seconde crue | on y voit les traces de l'histoire : ruines, sanctuaires, arènes |  |
| **Aventure coupée** (`/arcanum adventure off`), créatif | un **rêve éveillé** : tout est possible tout de suite | aucun ordre, aucune récompense d'histoire |  |

Un nouveau mode ajoute une ligne à ce tableau.
