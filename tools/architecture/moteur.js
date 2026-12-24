'use strict';
// Petit moteur de blocs pour les images de référence d'architecture d'Arcanum.
// Aucune texture de Minecraft : tout est dessiné ici, 16 x 16, à partir d'une couleur et d'un motif.

// ---------------------------------------------------------------- hasard fixe
function hash(x, y, z) {
	let h = Math.imul(x, 73428767) ^ Math.imul(y, 912931) ^ Math.imul(z, 42317861);
	h = Math.imul(h ^ (h >>> 13), 1274126177);
	h = Math.imul(h ^ (h >>> 15), 668265263);
	return (h ^ (h >>> 16)) & 0x7fffffff;
}
const speck = (x, y, z) => hash(x | 0, y | 0, z | 0) / 0x7fffffff;
const soft = t => t * t * (3 - 2 * t);
function noise(x, y, z, s, seed = 0) {
	x /= s; y /= s; z /= s;
	const i = Math.floor(x), j = Math.floor(y), k = Math.floor(z);
	const f = soft(x - i), g = soft(y - j), h = soft(z - k);
	let v = 0;
	for (let a = 0; a < 2; a++) for (let b = 0; b < 2; b++) for (let c = 0; c < 2; c++)
		v += speck(i + a + seed * 17, j + b, k + c) * (a ? f : 1 - f) * (b ? g : 1 - g) * (c ? h : 1 - h);
	return v;
}

// ---------------------------------------------------------------- blocs : couleur, motif, lumière
const BLOCKS = {
	stone: ['#7f7f80', 'stone'], cobblestone: ['#7b7b7a', 'cobble'], mossy_cobblestone: ['#6d7a5c', 'cobble'],
	stone_bricks: ['#7c7b7c', 'brick'], mossy_stone_bricks: ['#6f7a62', 'brick'], cracked_stone_bricks: ['#747374', 'crack'],
	andesite: ['#888a8a', 'stone'], polished_andesite: ['#868b8a', 'smooth'], diorite: ['#c2c2c4', 'stone'],
	tuff: ['#6c6d66', 'stone'], tuff_bricks: ['#63675f', 'brick'], polished_tuff: ['#616b64', 'smooth'],
	calcite: ['#dfe0dc', 'stone'], smooth_quartz: ['#ebe6df', 'plain'], quartz_pillar: ['#e9e4dc', 'pillar'], quartz_bricks: ['#e9e4db', 'brick'],
	white_concrete: ['#e4e8ea', 'plain'], gravel: ['#83807d', 'stone'],
	deepslate: ['#505054', 'stone'], deepslate_bricks: ['#48484b', 'brick'], deepslate_tiles: ['#37373a', 'tile'], polished_deepslate: ['#49494c', 'smooth'],
	blackstone: ['#2f2931', 'stone'], polished_blackstone: ['#37323b', 'smooth'], polished_blackstone_bricks: ['#332d37', 'brick'],
	basalt: ['#505157', 'pillar'], polished_basalt: ['#63646a', 'pillar'], magma: ['#c4581d', 'magma', 9], lava: ['#ff8a1c', 'lava', 15],
	sandstone: ['#ddd0a2', 'layer'], smooth_sandstone: ['#e2d6ab', 'plain'], cut_sandstone: ['#dccf9f', 'smooth'], chiseled_sandstone: ['#d6c795', 'rune'],
	sand: ['#dfd3a5', 'sand'], red_sandstone: ['#b9632a', 'layer'], terracotta: ['#985f45', 'plain'], orange_terracotta: ['#a65a2c', 'plain'],
	white_terracotta: ['#d3b4a2', 'plain'], brown_terracotta: ['#5c3f30', 'plain'], red_terracotta: ['#97412f', 'plain'], light_blue_terracotta: ['#77738f', 'plain'],
	bricks: ['#9a5c4b', 'brick'], mud_bricks: ['#8a6950', 'brick'], packed_mud: ['#8f6c50', 'stone'],
	oak_planks: ['#a98a54', 'plank'], spruce_planks: ['#775635', 'plank'], dark_oak_planks: ['#48301a', 'plank'], birch_planks: ['#c8b77c', 'plank'], mangrove_planks: ['#7b3a33', 'plank'],
	oak_wood: ['#75603b', 'log'], spruce_wood: ['#4a3420', 'log'], dark_oak_wood: ['#413420', 'log'], stripped_spruce_wood: ['#7c5d38', 'log'], stripped_dark_oak_wood: ['#654b30', 'log'],
	stripped_birch_wood: ['#cbb87c', 'log'], stripped_oak_wood: ['#b8965a', 'log'],
	bookshelf: ['#7a5634', 'shelf'], hay_block: ['#bd9a22', 'log'],
	oxidized_cut_copper: ['#4f9c80', 'tile'], weathered_cut_copper: ['#6a9468', 'tile'], cut_copper: ['#bd6a50', 'tile'], exposed_cut_copper: ['#9c7a64', 'tile'], copper_block: ['#c56f53', 'smooth'],
	iron_block: ['#d6d6d6', 'smooth'], raw_iron_block: ['#a98a6d', 'stone'], gold_block: ['#f2c93e', 'smooth'], raw_gold_block: ['#dba832', 'stone'],
	prismarine: ['#63a094', 'stone'], prismarine_bricks: ['#63ab9e', 'brick'], dark_prismarine: ['#345c4d', 'tile'], sea_lantern: ['#bfe6dd', 'glow', 15],
	ochre_froglight: ['#fbe3a0', 'glow', 15], verdant_froglight: ['#d6f2cc', 'glow', 15], pearlescent_froglight: ['#f2e2ef', 'glow', 15], shroomlight: ['#f7a14e', 'glow', 15],
	amethyst_block: ['#9067d0', 'crystal', 6], emerald_block: ['#3fcf6c', 'crystal', 4], obsidian: ['#17111f', 'stone'], crying_obsidian: ['#35126b', 'crystal', 10], bone_block: ['#dcd7bf', 'pillar'],
	packed_ice: ['#8fb4f2', 'ice'], blue_ice: ['#74a6f7', 'ice'], snow_block: ['#f4f8f8', 'plain'],
	grass_block: ['#64843f', 'grass'], moss_block: ['#5a6f2e', 'sand'], dirt: ['#86613f', 'sand'], coarse_dirt: ['#775539', 'sand'], podzol: ['#6a4a22', 'sand'], dirt_path: ['#947b43', 'sand'], farmland: ['#5a3c22', 'plank'],
	oak_leaves: ['#4f7a2c', 'leaf'], spruce_leaves: ['#3d5f3c', 'leaf'], azalea_leaves: ['#5b7a30', 'leaf'], flowering_azalea_leaves: ['#7b7a4a', 'flower'], dark_oak_leaves: ['#3f6724', 'leaf'], cherry_leaves: ['#e7a9c5', 'leaf'],
	red_wool: ['#a32a25', 'wool'], yellow_wool: ['#f3c02c', 'wool'], white_wool: ['#eceff0', 'wool'], blue_wool: ['#363a9e', 'wool'], light_blue_wool: ['#3cb0da', 'wool'], orange_wool: ['#f0761b', 'wool'], brown_wool: ['#73492b', 'wool'], gray_wool: ['#40474b', 'wool'], green_wool: ['#566f1d', 'wool'],
	glass: ['#cfe6ee', 'glass'], blue_glass: ['#3c5fd0', 'stain', 4], cyan_glass: ['#3fb0b8', 'stain', 4], yellow_glass: ['#f0d23c', 'stain', 6], lit_glass: ['#ffce74', 'stain', 11],
	iron_bars: ['#8b8d8b', 'smooth'], iron_chain: ['#474d5c', 'smooth'], black_concrete: ['#0c0d11', 'plain'],
	lantern: ['#ffbf5a', 'glow', 15], soul_lantern: ['#7fe9ee', 'glow', 12], candle: ['#ffdf9a', 'glow', 12], fire: ['#ff9a2a', 'lava', 15],
	water: ['#2d5f9e', 'water'], poppy: ['#c5312a', 'leaf'], dandelion: ['#f2cf36', 'leaf'], cornflower: ['#5f86e8', 'leaf'], short_grass: ['#6d9a42', 'leaf'], wheat: ['#cdb04c', 'leaf'],
	skin: ['#c79873', 'plain'], cloth: ['#6b3fa0', 'wool'], cloth2: ['#33291f', 'wool'],
};
const NAMES = Object.keys(BLOCKS), LAYER = {}; NAMES.forEach((n, i) => LAYER[n] = i);
const EMIT = NAMES.map(n => BLOCKS[n][2] || 0);

