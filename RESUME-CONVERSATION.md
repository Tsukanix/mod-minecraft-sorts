# Résumé du projet : mod de sorts pour Minecraft

*Dernière mise à jour : 16 décembre 2026*

## L'idée
Créer un **mod Minecraft Java Edition 26.4** qui ajoute des sorts inspirés du jeu **Small Magic** (smallmagic.app).
On reprend ses **mécaniques** :
- maintenir une touche pour charger un sort, relâcher pour le lancer ;
- des sorts qui transforment le décor : le feu brûle, le givre gèle l'eau, les explosions laissent des cratères ;
- des « domaines » : de grandes zones d'effet autour du lanceur.

Les **noms, visuels et sons seront les nôtres**, pas ceux de Small Magic.

## Ce qui a été fait

### 1. Recherche sur Small Magic
- Le site liste **19 sorts** en mode bac à sable et **6 sorts** en mode duel. Il les décrit sans leur donner de type ni d'élément.
- On a donc créé notre propre classement : élémentaires, nature, gravité, temps/espace, domaines, mobilité, arcane, ultime.
- Tout est détaillé dans [reference-sorts-small-magic.md](reference-sorts-small-magic.md), avec une description de chaque sort.

### 2. Plan du projet
- Le plan compte **23 étapes en 5 phases** : préparation, système de magie, sorts, visuel et son, publication.
- Chaque étape indique **qui la fait** :
  - 🤖 Claude seul ;
  - 🤝 Claude avec l'aide immédiate du créateur du projet ;
  - 🧑 le créateur du projet seul.
- Le plan précise aussi ce que Claude ne peut pas faire : jouer au jeu, se connecter aux comptes, publier, produire de l'art de qualité.
- Voir [plan-mod-sorts.md](plan-mod-sorts.md).

### 3. Choix techniques
| Élément | Choix | Version |
|---|---|---|
| Minecraft | Java Edition | 26.4 |
| Loader | **Fabric** | Loader 0.20.1 |
| Fabric API | | 0.169.4+26.4 |
| Mappings | Noms officiels Mojang (pas de Yarn pour la 26.4) | |
| Java | Eclipse Temurin JDK | 25.0.5.1 |
| Éditeur | **VS Code** + Extension Pack for Java | 1.115 |
| Gestion de versions | Git | 2.56.1 |

Pourquoi Fabric : il suit souvent les nouvelles versions de Minecraft plus vite. On a vérifié qu'il prend bien en charge la 26.4 en version stable.

### 4. Installation du poste
- ✅ Java 25 installé, `JAVA_HOME` configuré.
- ✅ Git installé.
- ✅ Extension Pack for Java installé dans VS Code.
- ❌ IntelliJ IDEA : installé puis retiré, parce que le projet utilise VS Code. Les fichiers restants ont été supprimés.

## Prochaines étapes
1. **Créer le projet Fabric** dans ce dossier : Gradle, Loom, mod id, configuration de lancement pour VS Code.
2. **Premier build**, puis **premier lancement** du jeu avec le mod vide.
3. **Phase 1** : mana, bâton magique, système de lancement (maintenir / relâcher), HUD.
4. **Phase 2** : les sorts, par vagues (élémentaires → gravité → avancés).

## Fichiers du projet
- `RESUME-CONVERSATION.md` : ce résumé.
- `reference-sorts-small-magic.md` : la liste et la description des sorts de Small Magic.
- `plan-mod-sorts.md` : le plan détaillé des étapes.
