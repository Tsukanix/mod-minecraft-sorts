# L'univers d'Arcanum : les règles de l'histoire

> **Première ébauche, gardée pour mémoire.** La version de référence est dans [`histoire/`](histoire/README.md).

> **TL;DR (EN)**: Canon rules for the mod's lore, for both teams. The full tale is in [`RECIT.md`](RECIT.md). Section 1 is fixed.
> A new spell never changes the tale: it adds **one line** to the register (section 5). Spells that existed before the "grand chantier"
> belong to the *Age of the Sages* and take priority; every later spell belongs to the *Awakening*, which never ends.
> Each game mode may tell the story differently (section 4), but never contradicts section 1.

Demandé par Tsukanix le 24 décembre 2026. **[Tsukanix]** : il l'a demandé. **[Proposé]** : une façon de le faire, qu'il peut encore changer.

## 1. Le socle : ce qui ne change jamais

1. **[Tsukanix]** Plusieurs univers sont entrés en collision. Une énergie mystique, **la crue**, est entrée par la déchirure.
2. **[Tsukanix]** La crue donne vie à ce qu'on imagine : **idées, rêves, souvenirs et cauchemars**.
3. **[Tsukanix]** De **grands sages**, venus d'univers différents, ont appris à tenir leur imagination. C'est ainsi que les sorts sont nés.
4. **[Tsukanix]** Un sort se transmet par une **rune** ou un objet puissant, infusé du souvenir ou du trésor d'un mage. Un bâton porte une rune.
5. **[Tsukanix]** Les sorts communs (tiers 1 et 2) viennent du **peuple**, grâce à l'héritage des sages. Les sorts rares (tiers 3 et 4) viennent des sages.
6. **[Proposé]** Les sages sont douze : Ysaure Venn et les onze autres, ceux qu'on affronte dans les raids. Ils ont fondé **Hautaccord**.
7. **[Proposé]** Ysaure a arrêté la seconde crue en portant les grands rêves de tous, et y a perdu la mémoire. Le Général des cendres est son corps, dans l'armure d'Aurel.
8. **[Proposé]** À la fin, elle retrouve son nom, pose son bâton et laisse les grands rêves au joueur.

Pour changer un de ces points, il faut l'accord de Tsukanix.

## 2. La règle des deux âges **[Tsukanix pour la règle, Proposé pour les noms]**

| | L'Âge des sages | Le Réveil |
|---|---|---|
| Sorts | ceux d'**avant** le grand chantier (30, liste fermée, version `0.2.0-pvp.5`) | ceux du grand chantier, et **tous les prochains** (liste ouverte) |
| Dans l'histoire | runes connues à Hautaccord depuis toujours | runes qui se sont **réveillées** depuis, sans que personne ne les ait jamais vues |
| Priorité | **ils passent en premier**, animation comprise : ils ont déjà toute leur personnalité | si un sort ressemble à un ancien, c'est lui qui change |
| Leur origine | on ne la change plus une fois validée | une ligne écrite avec le sort |

**Pourquoi ça marche.** L'âge dit quand le monde a *découvert* la rune, pas quand elle a été imaginée. Une rune du Réveil peut donc :

- **avoir dormi** depuis les sages, dans leurs trésors ou dans un lieu oublié ;
- **venir de naître**, du rêve de quelqu'un d'aujourd'hui, car la crue écoute encore ;
- **venir d'un autre univers**, car les mondes se touchent toujours.

Il y a toujours une bonne raison pour qu'un sort de plus apparaisse, et le récit n'a pas à changer.

## 3. Ajouter ou changer un sort

**Ajouter un sort, c'est une ligne dans le registre (section 5), âge du Réveil :**

1. **Né de** : une idée, un rêve, un souvenir ou un cauchemar. Un seul.
2. **Origine** : qui l'a imaginé, en une phrase. Le peuple pour un tier 1 ou 2 (un métier, un lieu, quelqu'un d'ordinaire), un sage pour un tier 3 ou 4.
3. **Vérifier** qu'aucun autre sort n'a la même origine ni le même geste. Sinon, on change le nouveau.
4. **En jeu** : écrire l'origine dans la clé `spell.arcanum.<sort>.origin`, dans les trois langues.

