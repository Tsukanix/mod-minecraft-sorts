'use strict';
// Le Mur des petits, rue de Murval : trois blocs de pierre, et sept niches bouchées à hauteur d'enfant. Gersende attend devant.
neuf('=stonecutter[facing=west]');
/** Où il se tient : au bord de la rue, à l'est. Le reste de la ville lui laisse la place. */
function murDesPetits(w, p, used) {
	const a = angle('murval'), C = Math.cos(a), S = Math.sin(a), at = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)], [mx, mz] = at(122, 14), q = p.at(mx, G, mz), k = KIT.murval;
	for (let x = -5; x <= 5; x++) for (let z = -11; z <= 11; z++) { used[(mz + z) * N + mx + x] = 1; if (x < 0) q.set(x, 0, z, k.ground(x + 300, 1, z + 300)); }
	q.box(-1, 0, -10, 3, 1, 10, k.base); q.box(-1, 1, -10, -1, 1, 10, 0); q.box(0, 1, -9, 2, 7, 9, k.wall); for (const z of [-9, 9]) q.box(-1, 1, z, 3, 8, z, B('polished_andesite'));
	q.box(0, 2, -7, 0, 2, 7, B('tuff_bricks')); q.box(0, 1, -7, 0, 1, 7, B('polished_andesite')); // l'appui, lisse d'avoir été touché
	for (let z = -10; z <= 10; z++) { q.set(-1, 8, z, stair('dark_oak_planks', 3)); q.set(3, 8, z, stair('dark_oak_planks', 1)); q.box(0, 8, z, 2, 8, z, B('dark_oak_planks')); q.set(1, 9, z, slab('dark_oak_planks')); if (Math.abs(z) < 9 && z % 3 === 0) q.set(-1, 7, z, stair('stone_bricks', 3, 1)); }
	each(7, i => place('niche_' + i, q, 0, 2, i * 2 - 6));
	for (const z of [-8, 8]) { q.set(-1, 6, z, fence('dark_oak_planks')); q.set(-1, 5, z, B('lantern', 'hang')); }
	q.set(-3, 1, 7, MC('stonecutter[facing=west]')); place('gersende', q, -3, 1, 4, 90); place('murval', p, ...(([x, z]) => [x, G + 1, z])(at(120, 0)));
}
