package com.tsukanix.arcanum.ore;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.tags.BiomeTags;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Où dorment les minerais. Posés à la fin de la création d'un tronçon, dans ce tronçon seulement : l'ordre de création ne change rien,
 * et un tronçon déjà créé ne change jamais.
 */
public final class OreVeins {
	/** Essais par tronçon pour trouver de la lave ; la plupart tombent dans la pierre et ne coûtent rien. */
	private static final int LAVA_TRIES = 90;
	/** Filons au plus par tronçon. */
	private static final int FORGE_HEARTS = 2;

	private OreVeins() {
	}

	/** Remplit ce tronçon. */
	public static void fill(WorldGenLevel level, ChunkAccess chunk) {
		if (level.getLevel().dimension() != Level.OVERWORLD) {
			return;
		}
		RandomSource random = RandomSource.create(level.getSeed() ^ chunk.getPos().x() * 341873128712L ^ chunk.getPos().z() * 132897987541L ^ 0x0F0E);
		forgeHearts(level, chunk, random);
		for (Bed bed : BEDS) {
			if (random.nextFloat() < bed.chance) {
				bed(level, chunk, bed, random);
			}
		}
	}

	/** Le terrain d'un minerai : ses pays, ses hauteurs, la taille des filons, et combien de tronçons en ont un. */
	private record Bed(WorldOre ore, Predicate<Holder<Biome>> land, int low, int high, int size, float chance, boolean open) {
	}

	private static final int BED_TRIES = 12;
	private static final List<Bed> BEDS = List.of(
		new Bed(WorldOre.FEAST_AMBER, b -> b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(BiomeTags.IS_SAVANNA), 20, 62, 4, 0.9F, false),
		new Bed(WorldOre.WATCHSTONE, b -> b.is(BiomeTags.IS_MOUNTAIN), 85, 190, 4, 0.9F, false),
		new Bed(WorldOre.SAPSTONE, b -> b.is(BiomeTags.IS_FOREST) && !b.is(Biomes.DARK_FOREST) || b.is(BiomeTags.IS_JUNGLE), 25, 62, 4, 0.7F, false),
		new Bed(WorldOre.TIDE_PEARL, b -> b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER), 0, 0, 2, 0.35F, false),
		new Bed(WorldOre.PLUMESTONE, b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL), 95, 220, 3, 0.9F, true),
		new Bed(WorldOre.VIGIL_TEAR, b -> b.value().getBaseTemperature() < 0.15F && !b.is(BiomeTags.IS_OCEAN), 30, 110, 4, 0.8F, false),
		new Bed(WorldOre.NOON_GLASS, b -> b.is(Biomes.DESERT) || b.is(BiomeTags.IS_BADLANDS), 30, 66, 4, 0.9F, false),
		new Bed(WorldOre.GIANT_BONE, b -> b.is(BiomeTags.IS_HILL) || b.is(Biomes.WINDSWEPT_HILLS), 45, 110, 14, 0.3F, false),
		new Bed(WorldOre.HARD_INK, b -> b.is(Biomes.DARK_FOREST) || b.is(Biomes.PALE_GARDEN) || b.is(Biomes.SWAMP), 10, 62, 4, 0.9F, false),
		new Bed(WorldOre.CINDER_IRON, b -> b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(Biomes.MEADOW), 2, 45, 4, 0.8F, false));

	/** Un seul filon par tronçon : on essaie quelques places, et la première qui tient suffit. */
	private static void bed(WorldGenLevel level, ChunkAccess chunk, Bed bed, RandomSource random) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = 0; i < BED_TRIES; i++) {
			int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
			int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
			int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
			boolean sea = bed.high == 0;
			int y = sea ? floor : bed.open ? floor - random.nextInt(3) : bed.low + random.nextInt(bed.high - bed.low);
			p.set(x, y, z);
			if (y > floor || bed.open && (y < bed.low || y > bed.high) || sea && y > level.getSeaLevel() - 4 || !bed.land.test(level.getBiome(p))) {
				continue;
			}
			if (sea && !chunk.getBlockState(p).isAir() && chunk.getBlockState(p).getFluidState().isEmpty()) {
				level.setBlock(p, bed.ore.ore().defaultBlockState(), Block.UPDATE_CLIENTS); // une perle posée au fond, dans le sable ou le gravier
				return;
			}
			if (vein(level, chunk, p.immutable(), bed.ore.ore(), bed.size, random) > 0) {
				return;
			}
		}
	}

	/** Cœur de forge : en profondeur, dans la paroi qui touche la lave. On le voit luire de l'autre bord. */
	private static void forgeHearts(WorldGenLevel level, ChunkAccess chunk, RandomSource random) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int left = FORGE_HEARTS;
		int bottom = level.getMinY() + 3;
		for (int i = 0; i < LAVA_TRIES && left > 0; i++) {
			// une fois sur deux tout en bas, où la lave s'étale ; sinon n'importe où sous la couche 0
			p.set(chunk.getPos().getMinBlockX() + random.nextInt(16), bottom + random.nextInt(i % 2 == 0 ? 10 : -bottom), chunk.getPos().getMinBlockZ() + random.nextInt(16));
			if (!chunk.getBlockState(p).is(Blocks.LAVA)) {
				continue;
			}
			Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
			for (int step = 0; step < 6 && chunk.getBlockState(p).is(Blocks.LAVA); step++) {
				p.move(way);
				if (p.getX() >> 4 != chunk.getPos().x() || p.getZ() >> 4 != chunk.getPos().z()) {
					break;
				}
			}
			p.move(Direction.UP, random.nextInt(2)); // au ras de la lave ou juste au-dessus
			if (vein(level, chunk, p.immutable(), WorldOre.FORGE_HEART.ore(), 2 + random.nextInt(3), random) > 0) {
				left--;
			}
		}
	}

	/** Un petit filon qui serpente dans la roche. Rend le nombre de blocs posés. */
	private static int vein(WorldGenLevel level, ChunkAccess chunk, BlockPos from, Block ore, int size, RandomSource random) {
		BlockPos p = from;
		int placed = 0;
		for (int i = 0; i < size * 3 && placed < size; i++) {
			if (p.getX() >> 4 == chunk.getPos().x() && p.getZ() >> 4 == chunk.getPos().z() && (chunk.getBlockState(p).is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) || chunk.getBlockState(p).is(BlockTags.STONE_ORE_REPLACEABLES) || chunk.getBlockState(p).is(Blocks.SANDSTONE) || chunk.getBlockState(p).is(Blocks.TERRACOTTA))) {
				level.setBlock(p, ore.defaultBlockState(), Block.UPDATE_CLIENTS);
				placed++;
			} else if (i == 0) {
				return 0; // pas dans la paroi : on n'accroche rien dans le vide
			}
			p = p.relative(Direction.getRandom(random));
		}
		return placed;
	}
}
