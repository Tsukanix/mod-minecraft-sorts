package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Terre brûlée du Soleil volé ({@link Wasteland}) : on brûle la petite zone du test comme si elle était à une distance
 * donnée de l'impact (sans lancer le sort : une vraie zone de 1000 blocs toucherait tous les autres tests).
 */
public class WastelandGameTests {
	private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
		return helper.absolutePos(new BlockPos(x, y, z));
	}

	private static void floor(GameTestHelper helper, Block block) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, block);
			}
		}
	}

	private static int scorch(GameTestHelper helper, double distance, long seed, boolean fires) {
		long t0 = System.nanoTime();
		int changed = Wasteland.scorchBox(helper.getLevel(), abs(helper, 0, 0, 0), abs(helper, 7, 7, 7), distance, seed, fires);
		Arcanum.LOGGER.info("Test terre brûlée : 64 colonnes à {} blocs, {} blocs changés en {} µs", (int) distance, changed,
			(System.nanoTime() - t0) / 1000L);
		return changed;
	}

	private static int count(GameTestHelper helper, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> test) {
		int n = 0;
		for (int x = 0; x < 8; x++) {
			for (int y = 0; y < 8; y++) {
				for (int z = 0; z < 8; z++) {
					if (test.test(helper.getLevel().getBlockState(abs(helper, x, y, z)))) {
						n++;
					}
				}
			}
		}
		return n;
	}

	/** À 600 blocs : plus d'herbe, de feuilles ni de fleurs ; l'arbre devient une souche carbonisée de 3 blocs au plus. */
	@GameTest(maxTicks = 20)
	public void scorchesNature(GameTestHelper helper) {
		floor(helper, Blocks.GRASS_BLOCK);
		for (int y = 1; y <= 5; y++) {
			helper.setBlock(2, y, 2, Blocks.OAK_LOG);
		}
		for (int x = 1; x <= 3; x++) {
			for (int z = 1; z <= 3; z++) {
				for (int y = 4; y <= 6; y++) {
					if (x != 2 || z != 2 || y == 6) {
						helper.setBlock(x, y, z, Blocks.OAK_LEAVES);
					}
				}
			}
		}
		helper.setBlock(6, 1, 6, Blocks.SHORT_GRASS);
		helper.setBlock(5, 1, 1, Blocks.POPPY);
		helper.setBlock(1, 1, 6, Blocks.SNOW);

		scorch(helper, 600, 42L, false);

		helper.assertValueEqual(count(helper, s -> s.is(Blocks.GRASS_BLOCK)), 0, "blocs d'herbe restants");
		helper.assertValueEqual(count(helper, s -> s.is(BlockTags.LEAVES)), 0, "feuilles restantes");
		helper.assertValueEqual(count(helper, s -> s.is(Blocks.SHORT_GRASS) || s.is(Blocks.POPPY) || s.is(Blocks.SNOW)), 0,
			"herbes, fleurs ou neige restantes");
		int stump = 0;
		for (int y = 1; y < 8; y++) {
			if (helper.getLevel().getBlockState(abs(helper, 2, y, 2)).is(BlockTags.LOGS)) {
				stump++;
			}
		}
		helper.assertTrue(stump >= 1 && stump <= 3, "souche de 1 à 3 blocs attendue (" + stump + ")");
		helper.assertTrue(helper.getLevel().getBlockState(abs(helper, 2, 1, 2)).is(Blocks.STRIPPED_DARK_OAK_LOG),
			"la souche doit être en bois carbonisé");
		helper.succeed();
	}

	/** Un peu de feu, qui ne se propage pas : refusé à côté de planches, et il ne s'étend pas en 100 ticks. */
	@GameTest(maxTicks = 140)
	public void fireStaysSmall(GameTestHelper helper) {
		floor(helper, Blocks.COARSE_DIRT);
		helper.setBlock(0, 1, 0, Blocks.OAK_PLANKS);
		ServerLevel level = helper.getLevel();
		helper.assertFalse(Wasteland.tryFire(level, abs(helper, 1, 1, 1), false), "pas de feu à côté de planches");
		helper.assertTrue(Wasteland.tryFire(level, abs(helper, 6, 1, 6), false), "feu qui s'éteint seul");
		helper.assertTrue(Wasteland.tryFire(level, abs(helper, 6, 1, 3), true), "braise permanente");
		helper.assertTrue(level.getBlockState(abs(helper, 6, 0, 3)).is(Blocks.MAGMA_BLOCK), "la braise brûle sur du magma");
		helper.runAfterDelay(100, () -> {
			int fires = count(helper, s -> s.is(Blocks.FIRE));
			helper.assertTrue(fires <= 2, "le feu ne doit pas s'étendre (" + fires + " feux)");
			helper.assertTrue(level.getBlockState(abs(helper, 6, 1, 3)).is(Blocks.FIRE), "la braise permanente brûle toujours");
			helper.assertTrue(level.getBlockState(abs(helper, 0, 1, 0)).is(Blocks.OAK_PLANKS), "les planches n'ont pas brûlé");
			helper.succeed();
		});
	}

	/** Le feu reste dans le cratère et juste autour : des feux à 40 blocs du centre, aucun feu, braise ni feu de camp à 150 ou 600. */
	@GameTest(maxTicks = 20)
	public void fireOnlyNearCrater(GameTestHelper helper) {
		java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> burning = s -> s.is(Blocks.FIRE)
			|| s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CAMPFIRE);
		int near = 0;
		for (long seed = 1; seed <= 4; seed++) {
			clear(helper);
			floor(helper, Blocks.GRASS_BLOCK);
			scorch(helper, 40, seed, true);
			near += count(helper, burning);
		}
		helper.assertTrue(near >= 1, "il faut du feu dans le cratère (" + near + ")");
		for (double d : new double[] { Wasteland.FIRE_RADIUS + 1, 150, 600 }) {
			for (long seed = 1; seed <= 4; seed++) {
				clear(helper);
				floor(helper, Blocks.GRASS_BLOCK);
				scorch(helper, d, seed, true);
				int far = count(helper, burning);
				helper.assertValueEqual(far, 0, "feux, braises ou feux de camp à " + (int) d + " blocs");
			}
		}
		Arcanum.LOGGER.info("Test terre brûlée : {} feux/braises à 40 blocs (4 essais), aucun au-delà de {} blocs", near,
			Wasteland.FIRE_RADIUS);
		helper.succeed();
	}

	private static void clear(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				for (int y = 0; y < 8; y++) {
					helper.setBlock(x, y, z, Blocks.AIR);
				}
			}
		}
	}

	/**
	 * La terre brûle au passage du front : le front avance de 2,5 blocs par tick (50 blocs/s), rien n'est brûlé devant lui,
	 * et tout ce qu'il a dépassé de plus de {@link #GROUND_LAG} blocs est brûlé. Centre de l'onde à 40 blocs du test, onde
	 * limitée aux 64 colonnes du test.
	 */
	@GameTest(maxTicks = 60)
	public void groundFollowsFront(GameTestHelper helper) {
		floor(helper, Blocks.GRASS_BLOCK);
		ServerLevel level = helper.getLevel();
		BlockPos center = abs(helper, -40, 0, 4);
		Wasteland.Wave wave = Wasteland.testWave(level, center, abs(helper, 0, 0, 0), abs(helper, 7, 7, 7));
		long start = level.getGameTime();
		int[] maxLag = { 0 };
		for (int tick = 1; tick <= 30; tick++) {
			helper.runAfterDelay(tick, () -> {
				double front = wave.front();
				helper.assertTrue(Math.abs(front - (level.getGameTime() - start) * 2.5) < 1.0E-6,
					"le front doit avancer de 2,5 blocs par tick (" + front + ")");
				for (int x = 0; x < 8; x++) {
					for (int z = 0; z < 8; z++) {
						BlockPos p = abs(helper, x, 0, z);
						double d = Math.sqrt((p.getX() - center.getX()) * (double) (p.getX() - center.getX())
							+ (p.getZ() - center.getZ()) * (double) (p.getZ() - center.getZ()));
						boolean grass = level.getBlockState(p).is(Blocks.GRASS_BLOCK);
						if (d > front) {
							helper.assertTrue(grass, "colonne à " + (int) d + " blocs brûlée devant le front (" + front + ")");
						} else if (!grass) {
							continue;
						} else {
							maxLag[0] = Math.max(maxLag[0], (int) Math.ceil(front - d));
							helper.assertTrue(front - d <= GROUND_LAG, "colonne à " + (int) d + " blocs encore verte, front à " + front);
						}
					}
				}
			});
		}
		helper.runAfterDelay(31, () -> {
			helper.assertValueEqual(count(helper, s -> s.is(Blocks.GRASS_BLOCK)), 0, "herbe restante après le passage du front");
			Arcanum.LOGGER.info("Test onde : front à 2,5 blocs/tick, sol brûlé au plus {} blocs derrière lui", maxLag[0]);
			helper.succeed();
		});
	}

	/** Retard admis du sol sur le front : le travail se fait en fin de tick, après la lecture du test (2 ticks + marge). */
	private static final double GROUND_LAG = 7.5;

	/**
	 * L'onde de choc se voit : son front grandit à 50 blocs/s et le mur de poussière est envoyé au joueur qui le voit
	 * passer, bien après la fin du flash (~5 ticks).
	 */
	@GameTest(maxTicks = 60)
	public void shockwaveVisible(GameTestHelper helper) {
		floor(helper, Blocks.GRASS_BLOCK);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), 0);
		Vec3 at = Vec3.atCenterOf(abs(helper, -36, 1, 4));
		com.tsukanix.arcanum.spell.impl.NukeBlast blast = com.tsukanix.arcanum.spell.impl.NukeBlast.start(helper.getLevel(), at);
		long[] sentAtFlashEnd = new long[1];
		helper.runAfterDelay(6, () -> sentAtFlashEnd[0] = blast.wallParticles());
		helper.runAfterDelay(10, () -> {
			double front = blast.front();
			helper.assertTrue(front >= 20 && front <= 30, "front à ~25 blocs après 10 ticks (" + front + ")");
		});
		helper.runAfterDelay(24, () -> {
			try {
				double front = blast.front();
				long sent = blast.wallParticles() - sentAtFlashEnd[0];
				Arcanum.LOGGER.info("Test onde : front à {} blocs après 24 ticks, {} bouffées de poussière envoyées après le flash",
					(int) front, sent);
				helper.assertTrue(front >= 55 && front <= 65, "front à ~60 blocs après 24 ticks (" + front + ")");
				helper.assertTrue(sent > 50, "le mur de poussière doit passer devant le joueur après le flash (" + sent + ")");
			} finally {
				GameTestSupport.remove(helper, player);
			}
			helper.succeed();
		});
	}

	/** Bulle d'Égide et coffres : rien n'y est touché ; à côté, l'herbe brûle. */
	@GameTest(maxTicks = 20)
	public void sparesAegisAndChests(GameTestHelper helper) {
		floor(helper, Blocks.GRASS_BLOCK);
		helper.setBlock(0, 1, 0, Blocks.CHEST);
		ServerPlayer player = GameTestSupport.player(helper, new Vec3(4.5, 1, 4.5), 0);
		Wards.raise(player, 0x5CE6F0);
		try {
			scorch(helper, 300, 7L, false);
			ServerLevel level = helper.getLevel();
			helper.assertTrue(level.getBlockState(abs(helper, 4, 0, 4)).is(Blocks.GRASS_BLOCK), "l'herbe dans la bulle doit rester");
			helper.assertFalse(level.getBlockState(abs(helper, 0, 0, 7)).is(Blocks.GRASS_BLOCK), "l'herbe hors de la bulle doit brûler");
			helper.assertTrue(level.getBlockState(abs(helper, 0, 1, 0)).is(Blocks.CHEST), "le coffre doit rester");
		} finally {
			Wards.drop(player);
			GameTestSupport.remove(helper, player);
		}
		helper.succeed();
	}

	/**
	 * Champignon du Soleil volé : l'explosion tourne 80 ticks sans erreur (une exception l'arrêterait), ses modèles existent,
	 * et elle ne touche à aucun bloc (tout est visuel).
	 */
	@GameTest(maxTicks = 120)
	public void nukeCloudRuns(GameTestHelper helper) {
		floor(helper, Blocks.GRASS_BLOCK);
		int before = com.tsukanix.arcanum.spell.impl.NukeBlast.active();
		long t0 = System.nanoTime();
		com.tsukanix.arcanum.spell.impl.NukeBlast.start(helper.getLevel(), Vec3.atCenterOf(abs(helper, 4, 1, 4)));
		helper.runAfterDelay(80, () -> {
			int fx = com.tsukanix.arcanum.spell.impl.NukeBlast.puffs();
			Arcanum.LOGGER.info("Test champignon : 80 ticks, {} modèles, {} ms au total", fx, (System.nanoTime() - t0) / 1_000_000L);
			helper.assertTrue(com.tsukanix.arcanum.spell.impl.NukeBlast.active() > before, "l'explosion doit encore tourner");
			helper.assertTrue(fx > 0, "le champignon doit avoir des modèles");
			helper.assertValueEqual(count(helper, s -> s.is(Blocks.GRASS_BLOCK)), 64, "blocs d'herbe intacts");
			helper.succeed();
		});
	}

	/** Bâtiment près du cratère : presque tout effondré. */
	@GameTest(maxTicks = 20)
	public void ruinsNearCrater(GameTestHelper helper) {
		double destroyed = ruinRate(helper, 100);
		helper.assertTrue(destroyed >= 0.6, "près du cratère, la plupart du bâtiment doit tomber (" + pct(destroyed) + ")");
		helper.succeed();
	}

	/** Bâtiment au bord de la zone : presque tout reste debout. */
	@GameTest(maxTicks = 20)
	public void ruinsNearEdge(GameTestHelper helper) {
		double destroyed = ruinRate(helper, 980);
		helper.assertTrue(destroyed <= 0.35, "au bord, la plupart du bâtiment doit tenir (" + pct(destroyed) + ")");
		helper.succeed();
	}

	private static String pct(double v) {
		return Math.round(v * 100) + " % détruit";
	}

	/**
	 * Une maison (murs de pierre taillée 6 × 6 × 4, toit de planches) brûlée avec 6 graines différentes, reconstruite à chaque
	 * fois : part moyenne des blocs détruits.
	 */
	private static double ruinRate(GameTestHelper helper, double distance) {
		int built = 0;
		int gone = 0;
		for (long seed = 1; seed <= 6; seed++) {
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					helper.setBlock(x, 0, z, Blocks.STONE);
					for (int y = 1; y < 8; y++) {
						helper.setBlock(x, y, z, Blocks.AIR);
					}
				}
			}
			int n = 0;
			for (int x = 1; x <= 6; x++) {
				for (int z = 1; z <= 6; z++) {
					boolean wall = x == 1 || x == 6 || z == 1 || z == 6;
					if (wall) {
						for (int y = 1; y <= 4; y++) {
							helper.setBlock(x, y, z, Blocks.COBBLESTONE);
							n++;
						}
					}
					helper.setBlock(x, 5, z, Blocks.OAK_PLANKS);
					n++;
				}
			}
			scorch(helper, distance, seed, false);
			int left = count(helper, s -> s.is(Blocks.COBBLESTONE) || s.is(Blocks.OAK_PLANKS));
			built += n;
			gone += n - left;
		}
		double rate = gone / (double) built;
		Arcanum.LOGGER.info("Test terre brûlée : bâtiment à {} blocs, {}",(int) distance, pct(rate));
		return rate;
	}
}
