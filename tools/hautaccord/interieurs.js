'use strict';
// Le dedans des maisons, et la couture des bâtiments importants (docs/PROMPT-ARCHITECTURE.md, §2 et règle 21).
// Chaque maison d'un monde passe ici, en ville comme dans les ruines : un plafond à poutres, une lampe, un point à regarder, de quoi vivre.
neuf('=decorated_pot', '=composter', '=hay_block', '=potted_dandelion', '=potted_cornflower', '=potted_fern', '=soul_campfire[lit=true]', '=moss_carpet', '=brown_carpet', '=light_blue_carpet', '=yellow_carpet', '=blue_carpet', '=green_carpet',
	'=candle[candles=2,lit=true]', '=dried_kelp_block', '=beehive', '=lightning_rod[facing=up]', '=potted_oxeye_daisy');
for (const t of ['red', 'gray', 'orange', 'green', 'light_blue', 'blue', 'yellow', 'brown', 'white']) neuf(t + '_bed/foot', t + '_bed/head');
const POT = ['potted_dandelion', 'potted_cornflower', 'potted_fern', 'potted_oxeye_daisy'];
/**
 * Ce que chaque monde pose contre ses murs : [en bas, au-dessus]. d est le côté du mur, o le côté de la pièce.
 * regard : ce que l'on voit en ouvrant la porte. lit : la couleur du lit, ou rien là où l'on ne dort pas en bas.
 */
const DEDANS = {
	liesse: { lit: 'red', tapis: 'yellow', meubles: [(d, o) => [F('loom', o)], () => [B('hay_block')], () => [MC('note_block'), MC('potted_poppy')], (d, o) => [F('barrel', o), MC('red_carpet')]], regard: () => [B('cut_sandstone'), MC('target')] },
	murval: { lit: 'gray', tapis: 'gray', meubles: [(d, o) => [F('stonecutter', o)], () => [MC('barrel[facing=up]')], () => [B('polished_andesite'), MC('candle[candles=2,lit=true]')], () => [MC('smithing_table')]], regard: 'niche' },
	braseane: { lit: 'orange', meubles: [] }, // le foyer, la lampe et l'atelier sont déjà là (braseane.js) ; il ne manquait que l'endroit où l'on dort
	seve: { lit: 'green', tapis: 'moss', meubles: [() => [MC('composter')], (d, o, r) => [B('stripped_oak_wood'), MC(pick(POT, r))], () => [MC('crafting_table'), MC('potted_fern')]], regard: () => [B('stripped_oak_wood'), MC('potted_azalea_bush')] },
	ondelune: { tapis: 'light_blue', meubles: [() => [MC('water_cauldron[level=3]')], (d, o) => [F('barrel', o)], () => [MC('dried_kelp_block')], d => [stair('prismarine_bricks', d)]], regard: () => [B('prismarine_bricks'), B('sea_lantern')] },
	brises: { lit: 'light_blue', tapis: 'white', meubles: [() => [MC('cartography_table')], (d, o) => [F('loom', o)], (d, o) => [F('barrel', o), MC('white_carpet')]], regard: () => [B('stripped_birch_wood'), MC('lightning_rod[facing=up]')] },
	blancveille: { lit: 'blue', tapis: 'blue', meubles: [(d, o) => [F('barrel', o)], () => [B('polished_deepslate'), MC('candle[candles=1,lit=true]')], () => [MC('cauldron')]], regard: () => [MC('soul_campfire[lit=true]')] },
	midi: { lit: 'yellow', tapis: 'orange', meubles: [() => [MC('decorated_pot')], () => [MC('water_cauldron[level=3]')], () => [B('cut_sandstone'), MC('potted_dandelion')], (d, o) => [F('barrel', o)]], regard: () => [B('cut_sandstone'), B('gold_block')] },
	colossie: { lit: 'brown', tapis: 'brown', meubles: [() => [MC('crafting_table')], (d, o) => [F('barrel', o)], () => [B('stripped_spruce_wood'), MC('potted_cornflower')]], regard: () => [MC('cauldron'), MC('lightning_rod[facing=up]')] }, // un dé à coudre de géant et son aiguille
	marge: { lit: 'brown', tapis: 'red', meubles: [() => [B('bookshelf'), B('bookshelf')], (d, o) => [F('chiseled_bookshelf', o), MC('candle[candles=3,lit=true]')], () => [MC('cartography_table')], () => [B('bookshelf'), MC('potted_poppy')]], regard: (d, o) => [F('lectern', o)] },
	cendreval: { lit: 'gray', tapis: 'brown', meubles: [(d, o) => [F('grindstone', o)], (d, o) => [F('barrel', o)], () => [MC('smithing_table')], () => [MC('hay_block')]], regard: () => [MC('campfire[lit=false]')] },
};
const VERSX = [0, 1, 0, -1], VERSZ = [-1, 0, 1, 0];
/** Où se mettre pour regarder chaque pièce ; montré par « console.log(JSON.stringify(vues)) », jamais livré. */
const vues = {};
const comptes = { pieces: 0, vides: 0, coutures: 0 };

