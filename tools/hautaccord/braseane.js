'use strict';
// Braséane, le quartier témoin : une maison basse autour d'une cheminée géante, avec un vrai feu et quelqu'un qui y vit.
const LAMPES = []; // les lampes de cuivre et les fenêtres des façades : elles s'éclairent quand le foyer froid est ranimé
neuf('=waxed_copper_bulb[lit=false]');
/** métier : 0 forge, 1 chaudronnerie, 2 famille, 3 réserve, 9 la maison vide au foyer froid. */
function maisonBraseane(p, W, D, f, s, metier = s % 4) {
	const k = KIT.braseane, H = 5, m = W >> 1, cz = D - 3.4, cx = (W - 1) / 2, ri = 2.35, r = Math.min(W, D) * .3, r0 = i => speck(s, i, 11);
	// sol, soubassement ancien, murs, ossature en saillie, bandeau de cuivre
	p.box(-1, 0, -1, W, 0, D, k.base); p.box(0, 1, 0, W - 1, H, D - 1, k.wall); p.shell(-1, 1, -1, W, 1, D, (x, y, z) => stair('polished_blackstone_bricks', z < 0 ? 2 : z === D ? 0 : x < 0 ? 1 : 3)); p.box(1, 1, 1, W - 2, H, D - 2, 0);
	p.box(1, 0, 1, W - 2, 0, D - 2, (x, y, z) => (x + z) % 4 ? B('polished_blackstone') : B('polished_basalt'));
	for (let x = 0; x < W; x += W > 11 ? 4 : 5) for (const z of [-1, D]) p.box(Math.min(x, W - 1), 1, z, Math.min(x, W - 1), H, z, B('polished_basalt')); for (const z of [0, D >> 1, D - 1]) for (const x of [-1, W]) p.box(x, 1, z, x, H, z, B('polished_basalt'));
	p.shell(-1, H, -1, W, H, D, B('cut_copper')); if (r0(1) < .5) p.box(W - 3, 2, 0, W - 2, 3, 0, B('gilded_blackstone' in LAYER ? 'polished_blackstone_bricks' : 'bricks'));
	// réparation récente : un coin refait en briques, posé un peu de travers
	{ const x = r0(2) < .5 ? 0 : W - 2; p.box(x, 1, D - 1, x + 1, 3, D - 1, B('bricks')); p.set(x, 4, D - 1, B('bricks')); }
	// fenêtres en retrait
	for (const [a, w] of W > 11 ? [[1, 3], [W - 4, 3]] : [[1, 2], [W - 3, 2]]) { windowAt(p, k, a, 2, 0, w, 2, { glass: B('lit_glass') }); }
	for (const x of [0, W - 1]) { p.box(x, 2, 3, x, 3, 4, B('lit_glass')); }
	const nuit = MC('gray_stained_glass'); for (let x = 0; x < W; x++) for (let y = 1; y <= H; y++) for (let z = -1; z < D; z++) if (p.get(x, y, z) === B('lit_glass')) { p.set(x, y, z, nuit); const [a, b] = p.pos(x, z); LAMPES.push([a - c, y, b - c]); }
	// porte de cuivre, marche, deux lampes
	p.box(m - 1, 1, -1, m + 1, 4, 0, B('copper_block')); p.box(m, 1, -1, m, 3, 1, 0); p.box(m, 1, 0, m, 2, 0, B('spruce_planks', 'plate', 2)); p.set(m, 3, 0, B('copper_block')); p.set(m, 3, -1, stair('cut_copper', 0, 1)); p.set(m, 0, -2, stair('polished_blackstone_bricks', 2));
	for (const x of [m - 1, m + 1]) { p.set(x, 3, -1, MC(metier === 9 ? 'waxed_copper_bulb[lit=false]' : 'waxed_copper_bulb[lit=true]')); const [a, b] = p.pos(x, -1); LAMPES.push([a - c, 3, b - c]); }
	// toit : cuivre et rangs plus anciens, il déborde de deux
	p.hip(-1, W, H + 1, -1, D, (x, q) => q % 3 === 2 ? 'exposed_cut_copper' : 'cut_copper'); p.box(1, H + 1, 1, W - 2, H + 1, D - 2, B('spruce_planks'));
	// la cheminée : fine dans la pièce, géante dehors, cerclée de cuivre
	const C = H + 9 + f * 5; for (let y = 1; y <= C; y++) { const e = y <= H ? ri : r + (y > C - 3 ? .9 : 0) + (y % 6 === 0 ? .5 : 0); p.tube(cx, cz, e - 1.3, e, y, y, y > H && y % 6 === 0 ? B('cut_copper') : (x, b, z) => b > H && b < C - 4 && speck(x, b, z) < .05 ? B('magma') : k.base(x, b, z)); if (y > H) p.disc(cx, cz, e - 1.3, y, y, 0); }
	p.disc(cx, cz, r - .8, C - 4, C - 4, B('magma')); p.disc(cx, cz, r - .8, C - 3, C - 3, B('lava')); p.disc(cx, cz, ri - .9, 1, 4, 0);
	// le foyer, ouvert vers la porte, derrière une grille
	const z0 = Math.round(cz - ri), X0 = Math.floor(cx), X1 = Math.ceil(cx); p.box(X0 - (X0 === X1 ? 1 : 0), 1, z0, X1 + (X0 === X1 ? 1 : 0), 2, z0 + 1, 0); p.disc(cx, cz, ri - .4, 0, 0, MC('magma_block'));
	if (metier === 9) { p.disc(cx, cz, ri - .4, 0, 0, B('polished_blackstone')); p.set(m, 1, Math.round(cz), MC('campfire[lit=false]')); place('foyer', p, m, 1, Math.round(cz)); place('foyer_devant', p, m, 1, 3); }
	else { p.disc(cx, cz, ri - .9, 1, 1, B('lava')); for (let x = X0 - (X0 === X1 ? 1 : 0); x <= X1 + (X0 === X1 ? 1 : 0); x++) p.set(x, 1, z0, MC('iron_bars')); }
	p.box(X0 - 1, 3, z0, X1 + 1, 3, z0, B('cut_copper'));
	// la vie : un métier par maison, et des traces de vies différentes
	p.set(m, H, 2, B('lantern', 'hang')); for (const x of [1, W - 2]) p.set(x, 4, D - 2, MC('light[level=12]'));
	const L = 1, R = W - 2;
	if (metier === 0) { p.set(L, 1, 1, F('anvil', 1)); p.set(L, 1, 3, MC('cauldron')); p.set(R, 1, 1, F('barrel', 0)); p.set(R, 1, 3, F('grindstone', 3)); p.set(R, 2, 1, MC('candle[candles=1,lit=true]')); p.set(L, 1, 4, MC('raw_copper_block')); p.set(R, 1, 4, MC('smithing_table')); }
	else if (metier === 1) { p.set(L, 1, 1, F('stonecutter', 1)); p.box(L, 1, 3, L, 2, 3, MC('waxed_copper_grate')); p.set(L, 1, 4, B('copper_block')); p.set(R, 1, 1, B('cut_copper')); p.set(R, 2, 1, MC('lightning_rod')); p.set(R, 1, 3, B('exposed_cut_copper')); p.set(R, 1, 4, B('copper_block')); p.set(R, 2, 4, slab('cut_copper')); }
	else if (metier === 2) { p.set(L + 1, 1, 2, fence('dark_oak_planks')); p.set(L + 1, 2, 2, MC('orange_carpet')); p.set(L, 1, 2, stair('spruce_planks', 3)); p.set(L + 2, 1, 2, stair('spruce_planks', 1)); p.box(R - 1, 1, 1, R, 1, 1, slab('orange_wool')); p.set(R, 1, 2, MC('barrel[facing=up]')); p.set(R, 2, 2, MC('candle[candles=1,lit=true]')); p.box(m - 1, 1, 3, m + 1, 1, 3, MC('gray_carpet')); p.set(R, 1, 4, F('chiseled_bookshelf', 3)); }
	else if (metier === 3) { p.box(L, 1, 1, L, 2, 2, MC('coal_block')); p.set(L, 1, 3, MC('coal_block')); p.box(R, 1, 1, R, 1, 3, MC('barrel[facing=up]')); p.set(R, 2, 1, MC('barrel[facing=up]')); p.set(R - 1, 1, 1, B('hay_block')); p.set(L, 1, 4, MC('raw_copper_block')); }
	else { p.set(L + 1, 1, 2, fence('dark_oak_planks')); p.set(L + 1, 2, 2, MC('gray_carpet')); p.set(L, 1, 2, stair('spruce_planks', 3)); p.set(L + 2, 1, 2, stair('spruce_planks', 1)); p.set(L + 1, 1, 3, stair('spruce_planks', 0)); p.set(R, 1, 1, MC('cobweb')); p.set(R, 1, 4, MC('flower_pot')); p.set(L, 4, 1, MC('cobweb')); } // la table est mise, personne ne vient
	// dehors : un tas de charbon, des caisses
	if (r0(5) < .6 && metier !== 9) { const x = r0(6) < .5 ? 0 : W - 2; p.set(x, 1, -3, MC('barrel[facing=up]')); p.set(x + 1, 1, -3, r0(7) < .5 ? MC('coal_block') : MC('raw_copper_block')); }
}
HOUSE.braseane = (p, W, D, f, s) => maisonBraseane(p, W, D, f, s);

