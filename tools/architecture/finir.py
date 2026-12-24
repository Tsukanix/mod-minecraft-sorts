"""Réduit et légende les rendus de rendre.mjs, puis les range dans docs/images/architecture.

    python3 finir.py [dossier des rendus] [dossier de sortie]      (demande Pillow)
"""
import pathlib, sys
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

SRC = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '/tmp/architecture')
OUT = pathlib.Path(sys.argv[2] if len(sys.argv) > 2 else pathlib.Path(__file__).parents[2] / 'docs/images/architecture')
W = 1600
# cadre gardé, en fractions de l'image : gauche, haut, droite, bas
CADRE = {'avantapres': (.17, .22, .87, .80), 'recette': (0, .2, 1, .72), 'murs': (0, .25, 1, .70), 'echelle': (0, .04, 1, .97)}
# légendes : centre en fraction de l'image d'origine, texte
TEXTE = {
    'echelle': [(.12, 'Maison'), (.226, 'Demeure'), (.392, 'Monument'), (.583, 'Grand monument'), (.80, 'Merveille')],
    'avantapres': [(.325, 'Refusé'), (.655, 'Accepté')],
    'recette': [(.14, '1. Masse'), (.32, '2. Ossature'), (.505, '3. Profondeur'), (.69, '4. Toit'), (.865, '5. Vie')],
    'murs': [(.155, 'Plat'), (.385, 'Bruit au hasard'), (.625, 'Trois plans'), (.87, 'Trois âges et couture')],
}

def police(taille):
    for p in ('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 'DejaVuSans-Bold.ttf', 'arialbd.ttf'):
        try: return ImageFont.truetype(p, taille)
        except OSError: pass
    return ImageFont.load_default(taille)

OUT.mkdir(parents=True, exist_ok=True)
for f in sorted(SRC.glob('*.png')):
    im = Image.open(f).convert('RGB'); w, h = im.size
    g, t, d, b = CADRE.get(f.stem, (0, 0, 1, 1))
    im = im.crop((int(g * w), int(t * h), int(d * w), int(b * h)))
    im = im.resize((W, round(W * im.height / im.width)), Image.LANCZOS)
    clair = im.point(lambda v: max(0, v - 190) * 2).filter(ImageFilter.GaussianBlur(12))
    im = ImageChops.screen(im, clair.point(lambda v: int(v * .3)))
    if f.stem in TEXTE:
        bande = Image.new('RGB', (W, im.height + 64), '#1d1f2b'); bande.paste(im, (0, 0))
        crayon = ImageDraw.Draw(bande)
        for x, texte in TEXTE[f.stem]:
            crayon.text(((x - g) / (d - g) * W, im.height + 32), texte, font=police(26), fill='#f2ead8', anchor='mm')
        im = bande
    im.save(OUT / (f.stem + '.jpg'), quality=86, optimize=True, progressive=True)
    print(f.stem, im.size)
