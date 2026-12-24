package com.tsukanix.arcanum.spell;

import static com.tsukanix.arcanum.spell.LotOneGameTests.TICK;
import static com.tsukanix.arcanum.spell.LotOneGameTests.lost;
import static com.tsukanix.arcanum.spell.LotOneGameTests.near;
import static com.tsukanix.arcanum.spell.LotOneGameTests.particles;
import static com.tsukanix.arcanum.spell.LotOneGameTests.timer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.block.WorldTreeBlocks;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.LotOneGameTests.Stage;
import com.tsukanix.arcanum.spell.impl.WorldTreeSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Arbre du monde : l'arbre reste, ses soins, ses réparations, ses cultures ; un seul arbre par endroit ; il se retire. */
public class WorldTreeGameTests {
	private static final int FOOT = 20;

	/** Blocs de l'arbre sur les tronçons du terrain, du pied jusqu'à la cime. */
	private static int blocks(Stage s, int height) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(s.o.offset(-22, -13, -10), s.o.offset(22, height, 50))) {
			n += WorldTreeBlocks.is(s.level.getBlockState(p)) ? 1 : 0;
		}
		return n;
	}

	private static BlockState at(Stage s, int x, int y, int z) {
		return s.level.getBlockState(s.o.offset(x, y, z));
	}

	/** Le dessin : 200 blocs de haut, dans 100 blocs de rayon, toujours le même pour la même graine. */
	@GameTest
	public void worldTreeShape(GameTestHelper helper) {
		WorldTreeShape a = WorldTreeShape.grow(7, WorldTree.HEIGHT);
		WorldTreeShape b = WorldTreeShape.grow(7, WorldTree.HEIGHT);
		int top = 0;
		double wide = 0;
		helper.assertTrue(a.size() == b.size() && a.size() < 200_000, "Taille : " + a.size() + " et " + b.size());
		for (int i = 0; i < a.size(); i++) {
			helper.assertTrue(a.x(i) == b.x(i) && a.y(i) == b.y(i) && a.z(i) == b.z(i) && a.kind(i) == b.kind(i), "Deux dessins pour une graine");
			top = Math.max(top, a.y(i));
			wide = Math.max(wide, Math.hypot(a.x(i), a.z(i)));
		}
		helper.assertTrue(top == WorldTree.HEIGHT - 1 && wide < WorldTreeSpell.RADIUS, "Hauteur " + top + ", rayon " + wide);
		helper.succeed();
	}

	@GameTest(maxTicks = 4000, environment = "arcanum:world_tree_1")
	public void worldTreeBlesses(GameTestHelper helper) {
		Stage s = new Stage(helper, 44);
		Zombie[] zombie = { null };
		ServerPlayer[] friend = { null };
		WorldTree.Tree[] tree = { null };
		int[] most = { 0 };
		long[] worst = { 0, 0 };
		int[] grown = { 0 };
		BlockPos hole = s.o.offset(-9, -1, -8);
		BlockPos sheet = s.o.offset(-7, -1, -8);
		BlockPos kept = s.o.offset(-5, -1, -8);
		s.run(t -> {
			int k = t - 65; // 0 : relâché
			if (t == 5) {
				zombie[0] = s.dummy(8.5, 0, 40.5);
				friend[0] = UltimatesGameTests.foe(s, -8.5, 2.5);
				s.block(1, 3, FOOT, Blocks.STONE_BRICKS); // bâti par quelqu'un, au milieu du futur tronc
				s.block(6, -1, -9, Blocks.FARMLAND);
				s.block(6, 0, -9, Blocks.WHEAT);
				s.look(s.at(0.5, 0, FOOT + 0.5));
				timer();
				s.press(Spells.WORLD_TREE);
			}
			if (k == -1) {
				ServerPlayer p = friend[0];
				p.setHealth(30);
				p.getFoodData().setFoodLevel(3);
				p.addEffect(new MobEffectInstance(MobEffects.POISON, 2000, 0));
				p.addEffect(new MobEffectInstance(MobEffects.SPEED, 2000, 0));
				Mana.refund(p, -40);
				// Un trou creusé par un sort, une plaque posée par un grand sort, et un trou que quelqu'un a rebouché.
				SpellWorldEdits.applyNow(s.caster, hole, Blocks.AIR.defaultBlockState(), 2);
				new BulkEdits.Writer(s.caster).journal().set(sheet, Blocks.PACKED_ICE.defaultBlockState());
				SpellWorldEdits.applyNow(s.caster, kept, Blocks.AIR.defaultBlockState(), 2);
				s.level.setBlock(kept, Blocks.BRICKS.defaultBlockState(), 2);
				s.block(9, 0, -9, Blocks.FIRE);
				s.block(9, -1, -6, Blocks.FROSTED_ICE);
			}
			if (k == 0) {
				TICK[1] = TICK[2] = TICK[3] = 0;
				particles(s.caster);
				SpellCaster.release(s.caster, false);
			}
			if (k >= 1 && k <= 320) {
				most[0] = Math.max(most[0], particles(s.caster));
				if (TICK[1] > worst[0]) {
					worst[0] = TICK[1];
					worst[1] = k - 1;
				}
			}
			if (k == 25) {
				ServerPlayer p = friend[0];
				near(helper, p.getHealth(), 100, 0, "Vie rendue");
				helper.assertTrue(p.getFoodData().getFoodLevel() == 20, "Faim rendue");
				near(helper, Mana.get(p).current(), Mana.get(p).max(), 0.01, "Mana rendue");
				helper.assertFalse(p.hasEffect(MobEffects.POISON), "Le poison est retiré");
				helper.assertTrue(p.hasEffect(MobEffects.SPEED), "Un bon effet reste");
				p.damageCooldownTime = 0;
				p.hurtServer(s.level, s.level.damageSources().mobAttack(zombie[0]), 50);
				near(helper, p.getHealth(), 100, 0, "Invulnérable dans la zone");
			}
			if (k == 60) {
				helper.assertTrue(!s.level.getBlockState(hole).isAir(), "Le trou est rebouché");
				helper.assertFalse(s.level.getBlockState(sheet).is(Blocks.PACKED_ICE), "Le grand sort est réparé");
				helper.assertTrue(s.level.getBlockState(kept).is(Blocks.BRICKS), "Ce que quelqu'un a posé depuis reste");
				helper.assertFalse(at(s, 9, 0, -9).is(Blocks.FIRE), "Le feu est éteint");
				helper.assertFalse(at(s, 9, -1, -6).is(Blocks.FROSTED_ICE), "Le givre a fondu");
			}
			if (k == 240) {
				helper.assertTrue(at(s, 6, 0, -9).is(Blocks.WHEAT) && at(s, 6, 0, -9).getValue(CropBlock.AGE) == 7, "Le blé est mûr : " + at(s, 6, 0, -9));
				tree[0] = WorldTree.near(s.level, s.o.getX(), s.o.getZ() + FOOT, 10);
				helper.assertTrue(tree[0] != null, "L'arbre est gardé avec le monde");
				helper.assertTrue(tree[0].height() == WorldTree.HEIGHT, "Hauteur : " + tree[0].height());
				grown[0] = blocks(s, 199);
				helper.assertTrue(grown[0] > 15_000, "Blocs de l'arbre sur le terrain : " + grown[0]);
				helper.assertTrue(at(s, 1, 3, FOOT).is(Blocks.STONE_BRICKS), "Une construction reste debout dans le tronc");
			}
			if (k == 330) {
				near(helper, lost(zombie[0]), 500, 1, "Un monstre brûlé");
				helper.assertFalse(SpellCaster.isActive(s.caster), "Le sort est fini");
				friend[0].damageCooldownTime = 0;
				friend[0].hurtServer(s.level, s.level.damageSources().mobAttack(zombie[0]), 10);
				helper.assertTrue(friend[0].getHealth() < 100, "La protection a une fin");
				helper.assertTrue(blocks(s, 199) == grown[0], "L'arbre reste");
				Arcanum.LOGGER.info("[arbre du monde] {} blocs sur le terrain ; pire tick {} ms (le {}e), moyenne {} ms ; {} particules au plus par tick", grown[0], worst[0] / 1e6, worst[1], TICK[2] / 1e6 / Math.max(1, TICK[3]), most[0]);
				helper.assertTrue(most[0] <= 400, "Trop de particules : " + most[0]);
				helper.assertTrue(TICK[2] / Math.max(1, TICK[3]) < 25_000_000L, "Trop lent : " + TICK[2] / Math.max(1, TICK[3]) / 1e6 + " ms par tick");
				// Relancé à côté : le même arbre, complété.
				s.level.setBlock(s.o.offset(-2, 20, FOOT), Blocks.AIR.defaultBlockState(), 2);
				SpellCaster.clearCooldowns(s.caster);
				s.put(s.caster, 0.5, 0, -10.5);
				s.look(s.at(0.5, 0, -4));
				s.press(Spells.WORLD_TREE);
			}
			if (k == 395) {
				SpellCaster.release(s.caster, false);
			}
			if (k == 400) {
				WorldTree.Growth again = WorldTreeSpell.growth(SpellCaster.background(s.caster).isEmpty() ? SpellCaster.active(s.caster) : SpellCaster.background(s.caster).getFirst());
				helper.assertTrue(again != null && again.tree().equals(tree[0]), "Un seul arbre à cet endroit");
			}
			if (k == 620) {
				helper.assertTrue(WorldTreeBlocks.is(at(s, -2, 20, FOOT)), "L'arbre abîmé est complété");
				SpellCaster.cancelAll(s.caster);
				SpellCaster.background(s.caster).forEach(SpellContext::cancel);
				WorldTree.uproot(s.caster, tree[0]);
			}
			if (k > 640 && blocks(s, 199) == 0) {
				helper.assertTrue(WorldTree.near(s.level, s.o.getX(), s.o.getZ() + FOOT, 200) == null, "L'arbre est oublié");
				helper.assertTrue(at(s, 1, 3, FOOT).is(Blocks.STONE_BRICKS), "Seuls les blocs de l'arbre partent");
				GameTestSupport.remove(helper, friend[0]);
				return true;
			}
			helper.assertTrue(k < 900, "L'arbre n'est pas retiré : " + blocks(s, 199));
			return false;
		});
	}

	/** Sous un toit, le sort ne part pas et rend sa mana ; le petit arbre des cartes de combat disparaît tout seul. */
	@GameTest(maxTicks = 3000, environment = "arcanum:world_tree_2")
	public void worldTreeNeedsSky(GameTestHelper helper) {
		Stage s = new Stage(helper, 30);
		for (int x = -4; x <= 4; x++) {
			for (int z = 6; z <= 14; z++) {
				s.block(x, 12, z, Blocks.STONE);
			}
		}
		float[] mana = { 0 };
		int[] before = { 0 };
		s.run(t -> {
			if (t == 5) {
				before[0] = blocks(s, 45);
				s.look(s.at(0.5, 0, 10.5));
				mana[0] = Mana.get(s.caster).current();
				s.press(Spells.WORLD_TREE);
			}
			if (t == 70) {
				SpellCaster.release(s.caster, false);
			}
			if (t == 74) {
				helper.assertFalse(SpellCaster.isActive(s.caster), "Pas d'arbre sous un toit");
				helper.assertTrue(WorldTree.near(s.level, s.o.getX(), s.o.getZ() + 10, 30) == null, "Rien n'est planté");
				helper.assertTrue(Mana.get(s.caster).current() >= mana[0] - 1, "La mana est rendue : " + Mana.get(s.caster).current());
				WorldTree.grow(s.caster, new WorldTree.Tree(5, s.o.getX() - 6, s.o.getY(), s.o.getZ() + 22, WorldTree.SMALL), 260);
			}
			if (t == 74 + 230) {
				helper.assertTrue(blocks(s, 45) - before[0] > 800, "Petit arbre : " + (blocks(s, 45) - before[0]));
			}
			if (t == 74 + 300) {
				helper.assertTrue(blocks(s, 45) == before[0], "Il reste des blocs du petit arbre : " + (blocks(s, 45) - before[0]));
				return true;
			}
			return false;
		});
	}
}