**Quand un sort existant change :**

| Ce qui arrive | Ce qu'on écrit |
|---|---|
| Il descend au tier 1 ou 2 | le sage l'a rêvé, **le peuple a appris à le refaire** |
| Il monte au tier 3 ou 4 | le peuple l'a trouvé, **un sage est allé plus loin** |
| Il est absorbé par un autre | sa rune **s'est fondue** dans l'autre ; on retire sa ligne |
| Il est retiré | sa rune **s'est rendormie** ; on retire sa ligne |
| Un raid donne un autre sort ultime | on change le registre et le raid, **pas le récit** : chaque sage avait plusieurs trésors |

**À ne jamais écrire** dans un livre, un dialogue ou le récit :

- un nombre de sorts, de gestes ou de souvenirs (« les quatorze gestes ») : écrire « les grands rêves » ;
- un numéro de tier : écrire « les petits sorts » et « les grands rêves » ;
- le nom d'un sort dans la grande histoire, sauf Ember, Rime et Mana Bulwark, qui y sont déjà ;
- « tous les sorts sont connus », ou toute phrase qui ferme la liste ;
- un nom, un visuel ou un son pris à une autre œuvre.

## 4. L'histoire selon les modes

**[Tsukanix]** L'histoire change un peu selon le mode. **[Proposé]** pour le détail ci-dessous.

La règle : un mode choisit **qui est le joueur, quand cela se passe et ce qu'il apprend**. Il ne contredit jamais le socle.

| Mode | Ce que l'histoire raconte | Ce qui change | Ce qu'on n'y met pas |
|---|---|---|---|
| **Aventure** (survie) | l'histoire complète, dans l'ordre : premier bâton, Hautaccord, les gardiens, Ysaure | rien : c'est la version de référence | |
| **Raid** | le **souvenir** d'un gardien, gardé par la pierre-mémoire. On peut le revivre autant qu'on veut | les difficultés héroïque et mythique sont des souvenirs plus anciens, donc plus forts. Vagues, défense et course sont d'autres moments du même souvenir | la mort définitive d'un gardien |
| **PVP** | les **joutes de Hautaccord**, où les mages règlent leurs querelles sans abîmer le monde | la pierre-mémoire répare l'arène et relève les vaincus. Elle se souvient de toutes les runes, donc tous les sorts sont permis | les gardiens et la fin de l'histoire |
| **Salle d'entraînement** | la cour d'école de Hautaccord, et ses mannequins | aucun enjeu | |
| **Royaume médiéval** | le monde d'aujourd'hui, autour de Hautaccord, après la seconde crue | on y voit les traces de l'histoire : ruines, sanctuaires, arènes | |
| **Aventure coupée** (`/arcanum adventure off`), créatif | un **rêve éveillé** : tout est possible tout de suite | aucun ordre, aucune récompense d'histoire | |

Un nouveau mode ajoute une ligne à ce tableau.

## 5. Le registre des sorts **[Proposé]**

Une ligne par sort. Le tier n'y est pas : il est dans `SpellTiers.java`, et le sort ultime de chaque raid est dans [`HISTOIRE.md`](HISTOIRE.md#4-les-grands-rêves--qui-donne-quoi).

### L'Âge des sages (avant le grand chantier, liste fermée)

