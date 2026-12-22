package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.SkyIslesPlan.Isle;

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

/** Les Îles célestes brisées : plan sûr, lieux du raid, marche et vents, morceaux qui tombent entiers, partie à huit. */
public final class SkyIslesGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;
	private static final int BACK = SkyIslesPlan.BACK;

	private static ArenaPlan plan() {
		return ArenaMaps.SKY_ISLES.plan;
	}

	private static int piece(BlockPos p) {
		return plan().piece(p.getX(), p.getY(), p.getZ());
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse, tombe ou coule ; le jeu la propose en PVP. */
	@GameTest
	public void plan(GameTestHelper helper) {
		SkyIslesPlan first = new SkyIslesPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		SkyIslesPlan second = new SkyIslesPlan();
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
		for (BlockState s : used) {
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.isRandomlyTicking()
				|| s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT), "Bloc qui change tout seul : " + s);
		}
		Arcanum.LOGGER.info("[iles] {} blocs, {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents", blocks, chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating(), used.size());
		helper.assertTrue(millis < 4000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertTrue(ArenaMaps.pvp().contains(ArenaMaps.SKY_ISLES), "Offerte en PVP");
		helper.succeed();
	}

	/** Points d'apparition, bases, lieux du raid, scène, dos et loge : sol plein, dégagé, loin du bord, pareil des deux côtés. */
	@GameTest
	public void places(GameTestHelper helper) {
		ArenaPlan plan = plan();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		helper.assertTrue(spots.size() >= 16, "Au moins 16 points d'apparition : " + spots.size());
		for (BlockPos p : spots) {
			helper.assertTrue(spots.contains(new BlockPos(-p.getX(), p.getY(), p.getZ())), "Points en miroir : " + p.toShortString());
			flat(helper, p, 1.5, 3);
		}
		spots.addAll(List.of(plan.center(), plan.base(1), plan.base(2)));
		spots.addAll(SkyIslesPlan.VANES);
		spots.addAll(SkyIslesPlan.ANCHORS);
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
		}
		flat(helper, plan.stage(), SkyIslesPlan.STAGE, 14);
		flat(helper, plan.base(1), 4, 3);
		flat(helper, plan.base(2), 4, 3);
		SkyIslesPlan.VANES.forEach(p -> flat(helper, p, 2.3, 3));
		SkyIslesPlan.ANCHORS.forEach(p -> flat(helper, p, 2.3, 3));
		SkyIslesPlan.CHAINS.forEach(p -> flat(helper, p, 2.3, 4));
		flat(helper, SkyIslesPlan.HEAD, 3, 5);
		for (int i = 0; i < 8; i++) { // l'arrivée sur le dos
			flat(helper, SkyIslesPlan.TAIL.offset((i % 3 - 1) * 3, 0, -i / 3 * 2), 1, 3);
		}
		for (int i = 0; i < 16; i++) {
			flat(helper, plan.lodge().offset((i % 7 - 3) * 2, 0, i / 7 * 2), 0, 3);
		}
		// la bande de marche du dos : plate, libre entre les épines, qui sont bien là
		for (int z = -30; z <= 30; z++) {
			for (int x = -SkyIslesPlan.BACK_WIDTH + 1; x < SkyIslesPlan.BACK_WIDTH; x++) {
				int fx = x;
				int fz = z;
				boolean spine = SkyIslesPlan.SPINES.stream().anyMatch(p -> Math.abs(p.getX() - fx) <= 1 && Math.abs(p.getZ() - fz) <= 1);
				helper.assertTrue(plan.at(x, SkyIslesPlan.BACK_Y - 1, z).isSolidRender(), "Dos troué : " + x + " " + z);
				for (int h = 0; h < 3; h++) {
					helper.assertTrue(plan.at(x, SkyIslesPlan.BACK_Y + h, z).isAir() != spine, "Épine ou obstacle : " + x + " " + h + " " + z);
				}
			}
		}
		helper.succeed();
	}

	private static void flat(GameTestHelper helper, BlockPos at, double radius, int high) {
		ArenaPlan plan = plan();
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

	/** Chaque île tient debout toute seule et tombe en entier : aucun bloc collé à un autre morceau, aucun reste sans attache. */
	@GameTest
	public void pieces(GameTestHelper helper) {
		ArenaPlan plan = plan();
		int[] count = new int[BACK + 2];
		List<String> glued = new ArrayList<>();
		for (ChunkPos c : plan.chunks()) {
			for (BlockPos p : BlockPos.betweenClosed(c.x() << 4, plan.minY(), c.z() << 4, (c.x() << 4) + 15, plan.minY() + plan.height() - 1, (c.z() << 4) + 15)) {
				if (plan.at(p.getX(), p.getY(), p.getZ()).isAir()) {
					continue;
				}
				int k = piece(p);
				count[k + 1]++;
				helper.assertTrue(k >= 0 || Math.abs(p.getZ()) > 80, "Un bloc de la zone de jeu qui ne tombe pas : " + p.toShortString());
				for (var d : net.minecraft.core.Direction.values()) {
					BlockPos q = p.relative(d);
					if (piece(q) != k && !plan.at(q.getX(), q.getY(), q.getZ()).isAir()) {
						glued.add(p.toShortString() + " (" + k + " et " + piece(q) + ")");
					}
				}
			}
		}
		Arcanum.LOGGER.info("[iles] blocs hors morceau, puis par morceau : {}", Arrays.toString(count));
		helper.assertTrue(glued.isEmpty(), "Morceaux collés : " + glued.stream().limit(20).toList());
		helper.assertTrue(count[2] > 0 && Math.abs(count[2] - count[3]) < count[2] / 50, "Deux camps égaux : " + count[2] + " et " + count[3]);
		helper.succeed();
	}

	/** Le trajet de chaque courant d'air est libre, du départ à l'arrivée. */
	@GameTest
	public void winds(GameTestHelper helper) {
		for (ArenaWinds.Wind w : plan().winds()) {
			flat(helper, w.from(), 1.5, 3);
			flat(helper, w.to(), 1.5, 3);
			Vec3 a = Vec3.atBottomCenterOf(w.from());
			Vec3 b = Vec3.atBottomCenterOf(w.to());
			for (double t = 0; t <= 1; t += 0.01) { // la courbe de ArenaWinds
				Vec3 at = a.lerp(b, t).add(0, 4 * t * (1 - t) * (3 + a.distanceTo(b) * 0.12) + 0.1, 0);
				helper.assertTrue(plan().free(new AABB(at.x - 0.7, at.y, at.z - 0.7, at.x + 0.7, at.y + 1.9, at.z + 0.7)), "Le vent " + w.a() + " → " + w.b() + " cogne en " + at);
			}
		}
		helper.succeed();
	}

	/** Île par île, sans aucun sort : de partout on rejoint le vent qui mène au milieu, même quand les autres îles sont tombées. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = plan();
		PlanWalk walk = new PlanWalk(plan, 96, 84);
		BlockPos center = plan.center();
		walk.with(plan.winds().stream().filter(w -> w.a() == 0 || w.b() == 0).toList());
		PlanWalk.Traps traps = walk.traps(center, p -> piece(p.below()) != BACK);
		Arcanum.LOGGER.info("[iles] {} cases praticables sur les îles, {} coincées : {}", traps.walkable(), traps.stuck().size(), traps.places());
		PlanWalk.Traps top = walk.traps(SkyIslesPlan.HEAD, p -> piece(p.below()) == BACK);
		Arcanum.LOGGER.info("[iles] {} cases praticables sur le Léviathan, {} coincées : {}", top.walkable(), top.stuck().size(), top.places());
		debug(walk, traps); // DEBUG
		debug(walk, top); // DEBUG
		int[] west = walk.far(List.of(plan.base(1)), false);
		int[] east = walk.far(List.of(plan.base(2)), false);
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(SkyIslesPlan.VANES);
		spots.addAll(SkyIslesPlan.ANCHORS);
		spots.add(center);
		for (BlockPos p : spots) {
			int a = west[walk.index(p)];
			int b = east[walk.index(new BlockPos(-p.getX(), p.getY(), p.getZ()))];
			helper.assertTrue(a >= 0 && b >= 0, "Hors d'atteinte : " + p.toShortString());
			helper.assertTrue(Math.abs(a - b) <= 4, "Chemins inégaux vers " + p.toShortString() + " : " + a + " et " + b);
		}
		// de la hauteur : la tour, le moulin, le grand escalier, le château des navires
		int[] high = new int[SkyIslesPlan.ISLES.size()];
		for (int i = 0; i < high.length; i++) {
			Isle isle = SkyIslesPlan.ISLES.get(i);
			for (BlockPos p : BlockPos.betweenClosed(isle.at().offset(-28, 4, -28), isle.at().offset(28, 20, 28))) {
				int k = Math.abs(p.getX()) > 96 || Math.abs(p.getZ()) > 84 ? -1 : walk.index(p);
				high[i] += k >= 0 && piece(p) == i && walk.stands(k) && west[k] >= 0 ? 1 : 0;
			}
		}
		Arcanum.LOGGER.info("[iles] {} pas du camp au milieu ; cases en hauteur par île : {}", west[walk.index(center)], Arrays.toString(high));
		helper.assertTrue(Arrays.stream(high).allMatch(n -> n > 40), "Une île sans hauteur : " + Arrays.toString(high));
		int[] on = walk.far(List.of(SkyIslesPlan.TAIL), false);
		SkyIslesPlan.CHAINS.forEach(p -> helper.assertTrue(on[walk.index(p)] >= 0, "Chaîne hors d'atteinte : " + p));
		helper.assertTrue(on[walk.index(SkyIslesPlan.HEAD)] >= 0, "La tête du Léviathan est hors d'atteinte");
		helper.assertTrue(traps.stuck().isEmpty() && top.stuck().isEmpty(), "On peut rester coincé : " + traps.places() + " | " + top.places());
		helper.succeed();
	}

	private static void debug(PlanWalk walk, PlanWalk.Traps traps) { // DEBUG
		Set<Long> done = new HashSet<>();
		for (BlockPos t : traps.stuck()) {
			if (t.getX() < 0 || done.size() > 9 || !done.add((long) (t.getX() >> 3) << 32 | (t.getZ() >> 3) & 0xffff)) {
				continue;
			}
			StringBuilder b = new StringBuilder("\n");
			for (int z = t.getZ() - 5; z <= t.getZ() + 5; z++) {
				b.append(String.format("%4d ", z));
				for (int x = t.getX() - 7; x <= t.getX() + 7; x++) {
					String c = "  . ";
					for (int y = t.getY() + 6; y >= t.getY() - 9; y--) {
						BlockPos p = new BlockPos(x, y, z);
						int k = Math.abs(x) > 96 || Math.abs(z) > 84 ? -1 : walk.index(p);
						if (k >= 0 && walk.stands(k)) {
							c = String.format("%3d%s", y, traps.stuck().contains(p) ? "!" : " ");
							break;
						}
					}
					b.append(c);
				}
				b.append("\n");
			}
			Arcanum.LOGGER.info("[debug] {} {}", t.toShortString(), b);
		}
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.SKY_ISLES.repair.differences(chunk, Integer.MAX_VALUE).size();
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

	private static void measure() {
		tickTotal = tickMax = 0;
		ticks = 0;
	}

	private static void report(GameTestHelper helper, String what) {
		Arcanum.LOGGER.info("[iles] {} : {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs", what, tickTotal / ticks / 10_000 / 100.0, tickMax / 10_000 / 100.0, ticks);
		helper.assertTrue(tickMax < 50_000_000L, what + " : un tick trop long : " + tickMax / 1_000_000 + " ms");
		helper.assertTrue(tickTotal / ticks < 25_000_000L, what + " : trop lent : " + tickTotal / ticks / 1_000_000 + " ms par tick");
		ticks = -1;
	}

	/** La réparation est finie et la carte est comme prévu ; le temps de cette comparaison n'est pas compté. */
	private static void whole(GameTestHelper helper, ServerLevel level) {
		java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
		long check = System.nanoTime();
		boolean whole = ArenaMaps.SKY_ISLES.repair.idle() && damage(level) == 0;
		tickStart += System.nanoTime() - check;
		helper.assertTrue(whole, "Réparation en cours");
	}

	/** Une vraie partie par équipes à huit : départ, trous, réparation ; toutes les îles tombent sans reste, puis reviennent ; fin. */
	@GameTest(maxTicks = 9000, environment = "arcanum:sky_isles")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.SKY_ISLES.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "sky_isles", 1, 0, false)), "La partie doit se préparer");
		ArenaFalls falls = ArenaMaps.SKY_ISLES.falls;
		int[] hole = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				helper.assertTrue(level.getBlockState(SkyIslesPlan.TAIL.below()).isAir(), "Pas de Léviathan au-dessus d'une partie");
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition : " + p.position()));
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { -50, 14, -65, 7 }, { 50, 8, 65, 7 }, { 87, 4, 0, 6 } }) {
					for (BlockPos p : BlockPos.betweenClosed(new BlockPos(c[0] - c[3], 64 + c[1] - c[3], c[2] - c[3]), new BlockPos(c[0] + c[3], 64 + c[1] + c[3], c[2] + c[3]))) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
					}
				}
				hole[0] = damage(level);
				helper.assertTrue(hole[0] > 2000, "Des dégâts à réparer : " + hole[0]);
			})
			.thenExecuteAfter(1, SkyIslesGameTests::measure)
			.thenIdle(200)
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecuteAfter(40, () -> {
				helper.assertTrue(damage(level) == 0, "Rien ne bouge après la réparation : " + damage(level));
				report(helper, "réparation de " + hole[0] + " blocs");
				for (ServerPlayer p : all) { // à l'abri dans la loge pendant la chute
					BlockPos l = plan().lodge();
					p.teleportTo(level, l.getX() + 0.5, l.getY(), l.getZ() + 0.5, Set.of(), 0, 0, true);
				}
			})
			.thenExecuteAfter(1, () -> {
				measure();
				for (int i = 0; i < SkyIslesPlan.ISLES.size(); i++) {
					falls.drop(level, i);
				}
				falls.raise(level, BACK, false);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				long check = System.nanoTime();
				for (Isle isle : SkyIslesPlan.ISLES) { // plus un bloc en l'air
					int r = 30;
					for (BlockPos p : BlockPos.betweenClosed(isle.at().offset(-r, -34, -r), isle.at().offset(r, 0, r))) {
						helper.assertTrue(p.getY() > SkyIslesPlan.BACK_Y - 13 || Math.abs(p.getZ()) > 78 || level.getBlockState(p).isAir(), "Resté en l'air : " + p.toShortString());
					}
				}
				tickStart += System.nanoTime() - check;
				helper.assertFalse(level.getBlockState(SkyIslesPlan.TAIL.below()).isAir(), "Le dos est là");
				report(helper, "chute des sept îles et arrivée du dos");
				measure();
				falls.restore(level, 1);
			})
			.thenExecuteAfter(2, () -> {})
			.thenWaitUntil(() -> whole(helper, level))
			.thenExecute(() -> {
				helper.assertTrue(level.getBlockState(SkyIslesPlan.TAIL.below()).isAir() && !level.getBlockState(plan().stage().below()).isAir(), "Tout est revenu, sans le dos");
				report(helper, "retour des îles");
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
