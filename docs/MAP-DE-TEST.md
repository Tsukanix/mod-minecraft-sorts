# La map de test

> **TL;DR (EN)**: a flat world type, "Arcanum: test map", with the city, the 12 ruins, the 8 camps and the 11 raid sites packed around a spawn plaza. Signs teleport you anywhere. Real worlds are unchanged.

**[Tsukanix, 25 décembre 2026]** : une map sur un monde plat, avec tous les lieux et les raids très près du point d'apparition, pour tout essayer vite.

## L'ouvrir

1. Créer un nouveau monde, onglet **Monde**, et choisir le type **Arcanum : map de test**.
2. Mode créatif de préférence. Chaque nouveau monde de ce type est une map neuve et intacte.

On arrive sur une place blanche, à midi. L'heure et la météo ne bougent pas.

## La place

Un clic droit sur un panneau suffit, même sans les triches.

| Mur | Panneaux |
| --- | --- |
| Raids | les onze lieux, devant leur sceau. Le Champ de bataille s'ouvre sans avoir gagné les dix autres |
| Ruines | l'entrée des douze ruines |
| Camps | les sept avant-postes et le quartier général |
| Hautaccord | la Tour de l'Accord et les onze quartiers |
| Outils | créatif, survie, tous les bâtons, mana infinie, kit du Colisée, soin, jour, nuit |
| Modes | salle d'entraînement, match JcJ, arrêter un raid, retour |

Pour revenir à la place : `/arcanum essai` (ou `/arcanum testmap`).

## Aller vite

- `/arcanum tout` : histoire finie, tous les succès, tous les sorts, tous les raids gagnés, tous les arbres au maximum. `/arcanum tout annuler` remet à zéro.
- `/arcanum crue` : la nuit de crue commence. `/arcanum crue stop` : elle finit. Le temps de cette map ne bouge pas, donc elle dure jusque-là.

## Où sont les lieux

La ville reste en 0, 0 et la place est en 8, 408, au sud de son rempart. Les raids sont à moins de 110 blocs de la place, les ruines entre 180 et 475, les camps entre 375 et 505.
Les places viennent d'un calcul : chaque lieu est posé le plus près possible, sans partager un tronçon avec un autre, et les gardes d'un camp ne voient pas la place. Le centre d'une ruine ou d'un camp doit être un multiple de 16 en x et en z : sinon son décor se décale de ses coffres et de ses gardes. Le test `testMapStandsApart` le vérifie.

## Ce qui diffère d'une vraie partie

- Les textes des quêtes donnent les directions d'une vraie partie, pas celles de cette map. La boussole des gardiens, elle, montre les bons lieux.
- Il n'y a qu'un climat, la plaine : les monstres propres aux autres pays n'y viennent pas seuls. Leurs œufs marchent.
- Ni Nether, ni End, ni village, ni grotte.
- Seule la ville est protégée : un sort de tier 4 abîme la place et les ruines voisines. Il suffit de recréer un monde.

## Dans le code

- `world/TestMapSource` : le terrain. C'est aussi la marque d'une map de test.
- `world/TestMap` : la place, les panneaux, les raids. Ajouter un panneau : une ligne `Panel` et ses deux textes `testmap.arcanum.*`.
- `city/Ruin` et `city/Camp` : les deux derniers nombres de chaque ligne sont la place dans cette map. L'essai `testMapStandsApart` vérifie que rien ne se touche.
- `Hautaccord.compact()` : vrai seulement ici. Une vraie partie garde ses positions.