| Sort | Identifiant | Né de | Origine |
|---|---|---|---|
| Ember | `ember` | souvenir | Le peuple : un boulanger, à force d'allumer son four |
| Rime | `rime` | souvenir | Le peuple : des pêcheurs du nord, qui gelaient l'eau pour marcher dessus |
| Gust | `gust` | rêve | Le peuple : un enfant qui voulait que le vent l'écoute |
| Bloom | `bloom` | souvenir | Le peuple : des paysans, le premier printemps après la première crue |
| Scarlet Shot | `scarlet_shot` | idée | Le peuple : une chasseuse pressée, qui ne ratait jamais deux fois |
| Apogee | `apogee` | rêve | Le peuple : un acrobate qui voulait toucher le soleil, et y est presque arrivé |
| Plunge | `plunge` | souvenir | Le peuple : des bergers des falaises, qui sautaient pour descendre plus vite |
| Mana Bulwark | `mana_bulwark` | cauchemar | Le peuple : une mère qui avait eu très peur |
| Starfall | `starfall` | souvenir | Le peuple : un village qui a vu tomber une étoile et l'a rappelée |
| Thunder Lance | `thunder_lance` | idée | Le peuple : des guetteurs de clocher, lassés de recevoir la foudre sans la rendre |
| Watchers | `watchers` | cauchemar | Le peuple : des enfants punis, sûrs qu'on les regardait |
| Amass | `amass` | idée | Le peuple : des carriers, qui trouvaient la montagne trop loin du chantier |
| Abyss Orb | `abyss_orb` | cauchemar | Le peuple : un puisatier qui a creusé trop bas |
| Aegis | `ward` | souvenir | Le peuple : tout un quartier serré sous le même toit, une nuit de crue |
| Blade Dome | `blade_dome` | cauchemar | Garance Rohl : une arène où toutes les armes la visaient, elle |
| Rift | `rift` | souvenir | Ephraïm Quill : le trait de plume qui a séparé deux mondes |
| Stasis | `stasis` | rêve | Hector Lys : garder une minute de plus ceux qui s'en vont |
| Cyclone | `cyclone` | souvenir | Sébille Morn : la première tempête qu'elle n'a pas su calmer |
| Void Maw | `void_maw` | cauchemar | Brume Oster : le vide sous le pont |
| La piss à Mick | `golden_stream` | idée | Le peuple : un certain Mick, qu'aucun sage n'a jamais reconnu avoir formé |
| Thunder Dragon | `thunder_dragon` | rêve | Corvin Hale : une monture assez rapide pour semer l'orage |
| Star Sigils | `star_sigils` | souvenir | Corvin Hale : les constellations de tous ses voyages |
| Sunpiercer | `sunpiercer` | idée | Nadir Sol : voir le danger de si loin qu'il n'arrive jamais |
| Singularity | `singularity` | souvenir | Ysaure Venn : le vide laissé par tous les autres |
| Stolen Sun | `stolen_sun` | cauchemar | Nadir Sol : le soleil qu'il avait trop regardé |
| Stolen Moon | `stolen_moon` | souvenir | Hector Lys : la lune de son premier deuil |
| Annihilation | `annihilation` | cauchemar | Ephraïm Quill : la faute qu'il voudrait effacer, et tout le reste avec |
| Spectral Colossus | `spectral_colossus` | rêve | Brume Oster : être grande, une fois |
| Titan Drill | `titan_drill` | idée | Ildric Vane : percer le monde d'un seul trait droit |
| Cosmic Goal | `cosmic_goal` | rêve | Garance Rohl : une fête que tous les mondes entendraient |

### Le Réveil (grand chantier et après, liste ouverte)

