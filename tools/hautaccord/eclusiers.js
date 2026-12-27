'use strict';
// Le port des Éclusiers (docs/histoire/ruines.md) : un port d'Ondelune très loin de la mer. Derrière la tour, quatre écluses montent vers le
// large, toutes ouvertes dans le même sens. Devant, la rue droite que la vague a prise, et prend encore. L'axe i pointe vers Hautaccord.
const PORT = 96, EVERS = Math.atan2(-656, 192), QUAI = 5, HALL = 5, CLOCHER_PORT = 38, RUELLE = 9, PORTES = [-20, -38, -56, -74]; // rayon ; direction de la ville ; hauteur des galeries, de la porte de la tour, du clocher ; demi-largeur de la rue ; les écluses
neuf('=arcanum:spell_keeper[ruin=eclusiers]', '=lectern[facing=south,has_book=true]', '=light[level=12]', '=light[level=9]', '=arcanum:table_for_two', '=sand', '=dead_brain_coral_block', '=dead_tube_coral_block', '=white_concrete', '=gravel');
function eclusiers() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.ondelune, C = Math.cos(EVERS), S = Math.sin(EVERS), axe = (x, z) => [x * C + z * S, -x * S + z * C], sur = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)];
	const used = new Uint8Array(N * N), lisse = t => { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }, bief = i => i > -20 ? 0 : 2 * Math.min(4, Math.floor((-i - 20) / 18) + 1); // chaque écluse monte de deux
	const haut = (x, z) => { const [i, j] = axe(x, z), d = Math.hypot(x, z), l = Math.abs(j), bord = 1 - lisse((d - 80) / 13); if (i > -13) return 0; if (l < 7.5) return Math.round(bief(i) * bord); const quai = bief(i) + 3, pente = 1 + 9 * lisse((-i - 12) / 66); return Math.round((l < 12 ? quai : pente + (quai - pente) * lisse((22 - l) / 10)) * bord * lisse((-i - 12) / 5)); };
	// 1. le sol : la rue lavée jusqu'à la pierre, le canal à sec, du sable partout où il n'y a plus de mer
	for (let x = -PORT; x <= PORT; x++) for (let z = -PORT; z <= PORT; z++) { const d = Math.hypot(x, z); if (d > PORT) continue; const [i, j] = axe(x, z), l = Math.abs(j), h = haut(x, z), u = noise(x + 300, 1, z + 300, 6, 8), s = speck(x, 1, z);
		for (let y = -3; y < h; y++) w.set(c + x, G + y, c + z, i < -12 && l < 13 ? k.base(x + 300, 3, z + 300) : B('stone'));
		const canal = i < -13 && l < 7.5; w.set(c + x, G + h, c + z, canal ? (u > .62 ? MC('sand') : u < .22 ? MC(s < .5 ? 'dead_brain_coral_block' : 'dead_tube_coral_block') : B('dark_prismarine')) : i > 0 && l < RUELLE ? (u > .72 ? MC('sand') : B(s < .5 ? 'prismarine_bricks' : s < .8 ? 'dark_prismarine' : 'tuff_bricks')) : i < -13 && l < 12 ? B('polished_tuff') : u > .6 ? MC('sand') : u < .26 ? MC('gravel') : u < .45 ? k.ground(x + 300, 1, z + 300) : B('grass_block'));
		if (d > 88 || d < 17 || i > 0 && l < 14 || i <= 0 && l < 15) used[(c + z) * N + c + x] = 1; }
	// 2. le port : le long de la rue, les maisons la regardent ; ailleurs, elles regardent la tour
	const toits = []; let n = 0; for (let r = 18; r < 88; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const X = Math.cos(a) * r, Z = Math.sin(a) * r, x = Math.round(c + X), z = Math.round(c + Z), W = 9 + hash(x, 2, z) % 3 * 2, D = 9 + hash(x, 3, z) % 2, [i, j] = axe(X, Z), v = Math.abs(j) < 34 ? EVERS + (j > 0 ? 1 : -1) * Math.PI / 2 : a, A = Math.cos(v), Q = Math.sin(v), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), h0 = haut(Math.round(X), Math.round(Z)), q = p.at(x, G + h0, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let e = -2; e <= W + 2 && ok; e++) for (let f = -3; f <= D + 1; f++) { const [g, m] = q.pos(e, f); if (used[m * N + g] || Math.abs(haut(g - c, m - c) - h0) > 3) { ok = 0; break; } } if (!ok) continue; for (let e = -2; e <= W + 2; e++) for (let f = -3; f <= D + 1; f++) { const [g, m] = q.pos(e, f); used[m * N + g] = 1; }
		for (let e = -1; e <= W; e++) for (let f = -1; f <= D; f++) for (let y = 0; y > -5 && !q.get(e, y, f); y--) q.set(e, y, f, k.base(e + 50, 1, f + 50));
		HOUSE.ondelune(q, W, D, 1 + hash(x, 9, z) % 2, hash(x, 4, z) % 60); toits.push([q, W, D, x, z]); n++; }
	// 3. la mer est passée : la ligne de sel, les murs crevés du côté de la rue, plus une lampe
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && /lantern|torch|froglight|candle|campfire/.test(s.name)) w.a[i] = /sea_lantern/.test(s.name) && !s.shape ? w.a[i] : 0; if (s && s.name === 'lit_glass') w.a[i] = 0; if (s && s.name === 'white_wool') w.a[i] = 0; }
	const mur = /calcite|diorite|tuff|prismarine/; for (let x = -PORT; x <= PORT; x++) for (let z = -PORT; z <= PORT; z++) { const d = Math.hypot(x, z); if (d > 90 || d < 16) continue; const [i, j] = axe(x, z), h = G + haut(x, z), s = STATES[w.get(c + x, h + 4, c + z)]; if (s && !s.shape && mur.test(s.name)) w.set(c + x, h + 4, c + z, MC('white_concrete'));
		if (i > 8 && Math.abs(j) < 19 && noise(x + 300, 4, z + 300, 4, 5) > .56) for (let y = 1; y < 4; y++) w.set(c + x, h + y, c + z, 0); const g = STATES[w.get(c + x, h, c + z)]; if (g && g.name === 'grass_block' && !w.get(c + x, h + 1, c + z) && speck(x, 8, z) < .25) w.set(c + x, h + 1, c + z, B('short_grass', 'plant')); }
	// des bateaux où il ne devrait pas y en avoir
	const barques = []; let b = 0; for (const [q, W, D, x, z] of toits) { if (hash(x, 6, z) % 4) continue; let y = 40; while (y > 4 && !q.get(W >> 1, y, D >> 1)) y--; coque((t, l) => q.pos(Math.round((W >> 1) + t), Math.round((D >> 1) + l)), w, q.oy + y, 5, hash(x, 7, z) & 1); barques.push([q, W, D, y]); b++; }
	ecluses(w, sur, bief); galeries(w, p, sur); tourEclusiers(p.at(c, G, c));
	const deg = Math.atan2(C, -S) * 180 / Math.PI; for (const [nom, i] of [['entree', 91], ['seuil', 88], ['vague', 12], ['large', 86]]) place(nom, p, ...(([x, z]) => [x, G + 1, z])(sur(i, 0)), deg);
	// 4. le fond de la mer est resté : des cuvettes vivantes, du corail blanchi, des éponges jusque sur les toits
	const passage = (i, l) => i > 0 && l < 5.5 || l < 10.6 && (i > 43 && i < 58 || i > 76) && i > 0, garde = Object.entries(LIEUX).filter(([n]) => n !== 'large').map(([, [x, , z]]) => [x, z]);
	fondDeMer(w, PORT - 4, { haut: (x, z) => Math.hypot(x, z) > PORT - 6 ? null : haut(x, z), libre: (x, z) => { const [i, j] = axe(x, z); return passage(i, Math.abs(j)) || garde.some(([a, b]) => Math.hypot(x - a, z - b) < 3.6); },
		cuvette: (x, z) => { const [i, j] = axe(x, z), l = Math.abs(j), d = Math.hypot(x, z); return d < 13 || d > 84 ? 0 : i < -13 ? (l < 7.5 ? .56 : .3) : l < 20 ? .4 : .33; },
		recif: (x, z) => { const [i, j] = axe(x, z), l = Math.abs(j); return i < -13 && l < 13 ? .62 : l < 24 ? .56 : .4; }, mur: (x, z) => { const [i, j] = axe(x, z), l = Math.abs(j); return l < 24 ? 1 : .75; } });
	for (const [q, W, D, y] of barques) cale((t, l) => q.pos(Math.round((W >> 1) + t), Math.round((D >> 1) + l)), w, q.oy + y, 5, W + D + y);
	console.log('maisons : ' + n + ' ; bateaux ' + b); return w;
}
/** Une barque de bois : sa place vient de {@code ou(le long, en travers)}. Le mât est couché ou debout. */
function coque(ou, w, y, R, mat = 1) {
	const set = (t, l, e, b) => { const [x, z] = ou(t, l); w.set(x, y + e, z, b); };
	for (let t = -R; t <= R; t += .4) { const e = 2.2 * Math.sqrt(1 - (t / (R + .6)) ** 2); for (let l = -e - .9; l <= e + .9; l += .4) { if (Math.abs(l) <= e) { set(t, l, 0, B('spruce_planks')); for (let u = 1; u < 4; u++) set(t, l, u, 0); } } }
	for (let t = -R - .6; t <= R + .6; t += .3) { const e = 2.2 * Math.sqrt(Math.max(0, 1 - (t / (R + .7)) ** 2)) + .8; for (const s of [-1, 1]) if (Math.abs(t) > R - 1 || e > 1) { set(t, s * e, 0, B('dark_oak_planks')); set(t, s * e, 1, Math.abs(t) > R - .8 ? B('dark_oak_planks') : B('spruce_planks', 'slab', 0, 0)); } }
	if (mat) { for (let u = 1; u < 8; u++) set(0, 0, u, fence('spruce_planks')); for (let u = 4; u < 8; u++) for (let l = 1; l < 8 - u + 1; l++) if (speck(l, u, y) < .75) set(0, l * .8, u, B('white_wool', 'flag', 1)); }
}
/** Quatre portes d'eau, à deux battants. Elles sont toutes ouvertes, et toutes vers la ville. */
function ecluses(w, sur, bief) {
	const set = (i, j, y, b) => { const [x, z] = sur(i, j); w.set(x, G + y, z, b); };
	for (const g of PORTES) { const L = bief(g - 1), bas = bief(g + 1);
		for (const s of [-1, 1]) { for (let i = g - 1.4; i <= g + 1.4; i += .4) for (let j = 8; j <= 11; j += .4) for (let y = bas; y <= L + 11; y++) set(i, s * j, y, y > L + 9 ? B('oxidized_cut_copper') : y === L + 4 ? B('prismarine_bricks') : (x, b, z) => KIT.ondelune.wall(x, b, z)); set(g, s * 9.5, L + 12, B('prismarine_bricks')); set(g, s * 9.5, L + 13, fence('spruce_planks')); set(g, s * 9.5, L + 14, B('gold_block', 'chain'));
			for (let t = 1.6; t < 9; t += .35) for (let y = bas + 1; y <= L + 7; y++) { const croix = Math.abs((y - bas) - t) < .8 || Math.abs((y - bas) - (9 - t)) < .8; set(g + t, s * (7.2 - t * .12), y, t < 2.2 || t > 8.4 || y === bas + 1 || y === L + 7 ? B('dark_prismarine') : croix ? B('oxidized_cut_copper') : speck(Math.round(t * 2), y, g) < .12 ? 0 : B('spruce_planks')); } }
		// ce qui reste de la passerelle, au-dessus
		for (let j = -8; j <= 8; j += .4) if (Math.abs(j) > 3.5) for (let i = g - .8; i <= g + .8; i += .4) set(i, j, L + 9, B('spruce_planks')); }
}
/** Les galeries, à la hauteur où l'eau montait le soir. Coupées en deux endroits par une barque, et une fois par rien du tout. */
function galeries(w, p, sur) {
	const set = (i, j, y, b) => { const [x, z] = sur(i, j); w.set(x, G + y, z, b); }, Y = QUAI;
	const pan = (i0, i1, s) => { for (let i = i0; i <= i1; i += .35) for (let j = 9.4; j <= 12.8; j += .35) { for (let y = 1; y < 4; y++) set(i, s * j, Y + y, 0); set(i, s * j, Y, B(j < 9.8 || j > 12.4 ? 'dark_prismarine' : 'spruce_planks')); if (j < 9.7 && Math.floor(i) % 5) set(i, s * j, Y + 1, fence('spruce_planks')); }
		for (let i = i0 + 1; i <= i1; i += 5) for (const j of [9.6, 12.6]) for (let y = 1; y < Y; y++) set(i, s * j, y, y === 4 ? MC('white_concrete') : B(y < 2 ? 'dark_prismarine' : 'prismarine_bricks')); };
	const marches = (i0, s, sens) => { for (let e = 0; e < Y; e++) for (let i = i0 + sens * e; Math.abs(i - i0 - sens * e) < 1; i += sens * .3) for (let j = 6.6; j <= 9.2; j += .3) { for (let y = 1; y <= e + 1; y++) set(i, s * j, y, B(y === e + 1 ? 'prismarine_bricks' : 'dark_prismarine')); for (let y = e + 2; y < e + 5; y++) set(i, s * j, y, 0); }
		for (let i = i0 + sens * 4; Math.abs(i - i0 - sens * 4) < 2.4; i += sens * .3) for (let j = 6.6; j <= 10; j += .3) { set(i, s * j, Y, B('prismarine_bricks')); for (let y = 1; y < 5; y++) set(i, s * j, Y + y, 0); } };
	pan(70, 84, 1); pan(52, 60, 1); pan(36, 50, -1); pan(17, 27, -1);
	for (const [i, s] of [[65, 1], [31.5, -1]]) coque((t, l) => sur(i + t, s * (11 + l)), w, G + Y, 6, 0);
	marches(84, 1, -1); marches(50.5, 1, 1); marches(50, -1, -1);
	// la dernière barque, en travers, de la galerie à la porte de la tour
	{ const [x0, z0] = sur(19, -10.5), dx = c - x0, dz = c - 9 - z0, L = Math.hypot(dx, dz); coque((t, l) => [Math.round(x0 + dx / 2 + dx / L * t - dz / L * l), Math.round(z0 + dz / 2 + dz / L * t + dx / L * l)], w, G + Y, L / 2 + .4, 0); }
	for (const [i, j] of [[66, 11], [40, -11], [24, -11]]) set(i, j, Y + 3, MC('light[level=9]'));
	// la table pour deux, au rez-de-chaussée, le long du chemin
	{ const [x, z] = sur(47, -15); for (let u = -2; u <= 2; u++) for (let v = -2; v <= 2; v++) { for (let y = 1; y < 4; y++) w.set(x + u, G + y, z + v, 0); w.set(x + u, G, z + v, B('spruce_planks')); } for (let y = 1; y < 4; y++) for (const u of [-3, 3]) for (let v = -2; v <= 2; v++) w.get(x + u, G + y, z + v) || (v & 1) || w.set(x + u, G + y, z + v, B('prismarine_bricks')); w.set(x, G + 1, z, MC('arcanum:table_for_two')); w.set(x - 1, G + 1, z, stair('spruce_planks', 3)); w.set(x + 1, G + 1, z, stair('spruce_planks', 1)); w.set(x, G + 3, z + 1, MC('light[level=12]')); place('perchoir', p, x, G + 1, z); }
}
/** Le clocher des éclusiers : au pied, la dernière porte d'eau ; au-dessus, la porte des gens ; en haut, la cloche qui l'a appelée. */
function tourEclusiers(p) {
	const R = 8, E = CLOCHER_PORT, k = KIT.ondelune, mur = grad(0, 26, [mix([[B('dark_prismarine'), 3], [B('prismarine'), 2]]), mix([[B('prismarine_bricks'), 2], [B('tuff_bricks'), 2]]), mix([[B('calcite'), 4], [B('diorite'), 2], [B('polished_tuff'), 1]])]);
	p.box(-R - 2, 1, -R - 2, R + 2, E + 40, R + 2, 0); p.box(-R - 1, 0, -R - 1, R + 1, 2, R + 1, k.base); p.box(-R, 1, -R, R, E, R, mur);
	for (const [a, b] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) { p.box(a * R, 1, b * R, a * (R + 1), E + 2, b * (R + 1), (x, y, z) => mur(x, y, z)); p.box(a * (R + 1), 1, b * (R + 1), a * (R + 1), E + 4, b * (R + 1), B('prismarine_bricks')); }
	for (const y of [4]) p.shell(-R, y, -R, R, y, R, MC('white_concrete')); for (const y of [14, 26, E]) p.shell(-R - 1, y, -R - 1, R + 1, y, R + 1, B('prismarine_bricks'));
	p.disc(0, 0, 5.6, HALL + 1, E - 1, 0);
	// fenêtres en ogive, vides
	for (let r = 0; r < 4; r++) { const u = p.at(0, 0, 0, r); for (const y of [16, 28]) for (const x of [-4, 4]) { u.box(x - 1, y, -R, x + 1, y + 5, -5, 0); u.box(x, y + 6, -R, x, y + 6, -5, 0); u.box(x - 2, y - 1, -R - 1, x + 2, y - 1, -R - 1, slab('prismarine_bricks', 1)); for (let e = 0; e < 6; e++) if (speck(x + r * 9, y + e, 3) < .4) u.set(x + (e % 3) - 1, y + e, -R + 1, B(e & 1 ? 'cyan_glass' : 'blue_glass')); } }
	// au pied : la porte d'eau, grande ouverte sur la rue
	p.box(-3, 1, -R - 1, 3, 4, -3, 0); p.box(-3, 0, -R - 1, 3, 0, -3, B('dark_prismarine')); p.box(-3, 1, -2, 3, 4, -2, (x, y, z) => (x + y) % 2 ? B('dark_prismarine') : B('oxidized_cut_copper')); for (const s of [-1, 1]) { p.box(s * 4, 1, -R - 5, s * 4, 4, -R - 1, (x, y, z) => y === 1 || y === 4 || z === -R - 5 ? B('dark_prismarine') : B('spruce_planks')); }
	// la porte des gens, par où arrive la barque
	p.box(-1, HALL + 1, -R - 2, 1, HALL + 3, -4, 0); p.box(-2, HALL, -R - 2, 2, HALL, -R - 1, B('prismarine_bricks')); p.set(0, HALL + 4, -R, 0); p.box(-1, HALL, -R, 1, HALL, -4, B('spruce_planks'));
	p.disc(0, 0, 5.6, HALL, HALL, (x, y, z) => (x + z) & 1 ? B('spruce_planks') : B('prismarine_bricks')); p.disc(0, 0, 1.2, HALL + 1, E - 1, B('prismarine_bricks')); p.disc(0, 0, 6.4, E, E, (x, y, z) => Math.round(Math.hypot(x, z)) % 3 ? B('polished_tuff') : B('prismarine_bricks'));
	const m = (E - HALL) * 2, pas = .82, r0 = 3.7, a1 = -Math.PI / 2 + 1; for (let i = 0; i < m; i++) { const a0 = a1 + (i - m) * pas / r0; for (let t = 0; t < pas * 1.4; t += .15) for (let r = 1.6; r < 5.5; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = HALL + (i >> 1) + 1; if (Math.hypot(x, z) <= 1.2) continue; p.box(x, y + 1, z, x, Math.min(E, y + 4), z, 0); p.set(x, y, z, slab('spruce_planks', i & 1)); } if (i % 6 === 0) { const x = Math.round(Math.cos(a0) * 3), z = Math.round(Math.sin(a0) * 3), y = HALL + (i >> 1) + 4; if (!p.get(x, y, z)) p.set(x, y, z, MC('light[level=12]')); } }
	p.box(-1, HALL + 1, -6, 1, HALL + 3, -4, 0);
	// le clocher ouvert : quatre piles, la grande cloche, une flèche de cuivre
	const Y = E + 1; for (let r = 0; r < 4; r++) { const u = p.at(0, 0, 0, r); u.box(-R, Y, -R, -R + 2, Y + 8, -R + 2, mur); u.box(-R + 3, Y, -R, R - 3, Y, -R, wall('prismarine_bricks')); for (const [e, h] of [[3, 6], [4, 7], [5, 8], [6, 8], [7, 8], [8, 8]]) for (const s of [-1, 1]) u.box(s * (R - e), Y + h, -R, s * (R - e), Y + 8, -R + 1, B('prismarine_bricks')); }
	p.shell(-R - 1, Y + 9, -R - 1, R + 1, Y + 9, R + 1, B('polished_tuff')); p.box(-R, Y + 9, -R, R, Y + 9, R, B('dark_prismarine')); p.hip(-R - 1, R + 1, Y + 10, -R - 1, R + 1, (x, a) => a % 4 === 3 ? 'weathered_cut_copper' : 'oxidized_cut_copper', { steep: 3 });
	p.box(0, Y + 7, 0, 0, Y + 8, 0, B('gold_block', 'chain')); p.disc(0, 0, 1.6, Y + 6, Y + 6, B('gold_block')); p.disc(0, 0, 2.2, Y + 5, Y + 5, B('gold_block')); p.disc(0, 0, 2.7, Y + 4, Y + 4, (x, y, z) => Math.hypot(x, z) > 1.4 ? B('gold_block') : 0); place('cloche', p, 0, Y + 4, 0);
	const x0 = -4, z0 = 5; p.set(x0, Y, z0, MC('arcanum:spell_keeper[ruin=eclusiers]')); p.set(4, Y, 5, MC('lectern[facing=south,has_book=true]')); place('coffre', p, x0, Y, z0); place('carnet', p, 4, Y, 5); const f = EVERS + Math.PI; place('sommet', p, Math.round(Math.cos(f) * 5), Y, Math.round(Math.sin(f) * 5), Math.atan2(-Math.cos(f), Math.sin(f)) * 180 / Math.PI);
}
