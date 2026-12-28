"""Les signes des arbres de compétences (touche K), posés sur les objets du jeu. Lancer depuis tools/textures : python competences.py
Deux sortes : les pastilles (7 x 7 et leur contour, dans un coin) et les gestes (16 x 16, derrière l'objet ou seuls).
Quelle compétence montre quoi : src/main/resources/assets/arcanum/skill_icons.json."""
import math, os
from PIL import Image

OUT = '../../src/main/resources/assets/arcanum/textures/gui/sprites/skill'
BORD = (0x17, 0x12, 0x1C, 255)
TONS = dict(W=0xFFFFFF, g=0x6EE05A, G=0x2F8F2C, y=0xFFE066, o=0xF59A2C, O=0xB85A12, r=0xF0504A, R=0x99201F, b=0x55A8FF, B=0x2459B8, c=0x9CF3FF, C=0x3FB6CF,
    p=0xD08CFF, P=0x8038CC, s=0xD2D7DE, S=0x7C838F, k=0x17121C, K=0x3A3344, n=0x8A5A2E, N=0x5A3818, t=0xDDA871, f=0x6CB054, F=0x3D7230, e=0x9A9AA0, E=0x6B6B72)

def rvb(c): h = TONS[c]; return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)

# --- les pastilles : 7 x 7 -------------------------------------------------------------------------------------------------
PASTILLES = {
    'plus': '..ggg..|..gWg..|gggWggg|gWWWWWg|GggWggG|..gWg..|..GGG..',                     # un coup, un objet de plus
    'less': '.......|.......|ggggggg|gWWWWWg|GGGGGGG|.......|.......',                     # coûte moins
    'two': '.......|b.b.WW.|b.b...W|.b...W.|b.b.W..|b.b.WWW|.......',                      # deux fois
    'three': '.......|b.b.WW.|b.b...W|.b...W.|b.b...W|b.b.WW.|.......',
    'four': '.......|b.b.W.W|b.b.W.W|.b..WWW|b.b...W|b.b...W|.......',
    'five': '.......|b.b.WWW|b.b.W..|.b..WW.|b.b...W|b.b.WW.|.......',
    'loop': '..ggg.g|.g...gg|g...ggg|g......|g.....g|.g...g.|..ggg..',                     # la suite repart
    'rune': '...p...|..pWp..|.pW.Wp.|pW.p.Wp|.PW.WP.|..PWP..|...P...',                     # le sort lancé en dernier coup
    'element': '...y...|..yoy..|.coobb.|ccorbbb|cWcrbWb|.CcRbB.|..CPB..',                  # l'élément du sort infusé
    'clock': '..yyy..|.yWkWy.|yWWkWWy|yWWkkWy|yWWWWWy|.yWWWy.|..OOO..',                    # dure plus longtemps
    'mana': '...c...|..cb...|..bbb..|.bWbbb.|.bWbbB.|.bbbBB.|..BBB..',                     # rend de la mana
    'shield': 'nnnsnnn|ntttttn|nttsttn|nttsttn|NtttttN|.NttnN.|..NNN..',                  # parer, bloquer, protéger
    'boot': '.nnn...|.ntn...|.ntn...|.nttn..|.ntttnn|.nttttn|.NNNNNN',                     # se déplacer, esquiver
    'far': '...y...|...yy..|yyyyyy.|yWWWWWy|OOOOOO.|...OO..|...O...',                      # plus loin
    'wide': '.......|.y...y.|yy...yy|yWWWWWy|OO...OO|.O...O.|.......',                     # plus large
    'back': '..c....|.cc....|cWWWWW.|.cc...W|..c...W|......W|..WWWW.',                     # revient, rend
    'behind': '..www..|.w...w.|w.....w|......w|...r..w|..rr.w.|.rrrw..'.replace('w', 'W'), # passer derrière
    'turn': '....y..|....yy.|.yyyyyy|yW..yy.|yW..y..|yW.....|yW.....',                     # changer de direction
    'stun': '.y...y.|yWy.yWy|.y...y.|.......|...y...|..yWy..|...y...',                     # étourdir
    'push': '.......|r..r...|rr.rr..|.rW.rW.|rr.rr..|r..r...|.......',                     # repousser
    'speed': '...yy..|..yy...|.yyy...|yyyyyy.|..OyO..|..yO...|.yO....',                    # plus vite
    'up': '...g...|..gWg..|.gWWWg.|ggGWGgg|...W...|...g...|...G...',                      # bondir, grandir
    'down': '...r...|...r...|...W...|rrRWRrr|.rWWWr.|..rWr..|...r...',                     # tomber
    'might': '...r...|..rWr..|.rW.Wr.|rW.r.Wr|..rWr..|.rW.Wr.|rR...Rr',                    # frappe plus fort
    'weak': 's......|ss.....|.ss..r.|..ss.r.|...s.r.|...rrrr|....rr.',                     # frappe moins fort
    'crack': 'nnn.nnn|ntt.ttn|nt.ttsn|ntt.stn|Nttt.tN|.Nt.tN.|..N.N..',                    # casser la garde
    'target': '..rrr..|.r.W.r.|r..W..r|rWWrWWr|r..W..r|.r.W.r.|..rrr..',                   # la cible
    'foe': 'fffffff|fFffFff|fffffff|fkkfkkf|ffffFff|fFFFFff|FFFFFFF',                      # un ennemi
    'foes': '.......|fff.fff|kfk.kfk|fff.fff|fkf.fkf|FFF.FFF|.......',                     # plusieurs ennemis
    'friends': '.tttt..|.BtBt..|.tnnt..|ttt.ttt|BtB.BtB|ttt.ttt|nnn.nnn',                  # les alliés
    'skull': '.WWWWW.|WWWWWWW|WkkWkkW|WkkWkkW|.WWkWW.|.WWWWW.|.s.s.s.',                    # vaincre
    'spark': '...y...|.o.y.o.|..yWy..|yyWWWyy|..yWy..|.o.y.o.|...y...',                    # une réaction, un choc
    'boom': 'o..o..o|.oyoyo.|.yWWWyo|oyWWWy.|.yWWWyo|.oyoyo.|o..o..o',                     # éclate
    'pin': '...r...|..rrr..|..rWr..|..rrr..|...s...|...s...|...S...',                      # planté, ancré, marqué sur la carte
    'eye': '.......|..WWW..|.WCkCW.|WWkkkWW|.WCkCW.|..WWW..|.......',                      # voir
    'note': '...yyy.|...yOy.|...y..y|...y...|.yyy...|yyyy...|.yy....',                     # entendre
    'chance': 'WWWWWWW|WkWWWkW|WWWWWWW|WWWkWWW|WWWWWWW|WkWWWkW|sssssss',                   # de temps en temps
    'sun': 'y..y..y|.yyyyy.|.yWWyy.|yyWyyoy|.yyyoo.|.yyooo.|y..o..y',                     # une fois par jour
    'stop': '..rrr..|.r...r.|r.r...r|r..r..r|r...r.r|.r...r.|..rrr..',                      # retenu, empêché
    'world': '..PPP..|.PpppP.|PpWppPP|PppWppP|PpppWpP|.PpppP.|..PPP..',                    # venu d'un autre monde
    'wing': '.....WW|...WWWs|.WWWWs.|WWWWs..|.sWWWs.|..sWs..|...s...',                     # en l'air
    'shadow': '..kkk..|.kKKKk.|.kpKpk.|.kKKKk.|kKKKKKk|kKKKKKk|kk.k.kk',                  # une ombre
    'crown': '.......|y..y..y|yy.y.yy|yyyyyyy|yryyyry|OOOOOOO|.......',                    # une légende, un chef-d'œuvre
    'gem': '..ccc..|.cWWcC.|cWcccCC|ccccCCC|.cccCC.|..cCC..|...C...',                      # une trouvaille
    'flame': '...r...|..rr.r.|.rorrr.|rroyorr|royyyor|royWyor|.royor.',
}

