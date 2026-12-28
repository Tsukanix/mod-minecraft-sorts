# 11 Recettes : ajouter quelque chose à la main

[← Guide](README.md) · précédent : [10 Progression et monde](10-progression-et-monde.md) · suivant : [12 Tests et outils](12-tests-et-outils.md)

[Un sort](#ajouter-un-sort) · [Un réglage](#ajouter-un-réglage) · [Une particule](#ajouter-une-particule) · [Un paquet](#ajouter-un-paquet-réseau) · [Un raid](#ajouter-un-raid) · [Une attaque de boss](#ajouter-une-attaque-à-un-boss) · [Une carte](#ajouter-une-carte) · [Un test](#ajouter-un-test)

Avant de commencer, créez une branche : `git switch -c ma-branche`. On peut ainsi toujours revenir en arrière.

## La boucle de travail

```mermaid
flowchart LR
    a["Une petite modification"] --> b["gradlew build"]
    b --> c{"Vert ?"}
    c -->|"non"| d["Lire la première erreur, pas la dernière"]
    d --> a
    c -->|"oui"| e["gradlew runClient : essayer en jeu"]
    e --> f{"Bien ?"}
    f -->|"non"| a
    f -->|"oui"| g(["Commit"])
```

## Ajouter un sort

```mermaid
flowchart TD
    a(["Une idée"]) --> b["1. Choisir le mode et le tier"]
    b --> c["2. La classe du sort"]
    c --> d["3. L'inscrire : Spells, SpellTiers, SpellColors, Element, ArenaDamage"]
    d --> e["4. Le bâton : objet, modèle, texture, recette"]
    e --> f["5. Les textes en trois langues"]
    f --> g["6. Le test fumée"]
    g --> h["7. gradlew build, puis essai en jeu"]
    h --> i(["8. Fiche du guide et journal"])
```

### 1. Choisir le mode

```mermaid
flowchart TD
    a(["Que fait le joueur ?"]) --> b{"Il clique, et ça part ?"}
    b -->|"oui"| tap["TAP"]
    b -->|"non"| c{"Il maintient pour rendre le sort plus fort ?"}
    c -->|"oui"| charge["CHARGE"]
    c -->|"non"| d{"Il maintient, et ça agit pendant ce temps ?"}
    d -->|"oui, l'effet suit son regard"| steer["STEER"]
    d -->|"oui, sinon"| channel["CHANNEL"]
    d -->|"non"| e{"Il doit attendre avant que ça parte tout seul ?"}
    e -->|"oui"| primed["PRIMED"]
    e -->|"non, plusieurs gestes"| seq["SEQUENCE"]
```

### 2. La classe

Créez `src/main/java/com/tsukanix/arcanum/spell/impl/StarBurstSpell.java`. Voici un exemple complet et volontairement simple : un éclat à l'endroit visé.

```java
package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Éclat d'étoile : une petite explosion de lumière à l'endroit visé. TAP, tier 1, attaque. */
public class StarBurstSpell extends Spell {
	/** 8 de mana, 20 ticks de recharge, 24 blocs de portée. */
	private static final SpellStats STATS = SpellStats.tap(8, 20, 24);
	private static final double RADIUS = 3;
	private static final float DAMAGE = 5;

	public StarBurstSpell() {
		super(Arcanum.id("star_burst"));
	}

	@Override
	public CastMode mode() {
		return CastMode.TAP;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerLevel level = ctx.level();
		Vec3 at = ctx.aimHit(STATS.range()).getLocation();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), at.x, at.y, at.z, 30, 1, 1, 1, 0.1);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(RADIUS), ctx::canAffect)) {
			ctx.damage(target, DAMAGE);
		}
	}
}
```

À retenir :

- la mana, la recharge, le cercle de lancement et le nettoyage sont faits par le moteur ;
- `ctx::canAffect` n'est pas facultatif : sans lui, le sort blesse les alliés et les joueurs protégés ;
- pour un sort qui dure, voyez un sort du même mode, par exemple [`EmberSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/EmberSpell.java) (`CHARGE`) ou [`RimeSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/RimeSpell.java) (`CHANNEL`).

**Un sort qui continue seul** : demandez-le dans `onPress` ou `onRelease`, gardez l'état dans le contexte, et finissez vous-même.

```java
private static final class State {
	int age;
}

@Override
public void onPress(SpellContext ctx) {
	ctx.setState(new State());
	ctx.keepAlive();
}

@Override
public void onTick(SpellContext ctx) {
	State s = ctx.state();
	if (++s.age >= 40) {
		ctx.end(); // onEnd sera appelé, les effets seront retirés
	}
}
```

### 3. L'inscrire

| Fichier | Ligne à ajouter |
|---|---|
| [`Spells`](../../src/main/java/com/tsukanix/arcanum/spell/Spells.java), avant `TEST` | `public static final Spell STAR_BURST = SpellRegistry.register(new StarBurstSpell());` |
| [`SpellTiers`](../../src/main/java/com/tsukanix/arcanum/spell/SpellTiers.java) | `Map.entry("star_burst", 1)`, et `"star_burst"` dans `BETA` : un nouveau sort est « bêta » |
| [`SpellColors`](../../src/main/java/com/tsukanix/arcanum/particle/SpellColors.java) | `Map.entry("star_burst", 0xFFE27A)` |
| [`Element`](../../src/main/java/com/tsukanix/arcanum/combat/Element.java) | `Map.entry("star_burst", STAR)` |
| [`ArenaDamage`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaDamage.java) (équipe J : demander) | pourcentage de vie, et dégâts de base d'un lancement complet |

### 4. Le bâton

Dans `src/main/resources/assets/arcanum/` :

`items/star_burst_staff.json`

```json
{
  "model": {
    "type": "minecraft:model",
    "model": "arcanum:item/staff/star_burst"
  }
}
```

`models/item/staff/star_burst.json`

```json
{
  "parent": "minecraft:item/handheld",
  "textures": {
    "layer0": "arcanum:item/staff/star_burst"
  }
}
```

La texture va dans `textures/item/staff/star_burst.png` (`tools/textures/hd/batons.ps1` les dessine). L'objet lui-même est créé tout seul par [`ModItems`](../../src/main/java/com/tsukanix/arcanum/item/ModItems.java).
La recette est dans `src/main/resources/data/arcanum/recipe/`. Pour un tier 2 ou 3, ajoutez une ligne dans `tools/recettes_batons.py` et lancez-le. Pour un tier 1, copiez `ember_staff.json`. Un tier 4 ne se fabrique pas : un raid le donne (`RaidDef`, champ `ultimate`).

### 5. Les textes

Les mêmes clés dans `lang/fr_ca.json`, `lang/fr_fr.json` et `lang/en_us.json` :

```json
"spell.arcanum.star_burst": "Star Burst",
"spell.arcanum.star_burst.desc": "Une petite explosion de lumière à l'endroit visé.",
"spell.arcanum.star_burst.damage": "12,5 autour du point visé",
"spell.arcanum.star_burst.defense": "aucune",
"spell.arcanum.star_burst.duration": "instantané",
"item.arcanum.star_burst_staff": "Bâton : Star Burst"
```

Les dégâts affichés sont ceux **après** `damageMultiplier` : 5 × 2,5 = 12,5. Les noms de sorts et les titres de musiques ne se traduisent pas : le même texte dans les trois fichiers. Le test `LangGameTests` surveille les deux règles.

N'écrivez jamais « bêta » dans ces textes : le jeu l'ajoute au nom du sort et du bâton (`Spell.displayName()`) tant que le sort est dans `SpellTiers.BETA`. **Pour le rendre officiel, retirez-le de cette liste**, une fois son histoire et ses structures dans le mod ([la règle](../histoire/regles.md)).

### 6. Le test

Dans `SpellSmokeGameTests` : ajoutez `"star_burst"` à `COVERED`, puis la méthode.

```java
@GameTest(maxTicks = MAX)
public void starBurst(GameTestHelper helper) {
	run(helper, "star_burst", -1, 30);
}
```

### Liste de contrôle

- [ ] `canAffect` avant chaque dégât ou poussée
- [ ] rien d'un lancement dans un champ de la classe du sort
- [ ] blocs changés par `ctx.edits()` ou les outils de [06](06-effets-et-monde.md#quel-outil-pour-quel-travail)
- [ ] tout ce qui est pris est rendu dans `onEnd`
- [ ] `null` vérifié après `ctx.fx().model(...)`
- [ ] fiche dans `docs/guide/sorts/`, ligne dans le journal de `docs/DESIGN-SORTS.md`

## Ajouter un réglage

Dans [`ArcanumConfig`](../../src/main/java/com/tsukanix/arcanum/ArcanumConfig.java), deux endroits :

```java
DEFAULTS.put("starBurst.damage", "5");

/** Dégâts de base de l'Éclat d'étoile, avant {@code damageMultiplier}. */
public static float starBurstDamage() {
	return number("starBurst.damage");
}
```

Puis complétez la Javadoc de la classe et le tableau de [02](02-demarrage-et-reglages.md#les-réglages-du-serveur). Les fichiers déjà créés chez les joueurs reçoivent la nouvelle clé au prochain lancement.
Lisez le réglage **au moment du lancement**, pas dans une constante : elle serait calculée une seule fois.

## Ajouter une particule

```mermaid
flowchart LR
    a["Texture PNG blanche"] --> b["particles/nom.json"]
    b --> c["ArcanumParticles : register"]
    c --> d["ArcanumParticle : Kind et ses réglages"]
    d --> e["ArcanumParticle : register(type, Kind)"]
    e --> f(["sendParticles"])
```

1. `assets/arcanum/textures/particle/comet.png`, blanche : la couleur du sort la teinte.
2. `assets/arcanum/particles/comet.json` : `{ "textures": ["arcanum:comet"] }`.
3. [`ArcanumParticles`](../../src/main/java/com/tsukanix/arcanum/particle/ArcanumParticles.java) : `public static final ParticleType<ArcanumParticleOptions> COMET = register("comet");`
4. [`ArcanumParticle`](../../src/client/java/com/tsukanix/arcanum/client/particle/ArcanumParticle.java) (client) : `COMET` dans l'énumération `Kind`, un `case COMET` dans le constructeur (durée, taille, gravité), et la ligne `register(ArcanumParticles.COMET, Kind.COMET);`.

## Ajouter un paquet réseau

```mermaid
flowchart LR
    a["Record MonPayload : TYPE et CODEC"] --> b["ArcanumNetwork : PayloadTypeRegistry"]
    b --> c{"Dans quel sens ?"}
    c -->|"vers le client"| d["Client : registerGlobalReceiver"]
    c -->|"vers le serveur"| e["ArcanumNetwork : registerGlobalReceiver"]
    e --> f["Tout revérifier : le client peut mentir"]
    d --> g(["send, si canSend"])
```

Prenez [`ScopePayload`](../../src/main/java/com/tsukanix/arcanum/network/ScopePayload.java) comme modèle : 17 lignes, avec son enregistrement dans [`ArcanumNetwork`](../../src/main/java/com/tsukanix/arcanum/network/ArcanumNetwork.java), son envoi dans [`SunpiercerSpell`](../../src/main/java/com/tsukanix/arcanum/spell/impl/SunpiercerSpell.java) et sa réception dans [`Scope`](../../src/client/java/com/tsukanix/arcanum/client/scope/Scope.java).

- Le paquet s'enregistre dans `src/main`, jamais dans `src/client` : le serveur doit le connaître aussi.
- Vérifiez toujours `ServerPlayNetworking.canSend(joueur, TYPE)` avant l'envoi.
- Avant d'en créer un, regardez si une particule, une entité ou un attachement synchronisé ne suffit pas.

## Ajouter un raid

```mermaid
flowchart TD
    a(["Une carte existe déjà"]) --> b["1. raid/boss/NomRaid : DEF avec ses étapes"]
    b --> c["2. raid/boss/NomBrain : le boss"]
    c --> d["3. tools/raid/modeles.py : forme et texture"]
    d --> e["4. Une ligne dans Raids.init"]
    e --> f["5. dimensions.py copies carte : deux copies"]
    f --> g["6. Lieu : RaidSites et tools/raid/lieux.py"]
    g --> h["7. Relique, succès, musique, textes"]
    h --> i["8. Tests"]
```

La liste d'étapes est du code ordinaire. Celle du Colisée, en entier :

```java
public static final RaidDef DEF = new RaidDef("colosseum",
	raid -> List.of(new WaveStage(raid, 2, ChampionRaid::wave), new ChoiceStage(raid)),
	raid -> new BossStage(raid, Component.translatable("raid.arcanum.champion"), Component.translatable("raid.arcanum.champion.last"), ChampionRaid::champion),
	ChampionRaid::wave, "cosmic_goal", RaidScore.Tracks.of("colosseum", 8, 4));
```

Dans l'ordre : la carte, les étapes, le boss, les vagues, l'ultime gagné, la musique. Le test `seal` refuse un raid sans lieu. Le reste est dans [« Écrire un raid »](../GRAND-CHANTIER.md).

## Ajouter une attaque à un boss

Une attaque est une méthode qui reçoit `t`, le nombre de ticks depuis son début. Exemple tiré de [`StatueBrain`](../../src/main/java/com/tsukanix/arcanum/raid/boss/StatueBrain.java) :

```java
private void hammer(int t) {
	if (t == 0) {                                    // annonce
		spot = body.position().add(Vec3.directionFromRotation(0, yaw).scale(2));
		body.gesture(RaidPose.SLAM_READY, 28);
		dangerDisc(spot, 3.2, 28);
	} else if (t == 28) {                            // coup : même endroit, même rayon
		body.gesture(RaidPose.SLAM, 12);
		sound(SoundEvents.ANVIL_LAND, 0.7F, 0.6F);
		hitDisc(spot, 3.2, 8, 0.7, false);
	}
}
```

Elle se lance depuis `idle()` : `start(new Move("hammer", 50, this::hammer));`. Le 50 comprend le repos après le coup.

Règles : annoncer 0,8 s au moins (16 ticks), 1,2 s pour une grosse attaque ; frapper exactement la forme annoncée ; laisser un repos.

## Ajouter une carte

Le paquet `arena` appartient à l'équipe J : parlez-lui-en d'abord.

1. Une classe `NomPlan extends ArenaCanvas`, qui dessine la carte. Commencez par lire [`TrainingPlan`](../../src/main/java/com/tsukanix/arcanum/arena/TrainingPlan.java) : une centaine de lignes.
2. Une ligne dans [`ArenaMaps`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaMaps.java).
3. `python tools/maps/dimensions.py nom`, qui écrit la dimension, le ciel et l'horloge. Pour un raid : `python tools/maps/dimensions.py copies nom`.
4. Un test sur le modèle de `ForgeGameTests` : on peut aller partout à pied, et les deux camps sont à la même distance du milieu.

Le plan doit toujours rendre la même réponse pour la même position. Pas de `Math.random()` : sinon la réparation « corrige » la carte sans fin.

## Ajouter un monstre d'un monde

1. Sa classe dans `creature`, sur le modèle de `Cabotin`.
2. Son modèle et son animation : `tools/creatures/modeles.py`, puis `CreatureRenderer` et `CreatureAnimator`.
3. Une ligne dans `CreatureSpawns` : son pays et sa fréquence. Il n'apparaît qu'en mode aventure.
4. Son butin, son nom dans les trois langues, un test dans `CreatureGameTests`.
5. Son œuf d'apparition : il se crée tout seul dès que le monstre est dans `CreatureSpawns.all()`. Il reste à le dessiner (une ligne dans `tools/textures/oeufs.py`, puis le lancer) et à le nommer dans les trois langues (`item.arcanum.<nom>_spawn_egg`).

## Ajouter un test

Un test est une méthode `@GameTest` dans `src/gametest/java`. Une **nouvelle classe** se déclare aussi dans `src/gametest/resources/fabric.mod.json`, sinon elle ne tourne jamais.

```java
@GameTest(maxTicks = 80)
public void starBurstHitsTarget(GameTestHelper helper) {
	GameTestSupport.floor(helper);
	Spell spell = Spells.STAR_BURST;
	ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 0.5), 12);
	Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 5));
	pig.setNoAi(true);
	float before = pig.getHealth();
	helper.assertTrue(SpellCaster.press(player, spell), "le sort doit partir");
	helper.runAfterDelay(5, () -> {
		GameTestSupport.remove(helper, player);
		helper.assertTrue(!pig.isAlive() || pig.getHealth() < before, "le cochon doit être touché");
		helper.succeed();
	});
}
```

> Les exemples de cette page suivent les signatures du code actuel, mais « Éclat d'étoile » n'existe pas dans le mod : ses extraits n'ont pas été compilés.
