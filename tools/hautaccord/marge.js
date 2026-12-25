'use strict';
// La cour de la Grande Presse, rue de la Marge : six pupitres d'écolier, chacun avec une chose posée dessus ; d'un côté la presse sous son dôme,
// de l'autre la casse, où chaque chose a son caractère. Au fond, l'imprimerie. Ce qui s'oublie et se réécrit bouge dans le jeu (quest/FadingPage).
const CASSE = ['=cake', '=pumpkin', '=bell[attachment=floor,facing=north]', '=potted_poppy', '=lantern', '=melon', '=decorated_pot', '=hay_block', '=red_wool', '=potted_cactus', '=white_concrete'];
neuf(...CASSE, '=lectern[facing=south,has_book=true]', '=brown_carpet', '=white_carpet', '=iron_block', '=light[level=12]', '=candle[candles=3,lit=true]', '=barrel[facing=up]', '=ladder[facing=south]', '=lightning_rod');
/** Son crayon : l'axe z s'éloigne de la rue. Origine au milieu de la cour, à la hauteur du pavé. */
function lieuDePage(p) { const a = angle('marge'), C = Math.cos(a), S = Math.sin(a), x = Math.round(c + C * 128 - S * 20), z = Math.round(c + S * 128 + C * 20), rot = cote(Math.atan2(-C, S)); return p.at(x, G, z, rot); }
function reservePage(p, used) { const q = lieuDePage(p); for (let x = -15; x <= 15; x++) for (let z = -11; z <= 16; z++) { const [u, v] = q.pos(x, z); used[v * N + u] = 1; } }
function courDesPages(w, p) {
	const q = lieuDePage(p), k = KIT.marge, a = angle('marge'), C = Math.cos(a), S = Math.sin(a), chene = B('dark_oak_planks'), bois = B('dark_oak_wood'), livres = B('bookshelf'), rue = (x, z) => { const [u, v] = q.pos(x, z); return Math.abs(-(u - c) * S + (v - c) * C); };
	for (let x = -14; x <= 14; x++) for (let z = -11; z <= 15; z++) if (rue(x, z) > 6) { q.box(x, 1, z, x, 34, z, 0); q.set(x, 0, z, Math.abs(x) < 7 && z > -8 && z < 6 ? (x % 4 === 2 || x % 4 === -2 || z === -7 || z === 5 ? B('spruce_planks') : B(speck(x, 3, z) < .7 ? 'mud_bricks' : 'bricks')) : k.ground(x + 300, 1, z + 300)); }
	// l'imprimerie, au fond
	HOUSE.marge(q.at(-7, 0, 9), 15, 7, 1, 10); q.box(-9, 1, 4, 9, 2, 6, 0);
	// les six pupitres : un tabouret, une table, une chose
	[-4, 0, 4].forEach((x, i) => [-5, -1].forEach((z, j) => { const n = j * 3 + i; q.set(x, 1, z, chene); for (const s of [-1, 1]) q.set(x + s, 1, z, stair('dark_oak_planks', s > 0 ? 3 : 1, 1)); q.set(x, 1, z - 2, stair('spruce_planks', 2)); q.set(x, 2, z, MC(CASSE[n].slice(1))); place('oubli_' + n, q, x, 2, z); }));
	// le registre et le tapis de la copiste
	q.box(-1, 1, 3, 3, 1, 4, MC('brown_carpet')); q.set(0, 1, 3, MC('lectern[facing=south,has_book=true]')); q.set(3, 1, 5, MC('barrel[facing=up]')); q.set(3, 2, 5, MC('candle[candles=3,lit=true]')); q.set(-1, 1, 5, livres); q.set(-1, 2, 5, MC('white_carpet'));
	place('registre', q, 0, 1, 3); place('colombe', q, 1, 1, 5); place('eleve', q, 0, 1, 1, 0);
	// la casse : un comptoir sous un auvent, onze caractères, le dernier est vierge
	for (let z = -6; z <= 6; z++) { q.set(9, 1, z, z % 2 ? chene : B('spruce_planks')); q.box(12, 1, z, 12, 4, z, Math.abs(z) % 4 === 2 ? bois : livres); for (let x = 7; x <= 13; x++) q.set(x, x < 9 ? 5 : x < 11 ? 5 : 6, z, x === 7 ? slab('dark_oak_planks') : x === 8 ? slab('dark_oak_planks', 1) : x === 9 ? slab('dark_oak_planks', 1) : x === 10 ? chene : x === 11 ? slab('dark_oak_planks') : x === 12 ? slab('dark_oak_planks', 1) : slab('dark_oak_planks')); q.set(12, 5, z, chene); }
	for (const z of [-7, 7]) { for (let x = 7; x <= 13; x++) q.set(x, 5, z, x === 7 ? slab('spruce_planks') : slab('spruce_planks', 1)); q.box(9, 1, z, 9, 4, z, bois); q.box(12, 1, z, 12, 5, z, bois); q.box(10, 1, z, 11, 1, z, livres); } for (const z of [-6, 6]) q.set(9, 2, z, MC('candle[candles=3,lit=true]')); for (const z of [-3, 3]) q.set(10, 4, z, B('lantern', 'hang'));
	CASSE.forEach((b, i) => { q.set(9, 2, i - 5, MC(b.slice(1))); place('lettre_' + i, q, 9, 2, i - 5); });
	// la Grande Presse : quatre jambes, une vis de cuivre, un plateau qui tombe, un dôme par-dessus
	const r = q.at(-10, 0, -1); r.box(-3, 0, -3, 3, 0, 3, B('bricks')); for (const s of [-1, 1]) for (const t of [-1, 1]) { r.box(s * 3, 1, t * 3, s * 3, 9, t * 3, bois); r.set(s * 3, 1, t * 4, stair('dark_oak_planks', t > 0 ? 0 : 2)); r.set(s * 2, 9, t * 3, stair('dark_oak_planks', s > 0 ? 3 : 1, 1)); }
	r.box(-1, 1, -2, 1, 1, 2, bois); r.box(-1, 2, -2, 1, 2, 2, MC('white_carpet')); r.box(-3, 7, -1, 3, 7, 1, chene); r.box(-3, 7, -3, -3, 7, 3, chene); r.box(3, 7, -3, 3, 7, 3, chene); r.box(-1, 5, -1, 1, 5, 1, MC('iron_block')); r.box(0, 6, 0, 0, 8, 0, B('exposed_cut_copper')); r.set(-1, 8, 0, B('exposed_cut_copper')); r.set(1, 8, 0, B('exposed_cut_copper')); place('presse', r, 0, 5, 0);
	r.shell(-4, 10, -4, 4, 10, 4, slab('dark_oak_planks', 1)); r.shell(-3, 10, -3, 3, 10, 3, chene); r.tube(0, 0, 2.6, 3.9, 11, 11, livres); r.dome(0, 0, 4.3, 12, (x, y, z) => x === 0 || z === 0 ? B('exposed_cut_copper') : B('oxidized_cut_copper'), .95); r.box(0, 16, 0, 0, 17, 0, fence('dark_oak_planks')); r.set(0, 18, 0, B('lantern', 'lamp'));
	for (const s of [-1, 1]) r.set(s * 2, 9, 0, B('lantern', 'hang')); for (const [x, z] of [[-3, 5], [3, 5]]) { r.set(x, 1, z, MC('barrel[facing=up]')); r.set(x, 2, z, MC('white_carpet')); }
	// les pages qui sèchent, d'un toit à l'autre ; l'entrée, entre deux piliers de brique
	for (const [z, y] of [[-3, 9], [4, 9]]) garland(q, -6, y, z, 7, z, ['white_wool', 'white_wool']); for (const [x, z] of [[-6, 4], [7, 4], [7, -3]]) q.box(x, x === 7 ? 6 : 1, z, x, 9, z, fence('dark_oak_planks'));
	for (const s of [-1, 1]) { q.box(s * 5, 1, -9, s * 5, 3, -9, k.base); q.set(s * 5, 4, -9, slab('mud_bricks')); q.set(s * 5, 5, -9, 0); q.set(s * 5, 4, -9, B('mud_bricks')); q.set(s * 5, 5, -9, B('lantern', 'lamp')); for (let x = 6; x <= 13; x++) if (rue(s * x, -9) > 7) { q.set(s * x, 1, -9, x === 13 ? k.base : wall('bricks')); if (x === 13) q.set(s * x, 2, -9, slab('mud_bricks')); } }
	seam(q, 6, 3, 8, 7, 'crying_obsidian'); for (const [x, z] of [[0, -3], [-4, 1], [4, 1]]) if (!q.get(x, 3, z)) q.set(x, 3, z, MC('light[level=12]'));
	place('marge', p, c + C * 122, G + 1, c + S * 122);
}
