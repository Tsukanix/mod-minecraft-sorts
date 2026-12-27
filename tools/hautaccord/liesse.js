'use strict';
// L'arène du quartier de Liesse, prête pour la dernière manche : quatre cloches, un socle, des gradins éteints. Et Basile à l'entrée.
neuf('=bell[attachment=floor,facing=north]', '=waxed_copper_bulb[lit=false]', '=red_glazed_terracotta', '=yellow_glazed_terracotta', '=white_glazed_terracotta', '=light_blue_glazed_terracotta', '=red_carpet', '=loom');
const CLOCHES = ['red', 'yellow', 'white', 'light_blue'];
function areneLiesse(w, p) {
	const a = angle('liesse'), C = Math.cos(a), S = Math.sin(a), at = (i, j) => [Math.round(c + C * i - S * j), Math.round(c + S * i + C * j)], [mx, mz] = at(176, 0), q = p.at(mx, G, mz);
	for (let x = -8; x <= 8; x++) for (let z = -8; z <= 8; z++) { const d = Math.hypot(x, z); if (Math.abs(d - 7.4) < .5 || d < 1.6) q.set(x, 0, z, B('smooth_sandstone')); else if (Math.abs(d - 3.4) < .5) q.set(x, 0, z, B('orange_terracotta')); }
	q.set(0, 1, 0, B('chiseled_sandstone')); place('centre', q, 0, 1, 0);
	each(4, i => { const b = a + Math.PI / 4 + i * Math.PI / 2, x = Math.round(Math.cos(b) * 5.6), z = Math.round(Math.sin(b) * 5.6); for (let u = -1; u <= 1; u++) for (let v = -1; v <= 1; v++) q.set(x + u, 0, z + v, MC(CLOCHES[i] + '_glazed_terracotta')); q.set(x, 1, z, B('cut_sandstone')); q.set(x, 2, z, MC('bell[attachment=floor,facing=north]')); place('cloche_' + i, q, x, 2, z); });
	// une lampe dans les gradins, un rang sur trois : elles attendent le dernier point
	let n = 0; for (const k of [1, 4, 7, 10]) { const r = 9.4 + k * .75, m = 10 + k; for (let i = 0; i < m; i++) { const b = i / m * TAU + k, x = Math.round(Math.cos(b) * r), z = Math.round(Math.sin(b) * r); let y = 16; while (y > 0 && !q.get(x, y, z)) y--; const s = STATES[q.get(x, y, z)]; if (y > 1 && s && /sandstone|orange_terracotta/.test(s.name)) { q.set(x, y, z, MC('waxed_copper_bulb[lit=false]')); place('gradin_' + n++, q, x, y, z); } } }
	const [bx, bz] = at(147, 6); place('basile', p, bx, G + 1, bz, Math.atan2(C, -S) * 180 / Math.PI); const [ex, ez] = at(148, 9); p.set(ex, G + 1, ez, MC('loom')); place('liesse', p, ...(([x, z]) => [x, G + 1, z])(at(120, 0)));
	console.log('gradins : ' + n);
}
