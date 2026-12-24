'use strict';
// Le nid des Fauconniers (docs/histoire/ruines.md) : un bourg de Braséane frappé par ses propres faucons. La rue vient de l'ouest,
// du côté de Hautaccord, et monte vers la volière au centre. Un seul geste, répété : un cratère rond, de plus en plus près de la tour.
const RUINE = 88, HAUT = 36; // rayon du lieu ; hauteur du dernier étage de la volière au-dessus de son sol
neuf('=tuff', '=light_gray_concrete_powder', '=light[level=10]', '=arcanum:falconer_perch', '=waxed_oxidized_copper_chest[facing=west]', '=lectern[facing=west,has_book=true]', '=short_dry_grass', '=vine', '=waxed_copper_lantern[hanging=true]', '=soul_lantern', '=iron_chain[axis=y]');
/** Le terrain monte doucement jusqu'au pied de la tour. */
const colline = (x, z) => G + Math.round(9 * soft(Math.max(0, Math.min(1, 1 - (Math.hypot(x, z) - 14) / 62))) + (Math.hypot(x, z) < 70 && Math.abs(z) > 6 ? (noise(x + 300, 0, z + 300, 15, 4) - .5) * 2.4 : 0));
/** Où ils sont tombés : [x, z, rayon], du premier au dernier. La rue d'abord, puis le bourg, en rond, toujours plus serré. */
const CHUTES = [[-79, 1, 6.5], [-61, -2, 6.5], [-46, 2, 6.5], [-34, -1, 6], [-24, 1, 5.5]];
for (const [d, n, de] of [[72, 5, .5], [54, 6, .25], [38, 7, .5], [26, 6, .5]]) for (let i = 0; i < n; i++) { const a = Math.PI + (i + de) / n * TAU; if (Math.abs(Math.sin(a) * d) > 9) CHUTES.push([Math.cos(a) * d, Math.sin(a) * d, 6.5 + speck(i, d, 3) * 2]); }

