'use strict';
// Le puits des Puisatiers (docs/histoire/ruines.md) : un hameau de Haute-Sève dont tous les arbres penchent vers un trou. Une racine géante
// descend en spirale contre la paroi, et la tour, creusée dans le plus vieux tronc, se tient au bord. L'axe i pointe vers Hautaccord.
const HAMEAU = 96, PVERS = Math.atan2(-432, 496), TROU = 22, GUEULE = 27, BUTTE = 9, FOND = -7, CIME = 33; // rayon ; direction de la ville ; rayon du trou ; son centre sur l'axe ; hauteur du bord ; bas de la racine ; plancher du sommet
neuf('=arcanum:spell_keeper[ruin=puisatiers]', '=lectern[facing=south,has_book=true]', '=light[level=12]', '=light[level=9]', '=arcanum:child_watering_can', '=black_concrete', '=rooted_dirt', '=hanging_roots', '=dirt');
function puisatiers() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.seve, C = Math.cos(PVERS), S = Math.sin(PVERS), axe = (x, z) => [x * C + z * S, -x * S + z * C], sur = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)];
	const used = new Uint8Array(N * N), hx = C * GUEULE, hz = S * GUEULE, gueule = (x, z) => Math.hypot(x - hx, z - hz);
	const haut = (x, z) => { const t = Math.max(0, Math.min(1, 1 - (gueule(x, z) - TROU - 3) / 42)); return Math.round(BUTTE * t * t * (3 - 2 * t) + (t < 1 ? (noise(x + 300, 3, z + 300, 9, 4) - .5) * 1.6 * (1 - t) : 0)); };
	// 1. la butte, soulevée par les racines, et le trou : on voit la terre, puis la pierre, puis plus rien
	const mur = (x, y, z) => { const n = noise(x + 300, y * 2, z + 300, 5, 9); return n > .66 ? B('oak_wood') : y > G + 3 ? MC(n > .4 ? 'rooted_dirt' : 'dirt') : y > G - 5 ? B(n > .45 ? 'packed_mud' : 'stone') : B(n > .4 ? 'deepslate' : 'stone'); };
	for (let x = -HAMEAU; x <= HAMEAU; x++) for (let z = -HAMEAU; z <= HAMEAU; z++) { const d = Math.hypot(x, z); if (d > HAMEAU) continue; const g = gueule(x, z), [i, j] = axe(x, z), h = G + haut(x, z), bord = TROU + (noise(x + 300, 5, z + 300, 6, 2) - .5) * 1.6;
		if (g < bord) { w.set(c + x, 0, c + z, MC('black_concrete')); used[(c + z) * N + c + x] = 1; continue; }
		for (let y = 0; y <= h; y++) w.set(c + x, y, c + z, y < h - 3 || g < bord + 2.5 ? mur(x, y, z) : B('dirt'));
		const u = noise(x + 300, 1, z + 300, 6, 8), rue = i > 0 && Math.abs(j) < 4 + (noise(x + 300, 2, z + 300, 5, 3) - .5) * 2; w.set(c + x, h, c + z, rue ? B(u > .5 ? 'podzol' : 'coarse_dirt') : g < TROU + 7 ? MC('rooted_dirt') : k.ground(x + 300, 1, z + 300));
		if (d > 88 || g < TROU + 9 || d < 15 || i > 0 && Math.abs(j) < 7) used[(c + z) * N + c + x] = 1; }
	// 2. le hameau : chaque tronc habité penche vers le trou, et plus il est près, plus il penche
	let n = 0; for (let r = 30; r < 92; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const X = hx + Math.cos(a) * r, Z = hz + Math.sin(a) * r, x = Math.round(c + X), z = Math.round(c + Z), W = 9 + hash(x, 2, z) % 2 * 2, D = 9; if (Math.hypot(X, Z) > 84) continue;
		const A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(x, G + haut(Math.round(X), Math.round(Z)), z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -4; i <= W + 3 && ok; i++) for (let j = -4; j <= D + 3; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -4; i <= W + 3; i++) for (let j = -4; j <= D + 3; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; }
		const force = .42 * Math.max(.35, 1 - (r - 30) / 70), dx = -A * force, dz = -Q * force, [lx, lz] = [[dx, dz], [dz, -dx], [-dx, -dz], [-dz, dx]][rot];
		for (let i = -2; i <= W + 1; i++) for (let j = -2; j <= D + 1; j++) for (let y = -1; y > -6 && !q.get(i, y, j); y--) q.set(i, y, j, MC('rooted_dirt'));
		const biais = y => [Math.round(lx * Math.max(0, y - 3)), Math.round(lz * Math.max(0, y - 3))], q2 = Object.create(q); q2.set = (i, y, j, b) => { const [u, v] = biais(y); q.set(i + u, y, j + v, b); }; q2.get = (i, y, j) => { const [u, v] = biais(y); return q.get(i + u, y, j + v); };
		HOUSE.seve(q2, W, D, 1 + hash(x, 9, z) % 3, hash(x, 4, z) % 60); n++; }
	// 3. le temps : plus une lampe, l'herbe haute
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && /lantern|torch|froglight|candle|campfire/.test(s.name)) w.a[i] = /froglight/.test(s.name) ? B('oak_wood') : 0; if (s && s.name === 'lit_glass') w.a[i] = 0; }
	for (let x = -HAMEAU; x <= HAMEAU; x++) for (let z = -HAMEAU; z <= HAMEAU; z++) { if (Math.hypot(x, z) > HAMEAU || gueule(x, z) < TROU + 2) continue; const h = G + haut(x, z), s = STATES[w.get(c + x, h, c + z)]; if (s && s.name === 'grass_block' && !w.get(c + x, h + 1, c + z) && speck(x, 8, z) < .3) w.set(c + x, h + 1, c + z, B('short_grass', 'plant')); }
	tourPuits(p.at(c, G, c)); spirale(p.at(Math.round(c + hx), G, Math.round(c + hz)), haut);
	// l'arrosoir d'un enfant, au bord, à gauche de la racine
	{ const [x, z] = sur(GUEULE + TROU + 3, 5), y = G + haut(x - c, z - c); w.set(x, y, z, B('moss_block')); w.set(x, y + 1, z, MC('arcanum:child_watering_can')); place('perchoir', p, x, y + 1, z); }
	const deg = Math.atan2(C, -S) * 180 / Math.PI; for (const [nom, i] of [['entree', 90], ['seuil', GUEULE + TROU + 5]]) { const [x, z] = sur(i, 0), y = G + haut(x - c, z - c); w.set(x, y + 1, z, 0); w.set(x, y + 2, z, 0); place(nom, p, x, y + 1, z, deg); }
	place('gueule', p, c + hx, G + BUTTE, c + hz); place('fond', p, c + hx, 1, c + hz);
	console.log('maisons : ' + n); return w;
}
/** La tour : le tronc du premier puisatier, creux. On y entre par le trou, sous terre, et l'on monte dans le bois. */
function tourPuits(p) {
	const R = 7, C = Math.cos(PVERS), S = Math.sin(PVERS), bois = (x, y, z) => { const n = noise(x + 90, y * .35, z + 90, 3, 5); return n > .68 ? B('stripped_oak_wood') : n < .24 ? B('moss_block') : B('oak_wood'); };
	for (let y = -10; y <= CIME; y++) { const r = R + 3.4 * Math.exp(-Math.max(0, y - BUTTE) / 4) * (y >= BUTTE - 1 ? 1 : 0) + (y > CIME - 5 ? (y - CIME + 5) * .5 : 0); p.disc(0, 0, r + 1.2, y, y, (x, b, z) => { const a = Math.atan2(z, x); return Math.hypot(x, z) <= r * (1 + .1 * Math.sin(a * 5 + b * .1)) ? bois : -1; }); }
	for (let y = FOND + 1; y < CIME; y++) p.disc(0, 0, 5.4, y, y, 0);
	// une seule racine la retient : elle part du tronc, passe au-dessus du vide et mord l'autre bord
	for (let t = 0; t <= 1; t += .02) { const i = 6 + t * 15, j = -4 - t * 15, y = BUTTE + 5 - t * 5 + Math.sin(t * Math.PI) * 4; p.ball(C * i - S * j, Math.round(y), S * i + C * j, 2.1 - t * .6, bois); }
	each(6, i => { const a = PVERS + Math.PI + (i - 2.5) * .5; p.line(Math.cos(a) * 6, BUTTE + 3, Math.sin(a) * 6, Math.cos(a) * 14, BUTTE - 2, Math.sin(a) * 14, 1.2, bois); });
	// des fenêtres rondes, vers le trou et vers la forêt
	for (let y = BUTTE + 5; y < CIME - 4; y += 7) for (const s of [0, 1, -1]) { const a = PVERS + (y % 2 ? Math.PI : 0) + s * 1.05; for (let q = 4.5; q < 9; q += .4) for (let u = -1.4; u <= 1.4; u += .4) for (let v = -1; v <= 1; v++) if (Math.hypot(u, v) < 1.6) p.set(Math.cos(a) * q - Math.sin(a) * u, y + v, Math.sin(a) * q + Math.cos(a) * u, 0); }
	p.disc(0, 0, 6.4, CIME, CIME, (x, y, z) => (Math.round(Math.hypot(x, z)) & 1) ? B('stripped_oak_wood') : B('oak_wood')); p.disc(0, 0, 1.2, FOND + 1, CIME - 1, B('oak_wood'));
	const m = (CIME - FOND) * 2, pas = .8, r0 = 3.6; for (let i = 0; i < m; i++) { const a0 = PVERS + 1 + (i - m) * pas / r0; for (let t = 0; t < pas * 1.4; t += .15) for (let r = 1.6; r < 5.3; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = FOND + (i >> 1) + 1; if (Math.hypot(x, z) <= 1.2) continue; p.box(x, y + 1, z, x, Math.min(CIME, y + 4), z, 0); p.set(x, y, z, slab('oak_planks', i & 1)); } if (i % 6 === 0) { const x = Math.round(Math.cos(a0) * 3), z = Math.round(Math.sin(a0) * 3), y = FOND + (i >> 1) + 4; if (!p.get(x, y, z)) p.set(x, y, z, MC('light[level=12]')); } }
	p.disc(0, 0, 5.4, FOND, FOND, bois);
	// en haut : le cercle des puisatiers, et ce qui reste de la ramure
	const Y = CIME + 1; p.box(-12, Y, -12, 12, Y + 3, 12, 0); p.tube(0, 0, 7.4, 9.2, CIME, Y, (x, y, z) => y < Y || (x + z) % 3 ? bois : 0);
	each(7, i => { const a = PVERS + .45 + i * TAU / 7, l = 5 + i % 3 * 2; p.line(Math.cos(a) * 8, CIME, Math.sin(a) * 8, Math.cos(a) * (8 + l), Y + 5 + i % 2 * 3, Math.sin(a) * (8 + l), .8, bois); if (i % 2) p.ball(Math.cos(a) * (9 + l), Y + 6 + i % 2 * 3, Math.sin(a) * (9 + l), 2.2, (x, y, z) => speck(x, y, z) < .6 ? B('azalea_leaves') : -1); });
	const f = PVERS + Math.PI, x0 = Math.round(Math.cos(f) * 5), z0 = Math.round(Math.sin(f) * 5); p.set(x0, Y, z0, MC('arcanum:spell_keeper[ruin=puisatiers]')); const lx = Math.round(x0 - Math.sin(f) * 3), lz = Math.round(z0 + Math.cos(f) * 3); p.set(lx, Y, lz, MC('lectern[facing=south,has_book=true]'));
	place('coffre', p, x0, Y, z0); place('carnet', p, lx, Y, lz); place('sommet', p, Math.round(Math.cos(PVERS + 2.2) * 5), Y, Math.round(Math.sin(PVERS + 2.2) * 5), Math.atan2(-C, S) * 180 / Math.PI);
}
/** La racine : un tour et demi contre la paroi, du bord jusqu'au pied de la tour. De loin en loin, une racine pendante où se tenir. */
function spirale(p, haut) {
	const tour = 3 * Math.PI, bois = (x, y, z) => speck(x, y, z) < .2 ? B('moss_block') : speck(z, y, x) < .25 ? B('stripped_oak_wood') : B('oak_wood'), Y = a => BUTTE + (FOND - BUTTE) * Math.max(0, a - .15) / (tour - .15);
	for (let a = -.12; a <= tour + .15; a += .02) { const y = Y(Math.min(a, tour)), b = PVERS + a; for (let r = 17; r < 23.4; r += .4) { const x = Math.cos(b) * r, z = Math.sin(b) * r, e = Math.floor(y); p.box(x, e + 1, z, x, e + 4, z, 0); if (r > 17.6) { p.set(x, e - 1, z, bois); if (r > 19) p.set(x, e - 2, z, bois); } p.set(x, e, z, bois); } }
	// du bord à la racine, un seuil large ; au bout, la porte de la tour
	for (let r = TROU - 1; r < TROU + 6; r += .4) for (let j = -2; j <= 2; j += .5) { const x = Math.cos(PVERS) * r - Math.sin(PVERS) * j, z = Math.sin(PVERS) * r + Math.cos(PVERS) * j; p.set(x, BUTTE, z, B('oak_wood')); p.box(x, BUTTE + 1, z, x, BUTTE + 5, z, 0); }
	for (let r = 18; r < 27; r += .4) for (let j = -1.5; j <= 1.5; j += .5) { const b = PVERS + Math.PI, x = Math.cos(b) * r - Math.sin(b) * j, z = Math.sin(b) * r + Math.cos(b) * j; p.set(x, FOND, z, B('oak_wood')); if (r < 24) p.box(x, FOND + 1, z, x, FOND + 3, z, 0); }
	let n = 0; for (let a = .45; a < tour; a += .5) { const b = PVERS + a, x = Math.round(Math.cos(b) * 21), z = Math.round(Math.sin(b) * 21), y = Math.floor(Y(a)); p.box(x, y + 1, z, x, y + 5, z, B('stripped_oak_wood')); p.set(Math.round(Math.cos(b) * 20.2), y + 5, Math.round(Math.sin(b) * 20.2), MC('hanging_roots')); if (n % 2) p.set(Math.round(Math.cos(b) * 19), y + 4, Math.round(Math.sin(b) * 19), MC('light[level=9]')); place('racine_' + n++, p, Math.cos(b) * 19.6, y + 1, Math.sin(b) * 19.6); }
}
