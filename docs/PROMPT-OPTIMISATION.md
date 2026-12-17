# Prompt : optimisation des sorts (anti-lag, anti-crash)

> À coller tel quel dans une session Claude Code sur ce dépôt (équipe J ou équipe T).
> Chaque équipe prend **sa partie** (voir « Partage »), annonce sur l'issue d'optimisation avant de coder, et fait de petites PR.

---

## Contexte

Arcanum (Fabric, Minecraft Java 26.4) a 15 sorts. **Aucun n'a encore été testé en jeu.** Plusieurs sorts font de très gros volumes de travail sur le thread serveur à chaque tick, ce qui va provoquer du lag (TPS < 20), des déconnexions (« Timed out ») ou un crash (watchdog serveur à 60 s, `OutOfMemoryError`).

Objectif : **qu'aucun sort, même lancé par 2 joueurs en même temps, ne fasse descendre le serveur sous 20 TPS de façon durable ni ne le fasse planter**, sans changer le ressenti des sorts (`docs/DESIGN-SORTS.md`).

Règle d'or : **mesurer avant et après**. Pas d'optimisation « au feeling ».

## Les règles à faire respecter partout

1. **Budget de blocs global par tick** (design §5 : 256 blocs/tick/joueur ; jusqu'à ~2 000 pour les ultimes).
   - Ajouter dans `SpellWorldEdits` une **file d'attente** : quand le budget du tick est épuisé, les changements restants passent au tick suivant au lieu d'être faits tout de suite.
   - `destroyQuiet` (`UPDATE_CLIENTS`) pour les gros volumes ; `UPDATE_ALL` seulement pour les petits.
   - Jamais plus de N blocs **par sort actif** ; si un sort dépasse, il étale sur plusieurs ticks.
2. **Particules** : `sendParticles` envoie un paquet à chaque joueur proche, **à chaque appel**.
   - Plafond : ~200 particules par sort et par tick, tous appels confondus.
   - Ne jamais appeler `sendParticles` dans une boucle par bloc (ex. une particule par bloc coupé) : regrouper en un seul appel avec un `count` et un étalement.
   - Les effets d'ambiance (anneau, dôme) : un tick sur 2 ou 3 suffit.
3. **Recherche d'entités** : `getEntities` / `getEntitiesOfClass` sur une grande boîte coûte cher.
   - Ne pas le faire à chaque tick si ce n'est pas nécessaire (tous les 2–5 ticks pour l'aspiration, l'aura, le ralentissement).
   - Boîte la plus petite possible ; pas de boîte de rayon > 32 à chaque tick.
4. **Mémoire** : aucune liste qui grossit sans limite (journal déjà plafonné à 100 000 ; vérifier les états de sort : blocs absorbés, entités avalées, points de Faille).
5. **Chunks** : ne jamais lire/écrire un bloc dans un chunk non chargé (`level.isLoaded(pos)` / `hasChunkAt`), sinon on force la génération de chunks et le serveur gèle.
6. **Entités qui tombent** : `FallingBlockEntity` est lourd. Plafond par sort (Faille : 200 ; Amas : 150) et plafond global (~400 en même temps).
7. **Paquets de mouvement** (`ClientboundSetEntityMotionPacket`) : seulement quand la vitesse change vraiment, pas à chaque tick par défaut.

## Points chauds connus (à vérifier en priorité)

| Sort | Fichier | Risque | Piste |
|---|---|---|---|
| **Soleil volé** | `StolenSunSpell` | ~1,3 M blocs, 6 000/tick en `UPDATE_ALL`, onde r136 → **crash probable** | `destroyQuiet`, ~2 000 blocs/tick, passer par la file d'attente, ne creuser que les chunks chargés, pas de particule par bloc |
| **Chute d'étoile** | `StarfallSpell` | cratère d'un coup | file d'attente / budget |
| **Faille** | `RiftSpell` | 1 particule par bloc × hauteur 6, jusqu'à 200 blocs qui tombent d'un coup | particules regroupées, chutes étalées |
| **Gueule du vide** | `VoidMawSpell` | recherche d'entités r10 chaque tick ; entités figées | recherche tous les 2 ticks |
| **Cyclone** | `CycloneSpell` | recherche + paquet de mouvement par joueur chaque tick, pendant 8 s après relâchement | moins de paquets |
| **Orbe abyssal** | `AbyssOrbSpell` | jusqu'à 400 blocs stockés + grosse explosion | OK si budget respecté |
| **Stase** | `StasisSpell` | gel : `teleportTo` des joueurs chaque tick ; rembobinage 64 blocs/tick en `UPDATE_ALL` | rembobinage via le budget |
| **Dôme des lames** | `BladeDomeSpell` | 40 particules/tick + recherche r12 | correct, à mesurer |
| **Cataclysme / ultimes à venir** | — | même problème que Soleil volé | appliquer les règles dès l'écriture |

## Comment mesurer

1. Lancer le client de dev (`gradlew runClient`) dans un monde **de test** (copie, jamais un monde important).
2. `/tick query` avant et pendant le sort : noter le temps par tick (`mspt`). Il faut rester **< 50 ms** (20 TPS).
3. `/debug start` … lancer le sort … `/debug stop` : le rapport (`debug/profile-results-*.txt` dans le dossier du run) montre ce qui coûte.
4. Ou : profileur **Spark** (mod Fabric) : `/spark profiler start`, lancer le sort, `/spark profiler stop`.
5. Cas de test minimum pour chaque sort lourd : 1 joueur, puis 2 sorts en même temps, puis le sort en forêt / près de l'eau / dans des grottes.
6. Noter les résultats (mspt avant/après) dans la PR.

Sans humain disponible pour tester en jeu, au minimum : `gradlew build` + `gradlew runServer`, et calculer à la main le pire cas (blocs/tick, particules/tick, entités) dans la description de PR.

## Partage

- **Équipe T (Tsukanix)** : la file d'attente / budget global dans `SpellWorldEdits` (moteur), puis ses sorts : Chute d'étoile, Gueule du vide, Cyclone, Orbe abyssal, Stase, Faille, Dôme des lames, Piqué, Amas.
- **Équipe J (Tommy)** : Soleil volé **en priorité** (risque de crash), puis Braise, Frimas, Bourrasque, Floraison et ses sorts de la vague 3, en appliquant les règles ci-dessus dès l'écriture.
- Le moteur (budget) arrive en premier : l'équipe J peut commencer par les particules / recherches d'entités de ses sorts en attendant.

## Coordination

- Une issue « Optimisation » sert de fil : annoncer ce qu'on prend, poster les mesures.
- Petites PR, une par sort ou par règle, label de l'équipe, `gradlew build` vert.
- Ne pas modifier les sorts de l'autre équipe ; proposer sur l'issue.
- Toute constante de budget va dans `SpellWorldEdits` (ou une classe `SpellBudget`) pour être réglable plus tard par la config.
