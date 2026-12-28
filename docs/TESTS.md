# Tests automatiques (GameTest)

Les tests tournent dans un **vrai serveur Minecraft de test**, sans fenêtre, avec un monde temporaire dans `build/run/gameTest`. Aucun monde de joueur n'est touché.

```powershell
.\gradlew.bat runGameTest
```

Le résultat apparaît à la fin du log : `All N required tests passed :)` ou la liste des tests échoués.
`.\gradlew.bat build` les lance aussi. **438 tests** (histoire, quêtes, ruines, monstres ; Colisée JcJ, Perce-soleil ; vague 16 : But cosmique ; vague 15, Foreuse titan, Singularité, métropole : banc d'essai et prégénération) (décembre 2026).

**Règle de l'équipe T :** on lance `build` en local et on pousse dès que tout passe. La CI GitHub les relance à chaque
push, mais on ne l'attend pas (elle a déjà mis plus de 20 minutes).

## Ce qui est testé

| Fichier | Contenu |
|---|---|
| `src/gametest/java/.../spell/SpellSmokeGameTests.java` | **Chaque sort** est lancé par un joueur de test, maintenu, reçoit deux clics gauches, puis est relâché. Le test échoue si le sort lance une exception ou ne se termine pas. |
| `src/gametest/java/.../spell/EngineGameTests.java` | Moteur : mana (dépense, plafond, régénération, toujours 100 % en créatif), recharge (coupée par défaut en vague 6, mais le mécanisme est encore testé), dégâts ×2,5, un seul sort à la fois, isolation des exceptions, `SpellWorldEdits` (liste noire, dureté, coffres, journal, `take`), `SpellBudget` (256 blocs/tick puis file), `EntityHold`, `canAffect` (règle JcJ), commandes `/arcanum`. |
| `src/gametest/java/.../spell/GameplayGameTests.java` | Vagues 13 à 15 : table de rechargement (ingrédients consommés, recharge à plein), sanctuaire (coffre de 1 à 4 bâtons pleins), bâton vierge du Colisée (seulement un sort de son tier, choix définitif), armure d'archimage (saut, esquive, recharges séparées, pas de dégâts de chute), Rempart de mana (20 % passent, coup mortel → demi-cœur contre 20 mana), métropole unique (300 à 400 quartiers, centrée sur l'origine). |
| `src/gametest/java/.../arena/ArenaGameTests.java` | Grand Colisée (`/arcanum pvp`) : plan de l'arène, droits des commandes, partie entière (loge, équipement, mort, réapparition, sortie et retour, barrière, réparation, fin), joueur rendu à l'identique même après un plantage, ciel de l'arène sans toucher l'heure du monde normal, et arène intacte après un vrai Soleil volé, une vraie Lune volée et une vraie Foreuse titan, y compris à la partie suivante. `testmixin/GameTestServerMixin` ajoute la dimension du mod au serveur de test, qui l'ignore sinon. |
| `src/gametest/java/.../world/CityGenBench.java` | Banc d'essai de la génération de la métropole : ne fait rien sauf avec `ARCANUM_BENCH=1` ; écrit les temps dans le log (`[bench]`). |
| `src/gametest/java/.../world/MedievalRealmGameTests.java` | Équipe J : le pack « Royaume médiéval » se charge et une cité entière se pose (`/place structure`), avec villageois et golems. |
| `src/gametest/java/.../spell/TeamJSpellGameTests.java` | Effets précis des sorts de l'équipe J : Braise touche sa cible, Frimas gèle l'eau, Rafale repousse, Floraison donne Régénération, Soleil volé raté rend la mana sans cooldown. |
| `src/gametest/java/.../spell/StolenSunBlastGameTests.java` | Explosion du Soleil volé, en petit : rien ne tombe (coffre plein, torches, sable, arbre, créatures), butin normal pour les autres morts, sol et dégâts qui suivent le front. |
| `src/gametest/java/.../spell/LotFourGameTests.java`, `LotFiveGameTests.java` | Quatrième lot (tier 2) et cinquième lot (tier 3) : chiffres des fiches, parade de chaque sort, plus rien à la fin, particules et ms par tick (`[lot4]`, `[lot5]` dans le journal). |
| `src/gametest/java/.../spell/LotOneGameTests.java` | Premier lot des nouveaux sorts (Grappin runique, Mur levé, Mascaret, Orgue des tempêtes) : chiffres des fiches, terrain rendu, allié épargné, puis les trois derniers à la suite avec particules et ms par tick (`[lot 1]` dans le journal). Sa classe `Stage` (terrain à part, lanceur, cibles, tout rendu à la fin) sert de modèle aux lots suivants. |
| `src/gametest/java/.../spell/UltimatesGameTests.java` | Ultimes des raids (Cohorte de pierre, Aube première, Baleine céleste) : chiffres des fiches, nettoyage, alliés épargnés, coupure pendant le lancement ; le raid qui les promet les donne. Mesures : `[ultimes]` dans le journal. |
| `src/gametest/java/.../spell/LastUltimatesGameTests.java` | Colonne du zénith, Domaine du verdict : chiffres des fiches, parades (courir, s'abriter sous un toit, Égide, sceaux), coupure, nettoyage |
| `src/gametest/java/.../raid/RaidWeakPointGameTests.java` | Points faibles des gardiens : gain d'une arme, bon côté, cristal caché, coupure au troisième coup, cristal posé sur la boîte de chaque corps, armure froide brisée à l'arme |
| `src/gametest/java/.../quest/QuestGameTests.java` | Étapes de quête, seul et en groupe, objets perdus qu'un habitant redonne |
| `src/gametest/java/.../city/CitizenGameTests.java` | Villageois de Hautaccord : ils marchent sans tomber ni passer un mur, ne se blessent pas, ne vendent rien, ne sont pas sauvegardés, et chaque quartier a ses phrases |
| `src/gametest/java/.../ruin/CampGameTests.java` | Avant-postes et quartier général de la secte |
| `src/gametest/java/.../world/TestMapGameTests.java` | Map de test : type de monde, place d'arrivée, panneaux, textes. L'écart entre les lieux est dans `HautaccordGameTests` |
| `src/gametest/java/.../creature/CreatureGameTests.java` | La crue, les 36 monstres des mondes |
| `src/gametest/java/.../infusion/InfusionGameTests.java` | Table d'infusion, Bassin des souvenirs, bibliothèques, cadeaux des minerais |
| `src/gametest/java/.../weapon/ElementArrowGameTests.java` | Flèches élémentaires : jamais épuisées avec les quatre arcs, copies impossibles à ramasser, effet de chaque élément |
| `src/gametest/java/.../spell/WorldTreeGameTests.java` | Arbre du monde : dessin, soins, protection et sa fin, réparations, cultures, constructions épargnées, un seul arbre par endroit, retrait, ciel ouvert, petit arbre provisoire, temps par tick |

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

## Joueurs invités et essais capricieux

- Dans un nouvel essai, créer les joueurs avec `Guests.invite(helper)`. Un faux joueur oublié entre dans le match JcJ suivant et le fait échouer. `runBeforeTestEnd` ne suffit pas : il n'agit qu'à l'expiration du délai.
- Un seul groupe : `JAVA_TOOL_OPTIONS="-Dfabric-api.gametest.filter=arcanum-gametest:*quest_game*"` devant la commande.
- Un groupe peut occuper 7 à 8 minutes sans rien afficher : ce n'est pas un blocage.
- Échecs déjà vus au milieu d'une suite, jamais seuls : `late_parry_counts_at100ms` et `tidal_bore_carries` (cause inconnue), `bridge_game_tests_match` (portable chargé).

## Limites

- Le joueur de test est un faux joueur, en mode créatif : rien côté client n'est testé (rendu, particules affichées, touches, molette).
- Il est protégé 3 s après son arrivée : pour tester des dégâts, appeler directement le calcul (ex. `ManaBulwarkSpell.absorb`) plutôt que `hurtServer`.
- La génération du monde réel n'est pas testée (le monde de test est plat) : le placement de la métropole est vérifié par calcul, l'apparition au centre ne l'est qu'en jeu.
- Les tests vérifient que le jeu ne plante pas et que les règles du moteur sont respectées, pas que le sort est amusant. **Le test en jeu par un humain reste nécessaire.**
- `gradlew runLabo` (variable `ARCANUM_LAB`, voir `BlastLab`) lance le vrai sort dans un vrai client, avec un monde neuf sous `build/run/labo` : captures, durée des ticks, images par seconde. Jamais livré.

## Laboratoire des sorts et du combat

Un vrai Minecraft (`build/run/labo`) prend les captures tout seul, dans la salle d'entraînement. Rien n'est livré aux joueurs.

- `ARCANUM_LAB=room` : la salle, un coup, une réaction, un combo, le journal, puis coup reçu, parade, garde et esquive.
- `ARCANUM_LAB=spell:ember+rift` (ou `spell:tier1`, et `:jour` ou `:nuit`) : chaque sort vu par le lanceur, par la cible et de loin, avec la durée des ticks et les particules.
- `ARCANUM_LAB_OUT` : dossier des captures, qui doit exister. Puis `python tools/labo/planche.py captures planches` : une image par sort.
- Un sort qui dépend du ciel règle l'heure au début de son test (`GameTestSupport.time`).
- `ARCANUM_LAB=menu` : les pages du menu, puis une partie de drapeau. `ARCANUM_LAB=map:colosseum` : une carte vue de partout.
