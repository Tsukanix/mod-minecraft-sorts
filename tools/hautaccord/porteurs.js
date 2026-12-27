'use strict';
// La ville des Porte-lumière (docs/histoire/ruines.md) : une ville blanche, et au milieu la colonne du zénith qui est tombée. Tout ce qui
// regardait le centre a fondu suivant un seul grand cône. Il reste les ombres des habitants, brûlées dans le sol, la tête vers le dehors. Elles
// raccourcissent en approchant. Hautaccord est au nord : on arrive de là. Autour de la tour, la place de verre, où la lumière revient
// (ruin/TurningShadows) : les pierres debout y sont rangées pour que l'ombre de chacune aille toucher la suivante.
const LUEUR = 96, VERRE = 45, FLAMBEAU = 50; // rayon ; bord de la place ; plancher du sommet
neuf('=arcanum:spell_keeper[ruin=porteurs]', '=lectern[facing=north,has_book=true]', '=light[level=13]', '=light[level=15]', '=arcanum:smoked_glasses', '=ochre_froglight[axis=y]', '=white_stained_glass', '=gray_concrete', '=light_gray_concrete', '=black_concrete');
/** Le cône : au-dessus de cette hauteur, tout a fondu. */
const fonte = (x, z) => { const d = Math.hypot(x, z); return (d - 41) * .55 + (noise(x + 300, 7, z + 300, 5, 4) - .5) * 3; };
/** Les pierres debout de la place : six files de trois, du bord vers la tour, en tournant. */
function pierresDebout() { const l = []; for (let f = 0; f < 6; f++) { const a = -TAU / 4 + f * TAU / 6, e = .87; let x = Math.cos(a) * 40 - Math.sin(a) * 1.5, z = Math.sin(a) * 40 + Math.cos(a) * 1.5; for (let i = 0; i < 3; i++) { l.push([Math.round(x), Math.round(z)]); const b = a + Math.PI + (i ? .43 : -.43); x += Math.cos(b) * 10.5; z += Math.sin(b) * 10.5; } } return l; }
/** Une ombre : les pieds vers la lumière, la tête au loin. l : longueur ; k : largeur. */
function ombre(t, x0, z0, l, noir, k = 1) { const d = Math.hypot(x0, z0), C = x0 / d, S = z0 / d; for (let x = -l - 3; x <= l + 3; x++) for (let z = -l - 3; z <= l + 3; z++) { const u = (x * C + z * S) / l, v = Math.abs(-x * S + z * C) / k; if (u < 0 || u > 1) continue; const plein = u < .4 ? v > .45 && v < 1.75 : u < .74 ? v < 2 + (u > .66 ? .6 : 0) || v < 3 && u > .44 && u < .7 && v > 2.4 : u < .79 ? v < .8 : Math.hypot((u - .895) / .105, v / 1.7) < 1; if (plein) t.set(Math.round(x0 + x), 0, Math.round(z0 + z), noir); } }
function porteurs() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), t = w.at(c, G, c), used = new Uint8Array(N * N), blanc = B('white_concrete'), lisse = B('smooth_quartz'), craie = B('calcite'), verre = MC('white_stained_glass'), noir = MC('gray_concrete');
	const route = (x, z) => z < 0 && Math.abs(x) < 5 || Math.abs(Math.hypot(x, z) - 51.5) < 6;
	// 1. le sol : blanc près de la tour, puis l'herbe reprend ; la place est vitrifiée, avec les six cercles de la colonne
	for (let x = -LUEUR; x <= LUEUR; x++) for (let z = -LUEUR; z <= LUEUR; z++) { const d = Math.hypot(x, z); if (d > LUEUR) continue; const u = noise(x + 300, 1, z + 300, 7, 8);
		for (let y = -8; y < 0; y++) t.set(x, y, z, B(y < -1 ? 'stone' : d < 80 ? 'calcite' : 'dirt'));
		t.set(x, 0, z, d < VERRE ? (Math.abs(d - Math.round(d / 7.5) * 7.5) < .55 ? craie : lisse) : route(x, z) ? (d > 57 && Math.abs(x) > 3 || Math.abs(d - 57) < .6 ? craie : lisse) : d + u * 34 < 92 ? (u > .55 ? craie : lisse) : B(u > .7 ? 'calcite' : 'grass_block'));
		if (d < 58 || d > 88 || route(x, z)) used[(c + z) * N + c + x] = 1; }
	// 2. la ville : des maisons lisses, et douze tours pour que le cône se voie de loin
	const tours = []; for (let i = 0; i < 12; i++) { const a = -TAU / 4 + (i + .5) / 12 * TAU, r = i & 1 ? 78 : 74; tours.push([Math.round(Math.cos(a) * r), Math.round(Math.sin(a) * r), 25 + hash(i, 3, 5) % 9]); }
	for (const [x, z, h] of tours) { for (let i = -6; i <= 6; i++) for (let j = -6; j <= 6; j++) used[(c + z + j) * N + c + x + i] = 1; t.box(x - 5, 1, z - 5, x + 5, h, z + 5, blanc); t.box(x - 4, 1, z - 4, x + 4, h - 1, z + 4, 0); for (let y = 7; y < h; y += 7) t.box(x - 4, y, z - 4, x + 4, y, z + 4, lisse); t.box(x - 6, h + 1, z - 6, x + 6, h + 1, z + 6, lisse);
		for (const r of [0, 1, 2, 3]) { const q = t.at(x, 0, z, r); for (const k of [-3, 2]) q.box(k, 5, 5, k + 1, h - 4, 5, (X, y) => y % 7 > 4 || y % 7 === 0 ? -1 : 0); q.box(-1, 1, 5, 0, 3, 5, 0); for (const k of [-5, 5]) q.box(k, 1, 6, k, h, 6, lisse); } }
	let n = 0; for (let r = 60; r < 88; r += 2) for (let a = 0; a < TAU; a += 2 / r) { const x = Math.round(c + Math.cos(a) * r), z = Math.round(c + Math.sin(a) * r), W = 9 + hash(x, 2, z) % 2 * 2, D = 9 + hash(x, 3, z) % 2, A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(x, G, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -1; i <= W && ok; i++) for (let j = -2; j <= D; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -2; i <= W + 1; i++) for (let j = -3; j <= D + 1; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; } HOUSE.nom(q, W, D, 1 + hash(x, 9, z) % 3, hash(x, 4, z) % 60); n++; }
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && s.name === 'lit_glass') w.a[i] = B('glass'); }
	// 3. la fonte : un seul cône ; ce qui reste a coulé, et le bord est du verre
	for (let x = -LUEUR; x <= LUEUR; x++) for (let z = -LUEUR; z <= LUEUR; z++) { const d = Math.hypot(x, z); if (d > LUEUR || d < VERRE) continue; const h = Math.max(1, Math.floor(fonte(x, z))); let coupe = 0; for (let y = 46; y > h; y--) if (t.get(x, y, z)) { t.set(x, y, z, 0); coupe = 1; }
		if (!coupe) continue; let y = h; while (y > 0 && !t.get(x, y, z)) y--; if (y > 0) { t.set(x, y, z, speck(x, 5, z) < .6 ? verre : lisse); if (y < h && speck(x, 6, z) < .5) t.set(x, y + 1, z, slab('smooth_quartz')); }
		for (let k = 1; k < 4; k++) { const X = Math.round(x + x / d * k), Z = Math.round(z + z / d * k); if (y > 2 && !t.get(X, y - k, Z) && speck(x, 8, z) < .4) { let g = y - k; while (g > 0 && !t.get(X, g, Z)) t.set(X, g--, Z, speck(x, 8, z) < .2 ? lisse : blanc); break; } } } // les coulures vont vers le dehors
	// 4. la porte de la ville, entière : la lumière est passée dessous
	for (const s of [-1, 1]) t.box(s * 6, 1, -86, s * 9, 17, -83, blanc); t.box(-9, 14, -86, 9, 17, -83, blanc); t.box(-10, 18, -87, 10, 18, -82, lisse); for (let x = -5; x <= 5; x++) for (let y = 10; y < 14; y++) if (Math.hypot(x, y - 8.5) > 5.4) t.box(x, y, -86, x, y, -83, blanc);
	// 5. les ombres : elles suivent la rue et le cercle ; chacune a la longueur de sa distance
	for (const [x, z] of [[1, -77], [-3, -63], [2, -48]]) ombre(t, x, z, Math.hypot(x, z) * .2, noir, .85);
	for (let i = 0; i < 15; i++) { const a = -TAU / 4 + (i + 1) / 16 * TAU, r = 47 + i % 2; ombre(t, Math.cos(a) * r, Math.sin(a) * r, r * .2, noir, .95); }
	// 6. la place : les pierres debout, usées du côté de la lumière
	pierresDebout().forEach(([x, z], i) => { const h = 6 + i % 3; t.disc(x, z, 2.6, 1, 1, slab('smooth_quartz')); t.disc(x, z, 1.5, 1, h, (X, y) => y === h ? lisse : blanc); t.set(x, h + 1, z, slab('smooth_quartz')); place('pierre_' + i, t, x, 1, z); });
	for (const [x, z] of [[-9, -36], [12, -33], [-28, 12], [26, 16], [4, 34]]) ombre(t, x, z, Math.hypot(x, z) * .12, MC('light_gray_concrete'), .5);
	flambeau(t);
	for (let a = 0; a < 12; a++) t.add(Math.round(Math.cos(a / 12 * TAU) * 54), 4, Math.round(Math.sin(a / 12 * TAU) * 54), MC('light[level=13]'));
	for (const [nom, x, z] of [['entree', 0, -90], ['porte', 0, -80], ['bord', 0, -47], ['pied', 0, -14]]) place(nom, t, x, 1, z, 180);
	place('centre', t, 0, 1, 0); console.log('maisons : ' + n); return w;
}
/** La tour : une bougie, avec sa coulure, et dedans la lumière qui n'est jamais tout à fait partie. */
function flambeau(t) {
	const E = FLAMBEAU, blanc = B('white_concrete'), lisse = B('smooth_quartz'), feu = MC('ochre_froglight[axis=y]'), verre = MC('white_stained_glass'), R = 10.3, TOURS = 3.125, PAS = 16, A0 = -TAU / 4 + .5;
	t.disc(0, 0, 13, 1, E + 24, 0); t.disc(0, 0, R, 0, 0, lisse);
	const coule = a => { const u = noise(Math.cos(a) * 9 + 40, 3, Math.sin(a) * 9 + 40, 2.2, 6); return 10 + u * 40; };
	anneau(t, 8.2, R, (x, z) => t.box(x, 1, z, x, E, z, blanc));
	anneau(t, R, 12.2, (x, z, a, d) => { const l = coule(a) * (d > 11.3 ? .55 : 1); for (let y = E; y > E - l; y--) t.set(x, y, z, blanc); if (l * (d > 11.3 ? 1 : 0) > 21) t.set(x, Math.ceil(E - l) - 1, z, slab('smooth_quartz', 1)); }); // la cire a coulé dehors
	anneau(t, 8.8, 12.2, (x, z, a, d) => { const h = Math.round(1 + noise(Math.cos(a) * 9 + 80, 5, Math.sin(a) * 9 + 80, 2, 7) * 6 - (d > R ? 2 : 0)); if (h > 0) t.box(x, E + 1, z, x, E + h, z, h > 4 ? lisse : blanc); }); // le bord du haut
	// le cœur : quatre fentes de feu
	anneau(t, -1, 4.6, (x, z, a, d) => { t.box(x, 1, z, x, E, z, d > 3.6 && (Math.abs(x) < 1 || Math.abs(z) < 1) ? feu : blanc); });
	anneau(t, -1, 4.6, (x, z, a, d) => t.box(x, 1, z, x, 3, z, d > 2.5 ? blanc : feu));
	// l'escalier s'enroule autour, par demi-marches
	anneau(t, 4.6, 8.2, (x, z, a, d) => { const f = mod(a - A0, TAU) / TAU; for (let k = 0; f + k <= TOURS; k++) { const h = (f + k) * PAS, y = Math.floor(h); if (h < .4) continue; if (h > E - .01) { t.set(x, E, z, lisse); continue; } t.set(x, y, z, h - y < .5 ? slab('smooth_quartz') : lisse); if (y > 1) t.set(x, y - 1, z, slab('smooth_quartz', 1)); } });
	// le plancher du haut, ouvert là où l'escalier arrive
	anneau(t, -1, 8.8, (x, z, a, d) => { const f = mod(a - A0, TAU) / TAU, dedans = d > 4.6 && d <= 8.2, h = (f + (f < TOURS % 1 ? 3 : 2)) * PAS; if (dedans && h > E - 4 && h <= E - .01) { t.set(x, E, z, 0); return; } t.set(x, E, z, d < 2.6 ? feu : d < 3.6 ? verre : lisse); });
	// la colonne continue au-dessus, et s'effiloche
	anneau(t, 1.4, 2.6, (x, z, a) => { const h = 9 + Math.round(noise(x + 60, 2, z + 60, 1.5, 9) * 14); for (let y = 1; y <= h; y++) if (y > 3 || Math.abs(z) > 1) t.set(x, E + y, z, verre); }); for (let y = 1; y < 9; y++) t.set(0, E + y, 0, MC('light[level=15]'));
	// des fentes hautes, pour la lumière et pour voir la place
	each(8, i => { const a = i / 8 * TAU + .2; for (let r = 7.6; r < 12.6; r += .4) for (const [y0, y1] of [[6, 13], [19, 27], [33, 41]]) for (let y = y0 + i % 3; y <= y1; y++) { const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); if (Math.hypot(x, z) > 8.2) t.set(x, y, z, 0); } });
	// la galerie, au pied : un toit de cire tout autour, qui fait de l'ombre à toute heure
	anneau(t, R, 16.4, (x, z, a, d) => { t.set(x, 7, z, d > 15.4 ? slab('smooth_quartz') : lisse); if (d < 13) t.set(x, 8, z, d < 11.6 ? lisse : slab('smooth_quartz')); }); each(12, i => { const a = (i + .5) / 12 * TAU; t.disc(Math.round(Math.cos(a) * 14.6), Math.round(Math.sin(a) * 14.6), .8, 1, 6, blanc); });
	t.box(-2, 1, -12, 2, 5, -8, 0); t.box(-2, 5, -12, -2, 5, -8, blanc); t.box(2, 5, -12, 2, 5, -8, blanc);
	// devant la porte, les ombres n'ont plus de longueur ; l'une tient la main de l'autre
	const noir = MC('gray_concrete'); t.disc(-3, -13, 1.2, 0, 0, noir); t.disc(1, -13, 1.2, 0, 0, noir); t.set(-1, 0, -13, noir);
	// en haut
	const Y = E + 1; t.set(-6, Y, 3, MC('arcanum:spell_keeper[ruin=porteurs]')); t.set(6, Y, 3, MC('lectern[facing=north,has_book=true]')); t.set(0, Y, 6, lisse); t.set(0, Y + 1, 6, MC('arcanum:smoked_glasses'));
	for (const [x, y, z] of [[6, 5, 2], [-6, 10, -2], [2, 16, 6], [-2, 24, -6], [6, 32, 2], [-6, 40, 0], [0, 47, 6], [5, Y + 4, 5], [-5, Y + 4, -5], [0, 5, -14], [0, 5, 14]]) if (!t.get(x, y, z)) t.set(x, y, z, MC('light[level=13]'));
	place('coffre', t, -6, Y, 3); place('carnet', t, 6, Y, 3); place('perchoir', t, 0, Y + 1, 6); place('sommet', t, 5, Y, 5, 180);
}
