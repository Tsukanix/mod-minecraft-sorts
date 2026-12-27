'use strict';
// Hautaccord, la vraie : reprend le plan et les bâtiments des images de référence (tools/architecture) et y ajoute ce que le
// joueur traverse : l'intérieur de la Tour de l'Accord et le quartier de Braséane. Lancé par construire.py, jamais livré.
// Repères : le centre de la tour est (c, G, c), y = G est le sol des rues, le nord est vers z décroissant.
const TAU = Math.PI * 2, N = 560, G = 12, c = N / 2, YMAX = 212;
const RING = SIGNATURES.map(s => s[0]), LIEUX = {};
const angle = k => -TAU / 4 + RING.indexOf(k) / 11 * TAU;
const place = (nom, p, x, y, z, turn = 0) => { const [a, b] = p.pos(Math.round(x), Math.round(z)); LIEUX[nom] = [a - c, p.oy + Math.round(y) - G, b - c, turn]; };
// Blocs que les images n'avaient pas : seul leur nom compte ici, construire.py les traduit.
function neuf(...names) { for (const n of names) if (!(n in LAYER)) { BLOCKS[n] = ['#888888', 'plain']; LAYER[n] = NAMES.length; NAMES.push(n); EMIT.push(0); } }
neuf('=crafting_table', '=smithing_table', '=fletching_table', '=cartography_table', '=loom', '=anvil[facing=north]', '=anvil[facing=east]', '=grindstone[face=floor,facing=north]', '=stonecutter[facing=north]', '=cauldron', '=lava_cauldron',
	'=water_cauldron[level=3]', '=blast_furnace[facing=south,lit=true]', '=blast_furnace[facing=north,lit=true]', '=soul_sand', '=bubble_column[drag=false]', '=bubble_column[drag=true]', '=magma_block', '=water', '=light[level=12]', '=light[level=15]',
	'=purple_carpet', '=red_carpet', '=orange_carpet', '=gray_carpet', '=white_carpet', '=flower_pot', '=potted_poppy', '=potted_azalea_bush', '=chiseled_bookshelf[facing=north]', '=iron_bars', '=waxed_copper_grate', '=waxed_copper_bulb[lit=true]',
	'=waxed_exposed_copper_grate', '=chiseled_polished_blackstone', '=gilded_blackstone', '=chiseled_quartz_block', '=quartz_pillar', '=waxed_chiseled_copper', '=waxed_exposed_chiseled_copper', '=arcanum:recharge_table', '=arcanum:infusion_table', '=arcanum:memory_basin', '=raw_copper_block', '=coal_block', '=scaffolding[distance=0]',
	'=barrel[facing=up]', '=barrel[facing=north]', '=decorated', '=bookshelf', '=amethyst_cluster[facing=up]', '=budding', '=purple_stained_glass', '=gray_stained_glass', '=white_stained_glass', '=polished_blackstone_pressure_plate', '=cobweb', '=smoker[facing=south]', '=lodestone',
	'=campfire[lit=true]', '=campfire[lit=false]', '=cracked_polished_blackstone_bricks', '=lightning_rod', '=target', '=note_block', '=ladder[facing=north]', '=candle[candles=3,lit=true]', '=candle[candles=1,lit=true]', '=heavy_core', '=stripped_oak_log[axis=x]', '=stripped_oak_log[axis=z]');
const MC = n => B('=' + n);
/** Un bloc tourné : « facing » suit la rotation du crayon. */
const F = (n, d) => B(n, 'face', d);
neuf('anvil', 'blast_furnace', 'smoker', 'furnace', 'barrel', 'ladder', 'grindstone', 'stonecutter', 'lectern', 'chiseled_bookshelf', 'loom', 'campfire');
Pen.prototype.turn = function (b) { if (!b || !this.rot) return b; const s = STATES[b]; return ['stair', 'flag', 'plate', 'face'].includes(s.shape) ? B(s.name, s.shape, (s.d + this.rot) & 3, s.h) : b; };

