package com.tsukanix.arcanum.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * Vague 14 (demande de Tsukanix : une cité 50 fois plus grande). Une seule structure « jigsaw » de Minecraft est limitée
 * à 128 blocs de rayon. Pour une métropole, ce placement pose la cité en <b>grappe</b> : dans chaque grande case de
 * {@code cell} tronçons de côté, un centre de métropole est tiré au hasard, et une cité (un quartier : place, rues,
 * maisons, remparts) est posée tous les {@code step} tronçons sur une grille, jusqu'à {@code radius} tronçons du centre.
 *
 * <p>Réglage du pack « Royaume médiéval » : rayon 52 tronçons (environ 830 blocs), un petit quartier tous les 5 tronçons
 * (80 blocs) : environ 340 quartiers. (La première version posait une quarantaine de grands quartiers, bien plus longs à générer.)
 *
 * <p>Vague 15 : avec {@code single}, il n'y a qu'<b>une</b> métropole par monde, centrée sur l'origine ; le point
 * d'apparition du monde est placé en son centre à la création ({@link MedievalRealm}).
 */
public record CityClusterPlacement(int cell, int radius, int step, int salt, boolean single) implements StructurePlacement {
	public static final MapCodec<CityClusterPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Codec.intRange(8, 4096).fieldOf("cell").forGetter(CityClusterPlacement::cell),
		Codec.intRange(0, 2048).fieldOf("radius").forGetter(CityClusterPlacement::radius),
		Codec.intRange(1, 256).fieldOf("step").forGetter(CityClusterPlacement::step),
		Codec.INT.fieldOf("salt").forGetter(CityClusterPlacement::salt),
		Codec.BOOL.optionalFieldOf("single", false).forGetter(CityClusterPlacement::single)).apply(i, CityClusterPlacement::new));

	/** Enregistre ce type de placement, avant le gel des registres. */
	public static void init() {
		Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Arcanum.id("city_cluster"), CODEC);
	}

	@Override
	public boolean isStructureChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
		return !Hautaccord.exists() && isCityChunk(state.getLevelSeed(), chunkX, chunkZ);
	}

	/** Un quartier de métropole commence-t-il dans ce tronçon ? */
	public boolean isCityChunk(long seed, int chunkX, int chunkZ) {
		int cellX = single ? 0 : Math.floorDiv(chunkX, cell);
		int cellZ = single ? 0 : Math.floorDiv(chunkZ, cell);
		int[] c = center(seed, cellX, cellZ);
		int dx = chunkX - c[0];
		int dz = chunkZ - c[1];
		if (Math.floorMod(dx, step) != 0 || Math.floorMod(dz, step) != 0) {
			return false;
		}
		return (long) dx * dx + (long) dz * dz <= (long) radius * radius;
	}

	/** Centre de la métropole de cette case (en tronçons), assez loin du bord pour qu'elle tienne dans la case. */
	int[] center(long seed, int cellX, int cellZ) {
		if (single) {
			// Vague 15 : une seule métropole par monde, centrée sur l'origine (le point d'apparition y est placé).
			return new int[] { 0, 0 };
		}
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureWithSalt(seed, cellX, cellZ, salt);
		int margin = Math.min(radius, cell / 2 - 1);
		int span = Math.max(1, cell - 2 * margin);
		return new int[] { cellX * cell + margin + random.nextInt(span), cellZ * cell + margin + random.nextInt(span) };
	}

	@Override
	public MapCodec<? extends StructurePlacement> codec() {
		return CODEC;
	}
}