/** Ce que les maisons des images n'avaient pas besoin d'avoir : une vraie porte, et de la place derrière. */
const OUVRIR = {
	murval(p, W, D) { p.box(1, 5, 1, W - 2, 5, D - 2, B('dark_oak_planks')); if (etages.actif) for (let y = 10; !p.get(W >> 1, y, D >> 1); y += 5) p.box(1, y, 1, W - 2, y, D - 2, B('dark_oak_planks')); return [W >> 1, 1, 1]; },
	seve(p, W, D) { const cx = Math.round(W / 2), z = Math.round(D / 2 - W * .42 * .6); p.box(cx - 1, 1, z, cx + 1, 3, z, B('stripped_oak_wood')); p.box(cx, 1, z, cx, 2, z, B('oak_planks', 'plate', 2)); p.box(cx, 1, z + 1, cx, 2, z + 1, 0); return [cx, 1, z + 1]; },
	brises(p, W, D, s) { const U = 7 + (s % 3) * 2; return [1 + ((W - 3) >> 1), U + 1, 1]; },
	midi(p, W, D, s, f) { const m = W >> 1, H = 5 + f * 4, w2 = Math.floor(W * .55); p.box(1, 1, 2, W - 2, 4, D - 2, 0);
		if (etages.actif) { if (f > 1) p.box(1, 6, 2, W - 2, H - 3, D - 2, 0); p.box(w2 + 1, H + 1, 3, W - 2, H + 4, D - 2, 0); } /* la chambre derrière l'œil, et celle du toit */
		 p.box(m - 1, 1, 1, m + 1, 3, 1, B('stripped_spruce_wood')); p.box(m, 1, 1, m, 2, 1, B('spruce_planks', 'plate', 2)); return [m, 1, 2]; },
	colossie(p, W, D) { const m = W >> 1; p.box(m, 1, 1, m, 2, 1, 0); p.box(m, 1, 2, m, 2, 2, B('dark_oak_planks', 'plate', 2)); return [m, 1, 3]; },
};