function fauconniers() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), h = (x, z) => colline(x, z), dalle = KIT.braseane.ground;
	const brule = mix([[MC('cracked_polished_blackstone_bricks'), 2], [B('blackstone' in LAYER ? 'blackstone' : 'polished_blackstone'), 3], [B('basalt' in LAYER ? 'basalt' : 'polished_basalt'), 2], [B('coarse_dirt'), 1]], 2);
	// 1. le lieu entier : sol, rue noire, rigoles éteintes
	for (let x = -RUINE; x <= RUINE; x++) for (let z = -RUINE; z <= RUINE; z++) {
		const d = Math.hypot(x, z); if (d > RUINE) continue; const y = h(x, z), e = Math.abs(z), rue = x < -10 && e < 6.6, cour = d < 20;
		for (let k = G - 3; k < y; k++) w.set(c + x, k, c + z, B(k < y - 2 ? 'stone' : 'dirt'));
		const usure = noise(x + 300, 1, z + 300, 5, 8), sol = rue ? (e < 4 ? (usure > .68 ? B('gravel') : dalle(x + 300, 3, z + 300)) : e < 5.6 ? B('polished_basalt') : B('polished_blackstone')) : cour ? (usure > .7 ? B('coarse_dirt') : dalle(x + 300, 3, z + 300)) : usure > .62 ? B('coarse_dirt') : usure < .3 ? B('gravel') : B('grass_block');
		w.set(c + x, y, c + z, sol); if (rue && e >= 4 && e < 5.2 && d > 22) { w.set(c + x, y, c + z, 0); w.set(c + x, y - 1, c + z, speck(x, 5, z) < .75 ? B('polished_basalt') : B('gravel')); }
	}
	// les maisons, serrées des deux côtés, puis derrière la tour
	const maisons = []; for (const x of [-73, -56, -39]) for (const s of [-1, 1]) maisons.push([x + s * 2, s * 15, s < 0 ? 2 : 0]);
	for (const x of [-60, -42, -24]) for (const s of [-1, 1]) maisons.push([x, s * 33, s < 0 ? 2 : 0]);
	for (const [x, z, r] of [[-4, -30, 2], [-4, 30, 0], [16, -30, 2], [16, 30, 0], [32, -14, 3], [32, 14, 3], [36, -36, 2], [36, 36, 0], [54, -14, 3], [54, 14, 3], [-6, -52, 2], [-6, 52, 0], [16, -54, 2], [16, 54, 0]]) maisons.push([x, z, r]);
	maisons.forEach(([x, z, r], i) => { const W = 9 + hash(i, 1, 4) % 3, D = 11 + hash(i, 2, 4) % 2, y = h(x, z); for (let a = -8; a <= 8; a++) for (let b = -8; b <= 8; b++) for (let k = Math.min(y, h(x + a, z + b)); k <= Math.max(y, h(x + a, z + b)); k++) w.set(c + x + a, k, c + z + b, k > y ? 0 : B(k < y ? 'polished_blackstone_bricks' : 'gravel'));
		maisonBraseane(p.at(c + x, y, c + z, r).at(-(W >> 1), 0, -(D >> 1)), W, D, hash(i, 3, 4) % 2, hash(i, 4, 4) % 60, i % 4); });
	voliere(p.at(c, h(0, 0), c));
	// 2. rejouer le sort : la même boule de feu partout ; 3. la matière touchée, noire et fendue, sur deux blocs
	const cendre = mix([[B('gravel'), 3], [MC('tuff'), 3], [MC('light_gray_concrete_powder'), 2]], 2);
	const chute = (x, y, z, r) => { const R = Math.ceil(r + 2); for (let i = -R; i <= R; i++) for (let j = -R; j <= R; j++) for (let k = -R; k <= R; k++) { const X = Math.round(c + x + i), Y = Math.round(y + k), Z = Math.round(c + z + j); if (Y <= G - 3 || Y >= YMAX) continue; const d = Math.hypot(i, j, k < 0 ? k * 1.5 : k) + (noise(X, Y, Z, 2.5, 5) - .5) * .9; if (d < r) w.set(X, Y, Z, 0); else if (d < r + 1.6 && w.get(X, Y, Z)) w.set(X, Y, Z, d < r + .8 ? brule(X, Y, Z) : cendre(X, Y, Z)); } };
	for (const [x, z, r] of CHUTES) { const y = h(Math.round(x), Math.round(z)); chute(x, y + 1.5, z, r); for (let a = 0; a < TAU; a += .12) { const q = r + 1.2 + speck(a * 50, r, 2) * 1.6, X = Math.round(c + x + Math.cos(a) * q), Z = Math.round(c + z + Math.sin(a) * q); if (speck(X, 9, Z) < .55 && Math.abs(Z - c) > 3) { let Y = y + 4; while (Y > G - 3 && !w.get(X, Y, Z)) Y--; if (Y < y + 3) w.set(X, Y + 1, Z, speck(X, 4, Z) < .5 ? slab('polished_blackstone_bricks') : brule(X, Y, Z)); } } }
	// 4. ce qui n'est plus porté tombe : cheminées coupées en biais, toits crevés, gravats au pied
	for (let x = -RUINE; x <= RUINE; x++) for (let z = -RUINE; z <= RUINE; z++) { const d = Math.hypot(x, z); if (d > RUINE || d < 16) continue; const y = h(x, z), coupe = y + 6 + noise(x + 300, 2, z + 300, 9, 12) * 15; let tombe = 0; for (let k = y + 1; k < y + 34; k++) { const b = w.get(c + x, k, c + z); if (!b) continue; if (k > coupe) { w.set(c + x, k, c + z, 0); tombe++; } } if (tombe > 2) { let k = y + 12; while (k > y && !w.get(c + x, k, c + z)) k--; if (speck(x, 6, z) < .5) w.set(c + x, k + 1, c + z, pick([B('cracked_stone_bricks' in LAYER ? 'polished_blackstone_bricks' : 'polished_blackstone_bricks'), slab('exposed_cut_copper'), B('bricks'), brule(x, k, z)], speck(x, 7, z))); } }
	// 5. le temps : plus un feu, le cuivre a verdi, l'herbe est revenue dans les cours
	const eteint = { lava: 'polished_basalt', magma: 'polished_basalt', '=magma_block': 'polished_basalt', lantern: 0, '=lava_cauldron': '=cauldron', '=waxed_copper_bulb[lit=true]': '=waxed_copper_bulb[lit=false]', '=campfire[lit=true]': '=campfire[lit=false]', lit_glass: '=gray_stained_glass', '=candle[candles=1,lit=true]': 0, '=candle[candles=3,lit=true]': 0, '=light[level=12]': 0, '=light[level=15]': 0, '=blast_furnace[facing=south,lit=true]': 'polished_blackstone_bricks', '=blast_furnace[facing=north,lit=true]': 'polished_blackstone_bricks' }, vieux = { cut_copper: 'exposed_cut_copper', exposed_cut_copper: 'weathered_cut_copper' };
	const eau = (x, y, z) => noise(x, y, z, 6, 21) > .42; for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (!s) continue; if (s.name in eteint) { const n = eteint[s.name]; w.a[i] = n ? (n[0] === '=' ? MC(n.slice(1)) : B(n)) : 0; } }
	for (let x = c - RUINE; x <= c + RUINE; x++) for (let z = c - RUINE; z <= c + RUINE; z++) for (let y = G; y < G + 70; y++) { const s = STATES[w.get(x, y, z)]; if (s && s.name in vieux && eau(x, y, z)) w.set(x, y, z, B(s.name === 'cut_copper' && noise(x, y, z, 4, 22) > .6 ? 'weathered_cut_copper' : vieux[s.name], s.shape, s.d, s.h)); if (s && s.name === 'grass_block' && !w.get(x, y + 1, z) && speck(x, 8, z) < .3) w.set(x, y + 1, z, B('short_grass', 'plant')); }
	// les abris : ce qu'il reste des toits de cuivre, d'un cratère à l'autre
	for (const [x, z] of [[-70, 4], [-54, -4], [-40, -4], [-29, 4]]) abri(p.at(c + x, h(x, 0), c + z), x);
	porche(p.at(c, h(0, 0), c)); sommet(p.at(c, h(0, 0) + HAUT, c), chute, h(0, 0) + HAUT);
	for (const [x, z] of CHUTES.slice(1, 4)) { let y = G + 14; while (!w.get(Math.round(c + x), y, Math.round(c + z))) y--; carcasse(p.at(Math.round(c + x), y + 1, Math.round(c + z))); }
	// le ciel entre par les niches : une lumière douce sur les marches
	for (let i = 0; i < HAUT * 2; i += 7) { const a = Math.PI * .62 + (i - HAUT * 2) * .82 / 8; for (const r of [7, 3]) { const X = Math.round(c + Math.cos(a) * r), Z = Math.round(c + Math.sin(a) * r), Y = h(0, 0) + (i >> 1) + 3; if (!w.get(X, Y, Z)) w.set(X, Y, Z, MC('light[level=10]')); } }
	place('entree', p, c - 84, h(-84, 0) + 1, c, -90); place('porte', p, c - 17, h(-17, 0) + 1, c, -90); console.log('chutes : ' + CHUTES.length + ', maisons : ' + maisons.length); return w;
}
/** Quatre poteaux et un toit de cuivre qui tient encore : le seul endroit où le ciel ne tombe pas. */
function abri(p, s) { p.box(-3, 1, -3, 3, 4, 3, 0); for (let x = -3; x <= 3; x++) for (let z = -3; z <= 3; z++) for (let y = 0; y > -5; y--) if (!p.get(x, y, z)) p.set(x, y, z, B('polished_blackstone_bricks')); for (const [x, z] of [[-3, -3], [3, -3], [-3, 3], [3, 3]]) p.box(x, 1, z, x, 4, z, wall('polished_blackstone_bricks')); p.box(-3, 5, -3, 3, 5, 3, B('exposed_cut_copper')); p.shell(-4, 5, -4, 4, 5, 4, (x, y, z) => speck(x + s, 2, z) < .72 ? slab('weathered_cut_copper') : 0); p.box(-1, 6, -1, 1, 6, 1, slab('exposed_cut_copper')); p.set(-2, 1, 2, MC('barrel[facing=up]')); }
/** Un faucon mort au fond de son trou. */
function carcasse(p) { p.set(0, 0, 0, B('weathered_cut_copper')); p.set(1, 0, 0, stair('exposed_cut_copper', 3)); p.set(-1, 0, 0, stair('exposed_cut_copper', 1)); p.set(0, 0, 1, slab('weathered_cut_copper')); p.set(0, 0, -1, MC('lightning_rod')); p.set(0, 1, 0, slab('exposed_cut_copper')); }

