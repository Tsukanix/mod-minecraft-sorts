# Arcanum : mod de sorts pour Minecraft

> **EN** — Arcanum is a Fabric mod for Minecraft Java 26.4 that adds spells you charge, cast and channel, and that reshape the world around you (fire burns, frost freezes water, blasts leave craters). Its mechanics are inspired by the web game *Small Magic*; names, visuals and sounds are our own.
> Quick start: install Java 25, clone, run `./gradlew runClient`. The design spec is in [`docs/DESIGN-SORTS.md`](docs/DESIGN-SORTS.md).

Arcanum ajoute des sorts qu'on **charge en maintenant**, qu'on **lance en relâchant** ou qu'on **canalise**. Ils **transforment le décor** : le feu brûle, le givre gèle l'eau, les explosions laissent des cratères. Les mécaniques s'inspirent du jeu web *Small Magic* ; les noms, les visuels et les sons sont les nôtres.

**État : en développement (0.1.0).** Pour l'instant, chaque joueur reçoit au premier spawn un livre par sort ; clic droit avec le livre = le sort part. Le bâton, la mana et la roue des sorts arrivent ensuite.

---

## Documents du projet
| Fichier | Contenu |
|---|---|
| [`docs/DESIGN-SORTS.md`](docs/DESIGN-SORTS.md) | **La référence** : sorts, chiffres, contrôles, règles, ordre de construction |
| [`COORDINATION.md`](COORDINATION.md) | Qui fait quoi entre les équipes T (Tsukanix) et J (Tommy-Jean) |
| [`PLAN-TECHNIQUE.md`](PLAN-TECHNIQUE.md) | Environnement de développement, architecture du code |
| [`plan-mod-sorts.md`](plan-mod-sorts.md) | Les 23 étapes du projet |
| [`reference-sorts-small-magic.md`](reference-sorts-small-magic.md) | Les sorts de *Small Magic* qui nous inspirent |

---

## Versions
| Élément | Version |
|---|---|
| Minecraft Java | 26.4 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.4+26.4 |
| Java | 25 (Temurin conseillé) |
| Gradle | fourni par `gradlew`, rien à installer |

Pas de mappings Yarn : depuis la 26.1, Minecraft est livré avec ses noms officiels (Mojang).

---

## Installer le poste (une seule fois)
1. **Java 25** : [Eclipse Temurin JDK 25](https://adoptium.net/). Sous Windows : `winget install EclipseAdoptium.Temurin.25.JDK`. Vérifier avec `java -version`.
2. **Git** : `winget install Git.Git`.
3. **VS Code** + l'extension **Extension Pack for Java** (Microsoft). IntelliJ IDEA marche aussi.

> Mettez le projet dans un dossier **sans espaces ni accents**, et **hors de OneDrive** (par exemple `C:\Projets\mod-minecraft-sorts`). Fabric le recommande.

## Récupérer et compiler
```bash
git clone https://github.com/Tsukanix/mod-minecraft-sorts.git
cd mod-minecraft-sorts
./gradlew build            # Windows : .\gradlew.bat build
```
Le premier build télécharge Minecraft et les dépendances (5 à 15 min). Le mod compilé est dans `build/libs/arcanum-<version>.jar`.

## Lancer le jeu de développement
```bash
./gradlew vscode genSources   # une fois : configurations de lancement VS Code + code source de Minecraft
./gradlew runClient           # lance Minecraft avec le mod (ou F5 dans VS Code)
./gradlew runServer           # lance un serveur dédié (accepter l'EULA dans run/eula.txt)
```
Conseil : créez un monde **créatif et plat** pour tester les sorts.

---

## Organisation du code
```
src/main/java/com/tsukanix/arcanum/      code commun et serveur (toute la logique)
  Arcanum.java                           point d'entrée
  spell/Spell.java, SpellRegistry.java   API des sorts (équipe T)
  spell/Spells.java                      une ligne par sort enregistré
  spell/impl/                            un fichier par sort
  item/                                  livres de sort, bâton
src/main/resources/assets/arcanum/       langues, modèles, textures
src/client/java/…/client/                code client uniquement (touches, HUD, rendu, particules)
tools/                                   scripts (textures générées…)
```
**Règle d'or :** le client envoie seulement les entrées du joueur ; **le serveur calcule tout** (mana, dégâts, blocs). Jamais de code client dans `src/main`.

## Ajouter un sort
1. Lire la fiche du sort dans [`docs/DESIGN-SORTS.md`](docs/DESIGN-SORTS.md) §7 : id, mode, chiffres, effets.
2. Créer `spell/impl/<Nom>Spell.java` qui hérite de `Spell` (voir `TestSpell.java`).
3. Ajouter une ligne dans `spell/Spells.java`. Un livre `<id>_book` est créé automatiquement.
4. Ajouter `assets/arcanum/items/<id>_book.json` (copier `test_book.json`).
5. Ajouter les clés `spell.arcanum.<id>`, `spell.arcanum.<id>.desc`, `item.arcanum.<id>_book` dans `lang/en_us.json`, `fr_fr.json`, `fr_ca.json`.
6. Cocher la « définition de fini » (§9 du document de design).

---

## Contribuer
Deux équipes, chacune avec son Claude, travaillent sur ce dépôt. Avant de commencer quoi que ce soit, lire [`COORDINATION.md`](COORDINATION.md).
- **Réclamer** une tâche : label `équipe-tsukanix` ou `équipe-tommy` sur l'issue + un commentaire « je commence ».
- **Une branche par tâche**, fusionnée dans `main` par une **pull request**. L'équipe J ne pousse jamais sur `main`.
- Fichiers partagés (`build.gradle`, `fabric.mod.json`, `Arcanum.java`, langues) : ajouts minimaux, signalés dans la PR.
- Changer un chiffre, un nom ou un mode de sort : une ligne dans le journal des décisions du document de design.
- Documents et commits en **français**, code en **anglais**.
- Chaque push et chaque PR sont compilés par GitHub Actions (`.github/workflows/build.yml`).

## Licence
Tous droits réservés (pour l'instant). Les noms, visuels et sons de *Small Magic* ne sont pas utilisés.
