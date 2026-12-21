package com.tsukanix.arcanum.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Banc d'essai de la génération de la métropole (docs/PROMPT-OPTIMISATION-CITE.md). Ne fait rien sauf si la variable
 * d'environnement ARCANUM_BENCH=1 est posée : il construit un vrai générateur « monde normal » (relief du pack),
 * assemble les 37 quartiers à plusieurs profondeurs et chronomètre l'adaptation du terrain sous les pièces.
 */
public class CityGenBench {
	/** {profondeur, rayon max (blocs), pas entre quartiers (tronçons)} ; la première ligne est la ville actuelle. */
	private static final int[][] CONFIGS = { { 14, 116, 15 }, { 5, 40, 5 }, { 0, 0, 5 } }; // {0,0,5} : la structure du pack telle quelle

	@GameTest(maxTicks = 20)
	public void cityGenBench(GameTestHelper helper) {
		if (!"1".equals(System.getenv("ARCANUM_BENCH"))) {
			helper.succeed();
			return;
		}
		ServerLevel level = helper.getLevel();
		var access = level.registryAccess();
		var noiseSettings = access.lookupOrThrow(Registries.NOISE_SETTINGS);
		var biomeSource = MultiNoiseBiomeSource.createFromPreset(
				access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
		long seed = 1234L;

		// 1) Relief : coût d'une colonne de bruit, relief du pack (overworld) contre relief vanilla (large_biomes).
		for (var key : List.of(NoiseGeneratorSettings.OVERWORLD, NoiseGeneratorSettings.LARGE_BIOMES)) {
			var gen = new NoiseBasedChunkGenerator(biomeSource, noiseSettings.getOrThrow(key));
			RandomState rs = RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), seed, gen, level);
			gen.getBaseColumn(0, 0, level, rs);
			long t = System.nanoTime();
			int sum = 0;
			for (int i = 0; i < 400; i++) {
				sum += gen.getFirstFreeHeight(i * 37, i * 53, Heightmap.Types.WORLD_SURFACE_WG, level, rs);
			}
			Arcanum.LOGGER.info("[bench] relief {} : {} µs par hauteur (somme {})", key.identifier(), (System.nanoTime() - t) / 400_000, sum);
		}

