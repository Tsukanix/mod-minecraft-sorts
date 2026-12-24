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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Le Champ de bataille en ruine : plan sûr, lieux du raid, marche, quatre chemins séparés, camps cachés l'un à l'autre, partie à huit. */
public final class BattlefieldGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static BattlefieldPlan plan() {
		return (BattlefieldPlan) ArenaMaps.BATTLEFIELD.plan;
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse, tombe ou coule ; elle est offerte en PVP. */
	@GameTest
	public void plan(GameTestHelper helper) {
		BattlefieldPlan first = new BattlefieldPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		BattlefieldPlan second = new BattlefieldPlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		Set<BlockState> used = new HashSet<>();
		int blocks = 0;
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				used.add(first.state(b));
				blocks += b != 0 ? 1 : 0;
			}
		}
		Arcanum.LOGGER.info("[bataille] {} blocs, {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents, {} échelles de secours", blocks, chunks.size(), millis,
			first.drawMillis(), second.drawMillis(), first.floating(), used.size(), first.ladderCount());
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.isRandomlyTicking()
				|| s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT), "Bloc qui change tout seul : " + s);
		}
		helper.assertTrue(millis < 6000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertTrue(ArenaMaps.pvp().contains(ArenaMaps.BATTLEFIELD), "Offerte en PVP");
		helper.succeed();
	}

	private static BlockPos mirror(BlockPos p) {
		return new BlockPos(-p.getX(), p.getY(), p.getZ());
	}

	/** Tout ce dont le raid se sert : fronts, bannières, prises, poste de commandement. */
	private static List<BlockPos> raidSpots() {
		List<BlockPos> out = new ArrayList<>(BattlefieldPlan.FRONTS);
		out.addAll(BattlefieldPlan.BANNERS);
		out.addAll(BattlefieldPlan.HOLDS);
		out.add(BattlefieldPlan.COMMAND);
		return out;
	}

	/** Points d'apparition, bases, lieux du raid, place et loge : sol plein, dégagé, loin du bord, pareil des deux côtés. */
	@GameTest
	public void places(GameTestHelper helper) {
		BattlefieldPlan plan = plan();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		helper.assertTrue(spots.size() >= 16, "Au moins 16 points d'apparition : " + spots.size());
		for (BlockPos p : spots) {
			helper.assertTrue(spots.contains(mirror(p)), "Points en miroir : " + p.toShortString());
			flat(helper, plan, p, 2.5, 4); // une équipe de raid arrive en rond autour
		}
		spots.addAll(List.of(plan.center(), plan.base(1), plan.base(2)));
		spots.addAll(raidSpots());
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
		}
		for (int i = 0; i < 16; i++) {
			flat(helper, plan, plan.lodge().offset((i % 7 - 3) * 2, 0, i / 7 * 2), 0, 3);
		}
		for (ArenaPlan each : new ArenaPlan[] { plan, plan.forRaid() }) {
			flat(helper, each, plan.stage(), BattlefieldPlan.STAGE, BattlefieldPlan.STAGE_HEIGHT);
			flat(helper, each, plan.base(1), 4, 4);
			flat(helper, each, plan.base(2), 4, 4);
			BattlefieldPlan.FRONTS.forEach(p -> flat(helper, each, p, 7, 5));
			BattlefieldPlan.BANNERS.forEach(p -> flat(helper, each, p, 5, 5));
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

	/** Un chemin d'un camp à l'autre : ce qui en reste quand une cloison en x = 0 ferme tout, sauf ici. */
	private record Way(String name, int low, int high, int north, int south) {
	}

	/** Sans aucun sort : on va partout et on en revient, à égalité ; plusieurs chemins séparés mènent en face ; nulle part on ne reste coincé. */
	@GameTest
	public void walk(GameTestHelper helper) {
		BattlefieldPlan plan = plan();
		PlanWalk walk = new PlanWalk(plan, 92, 68);
		BlockPos center = plan.center();
		int[] back = walk.far(List.of(center), true);
		int[] west = walk.far(List.of(plan.base(1)), false);
		int[] east = walk.far(List.of(plan.base(2)), false);
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(raidSpots());
		spots.add(center);
		for (BlockPos p : BattlefieldPlan.CORNERS) {
			spots.add(p);
			spots.add(mirror(p));
		}
		List<String> cut = new ArrayList<>();
		for (BlockPos p : spots) {
			int a = west[walk.index(p)];
			int b = east[walk.index(mirror(p))];
			if (a < 0 || b < 0 || back[walk.index(p)] < 0 || Math.abs(a - b) > 4) {
				cut.add(p.toShortString() + " : " + a + " et " + b);
			}
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[bataille] {} et {} pas du camp au milieu ; {} cases praticables ; coincées : {} ({}) ; coupés {}", west[walk.index(center)], east[walk.index(center)], traps.walkable(),
			traps.stuck().size(), traps.places(), cut);
		List<Way> ways = List.of(new Way("crête", 9, 20, -62, -33), new Way("armure", 0, 6, -62, -33), new Way("place", 0, 4, -25, 25), new Way("tranchée", -4, -1, 28, 34), new Way("crypte", -8, -4, 37, 52),
			new Way("chapelle", 0, 4, 37, 56));
		StringBuilder log = new StringBuilder();
		List<String> closed = new ArrayList<>();
		for (Way w : ways) {
			PlanWalk one = new PlanWalk(plan, 92, 68, p -> p.getX() == 0 && !(p.getY() - BattlefieldPlan.FLOOR >= w.low && p.getY() - BattlefieldPlan.FLOOR <= w.high && p.getZ() >= w.north && p.getZ() <= w.south));
			int far = one.far(List.of(plan.base(1)), false)[one.index(plan.base(2))];
			log.append(w.name).append(' ').append(far).append(" pas ; ");
			if (far < 0) {
				closed.add(w.name);
			}
		}
		int[] floors = new int[3];
		int[] hand = new int[2];
		for (int x = -86; x <= 86; x++) {
			for (int z = -62; z <= 62; z++) {
				for (int h = -10; h <= 20; h++) {
					int i = walk.index(new BlockPos(x, BattlefieldPlan.FLOOR + h, z));
					if (walk.stands(i) && west[i] >= 0 && back[i] >= 0) {
						floors[h < -2 ? 0 : h < 5 ? 1 : 2]++;
						if (x != 0) {
							hand[x < 0 ? 0 : 1]++;
						}
					}
				}
			}
		}
		Arcanum.LOGGER.info("[bataille] d'un camp à l'autre : {}cases par étage (fossés et souterrains, plaine, hauteurs) {} ; ouest et est {}", log, Arrays.toString(floors), Arrays.toString(hand));
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte ou inégal : " + cut);
		helper.assertTrue(closed.isEmpty(), "Chemins coupés : " + closed);
		helper.assertTrue(floors[0] > 900 && floors[1] > 12000 && floors[2] > 1500, "Des étages trop petits : " + Arrays.toString(floors));
		helper.assertTrue(Math.abs(hand[0] - hand[1]) < hand[0] / 40, "Deux camps égaux : " + Arrays.toString(hand));
		helper.assertTrue(traps.stuck().isEmpty(), "On peut rester coincé : " + traps.places());
		helper.succeed();
	}

	/** D'un point d'apparition, on ne voit aucun point d'apparition d'en face. */
	@GameTest
	public void hidden(GameTestHelper helper) {
		ArenaPlan plan = plan();
		List<String> seen = new ArrayList<>();
		for (BlockPos a : plan().spawns()) {
			for (BlockPos b : plan().spawns()) {
				if (a.getX() < 0 && b.getX() > 0) {
					Vec3 from = Vec3.atBottomCenterOf(a).add(0, 1.62, 0);
					Vec3 to = Vec3.atBottomCenterOf(b).add(0, 1, 0);
					boolean clear = true;
					for (int i = 0; i <= 1200 && clear; i++) {
						BlockPos p = BlockPos.containing(from.lerp(to, i / 1200.0));
						clear = !plan.at(p.getX(), p.getY(), p.getZ()).isSolidRender();
					}
					if (clear) {
						seen.add(a.toShortString() + " -> " + b.toShortString());
					}
				}
			}
		}
		helper.assertTrue(seen.isEmpty(), "Camps visibles : " + seen);
		helper.succeed();
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.BATTLEFIELD.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	private static long tickStart;
	private static long tickTotal;
	private static long cpuStart;
	private static String worst = "";
	private static long tickMax;
	private static int ticks = -1;

	static {
		ServerTickEvents.START_SERVER_TICK.register(s -> {
			tickStart = System.nanoTime();
			cpuStart = cpu();
			TickPause.start();
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (ticks >= 0) {
				long t = TickPause.without(System.nanoTime() - tickStart);
				ticks++;
				tickTotal += t;
				if (t > tickMax) {
					tickMax = t;
					worst = "tick " + ticks + ", dont " + (cpu() - cpuStart) / 10_000 / 100.0 + " ms de calcul";
				}
			}
		});
	}

	/** Temps de calcul du fil du serveur : le reste d'un tick est de l'attente (autres programmes). */
	private static long cpu() {
		return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
	}

	private static void measure() {
		tickTotal = tickMax = 0;
		ticks = 0;
	}

	private static void report(GameTestHelper helper, String what) {
		Arcanum.LOGGER.info("[bataille] {} : {} ms par tick en moyenne, {} au pire ({}), sur {} ticks à 8 joueurs", what, tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0, worst, ticks);
		helper.assertTrue(tickMax < 50_000_000L, what + " : un tick trop long : " + tickMax / 1_000_000 + " ms ; " + worst);
		helper.assertTrue(tickTotal / ticks < 25_000_000L, what + " : trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
		ticks = -1;
	}

	/** La réparation est finie et la carte est comme prévu ; le temps de cette comparaison n'est pas compté. */
	private static void whole(GameTestHelper helper, ServerLevel level) {
		java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
		long check = System.nanoTime();
		long checkCpu = cpu();
		boolean whole = ArenaMaps.BATTLEFIELD.repair.idle() && damage(level) == 0;
		tickStart += System.nanoTime() - check;
		cpuStart += cpu() - checkCpu;
		helper.assertTrue(whole, "Réparation en cours");
	}

	/** Une vraie partie par équipes à huit : départ, trous partout, carte remise à neuf, fin. */
	@GameTest(maxTicks = 9000, environment = "arcanum:battlefield")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.BATTLEFIELD.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "battlefield", 1, 0, false)), "La partie doit se préparer");
		int[] hole = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition : " + p.position()));
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { -40, 6, -50, 7 }, { 40, -2, 24, 7 }, { 0, 10, -46, 7 }, { 57, 6, 50, 6 }, { -63, 4, 7, 6 } }) {
					for (BlockPos p : BlockPos.betweenClosed(new BlockPos(c[0] - c[3], 64 + c[1] - c[3], c[2] - c[3]), new BlockPos(c[0] + c[3], 64 + c[1] + c[3], c[2] + c[3]))) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
					}
				}
				hole[0] = damage(level);
				helper.assertTrue(hole[0] > 3000, "Des dégâts à réparer : " + hole[0]);
			})
			.thenExecuteAfter(1, BattlefieldGameTests::measure)
			.thenIdle(200)
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecuteAfter(40, () -> {
				long check = System.nanoTime();
				long checkCpu = cpu();
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				tickStart += System.nanoTime() - check;
				cpuStart += cpu() - checkCpu;
				report(helper, "réparation de " + hole[0] + " blocs");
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
