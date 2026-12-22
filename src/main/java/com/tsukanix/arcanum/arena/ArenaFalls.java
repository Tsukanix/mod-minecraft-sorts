package com.tsukanix.arcanum.arena;

import java.util.BitSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Les morceaux d'une carte qui peuvent tomber dans le vide, puis revenir ({@link ArenaPlan#piece}). Un morceau tombé est de l'air
 * pour {@link ArenaRepair} : c'est elle qui l'efface et le remet, tronçon par tronçon, sans jamais dépasser son temps par tick.
 */
public final class ArenaFalls {
	/** Les meubles changent de place toutes les 25 s, et préviennent 3 s avant. */
	static final int SLIDE_TICKS = 500;
	private static final int SLIDE_WARN = 60;

	private final ArenaMap map;
	private final BitSet gone = new BitSet();
	private int shaking = -1;
	private int left;

	ArenaFalls(ArenaMap map) {
		this.map = map;
		reset();
	}

	/** Les morceaux de ce monde, ou null si rien n'y tombe. */
	public static @Nullable ArenaFalls of(ServerLevel level) {
		ArenaMap map = ArenaMaps.of(level);
		return map == null ? null : map.falls;
	}

	public boolean gone(int piece) {
		return piece >= 0 && gone.get(piece);
	}

	/** Cette case du plan est-elle tombée ? */
	public boolean hides(int x, int y, int z) {
		return !gone.isEmpty() && gone(map.plan.piece(x, y, z));
	}

	/** Le sol sous ces pieds est-il encore là ? */
	public boolean solid(Vec3 feet) {
		BlockPos p = BlockPos.containing(feet.x, feet.y - 1, feet.z);
		return !hides(p.getX(), p.getY(), p.getZ());
	}

	/** Le morceau qui tremble, ou -1. */
	public int shaking() {
		return shaking;
	}

	/** Ce morceau tremble {@code ticks} ticks, puis tombe. */
	public void shake(int piece, int ticks) {
		shaking = piece;
		left = ticks;
	}

	public void drop(ServerLevel level, int piece) {
		if (!gone.get(piece)) {
			gone.set(piece);
			rewrite(level, piece, false);
		}
	}

	/** Le remet. {@code now} : le sol de ses points d'apparition dans ce tick même (quelqu'un va y être posé), le reste juste après. */
	public void raise(ServerLevel level, int piece, boolean now) {
		if (gone.get(piece)) {
			gone.clear(piece);
			rewrite(level, piece, now);
		}
		if (shaking == piece) {
			shaking = -1;
		}
	}

	/** Tout comme au début : seul le morceau caché manque. {@code first} : celui à remettre en premier, tout de suite. */
	public void restore(ServerLevel level, int first) {
		shaking = -1;
		raise(level, first, true);
		for (int i = 0; i < map.plan.pieces(); i++) {
			if (i == map.plan.hiddenPiece()) {
				drop(level, i);
			} else {
				raise(level, i, false);
			}
		}
	}

	/** Oublie tout, sans toucher au monde : la carte se vide ou va être remise à neuf. */
	void reset() {
		shaking = -1;
		gone.clear();
		if (map.plan.hiddenPiece() >= 0) {
			gone.set(map.plan.hiddenPiece());
		}
	}

	private void rewrite(ServerLevel level, int piece, boolean now) {
		for (ChunkPos c : map.plan.chunks()) {
			if (holds(c, piece)) {
				if (now && lands(c, piece)) {
					map.repair.repair(level, c.x(), c.z());
				} else {
					map.repair.now(c.x(), c.z());
				}
			}
		}
	}

	/** Un point d'apparition ou le milieu de ce morceau est-il dans ce tronçon, à trois blocs près ? */
	private boolean lands(ChunkPos c, int piece) {
		return java.util.stream.Stream.concat(map.plan.spawns().stream(), java.util.stream.Stream.of(map.plan.base(1), map.plan.base(2), map.plan.center()))
			.anyMatch(p -> map.plan.piece(p.getX(), p.getY(), p.getZ()) == piece && p.getX() + 3 >> 4 >= c.x() && p.getX() - 3 >> 4 <= c.x() && p.getZ() + 3 >> 4 >= c.z() && p.getZ() - 3 >> 4 <= c.z());
	}

	private boolean holds(ChunkPos c, int piece) {
		for (int x = 0; x < 16; x += 3) {
			for (int z = 0; z < 16; z += 3) {
				int bx = (c.x() << 4) + x;
				int bz = (c.z() << 4) + z;
				if (map.plan.piece(bx, map.plan.minY(), bz) == piece || map.plan.piece(bx, map.plan.minY() + map.plan.height() - 1, bz) == piece) {
					return true;
				}
			}
		}
		return false;
	}

	/** Les meubles qui roulent ({@link ArenaPlan#slides}) : ils grincent, puis changent de place. {@code t} : ticks depuis le début du combat. */
	void slide(ServerLevel level, int t) {
		int k = t % SLIDE_TICKS;
		int from = gone.get(0) ? 1 : 0;
		if (k < SLIDE_TICKS - SLIDE_WARN || k % 10 != 0) {
			if (k == 0 && t > 0) {
				drop(level, from);
				raise(level, 1 - from, false); // qui se trouve là est porté sur le meuble ({@link ArenaRepair})
			}
			return;
		}
		List<BlockPos> places = map.plan.slides();
		for (int i = 0; i < places.size(); i += 2) {
			Vec3 a = Vec3.atBottomCenterOf(places.get(i + from));
			Vec3 b = Vec3.atBottomCenterOf(places.get(i + 1 - from));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFD98A, 1.6F), b.x, b.y + 0.3, b.z, 12, 0.9, 0.1, 2.6, 0);
			level.sendParticles(ParticleTypes.CLOUD, a.x, a.y + 0.1, a.z, 4, 0.9, 0, 2.6, 0.01);
			level.playSound(null, a.x, a.y, a.z, SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundSource.BLOCKS, 1.6F, 0.5F + (k % 20) * 0.01F);
		}
	}

	void tick(ServerLevel level) {
		if (shaking < 0) {
			return;
		}
		List<BlockPos> top = map.plan.spawns().stream().filter(p -> map.plan.piece(p.getX(), p.getY(), p.getZ()) == shaking).toList();
		if (left % 10 == 0) {
			for (ServerPlayer p : level.players()) {
				boolean on = map.plan.piece(p.getBlockX(), p.getBlockY(), p.getBlockZ()) == shaking;
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.BLOCKS, on ? 1.6F : 0.4F, 0.5F + (left % 20) * 0.01F);
			}
		}
		for (BlockPos p : top) {
			Vec3 at = Vec3.atBottomCenterOf(p);
			BlockState under = level.getBlockState(p.below());
			if (!under.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), true, true, at.x, at.y + 0.2, at.z, 8, 5, 0.2, 5, 0.1);
			}
			if (left % 4 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF6A4A, 1.8F), true, true, at.x, at.y + 0.6, at.z, 4, 5, 0.4, 5, 0.02);
			}
		}
		if (--left <= 0) {
			int piece = shaking;
			shaking = -1;
			for (BlockPos p : top) {
				level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.getX(), p.getY() - 3, p.getZ(), 8, 6, 3, 6, 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, p.getX(), p.getY() - 4, p.getZ(), 40, 7, 4, 7, 0.05);
			}
			if (!top.isEmpty()) {
				BlockPos p = top.getFirst();
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 5, 0.5F);
			}
			drop(level, piece);
		}
	}
}
