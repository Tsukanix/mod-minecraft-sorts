package com.tsukanix.arcanum.ore;

import net.minecraft.core.BlockPos;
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
			if (p.getX() >> 4 == chunk.getPos().x() && p.getZ() >> 4 == chunk.getPos().z() && (chunk.getBlockState(p).is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) || chunk.getBlockState(p).is(BlockTags.STONE_ORE_REPLACEABLES))) {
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
