'use strict';
// La cour de la Bascule, rue de Colossie : le jouet d'un enfant des géants, laissé dehors. Une règle posée sur un os, une bille à un bout,
// une cloche tout en haut. Ferréol le charpentier habite le livre du dessous. La règle et la bille bougent dans le jeu (quest/GiantSeesaw).
neuf('=waxed_copper_bulb[lit=false]', '=hay_block', '=barrel[facing=east]', '=stonecutter[facing=south]', '=light[level=13]');
function courDeLaBascule(w, p, used) {
	const a = angle('colossie'), C = Math.cos(a), S = Math.sin(a), mx = Math.round(c + C * 122 - S * 24), mz = Math.round(c + S * 122 + C * 24), q = p.at(mx, G, mz), bois = B('stripped_spruce_wood'), pierre = B('polished_andesite'), planche = B('spruce_planks');
	for (let x = -19; x <= 19; x++) for (let z = -19; z <= 19; z++) { const d = Math.hypot(x, z); if (d > 19 || -(mx + x - c) * S + (mz + z - c) * C < 7) continue; used[(mz + z) * N + mx + x] = 1;
		// une dalle de géant fait six pas de large ; l'herbe a pris les joints
		const X = mod(x + 40, 7), Z = mod(z + 41, 7); if (!X || !Z) { q.set(x, 0, z, B('grass_block')); if (speck(x, 3, z) < .45) q.set(x, 1, z, B(speck(x, 4, z) < .12 ? 'dandelion' : 'short_grass', 'plant')); } else q.set(x, 0, z, X === 1 || Z === 1 || X === 6 || Z === 6 ? pierre : KIT.colossie.ground(x + 300, 1, z + 300)); }
	for (let x = -8; x <= 8; x++) for (let z = -1; z <= 5; z++) { q.set(x, 0, z, Math.abs(x) > 7 || z < 0 || z > 4 ? pierre : x < -3 ? B('hay_block') : planche); q.set(x, 1, z, 0); }
	// la fourche où manque l'axe
	for (const z of [0, 4]) { q.box(-1, 1, z, 1, 1, z, pierre); q.box(0, 2, z, 0, 3, z, pierre); q.set(-1, 2, z, stair('polished_andesite', 1)); q.set(1, 2, z, stair('polished_andesite', 3)); }
	// deux livres de géant, l'un sur l'autre : l'escalier est taillé dans les couvertures, et quelqu'un habite celui du dessous
	const livre = (x0, z0, x1, z1, y, dos) => { q.box(x0, y, z0, x1, y, z1, dos); q.box(x0, y + 1, z0 + 1, x1 - 1, y + 1, z1 - 1, (x, b, z) => B(speck(x, b, z) < .5 ? 'calcite' : 'white_wool')); q.box(x0, y + 2, z0, x1, y + 2, z1, dos); q.box(x1, y, z0, x1, y + 2, z1, dos); };
	{ // celui du dessous est épais : une porte, une fenêtre, une lanterne
		const cuir = mix([[B('spruce_planks'), 5], [B('stripped_spruce_wood'), 3]], 3), x0 = -10, x1 = -2, z0 = -10, z1 = -1;
		q.box(x0, 1, z0, x1, 1, z1, cuir); q.box(x0, 2, z0 + 1, x1 - 1, 4, z1 - 1, (x, y, z) => B(y & 1 ? 'calcite' : 'white_wool')); q.box(x1, 1, z0, x1, 5, z1, cuir); q.box(x0, 5, z0, x1, 5, z1, cuir);
		q.box(-8, 2, -8, -4, 4, -4, 0); q.box(-6, 2, -3, -6, 3, -2, 0); q.set(-6, 2, -2, B('dark_oak_planks', 'plate', 2)); q.set(-6, 3, -2, B('dark_oak_planks', 'plate', 2)); q.set(-6, 1, -1, slab('spruce_planks')); for (const x of [-9, -8, -4]) q.set(x, 3, -2, B('lit_glass')); q.set(-6, 4, -6, B('lantern', 'hang')); q.set(-8, 2, -8, MC('barrel[facing=east]')); q.set(-4, 2, -8, MC('crafting_table')); q.set(-8, 2, -5, slab('white_wool')); q.set(-8, 2, -6, slab('brown_wool'));
		livre(-9, -9, -3, -1, 6, B('brown_wool')); q.box(-3, 7, -7, -3, 7, -3, bois);
		for (let i = 0; i < 8; i++) { const z = 5 - i; q.set(-11, i + 1, z, stair('spruce_planks', 0)); if (i) q.box(-11, 1, z, -11, i, z, i % 3 ? planche : bois); } q.box(-11, 8, -3, -10, 8, -5, planche); for (const z of [-3, -5]) q.box(-11, 1, z, -11, 7, z, bois); q.set(-10, 7, -4, planche); q.set(-10, 6, -4, planche); q.set(-11, 9, -5, fence('spruce_planks')); q.set(-11, 10, -5, B('lantern', 'lamp'));
		q.box(-7, 8, 0, -5, 8, 0, slab('spruce_planks', 1)); } // la planche du plongeoir
	// la potence et la cloche : le bras est au-dessus de la bille
	q.box(5, 1, -9, 8, 2, -6, pierre); q.box(6, 3, -8, 7, 27, -7, (x, y, z) => y % 8 === 3 ? pierre : bois); q.box(6, 26, -6, 7, 27, 5, bois); q.box(5, 28, -9, 8, 28, 6, slab('spruce_planks')); for (let i = 0; i < 6; i++) q.box(6, 20 + i, -6 + i, 7, 20 + i, -6 + i, bois); q.box(5, 25, 1, 8, 25, 3, pierre);
	const ry = [2.6, 2.4, 2.1, 1.7, 1.2]; ry.forEach((r, i) => q.tube(6, 2, i > 3 ? -1 : r - 1.1, r, 20 + i, 20 + i, B(i === 1 ? 'gold_block' : 'cut_copper'))); q.box(6, 19, 2, 6, 21, 2, B('iron_block'));
	each(4, i => { const y = [8, 12, 15, 19][i]; q.set(6, y, -6, MC('waxed_copper_bulb[lit=false]')); q.set(7, y, -6, stair('polished_andesite', 0, 1)); q.set(5, y, -7, slab('spruce_planks', 1)); q.set(8, y, -7, slab('spruce_planks', 1)); place('bascule_lampe_' + i, q, 6, y, -6); });
	seam(q, 6, 4, -6, 16, KIT.colossie.ore); each(4, i => q.set(6, [8, 12, 15, 19][i], -6, MC('waxed_copper_bulb[lit=false]')));
	// le reste du jeu : un dé à coudre plein d'eau, un crayon par terre, deux billes oubliées
	q.tube(-1, -12, 1.6, 2.9, 1, 3, (x, y, z) => B(y === 3 ? 'iron_block' : 'polished_andesite')); q.disc(-1, -12, 1.6, 1, 2, MC('water'));
	q.line(9, 2, 16, 16, 2, 3, 1.1, (x, y, z) => z > 14 ? B('brown_wool') : z > 13 ? B('iron_block') : z < 5 ? B(z < 4 ? 'andesite' : 'calcite') : B('spruce_planks')); for (const [x, z, m, n] of [[12, -9, 'light_blue_wool', 'white_wool'], [14, -3, 'orange_wool', 'white_wool']]) q.ball(x, 2, z, 1.8, (X, y, Z) => B(mod(X + y + Z, 4) < 1 ? n : m));
	// l'établi de Ferréol, à sa taille à lui
	q.set(3, 1, 8, planche); q.set(4, 1, 8, planche); q.set(4, 2, 8, B('lantern', 'lamp')); q.set(5, 1, 8, MC('stonecutter[facing=south]')); crates(q, 7, 1, 9);
	for (const [x, z] of [[-14, 3], [-8, 11], [2, -15]]) lampPost(q, x, 1, z, 'spruce_planks');
	for (const [x, y, z] of [[0, 6, 2], [-6, 13, 2], [6, 12, 0]]) q.add(x, y, z, MC('light[level=13]'));
	place('bascule', q, 0, 1, 2); place('ferreol', q, 1, 1, 8, 0); place('colossie', p, c + C * 122, G + 1, c + S * 122); place('porte_geants', p, c + C * 170, G + 12, c + S * 170);
}