// ---------------------------------------------------------------- outils polaires
/** Chaque case de l'anneau rin..r, avec son angle et sa distance. */
function anneau(p, rin, r, f) { const R = Math.ceil(r); for (let x = -R; x <= R; x++) for (let z = -R; z <= R; z++) { const d = Math.hypot(x, z); if (d <= r && d > rin) f(x, z, Math.atan2(z, x), d); } }
/** Direction (0 nord, 1 est, 2 sud, 3 ouest) la plus proche de l'angle a. */
const cote = a => { const C = Math.cos(a), S = Math.sin(a); return Math.abs(C) > Math.abs(S) ? (C > 0 ? 1 : 3) : (S > 0 ? 2 : 0); };
const mod = (a, n) => ((a % n) + n) % n;
/** Une table ronde ou un objet posé à l'angle a, à la distance d. */
const polar = (a, d) => [Math.round(Math.cos(a) * d), Math.round(Math.sin(a) * d)];

// ---------------------------------------------------------------- l'intérieur de la Tour de l'Accord
const ETAGES = [5, 25, 50, 75, 100, 125], HT = 150, RT = y => 15 + 9 * Math.exp(-y / 14) - y / HT * 4.5;
const brut = y => RT(y) - 2.3; // la face intérieure du mur extérieur, qui penche
/** Rayon libre : chaque étage a des murs droits. Le hall est plus large en bas, sous un déambulatoire. */
const dedans = y => y < 12 ? 16.4 : y < 24 ? 13.6 : brut(Math.min(149, y - mod(y, 25) + 22));
function interieurTour(p) {
	const blanc = mix([[B('smooth_quartz'), 4], [B('calcite'), 1.6]], 4), poutre = B('stripped_birch_wood'), or = B('gold_block');
	// 1. on vide, puis chaque plancher : bois clair, cercle d'améthyste, bord de quartz, poutres dessous
	for (let y = 5; y < 150; y++) if (y % 25 !== 24) p.disc(0, 0, dedans(y), y, y, 0);
	for (const y of [24, 49, 74, 99, 124, 149]) { const r = dedans(y);
		anneau(p, -1, r, (x, z, a, d) => { const f = Math.abs(mod(a * 11 / TAU + .25 * 11, 1) - .5); p.set(x, y, z, d > r - 1.2 ? B('quartz_bricks') : Math.abs(d - r * .62) < .55 ? B('amethyst_block') : d < 3.6 ? B('smooth_quartz') : B((x + z) & 1 ? 'birch_planks' : 'stripped_birch_wood')); p.set(x, y - 1, z, d > r - 1.4 ? stair('quartz_bricks', (cote(a) + 0) & 3, 1) : f > .43 && d > 3 ? poutre : 0); }); }
	// le mur vu de l'intérieur : un soubassement, une paroi claire et lisse ; seules restent les fenêtres et les portes
	const vitre = B('lit_glass'), clair = mix([[B('smooth_quartz'), 5], [B('calcite'), 1]], 6);
	for (let y = 5; y < 149; y++) { const e = y % 25; if (e === 24) continue; anneau(p, dedans(y), Math.max(brut(y), dedans(y)) + 1.6, (x, z, a, d) => { const b = p.get(x, y, z), mi = Math.abs(mod(a * 11 / TAU + .25 * 11, 1) - .5) / 11 * TAU * d; if (b === vitre || !b && d > brut(y) + .3) return; if (y > 24 && e > 3 && e < 20 && mi < 1.6) { if (d < brut(y) - .4 || !b) p.set(x, y, z, 0); return; } p.set(x, y, z, e < 3 && y > 24 || y < 8 ? B('quartz_bricks') : e === 3 && y > 24 || y === 8 ? B('chiseled_sandstone') : clair(x, y, z)); }); }
	// 2. onze pilastres, le mur de chaque peuple vu de l'intérieur
	SIGNATURES.forEach(([k, m], i) => { const a = -TAU / 4 + i / 11 * TAU; for (let y = 5; y < 149; y++) { if (y % 25 === 24 || y % 25 === 23) continue; const [x, z] = polar(a, dedans(y) - .2); p.set(x, y, z, y % 25 === 5 || y % 25 === 0 ? B(KIT[k].post) : B(m)); if (y % 25 === 12) p.set(x, y, z, B(KIT[k].ore)); } });
	// 3. l'escalier : il suit le mur, un tour par étage, par demi-marches
	ETAGES.forEach((y0, e) => { const y1 = e ? y0 + 24 : 24, sol = y0 - 1, H = y1 - sol, a0 = e * 1.9 + .55, sweep = TAU * (e ? .93 : .8);
		const w = e < 2 ? 3 : 2.4;
		for (let y = sol; y <= y1; y++) { /* la largeur suit le mur de chaque hauteur */ }
		anneau(p, -1, 24, (x, z, a, d) => { const t = mod(a - a0, TAU) / sweep; if (t > 1) return; const h = sol + .5 + t * H, y = Math.floor(h), r = Math.min(dedans(Math.max(5, y)), dedans(Math.min(149, y1 + 2))); if (d > r || d <= r - w) return;
			if (t * H < .5) return; const demi = h - y < .5, pose = Math.min(y, y1);
			p.set(x, pose, z, pose === y1 ? B('smooth_quartz') : demi ? slab('smooth_quartz') : B('smooth_quartz')); if (pose > sol + 1) p.set(x, pose - 1, z, slab('smooth_quartz', 1));
			for (let k = 1; k < 5; k++) if (pose + k <= y1 + 4) p.set(x, pose + k, z, 0); // on passe la tête, même à travers le plancher
			if (d <= r - w + 1 && pose > sol + 1 && pose < y1) { p.set(x, pose + 1, z, wall('quartz_bricks')); if (mod(Math.floor(t * 40), 8) === 0) p.set(x, pose + 2, z, B('lantern', 'lamp')); } });
		// garde-corps autour de la trémie
		if (e < 5) anneau(p, -1, dedans(y1 + 1), (x, z, a, d) => { const t = mod(a - a0, TAU) / sweep, r = dedans(y1 + 1); if (t > .8 && t < .985 && d <= r - w && d > r - w - 1.05) p.set(x, y1 + 1, z, wall('quartz_bricks')); });
	});
	// 4. deux colonnes d'eau dans du verre : celle de l'est monte, celle de l'ouest descend
	for (const [x0, up] of [[2, 1], [-2, 0]]) { for (let y = 4; y <= 152; y++) { const e = y % 25, porte = y === 5 || y === 6 || (y > 20 && y < 152 && (e === 0 || e === 1)) || y === 151 || y === 152;
		for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) { if (!a && !b) continue; const coin = a && b; if (y === 4) { p.set(x0 + a, y, b, B('quartz_bricks')); continue; } if (e === 24) { p.set(x0 + a, y, b, B('quartz_bricks')); continue; } p.set(x0 + a, y, b, coin ? (porte && b < 0 ? wall('quartz_bricks') : B('quartz_pillar')) : porte && b < 0 ? 0 : y > 150 ? 0 : B('glass')); }
		p.set(x0, y, 0, y === 4 ? MC(up ? 'soul_sand' : 'magma_block') : y === 152 ? 0 : MC(up ? 'bubble_column[drag=false]' : 'bubble_column[drag=true]')); }
		for (const y0 of ETAGES) p.set(x0, y0 - 1, -2, up ? B('sea_lantern') : B('pearlescent_froglight')); }
	// 5. lustres : un anneau d'or, des chaînes, une étoile d'améthyste
	ETAGES.forEach((y0, e) => { const top = e ? y0 + 22 : 22, y = top - (e ? 7 : 6), r = Math.min(6.4, dedans(y0 + 12) - 4.2); anneau(p, r - .75, r + .3, (x, z, a) => { p.set(x, y, z, slab('gold_block')); }); each(11, i => { const [x, z] = polar(i / 11 * TAU, r); p.set(x, y, z, or); p.set(x, y - 1, z, B('lantern', 'hang')); p.set(x, y + 1, z, MC('candle[candles=3,lit=true]')); }); each(4, i => { const [x, z] = polar(i / 4 * TAU + .78, r); for (let k = y + 1; k <= top; k++) p.set(x, k, z, B('iron_chain', 'chain')); }); });
	// 6. de la lumière partout, sans lampe visible : rien n'apparaît dans l'ombre et les fenêtres brillent dehors
	for (let y = 8; y < 148; y += 6) each(11, i => { const [x, z] = polar(i / 11 * TAU + TAU / 22, dedans(y) - .8), [u, v] = polar(i / 11 * TAU, dedans(y) * .55); p.add(x, y, z, MC('light[level=15]')); p.add(u, y, v, MC('light[level=15]')); });

	hall(p.at(0, 5, 0)); salleAccord(p.at(0, 25, 0)); archives(p.at(0, 50, 0)); chambreForte(p.at(0, 75, 0)); dortoir(p.at(0, 100, 0)); horlogerie(p.at(0, 125, 0)); clocher(p.at(0, 151, 0));
}
/** Pose un bloc contre le mur, à l'angle a, seulement si la case est libre et portée. */
function contreMur(p, a, r, y, b) { const [x, z] = polar(a, r); if (!p.get(x, y, z)) p.set(x, y, z, b); return [x, z]; }
function etagere(p, a0, a1, r, h) { anneau(p, r - 1.05, r, (x, z, a) => { const t = mod(a - a0, TAU); if (t > a1 - a0) return; for (let y = 0; y < h; y++) if (!p.get(x, y, z)) p.set(x, y, z, y % 4 === 3 ? B('birch_planks') : B('bookshelf')); if (!p.get(x, h, z)) p.set(x, h, z, slab('birch_planks')); }); }
function banc(p, x, y, z, d, n = 3, wood = 'birch_planks') { for (let i = 0; i < n; i++) p.set(x + (d & 1 ? 0 : i), y, z + (d & 1 ? i : 0), stair(wood, (d + 2) & 3)); }

