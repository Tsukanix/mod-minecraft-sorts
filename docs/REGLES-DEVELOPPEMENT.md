# Les règles de développement d'Arcanum

> **TL;DR (EN)**: the rules every developer (human or Claude) follows, drawn from the lore and the roadmap. Tsukanix decides; a plan is not a permission to code; one roadmap step at a time; never contradict the lore core; the server decides everything. Fill in the checklist (§9) in every pull request.

Ces règles viennent de [l'histoire](histoire/README.md) et du [plan du futur](futur/README.md). Elles valent pour toute personne et toute session Claude. Chaque règle a un numéro, pour pouvoir la citer dans une pull request.

- **[Tsukanix]** : Tsukanix l'a décidé. On ne la change pas sans son accord.
- **[Proposé]** : Claude l'a proposé. On la suit en attendant, et Tsukanix peut la changer.
- **[Dépôt]** : la règle existait déjà dans un autre document, qui reste la référence.

**Quand deux règles se contredisent** : la dernière parole de Tsukanix gagne, puis une règle [Tsukanix], puis une règle [Dépôt], puis une règle [Proposé]. Dans le doute, on demande avant de coder.

## 1. Avant de commencer

| N° | Règle | Origine |
| --- | --- | --- |
| A1 | Le plan n'est pas une permission. Une nouveauté du plan ne se code qu'après un oui de Tsukanix | [Tsukanix] |
| A2 | Fusionner, publier une version ou installer le mod demande aussi son oui | [Tsukanix] |
| A3 | Une idée marquée [Proposé] se confirme avant de devenir du code difficile à défaire : un nom, un personnage, une règle de monde | [Proposé] |
| A4 | Lire [`COORDINATION.md`](../COORDINATION.md), les issues et les pull requests ouvertes, puis réclamer sa tâche. Une branche par tâche | [Dépôt] |
| A5 | Ne pas modifier les fichiers réservés à l'équipe J sans accord : `arena/`, la partie Colisée de `ArcanumCommands`, `SpellContext.damage`, `LivingEntityMixin` | [Dépôt] |
| A6 | Une nouvelle idée s'écrit d'abord dans la documentation (`docs/histoire/` ou `docs/futur/`), puis dans le code | [Proposé] |

## 2. Respecter l'histoire

La référence est [`histoire/regles.md`](histoire/regles.md). En bref :

| N° | Règle | Origine |
| --- | --- | --- |
| H1 | Ne jamais contredire le **socle** : la collision des univers, la crue, les sages, les runes, le sacrifice d'Ysaure | [Tsukanix] |
| H2 | L'histoire suit toujours la dernière version du mod. Si un sort, un raid ou un lieu change, son texte change dans la même pull request | [Tsukanix] |
| H3 | Les 30 sorts d'avant le grand chantier passent en premier, animation comprise. Si un nouveau leur ressemble, c'est le nouveau qui change | [Tsukanix] |
| H4 | Tiers 1 et 2 : ils viennent du peuple et sont communs. Tiers 3 et 4 : ils viennent des sages ou des factions, et sont rares | [Tsukanix] |
| H5 | Un sort de l'histoire principale se gagne auprès de son gardien. Il n'est jamais dans une ruine ni chez la secte | [Tsukanix] |
| H6 | Un nouveau sort est « bêta » jusqu'à ce que son histoire et ses structures soient dans le mod. Tsukanix le déclare officiel | [Tsukanix] |
| H7 | Chaque sort a une ligne d'origine unique dans [`origines.md`](histoire/origines.md). Les sortilèges d'arme aussi | [Tsukanix] pour les sorts, [Proposé] pour les armes |
| H8 | Dans un livre, un dialogue ou le récit : aucun nombre de sorts, aucun numéro de tier, aucune phrase qui ferme la liste. Écrire « les petits sorts » et « les grands rêves » | [Dépôt] |
| H9 | Hautaccord est la même ville dans chaque partie, et on ne peut pas la détruire | [Tsukanix] |
| H10 | Un mode de jeu change qui est le joueur et ce qu'il apprend, jamais le socle | [Tsukanix] |
| H11 | La campagne actuelle est le chapitre 1. Tant que le chapitre 2 n'est pas codé, le jeu ne nomme pas l'entité qui a provoqué la crue | [Tsukanix] pour le chapitre, [Proposé] pour le silence |
| H12 | Uniquement nos noms, nos visuels et nos sons. On peut s'inspirer d'une sensation, jamais reprendre une œuvre | [Tsukanix] |

## 3. Suivre le plan

| N° | Règle | Origine |
| --- | --- | --- |
| P1 | La 1.0 contient le chapitre 1, les arbres de compétences, les métiers et toutes les armes prévues | [Tsukanix] |
| P2 | Braséane et les autres mondes ne commencent qu'après la 1.0 | [Tsukanix] |
| P3 | Une étape de la [feuille de route](futur/README.md) à la fois. La suivante attend que la condition soit remplie | [Proposé] |
| P4 | Chaque étape finit par une version jouable, essayée par de vraies personnes | [Proposé] |
| P5 | On finit un exemple complet avant de multiplier : l'épée, le katana et le bouclier avant les autres armes, Braséane avant les autres mondes | [Proposé] |
| P6 | Une idée hors du plan va dans « Gardé pour plus tard ». Elle n'entre pas dans l'étape en cours | [Proposé] |
| P7 | Quand une décision change, on corrige le plan et cette page dans la même pull request | [Proposé] |

## 4. Les armes, les arbres et la mana

Le détail est dans [`futur/armes-et-arbres.md`](futur/armes-et-arbres.md).

| N° | Règle | Origine |
| --- | --- | --- |
| J1 | Pas de classe à choisir dans un menu : la classe, c'est l'arme que l'on utilise et son arbre | [Tsukanix] |
| J2 | Chaque arme, le bouclier et chaque outil a son arbre. On progresse en répétant l'action | [Tsukanix] |
| J3 | Chaque arme a ses enchaînements, son attaque spéciale, ses éléments et son sortilège. Deux armes ne se jouent jamais pareil | [Tsukanix] |
| J4 | L'arme donne la forme et l'élément donne l'effet. On ne code pas chaque mélange à la main | [Proposé] |
| J5 | Un arbre donne des techniques, pas des dégâts bruts. Il reste donc utile dans tous les mondes | [Proposé] |
| J6 | La mana monte avec le niveau global, le total de tous les arbres. Elle doit atteindre 100 pendant l'histoire, sinon les sorts les plus chers ne partent pas | [Tsukanix] pour le lien, [Proposé] pour les chiffres |
| J7 | Chaque arbre a des options de mana, au bout d'une branche de côté. Elles ne bloquent jamais la progression | [Tsukanix] |
| J8 | La baguette lance les tiers 1 et 2. Entre la baguette et le bâton, les tiers 3 et 4 exigent le bâton | [Tsukanix] |
| J9 | Le bâton n'a pas d'arbre et ne compte pas dans le niveau global. Son menu propose seulement les gemmes, et reste caché tant qu'elles n'existent pas | [Tsukanix], [Proposé] pour « caché » |
| J10 | Le bouclier frappe quand on bloque et qu'on attaque. Les armes à deux mains bloquent moins bien que lui | [Tsukanix] |
| J11 | Un sort de tier 4 peut tuer presque tout d'un coup. Seule limite : le premier sort retire au plus 80 % de la vie d'un petit boss | [Tsukanix] |
| J12 | En PVP, tout le monde part égal : ni arbre, ni rune, ni gemme au début, et 100 de mana | [Proposé] |
| J13 | Chaque système garde un seul rôle : la matière pour survivre, la gemme pour la puissance des bâtons, la rune pour personnaliser, l'arbre pour la façon de jouer, l'infusion pour le sort de l'objet | [Proposé] |

## 5. S'orienter

Le détail est dans [`futur/carte-et-orientation.md`](futur/carte-et-orientation.md).

| N° | Règle | Origine |
| --- | --- | --- |
| O1 | **M** ouvre la carte. La barre du haut montre les quêtes suivies et les points temporaires | [Tsukanix] |
| O2 | On doit pouvoir s'orienter sans ouvrir de menu | [Tsukanix] |
| O3 | Toute nouvelle étape de quête déclare son lieu, ou une zone si le lieu est à découvrir | [Proposé] |
| O4 | La barre ne montre jamais un adversaire en PVP | [Proposé] |
| O5 | Une nouvelle touche se vérifie avec celles du mod (N, R, V, C, G, Q, M, K, J, X, B, ALT gauche) et celles de Minecraft, et reste modifiable | [Proposé] |

## 6. Le chapitre 2 et les autres mondes

Le détail est dans [`histoire/chapitre-2.md`](histoire/chapitre-2.md). Ces règles servent dès maintenant : rien de ce qu'on code avant la 1.0 ne doit les rendre impossibles.

| N° | Règle | Origine |
| --- | --- | --- |
| M1 | Vaincre le Général donne la recette du premier portail | [Tsukanix] |
| M2 | Un portail se construit seulement dans le monde de base, sous la couche -32 | [Tsukanix] |
| M3 | Aucun portail ne se construit depuis un autre monde. On repart par le sien ou par celui d'un autre joueur | [Tsukanix] |
| M4 | On va et on vient librement, même dans un monde vaincu | [Tsukanix] |
| M5 | Personne ne doit rester coincé : le portail d'arrivée ne se casse pas | [Proposé] |
| M6 | La puissance repart de zéro dans chaque monde. La meilleure armure du monde précédent est le minimum pour y survivre | [Tsukanix] |
| M7 | Chaque monde a ses minerais, son fourneau et ses matières, avec une progression comme fer, or, diamant, netherite | [Tsukanix] |
| M8 | On règle l'écart par le rang de l'équipement, pas par des chiffres de plus en plus grands | [Proposé] |
| M9 | Les bâtons ne se refont pas : les gemmes montent leur niveau, et peuvent être consommées pour tous les bâtons du joueur | [Tsukanix] |
| M10 | Les runes se débloquent en traversant le premier portail | [Tsukanix] |
| M11 | Chaque monde a une entité très puissante à vaincre. La dernière est celle qui a provoqué la crue | [Tsukanix] |
| M12 | Un monde se construit avec le moule commun. Le travail à la main va à ce qui le rend unique : sa règle, sa ville, son entité | [Proposé] |

## 7. Bâtir et écrire

| N° | Règle | Origine |
| --- | --- | --- |
| B1 | Tout ce qui se construit suit le [master prompt d'architecture](PROMPT-ARCHITECTURE.md), images et liste de contrôle comprises | [Tsukanix] |
| B2 | Chaque monde a une architecture unique, liée à son histoire | [Tsukanix] |
| B3 | Les dialogues, consignes et descriptions suivent la langue du jeu : `fr_fr`, `fr_ca` et `en_us` | [Tsukanix] |
| B4 | Les noms de sorts et les titres de musique ne se traduisent pas : même nom anglais partout, sauf « La piss à Mick » | [Tsukanix] |
| B5 | Le dépôt est public. Aucun vrai nom, courriel, chemin personnel ou information privée. On écrit [Tsukanix] | [Tsukanix] |

## 8. Coder

La référence est [`guide/13-normes-et-glossaire.md`](guide/13-normes-et-glossaire.md), avec les [règles de performance](PROMPT-OPTIMISATION.md).

| N° | Règle | Origine |
| --- | --- | --- |
| C1 | Le serveur décide, le client affiche. Expérience, niveaux, mana et repères partagés se calculent sur le serveur | [Dépôt] |
| C2 | Tout sort et tout sortilège d'arme passe par `canAffect`, `ctx.damage` et `ctx.edits()` | [Dépôt] |
| C3 | Aucun travail sans limite par tick. On mesure avant et après un gros ajout | [Dépôt] |
| C4 | Un effet, un chiffre ou un nom de sort ne change qu'à la demande de Tsukanix | [Dépôt] |
| C5 | Un chiffre d'équilibrage est une constante nommée, facile à changer après un essai | [Dépôt] |
| C6 | Les anciens mondes doivent encore s'ouvrir. Une donnée nouvelle a une valeur par défaut | [Proposé] |
| C7 | Une nouveauté arrive avec ses tests et la page du guide mise à jour, logigramme compris | [Proposé] |
| C8 | On ne désactive jamais un test pour le faire passer | [Proposé] |
| C9 | Arcanum marche seul. Un autre mod reste en option, existe pour notre version et a une licence compatible | [Proposé] |
| C10 | On ne copie pas de code d'un autre mod sans vérifier sa licence. Le GPL obligerait à changer celle d'Arcanum | [Proposé] |
| C11 | On dit ce qui a été vu en jeu et ce qui ne l'a pas été. Des tests verts ne prouvent pas que c'est amusant | [Proposé] |

## 9. La liste de contrôle

À copier dans la pull request. Écrire « sans objet » quand un point ne s'applique pas.

```markdown
- [ ] Tsukanix a dit oui à cette nouveauté (A1)
- [ ] Elle fait partie de l'étape en cours de la feuille de route (P3)
- [ ] Rien ne contredit le socle, et les textes de l'histoire sont à jour (H1, H2)
- [ ] Aucun nom, visuel ou son pris à une autre œuvre (H12)
- [ ] Elle ne ressemble pas à un sort ou à une arme qui existe déjà (H3, J3)
- [ ] Elle ne bloque pas le chapitre 2 (§6)
- [ ] Les fichiers réservés à l'équipe J n'ont pas changé (A5)
- [ ] Textes dans les trois langues, noms de sorts en anglais (B3, B4)
- [ ] Pour un lieu : liste du master prompt d'architecture jointe (B1)
- [ ] Le serveur décide, et le travail par tick est limité (C1, C3)
- [ ] Tests ajoutés, guide à jour (C7)
- [ ] Ce qui a été vu en jeu, et ce qui ne l'a pas été (C11)
- [ ] Aucune information privée (B5)
```
