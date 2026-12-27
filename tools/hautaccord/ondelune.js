'use strict';
// La cour qui se remplit, rue d'Ondelune : un bassin creusé sous la rue, la maison de Firmin au bout, et ses six meubles tout en bas.
// L'eau, la barque et les meubles bougent dans le jeu (quest/HighTide). C'est le seul endroit de la ville dessiné à plus de trois blocs sous le pavé.
neuf('=cave_air', '=conduit[waterlogged=false]', '=note_block', '=bookshelf', '=cake', '=lantern', '=potted_blue_orchid', '=sand', '=light[level=9]', '=fern', '=barrel[facing=up]', '=potted_fern');
const COUR_FOND = -7;
/** Son crayon : l'axe z s'éloigne de la rue. Origine au milieu du bassin, à la hauteur du pavé. */
function lieuDeCour(p) { const a = angle('ondelune'), C = Math.cos(a), S = Math.sin(a), x = Math.round(c + C * 128 - S * 21), z = Math.round(c + S * 128 + C * 21), rot = cote(Math.atan2(-C, S)); return p.at(x, G, z, rot); }
function reserveCour(p, used) { const q = lieuDeCour(p); for (let x = -13; x <= 13; x++) for (let z = -10; z <= 16; z++) { const [u, v] = q.pos(x, z); used[v * N + u] = 1; } }
/** Dessinée en dernier : sous le pavé, elle n'a que ses propres blocs. */
function courDesMarees(w, p) {
	const q = lieuDeCour(p), k = KIT.ondelune, vide = MC('cave_air'), a = angle('ondelune'), C = Math.cos(a), S = Math.sin(a);
	for (let i = 0; i < N * N; i++) for (let y = 0; y < G - 3; y++) w.set(i % N, y, Math.floor(i / N), 0);
	const rue = (x, z) => { const [u, v] = q.pos(x, z); return -(u - c) * S + (v - c) * C; };
	for (let x = -12; x <= 12; x++) for (let z = -10; z <= 15; z++) if (Math.abs(rue(x, z)) > 6) { q.box(x, 1, z, x, 26, z, 0); q.set(x, 0, z, k.ground(x + 300, 1, z + 300)); }
	// le bassin : les pierres noires en bas, puis la ligne que l'eau a laissée, puis la craie
	const F = COUR_FOND, paroi = (x, y, z) => y < -4 ? k.base(x + 300, 1, z + 300) : y === -1 ? B('prismarine_bricks') : y < -1 ? B(speck(x, y, z) < .4 ? 'prismarine' : 'tuff_bricks') : B('polished_tuff');
	q.box(-9, F - 1, -7, 9, 0, 14, paroi); q.box(-8, F, -6, 8, F, 13, (x, y, z) => speck(x, 2, z) < .3 ? MC('sand') : B(speck(x, 3, z) < .5 ? 'prismarine_bricks' : 'dark_prismarine'));
	q.box(-8, F + 1, -6, 8, 0, 5, vide); q.box(-7, F + 1, 6, 7, -1, 12, vide);
	for (const x of [-8, 8]) for (const z of [-6, -2, 2, 6]) if (!(x > 0 && z < 2)) q.box(x, F + 1, z, x, -1, z, B('prismarine_bricks'));
	for (let x = -6; x <= 4; x += 5) { q.box(x, F + 1, -6, x, -1, -6, B('prismarine_bricks')); q.set(x, -1, -5, stair('prismarine_bricks', 0, 1)); }
	for (const [x, y, z] of [[-9, -3, -4], [-9, -4, -4], [-9, -4, -3], [-9, -2, -4], [-9, -5, -3]]) q.set(x, y, z, B(k.ore)); // la couture de perles
	// l'escalier, contre la paroi
	q.box(7, F + 1, -6, 8, 0, -6, paroi); for (let i = 0; i < 6; i++) { q.box(7, F + 1, -5 + i, 8, -2 - i, -5 + i, paroi); q.box(7, -1 - i, -5 + i, 8, -1 - i, -5 + i, stair('prismarine_bricks', 0)); }
	// les arcades sous la maison : on vit là quand la mer est basse
	for (const x of [-6, -2, 2, 6]) { q.box(x, F + 1, 6, x, -1, 6, B('prismarine_bricks')); for (const s of [-1, 1]) if (Math.abs(x + s) < 8) q.set(x + s, -1, 6, stair('prismarine_bricks', s > 0 ? 3 : 1, 1)); }
	for (const x of [-7, 7]) for (const z of [7, 10]) q.set(x, -2, z, MC('light[level=12]')); q.set(0, -2, 9, MC('light[level=12]')); q.set(0, -2, -1, MC('light[level=9]'));
	for (const [x, z] of [[-4, 12], [0, 12], [4, 12]]) { q.box(x - 1, F + 2, 13, x + 1, F + 4, 13, B('cyan_glass')); }
	// la maison : deux étages au sec, un balcon à la hauteur de l'eau
	house(q.at(-8, 0, 6), k, 17, 8, 2, 7, { fh: 5, jetty: 0, steep: 2, sameWall: 1 });
	q.box(-9, 0, 3, 9, 0, 5, (x, y, z) => z === 3 ? slab('dark_prismarine', 1) : B('spruce_planks')); for (let x = -8; x <= 8; x++) if (Math.abs(x) > 2) q.set(x, 1, 3, fence('spruce_planks'));
	q.box(-9, 1, 4, 9, 3, 4, 0); q.box(-7, 1, 5, 7, 1, 5, 0); for (const x of [-7, 7]) { q.box(x, 1, 3, x, 4, 3, fence('spruce_planks')); q.box(x, 5, 3, x, 5, 5, slab('oxidized_cut_copper')); q.set(x + (x < 0 ? 1 : -1), 4, 3, 0); }
	for (let x = -9; x <= 9; x++) q.set(x, 5, 3, stair('oxidized_cut_copper', 2)), q.set(x, 5, 4, B('oxidized_cut_copper')), q.get(x, 5, 5) || q.set(x, 5, 5, B('oxidized_cut_copper')); for (const x of [-4, 4]) q.set(x, 4, 4, B('lantern', 'hang'));
	// le garde-corps, ouvert sur l'escalier et sur la galerie
	for (let x = -9; x <= 9; x++) if (x < 7 || x > 8) q.set(x, 1, -7, wall('prismarine_bricks')); for (let z = -7; z < 3; z++) for (const x of [-9, 9]) q.set(x, 1, z, wall('prismarine_bricks'));
	for (const [x, z] of [[-9, -7], [9, -7], [-9, 2], [9, 2], [0, -7]]) { q.set(x, 1, z, B('prismarine_bricks')); q.set(x, 2, z, fence('spruce_planks')); q.set(x, 3, z, B('sea_lantern', 'lamp')); }
	for (const [x, z] of [[-11, -8], [-11, 1], [11, 1]]) { q.set(x, 1, z, MC('barrel[facing=up]')); q.set(x, 2, z, MC('potted_fern')); }
	// le bénitier de mer, où l'on pose la perle
	q.set(-5, F + 1, -3, B('prismarine_bricks')); q.set(-5, F + 2, -3, MC('conduit[waterlogged=false]')); for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) q.set(-5 + x, F + 1, -3 + z, slab('prismarine_bricks'));
	// les six meubles, descendus ce matin
	[stair('spruce_planks', 0), MC('lantern'), MC('note_block'), MC('potted_blue_orchid'), MC('bookshelf'), MC('cake')].forEach((b, i) => { const x = i * 2 - 5, z = i % 2 ? 10 : 8; q.set(x, F + 1, z, b); place('meuble_' + i, q, x, F + 1, z); place('etage_' + i, q, x + (x < 0 ? -1 : 1), 1, 5); });
	for (const s of [-1, 1]) for (let u = 0; u < 3; u++) q.add(s * 7, F + 1, 7 + u * 2, u & 1 ? MC('barrel[facing=up]') : 0);
	place('perle', q, -5, F + 2, -3); place('barque', q, 0, F + 1, 0); place('balcon', q, 0, 1, 4); place('cour_a', q, -8, F + 1, -6); place('cour_b', q, 8, -1, 13); place('firmin', q, 5, 1, -9); place('ondelune', p, c + C * 122, G + 1, c + S * 122);
}