// Le grand hall : on se réveille au milieu du cercle des douze ; Maud travaille à l'est, le Bassin attend à l'ouest
function hall(p) {
	const r = dedans(7); // sol : onze rayons vers les onze rues, et le douzième, blanc et vide
	anneau(p, -1, r, (x, z, a, d) => { const f = Math.abs(mod(a * 11 / TAU + .25 * 11 + .5, 1) - .5), k = Math.floor(mod(a * 11 / TAU + .25 * 11 + .5, 11)); p.set(x, -1, z, d < 5.2 ? (d > 4.2 ? B('amethyst_block') : B('white_concrete')) : d > r - 1.6 ? B('quartz_bricks') : f < .1 ? B(KIT[RING[k]].post) : Math.abs(d - 11) < .6 ? B('gold_block') : B((Math.floor(d) & 1) ? 'smooth_quartz' : 'calcite')); });
	place('apparition', p, 0, 0, 7, 0);
	// l'atelier de Maud
	const e = p.at(11, 0, 1); e.box(-2, 0, -4, -2, 0, 3, B('stripped_birch_wood')); e.box(-2, 0, -1, -2, 0, 0, 0); for (const z of [-4, 3]) { e.box(-2, 0, z, -2, 3, z, B('stripped_birch_wood')); } for (let z = -5; z <= 4; z++) for (let x = -3; x <= 1; x++) e.set(x, 4, z, slab(z & 1 ? 'white_wool' : 'blue_wool')); e.set(-2, 3, -1, B('lantern', 'hang'));
	e.set(-2, 1, -3, MC('candle[candles=1,lit=true]')); e.set(-2, 1, 2, MC('potted_azalea_bush'));
	for (const [x, z, b] of [[1, -3, MC('crafting_table')], [2, -2, MC('arcanum:recharge_table')], [2, -1, MC('smithing_table')], [2, 0, F('barrel', 0)], [2, 1, MC('barrel[facing=up]')], [2, 2, MC('barrel[facing=up]')], [1, 3, MC('arcanum:infusion_table')]]) e.set(x, 0, z, b);
	each(4, i => { e.set(3, 1, -2 + i, B('stripped_birch_wood')); e.set(2, 2, -2 + i, i & 1 ? fence('birch_planks') : MC('lightning_rod')); }); // les bâtons qu'elle répare
	place('maud', p, 11, 0, 0, 90); place('infusion', p, 12, 0, 4);
	// le Bassin des souvenirs, sous une arche fendue
	const b = p.at(-11, 0, 0); b.disc(0, 0, 3.4, -1, -1, B('smooth_quartz')); b.disc(0, 0, 3.4, 0, 0, (x, y, z) => Math.hypot(x, z) > 2.5 ? slab('smooth_quartz') : B('smooth_quartz')); b.disc(0, 0, 1.5, 1, 1, B('quartz_bricks')); b.set(0, 2, 0, MC('arcanum:memory_basin')); for (const z of [1, -1]) b.set(-1, 2, z, MC('amethyst_cluster[facing=up]')); place('bassin', p, -11, 2, 0);
	for (const s of [-1, 1]) { b.box(-1, 0, s * 4, 0, 4, s * 4, B('quartz_pillar')); b.set(-1, 5, s * 4, B('chiseled_sandstone')); }
	for (let z = -4; z <= 4; z++) { const y = 5 + Math.round(2.4 * Math.cos(z / 4 * 1.35)); if (z === 1) { b.set(-1, y, z, B('amethyst_block')); continue; } b.box(-1, y, z, 0, y, z, B('smooth_quartz')); }
	// bancs et plantes le long des rayons
	for (const s of [-1, 1]) { banc(p, s * 7 - 1, 0, 12, 0); p.set(s * 9 + 1, 0, 12, MC('potted_azalea_bush')); }
}
// La salle de l'Accord : douze sièges, un seul est blanc ; l'objet de mémoire de la tour est la chaise vide
function salleAccord(p) {
	const n = 12; anneau(p, 3.6, 5.3, (x, z) => p.set(x, 0, z, B('stripped_birch_wood', 'cube'))); anneau(p, 3.6, 5.3, (x, z) => { p.set(x, 0, z, slab('birch_planks', 1)); });
	const peuples = ['nom', ...RING]; each(n, i => { const a = -TAU / 4 + i / n * TAU, [x, z] = polar(a, 6.9), k = peuples[i], d = cote(a); p.set(x, 0, z, stair(k === 'nom' ? 'smooth_quartz' : { blancveille: 'deepslate_bricks', murval: 'stone_bricks', braseane: 'polished_blackstone_bricks', midi: 'red_sandstone', liesse: 'sandstone', cendreval: 'tuff_bricks', ondelune: 'prismarine_bricks', seve: 'oak_planks', marge: 'bricks', colossie: 'polished_andesite', brises: 'birch_planks' }[k], d)); if (k !== 'nom') { const [u, v] = polar(a, 4.7); p.set(u, 1, v, i & 1 ? MC('candle[candles=1,lit=true]') : 0); } });
	place('accord', p, 0, 0, 6); { const [x, z] = polar(TAU / 4, 7.6); p.set(x, 0, z, F('lectern', 0)); }
}
// Les archives d'Anselme : trois murs de livres, son bureau en désordre, des échelles
function archives(p) {
	const r = dedans(52); for (const [a, b] of [[.2, 1.5], [2, 3.4], [3.9, 5.1]]) etagere(p, a, b, r - 3.1, 9); for (const a of [.85, 2.7, 4.5]) { const [x, z] = polar(a, r - 4.4); each(9, y => p.add(x, y, z, F('ladder', (cote(a) + 2) & 3))); }
	const q = p.at(0, 0, 5); q.box(-2, 0, 0, 1, 0, 0, slab('dark_oak_planks', 1)); q.set(-3, 0, 0, B('dark_oak_planks')); q.set(2, 0, 0, F('lectern', 2)); q.set(-2, 1, 0, MC('candle[candles=3,lit=true]')); q.set(0, 1, 0, B('bookshelf')); q.set(-1, 0, 2, stair('dark_oak_planks', 2)); q.set(-3, 1, 0, MC('cartography_table')); each(5, i => { const [x, z] = polar(i * 1.7 + 3.5, 5.2); p.add(x, 0, z, i & 1 ? B('bookshelf') : slab('dark_oak_planks')); }); q.box(-3, -1, -1, 2, -1, 3, B('dark_oak_planks')); place('anselme', p, 0, 0, 6, 180); }