/** Meuble la pièce derrière la porte. Rien n'est posé qui empêche d'en faire le tour. */
function habiter(p, W, D, monde, s, f = 1) {
	const k = KIT[monde], e = DEDANS[monde], [sx, Y, sz] = OUVRIR[monde] ? OUVRIR[monde](p, W, D, s, f) : [W >> 1, 1, 1], r = i => speck(s, i, W * 31 + D), cle = (x, z) => x * 64 + z;
	const libre = (x, z) => !p.get(x, Y, z) && !p.get(x, Y + 1, z), sol = new Map(), file = [[sx, sz]];
	while (file.length) { const [x, z] = file.pop(); if (sol.has(cle(x, z)) || x < 0 || z < 1 || x >= W || z >= D || !libre(x, z) || !p.get(x, Y - 1, z)) continue; sol.set(cle(x, z), [x, z]); each(4, d => file.push([x + VERSX[d], z + VERSZ[d]])); }
	if (sol.size < 9) { comptes.vides++; return; }
	comptes.pieces++; (vues[monde] ||= []).push([...p.pos(sx, sz).map(v => v - c), p.oy + Y - G, ...p.pos(sx, sz + 6).map(v => v - c), sol.size]);
	const pris = new Set(), garde = new Set(), depart = cle(sx, sz), a = (x, z) => sol.has(cle(x, z)) && !pris.has(cle(x, z));
	const relie = () => { const vu = new Set([depart]), q = [[sx, sz]]; while (q.length) { const [x, z] = q.pop(); each(4, d => { const u = x + VERSX[d], v = z + VERSZ[d]; if (a(u, v) && !vu.has(cle(u, v))) { vu.add(cle(u, v)); q.push([u, v]); } }); } return vu.size === sol.size - pris.size; };
	/** Réserve ces cases si l'on peut encore aller partout. */
	const reserve = (...cases) => { if (!cases.every(([x, z]) => a(x, z) && !garde.has(cle(x, z)) && Math.abs(x - sx) + Math.abs(z - sz) > 1)) return false; cases.forEach(([x, z]) => pris.add(cle(x, z))); if (relie()) return true; cases.forEach(([x, z]) => pris.delete(cle(x, z))); return false; };
	const pose = (x, z, colonne) => colonne.forEach((b, i) => p.set(x, Y + i, z, b));
	const murs = [...sol.values()].flatMap(([x, z]) => [0, 1, 2, 3].filter(d => !sol.has(cle(x + VERSX[d], z + VERSZ[d])) && p.get(x + VERSX[d], Y, z + VERSZ[d])).map(d => [x, z, d]));
	// 1. ce que l'on voit en ouvrant : au fond, en face de la porte
	const fond = murs.filter(m => m[2] === 2).sort((m, n) => Math.abs(m[0] - sx) - Math.abs(n[0] - sx) || n[1] - m[1])[0];
	if (fond && e.regard) { const [x, z, d] = fond; if (e.regard === 'niche') { p.set(x, Y + 1, z + 1, MC('candle[candles=1,lit=true]')); } else if (reserve([x, z])) pose(x, z, e.regard(d, (d + 2) & 3)); }
	if (etages.actif && !['braseane', 'brises'].includes(monde)) etages(p, W, D, monde, s, { sol, murs, reserve, garde, cle, Y });
	// 2. le lit, dans un coin
	const coins = murs.map(m => [...m, r(m[0] * 7 + m[1])]).sort((m, n) => m[3] - n[3]);
	if (e.lit) for (const [x, z, d] of coins) { const t = (d + 1) & 3, u = x + VERSX[t], v = z + VERSZ[t]; if (murs.some(m => m[0] === u && m[1] === v && m[2] === d) && reserve([x, z], [u, v])) { p.set(x, Y, z, B(e.lit + '_bed/foot', 'face', t)); p.set(u, Y, v, B(e.lit + '_bed/head', 'face', t)); break; } }
	// 3. la table, avec une chaise de chaque côté si la pièce est assez grande
	let table = null; if (sol.size > 24 && e.tapis) for (const [x, z] of [...sol.values()].sort((m, n) => Math.hypot(m[0] - W / 2, m[1] - D / 2) - Math.hypot(n[0] - W / 2, n[1] - D / 2))) { if (reserve([x, z], [x - 1, z], [x + 1, z])) { p.set(x, Y, z, fence(k.wood)); p.set(x, Y + 1, z, MC((e.tapis === 'moss' ? 'moss' : e.tapis) + '_carpet')); p.set(x - 1, Y, z, stair(k.wood, 3)); p.set(x + 1, Y, z, stair(k.wood, 1)); table = [x, z]; break; } }
	// 4. le reste contre les murs, sans se répéter plus qu'il ne faut
	let n = 0; const but = e.meubles.length && Math.min(7, Math.floor(sol.size / 6)); for (const [x, z, d] of coins.reverse()) { if (n >= but) break; if (!reserve([x, z])) continue; pose(x, z, e.meubles[(n + s) % e.meubles.length](d, (d + 2) & 3, r(x + z * 5))); n++; }
	// 5. un tapis là où l'on marche encore
	if (table) for (let u = -1; u <= 1; u++) for (const v of [-1, 1]) if (a(table[0] + u, table[1] + v)) p.set(table[0] + u, Y, table[1] + v, MC(e.tapis + '_carpet'));
	// 6. le plafond : une poutre sur trois, et une seule lampe
	const [lx, lz] = table || [sx, sz + 1]; let h = Y + 2; while (h < Y + 8 && !p.get(lx, h, lz)) h++;
	if (e.tapis && h > Y + 3 && h < Y + 8) { for (const [x, z] of sol.values()) if (z % 3 === lz % 3 && !p.get(x, h - 1, z) && p.get(x, h, z)) p.set(x, h - 1, z, h > Y + 4 ? B(k.beam) : slab(k.beam, 1)); if (h > Y + 4) p.set(lx, h - 2, lz, B(k.lamp, 'hang')); else p.set(lx, h - 1, lz, B(k.lamp, 'hang')); }
}

