'use strict';
// Les camps des Héritiers (docs/histoire/secte.md, PROMPT-ARCHITECTURE §8). Ils ne construisent pas, ils s'accrochent : un échafaudage de bois
// sombre serré autour d'une vieille pierre. La couture est arrachée, et la cage de minerais volés, tout en haut, est la seule lumière.
const CAMP = 36, SIEGE = 54, NOIR = 'dark_oak_planks', TRONC = 'dark_oak_wood';
neuf('black_wool', '=chest[facing=south]', '=chest[facing=north]', '=barrel[facing=up]', '=iron_chain[axis=y]', '=dead_bush');
/** La terre battue d'un camp, l'herbe autour. */
function terre(w, R, clair) { for (let x = -R - 1; x <= R + 1; x++) for (let z = -R - 1; z <= R + 1; z++) { const d = Math.hypot(x, z), u = noise(x + 300, 1, z + 300, 5, 8) + (d - clair) * .06; if (d > R + 1) continue; for (let y = G - 3; y < G; y++) w.set(c + x, y, c + z, B(y < G - 1 ? 'stone' : 'dirt')); w.set(c + x, G, c + z, B(u > .62 ? 'grass_block' : u > .42 ? 'coarse_dirt' : u > .3 ? 'gravel' : 'podzol')); if (u > .7 && speck(x, 8, z) < .25) w.set(c + x, G + 1, c + z, B('short_grass', 'plant')); } }
/** La cage : un socle de fer, douze barreaux, et tout ce qu'ils ont pris, ensemble. */
function cageVolee(p, y, chaine = 0) {
	p.disc(0, 0, 3.4, y, y, B('polished_blackstone')); p.disc(0, 0, 3.4, y + 6, y + 6, B('polished_blackstone')); p.disc(0, 0, 1.6, y + 7, y + 7, slab('polished_blackstone'));
	anneau(p, 2.4, 3.4, (x, z) => { for (let k = 1; k < 6; k++) p.set(x, y + k, z, MC('iron_bars')); });
	const vole = ['ochre_froglight', 'verdant_froglight', 'pearlescent_froglight', 'amethyst_block', 'sea_lantern', 'magma', 'ochre_froglight'];
	for (let x = -2; x <= 2; x++) for (let z = -2; z <= 2; z++) for (let k = 1; k < 5; k++) if (Math.hypot(x, z) < 2.4 && k <= 4.4 - Math.hypot(x, z) + speck(x, k, z)) p.set(x, y + k, z, B(vole[hash(x + 9, k + y, z + 9) % vole.length]));
	for (let k = 0; k < chaine; k++) p.set(0, y + 8 + k, 0, MC('iron_chain[axis=y]'));
}
/** Une volée de marches de huit blocs, le long de l'échafaudage, avec son trou dans le plancher du dessus. */
function volee(p, y0, r) { for (let i = 0; i < 8; i++) for (const z of [r, r + 1]) { const x = -7 + i, y = y0 + 1 + i; for (let k = 1; k < 4; k++) p.set(x, y + k, z, 0); p.set(x, y, z, stair('spruce_planks', 1)); if (i) p.set(x, y - 1, z, stair(NOIR, 3, 1)); } }
/** La palissade : des troncs taillés en pointe, inégaux, une brèche ou deux, et une porte au sud. */
function palissade(p, r, seed) { for (let a = 0; a < TAU; a += .7 / r) { const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), t = hash(x, seed, z); if (z > 0 && Math.abs(x) < 4 || noise(x + 300, seed, z + 300, 7, 3) > .78) continue; const h = 4 + t % 3; p.box(x, 1, z, x, h, z, B(t % 5 === 0 ? 'spruce_wood' : TRONC)); p.set(x, h + 1, z, t % 2 ? fence(NOIR) : slab(NOIR)); }
	const z = Math.round(Math.sqrt(r * r - 16)); for (const s of [-1, 1]) { p.box(s * 5, 1, z - 1, s * 4, 9, z, B(TRONC)); p.line(s * 5, 1, z + 3, s * 5, 6, z, 0, B(TRONC)); banner(p, s * 5, 8, z + 1, 0, 5, 'black_wool', 'red_wool'); } p.box(-6, 8, z, 6, 8, z, B(TRONC)); p.box(-7, 9, z - 1, 7, 9, z + 1, slab(NOIR)); }
