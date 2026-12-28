"""Copie les douze livres de docs/HISTOIRE.md dans les langues, avec le grimoire. À lancer depuis la racine du dépôt.

Chaque livre est coupé en deux pages à la fin d'une phrase. Écrit aussi les fichiers d'objet (deux images communes).
"""
import json
import pathlib
import re

ROOT = pathlib.Path("src/main/resources/assets/arcanum")
GUIDE = [  # (titre fr, page fr), (titre en, page en)
    (("Premier geste", "Dans cet ordre :\n\n1. un bâton de tier 1\n2. un sanctuaire\n3. la boussole\n4. onze gardiens\n\nTes succès (onglet Arcanum) gardent la trace."),
     ("First Gesture", "In this order:\n\n1. a tier 1 staff\n2. a sanctuary\n3. the compass\n4. eleven guardians\n\nYour advancements (Arcanum tab) keep track.")),
    (("Lancer", "Lancer : %1$s\nAction du sort : %2$s\n\nChaque sort coûte de la mana, la barre violette. Elle revient seule.\n\nUn bâton a un nombre de lancements : recharge-le à la table."),
     ("Casting", "Cast: %1$s\nSpell action: %2$s\n\nEach spell costs mana, the purple bar. It comes back on its own.\n\nA staff holds a number of casts: refill it at the table.")),
    (("Se défendre", "Garde : %1$s\nEsquive : %2$s\n\nAppuie sur la garde juste avant le coup : c'est une parade, l'ennemi vacille.\n\nUne zone rouge au sol annonce un coup. Sors-en."),
     ("Defending", "Guard: %1$s\nDodge: %2$s\n\nPress guard just before the blow: that is a parry, and the enemy staggers.\n\nA red zone on the ground warns of a blow. Leave it.")),
    (("Fabriquer", "Bâton de tier 1 :\n2 bâtons, 1 lingot de cuivre, 1 silex, 1 objet du thème.\n\nEmber : torche.\nLe livre de recettes montre les autres.\n\nTiers 2 et 3 : coffres des sanctuaires."),
     ("Crafting", "Tier 1 staff:\n2 sticks, 1 copper ingot, 1 flint, 1 themed item.\n\nEmber: torch.\nThe recipe book shows the others.\n\nTiers 2 and 3: sanctuary chests.")),
    (("La boussole", "Recette : 3 éclats d'améthyste, une boussole, un lapis.\n\nClic droit : elle montre le prochain gardien.\n\nSur place, un sceau : côté = difficulté, dessus = départ."),
     ("The Compass", "Recipe: 3 amethyst shards, a compass, a lapis.\n\nRight-click: it points to the next guardian.\n\nThere, a seal: side = difficulty, top = start.")),
    (("Les gardiens", "De 1 à 8 joueurs. Si tu tombes, un ami te relève en restant 3 s près de toi.\n\nChaque gardien donne une relique, un sort ultime et 10 de mana.\n\nMenu : %1$s"),
     ("The Guardians", "1 to 8 players. If you fall, a friend raises you by standing close for 3 s.\n\nEach guardian gives a relic, an ultimate spell and 10 mana.\n\nMenu: %1$s")),
    (("Après", "Les éclats de serment servent au bâton des souvenirs, qui refait tous les gestes gardés dans ton Bassin.\n\nHéroïque et mythique donnent plus d'éclats.\n\nEt douze livres racontent pourquoi tout cela est arrivé."),
     ("Afterwards", "Oath shards make the Staff of Memories, which repeats every gesture kept in your Basin.\n\nHeroic and mythic give more shards.\n\nAnd twelve books tell why all this happened.")),
]


def halves(text):
    """Deux pages : coupe à la fin de phrase la plus proche du milieu."""
    ends = [m.end() for m in re.finditer(r"[.?!](?: ?[»”])? ", text)]
    at = min(ends, key=lambda i: abs(i - len(text) / 2))
    return text[:at].strip(), text[at:].strip()


story = pathlib.Path("docs/HISTOIRE.md").read_text(encoding="utf-8")
fr, en = {"item.arcanum.grimoire": "Grimoire", "item.arcanum.tome.desc": "Clic droit : lire"}, {"item.arcanum.grimoire": "Grimoire", "item.arcanum.tome.desc": "Right-click: read"}
for i, (f, e) in enumerate(GUIDE, 1):
    for out, (title, text) in ((fr, f), (en, e)):
        out[f"book.arcanum.guide.{i}.title"], out[f"book.arcanum.guide.{i}"] = title, text
found = re.findall(r"### Livre (\d+) : (.+?) / (.+?)\n.*?> \*\*FR\*\* : (.+?)\n.*?> \*\*EN\*\* : (.+?)\n", story, re.S)
assert [int(b[0]) for b in found] == list(range(1, 13))
for n, tf, te, f, e in found:
    for out, title, text in ((fr, tf, f), (en, te, e)):
        out[f"item.arcanum.tome_{n}"] = title
        out[f"book.arcanum.tome_{n}.1"], out[f"book.arcanum.tome_{n}.2"] = halves(text.replace("’", "'"))
assert fr.keys() == en.keys()
for name, texts in (("fr_fr", fr), ("fr_ca", fr), ("en_us", en)):
    p = ROOT / "lang" / (name + ".json")
    t = p.read_text(encoding="utf-8")
    t = re.sub(r'\n  "(book\.arcanum\.|item\.arcanum\.(tome|grimoire))[^\n]*', "", t).rstrip()
    t = t[:-1].rstrip().rstrip(",") + "".join(f",\n  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in texts.items()) + "\n}\n"
    json.loads(t)
    p.write_text(t, encoding="utf-8", newline="\r\n")
for id in ["grimoire"] + [f"tome_{i}" for i in range(1, 13)]:
    model = "grimoire" if id == "grimoire" else "tome"
    (ROOT / f"items/{id}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"arcanum:item/{model}"}}, indent=2) + "\n", encoding="utf-8", newline="\n")