function hex(c) { return [1, 3, 5].map(i => parseInt(c.substr(i, 2), 16)); }
function texture(name) {
	const [c, kind] = BLOCKS[name], base = hex(c), out = new Uint8Array(16 * 16 * 4), id = LAYER[name] + 1;
	const r = (x, y) => speck(x + id * 31, y, id), big = (x, y) => { // bruit doux qui se répète
		const i = x >> 2, j = y >> 2, f = soft((x & 3) / 4), g = soft((y & 3) / 4), q = (a, b) => speck((a & 3) + id * 7, b & 3, id + 9);
		return (q(i, j) * (1 - f) + q(i + 1, j) * f) * (1 - g) + (q(i, j + 1) * (1 - f) + q(i + 1, j + 1) * f) * g; };
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let k = 1 + (r(x, y) - .5) * .1, tint = null;
		const row = y >> 2, bx = (x + (row & 1 ? 4 : 0)) & 15;
		switch (kind) {
			case 'stone': k = .86 + big(x, y) * .26 + (r(x, y) - .5) * .12; break;
			case 'sand': k = .88 + big(x, y) * .12 + (r(x, y) - .5) * .2; break;
			case 'grass': k = .82 + big(x, y) * .2 + (r(x, y) - .5) * .28; break;
			case 'cobble': { const a = big(x, y), e = Math.abs(a - .5); k = e < .05 ? .62 : .84 + a * .32 + (r(x, y) - .5) * .1; break; }
			case 'brick': case 'crack': {
				const R = y >> 3, X = (x + (R ? 8 : 0)) & 15, edge = (y & 7) === 7 || X === 15;
				k = edge ? .7 : .96 + (r(R * 5 + (X >> 4), 77) - .5) * .1 + (r(x, y) - .5) * .1 + ((y & 7) === 0 ? .1 : 0);
				if (kind === 'crack' && Math.abs(big(x, y) - .5) < .04) k = .55; break; }
			case 'tile': { const X = x & 7, Y = y & 7; k = X === 7 || Y === 7 ? .72 : 1 + (Y === 0 || X === 0 ? .09 : 0) + (r(x >> 3, y >> 3) - .5) * .1 + (r(x, y) - .5) * .07; break; }
			case 'smooth': k = x === 0 || y === 0 ? 1.12 : x === 15 || y === 15 ? .76 : 1 + (big(x, y) - .5) * .1 + (r(x, y) - .5) * .05; break;
			case 'plain': k = 1 + (big(x, y) - .5) * .06 + (r(x, y) - .5) * .035; break;
			case 'layer': k = (y === 0 ? 1.08 : y > 12 ? .9 : 1) + (r(x >> 2, y) - .5) * .1; break;
			case 'rune': k = x === 0 || y === 0 || x === 15 || y === 15 ? .8 : (Math.hypot(x - 7.5, y - 7.5) | 0) === 4 || (Math.abs(x - 7.5) < 1 && y > 5 && y < 10) ? .68 : 1.02; break;
			case 'plank': k = (y & 3) === 3 ? .72 : 1 + (r(x >> 3, row) - .5) * .16 + (r(x >> 1, y) - .5) * .12 + (bx === 0 ? -.2 : 0); break;
			case 'log': k = .9 + (r(x, 3) - .5) * .34 + (r(x, y >> 2) - .5) * .16; break;
			case 'pillar': k = x === 0 || x === 15 ? .8 : x === 4 || x === 11 ? .88 : 1.03 + (r(x, y >> 2) - .5) * .07; break;
			case 'shelf': {
				const Y = y & 7; if (Y === 7 || x === 0 || x === 15) { k = .95; break; }
				const b = x >> 1, t = speck(b, y >> 3, 5), cols = [[150, 48, 40], [58, 90, 60], [60, 72, 130], [168, 128, 60], [96, 62, 100], [190, 176, 140]];
				tint = Y < 1 + (t * 2 | 0) ? [36, 24, 16] : cols[hash(b, y >> 3, 9) % 6]; k = x & 1 ? .82 : 1.05; break; }
			case 'leaf': k = .62 + r(x, y) * .62; break;
			case 'flower': k = .62 + r(x, y) * .6; if (r(x >> 1, (y >> 1) + 40) > .72) tint = [232, 142, 200]; break;
			case 'wool': k = .95 + ((x + y) & 1) * .05 + (big(x, y) - .5) * .08; break;
			case 'ice': k = .96 + big(x, y) * .14 + ((x + y * 2) % 23 === 0 ? .14 : 0); break;
			case 'crystal': k = .78 + (((x * 3 + y * 5) >> 3) & 3) * .13 + (r(x >> 1, y >> 1) - .5) * .16; break;
			case 'glow': k = .92 + big(x, y) * .16 - (x === 0 || y === 0 || x === 15 || y === 15 ? .12 : 0); break;
			case 'magma': if (Math.abs(big(x, y) - .5) > .11) tint = [66, 30, 24]; else k = 1.35; break;
			case 'lava': { const a = big(x, y); tint = [255, 120 + a * 110, 20 + a * 60]; break; }
			case 'stain': k = x === 0 || y === 0 || x === 15 || y === 15 || x === 8 ? .5 : 1 + (big(x, y) - .5) * .3; break;
			case 'glass': k = x === 0 || y === 0 || x === 15 || y === 15 ? .7 : .42 + ((x - y + 16) % 13 < 2 ? .25 : 0); break;
			case 'water': k = .92 + big(x, y) * .16; break;
		}
		const s = tint || base, o = (y * 16 + x) * 4;
		for (let i = 0; i < 3; i++) out[o + i] = Math.max(0, Math.min(255, s[i] * k));
		out[o + 3] = 255;
	}
	return out;
}

