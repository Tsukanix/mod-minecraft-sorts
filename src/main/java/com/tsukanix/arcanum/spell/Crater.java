package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.arena.ArenaRepair;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Le cratère du Soleil volé, creusé vers l'extérieur derrière le front de l'onde : chaque tronçon est vidé d'un coup quand
 * le front l'a traversé, donc tout est creusé quand l'onde quitte le bord (68 blocs, ~1,4 s).
 *
 * <p>Avant, 600 000 blocs passaient un par un par {@code Level.setBlock} dans le même tick : ~0,9 s de gel, et chaque bloc
 * retiré faisait lâcher des objets aux plantes et torches voisines. Ici on écrit directement dans les sections, puis une
 * seule fois par tronçon : hauteurs, lumière (seulement au bord du trou : le reste se propage) et envoi aux joueurs.
 *
 * <p>Rien ne tombe ({@link NoDrops}) : les coffres du cratère disparaissent avec leur contenu, comme les cadres, tableaux,
 * porte-armures, bateaux et wagonnets. Restent : blocs incassables ou très durs, bulles d'Égide, sanctuaires.
 */
public final class Crater implements BulkEdits.Job {
	private static final List<Crater> ACTIVE = new ArrayList<>();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final EnumSet<Heightmap.Types> HEIGHTS = EnumSet.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.OCEAN_FLOOR,
		Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);

	private final BulkEdits.Writer writer;
	private final ServerLevel level;
	private final BlockPos center;
	private final int radius;
	private final long start;
	/** Tronçons, du plus tôt au plus tard traversé, et distance où le front les a traversés. */
	private final long[] chunks;
	private final double[] crossed;
	private final LongOpenHashSet pending = new LongOpenHashSet();
	private int next;
	private int broken;
	private long nanos;
	private long worst;

	private Crater(ServerPlayer caster, BlockPos center, int radius) {
		this.writer = new BulkEdits.Writer(caster);
		this.level = caster.level();
		this.center = center;
		this.radius = radius;
		this.start = level.getGameTime();
		List<double[]> cells = new ArrayList<>();
		for (int cx = center.getX() - radius >> 4; cx <= center.getX() + radius >> 4; cx++) {
			for (int cz = center.getZ() - radius >> 4; cz <= center.getZ() + radius >> 4; cz++) {
				int x0 = (cx << 4) - center.getX();
				int z0 = (cz << 4) - center.getZ();
				double nx = Math.max(Math.max(x0, -(x0 + 15)), 0);
				double nz = Math.max(Math.max(z0, -(z0 + 15)), 0);
				if (nx * nx + nz * nz > radius * radius) {
					continue;
				}
				double fx = Math.max(Math.abs(x0), Math.abs(x0 + 15));
				double fz = Math.max(Math.abs(z0), Math.abs(z0 + 15));
				cells.add(new double[] { Math.min(radius, Math.sqrt(fx * fx + fz * fz)), cx, cz });
			}
		}
		cells.sort((a, b) -> Double.compare(a[0], b[0]));
		chunks = new long[cells.size()];
		crossed = new double[cells.size()];
		for (int i = 0; i < chunks.length; i++) {
			crossed[i] = cells.get(i)[0];
			chunks[i] = ChunkPos.pack((int) cells.get(i)[1], (int) cells.get(i)[2]);
			pending.add(chunks[i]);
		}
	}

	static void init() {
		// Partie quittée pendant l'onde : le cratère n'est pas gardé en mémoire, on le finit avant la sauvegarde.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Crater c : List.copyOf(ACTIVE)) {
				c.advance(Double.MAX_VALUE, Long.MAX_VALUE);
			}
			ACTIVE.clear();
		});
	}

	/** Commence à creuser : le front part du centre maintenant. */
	public static void open(ServerPlayer caster, BlockPos center, int radius) {
		Crater crater = new Crater(caster, center, radius);
		ACTIVE.add(crater);
		BulkEdits.submitFirst(crater);
	}

	/** Ce tronçon attend-il d'être creusé ? La terre brûlée passe après (elle vitrifie le fond du cratère). */
	static boolean pending(ServerLevel level, long chunk) {
		for (Crater c : ACTIVE) {
			if (c.level == level && c.pending.contains(chunk)) {
				return true;
			}
		}
		return false;
	}

	/** Cratères en train de se creuser (tests). */
	static int active() {
		return ACTIVE.size();
	}

	@Override
	public boolean step(long deadline) {
		return advance((level.getGameTime() - start) * Wasteland.FRONT_SPEED, deadline);
	}

	private boolean advance(double front, long deadline) {
		long t0 = System.nanoTime();
		try {
			while (next < chunks.length && crossed[next] <= front) {
				long key = chunks[next++];
				carve(ChunkPos.getX(key), ChunkPos.getZ(key));
				pending.remove(key);
				if (System.nanoTime() >= deadline) {
					return false; // le reste au prochain tick
				}
			}
			if (next < chunks.length) {
				return false;
			}
			int loose = settleRim();
			ACTIVE.remove(this);
			long took = System.nanoTime() - t0;
			Arcanum.LOGGER.info("Soleil volé : cratère de {} blocs creusé en {} ticks ({} ms de travail, {} ms au plus par tick), {} blocs"
				+ " détachés retirés au bord", broken, level.getGameTime() - start, (nanos + took) / 1_000_000L,
				Math.max(worst, took) / 1_000_000L, loose);
			return true;
		} catch (RuntimeException e) {
			ACTIVE.remove(this); // sinon la terre brûlée attendrait ces tronçons pour toujours
			throw e;
		} finally {
			long took = System.nanoTime() - t0;
			nanos += took;
			worst = Math.max(worst, took);
		}
	}

	private void carve(int cx, int cz) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
		int bx = cx << 4;
		int bz = cz << 4;
		if (chunk == null || !writer.allowed(bx, bz)) {
			return; // jamais de chargement forcé
		}
		discardObjects(bx, bz);
		LevelChunkSection[] sections = chunk.getSections();
		boolean[] wasEmpty = new boolean[sections.length];
		for (int i = 0; i < sections.length; i++) {
			wasEmpty[i] = sections[i].hasOnlyAir();
		}
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		LongArrayFIFOQueue relight = new LongArrayFIFOQueue();
		int before = broken;
		int minY = level.getMinY();
		int maxY = level.getMaxY();
		int r2 = radius * radius;
		// La plupart des blocs se suivent et se ressemblent : on ne reclasse que quand le bloc change.
		BlockState last = null;
		boolean gone = false;
		boolean poi = false;
		boolean glows = false;
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int dx = bx + lx - center.getX();
				int dz = bz + lz - center.getZ();
				int h = dx * dx + dz * dz;
				if (h > r2) {
					continue;
				}
				int reach = (int) Math.floor(Math.sqrt(r2 - h));
				int top = Math.min(maxY, center.getY() + reach);
				int bottom = Math.max(minY, center.getY() - reach);
				boolean edge = lx == 0 || lx == 15 || lz == 0 || lz == 15;
				int lowest = Integer.MAX_VALUE;
				for (int y = top; y >= bottom; y--) {
					int index = chunk.getSectionIndex(y);
					if (wasEmpty[index]) {
						y = level.getSectionYFromSectionIndex(index) << 4; // section vide : on saute à la suivante
						continue;
					}
					LevelChunkSection section = sections[index];
					BlockState s = section.getBlockState(lx, y & 15, lz);
					if (s != last) {
						last = s;
						gone = !s.isAir() && breakable(s);
						poi = PoiTypes.hasPoi(s);
						glows = s.getLightEmission() > 0;
					}
					if (!gone) {
						continue;
					}
					m.set(bx + lx, y, bz + lz);
					if (Wards.protects(level, m)
						|| (s.is(Blocks.CHEST) || s.is(Blocks.AMETHYST_BLOCK)) && Wasteland.sanctuary(chunk, m)) {
						continue;
					}
					if (s.hasBlockEntity()) {
						chunk.removeBlockEntity(m.immutable()); // le contenu disparaît avec le bloc
					}
					section.setBlockState(lx, y & 15, lz, AIR, false);
					if (poi) {
						level.updatePOIOnBlockStateChange(m.immutable(), s, AIR);
					}
					BulkJournal.record(level, m.asLong(), s, AIR);
					broken++;
					lowest = y;
					// Lumière : le bord du trou, les faces entre tronçons et les sources ; l'intérieur se remplit tout seul.
					int dy = y - center.getY();
					if (edge || glows || h + dy * dy > (radius - 2) * (radius - 2)) {
						relight.enqueue(m.asLong());
					}
				}
				if (lowest != Integer.MAX_VALUE && !edge) {
					relight.enqueue(BlockPos.asLong(bx + lx, lowest, bz + lz)); // le ciel descend jusqu'ici
				}
			}
		}
		if (broken == before) {
			return;
		}
		if (ArenaMaps.is(level)) {
			ArenaRepair.touch(level, bx, bz); // écrit sans passer par Level.setBlock
		}
		Heightmap.primeHeightmaps(chunk, HEIGHTS);
		chunk.getSkyLightSources().fillFrom(chunk);
		var light = level.getChunkSource().getLightEngine();
		for (int i = 0; i < sections.length; i++) {
			if (!wasEmpty[i] && sections[i].hasOnlyAir()) {
				int sy = level.getSectionYFromSectionIndex(i);
				light.updateSectionStatus(SectionPos.of(cx, sy, cz), true);
				level.getChunkSource().onSectionEmptinessChanged(cx, sy, cz, true);
			}
		}
		while (!relight.isEmpty()) {
			light.checkBlock(BlockPos.of(relight.dequeueLong()));
		}
		chunk.markUnsaved();
		// Un paquet pour tout le tronçon, au lieu de dizaines de milliers de blocs changés un par un chez le client.
		List<ServerPlayer> players = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
		if (!players.isEmpty()) {
			var packet = new ClientboundLevelChunkWithLightPacket(chunk, light, null, null);
			for (ServerPlayer p : players) {
				p.connection.send(packet);
			}
		}
	}

	/** Mêmes limites que {@link SpellWorldEdits} (liste noire, dureté au plus), mais les blocs à inventaire partent aussi. */
	private static boolean breakable(BlockState s) {
		if (SpellWorldEdits.isBlacklisted(s.getBlock())) {
			return false;
		}
		float hardness = s.getBlock() instanceof LiquidBlock ? 0 : s.getBlock().defaultDestroyTime();
		return hardness >= 0 && hardness <= SpellWorldEdits.DEFAULT_MAX_HARDNESS;
	}

	/** Cadres, tableaux, porte-armures, bateaux et wagonnets du cratère : effacés avec leur contenu, sans rien laisser. */
	private void discardObjects(int bx, int bz) {
		AABB column = new AABB(bx, center.getY() - radius, bz, bx + 16, center.getY() + radius + 1, bz + 16);
		for (Entity e : level.getEntitiesOfClass(Entity.class, column,
			e -> e instanceof BlockAttachedEntity || e instanceof ArmorStand || e instanceof VehicleEntity)) {
			if (e.blockPosition().distSqr(center) <= radius * radius && !Wards.protects(level, e.blockPosition())) {
				e.discard();
			}
		}
	}

	/** Au bord du trou : torches, rails, plantes et sable qui ne tiennent plus à rien. */
	private int settleRim() {
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		int r2 = radius * radius;
		int outer = radius + 2;
		int o2 = outer * outer;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -outer; dx <= outer; dx++) {
			for (int dz = -outer; dz <= outer; dz++) {
				int h = dx * dx + dz * dz;
				if (h > o2) {
					continue;
				}
				LevelChunk chunk = level.getChunkSource().getChunkNow(center.getX() + dx >> 4, center.getZ() + dz >> 4);
				if (chunk == null) {
					continue;
				}
				int far = (int) Math.floor(Math.sqrt(o2 - h));
				int near = h > r2 ? 0 : (int) Math.floor(Math.sqrt(r2 - h)) + 1;
				for (int dy = near; dy <= far; dy++) {
					look(chunk, m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz), queue);
					if (dy > 0) {
						look(chunk, m.set(center.getX() + dx, center.getY() - dy, center.getZ() + dz), queue);
					}
				}
			}
		}
		return NoDrops.settle(level, queue);
	}

	private void look(LevelChunk chunk, BlockPos m, LongArrayFIFOQueue queue) {
		if (!level.isInWorldBounds(m)) {
			return;
		}
		BlockState s = chunk.getBlockState(m);
		if (NoDrops.fragile(s)) {
			queue.enqueue(m.asLong());
			var fluid = s.getFluidState();
			if (!fluid.isEmpty()) {
				// L'eau et la lave du bord coulent dans le trou, un peu à la fois.
				level.scheduleTick(m.immutable(), fluid.getType(), 5 + level.getRandom().nextInt(60));
			}
		}
	}
}