// ---------------------------------------------------------------- les étages : on y dort, on y travaille, on y range
neuf('=white_wool', '=cobweb', '=brewing_stand', '=potted_allium', '=potted_blue_orchid', '=barrel[facing=up]', '=barrel[facing=north]', '=candle[candles=1,lit=true]', '=chiseled_bookshelf[facing=north]', '=composter', '=smithing_table', '=fletching_table', '=flower_pot');
const bas = (n, haut) => () => haut ? [B(n), MC(haut)] : [B(n)], tonneau = haut => (d, o) => haut ? [F('barrel', o), MC(haut)] : [F('barrel', o)], outil = n => (d, o) => [F(n, o)], pose1 = (n, haut) => () => haut ? [MC(n), MC(haut)] : [MC(n)];
/** Pour chaque monde : la chambre, l'atelier, le grenier. Un lit de la couleur du monde, et ce que l'on fait là-haut quand personne ne regarde. */
const LOGIS = {
	liesse: { lit: 'red', tapis: 'yellow', chambre: [tonneau('red_carpet'), pose1('note_block', 'potted_poppy'), bas('cut_sandstone', 'candle[candles=2,lit=true]')], atelier: [outil('loom'), () => [B('red_wool'), B('yellow_wool')], tonneau('yellow_carpet'), bas('white_wool')], grenier: [pose1('hay_block'), bas('red_wool'), pose1('target'), tonneau()] },
	murval: { lit: 'gray', tapis: 'gray', chambre: [tonneau('candle[candles=1,lit=true]'), bas('polished_andesite', 'potted_fern'), pose1('barrel[facing=up]')], atelier: [outil('stonecutter'), bas('stone_bricks'), pose1('smithing_table'), () => [B('polished_andesite'), slab('polished_andesite')]], grenier: [() => [MC('barrel[facing=up]'), MC('barrel[facing=up]')], pose1('hay_block'), bas('cobblestone')] },
	seve: { lit: 'green', tapis: 'moss', chambre: [bas('stripped_oak_wood', 'potted_fern'), tonneau('moss_carpet')], atelier: [pose1('composter'), bas('stripped_oak_wood', 'potted_azalea_bush'), pose1('crafting_table')], grenier: [pose1('hay_block'), pose1('beehive'), pose1('composter')] },
	ondelune: { lit: 'light_blue', tapis: 'blue', chambre: [tonneau('candle[candles=2,lit=true]'), bas('prismarine_bricks', 'potted_blue_orchid'), pose1('water_cauldron[level=3]')], atelier: [outil('loom'), tonneau('light_blue_carpet'), pose1('cartography_table'), pose1('dried_kelp_block')], grenier: [pose1('dried_kelp_block'), tonneau(), () => [MC('barrel[facing=up]'), MC('dried_kelp_block')]] },
	blancveille: { lit: 'blue', tapis: 'blue', chambre: [bas('polished_deepslate', 'candle[candles=1,lit=true]'), tonneau('blue_carpet'), (d, o) => [stair('spruce_planks', d)]], atelier: [outil('grindstone'), bas('spruce_planks', 'candle[candles=2,lit=true]'), pose1('smithing_table'), tonneau()], grenier: [bas('spruce_planks'), tonneau(), (d, o) => [stair('spruce_planks', d)]] },
	midi: { lit: 'yellow', tapis: 'orange', chambre: [pose1('decorated_pot'), bas('cut_sandstone', 'potted_dandelion'), tonneau('orange_carpet')], atelier: [outil('loom'), pose1('decorated_pot'), bas('orange_wool')], grenier: [pose1('decorated_pot'), tonneau()] },
	colossie: { lit: 'brown', tapis: 'brown', chambre: [tonneau('candle[candles=1,lit=true]'), bas('stripped_spruce_wood', 'potted_cornflower')], atelier: [() => [B('stripped_spruce_wood'), B('white_wool')], outil('stonecutter'), pose1('crafting_table')], grenier: [pose1('hay_block'), tonneau()] },
	marge: { lit: 'brown', tapis: 'red', chambre: [() => [B('bookshelf'), MC('candle[candles=3,lit=true]')], (d, o) => [F('chiseled_bookshelf', o), B('bookshelf')], tonneau('potted_poppy')], atelier: [outil('lectern'), pose1('cartography_table'), () => [B('bookshelf'), B('bookshelf')], (d, o) => [F('chiseled_bookshelf', o)]], grenier: [bas('bookshelf'), () => [B('bookshelf'), B('bookshelf')], tonneau()] },
	cendreval: { lit: 'gray', tapis: 'brown', chambre: [tonneau('candle[candles=1,lit=true]'), bas('spruce_planks', 'potted_poppy'), pose1('barrel[facing=up]')], atelier: [outil('grindstone'), pose1('smithing_table'), tonneau(), bas('spruce_planks', 'flower_pot')], grenier: [pose1('hay_block'), tonneau(), pose1('hay_block')] },
};
Object.assign(comptes, { chambre: 0, atelier: 0, grenier: 0, echelles: 0 });
/** Où regarder chaque étage ; montré à la construction, jamais livré. */
const vuesHaut = {};
/**
 * Relie la pièce du bas à celles du dessus par une échelle contre un mur, puis les meuble. « bas » est la pièce d'où l'on part. La case au
 * pied de l'échelle et celle où l'on arrive restent libres, et l'on peut toujours faire le tour de la pièce.
 */