/** Une tente de toile noire et grise, ouverte devant, avec un lit de paille. */
function tente(p, seed) { for (let k = 0; k < 4; k++) for (const s of [-1, 1]) p.box(s * (3 - k), 1 + k, -3, s * (3 - k), 1 + k, 3, (x, y, z) => B(mod(z + seed, 4) < 1 ? 'red_wool' : 'black_wool')); for (const z of [-3, 3]) p.box(0, 1, z, 0, 5, z, B(TRONC)); p.box(-2, 1, -3, 2, 3, -3, (x, y) => Math.abs(x) < 3 - y + 1 && x ? B('gray_wool') : -1); p.box(-1, 1, -2, -1, 1, 0, B('gray_wool', 'carpet')); p.set(1, 1, -2, MC('barrel[facing=up]')); }
/** Des caisses et des tonneaux : ce qu'ils n'ont pas encore trié. */
function butin(p, seed) { for (const [x, y, z] of [[0, 1, 0], [1, 1, 0], [0, 1, 1], [0, 2, 0], [2, 1, 1]]) p.set(x, y, z, speck(x + seed, y, z) < .5 ? MC('barrel[facing=up]') : B(NOIR)); p.set(1, 1, 1, slab(NOIR)); }
/** Les vieilles pierres d'un avant-poste : une tour de Murval, une tour ronde de Midi, un morceau de nef de Blancveille. */
const VIEUX = [
	{ dans: (x, y, z) => { const m = Math.max(Math.abs(x), Math.abs(z)); return m <= 8 && m > (y < 7 ? 5 : 6); }, trou: (x, y, z) => mod(y, 7) > 3 && y > 6 && (Math.abs(x) < 1 || Math.abs(z) < 1 || Math.abs(Math.abs(x) - 4) < 1 && Math.abs(z) > 5), mat: () => grad(0, 24, [mix([[B('mossy_cobblestone'), 3], [B('cobblestone'), 2], [B('tuff'), 1]]), mossy, mossy, mix([[B('stone_bricks'), 4], [B('andesite'), 3]])]), haut: (x, y, z) => 17 + x * .75 + noise(x + 40, y, z + 40, 4, 3) * 7, bande: 'polished_andesite' },
	{ dans: (x, y, z) => { const d = Math.hypot(x, z); return d <= 8.3 && d > 5.8; }, trou: (x, y, z) => mod(y, 8) > 3 && mod(y, 8) < 7 && y > 6 && Math.abs(mod(Math.atan2(z, x) * 4 / Math.PI + .5, 1) - .5) < .12, mat: () => grad(0, 26, [mix([[B('red_sandstone'), 2], [B('packed_mud'), 2], [B('sandstone'), 2]]), KIT.midi.base, KIT.midi.wall, KIT.midi.wall]), haut: (x, y, z) => 18 - z * .8 + noise(x + 40, y, z + 40, 4, 3) * 8, bande: 'terracotta' },
	{ dans: (x, y, z) => Math.abs(x) <= 8 && Math.abs(z) <= 8 && (Math.abs(x) > 5 || z < -5), trou: (x, y, z) => { const t = Math.abs(mod(z + 4, 8) - 4), k = y % 12; return y < 12 ? t < 2.4 - Math.max(0, y - 7) * .5 && y < 11 && Math.abs(z) < 7 : t < 1.4 && k > 2 && k < 9; }, mat: () => grad(0, 26, [mix([[B('deepslate'), 2], [B('packed_ice'), 1], [B('deepslate_bricks'), 2]]), KIT.blancveille.wall, KIT.blancveille.wall, mix([[B('polished_deepslate'), 2], [B('deepslate_tiles'), 2]])]), haut: (x, y, z) => 20 - x * .5 - z * .5 + noise(x + 40, y, z + 40, 4, 3) * 6, bande: 'polished_deepslate' }];