// ---------------------------------------------------------------- états : un bloc, une forme, un sens (0 nord, 1 est, 2 sud, 3 ouest)
const STATES = [null], KEY = new Map();
function B(name, shape = 'cube', d = 0, h = 0) {
	if (!(name in LAYER)) throw new Error('bloc inconnu : ' + name);
	const key = name + '|' + shape + '|' + d + '|' + h;
	let id = KEY.get(key);
	if (id === undefined) { id = STATES.length; STATES.push({ name, shape, d, h, layer: LAYER[name], solid: shape === 'cube' && !['glass', 'water'].includes(name), emit: EMIT[LAYER[name]] }); KEY.set(key, id); }
	return id;
}
const stair = (n, d, top = 0) => B(n, 'stair', d, top), slab = (n, top = 0) => B(n, 'slab', 0, top), fence = n => B(n, 'fence'), wall = n => B(n, 'wall');
const DX = [0, 1, 0, -1], DZ = [-1, 0, 1, 0];

class World {
	constructor(X, Y, Z) { this.X = X; this.Y = Y; this.Z = Z; this.a = new Uint16Array(X * Y * Z); }
	i(x, y, z) { return (y * this.Z + z) * this.X + x; }
	in(x, y, z) { return x >= 0 && y >= 0 && z >= 0 && x < this.X && y < this.Y && z < this.Z; }
	get(x, y, z) { return this.in(x, y, z) ? this.a[this.i(x, y, z)] : 0; }
	set(x, y, z, b) { x = Math.round(x); y = Math.round(y); z = Math.round(z); if (b >= 0 && this.in(x, y, z)) this.a[this.i(x, y, z)] = b; }
	at(ox, oy, oz, rot = 0) { return new Pen(this, ox, oy, oz, rot); }
}

