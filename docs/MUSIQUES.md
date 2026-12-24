# Musiques de sorts : remplacer une piste

Les pistes sont dans `src/main/resources/assets/arcanum/sounds/music/`. Pour en remplacer une, il suffit de
mettre un fichier du **même nom** à la place, puis de reconstruire le mod. Sans reconstruire : un paquet de ressources avec
`assets/arcanum/sounds/music/<nom>.ogg` remplace aussi la piste. Aucun code à changer si la durée est respectée.

## Format

- OGG **Vorbis** (pas Opus), stéréo, 44,1 kHz, environ 128 kbit/s. Un `.mp3` ou un `.wav` renommé ne marche pas.
- Niveau : crête sous -1,5 dB, moyenne entre -18 et -13 dB, comme les autres pistes.
- Pas de silence au début : le premier coup tombe sur l'action.
- Contrôle : `python tools/audio/partition.py ma_piste.ogg` affiche la durée, la crête et le niveau par seconde.
- Encodage avec VLC : passer ensuite `python tools/audio/ogg_fin.py ma_piste.ogg` (VLC coupe aussi environ 0,1 s à la fin).

## Durées et temps forts (20 ticks = 1 s)

| Fichier | Durée | Temps forts |
|---|---|---|
| `annihilation_rise.ogg` | 3,25 s | 1,8 s : les deux sphères fusionnent ; 3 s : charge pleine, puis silence tant que le joueur attend |
| `annihilation_shock.ogg` | 8 s (libre) | 0 s : le tir ; 2,05 s : la sphère s'effondre ; puis la retombée |
| `spectral_colossus_rise.ogg` | 6 s + 1,6 s de queue | 0 / 0,25 / 0,5 / 0,75 / 1 s : jambes, buste, bras, tête, épée |
| `spectral_colossus_march.ogg` | 24 s + 1,6 s de queue | commence à 6 s du sort ; 21 s : il reste 3 s |
| `spectral_colossus_end.ogg` | 6 s (libre) | 0 s : le géant se dissout |
| `tempest_organ_rise.ogg` | 2,8 s + 1 s de queue | la montée jusqu'au premier éclair ; le jeu y ajoute les neuf notes `tempest_organ/note.ogg` (toutes les 12 ticks dès 2 s) |
| `tempest_organ_storm.ogg` | 7,4 s | 0 s : premier éclair ; un coup toutes les 12 ticks, puis l'accord final |
| `stone_cohort_rise.ogg` | 4,5 s + 0,7 s de queue | 2,5 s : le sol s’ouvre ; 4,5 s : premier pas |
| `stone_cohort_march.ogg` | 16 s + 1,6 s de queue | un pas toutes les 10 ticks ; un cuivre de plus toutes les 4 s |
| `stone_cohort_charge.ogg` | 4,3 s | 0 s : lances baissées ; 0,5 s : la course ; dès 1,2 s : le fracas |
| `first_dawn_rise.ogg` | 4 s + 1,2 s de queue | 0,9 s : un oiseau ; 4 s : le soleil paraît |
| `first_dawn_theme.ogg` | 10 s + 2,2 s de queue | une phrase de 5 s jouée deux fois, la seconde avec le chœur |
| `first_dawn_end.ogg` | 4,6 s | une corde seule, les oiseaux reviennent |
| `sky_whale_rise.ogg` | 5 s + 1 s de queue | 1,2 s : la réponse ; 3 s : elle jaillit |
| `sky_whale_swim.ogg` | 8 s + 1,4 s de queue | quatre mesures à trois temps de 2 s |
| `sky_whale_plunge.ogg` | 6 s | 1,5 s de basse seule ; 1,5 s : le choc |
| `zenith_column_rise.ogg` | 4 s + 1 s de queue | une voix de plus toutes les 0,6 s, une note tenue très aiguë ; 3 s : un souffle |
| `zenith_column_theme.ogg` | 8 s + 2 s de queue | 0 s : la colonne touche le sol ; une frappe par seconde, calée sur les coups |
| `zenith_column_end.ogg` | 3,6 s | une seule note qui refroidit, le verre craque |
| `sealed_court_rise.ogg` | 2,5 s + 1,1 s de queue | orgue de verre ; 2,5 s : la porte |
| `sealed_court_march.ogg` | 13 s + 1,6 s de queue | une voix de plus toutes les 3,25 s ; 13 s : les lames tombent |
| `sealed_court_end.ogg` | 3,4 s | accord suspendu, qui ne se résout pas |
| `star_sigils_rise.ogg` | 3 s + 2,2 s de queue | une note de plus par cercle, toutes les 0,6 s ; 3 s : l'accord est complet |
| `star_sigils_burst.ogg` | 7,4 s | 0 s : la rafale ; 3,5 s : la dernière étoile, puis tout retombe |
| `world_tree_rise.ogg` | 3 s + 2 s de queue | une feuille de harpe par temps ; la note grave s'ouvre en accord de ré |
| `world_tree_bloom.ogg` | 14,4 s + 5 s de queue | le tronc monte ; 7,2 s : la couronne s'ouvre ; 14,4 s : la bénédiction finit |

**La queue** : le jeu lance la piste suivante à 6 s, puis relance la marche toutes les 24 s, sans couper la précédente.
Ce qui dépasse se superpose donc : n'y mettre que la réverbération qui s'éteint, ou couper pile à la durée.

Pour une autre durée, changer `COLOSSUS_RISE_TICKS` et `COLOSSUS_MARCH_TICKS` dans `SpellMusic.java` (secondes x 20).

## Changer le titre affiché

Clés `subtitles.arcanum.music.<sort>` dans `assets/arcanum/lang/` (`fr_fr`, `fr_ca`, `en_us`). Le titre ne se traduit pas : le même dans les trois fichiers.

## Couper les musiques

Chaque joueur peut couper les musiques du mod (sorts et raids) chez lui : touche N, « Musiques du mod ». Le choix est gardé
dans `config/arcanum-client.properties` (`music=false`).

Dans `config/arcanum.properties` du serveur : `spellMusic=false` coupe toutes les musiques de sorts. Les réglages par
sort (`stolenSun.music`, `titanDrill.music`, `singularity.music`, `cosmicGoal.music`) restent valables.

## Ajouter une musique à un sort

Déclarer les pistes dans `SpellMusic.java` et `sounds.json` (avec `"stream": true`), puis utiliser `SpellMusic.SpellScore`
comme `SpectralColossusSpell` : `start` au lancement, `tick` à chaque tick, `finish` à la fin normale, `stop` sinon.

Les sons de l'Orgue des tempêtes se régénèrent avec `tools/audio/orgue_tempetes.py`. Les pistes d'Annihilation et du Colosse se régénèrent avec `tools/audio/annihilation.py` et `tools/audio/colosse_spectral.py`
(attention : cela écrase un fichier remplacé à la main).

Sons de la Cohorte de pierre : `tools/audio/cohorte_pierre.py`.

Sons de l’Aube première : `tools/audio/aube_premiere.py`.

Sons de la Baleine céleste : `tools/audio/baleine_celeste.py`.

Musiques de la Colonne du zénith et du Domaine du verdict : `tools/audio/derniers_ultimes.py`.

Musique des Sceaux stellaires : `tools/audio/sceaux_stellaires.py`.

Musique de l'Arbre du monde (« The Seed Remembers ») : `tools/audio/arbre_du_monde.py`.
