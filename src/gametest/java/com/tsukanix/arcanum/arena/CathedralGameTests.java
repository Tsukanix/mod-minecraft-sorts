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
import net.minecraft.world.phys.Vec3;

/** La Cathédrale engloutie : plan sûr, lieux du raid, étages reliés à pied, camps cachés, marée complète, partie entière à huit. */
public final class CathedralGameTests {
	private static final int FIGHT = ArenaRules.PREP_TICKS + ArenaRules.SHIELD_TICKS + 5;

	private static ArenaPlan plan() {
		return ArenaMaps.CATHEDRAL.plan;
	}

	private static List<BlockPos> raidSpots() {
		List<BlockPos> out = new ArrayList<>(CathedralPlan.VALVES);
		out.addAll(CathedralPlan.BELLS);
		out.addAll(CathedralPlan.AIR_SPOTS);
		return out;
	}

	/** Deux calculs séparés donnent la même carte, assez vite, sans bloc qui pousse ou tombe ; elle est offerte en PVP. */
	@GameTest
	public void plan(GameTestHelper helper) {
		CathedralPlan first = new CathedralPlan();
		long start = System.nanoTime();
		List<ChunkPos> chunks = first.chunks();
		long millis = (System.nanoTime() - start) / 1_000_000;
		CathedralPlan second = new CathedralPlan();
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
		Arcanum.LOGGER.info("[cathedrale] {} tronçons en {} ms (dessin {} ms puis {} ms), {} blocs flottants retirés, {} blocs différents", chunks.size(), millis, first.drawMillis(),
			second.drawMillis(), first.floating(), used.size());
		helper.assertTrue(millis < 6000, "Plan trop long à calculer : " + millis + " ms");
		helper.assertFalse(first.draft(), "La carte est finie");
		helper.succeed();
	}

	/** La mer est passée dans les nefs : corail blanchi et éponges mouillées, autant à l'est qu'à l'ouest, sans toucher au sol du cœur. */
	@GameTest
	public void seabed(GameTestHelper helper) {
		ArenaPlan plan = plan();
		int[] coral = new int[2];
		int[] sponge = new int[2];
		int fans = 0;
		int cryptSponge = 0;
		for (int x = -83; x <= 83; x++) {
			for (int z = -65; z <= 65; z++) {
				for (int h = -13; h <= 60; h++) {
					BlockState s = plan.at(x, CathedralPlan.FLOOR + h, z);
					BlockPos p = new BlockPos(x, CathedralPlan.FLOOR + h, z);
					helper.assertFalse(s.is(Blocks.SPONGE), "Une éponge sèche boirait la marée : " + p.toShortString());
					boolean bleached = s.is(Blocks.DEAD_TUBE_CORAL_BLOCK) || s.is(Blocks.DEAD_BRAIN_CORAL_BLOCK);
					boolean soft = s.is(Blocks.DEAD_TUBE_CORAL_FAN) || s.is(Blocks.DEAD_BRAIN_CORAL_FAN);
					boolean wet = s.is(Blocks.WET_SPONGE);
					if (!bleached && !soft && !wet) {
						continue;
					}
					helper.assertTrue(h <= 10, "Au-dessus de la marque des eaux : " + p.toShortString());
					helper.assertFalse(h == -1 && Math.max(Math.abs(x), Math.abs(z)) <= CathedralPlan.STAGE, "Le sol du cœur reste net : " + p.toShortString());
					helper.assertFalse(soft && !s.getFluidState().isEmpty(), "Un corail blanchi au sec ne porte pas d'eau : " + p.toShortString());
					int half = x < 0 ? 0 : 1;
					coral[half] += bleached ? 1 : 0;
					sponge[half] += wet && h >= -1 ? 1 : 0;
					fans += soft ? 1 : 0;
					cryptSponge += wet && h < -1 ? 1 : 0;
				}
			}
		}
		Arcanum.LOGGER.info("[cathedrale] fond de mer : corail blanchi {}, éponges {} (ouest, est), {} éventails, {} éponges dans les cryptes", Arrays.toString(coral), Arrays.toString(sponge), fans,
			cryptSponge);
		for (int half = 0; half < 2; half++) {
			helper.assertTrue(coral[half] > 200 && sponge[half] > 100, "Trop peu de corail ou d'éponges : " + Arrays.toString(coral) + " et " + Arrays.toString(sponge));
		}
		helper.assertTrue(Math.abs(coral[0] - coral[1]) < coral[0] / 4 && Math.abs(sponge[0] - sponge[1]) < sponge[0] / 4, "Pareil des deux côtés : " + Arrays.toString(coral) + " et "
			+ Arrays.toString(sponge));
		helper.assertTrue(fans > 50 && cryptSponge > 50, "Des éventails et des éponges noyées : " + fans + " et " + cryptSponge);
		helper.succeed();
	}

