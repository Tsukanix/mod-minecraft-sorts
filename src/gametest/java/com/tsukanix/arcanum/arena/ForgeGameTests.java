package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** La Forge du volcan : plan sûr, lieux du raid, tout relié à pied même lave haute, lave qui monte et redescend, partie entière. */
public final class ForgeGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;
	private static final int TOP = ForgePlan.LAVA.getLast();

	private static ArenaPlan plan() {
		return ArenaMaps.FORGE.plan;
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui flotte, bouge ou brûle tout seul. */
	@GameTest
	public void plan(GameTestHelper helper) {
		ForgePlan first = new ForgePlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		ForgePlan second = new ForgePlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		java.util.Set<BlockState> used = new java.util.HashSet<>();
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				used.add(first.state(b));
			}
		}
		for (BlockState s : used) {
			boolean fluid = s.is(Blocks.LAVA) || s.is(Blocks.WATER);
			helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || s.hasBlockEntity() || s.ignitedByLava()
				|| !fluid && (!s.getFluidState().isEmpty() || s.isRandomlyTicking()), "Bloc qui change tout seul ou qui brûle : " + s);
		}
		Arcanum.LOGGER.info("[forge] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating());
		BlockPos lava = null;
		for (BlockPos p : BlockPos.betweenClosed(-70, first.center().getY() - 20, -60, 70, first.center().getY() + 4, 60)) {
			if (first.at(p.getX(), p.getY(), p.getZ()).is(Blocks.LAVA)) {
				lava = p.immutable();
				break;
			}
		}
		helper.assertTrue(lava != null && !first.free(new net.minecraft.world.phys.AABB(lava)), "La lave n'est pas une place libre : " + lava);
		helper.assertTrue(millis < 4000, "Plan trop long à calculer : " + millis + " ms");
		helper.succeed();
	}

	/** Points d'apparition, bases, loge, scène, bassins, soufflets et rail : au sol, dégagés, au-dessus de la lave la plus haute. */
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
		spots.addAll(ForgePlan.BELLOWS);
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
			helper.assertTrue(p.getY() - 1 > TOP, "Sous la lave haute : " + p);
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
		// la scène : pleine, plate, vide au-dessus ; seuls les bassins sont en eau, au ras du sol
		BlockPos s = plan.stage();
		helper.assertTrue(s.getY() - 1 > TOP, "La scène est au-dessus de la lave");
		for (int x = -ForgePlan.STAGE; x <= ForgePlan.STAGE; x++) {
			for (int z = -ForgePlan.STAGE; z <= ForgePlan.STAGE; z++) {
				if (Math.hypot(x, z) > ForgePlan.STAGE) {
					continue;
				}
				BlockPos p = s.offset(x, 0, z);
				boolean pool = ForgePlan.BASINS.stream().anyMatch(b -> Math.abs(b.getX() - p.getX()) <= ForgePlan.BASIN_RADIUS && Math.abs(b.getZ() - p.getZ()) <= ForgePlan.BASIN_RADIUS);
				BlockState floor = plan.at(p.getX(), p.getY() - 1, p.getZ());
				helper.assertTrue(pool ? floor.is(Blocks.WATER) && plan.at(p.getX(), p.getY() - 2, p.getZ()).isSolidRender() : floor.isSolidRender(), "Sol de la scène : " + p.toShortString());
				for (int h = 0; h < ForgePlan.STAGE_HEIGHT; h++) {
					helper.assertTrue(plan.at(p.getX(), p.getY() + h, p.getZ()).isAir(), "La scène est encombrée : " + p.above(h).toShortString());
				}
			}
		}
		for (BlockPos b : ForgePlan.BASINS) { // cuve étanche : des bords pleins au niveau de l'eau
			double d = Math.sqrt(b.distSqr(s.below()));
			helper.assertTrue(d >= 14 && d <= 18, "Bassin entre 14 et 18 blocs : " + d);
			int r = ForgePlan.BASIN_RADIUS + 1;
			for (int i = -r; i <= r; i++) {
				for (int[] e : new int[][] { { i, r }, { i, -r }, { r, i }, { -r, i } }) {
					helper.assertTrue(plan.at(b.getX() + e[0], b.getY(), b.getZ() + e[1]).isSolidRender(), "Bord de bassin troué vers " + b.toShortString());
				}
			}
		}
		flat(helper, plan, plan.base(1), 4);
		flat(helper, plan, plan.base(2), 4);
		rail(helper, plan);
		helper.succeed();
	}

	private static void flat(GameTestHelper helper, ArenaPlan plan, BlockPos at, int radius) {
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-radius, 0, -radius), at.offset(radius, 0, radius))) {
			if (Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) <= radius) {
				helper.assertTrue(plan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender() && plan.at(p.getX(), p.getY(), p.getZ()).isAir()
					&& plan.at(p.getX(), p.getY() + 1, p.getZ()).isAir(), "Ni plat ni libre : " + p.toShortString());
			}
		}
	}

	/** Le rail : points rapprochés, pente douce, 3 blocs de large et 4 de haut sans mur, jusqu'au bord de la scène. */
	private static void rail(GameTestHelper helper, ArenaPlan plan) {
		double length = 0;
		for (int i = 1; i < ForgePlan.RAIL.size(); i++) {
			BlockPos a = ForgePlan.RAIL.get(i - 1);
			BlockPos b = ForgePlan.RAIL.get(i);
			int dx = b.getX() - a.getX();
			int dz = b.getZ() - a.getZ();
			int n = Math.max(Math.abs(dx), Math.abs(dz));
			helper.assertTrue(n > 0 && Math.hypot(dx, dz) <= 7.01 && (dx == 0 || dz == 0) && Math.abs(b.getY() - a.getY()) <= n, "Points du rail : " + a + " puis " + b);
			length += Math.sqrt(a.distSqr(b));
			int before = a.getY();
			for (int k = 0; k <= n; k++) {
				int x = a.getX() + dx * k / n;
				int z = a.getZ() + dz * k / n;
				double y = a.getY() + (b.getY() - a.getY()) * k / (double) n;
				for (int w = -1; w <= 1; w++) {
					int wx = dz != 0 ? x + w : x;
					int wz = dx != 0 ? z + w : z;
					int feet = ground(plan, wx, (int) Math.floor(y) + 1, wz);
					helper.assertTrue(Math.abs(feet - y) <= 1 && feet - 1 > TOP, "Sol du rail en " + wx + ", " + wz + " : " + feet + " au lieu de " + y);
					if (w == 0) {
						helper.assertTrue(Math.abs(feet - before) <= 1, "Marche trop haute sur le rail en " + wx + ", " + wz);
						before = feet;
					}
					for (int h = 0; h < 4; h++) {
						BlockState state = plan.at(wx, feet + h, wz);
						helper.assertTrue(state.isAir() || state.is(Blocks.RAIL), "Rail encombré en " + wx + ", " + (feet + h) + ", " + wz + " : " + state);
					}
				}
			}
		}
		BlockPos end = ForgePlan.RAIL.getLast();
		double d = Math.hypot(end.getX(), end.getZ());
		helper.assertTrue(length >= 60 && length <= 90 && d >= ForgePlan.STAGE && d <= ForgePlan.STAGE + 2, "Rail de " + length + " blocs, fini à " + d + " du centre");
		Arcanum.LOGGER.info("[forge] rail de {} blocs", Math.round(length));
	}

	/** Y des pieds sur le premier sol plein sous {@code from}. */
	private static int ground(ArenaPlan plan, int x, int from, int z) {
		int y = from;
		while (y > plan.minY() && !plan.at(x, y - 1, z).isSolidRender()) {
			y--;
		}
		return y;
	}

	/** À chaque hauteur de lave, les deux camps rejoignent le milieu, les soufflets et le rail à pied, par un chemin de même longueur. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = plan();
		BlockPos center = plan.center();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		spots.addAll(List.of(plan.base(1), plan.base(2)));
		spots.addAll(ForgePlan.BELLOWS);
		spots.add(ForgePlan.RAIL.getFirst());
		ArenaTide tide = ArenaMaps.FORGE.tide;
		for (int surface : ForgePlan.LAVA) {
			PlanWalk walk = new PlanWalk(plan, 118, 112, p -> tide.floodedFrom(p) <= surface && surface > ForgePlan.LAVA.getFirst());
			int[] to = walk.far(List.of(center), true);
			int[] from = walk.far(List.of(center), false);
			for (BlockPos p : spots) {
				helper.assertTrue(to[walk.index(p)] >= 0 && from[walk.index(p)] >= 0, "Coupé du milieu, lave à " + surface + " : " + p.toShortString());
				helper.assertTrue(tide.floodedFrom(p) > TOP && tide.floodedFrom(p.above()) > TOP, "Noyé : " + p.toShortString());
			}
			int west = to[walk.index(plan.base(1))];
			int east = to[walk.index(plan.base(2))];
			helper.assertTrue(Math.abs(west - east) <= 4, "Les deux camps ont le même chemin : " + west + " et " + east);
			PlanWalk.Traps traps = walk.traps();
			Arcanum.LOGGER.info("[forge] lave à {} : {} pas depuis l'ouest, {} depuis l'est ; {} cases praticables, {} coincées : {}", surface, west, east, traps.walkable(),
				traps.stuck().size(), traps.places());
			helper.assertTrue(traps.stuck().size() < traps.walkable() * 0.015, "Trop d'endroits où rester coincé, lave à " + surface + " : " + traps.stuck().size() + " : " + traps.places());
		}
		helper.succeed();
	}

	private static int damage(ServerLevel level) {
		return plan().chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.FORGE.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	private static int lava(ServerLevel level) {
		int n = 0;
		for (ChunkPos c : plan().chunks()) {
			var chunk = level.getChunkSource().getChunkNow(c.x(), c.z());
			for (int i = 0; i < 256 * (TOP - plan().minY() + 1); i++) {
				BlockPos p = new BlockPos((c.x() << 4) + (i & 15), plan().minY() + (i >> 8), (c.z() << 4) + (i >> 4 & 15));
				n += chunk.getBlockState(p).is(Blocks.LAVA) ? 1 : 0;
			}
		}
		return n;
	}

	/** La lave sans partie, comme un raid l'appelle : annonce, montée, scène et camps au sec, trou dans une digue, descente, carte intacte. */
	@GameTest(maxTicks = 6000, environment = "arcanum:forge_tide")
	public void tide(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ArenaMap map = ArenaMaps.FORGE;
		ServerLevel level = map.level(server);
		helper.assertTrue(level != null, "La dimension existe");
		helper.assertFalse(ArenaTide.raise(helper.getLevel(), 1, 20), "Pas de lave ailleurs");
		boolean[] ready = new boolean[1];
		map.prepare(level, l -> ready[0] = true);
		int[] low = new int[1];
		long[] slow = new long[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> ready[0]))
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				low[0] = lava(level);
				helper.assertTrue(low[0] > 2000, "Un lac de lave : " + low[0]);
				helper.assertTrue(ArenaTide.raise(level, 3, 100), "La lave obéit");
			})
			.thenExecuteAfter(ArenaTide.WARN_TICKS - 5, () -> helper.assertTrue(map.tide.phase() == ArenaTide.Phase.WARNING && lava(level) == low[0], "D'abord l'annonce"))
			.thenWaitUntil(() -> helper.assertTrue(map.tide.phase() == ArenaTide.Phase.HIGH, "La lave monte"))
			.thenExecuteAfter(60, () -> {
				int high = lava(level);
				Arcanum.LOGGER.info("[forge] {} cases de lave au repos, {} en haut", low[0], high);
				helper.assertTrue(map.tide.surface() == TOP && high > low[0] * 2, "Lave haute : " + high);
				helper.assertTrue(damage(level) == 0, "La réparation accepte la lave haute : " + damage(level));
				List<BlockPos> dry = new ArrayList<>(plan().spawns());
				dry.addAll(ForgePlan.BELLOWS);
				dry.addAll(ForgePlan.RAIL);
				dry.addAll(List.of(plan().base(1), plan().base(2)));
				BlockPos.betweenClosed(plan().stage().offset(-ForgePlan.STAGE, -1, -ForgePlan.STAGE), plan().stage().offset(ForgePlan.STAGE, 0, ForgePlan.STAGE)).forEach(p -> dry.add(p.immutable()));
				for (BlockPos p : dry) {
					helper.assertFalse(level.getBlockState(p).is(Blocks.LAVA) || level.getBlockState(p.below()).is(Blocks.LAVA) && p.getY() >= ForgePlan.FLOOR, "Lave ici : " + p.toShortString());
				}
				// un mur percé, avec mises à jour : rien ne doit couler
				for (BlockPos p : BlockPos.betweenClosed(new BlockPos(20, TOP - 1, -2), new BlockPos(30, TOP + 1, 2))) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
				slow[0] = lava(level);
			})
			.thenExecuteAfter(35, () -> helper.assertTrue(lava(level) <= slow[0], "La lave a coulé : " + slow[0] + " puis " + lava(level)))
			.thenWaitUntil(() -> helper.assertTrue(map.tide.calm(), "La lave redescend"))
			.thenWaitUntil(() -> {
				java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
				helper.assertTrue(map.repair.idle() && damage(level) == 0, "Réparation en cours : " + damage(level));
			})
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(lava(level) == low[0] && damage(level) == 0, "Terrain identique : " + lava(level) + " cases de lave au lieu de " + low[0]);
				// arrêt en pleine montée : l'appel suivant et le retour au calme marchent aussi
				ArenaTide.raise(level, 1, 40);
			})
			.thenExecuteAfter(ArenaTide.WARN_TICKS + 30, () -> {
				helper.assertTrue(map.tide.surface() > ForgePlan.LAVA.getFirst(), "Deuxième montée");
				ArenaTide.lower(level);
			})
			.thenWaitUntil(() -> helper.assertTrue(map.tide.calm(), "Redescend sur ordre"))
			.thenExecute(() -> {
				helper.assertTrue(lava(level) == low[0] && damage(level) == 0, "Encore identique");
				map.release(server);
			})
			.thenSucceed();
	}

	/** Une vraie partie par équipes : la lave monte toute seule, puis deux éliminations et la fin. */
	@GameTest(maxTicks = 8000, environment = "arcanum:forge")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.FORGE.level(server);
		List<ServerPlayer> all = IntStream.range(0, 2).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "forge", 2, 0, false)), "La partie doit se préparer");
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition"));
				for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-8, 58, -8), new BlockPos(8, 66, 8))) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
				helper.assertTrue(damage(level) > 1000, "Des dégâts à réparer");
				kill(b, a);
			})
			.thenWaitUntil(() -> helper.assertTrue(ArenaMaps.FORGE.tide.phase() == ArenaTide.Phase.HIGH, "La lave monte pendant la partie"))
			.thenWaitUntil(() -> {
				java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
				helper.assertTrue(ArenaMaps.FORGE.tide.calm() && ArenaMaps.FORGE.repair.idle() && damage(level) == 0, "Réparation en cours : " + damage(level));
			})
			.thenExecute(() -> kill(b, a))
			.thenExecuteAfter(ArenaRules.VICTORY_TICKS + 10, () -> {
				helper.assertFalse(Colosseum.active(), "Deux éliminations : la partie est finie");
				all.forEach(p -> helper.assertTrue(p.level() != level, "Chacun est rentré"));
				all.forEach(server.getPlayerList()::remove);
			})
			.thenSucceed();
	}

	private static void kill(ServerPlayer victim, ServerPlayer killer) {
		ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(victim, victim.level().damageSources().indirectMagic(killer, killer), 1000F);
	}
}