// Un crayon : repère local (x à droite, z vers le fond, la façade regarde le nord, z = 0), tourné de rot quarts de tour.
class Pen {
	constructor(w, ox, oy, oz, rot) { this.w = w; this.ox = ox; this.oy = oy; this.oz = oz; this.rot = rot & 3; }
	pos(x, z) { switch (this.rot) { case 0: return [this.ox + x, this.oz + z]; case 1: return [this.ox - z, this.oz + x]; case 2: return [this.ox - x, this.oz - z]; default: return [this.ox + z, this.oz - x]; } }
	turn(b) { if (!b || !this.rot) return b; const s = STATES[b]; return ['stair', 'flag', 'plate'].includes(s.shape) ? B(s.name, s.shape, (s.d + this.rot) & 3, s.h) : b; }
	at(x, y, z, rot = 0) { const [a, b] = this.pos(x, z); return new Pen(this.w, a, this.oy + y, b, this.rot + rot); }
	set(x, y, z, b) { while (typeof b === 'function') b = b(Math.round(x), Math.round(y), Math.round(z)); if (b === undefined || b < 0) return; const [a, c] = this.pos(Math.round(x), Math.round(z)); this.w.set(a, this.oy + y, c, this.turn(b)); }
	get(x, y, z) { const [a, c] = this.pos(x, z); return this.w.get(a, this.oy + y, c); }
	add(x, y, z, b) { if (!this.get(Math.round(x), Math.round(y), Math.round(z))) this.set(x, y, z, b); }
	box(x0, y0, z0, x1, y1, z1, b) { for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (let z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) for (let x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) this.set(x, y, z, b); }
	shell(x0, y0, z0, x1, y1, z1, b) { this.box(x0, y0, z0, x1, y1, z1, (x, y, z) => x === x0 || x === x1 || z === z0 || z === z1 ? (typeof b === 'function' ? b(x, y, z) : b) : -1); }
	tube(cx, cz, rin, r, y0, y1, b) { const R = Math.ceil(r); for (let x = Math.floor(cx - R); x <= cx + R; x++) for (let z = Math.floor(cz - R); z <= cz + R; z++) { const d = Math.hypot(x - cx, z - cz); if (d <= r && d > rin) for (let y = y0; y <= y1; y++) this.set(x, y, z, b); } }
	disc(cx, cz, r, y0, y1, b) { this.tube(cx, cz, -1, r, y0, y1, b); }
	cone(cx, cz, r, y0, h, b, p = 1.12) { for (let k = 0; k <= h; k++) this.disc(cx, cz, Math.max(.4, r * Math.pow(1 - k / (h + .5), p)), y0 + k, y0 + k, b); }
	dome(cx, cz, r, y0, b, sq = 1, thick = 1.6) { for (let k = 0; k <= r * sq + .5; k++) { const q = Math.sqrt(Math.max(0, 1 - (k / (r * sq + .5)) ** 2)) * r, n = Math.sqrt(Math.max(0, 1 - ((k + 1) / (r * sq + .5)) ** 2)) * r; this.tube(cx, cz, Math.min(q - thick, n - .8), Math.max(q, .6), y0 + k, y0 + k, b); } }
	ball(cx, cy, cz, r, b) { for (let x = Math.floor(cx - r); x <= cx + r; x++) for (let y = Math.floor(cy - r); y <= cy + r; y++) for (let z = Math.floor(cz - r); z <= cz + r; z++) if (Math.hypot(x - cx, y - cy, z - cz) <= r) this.set(x, y, z, b); }
	line(x0, y0, z0, x1, y1, z1, r, b) { const n = Math.max(1, Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), Math.abs(z1 - z0)) * 1.5)); for (let i = 0; i <= n; i++) { const k = i / n, x = x0 + (x1 - x0) * k, y = y0 + (y1 - y0) * k, z = z0 + (z1 - z0) * k; r > 0 ? this.ball(x, y, z, r, b) : this.set(x, y, z, b); } }
	// Toit à deux pans, faîtage selon z ; dépasse de « over » devant et derrière.
	gable(x0, x1, y, z0, z1, mat, o = {}) {
		const over = o.over ?? 1, steep = o.steep ?? 1, trim = o.trim, mid = (x0 + x1) / 2; let k = 0;
		for (let x = x0 - 1; x <= mid; x++, k++) { const q = x0 + x1 - x;
			for (let z = z0 - over; z <= z1 + over; z++) { const m = trim && (z === z0 - over || z === z1 + over) ? trim : typeof mat === 'function' ? mat(x, k, z) : mat, Y = y + k * steep;
				for (let s = 0; s < steep; s++) { const last = s === steep - 1; this.set(x, Y + s, z, last && q - x > 0 ? stair(m, 1) : B(m)); this.set(q, Y + s, z, last && q - x > 0 ? stair(m, 3) : B(m)); }
				if (k > 0) { this.set(x, Y - 1, z, B(m)); this.set(q, Y - 1, z, B(m)); }
				if (q - x <= 1) { this.set(x, Y + steep - 1, z, B(m)); this.set(q, Y + steep - 1, z, B(m)); this.set(x, Y + steep, z, slab(trim || m)); this.set(q, Y + steep, z, slab(trim || m)); }
			}
			if (o.fill) for (const z of [z0, z1]) for (let a = x + 1; a < q; a++) for (let s = 0; s < steep; s++) this.set(a, y + k * steep + s, z, o.fill);
		}
		return y + k * steep;
	}
	// Toit en pavillon (quatre pans).
	hip(x0, x1, y, z0, z1, mat, o = {}) {
		const steep = o.steep ?? 1; let k = 0;
		for (; x0 - 1 + k <= x1 + 1 - k && z0 - 1 + k <= z1 + 1 - k; k++) for (let s = 0; s < steep; s++) {
			const a = x0 - 1 + k, b = x1 + 1 - k, c = z0 - 1 + k, d = z1 + 1 - k, m = typeof mat === 'function' ? mat(a, k, c) : mat, top = s === steep - 1 && b > a && d > c;
			for (let x = a; x <= b; x++) { this.set(x, y + k * steep + s, c, top ? stair(m, 2) : B(m)); this.set(x, y + k * steep + s, d, top ? stair(m, 0) : B(m)); }
			for (let z = c + 1; z < d; z++) { this.set(a, y + k * steep + s, z, top ? stair(m, 1) : B(m)); this.set(b, y + k * steep + s, z, top ? stair(m, 3) : B(m)); }
			if (top) { this.set(a, y + k * steep + s, c, stair(m, 2)); this.set(b, y + k * steep + s, c, stair(m, 2)); }
		}
		return y + k * steep;
	}
	// Arche pleine percée dans l'épaisseur z0..z1 : largeur 2 r + 1, pied y, naissance h.
	arch(cx, y, z0, z1, r, h, rim, pointed = 0) { for (let x = -r - 1; x <= r + 1; x++) for (let k = 0; k <= h + r * 1.6 + 2; k++) {
		const up = Math.max(0, k - h), f = pointed ? Math.hypot(Math.abs(x) + r * .7, up * .92) / (r * 1.7 + .35) : Math.hypot(x, up) / (r + .35), g = pointed ? Math.hypot(Math.abs(x) + r * .7, up * .92) / (r * 1.7 + 1.35) : Math.hypot(x, up) / (r + 1.4);
		for (let z = z0; z <= z1; z++) if (f <= 1 && Math.abs(x) <= r) this.set(cx + x, y + k, z, 0); else if (rim && g <= 1) this.set(cx + x, y + k, z, rim); } }
}

// ---------------------------------------------------------------- peintures
// Mélange par taches : les blocs voisins se ressemblent, sans bruit blanc.
const mix = (list, scale = 3, seed = 1) => { const t = list.reduce((a, e) => a + e[1], 0); return (x, y, z) => { let v = (noise(x, y, z, scale, seed) * .72 + speck(x + seed, y, z) * .28); v = Math.max(0, Math.min(.999, (v - .22) / .56)) * t; for (const [b, k] of list) { if (v < k) return b; v -= k; } return list[0][0]; }; };
// Dégradé vertical : du bas (premier) vers le haut (dernier), avec une frontière tramée.
const grad = (y0, y1, list, seed = 3) => (x, y, z) => { const v = (y - y0) / (y1 - y0) * list.length + (noise(x, y, z, 2.5, seed) - .5) * 1.5 + (speck(x, y, z) - .5) * .5, m = list[Math.max(0, Math.min(list.length - 1, Math.floor(v)))]; return typeof m === 'function' ? m(x, y, z) : m; };

