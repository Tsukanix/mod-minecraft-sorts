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
import net.minecraft.world.level.block.state.BlockState;

/** La Nécropole gelée : plan sûr, lieux du raid, étages reliés à pied, camps cachés, fosse ouverte puis refermée, partie entière à huit. */
public final class NecropolisGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static ArenaPlan plan() {
		return ArenaMaps.NECROPOLIS.plan;
	}

	private static List<BlockPos> raidSpots() {
		List<BlockPos> out = new ArrayList<>(NecropolisPlan.FIRES);
		out.addAll(NecropolisPlan.TOMBS);
		out.addAll(NecropolisPlan.BRAZIERS);
		return out;
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse ou tombe ; elle est offerte en PVP. */
	@GameTest
	public void plan(GameTestHelper helper) {
		NecropolisPlan first = new NecropolisPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		NecropolisPlan second = new NecropolisPlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		Set<BlockState> used = new HashSet<>();
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				used.add(first.state(b));
			}
		}
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || s.isRandomlyTicking(), "Bloc qui change tout seul : " + s);
		}
		Arcanum.LOGGER.info("[necropole] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating(), used.size());
		helper.assertTrue(millis < 6000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertFalse(first.draft(), "La carte est finie");
		helper.succeed();
	}

	/** Points d'apparition, bases, loge, place, feux, tombeaux et braseros : sur un sol plein, dégagés, loin du bord. */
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
		spots.addAll(raidSpots());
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
		flat(helper, plan, plan.stage(), NecropolisPlan.STAGE, NecropolisPlan.STAGE_HEIGHT);
		flat(helper, plan, plan.base(1), 4, 3);
		flat(helper, plan, plan.base(2), 4, 3);
		for (BlockPos p : NecropolisPlan.FIRES) {
			flat(helper, plan, p, 3, 4);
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

	/** Sans aucun sort, on va partout, aller et retour, par des chemins de même longueur ; nulle part on ne reste coincé. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = plan();
		PlanWalk walk = new PlanWalk(plan, 112, 106);
		BlockPos center = plan.center();
		int[] back = walk.far(List.of(center), true);
		int[] west = walk.far(List.of(plan.base(1)), false);
		int[] east = walk.far(List.of(plan.base(2)), false);
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(List.of(center, plan.base(1), plan.base(2)));
		spots.addAll(raidSpots());
		List<String> cut = new ArrayList<>();
		for (BlockPos p : spots) {
			int i = walk.index(p);
			if (back[i] < 0 || west[i] < 0 || east[i] < 0) {
				cut.add(p.toShortString());
			}
		}
		// catacombes, allées, terrasses, butte et beffrois
		int[] levels = { NecropolisPlan.CRYPT, 0, NecropolisPlan.UPPER, NecropolisPlan.HIGH, 16 };
		int[] floors = new int[levels.length];
		for (int x = -84; x <= 84; x++) {
			for (int z = -64; z <= 64; z++) {
				for (int k = 0; k < levels.length; k++) {
					int i = walk.index(new BlockPos(x, NecropolisPlan.FLOOR + levels[k], z));
					floors[k] += walk.stands(i) && west[i] >= 0 && back[i] >= 0 ? 1 : 0;
				}
			}
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[necropole] {} et {} pas jusqu'au milieu ; catacombes, allées, terrasses, butte, beffrois : {} cases ; {} praticables, {} coincées : {} ; coupés {}", west[walk.index(center)],
			east[walk.index(center)], Arrays.toString(floors), traps.walkable(), traps.stuck().size(), traps.places(), cut);
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte à pied : " + cut);
		for (BlockPos p : NecropolisPlan.FIRES) {
			int a = west[walk.index(p)];
			int b = east[walk.index(new BlockPos(-p.getX(), p.getY(), p.getZ()))];
			helper.assertTrue(Math.abs(a - b) <= 4, "Chemins inégaux vers " + p.toShortString() + " : " + a + " et " + b);
		}
		helper.assertTrue(Math.abs(west[walk.index(center)] - east[walk.index(center)]) <= 4, "Même distance au milieu");
		helper.assertTrue(floors[0] > 2500 && floors[2] > 3500 && floors[3] > 500 && floors[4] > 40, "Des étages trop petits : " + Arrays.toString(floors));
		helper.assertTrue(traps.stuck().isEmpty(), "On peut rester coincé : " + traps.stuck().size() + " : " + traps.places());
		helper.succeed();
	}

	/** D'un point d'apparition, on ne voit aucun point d'apparition d'en face. */
	@GameTest
	public void hidden(GameTestHelper helper) {
		ArenaPlan plan = plan();
		List<String> seen = new ArrayList<>();
		for (BlockPos a : plan.spawns()) {
			for (BlockPos b : plan.spawns()) {
				if (a.getX() < 0 && b.getX() > 0 && sees(plan, a, b)) {
					seen.add(a.toShortString() + " -> " + b.toShortString());
				}
			}
		}
		helper.assertTrue(seen.isEmpty(), "Camps visibles : " + seen);
		helper.succeed();
	}

	private static boolean sees(ArenaPlan plan, BlockPos a, BlockPos b) {
		int n = 1200;
		for (int i = 0; i <= n; i++) {
			double k = i / (double) n;
			if (plan.at((int) Math.floor(a.getX() + 0.5 + (b.getX() - a.getX()) * k), a.getY() + 1, (int) Math.floor(a.getZ() + 0.5 + (b.getZ() - a.getZ()) * k)).isSolidRender()) {
				return false;
			}
		}
		return true;
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.NECROPOLIS.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	/** Blocs qui casseraient au premier changement voisin : bougie ou lanterne sans appui, neige sur du vide. */
	private static List<String> loose(ServerLevel level) {
		List<String> out = new ArrayList<>();
		for (ChunkPos c : plan().chunks()) {
			for (int i = 0; i < 256 * plan().height(); i++) {
				BlockPos p = new BlockPos((c.x() << 4) + (i & 15), plan().minY() + (i >> 8), (c.z() << 4) + (i >> 4 & 15));
				BlockState s = plan().at(p.getX(), p.getY(), p.getZ());
				if (!s.isAir() && !s.canSurvive(level, p)) {
					out.add(s.getBlock() + " " + p.toShortString());
				}
			}
		}
		return out;
	}

	/** La dalle de la place tombe : seulement elle, avec des marches pour ressortir ; puis tout revient, carte remise à neuf. */
	@GameTest(maxTicks = 4000, environment = "arcanum:necropolis_pit")
	public void pit(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ArenaMap map = ArenaMaps.NECROPOLIS;
		ServerLevel level = map.level(server);
		boolean[] ready = new boolean[1];
		map.prepare(level, l -> ready[0] = true);
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> ready[0]))
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				List<String> loose = loose(level);
				helper.assertTrue(loose.isEmpty(), loose.size() + " blocs mal posés : " + loose.stream().limit(30).toList());
				map.falls.drop(level, 0);
			})
			.thenWaitUntil(() -> helper.assertTrue(map.repair.idle() && holes(level) > 0, "La dalle tombe"))
			.thenExecuteAfter(5, () -> {
				int r = NecropolisPlan.PIT + 2;
				for (BlockPos p : BlockPos.betweenClosed(-r, NecropolisPlan.FLOOR - 8, -r, r, NecropolisPlan.FLOOR + 2, r)) {
					boolean gone = plan().piece(p.getX(), p.getY(), p.getZ()) == 0;
					helper.assertTrue(gone ? level.getBlockState(p).isAir() : level.getBlockState(p).equals(plan().at(p.getX(), p.getY(), p.getZ())), "Seule la dalle tombe : " + p.toShortString());
				}
				for (int x = -r; x <= r; x++) { // d'une marche à l'autre, jamais plus d'un bloc
					for (int z = -r; z <= r; z++) {
						helper.assertTrue(Math.abs(floorAt(level, x, z) - floorAt(level, x + 1, z)) <= 1 && Math.abs(floorAt(level, x, z) - floorAt(level, x, z + 1)) <= 1, "Marche trop haute : " + x + " " + z);
					}
				}
				helper.assertTrue(floorAt(level, 0, 0) == NecropolisPlan.FLOOR - NecropolisPlan.PIT_DEPTH, "Le fond de la fosse : " + floorAt(level, 0, 0));
				map.falls.raise(level, 0, false);
			})
			.thenWaitUntil(() -> helper.assertTrue(map.repair.idle() && holes(level) == 0, "La dalle revient"))
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(damage(level) == 0, "Carte remise à neuf : " + damage(level));
				map.release(server);
			})
			.thenSucceed();
	}

	private static int holes(ServerLevel level) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(-6, NecropolisPlan.FLOOR - 5, -6, 6, NecropolisPlan.FLOOR - 1, 6)) {
			n += level.getBlockState(p).isAir() ? 1 : 0;
		}
		return n;
	}

	private static int floorAt(ServerLevel level, int x, int z) {
		int y = NecropolisPlan.FLOOR + 1;
		while (level.getBlockState(new BlockPos(x, y - 1, z)).isAir()) {
			y--;
		}
		return y;
	}

	private static long tickStart;
	private static long tickTotal;
	private static long tickMax;
	private static int ticks = -1;

	static {
		ServerTickEvents.START_SERVER_TICK.register(s -> { // d'un départ à l'autre : tout compris
			long now = System.nanoTime();
			if (ticks > 0) {
				long t = TickPause.without(now - tickStart);
				tickTotal += t;
				tickMax = Math.max(tickMax, t);
			}
			tickStart = now;
			TickPause.start();
			ticks += ticks >= 0 ? 1 : 0;
		});
	}

	/** Une vraie partie par équipes à huit : départ, trous à tous les étages, réparation, deux éliminations, fin. Mesure le temps par tick. */
	@GameTest(maxTicks = 8000, environment = "arcanum:necropolis")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.NECROPOLIS.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "necropolis", 1, 0, false)), "La partie doit se préparer");
		int[] hole = new int[4];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition"));
				// la place, un clocher, un pont, une salle des catacombes : avec mises à jour, comme un sort
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { 13, 10, -35, 6 }, { 52, 5, -18, 6 }, { -40, -6, -14, 7 } }) {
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
				boolean idle = ArenaMaps.NECROPOLIS.repair.idle();
				if (idle && ticks > 0) { // les relevés du test ne comptent pas
					hole[1] = (int) (tickTotal / ticks / 1000);
					hole[2] = (int) (tickMax / 1000);
					hole[3] = ticks;
					ticks = -1;
				}
				helper.assertTrue(idle && damage(level) == 0, "Réparation en cours");
			})
			.thenExecuteAfter(40, () -> {
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				Arcanum.LOGGER.info("[necropole] {} blocs réparés ; {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs", hole[0], hole[1] / 1000.0, hole[2] / 1000.0, hole[3]);
				helper.assertTrue(hole[1] < 25_000 && hole[2] < 50_000, "Trop lent : " + hole[1] + " et " + hole[2] + " µs par tick");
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
