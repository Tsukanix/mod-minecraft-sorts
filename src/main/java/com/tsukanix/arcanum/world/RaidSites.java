package com.tsukanix.arcanum.world;

import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Le dessin des lieux de raid : une petite ruine qui annonce la carte et son gardien. */
public final class RaidSites {
	/** Un dessin : le bloc à cette place, l'air pour dégager, null pour laisser le terrain. {@code h} = 0 est le sol. */
	public abstract static class Shape {
		public abstract int radius();

		public abstract int height();

		/** Pente acceptée : écart entre la hauteur moyenne et le point le plus bas. */
		public int slope() {
			return 7;
		}

		/** Bloc des fondations. */
		public abstract BlockState under();

		public abstract @Nullable BlockState at(int x, int h, int z);
	}

	private static final Map<String, Shape> ALL = new HashMap<>();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private RaidSites() {
	}

	public static @Nullable Shape of(String raid) {
		return ALL.get(raid);
	}

	public static void init() {
		RaidSite.init();
		RaidSeal.init();
		ALL.put("colosseum", new Amphitheatre());
		ALL.put("citadel", new BrokenGate());
		ALL.put("forge", new Crater());
		ALL.put("world_trees", new HollowTree());
	}

	// ------------------------------------------------------------------ outils de dessin

	/** Hasard fixe d'une place, de 0 à 1. */
	private static double noise(int x, int h, int z) {
		int n = x * 73856093 ^ h * 19349663 ^ z * 83492791;
		n = (n ^ n >>> 13) * 1274126177;
		return ((n ^ n >>> 16) & 0xFFFF) / 65536.0;
	}

	/** Hasard doux, par taches d'environ 4 blocs. */
	private static double patch(int x, int z) {
		int gx = Math.floorDiv(x, 4);
		int gz = Math.floorDiv(z, 4);
		double fx = (x - gx * 4) / 4.0;
		double fz = (z - gz * 4) / 4.0;
		double a = noise(gx, 7, gz) * (1 - fx) + noise(gx + 1, 7, gz) * fx;
		double b = noise(gx, 7, gz + 1) * (1 - fx) + noise(gx + 1, 7, gz + 1) * fx;
		return a * (1 - fz) + b * fz;
	}

	private static BlockState pick(double n, Block... blocks) {
		return blocks[(int) (n * blocks.length)].defaultBlockState();
	}

	/** Une marche dont le dos regarde vers l'extérieur. */
	private static BlockState step(Block stair, int x, int z) {
		Direction out = Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
		return stair.defaultBlockState().setValue(StairBlock.FACING, out);
	}

	private static BlockState seal(String raid) {
		return RaidSeal.of(raid);
	}

	// ------------------------------------------------------------------ 1. l'amphithéâtre du Champion

	private static final class Amphitheatre extends Shape {
		private static final int SAND = 9;
		private static final int EDGE = 20;

		@Override
		public int radius() {
			return 22;
		}

		@Override
		public int height() {
			return 15;
		}

		@Override
		public BlockState under() {
			return Blocks.SANDSTONE.defaultBlockState();
		}

