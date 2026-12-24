# Le chantier de l'histoire

> Mémoire du chantier. Branche locale `equipe-t/chantier-histoire`. Sauvegarde : étiquette locale `sauvegarde-avant-histoire`.
> **[Tsukanix, 24 décembre]** Tout se fait en local : aucun push, aucun message sur GitHub. L'adresse d'envoi du dépôt local est désactivée.

## Point de reprise

Les six bases existent et Braséane se joue du début à la fin : Orsane, le Cœur de forge, le foyer froid, le nid des Fauconniers, la bibliothèque.
Suite, dans l'ordre : liste de contrôle d'architecture de Braséane ; chambre forte qui se remplit ; puis Liesse (section 4).

- Ville : `tools/hautaccord` (dessin, `construire.py` en 10 s) puis `city/` (`CityGen` la pose, `Hautaccord` la garde et nomme ses lieux).
- Laboratoire : `ARCANUM_LAB=ville` (captures, `ARCANUM_LAB_VUES` choisit), `garde` (tout essayer de casser), `foyer` (la quête de Braséane).
- Un minerai : une ligne dans `ore/WorldOre`, sa place dans `ore/OreVeins`, son dessin dans `tools/textures/minerais.py`.
- Une étape de quartier : `QuestStep` avec sa `Line`.
- Un monstre : voir `creature/package-info.java`. Son modèle dans `tools/creatures/modeles.py`. Labo `monstres`.
- Une ruine : son dessin comme `tools/hautaccord/fauconniers.js` (`construire.py fauconniers`), une ligne dans `city/Ruin`, son épreuve dans `ruin/`. Labo `ruine`.

## Plan

### 0. Préparation

- [x] Dépôt copié, étiquette et branche locales créées
- [x] Demandes 78 et 79 fusionnées en local (les deux lignes de `COORDINATION.md` gardées)
- [x] Python, Java et Gradle prêts
- [x] Le jeu de développement s'ouvre et prend ses captures
- [x] Suite de tests verte avant tout changement (337 sur 337)

### 1. La bible (textes, dans `docs/histoire/`)

- [ ] `quetes.md` : les sept chapitres, avec la partie jouable de Braséane en détail
- [ ] fiche de la ruine des Fauconniers, puis les onze autres
- [ ] la secte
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
- [ ] quêtes et textes dans les trois langues
- [ ] captures regardées et liste de contrôle d'architecture remplie

### 4 à 8. Ensuite

- [ ] Liesse, Murval, Haute-Sève, Ondelune, Hautes-Brises, Blancveille, Midi, Colossie, Marge, Cendreval, le monde sans nom
- [ ] la secte
- [ ] l'histoire entière et les récompenses de raid
- [ ] finition

## Décisions prises

| Décision | Pourquoi |
| --- | --- |
| Plugin « minecraft-modding » chargé et utilisé | Il s'arrête à la 26.3 : en cas de désaccord, le code du dépôt (26.4.1) gagne |
| Aucun push ni message sur l'issue 51 | Tsukanix veut tout en local ; cela passe avant le master prompt |
| La touche G lance le sort de l'objet infusé | Le clic garde son usage normal sur une épée ou une pioche |
| Infuser coûte 2, 5, 12 ou 25 niveaux selon le tier, et 1 à 4 minerais | Aucun chiffre n'était fixé |
| La crue, les monstres des mondes et la ruine n'existent qu'en mode aventure | Une partie normale et le PVP ne changent pas |
| Les monstres de Braséane viennent près de la lave, sous la couche 0 | C'est le terrain du Cœur de forge |
| Scorion 16 points de vie, Souffleur 22 | Faciles avec un sort de tier 1 ou 2 |
| Le nid des Fauconniers est toujours en 592, -272 | Même place dans chaque partie, comme la ville, tout droit après la porte de Braséane |
| Le coffre d'une tour sert chaque joueur une fois | À plusieurs, personne n'arrive trop tard |
| On peut casser les murs de la ruine, pas le coffre, le livre ni le perchoir | Un donjon se fouille ; le souvenir reste pour les suivants |

## À trancher par Tsukanix

- Raids d'Odon et de Sébille : récompense ajoutée par défaut, ou sorts renforcés ?

## À essayer par Tsukanix

- Le nid des Fauconniers : sortir par la porte de Braséane, tout droit vers l'est. Images : `docs/images/histoire/`.
- Le journal : nouveau monde en mode aventure, clic droit avec le grimoire. Accroupi, le grimoire se lit comme avant.

## En attente de Tsukanix

- Prévenir Thom sur l'issue 51 : rien n'a été envoyé.
- Un sort de tier 3 demande 5 bibliothèques autour de la table, un tier 4 en demande 8. Il n'en existe que 2 : on ne peut pas encore les infuser en survie.

## À améliorer

- L'intérieur des maisons des dix autres quartiers est presque vide.
- `lateParryCountsAt100ms` a échoué une fois dans la suite complète (10 h 45), puis réussi trois fois seul. Cause inconnue.
- Fréquence réelle des monstres de Braséane et du Haut-Fourneau : réglée par calcul, jamais comptée dans une vraie partie.

## Mesures

| Quand | Quoi | Valeur |
| --- | --- | --- |
| 24 décembre, 09:33 | Suite complète, état de départ | 337 tests, 5 min 2 s |

## Journal

- 24 décembre, 09:25 : préparation, fusion locale des demandes 78 et 79.
- 24 décembre, 09:30 : session reprise à neuf, plugin chargé, autorisations revérifiées, premiers brouillons de la bible enregistrés.
- 24 décembre, 09:40 : base 1, le journal de quêtes. Onze étapes, en groupe à moins de 48 blocs. Regardé dans le vrai jeu (`journal`), deux tests.
- 24 décembre, 10:35 : base 4, infusion et Bassin. 13 tests, suite complète 355 sur 355.
- 24 décembre, 10:42 : base des monstres. La crue, Scorion, Souffleur, Haut-Fourneau, 7 tests. Regardés attaquer (`monstres`).
- 24 décembre, 10:54 : base des ruines, le nid des Fauconniers. Un test monte à pied jusqu'au coffre. Dans le vrai jeu (`ruine`) : un faucon fait 8 points à découvert, 0 sous l'abri ; le coffre sert une fois ; la quête d'Orsane se termine.
