package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** La Forêt des arbres-mondes : plan sûr, lieux du raid, trois étages reliés à pied, partie entière et réparation. */
public final class WorldTreesGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static ArenaPlan plan() {
		return ArenaMaps.WORLD_TREES.plan;
	}

	/** Les sources du raid, et leurs jumelles de l'autre côté. */
	private static List<BlockPos> springs() {
		Set<BlockPos> out = new java.util.LinkedHashSet<>();
		for (BlockPos p : WorldTreesPlan.SPRINGS) {
			out.add(p);
			out.add(new BlockPos(-p.getX(), p.getY(), p.getZ()));
		}
		return List.copyOf(out);
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse, tombe ou coule. */
	@GameTest
	public void plan(GameTestHelper helper) {
		WorldTreesPlan first = new WorldTreesPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		WorldTreesPlan second = new WorldTreesPlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		Set<BlockState> used = new HashSet<>();
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				used.add(first.state(b));
			}
		}
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.isRandomlyTicking()
				|| s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT), "Bloc qui change tout seul : " + s);
		}
		Arcanum.LOGGER.info("[foret] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating(), used.size());
		helper.assertTrue(millis < 4000, "Plan trop long à calculer : " + millis + " ms");
		helper.succeed();
	}

	/** Points d'apparition, bases, loge, scène, sources, lanternes et racines : sur un sol plein, dégagés, loin du bord. */
	@GameTest
	public void places(GameTestHelper helper) {
		ArenaPlan plan = plan();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		helper.assertTrue(spots.size() >= 16, "Au moins 16 points d'apparition : " + spots.size());
		helper.assertTrue(spots.stream().filter(p -> p.getX() < 0).count() == spots.size() / 2, "Autant de points de chaque côté");
		for (BlockPos p : spots) {
			helper.assertTrue(spots.contains(new BlockPos(-p.getX(), p.getY(), p.getZ())), "Points en miroir : " + p.toShortString());
		}
		spots.addAll(List.of(plan.center(), plan.base(1), plan.base(2)));
		spots.addAll(springs());
		spots.addAll(WorldTreesPlan.LANTERNS);
		spots.addAll(WorldTreesPlan.ROOTS);
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
		}
		for (int i = 0; i < 16; i++) {
			spots.add(plan.lodge().offset((i % 7 - 3) * 2, 0, i / 7 * 2));
		}
		for (BlockPos p : spots) {
			helper.assertTrue(plan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender(), "Pas de sol plein sous " + p.toShortString());
			for (int h = 0; h < 3; h++) {
				helper.assertTrue(plan.at(p.getX(), p.getY() + h, p.getZ()).isAir(), "Encombré : " + p.toShortString());
			}
			helper.assertTrue(plan.at(p.getX(), plan.minY(), p.getZ()).is(Blocks.BEDROCK), "Pas de socle sous " + p.toShortString());
		}
		flat(helper, plan, plan.stage(), WorldTreesPlan.STAGE, WorldTreesPlan.STAGE_HEIGHT);
		flat(helper, plan, plan.base(1), 4, 3);
		flat(helper, plan, plan.base(2), 4, 3);
		for (BlockPos p : springs()) {
			flat(helper, plan, p, 2.3, 3);
		}
		helper.succeed();
	}

	private static void flat(GameTestHelper helper, ArenaPlan plan, BlockPos at, double radius, int high) {
		int r = (int) radius;
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, 0, -r), at.offset(r, 0, r))) {
			if (Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) > radius) {
				continue;
			}
			helper.assertTrue(plan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender(), "Sol troué : " + p.toShortString());
			for (int h = 0; h < high; h++) {
				helper.assertTrue(plan.at(p.getX(), p.getY() + h, p.getZ()).isAir(), "Encombré : " + p.above(h).toShortString());
			}
		}
	}

	/** Sans aucun sort, on va partout : chaque lieu depuis chaque camp, aller et retour, par des chemins de même longueur. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = plan();
		PlanWalk walk = new PlanWalk(plan, 116, 112);
		BlockPos center = plan.center();
		int[] back = walk.far(List.of(center), true);
		int[] west = walk.far(List.of(plan.base(1)), false);
		int[] east = walk.far(List.of(plan.base(2)), false);
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(List.of(center, plan.base(1), plan.base(2)));
		spots.addAll(springs());
		spots.addAll(WorldTreesPlan.LANTERNS);
		spots.addAll(WorldTreesPlan.ROOTS);
		List<String> cut = new ArrayList<>();
		for (BlockPos p : spots) {
			int i = walk.index(p);
			if (back[i] < 0 || west[i] < 0 || east[i] < 0) {
				cut.add(p.toShortString());
			}
		}
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte à pied : " + cut);
		for (BlockPos p : springs()) {
			int a = west[walk.index(p)];
			int b = east[walk.index(new BlockPos(-p.getX(), p.getY(), p.getZ()))];
			Arcanum.LOGGER.info("[foret] source {} : {} pas depuis l'ouest, sa jumelle {} depuis l'est", p.toShortString(), a, b);
			helper.assertTrue(Math.abs(a - b) <= 8, "Chemins inégaux vers " + p.toShortString() + " : " + a + " et " + b);
		}
		helper.assertTrue(Math.abs(west[walk.index(center)] - east[walk.index(center)]) <= 4, "Même distance au milieu");
		// les trois étages, d'un bout à l'autre
		int[] floors = new int[3];
		for (int x = -88; x <= 88; x++) {
			for (int z = -72; z <= 72; z++) {
				for (int k = 0; k < 3; k++) {
					int i = walk.index(new BlockPos(x, WorldTreesPlan.FLOOR + k * WorldTreesPlan.MIDDLE, z));
					floors[k] += walk.stands(i) && west[i] >= 0 && back[i] >= 0 ? 1 : 0;
				}
			}
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[foret] {} pas jusqu'au milieu ; sol {}, passerelles {}, canopée {} cases ; {} cases praticables, {} coincées : {}", west[walk.index(center)], floors[0],
			floors[1], floors[2], traps.walkable(), traps.stuck().size(), traps.places());
		helper.assertTrue(floors[1] > 1500 && floors[2] > 900, "Des étages trop petits : " + Arrays.toString(floors));
		helper.assertTrue(traps.stuck().isEmpty(), "On peut rester coincé : " + traps.stuck().size() + " : " + traps.places());
		helper.succeed();
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.WORLD_TREES.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	private static long tickStart;
	private static long tickTotal;
	private static long tickMax;
	private static int ticks = -1;

	static {
		ServerTickEvents.START_SERVER_TICK.register(s -> {
			tickStart = System.nanoTime();
			TickPause.start();
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (ticks >= 0) {
				long t = TickPause.without(System.nanoTime() - tickStart);
				ticks++;
				tickTotal += t;
				tickMax = Math.max(tickMax, t);
			}
		});
	}

	/** Une vraie partie par équipes à huit : départ, trous à tous les étages, réparation, deux éliminations, fin. Mesure le temps par tick. */
	@GameTest(maxTicks = 8000, environment = "arcanum:world_trees")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.WORLD_TREES.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "world_trees", 1, 0, false)), "La partie doit se préparer");
		int[] hole = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition"));
				// la scène, un escalier et son feuillage, un pont : avec mises à jour, comme un sort
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { 34, 40, -26, 8 }, { 46, 13, 8, 6 }, { -56, 26, 0, 7 } }) {
					for (BlockPos p : BlockPos.betweenClosed(new BlockPos(c[0] - c[3], 64 + c[1] - c[3], c[2] - c[3]), new BlockPos(c[0] + c[3], 64 + c[1] + c[3], c[2] + c[3]))) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
					}
				}
				hole[0] = damage(level);
				helper.assertTrue(hole[0] > 3000, "Des dégâts à réparer : " + hole[0]);
			})
			.thenExecuteAfter(1, () -> { // sans compter le creusement, qui vient du test
				tickTotal = tickMax = 0;
				ticks = 0;
			})
			.thenIdle(200)
			.thenWaitUntil(() -> {
				java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
				long check = System.nanoTime();
				boolean whole = ArenaMaps.WORLD_TREES.repair.idle() && damage(level) == 0;
				tickStart += System.nanoTime() - check; // comparer toute la carte au plan prend 50 ms : c'est le test, pas le jeu
				helper.assertTrue(whole, "Réparation en cours");
			})
			.thenExecuteAfter(40, () -> {
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				Arcanum.LOGGER.info("[foret] {} blocs réparés ; {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs", hole[0], tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0,
					ticks);
				helper.assertTrue(tickMax < 50_000_000L, "Un tick trop long : " + tickMax / 1_000_000 + " ms");
				helper.assertTrue(tickTotal / ticks < 25_000_000L, "Trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
				ticks = -1;
				ServerPlayer killer = all.getFirst();
				ServerPlayer victim = all.get(1); // les camps se remplissent à tour de rôle
				ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(victim, level.damageSources().indirectMagic(killer, killer), 1000F);
			})
			.thenExecuteAfter(ArenaRules.VICTORY_TICKS + 10, () -> {
				helper.assertFalse(Colosseum.active(), "Une élimination : la partie est finie");
				all.forEach(p -> helper.assertTrue(p.level() != level, "Chacun est rentré"));
				all.forEach(server.getPlayerList()::remove);
			})
			.thenSucceed();
	}
}
