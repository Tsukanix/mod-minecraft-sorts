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

/** La Citadelle assiégée : plan sûr et toujours le même, tout relié à pied, partie entière, réparation. */
public final class CitadelGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui flotte ni bloc qui bouge tout seul. */
	@GameTest
	public void plan(GameTestHelper helper) {
		CitadelPlan first = new CitadelPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		CitadelPlan second = new CitadelPlan();
		helper.assertTrue(chunks.equals(second.chunks()), "Mêmes tronçons");
		for (ChunkPos p : chunks) {
			helper.assertTrue(Arrays.equals(first.chunk(p.x(), p.z()), second.chunk(p.x(), p.z())), "Tronçon différent : " + p);
			for (byte b : first.chunk(p.x(), p.z())) {
				var s = first.state(b);
				helper.assertFalse(s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || !s.getFluidState().isEmpty() || s.hasBlockEntity()
					|| s.isRandomlyTicking(), "Bloc qui change tout seul : " + s);
			}
		}
		Arcanum.LOGGER.info("[citadelle] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating());
		helper.assertTrue(second.drawMillis() < 2000, "Plan trop lent : " + second.drawMillis() + " ms");
		helper.succeed();
	}

	/** Loge, points d'apparition, milieu et bases : au sol, dégagés, dans la zone, et tous reliés à pied dans les deux sens. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = ArenaMaps.CITADEL.plan;
		BlockPos center = plan.center();
		List<BlockPos> spots = new ArrayList<>(plan.spawns());
		helper.assertTrue(spots.size() >= 16, "Au moins 16 points d'apparition : " + spots.size());
		helper.assertTrue(spots.stream().filter(p -> p.getX() < 0).count() == spots.size() / 2, "Autant de points de chaque côté");
		spots.addAll(List.of(center, plan.base(1), plan.base(2)));
		for (BlockPos p : spots) {
			helper.assertTrue(plan.outside(p.getX() + 0.5, p.getZ() + 0.5) < -4, "Trop près du bord : " + p);
		}
		for (int i = 0; i < 16; i++) { // places de seize joueurs dans la loge
			spots.add(plan.lodge().offset((i % 7 - 3) * 2, 0, i / 7 * 2));
		}
		for (BlockPos p : spots) {
			helper.assertTrue(plan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender(), "Pas de sol plein sous " + p.toShortString());
			for (int h = 0; h < 3; h++) {
				helper.assertTrue(plan.at(p.getX(), p.getY() + h, p.getZ()).isAir(), "Encombré : " + p.toShortString());
			}
			helper.assertTrue(plan.at(p.getX(), plan.minY(), p.getZ()).is(Blocks.BEDROCK), "Pas de socle sous " + p.toShortString());
		}
		flat(helper, plan, ((CitadelPlan) plan).stage(), CitadelPlan.STAGE); // le boss du raid, et la colline
		flat(helper, plan, plan.base(1), 4);
		flat(helper, plan, plan.base(2), 4);

		PlanWalk walk = new PlanWalk(plan, 118, 112);
		int[] to = walk.far(List.of(center), true);
		int[] from = walk.far(List.of(center), false);
		for (BlockPos p : spots.subList(0, plan.spawns().size() + 3)) {
			helper.assertTrue(to[walk.index(p)] >= 0, "Ne rejoint pas le milieu : " + p.toShortString());
			helper.assertTrue(from[walk.index(p)] >= 0, "Le milieu ne le rejoint pas : " + p.toShortString());
		}
		int west = to[walk.index(plan.base(1))];
		int east = to[walk.index(plan.base(2))];
		Arcanum.LOGGER.info("[citadelle] à pied jusqu'au milieu : {} pas depuis l'ouest, {} depuis l'est", west, east);
		helper.assertTrue(Math.abs(west - east) <= 0.25 * Math.max(west, east), "Les deux camps ont le même chemin : " + west + " et " + east);
		// hauts lieux et passages, à pied depuis le milieu
		int[][] places = { { -34, CitadelPlan.WALK, 0 }, { -34, CitadelPlan.WALK, -24 }, { -34, CitadelPlan.WALK, 64 }, { -34, CitadelPlan.WALK + 7, 47 }, { -34, 22, 8 },
			{ CitadelPlan.KEEP_X, CitadelPlan.HALL, 6 }, { CitadelPlan.KEEP_X, CitadelPlan.ROOF, 6 }, { 60, 0, 0 }, { 20, CitadelPlan.MOAT, 58 }, { -30, CitadelPlan.MOAT, -58 },
			{ -41, CitadelPlan.WALK, -30 } };
		for (int[] p : places) {
			BlockPos at = new BlockPos(p[0], CitadelPlan.FLOOR + p[1], p[2]);
			helper.assertTrue(from[walk.index(at)] >= 0 && to[walk.index(at)] >= 0, "Lieu coupé du reste : " + at.toShortString());
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[citadelle] {} cases praticables, {} d'où l'on ne rejoint pas le milieu à pied : {}", traps.walkable(), traps.stuck().size(), traps.places());
		helper.assertTrue(traps.stuck().size() < traps.walkable() * 0.005, "Trop d'endroits où rester coincé : " + traps.stuck().size() + " : " + traps.places());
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

	private static int damage(ServerLevel level) {
		return ArenaMaps.CITADEL.plan.chunks().stream().mapToInt(p -> {
			var chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			return chunk == null ? 0 : ArenaMaps.CITADEL.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	/** Une vraie partie par équipes : construction, dégâts réparés tout seuls, deux éliminations, fin, joueurs rendus. */
	@GameTest(maxTicks = 8000, environment = "arcanum:citadel")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.CITADEL.level(server);
		helper.assertTrue(level != null, "La dimension existe");
		List<ServerPlayer> all = IntStream.range(0, 2).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		ServerPlayer a = all.get(0);
		ServerPlayer b = all.get(1);
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "citadel", 2, 0, false)), "La partie doit se préparer");
		int[] broken = new int[1];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && ArenaMaps.CITADEL.plan.inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(ArenaMaps.CITADEL.plan.outside(p.getX(), p.getZ()) < 0, "Dans la zone de jeu"));
				// un gros trou dans le rempart, un autre dans le donjon
				for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-40, 60, -20), new BlockPos(-28, 82, -8))) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
				for (BlockPos p : BlockPos.betweenClosed(new BlockPos(50, 72, -4), new BlockPos(58, 84, 4))) {
					level.setBlock(p, Blocks.SAND.defaultBlockState(), 3);
				}
				broken[0] = damage(level);
				helper.assertTrue(broken[0] > 2000, "Des dégâts à réparer : " + broken[0]);
				kill(b, a);
			})
			.thenWaitUntil(() -> {
				java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
				helper.assertTrue(ArenaMaps.CITADEL.repair.idle() && damage(level) == 0, "Réparation en cours : " + damage(level));
			})
			.thenExecuteAfter(100, () -> {
				helper.assertTrue(damage(level) == 0, "La carte reste intacte");
				helper.assertTrue(level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class), e -> true).isEmpty(),
					"Aucun objet au sol");
				Arcanum.LOGGER.info("[citadelle] {} blocs abîmés, tous réparés", broken[0]);
				kill(b, a);
			})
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
