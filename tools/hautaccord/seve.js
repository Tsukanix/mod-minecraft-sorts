'use strict';
neuf('oak_button'); const VERSX_ = [0, 1, 0, -1], VERSZ_ = [-1, 0, 1, 0];
// La cour de l'arbre qui n'attend plus, rue de Haute-Sève : un vieil arbre nu, trois maisons-troncs autour, et aucune branche entre eux.
// Garance attend sous l'arbre. Les branches poussent dans le jeu (quest/SlowBranch).
/** À l'ouest de la rue. Les trois maisons sont à 15 blocs du tronc, assez près pour qu'une branche les atteigne. */
function courDeSeve(w, p, used) {
	const a = angle('seve'), C = Math.cos(a), S = Math.sin(a), [mx, mz] = [Math.round(c + C * 125 - S * 24), Math.round(c + S * 125 + C * 24)], q = p.at(mx, G, mz), k = KIT.seve, vers = Math.atan2(-C * 21, S * 21); // vers la rue
	for (let x = -21; x <= 21; x++) for (let z = -21; z <= 21; z++) { const d = Math.hypot(x, z); if (d > 21 || -(mx + x - c) * S + (mz + z - c) * C < 7) continue; used[(mz + z) * N + mx + x] = 1; q.set(x, 0, z, d < 3.4 ? B('rooted_dirt' in LAYER ? 'rooted_dirt' : 'podzol') : k.ground(x + 300, 1, z + 300)); }
	// l'arbre : un tronc évasé, des moignons de branches qui n'ont jamais abouti, trois feuilles
	for (let y = 0; y <= 13; y++) { const r = 1.3 + 1.7 * Math.exp(-y / 1.6); q.disc(0, 0, r, y, y, (x, b, z) => speck(x, b, z) < .2 ? B('stripped_oak_wood') : B('oak_wood')); }
	each(7, i => { const b = i * 2.4 + .5, h = 8 + (i * 3) % 6, l = 2.5 + (i % 3) * .8; q.line(Math.cos(b), h, Math.sin(b), Math.cos(b) * l, h + 2, Math.sin(b) * l, 0, B('oak_wood')); if (i % 2) q.add(Math.cos(b) * (l + .8), h + 2, Math.sin(b) * (l + .8), B('azalea_leaves')); });
	each(5, i => { const b = i * TAU / 5 + .3; for (let r = 2.6; r < 5; r += .7) q.set(Math.cos(b) * r, r < 3.6 ? 1 : 0, Math.sin(b) * r, B('oak_wood')); });
	// une seule couture, au pied, du côté de la rue : la place de la Sève-pierre
	each(5, i => { const x = Math.round(Math.cos(vers) * 4 - (i % 2) * Math.sin(vers)), z = Math.round(Math.sin(vers) * 4 + (i % 2) * Math.cos(vers)); for (let r = 4; r > 0; r -= .5) { const u = Math.round(Math.cos(vers) * r), v = Math.round(Math.sin(vers) * r); if (q.get(u, 1 + i, v)) { q.set(u, 1 + i, v, B(k.ore)); break; } } });
	each(3, i => { const b = vers + Math.PI / 3 + i * TAU / 3, X = Math.cos(b), Z = Math.sin(b), cx = Math.round(X * 15), cz = Math.round(Z * 15);
		trunk(q, cx, cz, 2.5, 12, 7 + i * 5); q.disc(cx, cz, 1.6, 6, 9, 0); q.disc(cx, cz, 1.6, 5, 5, B('oak_planks'));
		for (let r = 7; r < 14; r += .3) for (let y = 6; y < 9; y++) for (const u of [-.5, 0, .5]) q.set(X * r - Z * u, y, Z * r + X * u, 0); // la porte du haut, qui donne sur le vide
		q.set(cx, 9, cz, B('lantern', 'hang')); q.set(cx + Math.round(-Z), 6, cz + Math.round(X), MC('potted_fern'));
		for (let r = 2.4; r < 11.4; r += .3) for (const u of [-1.4, -.7, 0, .7, 1.4]) for (let y = 4; y < 9; y++) q.set(X * r - Z * u, y, Z * r + X * u, 0); q.disc(Math.round(X * 5.5), Math.round(Z * 5.5), 1.5, 1, 3, 0);
		place('branche_' + i, q, X * 11.6, 5, Z * 11.6);
		{ const u = Math.round(X * 5.5), v = Math.round(Z * 5.5); q.disc(u, v, 2.3, 0, 0, B('podzol')); q.disc(u, v, 1.5, 0, 0, B('moss_block')); q.disc(u, v, .5, 0, 0, B('verdant_froglight')); } });
	// la taille des enfants, marquée dans l'écorce : trois bandes pelées à côté de la couture, et une encoche par année. La plus haute est à deux blocs
	// du sol, sauf la dernière : l'arbre a continué de grandir, l'enfant non
	{ const b = vers + Math.PI / 2, d = cote(b), dx = VERSX_[d], dz = VERSZ_[d], tx = -dz, tz = dx, tronc = (e, y) => { for (let r = 6; r >= 0; r--) if (q.get(dx * r + tx * e, y, dz * r + tz * e)) return r; return -1; };
		[[-1, 2], [0, 3], [1, 1]].forEach(([e, n]) => { const r = Math.max(tronc(e, 2), tronc(e, 3)); for (let y = 1; y <= 4; y++) { q.box(dx * r + tx * e, y, dz * r + tz * e, 0, y, 0, (x, h, z) => q.get(x, h, z) ? -1 : B('oak_wood')); for (let k = r + 1; k < 6; k++) q.set(dx * k + tx * e, y, dz * k + tz * e, 0); q.set(dx * r + tx * e, y, dz * r + tz * e, B('stripped_oak_wood')); if (y <= n) q.set(dx * (r + 1) + tx * e, y, dz * (r + 1) + tz * e, F('oak_button', d)); } }); place('tailles', q, dx * 6, 1, dz * 6); }
	// un arrosoir, un banc
	each(4, i => q.set(Math.round(Math.cos(vers + 2.6) * 6) , 1, Math.round(Math.sin(vers + 2.6) * 6) + i - 1, stair('oak_planks', 1)));
	place('arbre', q, 0, 1, 0); place('garance', q, Math.cos(vers) * 7, 1, Math.sin(vers) * 7, 180); place('seve', p, c + C * 122, G + 1, c + S * 122);
}