function etages(p, W, D, monde, s, dessous) {
	const e = LOGIS[monde], k = KIT[monde], cube = (x, y, z) => { const b = p.get(x, y, z), t = b && STATES[b]; return t && t.shape === 'cube' && !/glass|leaves|water|lava/.test(t.name); };
	const cle = (x, z) => x * 64 + z + 8, dit = [];
	for (let n = 1; n < 4; n++) { let ici = null; const r = i => speck(s, i, W * 17 + D + n * 5);
		const choix = (monde === 'seve' ? [...dessous.sol.values()].flatMap(([x, z]) => [0, 1, 2, 3].map(d => [x, z, d])).filter(([x, z, d]) => Math.hypot(x + VERSX[d] - W / 2, z + VERSZ[d] - D / 2) > Math.hypot(x - W / 2, z - D / 2)) : dessous.murs).map(m => [...m, (m[2] === 0 ? 2 : 0) + (monde === 'seve' ? -Math.hypot(m[0] - W / 2, m[1] - D / 2) * 3 : 0) + r(m[0] * 7 + m[1])]).sort((a, b) => a[3] - b[3]);
		for (const [x, z, d] of choix) { const vx = VERSX[d], vz = VERSZ[d], ax = x - vx, az = z - vz; let y = dessous.Y; while (y < dessous.Y + 9 && !p.get(x, y, z)) y++; const plafond = y; while (y < plafond + 5 && p.get(x, y, z)) y++;
			if (plafond < dessous.Y + 3 || y === plafond + 5 || !dessous.sol.has(dessous.cle(ax, az))) continue; let tient = true, poteau = false; for (let q = dessous.Y; q < y && tient; q++) tient = cube(x + vx, q, z + vz); if (!tient && monde === 'seve') { poteau = tient = true; for (let q = dessous.Y; q < y - 1 && tient; q++) tient = cube(x + vx, q, z + vz) || !p.get(x + vx, q, z + vz); } if (!tient) continue; // un arbre n'a pas de mur droit : l'échelle s'appuie sur une perche
			// la pièce du dessus
			const Y = y, sol = new Map(), file = [[ax, az]], hauteur = (u, v) => { let q = Y + 2; while (q < Y + 14 && !p.get(u, q, v)) q++; return q; }; let ouvert = false;
			while (file.length) { const [u, v] = file.pop(); if (sol.has(cle(u, v)) || u < 0 || v < -3 || u >= W || v >= D || p.get(u, Y, v) || p.get(u, Y + 1, v) || !p.get(u, Y - 1, v)) continue; const h = hauteur(u, v); if (h === Y + 14) { ouvert = true; break; } sol.set(cle(u, v), [u, v, h]); each(4, i => file.push([u + VERSX[i], v + VERSZ[i]])); }
			if (ouvert || sol.size < 9 || !sol.has(cle(x, z)) || !sol.has(cle(ax, az))) continue;
			const pris = new Set([cle(x, z)]), garde = new Set(), a = (u, v) => sol.has(cle(u, v)) && !pris.has(cle(u, v));
			const relie = () => { const vu = new Set([cle(ax, az)]), q = [[ax, az]]; while (q.length) { const [u, v] = q.pop(); each(4, i => { const g = u + VERSX[i], h = v + VERSZ[i]; if (a(g, h) && !vu.has(cle(g, h))) { vu.add(cle(g, h)); q.push([g, h]); } }); } return vu.size === sol.size - pris.size; };
			const perche = poteau && dessous.sol.has(dessous.cle(x + vx, z + vz)) ? [[x + vx, z + vz]] : []; if (!relie() || !dessous.reserve([x, z], ...perche)) continue; if (poteau) for (let q = dessous.Y; q < y; q++) p.set(x + vx, q, z + vz, B('stripped_oak_wood'));
			dessous.garde.add(dessous.cle(ax, az)); for (let q = dessous.Y; q < Y; q++) p.set(x, q, z, F('ladder', (d + 2) & 3)); comptes.echelles++;
			const reserve = (...cases) => { if (!cases.every(([u, v]) => a(u, v) && !garde.has(cle(u, v)) && Math.abs(u - ax) + Math.abs(v - az) > 1)) return false; cases.forEach(([u, v]) => pris.add(cle(u, v))); if (relie()) return true; cases.forEach(([u, v]) => pris.delete(cle(u, v))); return false; };
			const murs = [...sol.values()].flatMap(([u, v]) => [0, 1, 2, 3].filter(i => !sol.has(cle(u + VERSX[i], v + VERSZ[i])) && p.get(u + VERSX[i], Y, v + VERSZ[i])).map(i => [u, v, i]));
			ici = { sol, murs, reserve, garde, cle, Y, a, ax, az }; break; }
		if (!ici) break; const { sol, Y, reserve, murs, a } = ici, plafonds = [...sol.values()].map(v => v[2]), mansarde = Math.max(...plafonds) > Math.min(...plafonds) + 1; dit.push([ici, mansarde ? 'grenier' : n === 1 || r(2) < .35 ? 'chambre' : 'atelier']); dessous = ici; }
	// on meuble après avoir percé : l'échelle suivante a déjà sa place
	dit.forEach(([{ sol, Y, reserve, murs, a, ax, az }, genre], n) => { const r = i => speck(s + n * 3, i, W * 13 + D), coins = murs.map(m => [...m, r(m[0] * 5 + m[1])]).sort((m, n) => m[3] - n[3]); comptes[genre]++; let lit = null, lits = genre === 'chambre' ? sol.size > 40 ? 2 : 1 : 0;
		for (const [x, z, d] of coins) { if (!lits) break; for (const t of [(d + 1) & 3, (d + 3) & 3]) { const u = x + VERSX[t], v = z + VERSZ[t]; if (!murs.some(m => m[0] === u && m[1] === v && m[2] === d) || !reserve([x, z], [u, v])) continue; p.set(x, Y, z, B(e.lit + '_bed/foot', 'face', t)); p.set(u, Y, v, B(e.lit + '_bed/head', 'face', t)); lit = [x - VERSX[d], z - VERSZ[d], u - VERSX[d], v - VERSZ[d]]; lits--; break; } }
		let table = null; if (genre === 'atelier' && sol.size > 20) for (const [x, z] of [...sol.values()].sort((m, n) => Math.hypot(m[0] - W / 2, m[1] - D / 2) - Math.hypot(n[0] - W / 2, n[1] - D / 2))) if (reserve([x, z], [x + 1, z], [x, z + 1])) { p.set(x, Y, z, slab(k.wood, 1)); p.set(x + 1, Y, z, slab(k.wood, 1)); p.set(x, Y, z + 1, stair(k.wood, 2)); p.set(x + 1, Y + 1, z, MC('candle[candles=2,lit=true]')); table = [x, z]; break; }
		let m = 0; const but = Math.min(genre === 'grenier' ? 8 : 6, Math.floor(sol.size / 5)), liste = e[genre]; for (const [x, z, d] of coins.reverse()) { if (m >= but) break; if (p.get(x, Y + 1, z) || !reserve([x, z])) continue; liste[(m + s) % liste.length](d, (d + 2) & 3).forEach((b, i) => { if (!p.get(x, Y + i, z)) p.set(x, Y + i, z, b); }); m++; }
		if (lit) for (const [u, v] of [[lit[0], lit[1]], [lit[2], lit[3]]]) if (a(u, v)) p.set(u, Y, v, MC(e.tapis + '_carpet'));
		// une seule lampe, là où le plafond est le plus haut ; dans une pièce à plafond droit, des poutres
		const [lx, lz, lh] = [...sol.values()].sort((g, h) => h[2] - g[2] || Math.hypot(g[0] - W / 2, g[1] - D / 2) - Math.hypot(h[0] - W / 2, h[1] - D / 2))[0], bout = Math.min(lh - 1, Y + 5); if (genre !== 'grenier' && lh > Y + 3) for (const [x, z, h] of sol.values()) if (h === lh && mod(z - lz, 3) === 0 && !p.get(x, h - 1, z) && (x !== lx || z !== lz)) p.set(x, h - 1, z, slab(k.beam, 1));
		for (let y = lh - 1; y > bout; y--) p.set(lx, y, lz, B('iron_chain', 'chain')); if (!p.get(lx, bout, lz)) p.set(lx, bout, lz, B(k.lamp, 'hang'));
		const loin = [...sol.values()].sort((g, h) => Math.hypot(h[0] - ax, h[1] - az) - Math.hypot(g[0] - ax, g[1] - az))[0]; (vuesHaut[monde + '_' + genre] ||= []).push([...p.pos(ax, az).map(v => v - c), p.oy + Y - G, ...p.pos(loin[0], loin[1]).map(v => v - c), sol.size]); });
}

