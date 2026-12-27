package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.spell.impl.NukeBlast;
import com.tsukanix.arcanum.spell.impl.StolenSunSpell;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Explosion du Soleil volé : rien ne tombe par terre, et tout suit le front de l'onde. Le vrai sort (cratère de 68 blocs,
 * 1000 blocs de terre brûlée) détruirait les autres tests : on fait tourner les mêmes morceaux, en petit.
 */
public class StolenSunBlastGameTests {
	private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
		return helper.absolutePos(new BlockPos(x, y, z));
	}

	private static <T extends Entity> int count(GameTestHelper helper, Class<T> type) {
		AABB box = AABB.encapsulatingFullBlocks(abs(helper, 0, 0, 0), abs(helper, 7, 7, 7)).inflate(2);
		return helper.getLevel().getEntitiesOfClass(type, box).size();
	}

	private static void assertNothingDropped(GameTestHelper helper, String when) {
		AABB box = AABB.encapsulatingFullBlocks(abs(helper, 0, 0, 0), abs(helper, 7, 7, 7)).inflate(2);
		var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, box);
		helper.assertTrue(items.isEmpty(), "objets par terre " + when + " : " + items.stream().map(i -> i.getItem() + " à " + helper.relativeVec(i.position()) + ", âge " + i.getAge()).toList());
		helper.assertValueEqual(count(helper, ExperienceOrb.class), 0, "orbes d'expérience " + when);
		helper.assertValueEqual(count(helper, FallingBlockEntity.class), 0, "blocs qui tombent " + when);
	}

	/** Une colonne de pierre avec une torche de chaque côté, un coffre plein, du sable, un arbre, des fleurs. */
	private static void build(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
			}
		}
		for (int y = 1; y <= 5; y++) {
			helper.setBlock(4, y, 4, Blocks.STONE);
			helper.setBlock(1, y, 1, Blocks.OAK_LOG);
		}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			helper.setBlock(new BlockPos(4, 5, 4).relative(d), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, d));
		}
		helper.setBlock(1, 6, 1, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true)); // sinon elles fanent toutes seules, et une pousse tombe
		helper.setBlock(2, 5, 1, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
		helper.setBlock(4, 6, 4, Blocks.SAND); // au-dessus du trou : elle tomberait
		helper.setBlock(5, 6, 4, Blocks.SANDSTONE);
		helper.setBlock(6, 1, 1, Blocks.POPPY);
		helper.setBlock(3, 1, 4, Blocks.CHEST);
		if (helper.getLevel().getBlockEntity(abs(helper, 3, 1, 4)) instanceof ChestBlockEntity chest) {
			for (int i = 0; i < chest.getContainerSize(); i++) {
				chest.setItem(i, new ItemStack(Items.DIAMOND, 64));
			}
		}
	}

	/** Cratère : coffre plein, torches murales, sable et plantes disparaissent sans objet, sans orbe, sans bloc qui tombe. */
	@GameTest(maxTicks = 80)
	public void craterDropsNothing(GameTestHelper helper) {
		build(helper);
		ServerLevel level = helper.getLevel();
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(7.5, 1, 7.5), 0);
		Crater.open(player, abs(helper, 4, 2, 4), 3); // y de -1 à 5 : le sable, à 6, perd son appui
		helper.runAfterDelay(40, () -> {
			try {
				helper.assertTrue(level.getBlockState(abs(helper, 4, 2, 4)).isAir(), "le cratère doit être creusé");
				helper.assertTrue(level.getBlockState(abs(helper, 3, 1, 4)).isAir(), "le coffre du cratère doit disparaître");
				helper.assertTrue(level.getBlockEntity(abs(helper, 3, 1, 4)) == null, "son contenu aussi");
				helper.assertTrue(level.getBlockState(abs(helper, 4, 6, 4)).isAir(), "le sable sans appui doit être retiré");
				for (Direction d : Direction.Plane.HORIZONTAL) {
					helper.assertTrue(level.getBlockState(abs(helper, 4, 5, 4).relative(d)).isAir(), "torche murale sans mur");
				}
				assertNothingDropped(helper, "après le cratère");
			} finally {
				GameTestSupport.remove(helper, player);
			}
			helper.succeed();
		});
	}

	/** Terre brûlée, tout près du cratère (~90 % de ruines), 6 essais : rien ne tombe, et aucune torche ne reste en l'air. */
	@GameTest(maxTicks = 80)
	public void wastelandDropsNothing(GameTestHelper helper) {
		for (long seed = 1; seed <= 6; seed++) {
			build(helper);
			Wasteland.scorchBox(helper.getLevel(), abs(helper, 0, 0, 0), abs(helper, 7, 7, 7), 75, seed, false);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos torch = abs(helper, 4, 5, 4).relative(d);
				var s = helper.getLevel().getBlockState(torch);
				helper.assertTrue(!s.is(Blocks.WALL_TORCH) || s.canSurvive(helper.getLevel(), torch), "torche restée sans mur");
			}
			helper.assertTrue(helper.getLevel().getBlockState(abs(helper, 3, 1, 4)).is(Blocks.CHEST), "coffre protégé hors du cratère");
		}
		helper.runAfterDelay(40, () -> {
			assertNothingDropped(helper, "après la terre brûlée");
			helper.succeed();
		});
	}

	/** Créatures tuées par l'onde, ou brûlées ensuite : rien. Tuées normalement (même après l'onde) : leur butin. */
	@GameTest(maxTicks = 60)
	public void onlyBlastKillsAreSilent(GameTestHelper helper) {
		build(helper);
		ServerLevel level = helper.getLevel();
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(7.5, 1, 7.5), 0);
		try {
			var blow = level.damageSources().playerAttack(player);
			Pig struck = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 3));
			NoDrops.strike(struck, () -> struck.hurtServer(level, blow, 1000F));
			helper.assertFalse(struck.isAlive(), "le cochon frappé doit mourir");
			assertNothingDropped(helper, "après une mort par l'onde");

			Pig burnt = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 5));
			NoDrops.strike(burnt, () -> { });
			burnt.hurtServer(level, level.damageSources().onFire(), 1000F);
			helper.assertFalse(burnt.isAlive(), "le cochon brûlé doit mourir");
			assertNothingDropped(helper, "après une mort par le feu de l'onde");

			Pig normal = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 3));
			normal.hurtServer(level, blow, 1000F);
			int drops = count(helper, ItemEntity.class);
			helper.assertTrue(drops > 0, "une mort normale doit laisser du butin");

			Pig survivor = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 5));
			NoDrops.strike(survivor, () -> { });
			survivor.hurtServer(level, blow, 1000F);
			helper.assertTrue(count(helper, ItemEntity.class) > drops, "survivant de l'onde tué par un joueur : butin normal");
		} finally {
			GameTestSupport.remove(helper, player);
		}
		helper.succeed();
	}

	/** Front à 50, 100 et 200 blocs après 1, 2 et 4 s : même formule pour les dégâts, le sol et le dessin du client. */
	@GameTest(maxTicks = 20)
	public void frontRadii(GameTestHelper helper) {
		for (int seconds : new int[] { 1, 2, 4 }) {
			helper.assertValueEqual(NukeBlast.frontRadius(seconds * 20L), 50.0 * seconds, "front du serveur après " + seconds + " s");
			helper.assertValueEqual(BlastCloud.waveRadius(seconds), 50.0 * seconds, "front du client après " + seconds + " s");
		}
		helper.succeed();
	}

	/** L'herbe juste devant le front est intacte, celle qu'il a dépassée est partie : à 50, 100 et 200 blocs du centre. */
	@GameTest(maxTicks = 120)
	public void grassAtFront(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int[] distances = { 50, 100, 200 };
		int[] row = { 0, 3, 6 };
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
			}
		}
		for (int i = 0; i < 3; i++) {
			int z = row[i];
			int d = distances[i];
			// Bande de 8 × 2 colonnes dont la première est à d blocs du centre.
			Wasteland.testWave(level, abs(helper, -d, 0, z), abs(helper, 0, 0, z), abs(helper, 7, 7, z + 1));
			int arrival = (int) (d / 2.5);
			helper.runAfterDelay(arrival - 1, () -> {
				for (int x = 0; x < 8; x++) {
					helper.assertTrue(level.getBlockState(abs(helper, x, 0, z)).is(Blocks.GRASS_BLOCK),
						"herbe à " + (d + x) + " blocs brûlée avant le front");
				}
			});
			helper.runAfterDelay(arrival + 20, () -> { // front 50 blocs plus loin
				for (int x = 0; x < 8; x++) {
					helper.assertFalse(level.getBlockState(abs(helper, x, 0, z)).is(Blocks.GRASS_BLOCK),
						"herbe à " + (d + x) + " blocs encore verte 50 blocs derrière le front");
				}
			});
		}
		helper.runAfterDelay(105, helper::succeed);
	}

	/** Personne n'est touché avant l'arrivée du front, même dans le cratère ; ensuite oui, une seule fois. */
	@GameTest(maxTicks = 40)
	public void noDamageBeforeFront(GameTestHelper helper) {
		build(helper);
		ServerLevel level = helper.getLevel();
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(6, 1, 3));
		Vec3 at = pig.position().subtract(30, 0, 0); // 30 blocs : dans le cratère
		java.util.Set<Integer> struck = new java.util.HashSet<>();
		java.util.function.Predicate<LivingEntity> mine = e -> e == pig;
		helper.assertTrue(StolenSunSpell.reached(level, at, 0, struck, mine).isEmpty(), "touché dès l'impact");
		helper.assertTrue(StolenSunSpell.reached(level, at, 11, struck, mine).isEmpty(), "touché à 27,5 blocs");
		helper.assertValueEqual(StolenSunSpell.reached(level, at, 12, struck, mine).size(), 1, "créatures touchées à 30 blocs");
		helper.assertTrue(StolenSunSpell.reached(level, at, 13, struck, mine).isEmpty(), "touché deux fois");
		helper.succeed();
	}

	/** L'explosion ne crée ni entité ni bloc : tout ce qui se voit est dessiné par le client. */
	@GameTest(maxTicks = 100)
	public void blastIsClientSide(GameTestHelper helper) {
		build(helper);
		ServerLevel level = helper.getLevel();
		NukeBlast blast = NukeBlast.start(level, Vec3.atCenterOf(abs(helper, 4, 1, 4)));
		helper.runAfterDelay(24, () -> {
			double front = blast.front();
			helper.assertTrue(front >= 55 && front <= 65, "front à ~60 blocs après 24 ticks (" + front + ")");
		});
		helper.runAfterDelay(80, () -> {
			helper.assertValueEqual(count(helper, net.minecraft.world.entity.Display.class), 0, "entités d'affichage");
			helper.assertTrue(level.getBlockState(abs(helper, 4, 3, 4)).is(Blocks.STONE), "l'effet ne casse pas de bloc");
			Arcanum.LOGGER.info("Test explosion : front à {} blocs, aucune entité", (int) blast.front());
			helper.succeed();
		});
	}
}
