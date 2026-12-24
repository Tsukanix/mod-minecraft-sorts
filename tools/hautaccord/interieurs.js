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
	murval(p, W, D) { p.box(1, 5, 1, W - 2, 5, D - 2, B('dark_oak_planks')); return [W >> 1, 1, 1]; },
	seve(p, W, D) { const cx = Math.round(W / 2), z = Math.round(D / 2 - W * .42 * .6); p.box(cx - 1, 1, z, cx + 1, 3, z, B('stripped_oak_wood')); p.box(cx, 1, z, cx, 2, z, B('oak_planks', 'plate', 2)); p.box(cx, 1, z + 1, cx, 2, z + 1, 0); return [cx, 1, z + 1]; },
	brises(p, W, D, s) { const U = 7 + (s % 3) * 2; return [1 + ((W - 3) >> 1), U + 1, 1]; },
	midi(p, W, D) { const m = W >> 1; p.box(1, 1, 2, W - 2, 4, D - 2, 0); p.box(m - 1, 1, 1, m + 1, 3, 1, B('stripped_spruce_wood')); p.box(m, 1, 1, m, 2, 1, B('spruce_planks', 'plate', 2)); return [m, 1, 2]; },
	colossie(p, W, D) { const m = W >> 1; p.box(m, 1, 1, m, 2, 1, 0); p.box(m, 1, 2, m, 2, 2, B('dark_oak_planks', 'plate', 2)); return [m, 1, 3]; },
};

/** Meuble la pièce derrière la porte. Rien n'est posé qui empêche d'en faire le tour. */
function habiter(p, W, D, monde, s) {
	const k = KIT[monde], e = DEDANS[monde], [sx, Y, sz] = OUVRIR[monde] ? OUVRIR[monde](p, W, D, s) : [W >> 1, 1, 1], r = i => speck(s, i, W * 31 + D), cle = (x, z) => x * 64 + z;
	const libre = (x, z) => !p.get(x, Y, z) && !p.get(x, Y + 1, z), sol = new Map(), file = [[sx, sz]];
	while (file.length) { const [x, z] = file.pop(); if (sol.has(cle(x, z)) || x < 0 || z < 1 || x >= W || z >= D || !libre(x, z) || !p.get(x, Y - 1, z)) continue; sol.set(cle(x, z), [x, z]); each(4, d => file.push([x + VERSX[d], z + VERSZ[d]])); }
	if (sol.size < 9) { comptes.vides++; return; }
	comptes.pieces++; (vues[monde] ||= []).push([...p.pos(sx, sz).map(v => v - c), p.oy + Y - G, ...p.pos(sx, sz + 6).map(v => v - c), sol.size]);
	const pris = new Set(), depart = cle(sx, sz), a = (x, z) => sol.has(cle(x, z)) && !pris.has(cle(x, z));
	const relie = () => { const vu = new Set([depart]), q = [[sx, sz]]; while (q.length) { const [x, z] = q.pop(); each(4, d => { const u = x + VERSX[d], v = z + VERSZ[d]; if (a(u, v) && !vu.has(cle(u, v))) { vu.add(cle(u, v)); q.push([u, v]); } }); } return vu.size === sol.size - pris.size; };
	/** Réserve ces cases si l'on peut encore aller partout. */
	const reserve = (...cases) => { if (!cases.every(([x, z]) => a(x, z) && Math.abs(x - sx) + Math.abs(z - sz) > 1)) return false; cases.forEach(([x, z]) => pris.add(cle(x, z))); if (relie()) return true; cases.forEach(([x, z]) => pris.delete(cle(x, z))); return false; };
	const pose = (x, z, colonne) => colonne.forEach((b, i) => p.set(x, Y + i, z, b));
	const murs = [...sol.values()].flatMap(([x, z]) => [0, 1, 2, 3].filter(d => !sol.has(cle(x + VERSX[d], z + VERSZ[d])) && p.get(x + VERSX[d], Y, z + VERSZ[d])).map(d => [x, z, d]));
	// 1. ce que l'on voit en ouvrant : au fond, en face de la porte
	const fond = murs.filter(m => m[2] === 2).sort((m, n) => Math.abs(m[0] - sx) - Math.abs(n[0] - sx) || n[1] - m[1])[0];
	if (fond && e.regard) { const [x, z, d] = fond; if (e.regard === 'niche') { p.set(x, Y + 1, z + 1, MC('candle[candles=1,lit=true]')); } else if (reserve([x, z])) pose(x, z, e.regard(d, (d + 2) & 3)); }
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

/** Là où le minerai a presque la couleur du mur, la pierre a bruni de chaque côté de la fêlure. */
const BORD = { liesse: 'orange_terracotta', midi: 'terracotta', brises: 'oak_planks', colossie: 'stripped_spruce_wood', braseane: 'exposed_cut_copper' };
/** D'où part la couture d'un monument vu de l'avenue, au-dessus de ce qui la cacherait : [x, y, hauteur, pente]. */
const DEPART = { braseane: [-8, 25, 26, .6], liesse: [-13, 8, 26, .95], colossie: [-13, 22, 25, .95], brises: [-6, 17, 24, .5] };
/**
 * La couture : une seule fêlure en biais, réparée avec le minerai du monde, sur la façade. Elle suit le premier bloc plein que l'on voit
 * depuis la rue, donc elle traverse poteaux et murs. Toujours dans le même sens, comme si un seul choc avait traversé la rue.
 */
function couture(p, monde, x, y, h, pente, loin, large) {
	const plein = (u, v) => { for (let z = -loin; z <= (monde === 'liesse' && large > 1 ? -2 : 3); z++) { const b = p.get(u, v, z), t = b && STATES[b]; if (t && t.shape === 'cube') return /glass|leaves|water|lava|lantern/.test(t.name) ? null : z; } return null; };
	const bord = BORD[monde], fente = []; let a = x; for (let i = 0; i < h; i++) { if (speck(i, x, 5) < pente) a++; const w = large > 1 || speck(i, 3, x) < .3 ? 2 : 1; for (let u = 0; u < w; u++) fente.push([a + u, y + i, B(KIT[monde].ore)]); if (bord && large > 1) for (const u of [-1, w]) fente.unshift([a + u, y + i, B(bord)]); }
	const ou = fente.map(([u, v]) => plein(u, v)); let dit = 0; fente.forEach(([u, v, b], i) => { if (ou[i] !== null) { p.set(u, v, ou[i], b); dit++; } });
	if (dit > h / 3) comptes.coutures++;
}

for (const monde of Object.keys(DEDANS)) {
	const nue = HOUSE[monde], grand = MONUMENT[monde];
	HOUSE[monde] = (p, W, D, f, s) => { const demeure = s % 6 === 0; nue(p, W, D, demeure ? 3 : f, s); habiter(p, W, D, monde, s); if (demeure) couture(p, monde, 1, monde === 'brises' ? 9 : 2, 16, .4, 4, 1); };
	// les images avaient mis ces coutures sur un côté ou l'autre ; ici, une seule, sur la façade
	MONUMENT[monde] = p => { const avant = window.seam; window.seam = () => {}; const t = grand(p); window.seam = avant; couture(p, monde, ...(DEPART[monde] || [-9, 3, 40, .5]), 34, 2); return t; };
}
