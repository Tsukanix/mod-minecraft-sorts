package com.tsukanix.arcanum.city;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Pose Hautaccord pendant la création d'un tronçon, juste avant les arbres et les structures. Au milieu de la ville, rien d'autre
 * n'est généré ; au bord, le jeu continue, puis on repasse sur la partie bâtie. Chaque tronçon ne touche que ses propres blocs :
 * l'ordre dans lequel ils sont créés ne change rien.
 */
public final class CityGen {
	/** Épaisseur pleine garantie sous les rues : une grotte ne perce jamais le pavé. */
	private static final int BED = 9;
	/** Au-delà, un arbre du sauvage ne peut plus déborder dans ce tronçon. */
	private static final int CALM = Hautaccord.RADIUS - 4;

	private CityGen() {
	}

	/** Avant la décoration. Rend vrai si ce tronçon est tout entier dans la ville : le jeu n'a plus rien à y ajouter. */
	public static boolean before(WorldGenLevel level, ChunkAccess chunk) {
		ChunkPos pos = chunk.getPos();
		if (!Hautaccord.exists() || level.getLevel().dimension() != Level.OVERWORLD || !Hautaccord.inside(nearest(pos.getMinBlockX()), nearest(pos.getMinBlockZ()), Hautaccord.SLOPE)) {
			return false;
		}
		ground(level, chunk);
		boolean built = build(level, chunk);
		int fx = Math.max(Math.abs(pos.getMinBlockX()), Math.abs(pos.getMaxBlockX()));
		int fz = Math.max(Math.abs(pos.getMinBlockZ()), Math.abs(pos.getMaxBlockZ()));
		return built && fx * fx + fz * fz < CALM * CALM;
	}

	/** Après la décoration d'un tronçon du bord : l'arbre qui a poussé dans la muraille disparaît. */
	public static void after(WorldGenLevel level, ChunkAccess chunk) {
		if (Hautaccord.exists() && level.getLevel().dimension() == Level.OVERWORLD && Hautaccord.inside(nearest(chunk.getPos().getMinBlockX()), nearest(chunk.getPos().getMinBlockZ()), 0)) {
			build(level, chunk);
		}
	}

	private static int nearest(int min) {
		return Math.clamp(0, min, min + 15);
	}

	/** Le terrain : fondations sous la ville, pente douce autour. */
	private static void ground(WorldGenLevel level, ChunkAccess chunk) {
		int street = Hautaccord.ground();
		int sea = level.getSeaLevel();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
			for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
				double d = Mth.length(x, z);
				if (d > Hautaccord.RADIUS + Hautaccord.SLOPE) {
					continue;
				}
				int floor = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
				int top = Math.max(floor, chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
				double t = Math.clamp((d - Hautaccord.RADIUS - 5) / (Hautaccord.SLOPE - 5), 0, 1);
				t = t * t * (3 - 2 * t);
				int want = (int) Math.round(street + (floor - street) * t);
				if (t > 0 && t < 1) { // un talus vivant, pas un cône
					want += (int) Math.round(Math.sin(x * 0.13 + z * 0.05) * Math.cos(z * 0.11 - x * 0.04) * 3 * Math.min(t, 1 - t) * 2);
				}
				BlockState skin = level.getBlockState(p.set(x, floor, z));
				boolean city = d <= Hautaccord.RADIUS + 0.5;
				if (city) {
					want = street;
				}
				for (int y = top; y > want; y--) {
					if (want >= sea || y > sea) {
						set(level, p.set(x, y, z), Blocks.AIR.defaultBlockState());
					}
				}
				boolean road = !city && road(x, z, d);
				for (int y = Math.min(want, Math.max(floor, want - 3)) - (city ? BED : 0); y <= want; y++) {
					// le dessus garde la terre du pays ; ce qui sort de l'eau devient de l'herbe
					BlockState s = y < want - 3 ? Blocks.STONE.defaultBlockState() : y < want ? Blocks.DIRT.defaultBlockState()
						: road ? ((x * 7 + z * 13 & 3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState()
						: wild(skin) && want == floor ? skin : skin.is(Blocks.SAND) || skin.is(Blocks.RED_SAND) ? skin : want < sea ? Blocks.SAND.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
					set(level, p.set(x, y, z), s);
				}
				for (int y = floor; y < want - 3 - (city ? BED : 0); y++) { // remblai jusqu'au fond de l'eau ou du ravin
					set(level, p.set(x, y, z), Blocks.STONE.defaultBlockState());
				}
			}
		}
	}

	private static boolean wild(BlockState skin) {
		return !skin.isAir() && skin.getFluidState().isEmpty();
	}

	/** Les onze rues continuent hors des portes, puis se perdent dans l'herbe. */
	private static boolean road(int x, int z, double d) {
		double a = Math.atan2(x, -z) / (Math.PI * 2) * 11;
		double off = Math.abs(Math.sin((a - Math.round(a)) / 11 * Math.PI * 2) * d);
		return off < 2.6 - (d - Hautaccord.RADIUS) * 0.02 + Math.sin(d * 0.35) * 0.5;
	}

	private static boolean build(WorldGenLevel level, ChunkAccess chunk) {
		CityBlocks city = CityBlocks.get();
		int[] cells = city.chunk(chunk.getPos().x(), chunk.getPos().z());
		if (cells == null) {
			return false;
		}
		int base = Hautaccord.ground() - city.ground;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int i = 0;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 0; y < city.height; y++, i++) {
					if (cells[i] != CityBlocks.OUTSIDE && y >= city.ground - 3) { // plus bas, ce sont les fondations
						set(level, p.set(chunk.getPos().getMinBlockX() + x, base + y, chunk.getPos().getMinBlockZ() + z), city.states[cells[i]]);
					}
				}
			}
		}
		return true;
	}

	private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
		if (level.getBlockState(p) != s) {
			level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** Pour les tests : la ville entière se lit-elle, et combien de tronçons a-t-elle ? */
	static int count() {
		int n = 0;
		for (int x = -20; x < 20; x++) {
			for (int z = -20; z < 20; z++) {
				n += CityBlocks.get().chunk(x, z) == null ? 0 : 1;
			}
		}
		Arcanum.LOGGER.info("Hautaccord : {} tronçons, {} états", n, CityBlocks.get().states.length);
		return n;
	}
}
