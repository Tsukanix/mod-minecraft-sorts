# Tests automatiques (GameTest)

Les tests tournent dans un **vrai serveur Minecraft de test**, sans fenêtre, avec un monde temporaire dans `build/run/gameTest`. Aucun monde de joueur n'est touché.

```powershell
.\gradlew.bat runGameTest
```

Le résultat apparaît à la fin du log : `All N required tests passed :)` ou la liste des tests échoués.
La CI GitHub les lance à chaque push et à chaque PR, après `build`.

## Ce qui est testé

| Fichier | Contenu |
|---|---|
| `src/gametest/java/.../spell/SpellSmokeGameTests.java` | **Chaque sort** est lancé par un joueur de test, maintenu, reçoit deux clics gauches, puis est relâché. Le test échoue si le sort lance une exception ou ne se termine pas. |
| `src/gametest/java/.../spell/EngineGameTests.java` | Moteur : mana (dépense, plafond, régénération, toujours 100 % en créatif), recharge (coupée par défaut en vague 6, mais le mécanisme est encore testé), dégâts ×2,5, un seul sort à la fois, isolation des exceptions, `SpellWorldEdits` (liste noire, dureté, coffres, journal, `take`), `SpellBudget` (256 blocs/tick puis file), `EntityHold`, `canAffect` (règle JcJ), commandes `/arcanum`. |
| `src/gametest/java/.../spell/TeamJSpellGameTests.java` | Effets précis des sorts de l'équipe J : Braise touche sa cible, Frimas gèle l'eau, Rafale repousse, Floraison donne Régénération, Soleil volé raté rend la mana sans cooldown. |
| `src/gametest/java/.../spell/StolenSunBlastGameTests.java` | Explosion du Soleil volé, en petit : rien ne tombe (coffre plein, torches, sable, arbre, créatures), butin normal pour les autres morts, sol et dégâts qui suivent le front. |

- **Effets** (#37) : chaque test fumée vérifie que le sort affiche son cercle de lancement et qu'aucune entité d'effet (`arcanum.fx`) ne reste 60 ticks après sa fin. `fxScopeCleansUp` vérifie les plafonds et la fermeture ; `orphanFxEntityIsRemoved` vérifie le nettoyage après un arrêt brutal.

## Règle : nouveau sort = nouveau test fumée

Dans `SpellSmokeGameTests` :

1. ajouter le nom du sort dans `COVERED` ;
2. ajouter une méthode :

```java
@GameTest(maxTicks = MAX)
public void monSort(GameTestHelper helper) {
	run(helper, "mon_sort", -1, 30); // -1 = durée de maintien selon les stats ; 30 = regard vers le bas
}
```

Sinon, le test `everySpellIsCovered` échoue et la CI devient rouge.

Les joueurs de test (`GameTestSupport.player`) sont créés en créatif par Minecraft ; on leur retire les pouvoirs de construction du créatif (`instabuild`) pour que la mana se comporte comme pour un joueur normal. Les tests fumée de la Gueule du vide, du Cyclone et d'Annihilation visent droit vers le bas : leurs effets doivent rester dans la zone de leur test (les tests tournent en même temps, côte à côte).

Pour tester un comportement précis (bloc gelé, dégâts infligés…), ajouter une méthode `@GameTest` dans un nouveau fichier de `src/gametest/java/com/tsukanix/arcanum/spell/` et le déclarer dans `src/gametest/resources/fabric.mod.json` (`fabric-gametest`). `EngineGameTests` sert d'exemple.

## Limites

- Le joueur de test est un faux joueur, en mode créatif : rien côté client n'est testé (rendu, particules affichées, touches, molette).
- Les tests vérifient que le jeu ne plante pas et que les règles du moteur sont respectées, pas que le sort est amusant. **Le test en jeu par un humain reste nécessaire.**
- `gradlew runLabo` (variable `ARCANUM_LAB`, voir `BlastLab`) lance le vrai sort dans un vrai client, avec un monde neuf sous `build/run/labo` : captures, durée des ticks, images par seconde. Jamais livré.