/** Un petit faucon de cuivre sur son piquet : ceux de Petit Taule ne volent pas. */
function faucon(p, x, y, z, vieux = 0) { const m = vieux ? 'exposed_cut_copper' : 'cut_copper'; p.set(x, y, z, wall('polished_blackstone_bricks')); p.set(x, y + 1, z, B(m)); p.set(x - 1, y + 1, z, stair(m, 1, 1)); p.set(x + 1, y + 1, z, stair(m, 3, 1)); p.set(x, y + 2, z, stair(m, 2)); }

/** Personne ne marche dans la lave sans l'avoir vue : chaque bassin au ras du sol a sa margelle, sauf devant une grille. */
function margelles(w) {
	const lave = B('lava'), grille = MC('waxed_copper_grate'), muret = wall('polished_blackstone_bricks'), a = angle('braseane');
	for (let x = 90; x < N - 1; x++) for (let z = 1; z < N - 1; z++) { const s = w.get(x, G, z); if (s === lave || s === grille || w.get(x, G + 1, z)) continue; let feu = 0, pont = 0; for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) { const b = w.get(x + i, G, z + j); if (b === lave && !w.get(x + i, G + 1, z + j)) feu = i && j ? Math.max(feu, 1) : 2; if (b === grille && (!i || !j)) pont = 1; } if (feu === 2 || feu && !pont) w.set(x, G + 1, z, muret); }
}

