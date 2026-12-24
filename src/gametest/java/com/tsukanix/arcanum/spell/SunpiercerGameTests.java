package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.impl.SunpiercerSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Perce-soleil : trois tirs exactement, dégâts, tunnel de 2 × 2, Égide, et rien de dépensé sans tir. En l'air, loin des autres tests. */
public class SunpiercerGameTests {
	private static final String ENV = "arcanum:sunpiercer";
	/** Le mur à percer : de z = 10 à 12, sur 8 × 8. */
	private static final int WALL = 10;
	private static final int THICK = 3;

	private static Pig pig(GameTestHelper helper, double x, double y, double z) {
		Pig pig = helper.spawn(EntityTypes.PIG, new Vec3(x, y, z));
		pig.setNoAi(true);
		pig.setNoGravity(true);
		pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
		pig.setHealth(500);
		return pig;
	}

	private static void wall(GameTestHelper helper, int y) {
		for (int x = 0; x < 8; x++) {
			for (int dy = -3; dy < 5; dy++) {
				for (int z = 0; z < THICK; z++) {
					helper.setBlock(x, y + dy, WALL + z, Blocks.STONE);
				}
			}
		}
	}

	private static List<BlockPos> holes(GameTestHelper helper, int y, int z) {
		List<BlockPos> holes = new ArrayList<>();
		for (int x = 0; x < 8; x++) {
			for (int dy = -3; dy < 5; dy++) {
				BlockPos p = new BlockPos(x, y + dy, z);
				if (helper.getBlockState(p).isAir()) {
					holes.add(p);
				}
			}
		}
		return holes;
	}

	private static ServerPlayer shooter(GameTestHelper helper, int y) {
		helper.setBlock(4, y - 1, 1, Blocks.STONE);
		return GameTestSupport.player(helper, new Vec3(4.5, y, 1.5), 0);
	}

