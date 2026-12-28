# Le chantier de l'histoire

> Mémoire du chantier. Branche `equipe-t/chantier-histoire`. Sauvegarde : étiquette locale `sauvegarde-avant-histoire`.
> **[Tsukanix, 25 décembre]** La branche est poussée sur GitHub. La fusion attend l'accord de Tsukanix. (Le 24 décembre, tout se faisait en local, sans push.)

## Point de reprise

L'histoire se joue en entier, du réveil dans la tour jusqu'à la Graine patiente : douze mondes, douze ruines, sept avant-postes, le quartier général, le Général et l'Arbre du monde.
Reste la finition, listée dans « À améliorer ». Chaque joueur invité dans un essai passe par `Guests.invite` : il repart à la fin.
Modèles à copier : `quest/SmallWall` + `murval.js` pour la quête, `ruin/StoneMarch` + `macons.js` pour la ruine.

- Ville : `tools/hautaccord` (dessin, `construire.py` en 10 s) puis `city/` (`CityGen` la pose, `Hautaccord` la garde et nomme ses lieux).
- Laboratoire : `ARCANUM_LAB=ville` (captures, `ARCANUM_LAB_VUES` choisit), `garde` (tout essayer de casser), `foyer` (la quête de Braséane).
- Un minerai : une ligne dans `ore/WorldOre`, sa place dans `ore/OreVeins`, son dessin dans `tools/textures/minerais.py`.
- Une étape de quartier : `QuestStep` avec sa `Line`.
- Un monstre : voir `creature/package-info.java`. Son modèle dans `tools/creatures/modeles.py`. Labo `monstres`.
- Une ruine : son dessin comme `tools/hautaccord/fauconniers.js` (`construire.py fauconniers`), une ligne dans `city/Ruin`, son épreuve dans `ruin/`. Labo `ruine`.
- Labo `manche` (la dernière manche) et `lames` (le cercle ; `ARCANUM_LAB_VUES=epreuve` pour l'épreuve seule).
- Labo `coffre` (chambre forte), `minerais` (chaque minerai dans son pays), `betes:N` (trois monstres à partir du numéro N de `CreatureSpawns.all()` ; Liesse est 3).
- **Map de test** : [`MAP-DE-TEST.md`](MAP-DE-TEST.md), tous les lieux près du point d'apparition. Labo `essai`.
- Poser un bloc dans la ville, même dans un essai : `Hautaccord.work(...)`, sinon la protection l'annule sans rien dire.

**[Tsukanix, 24 décembre]** Usage : 90 % au plus sur 5 heures, 80 % sur la semaine ; une heure avant la remise à zéro, multiplier les agents s'il reste de la marge.

## Plan

### 0. Préparation

- [x] Dépôt copié, étiquette et branche locales créées
- [x] Demandes 78 et 79 fusionnées en local (les deux lignes de `COORDINATION.md` gardées)
- [x] Python, Java et Gradle prêts
- [x] Le jeu de développement s'ouvre et prend ses captures
- [x] Suite de tests verte avant tout changement (337 sur 337)

### 1. La bible (textes, dans `docs/histoire/`)

- [ ] `quetes.md` : les sept chapitres, avec la partie jouable de Braséane en détail
- [x] les douze fiches de ruine
- [x] la secte (`secte.md`)
- [ ] les habitants de Braséane et de la tour, puis les autres quartiers

### 2. Les bases, testées avec un seul exemple

- [x] journal de quêtes (`quest/`, le grimoire l'ouvre)
- [x] zone protégée (`city/Hautaccord` ; 47 sorts, poudre, feu, piston : aucun bloc changé)
- [x] base de minerai (`ore/`)
- [x] table d'infusion et Bassin des souvenirs
- [x] base de monstre et monstres de la crue
- [x] base de ruine

### 3. La tranche témoin : Braséane

- [x] Tour de l'Accord et point d'apparition
- [x] quartier de Braséane
- [x] Cœur de forge et foyer froid
- [x] Scorion, Souffleur, Haut-Fourneau
- [x] ruine des Fauconniers (Falcon Shell)
- [x] bibliothèque enchantée de Braséane
- [x] quêtes et textes dans les trois langues
- [x] captures regardées et liste de contrôle d'architecture remplie (`docs/histoire/controle-architecture.md`)

### 4 à 8. Ensuite

- [x] les onze minerais, leurs pays et leurs cadeaux ; les douze bibliothèques
- [x] Liesse : Cabotin, Porte-fanfare, Taureau de la Finale
- [x] Murval : Marche-mur, Bélier de tuf, La Porte qui marche ; Gersende et le mur des petits ; les Rois-maçons
- [x] Liesse : Basile, la dernière manche, le cercle des Lames jurées
- [x] Haute-Sève : [x] Grimpe-lierre, Cerf-racine, La Vieille Souche ; [x] Garance et la branche qui hésite ; [x] le puits des Puisatiers
- [x] Ondelune : [x] Méduse de clocher, Pêcheur de voix, La Marée debout ; [x] Firmin et la mer en retard ; [x] le port des Éclusiers
- [x] Midi : Isarde, le guet, le mur des Vigies
- [x] Hautes-Brises et Blancveille
- [x] Colossie : Ferréol et la cloche des géants, le fort des Géomètres
- [x] Marge : Colombe et la page qui s'efface, le tribunal des Juges
- [x] Cendreval : Ursule et le mortier, l’opéra des Maîtres de chœur ; le monde sans nom : Odilon, la maison par cœur, la place des Porte-lumière
- [x] la secte : quatre sortes de membres, sept avant-postes, le quartier général d’Alaric Sansterre
- [x] l’histoire entière : chaque gardien donne son rêve, la graine se plante, les tiers 3 et 4 se cherchent
- [x] finition (premier passage ; la suite est dans « À améliorer »)

## Décisions prises

| Décision | Pourquoi |
| --- | --- |
| Plugin « minecraft-modding » chargé et utilisé | Il s'arrête à la 26.3 : en cas de désaccord, le code du dépôt (26.4.1) gagne |
| Aucun push ni message sur l'issue 51 le 24 décembre | Tsukanix voulait tout en local ; la branche est poussée depuis le 25 décembre, à sa demande |
| World Tree n'est plus « bêta » (`SpellTiers.BETA` est vide) | Son lieu et son histoire sont dans le jeu ; Tsukanix doit encore le confirmer |
| La touche G lance le sort de l'objet infusé | Le clic garde son usage normal sur une épée ou une pioche |
| Infuser coûte 2, 5, 12 ou 25 niveaux selon le tier, et 1 à 4 minerais | Aucun chiffre n'était fixé |
| La crue, les monstres des mondes et la ruine n'existent qu'en mode aventure | Une partie normale et le PVP ne changent pas |
| Les monstres de Braséane viennent près de la lave, sous la couche 0 | C'est le terrain du Cœur de forge |
| Scorion 16 points de vie, Souffleur 22 | Faciles avec un sort de tier 1 ou 2 |
| Le nid des Fauconniers est toujours en 592, -272 | Même place dans chaque partie, comme la ville, tout droit après la porte de Braséane |
| Le Garde-sort d'une tour sert chaque joueur une fois | À plusieurs, personne n'arrive trop tard |
| On peut casser les murs de la ruine, pas le Garde-sort, le livre ni le perchoir | Un donjon se fouille ; le souvenir reste pour les suivants |
| Un masque qui rit ment, un masque qui pleure frappe (Cabotin) | On apprend à le lire, sans texte |
| Pierre-plume : seuls les sorts que l'on vise portent plus loin | Les autres ont une longueur fixe dans leur dessin |
| Os de géant : 2 points aux monstres tout proches, jamais aux joueurs ni aux bêtes | Agrandir chaque sort demanderait de tous les réécrire |
| Les reliques de la chambre forte sont des images | Personne ne perd la sienne |
| Les Lames jurées attaquent celui qui tient quelque chose, même une fleur | Le livre et le râtelier le font comprendre ; ouvrir la main arrête la lame |
| Perdre à la dernière manche ne coûte rien ; l'ambre part avec le dernier point | Un jeu, pas une punition |
| Le cercle des Lames jurées est toujours en 496, 432 | Tout droit après la porte de Liesse |

## À trancher par Tsukanix

- Raids d'Odon et de Sébille : récompense ajoutée par défaut, ou sorts renforcés ? En attendant, ils donnent Stasis et Cyclone, tels quels (tier 3).
- Fabrication : dans une partie d'aventure qui a ses douze ruines, un bâton de tier 3 ou 4 ne se fabrique plus. Les éclats de serment servent encore au bâton des souvenirs (l'ancienne recette du bâton maître), à l'armure du serment et à la table.

- World Tree : confirmer qu'il est officiel.
- Au-delà de 49 joueurs dans un match JcJ, la loge est trop petite : l'arène est à Thom, rien n'a été changé.

## À essayer par Tsukanix

- La quête entière, du réveil à l'Arbre du monde : personne ne l'a encore jouée d'un bout à l'autre.
- Le jeu à plusieurs, sur un serveur.
- Une copie d'un monde créé avec une ancienne version. Attendu : pas de ville, et les anciennes façons d'obtenir les sorts restent.
- Les combats complets contre Alaric Sansterre et le Haut-Fourneau.

- Le nid des Fauconniers : sortir par la porte de Braséane, tout droit vers l'est. Images : `docs/images/histoire/`.
- Le journal : nouveau monde en mode aventure, clic droit avec le grimoire. Accroupi, le grimoire se lit comme avant.

## En attente de Tsukanix

- Lire `docs/histoire/secte.md` et les dix nouvelles fiches de `ruines.md` : tout y est proposé, rien n'est décidé.
- Prévenir Thom sur l'issue 51 : rien n'a été envoyé.

## À améliorer

- Les applaudissements de l'arène sont faits de petits clics du jeu : le son n'a pas été écouté.
- Les étages de Braséane et des Hautes-Brises, et ceux des ruines des Cavaliers, des Horlogers et des Porte-lumière, sont vides.
- Coutures de Liesse, Colossie, Hautes-Brises et Haute-Sève : élargies, pas regardées dans le jeu. Celle du quartier général se voit mal, et le mur de son chœur est nu.
- Chez les Rois-maçons, les trous des murs ressemblent à des brèches, pas à des soldats.
- Les sept chapitres de la quête principale ne sont pas décrits en détail dans `docs/histoire/quetes.md`.
- Fluidité jamais mesurée en plein écran, avec 4 Go de mémoire, ni à plusieurs.
- `lateParryCountsAt100ms` a échoué une fois dans la suite complète (10 h 45), puis réussi trois fois seul. Cause inconnue.
- Fréquence réelle des monstres de Braséane et du Haut-Fourneau : réglée par calcul, jamais comptée dans une vraie partie.

## Mesures

| Quand | Quoi | Valeur |
| --- | --- | --- |
| 24 décembre, 09:33 | Suite complète, état de départ | 337 tests, 5 min 2 s |
| 24 décembre, 10:59 | Suite complète avec monstres et ruine | 363 tests, 5 min 7 s |
| 24 décembre, 11:09 | Suite complète avec minerais et chambre forte | 364 tests, 4 min 59 s |
| 24 décembre, 11:31 | Suite complète avec Liesse | 369 tests, 5 min 26 s |
| 24 décembre, 12:05 | Suite complète avec les monstres de Haute-Sève | 379 tests, 5 min 46 s |
| 24 décembre, 11:55 | Suite complète avec Murval | 375 tests, 5 min 31 s |
| 24 décembre, 12:06 | Création d'un monde avec la ville et les trois ruines | 2,06 s |
| 24 décembre, 12:10 | Labo `mesure`, vue 8 : toits et tour ; rue de Braséane ; 29 soldats | 2658 ; 2673 ; 1074 images/s (petite fenêtre du labo) ; tick 1,5 ms au plus |
| 24 décembre, 10:54 | Création d'un monde avec la ville et la ruine | 2,03 s |
| 24 décembre, 21:17 | Création d'un monde avec la ville, les douze ruines et les huit camps | 1,87 s |

## Journal

- 24 décembre, 09:25 : préparation, fusion locale des demandes 78 et 79.
- 24 décembre, 09:30 : session reprise à neuf, plugin chargé, autorisations revérifiées, premiers brouillons de la bible enregistrés.
- 24 décembre, 09:40 : base 1, le journal de quêtes. Onze étapes, en groupe à moins de 48 blocs. Regardé dans le vrai jeu (`journal`), deux tests.
- 24 décembre, 10:35 : base 4, infusion et Bassin. 13 tests, suite complète 355 sur 355.
- 24 décembre, 10:42 : base des monstres. La crue, Scorion, Souffleur, Haut-Fourneau, 7 tests. Regardés attaquer (`monstres`).
- 24 décembre, 10:54 : base des ruines, le nid des Fauconniers. Un test monte à pied jusqu'au coffre. Dans le vrai jeu (`ruine`) : un faucon fait 8 points à découvert, 0 sous l'abri ; le coffre sert une fois ; la quête d'Orsane se termine.
- 24 décembre, 11:00 : la chambre forte. Vide, 4 puis 11 reliques dans le vrai jeu (`coffre`), jamais deux fois la même.
- 24 décembre, 11:03 : dix minerais et dix bibliothèques. Chacun trouvé dans 25 tronçons neufs de son pays (`minerais`). Un test par cadeau.
- 24 décembre, 11:13 : monstres de Liesse, 3 tests, regardés attaquer (`betes:3`). Un défaut trouvé par le test : le tambour, trop près de sa cible, ne roulait plus jamais.
- 24 décembre, 11:26 : Liesse. Dans le vrai jeu : la manche gagnée après une erreur, 60 lampes sur 60 ; dans le cercle, 0 dégât les mains vides, 12 avec une fleur ; coffre et récompense une seule fois. Première version des lames reprise : trop fines, et invisibles quand elles visaient.
- 24 décembre, 11:38 : monstres de Murval, 4 tests, regardés attaquer (`betes:6`). La Porte aspirait sa proie à travers elle sans la toucher : elle la retient maintenant au seuil. Le Bélier ressemblait à un bonhomme de face : museau et cornes refaits.
- 24 décembre, 11:48 : Murval. Dans le vrai jeu : la niche creuse trouvée, 7 bougies sur 7 (`niches`) ; 0 dégât entre deux rangs, 14 devant un bouclier, coffre une seule fois (`macons`).
- `late_parry_counts_at100ms` a échoué deux fois au milieu d'une suite complète (10:47, 11:40), jamais seul. Il n'a pas de rapport avec l'histoire. Son message dit maintenant l'état des deux joueurs, pour comprendre la prochaine fois.
- 24 décembre, 12:00 : monstres de Haute-Sève, 4 tests, regardés attaquer (`betes:9`). Proies : 895, 895 et 860 points de vie sur 900.
- 24 décembre, 12:46 : architecture reprise. 466 rez-de-chaussée meublés, 83 coutures de minerai. Restent faibles : celles de Liesse, Colossie et des Hautes-Brises ; les étages sont vides.
- 24 décembre, 12:46 : Haute-Sève. Dans le vrai jeu : les trois branches poussent, reculent si l'on court, puis fleurissent (`branches`) ; au puits, 0 dégât contre une racine, 5 sans racine, la graine remonte en azalée, coffre une seule fois (`puits`). Première version : l'aspiration n'attirait pas le joueur, elle est maintenant envoyée à son écran. Pas joué d'un bout à l'autre à pied : la descente est vérifiée par le test `wellCanBeClimbed`.
- 24 décembre, 12:53 : suite complète, un seul échec, `crater_drops_nothing` : les feuilles de l'essai fanaient toutes seules et lâchaient parfois une pousse. Elles sont maintenant durables. `tidal_bore_carries` a échoué une fois au milieu d'une suite (12:37, « Feu pas éteint »), jamais seul : cause inconnue.
- 24 décembre, 14:25 : monstres d'Ondelune, 3 tests, regardés attaquer (`betes:12`). Trois reprises de la vague : bonhomme de neige, puis couchée à l'envers, puis glace invisible. Personne ne les a encore croisés en mer dans une vraie partie.
- 24 décembre, 14:50 : Ondelune. Dans le vrai jeu (`maree`) : deux meubles sauvés, la perle est rendue ; six dans la barque, la quête avance et le clocher répond. Défaut corrigé : après une marée, les marches et les lanternes gardaient l'eau. Au port (`ecluses`) : 0 dégât sur la galerie, 6 dans la rue, et le joueur finit à l'entrée ; coffre une seule fois. Pas joué à pied : la montée est vérifiée par `harbourCanBeClimbed`.
- L'herboriste de Haute-Sève s'appelait Garance, comme la sage du Colisée. Elle s'appelle maintenant Perrine.
- 24 décembre, 14:56 : suite complète, 386 essais sur 386, avec Ondelune.
- 24 décembre, 15:18 : monstres de Midi, 3 essais, regardés attaquer (`betes:15`). Paupière de l'Œil fermée trop souvent : corrigée. Personne ne les a encore croisés dans une vraie partie.
- 24 décembre, 16:02 : Midi. Dans le vrai jeu (`guet`) : la cloche fait fuir les visiteurs, l'attente fait avancer la quête. Au mur (`vigies`) : à l'ombre on ne prend rien du rayon, dans l'axe on descend à 4 sans mourir, le coffre donne un seul bâton. Défauts corrigés : la porte de la tour était tournée du mauvais côté, le rayon tuait au troisième coup. Reste : au loin, les trois silhouettes sont petites sans la longue-vue.
- 24 décembre, 19:50 : Ondelune, Midi, Hautes-Brises, Blancveille, Colossie et la Marge réunis. Suite complète : 411 essais sur 411. L'essai du Roc des îles échouait une fois sur deux : la bête sortait de la zone active ou changeait de proie. C'était l'essai, pas la bête.
- 24 décembre, 20:34 : Cendreval, le monde sans nom, la secte et la fin de l'histoire réunis. L'avant-poste du sud était à 227 blocs de la ruine des Porte-lumière : déplacé en 400, 1040.
- 24 décembre, 20:52 : relecture (tutoiement, directions, objets perdus qu'un habitant redonne, quêtes à plusieurs) et 686 pièces meublées à l'étage, douze regardées dans le jeu.
- 24 décembre, 21:17 : des matchs JcJ échouaient dans la suite (« Tous dans la loge »). Les nouveaux essais laissaient une cinquantaine de faux joueurs connectés, et tous entraient dans le match suivant. Corrigé dans les essais. À savoir : au-delà de 49 vrais joueurs dans un match, la loge déborde aussi.
- 24 décembre, 21:17 : dans un monde neuf (`graine`), les douze ruines existent, un bâton de tier 3 ne se fabrique plus, la graine pousse.
- 24 décembre, 21:46 : suite complète, 438 essais sur 438. Version 0.3.0-histoire.1 installée.
