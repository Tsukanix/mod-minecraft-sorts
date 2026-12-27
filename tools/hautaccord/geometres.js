'use strict';
// Le fort des Géomètres (docs/histoire/ruines.md) : un fort de Colossie, tranché d'un seul coup de part en part. On le dessine entier, puis
// deux coupes parallèles et penchées le séparent en trois morceaux, qui ont glissé l'un contre l'autre. Rien n'est cassé : tout est coupé, les
// murs, les maisons, les arbres, la règle du chemin et le nuage au-dessus. La ville est à l'est ; on entre par le sud.
const TRACE = 90, COUPOLE = 41, PENTE = .3, ECART = 1.6, GLISSE = [0, 6, -5]; // rayon ; plancher du sommet ; pente des coupes ; demi-largeur ; glissement de chaque morceau vers le sud
neuf('=arcanum:spell_keeper[ruin=geometres]', '=lectern[facing=south,has_book=true]', '=light[level=12]', '=light[level=14]', '=arcanum:split_ruler', '=stonecutter[facing=south]', '=white_carpet', '=gray_carpet', '=barrel[facing=up]');
/** Où passent les deux coupes à cette hauteur : à l'est, puis à l'ouest. */
const coupes = y => [5 + PENTE * (Math.max(y, 0) - 22), -5 + PENTE * (Math.max(y, 0) - 22)];
/** Le morceau de cette case : 0 à l'est, 1 au milieu, 2 à l'ouest, -1 dans une coupe. */
function morceau(x, y) { const [a, b] = coupes(y); return Math.abs(x - a) < ECART || Math.abs(x - b) < ECART ? -1 : x > a ? 0 : x > b ? 1 : 2; }
function geometres() {
	const e = new World(N, YMAX, N), p = e.at(0, 0, 0), k = KIT.colossie, used = new Uint8Array(N * N), os = B('bone_block'), pierre = B('polished_andesite'), bois = B('stripped_spruce_wood');
	const route = (x, z) => { const s = Math.abs(x - 7) < 5 && z > 12 ? x - 7 : 99, a = Math.atan2(z, x), d = Math.hypot(x, z); return s !== 99 ? s : d > 68 && d < 76 && a > .4 && a < 1.5 ? d - 72 : a > .36 && a < .5 && d > 71 ? (a - .43) * d : 99; };
	// 1. le sol : de l'herbe, des dalles de géant, et le tracé, encore net : des cercles, des axes, et le chemin, qui est une règle
	for (let x = -TRACE - 8; x <= TRACE + 8; x++) for (let z = -TRACE - 8; z <= TRACE + 8; z++) { const d = Math.hypot(x, z); if (d > TRACE + 7) continue; const u = noise(x + 300, 1, z + 300, 7, 8), s = route(x, z), cour = Math.max(Math.abs(x), Math.abs(z)) < 33;
		for (let y = G - 8; y < G; y++) e.set(c + x, y, c + z, B(y < G - 1 || cour ? 'stone' : 'dirt'));
		const trait = Math.abs(d - 28) < .6 || Math.abs(d - 56) < .6 || Math.abs(z) < .6 && Math.abs(x) > 16 || Math.abs(Math.abs(x) - Math.abs(z)) < .6 && d > 28 && d < 57;
		e.set(c + x, G, c + z, s !== 99 ? (Math.abs(s) > 3.6 ? pierre : s > 0 && z % 2 === 0 && s > (z % 10 === 0 ? 0 : 2) ? B('dark_oak_planks') : bois) : trait ? os : cour ? k.ground(x + 300, 1, z + 300) : u > .72 ? B('gravel') : u > .62 ? B('andesite') : B('grass_block'));
		if (d > 80 || s !== 99 || Math.max(Math.abs(x), Math.abs(z)) < 45) used[(c + z) * N + c + x] = 1; }
	// 2. les maisons des tailleurs, sur des chaises de géant ; des arbres
	let n = 0; for (let r = 48; r < 80; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const x = Math.round(c + Math.cos(a) * r), z = Math.round(c + Math.sin(a) * r), W = 9 + hash(x, 2, z) % 2 * 2, D = 9 + hash(x, 3, z) % 2, A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(x, G, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -3; i <= W + 2 && ok; i++) for (let j = -5; j <= D + 2; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -3; i <= W + 2; i++) for (let j = -5; j <= D + 2; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; } if (hash(x, 5, z) % 5 === 0) tree(p, x, G + 1, z, 9, 'oak_leaves', 'spruce_wood', 4, x); else HOUSE.colossie(q, W, D, 1, hash(x, 4, z) % 60); n++; }
	const q = p.at(c, G, c); enceinteFort(q); tourFort(q); outils(q); nuage(q);
	for (let i = 0; i < e.a.length; i++) { const s = STATES[e.a[i]]; if (s && s.name === 'lit_glass') e.a[i] = B('glass'); }
	// 3. le trait : il ne s'est pas arrêté au bord de la pierre
	const w = new World(N, YMAX, N); for (let x = -TRACE; x <= TRACE; x++) for (let z = -TRACE; z <= TRACE; z++) { if (Math.hypot(x, z) > TRACE) continue; for (let y = -8; y < 130; y++) { const m = morceau(x, y); if (m < 0 && y > -5) { w.set(c + x, G + y, c + z, 0); continue; } w.set(c + x, G + y, c + z, e.get(c + x, G + y, c + z - (m < 0 ? 0 : GLISSE[m]))); } }
	const t = w.at(c, G, c); // de quoi ressortir de la tranchée ; elle est interrompue sous la tour
	for (const X of [...new Set(coupes(0))]) for (const z of [-70, -44, -24, 24, 44, 70]) { let g = Math.floor(X); while (morceau(g, 0) < 0) g--; for (let y = -4; y <= 0; y++) t.set(g + 1, y, z, F('ladder', 1)); }
	escalierFort(t); for (const [nom, x, z] of [['entree', Math.round(Math.cos(.43) * 84), Math.round(Math.sin(.43) * 84)], ['seuil', 7, 58], ['porte', 7, 19]]) place(nom, t, x, 1, z, 180);
	console.log('maisons : ' + n); return w;
}
/** L'enceinte : un carré, de vrais créneaux de géant, quatre tours d'angle, et une porte dont personne n'atteint la poignée. */
function enceinteFort(p) {
	const w = KIT.colossie.wall, pierre = B('polished_andesite'), M = 36, H = 13;
	for (const r of [0, 1, 2, 3]) { const q = p.at(0, 0, 0, r); q.box(-M, 1, M - 3, M, H, M, w); q.box(-M, H, M - 4, M, H, M + 1, pierre); q.box(-M, 1, M + 1, M, 2, M + 1, pierre);
		for (let x = -M + 7; x < M - 5; x += 6) { if (r === 0 && Math.abs(x - 7) < 8) continue; q.box(x, 1, M + 1, x + 1, H - 3, M + 2, B('andesite')); q.box(x, H - 2, M + 1, x + 1, H - 1, M + 1, stair('polished_andesite', 0, 1)); q.box(x + 3, 6, M - 3, x + 3, 9, M, 0); }
		for (let x = -M + 6; x < M - 6; x += 5) q.box(x, H + 1, M - 1, x + 2, H + 3, M, w); // un créneau, trois hommes debout
	}
	for (const x of [-M, M]) for (const z of [-M, M]) { const q = p.at(x, 0, z); q.disc(0, 0, 7, 0, 20, w); q.disc(0, 0, 5, 1, 20, 0); for (const y of [7, 14, 20]) q.tube(0, 0, 5, 7.8, y, y, pierre); each(8, i => { const a = i * TAU / 8 + .39; q.box(Math.cos(a) * 7.4, 1, Math.sin(a) * 7.4, Math.cos(a) * 7.4, 20, Math.sin(a) * 7.4, B('andesite')); }); q.disc(0, 0, 5, 20, 20, B('spruce_planks')); q.cone(0, 0, 9, 21, 13, B('spruce_planks'), .95); q.tube(0, 0, 8.4, 9.3, 21, 21, B('stripped_spruce_wood')); }
	const q = p.at(7, 0, 36); q.box(-9, 1, -5, 9, 19, 2, w); q.box(-10, 19, -6, 10, 20, 3, pierre); for (const s of [-1, 1]) { q.box(s * 9, 1, 2, s * 7, 18, 3, pierre); q.box(s * 9, 21, -4, s * 6, 24, 1, w); } q.box(-2, 21, -2, 2, 24, 1, w);
	for (let x = -5; x <= 5; x++) for (let y = 1; y < 15; y++) if (Math.hypot(x, Math.max(0, y - 9)) <= 5.3) { q.box(x, y, -5, x, y, 2, 0); if (x < 0) q.box(x, y, -4, x, y, -4, y % 5 === 2 ? B('iron_block') : B(x === -1 ? 'dark_oak_planks' : 'spruce_planks')); } // un battant fermé, l'autre parti
	q.box(-3, 1, -4, -3, 2, -4, B('dark_oak_planks', 'plate', 2)); for (const x of [-6, 6]) for (let y = 14; y < 19; y++) q.set(x, y, 3, B('iron_chain', 'chain')), q.set(x, 13, 3, B('lantern', 'hang')); // la petite porte, dans la grande
}
/** La tour, entière : c'est la coupe qui la rend intéressante. */
function tourFort(p) {
	const w = KIT.colossie.wall, pierre = B('polished_andesite'), R = 13, E = COUPOLE, bois = B('stripped_spruce_wood');
	p.box(-R - 7, 1, -R - 11, R + 7, 62, R + 11, 0); p.box(-R, 0, -R, R, E, R, (x, y, z) => Math.max(Math.abs(x), Math.abs(z)) > 11 ? w(x + 60, y, z + 60) : y === 0 ? B('andesite') : 0);
	for (const y of [13, 27, E]) { p.box(-11, y, -11, 11, y, 11, (x, y, z) => mod(x, 4) === 0 ? bois : B('spruce_planks')); p.shell(-R - 1, y, -R - 1, R + 1, y, R + 1, pierre); p.box(-11, y - 1, -11, 11, y - 1, 11, (x, y, z) => mod(z, 5) === 2 ? B('spruce_wood') : 0); }
	for (const r of [0, 1, 2, 3]) { const q = p.at(0, 0, 0, r); for (const x of [-13, -7, 7, 12]) { q.box(x, 1, R + 1, x + 1, E + 1, R + 1, B('andesite')); q.box(x, 1, R + 2, x + 1, 5, R + 2, pierre); q.set(x, 6, R + 2, stair('polished_andesite', 0)); q.set(x + 1, 6, R + 2, stair('polished_andesite', 0)); }
		for (const y of [4, 17, 31]) for (const x of [-4, 3]) { if (y === 4 && r === 0) continue; q.box(x - 1, y, R - 1, x + 1, y + 6, R, 0); q.box(x - 1, y, R - 1, x + 1, y + 6, R - 1, B('glass')); q.box(x, y, R, x, y + 6, R, B('spruce_wood')); q.box(x - 2, y - 1, R + 1, x + 2, y - 1, R + 1, slab('polished_andesite', 1)); q.box(x - 2, y + 7, R + 1, x + 2, y + 7, R + 1, stair('polished_andesite', 0, 1)); }
		q.box(-R - 1, E + 1, R, R + 1, E + 1, R + 1, w); for (let x = -13; x < 12; x += 5) q.box(x, E + 2, R, x + 2, E + 4, R + 1, w); }
	for (const x of [-R, R]) for (const z of [-R, R]) p.box(x - 1, E, z - 1, x + 1, E + 7, z + 1, pierre);
	// la porte, au sud, dans le morceau de l'est
	p.box(4, 1, 11, 10, 8, 14, (x, y, z) => Math.hypot(x - 7, Math.max(0, y - 5)) <= 3.4 ? 0 : -1); p.box(3, 9, 14, 11, 9, 14, pierre);
}
/** Ce qu'ils avaient de trop grand : une équerre dressée, un ciseau planté, un bloc à moitié taillé. */
function outils(p) {
	for (let i = 0; i < 26; i++) { p.box(-31, i + 1, -24, -30, i + 1, -23, B(i % 4 === 3 ? 'bone_block' : 'stripped_spruce_wood')); if (i < 22) p.box(-29 + i, 1, -24, -29 + i, 2, -23, B(i % 4 === 3 ? 'bone_block' : 'stripped_spruce_wood')); p.box(-30 + i * .84, 26 - i, -24, -29 + i * .84, 26 - i, -23, B('spruce_planks')); } // l'équerre, dans la coupe
	p.line(24, 1, -24, 20, 18, -24, 1.4, B('iron_block')); p.line(20, 18, -24, 18, 26, -24, 2.1, B('spruce_wood')); p.disc(18, -24, 2.8, 26, 28, B('iron_block')); // le ciseau
	p.box(-30, 1, 14, -18, 10, 26, (x, y, z) => x + z > -2 - (10 - y) * .5 + 6 ? -1 : KIT.colossie.wall(x, y, z)); p.box(-31, 0, 13, -17, 0, 27, B('polished_andesite')); each(4, i => p.box(-30 + i * 3, 11, 14, -30 + i * 3, 11, 14 + 8 - i * 3, B('bone_block', 'cube')));
	for (const [x, z] of [[24, 16], [26, 24]]) { p.box(x, 1, z, x + 3, 1, z + 1, B('spruce_planks')); p.set(x, 2, z, MC('stonecutter[facing=south]')); p.set(x + 3, 2, z, MC('white_carpet')); p.set(x + 2, 2, z + 1, B('lantern', 'lamp')); crates(p, x - 3, 1, z); }
}
/** Un nuage carré, comme ils le sont ici. Il passait par là. */
function nuage(p) { const b = B('white_wool'); for (let x = -34; x <= 42; x++) for (let z = -26; z <= 24; z++) { const u = noise((x + 200) >> 2, 3, (z + 200) >> 2, 2.6, 4) - Math.hypot(x - 14, z * 1.25) / 58; if (u > .02) p.box(x, 66, z, x, u > .16 ? 70 : 68, z, b); } }
/** Le chemin, dessiné après la coupe : chaque morceau a son escalier, et plus aucun n'est en face du suivant. Entre eux, le jeu fait glisser la pierre (ruin/SlidingCut). */
function escalierFort(p) {
	const E = COUPOLE, Y = E + 1, pierre = B('polished_andesite'), sol = B('spruce_planks'), garde = wall('polished_andesite'), marche = (x0, x1, y, z) => { p.box(x0, y + 1, z, x1, y + 4, z, 0); p.box(x0, y, z, x1, y, z, stair('spruce_planks', 0)); p.box(x0, y - 1, z, x1, y - 1, z, B(z % 4 ? 'spruce_planks' : 'stripped_spruce_wood')); };
	// d'abord la place où la pierre glisse, libre d'un bout à l'autre
	p.box(1, 13, -9, 3, 16, 8, 0); p.box(-5, 27, -4, -2, 30, 6, 0);
	// morceau de l'est : du sol à treize
	p.box(9, 13, -4, 11, 13, 8, 0); for (let i = 0; i < 13; i++) marche(9, 11, i + 1, 8 - i); p.box(4, 13, -11, 11, 13, -5, sol); p.box(8, 14, -4, 8, 14, 8, garde);
	for (let z = -11; z <= 11; z++) p.set(4, 14, z, z >= -9 && z <= -6 ? 0 : garde); p.box(4, 13, -9, 4, 13, -6, pierre);
	// morceau du milieu : de treize à vingt-sept
	p.box(-1, 27, 3, 0, 27, 16, 0); for (let i = 0; i < 14; i++) marche(-1, 0, i + 14, 16 - i); p.box(-1, 27, -5, 4, 27, 2, sol); p.box(1, 28, 3, 1, 28, 16, garde);
	for (let z = -5; z <= 17; z++) { p.set(0, 14, z, z >= 5 && z <= 8 || p.get(0, 14, z) ? (z >= 5 && z <= 8 ? 0 : -1) : garde); if (z !== 2 || 1) p.set(-1, 28, z, z >= -4 && z <= -1 || z > 1 ? (z > 2 ? -1 : 0) : garde); } p.box(0, 13, 5, 0, 13, 8, pierre); p.box(-1, 27, -4, -1, 27, -1, pierre);
	p.box(-1, 28, 0, -1, 28, 1, garde); p.box(-3, 14, 5, 0, 17, 8, 0);
	// morceau de l'ouest : de vingt-sept au sommet
	p.box(-11, E, -9, -9, E, 4, 0); for (let i = 0; i < 14; i++) marche(-11, -9, i + 28, 4 - i); p.box(-8, Y, -9, -8, Y, 5, garde); p.box(-11, Y, 5, -9, Y, 5, garde);
	for (let z = -16; z <= 6; z++) p.set(-6, 28, z, z >= 3 && z <= 6 ? 0 : garde); p.box(-6, 27, 3, -6, 27, 6, pierre); p.box(-11, 27, 5, -7, 27, 6, sol);
	// en haut : le bord de la coupe, la table à dessin, et ce qu'on y a laissé
	for (let z = -16; z <= 6; z++) { let x = 2; while (morceau(x, E) !== 2) x--; p.set(x, Y, z, garde); }
	p.box(-6, Y, -13, -3, Y, -13, B('spruce_planks')); for (const x of [-6, -3]) p.set(x, Y, -13, B('stripped_spruce_wood')); p.set(-5, Y + 1, -13, MC('arcanum:split_ruler')); p.set(-3, Y + 1, -13, B('lantern', 'lamp')); p.set(-6, Y + 1, -13, MC('white_carpet')); p.set(-1, Y, -13, MC('arcanum:spell_keeper[ruin=geometres]')); p.set(-9, Y, -13, MC('lectern[facing=south,has_book=true]'));
	p.box(-6, E, -3, -2, E, 1, B('bone_block')); p.box(-5, E, -2, -3, E, 0, B('andesite')); // le dernier tracé, au sol
	for (const [x, y, z] of [[8, 5, 0], [6, 17, -8], [-3, 17, 12], [2, 31, 0], [-8, 31, -8], [-8, 31, 3], [-4, Y + 4, -8], [2, 17, 0]]) p.add(x, y, z, MC('light[level=14]')); for (const [x, y, z] of [[5, 1, -10], [8, 1, -10], [6, 14, -10], [-5, 14, 16], [3, 28, 12], [-8, 28, -14]]) { p.set(x, y, z, MC('barrel[facing=up]')); p.set(x, y + 1, z, B('lantern', 'lamp')); }
	place('coffre', p, -1, Y, -13); place('carnet', p, -9, Y, -13); place('perchoir', p, -5, Y + 1, -13); place('sommet', p, -4, Y, -10, 180); place('palier_0', p, 7, 1, 9); place('palier_1', p, 6, 14, -8); place('palier_2', p, -1, 14, 7); place('palier_3', p, 1, 28, -3); place('palier_4', p, -7, 28, 5); place('glisse', p, 0, 0, 0);
}
