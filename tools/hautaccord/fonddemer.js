'use strict';
// Le fond de la mer, là où elle est passée : pour les ruines d'Ondelune (PROMPT-ARCHITECTURE §5). Deux familles de corail seulement, le bleu (tube)
// et le rose (cerveau). Un corail n'est vivant que s'il touche l'eau d'une cuvette ; tout le reste a blanchi, comme il le ferait dans le jeu.
const CORAUX = ['tube', 'brain'], EPONGES = ['=wet_sponge', '=sponge'], COTES = ['north', 'east', 'south', 'west'];
const corail = (k, vif) => MC((vif ? '' : 'dead_') + CORAUX[k] + '_coral_block'), branche = (k, vif, plante) => MC((vif ? '' : 'dead_') + CORAUX[k] + (plante ? '_coral' : '_coral_fan') + '[waterlogged=' + vif + ']');
const eventail = (k, d) => MC('dead_' + CORAUX[k] + '_coral_wall_fan[facing=' + COTES[d] + ',waterlogged=false]');
neuf('=sand', '=seagrass', '=sea_pickle[pickles=3,waterlogged=true]', '=sea_pickle[pickles=2,waterlogged=false]', ...EPONGES);
for (const k of CORAUX) for (const v of ['', 'dead_']) { neuf(`=${v}${k}_coral_block`, ...['_coral', '_coral_fan'].map(f => `=${v}${k}${f}[waterlogged=${!v}]`)); if (v) neuf(...COTES.map(d => `=dead_${k}_coral_wall_fan[facing=${d},waterlogged=false]`)); }
/** Un bloc plein, sur lequel l'eau, le corail et les éventails peuvent s'appuyer. */
const plein = b => { const s = STATES[b]; return !!s && s.shape === 'cube' && (s.name[0] === '=' ? /^=(sand|gravel|white_concrete|(dead_)?\w+_coral_block|wet_sponge|sponge)$/.test(s.name) : !/water|lava|glass|leaves|lantern/.test(s.name)); };
/**
 * Passe sur un dessin fini. {@code haut(x, z)} : le sol, compté depuis G, ou null hors du lieu. {@code cuvette}, {@code recif} et {@code mur} : la part de
 * chacun à cet endroit, de 0 à 1. {@code libre(x, z)} : vrai là où l'on marche, rien n'y dépasse du sol. {@code sel} : jusqu'où l'eau monte encore.
 * {@code sobre} : 12 états au lieu de 26 (ni éventails aux murs, ni branches droites, ni concombres), pour un camp, qui en accepte 126 en tout.
 */