/** Là où le minerai a presque la couleur du mur, la pierre a bruni de chaque côté de la fêlure. */
const BORD = { liesse: 'red_terracotta', midi: 'terracotta', brises: 'weathered_cut_copper', colossie: 'dark_oak_planks', braseane: 'exposed_cut_copper', seve: 'dark_oak_wood' };
/** D'où part la couture d'un monument vu de l'avenue, au-dessus de ce qui la cacherait : [x, y, hauteur, pente]. */
const DEPART = { braseane: [-8, 25, 26, .6], liesse: [-15, 2, 23, .95], colossie: [-13, 14, 34, .75], brises: [-6, 16, 32, .36], seve: [-6, 3, 32, .36] };
/** Les murs à trous, ou de près de la même couleur que le minerai : une fêlure de trois blocs, et l'on a muré ce qu'elle traversait. */
const LARGE = { liesse: 3, colossie: 3, brises: 3, seve: 3 };
/** Jusqu'où la couture s'enfonce : dans la porte des géants, elle court sur les planches. Le cylindre de l'arène a une face connue. */
const CREUX = { liesse: -2, colossie: 5 }, PEAU = { liesse: (x, y) => { const r = 23 - Math.floor((y - 1) / 8) * .8; return Math.abs(x) < r ? -Math.round(Math.sqrt(r * r - x * x)) : null; } };
/**
 * La couture : une seule fêlure en biais, réparée avec le minerai du monde, sur la façade. Elle suit le premier bloc plein que l'on voit
 * depuis la rue, donc elle traverse poteaux et murs. Toujours dans le même sens, comme si un seul choc avait traversé la rue.
 */
