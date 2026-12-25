'use strict';
// La cour du Mortier, rue de Cendreval : un terrain d'exercice devenu potager. La vieille pièce tire maintenant des sacs de graines ; les six
// carrés attendent (quest/GardenMortar). Ursule, sergent à la retraite, habite la cagna et commande les poireaux.
neuf('=mud', '=farmland[moisture=7]', '=carrots[age=7]', '=beetroots[age=3]', '=wheat[age=7]', '=potatoes[age=7]', '=carved_pumpkin[facing=south]', '=light[level=13]', '=barrel[facing=up]', '=composter[level=5]', '=water_cauldron[level=3]', '=hay_block', '=campfire[lit=true]', '=potted_poppy', '=red_wool', '=iron_bars');
const CARRES = [[-8, 1], [0, 1], [8, 1], [-8, 11], [0, 11], [8, 11]];
/** Un mur de Cendreval : des morceaux d'autres murs, par plaques de cinq. */
const rapiece = (x, y, z) => { const r = speck(Math.floor((x + z * .7 + 90 + Math.floor(y / 3) * 2) / 4), Math.floor((y + 40) / 3), 21), k = KIT.cendreval; return r < .46 ? k.wall(x + 60, y, z + 60) : r < .6 ? B('bricks') : r < .74 ? mossy(x + 60, y, z + 60) : r < .86 ? B('deepslate_bricks') : r < .94 ? B('cut_sandstone') : B('spruce_planks'); };
function courDuMortier(w, p, used) {
	const a = angle('cendreval'), C = Math.cos(a), S = Math.sin(a), mx = Math.round(c + C * 122 - S * 24), mz = Math.round(c + S * 122 + C * 24), q = p.at(mx, G, mz), k = KIT.cendreval, sac = B('packed_mud'), bois = B('stripped_spruce_wood'), planche = B('spruce_planks');
	const dedansCour = (x, z) => Math.hypot(x, z) <= 19 && -(mx + x - c) * S + (mz + z - c) * C >= 7;
	for (let x = -19; x <= 19; x++) for (let z = -19; z <= 19; z++) { if (!dedansCour(x, z)) continue; used[(mz + z) * N + mx + x] = 1; q.set(x, 0, z, k.ground(x + 300, 1, z + 300)); if (Math.hypot(x, z) > 17.4 && speck(x, 7, z) < .5) q.set(x, 1, z, B('short_grass', 'plant')), q.set(x, 0, z, B('grass_block')); }
	// la tranchée d'exercice, entre les deux rangs : on la passe sur des planches, ou on saute dedans
	for (let x = -13; x <= 13; x++) for (let z = 5; z <= 7; z++) { q.set(x, 0, z, 0); q.set(x, -1, z, x % 3 ? planche : bois); if (x === -13 || x === 13) q.set(x, 0, z, slab('spruce_planks')); }
	for (const X of [-8, 0, 8]) q.box(X - 1, 0, 5, X + 1, 0, 7, (x, y, z) => slab('spruce_planks', 1)); for (let x = -13; x <= 13; x++) if (Math.abs(mod(x + 4, 8) - 4) > 2) for (const z of [4, 8]) { q.set(x, 0, z, planche); if (x % 2 === 0 && Math.abs(x) !== 13) q.set(x, 1, z, slab('packed_mud')); }
	for (const x of [-4, 4]) { q.set(x, 0, 6, MC('potted_poppy')); }
	// les six carrés : de la boue noire, bordée de bois ; le jeu y fait pousser les coquelicots
	CARRES.forEach(([x, z], i) => { q.box(x - 2, 1, z - 2, x + 2, 1, z + 2, (X, y, Z) => Math.abs(X - x) === 2 && Math.abs(Z - z) === 2 ? slab('stripped_spruce_wood') : 0); q.box(x - 2, 0, z - 2, x + 2, 0, z + 2, bois); q.box(x - 1, 0, z - 1, x + 1, 0, z + 1, MC('mud')); q.set(x - 2, 1, z - 2, B('lantern', 'lamp')); place('carre_' + i, q, x, 1, z); });
	// la pièce : un affût de pierre noire, un tube penché vers les carrés, et un trou à la culasse
	q.disc(0, -10, 4.4, 0, 0, B('polished_andesite')); q.tube(0, -10, 3.3, 4.5, 1, 1, sac); q.tube(0, -10, 3.3, 4.5, 2, 2, (x, y, z) => speck(x, 5, z) < .6 ? slab('packed_mud') : 0); q.box(-2, 1, -7, 2, 2, -5, 0);
	q.box(-2, 1, -12, 2, 1, -8, B('polished_blackstone')); q.box(-1, 1, -13, 1, 1, -13, B('polished_blackstone')); for (const s of [-2, 2]) { q.box(s, 2, -11, s, 3, -9, B('polished_blackstone_bricks')); q.set(s, 4, -10, B('raw_iron_block')); q.set(s, 4, -11, stair('polished_blackstone_bricks', 2)); q.set(s, 4, -9, stair('polished_blackstone_bricks', 0)); }
	for (let i = 0; i <= 5; i++) { const y = 2 + i, z = -12 + Math.round(i * .8); q.box(-1, y, z, 1, y + 1, z + 1, i === 1 || i === 3 || i === 5 ? B('cut_copper') : B('polished_deepslate')); } q.box(0, 8, -8, 0, 8, -7, MC('coal_block')); q.box(-1, 2, -13, 1, 3, -13, B('polished_deepslate')); q.set(0, 2, -13, 0); q.set(0, 3, -13, B('cut_copper'));
	place('mortier', q, 0, 2, -13); place('mortier_bouche', q, 0, 9, -7);
	for (const [x, z] of [[4, -13], [5, -12], [-5, -11]]) q.set(x, 1, z, MC('hay_block')); q.set(4, 2, -13, B('white_wool')); q.set(5, 1, -10, B('white_wool')); // les sacs de graines
	// la cagna d'Ursule : un mur fait d'autres murs, un toit qui déborde, un poêle qui fume
	{ const h = q.at(-17, 0, -9); h.box(0, 0, 0, 8, 0, 7, planche); h.box(0, 1, 0, 8, 4, 7, (x, y, z) => x === 0 || x === 8 || z === 0 || z === 7 ? rapiece(x, y, z) : 0); for (const [x, z] of [[-1, -1], [9, -1], [-1, 8], [9, 8], [4, -1]]) h.box(x, 1, z, x, 4, z, B('spruce_wood'));
		for (const z of [2, 5]) { h.box(9, 1, z, 9, 4, z, B('spruce_wood')); h.box(-1, 1, z, -1, 4, z, B('spruce_wood')); } h.box(8, 1, 3, 8, 2, 4, 0); h.box(8, 3, 3, 8, 3, 4, bois); h.set(9, 3, 3, B('lantern', 'hang')); h.set(9, 4, 3, slab('spruce_planks', 1)); h.set(9, 4, 4, slab('spruce_planks', 1));
		for (const x of [2, 5]) { h.box(x, 2, 7, x + 1, 3, 7, B('glass')); h.box(x, 1, 8, x + 1, 1, 8, stair('stripped_spruce_wood', 0, 1)); h.set(x, 2, 8, MC('potted_poppy')); h.set(x + 1, 4, 8, stair('stripped_spruce_wood', 0, 1)); h.set(x, 4, 8, stair('stripped_spruce_wood', 0, 1)); }
		h.gable(-1, 9, 5, 0, 7, 'spruce_planks', { over: 2, trim: 'spruce_wood', fill: rapiece }); h.box(1, 1, 1, 1, 11, 1, B('bricks')); h.set(1, 12, 1, MC('campfire[lit=true]'));
		h.set(1, 1, 5, B('gray_wool')); h.set(2, 1, 5, slab('white_wool')); h.set(1, 1, 6, slab('gray_wool')); h.set(2, 1, 6, slab('white_wool')); h.set(5, 1, 1, MC('barrel[facing=up]')); h.set(5, 2, 1, B('lantern', 'lamp')); h.set(4, 1, 1, F('grindstone', 2)); h.set(6, 1, 1, MC('composter[level=5]')); seam(h, 5, 1, 7, 4, k.ore); }
	// les poireaux, au garde-à-vous, et l'épouvantail qui a gardé l'uniforme
	for (let z = -1; z <= 12; z++) for (let x = -16; x <= -12; x++) { if (!dedansCour(x - 1, z) || z === 6) continue; if (x === -14) { q.set(x, 0, z, planche); continue; } q.set(x, 0, z, MC('farmland[moisture=7]')); q.set(x, 1, z, MC(z < 3 ? 'wheat[age=7]' : z < 6 ? 'carrots[age=7]' : z < 10 ? 'beetroots[age=3]' : 'potatoes[age=7]')); }
	{ const e = q.at(12, 0, -5); e.set(0, 1, 0, fence('spruce_planks')); e.set(0, 2, 0, B('gray_wool')); e.set(-1, 2, 0, fence('spruce_planks')); e.set(1, 2, 0, fence('spruce_planks')); e.set(0, 3, 0, MC('carved_pumpkin[facing=south]')); e.set(0, 4, 0, slab('polished_andesite')); }
	for (const [x, z] of [[-3, 15], [-11, 14], [12, -11]]) if (dedansCour(x, z)) lampPost(q, x, 1, z, 'spruce_planks');
	{ const m = q.at(9, 0, -12); m.box(0, 1, 0, 0, 13, 0, B('spruce_wood')); m.box(-1, 1, 0, 1, 1, 0, k.base); m.box(0, 1, -1, 0, 1, 1, k.base); m.box(-3, 12, 0, 3, 12, 0, fence('spruce_planks')); for (const x of [-2, 2]) banner(m, x, 11, 0, 2, 5, 'gray_wool', 'red_wool'); m.set(0, 14, 0, B('lantern', 'lamp')); }
	crates(q, 13, 1, -8); q.set(6, 1, -8, MC('water_cauldron[level=3]')); for (const [x, y, z] of [[0, 4, 6], [-8, 4, 6], [8, 4, 6], [-13, 3, -5], [5, 4, -6]]) q.add(x, y, z, MC('light[level=13]'));
	place('ursule', q, 4, 1, -6, 0); place('cendreval', p, c + C * 122, G + 1, c + S * 122);
}
