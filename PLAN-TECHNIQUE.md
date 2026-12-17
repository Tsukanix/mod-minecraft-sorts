# Plan technique : environnement de développement

*Vérifié le 16/12/2026 sur la doc Fabric et le dépôt officiel `fabric-example-mod`.*

## Versions cibles
| Élément | Version | Où on la règle |
|---|---|---|
| Minecraft | 26.4 | `gradle.properties` → `minecraft_version` |
| Fabric Loader | 0.20.1 | `loader_version` |
| Fabric API | 0.169.4+26.4 | `fabric_api_version` |
| Fabric Loom (plugin Gradle) | 1.19-SNAPSHOT, la version de l'exemple officiel (la 1.20.2 existe, à tester) | `loom_version` |
| Gradle | 9.8.2 (fourni par le wrapper `gradlew`) | `gradle/wrapper/gradle-wrapper.properties` |
| Java | 25 (Temurin, déjà installé) | `build.gradle` → `release = 25` |
| Mappings | Aucun : depuis la 26.1, Minecraft est livré avec les noms officiels | — |

## ⚠️ Décision à prendre : l'emplacement du code
La doc Fabric déconseille les **espaces**, les **accents** et les **dossiers synchronisés dans le cloud** dans le chemin du projet.
Le dossier actuel, `Documents\Mod minecraft small mage`, contient des espaces, et `Documents` est parfois synchronisé par OneDrive.

**Options possibles :**
- **A (recommandée)** : déplacer le projet dans `C:\Projets\mod-sorts`.
- **B** : renommer le dossier actuel en `Documents\mod-minecraft-sorts`.
- **C** : rester ici et régler les problèmes s'il y en a.

Le dépôt Git suit le dossier, donc rien n'est perdu quelle que soit l'option.

