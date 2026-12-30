package com.tsukanix.arcanum.world;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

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

	/** Les raids qui ont un lieu. */
	public static Set<String> names() {
		return ALL.keySet();
	}

	/** Enregistre les onze lieux de raid et le bloc du sceau. */
	public static void init() {
		RaidSite.init();
		RaidSeal.init();
		ALL.put("colosseum", new Amphitheatre());
		ALL.put("citadel", new BrokenGate());
		ALL.put("forge", new Crater());
		ALL.put("world_trees", new HollowTree());
		ALL.put("cathedral", new Belfry());
		ALL.put("sky_isles", new BrokenBridge());
		ALL.put("necropolis", new StelePath());
		ALL.put("sand_temple", new BuriedGate());
		ALL.put("bridge", new StoneHand());
		ALL.put("library", new LoneDoor());
		ALL.put("battlefield", new BlackPlain());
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

	// ------------------------------------------------------------------ 9. la main de Brume Oster

	/** Une main de pierre géante sort du sol et porte un bout de pont. Quatre doigts debout, un pouce ; le sceau est au creux de la paume. */
	private static final class StoneHand extends Shape {
		private static final int PALM = 4;

		@Override
		public int radius() {
			return 21;
		}

		@Override
		public int height() {
			return 21;
		}

		@Override
		public BlockState under() {
			return Blocks.TUFF.defaultBlockState();
		}

		private static BlockState rock(int x, int h, int z) {
			return pick(noise(x, h, z), Blocks.TUFF, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF, Blocks.MOSSY_COBBLESTONE);
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			if (r > 20.5) {
				return null;
			}
			if (x == 0 && z == 0 && h == PALM + 1) {
				return seal("bridge");
			}
			// La paume, en cuvette, et un escalier pour y monter par le sud.
			double palm = Math.hypot(x / 9.5, z / 8.0);
			if (palm <= 1) {
				int top = PALM + (palm > 0.82 ? 2 : palm > 0.68 ? 1 : 0);
				if (Math.abs(x) <= 1 && z > 0) {
					top = PALM; // la brèche de l'entrée
				}
				if (h <= top) {
					return rock(x, h, z);
				}
			}
			if (Math.abs(x) <= 1 && z >= 7 && z <= 13) {
				int top = Math.max(0, PALM - (z - 7));
				if (h <= top) {
					return h == top && z > 7 ? step(Blocks.TUFF_BRICK_STAIRS, 0, -1) : rock(x, h, z);
				}
			}
			// Quatre doigts au nord, qui se referment en montant.
			for (int i = 0; i < 4; i++) {
				double fx = -7.5 + i * 5;
				int tall = 14 + (i == 1 || i == 2 ? 5 : i == 0 ? 0 : 2);
				double bend = h < 9 ? 0 : (h - 9) * (h - 9) * 0.055;
				double d = Math.hypot(x - fx * (1 - h * 0.012), z + 8.5 - bend);
				if (h <= tall && d <= (h % 6 == 5 ? 2.6 : 2.1)) {
					return h == tall && noise(x, 3, z) > 0.5 ? Blocks.MOSS_BLOCK.defaultBlockState() : rock(x, h, z);
				}
			}
			// Le pouce, à l'ouest.
			double lean = h * 0.35;
			if (h <= 11 && Math.hypot(x + 12.5 - lean * 0.6, z - 1 - lean * 0.2) <= 2.5) {
				return rock(x, h, z);
			}
			// Un bracelet de fer autour du poignet, et ses chaînes.
			if (h == 1 && Math.abs(palm - 1.12) < 0.09) {
				return Blocks.IRON_BLOCK.defaultBlockState();
			}
			// Le morceau de pont que la main tient encore, à l'est.
			if (x >= 8 && x <= 18 && Math.abs(z + 2) <= 3) {
				if (h == 9 && noise(x, 4, z) > (x - 8) * 0.05) {
					return pick(noise(x, h, z), Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS);
				}
				if (h == 10 && Math.abs(z + 2) == 3 && x % 2 == 0 && x < 16) {
					return Blocks.STONE_BRICK_WALL.defaultBlockState();
				}
				if (h < 9 && x >= 10 && x <= 13 && Math.abs(z + 2) <= 1) {
					return Blocks.STONE_BRICKS.defaultBlockState();
				}
			}
			if (h == 0) {
				return r < 16 + patch(x, z) * 4 ? pick(noise(x, 0, z), Blocks.TUFF, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COARSE_DIRT) : null;
			}
			return r < 14 ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 10. la porte seule

	/** Une porte debout, sans mur, au fond d'une crypte ouverte : des marches, des niches de livres, et le sceau à la place de la serrure. */
	private static final class LoneDoor extends Shape {
		@Override
		public int radius() {
			return 15;
		}

		@Override
		public int height() {
			return 13;
		}

		@Override
		public BlockState under() {
			return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
		}

		private static BlockState brick(int x, int h, int z) {
			return pick(noise(x, h, z), Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES);
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			if (r > 14.5) {
				return null;
			}
			if (x == 0 && z == 0 && h == 2) {
				return seal("library");
			}
			// L'estrade et ses deux marches.
			int step = Math.max(Math.abs(x), Math.abs(z + 2));
			if (h == 0) {
				return r < 11 + patch(x, z) * 3 || step < 9 ? brick(x, 0, z) : null;
			}
			if (h == 1 && step <= 5) {
				return z == 3 && Math.abs(x) <= 2 ? step(Blocks.DEEPSLATE_BRICK_STAIRS, 0, -1) : brick(x, 1, z);
			}
			// La porte : un cadre de chêne noir, deux battants de livres fermés.
			if (z == -3 && Math.abs(x) <= 3 && h >= 2 && h <= 10) {
				if (Math.abs(x) == 3 || h == 10) {
					return Blocks.DARK_OAK_LOG.defaultBlockState();
				}
				return h == 6 ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : x == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState();
			}
			if (z == -3 && h == 11 && Math.abs(x) <= 4) {
				return Blocks.DEEPSLATE_TILES.defaultBlockState();
			}
			// La crypte : un demi-cercle de murs brisés, avec des niches de livres.
			if (r > 10.5 && r <= 12.5 && z < 6) {
				double ruin = 4 + patch(x + 40, z) * 6 - Math.max(0, z) * 0.6;
				if (h <= ruin) {
					boolean niche = r < 11.5 && h >= 2 && h <= 4 && Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x))), 30) < 16;
					return niche ? h == 3 && noise(x, 9, z) > 0.75 ? Blocks.COBWEB.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState() : brick(x, h, z);
				}
			}
			for (int side = -1; side <= 1; side += 2) {
				if (x == side * 5 && z == 3 && h <= 4) {
					return h == 4 ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
				}
			}
			return r < 12 ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 11. la plaine noire

	/** Un cercle de terre brûlée où rien ne repousse, treize épées de pierre plantées autour du sceau. */
	private static final class BlackPlain extends Shape {
		@Override
		public int radius() {
			return 20;
		}

		@Override
		public int height() {
			return 10;
		}

		@Override
		public BlockState under() {
			return Blocks.BLACKSTONE.defaultBlockState();
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			if (x == 0 && z == 0 && h == 2) {
				return seal("battlefield");
			}
			if (h == 0) {
				return r < 15 + patch(x, z) * 5 ? pick(noise(x, 0, z), Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.TUFF) : null;
			}
			if (h == 1 && r <= 2.6) {
				return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
			}
			for (int i = 0; i < 13; i++) { // un par grand rêve gardé ; la place au sud est vide
				double a = Math.PI / 2 + (i + 1) * Math.PI * 2 / 14;
				int sx = (int) Math.round(Math.cos(a) * 11);
				int sz = (int) Math.round(Math.sin(a) * 11);
				int tall = 6 + i % 3;
				if (x == sx && z == sz && h <= tall) {
					return (h < tall - 2 ? Blocks.POLISHED_BLACKSTONE : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
				}
				if (h == tall - 2 && Math.abs(x - sx) + Math.abs(z - sz) == 1 && (Math.abs(sx) > Math.abs(sz) ? x == sx : z == sz)) {
					return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
				}
			}
			return r < 14 ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 8. la porte ensablée de Nadir Sol

	/** Une porte immense penchée dans une dune ; un grand œil de cuivre au-dessus du passage. Le sceau est au bout, sous le sable. */
	private static final class BuriedGate extends Shape {
		private static final int FRONT = -4;
		private static final int BACK = -9;

		@Override
		public int radius() {
			return 20;
		}

		@Override
		public int height() {
			return 19;
		}

		@Override
		public BlockState under() {
			return Blocks.SANDSTONE.defaultBlockState();
		}

		private static BlockState stone(int x, int h, int z) {
			return pick(noise(x, h, z), Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE);
		}

		/** Hauteur du sable : une dune derrière et à l'est, une cuvette devant la porte. */
		private static int dune(int x, int z) {
			double back = Math.max(0, 13 - Math.hypot((x - 7) * 0.75, z + 11)) * 0.95;
			double west = Math.max(0, 6 - Math.hypot(x + 13, z + 4)) * 0.7;
			return (int) (Math.max(back, west) + patch(x, z) * 1.6);
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			double r = Math.hypot(x, z);
			if (r > 19.5) {
				return null;
			}
			int a = Math.abs(x);
			// Le passage, sous la dune.
			if (a <= 2 && z >= BACK && z <= FRONT + 6 && h >= 1 && h <= 6) {
				if (x == 0 && z == BACK + 1 && h == 1) {
					return seal("sand_temple");
				}
				if (a == 2 && h == 3 && Math.floorMod(z, 3) == 0 && z < FRONT) {
					return Blocks.LANTERN.defaultBlockState();
				}
				return AIR;
			}
			// La façade : deux pylônes et un linteau.
			boolean front = z >= BACK - 1 && z <= FRONT;
			if (front) {
				int lean = h / 7; // les pylônes rentrent en montant
				int top = x > 0 ? 13 : 16 + (int) (noise(x, 5, z) * 2);
				if (a >= 3 && a <= 9 - lean && h <= top) {
					if (z == FRONT && h % 5 == 4) {
						return Blocks.CHISELED_SANDSTONE.defaultBlockState();
					}
					return z == FRONT && a == 6 && h > 1 && h < top - 1 ? Blocks.STRIPPED_ACACIA_WOOD.defaultBlockState() : stone(x, h, z);
				}
				if (a <= 2 && h >= 7 && h <= 13) {
					// L'œil : une amande de cuivre et d'or.
					if (z == FRONT && h >= 8 && h <= 12) {
						int e = a + Math.abs(h - 10) * 2;
						if (e == 0) {
							return Blocks.OBSIDIAN.defaultBlockState();
						}
						if (e <= 2) {
							return Blocks.GOLD_BLOCK.defaultBlockState();
						}
						return e <= 4 ? Blocks.QUARTZ_BLOCK.defaultBlockState() : stone(x, h, z);
					}
					return stone(x, h, z);
				}
			}
			int sand = dune(x, z);
			if (h == 0) {
				return a <= 3 && z > FRONT && z < 15 && noise(x, 0, z) > 0.3 ? stone(x, h, z) : r < 17 + patch(x, z) * 3 ? Blocks.SANDSTONE.defaultBlockState() : null;
			}
			if (h <= sand && r < 18) {
				return h == sand ? Blocks.SAND.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState();
			}
			// Quatre colonnes brisées le long de l'allée.
			if ((a == 6 || a == 7) && (z == 2 || z == 3 || z == 9 || z == 10)) {
				int top = 2 + (int) (noise(x > 0 ? 1 : 0, 3, z > 5 ? 1 : 0) * 6);
				if (h <= top) {
					return h == top ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
				}
			}
			return r < 15 || front ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 7. l'allée de stèles d'Hector Lys

	/** Une allée entre deux rangs de stèles ; au bout, une arche et une tombe ouverte et vide : la sienne. Le sceau est devant. */
	private static final class StelePath extends Shape {
		private static final int GRAVE = -12;

		@Override
		public int radius() {
			return 19;
		}

		@Override
		public int height() {
			return 14;
		}

		@Override
		public BlockState under() {
			return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		}

		private static BlockState dark(int x, int h, int z) {
			return pick(noise(x, h, z), Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_BRICKS);
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			int a = Math.abs(x);
			double r = Math.hypot(x, z);
			if (r > 18.5) {
				return null;
			}
			// L'arche, derrière la tombe.
			if (z == GRAVE - 3 && a <= 5) {
				double arc = Math.hypot(a, Math.max(0, h - 6));
				if (h <= 6 ? a >= 4 && h > 0 : arc >= 3.5 && arc < 5.6) {
					return dark(x, h, z);
				}
				if (h == 7 && x == 0) {
					return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
				}
				if (h == 8 && x == 0 || h == 9 && x == 0) {
					return Blocks.IRON_CHAIN.defaultBlockState();
				}
			}
			// La tombe ouverte.
			if (a <= 2 && Math.abs(z - GRAVE) <= 2) {
				boolean rim = a == 2 || Math.abs(z - GRAVE) == 2;
				return h == 0 ? rim ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.SOUL_SAND.defaultBlockState() : h == 1 && rim ? Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState() : AIR;
			}
			if (x == 0 && z == GRAVE + 5 && h == 1) {
				return seal("necropolis");
			}
			// Les stèles : cinq paires, chacune un peu différente ; de vieux feux entre elles.
			int row = Math.floorMod(z + 4, 5);
			if (z > GRAVE + 2 && z <= 15) {
				if ((a == 5 || a == 6) && row == 0) {
					int top = 3 + (int) (noise(x > 0 ? 1 : -1, 1, z) * 3);
					if (h > 0 && h <= top) {
						return h == top && a == 6 && top > 3 ? Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState() : dark(x, h, z);
					}
					if (h == top + 1 && a == 5) {
						return Blocks.SNOW.defaultBlockState();
					}
				}
				if (a == 4 && row == 0 && h == 1) {
					return noise(x, 2, z) > 0.5 ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
				}
			}
			if (h == 0) {
				double edge = patch(x, z);
				if (a <= 2) {
					return noise(x, 0, z) > 0.2 ? dark(x, h, z) : Blocks.SNOW_BLOCK.defaultBlockState();
				}
				return r < 15 + edge * 3 ? pick(noise(x, 0, z), Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.DEEPSLATE_BRICKS) : null;
			}
			return r < 14 || a <= 3 ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 6. le pont rompu de Corvin Hale

	/** Une tour, puis un pont très haut qui s'arrête net ; l'autre bout est resté debout tout seul. Le sceau est au bord du vide. */
	private static final class BrokenBridge extends Shape {
		private static final int DECK = 14;
		private static final int TOWER = -14;
		private static final int HALF = 3;
		/** Dernier bloc sûr du tablier. */
		private static final int END = 5;

		@Override
		public int radius() {
			return 21;
		}

		@Override
		public int height() {
			return 24;
		}

		@Override
		public int slope() {
			return 11;
		}

		@Override
		public BlockState under() {
			return Blocks.STONE_BRICKS.defaultBlockState();
		}

		private static BlockState wall(int x, int h, int z) {
			return pick(noise(x, h, z), Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS, h < 6 ? Blocks.MOSSY_STONE_BRICKS : Blocks.TUFF_BRICKS);
		}

		/** Place d'une case dans l'escalier qui tourne, de 0 à 15 depuis le coin de la porte ; -1 au milieu. */
		private static int turn(int x, int z) {
			if (Math.max(Math.abs(x), Math.abs(z)) != 2) {
				return -1;
			}
			return z == -2 ? x + 2 : x == 2 ? z + 6 : z == 2 ? 10 - x : 14 - z;
		}

		private static @Nullable BlockState tower(int x, int h, int z) {
			int d = Math.max(Math.abs(x), Math.abs(z));
			if (d == HALF) {
				boolean door = z == -HALF && x == -2 && h >= 1 && h <= 3;
				boolean out = z == HALF && Math.abs(x) <= 1 && h > DECK;
				boolean slit = Math.min(Math.abs(x), Math.abs(z)) == 0 && h % 5 == 3 && h < DECK;
				if (door || slit || out) {
					return AIR;
				}
				if (h <= DECK) {
					return wall(x, h, z);
				}
				return h == DECK + 1 || h == DECK + 2 && (x + z & 1) == 0 ? wall(x, h, z) : AIR;
			}
			int k = turn(x, z);
			if (k < 0) {
				return h <= DECK ? wall(x, h, z) : h == DECK + 1 && x == 0 && z == 0 ? Blocks.LANTERN.defaultBlockState() : AIR;
			}
			for (int step = k; step <= 26; step += 16) {
				if (h == 1 + step / 2) {
					return Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,
						step % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
				}
			}
			return h == 0 || h == DECK && k > 10 ? wall(x, h, z) : AIR;
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			if (Math.abs(x) <= HALF && Math.abs(z - TOWER) <= HALF) {
				return h <= DECK + 3 ? tower(x, h, z - TOWER) : null;
			}
			int a = Math.abs(x);
			// Les deux piles : l'une sous le pont, l'autre de l'autre côté du trou.
			boolean near = a <= 2 && Math.abs(z + 2) <= 1;
			boolean far = a <= 2 && Math.abs(z - 16) <= 2;
			if ((near || far) && h < DECK) {
				return wall(x, h, z);
			}
			if (a > 3 || z <= TOWER + HALF) {
				return h == 0 && Math.hypot(x, z) < 19 && noise(x, 7, z) > 0.93 ? wall(x, h, z) : null;
			}
			double broken = noise(x, 3, z);
			boolean deck = z <= END + (int) (broken * 3) || z >= 13 - (int) (broken * 3) && z <= 19;
			if (!deck) {
				return null;
			}
			// L'arche sous le tablier : plus épaisse près des piles.
			double span = z < -3 ? Math.abs(z + 7) / 4.0 : z < 10 ? Math.max(0, 1 - (z + 1) / 7.0) : Math.max(0, 1 - Math.abs(z - 16) / 4.0);
			int thick = 1 + (int) Math.round(span * span * 4);
			if (h > DECK - thick && h <= DECK && a <= 2) {
				return wall(x, h, z);
			}
			if (h == DECK && a == 3) {
				return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
			}
			if (h == DECK + 1) {
				if (x == 0 && z == END - 2) {
					return seal("sky_isles");
				}
				if (a == 3) {
					return z % 4 == 0 ? wall(x, h, z) : Blocks.STONE_BRICK_WALL.defaultBlockState();
				}
			}
			if (h == DECK + 2 && a == 3 && z % 4 == 0) {
				return z % 8 == 0 ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState();
			}
			return h > DECK && h <= DECK + 4 ? AIR : null;
		}
	}

	// ------------------------------------------------------------------ 5. le clocher de Sébille Morn

	/** Un clocher seul au milieu d'un étang rond : le reste de l'église est dessous. Un gué mène à la porte, au sud. */
	private static final class Belfry extends Shape {
		private static final int POND = 17;
		private static final int HALF = 4;
		private static final int BELLS = 19;

		@Override
		public int radius() {
			return 20;
		}

		@Override
		public int height() {
			return 40;
		}

		@Override
		public BlockState under() {
			return Blocks.DARK_PRISMARINE.defaultBlockState();
		}

		private static BlockState wall(int x, int h, int z) {
			double n = noise(x, h, z) + (h < 6 ? 0.2 : 0);
			return (n > 0.75 ? Blocks.PRISMARINE : n > 0.2 ? Blocks.PRISMARINE_BRICKS : Blocks.DARK_PRISMARINE).defaultBlockState();
		}

		@Override
		public @Nullable BlockState at(int x, int h, int z) {
			int d = Math.max(Math.abs(x), Math.abs(z));
			int side = Math.min(Math.abs(x), Math.abs(z));
			double r = Math.hypot(x, z);
			if (d <= HALF && h <= BELLS + 6) {
				boolean corner = side >= HALF - 1;
				if (d == HALF) {
					boolean door = z == HALF && Math.abs(x) <= 1 && h >= 1 && h <= (x == 0 ? 5 : 4);
					boolean arch = h > BELLS && h <= BELLS + (side == 0 ? 5 : side == 1 ? 4 : 3) && side <= 2;
					boolean slit = side == 0 && (h - 8) % 5 < 3 && h >= 8 && h < BELLS - 1;
					if (door || arch) {
						return AIR;
					}
					return slit ? Blocks.STAINED_GLASS_PANE.cyan().defaultBlockState() : corner || h == BELLS || h == BELLS + 6 ? Blocks.DARK_PRISMARINE.defaultBlockState() : wall(x, h, z);
				}
				if (h == 0) {
					return Blocks.PRISMARINE_BRICKS.defaultBlockState();
				}
				if (h == 1 && x == 0 && z == 0) {
					return seal("cathedral");
				}
				if (h == 1 && r < 1.6) {
					return Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState();
				}
				if (h == BELLS || h == BELLS + 6) {
					return Blocks.DARK_PRISMARINE.defaultBlockState();
				}
				if (h == BELLS + 5 && x == 0 && z == 0) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				return h == BELLS - 1 && r < 1 || h == 6 && d == HALF - 1 && side == HALF - 1 ? Blocks.SEA_LANTERN.defaultBlockState() : AIR;
			}
			// La flèche.
			int roof = h - BELLS - 7;
			if (roof >= 0 && roof <= 12) {
				double w = HALF + 0.6 - roof * 0.38;
				if (d <= w) {
					return (noise(x, h, z) > 0.85 ? Blocks.COPPER_BLOCK.waxed().oxidized() : Blocks.CUT_COPPER.waxed().oxidized()).defaultBlockState();
				}
				return d <= HALF ? AIR : null;
			}
			if (h == BELLS + 20 && d == 0) {
				return Blocks.LIGHTNING_ROD.waxed().oxidized().defaultBlockState();
			}
			// L'étang, ses bords, le gué et des restes de murs qui dépassent.
			double shore = POND + patch(x, z) * 2 - 1;
			boolean ford = z > HALF && Math.abs(x) <= 1;
			if (r > shore + 1.6) {
				return null;
			}
			boolean ruin = z < -6 && Math.abs(x) == 6 && Math.floorMod(z, 4) == 0 || z == -14 && Math.abs(x) <= 6 && x % 3 == 0;
			if (ruin) {
				int top = 3 + (int) (noise(x, 1, z) * 5);
				return h <= top ? wall(x, h, z) : AIR;
			}
			if (h == 0) {
				if (r > shore) {
					return pick(noise(x, 0, z), Blocks.MOSS_BLOCK, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.PRISMARINE);
				}
				return ford && noise(x, 2, z) > 0.12 ? pick(noise(x, 4, z), Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.MOSSY_STONE_BRICKS) : Blocks.WATER.defaultBlockState();
			}
			return h == 1 && r < shore && !ford && noise(x, 5, z) > 0.94 ? Blocks.LILY_PAD.defaultBlockState() : AIR;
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
				.setValue(LeavesBlock.PERSISTENT, true);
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
				return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
			}
			if (x == 5 && z == -3 && h == 1) {
				return Blocks.SMITHING_TABLE.defaultBlockState();
			}
			if (x == -6 && z == 1 && h == 1) {
				return Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.EAST);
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
