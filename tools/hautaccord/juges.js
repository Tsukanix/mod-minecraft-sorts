'use strict';
// Le tribunal des Juges (docs/histoire/ruines.md) : une petite ville de la Marge, intacte jusqu'à un cercle tracé au couteau. Dedans, tout est
// haché en lignes droites, comme une page qu'on a rayée : les maisons, les bancs, la tour. L'axe x pointe vers Hautaccord ; on arrive par là.
const PRETOIRE = 96, SCEAU = 63, AUDIENCE = 40, LIGNES = 10, LIGNE_0 = 14, SAUF = [-3, 3, 0, -4, 2, 4, -2, -4, 3, 0]; // rayon ; le cercle ; le plancher du sommet ; les lignes de loi, depuis la tour ; où le mot « sauf » est écrit
neuf('=chest[facing=east]', '=lectern[facing=east,has_book=true]', '=light[level=12]', '=light[level=9]', '=arcanum:worn_eraser', '=white_carpet', '=red_concrete', '=black_concrete', '=barrel[facing=up]', '=candle[candles=3,lit=true]', '=podzol', '=iron_block');
function juges() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.marge, used = new Uint8Array(N * N), chene = B('dark_oak_planks'), bois = B('dark_oak_wood'), livres = B('bookshelf'), quartz = B('smooth_quartz'), nuit = B('crying_obsidian');
	const allee = (x, z) => x > 0 && Math.abs(z) < 7;
	// 1. le sol : la terre des bois sombres, les rues de brique, et l'allée
	for (let x = -PRETOIRE; x <= PRETOIRE; x++) for (let z = -PRETOIRE; z <= PRETOIRE; z++) { const d = Math.hypot(x, z); if (d > PRETOIRE) continue; for (let y = G - 3; y < G; y++) w.set(c + x, y, c + z, B('dirt'));
		const u = noise(x + 300, 1, z + 300, 9, 3); w.set(c + x, G, c + z, allee(x, z) ? (Math.abs(z) === 6 ? bois : B(speck(x, 2, z) < .75 ? 'mud_bricks' : 'bricks')) : d > 80 && u > .42 ? (u > .6 ? MC('podzol') : B('grass_block')) : k.ground(x + 300, 1, z + 300));
		if (d > 90 || d < 17 || x > 0 && Math.abs(z) < 21 && d < SCEAU + 3 || x > 0 && Math.abs(z) < 9 || Math.abs(d - SCEAU) < 1.6 && false) used[(c + z) * N + c + x] = 1; }
	// 2. la ville, entière d'abord
	let n = 0; for (let r = 21; r < 86; r += 2) for (let a = 0; a < TAU; a += 2.2 / r) { const X = Math.cos(a) * r, Z = Math.sin(a) * r, x = Math.round(c + X), z = Math.round(c + Z), W = 9 + hash(x, 2, z) % 3 * 2, D = 9 + hash(x, 3, z) % 2, cour = X > 0 && Math.abs(Z) < 34, A = cour ? 0 : Math.cos(a), Q = cour ? Math.sign(Z) : Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(x, G, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -2; i <= W + 1 && ok; i++) for (let j = -3; j <= D; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -2; i <= W + 1; i++) for (let j = -4; j <= D + 1; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; }
		HOUSE.marge(q, W, D, 1 + hash(x, 9, z) % 2, hash(x, 4, z) % 60); n++; }
	for (let i = 0; i < 26; i++) { const a = i / 26 * TAU + .1, r = 86 + hash(i, 1, 5) % 5, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); if (Math.abs(z) > 11 || x < 0) if (!w.get(c + x, G + 1, c + z)) tree(p, c + x, G + 1, c + z, 9 + i % 4, 'dark_oak_leaves', 'dark_oak_wood', 4, i); }
	// 3. le jugement : à l'intérieur du cercle, chaque ligne de cinq blocs a glissé d'un cran, et une fente la sépare de la suivante
	const cote0 = w.a.slice(), H = 60, lit = (x, y, z) => cote0[(y * N + z) * N + x], sceau = B('lit_glass');
	for (let x = -SCEAU; x <= SCEAU; x++) for (let z = -SCEAU; z <= SCEAU; z++) { const d = Math.hypot(x, z); if (d > SCEAU || d < 16 || x > 0 && Math.abs(z) < 21) continue; const l = Math.floor((x - LIGNE_0) / 5), fente = mod(x - LIGNE_0, 5) === 4, g = [0, 2, -1, 3, 1, 0, 2, -1, 1, 3][mod(l * 7 + (z > 0 ? 3 : 0), 10)], perdu = hash(l, z > 0 ? 1 : 2, 7) % 5 === 0 ? 9 : 99;
		for (let y = -3; y < H; y++) { let b = fente ? (y < -1 ? nuit : 0) : y - g < -3 ? B('dirt') : y - g > perdu + (speck(x, y, z) < .5 ? 1 : 0) ? 0 : lit(c + x, G + y - g, c + z); if (b === sceau) b = 0; w.set(c + x, G + y, c + z, b); }
		if (fente && speck(x, 1, z) < .22) w.set(c + x, G - 1, c + z, B('amethyst_block')); }
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (!s || !/lantern|candle|torch/.test(s.name)) continue; const x = i % N - c, z = Math.floor(i / N) % N - c; if (Math.hypot(x, z) < SCEAU) w.a[i] = 0; } // dedans, plus une lampe ; dehors, tout brûle encore
	// 4. le cercle : net, tracé d'un seul trait, avec ses vingt-quatre piliers, un par article
	for (let a = 0; a < TAU; a += .004) for (const r of [SCEAU, SCEAU + 1]) { const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); for (let y = 1; y < (Math.abs(z) < 9 && x > 0 ? 12 : 46); y++) w.set(c + x, G + y, c + z, 0); w.set(c + x, G, c + z, nuit); }
	each(24, i => { const a = (i + .5) / 24 * TAU, x = Math.round(c + Math.cos(a) * (SCEAU + .5)), z = Math.round(c + Math.sin(a) * (SCEAU + .5)), haut = 13 + [0, 5, 2, 8, 3, 6][i % 6], q = p.at(x, G, z); q.box(-1, 1, -1, 1, 2, 1, k.base); q.shell(-1, 3, -1, 1, 3, 1, slab('mud_bricks')); q.box(0, 3, 0, 0, haut, 0, bois); for (const [u, v] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { q.box(u, 4, v, u, haut - 3, v, livres); q.set(u, haut - 2, v, stair('dark_oak_planks', u ? (u > 0 ? 3 : 1) : v > 0 ? 0 : 2)); } if (i % 5 !== 2) { q.box(-1, haut + 1, -1, 1, haut + 1, 1, slab('dark_oak_planks')); q.set(0, haut + 1, 0, nuit); q.set(0, haut + 2, 0, quartz); } });
	// 5. les lames, encore plantées dans les fentes
	[[-1, -34, 13], [4, 36, 15], [-6, 40, 17], [-9, -26, 12], [7, -42, 13], [-4, -48, 14], [-10, 24, 13]].forEach(([l, z, large], i) => { const x = c + LIGNE_0 + l * 5 + 4; for (let u = -(large >> 1); u <= large >> 1; u++) { const bas = 1, haut = 20 + i % 3 * 4 - Math.round((u + (large >> 1)) * (i & 1 ? .8 : -.8)) + (i & 1 ? 0 : -10); for (let y = bas - 3; y < haut; y++) w.set(x, G + y, c + z + u, Math.abs(u) === large >> 1 || y >= haut - 1 ? nuit : y % 4 === 1 && Math.abs(u) < (large >> 1) - 1 && (u + y) % 5 ? B('black_concrete') : quartz); } });
	// 6. l'allée : dix lignes de loi, dix « sauf », et les bancs du public, chacun plus court que le précédent
	for (let l = 0; l < LIGNES; l++) { const x = LIGNE_0 + l * 5; for (let z = -5; z <= 5; z++) w.set(c + x + 4, G, c + z, nuit); for (let u = 1; u <= 3; u++) for (let v = -1; v <= 1; v++) w.set(c + x + u - 0, G, c + SAUF[l] + v, u === 2 && !v ? B('gold_block') : quartz); place('sauf_' + l, p, c + x + 2, G + 1, c + SAUF[l]);
		for (const s of [-1, 1]) { const long = 2 + l; for (let u = 0; u < long; u++) { const z = s * (9 + u); w.set(c + x + 2, G + 1, c + z, stair('dark_oak_planks', 1)); if (u === 0) w.set(c + x + 2, G + 2, c + z - s, 0); } w.set(c + x + 2, G + 1, c + s * 8, bois); w.set(c + x + 2, G + 2, c + s * 8, slab('dark_oak_planks')); if (long < 11) { w.set(c + x + 2, G + 1, c + s * (9 + long), quartz); w.set(c + x + 2, G + 2, c + s * (9 + long), slab('smooth_quartz')); } } }
	for (let x = SCEAU + 6; x < 90; x += 8) for (const s of [-1, 1]) lampPost(p, c + x, G + 1, c + s * 8, 'dark_oak_planks');
	tribunal(p.at(c, G, c, 1)); for (const [x, z] of [[40, 5], [24, -5], [56, -5]]) w.set(c + x, G + 1, c + z, MC('light[level=9]'));
	place('entree', p, c + 88, G + 1, c, 90); place('seuil', p, c + 13, G + 1, c, 90); console.log('maisons du tribunal : ' + n); return w;
}
/** La tour, porte vers -z : cinq étages de rayonnages, chacun coupé net et poussé de côté. L'escalier, lui, n'a pas bougé. */
function tribunal(p) {
	const E = AUDIENCE, k = KIT.marge, chene = B('dark_oak_planks'), bois = B('dark_oak_wood'), livres = B('bookshelf'), quartz = B('smooth_quartz'), nuit = B('crying_obsidian'), COUPES = [0, 8, 15, 22, 31, 41], PAS = [[0, 0], [2, 0], [-1, 1], [1, -2], [-2, 0]];
	const etage = y => { let i = 0; while (i < 4 && y >= COUPES[i + 1]) i++; return i; };
	p.disc(0, 0, 13, 0, 0, B('mud_bricks')); p.tube(0, 0, 12, 13.4, 0, 0, bois); p.box(-15, 1, -15, 15, 70, 15, 0);
	for (let y = 1; y <= E; y++) { const i = etage(y), [dx, dz] = PAS[i], bord = y === COUPES[i + 1] - 1 || y === COUPES[i] && i > 0, v = y - COUPES[i];
		for (let x = -13; x <= 13; x++) for (let z = -13; z <= 13; z++) { const d = Math.hypot(x, z), f = Math.hypot(x - dx, z - dz); if (d < 6.7 || f > (bord ? 10.7 : 9.8)) continue; const a = mod(Math.atan2(z - dz, x - dx) * 16 / TAU, 2), poteau = Math.abs(a - Math.round(a)) < .14 && Math.round(a) % 2 === 0; p.set(x, y, z, bord ? (y === COUPES[i] ? nuit : chene) : poteau && f > 8.6 ? bois : f > 8.8 && a > .5 && a < 1.5 ? (v % 4 === 0 ? chene : livres) : k.wall(x + 60, y, z + 60)); } }
	// les fenêtres, une ligne sur deux ; quelques-unes brûlent encore derrière les livres
	for (const y of [11, 18, 26, 34]) { const [dx, dz] = PAS[etage(y)]; each(8, i => { const a = (i * 2) / 16 * TAU + TAU / 16; for (let r = 6; r < 12; r += .4) for (let h = 0; h < 3; h++) { const x = Math.round(dx + Math.cos(a) * r), z = Math.round(dz + Math.sin(a) * r), d = Math.hypot(x, z); if (d < 6.7) continue; p.set(x, y + h, z, d < 7.8 ? B('lit_glass') : 0); } }); }
	// trois sceaux de cire sur la façade ; le dernier est brisé
	[[13, 3.4], [23, 3.9], [34, 3.4]].forEach(([cy, r], i) => { const [dx, dz] = PAS[etage(cy)]; for (let x = -5; x <= 5; x++) for (let y = -5; y <= 5; y++) { const d = Math.hypot(x, y); if (d > r || i === 2 && x + y > 1) continue; for (let z = -7; z > -11; z--) if (z + 0 > dz - 10) p.set(x + dx, cy + y, z, k.wall(x + 60, cy + y, z)); p.set(x + dx, cy + y, dz - 11, d < 1.2 ? quartz : Math.abs(d - r + .6) < .7 || x === 0 || y === 0 ? MC('red_concrete') : B('red_wool')); p.set(x + dx, cy + y, dz - 10, k.wall(x + 60, cy + y, 60)); } });
	// la porte et la salle du bas : les étagères des lois, toutes pleines
	p.disc(0, 0, 6.6, 0, 0, (x, y, z) => (x + z) & 1 ? chene : B('spruce_planks')); for (let x = -3; x <= 3; x++) for (let y = 1; y < 7; y++) for (let z = -12; z <= -6; z++) { const d = Math.hypot(x, Math.max(0, y - 3)); if (d < 2.7) p.set(x, y, z, 0); else if (d < 3.9 && z < -8) p.set(x, y, z, chene); } p.set(0, 7, -11, nuit); for (const s of [-1, 1]) { p.box(s * 4, 1, -11, s * 4, 5, -11, bois); p.set(s * 4, 6, -11, slab('dark_oak_planks')); }
	each(7, i => { const a = (i - 3) * .55 + TAU / 4, x = Math.round(Math.cos(a) * 6), z = Math.round(Math.sin(a) * 6); p.box(x, 1, z, x, 5, z, i % 2 ? bois : livres); }); p.set(0, 1, 0, fence('dark_oak_planks')); p.set(0, 2, 0, MC('white_carpet'));
	// l'escalier tourne contre les livres
	const m = E * 2, pas = .82, r0 = 4.5, a1 = -TAU / 4 - .9; for (let i = 0; i < m; i++) { const a0 = a1 + (i - m) * pas / r0, y = i >> 1; for (let t = 0; t < pas * 1.4; t += .15) for (let r = 3.2; r < 6.3; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), d = Math.hypot(x, z); if (d < 2.9 || d > 5.6) continue; p.box(x, y + 2, z, x, Math.min(E, y + 5), z, 0); p.set(x, y + 1, z, slab('dark_oak_planks', i & 1)); } }
	for (let y = 8; y < E - 2; y += 7) p.set(0, y, 0, B('iron_chain', 'chain')), p.set(0, y - 1, 0, B('lantern', 'hang')), p.set(0, y + 1, 0, chene), p.set(1, y - 2, 0, MC('light[level=12]'));
	const Y = E + 1; p.disc(0, 0, 9.6, E, E, (x, y, z) => { const a = p.get(x, y, z), d = Math.hypot(x, z); return d < 5.7 && d > 2.8 ? (a && STATES[a].shape ? a : -1) : (x + z) & 1 ? chene : B('spruce_planks'); });
	salleDuJuge(p, Y);
}
/** Le sommet : la salle d'audience, son dôme tranché, et le siège du juge, tranché lui aussi. */
function salleDuJuge(p, Y) {
	const k = KIT.marge, chene = B('dark_oak_planks'), bois = B('dark_oak_wood'), livres = B('bookshelf'), quartz = B('smooth_quartz'), nuit = B('crying_obsidian'), or = B('gold_block');
	p.tube(0, 0, 9.4, 10.8, Y - 1, Y - 1, nuit); p.tube(0, 0, 9, 10.4, Y, Y, k.wall); each(12, i => { const a = (i + .5) / 12 * TAU, x = Math.round(Math.cos(a) * 9.7), z = Math.round(Math.sin(a) * 9.7); p.box(x, Y, z, x, Y + 6, z, bois); }); p.tube(0, 0, 8.8, 11.2, Y + 7, Y + 7, chene); p.tube(0, 0, 10.4, 12, Y + 8, Y + 8, slab('dark_oak_planks')); for (let i = 3; i <= 9; i++) { const a = i / 12 * TAU; } // entre les poteaux, on voit toute la page
	const cuivre = (x, y, z) => { const a = Math.atan2(z, x) * 12 / TAU; return Math.abs(a - Math.round(a)) < .12 ? B('exposed_cut_copper') : noise(x + 60, y, z + 60, 4, 2) < .5 ? B('oxidized_cut_copper') : B('weathered_cut_copper'); };
	for (let y = 0; y <= 10; y++) { const haut = y > 4, dx = haut ? 3 : 0, dz = haut ? 1 : 0, r = Math.sqrt(Math.max(0, 1 - (y / 10.6) ** 2)) * 10; for (let x = -14; x <= 14; x++) for (let z = -14; z <= 14; z++) { const d = Math.hypot(x - dx, z - dz); if (d <= r && (d > r - 1.9 || y === 5 && d > r - 5 || y > 9)) p.set(x, Y + 8 + y, z, y === 5 ? nuit : cuivre(x - dx, y, z - dz)); } }
	p.box(3, Y + 18, 1, 3, Y + 21, 1, bois); p.set(3, Y + 22, 1, slab('dark_oak_planks')); // la hampe d'une balance : un seul plateau
	p.box(0, Y + 21, 1, 6, Y + 21, 1, chene); for (const x of [0]) { p.set(x, Y + 20, 1, B('iron_chain', 'chain')); p.set(x, Y + 19, 1, or); }
	// l'escalier arrive devant ; le banc de l'accusé, puis l'estrade
	p.box(-1, Y, -5, 1, Y + 2, -3, 0); p.box(-2, Y, 0, 2, Y, 0, 0);
	p.box(-6, Y, 6, 6, Y, 8, (x, y, z) => Math.hypot(x, z) < 9 ? bois : -1); for (let x = -5; x <= 5; x++) p.set(x, Y, 5, Math.abs(x) > 2 ? stair('dark_oak_planks', 0) : -1);
	p.box(-1, Y + 1, 8, 1, Y + 4, 8, livres); p.set(0, Y + 1, 7, stair('dark_oak_planks', 0)); for (const s of [-1, 1]) p.set(s, Y + 1, 7, chene); p.set(1, Y + 4, 8, 0); p.set(1, Y + 3, 8, stair('dark_oak_planks', 1)); p.set(0, Y + 4, 8, stair('dark_oak_planks', 1)); p.set(1, Y + 2, 7, quartz); // le dossier est tranché en biais, la lame est restée
	p.set(-4, Y + 1, 7, MC('chest[facing=east]')); p.set(4, Y + 1, 7, MC('lectern[facing=east,has_book=true]')); p.set(-6, Y, -4, chene); p.box(-7, Y, -3, -7, Y, 1, stair('dark_oak_planks', 3)); p.box(7, Y, -3, 7, Y, 1, stair('dark_oak_planks', 1));
	p.set(0, Y, 1, chene); p.set(-1, Y, 1, chene); p.set(1, Y, 1, chene); p.set(0, Y + 1, 1, MC('arcanum:worn_eraser')); p.set(-1, Y, 2, 0);
	for (const [x, z] of [[-6, 5], [6, 5]]) { p.set(x, Y, z, bois); p.set(x, Y + 1, z, MC('candle[candles=3,lit=true]')); } for (const [x, z] of [[-4, -2], [4, 2], [0, 5]]) if (!p.get(x, Y + 4, z)) p.set(x, Y + 4, z, MC('light[level=12]'));
	place('coffre', p, -4, Y + 1, 7); place('carnet', p, 4, Y + 1, 7); place('sommet', p, 0, Y, -6, 270); place('perchoir', p, 0, Y + 1, 1);
}
