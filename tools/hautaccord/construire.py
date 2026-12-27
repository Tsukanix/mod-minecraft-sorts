"""Construit Hautaccord ou une ruine : python tools/hautaccord/construire.py [hautaccord|fauconniers|lames|macons|puisatiers|cavaliers] [--navigateur chemin]

Les blocs viennent du générateur en JavaScript (tools/architecture + ville.js, braseane.js, plan.js), exécuté sans fenêtre par
Edge ou Chrome. Ici, on les traduit en états de Minecraft (formes d'escalier, barrières, portes) et on écrit
src/main/resources/data/arcanum/hautaccord/ville.bin et lieux.json, que lit world/Hautaccord.java.
Demande numpy. Rien n'est envoyé sur Internet : le petit serveur n'écoute que ce portable.
"""
import gzip, json, struct, subprocess, sys, tempfile, threading, time, zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import numpy as np

RACINE = Path(__file__).resolve().parents[2]
LIEU = next((a for a in sys.argv[1:] if a in ('hautaccord', 'fauconniers', 'lames', 'macons', 'puisatiers', 'cavaliers', 'horlogers', 'eclusiers', 'vigies', 'geometres', 'juges', 'choristes', 'porteurs', 'avant_poste_0', 'avant_poste_1', 'avant_poste_2', 'siege')), 'hautaccord')
SORTIE = RACINE / 'src/main/resources/data/arcanum' / LIEU
SCRIPTS = ['architecture/moteur.js', 'architecture/batir.js', 'architecture/scenes.js', 'hautaccord/ville.js', 'hautaccord/braseane.js', 'hautaccord/fauconniers.js', 'hautaccord/liesse.js', 'hautaccord/lames.js', 'hautaccord/murval.js', 'hautaccord/macons.js', 'hautaccord/seve.js', 'hautaccord/ondelune.js', 'hautaccord/midi.js', 'hautaccord/puisatiers.js', 'hautaccord/fonddemer.js', 'hautaccord/eclusiers.js', 'hautaccord/vigies.js', 'hautaccord/brises.js', 'hautaccord/cavaliers.js', 'hautaccord/marge.js', 'hautaccord/juges.js', 'hautaccord/interieurs.js', 'hautaccord/blancveille.js', 'hautaccord/horlogers.js', 'hautaccord/colossie.js', 'hautaccord/geometres.js', 'hautaccord/cendreval.js', 'hautaccord/choristes.js', 'hautaccord/nom.js', 'hautaccord/porteurs.js', 'hautaccord/heritiers.js', 'hautaccord/plan.js']
NAVIGATEURS = [r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe', r'C:\Program Files\Google\Chrome\Application\chrome.exe', '/usr/bin/chromium']
SENS = ['north', 'east', 'south', 'west']
DX, DZ = [0, 1, 0, -1], [-1, 0, 1, 0]


def dessiner(navigateur):
    recu, fini = {}, threading.Event()

    class Page(BaseHTTPRequestHandler):
        def log_message(self, *a): pass

        def do_GET(self):
            if self.path == '/':
                corps = ('<meta charset=utf-8><script>onerror=(m,f,l)=>{fetch("/erreur",{method:"POST",body:m+" "+f+":"+l})};console.log=m=>fetch("/dit",{method:"POST",body:""+m})</script>'
                         + ''.join(f'<script src="/{s}"></script>' for s in SCRIPTS) + '<script>envoyer("' + LIEU + '").catch(e=>fetch("/erreur",{method:"POST",body:e.stack}))</script>').encode()
            else:
                f = RACINE / 'tools' / self.path.lstrip('/')
                corps = f.read_bytes() if self.path.lstrip('/') in SCRIPTS else b''
            self.send_response(200)
            self.send_header('Content-Type', 'text/javascript' if self.path.endswith('.js') else 'text/html')
            self.send_header('Content-Length', str(len(corps)))
            self.end_headers()
            self.wfile.write(corps)

        def do_POST(self):
            corps = self.rfile.read(int(self.headers['Content-Length']))
            if self.path == '/dit': print('  ' + corps.decode())
            else: recu.setdefault(self.path, corps)
            self.send_response(204)
            self.end_headers()
            if self.path in ('/blocs', '/erreur'): fini.set()

    serveur = ThreadingHTTPServer(('127.0.0.1', 0), Page)
    threading.Thread(target=serveur.serve_forever, daemon=True).start()
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profil:
        nav = subprocess.Popen([navigateur, '--headless=new', '--disable-gpu', '--no-first-run', f'--user-data-dir={profil}', '--js-flags=--max-old-space-size=8000',
                                f'http://127.0.0.1:{serveur.server_port}/'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        ok = fini.wait(600)
        nav.terminate()
        nav.wait(20)
        time.sleep(.5)
    serveur.shutdown()
    if not ok or '/erreur' in recu: sys.exit('Le dessin a échoué : ' + recu.get('/erreur', b'trop long').decode())
    plan = json.loads(recu['/plan'])
    n, h = plan['N'], plan['Y']
    return plan, np.frombuffer(gzip.decompress(recu['/blocs']), np.uint16).reshape(h, n, n)  # [y, z, x]


# ---------------------------------------------------------------- les noms
CUIVRE = {'cut_copper', 'exposed_cut_copper', 'weathered_cut_copper', 'oxidized_cut_copper', 'copper_block'}
CUBES = {'magma': 'magma_block', 'blue_glass': 'blue_stained_glass', 'cyan_glass': 'cyan_stained_glass', 'yellow_glass': 'yellow_stained_glass', 'farmland': 'farmland[moisture=7]', 'fire': 'magma_block',
         'cloth': 'purple_wool', 'cloth2': 'brown_wool', 'skin': 'air', 'gold_block': 'gold_block', 'iron_chain': 'iron_chain'}
COUPE = {'cut_sandstone': 'smooth_sandstone', 'chiseled_sandstone': 'smooth_sandstone', 'orange_terracotta': 'red_sandstone', 'terracotta': 'brick', 'red_terracotta': 'brick', 'white_terracotta': 'smooth_sandstone',
         'polished_basalt': 'polished_deepslate', 'basalt': 'polished_deepslate', 'quartz_bricks': 'quartz', 'quartz_pillar': 'quartz', 'white_concrete': 'smooth_quartz', 'calcite': 'smooth_quartz', 'bricks': 'brick',
         'gold_block': 'bamboo_mosaic', 'copper_block': 'waxed_cut_copper', 'deepslate_tiles': 'deepslate_tile', 'packed_mud': 'mud_brick', 'amethyst_block': 'purpur', 'bookshelf': 'oak', 'hay_block': 'bamboo'}
MURS = {'prismarine_bricks': 'prismarine', 'quartz_bricks': 'diorite', 'smooth_quartz': 'diorite', 'polished_andesite': 'andesite', 'smooth_sandstone': 'sandstone', 'cut_sandstone': 'sandstone', 'cobblestone': 'cobblestone'}


def cube(n):
    if n in CUBES: return CUBES[n]
    if n in CUIVRE: return 'waxed_' + n
    if n.endswith('_leaves'): return n + '[persistent=true,distance=7]'
    return n


def coupe(n):
    """Le nom de famille d'un escalier ou d'une dalle."""
    if n in COUPE: return COUPE[n]
    if n in CUIVRE: return 'waxed_' + n
    if n.endswith('_planks'): return n[:-7]
    if n.startswith('stripped_'): n = n[9:]
    if n.endswith('_wood'): return n[:-5]
    if n.endswith('_bricks') or n.endswith('_tiles'): return n[:-1]
    return n


def decor(n, forme, d, h):
    """L'état d'un bloc qui ne dépend pas de ses voisins ; None s'il faut les regarder."""
    if n.startswith('='): return n[1:]
    if '_bed/' in n:
        lit, bout = n.split('/')
        return f'{lit}[facing={SENS[d]},part={bout},occupied=false]'
    if forme == 'face':
        return {'anvil': f'anvil[facing={SENS[d]}]', 'barrel': f'barrel[facing={SENS[d]}]', 'ladder': f'ladder[facing={SENS[d]}]', 'grindstone': f'grindstone[face=floor,facing={SENS[d]}]', 'lectern': f'lectern[facing={SENS[d]}]',
                'chiseled_bookshelf': f'chiseled_bookshelf[facing={SENS[d]},slot_0_occupied=true,slot_1_occupied=true,slot_3_occupied=true,slot_4_occupied=true]', 'stonecutter': f'stonecutter[facing={SENS[d]}]',
                'loom': f'loom[facing={SENS[d]}]', 'oak_button': f'oak_button[face=wall,facing={SENS[d]},powered=false]', 'campfire': f'campfire[facing={SENS[d]},lit=true]'}.get(n, f'{n}[facing={SENS[d]}]')
    if forme == 'slab':
        return ('moss_block' if h else 'moss_carpet') if n == 'moss_block' else f"{coupe(n)}_slab[type={'top' if h else 'bottom'}]"
    if forme in ('legs', 'bust'): return 'air'
    if forme == 'hang': return n + '[hanging=true]' if 'lantern' in n and n != 'sea_lantern' else cube(n)
    if forme == 'lamp': return n + '[hanging=false]' if 'lantern' in n and n != 'sea_lantern' else cube(n)
    if forme == 'chain': return {'iron_chain': 'iron_chain[axis=y]', 'gold_block': 'lightning_rod[facing=up]', 'spruce_planks': 'spruce_fence'}.get(n, cube(n))
    if forme == 'candle': return 'fire' if n == 'fire' else 'candle[candles=3,lit=true]'
    if forme == 'carpet': return 'snow[layers=1]' if n == 'snow_block' else n.replace('_wool', '_carpet')
    if forme in ('flower', 'plant'): return 'wheat[age=7]' if n == 'wheat' else n
    if forme == 'plate' and n.endswith('leaves'): return f'vine[{SENS[d]}=true]'
    if forme in ('plate', 'flag', 'stair', 'fence', 'wall'): return None
    return cube(n)


def voisin(a, dy, d, k=1):
    """Le même tableau décalé : ce que voit chaque case dans la direction d (ou au-dessus)."""
    out = np.zeros_like(a)
    dx, dz = (DX[d] * k, DZ[d] * k) if d is not None else (0, 0)
    y, z, x = a.shape
    def paires(n, s): return (slice(max(0, -s), n - max(0, s)), slice(max(0, s), n - max(0, -s)))
    (ya, yb), (za, zb), (xa, xb) = paires(y, dy), paires(z, dz), paires(x, dx)
    out[ya, za, xa] = a[yb, zb, xb]
    return out


def traduire(plan, a):
    etats = plan['etats']
    n = len(etats)
    palette, numero = ['hors', 'air'], {'hors': 0, 'air': 1}

    def num(s):
        if s not in numero:
            numero[s] = len(palette)
            palette.append(s)
        return numero[s]

    c = plan['N'] // 2
    zz, xx = np.mgrid[0:plan['N'], 0:plan['N']] - c
    rayon = np.hypot(xx, zz)
    secteur = np.mod(np.rint((np.arctan2(zz, xx) + np.pi / 2) / (2 * np.pi) * 11), 11).astype(int)
    formes = np.array(['' if s is None else s[1] for s in etats])
    noms = np.array(['' if s is None else s[0] for s in etats])
    sens = np.array([0 if s is None else s[2] for s in etats], np.int8)
    haut = np.array([0 if s is None else int(s[3]) for s in etats], np.int8)
    lut = np.ones(n, np.int32)
    presents = np.unique(a)
    for i in presents:
        if i and etats[i] is not None:
            s = decor(*etats[i])
            lut[i] = -1 if s is None else num(s)
    out = lut[a]
    plein_lut = np.array([s is not None and s[1] == 'cube' and (not s[0].startswith('=') or s[0].endswith(('_coral_block', 'sponge'))) and 'glass' not in s[0] and s[0] != 'water' and s[0] != 'lava' and not s[0].endswith('leaves') for s in etats])
    plein = plein_lut[a]
    # les vitres éclairées : de vrais vitrages dans la tour et à Braséane, des vitres qui brillent ailleurs
    vitre = np.isin(a, np.nonzero(noms == 'lit_glass')[0])
    y, z, x = np.nonzero(vitre)
    r, s = rayon[z, x], secteur[z, x]
    out[y, z, x] = np.where(r < 40, num('yellow_stained_glass'), np.where((s == 2) & (r > 84), num('orange_stained_glass'), num('ochre_froglight')))
    F, S, H = formes[a], sens[a], haut[a]

    # escaliers : coins rentrants et sortants, comme le jeu les calcule
    esc = F == 'stair'
    y, z, x = np.nonzero(esc)
    f, h = S[y, z, x], H[y, z, x]
    def lire(t, yy, zz_, xx_, vide):
        ok = (xx_ >= 0) & (zz_ >= 0) & (xx_ < t.shape[2]) & (zz_ < t.shape[1])
        return np.where(ok, t[yy, np.clip(zz_, 0, t.shape[1] - 1), np.clip(xx_, 0, t.shape[2] - 1)], vide)
    ax, az = np.array(DX), np.array(DZ)
    def autre(d):
        zz_, xx_ = z + az[d], x + ax[d]
        return lire(esc, y, zz_, xx_, False), lire(S, y, zz_, xx_, 0), lire(H, y, zz_, xx_, 0)
    def libre(d):
        e, g, k = autre(d)
        return ~e | (g != f) | (k != h)
    forme = np.zeros(len(y), int)
    e, g, k = autre((f + 2) & 3)
    ok = e & (k == h) & ((g & 1) != (f & 1)) & libre(g)
    forme[ok] = np.where(g[ok] == ((f[ok] + 3) & 3), 1, 2)
    e, g, k = autre(f)
    ok = e & (k == h) & ((g & 1) != (f & 1)) & libre((g + 2) & 3)
    forme[ok] = np.where(g[ok] == ((f[ok] + 3) & 3), 3, 4)
    FORMES = ['straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right']
    cle = a[y, z, x].astype(np.int64) * 8 + forme
    u, inv = np.unique(cle, return_inverse=True)
    val = []
    for q in u:
        s = etats[q // 8]
        val.append(num('moss_block' if s[0] == 'moss_block' else f"{coupe(s[0])}_stairs[facing={SENS[s[2]]},half={'top' if s[3] else 'bottom'},shape={FORMES[q % 8]}]"))
    out[y, z, x] = np.array(val)[inv]

    # barrières et murets : ils se tiennent aux voisins
    barre = np.array([s is not None and s[0] == '=iron_bars' for s in etats])[a]
    for genre in ('fence', 'wall', 'bars'):
        cases = barre if genre == 'bars' else F == genre
        tient = cases | plein | (barre if genre == 'wall' else False)
        y, z, x = np.nonzero(cases)
        lien = [lire(tient, y, z + DZ[d], x + DX[d], False) for d in range(4)]
        sur = np.zeros(len(y), bool)
        m = y + 1 < a.shape[0]
        sur[m] = a[y[m] + 1, z[m], x[m]] != 0
        cle = a[y, z, x].astype(np.int64) * 64 + sum(l.astype(np.int64) << d for d, l in enumerate(lien)) + (sur.astype(np.int64) << 4)
        u, inv = np.unique(cle, return_inverse=True)
        val = []
        for q in u:
            s, bits, dessus = etats[q // 64], q & 15, q >> 4 & 1
            if genre == 'wall':
                bas = 'tall' if dessus else 'low'
                poteau = dessus or bits not in (5, 10)
                val.append(num(f"{MURS.get(s[0], coupe(s[0]))}_wall[up={str(bool(poteau)).lower()}," + ','.join(f"{SENS[d]}={bas if bits >> d & 1 else 'none'}" for d in range(4)) + ']'))
            else:
                nom = 'iron_bars' if genre == 'bars' else coupe(s[0]) + '_fence'
                val.append(num(nom + '[' + ','.join(f"{SENS[d]}={'true' if bits >> d & 1 else 'false'}" for d in range(4)) + ']'))
        if len(u): out[y, z, x] = np.array(val)[inv]

    # panneaux de bois : une vraie porte quand on peut passer derrière, sinon un volet
    bois = (F == 'plate') & (out < 0)
    portes = 0
    ys, zs, xs = np.nonzero(bois)
    fait = np.zeros_like(bois)
    for y, z, x in zip(ys, zs, xs):
        if fait[y, z, x]: continue
        s = etats[a[y, z, x]]
        d, nom = s[2], coupe(s[0])
        dessus, dessous = bois[y + 1, z, x], bois[y - 1, z, x]
        derriere = plein[y, z + DZ[d], x + DX[d]] or vitre[y, z + DZ[d], x + DX[d]]
        if dessus and not dessous and not bois[y + 2, z, x] and plein[y - 1, z, x] and not derriere and s[0].endswith('_planks'):
            for k, moitie in ((0, 'lower'), (1, 'upper')):
                out[y + k, z, x] = num(f'{nom}_door[facing={SENS[(d + 2) & 3]},half={moitie},hinge=left]')
                fait[y + k, z, x] = True
            portes += 1
        else:
            volet = nom if s[0].endswith(('_planks', '_log', '_wood')) else 'spruce'
            out[y, z, x] = num(f'{volet}_trapdoor[facing={SENS[(d + 2) & 3]},open=true,half=bottom]')
    print('  portes :', portes)

    # étoffes : pleines quand elles pendent, posées à plat dans une guirlande
    y, z, x = np.nonzero(F == 'flag')
    for q, w, e in zip(y, z, x):
        s = etats[a[q, w, e]]
        long = F[q - 1, w, e] == 'flag' or F[q + 1, w, e] == 'flag'
        out[q, w, e] = num(s[0] if long else s[0].replace('_wool', '_carpet'))
    assert out.min() >= 0, sorted({tuple(etats[i]) for i in np.unique(a[out < 0])})
    out[:, rayon > plan['rayon']] = 0
    # ne garder que ce qui sert : « hors » reste le numéro 0
    sert, serre = np.unique(np.append(out.ravel(), 0), return_inverse=True)
    return [palette[i] for i in sert], serre[:-1].reshape(out.shape)


def varint(n):
    b = bytearray()
    while n > 127:
        b.append(n & 127 | 128)
        n >>= 7
    b.append(n)
    return bytes(b)


def ecrire(plan, palette, t):
    c, n, h = plan['N'] // 2, plan['N'], plan['Y']
    blocs = []
    for cx in range(-c // 16 - 1, c // 16 + 1):
        for cz in range(-c // 16 - 1, c // 16 + 1):
            x0, z0 = cx * 16 + c, cz * 16 + c
            morceau = np.zeros((16, 16, h), np.int32)  # [x, z, y]
            xa, xb, za, zb = max(0, x0), min(n, x0 + 16), max(0, z0), min(n, z0 + 16)
            if xa >= xb or za >= zb: continue
            morceau[xa - x0:xb - x0, za - z0:zb - z0] = t[:, za:zb, xa:xb].transpose(2, 1, 0)
            if not morceau.any(): continue
            v = morceau.ravel()
            coupes = np.flatnonzero(np.diff(v)) + 1
            debuts = np.concatenate(([0], coupes))
            longueurs = np.diff(np.concatenate((debuts, [len(v)])))
            brut = b''.join(varint(int(l)) + varint(int(v[d])) for d, l in zip(debuts, longueurs))
            blocs.append((cx, cz, zlib.compress(brut, 9)))
    SORTIE.mkdir(parents=True, exist_ok=True)
    with open(SORTIE / 'ville.bin', 'wb') as f:
        f.write(struct.pack('>iii', plan['G'], h, len(palette)))
        for s in palette:
            nom = s if ':' in s.split('[')[0] or s == 'hors' else 'minecraft:' + s
            f.write(struct.pack('>H', len(nom)) + nom.encode())
        f.write(struct.pack('>i', len(blocs)))
        for cx, cz, b in blocs: f.write(struct.pack('>bbi', cx, cz, len(b)) + b)
    (SORTIE / 'lieux.json').write_text(json.dumps({'lieux': plan['lieux'], 'lampes': plan['lampes']}, separators=(',', ':')), encoding='utf-8')
    print(f"  {len(blocs)} tronçons, {len(palette)} états, {(SORTIE / 'ville.bin').stat().st_size / 1e6:.1f} Mo")


def main():
    debut = time.time()
    nav = sys.argv[sys.argv.index('--navigateur') + 1] if '--navigateur' in sys.argv else next(x for x in NAVIGATEURS if Path(x).exists())
    plan, a = dessiner(nav)
    print(f'  dessiné en {time.time() - debut:.0f} s')
    palette, t = traduire(plan, a)
    ecrire(plan, palette, t)
    print(f'{LIEU} en {time.time() - debut:.0f} s')


if __name__ == '__main__':
    main()
