package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.Guests;
import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.infusion.SpellWorlds;
import com.tsukanix.arcanum.ruin.Ruins;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** La nuit de crue, et ce que font les monstres touchés face à un joueur caché. */
public class FloodNightGameTests {
	/** Au plus une fois par cinq jours, et un seul tirage par soir. */
	@GameTest
	public void atMostEveryFiveDays(GameTestHelper helper) {
		ServerLevel level = helper.getLevel().getServer().overworld();
		long from = 1_000_000;
		FloodNight.roll(level, from, 0);
		long last = -1;
		int nights = 0;
		for (long day = from + 1; day < from + 60; day++) {
			boolean comes = FloodNight.roll(level, day, day % 2 == 0 ? 0 : 0.9F);
			helper.assertTrue(!FloodNight.roll(level, day, 0), "Deux tirages le même soir");
			if (comes) {
				helper.assertTrue(last < 0 || day - last >= 5, "Trop tôt : " + (day - last));
				last = day;
				nights++;
			}
		}
		helper.assertTrue(nights >= 8, "Seulement " + nights + " nuits");
		helper.assertTrue(!FloodNight.roll(level, last + 5, 0.5F), "Une chance sur trois, pas plus");
		helper.succeed();
	}

	@GameTest
	public void noSleepButTheBedRemembers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel().getServer().overworld();
		Vec3 at = helper.absoluteVec(Vec3.ZERO);
		FloodNight.begin(level);
		level.environmentAttributes().invalidateTickCache();
		BedRule rule = level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, at);
		FloodNight.end(level);
		level.environmentAttributes().invalidateTickCache();
		helper.assertTrue(rule.canSleep() == BedRule.Rule.NEVER && rule.canSetSpawn() == BedRule.Rule.ALWAYS, "Règle du lit : " + rule);
		helper.assertTrue(level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, at).canSleep() == BedRule.Rule.WHEN_DARK, "Le lit devrait resservir");
		helper.succeed();
	}

	/** Un joueur enfermé derrière un mur, et un monstre touché dehors. */
	private static Zombie siege(GameTestHelper helper, Block wall) {
		for (BlockPos b : BlockPos.betweenClosed(0, 1, 0, 6, 4, 7)) {
			boolean shell = b.getX() == 0 || b.getX() == 6 || b.getZ() == 0 || b.getZ() == 7 || b.getY() == 4 || b.getY() == 1;
			helper.setBlock(b, shell ? Blocks.OBSIDIAN : b.getZ() == 4 ? b.getX() == 3 ? wall : Blocks.OBSIDIAN : Blocks.AIR);
		}
		if (wall instanceof DoorBlock) {
			helper.setBlock(new BlockPos(3, 2, 4), wall.defaultBlockState());
			helper.setBlock(new BlockPos(3, 3, 4), wall.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		}
		ServerPlayer p = Guests.survivor(helper);
		p.snapTo(helper.absoluteVec(new Vec3(3.5, 2, 6)));
		Zombie z = helper.spawn(EntityTypes.ZOMBIE, new Vec3(3.5, 2, 2));
		z.setBaby(false);
		Flood.touch(z, Flood.VIOLET);
		z.setTarget(p);
		return z;
	}

	@GameTest(maxTicks = 600)
	public void breaksTwoBlocksToReach(GameTestHelper helper) {
		Zombie z = siege(helper, Blocks.OAK_PLANKS);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 4));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 4));
			helper.assertTrue(BreachGoal.broken(z) == 2, "Cassés : " + BreachGoal.broken(z));
		});
	}

	@GameTest(maxTicks = 800)
	public void ironDoorCountsForOne(GameTestHelper helper) {
		Zombie z = siege(helper, Blocks.IRON_DOOR);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 4));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 4));
			helper.assertTrue(BreachGoal.broken(z) == 1, "Cassés : " + BreachGoal.broken(z));
		});
	}

	@GameTest(maxTicks = 300)
	public void chestsAndObsidianHold(GameTestHelper helper) {
		Zombie z = siege(helper, Blocks.OBSIDIAN);
		BlockPos chest = new BlockPos(2, 2, 2);
		helper.setBlock(chest, Blocks.CHEST);
		helper.assertTrue(!BreachGoal.may(helper.getLevel(), helper.absolutePos(chest)), "Un coffre ne se casse pas");
		helper.runAfterDelay(250, () -> {
			helper.assertTrue(BreachGoal.broken(z) == 0, "L'obsidienne devrait tenir");
			helper.succeed();
		});
	}

	/** Chaque ruine a deux monstres du monde de son sort. */
	@GameTest
	public void everyRuinHasItsBeasts(GameTestHelper helper) {
		for (Ruin r : Ruin.values()) {
			helper.assertTrue(CreatureSpawns.commons(SpellWorlds.of(Ruins.gift(r).spell())).size() == 2, "Aucun monstre pour " + r);
		}
		helper.succeed();
	}
}