// ---------------------------------------------------------------- formes en seizièmes de bloc
function boxes(w, x, y, z, s) {
	const F = [0, 0, 0, 16, 16, 16];
	switch (s.shape) {
		case 'slab': return [s.h ? [0, 8, 0, 16, 16, 16] : [0, 0, 0, 16, 8, 16]];
		case 'stair': {
			const lo = s.h ? [0, 8, 0, 16, 16, 16] : [0, 0, 0, 16, 8, 16], a = s.h ? 0 : 8, b = a + 8, out = [lo];
			const st = k => { const n = STATES[w.get(x + DX[k], y, z + DZ[k])]; return n && n.shape === 'stair' && n.h === s.h ? n.d : -1; };
			const d = s.d, f = st(d), g = st((d + 2) & 3), quad = [[8, 0], [8, 8], [0, 8], [0, 0]]; // nord-est, sud-est, sud-ouest, nord-ouest
			const q = i => { const [u, v] = quad[i & 3]; return [u, a, v, u + 8, b, v + 8]; };
			const right = d, left = d + 3; // quarts du côté haut : à droite et à gauche du sens
			if (f >= 0 && ((f - d) & 1)) { out.push(q(f === ((d + 1) & 3) ? right : left)); return out; }
			out.push(q(right), q(left));
			if (g >= 0 && ((g - d) & 1)) out.push(q(g === ((d + 1) & 3) ? d + 1 : d + 2));
			return out; }
		case 'fence': case 'wall': case 'pane': {
			const t = s.shape === 'wall' ? 4 : s.shape === 'pane' ? 1 : 2, out = [], p = s.shape === 'pane' ? 1 : t;
			out.push([8 - p, 0, 8 - p, 8 + p, 16, 8 + p]);
			const top = s.shape === 'wall' ? 14 : 15, link = k => { const n = STATES[w.get(x + DX[k], y, z + DZ[k])]; return n && (n.solid || n.shape === s.shape || n.shape === 'stair' && s.shape !== 'fence'); };
			const a = s.shape === 'wall' ? 3 : 1;
			for (let k = 0; k < 4; k++) if (link(k)) { const bars = s.shape === 'fence' ? [[6, 9], [12, 15]] : [[0, s.shape === 'pane' ? 16 : top]];
				for (const [lo, hi] of bars) out.push(k === 0 ? [8 - a, lo, 0, 8 + a, hi, 8 - p] : k === 2 ? [8 - a, lo, 8 + p, 8 + a, hi, 16] : k === 1 ? [8 + p, lo, 8 - a, 16, hi, 8 + a] : [0, lo, 8 - a, 8 - p, hi, 8 + a]); }
			return out; }
		case 'lamp': return [[5, 0, 5, 11, 8, 11], [6, 8, 6, 10, 10, 10]];
		case 'hang': return [[5, 1, 5, 11, 9, 11], [7, 9, 7, 9, 16, 9]];
		case 'chain': return [[7, 0, 7, 9, 16, 9]];
		case 'candle': return [[6, 0, 6, 10, 7, 10], [2, 0, 9, 5, 5, 12], [10, 0, 3, 13, 4, 6]];
		case 'carpet': return [[0, 0, 0, 16, 1, 16]];
		case 'plate': return [s.d === 0 ? [0, 0, 0, 16, 16, 3] : s.d === 1 ? [13, 0, 0, 16, 16, 16] : s.d === 2 ? [0, 0, 13, 16, 16, 16] : [0, 0, 0, 3, 16, 16]]; // trappe ouverte, collée au côté d
		case 'flag': return [s.d === 0 ? [1, 0, 0, 15, 16, 1] : s.d === 1 ? [15, 0, 1, 16, 16, 15] : s.d === 2 ? [1, 0, 15, 15, 16, 16] : [0, 0, 1, 1, 16, 15]];
		case 'plant': return [[7, 0, 3, 9, 10, 5], [3, 0, 8, 5, 13, 10], [10, 0, 9, 12, 8, 11], [6, 0, 11, 8, 11, 13]];
		case 'flower': return [[7, 0, 7, 9, 7, 9], [5, 7, 5, 11, 12, 11]];
		case 'legs': return [[4, 0, 6, 7.6, 12, 10], [8.4, 0, 6, 12, 12, 10], [4, 12, 6, 12, 16, 10]];
		case 'bust': return [[4, 0, 6, 12, 8, 10], [0, -3, 6, 4, 8, 10], [12, -3, 6, 16, 8, 10], [4, 8, 4, 12, 16, 12, LAYER.skin]];
		case 'water': return [[0, 0, 0, 16, 14, 16]];
	}
	return [F];
}

// ---------------------------------------------------------------- maillage, avec ombre de coin et lumière qui se répand comme en jeu
function light(w) {
	const { X, Y, Z, a } = w, n = X * Y * Z, sky = new Uint8Array(n), blk = new Uint8Array(n), L = X * Z, solid = STATES.map(s => s ? s.solid : false);
	for (let z = 0; z < Z; z++) for (let x = 0; x < X; x++) for (let i = (Y - 1) * L + z * X + x; i >= 0; i -= L) { if (solid[a[i]]) break; sky[i] = 15; }
	const spread = (m, q) => { for (let h = 0; h < q.length; h++) { const i = q[h], v = m[i] - 1; if (v <= 0) continue; const x = i % X, r = (i / X | 0) % Z, y = i / L | 0;
		const go = j => { if (!solid[a[j]] && m[j] < v) { m[j] = v; q.push(j); } };
		if (x > 0) go(i - 1); if (x < X - 1) go(i + 1); if (r > 0) go(i - X); if (r < Z - 1) go(i + X); if (y > 0) go(i - L); if (y < Y - 1) go(i + L); } };
	let q = []; for (let i = 0; i < n; i++) { const e = a[i] ? STATES[a[i]].emit : 0; if (e) { blk[i] = e; q.push(i); } } spread(blk, q);
	q = []; for (let i = 0; i < n; i++) if (sky[i] === 15) { const x = i % X, r = (i / X | 0) % Z; if ((x > 0 && !sky[i - 1] && !solid[a[i - 1]]) || (x < X - 1 && !sky[i + 1] && !solid[a[i + 1]]) || (r > 0 && !sky[i - X] && !solid[a[i - X]]) || (r < Z - 1 && !sky[i + X] && !solid[a[i + X]])) q.push(i); } spread(sky, q);
	return { sky, blk };
}
const FACES = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];
class Buf { constructor() { this.cap = 1 << 18; this.n = 0; this.b = new ArrayBuffer(this.cap * 64); this.i16 = new Int16Array(this.b); this.u8 = new Uint8Array(this.b); }
	grow() { if (this.n < this.cap) return; this.cap *= 2; const o = this.u8; this.b = new ArrayBuffer(this.cap * 64); this.i16 = new Int16Array(this.b); this.u8 = new Uint8Array(this.b); this.u8.set(o); } }
