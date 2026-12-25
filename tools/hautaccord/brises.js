'use strict';
// La cour des Lettres, rue des Hautes-Brises : quatre perchoirs autour d'un pré où personne n'a jamais marché. Isaut, la factrice, vit sur
// le premier. Entre les perchoirs, plus de pont : seulement le vent, qui revient dans le jeu (quest/WindMail).
neuf('=lightning_rod[facing=up]', '=barrel[facing=up]', '=barrel[facing=north]', '=cartography_table', '=light_blue_bed[facing=east,part=foot]', '=light_blue_bed[facing=east,part=head]', '=white_carpet', '=light_blue_carpet');
const PERCHOIRS = [[-8, 8, 8], [8, 8, 10], [8, -8, 12], [-8, -8, 14]]; // place, puis hauteur du plancher
function courDesLettres(w, p, used) {
	const a = angle('brises'), C = Math.cos(a), S = Math.sin(a), mx = Math.round(c + C * 122 - S * 24), mz = Math.round(c + S * 122 + C * 24), q = p.at(mx, G, mz), bois = B('stripped_birch_wood');
	for (let x = -19; x <= 19; x++) for (let z = -19; z <= 19; z++) { if (Math.hypot(x, z) > 19 || -(mx + x - c) * S + (mz + z - c) * C < 7) continue; used[(mz + z) * N + mx + x] = 1;
		// un pré que rien n'a jamais foulé : l'herbe, et les fleurs où elles veulent
		q.set(x, 0, z, B('grass_block')); const s = speck(x + 40, 5, z + 40); if (s < .34) q.set(x, 1, z, B(s < .03 ? 'cornflower' : s < .05 ? 'dandelion' : 'short_grass', 'plant')); }
	// le mât du milieu, une voile en pointe, et le courrier qui sèche sur les cordes
	each(4, i => { const b = i * TAU / 4 + .78; q.line(Math.cos(b) * 3, 0, Math.sin(b) * 3, 0, 9, 0, 0, bois); }); q.box(0, 7, 0, 0, 27, 0, bois); q.box(0, 28, 0, 0, 30, 0, fence('birch_planks')); q.set(0, 31, 0, MC('lightning_rod[facing=up]'));
	for (let y = 0; y < 9; y++) for (let r = 1; r < 1 + (9 - y) * .5; r++) q.add(r, 18 + y, 0, B((y >> 1) & 1 ? 'light_blue_wool' : 'white_wool')); q.tube(0, 0, .6, 1.5, 17, 17, slab('weathered_cut_copper', 1));
	seam(q, 0, 8, 0, 15, KIT.brises.ore);
	PERCHOIRS.forEach(([x, z, h], k) => { const t = q.at(x, 0, z), suite = PERCHOIRS[k + 1], avant = PERCHOIRS[k - 1], vers = suite && [Math.sign(suite[0] - x), Math.sign(suite[1] - z)], venu = avant && [Math.sign(avant[0] - x), Math.sign(avant[1] - z)];
		garland(q, 0, 22 - k, 0, x, z, ['white_wool', 'light_blue_wool']);
		each(4, i => { const b = i * TAU / 4 + .78; const x = Math.sign(Math.cos(b)), z = Math.sign(Math.sin(b)); t.box(x * 2, 0, z * 2, x * 2, h - 1, z * 2, bois); each(3, i => t.set(x * (2 + (i < 2)), i < 2 ? i + 1 : 3, z * (2 + (i < 2)), bois)); t.line(x * 2, h - 3, z * 2, 0, h - 1, z * 2, 0, B('oak_planks')); }); t.shell(-2, h >> 1, -2, 2, h >> 1, 2, (x, y, z) => t.get(x, y, z) ? -1 : (x + z) & 1 ? 0 : slab('oak_planks'));
		t.box(-3, h, -3, 3, h, 3, (x, y, z) => Math.abs(x) + Math.abs(z) > 5 ? 0 : Math.max(Math.abs(x), Math.abs(z)) === 3 ? B('oak_planks') : B('birch_planks'));
		const ouvert = (x, z) => [vers, venu].some(v => v && x * v[0] + z * v[1] === 3 && Math.abs(x * v[1] + z * v[0]) < 2) || k === 0 && x === -3 && z === 0;
		for (let x = -3; x <= 3; x++) for (let z = -3; z <= 3; z++) if (Math.max(Math.abs(x), Math.abs(z)) === 3 && Math.abs(x) + Math.abs(z) < 6 && !ouvert(x, z)) t.set(x, h + 1, z, fence('oak_planks'));
		// quatre poteaux et une voile tendue : les coins tirent vers le haut
		for (const u of [-2, 2]) for (const v of [-2, 2]) t.box(u, h + 1, v, u, h + 6, v, fence('birch_planks')); for (let x = -4; x <= 4; x++) for (let z = -4; z <= 4; z++) { const e = x * x * z * z / 256 * 2.5 + 6, demi = Math.round(e * 2); if (Math.hypot(x, z) < 5.4) t.set(x, h + (demi >> 1), z, slab((Math.floor((x + 40) / 3) & 1) ? 'white_wool' : k % 2 ? 'light_blue_wool' : 'white_wool', demi & 1)); }
		// la manche à air : pendante tant que rien ne souffle ; le jeu la lève
		if (vers) { const l = [vers[1], -vers[0]], m = (u, v) => [vers[0] * u + l[0] * v, vers[1] * u + l[1] * v]; const [bx, bz] = m(5, 4), [ax, az] = m(2, 3); t.line(ax, h, az, bx, h, bz, 0, B('oak_planks')); t.box(bx, h + 1, bz, bx, h + 3, bz, fence('birch_planks')); t.set(bx, h + 4, bz, B('weathered_cut_copper')); each(4, i => { const [u, v] = m(6, 4); t.set(u, h + 4 - i, v, B(i & 1 ? 'white_wool' : 'red_wool')); }); place('manche_' + k, t, bx, h + 4, bz); }
		place('perchoir_' + k, t, 0, h + 1, 0); });
	{ const [x, z, h] = PERCHOIRS[0], t = q.at(x, 0, z); // le bureau d'Isaut : des sacs, un lit, et la rose des vents
		t.box(-3, 1, 0, -3, h, 0, bois); for (let y = 2; y <= h; y++) t.set(-4, y, 0, F('ladder', 3)); // l'échelle s'arrête à un bloc du sol
		t.set(-2, h + 1, -1, MC('barrel[facing=up]')); t.set(-1, h + 1, -2, MC('barrel[facing=north]')); t.set(0, h + 1, -2, MC('light_blue_bed[facing=east,part=foot]')); t.set(1, h + 1, -2, MC('light_blue_bed[facing=east,part=head]')); t.set(-1, h + 2, -2, MC('white_carpet'));
		t.set(1, h + 1, 2, B('weathered_cut_copper')); t.set(1, h + 2, 2, MC('lightning_rod[facing=up]')); place('rose', t, 1, h + 1, 2); place('isaut', t, 0, h + 1, -1, 90); t.set(-2, h + 1, 1, MC('barrel[facing=north]')); t.set(0, h + 5, 0, B('lantern', 'hang')); }
	{ const [x, z, h] = PERCHOIRS[1], t = q.at(x, 0, z); t.set(2, h + 1, 1, MC('barrel[facing=north]')); t.set(2, h + 2, 1, slab('weathered_cut_copper')); each(3, i => t.set(1 - i, h + 4, 2, i & 1 ? MC('light_blue_carpet') : B('white_wool', 'flag', 0))); t.set(0, h + 5, 0, B('lantern', 'hang')); }
	{ const [x, z, h] = PERCHOIRS[2], t = q.at(x, 0, z); t.set(2, h + 1, -1, MC('barrel[facing=north]')); t.set(2, h + 2, -1, slab('weathered_cut_copper')); t.set(1, h + 1, -2, MC('cartography_table')); t.set(0, h + 5, 0, B('lantern', 'hang')); }
	{ const [x, z, h] = PERCHOIRS[3], t = q.at(x, 0, z); for (const [u, y, v] of [[-2, 1, -1], [-2, 1, 1], [-1, 1, -2], [-2, 2, 1], [1, 1, -2]]) t.set(u, h + y, v, MC(u & 1 ? 'barrel[facing=up]' : 'barrel[facing=north]')); t.set(0, h + 5, 0, B('lantern', 'hang'));
		// le petit moulin du dernier perchoir, tourné vers la rue
		t.box(0, h + 7, 0, 0, h + 13, 0, bois); t.cone(0, 0, 2, h + 13, 3, B('weathered_cut_copper')); const y = h + 11; t.set(-1, y, 0, B('copper_block')); each(4, i => { const b = i * TAU / 4 + .4, A = Math.cos(b), D = Math.sin(b); for (let r = 1; r < 7; r += .5) { t.set(-2, y + D * r, A * r, bois); if (r > 2) t.add(-2, y + D * r + A, A * r - D, B(i & 1 ? 'light_blue_wool' : 'white_wool')); } }); }
}
