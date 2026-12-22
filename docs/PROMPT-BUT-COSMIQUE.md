# Prompt : But cosmique (`cosmic_goal`)

> Demande de Tsukanix (21 décembre 2026) : une voiture-fusée fait un flip dans un ballon ; des particules montrent où le
> ballon va atterrir ; à l'atterrissage, l'animation du but part avec sa musique, et une chanteuse virtuelle chante et
> démolit tout autour. Le bâton a la voiture pour tête.
>
> À coller après le **prompt commun** de [`PROMPT-SORTS.md`](PROMPT-SORTS.md) §1.

```text
Crée le sort « But cosmique » (id cosmic_goal, EN « Cosmic Goal »), tier 4.

ORIGINALITÉ (le dépôt est public)
- La voiture, la chanteuse, la chanson et les textures sont les nôtres. On garde l'idée (voiture qui saute dans un
  ballon, but qui explose, idole virtuelle), jamais un modèle, un nom, un logo, une voix ou un air existants.
- Voiture « Comète » : châssis bas en coin, corail et violet, étoile dorée sur le capot, deux ailerons, 4 roues
  apparentes, une grosse tuyère à l'arrière.
- Chanteuse « Nova » : hologramme géant (environ 13 blocs), carré court violet, deux longs rubans de lumière corail,
  casque à étoiles, robe de scène nuit et or, micro. Pas de couettes turquoise ni de cravate.

DÉROULÉ
1. MAINTENIR (viser) : la Comète et le ballon se forment devant le lanceur. Au point visé (120 blocs au plus) : cercle
   magique, anneaux et colonne de particules, plus un pointillé qui dessine la trajectoire. Tout suit le regard.
2. RELÂCHER : le point est figé. La Comète accélère (flamme), saute, fait un flip avant d'un tour complet et frappe le
   ballon au tick 16 (flash, onde, secousse).
3. VOL : le ballon suit exactement la trajectoire annoncée (arc), en 20 à 45 ticks selon la distance. Le repère reste
   visible et se resserre jusqu'à l'impact : chacun peut voir le danger et sortir.
4. BUT : explosion de couleurs (sphère de lumière, onde, confettis, blocs projetés), « BUT ! » géant, premier cratère.
5. CONCERT : Nova monte du cratère et chante 8 mesures après une mesure d'entrée (150 BPM : 1 temps = 8 ticks, 1 mesure = 32 ticks).
   À chaque début de mesure elle abaisse le bras : une onde agrandit la zone démolie, de 14 à 48 blocs de rayon.
6. FIN : dernière note, salut, elle se dissout en étoiles. Plus aucune entité d'effet.

CHIFFRES
- Mode CHARGE : 60 mana, visée prête en 10 ticks, recharge 8 s, portée 120.
- But : 40 de base (100 avec le multiplicateur) au centre, dégressif jusqu'à 14 blocs.
- Ondes : 6 de base (15) par mesure, dans la zone déjà atteinte, avec une poussée vers l'extérieur.
- Lanceur : jamais blessé par le sort ; le sol sous ses pieds est épargné.

MUSIQUE (tools/audio/but_cosmique.py, tout est synthétisé)
- Deux pistes : la montée (du relâchement à l'impact, coupée à l'impact) et l'hymne (explosion, 8 mesures, finale).
- L'hymne commence pile à l'impact : les coups tombent sur les ondes. Voix : synthèse par formants, paroles à nous.
- Coupable par cosmicGoal.music=false.

TECHNIQUE
- Démolition : un BulkEdits.Job par lancement, colonnes triées du centre vers l'extérieur, jamais plus loin que l'onde
  en cours. Cuvette (10 blocs de creux au centre) et tout ce qui dépasse au-dessus. Aucun chargement de tronçon ; une
  colonne d'eau ou de lave est laissée entière. Coupable par cosmicGoal.terrain=false.
- Au plus 72 entités d'effet et environ 300 particules par tick. Poses envoyées tous les 2 ticks.
- Ne dépend pas de l'Overworld (il doit marcher dans l'arène JcJ). Égide respectée.
- Annulation (mort, changement de monde) : musique coupée, démolition arrêtée, modèles fermés.

BÂTON
- Modèle 3D : la Comète en miniature sert de tête, au bout d'un manche sombre à bague dorée.

ACCEPTATION
- cosmicGoal : l'impact est sur le point visé, la créature visée est blessée, le lanceur non ; un bloc à 30 blocs tombe
  pendant le concert, pas avant l'onde ; un bloc à 56 blocs reste ; le sol sous le lanceur reste ; effets nettoyés.
- cosmicGoalCancel : annuler pendant le concert arrête la démolition et enlève tout.
- Captures dans le labo (ARCANUM_LAB=goal:forest) : bâton, visée, flip, but, concert.
```
