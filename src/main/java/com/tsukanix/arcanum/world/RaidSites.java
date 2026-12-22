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
