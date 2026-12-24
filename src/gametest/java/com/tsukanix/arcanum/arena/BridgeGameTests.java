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

/** Le Pont des titans : plan sûr, lieux du raid, marche avec et sans le bras levé, six chemins, partie à huit. */
public final class BridgeGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static BridgePlan plan() {
		return (BridgePlan) ArenaMaps.BRIDGE.plan;
	}

	/** Le plan tel qu'il est au repos : le bras de la géante est absent. */
	private static final class AtRest extends ArenaPlan {
		private final ArenaPlan whole;

		AtRest(ArenaPlan whole) {
			super(whole.minY(), whole.height(), 118, 106);
			this.whole = whole;
		}

		@Override
		protected boolean column(int x, int z, byte[] out) {
			return false;
		}

		@Override
		public BlockState at(int x, int y, int z) {
			return whole.piece(x, y, z) == whole.hiddenPiece() ? Blocks.AIR.defaultBlockState() : whole.at(x, y, z);
		}

		@Override
		public BlockPos home() {
			return whole.home();
		}

		@Override
		public BlockPos center() {
			return whole.center();
		}

		@Override
		public double outside(double x, double z) {
			return whole.outside(x, z);
		}
	}

	private static List<BlockPos> raidSpots() {
		List<BlockPos> out = new ArrayList<>(BridgePlan.CROSSING);
		out.addAll(BridgePlan.WINCHES);
		out.addAll(BridgePlan.CHAINS);
		return out;
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse, tombe ou coule ; elle est offerte en PVP. */
	@GameTest
	public void plan(GameTestHelper helper) {
		BridgePlan first = new BridgePlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		BridgePlan second = new BridgePlan();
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
		Arcanum.LOGGER.info("[pont] {} blocs, {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents, {} échelles de secours", blocks, chunks.size(), millis,
			first.drawMillis(), second.drawMillis(), first.floating(), used.size(), first.ladderCount());
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.isRandomlyTicking()
				|| s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT), "Bloc qui change tout seul : " + s);
		}
		helper.assertTrue(millis < 6000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertTrue(ArenaMaps.pvp().contains(ArenaMaps.BRIDGE), "Offerte en PVP");
		helper.succeed();
	}

	/** Points d'apparition, bases, lieux du raid, place et loge : sol plein, dégagé, loin du bord, pareil des deux côtés ; le vide est ouvert. */
	@GameTest
	public void places(GameTestHelper helper) {
		BridgePlan plan = plan();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		helper.assertTrue(spots.size() >= 16, "Au moins 16 points d'apparition : " + spots.size());
		for (BlockPos p : spots) {
			helper.assertTrue(spots.contains(new BlockPos(-p.getX(), p.getY(), p.getZ())), "Points en miroir : " + p.toShortString());
			flat(helper, plan, p, 1.5, 3);
		}
		spots.addAll(List.of(plan.center(), plan.base(1), plan.base(2)));
		spots.addAll(raidSpots());
		spots.addAll(BridgePlan.CLIMB);
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
		}
		for (int side = -1; side <= 1; side += 2) { // le chemin des chaînes tient des deux côtés, bras posé ou non
			for (int z = -42; z <= -24; z++) {
				int planks = 0;
				for (int h = 13; h <= 16; h++) {
					planks += plan.at(side * 26, BridgePlan.FLOOR + h, z).isAir() ? 0 : 1;
				}
				helper.assertTrue(planks > 0, "Le chemin des chaînes est coupé en " + side * 26 + ", " + z);
			}
		}
		for (int i = 0; i < 16; i++) {
			flat(helper, plan, plan.lodge().offset((i % 7 - 3) * 2, 0, i / 7 * 2), 0, 3);
		}
		for (ArenaPlan each : new ArenaPlan[] { plan, plan.forRaid() }) {
			flat(helper, each, plan.stage(), BridgePlan.STAGE, BridgePlan.STAGE_HEIGHT);
			flat(helper, each, plan.base(1), 4, 3);
			flat(helper, each, plan.base(2), 4, 3);
			for (BlockPos p : BridgePlan.CROSSING) {
				flat(helper, each, p, 3.4, 4);
				flat(helper, each, new BlockPos(-p.getX(), p.getY(), p.getZ()), 3.4, 4);
			}
			for (int x = -86; x <= 86; x++) { // en tombant du pont, on traverse les nuages jusqu'en bas
				for (int z = -55; z <= 34; z++) {
					helper.assertTrue(each.at(x, plan.minY(), z).isAir(), "Le vide est bouché : " + x + " " + z);
				}
			}
		}
		// le raid : la place de la tête et des mains, le chemin du bras, plein sous les pieds et libre au-dessus
		ArenaPlan raid = plan.forRaid();
		for (Vec3 v : List.of(Vec3.atBottomCenterOf(BridgePlan.HEAD), Vec3.atBottomCenterOf(BridgePlan.LEAN))) {
			helper.assertTrue(raid.free(new AABB(v.x - 2.7, v.y, v.z - 2.7, v.x + 2.7, v.y + 7, v.z + 2.7)), "La tête cogne : " + v);
		}
		AtRest rest = new AtRest(raid);
		for (int x : new int[] { -21, 21 }) {
			helper.assertTrue(rest.free(new AABB(x - 2.3, BridgePlan.FLOOR + 3, -28.3, x + 2.3, BridgePlan.FLOOR + 6, -23.7)), "Une main cogne en " + x);
		}
		for (int i = 1; i < BridgePlan.CLIMB.size(); i++) {
			helper.assertTrue(((BridgePlan) raid).under(i).isSolidRender(), "Pas de sol au sceau " + i);
			flat(helper, raid, BridgePlan.CLIMB.get(i), 4, 5);
		}
		for (int x = -118; x <= 118; x++) { // rien d'autre que le bras n'est caché
			for (int z = -106; z <= 106; z++) {
				for (int y = plan.minY(); y < plan.minY() + plan.height(); y++) {
					if (plan.piece(x, y, z) == 0) {
						helper.assertTrue(plan.at(x, y, z).equals(raid.at(x, y, z)), "Le bras change selon le mode : " + x + " " + y + " " + z);
					}
				}
			}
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

	/** Un passage obligé d'un camp à l'autre, fermé par une cloison au milieu, sauf à cette hauteur : le chemin existe-t-il seul ? */
	private record Way(String name, int low, int high, int north, int south) {
	}

	/** Sans aucun sort : on va partout et on en revient, à égalité ; six chemins séparés mènent en face ; nulle part on ne reste coincé. */
	@GameTest
	public void walk(GameTestHelper helper) {
		BridgePlan plan = plan();
		AtRest rest = new AtRest(plan);
		PlanWalk walk = new PlanWalk(rest, 92, 60);
		BlockPos center = plan.center();
		int[] back = walk.far(List.of(center), true);
		int[] west = walk.far(List.of(plan.base(1)), false);
		int[] east = walk.far(List.of(plan.base(2)), false);
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(raidSpots());
		spots.add(center);
		List<String> cut = new ArrayList<>();
		for (BlockPos p : spots) {
			int a = west[walk.index(p)];
			int b = east[walk.index(new BlockPos(-p.getX(), p.getY(), p.getZ()))];
			if (a < 0 || b < 0 || back[walk.index(p)] < 0 || Math.abs(a - b) > 4) {
				cut.add(p.toShortString() + " : " + a + " et " + b);
			}
		}
		PlanWalk.Traps traps = walk.traps();
		PlanWalk.Traps up = new PlanWalk(plan, 92, 60).traps();
		PlanWalk.Traps raid = new PlanWalk(plan.forRaid(), 92, 60).traps();
		PlanWalk.Traps still = new PlanWalk(new AtRest(plan.forRaid()), 92, 60).traps();
		Arcanum.LOGGER.info("[pont] {} et {} pas du camp au milieu ; {} cases praticables ; coincées : {} ({}), bras levé {} ({}), raid {} ({}), raid bras levé {} ({}) ; coupés {}", west[walk.index(center)],
			east[walk.index(center)], traps.walkable(), traps.stuck().size(), traps.places(), up.stuck().size(), up.places(), still.stuck().size(), still.places(), raid.stuck().size(), raid.places(), cut);
		List<Way> ways = List.of(new Way("cale", BridgePlan.SERVICE - 5, -7, -17, 17), new Way("galerie", BridgePlan.GALLERY, -2, -27, -20), new Way("place", 0, 6, -20, 20), new Way("corniche", 8, 16, 21, 31),
			new Way("coursive", 0, 4, -40, -33));
		StringBuilder log = new StringBuilder();
		List<String> closed = new ArrayList<>();
		for (Way w : ways) { // une cloison en x = 0, percée seulement ici
			PlanWalk one = new PlanWalk(rest, 92, 60, p -> p.getX() == 0 && !(p.getY() - BridgePlan.FLOOR >= w.low && p.getY() - BridgePlan.FLOOR <= w.high && p.getZ() >= w.north && p.getZ() <= w.south));
			int far = one.far(List.of(plan.base(1)), false)[one.index(plan.base(2))];
			log.append(w.name).append(' ').append(far).append(" pas ; ");
			if (far < 0) {
				closed.add(w.name);
			}
		}
		int[] levels = { BridgePlan.LAP, BridgePlan.SERVICE, BridgePlan.GALLERY, 0, BridgePlan.CORNICE, BridgePlan.HIGH };
		int[] floors = new int[levels.length];
		int[] hand = new int[2];
		for (int x = -86; x <= 86; x++) {
			for (int z = -55; z <= 34; z++) {
				for (int k = 0; k < levels.length; k++) {
					int i = walk.index(new BlockPos(x, BridgePlan.FLOOR + levels[k], z));
					if (walk.stands(i) && west[i] >= 0 && back[i] >= 0) {
						floors[k]++;
						if (x != 0) {
							hand[x < 0 ? 0 : 1]++;
						}
					}
				}
			}
		}
		Arcanum.LOGGER.info("[pont] d'un camp à l'autre : {}cases par étage (genoux, salles, galerie, tablier, corniche, hourds) {} ; ouest et est {}", log, Arrays.toString(floors), Arrays.toString(hand));
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte ou inégal : " + cut);
		helper.assertTrue(closed.isEmpty(), "Chemins coupés : " + closed);
		helper.assertTrue(floors[1] > 800 && floors[2] > 250 && floors[3] > 2500 && floors[4] > 500 && floors[5] > 300, "Des étages trop petits : " + Arrays.toString(floors));
		helper.assertTrue(Math.abs(hand[0] - hand[1]) < hand[0] / 40, "Deux camps égaux : " + Arrays.toString(hand));
		helper.assertTrue(traps.stuck().isEmpty() && up.stuck().isEmpty() && raid.stuck().isEmpty() && still.stuck().isEmpty(), "On peut rester coincé : " + traps.places() + " | " + up.places() + " | "
			+ still.places() + " | " + raid.places());
		// l'escalade du raid : du bord de la place à la nuque
		int[] climb = new PlanWalk(plan.forRaid(), 92, 60).far(List.of(center), false);
		for (BlockPos p : BridgePlan.CLIMB) {
			helper.assertTrue(climb[walk.index(p)] >= 0, "On ne grimpe pas jusqu'à " + p.toShortString());
		}
		helper.succeed();
	}

	/** D'un point d'apparition, on ne voit aucun point d'apparition d'en face. */
	@GameTest
	public void hidden(GameTestHelper helper) {
		ArenaPlan plan = new AtRest(plan());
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
			return chunk == null ? 0 : ArenaMaps.BRIDGE.repair.differences(chunk, Integer.MAX_VALUE).size();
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
		Arcanum.LOGGER.info("[pont] {} : {} ms par tick en moyenne, {} au pire ({}), sur {} ticks à 8 joueurs", what, tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0, worst, ticks);
		helper.assertTrue(tickMax < 50_000_000L, what + " : un tick trop long : " + tickMax / 1_000_000 + " ms ; " + worst);
		helper.assertTrue(tickTotal / ticks < 25_000_000L, what + " : trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
		ticks = -1;
	}

	/** La réparation est finie et la carte est comme prévu ; le temps de cette comparaison n'est pas compté. */
	private static void whole(GameTestHelper helper, ServerLevel level) {
		java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
		long check = System.nanoTime();
		long checkCpu = cpu();
		boolean whole = ArenaMaps.BRIDGE.repair.idle() && damage(level) == 0;
		tickStart += System.nanoTime() - check;
		cpuStart += cpu() - checkCpu;
		helper.assertTrue(whole, "Réparation en cours");
	}

	/** Une vraie partie par équipes à huit : départ, trous, réparation, le bras qui arrive puis s'en va, carte remise à neuf, fin. */
	@GameTest(maxTicks = 9000, environment = "arcanum:bridge")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.BRIDGE.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "bridge", 1, 0, false)), "La partie doit se préparer");
		ArenaFalls falls = ArenaMaps.BRIDGE.falls;
		BlockPos arm = BridgePlan.CLIMB.get(1).below();
		int[] hole = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				helper.assertTrue(level.getBlockState(arm).isAir(), "Le bras est absent au départ");
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition : " + p.position()));
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { -49, 9, -13, 7 }, { 49, -8, 6, 7 }, { 27, 9, -50, 6 }, { 0, 5, 26, 6 } }) {
					for (BlockPos p : BlockPos.betweenClosed(new BlockPos(c[0] - c[3], 64 + c[1] - c[3], c[2] - c[3]), new BlockPos(c[0] + c[3], 64 + c[1] + c[3], c[2] + c[3]))) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
					}
				}
				hole[0] = damage(level);
				helper.assertTrue(hole[0] > 3000, "Des dégâts à réparer : " + hole[0]);
			})
			.thenExecuteAfter(1, BridgeGameTests::measure)
			.thenIdle(200)
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecuteAfter(40, () -> {
				long check = System.nanoTime();
				long checkCpu = cpu();
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				tickStart += System.nanoTime() - check;
				cpuStart += cpu() - checkCpu;
				report(helper, "réparation de " + hole[0] + " blocs");
				measure();
				falls.raise(level, 0, false);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				for (int i = 1; i < BridgePlan.CLIMB.size(); i++) {
					BlockPos p = BridgePlan.CLIMB.get(i);
					helper.assertTrue(level.getBlockState(p.below()).equals(plan().under(i)) && !level.getBlockState(p.below()).isAir(), "Le bras est là : " + p);
				}
				report(helper, "arrivée du bras");
				measure();
				falls.drop(level, 0);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				long check = System.nanoTime();
				long checkCpu = cpu();
				for (BlockPos p : BlockPos.betweenClosed(-34, 58, -54, 18, 84, -14)) {
					helper.assertTrue(plan().piece(p.getX(), p.getY(), p.getZ()) < 0 || level.getBlockState(p).isAir(), "Resté en l'air : " + p.toShortString());
				}
				tickStart += System.nanoTime() - check;
				cpuStart += cpu() - checkCpu;
				report(helper, "départ du bras");
				falls.restore(level, 0);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				helper.assertTrue(level.getBlockState(arm).isAir(), "Carte remise à neuf, sans le bras");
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