# --- les gestes : 16 x 16 ---------------------------------------------------------------------------------------------------
class Geste:
    def __init__(self): self.im = Image.new('RGBA', (16, 16)); self.p = self.im.load()
    def pt(self, x, y, c):
        x, y = math.floor(x), math.floor(y)
        if 0 <= x < 16 and 0 <= y < 16: self.p[x, y] = rvb(c)
        return self
    def ligne(self, x0, y0, x1, y1, tons):
        """Un trait d'un pixel ; les couleurs se suivent du départ à l'arrivée."""
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1): self.pt(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), tons[min(i * len(tons) // (n + 1), len(tons) - 1)])
        return self
    def arc(self, cx, cy, r, a0, a1, tons, ry=None):
        """Un arc d'ellipse, angles en degrés (0 à droite, 90 en bas)."""
        n = max(8, int(abs(a1 - a0) / 3)); 
        for i in range(n + 1):
            a = math.radians(a0 + (a1 - a0) * i / n)
            self.pt(cx + r * math.cos(a) + .5, cy + (ry or r) * math.sin(a) + .5, tons[min(i * len(tons) // (n + 1), len(tons) - 1)])
        return self
    def pose(self, dessin, x=0, y=0):
        for j, l in enumerate(dessin.split('|')):
            for i, c in enumerate(l):
                if c in TONS: self.pt(x + i, y + j, c)
        return self
    def bord(self):
        """Le contour sombre des objets du jeu."""
        plein = {(x, y) for x in range(16) for y in range(16) if self.p[x, y][3]}
        for x, y in plein:
            for i, j in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= i < 16 and 0 <= j < 16 and (i, j) not in plein: self.p[i, j] = BORD
        return self

FLECHE = '.....WW|....WWW|...n.WW|..n....|sn.....|ss.....|.......'                      # une petite flèche vers le haut à droite
ENNEMI = 'ffff|kffk|ffff|FFFF'
BLOC = 'eeee|eeeE|eeEE|EEEE'

def coupes(n, tons='SsWW'):
    """n coupes en croissant autour de la main (en bas à gauche) : on compte les coups."""
    g = Geste()
    for i in range(n): r = 15 - i * 3; g.arc(0, 15, r, -74, -2, tons); g.arc(0, 15, r - 1, -58, -22, 'W')
    return g

def estocs(n):
    """n traits de vitesse, dans l'axe de l'arme."""
    g = Geste()
    for x, y, l in ((1, 8, 6), (8, 14, 6), (4, 6, 4), (10, 11, 4), (0, 4, 3))[:n]: g.ligne(x, y, x + l, y - l, 'SsW')
    return g

def eventail(n):
    g = Geste()
    for a in ([-38, 0, 38] if n == 3 else [-56, -28, 0, 28, 56]):
        a = math.radians(a); x, y = 1 + 12 * math.cos(a), 7 + 9 * math.sin(a)
        g.ligne(1, 7, round(x), round(y), 'nnt'); g.pt(round(x), round(y), 'W').pt(round(x) + 1, round(y), 'W').pt(round(x), round(y) + 1, 's')
    return g.bord()

def fleches(n):
    g = Geste()
    for x, y in ((0, 0), (8, 3), (2, 8), (8, 9), (5, 4))[:n]: g.pose(FLECHE, x, y)
    return g.bord()

def traits(n):
    """n traits de baguette, avec leur traîne."""
    g = Geste()
    for x, y in ((9, 1), (10, 6), (9, 11), (4, 3), (4, 9))[:n]: g.ligne(max(0, x - 5), y + 1, x, y + 1, 'PPp').pose('.p.|pWp|.p.', x, y)
    return g.bord()

def onde(tons='yyW', cx=2, cy=13):
    g = Geste()
    for r in (4, 8, 12): g.arc(cx, cy, r, -80, -10, tons)
    return g

def grille(a, b):
    g = Geste()
    for i in range(3):
        for j in range(3): g.pose(f'{a}{a}{a}{a}|{a}{a}{a}{b}|{a}{a}{b}{b}|{a}{b}{b}{b}', 1 + i * 5, 1 + j * 5)
    return g.bord()

def arbre():
    return Geste().pose('...ffff...|.ffFffff..|fffffFfff.|ffFffffFff|fffFfffFff|.ffffFfff.|..FFnnFF..|....nN....|....nN....|....nN....|...nnNN...', 3, 1)

def choc(): return Geste().arc(8, 13, 7, 180, 360, 'yWWy', 3).arc(8, 13, 4, 180, 360, 'yWy', 2).ligne(0, 14, 15, 14, 'oyyo').pt(2, 9, 'y').pt(13, 9, 'y').pt(5, 7, 'o').pt(10, 7, 'o')
def sol(): return Geste().arc(8, 11, 7, 0, 360, 'obcp', 3).arc(8, 11, 4, 0, 360, 'yyo', 1.5)

LAME = 'W......|cW.....|.cWc...|..cWc..|...cWc.|....cW.'

GESTES = {
    'slash2': lambda: coupes(2), 'slash3': lambda: coupes(3), 'slash4': lambda: coupes(4), 'sweep': lambda: coupes(2, 'yyWW'),
    'thrust': lambda: estocs(2), 'thrust3': lambda: estocs(3), 'stab5': lambda: estocs(5),
    'rush': lambda: Geste().ligne(0, 3, 6, 3, 'SsW').ligne(0, 7, 3, 7, 'Ss').ligne(0, 11, 5, 11, 'SsW').ligne(1, 14, 8, 14, 'SsW').ligne(1, 0, 8, 0, 'SsW'),
    'trail': lambda: Geste().ligne(0, 9, 7, 2, 'rooyy').ligne(0, 12, 4, 8, 'bbc').ligne(4, 15, 13, 6, 'bbccW').ligne(7, 15, 12, 10, 'pp').ligne(0, 6, 5, 1, 'ro'),
    'dash': lambda: Geste().ligne(0, 7, 15, 7, 'SsWWWWs').ligne(2, 8, 13, 8, 'SrrrrS').ligne(0, 11, 5, 11, 'Ss').ligne(9, 4, 15, 4, 'sS'),
    'ring': lambda: Geste().arc(8, 8, 7, 0, 360, 'SsWWsSSsWWs', 7).arc(8, 8, 5, 20, 150, 'SsW').arc(8, 8, 5, 200, 330, 'SsW'),
    'spin': lambda: Geste().arc(7, 8, 7, 100, 260, 'SsW').arc(8, 7, 7, -80, 80, 'SsW'),
    'shock': choc, 'zone': sol,
    'cone': lambda: Geste().arc(1, 14, 6, -90, 0, 'royb').arc(1, 14, 10, -90, 0, 'rroyycbb').arc(1, 14, 14, -88, -2, 'rroyyccbb'),
    'comet': lambda: Geste().ligne(0, 12, 9, 3, 'RroyW').ligne(0, 15, 11, 4, 'RroyyW').ligne(3, 15, 12, 6, 'RroyW').ligne(0, 9, 7, 2, 'Rro').ligne(6, 15, 12, 9, 'Rro'),
    'meteor': lambda: Geste().ligne(1, 0, 6, 8, 'Rroy').ligne(4, 0, 7, 7, 'Rroy').ligne(8, 0, 8, 7, 'Rroy').ligne(12, 0, 9, 7, 'Rroy').ligne(15, 0, 10, 8, 'Rroy').arc(8, 13, 7, 180, 360, 'pocboc', 3).ligne(1, 14, 15, 14, 'pocboc'),
    'tornado': lambda: Geste().arc(8, 2, 7, 0, 360, 'sWcs', 2).arc(8, 6, 5, 0, 360, 'Wscy', 1.6).arc(8, 10, 4, 0, 360, 'sWos', 1.3).arc(7, 13, 2, 0, 360, 'Wsr', 1),
    'wall': lambda: Geste().pose('r.o.y.c.b.p|rooyyccbbpp|RroyycCbBpP|RroyycCbBpP|RrOoyCCbBpP|RROoyCCBBPP', 3, 9).bord(),
    'arrows3': lambda: fleches(3), 'arrows5': lambda: fleches(5), 'fan3': lambda: eventail(3), 'fan5': lambda: eventail(5),
    'bolts3': lambda: traits(3), 'bolts5': lambda: traits(5),
    'ground_arrow': lambda: Geste().arc(8, 12, 7, 0, 360, 'yyo', 3).arc(8, 12, 4, 0, 360, 'yo', 1.5).pose('ss.ss|.sns.|..n..|..n..|..n..|..n..|..n..|.WWW.|.WWW.|..W..', 6, 2),
    'rain': lambda: Geste().arc(8, 13, 7, 0, 360, 'rycbp', 2).pose('s.s|.r.|.r.|.r.|WWW|.W.', 1, 3).pose('s.s|.y.|.y.|.y.|.y.|WWW|.W.', 6, 5).pose('s.s|.b.|.b.|.b.|WWW|.W.', 12, 2).pose('s|c|c|W', 10, 0),
    'pierce': lambda: Geste().ligne(0, 8, 12, 8, 'Scccc').ligne(0, 7, 11, 7, 'SsWWW').ligne(0, 9, 11, 9, 'Sss').pose('W...|WWs.|WWWs|WWs.|W...', 12, 6).pose('EeE|eeE|eeE|...|...|...|eeE|eeE|eEE', 3, 3).pose('EeE|eeE|eeE|...|...|...|eeE|eeE|eEE', 8, 3),
    'sonar': lambda: Geste().arc(8, 8, 7, 0, 360, 'cC').arc(8, 8, 4, 0, 360, 'Wc'),
    'vein': lambda: Geste().pose('eeeee|eCceE|ecWcE|eEcCE|EEEEE', 0, 0).pose('eeeee|eCceE|ecWcE|eEcCE|EEEEE', 5, 5).pose('eeeee|eCceE|ecWcE|eEcCE|EEEEE', 10, 1).pose('eeeee|eCceE|ecWcE|eEcCE|EEEEE', 1, 10).bord(),
    'grid_stone': lambda: grille('e', 'E'), 'grid_dirt': lambda: grille('n', 'N'),
    'tunnel': lambda: Geste().pose('eeeeEeeeeEeeeeE|eeeEEeeeEEeeeEE|eekkkkkkkkkkkee|eekkkkkkkkkkkeE|EEkkKKKKKKKkkEE|eekkKeeeeeKkkee|eekkKeeeEEKkkeE|eekkKeeEEEKkkEE|EEkkKKKKKKKkkEE|eekkkkkkkkkkkee|eekkkkkkkkkkkeE|eeeeEeeeeEeeeeE|EEEEEEEEEEEEEEE', 0, 1),
    'tree': lambda: arbre().bord(),
    'tree_fall': lambda: Geste().pose('...........fff.|.........fffFff|.......nnfFffff|.....nnNNfffFff|...nnNN..ffFff.|..nNN.....fff..', 0, 5).pose('nN|nN', 0, 11).ligne(0, 14, 15, 14, 'GgG').arc(3, 11, 9, -95, -45, 'yyW').bord(),
    'trunks': lambda: Geste().pose('nNnnNNnN|nNnnNNnN|nnnnNNnN|nNnnNNNN|nNnnnNnN|nNnnNNnN|nNnnNNnN|nnNnNNnN|nNnnNNnN|nNnnNNnN|nNnnNNnN', 4, 4).pose('.ffFfffFff.|ffffFfffFff|FffFffFfffF|.Ff.....fF.', 2, 0).bord(),
    'flat': lambda: Geste().pose('nNn........nnN', 1, 3).pose('ggggGggggGgggg|nnnnnnnNnnnnnn|nnNnnnnnnnnNnn|nnnnnNnnnnnnnn', 1, 11).pose('...y...|...y...|.yyyyy.|..yyy..|...y...', 5, 4).ligne(1, 9, 14, 9, 'W').bord(),
    'trench': lambda: Geste().pose('ggggGg.........|nnnnnnN.....Ngg|nnNnnnnkkkkknnn|nnnnnNnkkkkknNn|nnnnnnnkkkkknnn|nNnnnnnkkkkknnn|nnnnNnnnnnnnnnn', 0, 8).pose('...y..|yyyyy.|yWWWWy|OOOOO.|...O..', 7, 2).bord(),
    'old_ring': lambda: Geste().arc(8, 10, 5, 0, 360, 'OOyyyo').arc(8, 10, 4, 0, 360, 'yOOoy').pose('.ccc.|cWccC|.cCC.|..C..', 6, 1).bord(),
    'mana_well': lambda: Geste().pose('......cc......|......cb......|.....cbbb.....|....cbbbbb....|...ccbbbbbb...|..ccWbbbbbbb..|..cWWbbbbbbB..|.ccWbbbbbbbbB.|.cbWbbbbbbbBB.|.cbbbbbbbbbBB.|..bbbbbbbBBB..|...bbbbBBBB...|.....BBBB.....', 1, 1).bord(),
    # les sortilèges des armes
    'returning_edge': lambda: Geste().ligne(2, 12, 11, 3, 'CcWWW').ligne(3, 12, 12, 3, 'CccW').ligne(3, 13, 12, 4, 'CCcc').pose('WW|WW', 12, 2).pose('C...|CC..|.CC.|..CC', 0, 11).arc(8, 8, 7, 30, 130, 'yyy').pose('..y|.yy|yyy', 1, 9).bord(),
    'split_echo': lambda: Geste().arc(4, 12, 12, -88, -2, 'Ppp').arc(4, 12, 9, -88, -2, 'pcc').arc(4, 12, 6, -88, -2, 'cWc').bord(),
    'far_point': lambda: Geste().pose('ffff|kffk|fFFf|FFFF', 1, 3).pose('ffff|kffk|fFFf|FFFF', 6, 7).ligne(0, 15, 14, 1, 'nnttccccWWWW').ligne(1, 15, 14, 2, 'NNnnCCCcccc').pose('.WWW|..WW|...W', 12, 0).bord(),
    'heavy_sky': lambda: Geste().pose('.SSSS...SSS..|SssssSSSsssSS|SSSSSSSSSSSSS', 1, 0).pose(ENNEMI, 2, 6).pose(ENNEMI, 10, 6).pose('..r..|..r..|.rrr.|..r..', 1, 11).pose('..r..|..r..|.rrr.|..r..', 9, 11).ligne(0, 15, 15, 15, 'eE').bord(),
    'drowned_anchor': lambda: Geste().arc(8, 11, 7, 0, 300, 'BbbcW', 3.4).arc(8, 11, 4, 30, 330, 'Bbc', 1.8).pose('C.C.C|c.c.c|ccccc|..C..|..C..|..C..|..c..|..C..|..c..', 6, 1),
    'echo_arrow': lambda: Geste().pose(FLECHE.replace('W', 'P').replace('n', 'P').replace('s', 'P'), 0, 8).pose(FLECHE.replace('W', 'p').replace('n', 'p').replace('s', 'P'), 4, 4).pose(FLECHE, 8, 0).bord(),
    'buried_star': lambda: Geste().pose('ggggGgggGggggGgg|nnnnnnnnnnnnnnnn|nnnnnnnynnnnNnnn|nNnnnnyyynnnnnnn|nnnnyyyWyyynnnNn|nnnnnyWWWynnnnnn|nnnnnnyWynnnnnnn|nnNnnyyyyynnnnnn|nnnnnynnnynnNnnn|nnnnnnnnnnnnnnnn', 0, 6).ligne(7, 0, 7, 4, 'SsW').ligne(5, 5, 9, 5, 'yWy'),
    'falling_gate': lambda: Geste().pose('..yy..|yyyyyy|.sWsS.|.sWsS.|.sWsS.|.sWsS.|.sWsS.|.sWsS.|.sWsS.|.sWsS.|.sWS..|..sS..|...S..', 5, 0).arc(8, 14, 7, 180, 360, 'yWWy', 3).ligne(0, 14, 15, 14, 'eE').bord(),
    'silent_draw': lambda: Geste().pose('..ffffff..|.ffffffff.|.fkkffkkf.', 3, 2).pose('.ffFFFFff.|.ffffffff.|..FFFFFF..', 4, 9).ligne(0, 9, 15, 5, 'RrWWWrR').ligne(0, 8, 15, 4, 'RrrrrR').pose('.yyy.|yWkWy|yWkky|yWWWy|.yyy.', 11, 11),
    'pinned_shadow': lambda: Geste().pose('...KKKK...|..KKKKKK..|..KpKKpK..|...KKKK...|.KKKKKKKK.|KKKKKKKKKK|KK.KKKK.KK|...K..K...|..KK..KK..', 3, 6).pose('.yy.|.nn.|yyyy|.sW.|.sW.|.sW.|.sW.|..W.', 6, 0).bord(),
    'quake_line': lambda: Geste().pose('ggGgggGggggGgggg|nnnnnnnnnnnnnnnn|nnNnnnnnnnnnnNnn|nnnnnnnnnnnnnnnn|nnnnnNnnnnnNnnnn|nNnnnnnnnnnnnnnn|nnnnnnnnNnnnnnnn', 0, 9).pose('y......y......|oy....oyo...oy|.oy..oy.oy.oy.|..oyoy...ooy..|...oo.....o...', 1, 10).pose(ENNEMI, 9, 3).pose('gggg|nnnn|nNnn', 2, 3).pose('gg|nn', 6, 0).bord(),
    'swallow_flight': lambda: Geste().pose('BB.........|bBBB....BB.|.bbBBB.BBBo|...bbBBBrW.|.....BBBWW.|..BBBBbW...|BBB..bB....|.....bB....|.....B.....', 2, 1).arc(9, 8, 6, 20, 150, 'yyy').pose('y..|yy.|yyy', 2, 11).bord(),
    'star_road': lambda: Geste().ligne(0, 15, 14, 1, 'PpbcW').ligne(2, 15, 15, 2, 'PpbcW').ligne(0, 13, 12, 1, 'PpbcW').pose('.y.|yWy|.y.', 1, 4).pose('.y.|yWy|.y.', 11, 9).pose('.y.|yWy|.y.', 5, 7).pose('..y..|..y..|yyWyy|.yyy.|.y.y.', 10, 0).bord(),
    'skipping_spark': lambda: Geste().pose(ENNEMI, 0, 11).pose(ENNEMI, 6, 11).pose(ENNEMI, 12, 11).arc(5, 11, 3, 180, 360, 'pWp', 6).arc(11, 11, 3, 180, 360, 'pWy', 8).pose('.y.|yWy|.y.', 12, 5).bord(),
    'full_return': lambda: Geste().pose('nnnsnn|nttstn|nttstn|nttstn|nttstn|nttstn|.NtsN.|..NN..', 0, 4).arc(5, 8, 4, -60, 60, 'yWy').arc(5, 8, 7, -60, 60, 'oyWyo').arc(5, 8, 10, -48, 48, 'royWyor').bord(),
}

def pastille(dessin):
    im = Image.new('RGBA', (9, 9)); lignes = dessin.split('|')
    assert len(lignes) == 7 and all(len(l) == 7 for l in lignes), dessin
    plein = {(i + 1, j + 1): c for j, l in enumerate(lignes) for i, c in enumerate(l) if c != '.'}
    for x, y in plein:                                                # contour sombre, coins compris : lisible sur n'importe quel objet
        for i in (-1, 0, 1):
            for j in (-1, 0, 1): im.putpixel((x + i, y + j), BORD)
    for p, c in plein.items(): im.putpixel(p, rvb(c))
    return im

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for nom, d in PASTILLES.items(): pastille(d).save(f'{OUT}/sign_{nom}.png')
    for nom, f in GESTES.items(): f().im.save(f'{OUT}/move_{nom}.png')
    print(len(PASTILLES), 'pastilles,', len(GESTES), 'gestes')