/** Un avant-poste : trois planchers autour de la pierre, trois volées de marches, un toit, la cage. La porte est au sud. */
function avantPoste(v) {
	const w = new World(N, YMAX, N), p = w.at(c, G, c), o = VIEUX[v], mat = o.mat(); terre(w, CAMP, 24);
	// la pierre d'avant, cassée en biais ; un socle, des bandeaux, et la couture arrachée
	for (let y = 0; y <= 34; y++) for (let x = -9; x <= 9; x++) for (let z = -9; z <= 9; z++) { if (!o.dans(x, y, z) || y > Math.min(29, o.haut(x, y, z)) || y > 0 && o.trou(x, y, z)) continue; p.set(x, y, z, y === 7 || y === 15 ? B(o.bande) : mat(x + 60, y, z + 60)); }
	for (let i = 0; i < 26; i++) { const a = speck(i, 2, v) * TAU, r = 5 * speck(i, 3, v), x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r); p.add(x, 1, z, mat(x + 60, 2, z + 60)); if (i % 4 === 0) p.add(x, 2, z, slab(['stone_bricks', 'smooth_sandstone', 'deepslate_bricks'][v])); }
	{ let a = 3; for (let y = 1; y < 24; y++) { a += speck(y, 3, 5 + v) < .5 ? 1 : -1; a = Math.max(1, Math.min(5, a)); p.box(a, y, 5, a + (y % 3 ? 0 : 1), y, 9, 0); } }
	// l'échafaudage
	const coin = [[-13, -13], [13, -13], [-13, 13], [13, 13]], milieu = [[0, -13], [0, 13], [-13, 0], [13, 0]];
	for (const y of [8, 16]) p.box(-14, y, -14, 14, y, 14, (x, b, z) => Math.max(Math.abs(x), Math.abs(z)) > 8 ? (mod(x * 2 + z, 7) ? slab(NOIR, 1) : slab('spruce_planks', 1)) : -1);
	p.box(-14, 24, -14, 14, 24, 14, (x, b, z) => p.get(x, 24, z) ? -1 : mod(x + z * 2, 6) ? B(NOIR) : B('spruce_planks'));
	for (const y of [8, 16, 24]) { p.shell(-14, y + 1, -14, 14, y + 1, 14, fence(NOIR)); p.shell(-14, y, -14, 14, y, 14, B('stripped_dark_oak_wood')); }
	for (const [x, z] of [...coin, ...milieu]) { p.box(x, 0, z, x, 27, z, B(TRONC)); p.set(x, 28, z, fence(NOIR)); }
	for (let k = 0; k < 4; k++) { const q = p.at(0, 0, 0, k); for (const y of [0, 8, 16]) if (k || y) { const s = (y >> 3) + k & 1 ? 1 : -1; q.line(s * 12, y + 1, 13, s, y + 7, 13, 0, B('spruce_wood')); } for (const y of [8, 16, 24]) for (const x of [-12, -1, 1, 12]) q.set(x, y - 1, 13, stair(NOIR, x === -12 || x === 1 ? 3 : 1, 1)); }
	volee(p, 0, 10); volee(p.at(0, 0, 0, 1), 8, 10); volee(p.at(0, 0, 0, 2), 16, 10);
	// en haut : un toit bas sur quatre poteaux, le coffre dessous, la cage dessus
	for (const [x, z] of [[-6, -6], [6, -6], [-6, 6], [6, 6]]) { p.box(x, 25, z, x, 30, z, B(TRONC)); for (const [a, b, d] of [[1, 0, 3], [-1, 0, 1], [0, 1, 0], [0, -1, 2]]) if (Math.abs(x + a) < 7 && Math.abs(z + b) < 7) p.set(x + a, 30, z + b, stair(NOIR, d, 1)); }
	p.box(-5, 25, -5, 5, 30, 5, 0); p.hip(-6, 6, 31, -6, 6, (x, k) => k % 3 === 2 ? 'polished_blackstone' : NOIR); p.box(-9, 35, -9, 9, 46, 9, 0); p.box(-4, 34, -4, 4, 34, 4, B(NOIR)); p.shell(-4, 34, -4, 4, 34, 4, B('stripped_dark_oak_wood')); cageVolee(p, 35);
	for (const [x, z] of [[-4, -4], [4, -4], [-4, 4], [4, 4]]) p.line(x, 34, z, Math.sign(x) * 2, 41, Math.sign(z) * 2, 0, fence(NOIR));
	p.set(0, 25, -4, MC('chest[facing=south]')); p.set(-1, 25, -4, MC('barrel[facing=up]')); p.set(2, 25, -4, B(NOIR)); p.set(2, 26, -4, slab(NOIR)); p.set(1, 25, -5, MC('barrel[facing=up]'));
	for (const k of [0, 1, 2, 3]) { const q = p.at(0, 0, 0, k); for (const [x, y, h] of [[-7, 23, 10 + (k + v) % 3 * 2], [7, 23, 8 + (k * 2 + v) % 3 * 3]]) banner(q, x, y, 15, 0, h, k & 1 ? 'red_wool' : 'black_wool', k & 1 ? 'black_wool' : 'red_wool'); }
	palissade(p, 29, 5 + v); const camps = [[[-20, -8, 1], [19, 9, 3], [-14, 21, 2]], [[21, -6, 3], [-20, 6, 1], [3, -22, 0]], [[-21, 3, 1], [14, -19, 0], [18, 14, 3]]][v]; camps.forEach(([x, z, r], i) => tente(p.at(x, 0, z, (r + 2) & 3), i + v));
	butin(p.at(17, 0, 0), v); butin(p.at(-17, 0, -16, 1), v + 3); butin(p.at(9, 0, 21, 2), v + 5); butin(p.at(-11, 8, -11), v + 7); butin(p.at(10, 16, 11), v + 8);
	place('entree', p, 0, 1, 32, 180); place('coffre', p, 0, 25, -4); place('sommet', p, 0, 25, -2, 180); place('cage', p, 0, 38, 0);
	[['ramasseur_0', 3, 1, 24], ['ramasseur_1', 12, 9, 4], ['ramasseur_2', 4, 25, 2], ['recitant_0', -4, 1, 20], ['recitant_1', -9, 17, -12], ['porte_cage_0', -3, 1, 16]].forEach(([n, x, y, z]) => place(n, p, x, y, z, 0)); return w;
}
/** Le quartier général : la cathédrale d'Ondelune, un clocher cassé, et l'échafaudage partout. La porte est au nord, vers la ville. */
function siege() {
	const w = new World(N, YMAX, N), p = w.at(c, G, c), m = w.at(c, G + 1, c - 22), k = KIT.ondelune, tache = mix([[B('dark_prismarine'), 2], [B('tuff_bricks'), 3], [B('prismarine_bricks'), 1]], 3); terre(w, SIEGE, 40);
	MONUMENT.ondelune(m);
	// la vie d'avant, éteinte
	for (let i = 0; i < w.a.length; i++) { const s = STATES[w.a[i]]; if (s && /lantern|torch|froglight|candle/.test(s.name)) w.a[i] = 0; }
	m.box(-16, -1, 1, 16, -1, 46, (x, y, z) => mod(x, 6) === 0 || mod(z, 7) === 5 ? B('polished_tuff') : tache(x + 40, y, z + 40)); m.box(-9, -1, -10, 9, -1, 0, tache); m.box(-3, 0, -2, 3, 1, 1, 0);
	for (const s of [-1, 1]) for (let z = 10; z < 45; z += 7) for (let u = -2; u <= 2; u++) for (let y = 0; y < 8 - Math.max(0, Math.abs(u) - 0) ; y++) for (const x of [9, 10]) m.set(s * x, y, z + u, 0);
	for (const s of [-1, 1]) for (let z = 13; z < 45; z += 7) m.box(s * 8, 0, z + .5, s * 8, 24, z + .5, B('polished_tuff'));
	// ce qui est tombé : le clocher de l'ouest, le toit au-dessus du chœur, des vitraux
	for (let y = 20; y < 110; y++) for (let x = -20; x <= -6; x++) for (let z = -6; z <= 11; z++) if (y > 27 + (x + 12) * .9 + noise(x + 40, y, z + 40, 4, 3) * 9 && (x < -10 || y > 34 + x * -.2)) m.set(x, y, z, 0);
	for (let y = 16; y < 56; y++) for (let x = -9; x <= 12; x++) for (let z = 24; z <= 38; z++) if (y > 29 && Math.hypot(x - 3, (z - 31) * 1.2) < 6 + noise(x + 40, y, z + 40, 3, 5) * 4) m.set(x, y, z, 0);
	for (let y = 0; y < 40; y++) for (let x = -19; x <= 19; x++) for (let z = -1; z <= 48; z++) { const s = STATES[m.get(x, y, z)]; if (s && /glass/.test(s.name) && noise(x + 40, y, z + 40, 3, 7) > .5) m.set(x, y, z, 0); }
	for (let i = 0; i < 70; i++) { const x = Math.round(-20 + speck(i, 1, 1) * 9 - 4), z = Math.round(-9 + speck(i, 2, 1) * 9); if (x > -19 && z > -4) continue; m.add(x, 0, z, tache(x + 40, 0, z + 40)); if (i % 3 === 0) m.add(x, 1, z, slab('dark_prismarine')); }
	for (let i = 0; i < 22; i++) { const x = Math.round(4 + speck(i, 4, 1) * 4), z = Math.round(26 + speck(i, 5, 1) * 9); m.add(x, 0, z, i & 1 ? B('oxidized_cut_copper') : slab('oxidized_cut_copper')); }
	// l'échafaudage : autour du clocher cassé, avec la grande cage ; puis contre tout le flanc est
	const t = m.at(-12, 0, 3); for (const [x, z] of [[-9, -9], [9, -9], [-9, 9], [9, 9], [0, -9], [-9, 0]]) for (let y = 0; y <= 44; y++) t.add(x, y, z, B(TRONC));
	for (const y of [12, 23, 34]) { t.box(-10, y, -10, 10, y, 10, (x, b, z) => t.get(x, b, z) || Math.max(Math.abs(x), Math.abs(z)) < 7 && y < 30 || x > 6 && z > 2 && y < 30 ? -1 : mod(x + z * 2, 6) ? slab(NOIR, 1) : slab('spruce_planks', 1)); for (let u = -10; u <= 10; u++) for (const [x, z] of [[u, -10], [-10, u]]) { t.set(x, y, z, B('stripped_dark_oak_wood')); t.add(x, y + 1, z, fence(NOIR)); } }
	for (const y of [1, 12, 23]) { t.line(-9, y, -9, 0, y + 10, -9, 0, B('spruce_wood')); t.line(9, y, -9, 0, y + 10, -9, 0, B('spruce_wood')); t.line(-9, y, 9, -9, y + 10, 0, 0, B('spruce_wood')); t.line(-9, y, -9, -9, y + 10, 0, 0, B('spruce_wood')); }
	t.box(-10, 44, -10, 10, 44, 10, (x, y, z) => Math.max(Math.abs(x), Math.abs(z)) === 10 ? B('stripped_dark_oak_wood') : B(mod(x + z * 2, 6) ? NOIR : 'spruce_planks')); t.shell(-10, 45, -10, 10, 45, 10, fence(NOIR)); t.hip(-7, 7, 45, -7, 7, NOIR); t.box(-7, 49, -7, 7, 60, 7, 0); t.box(-4, 48, -4, 4, 48, 4, B(NOIR)); cageVolee(t, 49);
	for (const [x, z] of [[-4, -4], [4, -4], [-4, 4], [4, 4]]) t.line(x, 48, z, Math.sign(x) * 2, 55, Math.sign(z) * 2, 0, fence(NOIR)); for (const x of [-7, 7]) banner(t, x, 43, -11, 2, 17, 'black_wool', 'red_wool'); banner(t, 0, 43, -11, 2, 12, 'red_wool', 'black_wool'); for (const z of [-6, 5]) banner(t, -11, 43, z, 1, 15, 'red_wool', 'black_wool');
	for (let z = 7; z <= 43; z += 9) { m.box(22, 0, z, 22, 28, z, B(TRONC)); m.box(26, 0, z, 26, 28, z, B(TRONC)); if (z < 43) for (const y of [1, 10, 19]) m.line(26, y, z + (y % 2 ? 0 : 9), 26, y + 8, z + (y % 2 ? 9 : 0), 0, B('spruce_wood')); if (z < 43) banner(m, 27, 17, z + 4, 3, 9, z & 1 ? 'red_wool' : 'black_wool', z & 1 ? 'black_wool' : 'red_wool'); }
	for (const y of [9, 18, 27]) { m.box(21, y, 5, 27, y, 45, (x, b, z) => m.get(x, b, z) ? -1 : mod(x + z * 2, 6) ? slab(NOIR, 1) : slab('spruce_planks', 1)); for (let z = 5; z <= 45; z++) { m.set(27, y, z, B('stripped_dark_oak_wood')); m.set(27, y + 1, z, fence(NOIR)); } }
	// dedans : la nef pour se battre, une cage pendue, la tribune du Notaire au fond
	cageVolee(m.at(0, 0, 20), 10, 14);
	m.box(-8, 9, 37, 8, 9, 46, (x, y, z) => mod(x + z * 2, 6) ? B(NOIR) : B('spruce_planks')); m.box(-8, 9, 37, 8, 9, 37, B('stripped_dark_oak_wood')); m.box(-5, 10, 37, 8, 10, 37, fence(NOIR)); for (const x of [-4, 0, 4, 8]) m.box(x, 0, 38, x, 8, 38, B(TRONC));
	for (let i = 0; i <= 9; i++) for (const x of [-7, -6]) { m.box(x, i + 1, 27 + i, x, i + 4, 27 + i, 0); m.set(x, i, 27 + i, stair('spruce_planks', 2)); if (i) m.set(x, i - 1, 27 + i, stair(NOIR, 0, 1)); }
	m.set(0, 10, 44, MC('chest[facing=north]')); for (const x of [-3, 3]) butin(m.at(x, 9, 44), x + 5); m.box(-1, 10, 40, 1, 10, 40, slab(NOIR, 1)); for (const s of [-1, 1]) for (const z of [13, 20, 27, 34]) banner(m, s * 8, 22, z + 1, s > 0 ? 1 : 3, 9, z % 2 ? 'red_wool' : 'black_wool', z % 2 ? 'black_wool' : 'red_wool');
	butin(m.at(12, -1, 12), 2); butin(m.at(-13, -1, 40), 3); butin(m.at(13, -1, 38, 1), 4); butin(m.at(-14, -1, 14, 2), 6); tente(m.at(13, -1, 28, 1), 1); tente(m.at(-13, -1, 22, 3), 2);
	// la cour : la palissade ouvre au nord, comme la façade
	palissade(p.at(0, 0, 0, 2), 50, 11); tente(p.at(22, 0, -34, 0), 1); tente(p.at(-20, 0, -38, 0), 3); tente(p.at(-34, 0, 4, 1), 2); tente(p.at(36, 0, -14, 3), 5); butin(p.at(10, 0, -40), 3); butin(p.at(-30, 0, -24), 9);
	place('entree', p, 0, 1, -51, 0); place('coffre', m, 0, 10, 44); place('sommet', m, 0, 10, 42); place('cage', t, 0, 52, 0);
	[['notaire_0', 0, 0, 33], ['ramasseur_0', -6, 0, -14], ['ramasseur_1', 7, 0, -10], ['ramasseur_2', 5, 10, 39], ['ramasseur_3', 13, 0, 20], ['recitant_0', -5, 0, 24], ['recitant_1', 5, 0, 23], ['recitant_2', -12, 0, 31], ['porte_cage_0', -3, 0, 14], ['porte_cage_1', 3, 0, 30]].forEach(([n, x, y, z]) => place(n, m, x, y, z, 180));
	// la mer d'Ondelune est passée ici aussi, il y a longtemps : du corail blanchi au pied des murs et dans la nef, une dernière cuvette à l’ouest
	const gens = Object.values(LIEUX).map(([x, , z]) => [x, z]), nef = (x, z) => Math.abs(x) < 7 && z > -24 && z < 25, flanc = (x, z) => Math.max(Math.abs(x) - 19, -24 - z, z - 27, 0), camp = (x, z) => /wool|dark_oak|barrel/.test((STATES[w.get(c + x, G + 1, c + z)] || {}).name || '');
	fondDeMer(w, SIEGE - 4, { haut: (x, z) => Math.hypot(x, z) > SIEGE - 6 ? null : 0, libre: (x, z) => nef(x, z) || gens.some(([a, b]) => Math.hypot(x - a, z - b) < 2.5) || camp(x, z),
		cuvette: (x, z) => x < -21 && x > -34 && z > -4 && z < 30 ? .42 : 0, recif: (x, z) => { const d = flanc(x, z); return d > 9 ? 0 : nef(x, z) ? .36 : .5 - d * .03; }, mur: () => .8, sel: 6, sobre: true }); return w;
}