	/** Un clic à chaque tick pendant trois secondes : trois tirs, pas un de plus, espacés de 0,4 s. */
	@GameTest(maxTicks = 100, environment = ENV)
	public void sunpiercerThreeShots(GameTestHelper helper) {
		int y = 40;
		wall(helper, y);
		ServerPlayer player = shooter(helper, y);
		Pig front = pig(helper, 4.5, y + 1, 7.5);
		Pig behind = pig(helper, 4.5, y + 1, 15.5);
		Pig aside = pig(helper, 0.5, y + 1, 7.5);
		SpellCaster.secondary(player); // sans viser : rien
		helper.assertTrue(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("sunpiercer"))), "press() refusé");
		int[] tick = { 0 };
		float[] last = { 500 };
		List<Integer> shots = new ArrayList<>();
		helper.onEachTick(() -> {
			tick[0]++;
			if (front.getHealth() < last[0]) {
				helper.assertTrue(Math.abs(last[0] - front.getHealth() - 40) < 0.01, "Une balle doit faire 40 : " + (last[0] - front.getHealth()));
				last[0] = front.getHealth();
				shots.add(tick[0]);
			}
			// Le recul pousse les cibles : on les garde sur la ligne.
			front.snapTo(helper.absoluteVec(new Vec3(4.5, y + 1, 7.5)));
			behind.snapTo(helper.absoluteVec(new Vec3(4.5, y + 1, 15.5)));
			if (tick[0] < 60) {
				SpellCaster.secondary(player);
				return;
			}
			if (tick[0] > 60) {
				return;
			}
			SpellCaster.release(player, false);
			helper.assertTrue(shots.size() == SunpiercerSpell.BULLETS, "Trois tirs attendus : " + shots);
			for (int i = 1; i < shots.size(); i++) {
				helper.assertTrue(shots.get(i) - shots.get(i - 1) >= 8, "Tirs trop rapprochés : " + shots);
			}
			helper.assertTrue(behind.getHealth() == front.getHealth(), "Le rayon doit traverser le mur et la première cible");
			helper.assertTrue(aside.getHealth() == 500, "Une cible à côté de la ligne ne doit rien prendre");
			helper.assertFalse(SpellCaster.isActive(player), "Le sort doit être fini après la troisième balle");
			for (int z = WALL; z < WALL + THICK; z++) {
				List<BlockPos> holes = holes(helper, y, z);
				helper.assertTrue(holes.size() == 4, "Tunnel de 2 × 2 attendu en z = " + z + " : " + holes);
				BlockPos a = holes.getFirst();
				helper.assertTrue(holes.stream().allMatch(p -> Math.abs(p.getX() - a.getX()) <= 1 && Math.abs(p.getY() - a.getY()) <= 1), "Le trou doit être carré : " + holes);
			}
			AABB area = new AABB(helper.absolutePos(new BlockPos(4, y, WALL))).inflate(12);
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "Le tunnel ne doit pas laisser d'objets");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	/** De biais aussi, le tunnel garde quatre blocs par tranche ; et l'Égide protège blocs et créatures. */
	@GameTest(maxTicks = 60, environment = ENV)
	public void sunpiercerWard(GameTestHelper helper) {
		int y = 70;
		wall(helper, y);
		ServerPlayer player = shooter(helper, y);
		ServerPlayer guard = GameTestSupport.player(helper, new Vec3(4.5, y + 1, 14.5), 0);
		Wards.raise(guard, 0x5CE6F0);
		Pig safe = pig(helper, 4.5, y + 1, 15.5);
		Pig exposed = pig(helper, 4.5, y + 1, 5.5);
		helper.assertTrue(SpellCaster.press(player, SpellRegistry.get(Arcanum.id("sunpiercer"))), "press() refusé");
		helper.runAfterDelay(10, () -> SpellCaster.secondary(player));
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(exposed.getHealth() == 460, "Hors de la bulle, la balle doit toucher : " + exposed.getHealth());
			helper.assertTrue(safe.getHealth() == 500, "Dans la bulle, pas de dégâts");
			helper.assertTrue(holes(helper, y, WALL + 2).isEmpty(), "Les blocs dans la bulle doivent rester");
			Wards.drop(guard);
			player.setYRot(-12);
			player.setXRot(4);
		});
		helper.runAfterDelay(22, () -> SpellCaster.secondary(player));
		helper.runAfterDelay(26, () -> {
			helper.assertTrue(holes(helper, y, WALL + 2).size() == 4, "Tunnel de biais : " + holes(helper, y, WALL + 2));
			SpellCaster.release(player, false);
			GameTestSupport.remove(helper, player);
			GameTestSupport.remove(helper, guard);
			helper.succeed();
		});
	}

	/** Viser puis relâcher sans tirer : pas de recharge, et le bâton récupère son lancement. Un tir : rien n'est rendu. */
	@GameTest(maxTicks = 60, environment = ENV)
	public void sunpiercerUnused(GameTestHelper helper) {
		ServerPlayer player = shooter(helper, 100);
		Mock refund = new Mock();
		Spell spell = SpellRegistry.get(Arcanum.id("sunpiercer"));
		helper.assertTrue(SpellCaster.press(player, spell), "press() refusé");
		SpellCaster.ifUnused(player, refund);
		helper.runAfterDelay(10, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(refund.count == 1, "Sans tir, le lancement doit être rendu une fois : " + refund.count);
			helper.assertTrue(SpellCaster.press(player, spell), "Sans tir, pas de temps de recharge");
			SpellCaster.ifUnused(player, refund);
		});
		helper.runAfterDelay(24, () -> SpellCaster.secondary(player));
		helper.runAfterDelay(28, () -> SpellCaster.release(player, false));
		helper.runAfterDelay(32, () -> {
			helper.assertTrue(refund.count == 1, "Après un tir, rien ne doit être rendu");
			GameTestSupport.remove(helper, player);
			helper.succeed();
		});
	}

	private static final class Mock implements Runnable {
		int count;

		@Override
		public void run() {
			count++;
		}
	}
}
