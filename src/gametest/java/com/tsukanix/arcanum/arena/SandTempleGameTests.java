package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;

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
import net.minecraft.world.phys.Vec3;

/** Le Temple des sables : plan sûr, lieux du raid, terrasses et souterrains reliés à pied, partie entière, piliers tombés et réparation. */
public final class SandTempleGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static ArenaPlan plan() {
		return ArenaMaps.SAND_TEMPLE.plan;
	}

	/** Tous les lieux du raid. */
	private static List<BlockPos> raidPlaces() {
		List<BlockPos> out = new ArrayList<>(SandTemplePlan.SLABS);
		out.addAll(SandTemplePlan.MIRRORS);
		out.addAll(SandTemplePlan.LIGHT);
		return out;
	}

	private static BlockPos twin(BlockPos p) {
		return new BlockPos(-p.getX(), p.getY(), p.getZ());
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse ou tombe ; seule eau : des bassins pleins, tenus de tous côtés. */
	@GameTest
	public void plan(GameTestHelper helper) {
		SandTemplePlan first = new SandTemplePlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		SandTemplePlan second = new SandTemplePlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		Set<BlockState> used = new HashSet<>();
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				used.add(first.state(b));
			}
		}
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || !s.getFluidState().isEmpty() && !s.is(Blocks.WATER) || s.isRandomlyTicking()
				|| s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT), "Bloc qui change tout seul : " + s);
		}
		for (ChunkPos c : chunks) {
			for (BlockPos p : BlockPos.betweenClosed(c.x() << 4, first.minY(), c.z() << 4, (c.x() << 4) + 15, SandTemplePlan.FLOOR, (c.z() << 4) + 15)) {
				if (first.at(p.getX(), p.getY(), p.getZ()).is(Blocks.WATER)) {
					for (BlockPos q : List.of(p.below(), p.north(), p.south(), p.east(), p.west())) {
						BlockState s = first.at(q.getX(), q.getY(), q.getZ());
						helper.assertTrue(s.is(Blocks.WATER) || s.isSolidRender(), "L'eau fuit en " + p.toShortString());
					}
				}
			}
		}
		Arcanum.LOGGER.info("[temple] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating(), used.size());
		helper.assertTrue(millis < 4000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertTrue(!first.draft() && ArenaMaps.pvp().contains(ArenaMaps.SAND_TEMPLE), "La carte est finie et offerte en PVP");
		helper.succeed();
	}

	/** Points d'apparition, bases, loge, cour, dalles, miroirs et trajet du rayon : sur un sol plein, dégagés, loin du bord. */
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
		spots.addAll(raidPlaces());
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
		for (int i = 0; i < SandTemplePlan.PILLARS.size(); i++) {
			BlockPos p = SandTemplePlan.PILLARS.get(i);
			for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, SandTemplePlan.PILLAR_HEIGHT - 1, 1))) {
				helper.assertTrue(plan.piece(q.getX(), q.getY(), q.getZ()) == i && plan.at(q.getX(), q.getY(), q.getZ()).isSolidRender(), "Pilier " + i + " troué : " + q.toShortString());
			}
		}
		flat(helper, plan, plan.stage(), SandTemplePlan.STAGE, SandTemplePlan.STAGE_HEIGHT);
		flat(helper, plan, plan.base(1), 4, 3);
		flat(helper, plan, plan.base(2), 4, 3);
		for (BlockPos p : SandTemplePlan.SLABS) {
			flat(helper, plan, p, 4, 4);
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
				if (plan.piece(p.getX(), p.getY() + h, p.getZ()) >= 0) {
					continue; // un pilier
				}
				helper.assertTrue(plan.at(p.getX(), p.getY() + h, p.getZ()).isAir(), "Encombré : " + p.above(h).toShortString());
			}
		}
	}

	/** Sans aucun sort, on va partout : chaque lieu depuis chaque camp, aller et retour, par des chemins de même longueur, et on ne reste coincé nulle part. */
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
		spots.addAll(raidPlaces());
		List<String> cut = new ArrayList<>();
		for (BlockPos p : spots) {
			int i = walk.index(p);
			if (back[i] < 0 || west[i] < 0 || east[i] < 0) {
				cut.add(p.toShortString());
			}
		}
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte à pied : " + cut);
		for (List<BlockPos> some : List.of(SandTemplePlan.SLABS, SandTemplePlan.CELLARS)) {
			for (BlockPos p : some) {
				int a = west[walk.index(p)];
				int b = east[walk.index(twin(p))];
				Arcanum.LOGGER.info("[temple] {} : {} pas depuis l'ouest, son jumeau {} depuis l'est", p.toShortString(), a, b);
				helper.assertTrue(a >= 0 && Math.abs(a - b) <= 4, "Chemins inégaux vers " + p.toShortString() + " : " + a + " et " + b);
			}
		}
		helper.assertTrue(Math.abs(west[walk.index(center)] - east[walk.index(center)]) <= 4, "Même distance au milieu");
		// dessous, au sol, sur les terrasses, plus haut
		int[] floors = new int[4];
		for (BlockPos p : BlockPos.betweenClosed(-83, plan.minY() + 1, -63, 83, SandTemplePlan.FLOOR + 20, 63)) {
			int i = walk.index(p);
			int h = p.getY() - SandTemplePlan.FLOOR;
			floors[h < -4 ? 0 : h < 7 ? 1 : h < 12 ? 2 : 3] += walk.stands(i) && west[i] >= 0 && back[i] >= 0 ? 1 : 0;
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[temple] {} pas jusqu'au milieu ; cases dessous, au sol, sur les terrasses, plus haut : {} ; {} cases praticables, {} coincées : {}", west[walk.index(center)],
			Arrays.toString(floors), traps.walkable(), traps.stuck().size(), traps.places());
		helper.assertTrue(floors[0] > 1200 && floors[2] > 1500 && floors[3] > 200, "Des étages trop petits : " + Arrays.toString(floors));
		helper.assertTrue(traps.stuck().isEmpty(), "On peut rester coincé : " + traps.stuck().size() + " : " + traps.places());
		helper.succeed();
	}

	/** Aucun point d'apparition ne voit ceux de l'autre camp, ni la base d'en face. */
	@GameTest
	public void hidden(GameTestHelper helper) {
		ArenaPlan plan = plan();
		List<BlockPos> west = new ArrayList<>(plan.spawns().stream().filter(p -> p.getX() < 0).toList());
		List<BlockPos> east = new ArrayList<>(plan.spawns().stream().filter(p -> p.getX() > 0).toList());
		west.add(plan.base(1));
		east.add(plan.base(2));
		for (BlockPos a : west) {
			for (BlockPos b : east) {
				Vec3 from = Vec3.atBottomCenterOf(a).add(0, 1.62, 0);
				Vec3 to = Vec3.atBottomCenterOf(b).add(0, 1.62, 0);
				boolean wall = false;
				for (double t = 0; t <= 1 && !wall; t += 0.002) {
					BlockPos p = BlockPos.containing(from.lerp(to, t));
					wall = plan.at(p.getX(), p.getY(), p.getZ()).isSolidRender() && plan.piece(p.getX(), p.getY(), p.getZ()) < 0;
				}
				helper.assertTrue(wall, a.toShortString() + " voit " + b.toShortString());
			}
		}
		helper.succeed();
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.SAND_TEMPLE.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	private static long tickStart;
	private static long tickTotal;
	private static long tickMax;
	private static int ticks = -1;
	/** Le pire tick, expliqué : ce qui n'est pas du calcul est de l'attente (autres programmes du PC). */
	private static String worst = "";
	private static long cpuStart;

	private static long cpu() {
		return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
	}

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
					worst = "tick " + ticks + " : " + t / 10_000 / 100.0 + " ms, dont " + (cpu() - cpuStart) / 10_000 / 100.0 + " de calcul";
				}
			}
		});
	}

	/** La réparation est finie et la carte est comme prévu ; le temps de cette comparaison n'est pas compté. */
	private static void whole(GameTestHelper helper, ServerLevel level) {
		java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
		long check = System.nanoTime();
		boolean whole = ArenaMaps.SAND_TEMPLE.repair.idle() && damage(level) == 0;
		tickStart += System.nanoTime() - check;
		helper.assertTrue(whole, "Réparation en cours");
	}

	/** Dessous, on y voit assez pour se battre, même la nuit. */
	private static void light(GameTestHelper helper, ServerLevel level) {
		int n = 0;
		List<String> dark = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(-83, SandTemplePlan.FLOOR + SandTemplePlan.LOWER, -60, 83, SandTemplePlan.FLOOR - 6, 60)) {
			if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isSolidRender()) {
				n++;
				if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) < 6) {
					dark.add(p.toShortString());
				}
			}
		}
		Arcanum.LOGGER.info("[temple] {} cases souterraines, {} sombres : {}", n, dark.size(), dark.stream().limit(30).toList());
		helper.assertTrue(dark.size() * 20 < n, "Souterrains trop sombres : " + dark.size() + " cases sur " + n);
	}

	/** Une vraie partie par équipes à huit : départ, trous à tous les étages, réparation, les six piliers tombent puis reviennent, une élimination, fin. Mesure le temps par tick. */
	@GameTest(maxTicks = 8000, environment = "arcanum:sand_temple")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.SAND_TEMPLE.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "sand_temple", 1, 0, false)), "La partie doit se préparer");
		int[] hole = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition"));
				// la cour et le réservoir, l'oasis, une dune, une maison, la coupole : avec mises à jour, comme un sort
				for (int[] c : new int[][] { { 8, -4, 4, 7 }, { 0, -1, 46, 7 }, { 60, 2, 56, 6 }, { -49, 9, -20, 7 }, { 18, 30, 12, 7 } }) {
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
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecuteAfter(40, () -> {
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				Arcanum.LOGGER.info("[temple] {} blocs réparés ; {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs", hole[0], tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0,
					ticks);
				helper.assertTrue(tickMax < 50_000_000L, "Un tick trop long : " + worst);
				helper.assertTrue(tickTotal / ticks < 25_000_000L, "Trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
				light(helper, level);
			})
			.thenExecuteAfter(1, () -> {
				tickTotal = tickMax = 0;
				ticks = 0;
				for (int i = 0; i < SandTemplePlan.PILLARS.size(); i++) {
					ArenaMaps.SAND_TEMPLE.falls.drop(level, i);
				}
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				for (BlockPos p : SandTemplePlan.PILLARS) {
					helper.assertTrue(level.getBlockState(p).isAir() && level.getBlockState(p.above(SandTemplePlan.PILLAR_HEIGHT - 1)).isAir() && !level.getBlockState(p.below()).isAir(),
						"Pilier tombé : " + p.toShortString());
				}
				ArenaMaps.SAND_TEMPLE.falls.restore(level, 0);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				for (BlockPos p : SandTemplePlan.PILLARS) {
					helper.assertFalse(level.getBlockState(p).isAir(), "Pilier revenu : " + p.toShortString());
				}
				Arcanum.LOGGER.info("[temple] six piliers tombés puis remis ; {} ms par tick en moyenne, {} au pire, sur {} ticks", tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0,
					ticks);
				helper.assertTrue(tickMax < 50_000_000L, "Un tick trop long : " + worst);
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

	/** Les veilleurs du raid sortent des camps, contournent les paravents et rejoignent huit joueurs dans la cour. Mesure le temps par tick. */
	@GameTest(maxTicks = 6000, environment = "arcanum:sand_temple_raid")
	public void march(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> com.tsukanix.arcanum.Guests.survival(ArenaGameTests.player(helper))).toList();
		Raids.stop(server);
		String error = Raids.start(server, new RaidOptions("sand_temple", RaidOptions.Variant.WAVES, RaidOptions.Difficulty.NORMAL), all);
		helper.assertTrue(error == null, "Le raid doit se préparer : " + error);
		Set<java.util.UUID> came = new HashSet<>();
		Set<java.util.UUID> seen = new HashSet<>();
		int[] age = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> Raids.of(all.getFirst()) != null && Raids.of(all.getFirst()).alive() > 0))
			.thenExecute(() -> {
				tickTotal = tickMax = 0;
				ticks = 0;
			})
			.thenExecuteFor(600, () -> {
				age[0]++;
				for (int i = 0; i < all.size(); i++) {
					ServerPlayer p = all.get(i);
					p.setHealth(p.getMaxHealth());
					double a = i * Math.PI / 4;
					p.teleportTo(p.level(), 0.5 + Math.cos(a) * 5, SandTemplePlan.FLOOR, 0.5 + Math.sin(a) * 5, Set.of(), 0F, 0F, true);
				}
				for (var c : Raids.of(all.getFirst()).creatures()) {
					if (age[0] < 200) {
						seen.add(c.getUUID());
					}
					if (Math.hypot(c.getX(), c.getZ()) < 30) {
						came.add(c.getUUID());
					}
				}
			})
			.thenExecute(() -> {
				long n = seen.stream().filter(came::contains).count();
				Arcanum.LOGGER.info("[temple] {} veilleurs sur {} arrivés dans la cour en 30 s ; {} ms par tick en moyenne, {} au pire, à 8 joueurs", n, seen.size(), tickTotal / ticks / 10_000 / 100.0,
					tickMax / 10_000 / 100.0);
				helper.assertTrue(n * 10 >= seen.size() * 9L && n > 0, "Des veilleurs perdus en route : " + n + " sur " + seen.size());
				// la recherche de chemin d'une vague est répartie (RaidBrain.walk)
				helper.assertTrue(tickMax < 50_000_000L, "Un tick trop long : " + worst);
				helper.assertTrue(tickTotal / ticks < 25_000_000L, "Trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
				ticks = -1;
				Raids.stop(server);
				all.forEach(server.getPlayerList()::remove);
			})
			.thenSucceed();
	}
}