function fondDeMer(w, R, { haut, cuvette, recif, mur, libre, sel = 4, cime = 14, sobre = false }) {
	const pousse = (k, vif, plante) => branche(k, vif, plante && !sobre), concombre = b => sobre ? MC('seagrass') : MC(b);
	const L = 2 * R + 1, H = new Int16Array(L * L).fill(-99), bassin = new Uint8Array(L * L), at = (x, z) => (z + R) * L + x + R, dans = (x, z) => Math.abs(x) <= R && Math.abs(z) <= R;
	const lire = (x, y, z) => w.get(c + x, G + y, c + z), poser = (x, y, z, b) => w.set(c + x, G + y, c + z, b), sorte = (x, z) => noise(x + 300, 5, z + 300, 9, 31) > .5 ? 1 : 0, bruit = (x, z, s, n) => noise(x + 300, n, z + 300, s, n);
	const partout = f => { for (let x = -R + 1; x < R; x++) for (let z = -R + 1; z < R; z++) if (H[at(x, z)] > -99) f(x, z, H[at(x, z)], at(x, z)); }, voisins = (x, z) => [0, 1, 2, 3].map(d => [x + DX[d], z + DZ[d], d]), compte = { cuvettes: 0, vivants: 0, morts: 0, eponges: 0 };
	for (let x = -R; x <= R; x++) for (let z = -R; z <= R; z++) { const h = haut(x, z); if (h !== null) H[at(x, z)] = h; }
	// 1. les cuvettes : la mer y est restée. On retire tout ce qui fuirait, puis les flaques trop petites
	partout((x, z, h, i) => { if (!libre(x, z) && bruit(x, z, 7, 41) > 1 - cuvette(x, z) && plein(lire(x, h, z)) && plein(lire(x, h - 1, z)) && !lire(x, h + 1, z) && !lire(x, h + 2, z)) bassin[i] = 1; });
	const tient = (x, z, h) => voisins(x, z).every(([a, b]) => dans(a, b) && (bassin[at(a, b)] && H[at(a, b)] === h || plein(lire(a, h, b)))); let encore = 1; while (encore) { encore = 0; partout((x, z, h, i) => { if (bassin[i] && !tient(x, z, h)) { bassin[i] = 0; encore = 1; } }); }
	{ const vu = new Uint8Array(L * L); partout((x, z, h, i) => { if (!bassin[i] || vu[i]) return; const pile = [[x, z]], tout = []; vu[i] = 1; while (pile.length) { const [a, b] = pile.pop(); tout.push(at(a, b)); for (const [u, v] of voisins(a, b)) if (dans(u, v) && bassin[at(u, v)] && !vu[at(u, v)]) { vu[at(u, v)] = 1; pile.push([u, v]); } } if (tout.length < 6) for (const j of tout) bassin[j] = 0; else compte.cuvettes++; }); }
	partout((x, z, h, i) => { if (!bassin[i]) return; const s = speck(x, 21, z), t = speck(x, 22, z), k = sorte(x, z), fond = voisins(x, z).every(([a, b]) => bassin[at(a, b)] && H[at(a, b)] === h) && plein(lire(x, h - 2, z)) ? h - 1 : h;
		for (let y = fond; y <= h; y++) poser(x, y, z, B('water')); const tapis = bruit(x, z, 3, 71) + s * .2 > .58; poser(x, fond - 1, z, tapis ? corail(k, true) : MC('sand')); if (tapis) compte.vivants++;
		if (fond < h && t < .16) { poser(x, fond, z, corail(k, true)); if (t < .07) { poser(x, h, z, corail(k, true)); if (t < .04) poser(x, h + 1, z, pousse(k, false)); } else poser(x, h, z, pousse(k, true)); compte.vivants++; }
		else if (t < .5) poser(x, fond, z, pousse(t < .42 ? k : 1 - k, true, t < .3)); else if (t < .66) poser(x, fond, z, MC('seagrass')); else if (t < .72) poser(x, fond, z, concombre('sea_pickle[pickles=3,waterlogged=true]')); });
	// un corail posé contre l'eau peut se retrouver enfermé entre d'autres coraux : celui-là blanchit
	const mouille = (x, y, z) => { const s = STATES[lire(x, y, z)]; return !!s && (s.name === 'water' || /waterlogged=true|^=seagrass/.test(s.name)); }, touche = (x, y, z) => mouille(x, y + 1, z) || mouille(x, y - 1, z) || voisins(x, z).some(([a, b]) => mouille(a, y, b));
	// le bord des cuvettes : une croûte vivante, tant qu'elle trempe
	partout((x, z, h, i) => { if (bassin[i] || !plein(lire(x, h, z)) || plein(lire(x, h + 1, z)) || !voisins(x, z).some(([a, b]) => mouille(a, h, b))) return; const t = speck(x, 23, z) * .4 + bruit(x, z, 3, 73) * .6, k = sorte(x, z); if (t < .42) { poser(x, h, z, corail(k, true)); compte.vivants++; } else if (t < .54) poser(x, h, z, MC('sand')); if (t < .26 && !lire(x, h + 1, z) && !libre(x, z)) poser(x, h + 1, z, pousse(k, false, t < .1)); });
	// 2. le récif à sec : une croûte à plat, et des têtes de corail contre les murs, là où l'eau les abritait
	partout((x, z, h, i) => { const f = recif(x, z); if (!f || bassin[i] || !plein(lire(x, h, z)) || lire(x, h + 1, z) && !/short_grass/.test(STATES[lire(x, h + 1, z)].name)) return; const u = bruit(x, z, 5, 43), k = sorte(x, z), t = speck(x, 24, z), g = STATES[lire(x, h, z)].name;
		const abri = voisins(x, z).some(([a, b]) => plein(lire(a, h + 1, b)) && !/coral|sponge/.test(STATES[lire(a, h + 1, b)].name)); if (u > 1 - f * .8 && !/coral|white_concrete/.test(g)) { poser(x, h, z, t < .7 ? corail(k, touche(x, h, z)) : MC('sand')); compte.morts++; }
		if (libre(x, z) || u + (abri ? .16 : 0) < 1 - f * .8 || t > (abri ? .75 : .3) || !plein(lire(x, h, z))) return; const n = t < .12 && !lire(x, h + 2, z) && !lire(x, h + 3, z) ? 2 : t < .4 ? 1 : 0, mou = noise(x + 300, 6, z + 300, 3, 47) > .76;
		for (let y = 1; y <= n; y++) { poser(x, h + y, z, mou ? MC('wet_sponge') : corail(k, false)); compte[mou ? 'eponges' : 'morts']++; } if (!lire(x, h + n + 1, z) || !n) poser(x, h + n + 1, z, t > .36 && n && !sobre ? MC('sea_pickle[pickles=2,waterlogged=false]') : pousse(speck(x, 25, z) < .8 ? k : 1 - k, false, t < .25)); });
	// 3. les murs : le corail et les éponges ont pris par plaques, serrés sous la ligne de sel, rares au-dessus
	const pierre = /^(calcite|diorite|tuff|polished_tuff|tuff_bricks|prismarine|prismarine_bricks|dark_prismarine|smooth_quartz)$/, faits = [];
	partout((x, z, h) => { const f = mur(x, z); if (!f) return; for (let y = h + 1; y <= h + cime; y++) { const b = lire(x, y, z), s = STATES[b]; if (!s || s.shape !== 'cube' || !pierre.test(s.name)) continue; const e = y - h, seuil = 1 - f * (e < sel ? .46 : .3 - .012 * (e - sel)), u = noise(x + 300, y + 60, z + 300, 4, 53); if (u < seuil) continue; const air = voisins(x, z).filter(([a, d]) => !lire(a, y, d)); if (!air.length) continue; faits.push([x, y, z, h, u - seuil, air]); } });
	for (const [x, y, z, h, u, air] of faits) { const mou = noise(x + 300, y + 60, z + 300, 2.5, 59) > .77, k = noise(x + 300, y + 60, z + 300, 8, 61) > .5 ? 1 : 0; poser(x, y, z, mou ? MC('wet_sponge') : corail(k, touche(x, y, z))); compte[mou ? 'eponges' : 'morts']++; for (const [a, b, d] of air) if (!mou && !sobre && speck(x + d * 7, y + 60, z) < .34 && !lire(a, y, b)) poser(a, y, b, eventail(k, d)); }
	// dernier passage : rien de vivant hors de l'eau
	for (let x = -R; x <= R; x++) for (let z = -R; z <= R; z++) for (let y = -3; y < cime + 12; y++) { const s = STATES[lire(x, y, z)], m = s && /^=(tube|brain)_coral_block$/.exec(s.name); if (m && !touche(x, y, z)) poser(x, y, z, corail(CORAUX.indexOf(m[1]), false)); }
	console.log('fond de mer ' + JSON.stringify(compte));
}
/** Ce que la mer a laissé dans une barque perchée sur un toit : du sable, du corail blanchi, une éponge que le soleil a séchée. */
function cale(ou, w, y, R, g) {
	for (let t = -R + 1; t < R; t++) for (let l = -1; l <= 1; l++) { const [x, z] = ou(t, l), s = speck(x, 26, z); if (!t && !l || w.get(x, y + 1, z) || !plein(w.get(x, y, z)) || noise(x + 20, g, z + 20, 3, 67) < .45) continue; const k = g & 1; w.set(x, y + 1, z, s < .1 ? MC('sponge') : s < .5 ? corail(k, false) : s < .65 ? MC('sand') : branche(k, false, s < .8)); if (s > .1 && s < .4 && !w.get(x, y + 2, z)) w.set(x, y + 2, z, branche(1 - k, false)); }
}