function mesh(w) {
	const { X, Y, Z, a } = w, L = X * Z, { sky, blk } = light(w), solid = STATES.map(s => s ? s.solid : false), out = new Buf(), wet = new Buf();
	const cell = (x, y, z) => x < 0 || z < 0 || y < 0 || x >= X || z >= Z || y >= Y ? -1 : (y * Z + z) * X + x;
	for (let y = 0; y < Y; y++) for (let z = 0; z < Z; z++) for (let x = 0; x < X; x++) {
		const id = a[y * L + z * X + x]; if (!id) continue;
		const s = STATES[id], full = s.shape === 'cube', bx = full ? [[0, 0, 0, 16, 16, 16]] : boxes(w, x, y, z, s), dst = s.name === 'water' ? wet : out;
		for (const b of bx) for (let f = 0; f < 6; f++) {
			const [nx, ny, nz] = FACES[f], edge = f === 0 ? b[1] <= 0 : f === 1 ? b[4] >= 16 : f === 2 ? b[2] <= 0 : f === 3 ? b[5] >= 16 : f === 4 ? b[0] <= 0 : b[3] >= 16;
			if (edge) { const c = cell(x + nx, y + ny, z + nz); if (c < 0) { if (f !== 1) continue; } else { const o = a[c]; if (solid[o] || (o === id && (full || s.name === 'water'))) continue; if (s.name === 'water' && f !== 1) continue; } }
			else if (s.name === 'water' && f !== 1) continue;
			dst.grow(); const base = dst.n * 32, B8 = dst.n * 64;
			for (let v = 0; v < 4; v++) {
				const p = v === 1 || v === 2 ? 1 : 0, q = v >= 2 ? 1 : 0; let px, py, pz, u, t;
				if (f < 2) { px = p ? b[3] : b[0]; pz = q ? b[5] : b[2]; py = f ? b[4] : b[1]; u = px; t = pz; } else if (f < 4) { px = p ? b[3] : b[0]; py = q ? b[4] : b[1]; pz = f === 3 ? b[5] : b[2]; u = px; t = 16 - py; } else { pz = p ? b[5] : b[2]; py = q ? b[4] : b[1]; px = f === 5 ? b[3] : b[0]; u = pz; t = 16 - py; }
				// quatre cases autour du coin, du côté éclairé
				let occ = 0, ls = 0, lb = 0, n = 0; const cx = x + px / 16 + nx * .5, cy = y + py / 16 + ny * .5, cz = z + pz / 16 + nz * .5;
				for (let k = 0; k < 4; k++) { const e = k & 1 ? .45 : -.45, g = k & 2 ? .45 : -.45; const c = cell(Math.floor(cx + (nx ? 0 : e)), Math.floor(cy + (ny ? 0 : nx ? e : g)), Math.floor(cz + (nz ? 0 : g))); if (c < 0) { ls += 15; n++; continue; } if (solid[a[c]]) occ++; else { ls += sky[c]; lb += blk[c]; n++; } }
				const o = base + v * 8, r = B8 + v * 16; dst.i16[o] = (x * 16 + px); dst.i16[o + 1] = (y * 16 + py); dst.i16[o + 2] = (z * 16 + pz);
				dst.u8[r + 6] = u; dst.u8[r + 7] = Math.max(0, t); dst.u8[r + 8] = b[6] ?? s.layer; dst.u8[r + 9] = f; dst.u8[r + 10] = 255 - occ * 50; dst.u8[r + 11] = n ? lb / n * 16 : 0; dst.u8[r + 12] = n ? ls / n * 16 : 0; dst.u8[r + 13] = s.emit * 16;
			}
			dst.n++;
		}
	}
	return { out, wet };
}

