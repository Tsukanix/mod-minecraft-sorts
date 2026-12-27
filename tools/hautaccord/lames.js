'use strict';
// Le cercle des Lames jurées (docs/histoire/ruines.md) : un bourg de Liesse coupé net par un cercle parfait. Dehors, tout est debout.
// Dedans, plus rien ne dépasse le genou, sauf la tour. La rue arrive de Hautaccord, en biais.
const CERCLE = 80, TRAIT = 43, ETAGE = 27; // rayon du lieu ; rayon du cercle de lames ; hauteur du dernier étage de la tour
neuf('=arcanum:spell_keeper[ruin=lames]', '=lectern[facing=west,has_book=true]', '=light[level=10]', '=arcanum:oath_sword', '=light_gray_concrete', '=iron_block', '=oak_trapdoor[facing=north,half=bottom,open=true]');
const VERS = Math.atan2(-432, -496); // la direction de Hautaccord
function lames() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.liesse, C = Math.cos(VERS), S = Math.sin(VERS), axe = (x, z) => [x * C + z * S, -x * S + z * C], sur = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)];
	// 1. le sol : la rue, le sable du cercle, l'herbe dehors
	for (let x = -CERCLE; x <= CERCLE; x++) for (let z = -CERCLE; z <= CERCLE; z++) { const d = Math.hypot(x, z); if (d > CERCLE) continue; const [i, j] = axe(x, z), rue = i > 0 && Math.abs(j) < 4.6, u = noise(x + 300, 1, z + 300, 6, 8);
		for (let y = G - 3; y < G; y++) w.set(c + x, y, c + z, B(y < G - 1 ? 'stone' : d < TRAIT ? 'sandstone' : 'dirt'));
		const rang = Math.abs(d % 9 - 4.5) < .55; w.set(c + x, G, c + z, d < TRAIT ? (rang ? B('smooth_sandstone') : u > .7 ? B('sandstone') : B('sand')) : rue ? k.ground(x + 300, 1, z + 300) : u > .72 ? B('coarse_dirt') : u < .25 ? B('dirt_path') : B('grass_block')); }
	// 2. le bourg entier, d'avant : trois couronnes de maisons tournées vers la tour
	let n = 0; for (const [r, m, de] of [[24, 7, .3], [41, 13, .5], [59, 17, .2], [72, 20, .6]]) for (let i = 0; i < m; i++) { const a = (i + de) / m * TAU + VERS, x = Math.cos(a) * r, z = Math.sin(a) * r, [u, v] = axe(x, z); if (u > 0 && Math.abs(v) < 11 || r > 70 && speck(i, 3, r) < .35) continue;
		const W = 7 + hash(i, r, 4) % 2 * 2, D = 8 + hash(i, r, 5) % 3, A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2); HOUSE.liesse(p.at(Math.round(c + x), G, Math.round(c + z), rot).at(-(W >> 1), 0, -(D >> 1)), W, D, 1 + hash(i, r, 6) % 3, hash(i, r, 7) % 60); n++; }
	// 3. rejouer le sort : tout ce qui est dans le cercle est tranché à la même hauteur, au millimètre
	for (let x = -TRAIT; x <= TRAIT; x++) for (let z = -TRAIT; z <= TRAIT; z++) { const d = Math.hypot(x, z); if (d > TRAIT) continue; let haut = 0; for (let y = G + 1; y < G + 45; y++) { const b = w.get(c + x, y, c + z); if (!b) continue; if (y > G + 1) { w.set(c + x, y, c + z, 0); haut++; } else if (STATES[b].shape) w.set(c + x, y, c + z, 0); }
		if (haut > 7 && speck(x, 4, z) < .16) w.set(c + x, G + (w.get(c + x, G + 1, c + z) ? 2 : 1), c + z, slab(speck(x, 5, z) < .6 ? 'cut_sandstone' : 'orange_terracotta')); }
	// 4. le temps : plus une lampe, les étoffes du dehors ont tenu, l'herbe revient
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && (/lantern|torch|froglight|candle|campfire/.test(s.name) || /lit=true/.test(s.name))) w.a[i] = /froglight/.test(s.name) ? B('sandstone') : 0; if (s && s.name === 'lit_glass') w.a[i] = 0; }
	for (let x = c - CERCLE; x <= c + CERCLE; x++) for (let z = c - CERCLE; z <= c + CERCLE; z++) { const s = STATES[w.get(x, G, z)]; if (s && s.name === 'grass_block' && !w.get(x, G + 1, z) && speck(x, 8, z) < .3) w.set(x, G + 1, z, B('short_grass', 'plant')); }
	// 5. les lames : la même, vingt-huit fois, plantées par la pointe et penchées vers le centre
	for (let i = 0; i < 28; i++) { const a = VERS + (i + .5) / 28 * TAU; lame(p, a, TRAIT, 16 + (i % 3 === 1 ? 4 : i % 3)); }
	tourLames(p.at(c, G, c));
	// 6. le râtelier : tout ce que les autres ont laissé avant d'entrer
	for (const s of [-1, 1]) for (let i = 49; i < 60; i++) { const [x, z] = sur(i, s * 5.6); for (let y = 1; y < 6; y++) p.set(x, G + y, z, 0); p.set(x, G, z, B('oak_planks')); if (i % 2) { p.set(x, G + 1, z, fence('oak_planks')); p.set(x, G + 2, z, MC('lightning_rod')); } else p.set(x, G + 1, z, i % 4 ? slab('oak_planks', 1) : MC('barrel[facing=up]')); }
	const [ax, az] = sur(74, 0), [bx, bz] = sur(47, 0), deg = Math.atan2(C, -S) * 180 / Math.PI; place('entree', p, ax, G + 1, az, deg); place('seuil', p, bx, G + 1, bz, deg); const [px, pz] = sur(12, 0); place('porte', p, px, G + 1, pz, deg);
	console.log('maisons : ' + n + ' ; pièces ' + JSON.stringify(comptes)); return w;
}
/** Une épée géante plantée au point (a, r), haute de h, garde et pommeau vers le ciel. */
function lame(p, a, r, h) {
	const C = Math.cos(a), S = Math.sin(a), droit = Math.abs(C) > Math.abs(S), pose = (k, u, b) => { const q = r - Math.floor(k / 4); p.set(Math.round(c + C * q - S * u), G + k, Math.round(c + S * q + C * u), b); };
	for (let k = -2; k < h; k++) { const l = k < 2 ? 0 : 1; for (let u = -l; u <= l; u++) { const q = r - Math.floor(k / 4), x = Math.round(c + C * q), z = Math.round(c + S * q); p.set(x + (droit ? 0 : u), G + k, z + (droit ? u : 0), u ? MC('light_gray_concrete') : B('iron_block')); } }
	{ const q = r - Math.floor(h / 4), x = Math.round(c + C * q), z = Math.round(c + S * q); for (let u = -3; u <= 3; u++) for (const y of Math.abs(u) === 3 ? [h, h - 1] : [h]) p.set(x + (droit ? 0 : u), G + y, z + (droit ? u : 0), B('gold_block')); }
	for (let k = h + 1; k < h + 5; k++) pose(k, 0, B(k & 1 ? 'red_wool' : 'dark_oak_planks')); pose(h + 5, 0, B('gold_block'));
}
/** La tour : trois rangs d'arcades, comme une arène montée sur elle-même. L'escalier tourne à l'intérieur. */
function tourLames(p) {
	const R = 10, k = KIT.liesse;
	for (let x = -R - 3; x <= R + 3; x++) for (let z = -R - 3; z <= R + 3; z++) if (Math.hypot(x, z) < R + 3) { p.box(x, 1, z, x, ETAGE + 14, z, 0); p.set(x, 0, z, B((x + z) & 1 ? 'smooth_sandstone' : 'cut_sandstone')); }
	p.tube(0, 0, R - 1.6, R, 1, ETAGE, k.wall); for (const y of [9, 18, ETAGE]) { p.tube(0, 0, R - .8, R + 1.4, y, y, B('cut_sandstone')); p.tube(0, 0, R + .2, R + 1.4, y + 1, y + 1, slab('orange_terracotta')); }
	each(12, i => { const a = VERS + i / 12 * TAU, C = Math.cos(a), S = Math.sin(a), b = a + TAU / 24; for (let y = 1; y < ETAGE; y++) p.set(Math.round(Math.cos(b) * (R + 1)), y, Math.round(Math.sin(b) * (R + 1)), B(y % 9 === 5 ? 'chiseled_sandstone' : 'cut_sandstone')); for (const [y0, h] of [[3, 3], [11, 4], [20, 4]]) { if (y0 === 3 && i) continue; const base = y0 === 3 ? 1 : y0; for (let u = -1.3; u <= 1.3; u += .4) for (let y = base; y <= y0 + h - (Math.abs(u) > .9 ? 1 : 0); y++) for (let q = R - 2; q <= R + 1.6; q += .4) p.set(Math.round(C * q - S * u), y, Math.round(S * q + C * u), 0); if (y0 > 3) for (let u = -1.3; u <= 1.3; u += .4) p.set(Math.round(C * (R - .6) - S * u), base, Math.round(S * (R - .6) + C * u), wall('sandstone')); } });
	p.disc(0, 0, R - 1.6, ETAGE, ETAGE, B('smooth_sandstone')); p.box(0, 1, 0, 0, ETAGE - 1, 0, B('cut_sandstone')); for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) p.box(x, 1, z, x, ETAGE - 1, z, B('sandstone'));
	const m = ETAGE * 2, pas = .84, r0 = 6; for (let i = 0; i < m; i++) { const a0 = VERS + 1.2 + (i - m) * pas / r0; for (let t = 0; t < pas * 1.35; t += .15) for (let r = 3; r < R - 1.7; r += .3) { const a = a0 + t / r0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = (i >> 1) + 1; p.box(x, y + 1, z, x, Math.min(ETAGE, y + 4), z, 0); p.set(x, y, z, slab('cut_sandstone', i & 1)); } if (i % 8 === 0) { const x = Math.round(Math.cos(a0) * 3), z = Math.round(Math.sin(a0) * 3), y = (i >> 1) + 4; if (!p.get(x, y, z)) p.set(x, y, z, MC('light[level=10]')); } }
	// en haut : un petit gradin en rond, une seule place, et le ciel
	p.tube(0, 0, R - 1, R, ETAGE + 1, ETAGE + 1, wall('sandstone')); each(12, i => { const a = VERS + (i + .5) / 12 * TAU, x = Math.round(Math.cos(a) * (R - .6)), z = Math.round(Math.sin(a) * (R - .6)); if (i % 3) p.box(x, ETAGE + 1, z, x, ETAGE + 5, z, B('cut_sandstone')); }); p.tube(0, 0, R - 1.2, R + .4, ETAGE + 6, ETAGE + 6, (x, y, z) => { const v = mod((Math.atan2(z, x) - VERS) / TAU * 12 - .5, 3); return v > .8 && v < 2.2 ? B('orange_terracotta') : 0; });
	const Y = ETAGE + 1, f = VERS + Math.PI, x0 = Math.round(Math.cos(f) * 5), z0 = Math.round(Math.sin(f) * 5); p.box(x0 - 1, ETAGE, z0 - 1, x0 + 1, ETAGE, z0 + 1, B('chiseled_sandstone')); p.set(x0, Y, z0, MC('arcanum:spell_keeper[ruin=lames]')); p.set(x0 + 1, Y, z0 - 2, MC('lectern[facing=west,has_book=true]')); p.set(x0 - 2, Y, z0 + 1, MC('arcanum:oath_sword'));
	place('coffre', p, x0, Y, z0); place('carnet', p, x0 + 1, Y, z0 - 2); place('perchoir', p, x0 - 2, Y, z0 + 1); place('sommet', p, 1, Y, 0, 90);
}
