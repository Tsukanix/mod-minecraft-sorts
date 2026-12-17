# Inspiration visuelle (EN ATTENTE, à faire avec la prochaine série de demandes)

Images envoyées par Tsukanix le 2026-12-16.

> **Références d'ambiance seulement.** On n'en copie rien : ni texture, ni modèle, ni code. Rien de ce dossier ne doit entrer dans le mod (`src/`).
> Nos effets restent faits avec nos propres textures générées par script et nos outils `fx/`.

Décision de Tsukanix : **ces modifications sont mises en attente**. On les fera en même temps que les prochaines demandes, pas dans la vague 6 en cours.

## 1. Tornade géante : `tornade-geante.webp` → Cyclone (équipe T)

Ce qu'on y voit :
- un entonnoir **immense**, des dizaines de blocs de haut, fait de **milliers de petits morceaux** gris et sombres très serrés ;
- un **cœur plus sombre** au centre ;
- le haut s'ouvre en un large **plafond de nuages**, de plus en plus clair vers les bords, jusqu'au blanc ;
- la pointe touche le sol en un point étroit ;
- des débris (blocs, arbres entiers) sont arrachés et tournent le long de l'entonnoir ;
- derrière elle, un sillon de terre retournée.

Pistes pour nous :
- un Cyclone bien plus grand : hauteur de 30 à 40 blocs, rayon de 12 à 15 au sommet ;
- un entonnoir dense de particules maison « poussière » en petits cubes gris (nouvelle texture générée), plus sombres au cœur ;
- un chapeau de nuages en haut ;
- des arbres arrachés en `BlockDebris` qui tournent ;
- le sillon au sol existe déjà (arrachage de surface, vague 5) : à élargir.

## 2. Trou noir à anneau : `trou-noir-anneau.png` → Gueule du vide (équipe T)

Ce qu'on y voit :
- un **disque parfaitement noir**, grand, haut dans le ciel ;
- **un double anneau lumineux** lavande et blanc tout autour, avec des bords ondulés et des traînées en spirale (l'horizon) ;
- en dessous, des blocs du terrain (terre, herbe, bois, feuilles) **arrachés en masse** qui montent en spirale vers le disque.

Pistes pour nous :
- un vrai disque noir, toujours tourné vers le joueur, sans lumière (texture noire générée) ;
- un anneau d'horizon pâle dans la couleur du sort, avec ses propres textures de cercle (bords ondulés, traînées) ;
- placer le trou noir plus haut quand il est lancé vers le ciel ;
- garder la capture de tous les blocs (vague 6), avec plus de débris visibles en spirale (relever le plafond `Fx` pour ce sort, ou faire des grappes de blocs).