/** La rue des forges et la grande place. Le repère : i le long de la rue (loin de la tour), j en travers. */
function rueBraseane(w, p) {
	const a = angle('braseane'), C = Math.cos(a), S = Math.sin(a), at = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)], K = KIT.braseane;
	for (let x = 0; x < N; x++) for (let z = 0; z < N; z++) { const dx = x - c, dz = z - c, i = dx * C + dz * S, j = -dx * S + dz * C, e = Math.abs(j), d = Math.hypot(dx, dz); if (i < 0 || d < 89 || d > 256) continue; const rue = d < 147 || d > 207; if (!rue || e > 7.5) continue;
		const pont = mod(Math.floor(i), 12) < 4; let b = e < 3.5 ? K.ground(x, 3, z) : e < 4.5 ? B(e < 4 ? 'polished_basalt' : 'polished_basalt') : e < 5.6 ? (pont ? MC('waxed_copper_grate') : B('lava')) : e < 6.6 ? B('polished_basalt') : B('polished_blackstone');
		w.set(x, G, z, b); if (e >= 4.5 && e < 5.6) w.set(x, G - 1, z, pont ? B('lava') : B('magma')); for (let y = G + 1; y < G + 4; y++) if (e < 7) w.set(x, y, z, 0);
	}
	// lampadaires, étals, guirlandes : la rue travaille
	for (let i = 94; i < 250; i += 9) { if (i > 144 && i < 210) continue; for (const s of [-1, 1]) { const [x, z] = at(i + (s > 0 ? 4 : 0), s * 7); lampPost(p.at(x, 0, z, cote(Math.atan2(-s * C, s * S))), 0, G + 1, 0, 'dark_oak_planks', 'lantern', 4); } }
	for (const [i, j] of [[102, -1], [126, 1], [222, 0]]) { const [x, z] = at(i, j); stall(p, x - 2, G + 1, z - 2, 'spruce_planks', 'orange_wool'); }
	// la place : on la lit en cercles, du basalte au cuivre
	const [mx, mz] = at(176, 0); for (let x = mx - 33; x <= mx + 33; x++) for (let z = mz - 33; z <= mz + 33; z++) { const d = Math.hypot(x - mx, z - mz); if (d < 33 && d > 18) { const q = w.get(x, G, z), s = STATES[q]; if (s && s.name === 'lava') continue; w.set(x, G, z, Math.abs(d - 31) < .7 ? B('cut_copper') : Math.abs(d - 27) < .5 ? B('polished_basalt') : K.ground(x, 9, z)); } }
	// l'atelier de Petit Taule, au bord de la place, et Orsane au pied de la cheminée
	const [tx, tz] = at(149, -16); const t = p.at(tx, G, tz); for (let x = -1; x <= 5; x++) for (let z = -1; z <= 4; z++) t.set(x, 0, z, B('polished_blackstone')); stall(t, 0, 1, 0, 'spruce_planks', 'orange_wool'); t.set(-1, 1, 2, F('stonecutter', 3)); faucon(t, 7, 1, 1); faucon(t, 7, 1, 4, 1); faucon(t, -3, 1, 4); t.set(1, 2, 0, stair('cut_copper', 2)); t.set(3, 2, 0, stair('exposed_cut_copper', 2)); place('taule', t, 2, 1, 2, 180);
	const [ox, oz] = at(150, 3); place('orsane', p, ox, G + 1, oz, 65); place('braseane', p, ...(([x, z]) => [x, G + 1, z])(at(120, 0)));
	const banc2 = at(152, 9); p.set(banc2[0], G + 1, banc2[1], F('anvil', 0));
}
