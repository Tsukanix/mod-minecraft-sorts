'use strict';
// La ruelle des Chaises, rue de Blancveille : cinq portes, une chaise vide devant chacune, et toutes les lanternes éteintes. À l'entrée, la
// table du veilleur : Ambroise d'un côté, une sixième chaise de l'autre. La veillée se joue dans le jeu (quest/LastVigil).
neuf('=blue_carpet', '=soul_lantern[hanging=false]');
/** À l'est de la rue, avant le mausolée. Le quartier est au nord : ses axes sont ceux du monde. */
function ruelleDesChaises(w, p, used) {
	const Z = c - 134, k = KIT.blancveille, lampes = [];
	for (let x = c + 6; x <= c + 43; x++) for (let z = Z - 18; z <= Z + 18; z++) { used[z * N + x] = 1; w.set(x, G, z, k.ground(x + 300, 1, z + 300)); }
	// le chemin : des dalles d'ardoise usées au milieu, la neige qui les reprend sur les bords
	for (let x = c + 5; x <= c + 28; x++) for (let z = Z - 3; z <= Z + 3; z++) { const d = Math.abs(z - Z) + (noise(x, 4, z, 3, 7) - .5) * 2.4; if (d < 2.3) w.set(x, G, z, B(speck(x, 5, z) < .3 ? 'polished_deepslate' : speck(x, 6, z) < .3 ? 'deepslate_bricks' : 'deepslate_tiles')); else if (d > 3 && speck(x, 7, z) < .5) p.set(x, G + 1, z, B('snow_block', 'carpet')); }
	[[c + 8, Z + 7, 0, 1], [c + 20, Z + 7, 0, 2], [c + 28, Z - 7, 2, 1], [c + 16, Z - 7, 2, 2], [c + 32, Z + 4, 3, 1]].forEach(([x, z, rot, etages], i) => {
		const W = 9, D = 9, q = p.at(x, G, z, rot); HOUSE.blancveille(q, W, D, etages, 7 + i * 5);
		q.box(-1, 1, -5, W, 3, -3, 0); q.box(-1, 0, -4, W, 0, -3, k.ground); q.box(-1, 1, -2, W, 2, -2, 0); // ni ballots ni caisses devant une chaise
		for (let y = 1; y < 14; y++) for (let u = 0; u < W; u++) for (let v = -3; v < 1; v++) { const s = STATES[q.get(u, y, v)]; if (s && s.shape === 'flower') q.set(u, y, v, 0); }
		q.box(0, 1, -3, 0, 2, -3, B('polished_deepslate')); q.set(0, 3, -3, B('soul_lantern', 'lamp')); // le poteau de la chaise
		for (let y = 1; y < 60; y++) for (let u = -3; u <= W + 2; u++) for (let v = -4; v <= D + 2; v++) { const s = STATES[q.get(u, y, v)]; if (s && s.name === 'soul_lantern' && (v < 0 || u < 0 || u >= W || v >= D)) { q.set(u, y, v, 0); if (v < 0) place(`veille_lampe_${i}_${lampes.filter(l => l === i).length}`, q, u, y, v), lampes.push(i); } }
		// la chaise tourne le dos à la maison ; à côté, ce que le voisin a laissé
		q.set(2, 1, -3, stair('spruce_planks', 2)); place('veille_chaise_' + i, q, 2, 1, -3, [180, 270, 0, 90][rot]);
		q.set(1, 1, -3, [slab('spruce_planks'), MC('cauldron'), B('spruce_planks', 'fence'), MC('potted_fern'), MC('decorated_pot')][i]); q.set(3, 0, -3, B('polished_deepslate'));
	});
	// la table du veilleur, à l'entrée : la mémoire du quartier, une chaise vide à table
	const t = p.at(c + 10, G, Z); t.box(-2, 0, -2, 2, 0, 2, B('polished_deepslate')); t.box(-2, 1, -2, 2, 2, 2, 0); t.set(0, 1, 0, fence('spruce_planks')); t.set(0, 2, 0, MC('blue_carpet')); t.set(0, 1, 1, stair('spruce_planks', 2)); t.set(0, 1, -1, stair('spruce_planks', 0));
	place('veille_table', t, 0, 2, 0); place('veille_chaise_5', t, 0, 1, -1, 0); place('ambroise', p, c + 8, G + 1, Z + 2, 90); place('blancveille', p, c, G + 1, c - 122);
	// au fond, entre les maisons, deux sapins et quelques pierres sans nom
	for (const s of [-1, 1]) { fir(p, c + 36, G + 1, Z + s * 12, 13, 'spruce_leaves', 1); each(3, i => { const x = c + 32 + i * 3, z = Z + s * 8; if (!w.get(x, G + 1, z)) { w.set(x, G + 1, z, B('polished_deepslate')); w.set(x, G + 2, z, i % 2 ? wall('deepslate_bricks') : slab('deepslate_bricks')); } }); }
	console.log('lanternes de la veillée : ' + lampes.length);
}
