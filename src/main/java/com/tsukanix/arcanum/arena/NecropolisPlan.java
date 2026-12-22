package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;

/**
 * La Nécropole gelée : une ville des morts prise dans un glacier, sous une aurore. Trois niveaux partout : les catacombes à -9, les
 * allées au sol, et un tour de terrasses à +6 (remparts des camps, toits des grands mausolées, cours hautes, clochers) relié par des
 * ponts bas ; une butte à +12 au sud. Au nord, une chapelle effondrée ; au sud, un lac gelé fendu, avec une grotte dessous.
 *
 * <p>Au milieu, une place ronde. Sous la place, une fosse fermée par une dalle : pendant le raid, elle s'ouvre ({@link ArenaFalls},
 * morceau 0). Le terrain est le même des deux côtés, en miroir : on ne dessine qu'une moitié ({@code u >= 0}), deux fois. Seules les
 * matières changent : cuivre, bois et feux à l'ouest, ardoise, glace bleue et feu d'âme à l'est.
 */
public final class NecropolisPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon de la place : plate, pleine et libre, à part les six braseros. */
	public static final int STAGE = 21;
	public static final int STAGE_HEIGHT = 16;
	/** Les six braseros de la place (pieds) : l'étape du boss s'en sert. */
	public static final List<BlockPos> BRAZIERS = List.of(new BlockPos(15, FLOOR, 0), new BlockPos(7, FLOOR, 13), new BlockPos(-7, FLOOR, 13), new BlockPos(-15, FLOOR, 0),
		new BlockPos(-7, FLOOR, -13), new BlockPos(7, FLOOR, -13));
	/** Les six feux à rallumer dans les allées, avant le boss (pieds). */
	public static final List<BlockPos> FIRES = List.of(new BlockPos(-58, FLOOR, 0), new BlockPos(-40, FLOOR, -40), new BlockPos(0, FLOOR, -52), new BlockPos(40, FLOOR, -40),
		new BlockPos(58, FLOOR, 0), new BlockPos(0, FLOOR, 52));
	/** Les trois tombeaux, un seul s'ouvre (pieds, devant la porte). */
	public static final List<BlockPos> TOMBS = List.of(new BlockPos(-11, FLOOR, -9), new BlockPos(0, FLOOR, -9), new BlockPos(11, FLOOR, -9));
	/** La fosse : rayon en haut, et profondeur ; ses bords sont des marches. */
	public static final int PIT = 5;
	public static final int PIT_DEPTH = 4;

	/** Hauteur des pieds dans les catacombes, sur les terrasses et sur la butte. */
	static final int CRYPT = -9;
	static final int UPPER = 6;
	static final int HIGH = 12;

	private static final int DEPTH = 14;
	private static final int UP = 76;
	private static final int HX = 112;
	private static final int HZ = 106;
	static final int X = 84;
	static final int Z = 64;
	private static final int LODGE = 30;
	private static final int LODGE_Z = -84;
	/** Rayon dégagé autour de chaque feu. */
	private static final double HEARTH = 3.6;

	/** Allées pavées, dans la moitié est : { u, z, u, z, demi-largeur }. */
	private static final double[][] TRAILS = { { 20, 0, 43, 0, 4 }, { 53, 0, 66, 0, 3 }, { 14, 14, 24, 20, 2.6 }, { 24, 20, 66, 20, 2.6 }, { 14, -14, 24, -20, 2.6 }, { 24, -20, 66, -20, 2.6 },
		{ 58, -26, 58, 26, 2.6 }, { 21, -20, 21, -61, 3.4 }, { 25, 20, 25, 60, 2.4 }, { 0, -20, 0, -60, 4.4 }, { 0, 20, 0, 30, 4.4 }, { 40, -20, 40, -40, 2.6 }, { 21, -40, 40, -40, 2.6 },
		{ 40, -20, 40, 20, 1.8 }, { 48, -11, 40, -11, 1.8 }, { 48, 11, 40, 11, 1.8 } };
	/** Couloirs des catacombes : { u, z, u, z, demi-largeur }. */
	private static final double[][] HALLS = { { 12, 0, 22, 0, 1.6 }, { 0, -12, 0, -26, 1.6 }, { 0, 12, 0, 35, 1.6 }, { 32, 0, 42, 0, 1.2 }, { 27, -6, 27, -14, 1.2 }, { 27, -14, 35, -14, 1.2 },
		{ 27, 6, 27, 14, 1.2 }, { 27, 14, 35, 14, 1.2 }, { 8, -31, 40, -31, 1.2 }, { 40, -20, 40, -36, 1.2 }, { 9, -31, 9, -38, 1.2 }, { 0, 31, 51, 31, 1.2 }, { 40, 20, 40, 31, 1.2 },
		{ 51, 31, 51, 37, 1.2 } };
	/** Salles des catacombes : { u, z, u, z, plus haute case libre }. */
	private static final int[][] ROOMS = { { 22, -6, 32, 6, -4 }, { 34, -20, 46, -8, -4 }, { 34, 8, 46, 20, -4 }, { 0, -36, 8, -26, -4 }, { 34, -46, 46, -35, -4 }, { 45, 36, 57, 46, -4 } };
	/** La grande fente du lac : { u, z, u, z }. */
	private static final double[][] RIFT = { { 0, 36, 4, 39 }, { 4, 39, 8, 37 }, { 8, 37, 13, 42 }, { 13, 42, 19, 37 } };

	/** Les pierres et les couleurs d'un côté de la ville. */
	private record Dress(byte wall, byte worn, byte trim, byte pillar, byte roof, byte roofWorn, byte tileA, byte tileB, byte[] stair, byte slab, byte post, byte glow, byte flame, byte flameTop,
		byte stand, byte hung, byte cloth, byte clothTrim, byte carpet, byte candle, byte beam) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte brick = add(Blocks.STONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_STONE_BRICKS);
	private final byte chiseled = add(Blocks.CHISELED_STONE_BRICKS);
	private final byte andesite = add(Blocks.POLISHED_ANDESITE);
	private final byte slate = add(Blocks.DEEPSLATE_BRICKS);
	private final byte slateWorn = add(Blocks.CRACKED_DEEPSLATE_BRICKS);
	private final byte tiles = add(Blocks.DEEPSLATE_TILES);
	private final byte tilesWorn = add(Blocks.CRACKED_DEEPSLATE_TILES);
	private final byte polished = add(Blocks.POLISHED_DEEPSLATE);
	private final byte rune = add(Blocks.CHISELED_DEEPSLATE);
	private final byte rock = add(Blocks.DEEPSLATE);
	private final byte tuff = add(Blocks.TUFF);
	private final byte mudBrick = add(Blocks.MUD_BRICKS);
	private final byte mud = add(Blocks.PACKED_MUD);
	private final byte bricks = add(Blocks.BRICKS);
	private final byte copper = add(Blocks.CUT_COPPER.waxed().unaffected());
	private final byte copperWorn = add(Blocks.CUT_COPPER.waxed().exposed());
	private final byte teal = add(Blocks.CUT_COPPER.waxed().oxidized());
	private final byte tealWorn = add(Blocks.CUT_COPPER.waxed().weathered());
	private final byte calcite = add(Blocks.CALCITE);
	private final byte pale = add(Blocks.POLISHED_CALCITE);
	private final byte diorite = add(Blocks.POLISHED_DIORITE);
	private final byte bone = add(Blocks.BONE_BLOCK);
	private final byte boneLying = add(Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
	private final byte snow = add(Blocks.SNOW_BLOCK);
	private final byte snowBrick = add(Blocks.SNOW_BRICKS);
	private final byte snowSlab = add(Blocks.SNOW_BRICK_SLAB);
	private final byte[] snowStair = stairs(Blocks.SNOW_BRICK_STAIRS);
	private final byte cover = add(Blocks.CARPET.white());
	private final byte ice = add(Blocks.PACKED_ICE);
	private final byte iceBrick = add(Blocks.PACKED_ICE_BRICKS);
	private final byte iceCarved = add(Blocks.CHISELED_PACKED_ICE);
	private final byte iceSlab = add(Blocks.PACKED_ICE_BRICK_SLAB);
	private final byte blueIce = add(Blocks.BLUE_ICE);
	private final byte gSky = add(Blocks.STAINED_GLASS.lightBlue());
	private final byte gWhite = add(Blocks.STAINED_GLASS.white());
	private final byte gLime = add(Blocks.STAINED_GLASS.lime());
	private final byte gCyan = add(Blocks.STAINED_GLASS.cyan());
	private final byte gPurple = add(Blocks.STAINED_GLASS.purple());
	private final byte gMagenta = add(Blocks.STAINED_GLASS.magenta());
	private final byte gBlue = add(Blocks.STAINED_GLASS.blue());
	private final byte gOrange = add(Blocks.STAINED_GLASS.orange());
	private final byte gYellow = add(Blocks.STAINED_GLASS.yellow());
	private final byte gRed = add(Blocks.STAINED_GLASS.red());
	private final byte clear = add(Blocks.GLASS);
	/** Le bout fin d'une stalactite de glace. */
	private final byte tip = add(Blocks.STAINED_GLASS_PANE.lightBlue());
	private final byte sea = add(Blocks.SEA_LANTERN);
	private final byte ember = add(Blocks.SHROOMLIGHT);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte soulLantern = add(Blocks.SOUL_LANTERN);
	private final byte soulHung = add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte torch = add(Blocks.TORCH);
	private final byte soulSoil = add(Blocks.SOUL_SOIL);
	/** Toujours hors de portée de main : il brûle celui qui le touche. */
	private final byte soulFire = add(Blocks.SOUL_FIRE);
	private final byte candle = add(Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
	private final byte blueCandle = add(Blocks.DYED_CANDLE.lightBlue().defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
	private final byte glow = add(Blocks.LIGHT);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte barsX = add(Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
	private final byte barsZ = add(Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
	private final byte twig = fence(Blocks.SPRUCE_FENCE);
	private final byte wood = add(Blocks.SPRUCE_WOOD);
	private final byte plank = add(Blocks.SPRUCE_PLANKS);
	private final byte beam = add(Blocks.DARK_OAK_WOOD);
	private final byte oak = add(Blocks.DARK_OAK_PLANKS);
	private final byte[] oakStair = stairs(Blocks.DARK_OAK_STAIRS);
	private final byte red = add(Blocks.WOOL.red());
	private final byte orange = add(Blocks.WOOL.orange());
	private final byte blue = add(Blocks.WOOL.blue());
	private final byte sky = add(Blocks.WOOL.lightBlue());
	private final byte purple = add(Blocks.WOOL.purple());
	private final byte redCarpet = add(Blocks.CARPET.red());
	private final byte blueCarpet = add(Blocks.CARPET.blue());
	private final byte purpleCarpet = add(Blocks.CARPET.purple());
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte iceBlue = add(Blocks.CONCRETE.lightBlue());
	private final byte violet = add(Blocks.CONCRETE.purple());
	private final byte rust = add(Blocks.DYED_TERRACOTTA.orange());
	private final byte dusk = add(Blocks.DYED_TERRACOTTA.cyan());
	private final byte[] brickStair = stairs(Blocks.STONE_BRICK_STAIRS);
	private final byte[] mudStair = stairs(Blocks.MUD_BRICK_STAIRS);
	private final byte[] slateStair = stairs(Blocks.DEEPSLATE_BRICK_STAIRS);
	private final byte brickSlab = add(Blocks.STONE_BRICK_SLAB);
	private final byte mudSlab = add(Blocks.MUD_BRICK_SLAB);
	private final byte slateSlab = add(Blocks.DEEPSLATE_BRICK_SLAB);
	private final byte brickPost = add(Blocks.STONE_BRICK_WALL);
	private final byte mudPost = add(Blocks.MUD_BRICK_WALL);
	private final byte slatePost = add(Blocks.POLISHED_DEEPSLATE_WALL);

	private final Dress west = new Dress(mudBrick, mud, copper, bricks, copper, copperWorn, rust, mudBrick, mudStair, mudSlab, mudPost, ember, gOrange, gYellow, lantern, hung, red, orange, redCarpet,
		candle, beam);
	private final Dress east = new Dress(iceBrick, snowBrick, polished, brick, teal, tealWorn, dusk, tiles, slateStair, slateSlab, slatePost, sea, gSky, gWhite, soulLantern, soulHung, blue, sky,
		blueCarpet, blueCandle, polished);
	private final Dress middle = new Dress(brick, cracked, polished, andesite, tiles, tilesWorn, andesite, tiles, brickStair, brickSlab, brickPost, pearl, gPurple, gMagenta, soulLantern, soulHung,
		purple, violet, purpleCarpet, candle, beam);

	private final List<BlockPos> spawns;
	/** Hauteur des pieds sur le terrain nu, dans la moitié est. */
	private int[][] ground;
	private boolean[] full;
	/** Le côté en cours de dessin : 1 à l'est, -1 à l'ouest. */
	private int side = 1;
	private Dress dress = middle;

	NecropolisPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -32; z <= 32; z += 8) {
				out.add(feet(side * 70, 0, z));
			}
		}
		spawns = List.copyOf(out);
	}

	@Override
	public int pieces() {
		return 1;
	}

	@Override
	public int piece(int x, int y, int z) {
		// La fosse a des marches : un bloc de moins de rayon par étage.
		int down = FLOOR - 1 - y;
		return down >= 0 && down < PIT_DEPTH && Math.hypot(x, z) <= PIT - down + 0.3 ? 0 : -1;
	}

	@Override
	public BlockPos home() {
		return lodge();
	}

	@Override
	public BlockPos lodge() {
		return feet(0, LODGE, LODGE_Z);
	}

	@Override
	public List<BlockPos> spawns() {
		return spawns;
	}

	@Override
	public BlockPos center() {
		return feet(0, 0, 0);
	}

	@Override
	public BlockPos base(int team) {
		return feet(team == 1 ? -74 : 74, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - X, Math.abs(z) - Z);
	}

	@Override
	public int ceiling() {
		return FLOOR + 60;
	}

	/** Les deux aurores flottent dans le ciel. */
	@Override
	protected List<BlockPos> roots() {
		return List.of(feet(0, 54, auroraZ(0, -1)), feet(0, 54, auroraZ(0, 1)));
	}

	// ------------------------------------------------------------------ dessin

	@Override
	protected void draw() {
		full = new boolean[128];
		for (int b = 0; b < 128; b++) {
			try {
				full[b] = state((byte) b).isSolidRender();
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		turn(0);
		terrain();
		glacier();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			sunkenCity();
		}
		// 1. dessous : les murs de toutes les galeries, puis leur vide
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			crypts(true);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			crypts(false);
		}
		turn(0);
		grotto();
		// 2. les bâtiments, puis ce qui relie les étages
		arcade();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			chapel();
			rampart();
			camp();
			greatTomb();
			northYard();
			southHill();
			ways();
			cryptRooms();
		}
		turn(0);
		chapelMiddle();
		lake();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			graves();
		}
		// 3. la neige, les fins détails, la place
		snowfall();
		hearths();
		stageFloor();
		lodgeHall();
		aurora();
		clearPlaces();
		fillPits();
		clearPlaces();
		box(1 - X, 0, 1 - Z, X - 1, 40, Z - 1, (x, h, z) -> get(x, h, z) == cover && air(x, h - 1, z) ? AIR : KEEP);
		ground = null;
	}

	private void turn(int s) {
		side = s == 0 ? 1 : s;
		dress = s == 0 ? middle : s < 0 ? west : east;
	}

	private void put(int u, int h, int z, byte b) {
		set(side * u, h, z, b);
	}

	private byte see(int u, int h, int z) {
		return get(side * u, h, z);
	}

	private boolean empty(int u, int h, int z) {
		return see(u, h, z) == AIR;
	}

	private boolean solid(int u, int h, int z) {
		return full[see(u, h, z)];
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, Paint paint) {
		box(side * u0, h0, z0, side * u1, h1, z1, paint);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, byte b) {
		box(side * u0, h0, z0, side * u1, h1, z1, b);
	}

	/** Escalier qui monte vers ce côté de la moitié est, retourné à l'ouest. */
	private byte step(byte[] stair, int towards) {
		return stair[side < 0 && towards >= WEST ? WEST + EAST - towards : towards];
	}

	private static double smooth(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static double toLine(double x, double z, double[] r) {
		double dx = r[2] - r[0];
		double dz = r[3] - r[1];
		double k = Math.clamp(((x - r[0]) * dx + (z - r[1]) * dz) / (dx * dx + dz * dz), 0, 1);
		return Math.hypot(x - r[0] - k * dx, z - r[1] - k * dz);
	}

	/** Un mur de ce côté, usé et pris par le givre par plaques. */
	private byte wall(int x, int h, int z) {
		double r = speck(x, h, z);
		if (noise(x, h, z, 4.5, 3) + (r - 0.5) * 0.3 > 0.8) {
			return h < 1 ? iceBrick : r < 0.5 ? snowBrick : iceBrick;
		}
		if (dress == east && noise(x, h * 1.3, z, 5, 9) + (r - 0.5) * 0.25 < 0.4) { // la pierre noire sous la glace
			return r < 0.2 ? slateWorn : slate;
		}
		return r < 0.14 ? dress.worn : dress.wall;
	}

	private byte roof(int x, int h, int z) {
		return noise(x, h, z, 3, 8) < 0.42 ? dress.roofWorn : dress.roof;
	}

	// ------------------------------------------------------------------ le terrain

	private static double toTrail(double u, double z) {
		double best = Math.hypot(u, z) - 25;
		for (double[] r : TRAILS) {
			best = Math.min(best, toLine(u, z, r) - r[4]);
		}
		for (BlockPos p : FIRES) {
			best = Math.min(best, Math.hypot(u - Math.abs(p.getX()), z - p.getZ()) - HEARTH - 0.6);
		}
		return best;
	}

	/** La cour des Pleureuses, creusée dans la terrasse du nord, et ses deux entrées. */
	private static boolean court(int u, int z) {
		return Math.hypot(u - 40, z + 40) <= 8.4 || Math.abs(u - 40) <= 3 && z > -40 && z <= -28 || Math.abs(z + 40) <= 3 && u < 40;
	}

	/** Hauteur des terrasses, 0 ailleurs. */
	private static int terrace(int u, int z) {
		int far = Math.abs(z) > 46 ? 64 : 61; // jusque sous la glace des coins
		if (u >= 27 && u <= far && z >= -Z && z <= -28 && !court(u, z)) {
			return UPPER;
		}
		if (u >= 40 && u <= 60 && z >= 44 && z <= Z) {
			return HIGH;
		}
		return u >= 29 && u <= far && z >= 28 && z <= Z ? UPPER : 0;
	}

	private static double pond(double u, double z) {
		return Math.hypot(u / 21.5, (z - 44) / 16);
	}

	/** Dans le glacier : positif. Les coins et tout le bord. */
	private static double frozen(double u, double z) {
		double wave = 1.6 * (noise(u, z, 7, 21) - 0.5);
		return Math.max(Math.max(u - X + 1, Math.abs(z) - Z + 1), Math.min(u - 62, Math.abs(z) - 47)) + (u > 66 || Math.abs(z) > Z - 3 ? wave : 0);
	}

	private void terrain() {
		ground = new int[HX + 1][HZ * 2 + 1];
		for (int u = 0; u <= HX; u++) {
			for (int z = -HZ; z <= HZ; z++) {
				int t = terrace(u, z);
				double calm = smooth((toTrail(u, z) - 0.4) / 3.5) * smooth((pond(u, z) - 1) * 4) * (u > 60 ? 0 : 1);
				double drift = 3.4 * noise(u, z, 8, 5) - 1.1 + 0.8 * noise(u, z, 3.5, 6);
				ground[u][z + HZ] = t > 0 ? t : (int) Math.round(Math.clamp(drift, 0, 2) * calm);
			}
		}
		for (int x = -HX; x <= HX; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -HZ; z <= HZ; z++) {
				int u = Math.abs(x);
				if (outside(x, z) > 20 && !(z < 0 && u <= 26)) {
					continue;
				}
				base(x, z, bedrock);
				int g = feetAt(u, z);
				int low = Math.min(Math.min(feetAt(u - 1, z), feetAt(u + 1, z)), Math.min(feetAt(u, z - 1), feetAt(u, z + 1)));
				for (int h = -DEPTH; h < g; h++) {
					set(x, h, z, h == g - 1 ? soil(x, z, g) : g > 2 && h >= low - 1 ? buttress(x, h, z, g) : deepSoil(x, h, z));
				}
			}
		}
		turn(0);
	}

	private int feetAt(int u, int z) {
		return ground[Math.min(Math.abs(u), HX)][Math.clamp(z + HZ, 0, HZ * 2)];
	}

	/** Le mur d'une terrasse : pilastres, bandeau, niches de lumière. */
	private byte buttress(int x, int h, int z, int g) {
		int k = Math.floorMod(Math.abs(x) + z, 6);
		int up = Math.floorMod(h, UPPER);
		if (up == UPPER - 2) {
			return dress.trim;
		}
		return k == 0 ? dress.pillar : k == 3 && up == 2 ? dress.glow : wall(x, h, z);
	}

	private byte soil(int x, int z, int g) {
		int u = Math.abs(x);
		double r = speck(x, 1, z);
		double n = noise(x, z, 6, 11) + (r - 0.5) * 0.3;
		boolean paved = g >= UPPER ? u < 62 && n < 0.62 : toTrail(u, z) + 1.4 * (noise(x, z, 4, 12) - 0.5) < 0;
		if (u >= 66 && u < X && Math.abs(z) <= 47) {
			paved = n < 0.66;
		}
		if (paved && n < 0.66) {
			double m = noise(x, z, 5, 13) + (speck(x, 2, z) - 0.5) * 0.22;
			return m < 0.22 ? dress.tileA : m < 0.3 ? dress.tileB : m < 0.44 ? andesite : m < 0.62 ? brick : m < 0.68 ? cracked : m < 0.8 ? tiles : dress.tileB;
		}
		return n > 0.9 ? snowBrick : snow;
	}

	private byte deepSoil(int x, int h, int z) {
		double n = noise(x, h * 1.5, z, 5, 15) + (speck(x, h, z) - 0.5) * 0.3;
		return h > -4 && n > 0.55 ? snow : n < 0.45 ? rock : n < 0.62 ? tuff : n < 0.75 ? ice : rock;
	}

	// ------------------------------------------------------------------ le glacier et la ville engloutie

	/** Crête du glacier : de longues vagues figées, plus hautes par endroits. */
	private static double crest(int x, int z) {
		double along = Math.abs(z) - Z > Math.abs(x) - X ? Math.abs(x) : 200 - Math.abs(z) + (z > 0 ? 300 : 0);
		return 11 + 15 * Math.pow(noise(along, 0, 15, 31), 1.5) + 5 * noise(along, 0, 5, 32);
	}

	private void glacier() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = frozen(Math.abs(x), z);
				if (s < -6 || outside(x, z) > 20) {
					continue;
				}
				double top = crest(x, z) + Math.min(s, 6) * 0.5 - Math.max(0, s - 9) * 0.45;
				boolean camp = Math.abs(x) > 66 && Math.abs(z) < 47;
				for (int h = -DEPTH; h < UP && h <= top; h++) {
					double k = Math.clamp(h / top, 0, 1);
					// une vague : le pied avance, le ventre se creuse, la crête retombe vers la ville
					double in = 2.6 * Math.sin(Math.PI * Math.min(1, k * 1.15)) - (camp ? 1.5 : 4.4) * Math.pow(k, 5) + 1.2 * (noise(x, h, z, 4, 33) - 0.5);
					if (s >= in && s < 21 - Math.max(0, h) * 0.12) {
						set(x, h, z, iceBody(x, h, z, top - h, s - in));
					}
				}
			}
		}
	}

	private byte iceBody(int x, int h, int z, double under, double deep) {
		double r = speck(x, h, z);
		if (under < 1.6 + 1.6 * noise(x, z, 4, 34)) {
			return snow;
		}
		double band = noise(x * 0.5, h * 1.7 + noise(x, z, 9, 35) * 5, z * 0.5, 4, 36) + (r - 0.5) * 0.12;
		if (deep < 1.2 && noise(x, h * 0.35, z, 2.6, 37) > 0.72) {
			return snowBrick;
		}
		return band < 0.17 ? blueIce : band < 0.52 ? ice : band < 0.62 ? snowBrick : band < 0.74 ? ice : snow;
	}

	/** Les toits et les tours de l'ancienne ville, pris dans la glace autour de la carte. */
	private void sunkenCity() {
		int[][] towers = { { 30, -76, 4, 27, 0 }, { 42, -72, 3, 20, 1 }, { 52, -79, 5, 32, 0 }, { 67, -73, 4, 24, 1 }, { 80, -76, 3, 33, 0 }, { 94, -52, 4, 27, 0 }, { 91, -34, 3, 21, 1 }, { 97, -18, 5, 33, 0 },
			{ 92, 12, 3, 23, 1 }, { 97, 27, 5, 30, 0 }, { 91, 44, 3, 25, 1 }, { 82, 77, 5, 29, 0 }, { 66, 73, 4, 22, 1 }, { 53, 78, 4, 34, 0 }, { 36, 74, 4, 21, 1 }, { 23, 79, 5, 31, 0 }, { 9, 74, 3, 20, 1 } };
		for (int[] t : towers) {
			int r = t[2];
			for (int u = -r; u <= r; u++) {
				for (int v = -r; v <= r; v++) {
					double d = t[4] == 0 ? Math.max(Math.abs(u), Math.abs(v)) : Math.hypot(u, v);
					if (d > r + 0.3) {
						continue;
					}
					boolean face = d > r - 0.8;
					int along = Math.abs(u) == r ? v : u;
					for (int h = 4; h < t[3]; h++) {
						boolean window = face && Math.floorMod(h, 6) >= 2 && Math.floorMod(h, 6) <= 4 && Math.floorMod(along, 3) == 0 && Math.abs(along) < r && speck(t[0], h / 6, along + t[1]) < 0.6;
						put(t[0] + u, h, t[1] + v, window ? dress.flame : d < r - 1.5 ? rock : Math.floorMod(h, 6) == 5 ? dress.trim : wall(side * (t[0] + u), h, t[1] + v));
						if (window) {
							put(t[0] + u - (u == r ? 1 : u == -r ? -1 : 0), h, t[1] + v - (Math.abs(u) == r ? 0 : v > 0 ? 1 : -1), dress.glow);
						}
					}
				}
			}
			spire(t[0], t[1], r + 0.8, t[3], t[4] == 0 ? r * 2 + 3 : r + 2, t[4] == 0);
		}
	}

	/** Un toit : flèche carrée ou dôme, neige par plaques. */
	private void spire(int cu, int cz, double r, int h0, int high, boolean square) {
		for (int k = 0; k <= high; k++) {
			double now = square ? r * Math.pow(1 - k / (high + 0.6), 1.2) : r * Math.sqrt(Math.max(0, 1 - Math.pow(k / (high + 0.3), 2)));
			int n = (int) Math.ceil(now);
			for (int u = -n; u <= n; u++) {
				for (int v = -n; v <= n; v++) {
					if ((square ? Math.max(Math.abs(u), Math.abs(v)) : Math.hypot(u, v)) <= now) {
						put(cu + u, h0 + k, cz + v, noise(side * (cu + u), h0 + k, cz + v, 4, 41) > 0.6 ? snow : roof(side * (cu + u), h0 + k, cz + v));
					}
				}
			}
		}
		put(cu, h0 + high + 1, cz, dress.trim);
		put(cu, h0 + high + 2, cz, dress.post);
		put(cu, h0 + high + 3, cz, dress.stand);
	}

	// ------------------------------------------------------------------ les catacombes

	/** {@code shell} : seulement les murs ; sinon le vide, le sol et les voûtes. */
	private void crypts(boolean shell) {
		for (int u = 0; u <= 62; u++) {
			for (int z = -52; z <= 50; z++) {
				double best = Math.abs(Math.hypot(u, z) - 11) - 2.4; // l'anneau autour de la fosse
				double head = 4.6 - Math.max(0, best + 1.2);
				for (double[] r : HALLS) {
					double d = toLine(u, z, r) - r[4] - 0.3;
					if (d < best) {
						best = d;
						head = 4 - Math.max(0, d + 1) * 1.2;
					}
				}
				for (int[] r : ROOMS) {
					double d = Math.max(Math.max(r[0] - u, u - r[2]), Math.max(r[1] - z, z - r[3]));
					if (d <= 0) {
						best = Math.min(best, d - 1);
						double cross = Math.min(Math.abs(Math.floorMod(u - r[0], 6) - 3), Math.abs(Math.floorMod(z - r[1], 6) - 3));
						head = Math.min(r[4] - CRYPT + 1, 3.6 + Math.min(-d, 3) + (cross < 0.5 ? -0.6 : 0.5));
					} else {
						best = Math.min(best, Math.max(d - 1, 0.1));
					}
				}
				if (best > 1.6) {
					continue;
				}
				if (shell) {
					fill(u, CRYPT - 2, z, u, -3, z, this::vaultStone);
				} else if (best <= 0) {
					int high = Math.max(3, (int) Math.round(head));
					put(u, CRYPT - 1, z, cryptFloor(side * u, z));
					fill(u, CRYPT, z, u, CRYPT + high - 1, z, AIR);
				}
			}
		}
	}

	private byte vaultStone(int x, int h, int z) {
		double r = speck(x, h, z);
		double n = noise(x, h, z, 4, 51) + (r - 0.5) * 0.3;
		if (n > 0.78) {
			return r < 0.6 ? iceBrick : ice;
		}
		if (h == CRYPT + 1 && Math.floorMod(x + z, 3) != 0 && n < 0.6) {
			return Math.floorMod(x + z, 3) == 1 ? bone : boneLying;
		}
		return h == CRYPT + 3 ? dress.trim : r < 0.2 ? dress.worn : dress.wall;
	}

	private byte cryptFloor(int x, int z) {
		double n = noise(x, z, 4, 52) + (speck(x, 3, z) - 0.5) * 0.4;
		return n > 0.8 ? snow : n < 0.3 ? dress.tileA : n < 0.55 ? tiles : n < 0.65 ? tilesWorn : dress.tileB;
	}

	/** Une volée de marches de {@code n} blocs, qui monte vers {@code towards} depuis (u, h, z) ; {@code half} : demi-largeur. */
	private void flight(int u, int h, int z, int towards, int n, int half) {
		int du = towards == EAST ? 1 : towards == WEST ? -1 : 0;
		int dz = towards == SOUTH ? 1 : towards == NORTH ? -1 : 0;
		boolean down = h < 0;
		for (int k = down ? -1 : 0; k < n; k++) {
			for (int w = -half - 1; w <= half + 1; w++) {
				int a = u + du * k + dz * w;
				int b = z + dz * k + du * w;
				boolean edge = Math.abs(w) > half;
				if (down) {
					int head = h + k + 3;
					if (edge) {
						fill(a, h - 2, b, a, Math.min(head + 1, -1), b, (x, y, v) -> full[get(x, y, v)] || y > -3 ? wall(x, y, v) : KEEP);
						if (head >= -1) {
							put(a, 0, b, dress.pillar);
						}
						continue;
					}
					fill(a, h - 2, b, a, h + k - 1, b, this::wall);
					fill(a, h + Math.max(k, 0), b, a, head >= -1 ? 3 : head, b, AIR);
					if (head < -1 && head >= -3) {
						fill(a, head + 1, b, a, -1, b, this::wall);
					}
					if (k >= 0) {
						put(a, h + k, b, step(dress.stair, towards));
					}
				} else {
					if (edge) { // les joues de l'escalier
						if (empty(a, h + k, b) || !solid(a, h + k + 1, b)) {
							fill(a, h - 1, b, a, h + k, b, this::wall);
							put(a, h + k + 1, b, dress.slab);
						}
						continue;
					}
					fill(a, h - 1, b, a, h + k - 1, b, this::wall);
					put(a, h + k, b, step(dress.stair, towards));
					fill(a, h + k + 1, b, a, h + k + 4, b, AIR);
				}
			}
		}
		if (down) { // la bouche : le fond de la trémie, deux piliers et une lanterne
			for (int w = -half - 1; w <= half + 1; w++) {
				int k = n - 5;
				int a = u + du * k + dz * w;
				int b = z + dz * k + du * w;
				put(a, 0, b, dress.pillar);
				if (Math.abs(w) > half) {
					fill(a, 1, b, a, 3, b, dress.pillar);
					put(a, 4, b, dress.stand);
				} else {
					put(a, 3, b, dress.trim);
					put(a, 4, b, snowSlab);
				}
			}
			for (int w = -half; w <= half; w++) {
				int a = u + du * n + dz * w;
				int b = z + dz * n + du * w;
				put(a, -1, b, dress.trim);
				fill(a, 0, b, a, 2, b, AIR);
			}
		}
	}

	/** Le mobilier des salles et des couloirs : niches des morts, tombeaux, colonnes, feux d'âme. */
	private void cryptRooms() {
		for (double[] r : HALLS) { // des niches de chaque côté, une lumière sur deux
			double len = Math.hypot(r[2] - r[0], r[3] - r[1]);
			int du = (int) Math.signum(r[2] - r[0]);
			int dz = (int) Math.signum(r[3] - r[1]);
			int wide = (int) Math.floor(r[4] + 0.3) + 1;
			for (int k = 2; k < len - 1; k += 3) {
				for (int s = -1; s <= 1; s += 2) {
					int u = (int) r[0] + du * k + dz * wide * s;
					int z = (int) r[1] + dz * k + du * wide * s;
					int u2 = u + dz * s;
					int z2 = z + du * s;
					if (u < 1 || !solid(u, CRYPT + 1, z) || !solid(u2, CRYPT + 1, z2)) {
						continue;
					}
					if (k % 6 == 2) {
						put(u, CRYPT + 2, z, dress.glow);
						continue;
					}
					put(u, CRYPT, z, dress.trim);
					fill(u, CRYPT + 1, z, u, CRYPT + 2, z, AIR);
					put(u, CRYPT + 1, z, speck(u, side, z) < 0.4 ? dress.candle : speck(u, side, z) < 0.7 ? cover : dress.stand);
					put(u2, CRYPT + 1, z2, bone);
				}
			}
			for (int k = 4; k < len - 1; k += 7) {
				int u = (int) r[0] + du * k;
				int z = (int) r[1] + dz * k;
				if (empty(u, CRYPT + 3, z) && !empty(u, CRYPT + 4, z)) {
					put(u, CRYPT + 3, z, dress.hung);
				}
			}
		}
		for (int i = 0; i < 12; i++) { // l'anneau
			double a = Math.toRadians(-82 + i * 15);
			int u = (int) Math.round(Math.cos(a) * 11);
			int z = (int) Math.round(Math.sin(a) * 11);
			if (i % 2 == 0) {
				put(u, CRYPT + 3, z, dress.hung);
				for (int h = CRYPT + 4; h < -2 && empty(u, h, z); h++) {
					put(u, h, z, chain);
				}
			}
		}
		for (int[] r : ROOMS) {
			int cu = (r[0] + r[2]) / 2;
			int cz = (r[1] + r[3]) / 2;
			boolean middleRoom = r[0] == 0;
			for (int a = -1; a <= 1; a += 2) {
				for (int b = -1; b <= 1; b += 2) {
					int u = middleRoom ? 5 : cu + a * 3;
					int z = cz + b * 3;
					fill(u, CRYPT, z, u, -4, z, (x, h, v) -> h == CRYPT + 3 ? dress.trim : dress.pillar);
					put(u, CRYPT + 2, z, dress.glow);
				}
			}
			for (int u = r[0] + 2; u < r[2]; u += 4) {
				for (int z = r[1] + 2; z < r[3]; z += 4) {
					if (empty(u, CRYPT + 4, z)) {
						put(u, CRYPT + 4, z, glow);
					}
				}
			}
			if (middleRoom) {
				coffin(2, CRYPT, cz, true);
				continue;
			}
			brazier(cu, CRYPT, cz, 2);
			boolean along = r[1] == 8 || r[1] == -20;
			for (int s = -1; s <= 1; s += 2) {
				if (along) {
					coffin(cu + s * 5, CRYPT, cz - 3, false);
					coffin(cu + s * 5, CRYPT, cz + 3, false);
				} else if (r[0] != 22) {
					coffin(cu - 3, CRYPT, cz + s * 4 + 1, true);
					coffin(cu + 3, CRYPT, cz + s * 4 + 1, true);
				}
			}
		}
	}

	/** Un cercueil de pierre, long de trois blocs, avec un drap et une bougie. */
	private void coffin(int u, int h, int z, boolean alongU) {
		for (int k = -1; k <= 1; k++) {
			int a = alongU ? u + k : u;
			int b = alongU ? z : z + k;
			if (empty(a, h, b) && solid(a, h - 1, b)) {
				put(a, h, b, k == 0 ? dress.pillar : dress.trim);
				put(a, h + 1, b, k == 0 ? dress.carpet : k < 0 ? dress.candle : dress.slab);
			}
		}
	}

	/** Un grand brasier sur pied : feu d'âme à l'est, braises à l'ouest ; trop haut pour qu'on marche dedans. */
	private void brazier(int u, int h, int z, int leg) {
		fill(u, h, z, u, h + leg - 1, z, dress.pillar);
		put(u, h, z, dress.trim);
		flame(u, h + leg, z, 1);
	}

	private void flame(int u, int h, int z, int size) {
		if (size > 1) {
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					put(u + a, h, z + b, a == 0 && b == 0 ? dress.glow : dress == west ? dress.flame : dress.trim);
				}
			}
			h++;
		}
		if (dress == west) {
			put(u, h, z, ember);
			put(u, h + 1, z, gOrange);
			if (size > 1) {
				put(u, h + 1, z, ember);
				put(u, h + 2, z, gOrange);
				put(u, h + 3, z, gYellow);
				for (int k = 0; k < 4; k++) {
					put(u + (k == 0 ? 1 : k == 1 ? -1 : 0), h, z + (k == 2 ? 1 : k == 3 ? -1 : 0), gRed);
				}
			}
		} else {
			put(u, h, z, soulSoil);
			put(u, h + 1, z, soulFire);
			if (size > 1) {
				put(u, h, z, sea);
				for (int k = 0; k < 4; k++) {
					put(u + (k == 0 ? 1 : k == 1 ? -1 : 0), h, z + (k == 2 ? 1 : k == 3 ? -1 : 0), gSky);
				}
				put(u, h + 1, z, soulSoil);
				put(u, h + 2, z, soulFire);
			}
		}
	}

	// ------------------------------------------------------------------ la place et son anneau d'arches

	private void arcade() {
		for (int x = -28; x <= 28; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -28; z <= 28; z++) {
				double r = Math.hypot(x, z);
				if (r < 23.4 || r > 26.4) {
					continue;
				}
				double a = Math.toDegrees(Math.atan2(z, Math.abs(x)));
				int bay = (int) Math.round(a / 15);
				double t = (a - bay * 15) / 7.5; // -1 et 1 : les piles ; 0 : le milieu d'une arche
				boolean door = bay == 0 || Math.abs(bay) == 6;
				boolean fallen = !door && speck(bay, 61, 1) < 0.36;
				int spring = door ? 6 : 4;
				int top = spring + 5;
				boolean pile = Math.abs(t) > 0.72;
				double low = pile ? 0 : spring + 3.2 * Math.sqrt(1 - t * t / 0.6);
				double crown = !fallen ? top : pile ? 2 + 6 * noise(a, 0, 8, 62) : -1;
				for (int h = (int) Math.round(low); h <= crown; h++) {
					boolean outer = r > 25.6 || r < 24;
					if (outer && (h < spring && h > 0 || h > top - 1)) {
						continue;
					}
					set(x, h, z, h == top ? tiles : h == spring ? polished : pile && h < spring ? h == 0 ? polished : h == 2 && r < 25 && Math.abs(t) > 0.9 ? dress.glow : andesite : h == top - 1 && Math.abs(t) < 0.15 ? dress.glow : wall(x, h, z));
				}
				if (!fallen && !pile && r > 24.4 && r < 25.4 && speck(x, 63, z) < 0.5) {
					icicle(Math.abs(x), (int) Math.round(low) - 1, z, 1 + hash(x, 64, z) % 2);
				}
			}
		}
		turn(0);
	}

	/** Une stalactite de glace qui pend sous le bloc du dessus. */
	private void icicle(int u, int h, int z, int length) {
		if (!solid(u, h + 1, z)) {
			return;
		}
		for (int k = 0; k < length && empty(u, h - k, z); k++) {
			put(u, h - k, z, k == length - 1 ? tip : k == 0 && length > 2 ? ice : gSky);
		}
	}

	/** Le dallage de la place : des anneaux gravés, une étoile à six branches vers les braseros, et la dalle de la fosse. */
	private void stageFloor() {
		for (int x = -STAGE - 2; x <= STAGE + 2; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -STAGE - 2; z <= STAGE + 2; z++) {
				double r = Math.hypot(x, z);
				if (r > STAGE + 2.4) {
					continue;
				}
				double a = Math.toDegrees(Math.atan2(z, x));
				double ray = Math.abs(a - Math.round(a / 60) * 60) * Math.PI / 180 * r;
				double n = speck(x, 71, z);
				byte b;
				if (r <= PIT + 0.3) { // la dalle qui tombe
					b = r > PIT - 0.8 ? rune : r < 1.2 ? violet : Math.abs(x) < 0.6 || Math.abs(z) < 0.6 ? andesite : polished;
				} else if (r < PIT + 1.5) {
					b = calcite;
				} else if (Math.abs(r - 11) < 0.6 || Math.abs(r - 19) < 0.6) {
					b = dress == west ? copper : iceBrick;
				} else if (r > 20.4) {
					b = r > 22.2 ? tiles : polished;
				} else if (ray < 0.8 && r < 15) {
					b = dress == west ? rust : dusk;
				} else if (Math.abs(x) < 0.6) {
					b = calcite;
				} else {
					b = (Math.floorDiv((int) (r + 40), 4) + Math.floorDiv((int) a + 360, 30) & 1) == 0 ? n < 0.15 ? cracked : brick : n < 0.1 ? cracked : n < 0.93 ? andesite : diorite;
				}
				set(x, -1, z, b);
				for (int h = -2; h >= -PIT_DEPTH - 1; h--) {
					set(x, h, z, r <= PIT + 0.3 && h > -PIT_DEPTH - 1 ? polished : r < PIT + 2 ? slate : KEEP);
				}
			}
		}
		turn(0);
		disc(0, 0, 1.5, -PIT_DEPTH - 1, -PIT_DEPTH - 1, (x, h, z) -> x == 0 && z == 0 ? pearl : blueIce);
		for (BlockPos p : BRAZIERS) {
			byte in = p.getX() < 0 ? ember : sea;
			byte out = p.getX() < 0 ? copper : iceCarved;
			for (int k = 0; k < 9; k++) {
				int dx = k / 3 - 1;
				int dz = k % 3 - 1;
				set(p.getX() + dx, -1, p.getZ() + dz, dx == 0 && dz == 0 ? in : dx == 0 || dz == 0 ? out : polished);
			}
		}
		for (BlockPos p : TOMBS) { // trois dalles funéraires
			box(p.getX() - 1, -1, p.getZ() - 2, p.getX() + 1, -1, p.getZ() + 1, polished);
			box(p.getX(), -1, p.getZ() - 1, p.getX(), -1, p.getZ(), rune);
		}
	}

	// ------------------------------------------------------------------ les petits tombeaux, les statues, les arbres

	/**
	 * Un mausolée : des murs, une porte ouverte, un toit à deux pans sous la neige, un cercueil et une lampe. {@code hw}, {@code hd} :
	 * demi-tailles en u et en z ; {@code door} : le côté de la porte.
	 */
	private void mausoleum(int cu, int cz, int hw, int hd, int h, int high, int door) {
		boolean alongZ = door == NORTH || door == SOUTH;
		int across = alongZ ? hw : hd;
		int deep = alongZ ? hd : hw;
		int face = door == NORTH || door == WEST ? -1 : 1;
		for (int a = -across - 1; a <= across + 1; a++) {
			for (int d = -deep - 1; d <= deep + 1; d++) {
				int u = cu + (alongZ ? a : d * face);
				int z = cz + (alongZ ? d * face : a);
				boolean out = Math.abs(a) > across || Math.abs(d) > deep;
				boolean rim = !out && (Math.abs(a) == across || Math.abs(d) == deep);
				boolean corner = Math.abs(a) == across && Math.abs(d) == deep;
				if (!out) {
					fill(u, h - 2, z, u, h - 1, z, dress.tileB);
					for (int k = 0; k < high; k++) {
						boolean open = d == deep && Math.abs(a) <= (across > 3 ? 1 : 0) && k < 3;
						boolean slit = rim && !corner && d != deep && k == 2 && (Math.abs(a) == across ? d : a) == 0;
						put(u, h + k, z, open || !rim ? AIR : slit ? dress.flame : corner ? dress.pillar : k == high - 1 ? dress.trim : wall(side * u, h + k, z));
					}
				}
				// le toit : un pan de chaque côté, une ligne de faîte
				int rise = across + 1 - Math.abs(a);
				int base = h + high - 1 + rise / 2 + rise % 2;
				if (Math.abs(d) <= deep + 1) {
					byte top = noise(side * u, z, 3, 44) > 0.5 ? snow : roof(side * u, base, z);
					if (Math.abs(d) >= deep && !out) { // le fronton
						fill(u, h + high, z, u, base, z, this::wall);
					}
					put(u, base, z, rise % 2 == 1 ? top : top == snow ? snowSlab : dress.slab);
					if (rise % 2 == 0) {
						put(u, base - 1 + (rise == 0 ? 1 : 0), z, rise == 0 ? dress.slab : top);
						if (rise > 0) {
							put(u, base, z, top == snow ? snowSlab : dress.slab);
						}
					}
				}
			}
		}
		int du = alongZ ? 0 : face;
		int dz = alongZ ? face : 0;
		for (int s = -1; s <= 1; s += 2) { // deux colonnes devant la porte
			int u = cu + du * (deep + 1) + dz * s * (across > 3 ? 3 : 2);
			int z = cz + dz * (deep + 1) + du * s * (across > 3 ? 3 : 2);
			if (empty(u, h, z)) {
				fill(u, h, z, u, h + high - 2, z, dress.pillar);
				put(u, h + high - 1, z, dress.trim);
			}
		}
		put(cu + du * deep, h + 3, cz + dz * deep, dress.glow);
		if (deep > 2) {
			coffin(cu - du * (deep - 2), h, cz - dz * (deep - 2), alongZ);
		}
		put(cu, h + high - 1, cz, dress.hung);
		put(cu, h + high, cz, dress.trim);
	}

	/** Une pleureuse de pierre, les mains sur le visage, à moitié enfouie ; {@code towards} : où elle regarde. */
	private void mourner(int cu, int h, int cz, int towards, double size) {
		double fu = towards == EAST ? 1 : towards == WEST ? -1 : 0;
		double fz = towards == SOUTH ? 1 : towards == NORTH ? -1 : 0;
		int r = (int) Math.ceil(size * 2.6);
		int high = (int) Math.round(size * 8);
		for (int u = cu - r; u <= cu + r; u++) {
			for (int z = cz - r; z <= cz + r; z++) {
				double ahead = (u - cu) * fu + (z - cz) * fz;
				double aside = Math.abs((u - cu) * fz + (z - cz) * fu);
				for (int k = -2; k <= high; k++) {
					double y = k / size;
					byte b = KEEP;
					double lean = y * 0.12;
					double robe = Math.hypot((ahead / size - lean) * 1.1, aside / size); // la robe s'évase vers le bas, en plis
					double hem = y < 4.6 ? 2.1 - y * 0.27 + 0.18 * Math.cos(Math.atan2(aside, ahead) * 7) : 1.5 - (y - 4.6) * 0.65;
					double hood = Math.hypot(Math.hypot(ahead / size - lean - 0.25, aside / size), y - 6.5);
					double face = ahead / size - lean - 0.25;
					if (y < 5.8 && robe < hem) {
						b = Math.cos(Math.atan2(aside, ahead) * 7) < -0.4 && y < 4 ? tuff : y > 4 ? pale : calcite;
					}
					if (hood < 1.5) {
						b = pale;
					}
					if (face > 0.5 && face < 1.5 && aside / size < 1.7 && y > 3.6 + aside / size * 0.2 && y < 5) { // les avant-bras
						b = calcite;
					}
					if (face > 0.5 && face < 1.6 && aside / size < 0.9 && y >= 5 && y < 6.6) { // les mains
						b = diorite;
					} else if (face > 0.5 && face < 1.5 && aside / size < 0.6 && y >= 6.6 && y < 7.4) {
						b = tiles;
					}
					if (b != KEEP) {
						put(u, h + k, z, b != tiles && noise(side * u, h + k, z, 3, 47) > 0.72 ? snow : b);
					}
				}
			}
		}
		int fz1 = (int) fz;
		int fu1 = (int) fu;
		int front = (int) Math.round(size * 2.3) + 1; // ses larmes ont gelé jusqu'au sol
		for (int s = -1; s <= 1; s += 2) {
			int u = cu + fu1 * front + fz1 * s;
			int z = cz + fz1 * front + fu1 * s;
			if (solid(u, h - 1, z) && empty(u, h, z)) {
				put(u, h, z, dress.candle);
			}
		}
		for (int k = 0; k < 26; k++) { // la congère autour d'elle
			double a = k * Math.PI / 13;
			int u = (int) Math.round(cu + Math.cos(a) * size * 2.5);
			int z = (int) Math.round(cz + Math.sin(a) * size * 2.5);
			if (Math.cos(a) * fu + Math.sin(a) * fz < 0.5 && empty(u, h, z) && solid(u, h - 1, z)) {
				put(u, h, z, speck(u, 48, z) < 0.6 ? snow : snowSlab);
			}
		}
	}

	/** Un sapin mort : un tronc nu, des branches tombantes couvertes de neige. */
	private void fir(int u, int z, int high) {
		int h = Math.max(feetAt(u, z), 0);
		if (!solid(u, h - 1, z) || !empty(u, h, z) || !empty(u, h + 3, z)) {
			return;
		}
		fill(u, h, z, u, h + high - 2, z, wood);
		fill(u, h + high - 1, z, u, h + high, z, twig);
		for (int k = 3; k < high - 1; k += 2) {
			double reach = (high - k) * 0.36 + 0.6;
			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2 + (k % 4 == 1 ? Math.PI / 4 : 0) + speck(u, k, z) * 0.6;
				if (speck(u + i, k, z) < 0.2) {
					continue;
				}
				for (double d = 1; d <= reach; d += 0.6) {
					int a1 = (int) Math.round(u + Math.cos(a) * d);
					int b1 = (int) Math.round(z + Math.sin(a) * d);
					int c = h + k - (int) Math.round(d * d * 0.09);
					if (c > h + 2 && empty(a1, c, b1)) {
						put(a1, c, b1, d < 1.2 ? wood : twig);
						if (empty(a1, c + 1, b1) && d < 1.2) {
							put(a1, c + 1, b1, cover);
						}
					}
				}
			}
		}
	}

	/** Une stèle ; {@code kind} choisit sa forme. */
	private void stele(int u, int z, int kind) {
		int h = feetAt(u, z);
		if (!solid(u, h - 1, z) || !empty(u, h, z) || !empty(u, h + 1, z)) {
			return;
		}
		switch (kind % 6) {
			case 0 -> {
				put(u, h, z, dress.pillar);
				put(u, h + 1, z, chiseled);
				put(u, h + 2, z, dress.slab);
			}
			case 1 -> {
				put(u, h, z, dress.trim);
				put(u, h + 1, z, dress.post);
				put(u, h + 2, z, dress.post);
				put(u, h + 3, z, dress.stand);
			}
			case 2 -> {
				put(u, h, z, wall(side * u, h, z));
				put(u, h + 1, z, step(dress.stair, speck(u, 49, z) < 0.5 ? EAST : WEST));
			}
			case 3 -> {
				put(u, h, z, rune);
				put(u, h + 1, z, snowSlab);
			}
			case 4 -> {
				fill(u, h, z, u, h + 2, z, dress.pillar);
				put(u, h + 3, z, snowSlab);
				if (empty(u, h + 2, z + 1) && empty(u, h + 2, z - 1)) {
					put(u, h + 2, z + 1, dress.slab);
					put(u, h + 2, z - 1, dress.slab);
				}
			}
			default -> {
				put(u, h, z, pale);
				put(u, h + 1, z, dress.candle);
			}
		}
	}

	private void graves() {
		for (int u = 24; u <= 60; u += 3) {
			for (int z = -26; z <= 27; z += 3) {
				int a = u + hash(u, 91, z) % 2;
				int b = z + hash(u, 92, z) % 2;
				if (terrace(a, b) == 0 && toTrail(a, b) > 0.8 && Math.hypot(a, b) > 28 && speck(u, 93, z) < 0.72) {
					stele(a, b, hash(u, 94, z));
				}
			}
		}
		for (int u = 30; u <= 59; u += 4) { // sur les terrasses
			for (int z = -61; z <= 62; z += 4) {
				int g = terrace(u, z);
				if (g > 0 && terrace(u + 2, z) == g && terrace(u - 2, z) == g && terrace(u, z + 2) == g && terrace(u, z - 2) == g && speck(u, 95, z) < 0.42) {
					stele(u, z, hash(u, 96, z));
				}
			}
		}
		int[][] firs = { { 30, -9, 12 }, { 35, 24, 11 }, { 31, 9, 13 }, { 47, -24, 10 }, { 60, -25, 9 }, { 60, 25, 10 }, { 28, 26, 10 }, { 26, -58, 0 }, { 58, -56, 12 }, { 30, 40, 11 }, { 37, 60, 13 },
			{ 58, 47, 10 }, { 44, -51, 11 }, { 30, -50, 13 }, { 59, -44, 9 }, { 17, 62, 10 }, { 23, 32, 11 }, { 18, -46, 9 }, { 18, -56, 11 }, { 42, 47, 9 }, { 59, 39, 9 } };
		for (int[] f : firs) {
			if (f[2] > 0) {
				fir(f[0], f[1], f[2]);
			}
		}
	}

	// ------------------------------------------------------------------ la chapelle effondrée et ses clochers

	private void chapel() {
		// les murs du vaisseau : hauts près du chœur, cassés au milieu
		for (int z = -62; z <= -34; z++) {
			double left = 5 + 9 * noise(z, side * 7, 5, 101) + (z < -56 ? 5 : 0);
			boolean pile = Math.floorMod(z + 34, 5) == 0;
			for (int h = 0; h < left + (pile ? 2 : 0); h++) {
				boolean window = !pile && Math.abs(Math.floorMod(z + 34, 5) - 2.5) < 1.1 && h >= 2 && h <= 7;
				put(15, h, z, window ? h > left - 2 ? AIR : tint(h + z) : h == 8 ? dress.trim : wall(side * 15, h, z));
				if (pile && h < left - 1) {
					put(16, h, z, h > 6 && h > left - 3 ? AIR : dress.pillar);
				}
			}
		}
		fill(15, 0, -46, 16, 3, -44, AIR); // la porte de côté, vers la rue
		put(15, 4, -45, dress.glow);
		for (int u = 0; u <= 14; u++) { // le mur du chœur et le porche
			double left = 14 - u * 0.35 + 2 * noise(u, 3, 3, 102);
			for (int h = 0; h < left; h++) {
				boolean bay = u % 5 != 0 && u < 12 && h > 2 && h < 10 - (u % 5 == 1 || u % 5 == 4 ? 1 : 0);
				put(u, h, -62, bay ? tint(h * 2 + u) : h == 2 || h == 10 ? dress.trim : wall(side * u, h, -62));
				if (bay && h % 3 == 1) {
					put(u, h, -63, dress.glow);
				}
			}
			double gable = 16 - u * 0.9;
			for (int h = 0; h < gable && u < 10; h++) {
				double arch = Math.hypot(u, Math.max(0, h - 4)) - 3.6;
				if (arch > 0) {
					double rose = Math.hypot(u, h - 11);
					put(u, h, -34, rose < 2.3 ? tint(h + u) : arch < 1 || rose < 3.2 ? dress.trim : wall(side * u, h, -34));
				}
			}
		}
		// deux rangs de colonnes, quelques arcs encore debout
		for (int z = -58; z <= -40; z += 6) {
			boolean stands = z == -58 || z == -40 || z == -52 && side > 0 || z == -46 && side < 0;
			int top = stands ? 9 : 2 + hash(z, 103, side) % 3;
			fill(7, 0, z, 7, top, z, (x, h, v) -> h == 0 || h == 6 ? dress.trim : dress.pillar);
			if (stands) {
				put(7, 3, z, dress.glow);
				for (int u = 8; u <= 14; u++) {
					int h = 9 - (int) Math.round(Math.pow(Math.abs(u - 11) / 3.6, 2) * 3);
					put(u, h, z, dress.pillar);
					put(u, h + 1, z, wall(side * u, h + 1, z));
					if (u % 3 == 0) {
						icicle(u, h - 1, z, 2);
					}
				}
			} else { // le fût couché
				fill(8, 0, z + 1, 11, 0, z + 1, dress.pillar);
				put(12, 0, z + 1, dress.slab);
			}
		}
		for (int i = 0; i < 16; i++) { // les gravats du toit, sous la neige
			int u = 3 + hash(i, 104, side) % 11;
			int z = -61 + hash(i, 105, side) % 24;
			if (Math.hypot(u, z + 52) > HEARTH + 1.6 && Math.abs(z + 45) > 3 && (u < 7 || u > 11 || z < -50 || z > -40) && u > 2) {
				put(u, 0, z, speck(i, 106, side) < 0.4 ? snow : wall(side * u, 0, z));
				put(u, 1, z, speck(i, 107, side) < 0.5 ? snowSlab : AIR);
			}
		}
		for (int z = -43; z <= -40; z += 3) { // des bancs
			fill(3, 0, z, 5, 0, z, step(oakStair, SOUTH));
		}
		tower(13, -35);
	}

	private byte tint(int k) {
		int i = Math.floorMod(k, 4);
		return dress == west ? new byte[] { gOrange, gYellow, gRed, gOrange }[i] : dress == east ? new byte[] { gBlue, gSky, gCyan, gWhite }[i] : new byte[] { gPurple, gMagenta, gWhite, gPurple }[i];
	}

	/** Le milieu de la chapelle : l'autel, une grande faux de glace qui a crevé le toit. */
	private void chapelMiddle() {
		for (int z = -60; z <= -59; z++) {
			box(-3, 0, z, 3, 0, z, z == -60 ? polished : AIR);
		}
		box(-2, 0, -60, 2, 0, -60, polished);
		box(-3, 1, -60, 3, 1, -60, (x, h, z) -> Math.abs(x) == 3 ? AIR : Math.abs(x) == 2 ? candle : purpleCarpet);
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			brazier(5, 0, -60, 2);
		}
		turn(0);
		for (int i = 0; i <= 90; i++) { // la faux de glace
			double k = i / 90.0;
			double z = -68 * (1 - k) * (1 - k) - 116 * k * (1 - k) - 39 * k * k;
			double h = 7 * (1 - k) * (1 - k) + 40 * k * (1 - k) + 13 * k * k;
			double r = 3.4 * (1 - k) + 0.5;
			ball(0, h, z, r, (x, y, v) -> y > h + r * 0.55 ? snow : speck(x, y, v) < 0.05 ? sea : noise(x, y, v, 3, 105) < 0.35 ? blueIce : ice);
			if (i % 7 == 3 && i > 20) {
				for (int s = -1; s <= 1; s++) {
					int y = (int) h;
					while (y > 6 && !air(s, y, (int) z)) {
						y--;
					}
					if (get(s, y + 1, (int) z) == ice || get(s, y + 1, (int) z) == blueIce) {
						for (int n = 0; n < 2 + hash(i, s, 1) % 3; n++) {
							add(s, y - n, (int) z, n == 0 ? ice : gSky);
						}
					}
				}
			}
		}
	}

	/** Un clocher : un escalier tournant sur 16 marches par tour, une porte haute vers le pont, une chambre des cloches ouverte. */
	private void tower(int cu, int cz) {
		int bell = 16;
		int[][] ring = new int[16][];
		int n = 0;
		for (int a = 0; a >= -2; a--) {
			ring[n++] = new int[] { a, 2 };
		}
		for (int b = 1; b >= -2; b--) {
			ring[n++] = new int[] { -2, b };
		}
		for (int a = -1; a <= 2; a++) {
			ring[n++] = new int[] { a, -2 };
		}
		for (int b = -1; b <= 2; b++) {
			ring[n++] = new int[] { 2, b };
		}
		ring[n] = new int[] { 1, 2 };
		for (int u = -3; u <= 3; u++) {
			for (int z = -3; z <= 3; z++) {
				boolean rim = Math.max(Math.abs(u), Math.abs(z)) == 3;
				boolean corner = Math.abs(u) == 3 && Math.abs(z) == 3;
				put(cu + u, -1, cz + z, dress.tileB);
				for (int h = 0; h < bell + 7; h++) {
					int along = Math.abs(u) == 3 ? z : u;
					boolean open = h >= bell && h < bell + 5 && Math.abs(along) <= 1 || Math.abs(along) <= 0 && h % 5 == 3 && h < bell - 1 && h > 6;
					put(cu + u, h, cz + z, !rim ? AIR : corner ? dress.pillar : h == bell - 1 || h == bell + 5 ? dress.trim : open ? AIR : wall(side * (cu + u), h, cz + z));
				}
				if (corner) {
					put(cu + u, 9, cz + z, dress.glow);
				}
			}
		}
		for (int u = -2; u <= 2; u++) { // le plancher des cloches, ouvert au-dessus des dernières marches
			for (int z = -2; z <= 2; z++) {
				put(cu + u, bell - 1, cz + z, plank);
			}
		}
		for (int k = 0; k < 32; k++) {
			int[] c = ring[k % 16];
			int u = cu + c[0];
			int z = cz + c[1];
			int h = k / 2;
			if (k >= 26) {
				put(u, bell - 1, z, AIR);
			}
			if (k % 2 == 0) {
				put(u, h - 1, z, k == 0 ? dress.tileB : dress.trim);
			} else {
				put(u, h, z, dress.slab);
			}
		}
		put(cu, bell - 1, cz + 2, plank);
		fill(cu, 0, cz + 3, cu, 2, cz + 3, AIR); // portes du bas
		fill(cu, 0, cz - 3, cu, 2, cz - 3, AIR);
		fill(cu + 3, UPPER, cz - 1, cu + 3, UPPER + 2, cz + 1, AIR); // porte du pont
		fill(cu + 2, UPPER - 1, cz - 1, cu + 2, UPPER - 1, cz + 1, (x, h, z) -> z == cz ? dress.trim : KEEP);
		for (int h = 3; h < bell; h += 5) {
			put(cu, h, cz, h == 13 ? dress.glow : dress.glow);
		}
		fill(cu, 0, cz, cu, bell - 2, cz, (x, h, z) -> h % 5 == 3 ? dress.glow : dress.pillar);
		// la cloche, prise dans la glace
		fill(cu, bell + 3, cz, cu, bell + 5, cz, chain);
		for (int k = 0; k < 9; k++) {
			put(cu + k / 3 - 1, bell + 3, cz + k % 3 - 1, k == 4 ? dress.trim : gold);
		}
		put(cu, bell + 2, cz, dress.glow);
		put(cu, bell + 4, cz, gold);
		for (int u = -3; u <= 3; u++) {
			for (int z = -3; z <= 3; z++) {
				if (Math.max(Math.abs(u), Math.abs(z)) == 3 && (Math.abs(u) == 2 || Math.abs(z) == 2)) {
					icicle(cu + u, bell + 4, cz + z, 2);
				}
			}
		}
		if (side > 0) {
			spire(cu, cz, 3.9, bell + 7, 11, true);
		} else { // de ce côté, la flèche s'est brisée : même abri dessous
			spire(cu, cz, 3.9, bell + 7, 11, true);
			fill(cu - 3, bell + 13, cz - 3, cu + 3, bell + 22, cz + 3, AIR);
			put(cu, bell + 13, cz, dress.roofWorn);
			put(cu + 1, bell + 13, cz, dress.roofWorn);
		}
	}

	// ------------------------------------------------------------------ les camps

	/** Le rempart de neige du camp : trois portes, un chemin de ronde à +6, deux tours par porte. */
	private void rampart() {
		for (int z = -47; z <= 47; z++) {
			int v = Math.abs(z);
			boolean gate = v <= 2 || v >= 18 && v <= 22;
			for (int u = 62; u <= 65; u++) {
				int arch = v <= 2 ? (v == 2 ? 3 : 4) : v == 18 || v == 22 ? 3 : 4;
				for (int h = -1; h < UPPER; h++) {
					boolean open = gate && h >= 0 && h < arch;
					put(u, h, z, open ? AIR : h == UPPER - 1 ? u == 62 || u == 65 ? dress.trim : dress.tileB : h < 0 ? dress.tileB : noise(side * u, h, z, 4, 111) > 0.62 ? snow
						: Math.floorMod(z, 6) == 3 ? dress.pillar : wall(side * u, h, z));
				}
				if ((u == 62 || u == 65) && Math.floorMod(z, 3) != 0 && !(terrace(61, z) == UPPER && Math.floorMod(z, 9) < 5 && u == 62)) {
					put(u, UPPER, z, noise(z, side, 3, 112) > 0.5 ? snowBrick : dress.trim);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			for (int c : new int[] { 3, 17, 23 }) { // les piles des portes, une flamme au bout
				for (int u = 62; u <= 65; u += 3) {
					fill(u, 0, s * c, u, UPPER + 3, s * c, (x, h, z) -> h == UPPER || h == 3 ? dress.trim : dress.pillar);
					flame(u, UPPER + 4, s * c, 1);
				}
			}
			for (int z : new int[] { 9, 30 }) { // des bannières sur les deux faces
				for (int u = 61; u <= 66; u += 5) {
					for (int k = -1; k <= 1; k++) {
						for (int h = 1; h <= 4; h++) {
							if (empty(u, h, s * z + k) && (h > 1 || k == 0)) {
								put(u, h, s * z + k, k == 0 && h == 3 ? dress.glow : h == 4 ? dress.clothTrim : dress.cloth);
							}
						}
					}
				}
			}
			// deux escaliers vers le chemin de ronde
			for (int k = 0; k < 6; k++) {
				for (int u = 66; u <= 67; u++) {
					for (int w = 0; w < 2; w++) {
						int z = s * (w == 0 ? 6 + k : 41 - k);
						fill(u, 0, z, u, k, z, this::wall);
						put(u, k, z, step(dress.stair, s * (w == 0 ? 1 : -1) > 0 ? SOUTH : NORTH));
						fill(u, k + 1, z, u, k + 4, z, AIR);
					}
				}
			}
			for (int z : new int[] { 12, 13, 34, 35 }) {
				fill(66, 0, s * z, 67, UPPER - 1, s * z, (x, h, v) -> h == UPPER - 1 ? dress.tileB : wall(x, h, v));
				put(65, UPPER, s * z, AIR);
			}
		}
	}

	private void camp() {
		for (int z : new int[] { -41, -27, -13, 13, 27, 41 }) {
			mausoleum(81, z, 3, 4, 0, 5, WEST);
		}
		for (int s = -1; s <= 1; s += 2) {
			for (int z : new int[] { 7, 20, 34 }) {
				brazier(79, 0, s * z, 3);
			}
			for (int h = 1; h < 8; h++) { // de longs draps contre la glace
				for (int k = -1; k <= 1; k++) {
					put(83, h + 2, s * 20 + k, k == 0 && h % 3 == 0 ? dress.glow : h == 7 ? dress.clothTrim : dress.cloth);
				}
			}
		}
		// derrière le drapeau : un bûcher à l'ouest, une gerbe de cristaux à l'est
		fill(80, 0, -4, 83, 0, 4, dress.trim);
		fill(81, 1, -3, 83, 1, 3, dress.pillar);
		if (side < 0) {
			for (int k = 0; k < 5; k++) {
				for (int a = -2; a <= 2; a++) {
					if (k % 2 == 0 && Math.abs(a) != 1) {
						fill(81, 2 + k, a, 83, 2 + k, a, wood);
					} else if (k % 2 == 1) {
						fill(81, 2 + k, a, 83, 2 + k, a, (x, h, z) -> x == -82 ? z % 2 == 0 ? ember : gOrange : z % 2 == 0 ? wood : gOrange);
					}
				}
			}
			for (int h = 7; h < 13; h++) {
				double r = 2.4 - (h - 7) * 0.4;
				int at = h;
				disc(-82, 0, r, h, h, (x, y, z) -> Math.hypot(x + 82, z) < r - 1 ? ember : at < 9 ? gRed : at < 11 ? gOrange : gYellow);
			}
		} else {
			double[][] shards = { { 82, 0, 0, 0, 12, 1.5 }, { 82, 2, 0.12, 0.25, 9, 1.1 }, { 82, -2, 0.12, -0.25, 8, 1.1 }, { 81, 1, -0.25, 0.1, 6, 0.8 }, { 81, -3, -0.2, -0.3, 5, 0.8 },
				{ 81, 3, -0.2, 0.35, 6, 0.8 } };
			for (double[] c : shards) {
				for (double k = 0; k <= c[4]; k += 0.5) {
					double r = c[5] * Math.min(1, (c[4] - k) / 3 + 0.15);
					double at = k;
					ball(c[0] + c[2] * k, 2 + k, c[1] + c[3] * k, r, (x, h, z) -> hash(x, h, z) % 9 == 0 ? sea : at > c[4] - 2 ? gWhite : at > c[4] * 0.55 ? gSky : h % 2 == 0 ? ice : blueIce);
				}
			}
		}
	}

	// ------------------------------------------------------------------ les grands tombeaux

	/** Le grand mausolée de l'avenue : on y descend aux catacombes ; son toit plat est une étape des terrasses. */
	private void greatTomb() {
		for (int u = 43; u <= 53; u++) {
			for (int z = -7; z <= 7; z++) {
				boolean rim = u == 43 || u == 53 || Math.abs(z) == 7;
				boolean corner = (u == 43 || u == 53) && Math.abs(z) == 7;
				fill(u, -2, z, u, -1, z, (u + z & 1) == 0 ? dress.tileA : dress.tileB);
				for (int h = 0; h < UPPER; h++) {
					boolean pile = corner || Math.floorMod(u == 43 || u == 53 ? z : u - 48, 3) == 0;
					put(u, h, z, h == UPPER - 1 ? rim ? dress.trim : dress.tileB : !rim ? AIR : h == 0 ? dress.trim : pile ? dress.pillar : wall(side * u, h, z));
				}
				if (rim && Math.floorMod(u + z, 2) == 0 && !(u >= 51 && Math.abs(z) == 7)) {
					put(u, UPPER, z, dress.trim);
				}
			}
		}
		fill(43, 0, -1, 43, 3, 1, AIR); // la porte de l'avenue ; vers le camp, deux petites portes de côté
		put(43, 3, -1, dress.trim);
		put(43, 3, 1, dress.trim);
		for (int s = -1; s <= 1; s += 2) {
			fill(53, 0, s * 4, 53, 2, s * 5, AIR);
			for (int z : new int[] { 3, 6 }) { // le péristyle
				fill(42, 0, s * z, 42, 5, s * z, (x, h, v) -> h == 0 || h == 5 ? dress.trim : dress.pillar);
				put(42, 4, s * z, dress.glow);
			}
			coffin(47, 0, s * 4, true);
			put(45, 4, s * 4, dress.hung);
			put(50, 4, s * 4, dress.hung);
			fill(54, 1, s, 54, 4, s, (x, h, z) -> h == 4 ? dress.clothTrim : dress.cloth); // la fausse porte du camp
		}
		fill(54, 0, 0, 54, 4, 0, (x, h, z) -> h == 4 || h == 2 ? dress.glow : dress.trim);
		for (int z = -7; z <= 7; z++) { // le fronton
			int top = UPPER + (8 - Math.abs(z)) / 2;
			fill(42, UPPER, z, 42, top, z, (x, h, v) -> h == top ? dress.roof : Math.hypot(h - 7.4, v) < 1.2 ? dress.glow : wall(x, h, v));
			put(42, top + 1, z, Math.abs(z) % 2 == 0 ? snowSlab : dress.slab);
		}
		fill(42, UPPER - 1, -7, 42, UPPER - 1, 7, dress.trim);
		// le tambour et son dôme
		for (int u = 44; u <= 52; u++) {
			for (int z = -4; z <= 4; z++) {
				double r = Math.hypot(u - 48, z);
				if (r <= 3.6) {
					boolean window = r > 2.7 && (u == 48 || z == 0);
					fill(u, UPPER, z, u, UPPER + 3, z, (x, h, v) -> h == UPPER + 3 || h == UPPER ? dress.trim : window ? dress.flame : r > 2.7 ? wall(x, h, v) : dress.glow);
				}
			}
		}
		spire(48, 0, 4.2, UPPER + 4, 5, false);
	}

	/** La terrasse du nord : la cour des Pleureuses, une rue de mausolées, deux ponts bas au-dessus des entrées. */
	private void northYard() {
		parapets();
		mausoleum(33, -59, 3, 3, UPPER, 5, SOUTH);
		mausoleum(43, -59, 3, 3, UPPER, 6, SOUTH);
		mausoleum(53, -59, 3, 3, UPPER, 5, SOUTH);
		mausoleum(57, -34, 3, 3, UPPER, 5, WEST);
		int[][] four = { { 33, -47, EAST }, { 47, -47, WEST }, { 48, -33, WEST }, { 32, -32, EAST } };
		for (int[] m : four) {
			mourner(m[0], UPPER, m[1], m[2], m[1] < -40 ? 1.1 : 0.9);
		}
		for (int k = 0; k < 24; k++) { // le dallage de la cour, en rond autour du feu
			double a = k * Math.PI / 12;
			put((int) Math.round(40 + Math.cos(a) * 6), -1, (int) Math.round(-40 + Math.sin(a) * 6), k % 6 == 3 ? dress.glow : dress.trim);
		}
	}

	/** Les murets au bord des terrasses, avec des trous pour tirer et sauter. */
	private void parapets() {
		for (int u = 27; u <= 61; u++) {
			for (int z = -Z + 2; z <= Z - 2; z++) {
				int g = terrace(u, z);
				if (g == 0) {
					continue;
				}
				boolean edge = terrace(u - 1, z) < g || terrace(u + 1, z) < g && u < 61 || terrace(u, z - 1) < g || terrace(u, z + 1) < g;
				int k = Math.floorMod(u + z, 5);
				if (edge && k != 0) {
					put(u, g, z, k == 2 && speck(u, 121, z) < 0.5 ? dress.trim : noise(u, z, 4, 122) > 0.6 ? snowBrick : dress.wall);
					if (k == 3 && speck(u, 123, z) < 0.35) {
						put(u, g + 1, z, dress.stand);
					}
				}
			}
		}
	}

	/** La terrasse du sud et sa butte : le grand escalier, et tout en haut le tombeau resté vide. */
	private void southHill() {
		mausoleum(34, 59, 3, 3, UPPER, 5, NORTH);
		mausoleum(57, 33, 3, 3, UPPER, 5, WEST);
		mourner(32, UPPER, 34, NORTH, 0.9);
		mourner(43, HIGH, 49, WEST, 0.8);
		mourner(57, HIGH, 49, NORTH, 0.8);
		// le tombeau vide : dix colonnes, un toit de cuivre, personne dedans
		for (int u = 44; u <= 56; u++) {
			for (int z = 52; z <= 62; z++) {
				boolean rim = u == 44 || u == 56 || z == 52 || z == 62;
				put(u, HIGH - 1, z, rim ? dress.trim : (u + z & 1) == 0 ? dress.tileA : dress.tileB);
				if (rim && (u % 3 == 2 && (z == 52 || z == 62) || z % 3 == 1 && (u == 44 || u == 56))) {
					fill(u, HIGH, z, u, HIGH + 5, z, (x, h, v) -> h == HIGH || h == HIGH + 5 ? dress.trim : dress.pillar);
				}
				if (z == 62 && u > 44 && u < 56) {
					fill(u, HIGH, z, u, HIGH + 5, z, (x, h, v) -> Math.abs(Math.abs(x) - 50) < 3 && h < HIGH + 4 && h > HIGH ? tint(h + x) : wall(x, h, v));
				}
				int rise = 7 - Math.abs(u - 50);
				fill(u, HIGH + 6, z, u, HIGH + 6 + rise / 2, z, (x, h, v) -> h == HIGH + 6 + rise / 2 ? noise(x, v, 3, 131) > 0.45 ? snow : roof(x, h, v) : v == 52 ? Math.hypot(Math.abs(x) - 50, h - HIGH - 7) < 1.2 ? dress.glow
					: wall(x, h, v) : AIR);
			}
		}
		put(50, HIGH + 5, 57, dress.hung);
		put(50, HIGH + 6, 57, dress.beam);
		fill(45, HIGH + 6, 57, 55, HIGH + 6, 57, dress.beam);
		fill(49, HIGH, 58, 51, HIGH, 60, dress.pillar);
		fill(49, HIGH + 1, 58, 51, HIGH + 1, 60, (x, h, z) -> z == 60 ? dress.candle : dress.carpet);
		brazier(46, HIGH, 60, 2);
		brazier(54, HIGH, 60, 2);
	}

	// ------------------------------------------------------------------ escaliers et ponts

	private void ways() {
		// les bouches des catacombes
		flight(42, CRYPT, 0, EAST, 9, 1);
		flight(47, CRYPT, -14, EAST, 9, 1);
		flight(47, CRYPT, 14, EAST, 9, 1);
		flight(9, CRYPT, -39, NORTH, 9, 1);
		flight(14, CRYPT, 44, EAST, 9, 1);
		// des allées aux terrasses
		flight(47, 0, -40, EAST, 6, 2);
		flight(21, 0, -56, EAST, 6, 2);
		flight(37, 0, 22, SOUTH, 6, 4);
		flight(23, 0, 49, EAST, 6, 2);
		flight(48, UPPER, 38, SOUTH, 6, 5);
		for (int s = -1; s <= 1; s += 2) { // le long du grand mausolée
			fill(51, 0, s * 8, 53, UPPER - 1, s * 10, (x, h, z) -> h == UPPER - 1 ? dress.tileB : wall(x, h, z));
			flight(45, 0, s * 9, EAST, 6, 1);
			fill(51, UPPER, s * 7, 53, UPPER, s * 10, AIR);
			fill(45, UPPER - 1, s * 7, 50, UPPER - 1, s * 7, dress.trim);
			fill(53, UPPER, s * 7, 53, UPPER, s * 10, dress.trim);
			bridge(52, s * 11, 52, s * 27, UPPER);
		}
		fill(51, UPPER, -29, 53, UPPER + 2, -28, AIR);
		fill(51, UPPER, 28, 53, UPPER + 2, 29, AIR);
		bridge(17, -35, 26, -35, UPPER);
		fill(27, UPPER, -36, 28, UPPER + 2, -34, AIR);
		bridge(37, -30, 43, -30, UPPER);
		fill(36, UPPER, -31, 36, UPPER + 2, -29, AIR);
		fill(44, UPPER, -31, 44, UPPER + 2, -29, AIR);
		bridge(30, -43, 30, -37, UPPER);
		fill(29, UPPER, -44, 31, UPPER + 2, -44, AIR);
		fill(29, UPPER, -36, 31, UPPER + 2, -36, AIR);
		for (int z = -45; z <= 45; z++) { // des terrasses au rempart
			if (terrace(61, z) == UPPER && Math.floorMod(z, 9) < 5) {
				fill(61, UPPER, z, 62, UPPER + 2, z, AIR);
			}
		}
	}

	/** Un pont bas de trois blocs de large : une arche dessous, un muret bas troué, une lanterne au milieu. */
	private void bridge(int u0, int z0, int u1, int z1, int h) {
		int du = Integer.signum(u1 - u0);
		int dz = Integer.signum(z1 - z0);
		int n = Math.abs(u1 - u0) + Math.abs(z1 - z0);
		for (int k = 0; k <= n; k++) {
			double t = 2.0 * k / n - 1;
			int thick = 1 + (int) Math.round(Math.pow(Math.abs(t), 4) * 3);
			for (int w = -2; w <= 2; w++) {
				int u = u0 + du * k + dz * w;
				int z = z0 + dz * k + du * w;
				boolean rail = Math.abs(w) == 2;
				if (rail) {
					put(u, h - 1, z, dress.trim);
					put(u, h, z, k % 4 == 2 ? AIR : k % 4 == 0 ? dress.pillar : dress.slab);
					if (k == n / 2 / 4 * 4) {
						put(u, h + 1, z, dress.stand);
					}
					if (k % 3 == 1) {
						icicle(u, h - 2, z, 2);
					}
					continue;
				}
				for (int d = 1; d <= thick; d++) {
					put(u, h - d, z, d == 1 ? k % 4 == 0 ? dress.trim : dress.tileB : wall(side * u, h - d, z));
				}
				fill(u, h, z, u, h + 2, z, AIR);
			}
		}
	}

	// ------------------------------------------------------------------ le lac et sa grotte

	private static double rift(double u, double z) {
		double best = 99;
		for (double[] r : RIFT) {
			best = Math.min(best, toLine(u, z, r));
		}
		return best;
	}

	private void grotto() {
		for (int x = -18; x <= 18; x++) {
			for (int z = 30; z <= 58; z++) {
				double d = Math.hypot(x / 15.5, (z - 44) / 11.5) + 0.12 * (noise(Math.abs(x), z, 4, 141) - 0.5);
				if (d > 1.18) {
					continue;
				}
				for (int h = CRYPT - 2; h <= -3; h++) {
					double open = 1 - Math.pow(Math.max(0, h - CRYPT) / 5.6, 2) * 0.5;
					if (d < open && h >= CRYPT && h <= -4) {
						set(x, h, z, AIR);
					} else if (h < CRYPT || !air(x, h, z)) {
						double n = noise(x, h, z, 3, 142);
						set(x, h, z, h < CRYPT ? n < 0.5 ? snow : n < 0.75 ? iceBrick : ice : n < 0.3 ? blueIce : n < 0.7 ? ice : n < 0.76 ? sea : iceBrick);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int[] c : new int[][] { { 6, 47 }, { 10, 40 }, { 4, 41 } }) { // des piliers de glace
				for (int h = CRYPT; h <= -4; h++) {
					double r = 0.6 + 0.35 * Math.abs(h - CRYPT - 2.5);
					int at = h;
					for (int k = 0; k < 9; k++) {
						int u = c[0] + k / 3 - 1;
						int z = c[1] + k % 3 - 1;
						if (Math.hypot(u - c[0], z - c[1]) <= r) {
							put(u, h, z, k == 4 && at == CRYPT + 2 ? sea : (h + k) % 3 == 0 ? blueIce : ice);
						}
					}
				}
			}
			for (int i = 0; i < 40; i++) {
				int u = hash(i, 143, 1) % 14;
				int z = 35 + hash(i, 144, 1) % 19;
				int h = -4;
				while (h > CRYPT + 3 && !empty(u, h, z)) {
					h--;
				}
				if (rift(u, z) > 2.2) {
					icicle(u, h, z, 1 + hash(i, 145, 1) % 2);
				}
			}
			for (int[] c : new int[][] { { 2, 50 }, { 12, 48 }, { 8, 52 } }) {
				if (empty(c[0], CRYPT, c[1])) {
					brazier(c[0], CRYPT, c[1], 2);
				}
			}
		}
		turn(0);
	}

	/** Le lac : de la glace fendue, des plaques soulevées, une barque prise, un îlot pour le feu, et la grande fente ouverte. */
	private void lake() {
		for (int x = -23; x <= 23; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = 26; z <= 61; z++) {
				double d = pond(x, z) + 0.05 * (noise(u, z, 4, 151) - 0.5);
				if (d > 1 || Math.hypot(x, z - 52) < HEARTH + 1.4 || Math.abs(x) >= 18 && Math.abs(z - 44) <= 2) {
					continue;
				}
				double n = noise(x, z, 5, 152);
				double vein = Math.abs(noise(u, z, 7, 153) - 0.5);
				boolean path = Math.abs(x) < 3 && z < 50; // un passage enneigé, qui ne glisse pas
				set(x, -1, z, path || n > 0.68 ? snow : d > 0.93 ? iceBrick : vein < 0.03 ? gSky : vein < 0.055 ? blueIce : n < 0.4 ? ice : iceBrick);
				set(x, -2, z, vein < 0.03 ? blueIce : ice);
				set(x, -3, z, ice);
				double open = rift(u, z);
				if (open < 1.15) {
					for (int h = -1; h >= CRYPT; h--) {
						set(x, h, z, u > 14 && h < -3 ? KEEP : AIR);
					}
				} else if (open < 2.4 && !path) { // la neige au bord, et des plaques soulevées au nord de la fente
					set(x, -1, z, snow);
					if (speck(u, 154, z) < 0.4 && rift(u, z + 1) < open) {
						set(x, 0, z, open < 1.8 ? iceBrick : snowSlab);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			// une arête de glace dressée, d'où l'on s'abrite
			for (int[] c : new int[][] { { 13, 34, 5 }, { 8, 45, 4 }, { 16, 52, 5 }, { 5, 31, 3 } }) {
				for (int k = -2; k <= 2; k++) {
					int top = c[2] - Math.abs(k) - (k > 0 ? 1 : 0);
					for (int h = 0; h < top; h++) {
						put(c[0] + k, h, c[1] + (h > 2 ? 1 : 0), h == top - 1 ? gWhite : h % 2 == 0 ? iceBrick : ice);
						put(c[0] + k, h, c[1] + 1, h == top - 1 ? snowSlab : h % 2 == 0 ? ice : blueIce);
					}
				}
			}
			for (int k = -3; k <= 3; k++) { // la barque des passeurs, prise dans la glace
				int half = Math.abs(k) == 3 ? 0 : 1;
				for (int w = -half; w <= half; w++) {
					put(11 + k, 0, 56 + w, Math.abs(w) == half ? wood : plank);
				}
			}
			put(11, 1, 56, dress.post);
			put(11, 2, 56, dress.stand);
			for (int k = 0; k < 9; k++) { // le tas de neige sous la fente
				put(7 + k / 3, CRYPT, 37 + k % 3, k == 4 ? snow : snowSlab);
			}
		}
		turn(0);
	}

	// ------------------------------------------------------------------ la neige et les lumières

	/** Une mince couche de neige sur tout ce qui voit le ciel, des congères au pied des murs. */
	private void snowfall() {
		for (int x = -X + 1; x < X; x++) {
			for (int z = -Z + 1; z < Z; z++) {
				int h = top(x, z);
				if (h < 0 || h > 40 || !full[get(x, h - 1, z)] || Math.hypot(x, z) < STAGE + 3) {
					continue;
				}
				byte under = get(x, h - 1, z);
				boolean roofed = h > 2 && terrace(Math.abs(x), z) != h;
				double n = noise(x, z, 5, 161) + (speck(x, 162, z) - 0.5) * 0.35;
				boolean lamp = under == sea || under == ember || under == pearl || under == ochre;
				if (!lamp && under != snow && under != ice && under != blueIce && roofed && n > 0.32) {
					set(x, h, z, cover);
				}
				if (h < 3 && under == snow && Math.abs(x) < 61 && toTrail(Math.abs(x), z) > 0.6) { // au pied des murs
					int walls = 0;
					for (int k = 0; k < 4; k++) {
						walls += full[get(x + (k == 0 ? 1 : k == 1 ? -1 : 0), h + 1, z + (k == 2 ? 1 : k == 3 ? -1 : 0))] ? 1 : 0;
					}
					if (walls == 1 && n > 0.35) {
						set(x, h, z, n > 0.6 ? snow : snowSlab);
					}
				}
			}
		}
	}

	/** Autour de chaque feu à rallumer : un rond de pierre gravée et quatre lampes basses. */
	private void hearths() {
		for (BlockPos p : FIRES) {
			turn(Integer.signum(p.getX()));
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					double r = Math.hypot(x, z);
					if (r <= HEARTH + 0.7) {
						box(p.getX() + x, 0, p.getZ() + z, p.getX() + x, 4, p.getZ() + z, AIR);
						set(p.getX() + x, -1, p.getZ() + z, r > HEARTH - 0.3 ? dress.trim : r > 2.4 ? dress.tileB : r < 0.5 ? dress.glow : r < 1.5 ? dress.trim : dress.tileA);
						set(p.getX() + x, -2, p.getZ() + z, polished);
					}
				}
			}
			for (int k = 0; k < 4; k++) {
				int x = p.getX() + (k < 2 ? 3 : -3);
				int z = p.getZ() + (k % 2 == 0 ? 3 : -3);
				if (air(x, 0, z) && full[get(x, -1, z)]) {
					set(x, 0, z, dress.pillar);
					set(x, 1, z, dress.stand);
				}
			}
		}
		turn(0);
	}

	private static int auroraZ(int x, int s) {
		return (int) Math.round(s * (93 + 6 * Math.sin(x * 0.055 + s) + 3 * Math.sin(x * 0.13) - 46 * Math.pow(x / 112.0, 2)));
	}

	/** Deux rideaux de verre teinté dans le ciel, éclairés par-derrière : vert en bas, violet en haut. */
	private void aurora() {
		for (int s = -1; s <= 1; s += 2) {
			for (int x = -HX; x <= HX; x++) {
				int z0 = auroraZ(x, s);
				int z1 = auroraZ(Math.min(x + 1, HX), s);
				double ray = noise(x, s * 50, 3.2, 171);
				int low = (int) Math.round(49 + 4 * Math.sin(x * 0.07 + 2 * s) - 4 * ray);
				int high = (int) Math.round(61 + 5 * Math.sin(x * 0.045 - s) + 11 * ray);
				for (int h = low; h <= Math.min(high, UP - 2); h++) {
					double k = (h - low) / (double) (high - low);
					for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
						set(x, h, z, k < 0.4 ? gLime : k < 0.6 ? gCyan : k < 0.8 ? gPurple : gMagenta);
					}
				}
				box(x, 54, z0, x, 54, z1, gLime);
				if (x % 3 == 0) {
					for (int h = low + 2; h < high; h += 5) {
						add(x, h, (s > 0 ? Math.max(z0, z1) : Math.min(z0, z1)) + s, glow);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ la loge

	/** La salle des veilleurs, en haut d'une falaise de glace : une grande baie sur toute la ville, deux âtres, une charpente. */
	private void lodgeHall() {
		int f = LODGE;
		int z0 = LODGE_Z - 13;
		int z1 = LODGE_Z + 13;
		int w = 17;
		for (int x = -w - 9; x <= w + 9; x++) { // la falaise
			for (int z = z0 - 6; z <= z1 + 7; z++) {
				double d = Math.max(Math.abs(x) - w - 1, Math.max(z0 - 1 - z, z - z1 - 1));
				for (int h = -DEPTH; h < f; h++) {
					double out = 5.5 - Math.max(0, h) * 0.16 + 2.5 * (noise(x, h * 0.3, z, 4, 181) - 0.5);
					if (d <= Math.max(0, out) && z < -Z + 1) {
						base(x, z, bedrock);
						set(x, h, z, d > out - 1.5 && noise(x, h * 0.2, z, 2.5, 182) > 0.6 ? snowBrick : iceBody(x, h, z, f - h, 3));
					}
				}
			}
		}
		for (int x = -w - 1; x <= w + 1; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = z0 - 1; z <= z1 + 1; z++) {
				boolean shell = Math.abs(x) >= w || z <= z0 || z > z1;
				int k = w + 1 - Math.abs(x);
				int eave = f + 7;
				int top = eave + k * 7 / 18;
				set(x, f - 1, z, polished);
				for (int h = f; h <= top; h++) {
					boolean pile = Math.abs(x) >= w && Math.floorMod(z - LODGE_Z, 5) == 0;
					set(x, h, z, h == top ? noise(x, z, 4, 183) > 0.4 ? snow : roof(x, h, z) : h == top - 1 ? oak : shell ? pile ? dress.pillar : h == f || h == eave - 1 ? dress.trim : wall(x, h, z) : AIR);
				}
				if (!shell) {
					set(x, f - 1, z, Math.abs(x) <= 1 ? violet : Math.abs(x) == 2 ? pale : Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0 ? polished : (x + z & 1) == 0 ? dress.tileA : dress.tileB);
					if (Math.floorMod(z - LODGE_Z, 5) == 0) { // la charpente
						set(x, top - 2, z, beam);
						if (Math.abs(x) == 6 || Math.abs(x) == 12) {
							set(x, top - 3, z, beam);
							set(x, top - 4, z, dress.hung);
						}
						if (Math.abs(x) >= w - 2) {
							set(x, eave - 1, z, beam);
						}
					}
				}
			}
		}
		// la grande baie vers la ville : du verre clair entre des meneaux fins
		for (int x = -13; x <= 13; x++) {
			int high = f + 5 + (int) Math.round(4.6 * Math.sqrt(1 - x * x / 190.0));
			for (int h = f + 1; h <= high; h++) {
				byte b = Math.abs(x) == 13 || h == high ? pale : Math.floorMod(x, 6) == 3 && x != 3 && x != -3 ? pale : h > f + 7 ? tintOf(x, h) : clear;
				set(x, h, z1 + 1, b);
			}
			set(x, f, z1 + 1, Math.floorMod(x, 6) == 3 && Math.abs(x) != 3 || Math.abs(x) == 13 ? pale : clear);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int z = LODGE_Z - 10; z <= LODGE_Z + 10; z += 5) { // les fenêtres des côtés
				if (z == LODGE_Z) {
					continue;
				}
				for (int h = f + 2; h <= f + 5; h++) {
					for (int t = 1; t <= 3; t++) {
						put(w, h, z + t - 2 + (z < LODGE_Z ? 2 : -2) - 0, h == f + 5 && t != 2 ? dress.trim : tint(h + t));
						put(w + 1, h, z + t - 2 + (z < LODGE_Z ? 2 : -2), h == f + 3 && t == 2 ? dress.glow : AIR);
					}
				}
			}
			// l'âtre
			fill(w - 2, f, LODGE_Z - 2, w - 1, f + 6, LODGE_Z + 2, (x, h, z) -> Math.abs(z - LODGE_Z) == 2 || h > f + 3 ? h == f + 4 ? dress.trim : dress.pillar : AIR);
			fill(w - 1, f, LODGE_Z - 1, w - 1, f + 3, LODGE_Z + 1, dress.trim);
			fill(w - 2, f, LODGE_Z - 1, w - 2, f, LODGE_Z + 1, dress.pillar);
			for (int k = -1; k <= 1; k++) {
				put(w - 2, f + 1, LODGE_Z + k, dress.glow);
				put(w - 2, f + 2, LODGE_Z + k, k == 0 ? dress.flameTop : dress.flame);
			}
			// des bancs tournés vers la baie, une table, des livres
			for (int z = LODGE_Z + 7; z <= LODGE_Z + 10; z += 3) {
				fill(5, f, z, 12, f, z, step(oakStair, NORTH));
			}
			fill(10, f, LODGE_Z - 9, 13, f, LODGE_Z - 8, oak);
			fill(10, f + 1, LODGE_Z - 9, 13, f + 1, LODGE_Z - 8, (x, h, z) -> Math.abs(x) == 11 && z == LODGE_Z - 9 ? dress.candle : dress.carpet);
			fill(8, f, z0 + 1, 8, f + 6, z0 + 1, dress.pillar);
			fill(4, f + 1, z0 + 1, 6, f + 6, z0 + 1, (x, h, z) -> h == f + 6 ? dress.clothTrim : Math.abs(x) == 5 && h == f + 4 ? dress.glow : dress.cloth);
			for (int z = LODGE_Z - 5; z <= LODGE_Z + 5; z += 5) {
				put(14, f, z + (z < LODGE_Z ? -1 : z > LODGE_Z ? 1 : 0) * 1, z == LODGE_Z ? AIR : dress.pillar);
				put(14, f + 1, z + (z < LODGE_Z ? -1 : z > LODGE_Z ? 1 : 0) * 1, z == LODGE_Z ? AIR : dress.stand);
			}
			for (int h = 6; h < f - 3; h += 7) { // dehors, des lumières prises dans la falaise
				for (int u = 5; u <= 15; u += 5) {
					int z = -Z;
					while (z > z1 - 2 && empty(u, h, z)) {
						z--;
					}
					put(u, h, z, dress.flame);
					put(u, h + 1, z, dress.flame);
					put(u, h, z - 1, dress.glow);
					put(u, h + 1, z - 1, dress.glow);
				}
			}
			for (int z = z0 + 2; z <= z1; z += 4) {
				icicle(w + 2, f - 2, z, 3);
			}
		}
		turn(0);
		mourner(0, f, z0 + 3, SOUTH, 0.75);
		for (int x = -12; x <= 12; x += 6) {
			for (int z = LODGE_Z - 9; z <= LODGE_Z + 9; z += 6) {
				if (air(x, f + 5, z)) {
					set(x, f + 5, z, glow);
				}
			}
		}
	}

	private byte tintOf(int x, int h) {
		return x < -4 ? (x + h & 1) == 0 ? gOrange : gYellow : x > 4 ? (x + h & 1) == 0 ? gSky : gBlue : (x + h & 1) == 0 ? gLime : gCyan;
	}

	// ------------------------------------------------------------------ sûreté

	private void clearPlaces() {
		disc(0, 0, STAGE + 0.5, 0, STAGE_HEIGHT - 1, (x, h, z) -> AIR);
		List<BlockPos> free = new ArrayList<>(spawns);
		for (BlockPos p : free) {
			carve(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, 3, p.getZ() + 1);
			box(p.getX() - 1, -1, p.getZ() - 1, p.getX() + 1, -1, p.getZ() + 1, (x, h, z) -> full[get(x, h, z)] ? KEEP : snow);
		}
		for (BlockPos p : FIRES) {
			disc(p.getX(), p.getZ(), HEARTH, 0, 4, (x, h, z) -> AIR);
		}
		for (int s = -1; s <= 1; s += 2) {
			disc(s * 74, 0, 4.4, 0, 5, (x, h, z) -> AIR);
		}
		for (int i = 0; i < 16; i++) {
			carve((i % 7 - 3) * 2, LODGE, LODGE_Z + i / 7 * 2, (i % 7 - 3) * 2, LODGE + 3, LODGE_Z + i / 7 * 2);
		}
	}

	/** Bouche les petits trous d'où l'on ne pourrait pas ressortir en sautant. */
	private void fillPits() {
		int[][] sides = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
		for (int h = 0; h < 45; h++) {
			for (int x = 1 - X; x < X; x++) {
				for (int z = 1 - Z; z < Z; z++) {
					if (!air(x, h, z) || !full[get(x, h - 1, z)] || !air(x, h + 1, z)) {
						continue;
					}
					List<int[]> pit = new ArrayList<>(List.of(new int[] { x, z }));
					boolean shut = true;
					for (int i = 0; i < pit.size() && shut; i++) {
						for (int[] s : sides) {
							int px = pit.get(i)[0] + s[0];
							int pz = pit.get(i)[1] + s[1];
							if (pit.stream().anyMatch(p -> p[0] == px && p[1] == pz)) {
								continue;
							}
							boolean low = full[get(px, h, pz)];
							boolean high = full[get(px, h + 1, pz)];
							if (high || low && (full[get(px, h + 2, pz)] || full[get(pit.get(i)[0], h + 2, pit.get(i)[1])])) {
								continue;
							}
							if (low || !air(px, h, pz) || !full[get(px, h - 1, pz)] || pit.size() > 8) {
								shut = false;
								break;
							}
							pit.add(new int[] { px, pz });
						}
					}
					if (shut) {
						for (int[] p : pit) {
							set(p[0], h, p[1], get(p[0], h - 1, p[1]));
						}
					}
				}
			}
		}
	}
}