| Sort | Identifiant | Né de | Origine |
|---|---|---|---|
| Runic Grapple | `runic_grapple` | idée | Le peuple : des couvreurs de Hautaccord, fatigués des échelles |
| Steel Fan | `steel_fan` | souvenir | Le peuple : une danseuse de foire et ses sept lames |
| Water Lash | `water_lash` | souvenir | Le peuple : des bateliers, qui ramenaient d'un coup de corde |
| Wind Crescent | `wind_crescent` | idée | Le peuple : un faucheur qui n'aimait pas marcher pour ramasser sa faux |
| Snare Rune | `snare_rune` | idée | Le peuple : une braconnière que personne n'a jamais prise |
| Afterimage | `afterimage` | rêve | Le peuple : une coursière toujours en retard |
| Mirror Palm | `mirror_palm` | cauchemar | Le peuple : un verrier poursuivi par son propre reflet |
| Thread of Life | `life_thread` | souvenir | Le peuple : deux sœurs qui se tenaient la main dans le noir |
| Rune Mill | `rune_mill` | idée | Le peuple : une meunière qui a gravé ses ailes pour chasser les corbeaux |
| Frost Mines | `frost_mines` | souvenir | Le peuple : des trappeurs, et un lac qui ne pardonnait pas |
| Ink Doubles | `ink_doubles` | rêve | Le peuple : un copiste qui voulait finir plus tôt |
| Clear Rain | `clear_rain` | rêve | Le peuple : une vallée sèche, qui a rêvé la même nuit |
| Twin Gates | `twin_gates` | rêve | Le peuple : deux amoureux, chacun d'un côté de la montagne |
| Raised Rampart | `raised_rampart` | souvenir | Odon Brack : le premier mur qui a tenu ; les maçons l'ont appris de lui |
| Chains of Silence | `silence_chains` | cauchemar | Brume Oster : le jour où on l'a enchaînée ; les geôliers du pont, honteux, ont appris à le refaire |
| Falcon Shell | `falcon_shell` | rêve | Ildric Vane : une pièce parfaite, au point de s'envoler |
| Copper Swarm | `copper_swarm` | idée | Ildric Vane : des apprentis qui ne se fatiguent jamais ; les chaudronniers les ont refaits en plus petit |
| Slow Hour | `slow_hour` | rêve | Nadir Sol : que demain prenne son temps |
| Wind Road | `wind_road` | souvenir | Corvin Hale : le chemin du retour ; les messagers ont appris à le tracer |
| Oath Bell | `oath_bell` | souvenir | Odon Brack : la cloche qu'on sonnait quand la porte tenait ; les veilleurs de Hautaccord la sonnent encore |
| Tidal Bore | `tidal_bore` | souvenir | Sébille Morn : l'eau entrant dans la nef |
| Heartwood Grove | `heartwood_grove` | rêve | Liriane Aube : un arbre qui soigne pendant qu'elle dort ; les herboristes en ont gardé des boutures |
| Zenith Column | `zenith_column` | souvenir | Liriane Aube : la lumière d'un autre monde, qu'elle n'a vue qu'une fois, et que son arbre cherche encore |
| Sealed Court | `sealed_court` | cauchemar | Ephraïm Quill : le procès qu'il se fait chaque nuit |
| Sky Whale | `sky_whale` | rêve | Corvin Hale : une amie grande comme une île |
| Stone Cohort | `stone_cohort` | idée | Odon Brack : une armée qui ne dort jamais |
| Tempest Organ | `tempest_organ` | souvenir | Sébille Morn : la chanson de sa mère, jouée par la foudre |
| First Dawn | `first_dawn` | rêve | Liriane Aube : le matin d'après la maladie ; ceux qu'elle a guéris se le sont appris entre eux |

## 6. Ce qui est déjà dans le jeu

Depuis la refonte des sorts (24 décembre 2026) :

- **chaque sort a sa phrase d'origine** (clé `spell.arcanum.<sort>.origin`, dans les trois langues). Elle s'affiche sous la description du bâton et dans le choix du bâton vierge. Une ligne changée dans le registre se change aussi là ;
- les livres 2, 6, 8, 11 et 12, Anselme, Ysaure et le premier souvenir du Général parlent de douze sages et des « grands rêves », sans nombre ;
- Horizon Cut s'est fondu dans Rift, et Storm Regalia dans Thunder Dragon : leurs lignes sont parties du registre.

Un bâton est toujours décrit comme une serrure (livre 1) : l'image reste vraie, quelqu'un dort derrière.

Pour l'origine du monde et des sorts, ce document passe avant `HISTOIRE.md`. Pour les boss, les raids et la progression, `HISTOIRE.md` reste la référence.