function couture(p, monde, x, y, h, pente, loin, large) {
	const peau = large > 1 && PEAU[monde], plein = (u, v) => { const mur = peau ? peau(u, v) : null; for (let z = -loin; z <= (large > 1 && monde in CREUX ? CREUX[monde] : 3); z++) { if (mur !== null && z > mur) return mur; const b = p.get(u, v, z), t = b && STATES[b]; if (t && t.shape === 'cube') return /glass|leaves|water|lava|lantern/.test(t.name) && !(large > 2 && monde === 'colossie') ? null : z; } return mur; };
	const bord = BORD[monde], fente = []; let a = x; for (let i = 0; i < h; i++) { if (speck(i, x, 5) < pente) a++; const w = large > 2 ? 2 + (speck(i, 3, x) < .5) : large > 1 || speck(i, 3, x) < .3 ? 2 : 1; for (let u = 0; u < w; u++) fente.push([a + u, y + i, B(KIT[monde].ore)]); if (bord && large > 1) for (const u of [-1, w]) fente.unshift([a + u, y + i, B(bord)]); }
	const ou = fente.map(([u, v]) => plein(u, v)); let dit = 0; fente.forEach(([u, v, b], i) => { if (ou[i] !== null) { p.set(u, v, ou[i], b); if (peau) { p.set(u, v, ou[i] + 1, B('cut_sandstone')); for (let z = ou[i] - 4; z < ou[i]; z++) { const t = STATES[p.get(u, v, z)]; if (t && t.shape === 'flag') p.set(u, v, z, 0); } } dit++; } });
	if (dit > h / 3) comptes.coutures++;
}

for (const monde of Object.keys(DEDANS)) {
	const nue = HOUSE[monde], grand = MONUMENT[monde];
	HOUSE[monde] = (p, W, D, f, s) => { const demeure = s % 6 === 0; nue(p, W, D, demeure ? 3 : f, s); habiter(p, W, D, monde, s, demeure ? 3 : f); if (demeure) couture(p, monde, 1, monde === 'brises' ? 9 : 2, 16, .4, 4, 1); };
	// les images avaient mis ces coutures sur un côté ou l'autre ; ici, une seule, sur la façade
	MONUMENT[monde] = p => { const avant = window.seam; window.seam = () => {}; const t = grand(p); window.seam = avant; couture(p, monde, ...(DEPART[monde] || [-9, 3, 40, .5]), 34, LARGE[monde] || 2); return t; };
}