// La chambre forte : onze socles, un par gardien, qui se remplissent avec l'aventure
function chambreForte(p) {
	const r = dedans(77) - 4.2; each(11, i => { const a = -TAU / 4 + i / 11 * TAU, [x, z] = polar(a, r), k = RING[i]; p.set(x, 0, z, B(KIT[k].post)); p.set(x, 1, z, B(SIGNATURES[i][1])); place('socle_' + i, p, x, 2, z); const [u, v] = polar(a, r - 1); p.add(u, 0, v, slab('smooth_quartz')); }); anneau(p, -1, 2.2, (x, z) => { if (!p.get(x, 0, z)) p.set(x, 0, z, MC('purple_carpet')); }); place('coffre', p, 0, 0, 5); }
// L'étage des voyageurs : des lits, une table, une fenêtre
function dortoir(p) {
	const r = dedans(102) - 3.4; each(5, i => { const a = .5 + i * 1.18, [x, z] = polar(a, r - .6), [u, v] = polar(a, r - 2); p.add(x, 0, z, B('birch_planks')); p.add(u, 0, v, slab('white_wool')); p.add(x, 1, z, i & 1 ? MC('candle[candles=1,lit=true]') : MC('potted_poppy')); }); p.set(0, 0, 4, fence('birch_planks')); p.set(0, 1, 4, MC('white_carpet')); p.set(1, 0, 4, stair('birch_planks', 1)); p.set(-1, 0, 4, stair('birch_planks', 3)); place('dortoir', p, 0, 0, 5); }