		var gen = new NoiseBasedChunkGenerator(biomeSource, noiseSettings.getOrThrow(NoiseGeneratorSettings.OVERWORLD));
		RandomState rs = RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), seed, gen, level);
		Structure original = access.lookupOrThrow(Registries.STRUCTURE).getValue(MedievalRealm.CITY);
		var pool = access.lookupOrThrow(Registries.TEMPLATE_POOL)
				.getOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL, Identifier.fromNamespaceAndPath(Arcanum.MOD_ID, "medieval/centers")));
		HolderSet<net.minecraft.world.level.biome.Biome> biomes = original.biomes();
		var climate = rs.createClimateSampler(SamplerContext.EMPTY_UNCACHED);

		for (int[] cfg : CONFIGS) {
			int depth = cfg[0];
			var placement = new CityClusterPlacement(200, 52, cfg[2], 41813371, true);
			List<ChunkPos> starts = new ArrayList<>();
			for (int x = -60; x <= 60; x++) {
				for (int z = -60; z <= 60; z++) {
					if (placement.isCityChunk(seed, x, z)) {
						starts.add(new ChunkPos(x, z));
					}
				}
			}
			Structure s = new JigsawStructure(
					new Structure.StructureSettings(biomes, Map.of(), GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.BEARD_BOX),
					pool, Optional.empty(), depth, ConstantHeight.of(VerticalAnchor.absolute(0)), false,
					Optional.of(Heightmap.Types.WORLD_SURFACE_WG), new JigsawStructure.MaxDistance(cfg[1]), List.of(), DimensionPadding.ZERO,
					LiquidSettings.APPLY_WATERLOGGING);
			if (depth == 0) {
				s = original;
			}
			Holder<Structure> holder = Holder.direct(s);
			long t = System.nanoTime();
			long worst = 0;
			List<StructureStart> built = new ArrayList<>();
			int pieces = 0;
			int mobs = 0;
			int islands = 0;
			java.util.Set<Long> cover = new java.util.HashSet<>();
			for (ChunkPos c : starts) {
				long t0 = System.nanoTime();
				StructureStart st = s.generate(holder, Level.OVERWORLD, access, gen, biomeSource, climate, rs,
						level.getServer().getStructureTemplateManager(), seed, c, level, b -> true);
				worst = Math.max(worst, System.nanoTime() - t0);
				if (!st.getPieces().isEmpty()) {
					built.add(st);
					pieces += st.getPieces().size();
					for (StructurePiece p : st.getPieces()) {
						String el = p instanceof PoolElementStructurePiece pe ? pe.getElement().toString() : "";
						if (el.contains("villagers") || el.contains("iron_golem") || el.contains("cats")) {
							mobs++;
						}
						if (el.contains("ilot_")) {
							islands++;
						}
						BoundingBox b = p.getBoundingBox();
						for (int x = b.minX() >> 3; x <= b.maxX() >> 3; x++) {
							for (int z = b.minZ() >> 3; z <= b.maxZ() >> 3; z++) {
								cover.add(((long) x << 32) ^ (z & 0xFFFFFFFFL));
							}
						}
					}
				}
			}
			long assembly = System.nanoTime() - t;
			Arcanum.LOGGER.info("[bench] profondeur {}, rayon {}, pas {} : {} quartiers, {} pièces ({} créatures, {} îlots), surface bâtie {} cases de 8×8, assemblage {} ms (pire quartier {} ms), barbe {} µs/tronçon",
					depth, cfg[1], cfg[2], built.size(), pieces, mobs, islands, cover.size(), assembly / 1_000_000, worst / 1_000_000,
					beardCost(built, TerrainAdjustment.BEARD_BOX, level.getMinY(), level.getMaxY()));
		}
		helper.succeed();
	}

	/** Comme Beardifier.forStructuresInChunk : pièces à moins de 12 blocs du tronçon, puis échantillonnage aux points du bruit. */
	private static long beardCost(List<StructureStart> starts, TerrainAdjustment adj, int minY, int maxY) {
		long total = 0;
		int chunks = 0;
		double sink = 0;
		for (int cx = -15; cx <= 15; cx++) {
			for (int cz = -15; cz <= 15; cz++) {
				int x0 = cx << 4;
				int z0 = cz << 4;
				List<Beardifier.Rigid> rigids = new ArrayList<>();
				List<JigsawJunction> junctions = new ArrayList<>();
				BoundingBox area = null;
				for (StructureStart st : starts) {
					for (StructurePiece p : st.getPieces()) {
						BoundingBox b = p.getBoundingBox();
						if (b.maxX() < x0 - 12 || b.minX() > x0 + 27 || b.maxZ() < z0 - 12 || b.minZ() > z0 + 27) {
							continue;
						}
						int delta = p instanceof PoolElementStructurePiece pe ? pe.getGroundLevelDelta() : 0;
						rigids.add(new Beardifier.Rigid(b, adj, delta));
						if (p instanceof PoolElementStructurePiece pe) {
							junctions.addAll(pe.getJunctions());
						}
						area = area == null ? b : BoundingBox.encapsulating(area, b);
					}
				}
				if (area == null) {
					continue;
				}
				Beardifier beard = new Beardifier(rigids, junctions, area.inflatedBy(Beardifier.BEARD_KERNEL_RADIUS));
				long t = System.nanoTime();
				for (int x = 0; x <= 16; x += 4) {
					for (int z = 0; z <= 16; z += 4) {
						for (int y = minY; y <= maxY; y += 8) {
							sink += beard.sampleValue(SamplerContext.EMPTY_UNCACHED, x0 + x, y, z0 + z);
						}
					}
				}
				total += System.nanoTime() - t;
				chunks++;
			}
		}
		return chunks == 0 ? 0 : total / chunks / 1000 + (sink == 12345.678 ? 1 : 0);
	}
}
