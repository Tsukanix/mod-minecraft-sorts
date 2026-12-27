'use strict';
// Le mur des Vigies (docs/histoire/ruines.md) : quatre murs épais entre la ville et la tour, percés du même trou rond, à la même hauteur. Tout au
// bout, un grand miroir cassé, et la charrette sur laquelle on a tiré. Le rayon passe encore, dans un sens, puis dans l'autre. L'axe i pointe vers Hautaccord.
const GUETTEURS = 96, VISEE = Math.atan2(-96, -640), OEIL = 4.6, OEIL_Y = 5, VIGIE = 44, MURS = [68, 52, 36, 20]; // rayon ; direction de la ville ; le trou, sa hauteur ; la tour ; le bord intérieur des murs
neuf('=arcanum:spell_keeper[ruin=vigies]', '=lectern[facing=south,has_book=true]', '=light[level=12]', '=arcanum:watch_glass', '=glowstone', '=orange_stained_glass', '=yellow_stained_glass', '=decorated_pot', '=yellow_carpet', '=orange_carpet', '=coarse_dirt', '=dead_bush', '=iron_block', '=white_stained_glass', '=barrel[facing=up]');
function vigies() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.midi, C = Math.cos(VISEE), S = Math.sin(VISEE), axe = (x, z) => [x * C + z * S, -x * S + z * C], sur = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)];
	const T = B('orange_terracotta'), D = B('cut_sandstone'), O = B('gold_block'), used = new Uint8Array(N * N), lisse = t => { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); };
	// des dunes montent de chaque côté ; l'axe des trous reste plat
	const haut = (x, z) => { const [i, j] = axe(x, z), d = Math.hypot(x, z), l = Math.abs(j); return Math.round((9 * noise(x + 300, 2, z + 300, 26, 3) + 2) * lisse((l - 12) / 24) * (1 - lisse((d - 76) / 17)) * lisse((d - 14) / 16)); };
	const brule = (i, j) => i > 0 && Math.abs(j) < 3.4 + noise(Math.round(i) + 300, 5, Math.round(j) + 300, 3, 6) * 3.4;
	for (let x = -GUETTEURS; x <= GUETTEURS; x++) for (let z = -GUETTEURS; z <= GUETTEURS; z++) { const d = Math.hypot(x, z); if (d > GUETTEURS) continue; const [i, j] = axe(x, z), l = Math.abs(j), h = haut(x, z), u = noise(x + 300, 1, z + 300, 7, 8), s = speck(x, 1, z);
		for (let y = -3; y < h; y++) w.set(c + x, G + y, c + z, B('sandstone')); w.set(c + x, G + h, c + z, brule(i, j) && i > 10 && i < 86 ? (s < .3 ? MC('orange_stained_glass') : s < .42 ? MC('glowstone') : s < .75 ? MC('coarse_dirt') : B('terracotta')) : l < 6 && i > 0 ? D : l < 7.4 && i > 0 ? T : u < .3 ? k.ground(x + 300, 1, z + 300) : d > 84 && u > .6 ? B('grass_block') : MC('sand')); if (h && l > 14 && s > .985) w.set(c + x, G + h + 1, c + z, MC('dead_bush'));
		if (d > 88 || d < 17 || i > 0 && l < 8 || i > 72 || MURS.some(m => i > m - 2.5 && i < m + 5.5 && l < 60)) used[(c + z) * N + c + x] = 1; }
	// le quartier : entre les murs, les maisons des guetteurs leur tournent le dos ; derrière la tour, rien n'a bougé
	let n = 0; for (let r = 18; r < 88; r += 2) for (let a = 0; a < TAU; a += 2 / r) { const X = Math.cos(a) * r, Z = Math.sin(a) * r, x = Math.round(c + X), z = Math.round(c + Z), [i, j] = axe(X, Z), petit = i > 10, W = 9 + hash(x, 2, z) % 3 * 2, P = petit ? 7 : 9 + hash(x, 3, z) % 2, v = petit ? VISEE + Math.PI : a + Math.PI, A = Math.cos(v), Q = Math.sin(v), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), h0 = haut(Math.round(X), Math.round(Z)), q = p.at(x, G + h0, z, rot).at(-(W >> 1), 0, -(P >> 1)); let ok = 1;
		for (let e = -2; e <= W + 1 && ok; e++) for (let f = -1; f <= P; f++) { const [g, m] = q.pos(e, f); if (used[m * N + g] || Math.abs(haut(g - c, m - c) - h0) > 3) { ok = 0; break; } } if (!ok) continue; for (let e = -2; e <= W + 1; e++) for (let f = -3; f <= P + 1; f++) { const [g, m] = q.pos(e, f); used[m * N + g] = 1; }
		for (let e = -1; e <= W; e++) for (let f = -1; f <= P; f++) for (let y = 0; y > -5 && !q.get(e, y, f); y--) q.set(e, y, f, k.base(e + 50, 1, f + 50)); HOUSE.midi(q, W, P, 1 + hash(x, 9, z) % 2, hash(x, 4, z) % 60); n++; }
	// plus une lampe : ils sont partis en plein jour. Du sable à l'abri des murs, des toits crevés près de l'axe
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && (/lantern|torch|froglight|candle|campfire/.test(s.name) || s.name === 'lit_glass')) w.a[i] = 0; }
	for (let x = -GUETTEURS; x <= GUETTEURS; x++) for (let z = -GUETTEURS; z <= GUETTEURS; z++) { const [i, j] = axe(x, z), d = Math.hypot(x, z), l = Math.abs(j), h = G + haut(x, z); if (d < 16 || d > 90) continue; if (i > 10 && l < 24 && noise(x + 300, 4, z + 300, 5, 5) > .55) for (let y = 3 + Math.floor(l / 5); y < 16; y++) w.set(c + x, h + y, c + z, 0);
		if (i > 6 && noise(x + 300, 9, z + 300, 5, 4) > .6 && l > 7) for (let y = 1; y <= 2; y++) if (!w.get(c + x, h + y, c + z)) { if (y === 1 || noise(x + 300, 9, z + 300, 5, 4) > .72) w.set(c + x, h + y, c + z, MC('sand')); } }
	MURS.forEach((m, rang) => murPerce(w, sur, axe, haut, m, 11 + rang * 4, rang)); miroirDesAutres(w, sur); charretteBlanche(w, sur); tourVigies(p.at(c, G, c, 3));
	// le chemin s'éclaire tout seul, et la table du dernier tour de garde, à l'abri du deuxième mur
	for (const m of MURS) for (const s of [-1, 1]) { const [x, z] = sur(m - 3, s * 8); w.set(x, G + 1, z, MC('light[level=12]')); }
	{ const [x, z] = sur(46, 11); for (let u = -2; u <= 2; u++) for (let v = -2; v <= 2; v++) { for (let y = 1; y < 6; y++) w.set(x + u, G + y, z + v, 0); w.set(x + u, G, z + v, D); } w.set(x, G + 1, z, fence('spruce_planks')); w.set(x, G + 2, z, MC('yellow_carpet')); w.set(x + 1, G + 1, z, stair('spruce_planks', 1)); w.set(x - 1, G + 1, z, stair('spruce_planks', 3)); w.set(x, G + 1, z + 1, MC('decorated_pot')); w.set(x + 2, G + 1, z - 2, MC('barrel[facing=up]')); }
	const deg = Math.atan2(C, -S) * 180 / Math.PI; for (const [nom, i, j] of [['entree', 91, 11], ['seuil', 88, 12], ['oeil', 9, 0], ['miroir', 84, 0]]) place(nom, p, ...(([x, z]) => [x, G + 1, z])(sur(i, j)), deg); MURS.forEach((m, r) => { const [x, z] = sur(m + 2, 0); place('trou_' + r, p, x, G + 1, z, deg); });
	console.log('maisons : ' + n); return w;
}
/** Un mur de guet, épais de quatre, coupé de tours. Son trou est net du côté de la tour, éclaté du côté du miroir : c'est de là que le rayon est revenu. */
function murPerce(w, sur, axe, haut, m, H, rang) {
	const k = KIT.midi, T = B('orange_terracotta'), D = B('cut_sandstone'), O = B('gold_block');
	for (let x = -GUETTEURS; x <= GUETTEURS; x++) for (let z = -GUETTEURS; z <= GUETTEURS; z++) { const [i, j] = axe(x, z), l = Math.abs(j), e = i - m, bout = Math.sqrt(Math.max(0, 86 * 86 - m * m)); if (l > bout || e < -1.5 || e > 5) continue; const tour = [0, 1, 2, 3].some(t => Math.abs(l - 11 - t * 17) < 3.5) && l > 7, dans = e >= 0 && e < 3.6; if (!dans && !tour) continue;
		const h = haut(x, z), ruine = (l > 28 ? (l - 28) * .28 : 0) + noise(Math.round(j) + 300, 7 + rang, 300, 7, 3) * (l > 14 ? 9 : 2), top = Math.round(H + (tour ? 6 : 0) - ruine), pas = 4.6 + (e > 1.8 ? (e - 1.6) * 1.1 + noise(Math.round(j) + 300, 11, 300 + rang * 9, 2, 5) * 2.2 : 0);
		for (let y = h > 2 ? h : 1; y <= Math.max(top, h + 2); y++) { const d = Math.hypot(j, y - OEIL_Y); if (d < pas && y > 0) { w.set(c + x, G + y, c + z, 0); continue; } const bande = y === H - 3 || y === 9 && l > 7; let b = y < 3 && l > 5 ? D : bande && (e < .9 || e > 2.7) ? T : k.wall(x + 300, y, z + 300);
			if (d < 6.1 && e < 1) b = Math.abs(j) < .6 || Math.abs(y - OEIL_Y) < .6 ? O : T; else if (d < pas + 1.4 && e > 1.8) b = speck(x, y, z) < .45 ? B('polished_blackstone_bricks') : speck(x, y, z) < .8 ? MC('orange_stained_glass') : MC('glowstone'); w.set(c + x, G + y, c + z, b); }
		if (top - h > 3 && ruine < 3 && (Math.floor(j + 100) & 1) && (e < 1 || e > 2.6)) w.set(c + x, G + top + 1, c + z, D); }
	// la couture d'or, sur le côté à l'abri
	if (rang & 1) for (let t = 0; t < 9; t++) { const [x, z] = sur(m, -9 - (t >> 1)); if (w.get(x, G + 3 + t, z)) w.set(x, G + 3 + t, z, B(k.ore)); }
	for (let t = 0; t < 26; t++) { const j = (hash(t, rang, 5) % 24 - 12), i = m + 5 + hash(t, rang, 8) % 4, [x, z] = sur(i, j); if (Math.abs(j) > 3 && !w.get(x, G + 1, z)) { w.set(x, G + 1, z, t % 3 ? slab('cut_sandstone') : k.wall(x + 300, 3, z + 300)); } }
}
/** Le miroir des autres : un anneau de verre et de fer, plus haut que les maisons. Son milieu a cédé, et par là on voit tous les trous à la fois. */
function miroirDesAutres(w, sur) {
	const T = B('polished_blackstone_bricks'); for (let j = -11; j <= 11; j += .4) for (let y = 1; y <= 17; y++) { const d = Math.hypot(j, y - 7), manque = noise(Math.round(j) + 300, y, 300, 3, 6); for (const [i, face] of [[84, 1], [85, 0]]) { const [x, z] = sur(i, j); if (d < 3.9 + manque * 1.6) continue; if (d < 8.2) { if (manque < .74) w.set(x, G + y, z, face ? MC(speck(x, y, z) < .75 ? 'white_stained_glass' : 'yellow_stained_glass') : MC('iron_block')); } else if (d < 9.6 && !(j > 2 && y > 12)) w.set(x, G + y, z, B('gold_block')); else if (y < 3 && Math.abs(j) < 10) w.set(x, G + y, z, T); } }
	for (const s of [-1, 1]) for (let y = 1; y < 9; y++) { const [x, z] = sur(86, s * (12 - y * .4)); w.set(x, G + y, z, T); }
	for (let t = 0; t < 30; t++) { const [x, z] = sur(80 + hash(t, 3, 1) % 9, hash(t, 5, 2) % 20 - 10); if (!w.get(x, G + 1, z) && hash(t, 5, 2) % 20 !== 10) w.set(x, G + 1, z, MC(t % 3 ? 'white_stained_glass' : 'yellow_stained_glass')); }
}
/** Le point à l'horizon : une charrette, et un drapeau blanc bien plus grand qu'elle. */
function charretteBlanche(w, sur) {
	const set = (i, j, y, b) => { const [x, z] = sur(i, j); w.set(x, G + y, z, b); }, W = B('spruce_planks'); for (let i = 76; i <= 81; i++) for (let j = -13; j <= -5; j++) for (let y = 1; y < 12; y++) set(i, j, y, 0);
	for (let i = 77; i <= 80; i++) for (let j = -11; j <= -8; j++) { set(i, j, 2, W); if (i === 77 || i === 80 || j === -8) set(i, j, 3, fence('spruce_planks')); } for (const i of [77, 80]) for (const j of [-11, -8]) if (i !== 80 || j !== -8) set(i, j, 1, B('stripped_spruce_wood')); set(80, -8, 2, 0); set(80, -8, 3, 0); set(80, -8, 1, slab('spruce_planks')); set(78, -7, 1, fence('spruce_planks')); set(78, -6, 1, fence('spruce_planks'));
	for (let y = 3; y < 11; y++) set(78, -10, y, fence('spruce_planks')); for (let y = 7; y < 11; y++) for (let j = -9; j <= -5; j++) if (!(y === 7 && j > -7)) set(78, j, y, B('white_wool')); set(79, -10, 3, MC('decorated_pot')); set(79, -9, 3, MC('barrel[facing=up]'));
}
/** La tour des Vigies : au pied, la chambre d'où le rayon est parti ; en haut, une pièce ronde de regards, dont un seul donne sur la charrette. L'avant est −z. */
function tourVigies(p) {
	const R = 9, E = VIGIE, k = KIT.midi, T = B('orange_terracotta'), D = B('cut_sandstone'), O = B('gold_block'), mur = (x, y, z) => y < 4 ? D : k.wall(x + 300, y, z + 300);
	p.box(-R - 4, 1, -R - 4, R + 4, E + 30, R + 4, 0); p.box(-R - 2, 0, -R - 2, R + 2, 0, R + 2, D); p.box(-R - 1, 1, -R - 1, R + 1, 3, R + 1, D); p.box(-R, 1, -R, R, E, R, mur);
	for (const [a, b] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) { p.box(a * (R - 1), 1, b * (R - 1), a * (R + 1), E + 3, b * (R + 1), mur); p.box(a * (R + 2), 1, b * (R + 2), a * (R + 1), 14, b * (R + 1), mur); p.set(a * (R + 2), 15, b * (R + 2), slab('cut_sandstone')); }
	for (const y of [12, 26, E]) { p.shell(-R - 1, y, -R - 1, R + 1, y, R + 1, T); p.shell(-R - 1, y + 1, -R - 1, R + 1, y + 1, R + 1, slab('orange_terracotta')); } p.disc(0, 0, 6.4, 1, 10, 0); p.disc(0, 0, 5.6, 12, E - 1, 0);
	// un œil sur chaque face, à deux hauteurs ; celui de devant, en bas, est le premier trou de la ligne
	for (let r = 0; r < 4; r++) { const u = p.at(0, 0, 0, r); for (const [cy, rr] of [[19, 3.2], [34, 3.2]]) for (let x = -5; x <= 5; x++) for (let y = -5; y <= 5; y++) { const d = Math.hypot(x, y); if (d < rr) { u.box(x, cy + y, -R - 1, x, cy + y, -5, 0); if (r && speck(x, y + cy, r) < .5) u.set(x, cy + y, -R + 2, MC('yellow_stained_glass')); } else if (d < rr + 1.2) { u.set(x, cy + y, -R, T); u.set(x, cy + y, -R - 1, x === 0 || y === 0 ? O : T); } } for (const x of [-6, 6]) for (const y of [16, 22, 30, 38]) u.box(x, y, -R, x, y + 1, -R, 0); }
	for (let x = -7; x <= 7; x++) for (let y = 1; y <= 12; y++) { const d = Math.hypot(x, y - OEIL_Y), s = speck(x, y, 4); if (d < OEIL) p.box(x, y, -R - 2, x, y, -5, 0); else if (d < 6) { p.set(x, y, -R - 1, x === 0 || y === OEIL_Y ? O : T); p.set(x, y, -R, T); } else if (d < 7.4 + s * 2) p.set(x, y, -R - (y < 4 ? 1 : 0), s < .4 ? MC('orange_stained_glass') : B('polished_blackstone_bricks')); }
	// ce que le retour a fait : une fente, du trou jusqu'au ciel, sur la face de devant
	for (let y = 11; y < E - 4; y++) { const x = Math.round(3.5 * Math.sin(y * .33) + y * .06), e = y % 7 < 3 ? 1 : 0; if (Math.hypot(x, y - 19) < 5 || Math.hypot(x, y - 34) < 5 || y === 12 || y === 26) continue; p.box(x, y, -R, x + e, y, -5, 0); p.set(x - 1, y, -R, speck(x, y, 9) < .5 ? MC('orange_stained_glass') : B('polished_blackstone_bricks')); }
	// la chambre du rayon : un anneau d'or, la lentille en morceaux
	p.disc(0, 0, 6.4, 0, 0, (x, y, z) => Math.abs(x) < 3 && z < 0 ? T : D); for (let x = -3; x <= 3; x++) for (let y = 2; y <= 8; y++) { const d = Math.hypot(x, y - OEIL_Y); if (d > 2.4 && d < 3.6 && y > 1) p.set(x, y, 3, O); else if (d <= 2.4 && speck(x, y, 2) < .4) p.set(x, y, 3, MC('yellow_stained_glass')); } p.box(0, 1, 3, 0, 1, 3, O);
	for (const [x, z] of [[-2, 1], [2, 0], [1, -3]]) p.set(x, 1, z, MC('yellow_stained_glass')); for (const [x, y, z] of [[-5, 9, 0], [5, 9, 0], [0, 3, -1], [-3, 4, 4], [3, 4, 4]]) if (!p.get(x, y, z)) p.set(x, y, z, MC('light[level=12]')); for (const [x, z] of [[-5, 2], [5, 2]]) p.set(x, 1, z, MC('decorated_pot'));
	// l'escalier tourne dans la tour, derrière la lentille : de la chambre au sommet
	p.disc(0, 0, 5.6, 11, 11, D); const m = E * 2, pas = .82, r0 = 4.5, a1 = -Math.PI / 2 - .9; for (let i = 0; i < m; i++) { const a0 = a1 + (i - m) * pas / r0, y = i >> 1; for (let t = 0; t < pas * 1.4; t += .15) for (let r = 3.2; r < 6.3; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), d = Math.hypot(x, z); if (d < 2.9 || d > (y < 10 ? 6.4 : 5.6)) continue; p.box(x, y + 2, z, x, Math.min(E, y + 5), z, 0); p.set(x, y + 1, z, slab('cut_sandstone', i & 1)); } }
	for (let y = 16; y < E - 2; y += 7) p.set(0, y, 0, B('gold_block', 'chain')), p.set(0, y - 1, 0, MC('light[level=12]'));
	const Y = E + 1; p.disc(0, 0, 7.4, E, E, (x, y, z) => { const a = p.get(x, y, z), d = Math.hypot(x, z); return d < 5.7 && d > 2.8 ? (a && STATES[a].shape ? a : -1) : Math.round(d) % 3 ? D : T; });
	return sommetVigies(p, Y, R);
}
function sommetVigies(p, Y, R) {
	const k = KIT.midi, T = B('orange_terracotta'), D = B('cut_sandstone'), O = B('gold_block'), mur = (x, y, z) => k.wall(x + 300, y, z + 300);
	p.box(-R, Y, -R, R, Y + 8, R, mur); p.box(-R + 1, Y, -R + 1, R - 1, Y + 7, R - 1, 0); p.box(-R, Y + 8, -R, R, Y + 8, R, D); p.shell(-R - 1, Y + 8, -R - 1, R + 1, Y + 8, R + 1, T);
	for (let r = 0; r < 4; r++) { const u = p.at(0, 0, 0, r), rr = r ? 3.2 : 1.7, cy = r ? 4 : 2; for (let x = -5; x <= 5; x++) for (let y = -4; y <= 4; y++) { const d = Math.hypot(x, y); if (d < rr) u.box(x, Y + cy + y, -R - 1, x, Y + cy + y, -R, 0); else if (d < rr + 1.2 && cy + y >= 0 && cy + y < 8) { u.set(x, Y + cy + y, -R, T); if (x === 0 || y === 0) u.set(x, Y + cy + y, -R - 1, O); } } for (let x = -R; x <= R; x += 2) { u.set(x, Y + 9, -R, D); u.set(x, Y + 10, -R, slab('cut_sandstone')); } }
	p.box(0, Y + 9, 0, 0, Y + 11, 0, O); for (let x = -5; x <= 5; x++) for (let y = -5; y <= 5; y++) { const d = Math.hypot(x, y); if (d < 5.3 && !(x > 0 && y > 1 && x + y > 4)) p.set(x, Y + 16 + y, 0, d < 2.2 ? 0 : d < 4.2 ? O : T); }
	p.box(-1, Y, -R - 1, 1, Y, -R, 0); p.box(-1, Y - 1, -R - 1, 1, Y - 1, -R - 1, 0); p.set(0, Y - 1, -R - 1, slab('cut_sandstone')); // le petit trou descend jusqu'au sol : on voit tout en bas
	// le garde-fou de l'escalier ; la longue-vue du mauvais côté ; le coffre et le registre
	p.box(-1, Y, -5, 1, Y, -3, 0); p.set(0, Y, -7, MC('arcanum:watch_glass')); p.set(3, Y, -7, stair('spruce_planks', 1)); p.set(-3, Y, -7, MC('decorated_pot')); p.set(-7, Y, 7, MC('arcanum:spell_keeper[ruin=vigies]')); p.set(7, Y, 7, MC('lectern[facing=south,has_book=true]')); for (const [x, z] of [[-6, -6], [6, 6]]) p.set(x, Y + 6, z, MC('light[level=12]'));
	place('coffre', p, -7, Y, 7); place('carnet', p, 7, Y, 7); place('sommet', p, 2, Y, -7, Math.atan2(-Math.cos(VISEE), Math.sin(VISEE)) * 180 / Math.PI + 180); place('perchoir', p, 0, Y, -7);
}