// Le mécanisme de la cloche : deux grandes roues et les cordes de Tibalt
function horlogerie(p) {
	const roue = (y0, z0, R, m, m2) => { for (let a = -R - 1; a <= R + 1; a++) for (let b = -R - 1; b <= R + 1; b++) { const d = Math.hypot(a, b), t = Math.atan2(b, a) * 12 / TAU, dent = Math.abs(t - Math.round(t)) < .24; if (d <= R - .4 && (d > R - 1.6 || d < 1.2 || Math.abs(a) < .6 || Math.abs(b) < .6)) p.set(a, y0 + b, z0, B(d > R - 1.6 ? m : m2)); else if (dent && d <= R + .5 && d > R - .4) p.set(a, y0 + b, z0, B(m)); } };
	roue(9, 4, 5, 'gold_block', 'stripped_birch_wood'); roue(15, 5, 3, 'cut_copper', 'stripped_birch_wood'); for (const x of [-1, 1]) for (let y = 14; y < 24; y++) p.add(x, y, -3, B('iron_chain', 'chain')); p.add(4, 0, 3, MC('note_block')); p.add(4, 0, 4, MC('barrel[facing=up]')); }
// Le clocher ouvert : onze demi-arches d'or et la cloche ; Tibalt la regarde plutôt que les gens
function clocher(p) { place('tibalt', p, 0, 1, 6, 0); }
