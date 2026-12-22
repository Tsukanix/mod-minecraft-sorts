package com.tsukanix.arcanum.arena;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Générateur de la dimension du Colisée : le vide, et {@link ColosseumPlan} au milieu. Le jeu construit et éclaire donc
 * l'arène sur ses propres fils de génération, tronçon par tronçon, sans rien demander au tick du serveur.
 */
public final class ColosseumGenerator extends ChunkGenerator {
	public static final MapCodec<ColosseumGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(ColosseumGenerator::new)));

	private final Holder<Biome> biome;

	public ColosseumGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures,
			WorldGenRegion region, Set<Holder<Biome>> biomes) {
		byte[] plan = ColosseumPlan.chunk(chunk.getPos().x(), chunk.getPos().z());
		if (plan != null) {
			for (int i = 0; i < ColosseumPlan.HEIGHT; i++) {
				int y = ColosseumPlan.MIN_Y + i;
				var section = chunk.getSection(chunk.getSectionIndex(y));
				for (int j = 0; j < 256; j++) {
					byte b = plan[i << 8 | j];
					if (b != 0) {
						section.setBlockState(j & 15, y & 15, j >> 4, ColosseumPlan.state(b), false);
					}
				}
			}
			Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		// rien : pas de plateforme du vide, pas de structures
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[level.getHeight()];
		for (int i = 0; i < states.length; i++) {
			states[i] = ColosseumPlan.at(x, level.getMinY() + i, z);
		}
		return new NoiseColumn(level.getMinY(), states);
	}

	@Override
	public void addDebugScreenInfo(BiConsumer<String, String> info, RandomState random, BlockPos pos, SamplerContext context) {
	}

	@Override
	public int getGenDepth() {
		return 384;
	}

	@Override
	public int getSeaLevel() {
		return -63;
	}

	@Override
	public int getMinY() {
		return -64;
	}
}
