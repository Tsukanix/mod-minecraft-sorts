package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import com.tsukanix.arcanum.spell.BulkEdits;

/**
 * Une carte se répare toute seule : chaque tronçon abîmé est comparé au plan ({@link ArenaPlan}) et remis comme avant,
 * {@link #DELAY} ticks après le dernier bloc changé. Peu importe quel sort a cassé quoi, et comment.
 *
 * <p>Au plus {@link #BUDGET_NANOS} par tick. Un joueur qui se retrouverait dans la pierre est d'abord remonté à l'air libre.
 */
public final class ArenaRepair {
	/** 15 s après le dernier coup ; jamais plus de 45 s après le premier, même sous les sorts. */
	static final int DELAY = 300;
	static final int MAX_WAIT = 900;
	static final long BUDGET_NANOS = 6_000_000L;
	/** Au-delà, tout le tronçon est réécrit et renvoyé d'un bloc. */
	private static final int SMALL = 48;
	private static final EnumSet<Heightmap.Types> HEIGHTS = EnumSet.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.OCEAN_FLOOR,
		Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);

	/** Tronçon abîmé → { premier coup, dernier coup } ; 0, 0 : tout de suite. */
	private final Long2ObjectLinkedOpenHashMap<long[]> dirty = new Long2ObjectLinkedOpenHashMap<>();
	private List<ChunkPos> patrol = List.of();
	private int next;
	private boolean repairing;
	private long fixed;

	private final ArenaPlan plan;
	private final @Nullable ArenaTide tide;
	private final @Nullable ArenaFalls falls;

	ArenaRepair(ArenaPlan plan, @Nullable ArenaTide tide, @Nullable ArenaFalls falls) {
		this.falls = falls;
		this.plan = plan;
		this.tide = tide;
	}

	/** La lave monte ou descend : ces blocs-là ne sont pas des dégâts. */
	void quiet(boolean on) {
		repairing = on;
	}

	/** Un bloc change dans ce monde (LevelMixin, Crater). Sans effet hors des cartes. */
	public static void touch(ServerLevel level, int x, int z) {
		ArenaMap map = ArenaMaps.of(level);
		if (map != null) {
			map.repair.touched(level, x, z);
		}
	}

	private void touched(ServerLevel level, int x, int z) {
		if (repairing) {
			return;
		}
		long now = level.getGameTime();
		long[] times = dirty.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), k -> new long[] { now, now });
		if (times[1] != 0) {
			times[1] = now;
		}
	}

	void now(int cx, int cz) {
		dirty.put(ChunkPos.pack(cx, cz), new long[] { 0, 0 });
	}

	public boolean idle() {
		return dirty.isEmpty();
	}

	/** Blocs remis en place depuis le démarrage. */
	long fixed() {
		return fixed;
	}

	void clear() {
		dirty.clear();
		fixed = 0;
	}

	void tick(ServerLevel level, boolean building) {
		long deadline = System.nanoTime() + BUDGET_NANOS;
		long now = level.getGameTime();
		if (!dirty.isEmpty()) {
			LongArrayList due = new LongArrayList();
			for (var e : dirty.long2ObjectEntrySet()) {
				long[] t = e.getValue();
				if (now - t[1] >= DELAY || now - t[0] >= MAX_WAIT) {
					due.add(e.getLongKey());
				}
			}
			for (int i = 0; i < due.size(); i++) {
				long key = due.getLong(i);
				dirty.remove(key);
				repair(level, ChunkPos.getX(key), ChunkPos.getZ(key));
				if (System.nanoTime() >= deadline) {
					return;
				}
			}
		}
		// Ronde : un tronçon par tick, au cas où un changement aurait échappé à touch().
		if (!building) {
			if (patrol.isEmpty()) {
				patrol = plan.chunks();
			}
			ChunkPos p = patrol.get(next++ % patrol.size());
			LevelChunk chunk = level.getChunkSource().getChunkNow(p.x(), p.z());
			if (chunk != null && !dirty.containsKey(ChunkPos.pack(p.x(), p.z())) && !differences(chunk, 1).isEmpty()) {
				touched(level, p.x() << 4, p.z() << 4);
			}
		}
	}

	/** Le bloc voulu ici en ce moment : celui du plan, ou la lave si elle est montée jusque-là. */
	private BlockState planned(byte[] blocks, int y, int x, int z) {
		int i = y - plan.minY();
		byte b = blocks == null || i < 0 || i >= plan.height() ? ArenaPlan.AIR : blocks[i << 8 | (z & 15) << 4 | x & 15];
		if (b != ArenaPlan.AIR && falls != null && falls.hides(x, y, z)) {
			b = ArenaPlan.AIR;
		}
		return b == ArenaPlan.AIR && tide != null && tide.covers(x, y, z) ? tide.fluid() : plan.state(b);
	}

	/** Blocs différents du plan (au plus {@code max}). */
	LongArrayList differences(LevelChunk chunk, int max) {
		LongArrayList out = new LongArrayList();
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		byte[] blocks = plan.chunk(cx, cz);
		LevelChunkSection[] sections = chunk.getSections();
		for (int i = 0; i < sections.length; i++) {
			int y0 = chunk.getLevel().getSectionYFromSectionIndex(i) << 4;
			boolean inPlan = blocks != null && y0 + 15 >= plan.minY() && y0 < plan.minY() + plan.height();
			if (!inPlan && sections[i].hasOnlyAir()) {
				continue;
			}
			for (int dy = 0; dy < 16; dy++) {
				for (int j = 0; j < 256; j++) {
					if (sections[i].getBlockState(j & 15, dy, j >> 4) != planned(blocks, y0 + dy, (cx << 4) + (j & 15), (cz << 4) + (j >> 4))) {
						out.add(BlockPos.asLong((cx << 4) + (j & 15), y0 + dy, (cz << 4) + (j >> 4)));
						if (out.size() >= max) {
							return out;
						}
					}
				}
			}
		}
		return out;
	}

	/** Remet ce tronçon comme sur le plan ; retourne le nombre de blocs changés. */
	int repair(ServerLevel level, int cx, int cz) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
		if (chunk == null) {
			return 0;
		}
		LongArrayList diff = differences(chunk, Integer.MAX_VALUE);
		if (diff.isEmpty()) {
			return 0;
		}
		repairing = true;
		try {
			lift(level, cx, cz);
			if (diff.size() <= SMALL) {
				for (int i = 0; i < diff.size(); i++) {
					BlockPos p = BlockPos.of(diff.getLong(i));
					level.setBlock(p, planned(plan.chunk(cx, cz), p.getY(), p.getX(), p.getZ()), BulkEdits.FLAGS);
				}
			} else {
				rewrite(level, chunk, diff);
			}
		} finally {
			repairing = false;
		}
		fixed += diff.size();
		return diff.size();
	}

	/** Écriture directe dans les sections, puis hauteurs, lumière et un seul paquet (comme Crater). */
	private void rewrite(ServerLevel level, LevelChunk chunk, LongArrayList diff) {
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		byte[] blocks = plan.chunk(cx, cz);
		LevelChunkSection[] sections = chunk.getSections();
		boolean[] wasEmpty = new boolean[sections.length];
		for (int i = 0; i < sections.length; i++) {
			wasEmpty[i] = sections[i].hasOnlyAir();
		}
		LongArrayList relight = new LongArrayList();
		for (int i = 0; i < diff.size(); i++) {
			BlockPos p = BlockPos.of(diff.getLong(i));
			LevelChunkSection section = sections[chunk.getSectionIndex(p.getY())];
			int lx = p.getX() & 15;
			int lz = p.getZ() & 15;
			BlockState old = section.getBlockState(lx, p.getY() & 15, lz);
			if (old.hasBlockEntity()) {
				chunk.removeBlockEntity(p);
			}
			BlockState state = planned(blocks, p.getY(), p.getX(), p.getZ());
			section.setBlockState(lx, p.getY() & 15, lz, state, false);
			// Lumière : seulement ce qui touche l'air, et les lampes. L'intérieur de la pierre ne se voit pas.
			if (!state.isSolidRender() || state.getLightEmission() > 0 || old.getLightEmission() > 0 || exposed(p)) {
				relight.add(diff.getLong(i));
			}
		}
		Heightmap.primeHeightmaps(chunk, HEIGHTS);
		chunk.getSkyLightSources().fillFrom(chunk);
		var light = level.getChunkSource().getLightEngine();
		for (int i = 0; i < sections.length; i++) {
			boolean empty = sections[i].hasOnlyAir();
			if (empty != wasEmpty[i]) {
				int sy = level.getSectionYFromSectionIndex(i);
				light.updateSectionStatus(SectionPos.of(cx, sy, cz), empty);
				level.getChunkSource().onSectionEmptinessChanged(cx, sy, cz, empty);
			}
		}
		for (int i = 0; i < relight.size(); i++) {
			light.checkBlock(BlockPos.of(relight.getLong(i)));
		}
		chunk.markUnsaved();
		List<ServerPlayer> players = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
		if (!players.isEmpty()) {
			var packet = new ClientboundLevelChunkWithLightPacket(chunk, light, null, null);
			players.forEach(p -> p.connection.send(packet));
		}
	}

	private boolean exposed(BlockPos p) {
		for (Direction d : Direction.values()) {
			if (!plan.at(p.getX() + d.getStepX(), p.getY() + d.getStepY(), p.getZ() + d.getStepZ()).isSolidRender()) {
				return true;
			}
		}
		return false;
	}

	/** Remonte les joueurs que la réparation enfermerait dans un bloc. */
	private void lift(ServerLevel level, int cx, int cz) {
		AABB column = new AABB(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 16, level.getMaxY(), (cz << 4) + 16);
		for (ServerPlayer p : new ArrayList<>(level.players())) {
			if (p.isSpectator() || !p.getBoundingBox().intersects(column) || plan.free(p.getBoundingBox())) {
				continue;
			}
			for (int y = (int) Math.floor(p.getY()) + 1; y < plan.minY() + plan.height() + 2; y++) {
				if (plan.free(p.getBoundingBox().move(0, y - p.getY(), 0))) {
					p.teleportTo(level, p.getX(), y, p.getZ(), Set.of(), p.getYRot(), p.getXRot(), false);
					p.resetFallDistance();
					break;
				}
			}
		}
	}
}