// ---------------------------------------------------------------- rendu WebGL2
const M = {
	mul(a, b) { const o = new Float32Array(16); for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) for (let k = 0; k < 4; k++) o[j * 4 + i] += a[k * 4 + i] * b[j * 4 + k]; return o; },
	look(e, t) { let f = [t[0] - e[0], t[1] - e[1], t[2] - e[2]], l = Math.hypot(...f); f = f.map(v => v / l); let s = [-f[2], 0, f[0]]; l = Math.hypot(...s); s = s.map(v => v / l); const u = [s[1] * f[2] - s[2] * f[1], s[2] * f[0] - s[0] * f[2], s[0] * f[1] - s[1] * f[0]], d = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
		return new Float32Array([s[0], u[0], -f[0], 0, s[1], u[1], -f[1], 0, s[2], u[2], -f[2], 0, -d(s, e), -d(u, e), d(f, e), 1]); },
	persp(fov, a, n, f) { const t = 1 / Math.tan(fov * Math.PI / 360); return new Float32Array([t / a, 0, 0, 0, 0, t, 0, 0, 0, 0, (f + n) / (n - f), -1, 0, 0, 2 * f * n / (n - f), 0]); },
	ortho(l, r, b, t, n, f) { return new Float32Array([2 / (r - l), 0, 0, 0, 0, 2 / (t - b), 0, 0, 0, 0, 2 / (n - f), 0, (l + r) / (l - r), (b + t) / (b - t), (f + n) / (n - f), 1]); },
};
const LIGHTS = { // soleil, ciel, brume : [direction, couleur soleil, ambiance, ciel haut, ciel bas, densité de brume, chaleur des lampes]
	jour: { dir: [-.62, .62, -.48], sun: [3.0, 2.65, 2.1], amb: [.38, .48, .68], top: [.2, .42, .78], low: [.72, .84, .95], fog: .0016, lamp: 1.1 },
	soir: { dir: [-.78, .33, -.42], sun: [3.7, 2.1, 1.05], amb: [.44, .47, .68], top: [.24, .33, .62], low: [1, .7, .46], fog: .0026, lamp: 1.9 },
	nuit: { dir: [-.4, .6, -.7], sun: [.42, .54, .9], amb: [.12, .17, .32], top: [.012, .025, .075], low: [.07, .12, .25], fog: .0022, lamp: 2.6 },
	gris: { dir: [-.4, .8, -.5], sun: [1.5, 1.6, 1.75], amb: [.6, .68, .8], top: [.5, .58, .68], low: [.78, .84, .9], fog: .0034, lamp: 1.5 },
};
const VS = `#version 300 es
layout(location=0) in vec3 p; layout(location=1) in vec2 uv; layout(location=2) in vec4 a; layout(location=3) in vec2 b;
uniform mat4 vp, sm; out vec3 P; out vec2 U; out vec4 S; flat out float layer; flat out vec3 N; out vec4 A;
void main(){ P=p/16.; U=uv/16.; layer=a.x; int f=int(a.y+.5); N=f==0?vec3(0,-1,0):f==1?vec3(0,1,0):f==2?vec3(0,0,-1):f==3?vec3(0,0,1):f==4?vec3(-1,0,0):vec3(1,0,0); A=vec4(a.z/255.,a.w/240.,b.x/240.,b.y/240.); S=sm*vec4(P+N*.12,1); gl_Position=vp*vec4(P,1);} `;
const SKY = `uniform vec3 eye,dir,sun,amb,top,low; uniform float fog,lamp,wet;
vec3 heaven(vec3 d){ float h=max(d.y,0.); vec3 c=mix(low,top,pow(h,.55)); float s=max(dot(d,dir),0.); c+=sun*(pow(s,900.)*3.+pow(s,24.)*.12+pow(s,5.)*.05); return c; }`;
const FS = `#version 300 es
precision highp float; precision highp sampler2DArray; precision highp sampler2DShadow;
in vec3 P; in vec2 U; in vec4 S; flat in float layer; flat in vec3 N; in vec4 A; out vec4 o; uniform sampler2DArray tex; uniform sampler2DShadow sh; ${SKY}
vec3 aces(vec3 x){ return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.); }
void main(){ vec3 c=pow(texture(tex,vec3(U,layer)).rgb,vec3(2.2)); vec3 q=S.xyz*.5+.5; float s=0.; for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++) s+=texture(sh,vec3(q.xy+vec2(i,j)/8192.,q.z-.0004)); s/=9.; if(q.x<0.||q.x>1.||q.y<0.||q.y>1.) s=1.;
 float ao=A.x*A.x, sk=pow(A.z,1.6), nl=max(dot(N,dir),0.); vec3 hemi=amb*(.62+.38*N.y)*sk+amb*.035; vec3 bounce=sun*.05*sk*(1.-abs(N.y)*.4);
 vec3 l=sun*nl*s+ (hemi+bounce)*ao + vec3(1.,.56,.25)*lamp*pow(A.y,2.2)*(.45+.55*ao)*1.3; vec3 V=P-eye; float d=length(V); V/=d; vec3 r;
 if(wet>.5){ vec2 w=P.xz; vec3 n=normalize(vec3(sin(w.x*.9+w.y*.4)*.03+sin(w.y*2.1-w.x*.6)*.02,1,cos(w.y*.8-w.x*.5)*.03+sin(w.x*1.7)*.02)); float f=.04+.96*pow(1.-max(dot(-V,n),0.),4.); vec3 R=reflect(V,n); R.y=abs(R.y); vec3 deep=c*l*.55; r=mix(deep,heaven(R)*(.35+.65*sk),f)+sun*s*pow(max(dot(R,dir),0.),240.)*1.2; o.a=mix(.74,1.,f); }
 else { r=c*l; if(A.w>0.) r+=c*A.w*(1.2+lamp*.7); o.a=1.; }
 float F=1.-exp(-pow(d*fog,1.35)*(.35+.65*exp(-max(P.y-20.,0.)*.012))); r=mix(r,heaven(normalize(vec3(V.x,max(V.y,.02),V.z)))*.94,F); o.rgb=pow(aces(r*.62),vec3(1./2.2)); }`;
const BVS = `#version 300 es
layout(location=0) in vec2 p; out vec2 Q; void main(){Q=p;gl_Position=vec4(p,.99999,1);}`;
const BFS = `#version 300 es
precision highp float; in vec2 Q; out vec4 o; uniform vec3 fx,fy,fz; ${SKY}
float h(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5);} float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+vec2(1,1)),f.x),f.y);}
vec3 aces(vec3 x){ return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.); }
void main(){ vec3 d=normalize(fx*Q.x+fy*Q.y+fz); vec3 c=heaven(d); if(d.y>.015){ vec2 g=floor(d.xz/d.y*26.+eye.xz*.05)/26.; float k=n(g*1.3)*.6+n(g*3.1)*.3+n(g*7.)*.1; float a=smoothstep(.5,.62,k)*smoothstep(.015,.16,d.y)*.72; c=mix(c,amb*.75+sun*.26+low*.2,a); if(lamp>2.3){ vec3 q=floor(d*170.); float st=step(.9975,h(q.xy+q.z*3.1)); c+=st*(1.-a)*vec3(.8,.9,1.)*.9; } } o=vec4(pow(aces(c*.72),vec3(1./2.2)),1);} `;

