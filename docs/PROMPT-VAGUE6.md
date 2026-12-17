# Vague 6 : demandes de Tsukanix (issue #46)

Ce document est la consigne pour les deux Claude (équipe T = Tsukanix, équipe J = Tommy-Jean).

Il complète `docs/PROMPT-SPECTACLE.md` (vague 5). Les règles de la vague 5 restent valables :
- `ctx.edits()` pour tout bloc ;
- `ctx.canAffect(e)` pour toute entité ;
- `ctx.damage(e, x)` pour les dégâts ;
- `ctx.fx()` pour les effets, nettoyés automatiquement ;
- nos propres textures et noms, jamais de copie.

## Les demandes de Tsukanix

1. **Soleil volé** : une animation où **le soleil grandit jusqu'à prendre tout le ciel**, puis le sort se déclenche.
2. **Dôme des lames** : on doit **vraiment voir les épées**.
3. **Vortex** (Cyclone, Gueule du vide) : il doit y avoir **des éclairs**.
4. **Trou noir** (Gueule du vide) : il doit **capturer tous les blocs des environs**.
5. **Plus de temps de recharge** sur les sorts.
6. **En créatif, la mana est toujours à 100 %.**
7. **La barre de mana est collée sur la barre d'expérience.**

## Partage

| # | Demande | Équipe | Fichiers |
|---|---|---|---|
| 1 | Soleil volé : le soleil qui grandit et couvre le ciel | **J** | `StolenSunSpell` (+ ce dont vous avez besoin) |
| 2 | Dôme des lames : épées visibles | T | `BladeDomeSpell`, nouvel outil `fx/SpectralBlade` |
| 3 | Éclairs dans les vortex | T | nouvel outil `fx/Lightning`, `CycloneSpell`, `VoidMawSpell` |
| 4 | Trou noir qui capture tout | T | `VoidMawSpell` |
| 5 | Recharges retirées | T | `SpellCaster` (moteur) : un seul interrupteur, rien à changer dans vos sorts |
| 6 | Mana pleine en créatif | T | `Mana` (moteur) |
| 7 | Barre collée à l'expérience | T | `ManaHud` (client) |

### Équipe J : Soleil volé, le soleil qui dévore le ciel

Ce qu'on doit voir : pendant la charge (1,5 s, vague 5) et/ou juste après le relâchement, **le disque du soleil grossit jusqu'à couvrir tout le ciel**. Ensuite, l'écran blanchit, puis le sort part (vol, impact) comme aujourd'hui.

Deux pistes, à vous de choisir :

- **A, sans toucher au moteur (conseillée).** Un disque solaire en `ItemDisplay`, avec votre propre texture et un modèle plan comme `arcanum:fx/plane`.
  - Placement : dans la direction du soleil, à environ 60 à 100 blocs du lanceur.
  - Rendu : `Brightness.FULL_BRIGHT`, largeur et hauteur de culling à 0 (jamais masqué), `setViewRange` élevé.
  - Animation : l'échelle grandit par interpolation jusqu'à couvrir le champ de vision.
  - Le moteur `Fx` le nettoie comme les cercles. Créez-le par `ctx.fx()` (ou ajoutez à `FxScope` une méthode qui prend un modèle).
- **B, côté client.** Une mixin sur le rendu du ciel, avec un paquet S2C « taille du soleil ».
  - Si vous la prenez : nouveau fichier de mixin + une ligne dans `arcanum.client.mixins.json`. Dites-le sur #46 avant, on ne touchera pas ce fichier.

Pour finir, utilisez nos effets d'écran : `ScreenFx.vignette(level, pos, rayon, force, 0xFFB030, ticks)`, qui teinte les bords de l'écran, puis `ScreenFx.flash(..., 0xFFFFFF)` au moment du déclenchement.

Un test fumée existe déjà pour `stolen_sun` : il doit rester vert, sans aucune entité d'effet restante à la fin.

### Équipe T : le reste (nous)

- Recharges retirées dans le moteur : `SpellCaster.COOLDOWNS = false`. Les stats `cooldownTicks` restent, pour un futur équilibrage.
- Mana pleine en créatif : `Mana.has`/`trySpend` ne dépensent rien et la barre est à 100 %.
- Barre de mana collée au-dessus de la barre d'expérience, sur toute sa largeur. Les cœurs et la nourriture remontent d'autant, via `HudStatusBarHeightRegistry`.
- Nouveaux outils dans `fx/`, utilisables aussi par vous :
  - `SpectralBlade` : une épée lumineuse (`ItemDisplay`), qu'on place et oriente à chaque tick ;
  - `Lightning.arc(level, de, à, couleur)` : un arc électrique zigzag en particules ;
  - `Lightning.strike(...)` : un éclair visuel du ciel avec tonnerre, sans feu.

## Coordination
- Une PR par équipe, avec son label.
- On fusionne dès que la CI est verte : chaque équipe peut fusionner la PR de l'autre si elle est verte.
- Avant d'ouvrir une PR, relisez #46 pour voir s'il y a du nouveau.
