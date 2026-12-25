'use strict';
// Le plan de la ville : sol, rues, canal, tour, monuments, maisons, enceinte. Repris de SCENES.hautaccord (tools/architecture/scenes.js).
const secteur = a => mod(Math.round((a + TAU / 4) / TAU * 11), 11);
function hautaccord() {
	const w = new World(N, YMAX, N), p = w.at(0, 0, 0), used = new Uint8Array(N * N);
	const mark = (x, z, r) => { for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) if (Math.hypot(a, b) <= r + 2) used[(z + b) * N + x + a] = 1; };
	for (let x = 0; x < N; x++) for (let z = 0; z < N; z++) { const dx = x - c, dz = z - c, d = Math.hypot(dx, dz); if (d > 271) continue; const a = Math.atan2(dz, dx), s = secteur(a), k = d < 84 ? 'nom' : RING[s], off = Math.sin(a + TAU / 4 - s / 11 * TAU) * d, K = KIT[k];
		let top; if (Math.abs(d - 86) < 4) top = Math.abs(d - 86) < 1 ? B('amethyst_block') : B('smooth_quartz'); else if (d > 36 && Math.abs(off) < 5) top = Math.abs(off) > 3.6 ? B(K.post) : KIT.nom.ground(x, 1, z); else top = typeof K.ground === 'function' ? K.ground(x, 1, z) : K.ground;
		w.set(x, G, z, top); for (let y = G - 3; y < G; y++) w.set(x, y, z, B('dirt'));
		// le canal blanc : une boucle d'eau dans le Quartier sans nom, franchie par onze ponts
		const e = Math.abs(d - 50); if (e < 4) { for (let y = G - 3; y <= G; y++) w.set(x, y, z, e > 2.9 ? B('smooth_quartz') : y === G - 3 ? B('calcite') : y === G ? 0 : B('water')); if (e > 2.9 && Math.abs(off) >= 4) w.set(x, G + 1, z, wall('quartz_bricks')); if (Math.abs(off) < 4) { w.set(x, G, z, B(Math.abs(off) > 3 ? 'quartz_bricks' : 'smooth_quartz')); if (Math.abs(off) > 3) w.set(x, G + 1, z, wall('quartz_bricks')); } }
		if (d > 36 && Math.abs(off) < (d < 84 ? 5 : 6)) used[z * N + x] = 1; if (k === 'braseane' && Math.abs(off) < 9) used[z * N + x] = 1;
		if (d < 44 || d > 253 || e < 5 || Math.abs(d - 86) < 4 || (d > 84 && Math.abs(Math.abs(off) - Math.tan(TAU / 22) * d) < 1.5)) used[z * N + x] = 1; }
	tower(p.at(c, G, c), HT); interieurTour(p.at(c, G, c)); portes(p.at(c, G, c));
	place('passante', p, c, G + 1, c - 50, 0);
	RING.forEach((k, i) => { const a = -TAU / 4 + i / 11 * TAU, r = 176, x = Math.round(c + Math.cos(a) * r), z = Math.round(c + Math.sin(a) * r), C = Math.cos(a), S = Math.sin(a), rot = Math.abs(C) > Math.abs(S) ? (C > 0 ? 3 : 1) : (S > 0 ? 0 : 2); MONUMENT[k](p.at(x, G, z, rot).at(0, 0, k === 'ondelune' ? -20 : 0)); mark(x, z, k === 'braseane' ? 36 : k === 'cendreval' ? 32 : k === 'ondelune' ? 27 : 25); place('quartier_' + k, p, c + Math.cos(a) * 145, G + 1, c + Math.sin(a) * 145); });
	// la maison au foyer froid, rue des Rigoles
	{ const a = angle('braseane'), i = 116, j = -15, x = Math.round(c + Math.cos(a) * i - Math.sin(a) * j), z = Math.round(c + Math.sin(a) * i + Math.cos(a) * j), W = 11, D = 12, q = p.at(x, G, z, 2).at(-(W >> 1), 0, -(D >> 1)); maisonBraseane(q, W, D, 1, 7, 9); for (let u = -2; u <= W + 1; u++) for (let v = -4; v <= D + 1; v++) { const [g, h] = q.pos(u, v); used[h * N + g] = 1; } }
	murDesPetits(w, p, used); courDeSeve(w, p, used); courDesLettres(w, p, used); ruelleDesChaises(w, p, used); reserveCour(p, used); reserveGuet(p, used); courDeLaBascule(w, p, used); reservePage(p, used); courDuMortier(w, p, used); maisonParCoeur(w, p, used);
	let n = 0; for (let r = 57; r < 248; r += 3) for (let a = 0; a < TAU; a += 2.5 / r) { const x = Math.round(c + Math.cos(a) * r), z = Math.round(c + Math.sin(a) * r), feu = r > 84 && RING[secteur(a)] === 'braseane', W = (feu ? 11 : 9) + (hash(x, 2, z) % 2) * 2, D = (feu ? 11 : 9) + (hash(x, 3, z) % 2), C = Math.cos(a), S = Math.sin(a), rot = Math.abs(C) > Math.abs(S) ? (C > 0 ? 3 : 1) : (S > 0 ? 0 : 2), q = p.at(x, G, z, rot).at(-(W >> 1), 0, -(D >> 1)); let ok = 1;
		for (let i = -2; i <= W + 1 && ok; i++) for (let j = -3; j <= D; j++) { const [u, v] = q.pos(i, j); if (used[v * N + u]) { ok = 0; break; } } if (!ok) continue; for (let i = -1; i <= W; i++) for (let j = -4; j <= D; j++) { const [u, v] = q.pos(i, j); used[v * N + u] = 1; }
		const k = r < 82 ? 'nom' : feu ? 'braseane' : RING[secteur(a + (speck(x, 8, z) - .5) * .13)]; HOUSE[k](q, W, D, 1 + hash(x, 9, z) % 3, hash(x, 4, z) % 60); n++; }
	enceinte(w, p); rueBraseane(w, p); areneLiesse(w, p); margelles(w); guetDeMidi(w, p); courDesMarees(w, p); courDesPages(w, p);
	console.log('vues ' + JSON.stringify(Object.fromEntries(Object.entries(vues).map(([k, v]) => [k, v.slice(0, 3)])))); console.log('maisons : ' + n + ' ; pièces ' + JSON.stringify(comptes)); return w;
}
/** Trois portes de plus dans le socle de la tour, vers Braséane, Haute-Sève et Colossie ; l'escalier passe au-dessus d'elles. */
function portes(p) { for (const k of ['braseane', 'seve', 'colossie']) { const a = angle(k), C = Math.cos(a), S = Math.sin(a); for (let i = 13.8; i < 35; i += .4) for (let j = -4; j <= 4; j += .4) for (let y = 5; y < 14; y++) { const f = Math.hypot(j, Math.max(0, y - 9)); const x = C * i - S * j, z = S * i + C * j; if (f <= 2.7) p.set(x, y, z, 0); else if (f <= 3.9 && p.get(Math.round(x), y, Math.round(z))) p.set(x, y, z, B('quartz_bricks')); } for (let i = 13; i < 34; i += .5) for (let j = -2; j <= 2; j += .5) if (Math.hypot(i, j) < 26.2) p.set(C * i - S * j, 4, S * i + C * j, B(KIT[k].post)); } }
function enceinte(w, p) {
	for (let a = 0; a < TAU; a += .0016) { const s = secteur(a), K = KIT[RING[s]], C = Math.cos(a), S = Math.sin(a), off = Math.sin(a + TAU / 4 - s / 11 * TAU) * 264; for (let r = 259; r <= 266; r += .7) { const x = Math.round(c + C * r), z = Math.round(c + S * r), H = r > 265 || r < 260 ? 20 : 17; for (let y = -3; y <= H; y++) if (!(Math.abs(off) < 5 && y > 0 && y < 10 - Math.max(0, Math.abs(off) - 3) * 1.5) && !(y === H && r > 265 && Math.floor(a * 130) & 1)) w.set(x, G + y, z, typeof K.wall === 'function' ? K.wall(x, y + 2, z) : B('smooth_quartz')); if (r > 265.2) w.set(Math.round(c + C * 267), G + 15, Math.round(c + S * 267), B(K.post)); } }
	for (let i = 0; i < 44; i++) { const a = -TAU / 4 + (i + .5) / 44 * TAU, s = secteur(a), K = KIT[RING[s]], q = p.at(Math.round(c + Math.cos(a) * 263), G, Math.round(c + Math.sin(a) * 263)); q.disc(0, 0, 6, -3, 27, (x, y, z) => typeof K.wall === 'function' ? K.wall(x, y + 4, z) : B('white_concrete')); q.tube(0, 0, 5, 7, 28, 29, B(K.post)); q.tube(0, 0, 6, 7, 30, 30, (x, y, z) => (x + z) & 1 ? B(K.post) : 0); q.cone(0, 0, 6.2, 30, 11, B(K.roof)); q.set(0, 43, 0, B(K.lamp)); }
}
/** Envoie les blocs à construire.py : la table des états, puis tous les numéros, compressés. */
async function envoyer(lieu) {
	const [dessin, rayon] = { hautaccord: [hautaccord, 270.5], fauconniers: [fauconniers, RUINE + .5], lames: [lames, CERCLE + .5], macons: [macons, BOURG + .5], puisatiers: [puisatiers, HAMEAU + .5], cavaliers: [cavaliers, RELAIS + .5], horlogers: [horlogers, HEURES + .5], eclusiers: [eclusiers, PORT + .5], vigies: [vigies, GUETTEURS + .5], geometres: [geometres, TRACE + .5], juges: [juges, PRETOIRE + .5], choristes: [choristes, PARVIS + .5], porteurs: [porteurs, LUEUR + .5] }[lieu], w = dessin(), etats = STATES.map(s => s && [s.name, s.shape, s.d, s.h]);
	await fetch('/plan', { method: 'POST', body: JSON.stringify({ rayon, N, G, Y: YMAX, etats, lieux: LIEUX, lampes: LAMPES }) });
	const flux = new Blob([w.a]).stream().pipeThrough(new CompressionStream('gzip')); await fetch('/blocs', { method: 'POST', body: await new Response(flux).blob() }); document.title = 'fini';
}