	/** Points d'apparition, bases, loge, cœur, vannes, cloches et vitraux : sur un sol plein, dégagés, loin du bord. */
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
		int r = CathedralPlan.STAGE;
		for (BlockPos p : BlockPos.betweenClosed(plan.stage().offset(-r, 0, -r), plan.stage().offset(r, 0, r))) {
			boolean pillar = CathedralPlan.PILLARS.stream().anyMatch(q -> Math.abs(q.getX() - p.getX()) <= 1 && Math.abs(q.getZ() - p.getZ()) <= 1);
			helper.assertTrue(plan.at(p.getX(), p.getY() - 1, p.getZ()).isSolidRender(), "Sol troué : " + p.toShortString());
			for (int h = 0; h < CathedralPlan.STAGE_HEIGHT; h++) {
				BlockState s = plan.at(p.getX(), p.getY() + h, p.getZ());
				helper.assertTrue(pillar ? s.isSolidRender() : s.isAir(), (pillar ? "Pilier troué : " : "Encombré : ") + p.above(h).toShortString());
			}
		}
		flat(helper, plan, plan.base(1), 4, 3);
		flat(helper, plan, plan.base(2), 4, 3);
		for (BlockPos p : CathedralPlan.VALVES) {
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

	/** Sans aucun sort, on va partout, aller et retour, par des chemins de même longueur ; nulle part on ne reste coincé. */
	@GameTest
	public void walk(GameTestHelper helper) {
		ArenaPlan plan = plan();
		PlanWalk walk = new PlanWalk(plan, 108, 104);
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
		// cryptes, église, tribunes, terrasses
		int[] levels = { -12, 0, CathedralPlan.GALLERY, 24 };
		int[] floors = new int[4];
		for (int x = -82; x <= 82; x++) {
			for (int z = -62; z <= 62; z++) {
				for (int k = 0; k < 4; k++) {
					int i = walk.index(new BlockPos(x, CathedralPlan.FLOOR + levels[k], z));
					floors[k] += walk.stands(i) && west[i] >= 0 && back[i] >= 0 ? 1 : 0;
				}
			}
		}
		PlanWalk.Traps traps = walk.traps();
		Arcanum.LOGGER.info("[cathedrale] {} et {} pas jusqu'au milieu ; cryptes, église, tribunes, terrasses : {} cases ; {} praticables, {} coincées : {} ; coupés {}", west[walk.index(center)],
			east[walk.index(center)], Arrays.toString(floors), traps.walkable(), traps.stuck().size(), traps.places(), cut);
		helper.assertTrue(cut.isEmpty(), "Hors d'atteinte à pied : " + cut);
		for (BlockPos p : CathedralPlan.VALVES) {
			int a = west[walk.index(p)];
			int b = east[walk.index(new BlockPos(-p.getX(), p.getY(), p.getZ()))];
			helper.assertTrue(Math.abs(a - b) <= 4, "Chemins inégaux vers " + p.toShortString() + " : " + a + " et " + b);
		}
		helper.assertTrue(Math.abs(west[walk.index(center)] - east[walk.index(center)]) <= 4, "Même distance au milieu");
		helper.assertTrue(floors[0] > 1500 && floors[2] > 3000 && floors[3] > 3000, "Des étages trop petits : " + Arrays.toString(floors));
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
			return chunk == null ? 0 : ArenaMaps.CATHEDRAL.repair.differences(chunk, Integer.MAX_VALUE).size();
		}).sum();
	}

	private static int water(ServerLevel level) {
		int n = 0;
		for (ChunkPos c : plan().chunks()) {
			var chunk = level.getChunkSource().getChunkNow(c.x(), c.z());
			for (int i = 0; i < 256 * (CathedralPlan.WATER.getLast() - plan().minY() + 1); i++) {
				BlockPos p = new BlockPos((c.x() << 4) + (i & 15), plan().minY() + (i >> 8), (c.z() << 4) + (i >> 4 & 15));
				n += chunk.getBlockState(p).is(Blocks.WATER) ? 1 : 0;
			}
		}
		return n;
	}

	/** Blocs qui casseraient au premier changement voisin : bougie sans appui, corail au sec, algue sans pied. */
	private static List<String> loose(ServerLevel level) {
		List<String> out = new ArrayList<>();
		for (ChunkPos c : plan().chunks()) {
			for (int i = 0; i < 256 * plan().height(); i++) {
				BlockPos p = new BlockPos((c.x() << 4) + (i & 15), plan().minY() + (i >> 8), (c.z() << 4) + (i >> 4 & 15));
				BlockState s = plan().at(p.getX(), p.getY(), p.getZ());
				boolean dry = s.getBlock() instanceof net.minecraft.world.level.block.CoralBlock && Arrays.stream(net.minecraft.core.Direction.values())
					.noneMatch(d -> level.getFluidState(p.relative(d)).is(net.minecraft.tags.FluidTags.WATER));
				if (!s.isAir() && (dry || !s.canSurvive(level, p))) {
					out.add(s.getBlock() + " " + p.toShortString());
				}
			}
		}
		return out;
	}

	/** L'eau monte aux trois niveaux, tribunes et camps au sec, un mur percé ne coule pas, puis tout redescend : carte remise à neuf. */
	@GameTest(maxTicks = 8000, environment = "arcanum:cathedral_tide")
	public void tide(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ArenaMap map = ArenaMaps.CATHEDRAL;
		ServerLevel level = map.level(server);
		boolean[] ready = new boolean[1];
		map.prepare(level, l -> ready[0] = true);
		int[] low = new int[2];
		long[] slow = new long[3];
		var steps = helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> ready[0]))
			.thenExecuteAfter(2, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				List<String> loose = loose(level);
				helper.assertTrue(loose.isEmpty(), loose.size() + " blocs mal posés : " + loose.stream().limit(30).toList());
				low[0] = water(level);
			});
		for (int step = 1; step <= 3; step++) {
			int s = step;
			steps = steps.thenExecute(() -> helper.assertTrue(ArenaTide.raise(level, s, 20 * 60), "L'eau obéit"))
				.thenExecuteAfter(1, () -> { // sans compter les relevés du test
					tickTotal = tickMax = 0;
					ticks = 0;
				})
				.thenWaitUntil(() -> helper.assertTrue(map.tide.phase() == ArenaTide.Phase.HIGH, "L'eau monte à " + s))
				.thenExecuteAfter(60, () -> {
					double mean = tickTotal / ticks / 10_000 / 100.0;
					slow[2] = Math.max(slow[2], tickMax);
					ticks = -1;
					int top = CathedralPlan.WATER.get(s);
					int now = water(level);
					Arcanum.LOGGER.info("[cathedrale] étape {} : {} cases d'eau, {} au repos ; {} ms par tick en moyenne, {} au pire", s, now, low[0], mean,
						slow[2] / 10_000 / 100.0);
					helper.assertTrue(map.tide.surface() == top && damage(level) == 0, "La réparation accepte l'eau haute : " + damage(level));
					for (BlockPos p : CathedralPlan.BELLS) {
						helper.assertTrue(level.getBlockState(new BlockPos(p.getX(), top, p.getZ())).is(Blocks.WATER) && level.getBlockState(new BlockPos(p.getX(), top + 1, p.getZ())).isAir(),
							"Le cœur noyé jusqu'à " + top + " : " + p.toShortString());
					}
				});
		}
		steps.thenExecute(() -> {
			List<BlockPos> dry = new ArrayList<>(plan().spawns());
			dry.addAll(CathedralPlan.VALVES);
			dry.addAll(List.of(plan().base(1), plan().base(2)));
			for (BlockPos p : dry) {
				helper.assertTrue(level.getBlockState(p).isAir(), "Au sec : " + p.toShortString());
			}
			// un mur du lac percé, avec mises à jour : rien ne doit couler
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(40, 70, 60), new BlockPos(46, 78, 68))) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			}
			slow[0] = water(level);
		})
			.thenExecuteAfter(35, () -> helper.assertTrue(water(level) <= slow[0], "L'eau a coulé : " + slow[0] + " puis " + water(level)))
			.thenExecute(() -> ArenaTide.lower(level))
			.thenWaitUntil(() -> helper.assertTrue(map.tide.calm(), "L'eau redescend"))
			.thenWaitUntil(() -> {
				java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
				helper.assertTrue(map.repair.idle() && damage(level) == 0, "Réparation en cours : " + damage(level));
			})
			.thenExecuteAfter(20, () -> {
				helper.assertTrue(water(level) == low[0] && damage(level) == 0, "Carte remise à neuf : " + water(level) + " cases d'eau au lieu de " + low[0]);
				helper.assertTrue(slow[2] < 50_000_000L, "Trop lent pendant la montée : " + slow[2] / 1_000_000 + " ms");
				map.release(server);
			})
			.thenSucceed();
	}

	/** Eau au plus haut : dans une colonne de bulles, au sol, on reprend tout son souffle ; à quatre blocs, non. Et l'air n'est jamais loin à la nage. */
	@GameTest(maxTicks = 8000, environment = "arcanum:cathedral_air")
	public void air(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ArenaMap map = ArenaMaps.CATHEDRAL;
		ServerLevel level = map.level(server);
		boolean[] ready = new boolean[1];
		map.prepare(level, l -> ready[0] = true);
		List<ServerPlayer> all = new ArrayList<>();
		List<BlockPos> spots = plan().airSpots();
		helper.assertTrue(spots.size() >= 4, "Des colonnes de bulles sur la carte : " + spots.size());
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> ready[0]))
			.thenExecute(() -> ArenaTide.raise(level, 3, 20 * 60))
			.thenWaitUntil(() -> helper.assertTrue(map.tide.phase() == ArenaTide.Phase.HIGH && map.tide.surface() == CathedralPlan.WATER.getLast(), "L'eau monte"))
			.thenExecuteAfter(20, () -> {
				swim(helper, level);
				for (int i = 0; i <= spots.size(); i++) { // un par colonne, et un dernier à côté de la première
					ServerPlayer p = ArenaGameTests.player(helper);
					p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					p.getAbilities().invulnerable = false;
					p.setAirSupply(40);
					all.add(p);
				}
			})
			.thenExecuteFor(20, () -> {
				for (int i = 0; i < all.size(); i++) {
					Vec3 at = Vec3.atBottomCenterOf(spots.get(i % spots.size())).add(i < spots.size() ? 0 : 4, 0, 0);
					ServerPlayer p = all.get(i);
					p.teleportTo(level, at.x, at.y, at.z, Set.of(), 0, 0, true);
					p.hasChangedDimension();
					p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
					p.doTick(); // personne ne fait vivre un joueur d'essai : c'est ici que son souffle baisse
				}
			})
			.thenExecute(() -> {
				for (int i = 0; i < all.size(); i++) {
					ServerPlayer p = all.get(i);
					helper.assertTrue(p.level() == level && p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER), "La tête sous l'eau : " + p.position() + ", " + p.level().dimension().identifier());
					if (i < spots.size()) {
						helper.assertTrue(p.getAirSupply() >= p.getMaxAirSupply() - 2, "Souffle rendu dans la colonne " + spots.get(i).toShortString() + " : " + p.getAirSupply());
					} else {
						helper.assertTrue(p.getAirSupply() < 40, "À côté, on continue de manquer d'air : " + p.getAirSupply());
					}
				}
				all.forEach(server.getPlayerList()::remove);
				ArenaTide.lower(level);
			})
			.thenWaitUntil(() -> helper.assertTrue(map.tide.calm() && map.repair.idle(), "L'eau redescend"))
			.thenExecute(() -> map.release(server))
			.thenSucceed();
	}

	/** Partout dans l'eau haute, combien de cases à nager jusqu'à l'air le plus proche : la surface, une colonne de bulles, une crypte à bulles. */
	private static void swim(GameTestHelper helper, ServerLevel level) {
		int hx = 84;
		int hz = 66;
		int y0 = plan().minY();
		int ny = CathedralPlan.WATER.getLast() + 2 - y0;
		int nx = hx * 2 + 1;
		int nz = hz * 2 + 1;
		int[] far = new int[nx * ny * nz];
		Arrays.fill(far, -1);
		java.util.function.ToIntFunction<BlockPos> index = p -> {
			int x = p.getX() + hx;
			int y = p.getY() - y0;
			int z = p.getZ() + hz;
			return x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz ? -1 : (y * nz + z) * nx + x;
		};
		java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>();
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-hx, y0, -hz), new BlockPos(hx, y0 + ny - 1, hz))) {
			boolean spot = plan().airSpots().stream().anyMatch(a -> Math.hypot(a.getX() - p.getX(), a.getZ() - p.getZ()) < ArenaTide.AIR_REACH - 0.6 && p.getY() >= a.getY());
			if (level.getBlockState(p).is(Blocks.BUBBLE_COLUMN) || level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) && (spot || level.getBlockState(p.above()).isAir())) {
				far[index.applyAsInt(p)] = 0;
				next.add(p.immutable());
			}
		}
		BlockPos[] worst = {BlockPos.ZERO, BlockPos.ZERO}; // dans les cryptes, dans les nefs
		int[] most = new int[2];
		while (!next.isEmpty()) {
			BlockPos p = next.poll();
			int d = far[index.applyAsInt(p)];
			int nave = p.getY() >= CathedralPlan.FLOOR ? 1 : 0;
			if (d > most[nave] && level.getBlockState(p.below()).isSolidRender()) {
				most[nave] = d;
				worst[nave] = p;
			}
			for (var side : net.minecraft.core.Direction.values()) {
				BlockPos q = p.relative(side);
				int i = index.applyAsInt(q);
				if (i >= 0 && far[i] < 0 && level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER) && level.getBlockState(q).getCollisionShape(level, q).isEmpty()) {
					far[i] = d + 1;
					next.add(q);
				}
			}
		}
		Arcanum.LOGGER.info("[cathedrale] eau au plus haut : au pire {} cases à nager jusqu'à l'air dans les nefs (depuis {}), {} dans les cryptes (depuis {})", most[1], worst[1].toShortString(), most[0],
			worst[0].toShortString());
		// 15 s de souffle : à la nage lente (2 blocs par seconde) dans les nefs, à la nage rapide (5,6) au fond des cryptes, avec de la marge.
		helper.assertTrue(most[1] > 0 && most[1] <= 30, "Dans les nefs, l'air est trop loin : " + most[1] + " cases depuis " + worst[1].toShortString());
		helper.assertTrue(most[0] > 0 && most[0] <= 60, "Dans les cryptes, l'air est trop loin : " + most[0] + " cases depuis " + worst[0].toShortString());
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
	@GameTest(maxTicks = 8000, environment = "arcanum:cathedral")
	public void match(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel level = ArenaMaps.CATHEDRAL.level(server);
		List<ServerPlayer> all = IntStream.range(0, 8).mapToObj(i -> ArenaGameTests.player(helper)).toList();
		helper.assertTrue(ArenaGameTests.fresh(server) && Colosseum.start(server, new PvpOptions(PvpMode.TEAMS, "cathedral", 1, 0, false)), "La partie doit se préparer");
		int[] hole = new int[4];
		helper.startSequence()
			.thenWaitUntil(() -> ArenaGameTests.built(helper, () -> all.stream().allMatch(Colosseum::fights)))
			.thenExecuteAfter(5, () -> {
				helper.assertTrue(damage(level) == 0, "Construite comme sur le plan : " + damage(level));
				all.forEach(p -> helper.assertTrue(p.level() == level && plan().inLodge(p.getX(), p.getY(), p.getZ()), "Tous dans la loge"));
			})
			.thenExecuteAfter(FIGHT, () -> {
				all.forEach(p -> helper.assertTrue(plan().outside(p.getX(), p.getZ()) < 0 && plan().spawns().contains(p.blockPosition()), "Sur un point d'apparition"));
				// le cœur, un colimaçon, un pont, le bord d'une crypte : avec mises à jour, comme un sort
				for (int[] c : new int[][] { { 0, 0, 0, 7 }, { 30, 8, 30, 6 }, { 42, 12, 8, 6 }, { -40, -6, -40, 7 } }) {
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
				boolean idle = ArenaMaps.CATHEDRAL.repair.idle();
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
				Arcanum.LOGGER.info("[cathedrale] {} blocs réparés ; {} ms par tick en moyenne, {} au pire, sur {} ticks à 8 joueurs", hole[0], hole[1] / 1000.0, hole[2] / 1000.0, hole[3]);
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
