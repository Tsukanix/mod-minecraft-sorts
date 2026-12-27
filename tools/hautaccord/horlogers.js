'use strict';
// Le bourg des Horlogers (docs/histoire/ruines.md) : un bourg de Blancveille bâti comme un cadran. Onze maisons, une par heure, et une place
// vide à midi, par où l'on entre. Le temps s'est arrêté pendant qu'il s'écroulait : la première maison est entière, la onzième est en l'air, et
// faire le tour du cadran, c'est regarder la même chute image par image. La ville est au sud : midi est vers z croissant.
const HEURES = 92, BEFFROI = 34, MIDI = Math.PI / 2; // rayon ; plancher du sommet ; l'angle de midi, et les heures tournent comme une montre
neuf('=arcanum:spell_keeper[ruin=horlogers]', '=lectern[facing=north,has_book=true]', '=light[level=12]', '=light[level=9]', '=arcanum:stopped_cup', '=arcanum:folded_blanket', '=snow_block', '=ochre_froglight', '=blue_carpet', '=gray_carpet', '=light_gray_carpet');
/**
 * Fige l'écroulement de ce qui dépasse « bas » : la maçonnerie est découpée en morceaux d'à peu près quatre blocs, et chacun reste où il en
 * était. e : où en est la chute, de 0 (rien n'a bougé) à 1.
 */