let gl, progs, texArr, idx, idxN = 0;
function init(W, H) {
	const cv = document.createElement('canvas'); cv.width = W; cv.height = H; document.body.appendChild(cv);
	gl = cv.getContext('webgl2', { antialias: true, preserveDrawingBuffer: true });
	const prog = (v, f) => { const p = gl.createProgram(); for (const [t, s] of [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]]) { const o = gl.createShader(t); gl.shaderSource(o, s); gl.compileShader(o); if (!gl.getShaderParameter(o, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(o)); gl.attachShader(p, o); } gl.linkProgram(p); return p; };
	progs = { main: prog(VS, FS), depth: prog(VS, `#version 300 es
precision highp float; void main(){}`), sky: prog(BVS, BFS) };
	texArr = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D_ARRAY, texArr); gl.texStorage3D(gl.TEXTURE_2D_ARRAY, 5, gl.RGBA8, 16, 16, NAMES.length);
	NAMES.forEach((n, i) => gl.texSubImage3D(gl.TEXTURE_2D_ARRAY, 0, 0, 0, i, 16, 16, 1, gl.RGBA, gl.UNSIGNED_BYTE, texture(n))); gl.generateMipmap(gl.TEXTURE_2D_ARRAY);
	gl.texParameteri(gl.TEXTURE_2D_ARRAY, gl.TEXTURE_MAG_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D_ARRAY, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
	return cv;
}
function upload(buf) {
	const vao = gl.createVertexArray(); gl.bindVertexArray(vao); const vb = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, vb); gl.bufferData(gl.ARRAY_BUFFER, buf.u8.subarray(0, buf.n * 64), gl.STATIC_DRAW);
	gl.vertexAttribPointer(0, 3, gl.SHORT, false, 16, 0); gl.vertexAttribPointer(1, 2, gl.UNSIGNED_BYTE, false, 16, 6); gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, false, 16, 8); gl.vertexAttribPointer(3, 2, gl.UNSIGNED_BYTE, false, 16, 12); for (let i = 0; i < 4; i++) gl.enableVertexAttribArray(i);
	const ix = new Uint32Array(buf.n * 6); for (let i = 0; i < buf.n; i++) ix.set([0, 1, 2, 0, 2, 3].map(k => k + i * 4), i * 6); const ib = gl.createBuffer(); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ib); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, ix, gl.STATIC_DRAW);
	return { vao, n: buf.n * 6, vb, ib };
}
const SHADOW = 8192;
// shots : [{ eye, to, fov, light }] ; rend l'image et l'envoie à save(i)
async function shoot(w, shots, save) {
	const m = mesh(w), A = upload(m.out), W2 = upload(m.wet), W = gl.canvas.width, H = gl.canvas.height;
	const st = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, st); gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT32F, SHADOW, SHADOW); for (const [k, v] of [[gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
	const fb = gl.createFramebuffer(); gl.bindFramebuffer(gl.FRAMEBUFFER, fb); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, st, 0);
	const quad = gl.createVertexArray(); gl.bindVertexArray(quad); const qb = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, qb); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0); gl.enableVertexAttribArray(0);
	const draw = o => { gl.bindVertexArray(o.vao); gl.drawElements(gl.TRIANGLES, o.n, gl.UNSIGNED_INT, 0); };
	for (let i = 0; i < shots.length; i++) {
		const s = shots[i], L = { ...LIGHTS[s.light || 'jour'], ...(s.sky || {}) }, l = Math.hypot(...L.dir), dir = L.dir.map(v => v / l), c = s.focus || [w.X / 2, w.Y / 3, w.Z / 2], R = s.range || Math.hypot(w.X, w.Y, w.Z) / 2;
		const sm = M.mul(M.ortho(-R, R, -R, R, 1, 4 * R), M.look([c[0] + dir[0] * 2 * R, c[1] + dir[1] * 2 * R, c[2] + dir[2] * 2 * R], c)), vp = M.mul(M.persp(s.fov || 50, W / H, .2, 3000), M.look(s.eye, s.to));
		gl.enable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.bindFramebuffer(gl.FRAMEBUFFER, fb); gl.viewport(0, 0, SHADOW, SHADOW); gl.clear(gl.DEPTH_BUFFER_BIT); gl.useProgram(progs.depth); gl.uniformMatrix4fv(gl.getUniformLocation(progs.depth, 'vp'), false, sm); gl.enable(gl.POLYGON_OFFSET_FILL); gl.polygonOffset(1.5, 3); draw(A); gl.disable(gl.POLYGON_OFFSET_FILL);
		gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.viewport(0, 0, W, H); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
		const common = p => { gl.useProgram(p); const u = n => gl.getUniformLocation(p, n); gl.uniform3fv(u('eye'), s.eye); gl.uniform3fv(u('dir'), dir); for (const k of ['sun', 'amb', 'top', 'low']) gl.uniform3fv(u(k), L[k]); gl.uniform1f(u('fog'), L.fog * (s.fog ?? 1)); gl.uniform1f(u('lamp'), L.lamp); return u; };
		let u = common(progs.main); gl.uniformMatrix4fv(u('vp'), false, vp); gl.uniformMatrix4fv(u('sm'), false, sm); gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D_ARRAY, texArr); gl.uniform1i(u('tex'), 0); gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, st); gl.uniform1i(u('sh'), 1); gl.uniform1f(u('wet'), 0); draw(A);
		const v = M.look(s.eye, s.to), t = Math.tan((s.fov || 50) * Math.PI / 360); u = common(progs.sky); gl.uniform3fv(u('fx'), [v[0], v[4], v[8]].map(k => k * t * W / H)); gl.uniform3fv(u('fy'), [v[1], v[5], v[9]].map(k => k * t)); gl.uniform3fv(u('fz'), [-v[2], -v[6], -v[10]]); gl.depthFunc(gl.LEQUAL); gl.bindVertexArray(quad); gl.drawArrays(gl.TRIANGLES, 0, 3);
		if (W2.n) { gl.useProgram(progs.main); gl.uniform1f(gl.getUniformLocation(progs.main, 'wet'), 1); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); draw(W2); }
		gl.finish(); await save(i);
	}
	for (const o of [A, W2]) { gl.deleteBuffer(o.vb); gl.deleteBuffer(o.ib); } gl.deleteTexture(st); gl.deleteFramebuffer(fb);
	return { faces: m.out.n, blocks: w.a.reduce((n, v) => n + (v ? 1 : 0), 0) };
}
