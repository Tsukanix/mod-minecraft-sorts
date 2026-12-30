package com.tsukanix.arcanum.world;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.city.CityGen;
import com.tsukanix.arcanum.ore.OreVeins;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Le terrain de la map de test ({@link TestMap}) : une plaine sans relief, et les lieux du mod, rien d'autre. Ce type de monde
 * sert aussi de marque : un monde est une map de test si, et seulement si, il est créé par ce générateur.
 */
public final class TestMapSource extends ChunkGenerator {
	public static final MapCodec<TestMapSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(TestMapSource::new)));
	private static final int BOTTOM = -64;

	private final Holder<Biome> biome;

	public TestMapSource(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	/** Le bloc de cette couche. */
	static BlockState layer(int y) {
		return (y == BOTTOM ? Blocks.BEDROCK : y < TestMap.GROUND - 3 ? Blocks.STONE : y < TestMap.GROUND ? Blocks.DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures,
			WorldGenRegion region, Set<Holder<Biome>> biomes) {
		for (int y = BOTTOM; y <= TestMap.GROUND; y++) {
			BlockState state = layer(y);
			var section = chunk.getSection(chunk.getSectionIndex(y));
			for (int i = 0; i < 256; i++) {
				section.setBlockState(i & 15, y & 15, i >> 4, state, false);
			}
		}
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
		return CompletableFuture.completedFuture(chunk);
	}

	/** Pas d'arbre, de village ni de grotte : seulement la ville, les ruines, les camps, les lieux de raid et les minerais du mod. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		if (!CityGen.before(level, chunk, structures)) {
			CityGen.after(level, chunk, structures);
			TestMap.raids(level, chunk.getPos());
		}
		OreVeins.fill(level, chunk);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		return new NoiseColumn(level.getMinY(), level.getHeight()); // ne sert qu'aux structures du jeu : il n'y en a pas ici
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
		return BOTTOM;
	}
}
