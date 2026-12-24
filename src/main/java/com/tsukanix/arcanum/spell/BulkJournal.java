package com.tsukanix.arcanum.spell;

import java.util.HashMap;
import java.util.Map;

import com.tsukanix.arcanum.arena.ArenaMaps;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Le journal des très grands sorts (cratère et terre brûlée du Soleil volé, glace de la Lune volée, tunnel de la Foreuse…), que
 * celui de {@link SpellWorldEdits} ne garde pas : il y a trop de blocs. L'arbre du monde s'en sert pour réparer ; la Stase, non.
 *
 * <p>Des tableaux de nombres en anneau, par dimension : 20 octets par bloc, {@link #MAX} blocs au plus (les plus anciens partent en
 * premier), oubliés {@link #KEEP} ticks après le dernier. Un bloc à inventaire n'est pas noté : son contenu ne reviendrait pas.
 * Rien n'est noté sur les cartes de combat, qui se réparent déjà.
 */
public final class BulkJournal {
	/** Cinq minutes. */
	public static final int KEEP = 20 * 60 * 5;
	private static final int MAX = 1 << 20;
	private static final int FIRST = 1 << 12;
	private static final Map<ResourceKey<Level>, Ring> RINGS = new HashMap<>();

	private static final class Ring {
		long[] pos = new long[FIRST];
		int[] before = new int[FIRST];
		int[] after = new int[FIRST];
		int[] tick = new int[FIRST];
		/** Numéros du premier bloc gardé et du prochain à écrire ; la case est le numéro modulo la taille (une puissance de deux). */
		long tail;
		long head;

		void add(long at, int was, int now, int when) {
			if (head - tail == pos.length) {
				if (pos.length < MAX) {
					widen();
				} else {
					tail++;
				}
			}
			int i = (int) (head++ & pos.length - 1);
			pos[i] = at;
			before[i] = was;
			after[i] = now;
			tick[i] = when;
		}

		private void widen() {
			int n = pos.length;
			long[] p = new long[n * 2];
			int[] b = new int[n * 2];
			int[] a = new int[n * 2];
			int[] t = new int[n * 2];
			for (long k = tail; k < head; k++) {
				int from = (int) (k & n - 1);
				int to = (int) (k & n * 2 - 1);
				p[to] = pos[from];
				b[to] = before[from];
				a[to] = after[from];
				t[to] = tick[from];
			}
			pos = p;
			before = b;
			after = a;
			tick = t;
		}
	}

	private BulkJournal() {
	}

	static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			Ring ring = level.getGameTime() % 200 == 0 ? RINGS.get(level.dimension()) : null;
			if (ring != null && (ring.head == ring.tail || (int) level.getGameTime() - ring.tick[(int) (ring.head - 1 & ring.pos.length - 1)] > KEEP)) {
				RINGS.remove(level.dimension());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> RINGS.clear());
	}

	/** Un sort vient de changer ce bloc. */
	static void record(ServerLevel level, long pos, BlockState before, BlockState after) {
		if (before.hasBlockEntity() || before == after || ArenaMaps.is(level)) {
			return;
		}
		RINGS.computeIfAbsent(level.dimension(), k -> new Ring()).add(pos, Block.getId(before), Block.getId(after), (int) level.getGameTime());
	}

	/** Remet les blocs changés à moins de {@code radius} de ce point, du plus récent au plus ancien, sauf ceux qu'on a retouchés depuis. */
	public static BulkEdits.Job repair(ServerLevel level, Vec3 center, double radius) {
		Ring ring = RINGS.get(level.dimension());
		if (ring == null) {
			return deadline -> true;
		}
		long[] next = { ring.head - 1 };
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		return deadline -> {
			for (int n = 1; next[0] >= ring.tail; next[0]--, n++) {
				if ((n & 255) == 0 && System.nanoTime() >= deadline) {
					return false;
				}
				int i = (int) (next[0] & ring.pos.length - 1);
				m.set(ring.pos[i]);
				if ((int) level.getGameTime() - ring.tick[i] > KEEP) {
					return true;
				}
				if (ring.before[i] == ring.after[i] || center.distanceToSqr(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5) > radius * radius) {
					continue;
				}
				LevelChunk chunk = level.getChunkSource().getChunkNow(m.getX() >> 4, m.getZ() >> 4);
				if (chunk == null) {
					continue;
				}
				if (chunk.getBlockState(m) == Block.stateById(ring.after[i])) {
					level.setBlock(m, Block.stateById(ring.before[i]), BulkEdits.FLAGS);
				}
				ring.after[i] = ring.before[i]; // fait : ne sert plus
			}
			return true;
		};
	}
}
