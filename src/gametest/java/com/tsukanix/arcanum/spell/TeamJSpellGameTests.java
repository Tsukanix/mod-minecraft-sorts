package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.mana.Mana;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Tests ciblés des sorts de l'équipe J (Braise, Frimas, Rafale, Floraison, Soleil volé) : on vérifie l'effet
 * attendu, pas seulement l'absence de plantage (voir {@link SpellSmokeGameTests} pour ça).
 *
 * <p>Repère : le joueur de test regarde vers le sud (+z, lacet 0) ; l'angle donné est l'inclinaison vers le bas.
 */
public class TeamJSpellGameTests {
	private static Spell spell(GameTestHelper helper, String path) {
		Spell spell = SpellRegistry.get(Arcanum.id(path));
		helper.assertTrue(spell != null, "Sort introuvable : arcanum:" + path);
		return spell;
	}

	private static void stoneFloor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	/** Braise chargée à fond : la boule de feu touche le cochon devant le lanceur. */
	@GameTest(maxTicks = 120)
	public void emberHitsTarget(GameTestHelper helper) {
		stoneFloor(helper);
		Spell ember = spell(helper, "ember");
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 0.5), 12);
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 5));
		pig.setNoAi(true);
		float before = pig.getHealth();
		helper.assertTrue(SpellCaster.press(player, ember), "lancement de Braise");
		helper.runAfterDelay(ember.stats().chargeTicks() + 2, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(ember.stats().chargeTicks() + 40, () -> {
			GameTestSupport.remove(helper, player);
			helper.assertTrue(!pig.isAlive() || pig.getHealth() < before, "le cochon doit être touché par la boule de feu");
			helper.succeed();
		});
	}

	/**
	 * Frimas : l'eau source dans le cône gèle. La glace givrée (comme Semelles givrantes) refond vite en plein jour :
	 * on la guette à chaque tick au lieu de regarder un seul instant.
	 */
	@GameTest(maxTicks = 80)
	public void rimeFreezesWater(GameTestHelper helper) {
		stoneFloor(helper);
		BlockPos water = new BlockPos(4, 0, 3);
		helper.setBlock(water, Blocks.WATER);
		Spell rime = spell(helper, "rime");
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 1.5), 45);
		helper.assertTrue(SpellCaster.press(player, rime), "lancement de Frimas");
		int[] tick = {0};
		boolean[] done = {false};
		helper.onEachTick(() -> {
			if (done[0]) {
				return;
			}
			tick[0]++;
			boolean frozen = helper.getLevel().getBlockState(helper.absolutePos(water)).is(Blocks.FROSTED_ICE);
			if (frozen || tick[0] >= 40) {
				done[0] = true;
				SpellCaster.release(player, false);
				GameTestSupport.remove(helper, player);
				if (frozen) {
					helper.succeed();
				} else {
					helper.fail("l'eau devant le lanceur n'a jamais gelé en 40 ticks");
				}
			}
		});
	}

	/**
	 * Rafale : le cochon dans le cône reçoit une poussée vers l'avant (+z). On lit sa vitesse juste après le relâchement :
	 * la poussée s'ajoute à sa vitesse tout de suite, même sans IA (sans IA, il ne bougerait pas ensuite, d'où la lecture immédiate).
	 */
	@GameTest(maxTicks = 100)
	public void gustPushesTarget(GameTestHelper helper) {
		stoneFloor(helper);
		Spell gust = spell(helper, "gust");
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 1.5), 15);
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 4));
		pig.setNoAi(true); // immobile jusqu'au souffle : avec son IA, il sortait parfois du cône en marchant
		helper.assertTrue(SpellCaster.press(player, gust), "lancement de Rafale");
		helper.runAfterDelay(gust.stats().chargeTicks() + 2, () -> {
			SpellCaster.release(player, false);
			double vz = pig.getDeltaMovement().z;
			GameTestSupport.remove(helper, player);
			helper.assertTrue(vz > 0.3, "le cochon doit être poussé vers l'avant (vitesse z = " + vz + ")");
			helper.succeed();
		});
	}

	/** Floraison : un animal dans la zone visée reçoit Régénération. */
	@GameTest(maxTicks = 80)
	public void bloomRegeneratesAnimals(GameTestHelper helper) {
		GameTestSupport.floor(helper);
		Spell bloom = spell(helper, "bloom");
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 1.5), 50);
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 3));
		pig.setNoAi(true);
		helper.assertTrue(SpellCaster.press(player, bloom), "lancement de Floraison");
		helper.runAfterDelay(25, () -> {
			boolean regen = pig.hasEffect(MobEffects.REGENERATION);
			SpellCaster.release(player, false);
			GameTestSupport.remove(helper, player);
			helper.assertTrue(regen, "le cochon doit recevoir Régénération");
			helper.succeed();
		});
	}

	/** Soleil volé sans regarder le soleil : rien ne part, la mana est rendue, pas de cooldown. */
	@GameTest(maxTicks = 120)
	public void stolenSunMisfireRefunds(GameTestHelper helper) {
		Spell sun = spell(helper, "stolen_sun");
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), 90); // regarde le sol
		Mana.setInfinite(player, false);
		Mana.set(player, 100);
		helper.assertTrue(SpellCaster.press(player, sun), "lancement de Soleil volé");
		helper.runAfterDelay(sun.stats().chargeTicks() + 5, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(sun.stats().chargeTicks() + 10, () -> {
			float mana = Mana.get(player).current();
			long cd = SpellCaster.cooldownLeft(player, sun);
			boolean active = SpellCaster.isActive(player);
			GameTestSupport.remove(helper, player);
			helper.assertFalse(active, "le sort doit être terminé");
			helper.assertTrue(mana >= 99, "la mana doit être rendue (valeur : " + mana + ")");
			helper.assertValueEqual(cd, 0L, "pas de cooldown après un raté");
			helper.succeed();
		});
	}
}
