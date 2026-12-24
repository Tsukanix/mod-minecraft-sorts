# Le chantier de l'histoire

> Mémoire du chantier. Branche locale `equipe-t/chantier-histoire`. Sauvegarde : étiquette locale `sauvegarde-avant-histoire`.
> **[Tsukanix, 24 décembre]** Tout se fait en local : aucun push, aucun message sur GitHub. L'adresse d'envoi du dépôt local est désactivée.

## Point de reprise

Finis et vus dans le vrai jeu : journal, Hautaccord entière et protégée, habitants à leur place, Cœur de forge, foyer froid.
Suite, dans l'ordre : Bassin des souvenirs et table d'infusion ; monstres (crue, Scorion, Souffleur, Haut-Fourneau) ; ruine des Fauconniers ; bibliothèque de Braséane ; étapes `NEST` et `TELL` d'Orsane.

- Ville : `tools/hautaccord` (dessin, `construire.py` en 10 s) puis `city/` (`CityGen` la pose, `Hautaccord` la garde et nomme ses lieux).
- Laboratoire : `ARCANUM_LAB=ville` (captures, `ARCANUM_LAB_VUES` choisit), `garde` (tout essayer de casser), `foyer` (la quête de Braséane).
- Un minerai : une ligne dans `ore/WorldOre`, sa place dans `ore/OreVeins`, son dessin dans `tools/textures/minerais.py`.
- Une étape de quartier : `QuestStep` avec sa `Line`.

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
- [ ] table d'infusion et Bassin des souvenirs
- [ ] base de monstre et monstres de la crue
- [ ] base de ruine

### 3. La tranche témoin : Braséane

- [x] Tour de l'Accord et point d'apparition
- [x] quartier de Braséane
- [x] Cœur de forge et foyer froid
- [ ] Scorion, Souffleur, Haut-Fourneau
- [ ] ruine des Fauconniers (Falcon Shell)
- [ ] bibliothèque enchantée de Braséane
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

## À trancher par Tsukanix

- Raids d'Odon et de Sébille : récompense ajoutée par défaut, ou sorts renforcés ?

## À essayer par Tsukanix

- Le journal : nouveau monde en mode aventure, clic droit avec le grimoire. Accroupi, le grimoire se lit comme avant.

## En attente de Tsukanix

- Prévenir Thom sur l'issue 51 : rien n'a été envoyé.

## À améliorer

Rien pour l'instant.

## Mesures

| Quand | Quoi | Valeur |
| --- | --- | --- |
| 24 décembre, 09:33 | Suite complète, état de départ | 337 tests, 5 min 2 s |

## Journal

- 24 décembre, 09:25 : préparation, fusion locale des demandes 78 et 79.
- 24 décembre, 09:30 : session reprise à neuf, plugin chargé, autorisations revérifiées, premiers brouillons de la bible enregistrés.
- 24 décembre, 09:40 : base 1, le journal de quêtes. Onze étapes, en groupe à moins de 48 blocs. Regardé dans le vrai jeu (`journal`), deux tests.