function figer(w, x0, z0, x1, z1, bas, haut, cx, cz, e) {
	if (e < .06) return; const pris = [];
	for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) for (let y = bas; y <= haut; y++) { const b = w.get(x, y, z); if (!b) continue; const n = (noise(x, y, z, 5, 11) - .5) * 4, ligne = bas + (1 - e) * 9 + n; if (y < ligne) continue; w.set(x, y, z, 0); const s = STATES[b]; if (['cube', 'stair', 'slab', 'fence', 'wall'].includes(s.shape) && !/^=|_bed|lantern/.test(s.name)) pris.push([x, y, z, b, ligne]); }
	for (const [x, y, z, b, ligne] of pris) { const g = (v, k) => Math.floor((v + (noise(x, y, z, 6, k) - .5) * 5) / 4), a = g(x, 21), o = g(y, 22), u = g(z, 23), r = hash(a, o, u) % 1000 / 1000, q = hash(u, a, o) % 1000 / 1000, X = a * 4 + 2 - cx, Z = u * 4 + 2 - cz, d = Math.hypot(X, Z) || 1, amp = e * e * (3 + (y - ligne) * .55);
		const nx = x + Math.round(X / d * amp * (.25 + q * .5)), ny = y + Math.round(amp * (r - .12)), nz = z + Math.round(Z / d * amp * (.25 + q * .5)); if (ny > G + 1 && !w.get(nx, ny, nz)) w.set(nx, ny, nz, b); }
}
function horlogers() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), k = KIT.blancveille, used = new Uint8Array(N * N);
	const chute = (x, z) => mod(Math.atan2(z, x) - MIDI, TAU) / TAU; // où en est la chute à cet endroit du cadran
	// 1. le sol : la neige, l'avenue de midi, et la place, qui est un cadran
	for (let x = -HEURES; x <= HEURES; x++) for (let z = -HEURES; z <= HEURES; z++) { const d = Math.hypot(x, z); if (d > HEURES) continue; const a = Math.atan2(z, x), u = noise(x + 300, 2, z + 300, 5, 3), av = z > 0 && Math.abs(x) < 4.6;
		for (let y = G - 3; y < G; y++) w.set(c + x, y, c + z, B(y < G - 1 ? 'deepslate' : 'dirt'));
		let b = k.ground(x + 300, 1, z + 300); const pave = B(speck(x, 5, z) < .25 ? 'polished_deepslate' : speck(x, 6, z) < .35 ? 'deepslate_bricks' : 'deepslate_tiles');
		if (d < 34) { const min = Math.abs(mod((a - MIDI) / TAU * 60 + .5, 1) - .5) * TAU / 60 * d, h = Math.abs(mod((a - MIDI) / TAU * 12 + .5, 1) - .5) * TAU / 12 * d; b = d > 32 ? B('polished_deepslate') : d > 25 && h < 1.6 ? B('packed_ice') : d > 30 && min < .5 ? B('packed_ice') : d > 24 && d < 25 ? B('polished_deepslate') : u > .66 && d > 17 ? B('snow_block') : pave; }
		else if (av) b = Math.abs(x) > 3.6 ? B('polished_deepslate') : u > .68 ? B('snow_block') : pave;
		w.set(c + x, G, c + z, b);
		if (d < 35 || d > 86 || z > 0 && Math.abs(x) < 7) used[(c + z) * N + c + x] = 1; }
	// 2. les maisons, entières d'abord : onze autour de la place, puis le bourg derrière elles
	const maisons = [], batir = (X, Z, W, D, f, s) => { const a = Math.atan2(Z, X), A = Math.cos(a), Q = Math.sin(a), rot = Math.abs(A) > Math.abs(Q) ? (A > 0 ? 3 : 1) : (Q > 0 ? 0 : 2), q = p.at(c + X, G, c + Z, rot).at(-(W >> 1), 0, -(D >> 1));
		for (let i = -2; i <= W + 1; i++) for (let j = -4; j <= D + 1; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) return 0; } for (let i = -2; i <= W + 1; i++) for (let j = -5; j <= D + 1; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; }
		HOUSE.blancveille(q, W, D, f, s); maisons.push([X, Z]); return 1; };
	let heures = 0; for (let h = 1; h < 12; h++) { const a = MIDI + h / 12 * TAU; for (let r = 41; r < 47; r++) if (batir(Math.round(Math.cos(a) * r), Math.round(Math.sin(a) * r), 9, 9, 2, h * 6 + 1)) { heures++; break; } }
	for (let r = 54; r < 84; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const X = Math.round(Math.cos(a) * r), Z = Math.round(Math.sin(a) * r); batir(X, Z, 9 + hash(X, 2, Z) % 2 * 2, 9 + hash(X, 3, Z) % 2, 1 + hash(X, 9, Z) % 2, hash(X, 4, Z) % 60); }
	maisons.forEach(([X, Z]) => figer(w, c + X - 9, c + Z - 9, c + X + 9, c + Z + 9, G + 2, G + 62, c + X, c + Z, chute(X, Z) * (Math.hypot(X, Z) < 50 ? 1 : .8)));
	// 3. l'avenue : des lanternes qui brûlent encore, et des pierres arrêtées au-dessus de la rue, plus nombreuses en approchant
	for (let z = 38; z < 88; z += 10) for (const s of [-1, 1]) { p.box(c + s * 6, G, c + z, c + s * 6, G + 3, c + z, B('polished_deepslate')); w.set(c + s * 6, G + 4, c + z, wall('deepslate_bricks')); w.set(c + s * 6, G + 5, c + z, B('soul_lantern', 'lamp')); }
	each(70, i => { const t = i / 70, z = 86 - t * 66, x = (hash(i, 3, 1) % 1000 / 1000 - .5) * 22, y = 6 + hash(i, 5, 2) % 1000 / 1000 * (6 + t * 22), r = hash(i, 7, 3) % 3 * .6; if (t * .7 + .3 < hash(i, 2, 9) % 1000 / 1000) return; for (let a = -2; a <= 2; a++) for (let b = -1; b <= 1; b++) for (let e = -2; e <= 2; e++) if (Math.hypot(a, b * 1.4, e) <= r) p.add(c + x + a, G + y + b, c + z + e, B(['deepslate_bricks', 'deepslate_tiles', 'polished_deepslate', 'snow_block'][i % 4])); });
	beffroi(w, p.at(c, G, c)); escalier(w, p.at(c, G, c));
	const vitre = B('lit_glass'); for (let i = 0; i < w.a.length; i++) if (w.a[i] === vitre) w.a[i] = MC('ochre_froglight'); // la même lueur partout, tour comprise
	for (const [nom, z] of [['entree', 88], ['seuil', 24]]) place(nom, p, c, G + 1, c + z, 180);
	console.log('maisons : ' + maisons.length + ', heures : ' + heures); return w;
}
/** Le beffroi : une tour ronde, le cadran à une minute de minuit, et en haut une chambre dont le toit est encore en train de tomber. */
function beffroi(w, p) {
	const k = KIT.blancveille, R = 9, E = BEFFROI, bas = grad(0, 14, [mix([[B('deepslate'), 2], [B('packed_ice'), 1.4], [B('deepslate_bricks'), 2]]), k.wall, k.wall]), nerf = (x, z) => { const a = Math.atan2(z, x) * 8 / TAU; return Math.abs(a - Math.round(a - .5) - .5) < .13; };
	p.box(-20, 1, -20, 20, 80, 20, 0);
	for (let y = 0; y <= E; y++) { const r = R + 2.2 * Math.exp(-y / 3); p.disc(0, 0, r, y, y, (x, b, z) => Math.hypot(x, z) < 7 && y > 0 && y % 9 && y < E ? 0 : nerf(x, z) && Math.hypot(x, z) > 8 ? B('polished_deepslate') : y < 14 ? bas(x, b, z) : k.wall(x + 90, y, z + 90)); }
	each(8, i => { const a = (i + .5) / 8 * TAU; for (let y = 1; y < E + 9; y++) for (let r = R; r < R + (y < 10 ? 2.4 : 1.4); r += .5) p.set(Math.cos(a) * r, y, Math.sin(a) * r, B('polished_deepslate')); });
	for (const y of [9, 18, 27]) p.tube(0, 0, 8.6, 10.2, y, y, (x, b, z) => stair('polished_deepslate', (cote(Math.atan2(z, x)) + 2) & 3, 1));
	// des fenêtres hautes, éclairées : quelqu'un n'est jamais allé se coucher
	for (const y of [12, 21, 30]) each(8, i => { const a = i / 8 * TAU; if (i === 2 && y < 20) return; for (let v = 0; v < 4; v++) for (let q = 6.8; q < 10.4; q += .4) p.set(Math.cos(a) * q, y + v, Math.sin(a) * q, q < 8 ? B('lit_glass') : 0); p.set(Math.cos(a) * 9.2, y - 1, Math.sin(a) * 9.2, slab('polished_deepslate')); });
	// le cadran, vers la ville : une minute avant minuit
	for (let x = -6; x <= 6; x++) for (let y = -6; y <= 6; y++) { const d = Math.hypot(x, y); if (d > 6.3) continue; for (let z = 6; z < 10; z++) p.set(x, 15 + y, z, k.wall); p.set(x, 15 + y, 10, d > 5.2 ? B('polished_deepslate') : B('packed_ice')); }
	each(12, i => { const a = i / 12 * TAU; p.set(Math.cos(a) * 4.6, 15 + Math.sin(a) * 4.6, 10, B('blue_ice')); }); p.box(0, 15, 11, 0, 18, 11, B('polished_deepslate')); each(5, i => p.set(-Math.round(i * .25) - (i > 0 ? 1 : 0), 15 + i, 11, B('deepslate_tiles'))); p.set(0, 15, 11, B('gold_block'));
	// l'atelier du bas : on y entre sous le cadran
	for (let z = 6; z < 13; z++) for (let x = -2; x <= 2; x++) for (let y = 1; y < 6 - (Math.abs(x) > 1 ? 2 : Math.abs(x)); y++) p.set(x, y, z, 0); p.disc(0, 0, 6.8, 0, 0, B('spruce_planks')); for (const x of [-3, 3]) { p.set(x, 5, 11, fence('spruce_planks')); p.set(x, 4, 11, B('soul_lantern', 'hang')); }
	each(6, i => { const a = -MIDI + (i - 2.5) * .62, x = Math.round(Math.cos(a) * 5.7), z = Math.round(Math.sin(a) * 5.7); p.set(x, 1, z, i % 2 ? B('spruce_planks') : F('barrel', (cote(a) + 2) & 3)); p.set(x, 2, z, i % 2 ? MC('candle[candles=1,lit=true]') : 0); p.box(x, 5, z, x, 8, z, B('iron_chain', 'chain')); p.set(x, 4, z, B('polished_deepslate')); }); p.set(0, 1, 0, fence('spruce_planks')); p.set(0, 2, 0, MC('blue_carpet')); p.set(0, 1, 1, stair('spruce_planks', 2)); p.set(0, 1, -1, stair('spruce_planks', 0)); p.set(0, 8, 0, B('soul_lantern', 'hang')); for (const [x, z] of [[3, 3], [-3, 3], [3, -3], [-3, -3]]) p.set(x, 4, z, MC('light[level=12]'));
	// la chambre du haut, et le toit
	p.disc(0, 0, 10.4, E, E, (x, y, z) => Math.hypot(x, z) > 9 ? B('polished_deepslate') : (x & 3) ? B('spruce_planks') : B('stripped_spruce_wood')); p.tube(0, 0, 9.4, 10.4, E + 1, E + 1, wall('deepslate_bricks'));
	p.tube(0, 0, 9.2, 11.2, E + 9, E + 9, B('polished_deepslate')); p.cone(0, 0, 11, E + 10, 26, (x, y, z) => Math.hypot(x, z) > 10.6 - (y - 10) * .4 || Math.hypot(x, z) < 2 ? B(y % 5 ? 'deepslate_tiles' : 'polished_deepslate') : 0, 1);
	const X = p.ox, Z = p.oz; figer(w, X - 12, Z - 12, X + 12, Z + 12, G + E + 2, G + E + 42, X, Z, .86);
	p.box(-9, E + 1, -9, 9, E + 5, 9, (x, y, z) => Math.hypot(x, z) < 9.2 ? 0 : -1);
	// ce qui reste de la chambre : huit piliers, un pan de mur à l'ouest, un tapis, de quoi passer une nuit de plus
	for (let i = 0; i < 8; i++) { const a = (i + .5) / 8 * TAU, h = [5, 4, 5, 5, 5, 4, 2, 5][i]; p.box(Math.cos(a) * 8.8, E + 1, Math.sin(a) * 8.8, Math.cos(a) * 8.8, E + h, Math.sin(a) * 8.8, B('polished_deepslate')); }
	anneau(p, 8, 9.2, (x, z, a) => { if (x < -4 && Math.abs(z) < 6) for (let y = 1; y <= 4 - (hash(x, 3, z) % 2); y++) p.set(x, E + y, z, y > 1 && y < 4 && Math.abs(z) < 2 ? B('blue_ice') : k.wall); });
	p.disc(-4, -2, 3.3, E + 1, E + 1, (x, y, z) => Math.hypot(x + 4, z + 2) > 2.4 ? MC('light_gray_carpet') : MC('gray_carpet')); for (const [x, z, b] of [[6, 1, F('barrel', 3)], [6, 2, B('bookshelf')], [6, 3, B('bookshelf')], [6, 0, B('polished_deepslate')]]) p.set(x, E + 1, z, b); p.set(6, E + 2, 0, MC('candle[candles=1,lit=true]')); p.set(6, E + 2, 2, B('bookshelf')); p.set(3, E + 4, 3, MC('light[level=12]')); p.set(-3, E + 4, 2, MC('light[level=9]'));
	const Y = E + 1; p.set(0, Y, 7, MC('arcanum:spell_keeper[ruin=horlogers]')); p.set(4, Y, 6, MC('lectern[facing=north,has_book=true]'));
	// une chaise vide, une couverture pliée, une bougie ; et la tasse, à un doigt du sol
	p.set(-4, Y, -2, stair('spruce_planks', 3)); p.set(-4, Y, -3, MC('arcanum:folded_blanket')); p.set(-4, Y, -1, B('polished_deepslate')); p.set(-4, Y + 1, -1, MC('candle[candles=1,lit=true]')); p.set(-3, Y, -2, MC('arcanum:stopped_cup')); p.set(-6, Y, 2, B('blue_bed/foot', 'face', 2)); p.set(-6, Y, 3, B('blue_bed/head', 'face', 2));
	place('coffre', p, 0, Y, 7); place('carnet', p, 4, Y, 6); place('perchoir', p, -3, Y, -2); place('bougie', p, -4, Y + 1, -1); place('sommet', p, 1, Y, -3, 0);
}
/** L'escalier : des pierres arrêtées dans leur chute, un tour et demi autour du beffroi. De loin en loin, un palier avec sa lanterne. */
function escalier(w, p) {
	const m = BEFFROI * 2, a0 = MIDI + .42, tour = 3 * Math.PI - .5, r0 = 15.2, SORTES = ['deepslate_bricks', 'deepslate_tiles', 'polished_deepslate']; let n = 0;
	const angle = i => a0 + i / (m - 1) * tour, pas = tour / (m - 1);
	for (let i = 0; i < m; i++) { const y = (i >> 1) + 1, g = Math.floor(i / 4), sorte = SORTES[hash(g, 1, 5) % 3], dedans = 12.8 + hash(g, 2, 5) % 3 * .4, dehors = 16.8 + hash(g, 3, 5) % 3 * .6;
		for (let t = 0; t < 1.25; t += .12) for (let r = dedans; r <= dehors; r += .3) { const a = angle(i) + t * pas, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), sous = Math.abs(r - r0); p.box(x, y + 1, z, x, y + 4, z, 0); p.set(x, y, z, slab(sorte, i & 1)); if (y > 2 && i % 4 !== 3 && sous < 1.5) { p.set(x, y - 1, z, B(sorte)); p.set(x, y - 1, z, B(sous < 1 ? 'packed_ice' : sorte)); if (sous < .9 && i % 4 !== 0) p.set(x, y - 2, z, B('packed_ice')); if (sous < .5 && i % 4 === 1) p.set(x, y - 3, z, B('blue_ice')); } } }
	for (let i = 0; i < m; i += 11) { const j = i | 1, a = angle(j), y = (j >> 1) + 1; p.set(Math.cos(a) * 18.4, y, Math.sin(a) * 18.4, B('polished_deepslate')); p.set(Math.cos(a) * 18.4, y + 1, Math.sin(a) * 18.4, B('soul_lantern', 'lamp')); p.add(Math.cos(a) * 13.6, y + 4, Math.sin(a) * 13.6, MC('light[level=12]')); place('palier_' + n++, p, Math.cos(a) * r0, y + 1, Math.sin(a) * r0); }
	// le dernier pas : de la dernière pierre à la chambre
	const f = angle(m - 1) + .06; for (let r = 7.5; r < 17; r += .3) for (let j = -1.6; j <= 1.6; j += .4) { const x = Math.round(Math.cos(f) * r - Math.sin(f) * j), z = Math.round(Math.sin(f) * r + Math.cos(f) * j); if (r > 10) p.set(x, BEFFROI, z, slab('polished_deepslate', 1)); p.box(x, BEFFROI + 1, z, x, BEFFROI + 4, z, 0); }
	// là où l'on verra les pierres et les flocons bouger quand le temps repart
	let v = 0; for (let i = 0; i < 90 && v < 40; i++) { const t = hash(i, 4, 4) % 1000 / 1000, a = a0 + t * tour + .1, r = 18.5 + hash(i, 6, 4) % 1000 / 1000 * 5, y = 4 + t * BEFFROI + hash(i, 8, 4) % 4, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); if (!p.get(x, y, z) && !p.get(x, y - 1, z) && !p.get(x, y - 2, z)) place('pierre_' + v++, p, x, y, z); }
	console.log('paliers : ' + n + ', pierres : ' + v);
}
