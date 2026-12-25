'use strict';
// La maison par cœur, dans le Quartier sans nom, tout droit au sud de la tour : il n'en reste qu'un pignon, un seuil, et un clou dans le mur. Les
// côtés s'effacent en descendant vers la rue. Le jeu (quest/ByHeart) y fait marcher Odilon et y remet les meubles, le temps de les revoir.
neuf('=arcanum:bare_nail', '=light[level=13]');
function maisonParCoeur(w, p, used) {
	const q = p.at(c, G, c + 61), blanc = B('white_concrete'), lisse = B('smooth_quartz'), craie = B('calcite');
	for (let x = -13; x <= 12; x++) for (let z = -5; z <= 20; z++) used[(c + 61 + z) * N + c + x] = 1;
	for (let x = -11; x <= 10; x++) for (let z = -4; z <= 18; z++) if (z >= -1 || Math.abs(x + .5) < 7) q.set(x, 0, z, x >= -7 && x <= 6 && z >= 0 && z <= 13 && (x + 7 >> 1) + (z >> 1) & 1 ? craie : lisse); // un carreau par pas
	// le pignon, entier, et son toit qui dépasse
	const haut = x => 8 + (10.5 - Math.abs(x + .5)) * .9;
	for (let x = -11; x <= 10; x++) { const h = haut(x), e = Math.floor(h); q.box(x, 1, 17, x, e, 18, blanc); q.box(x, e + 1, 16, x, e + 1, 19, h - e >= .5 ? lisse : slab('smooth_quartz')); if (h - e >= .5) q.box(x, e + 2, 16, x, e + 2, 19, slab('smooth_quartz')); }
	q.box(-12, 8, 16, -12, 8, 19, slab('smooth_quartz', 1)); q.box(11, 8, 16, 11, 8, 19, slab('smooth_quartz', 1)); q.box(-1, 11, 17, 0, 13, 18, 0); q.box(4, 12, 17, 6, 20, 18, blanc); q.box(3, 21, 16, 7, 21, 19, slab('smooth_quartz'));
	// les côtés : la maison s'efface vers la rue
	for (const x of [-11, 10]) for (let z = -1; z <= 16; z++) { const h = 1 + Math.max(0, z - 1) * .42, e = Math.floor(h); q.box(x, 1, z, x, e, z, blanc); q.set(x, e + 1, z, h - e >= .5 ? slab('smooth_quartz') : 0); }
	for (let x = -10; x <= 9; x++) if (x < -3 || x > 2) q.set(x, 1, -1, slab('smooth_quartz'));
	for (const x of [-3, 2]) q.box(x, 1, -1, x, 5, -1, blanc); q.box(-4, 6, -1, 3, 6, -1, lisse); // le seuil, encore debout
	// un clou, sans tableau ; dessous, le mur est resté plus clair
	q.box(-1, 1, 17, 1, 3, 17, craie); q.set(0, 3, 16, MC('arcanum:bare_nail'));
	q.set(4, 1, -3, craie); q.set(4, 2, -3, slab('calcite'));
	for (const [x, z] of [[-6, 3], [5, 3], [-6, 11], [5, 11]]) q.add(x, 6, z, MC('light[level=13]'));
	place('carreaux', q, -7, 1, 0); place('odilon', q, -5, 1, -3, 0); place('borne_blanche', q, 4, 1, -3); place('clou', q, 0, 3, 16);
}
