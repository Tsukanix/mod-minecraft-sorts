'use strict';
// La porte du Guet, en travers de la rue de Midi : un passage voûté, et au-dessus la chambre d'Isarde, ouverte des deux côtés par une grande
// fenêtre ronde. Vers le dehors on voit la rue jusqu'à son bout ; vers le dedans, la Tour. Les visiteurs marchent dans le jeu (quest/Horizon).
neuf('=arcanum:watch_glass', '=bell[attachment=floor,facing=north]', '=light[level=12]', '=potted_dead_bush', '=decorated_pot', '=candle[candles=3,lit=true]', '=yellow_carpet', '=orange_carpet', '=barrel[facing=up]', '=water_cauldron[level=3]');
const GUET_HAUT = 9, GUET_R = 104;
/** Son crayon : l'axe z va vers la Tour, x en travers de la rue. Origine au milieu du passage, à la hauteur du pavé. */
function lieuDuGuet(p) { const a = angle('midi'); return p.at(Math.round(c + Math.cos(a) * GUET_R), G, Math.round(c + Math.sin(a) * GUET_R), cote(a)); }
function reserveGuet(p, used) { const q = lieuDuGuet(p); for (let x = -15; x <= 15; x++) for (let z = -9; z <= 9; z++) { const [u, v] = q.pos(x, z); used[v * N + u] = 1; } }
function guetDeMidi(w, p) {
	const q = lieuDuGuet(p), k = KIT.midi, H = GUET_HAUT, a = angle('midi'), C = Math.cos(a), S = Math.sin(a), T = B('orange_terracotta'), D = B('cut_sandstone'), O = B('gold_block'), W = B('spruce_planks'), mur = (x, y, z) => k.wall(x + 300, y, z + 300), pied = (x, y, z) => y < 3 ? D : mur(x, y, z);
	const rue = (x, z) => { const [u, v] = q.pos(x, z); return -(u - c) * S + (v - c) * C; };
	for (let x = -14; x <= 14; x++) for (let z = -8; z <= 8; z++) { q.box(x, 1, z, x, 32, z, 0); if (Math.abs(rue(x, z)) > 5.5) q.set(x, 0, z, k.ground(x + 300, 1, z + 300)); }
	// les deux pieds, le pont au-dessus de la rue, et le corps du milieu, plus haut
	q.box(-12, 0, -5, -5, 0, 5, D); q.box(5, 0, -5, 12, 0, 5, D); q.box(-12, 1, -5, 12, H + 6, 5, pied); q.box(-7, H + 7, -5, 7, H + 11, 5, mur);
	for (const s of [-1, 1]) for (const z of [-6, 6]) { q.box(s * 12, 0, z, s * 13, H + 7, z, pied); q.box(s * 5, 0, z, s * 6, H + 12, z, pied); } for (const s of [-1, 1]) q.box(s * 13, 0, -5, s * 13, H + 1, 5, (x, y, z) => Math.abs(z) > 3 || y < 2 ? pied(x, y, z) : 0);
	// le passage voûté
	for (let x = -4; x <= 4; x++) for (let y = 1; y < H; y++) if (y <= 3 || Math.hypot(x, y - 3) < 4.6) q.box(x, y, -6, x, y, 6, 0);
	for (const z of [-6, 6]) for (let x = -6; x <= 6; x++) for (let y = 3; y < H; y++) { const d = Math.hypot(x, y - 3); if (d >= 4.6 && d < 5.7) q.set(x, y, z, T); } for (const z of [-6, 6]) q.set(0, H - 1, z, O);
	for (const z of [-3, 0, 3]) for (let x = -4; x <= 4; x++) for (let y = 4; y < H; y++) { const d = Math.hypot(x, y - 3); if (d < 4.6 && d >= 3.7) q.set(x, y, z, D); } for (const z of [-2, 2]) q.set(0, H - 2, z, B('lantern', 'hang'));
	// les bandeaux, puis les toits en terrasse
	for (const z of [-6, 6]) { q.box(-13, H, z, 13, H, z, T); q.box(-13, H + 7, z, -7, H + 7, z, T); q.box(7, H + 7, z, 13, H + 7, z, T); q.box(-7, H + 12, z, 7, H + 12, z, T); } for (const s of [-1, 1]) { q.box(s * 13, H, -6, s * 13, H, 6, T); q.box(s * 13, H + 7, -6, s * 13, H + 7, 6, T); q.box(s * 8, H + 12, -6, s * 8, H + 12, 6, T); }
	q.box(-12, H + 7, -5, -8, H + 7, 5, D); q.box(8, H + 7, -5, 12, H + 7, 5, D); q.box(-7, H + 12, -5, 7, H + 12, 5, D);
	const creneaux = (x0, x1, y) => { for (let x = x0; x <= x1; x++) for (const z of [-6, 6]) (x & 1) ? q.set(x, y, z, slab('cut_sandstone')) : (q.set(x, y, z, D), q.set(x, y + 1, z, slab('cut_sandstone'))); }; creneaux(-13, -9, H + 8); creneaux(9, 13, H + 8); creneaux(-8, 8, H + 13);
	for (const s of [-1, 1]) for (let z = -5; z <= 5; z++) q.set(s * 13, H + 8, z, (z & 1) ? slab('cut_sandstone') : D); for (const x of [-10, 10]) { q.set(x, H + 8, 3, MC('decorated_pot')); q.set(x, H + 8, -3, MC('barrel[facing=up]')); q.set(x, H + 9, -3, MC('potted_dead_bush')); }
	// au-dessus : le disque de midi, qui ne se couche pas, tenu par deux cornes
	q.box(0, H + 13, 0, 0, H + 14, 0, O); for (let x = -4; x <= 4; x++) for (let y = -4; y <= 4; y++) { const d = Math.hypot(x, y); if (d < 4.4) q.set(x, H + 19 + y, 0, d < 1.6 ? B(k.ore) : d < 3.5 ? O : T); } for (const s of [-1, 1]) { q.box(s * 5, H + 13, 0, s * 5, H + 16, 0, D); q.box(s * 6, H + 16, 0, s * 6, H + 20, 0, D); q.set(s * 6, H + 21, 0, O); }
	// la chambre du guet, d'un pied à l'autre
	q.box(-11, H + 1, -4, 11, H + 6, 4, 0); q.box(-6, H + 7, -4, 6, H + 11, 4, 0); q.box(-11, H, -4, 11, H, 4, W); for (const x of [-7, 7]) for (const z of [-4, 4]) q.box(x, H + 1, z, x, H + 6, z, T); for (const x of [-7, 7]) q.box(x, H + 6, -4, x, H + 6, 4, T);
	const oeil = (cx, cy, z, r, or) => { const s = Math.sign(z); for (let x = -Math.ceil(r + 1); x <= r + 1; x++) for (let y = -Math.ceil(r + 1); y <= r + 1; y++) { const d = Math.hypot(x, y); if (d < r) { q.set(cx + x, cy + y, z, 0); q.set(cx + x, cy + y, z + s, 0); } else if (d < r + 1.05) { q.set(cx + x, cy + y, z, T); if (or) q.set(cx + x, cy + y, z + s, x === 0 || y === 0 ? O : T); } } };
	for (const z of [-5, 5]) { oeil(0, H + 6, z, 4.4, 1); oeil(-10, H + 3, z, 1.5, 0); oeil(10, H + 3, z, 1.5, 0); } for (let x = -2; x <= 2; x++) { q.set(x, H + 1, 5, D); q.set(x, H + 1, 6, slab('cut_sandstone')); q.set(x, H + 1, -6, 0); q.set(x, H + 1, -5, fence('spruce_planks')); } for (const x of [-3, 3]) q.set(x, H + 2, -6, 0);
	for (const s of [-1, 1]) for (const y of [H + 3, H + 4]) q.box(s * 12, y, -1, s * 12, y, 1, 0), q.set(s * 13, H + 2, 0, slab('orange_terracotta', 1));
	// l'escalier, dans le pied de gauche : on entre par le passage
	q.box(-11, 1, -4, -7, H - 1, 4, 0); q.box(-6, 1, 2, -5, 3, 3, 0); for (const z of [1, 4]) q.box(-5, 1, z, -5, 4, z, T); q.box(-5, 4, 2, -5, 4, 3, T); q.box(-11, 0, -4, -5, 0, 4, D);
	for (let i = 0; i < 6; i++) { if (i) q.box(-11, 1, 2 - i, -10, i, 2 - i, mur); q.box(-11, i + 1, 2 - i, -10, i + 1, 2 - i, stair('cut_sandstone', 0)); } q.box(-11, 1, -4, -7, 6, -4, mur);
	q.box(-11, H, -4, -7, H, -2, 0); for (let i = 0; i < 2; i++) { q.box(-8, 6, -3 + i, -7, 6 + i, -3 + i, mur); q.box(-8, 7 + i, -3 + i, -7, 7 + i, -3 + i, stair('cut_sandstone', 2)); }
	for (let x = -11; x <= -9; x++) q.set(x, H + 1, -1, wall('cut_sandstone')); for (let z = -4; z <= -2; z++) q.set(-6, H + 1, z, wall('cut_sandstone')); q.set(-9, 1, 4, MC('decorated_pot')); q.set(-9, 5, 0, MC('light[level=12]')); q.set(-7, 1, -1, MC('barrel[facing=up]')); q.set(-7, 2, -1, MC('candle[candles=3,lit=true]'));
	// dans l'autre pied : l'eau fraîche de ceux qui ont marché trois jours
	q.box(6, 1, -3, 10, 4, 3, 0); q.box(5, 1, -2, 5, 3, 2, 0); q.box(5, 4, -1, 5, 4, 1, 0); q.box(6, 0, -3, 10, 0, 3, D); q.box(10, 1, -3, 10, 1, 3, stair('cut_sandstone', 1)); for (const z of [-3, 3]) { q.set(7, 1, z, MC('water_cauldron[level=3]')); q.set(9, 1, z, MC('decorated_pot')); } q.box(7, 1, -1, 8, 1, 1, MC('orange_carpet')); q.set(8, 4, 0, B('lantern', 'hang'));
	// là-haut : la longue-vue, la cloche, la table des arrivées, et le lit d'Isarde
	q.set(1, H + 1, -3, MC('arcanum:watch_glass')); q.set(-2, H + 1, -3, MC('bell[attachment=floor,facing=north]')); q.box(-1, H + 1, 1, 1, H + 1, 1, fence('spruce_planks')); q.box(-1, H + 2, 1, 1, H + 2, 1, MC('yellow_carpet')); q.set(0, H + 2, 1, MC('candle[candles=3,lit=true]'));
	q.box(3, H + 1, -3, 5, H + 1, -2, MC('orange_carpet')); q.box(11, H + 1, 2, 11, H + 1, 4, B('stripped_spruce_wood')); q.box(10, H + 1, 2, 10, H + 1, 3, MC('orange_carpet')); q.set(11, H + 2, 2, MC('potted_dead_bush')); q.set(11, H + 2, 4, MC('candle[candles=3,lit=true]')); q.box(9, H + 1, 4, 10, H + 1, 4, MC('barrel[facing=up]')); q.set(9, H + 2, 4, MC('decorated_pot')); q.box(11, H + 1, -4, 11, H + 2, -2, MC('bookshelf')); for (const x of [-9, 9]) q.set(x, H + 6, 1, B('lantern', 'hang')); q.box(0, H + 10, 0, 0, H + 11, 0, B('gold_block', 'chain')); q.set(0, H + 9, 0, B('lantern', 'hang'));
	// la couture d'or de Midi, dans le pied droit
	for (const [x, y] of [[8, 3], [9, 4], [8, 4], [9, 5], [9, 6], [10, 6], [10, 7]]) q.set(x, y, -5, B(k.ore)); for (const x of [-9, 9]) for (const z of [-7, 7]) { q.set(x, 1, z, stair('cut_sandstone', z < 0 ? 2 : 0)); q.set(x + (x > 0 ? 1 : -1), 1, z, MC('potted_dead_bush')); }
	const sud = Math.atan2(C, -S) * 180 / Math.PI, pos = (r, j) => [Math.round(c + C * r - S * j), Math.round(c + S * r + C * j)];
	place('lunette', q, 1, H + 1, -3); place('gong', q, -2, H + 1, -3); place('isarde', q, 4, H + 1, -1); place('midi', q, 0, 1, 7);
	place('seuil_guet', q, -4, 1, 2); [[-3, 1], [3, 2], [0, 3]].forEach(([x, z], i) => place('hote_' + i, q, x, H + 1, z)); for (const [nom, r] of [['horizon', 158], ['pas', GUET_R + 8]]) { const [x, z] = pos(r, 0); place(nom, p, x, G + 1, z, sud); }
}