/** La volière : une tour ronde, cerclée de cuivre, percée de niches où les faucons dormaient. */
function voliere(p) {
	const R = 12, k = KIT.braseane, paroi = (x, y, z) => y % 9 === 0 ? B('cut_copper') : k.wall(x, y, z);
	for (let y = -8; y <= HAUT + 7; y++) { const e = y < 3 ? R + 1.6 - Math.max(0, y) * .4 : y > HAUT - 2 ? R + 1 : R; if (y < 0) p.disc(0, 0, e, y, y, B('polished_blackstone_bricks')); else { p.disc(0, 0, e, y, y, y === 0 ? (x, a, z) => (x + z) % 4 ? B('polished_blackstone') : B('polished_basalt') : 0); if (y) p.tube(0, 0, e - 2.2, e, y, y, paroi); } }
	for (let i = 0; i < 12; i++) { const a = i / 12 * TAU, C = Math.cos(a), S = Math.sin(a); for (let y = 0; y <= HAUT + 8; y++) p.set(Math.round(C * (R + 1.2)), y, Math.round(S * (R + 1.2)), B('polished_basalt')); // douze côtes
		for (let y = 7; y < HAUT - 4; y += 9) { const b = a + TAU / 24, X = Math.cos(b), Z = Math.sin(b); for (let r = R - 3; r < R + 2; r += .5) for (let q = 0; q < 3; q++) for (let t = -.09; t <= .09; t += .045) p.set(Math.round(Math.cos(b + t) * r), y + q, Math.round(Math.sin(b + t) * r), r < R - 1.6 || r > R - .6 ? 0 : MC('iron_bars')); p.set(Math.round(X * (R + 1)), y - 1, Math.round(Z * (R + 1)), slab('cut_copper', 1)); if ((i + y) % 3 === 0) p.set(Math.round(X * (R + 1)), y, Math.round(Z * (R + 1)), wall('polished_blackstone_bricks')); } }
	// l'escalier tourne contre le mur, une demi-marche à la fois ; au milieu, les perchoirs
	p.disc(0, 0, R - 2, HAUT, HAUT, B('polished_blackstone')); const pas = .82, r0 = 8, n = HAUT * 2; for (let i = 0; i < n; i++) { const a0 = Math.PI * .62 + (i - n) * pas / r0; for (let t = 0; t < pas * 1.3; t += .15) for (let r = 5.6; r < R - 2; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = (i >> 1) + 1; p.box(x, y + 1, z, x, Math.min(HAUT, y + 4), z, 0); p.set(x, y, z, slab('polished_blackstone_bricks', i & 1)); } }
	for (let i = 0; i < n; i += 6) { const a = Math.PI * .62 + (i - n) * pas / r0, x = Math.round(Math.cos(a) * 5), z = Math.round(Math.sin(a) * 5), y = (i >> 1) + 1; p.box(x, y, z, x, y + 1, z, wall('polished_blackstone_bricks')); if (i % 12 === 0) p.set(x, y + 2, z, MC('waxed_copper_bulb[lit=true]')); }
	p.box(0, 1, 0, 0, HAUT - 1, 0, B('polished_basalt')); for (let y = 6; y < HAUT - 3; y += 6) for (let i = -3; i <= 3; i++) { p.set(y % 12 ? i : 0, y, y % 12 ? 0 : i, i ? B('cut_copper') : B('polished_basalt')); if (Math.abs(i) === 3 && y !== 18) p.set(y % 12 ? i : 0, y + 1, y % 12 ? 0 : i, MC('lightning_rod')); }
	// la porte, vers la rue
	for (let x = -R - 4; x < -R + 4; x++) p.box(x, 1, -1, x, 4, 1, 0); for (const z of [-2, 2]) p.box(-R - 1, 1, z, -R - 1, 5, z, B('copper_block')); p.box(-R - 1, 5, -2, -R - 1, 5, 2, B('copper_block'));
}
function porche(p) { for (const z of [-4, 4]) p.box(-18, 1, z, -18, 4, z, wall('polished_blackstone_bricks')); p.box(-19, 5, -5, -13, 5, 5, (x, y, z) => x < -17 && speck(x, 1, z) < .4 ? slab('weathered_cut_copper') : B('exposed_cut_copper')); p.box(-18, 1, -3, -13, 4, 3, (x, y, z) => Math.abs(z) < 3 ? 0 : -1); }

