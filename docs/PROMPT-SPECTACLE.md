# Prompt : vague 5, spectacle, dégâts, terrain et HUD

> Suite de `docs/PROMPT-ANIMATIONS.md` (#37), qui reste valable. À coller dans une session Claude Code sur ce dépôt.
> Chaque équipe prend **sa partie** (voir « Partage »), annonce sur l'issue de la vague 5 avant de coder, et fait de petites PR.

## Ce que Tsukanix demande (décidé avec lui)

1. **Presque tous les sorts détruisent des blocs**, selon leur élément. Seules exceptions : la Floraison (elle fait pousser) et la Stase (elle rembobine).
2. **Beaucoup plus de dégâts** : environ **×2,5** pour tous les sorts.
   - Exemples : Chute d'étoile 16 → 40 ; Faille 14 → 35 ; Dôme 3 → 8 par coupe ; Cyclone 2 → 5 par seconde.
   - Un sort chargé à fond tue un joueur sans armure (20 PV), si le JcJ est activé.
3. **Le Cyclone arrache les blocs de surface** (rayon 2 à 3) :
   - blocs concernés : herbe, terre, sable, gravier, feuilles, bûches ; la pierre résiste ;
   - ils tournent dans la tornade, puis sont éjectés et retombent en **vrais blocs**.
4. **Soleil volé plus court** :
   - charge 3 s → **1,5 s** ;
   - vol 10 s → **5 s maximum**, plus rapide ;
   - recharge 60 s → **20 s**.
5. **Des effets visuels qui n'existent pas dans Minecraft** : particules maison, rayons de lumière, effets à l'écran.
6. **Une barre de mana visible** à l'écran.

## Règles (inchangées, rappel)

- Blocs : **uniquement** via `ctx.edits()`.
  - `destroy` / `destroyQuiet` pour casser ;
  - `take` pour ce qu'on emporte ;
  - `fall` pour les vrais blocs qui tombent.
  - Le budget anti-lag, les zones protégées et le journal de la Stase s'appliquent tout seuls.
- Pas d'objets lâchés quand un sort détruit beaucoup de blocs : pas de duplication, pas de lag. Les débris visuels (`ctx.fx().debris…`) rendent la destruction visible.
- Entités : toujours `ctx.canAffect(e)`.
- Chaque PR garde `build` + `runGameTest` au vert. Tout sort modifié passe son test fumée.

## Les nouveaux outils (moteur, équipe T)

| Outil | Usage |
|---|---|
| `ctx.damage(cible, base)` | dégâts magiques du lanceur × `SpellDamage.MULTIPLIER` (2,5). **Tous les sorts doivent l'utiliser** : un seul réglage pour tout le mod. |
| `ArcanumParticles` | particules maison : `RUNE`, `STAR_SPARK`, `EMBER`, `ICE_SHARD`, `VOID_WISP`, `BLADE_SLASH`, `WIND_STREAK`, `PETAL`, `SHOCKWAVE`. Elles brillent, s'effacent, prennent la couleur du sort, et s'envoient comme les vanilla (`level.sendParticles(ArcanumParticles.of(EMBER, ctx.color(), 1F), …)`). |
| `ctx.fx().beam(from, to, largeur)` | rayon / colonne de lumière à la couleur du sort, nettoyé avec le sort. |
| `ScreenFx.shake / flash / vignette / desaturate / darkSky` | effets à l'écran des joueurs proches. Côté client, un réglage permet de les réduire ou de les couper. |
| `ctx.edits().setTemporary(pos, état, ticks)` | bloc temporaire (bord de cratère en magma qui refroidit, glace qui fond). |

Tant qu'un outil n'est pas fusionné, codez le reste et branchez-le ensuite.

## Destruction de blocs, sort par sort

| Sort | Équipe | Ce qui est détruit |
|---|---|---|
| Braise | J | bois, feuilles, plantes, laine brûlés (feu posé) ; chargée à fond : petit cratère à l'impact |
| Frimas | J | glace, verre, neige, plantes gelées éclatent ; l'eau gèle (déjà fait) |
| Bourrasque | J | feuilles, plantes, neige, sable, gravier arrachés et projetés (débris) |
| Soleil volé | J | cratère plus grand, bord incandescent (`setTemporary`) |
| Chute d'étoile | T | cratère plus grand, bord en magma qui refroidit |
| Gueule du vide | T | tout bloc tendre (dureté ≤ 2 : terre, sable, bois, feuilles…) avalé en spirale |
| Cyclone | T | blocs de surface arrachés (point 3) |
| Orbe abyssal | T | déjà fait (dureté ≤ 3) |
| Faille | T | déjà fait (coupe nette) |
| Dôme des lames | T | tranche aussi bûches, feuilles, laine, verre dans le dôme |
| Piqué | T | cratère plus grand, blocs autour soulevés |
| Amas | T | déjà fait |

## Partage

### Équipe T (Tsukanix)
1. **Barre de mana** : sous la barre de vie, à la couleur du mod, avec la valeur, le sort choisi et son temps de recharge. Elle lit la mana déjà synchronisée (`Mana.DATA`).
2. `ctx.damage` + `SpellDamage.MULTIPLIER`, branché sur nos 9 sorts.
3. Cyclone arracheur ; destruction renforcée de nos sorts (tableau).
4. **Particules maison** :
   - enregistrement ;
   - rendu client ;
   - textures générées par `tools/textures/particules.ps1`.
5. `fx().beam`, `ScreenFx` (paquet vers le client, avec réglage), `setTemporary`.

### Équipe J (Thom)
1. **Soleil volé raccourci** (point 4). À faire en premier, c'est rapide.
2. Vos 5 sorts : `ctx.damage` (×2,5) et destruction de blocs (tableau).
3. Toujours en cours depuis #37 :
   - générateur de cercles `generer_cercles.py` ;
   - mise en scène de vos sorts avec `ctx.fx()`, puis les particules maison quand elles sont fusionnées.
4. Si vous voulez de meilleures textures de particules, vous pouvez remplacer celles générées par l'équipe T. Gardez les mêmes noms de fichiers.

## Coordination

- Issue « Vague 5 » : chaque équipe annonce ce qu'elle prend, et on y signale les outils fusionnés.
- Petites PR, label de l'équipe, CI verte. Chaque équipe fusionne les PR de l'autre dès que la CI est verte.
- Fichiers partagés (`lang`, `SpellColors`, `Spells`, `SpellFx`) : uniquement des ajouts.
