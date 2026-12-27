# Monde « Royaume médiéval »

Option de création de monde, demandée par Tommy : un monde avec de très hautes montagnes et de
grandes cités médiévales vivantes. Tout est fait maison (aucune carte téléchargée : les cartes
gratuites trouvées interdisent la redistribution).

## Activer

Créer un monde → **Plus d'options…** → **Packs de données** → passer **Royaume médiéval** à droite → Terminé.
Sans le pack, le monde est un monde normal. Trouver une cité : `/locate structure arcanum:medieval_city`.

## Contenu

- **Relief** : les fonctions de densité vanilla `overworld/offset`, `factor` et `jaggedness` sont
  remplacées par un mélange monde normal → monde amplifié (60 %, 30 %, 100 %) : montagnes bien plus
  hautes et pics plus déchiquetés, plaines presque inchangées (les cités s'y posent).
- **Cités** (`arcanum:medieval_city`, structure jigsaw, rayon 116 blocs, profondeur 14, une tous les
  ~36 chunks) dans les plaines, plaines de tournesols, prés, savanes et plaines enneigées :
  - centre au choix : place du château (donjon 15×15 à tourelles), parvis de la cathédrale
    (nef, transept, abside, vitraux, clocher à flèche), grand marché (fontaine, 16 étals) ;
  - rues pavées de 7 blocs avec lampadaires, croisements, petites places à puits ;
  - maisons à colombages pignon sur rue, étages en encorbellement, cheminées qui fument, lits et
    blocs de métier (boulanger, forgeron, libraire, tisserand, taverne…) ;
  - au bout des rues : portes fortifiées avec remparts, tours de garde, culs-de-sac à puits ;
  - habitants : villageois dans les maisons, les rues et les places (pools vanilla), golems de garde,
    chats. Les métiers se prennent tout seuls grâce aux blocs de métier.

## Fichiers

- `tools/medieval/generer_cite.py` génère tout `src/main/resources/resourcepacks/medieval_realm/`
  (gabarits NBT + JSON). Ne pas modifier les fichiers générés à la main : changer le script puis
  `python3 tools/medieval/generer_cite.py --vanilla <mcmeta 26.4-data> --blocs <mcmeta 26.4-summary>/blocks/data.json`.
- `world/MedievalRealm.java` enregistre le pack intégré (désactivé par défaut).
- Test : `MedievalRealmGameTests` pose une cité entière dans le monde de test et compte villageois et golems.

## Optimisation (21 décembre 2026)

> **Depuis `0.3.0-histoire.1`** : cette métropole ne se génère plus quand Hautaccord existe (nouveau monde en mode aventure). Voir [`guide/10`](guide/10-progression-et-monde.md#la-ville-et-les-ruines).

La métropole est faite de **341 petits quartiers** (jigsaw de profondeur 5, rayon 40 blocs) posés tous les 5 tronçons dans un disque de 52 tronçons autour de l'origine, au lieu de 37 gros quartiers. Création du monde beaucoup plus fluide : voir `docs/PROMPT-OPTIMISATION-CITE.md` §0 pour les mesures.

**Prégénération :** à la création d'un monde avec le pack, toute la métropole (~9 800 tronçons) est générée sous l'écran de chargement, une seule fois. La création est plus longue, le jeu est fluide ensuite. Couper avec `city.pregenerate=false` dans `config/arcanum.properties`.

## Îlots et moins de villageois (21 décembre 2026)

Demande de Tsukanix : de plus gros bâtiments et moins de villageois, le monde ramant encore à la création.
- **Six îlots** de 3 ou 4 maisons accolées (17 à 29 blocs de façade) : `ilot_rangee`, `ilot_bourgeois`,
  `ilot_marchand`, `ilot_artisans`, `ilot_grand_hotel`, `ilot_savants`. Ils sont prioritaires dans `houses.json` ; les
  maisons seules (poids 1) bouchent les trous. Une seule porte de rue et un villageois au plus par îlot.
- **Villageois** : aucun dans les maisons seules ni les rues (sauf grande maison et taverne : 1) ; places : 1 sur 4 ;
  un golem par place, plus aucun aux portes ; chats divisés par deux.
- Mesure (`CityGenBench`, 341 quartiers) : **créatures 9 378 → 1 349 (−86 %)**, pièces 23 228 → 12 657 (−46 %),
  surface bâtie identique, assemblage 13,3 s → 11,4 s.
- Reproduire après `generer_cite.py` : `tools/medieval/optimiser_cite.ps1` (s'appuie sur `tools/medieval/NbtTool.java`,
  lancé avec `java NbtTool.java`, sans dépendance).