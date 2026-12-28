package com.tsukanix.arcanum.city;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.Vec3;

/**
 * Tire au sort la place des ruines et des camps d'un monde neuf, autour de la ville. La même graine donne les mêmes places.
 *
 * <p>Chaque lieu demande un biome : l'étiquette {@code arcanum:has_structure/<lieu>}, écrite par tools/hautaccord/lieux.py. S'il n'y en a pas
 * assez près, il prend n'importe quel sol sec : une quête doit toujours pouvoir y mener.
 */
final class Places {
	/** Une place tirée : le centre, au coin d'un tronçon. */
	record Place(int x, int z) {
		static final Codec<Place> CODEC = Codec.INT.listOf(2, 2).xmap(l -> new Place(l.get(0), l.get(1)), p -> List.of(p.x, p.z));
	}

	/** Distance à la tour de la ville : la plus courte, celle qu'on préfère ne pas dépasser, et la plus longue. */
	static final int NEAREST = 600;
	static final int PREFERRED = 1800;
	static final int FARTHEST = 2600;
	/** Entre deux lieux, de centre à centre : leurs talus ne se touchent jamais. */
	static final int GAP = 320;
	private static final int TRIES = 300;
	/** Au-dessous, c'est le fond d'un lac ou de la mer. */
	private static final int DRY = 60;
	/** Écart de hauteur accepté autour d'un lieu : au-delà, il faudrait couper une montagne. */
	private static final int STEEP = 45;
	/** Les soldats de pierre visent la ville (docs/histoire/ruines.md) : cette ruine reste dans son axe, à cet angle près. */
	private static final double AIM = Math.toRadians(15);
	private static final int SALT = 0x41524341;

	/** Le terrain, vu par le tirage. Remplacé dans les tests. */
	interface Land {
		/** Ce lieu aime-t-il le biome de cet endroit ? */
		boolean likes(String place, int x, int z);

		/** Ce sol est-il sec, et pas trop raide dans ce rayon ? */
		boolean firm(int x, int z, int radius);
	}

	private Places() {
	}

	/** Une place pour chaque ruine et chaque camp, par nom. */
	static Map<String, Place> draw(long seed, Land land) {
		RandomSource random = RandomSource.create(seed ^ SALT);
		List<Place> taken = new ArrayList<>();
		Map<String, Place> out = new HashMap<>();
		for (Ruin r : Ruin.values()) {
			out.put(r.id(), one(random, land, r.id(), r.radius(), r == Ruin.MACONS ? r.ahead().reverse() : null, taken));
		}
		for (Camp c : Camp.values()) {
			out.put(c.id(), one(random, land, c.id(), c.radius(), null, taken));
		}
		return Map.copyOf(out);
	}

	private static Place one(RandomSource random, Land land, String id, int radius, @Nullable Vec3 axis, List<Place> taken) {
		Place dry = null;
		Place free = null;
		for (int i = 0; i < TRIES * 2; i++) {
			Place p = pick(random, i < TRIES ? PREFERRED : FARTHEST, axis);
			if (taken.stream().anyMatch(o -> Mth.length(o.x - p.x, o.z - p.z) < GAP)) {
				continue;
			}
			free = free == null ? p : free;
			boolean liked = land.likes(id, p.x, p.z);
			if ((liked || dry == null) && land.firm(p.x, p.z, radius)) {
				if (liked) {
					taken.add(p);
					return p;
				}
				dry = p;
			}
		}
		while (free == null) { // jamais vu : l'anneau est bien plus grand que tous les lieux réunis
			Place p = pick(random, FARTHEST * 2, axis);
			free = taken.stream().anyMatch(o -> Mth.length(o.x - p.x, o.z - p.z) < GAP) ? null : p;
		}
		Place last = dry == null ? free : dry;
		taken.add(last);
		return last;
	}

	private static Place pick(RandomSource random, int farthest, @Nullable Vec3 axis) {
		double far = NEAREST + random.nextDouble() * (farthest - NEAREST);
		double a = axis == null ? random.nextDouble() * Math.PI * 2 : Math.atan2(axis.z, axis.x) + (random.nextDouble() * 2 - 1) * AIM;
		return new Place(Math.round((float) (Math.cos(a) * far) / 16) * 16, Math.round((float) (Math.sin(a) * far) / 16) * 16);
	}

	/** Le vrai terrain, calculé par le générateur sans construire un seul tronçon. */
	static Land land(ChunkGenerator generator, RandomState state, LevelHeightAccessor level) {
		NoiseBiomeResolver biomes = generator.getBiomeSource().createUncachedResolver(state);
		return new Land() {
			private Holder<Biome> biome(int x, int z) {
				return biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(80), QuartPos.fromBlock(z));
			}

			@Override
			public boolean likes(String place, int x, int z) {
				return biome(x, z).is(TagKey.create(Registries.BIOME, Arcanum.id("has_structure/" + place)));
			}

			@Override
			public boolean firm(int x, int z, int radius) {
				int low = Integer.MAX_VALUE;
				int high = Integer.MIN_VALUE;
				for (int i = 0; i < 9; i++) {
					double a = i * Math.PI / 4;
					int far = i == 8 ? 0 : radius;
					int px = x + (int) (Math.cos(a) * far);
					int pz = z + (int) (Math.sin(a) * far);
					if (biome(px, pz).is(Biomes.RIVER)) {
						return false;
					}
					int y = generator.getFirstOccupiedHeight(px, pz, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
					low = Math.min(low, y);
					high = Math.max(high, y);
					if (low < DRY || high - low > STEEP) {
						return false;
					}
				}
				return true;
			}
		};
	}
}