		@Override
		public BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			if (r > EDGE + 0.5) {
				return null;
			}
			if (r < 2.5) { // le socle du sceau
				if (h == 0) {
					return Blocks.CUT_SANDSTONE.defaultBlockState();
				}
				if (h == 1) {
					return x == 0 && z == 0 ? seal("colosseum") : r < 1.5 ? Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState() : AIR;
				}
				return AIR;
			}
			if (r < SAND + 0.5) {
				if (h == 0) {
					boolean ring = Math.abs(r - 6) < 0.5;
					return ring ? Blocks.DYED_TERRACOTTA.orange().defaultBlockState() : patch(x, z) > 0.62 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
				}
				return h == 1 && noise(x, 3, z) > 0.985 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : AIR;
			}
			// L'entrée, au sud, et une brèche où les gradins se sont effondrés.
			if (z > 0 && Math.abs(x) <= 2) {
				return h == 0 ? pick(noise(x, 0, z), Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE)
					: h >= 5 && h <= 6 && r > EDGE - 2 ? Blocks.CUT_SANDSTONE.defaultBlockState() : AIR;
			}
			double angle = Math.toDegrees(Math.atan2(z, x));
			double ruin = Math.clamp((38 - Math.abs(angle - 160)) / 38, 0, 1) * 7 + patch(x, z) * 2.4 - 0.9;
			int seat = 1 + (int) ((r - SAND) / 2);
			boolean riser = (int) (r - SAND) % 2 == 0;
			int top = (int) Math.max(0, Math.min(seat, seat + 1 - ruin));
			if (r > EDGE - 1) { // le mur du haut et ses colonnes
				int turn = (int) Math.floorMod(Math.round(angle), 30L);
				boolean pillar = turn < 4;
				int wall = (int) (pillar ? 13 - ruin * 2 - noise((int) Math.round(angle / 30), 1, 0) * 4 : 8 - ruin * 1.4);
				if (h <= wall) {
					return h == wall && pillar ? Blocks.CHISELED_SANDSTONE.defaultBlockState()
						: pillar ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : pick(noise(x, h, z), Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE);
				}
				return AIR;
			}
			if (h < top) {
				return h == top - 1 && noise(x, h, z) > 0.8 ? Blocks.CUT_SANDSTONE.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState();
			}
			if (h == top) {
				if (ruin > 1.6 && noise(x, h, z) > 0.6) {
					return h == 0 ? Blocks.SANDSTONE.defaultBlockState() : AIR;
				}
				return riser && h > 0 ? step(noise(x, h, z) > 0.75 ? Blocks.SANDSTONE_STAIRS : Blocks.SMOOTH_SANDSTONE_STAIRS, x, z) : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
			}
			return h == top + 1 && ruin > 2.5 && noise(x, 9, z) > 0.9 ? Blocks.SANDSTONE_WALL.defaultBlockState() : AIR;
		}
	}

	// ------------------------------------------------------------------ 4. l'arbre creux de Liriane Aube

	/** Un arbre immense, visible de loin, creux et ouvert au sud ; le sceau est dans le tronc, éclairé par des baies. */
	private static final class HollowTree extends Shape {
		private static final int TRUNK = 26;

		@Override
		public int radius() {
			return 19;
		}

		@Override
		public int height() {
			return 42;
		}

		@Override
		public int slope() {
			return 9;
		}

		@Override
		public BlockState under() {
			return Blocks.ROOTED_DIRT.defaultBlockState();
		}

		private static BlockState leaves(double n) {
			return (n > 0.82 ? Blocks.FLOWERING_AZALEA_LEAVES : n > 0.6 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
				.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
		}

		@Override
		public BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			double angle = Math.atan2(z, x);
			// Le tronc : large au pied, plissé, avec cinq grosses racines.
			double fold = Math.sin(angle * 5 + 0.6) * 0.5 + 0.5;
			double out = 6.2 + 2.2 * Math.exp(-h / 3.0) - Math.max(0, h - 14) * 0.13 + fold * (0.8 + 7 * Math.exp(-h / 1.6));
			double in = h > 17 ? 0 : 4.6 - Math.max(0, h - 11) * 0.7;
			boolean door = z > 0 && Math.abs(x) <= 1 + (h < 4 ? 1 : 0) && h >= 1 && h <= 6;
			if (h <= TRUNK && r <= out) {
				if (r < in) {
					if (h == 0) {
						return r < 1.6 ? Blocks.STRIPPED_OAK_WOOD.defaultBlockState() : pick(noise(x, 0, z), Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK, Blocks.PODZOL);
					}
					if (h == 1 && x == 0 && z == 0) {
						return seal("world_trees");
					}
					if (h == 1 && r < 1.6) {
						return Blocks.OAK_SLAB.defaultBlockState();
					}
					if (h == 1 && noise(x, 1, z) > 0.8) {
						return Blocks.MOSS_CARPET.defaultBlockState();
					}
					return r > in - 1.1 && h > 3 && noise(x, h, z) > 0.95 ? Blocks.SHROOMLIGHT.defaultBlockState() : AIR;
				}
				if (door) {
					return AIR;
				}
				if (h == 0) {
					return Blocks.ROOTED_DIRT.defaultBlockState();
				}
				return r > out - 1 && h < 9 && patch(x + h, z) > 0.62 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.OAK_WOOD.defaultBlockState();
			}
			// Les branches, puis le feuillage en gros nuages.
			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3 + 0.4;
				double len = 7 + (i * 5 % 4);
				double up = 25 + (i * 7 % 5);
				double cx = Math.cos(a) * len;
				double cz = Math.sin(a) * len;
				double along = Math.clamp((x * Math.cos(a) + z * Math.sin(a)) / len, 0, 1);
				if (Math.hypot(Math.hypot(x - cx * along, z - cz * along), h - (19 + (up - 19) * along)) < 1.3) {
					return Blocks.OAK_WOOD.defaultBlockState();
				}
				double cloud = Math.hypot(Math.hypot(x - cx, z - cz), (h - up - 1) * 1.5);
				if (cloud < 7 + noise(x, h, z) * 1.4 - 0.7) {
					return leaves(noise(x + 9, h, z));
				}
			}
			if (Math.hypot(r, (h - 33) * 1.25) < 9.5 + noise(x, h, z) * 1.4 - 0.7) {
				return leaves(noise(x + 9, h, z));
			}
			if (door && r < 13 && h <= 4) {
				return AIR;
			}
			return null;
		}
	}

	// ------------------------------------------------------------------ 3. le cratère habité d'Ildric Vane

	/** Un petit cône noir ouvert au sud ; dedans, une forge abandonnée au-dessus d'une cheminée qui fume encore. */
	private static final class Crater extends Shape {
		@Override
		public int radius() {
			return 21;
		}

		@Override
		public int height() {
			return 17;
		}

		@Override
		public int slope() {
			return 9;
		}

		@Override
		public BlockState under() {
			return Blocks.BLACKSTONE.defaultBlockState();
		}

		private static BlockState rock(int x, int h, int z) {
			double n = noise(x, h, z);
			double p = patch(x + h * 2, z - h);
			double vein = Math.abs(Math.sin(Math.atan2(z, x) * 4 + h * 0.16 + p * 1.6)); // des coulées qui descendent du bord
			return vein < 0.2 && h > 1 && n > 0.12 ? Blocks.MAGMA_BLOCK.defaultBlockState()
				: p > 0.5 ? pick(n, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.GILDED_BLACKSTONE, Blocks.BLACKSTONE)
				: pick(n, Blocks.BASALT, Blocks.TUFF, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.TUFF);
		}

		@Override
		public BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z) + patch(x, z) * 2.2 - 1.1;
			if (r > 20) {
				return null;
			}
			boolean pass = z > 0 && Math.abs(x + Math.sin(z * 0.4) * 1.5) < 3; // le chemin
			if (r >= 10 && !(pass && z > 7)) { // le cône : il monte jusqu'à la lèvre, puis retombe dedans
				double top = r > 12.5 ? (20 - r) * 1.75 : 13.1 - (12.5 - r) * 2.2;
				top += patch(x * 2, z * 2) * 3 - 1.5;
				return h == 0 || h <= top ? h <= top - 2 && r < 14 && noise(x, h, z) > 0.97 ? Blocks.SHROOMLIGHT.defaultBlockState() : rock(x, h, z) : AIR;
			}
			if (r >= 10) {
				return h == 0 ? pick(noise(x, 0, z), Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.COARSE_DIRT, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) : AIR;
			}
			if (h == 0) {
				double d = Math.hypot(x, z);
				return d < 2.6 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Math.hypot(x, z + 7) < 1.6 ? Blocks.MAGMA_BLOCK.defaultBlockState()
					: pick(noise(x, 0, z), Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BASALT);
			}
			if (x == 0 && z == 0) {
				return h == 1 ? seal("forge") : AIR;
			}
			if (h == 1 && Math.hypot(x, z) < 1.6) {
				return Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();
			}
			// La cheminée, au nord : un foyer ouvert et son conduit, plus haut que la lèvre.
			int cx = Math.abs(x);
			int cz = Math.abs(z + 7);
			if (cx <= 2 && cz <= 2) {
				boolean wall = cx == 2 || cz == 2;
				if (h <= 3) {
					if (z == -5 && cx <= 1) {
						return AIR;
					}
					return wall ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : h == 1 && cx == 0 && cz == 0 ? Blocks.CAMPFIRE.defaultBlockState() : AIR;
				}
				if (h <= 5) {
					return wall ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : AIR;
				}
				int end = 16 - (int) (noise(x, 1, z) * 3);
				return cx + cz == 1 || cx == 1 && cz == 1 ? h <= end ? Blocks.BRICKS.defaultBlockState() : AIR : AIR;
			}
			// L'atelier : enclume, bac de trempe, établi, lit, et un auvent de bois rouge.
			if (x == -4 && z == -3 && h == 1) {
				return Blocks.DAMAGED_ANVIL.defaultBlockState();
			}
			if (x == 4 && z == -4 && h == 1) {
				return Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3);
			}
			if (x == 5 && z == -3 && h == 1) {
				return Blocks.SMITHING_TABLE.defaultBlockState();
			}
			if (x == -6 && z == 1 && h == 1) {
				return Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.EAST);
			}
			if (x == -6 && z == 2 && h <= 2 || x == -6 && z == 3 && h == 1) {
				return Blocks.HAY_BLOCK.defaultBlockState();
			}
			if (x >= 4 && x <= 8 && z >= -1 && z <= 4) {
				if ((x == 4 || x == 8) && (z == -1 || z == 4) && h <= 3) {
					return Blocks.ACACIA_FENCE.defaultBlockState();
				}
				if (h == 4) {
					return noise(x, 4, z) > 0.2 ? Blocks.ACACIA_SLAB.defaultBlockState() : AIR;
				}
				if (h == 3 && x == 6 && z == 1) {
					return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
				}
				if (h == 1 && x == 7 && z >= 1 && z <= 3) {
					return z == 3 ? Blocks.CRAFTING_TABLE.defaultBlockState() : Blocks.ACACIA_SLAB.defaultBlockState();
				}
			}
			return AIR;
		}
	}

	// ------------------------------------------------------------------ 2. la porte brisée d'Odon Brack

	private static final class BrokenGate extends Shape {
		@Override
		public int radius() {
			return 19;
		}

		@Override
		public int height() {
			return 23;
		}

		@Override
		public int slope() {
			return 12; // en montagne
		}

		@Override
		public BlockState under() {
			return Blocks.COBBLESTONE.defaultBlockState();
		}

		private static BlockState stone(int x, int h, int z) {
			double n = noise(x, h, z);
			return h < 3 + patch(x, z) * 4 && n > 0.45 ? pick(n, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS)
				: n > 0.86 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : n < 0.1 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
		}

		@Override
		public BlockState at(int x, int h, int z) {
			if (Math.hypot(x, z) > 18.6) {
				return null;
			}
			int ax = Math.abs(x);
			// La cour, derrière la porte : le sceau est sous l'ancien mât.
			if (z > 1 && Math.hypot(x, z - 9) < 8.6 || ax <= 3 && z > -14 && z <= 3) {
				double d = Math.hypot(x, z - 9);
				if (h == 0) {
					return d < 2.6 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : pick(noise(x, 0, z), Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE);
				}
				if (h == 1 && d < 0.5) {
					return seal("citadel");
				}
				if (h == 1 && d > 0.5 && d < 1.6) {
					return Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState();
				}
			}
			BlockState tower = tower(x + 9, h, z, 21, 0);
			if (tower == null) {
				tower = tower(x - 9, h, z, 12, 1); // la tour de l'est est tombée
			}
			if (tower != null) {
				return tower;
			}
			if (ax <= 5 && z >= -2 && z <= 1) { // le corps de porte
				int arch = ax <= 1 ? 8 : ax == 2 ? 7 : ax == 3 ? 6 : 0;
				int top = 13 - (int) Math.max(0, (x + 3) * 0.8 + patch(x, 5) * 3 - 1.5);
				if (ax <= 3 && h <= arch) {
					if (h == 0) {
						return Blocks.STONE_BRICKS.defaultBlockState();
					}
					if (z == 0 && x < -1 && h <= arch - 1 && noise(x, h, 2) < 0.9) { // un battant tient encore
						return h == 2 || h == 5 ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState();
					}
					return h == arch && ax == 3 && z == -2 ? Blocks.STONE_BRICK_WALL.defaultBlockState() : AIR;
				}
				if (h <= top) {
					return h == top && (x & 1) == 0 && x < 0 ? Blocks.STONE_BRICK_WALL.defaultBlockState() : stone(x, h, z);
				}
				return AIR;
			}
			// Gravats de la tour tombée, et le bélier abandonné devant la porte.
			double heap = 5 - Math.hypot(x - 11, (z - 8) * 0.8) + patch(x, z) * 2;
			if (heap > 0 && x > 6) {
				return h <= heap * 0.8 ? pick(noise(x, h, z), Blocks.COBBLESTONE, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.MOSSY_COBBLESTONE) : AIR;
			}
			if (z >= -13 && z <= -5 && ax <= 2) {
				if (h == 3 && x == 0) {
					return z == -5 ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
				}
				if (ax == 2 && (z == -7 || z == -12)) {
					return h == 0 ? Blocks.COBBLESTONE.defaultBlockState() : h <= 4 ? Blocks.SPRUCE_FENCE.defaultBlockState() : h == 5 ? Blocks.SPRUCE_SLAB.defaultBlockState() : AIR;
				}
				if (h == 5 && noise(x, 5, z) < 0.75) {
					return Blocks.SPRUCE_SLAB.defaultBlockState();
				}
			}
			if (h == 0) {
				return null;
			}
			return z > -14 && ax <= 4 || Math.hypot(x, z - 9) < 9 ? AIR : null;
		}

		/** Une tour ronde de rayon 4, creuse ; {@code cut} : elle est tranchée en biais. */
		private static @Nullable BlockState tower(int x, int h, int z, int top, int cut) {
			double r = Math.hypot(x, z);
			if (r > 4.6) {
				return null;
			}
			int end = top - (int) (cut * ((x + z) * 0.9 + patch(x, z) * 3)) - (cut == 0 ? 0 : 1);
			if (h > end) {
				return AIR;
			}
			if (r > 3.3) {
				boolean slit = (h % 6 == 4 || h % 6 == 5) && (x == 0 || z == 0) && h > 3;
				if (cut == 0 && h >= end) {
					return (x + z & 1) == 0 ? stone(x, h, z) : AIR; // créneaux
				}
				return slit ? AIR : stone(x + 40, h, z);
			}
			if (h == 0 || h % 6 == 0 && noise(x, h, z) < 0.8 || cut == 0 && h == end - 2) {
				return h == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
			}
			if (h % 6 == 5 && x == 0 && z == 0 && h < end - 2) {
				return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			}
			return AIR;
		}
	}
}