/** En haut : plus de toit, une fenêtre ouverte sur la rue, et au loin tous les cratères en ligne. */
function sommet(p, chute, y) {
	for (let x = -15; x <= 15; x++) for (let z = -15; z <= 15; z++) for (let k = 1; k < 12; k++) if (k > 2.5 + (x + 13) * .32 + (noise(x + 40, 0, z + 40, 4, 9) - .5) * 5) p.set(x, k, z, 0); // le mur tombe en biais, du côté d'où ils viennent
	chute(-13, y + 7, 0, 8); // le dernier est entré par la fenêtre
	p.disc(0, 0, 9.4, 0, 0, (x, a, z) => p.get(x, 0, z) ? -1 : 0); for (const z of [-4, 4]) { p.box(-12, 1, z, -11, z < 0 ? 4 : 2, z, B('copper_block')); } p.box(-15, 1, -3, -10, 9, 3, 0); p.box(-15, 0, -3, -13, 0, 3, 0); p.box(-12, 1, -3, -12, 1, 3, slab('polished_blackstone_bricks')); // l'appui de la fenêtre
	p.set(6, 1, 0, MC('waxed_oxidized_copper_chest[facing=west]')); p.set(5, 1, 3, MC('lectern[facing=west,has_book=true]')); p.set(5, 1, -3, MC('arcanum:falconer_perch')); p.box(7, 1, -1, 7, 2, 1, B('polished_blackstone_bricks')); p.set(7, 3, 0, MC('waxed_copper_bulb[lit=true]'));
	place('coffre', p, 6, 1, 0); place('carnet', p, 5, 1, 3); place('perchoir', p, 5, 1, -3); place('sommet', p, 1, 1, -1, 90);
}
