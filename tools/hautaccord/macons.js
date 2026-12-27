'use strict';
// Les fossés des Rois-maçons (docs/histoire/ruines.md) : une ville entière de Murval. Une armée de pierre l'a traversée tout droit, de part
// en part : derrière elle, chaque mur porte la forme des soldats. Elle s'est arrêtée dans la dernière rue. L'axe i pointe vers Hautaccord.
const BOURG = 104, DONJON = 36, MVERS = Math.atan2(544, -352), RUE = 11, RANGS = 9; // rayon ; hauteur du dernier étage ; direction de la ville ; demi-largeur de la rue ; du soldat du milieu au dernier
neuf('=arcanum:spell_keeper[ruin=macons]', '=lectern[facing=south,has_book=true]', '=light[level=12]', '=arcanum:lookout_whistle');
function macons() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.murval, C = Math.cos(MVERS), S = Math.sin(MVERS), axe = (x, z) => [x * C + z * S, -x * S + z * C], sur = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)];
	const used = new Uint8Array(N * N);
	// 1. le sol : la grande rue pavée, les ruelles de terre, l'herbe revenue
	for (let x = -BOURG; x <= BOURG; x++) for (let z = -BOURG; z <= BOURG; z++) { const d = Math.hypot(x, z); if (d > BOURG) continue; const [i, j] = axe(x, z), rue = i > 0 && Math.abs(j) < RUE, u = noise(x + 300, 1, z + 300, 6, 8);
		for (let y = G - 3; y < G; y++) w.set(c + x, y, c + z, B(y < G - 1 ? 'stone' : 'dirt'));
		w.set(c + x, G, c + z, rue || d < 19 ? (Math.abs(j) > RUE - 1.2 && i > 18 ? B('polished_andesite') : k.ground(x + 300, 1, z + 300)) : u > .7 ? B('gravel') : u < .3 ? B('coarse_dirt') : u < .5 ? k.ground(x + 300, 1, z + 300) : B('grass_block'));
		if (d > 93 || d < 20 || i > 0 && Math.abs(j) < RUE + 1) used[(c + z) * N + c + x] = 1; }
	// 2. la ville d'avant : des maisons-tours serrées, tournées vers le donjon
	let n = 0; for (let r = 24; r < 90; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const x = Math.round(c + Math.cos(a) * r), z = Math.round(c + Math.sin(a) * r), W = 9 + hash(x, 2, z) % 2 * 2, D = 9 + hash(x, 3, z) % 2, A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(x, G, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -2; i <= W + 1 && ok; i++) for (let j = -3; j <= D + 1; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -1; i <= W; i++) for (let j = -3; j <= D; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; } HOUSE.murval(q, W, D, 1 + hash(x, 9, z) % 3, hash(x, 4, z) % 60); n++; }
	// 3. le rempart, et deux murs en travers de la marche
	for (let x = -BOURG; x <= BOURG; x++) for (let z = -BOURG; z <= BOURG; z++) { const d = Math.hypot(x, z), [i, j] = axe(x, z); let h = 0; if (d > 95.5 && d < 100.5) h = d > 99.4 || d < 96.6 ? 12 + ((Math.floor(Math.atan2(z, x) * 50) & 1) ? 1 : 0) : 11; else if (Math.abs(i + 26) < 1.9 && Math.abs(j) < 26) h = 9; if (!h) continue; if (d > 95 && i > 0 && Math.abs(j) < 5) continue; for (let y = 1; y <= h; y++) w.set(c + x, G + y, c + z, y < 4 ? k.base(x, y, z) : k.wall(x + 300, y, z + 300)); }
	// 4. la marche : cinq files, toujours les mêmes, et rien ne les arrête. Un trou en forme de soldat dans chaque mur
	for (let f = -2; f <= 2; f++) for (let i = -101; i < -10; i += .4) for (let u = -1.3; u <= 1.3; u += .3) { const [x, z] = sur(i, f * 5 + u), l = Math.abs(u); for (let y = 1; y <= 6; y++) if (y === 2 || y === 3 ? l < 1.35 : y < 5 ? l < .55 : Math.abs(u - .9) < .3) w.set(x, G + y, z, 0); if (l < .5) w.set(x, G, z, B(speck(x, 3, z) < .5 ? 'gravel' : 'coarse_dirt')); }
	// derrière eux, les toits n'ont pas tenu longtemps : ce qui surplombe la marche est tombé
	for (let x = -BOURG; x <= BOURG; x++) for (let z = -BOURG; z <= BOURG; z++) { const [i, j] = axe(x, z); if (i > -30 || Math.abs(j) > 15 || Math.hypot(x, z) > 95) continue; const top = G + 9 + Math.round(noise(x + 300, 7, z + 300, 9, 8) * 13); for (let y = top; y < G + 60; y++) w.set(c + x, y, c + z, 0); if (!w.get(c + x, G + 1, c + z) && speck(x, 6, z) < .12) w.set(c + x, G + 1, c + z, slab(speck(x, 7, z) < .5 ? 'stone_bricks' : 'cobblestone')); }
	// 5. le temps : plus une lampe, l'herbe, la mousse
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && /lantern|torch|froglight|candle|campfire/.test(s.name)) w.a[i] = /froglight/.test(s.name) ? B('stone_bricks') : 0; if (s && s.name === 'lit_glass') w.a[i] = 0; }
	for (let x = c - BOURG; x <= c + BOURG; x++) for (let z = c - BOURG; z <= c + BOURG; z++) { const s = STATES[w.get(x, G, z)]; if (s && s.name === 'grass_block' && !w.get(x, G + 1, z) && speck(x, 8, z) < .3) w.set(x, G + 1, z, B('short_grass', 'plant')); }
	tourMacons(p.at(c, G, c));
	const deg = Math.atan2(C, -S) * 180 / Math.PI; for (const [nom, i] of [['entree', 97], ['seuil', 88], ['porte', 15]]) place(nom, p, ...(([x, z]) => [x, G + 1, z])(sur(i, 0)), deg);
	console.log('maisons : ' + n + ' ; pièces ' + JSON.stringify(comptes)); return w;
}
/** Le donjon : un cube de pierre épais de trois à sept blocs, avec un puits rond à l'intérieur où tourne l'escalier. */
function tourMacons(p) {
	const R = 11, k = KIT.murval, E = DONJON;
	p.box(-R - 4, 1, -R - 4, R + 4, E + 30, R + 4, 0);
	for (let y = 0; y <= E; y++) { const e = y < 9 ? Math.ceil((9 - y) / 3) : 0; p.box(-R - e, y, -R - e, R + e, y, R + e, y < 5 ? k.base : k.wall); }
	for (let y = 1; y < E; y++) p.disc(0, 0, 8.4, y, y, 0);
	for (const [x, z] of [[-R, -R], [R, -R], [-R, R], [R, R]]) p.box(x, 1, z, x, E, z, B('polished_andesite'));
	for (const y of [12, 24]) p.shell(-R - 1, y, -R - 1, R + 1, y, R + 1, B('polished_andesite'));
	// le passage de l'armée : elle est sortie d'ici, face à Hautaccord
	const C = Math.cos(MVERS), S = Math.sin(MVERS); for (const v of [1, -1]) for (let q = 6; q < 24; q += .4) for (let u = -2.2; u <= 2.2; u += .4) for (let y = 1; y <= 6 - (Math.abs(u) > 1.4 ? 2 : Math.abs(u) > .8 ? 1 : 0); y++) p.set(Math.round(v * C * q - S * u), y, Math.round(v * S * q + C * u), 0);
	for (let y = 9; y < E - 3; y += 6) for (const s of [-5, 0, 5]) for (const [x, z, a, b] of [[s, -R, 0, 1], [s, R, 0, -1], [-R, s, 1, 0], [R, s, -1, 0]]) for (let i = -1; i < 8; i++) p.box(x + a * i, y, z + b * i, x + a * i, y + 2, z + b * i, 0);
	p.disc(0, 0, 8.6, E, E, B('stone_bricks')); p.box(0, 1, 0, 0, E - 1, 0, B('polished_andesite')); for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) p.box(x, 1, z, x, E - 1, z, k.wall);
	const m = E * 2, pas = .84, r0 = 5.6; for (let i = 0; i < m; i++) { const a0 = MVERS + 1.2 + (i - m) * pas / r0; for (let t = 0; t < pas * 1.35; t += .15) for (let r = 2.6; r < 8.3; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = (i >> 1) + 1; if (Math.abs(x) + Math.abs(z) < 2) continue; p.box(x, y + 1, z, x, Math.min(E, y + 4), z, 0); p.set(x, y, z, slab('stone_bricks', i & 1)); } if (i % 5 === 0) { const x = Math.round(Math.cos(a0) * 3), z = Math.round(Math.sin(a0) * 3), y = (i >> 1) + 4; if (!p.get(x, y, z)) p.set(x, y, z, MC('light[level=12]')); } }
	// en haut : des créneaux, et rien entre l'armée et ceux qui l'ont levée
	p.shell(-R - 1, E, -R - 1, R + 1, E, R + 1, B('stone_bricks')); p.shell(-R - 1, E + 1, -R - 1, R + 1, E + 1, R + 1, k.wall); p.shell(-R - 1, E + 2, -R - 1, R + 1, E + 2, R + 1, (x, y, z) => ((x + z) % 4 + 4) % 4 < 2 ? k.wall(x + 40, y, z + 40) : 0);
	const Y = E + 1; for (const [x, z] of [[-R, -R], [R, -R], [-R, R], [R, R]]) p.box(x, Y, z, x, Y + 3, z, B('polished_andesite'));
	const f = MVERS + Math.PI, x0 = Math.round(Math.cos(f) * 9), z0 = Math.round(Math.sin(f) * 9); p.box(x0 - 1, E, z0 - 1, x0 + 1, E, z0 + 1, B('polished_andesite')); p.set(x0, Y, z0, MC('arcanum:spell_keeper[ruin=macons]')); p.set(x0 + 3, Y, z0, MC('lectern[facing=south,has_book=true]'));
	p.set(x0 - 3, Y, z0, B('stripped_dark_oak_wood')); p.set(x0 - 3, Y + 1, z0, MC('arcanum:lookout_whistle'));
	place('coffre', p, x0, Y, z0); place('carnet', p, x0 + 3, Y, z0); place('perchoir', p, x0 - 3, Y + 1, z0); place('sommet', p, Math.round(C * 9), Y, Math.round(S * 9), Math.atan2(-C, S) * 180 / Math.PI);
}
