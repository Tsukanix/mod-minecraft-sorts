# 12 Tests et outils

[← Guide](README.md) · précédent : [11 Recettes](11-recettes.md) · suivant : [13 Normes et glossaire](13-normes-et-glossaire.md)

## Les commandes

Sous Windows, `gradlew` s'écrit `.\gradlew.bat`. Il faut Java 25.

| Commande | Effet |
|---|---|
| `gradlew build` | compile et lance tous les tests ; le mod est dans `build/libs/` |
| `gradlew runClient` | ouvre Minecraft avec le mod |
| `gradlew runGameTest` | seulement les tests |
| `gradlew runLabo` | captures automatiques, avec la variable `ARCANUM_LAB` |

Dans VS Code, ces tâches sont aussi dans le panneau Gradle. Un point d'arrêt fonctionne si on lance le client en mode débogage.

## Ce que fait un build

```mermaid
flowchart LR
    a["Compilation : main, client, gametest"] --> b["Serveur de test, sans fenêtre"]
    b --> c["331 tests, côte à côte"]
    c --> d{"Tous passés ?"}
    d -->|"oui"| e(["Le jar"])
    d -->|"non"| f(["Liste des échecs à la fin du journal"])
```

GitHub refait la même chose à chaque envoi (`.github/workflows/build.yml`). Le détail des fichiers de test est dans [`TESTS.md`](../TESTS.md).

## Où regarder quand quelque chose ne va pas

```mermaid
flowchart TD
    a(["Problème"]) --> b{"Quand ?"}
    b -->|"à la compilation"| c["La première erreur du journal"]
    b -->|"au démarrage"| d["Erreur de mixin ou d'enregistrement : run/logs/latest.log"]
    b -->|"en jeu"| e{"Quoi ?"}
    e -->|"le sort ne part pas"| f["ArcanumNetwork puis SpellCaster.press : quel refus ?"]
    e -->|"il part mais ne blesse pas"| g["canAffect, puis Combat.strike ; au Colisée, ArenaDamage.TABLE"]
    e -->|"rien ne s'affiche"| h["Plafond d'effets, texture manquante, ArcanumParticle"]
    e -->|"les blocs ne bougent pas"| i["SpellWorldEdits.canEdit, réglage terrain"]
    e -->|"ça rame"| j["Travail sans budget : BulkEdits, SpellBudget"]
    e -->|"message d'erreur du sort"| k["run/logs/latest.log : nom du sort et méthode"]
```

Un carré noir et violet signale une texture ou un modèle introuvable. Un texte du genre `spell.arcanum.xxx` signale une clé de langue manquante.

## Les lieux et les monstres de l'histoire

`ARCANUM_LAB` choisit ce que `runLabo` essaie dans le vrai jeu :

| Valeur | Ce qu'on voit |
|---|---|
| `ville`, `garde` | la ville ; tout essayer de casser |
| `foyer`, `ruine` | la quête de Braséane, le nid des Fauconniers |
| `manche`, `lames` | la quête de Liesse, le cercle des Lames jurées |
| `infusion`, `coffre` | la table d'infusion, la chambre forte |
| `minerais` | chaque minerai dans son pays |
| `monstres`, `betes:N` | les monstres de Braséane ; trois monstres à partir du numéro N |

`ARCANUM_LAB_VUES` garde seulement les vues dont le nom commence ainsi.

## Les outils

À lancer **depuis la racine du dépôt**. Ils fabriquent des fichiers de `src/main/resources` : corrigez l'outil plutôt que le fichier fabriqué, sinon le prochain lancement effacera votre correction.

| Dossier | Fabrique |
|---|---|
| `tools/textures` | textures, cercles magiques, bâtons |
| `tools/audio` | musiques et sons |
| `tools/raid` | modèles des boss, lieux, succès, livres |
| `tools/invocations` | modèles des créatures invoquées |
| `tools/gear` | armures |
| `tools/maps` | dimensions des cartes |
| `tools/medieval` | la métropole |
| `tools/hautaccord` | la ville et les ruines (`construire.py`, 10 s) |
| `tools/creatures` | modèles des monstres des mondes |
| `tools/labo` | planches de captures |
| `tools/recettes_batons.py` | recettes des bâtons de tiers 2 et 3 |

Les `.py` demandent Python 3, les `.ps1` PowerShell. Certains demandent des bibliothèques en plus : elles sont importées en haut du fichier.