## Identité du mod (à confirmer)
| Champ | Proposition |
|---|---|
| Mod ID | `arcanum` (temporaire, on choisira le vrai nom à l'étape design) |
| Package Java | `com.tsukanix.arcanum` |
| Nom affiché | Arcanum |
| Licence | MIT, ou « All Rights Reserved » si le mod doit rester privé |

---

## Étape A : Créer le squelette du projet
| # | Action | Qui |
|---|---|---|
| A1 | Récupérer le modèle officiel `fabric-example-mod` (clone Git sans son historique) dans le dossier du projet | 🤖 |
| A2 | Renommer `modid` → notre mod ID partout : `fabric.mod.json`, `*.mixins.json`, `assets/<modid>/` | 🤖 |
| A3 | Renommer le package `com.example` → `com.tsukanix.<modid>`, ainsi que les classes `ExampleMod` / `ExampleModClient` | 🤖 |
| A4 | Régler `gradle.properties` : versions ci-dessus, `group`, `version=0.1.0` | 🤖 |
| A5 | Remplir `fabric.mod.json` : nom, description, auteurs, lien GitHub, licence | 🤖 |
| A6 | Fusionner le `.gitignore` du modèle avec le nôtre | 🤖 |

Structure obtenue :
```
build.gradle, settings.gradle, gradle.properties, gradlew(.bat), gradle/wrapper/
src/main/java/com/tsukanix/<modid>/        ← code commun / serveur (logique des sorts, mana)
src/main/resources/fabric.mod.json, assets/<modid>/, data/<modid>/
src/client/java/com/tsukanix/<modid>/client/  ← code client uniquement (touches, HUD, rendu, particules)
src/client/resources/
```
Le modèle sépare le code **client** du code **commun** (`splitEnvironmentSourceSets`). Comme ça, on ne peut pas utiliser par erreur du code d'affichage côté serveur, ce qui ferait planter un serveur multijoueur.

## Étape B : Premier build
| # | Action | Qui |
|---|---|---|
| B1 | `.\gradlew.bat build` : télécharge Gradle, Minecraft et les dépendances (5 à 15 min la première fois) | 🤖 |
| B2 | Corriger les erreurs éventuelles (version de Loom, Java) | 🤖 |
| B3 | Vérifier que `build/libs/<modid>-0.1.0.jar` est bien produit | 🤖 |

## Étape C : Intégration à VS Code
| # | Action | Qui |
|---|---|---|
| C1 | `.\gradlew.bat vscode` : génère `.vscode/launch.json` (configurations « Minecraft Client » et « Minecraft Server ») | 🤖 |
| C2 | `.\gradlew.bat genSources` : décompile Minecraft pour pouvoir lire son code et naviguer dedans (Ctrl+clic) | 🤖 |
| C3 | Ouvrir le dossier dans VS Code, laisser l'extension Java importer le projet Gradle, vérifier qu'il n'y a pas d'erreur rouge | 🤝 |

## Étape D : Premier lancement
| # | Action | Qui |
|---|---|---|
| D1 | Lancer le client : F5 dans VS Code ou `.\gradlew.bat runClient` | 🤝 |
| D2 | Vérifier que le mod apparaît dans les logs (message « Hello » de notre classe principale) | 🤖 (je lis les logs) |
| D3 | Créer un monde de test (créatif, plat) et me dire si tout fonctionne | 🧑 |
| D4 | `.\gradlew.bat runServer` : vérifier que le mod démarre sur un serveur dédié, sans le code client | 🤖 |

## Étape E : Outils de confort (optionnel mais recommandé)
| # | Action | Qui |
|---|---|---|
| E1 | **Datagen** (génération des JSON de modèles, recettes et langues par code) : évite d'écrire des centaines de JSON à la main | 🤖 |
| E2 | **GitHub Actions** : le modèle inclut `build.yml`, qui compile le mod à chaque push. On voit tout de suite si quelque chose casse | 🤖 |
| E3 | Fichier `README.md` du dépôt : comment compiler et lancer, pour Tommy-Jean | 🤖 |
| E4 | Commit « Squelette Fabric 26.4 » et push | 🤖 |

## Étape F : Mise en route pour Tommy-Jean
1. Installer Java 25 (Temurin), Git et VS Code avec l'Extension Pack for Java.
2. `git clone https://github.com/Tsukanix/mod-minecraft-sorts.git`
3. `.\gradlew.bat vscode genSources`, puis F5.

---

## Architecture prévue du code (aperçu pour la phase suivante)
```
<modid>/
  <Modid>.java              point d'entrée commun
  registry/                 objets (bâtons), entités (projectiles), sons, particules
  mana/                     données attachées au joueur (Fabric Data Attachment API), régénération
  spell/
    Spell.java              classe de base : coût, temps de recharge, mode (appui / maintien / canalisé)
    SpellRegistry.java      liste des sorts
    impl/                   un fichier par sort
  network/                  paquets client ↔ serveur (début de charge, relâchement, synchro de la mana)
  entity/                   boule de feu, orbe, tornade…
client/
  <Modid>Client.java        point d'entrée client
  input/                    touches (KeyBinding), détection maintien / relâchement
  hud/                      barre de mana, jauge de charge, sort sélectionné
  render/                   rendu des entités et des effets
```
**Règle d'or :** le client envoie seulement « j'ai appuyé » et « j'ai relâché ». C'est **toujours le serveur** qui calcule la mana, les dégâts et les modifications du monde. Ça évite la triche et la désynchronisation en multijoueur.

## Ensuite : la phase « design et jouabilité »
Quand l'étape D fonctionne, on définira ensemble :
- le nom du mod et ses sorts (nos propres noms) ;
- les contrôles : quelle touche, comment choisir un sort (roue, hotbar, grimoire) ;
- la mana : quantité, régénération, progression ;
- comment on obtient les sorts : recettes, livres, niveaux, autels ;
- l'équilibrage : dégâts, temps de recharge, effets sur les blocs (règle `mobGriefing`, protection des bases).
