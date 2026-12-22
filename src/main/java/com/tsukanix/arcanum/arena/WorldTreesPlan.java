package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;

/**
 * La Forêt des arbres-mondes : elle pousse dans la souche éclatée d'un arbre encore plus grand. Des troncs hauts comme des tours, et
 * trois étages (le sol moussu, les passerelles à +13, la canopée à +26) reliés par des racines en rampe, des escaliers tournants dans
 * les troncs et des branches larges. Au milieu, une clairière ronde où dort le Cœur-racine, sous une trouée de ciel.
 *
 * <p>Le terrain est le même des deux côtés, en miroir : on ne dessine qu'une moitié ({@code u >= 0}), deux fois. Seuls les bois, les
 * feuillages et les couleurs changent : rouge et cerisier à l'ouest, bleu et bouleau à l'est.
 */
public final class WorldTreesPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon plat et libre de la clairière, sur {@link #STAGE_HEIGHT} blocs de haut. */
	public static final int STAGE = 20;
	public static final int STAGE_HEIGHT = 14;
	/** Hauteur des passerelles et de la canopée au-dessus du sol. */
	public static final int MIDDLE = 13;
	public static final int CROWN = 26;
	/** Où se tenir pour purifier chaque source (pieds) : au sol, sur les passerelles, dans la canopée. */
	public static final List<BlockPos> SPRINGS = List.of(new BlockPos(-44, FLOOR, 34), new BlockPos(46, FLOOR + MIDDLE, 22), new BlockPos(0, FLOOR + CROWN, -48));
	/** Les six lanternes de l'énigme, au bord de la clairière (pieds de celui qui passe dessous). */
	public static final List<BlockPos> LANTERNS = ring(6, 17, 0);
	/** Où poussent les racines du Cœur-racine (pieds). */
	public static final List<BlockPos> ROOTS = ring(4, 14, Math.PI / 4);

	private static final int DEPTH = 14;
	private static final int UP = 78;
	private static final int HX = 116;
	private static final int HZ = 112;
	static final int X = 88;
	static final int Z = 72;
	private static final int CORNER = 50;
	private static final int LODGE = 40;
	private static final int LODGE_Z = -90;
	/** Largeur d'un balcon autour d'un tronc. */
	private static final double RING = 3.9;

	/** Les bois et les couleurs d'un côté de la forêt. */
	private record Dress(byte dark, byte mid, byte light, byte pale, byte cut, byte plank, byte trim, byte slab, byte[] stair, byte low, byte leaf, byte high, byte accent,
		byte cloth, byte trimCloth, byte cap, byte glow) {
	}

	/** Un arbre-monde, vu dans la moitié est : pied, rayon, hauteur, crêtes de l'écorce. */
	private record Tree(int u, int z, double r, int top, int seed) {
		double angle(double x, double y) {
			return Math.toDegrees(Math.atan2(y - z, x - u));
		}
	}

	private static final Tree NORTH_TREE = new Tree(0, -48, 9, CROWN - 1, 3);
	private static final Tree SOUTH_TREE = new Tree(0, 56, 8, 52, 5);
	private static final Tree A = new Tree(34, -26, 7, 46, 11);
	private static final Tree B = new Tree(28, 30, 6.2, 48, 17);
	private static final Tree C = new Tree(56, 0, 9, 56, 23);
	private static final Tree D = new Tree(60, 44, 7, 58, 31);
	private static final Tree E = new Tree(62, -44, 7, 47, 41);
	/** La haute souche qui porte la source du milieu. */
	private static final Tree STUMP = new Tree(46, 22, 6.6, MIDDLE - 1, 47);
	private static final Tree[] HALF = { A, B, C, D, E, STUMP };
	private static final Tree[] ALL = { NORTH_TREE, SOUTH_TREE, A, B, C, D, E, STUMP };

	/** Sentiers au sol, dans la moitié est : { u, z, u, z, demi-largeur }. */
	private static final double[][] TRAILS = { { 78, 0, 20, 0, 3 }, { 75, -36, 75, 36, 4 }, { 0, -20, 0, -36, 3 }, { 0, 20, 0, 44, 3 }, { 75, -30, 48, -34, 2.4 }, { 48, -34, 40, -14, 2.4 },
		{ 40, -14, 18, -12, 2.4 }, { 48, -34, 18, -44, 2.2 }, { 18, -44, 0, -36, 2.2 }, { 75, 34, 72, 28, 2.4 }, { 44, 34, 36, 14, 2.4 }, { 36, 14, 18, 10, 2.4 }, { 44, 34, 47, 54, 2.2 },
		{ 47, 54, 20, 56, 2.2 }, { 20, 56, 12, 40, 2.2 }, { 12, 40, 0, 32, 2.2 }, { 44, 34, 58, 30, 2.2 }, { 58, 30, 75, 20, 2.2 } };
	/** Les terriers, dans la moitié est : { u, h, z, demi-largeur }, dans l'ordre. */
	private static final double[][] BURROW = { { 25, 0, -9, 2 }, { 38, -7, -9, 2 }, { 48, -7, -14, 2.2 }, { 58, -7, -17, 2 }, { 71, 0, -21, 2 } };
	private static final double[][] BURROW_SOUTH = { { 48, -7, -14, 2 }, { 50, -7, 0, 3.4 }, { 48, -7, 11, 2 }, { 35, 0, 15, 2 } };
	/** Les veines de sève lumineuse, des sources vers la clairière : { u, z, u, z }. */
	private static final double[][] VEINS = { { 44, 34, 36, 21 }, { 36, 21, 19, 14 }, { 46, 13, 32, 7 }, { 32, 7, 20, 5 }, { 1, -37, -2, -29 }, { -2, -29, 1, -20 } };

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte podzol = add(Blocks.PODZOL);
	private final byte coarse = add(Blocks.COARSE_DIRT);
	private final byte rooted = add(Blocks.ROOTED_DIRT);
	private final byte clay = add(Blocks.PACKED_MUD);
	private final byte mud = add(Blocks.MUD);
	private final byte mudRoots = add(Blocks.MUDDY_MANGROVE_ROOTS);
	private final byte dirt = add(Blocks.DIRT);
	private final byte tuff = add(Blocks.TUFF);
	private final byte cobble = add(Blocks.MOSSY_COBBLESTONE);
	private final byte darkOak = add(Blocks.DARK_OAK_WOOD);
	private final byte spruce = add(Blocks.SPRUCE_WOOD);
	private final byte oak = add(Blocks.OAK_WOOD);
	private final byte jungle = add(Blocks.JUNGLE_WOOD);
	private final byte mangrove = add(Blocks.MANGROVE_WOOD);
	private final byte paleOak = add(Blocks.PALE_OAK_WOOD);
	private final byte cutDark = add(Blocks.STRIPPED_DARK_OAK_WOOD);
	private final byte cutSpruce = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte cutOak = add(Blocks.STRIPPED_OAK_WOOD);
	private final byte cutJungle = add(Blocks.STRIPPED_JUNGLE_WOOD);
	private final byte cutBirch = add(Blocks.STRIPPED_BIRCH_WOOD);
	private final byte darkPlank = add(Blocks.DARK_OAK_PLANKS);
	private final byte sprucePlank = add(Blocks.SPRUCE_PLANKS);
	private final byte junglePlank = add(Blocks.JUNGLE_PLANKS);
	private final byte oakPlank = add(Blocks.OAK_PLANKS);
	private final byte jungleSlab = add(Blocks.JUNGLE_SLAB);
	private final byte spruceSlab = add(Blocks.SPRUCE_SLAB);
	private final byte oakSlab = add(Blocks.OAK_SLAB);
	private final byte[] mangroveStair = stairs(Blocks.MANGROVE_STAIRS);
	private final byte[] darkStair = stairs(Blocks.DARK_OAK_STAIRS);
	private final byte leafOak = leaves(Blocks.OAK_LEAVES);
	private final byte leafDark = leaves(Blocks.DARK_OAK_LEAVES);
	private final byte leafJungle = leaves(Blocks.JUNGLE_LEAVES);
	private final byte leafSpruce = leaves(Blocks.SPRUCE_LEAVES);
	private final byte leafBirch = leaves(Blocks.BIRCH_LEAVES);
	private final byte leafAzalea = leaves(Blocks.AZALEA_LEAVES);
	private final byte leafFlower = leaves(Blocks.FLOWERING_AZALEA_LEAVES);
	private final byte leafCherry = leaves(Blocks.CHERRY_LEAVES);
	private final byte leafPale = leaves(Blocks.PALE_OAK_LEAVES);
	private final byte fence = fence(Blocks.SPRUCE_FENCE);
	private final byte verdant = add(Blocks.VERDANT_FROGLIGHT);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte ember = add(Blocks.SHROOMLIGHT);
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte lime = add(Blocks.STAINED_GLASS.lime());
	private final byte clear = add(Blocks.GLASS);
	private final byte emerald = add(Blocks.CONCRETE.lime());
	private final byte gem = add(Blocks.EMERALD_BLOCK);
	private final byte stem = add(Blocks.MUSHROOM_STEM);
	private final byte redCap = add(Blocks.RED_MUSHROOM_BLOCK);
	private final byte blueCap = add(Blocks.WARPED_WART_BLOCK);
	private final byte brownCap = add(Blocks.BROWN_MUSHROOM_BLOCK);
	private final byte red = add(Blocks.CONCRETE.red());
	private final byte blue = add(Blocks.CONCRETE.blue());
	private final byte gold = add(Blocks.CONCRETE.yellow());
	private final byte white = add(Blocks.CONCRETE.lightBlue());
	private final byte fern = add(Blocks.FERN);
	private final byte grass = add(Blocks.SHORT_GRASS);
	private final byte carpet = add(Blocks.MOSS_CARPET);
	private final byte bush = add(Blocks.AZALEA);
	private final byte flowerBush = add(Blocks.FLOWERING_AZALEA);
	private final byte litter = add(Blocks.LEAF_LITTER);
	private final byte firefly = add(Blocks.FIREFLY_BUSH);
	private final byte wild = add(Blocks.WILDFLOWERS);
	private final byte spore = add(Blocks.SPORE_BLOSSOM);
	private final byte hangRoots = add(Blocks.HANGING_ROOTS);
	private final byte vine = add(Blocks.CAVE_VINES_PLANT);
	private final byte berries = add(Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, true));
	/** Le bout d'une liane, trop vieux pour pousser encore. */
	private final byte tip = add(Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE));
	private final byte tipLit = add(Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE).setValue(CaveVines.BERRIES, true));
	/** Lichen accroché au bloc du nord, du sud, de l'ouest, de l'est. */
	private final byte[] lichen = lichen();

	private final Dress west = new Dress(darkOak, mangrove, jungle, cutJungle, cutDark, junglePlank, darkPlank, jungleSlab, mangroveStair, leafDark, leafJungle, leafAzalea, leafCherry,
		red, gold, redCap, ember);
	private final Dress east = new Dress(darkOak, spruce, oak, paleOak, cutSpruce, sprucePlank, darkPlank, spruceSlab, darkStair, leafSpruce, leafOak, leafBirch, leafPale, blue, white,
		blueCap, pearl);
	private final Dress middle = new Dress(darkOak, spruce, oak, cutOak, cutOak, oakPlank, darkPlank, oakSlab, darkStair, leafDark, leafOak, leafAzalea, leafFlower, emerald, gold,
		brownCap, verdant);

	private final List<BlockPos> spawns;
	/** Hauteur des pieds sur le terrain, avant les arbres. */
	private int[][] ground;
	private boolean[] full;
	private boolean[] hard;
	/** Le côté en cours de dessin : 1 à l'est, -1 à l'ouest. */
	private int side = 1;
	private Dress dress;

	WorldTreesPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -36; z <= 36; z += 8) {
				out.add(feet(side * 76, 0, z));
			}
		}
		spawns = List.copyOf(out);
	}

	private byte leaves(Block block) {
		return add(block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	private byte[] lichen() {
		Direction[] dirs = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };
		byte[] out = new byte[4];
		for (int i = 0; i < 4; i++) {
			out[i] = add(Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(dirs[i]), true));
		}
		return out;
	}

	private static List<BlockPos> ring(int n, double radius, double turn) {
		List<BlockPos> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			double a = turn + i * Math.PI * 2 / n;
			out.add(new BlockPos((int) Math.round(Math.cos(a) * radius), FLOOR, (int) Math.round(Math.sin(a) * radius)));
		}
		return List.copyOf(out);
	}

	// ------------------------------------------------------------------ jouer

	@Override
	public boolean draft() {
		return true;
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
		return feet(team == 1 ? -78 : 78, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return edge(x, z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Distance au bord de la zone de jeu, négative dedans. */
	private static double edge(double x, double z) {
		double qx = Math.abs(x) - (X - CORNER);
		double qz = Math.abs(z) - (Z - CORNER);
		return Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) + Math.min(Math.max(qx, qz), 0) - CORNER;
	}

	// ------------------------------------------------------------------ dessin

	@Override
	protected void draw() {
		full = new boolean[128];
		hard = new boolean[128];
		for (int b = 0; b < 128; b++) {
			try {
				full[b] = state((byte) b).isSolidRender();
				hard[b] = full[b] || state((byte) b).getBlock() instanceof LeavesBlock;
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		turn(0);
		terrain();
		greatStump();
		motherTree();
		// 1. les troncs et leurs racines
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (Tree t : HALF) {
				trunk(t);
			}
			rimTrees();
		}
		turn(0);
		trunk(NORTH_TREE);
		trunk(SOUTH_TREE);
		// 2. les étages, puis ce qui les relie
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			insides();
			crowns();
		}
		turn(0);
		middleTrees();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			links();
			groundworks();
			camp();
		}
		turn(0);
		stageFloor();
		stageRoots();
		spring(0, CROWN, -48, true);
		fillPits();
		// 3. ce qui pousse et ce qui pend
		undergrowth();
		clearPlaces();
		hangings();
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

	private boolean solid(int u, int h, int z) {
		return full[see(u, h, z)];
	}

	/** Escalier qui monte vers ce côté de la moitié est, retourné à l'ouest. */
	private byte step(byte[] stair, int towards) {
		return stair[side < 0 && towards >= WEST ? WEST + EAST - towards : towards];
	}

	/** Un sol dont les pieds sont à {@code height}, au demi-bloc près : dalle ou bloc plein. */
	private void tread(int u, double height, int z, byte block, byte slab, int thick) {
		int half = (int) Math.round(height * 2);
		int h = Math.floorDiv(half, 2);
		for (int k = 1; k <= thick; k++) {
			put(u, h - k, z, block);
		}
		if ((half & 1) == 1) {
			put(u, h, z, slab);
		}
	}

	private static double around(double degrees) {
		double a = degrees % 360;
		return a < 0 ? a + 360 : a;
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

	// ------------------------------------------------------------------ le sol

	private static double toTrail(double ax, double z) {
		double best = 99;
		for (double[] r : TRAILS) {
			best = Math.min(best, toLine(ax, z, r) - r[4]);
		}
		return best;
	}

	/** Combien le terrain a le droit de bouger ici : 0 aux endroits plats, 1 dans les sous-bois. */
	private static double wildness(double ax, double z) {
		double w = Math.min((Math.hypot(ax, z) - 25) / 7, (toTrail(ax, z) - 0.6) / 5);
		for (Tree t : ALL) {
			w = Math.min(w, (Math.hypot(ax - t.u, z - t.z) - t.r * 1.5) / 5);
		}
		w = Math.min(w, (Math.hypot(ax - 44, z - 34) - 5) / 4);
		for (double[][] b : new double[][][] { BURROW, BURROW_SOUTH }) {
			for (int i = 1; i < b.length; i++) {
				w = Math.min(w, (toLine(ax, z, new double[] { b[i - 1][0], b[i - 1][2], b[i][0], b[i][2] }) - 2.5) / 4);
			}
		}
		return smooth(w);
	}

	private void terrain() {
		ground = new int[HX * 2 + 1][HZ * 2 + 1];
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double ax = Math.abs(x);
				double rise = 7.5 * noise(ax, z, 13, 5) - 2.2 + 1.2 * noise(ax, z, 5, 6);
				ground[x + HX][z + HZ] = edge(x, z) > 4 ? 0 : (int) Math.round(Math.clamp(rise, -2, 5) * wildness(ax, z));
			}
		}
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				if (edge(x, z) > 8) {
					continue;
				}
				base(x, z, bedrock);
				int g = feetAt(x, z);
				for (int h = -DEPTH; h < g; h++) {
					set(x, h, z, h == g - 1 ? soil(x, z) : deepSoil(x, h, z, g));
				}
			}
		}
	}

	private int feetAt(int x, int z) {
		return Math.abs(x) > HX || Math.abs(z) > HZ ? 0 : ground[x + HX][z + HZ];
	}

	private byte soil(int x, int z) {
		double n = noise(x, z, 9, 11) + (speck(x, 1, z) - 0.5) * 0.35;
		double trail = toTrail(Math.abs(x), z) + 1.6 * (noise(x, z, 4, 12) - 0.5) + speck(x, 2, z) * 0.8;
		if (trail < -0.6) {
			return n < 0.3 ? coarse : n < 0.62 ? clay : n < 0.72 ? rooted : podzol;
		}
		if (trail < 0.8) {
			return n < 0.45 ? podzol : n < 0.6 ? rooted : moss;
		}
		return n < 0.24 ? podzol : n < 0.31 ? rooted : n < 0.8 ? moss : n < 0.86 ? mud : n < 0.93 ? podzol : mudRoots;
	}

	private byte deepSoil(int x, int h, int z, int g) {
		double n = noise(x, h * 1.5, z, 5, 13) + (speck(x, h, z) - 0.5) * 0.3;
		if (h > g - 4) {
			return n < 0.45 ? rooted : n < 0.7 ? dirt : mudRoots;
		}
		return n < 0.3 ? mudRoots : n < 0.48 ? rooted : n < 0.6 ? clay : n < 0.74 ? dirt : n < 0.86 ? tuff : cobble;
	}

	// ------------------------------------------------------------------ la grande souche qui entoure la forêt

	/** Hauteur du bord éclaté : de longues échardes, plus hautes par endroits. */
	private double rim(int x, int z) {
		double ax = Math.abs(x);
		double turn = Math.toDegrees(Math.atan2(z, ax));
		double big = noise(turn, 0, 23, 71);
		double tooth = noise(turn, 0, 6.5, 72);
		double thin = noise(turn, 0, 2.4, 73);
		return 9 + 22 * big * big + 15 * Math.pow(tooth, 2.2) + 8 * thin * tooth;
	}

	private void greatStump() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = edge(x, z);
				if (s < -5 || s > 30) {
					continue;
				}
				double ax = Math.abs(x);
				double turn = Math.toDegrees(Math.atan2(z, ax));
				double ridge = Math.pow(0.5 + 0.5 * Math.cos(Math.toRadians(turn * 17) + 5 * noise(turn, 0, 14, 74)), 1.4);
				double top = rim(x, z) - Math.abs(s - 3) * 0.7;
				double inner = -1.5 - 2.5 * noise(ax, z, 9, 75);
				for (int h = -DEPTH; h < UP && h < top; h++) {
					double in = inner + Math.max(0, h) * 0.13 + 1.3 * noise(ax, h, z, 5, 76) - (h < 5 ? (5 - h) * 0.45 * ridge : 0);
					// le pied s'évase en grosses racines, et se resserre dessous
					double out = 6 + 2.2 * ridge - Math.max(0, h - 6) * 0.1 + (h < 9 ? Math.pow((9 - h) / 15.0, 1.7) * (4 + 13 * Math.pow(ridge, 3)) : 0) - Math.max(0, -5 - h) * (1.2 + 1.9 * ridge);
					if (s < in || s > out) {
						continue;
					}
					double depth = Math.min(s - in, out - s);
					set(x, h, z, depth > 2.2 ? darkOak : s - in < out - s ? heartwood(x, h, z, turn, top) : oldBark(x, h, z, ridge, top));
				}
			}
		}
		// des champignons en étagère sur la face intérieure
		for (int i = 0; i < 46; i++) {
			double a = (speck(i, 80, 1) * 2 - 1) * Math.PI / 2;
			int h = 5 + hash(i, 81, 1) % 15;
			for (int s = -1; s <= 1; s += 2) {
				double[] p = border(a, 0);
				double r = 2 + speck(i, 82, 1) * 1.8;
				double cx = s * p[0];
				byte cap = s < 0 ? redCap : blueCap;
				byte under = s < 0 ? ember : pearl;
				if (h + 2 < rim((int) p[0], (int) p[1]) - 4) {
					disc(cx, p[1], r, h, h, (x, y, z) -> edge(x, z) > 1.5 ? KEEP : Math.hypot(x - cx, z - p[1]) < r - 1.2 && speck(x, y, z) < 0.35 ? under : cap);
				}
			}
		}
	}

	/** Le point du bord dans cette direction, décalé de {@code more} vers le dehors. */
	private static double[] border(double angle, double more) {
		double d = 40;
		while (edge(Math.cos(angle) * d, Math.sin(angle) * d) < more) {
			d += 0.25;
		}
		return new double[] { Math.cos(angle) * d, Math.sin(angle) * d };
	}

	/** Le bois mis à nu, au-dedans : longues fibres claires et foncées, mousse en bas. */
	private byte heartwood(int x, int h, int z, double turn, double top) {
		double n = noise(turn * 1.4, h * 0.12, 0, 1.6, 77) * 0.6 + noise(x, h, z, 9, 78) * 0.4 + (speck(x, h, z) - 0.5) * 0.12;
		if (noise(x, h, z, 5, 79) + (12 - h) * 0.018 > 0.72) {
			return moss;
		}
		return h > top - 4 ? n < 0.5 ? cutOak : cutBirch : n < 0.36 ? darkOak : n < 0.46 ? cutDark : n < 0.6 ? cutSpruce : n < 0.68 ? spruce : cutOak;
	}

	private byte oldBark(int x, int h, int z, double ridge, double top) {
		double n = ridge + (noise(x, h * 0.4, z, 5, 83) - 0.5) * 0.7 + (speck(x, h, z) - 0.5) * 0.2;
		if (noise(x, h, z, 6, 84) > 0.74) {
			return moss;
		}
		return n < 0.28 ? darkOak : n < 0.55 ? spruce : n < 0.82 ? mangrove : oak;
	}

	// ------------------------------------------------------------------ les arbres

	private static double ridge(Tree t, double turn, int h) {
		int n = (int) Math.round(t.r * 0.9) + 3;
		return 0.5 + 0.5 * Math.cos(Math.toRadians(turn + h * 0.7) * n + 1.3 * Math.sin(Math.toRadians(turn * 2) + t.seed));
	}

	private static double girth(Tree t, double turn, int h) {
		double k = ridge(t, turn, h);
		double thin = t.r * (t == D ? 0.72 : 0.32) * Math.clamp((h - CROWN - 4) / 26.0, 0, 1);
		return t.r - thin - 1.1 * (1 - k) + t.r * 0.8 * Math.exp(-Math.max(h, 0) / 3.2) * k * k;
	}

	private void trunk(Tree t) {
		int reach = (int) Math.ceil(t.r * 1.9 + 1);
		for (int u = t.u - reach; u <= t.u + reach; u++) {
			for (int z = t.z - reach; z <= t.z + reach; z++) {
				double d = Math.hypot(u - t.u, z - t.z);
				if (d > reach) {
					continue;
				}
				double turn = t.angle(u, z);
				double top = t.top;
				if (t == NORTH_TREE) { // l'arbre brisé finit en échardes
					top += d > 6.4 ? 1 + 9 * Math.pow(noise(turn, 0, 17, 90), 1.6) + 5 * noise(turn, 0, 6, 91) : 0;
				}
				for (int h = -4; h <= top; h++) {
					double r = girth(t, turn, h);
					if (d <= r) {
						put(u, h, z, r - d > 2 ? dress.dark : bark(u, h, z, ridge(t, turn, h)));
					}
				}
			}
		}
		if (t == STUMP) {
			return;
		}
		for (int i = 0; i < 6; i++) { // des racines en arche, sous lesquelles on passe
			double a = i * 60 + 25 * speck(t.seed, i, 1) + t.seed * 7;
			double len = t.r * (1.1 + 0.5 * speck(t.seed, i, 2));
			double c = Math.cos(Math.toRadians(a));
			double s = Math.sin(Math.toRadians(a));
			double end = t.r + len;
			if (Math.hypot(t.u + c * end, t.z + s * end) < 27 || toTrail(Math.abs(t.u + c * end), t.z + s * end) < 1 || toTrail(Math.abs(t.u + c * (end - 3)), t.z + s * (end - 3)) < 1) {
				continue;
			}
			limb(t.u + c * (t.r - 1), 4, t.z + s * (t.r - 1), t.u + c * (t.r + len * 0.55), 8.5, t.z + s * (t.r + len * 0.55), t.u + c * end, -2, t.z + s * end, 1.6, 0.9);
		}
	}

	/** Écorce : creux sombres, crêtes claires, mousse au pied et par plaques, plus pâle vers le haut. */
	private byte bark(int u, int h, int z, double ridge) {
		double n = ridge + (noise(u, h * 0.35, z, 4, 101) - 0.5) * 0.6 + (speck(u, h, z) - 0.5) * 0.24 + Math.clamp((h - 16) / 70.0, -0.1, 0.35);
		if (noise(u, h, z, 5, 102) + Math.max(0, 7 - h) * 0.03 > 0.76) {
			return moss;
		}
		return n < 0.34 ? dress.dark : n < 0.66 ? dress.mid : n < 1.02 ? dress.light : dress.pale;
	}

	/** Une branche ou une racine : une courbe qui s'amincit. */
	private void limb(double u0, double h0, double z0, double u1, double h1, double z1, double u2, double h2, double z2, double r0, double r1) {
		double n = Math.ceil((Math.hypot(Math.hypot(u1 - u0, h1 - h0), z1 - z0) + Math.hypot(Math.hypot(u2 - u1, h2 - h1), z2 - z1)) * 1.6);
		for (int i = 0; i <= n; i++) {
			double k = i / n;
			double a = (1 - k) * (1 - k);
			double b = 2 * k * (1 - k);
			double c = k * k;
			double u = a * u0 + b * u1 + c * u2;
			double h = a * h0 + b * h1 + c * h2;
			double z = a * z0 + b * z1 + c * z2;
			double r = r0 + (r1 - r0) * k;
			for (int x = (int) Math.floor(u - r); x <= u + r; x++) {
				for (int y = (int) Math.floor(z - r); y <= z + r; y++) {
					for (int v = (int) Math.floor(h - r); v <= h + r; v++) {
						if ((x - u) * (x - u) + (y - z) * (y - z) + (v - h) * (v - h) <= r * r) {
							put(x, v, y, v >= h + r * 0.45 && noise(x, v, y, 4, 103) > 0.42 ? moss : bark(x, v, y, 0.5 + (v - h) / r * 0.35));
						}
					}
				}
			}
		}
	}

	/** Une masse de feuillage : dessous plat et sombre, dessus clair, cœur opaque. {@code much} : part de la couleur vive. */
	private void leafage(double cu, double ch, double cz, double ru, double rh, double much) {
		for (int u = (int) (cu - ru * 1.2); u <= cu + ru * 1.2; u++) {
			for (int z = (int) (cz - ru * 1.2); z <= cz + ru * 1.2; z++) {
				double lump = (noise(u, z, 5.5, 111) - 0.5) * 0.5 + (noise(u, z, 2.5, 113) - 0.5) * 0.12;
				double flat = Math.hypot(u - cu, z - cz) / ru + lump;
				if (flat > 1) {
					continue;
				}
				for (int h = (int) (ch - rh); h <= ch + rh * 1.2; h++) {
					double v = (h - ch) / (h < ch ? rh * 0.5 : rh);
					double e = Math.sqrt(Math.max(0, flat) * Math.max(0, flat) + v * v);
					if (e > 1 || see(u, h, z) != AIR) {
						continue;
					}
					double tone = v * 0.7 + (noise(u, h, z, 4, 114) - 0.5) * 1.1 + (speck(u, h, z) - 0.5) * 0.3;
					put(u, h, z, e < 1 - 2.2 / rh && e < 0.72 ? moss
						: noise(u, h, z, 6, 115) < much ? dress.accent : tone > 0.42 ? dress.high : tone > -0.12 ? dress.leaf : dress.low);
				}
			}
		}
	}

	/** Une masse de feuillage au bout d'une branche qui part du tronc. */
	private void bough(Tree t, double turn, double far, double ch, double ru, double rh, double much) {
		double c = Math.cos(Math.toRadians(turn));
		double s = Math.sin(Math.toRadians(turn));
		limb(t.u, ch - rh - 5, t.z, t.u + c * far * 0.55, ch - rh * 0.9, t.z + s * far * 0.55, t.u + c * far, ch, t.z + s * far, 1.9, 1);
		leafage(t.u + c * far, ch, t.z + s * far, ru, rh, much);
	}

	/** Les houppiers : un parasol, des nuages étagés, un dôme, un cône, un parasol double. */
	private void crowns() {
		leafage(A.u + 1, 46, A.z - 1, 11.5, 6, 0.2);
		bough(A, 200, 11, 41, 7, 4, 0.2);
		bough(A, 320, 12, 39, 8, 4, 0.2);
		bough(A, 75, 10, 42, 6, 4, 0.2);

		leafage(B.u, 49, B.z, 8, 5, 0.75);
		bough(B, 30, 10, 42, 7, 3.6, 0.75);
		bough(B, 160, 9, 37, 6.5, 3.2, 0.75);
		bough(B, 280, 9, 45, 6, 3.4, 0.75);

		leafage(C.u + 1, 58, C.z, 14, 11, 0.24);
		bough(C, 20, 14, 47, 9, 5, 0.24);
		bough(C, 145, 14, 50, 8, 5, 0.24);
		bough(C, 255, 13, 45, 9, 5, 0.24);

		double[][] tiers = { { 23, 12.5 }, { 32, 11.5 }, { 41, 9.5 }, { 49, 7.5 }, { 56, 5.5 }, { 62, 3.2 } };
		for (double[] k : tiers) {
			leafage(D.u, k[0], D.z, k[1], 4.2, 0.1);
		}
		for (int i = 0; i < 10; i++) {
			double a = i * 137.5;
			double h = 21 + i * 3.4;
			double far = 10.5 - i * 0.6;
			limb(D.u, h - 1, D.z, D.u + Math.cos(Math.toRadians(a)) * far * 0.5, h + 1, D.z + Math.sin(Math.toRadians(a)) * far * 0.5, D.u + Math.cos(Math.toRadians(a)) * far, h - 1,
				D.z + Math.sin(Math.toRadians(a)) * far, 1.2, 0.8);
		}

		leafage(E.u, 47, E.z, 10, 5, 0.3);
		bough(E, 15, 11, 36, 8, 4, 0.3);
		bough(E, 130, 11, 40, 8, 4, 0.3);
		bough(E, 250, 10, 34, 7, 3.6, 0.3);
	}

	/** Les arbres plantés sur le bord de la souche : ils ferment l'horizon et débordent au-dehors. */
	private void rimTrees() {
		double[][] at = { { 14, 4.2, 40, 11 }, { -20, 4.8, 50, 13 }, { 36, 4, 33, 10 }, { -41, 4.4, 38, 11 }, { 57, 4.6, 44, 12 }, { 76, 3.8, 35, 10 } };
		for (int i = 0; i < at.length; i++) {
			double[] p = border(Math.toRadians(at[i][0]), 5);
			Tree t = new Tree((int) p[0], (int) p[1], at[i][1], (int) at[i][2], 60 + i * 7);
			for (int u = t.u - 7; u <= t.u + 7; u++) {
				for (int z = t.z - 7; z <= t.z + 7; z++) {
					double d = Math.hypot(u - t.u, z - t.z);
					for (int h = 0; h <= t.top; h++) {
						double turn = t.angle(u, z);
						if (d <= girth(t, turn, h + 12)) {
							put(u, h, z, bark(u, h, z, ridge(t, turn, h)));
						}
					}
				}
			}
			double r = at[i][3];
			double much = i % 3 == 1 && side < 0 ? 0.7 : 0.2;
			leafage(t.u, t.top + 1, t.z, r, r * 0.55, much);
			leafage(t.u - Math.cos(i * 2.1) * r * 0.6, t.top - 8, t.z + Math.sin(i * 2.1) * r * 0.6, r * 0.7, 3.4, much);
			leafage(t.u + Math.cos(i * 2.1) * r * 0.5, t.top - 15, t.z - Math.sin(i * 2.1) * r * 0.5, r * 0.6, 3, much);
		}
	}

	// ------------------------------------------------------------------ dans les troncs

	/**
	 * Un tronc creux avec un escalier tournant : il part de {@code h0} et monte de 13 blocs par tour, dans le sens {@code way}.
	 * Chaque étage s'ouvre du côté {@code turn} ; en bas, on entre par deux autres portes.
	 */
	private void spiral(Tree t, int h0, int turns, double turn, int way, double core, double wall, boolean open) {
		int h1 = h0 + MIDDLE * turns;
		int reach = (int) Math.ceil(wall);
		for (int u = t.u - reach; u <= t.u + reach; u++) {
			for (int z = t.z - reach; z <= t.z + reach; z++) {
				double d = Math.hypot(u - t.u, z - t.z);
				if (d > wall) {
					continue;
				}
				for (int h = h0; h <= (open ? h1 + 9 : h1 + 4 + (int) (wall - d)); h++) {
					put(u, h, z, d <= core && h < h1 ? Math.floorMod(h, 5) == 3 ? dress.glow : dress.cut : AIR);
				}
				put(u, h0 - 1, z, d > wall - 1 ? dress.trim : dress.plank);
				if (d <= core) {
					put(u, h1 - 1, z, dress.cut);
					continue;
				}
				double f = around((t.angle(u, z) - turn) * way) / 360;
				double go = Math.clamp((f - 0.06) / 0.88, 0, 1);
				for (int n = 0; n < turns; n++) {
					tread(u, h0 + MIDDLE * (n + go), z, Math.floorMod((int) (f * 40), 4) == 0 ? dress.trim : dress.plank, dress.slab, 1);
				}
				if (f < 0.68) {
					put(u, h1 - 1, z, d > wall - 1 ? dress.trim : dress.plank);
				}
			}
		}
		for (int k = 0; k < turns; k++) { // niches lumineuses
			for (int i = 0; i < 4; i++) {
				double a = Math.toRadians(turn + 45 + i * 90);
				put((int) Math.round(t.u + Math.cos(a) * (wall + 0.6)), h0 + MIDDLE * k + 9, (int) Math.round(t.z + Math.sin(a) * (wall + 0.6)), dress.glow);
			}
		}
		if (!open) {
			put(t.u, h1 + 4 + (int) wall, t.z, dress.glow);
		}
		for (int k = h0 == 0 ? 1 : 0; k <= turns; k++) {
			door(t, turn, h0 + MIDDLE * k, 4, 1.6, wall - 0.6);
		}
		if (h0 == 0) {
			door(t, turn + way * 170, 0, 4, 1.6, wall - 0.6);
			door(t, turn + way * 285, 0, 4, 1.6, wall - 0.6);
		}
	}

	/** Une ouverture en ogive percée du dedans vers le dehors. */
	private void door(Tree t, double turn, int h, int high, double half, double from) {
		double c = Math.cos(Math.toRadians(turn));
		double s = Math.sin(Math.toRadians(turn));
		double to = h > 3 ? t.r + 0.6 : t.r * 1.9;
		int reach = (int) Math.ceil(to);
		for (int u = t.u - reach; u <= t.u + reach; u++) {
			for (int z = t.z - reach; z <= t.z + reach; z++) {
				double along = (u - t.u) * c + (z - t.z) * s;
				double across = Math.abs((u - t.u) * s - (z - t.z) * c);
				if (along < from || along > to || across > half + 1) {
					continue;
				}
				for (int k = 0; k <= high; k++) {
					double wide = k >= high - 1 ? half - 0.8 * (k - high + 2) : half;
					if (across <= wide) {
						put(u, h + k, z, AIR);
					} else if (Math.abs(along - t.r) < 1.2 && see(u, h + k, z) != AIR) {
						put(u, h + k, z, dress.pale);
					}
				}
				if (across <= half && along <= t.r + 0.6 && h > 0) {
					put(u, h - 1, z, dress.trim);
				}
			}
		}
	}

	/** Le balcon rond d'un étage. */
	private void balcony(Tree t, int h) {
		int reach = (int) Math.ceil(t.r + RING);
		for (int u = t.u - reach; u <= t.u + reach; u++) {
			for (int z = t.z - reach; z <= t.z + reach; z++) {
				double d = Math.hypot(u - t.u, z - t.z);
				if (d > t.r + RING || d < t.r - 1.6) {
					continue;
				}
				boolean rim = d > t.r + RING - 1;
				boolean out = d > t.r - 0.3;
				if (out || see(u, h - 1, z) == AIR) {
					double a = around(t.angle(u, z));
					put(u, h - 1, z, rim ? dress.trim : Math.floorMod((int) (a / 7), 5) == 0 ? dress.trim : speck(u, h, z) < 0.12 ? moss : dress.plank);
				}
				if (out) {
					for (int k = 0; k < 4; k++) {
						put(u, h + k, z, AIR);
					}
				}
				if (rim) {
					put(u, h, z, fence);
				}
			}
		}
		for (int i = 0; i < 8; i++) { // des aisseliers portent le balcon
			double c = Math.cos(Math.toRadians(i * 45 + t.seed));
			double s = Math.sin(Math.toRadians(i * 45 + t.seed));
			limb(t.u + c * (t.r - 1), h - 7, t.z + s * (t.r - 1), t.u + c * (t.r + 1), h - 4, t.z + s * (t.r + 1), t.u + c * (t.r + 3), h - 2.3, t.z + s * (t.r + 3), 1, 0.7);
		}
	}

	/** Une grosse racine en rampe enroulée autour du tronc, du sol au premier balcon. */
	private void rootStair(Tree t, double start, int way, double turn) {
		int reach = (int) Math.ceil(t.r + RING);
		for (int pass = 0; pass < 2; pass++) {
			for (int u = t.u - reach; u <= t.u + reach; u++) {
				for (int z = t.z - reach; z <= t.z + reach; z++) {
					double d = Math.hypot(u - t.u, z - t.z);
					double f = around((t.angle(u, z) - start) * way) / turn;
					if (d > t.r + RING || d < t.r - 0.4 || f > 1) {
						continue;
					}
					double height = MIDDLE * Math.clamp((f - 0.02) / 0.95, 0, 1);
					int h = (int) Math.round(height * 2) / 2;
					if (pass == 0) {
						for (int k = 0; k < 4; k++) {
							put(u, h + k, z, AIR);
						}
						continue;
					}
					tread(u, height, z, bark(u, h, z, 0.7), dress.slab, h > 0 ? h < 6 ? 2 : 3 : 0);
					if (d > t.r + RING - 1 && f > 0.06 && f < 0.95 && Math.floorMod((int) (f * 60), 6) != 0) {
						put(u, h, z, bark(u, h, z, 0.5));
						put(u, h + 1, z, speck(u, h, z) < 0.35 ? carpet : AIR);
					}
				}
			}
		}
	}

	private void insides() {
		balcony(A, MIDDLE);
		balcony(A, CROWN);
		spiral(A, 0, 2, 140, 1, 1.3, 4.9, false);

		// C : la grande porte, un tunnel sous le tronc, face au camp
		balcony(C, MIDDLE);
		balcony(C, CROWN);
		rootStair(C, 270, 1, 180);
		spiral(C, MIDDLE, 1, 180, 1, 1.4, 5.8, false);
		for (int u = C.u - 18; u <= C.u + 18; u++) {
			for (int z = -3; z <= 3; z++) {
				for (int h = 0; h <= 4; h++) {
					if (Math.abs(z) <= (h == 4 ? 1 : h == 3 ? 2 : 3)) {
						put(u, h, z, AIR);
					}
				}
				if (Math.abs(u - C.u) < 10) {
					put(u, -1, z, Math.abs(z) == 3 ? dress.trim : Math.floorMod(u, 4) == 0 ? dress.cut : dress.plank);
					if (Math.floorMod(u - C.u, 6) == 0) {
						put(u, 1, z < 0 ? -4 : 4, dress.glow);
						put(u, 5, 0, dress.glow);
					}
				}
			}
		}

		balcony(D, MIDDLE);
		rootStair(D, 180, -1, 180);
		den(D, 4.8, 250, 20);

		balcony(E, MIDDLE);
		spiral(E, 0, 1, 180, 1, 1.3, 4.9, false);

		balcony(B, MIDDLE);
		balcony(B, CROWN);
		den(B, 4, 225, 45);
		spiral(B, MIDDLE, 1, 225, 1, 1, 4.2, false);

		stumpTop();
		cabin(72, MIDDLE, -36, false, 1);
		cabin(35, MIDDLE, 40, true, 2);
		cabin(50, MIDDLE, 52, true, 3);
		cabin(40, MIDDLE, -38, false, 4);
	}

	/** Une salle cachée au pied d'un tronc, derrière des rideaux de lianes. */
	private void den(Tree t, double wall, double one, double two) {
		int reach = (int) Math.ceil(wall);
		for (int u = t.u - reach; u <= t.u + reach; u++) {
			for (int z = t.z - reach; z <= t.z + reach; z++) {
				double d = Math.hypot(u - t.u, z - t.z);
				for (int h = 0; h <= 4 + (int) (wall - d) / 2 && d <= wall; h++) {
					put(u, h, z, AIR);
				}
				if (d <= wall) {
					put(u, -1, z, speck(u, 7, z) < 0.3 ? moss : speck(u, 7, z) < 0.6 ? podzol : dress.cut);
				}
			}
		}
		put(t.u, 5 + (int) wall / 2, t.z, dress.glow);
		for (double a : new double[] { one, two }) {
			door(t, a, 0, 3, 1.6, wall - 0.6);
			double c = Math.cos(Math.toRadians(a));
			double s = Math.sin(Math.toRadians(a));
			for (int k = -3; k <= 3; k++) {
				int u = (int) Math.round(t.u + c * (t.r - 0.6) - s * k * 0.5);
				int z = (int) Math.round(t.z + s * (t.r - 0.6) + c * k * 0.5);
				strand(u, z, 0, 5, 0.12);
			}
		}
	}

	/** Une liane, pendue sous le premier bloc plein au-dessus de {@code h0}. */
	private void strand(int u, int z, int h0, int within, double lit) {
		int top = h0;
		while (top < h0 + within && see(u, top, z) == AIR) {
			top++;
		}
		if (top == h0 || !solid(u, top, z)) {
			return;
		}
		for (int h = h0; h < top; h++) {
			boolean berry = speck(u, h, z) < lit;
			put(u, h, z, h == h0 ? berry ? tipLit : tip : berry ? berries : vine);
		}
	}

	/** Le dessus de la haute souche : ses cernes, et la source au milieu ; dessous, une cachette. */
	private void stumpTop() {
		Tree t = STUMP;
		den(t, 4.2, 200, 20);
		for (int u = t.u - 9; u <= t.u + 9; u++) {
			for (int z = t.z - 9; z <= t.z + 9; z++) {
				double d = Math.hypot(u - t.u, z - t.z);
				if (d > 8.4) {
					continue;
				}
				put(u, MIDDLE - 1, z, d > 7.4 ? dress.dark : rings(u, z, d));
				put(u, MIDDLE - 2, z, d > 7 ? AIR : dress.dark);
				if (d > 7.4 && noise(t.angle(u, z), 0, 20, 121) > 0.5) {
					put(u, MIDDLE, z, dress.dark);
				}
			}
		}
		for (int i = 0; i < 6; i++) {
			double a = Math.toRadians(i * 60 + 15);
			limb(t.u + Math.cos(a) * 5.4, 6, t.z + Math.sin(a) * 5.4, t.u + Math.cos(a) * 6, 9, t.z + Math.sin(a) * 6, t.u + Math.cos(a) * 7.4, 11, t.z + Math.sin(a) * 7.4, 1.2, 0.9);
		}
		spring(t.u, MIDDLE, t.z, false);
	}

	/** Les cernes d'un bois coupé. */
	private byte rings(int u, int z, double d) {
		double k = d + 1.4 * (noise(u, z, 6, 122) - 0.5) + (speck(u, 3, z) - 0.5) * 0.35;
		int i = Math.floorMod((int) Math.floor(k * 0.8), 5);
		return i == 0 ? cutDark : i == 1 ? cutSpruce : i == 2 ? cutOak : i == 3 ? cutSpruce : cutJungle;
	}

	/** Une source de lumière verte, au ras du sol, et ses cristaux. */
	private void spring(int u0, int h, int z0, boolean small) {
		for (int u = u0 - 4; u <= u0 + 4; u++) {
			for (int z = z0 - 4; z <= z0 + 4; z++) {
				double d = Math.hypot(u - u0, z - z0);
				if (d <= 1.2) {
					put(u, h - 1, z, d < 0.5 ? verdant : gem);
				} else if (d <= 2.4) {
					put(u, h - 1, z, speck(u, 4, z) < 0.45 ? verdant : emerald);
				} else if (d <= 3.3) {
					put(u, h - 1, z, speck(u, 5, z) < 0.35 ? gem : speck(u, 5, z) < 0.55 ? emerald : moss);
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			double a = Math.toRadians(45 + i * 90);
			int u = (int) Math.round(u0 + Math.cos(a) * (small ? 3.2 : 4.1));
			int z = (int) Math.round(z0 + Math.sin(a) * (small ? 3.2 : 4.1));
			put(u, h - 1, z, verdant);
			put(u, h, z, i % 2 == 0 ? gem : lime);
			if (i % 2 == 0) {
				put(u, h + 1, z, lime);
			}
		}
	}

	/** Une cabane abandonnée : 7 blocs de côté, un toit percé, des piliers jusqu'au sol. */
	private void cabin(int cu, int h, int cz, boolean across, int seed) {
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				int u = across ? cu + b : cu + a;
				int z = across ? cz + a : cz + b;
				boolean porch = Math.abs(a) == 4 || Math.abs(b) == 4;
				for (int k = 0; k < 5; k++) {
					put(u, h + k, z, AIR);
				}
				put(u, h - 1, z, porch ? dress.trim : Math.floorMod(a, 3) == 0 ? dress.trim : dress.plank);
				boolean wall = !porch && (Math.abs(a) == 3 || Math.abs(b) == 3);
				boolean post = Math.abs(a) == 3 && Math.abs(b) == 3;
				if (post) {
					for (int k = h - 1; k > -8 && (k > 0 || !solid(u, k, z)); k--) {
						put(u, k, z, dress.mid);
					}
				}
				for (int k = 0; k < 4 && wall; k++) {
					boolean opening = Math.abs(b) == 3 && Math.abs(a) <= 1 && k < 3 || Math.abs(a) == 3 && Math.abs(b) <= 1 && (k == 1 || k == 2);
					boolean gone = !post && k > 0 && speck(u + seed, h + k, z) < 0.13;
					put(u, h + k, z, post ? dress.mid : opening || gone ? AIR : k == 3 ? dress.trim : speck(u, h + k, z) < 0.15 ? moss : k == 0 ? dress.cut : dress.plank);
				}
			}
		}
		for (int b = -4; b <= 4; b++) { // le toit, à deux pans
			for (int k = 0; k <= 4; k++) {
				for (int q = -1; q <= 1; q += 2) {
					int a = q * (4 - k);
					int u = across ? cu + b : cu + a;
					int z = across ? cz + a : cz + b;
					boolean gone = speck(u, h + 20 + seed, z) < 0.12 || Math.hypot(a - 2, b + 1) < 1.6 && seed % 2 == 0;
					byte s = step(dress.stair, across ? q > 0 ? NORTH : SOUTH : q > 0 ? WEST : EAST);
					put(u, h + 3 + k, z, gone ? AIR : k == 4 ? dress.trim : speck(u, h + 21, z) < 0.12 ? moss : s);
					if (Math.abs(b) == 3 && k < 4) {
						for (int v = h + 4; v < h + 3 + k; v++) {
							put(u, v, z, dress.plank);
						}
					}
				}
			}
			if (Math.abs(b) == 3) {
				put(across ? cu + b : cu, h + 5, across ? cz : cz + b, dress.plank);
				put(across ? cu + b : cu, h + 6, across ? cz : cz + b, dress.glow);
			}
		}
		int u = across ? cu + 2 : cu - 2;
		put(u, h, across ? cz - 2 : cz + 2, dress.cut); // un tabouret, et sa lanterne
		put(u, h + 1, across ? cz - 2 : cz + 2, lantern);
	}

	// ------------------------------------------------------------------ passerelles et branches

	private void links() {
		// les troncs du milieu sont à cheval sur les deux moitiés
		Tree n = NORTH_TREE;
		Tree f = SOUTH_TREE;
		rootRamp();
		bridge(n, A, MIDDLE, 2.5);
		bridge(A, C, MIDDLE, 2);
		bridge(C, E, MIDDLE, 2);
		bridge(C, STUMP, MIDDLE, 0.5);
		bridge(STUMP, B, MIDDLE, 0.5);
		bridge(STUMP, D, MIDDLE, 1);
		bridge(B, f, MIDDLE, 2);
		branch(n, A);
		branch(A, C);
		branch(C, B);
		branch(B, f);
	}

	private static double reachOf(Tree t, int h) {
		return t == STUMP ? 7.6 : t == NORTH_TREE && h == CROWN ? 6 : t.r + RING - 0.7;
	}

	/** Un pont suspendu entre deux balcons : planches inégales, garde-corps, lanternes aux bouts. */
	private void bridge(Tree a, Tree b, int h, double sag) {
		double far = Math.hypot(b.u - a.u, b.z - a.z);
		double c = (b.u - a.u) / far;
		double s = (b.z - a.z) / far;
		double from = reachOf(a, h);
		double len = far - from - reachOf(b, h);
		int pad = 5;
		for (int u = Math.min(a.u, b.u) - pad; u <= Math.max(a.u, b.u) + pad; u++) {
			for (int z = Math.min(a.z, b.z) - pad; z <= Math.max(a.z, b.z) + pad; z++) {
				double t = (u - a.u) * c + (z - a.z) * s - from;
				double across = Math.abs((u - a.u) * s - (z - a.z) * c);
				if (t < -1.6 || t > len + 1.6 || across > 2.6) {
					continue;
				}
				double q = Math.clamp(t / len, 0, 1);
				double height = h - sag * 4 * q * (1 - q);
				int foot = (int) Math.round(height * 2) / 2;
				if (across <= 1.6) {
					for (int k = 0; k < 4; k++) {
						put(u, foot + k, z, AIR);
					}
					byte board = Math.floorMod((int) Math.floor(t), 3) == 0 ? dress.trim : speck(u, 9, z) < 0.12 ? dress.cut : dress.plank;
					tread(u, height, z, board, dress.slab, 1);
				} else if (t > 0.3 && t < len - 0.3) {
					int edge = (int) Math.ceil(Math.round(height * 2) / 2.0);
					put(u, edge - 1, z, dress.mid);
					put(u, edge, z, fence);
				}
			}
		}
		for (int e = 0; e < 2; e++) { // deux poteaux à chaque bout
			for (int q = -1; q <= 1; q += 2) {
				double t = from + (e == 0 ? 0.6 : len - 0.6);
				int u = (int) Math.round(a.u + c * t - s * q * 2.3);
				int z = (int) Math.round(a.z + s * t + c * q * 2.3);
				put(u, h - 1, z, dress.mid);
				put(u, h, z, dress.mid);
				put(u, h + 1, z, dress.mid);
				put(u, h + 2, z, lantern);
			}
		}
	}

	/** Une branche large comme un chemin, d'une canopée à l'autre, avec des touffes où se cacher. */
	private void branch(Tree a, Tree b) {
		double far = Math.hypot(b.u - a.u, b.z - a.z);
		double c = (b.u - a.u) / far;
		double s = (b.z - a.z) / far;
		double from = reachOf(a, CROWN);
		double len = far - from - reachOf(b, CROWN);
		for (int u = Math.min(a.u, b.u) - 6; u <= Math.max(a.u, b.u) + 6; u++) {
			for (int z = Math.min(a.z, b.z) - 6; z <= Math.max(a.z, b.z) + 6; z++) {
				double t = (u - a.u) * c + (z - a.z) * s - from;
				double bend = 1.6 * Math.sin(Math.clamp(t / len, 0, 1) * Math.PI * 2);
				double across = Math.abs((u - a.u) * s - (z - a.z) * c - bend);
				double q = Math.clamp(t / len, 0, 1);
				double wide = 2.7 + 0.9 * (noise(u, z, 4, 131) - 0.3);
				if (t < -1.6 || t > len + 1.6 || across > wide) {
					continue;
				}
				double height = CROWN + 1.5 * Math.pow(Math.sin(q * Math.PI), 2);
				int foot = (int) Math.round(height * 2) / 2;
				if (t < 0 || t > len) {
					if (across <= 1.8) {
						for (int k = 0; k < 4; k++) {
							put(u, foot + k, z, AIR);
						}
						put(u, foot - 1, z, dress.mid);
					}
					continue;
				}
				for (int k = 0; k < 4; k++) {
					put(u, foot + k, z, AIR);
				}
				double thick = Math.sqrt(1 - across * across / (wide * wide + 0.6)) * (2.4 + 2.6 * Math.abs(q - 0.5) * 2);
				tread(u, height, z, dress.mid, dress.slab, 1);
				if ((Math.round(height * 2) & 1) == 0) {
					put(u, foot - 1, z, noise(u, z, 4, 132) > 0.5 ? moss : bark(u, foot - 1, z, 0.6));
				}
				for (int h = foot - 2; h > foot - 1 - thick; h--) {
					put(u, h, z, bark(u, h, z, 0.2 + 0.5 * (foot - h) / 5.0));
				}
			}
		}
		for (double t = 5; t < len - 4; t += 5.5) { // touffes de feuilles d'un côté puis de l'autre
			int q = (int) (t / 5.5) % 2 * 2 - 1;
			double u = a.u + c * (from + t) - s * q * 3.7;
			double z = a.z + s * (from + t) + c * q * 3.7;
			limb(u - c * 2 + s * q * 2.5, CROWN - 1, z - s * 2 - c * q * 2.5, u - c, CROWN - 1, z - s, u, CROWN + 1, z, 0.9, 0.8);
			leafage(u, CROWN + 1.4, z, 2.6, 2.8, 0.4);
		}
	}

	/** La grande racine droite qui monte du camp à la source du milieu. */
	private void rootRamp() {
		double[][] p = { { 75, 0, 31 }, { 62, 6.5, 28 }, { 51.5, 13, 23.5 } };
		for (int pass = 0; pass < 2; pass++) {
			for (int u = 46; u <= 79; u++) {
				for (int z = 18; z <= 37; z++) {
					double best = 99;
					double height = 0;
					for (int i = 1; i < p.length; i++) {
						double[] r = { p[i - 1][0], p[i - 1][2], p[i][0], p[i][2] };
						double d = toLine(u, z, r);
						if (d < best) {
							best = d;
							double k = Math.clamp(((u - r[0]) * (r[2] - r[0]) + (z - r[1]) * (r[3] - r[1])) / (Math.pow(r[2] - r[0], 2) + Math.pow(r[3] - r[1], 2)), 0, 1);
							height = p[i - 1][1] + (p[i][1] - p[i - 1][1]) * k;
						}
					}
					if (best > 3 || Math.hypot(u - 46, z - 22) < 5.6 || height < 0.4 && best > 1.7) {
						continue;
					}
					int h = (int) Math.round(height * 2) / 2;
					if (pass == 0) {
						for (int k = 0; k < 5; k++) {
							put(u, h + k, z, AIR);
						}
					} else {
						int thick = (int) Math.round(3.6 - best * 0.7);
						for (int k = 2; k <= thick; k++) {
							put(u, h - k, z, bark(u, h - k, z, 0.3));
						}
						tread(u, height, z, noise(u, z, 4, 133) > 0.55 ? moss : bark(u, h, z, 0.7), dress.slab, 1);
						if (best > 2.1 && height > 1 && height < 12.4 && speck(u, 11, z) < 0.8) {
							put(u, h, z, bark(u, h, z, 0.5));
						}
					}
				}
			}
		}
	}

	private void middleTrees() {
		balcony(NORTH_TREE, MIDDLE);
		spiral(NORTH_TREE, 0, 2, 90, 1, 2.2, 6.4, true);
		// le haut de l'arbre brisé : une terrasse ronde, ouverte vers les deux branches et vers la clairière
		disc(0, -48, 2.3, CROWN - 1, CROWN - 1, (x, h, z) -> cutOak);
		balcony(SOUTH_TREE, MIDDLE);
		balcony(SOUTH_TREE, CROWN);
		spiral(SOUTH_TREE, 0, 2, 270, 1, 1.4, 5.6, false);
		// le saule du sud : un dôme large et des mèches qui retombent
		leafage(0, 52, 57, 13, 8, 0.3);
		for (int i = 0; i < 7; i++) {
			bough(SOUTH_TREE, i * 51 + 12, 11, 43 + (i * 3 & 7), 6, 3.4, 0.3);
		}
	}

	// ------------------------------------------------------------------ au ras du sol

	private void groundworks() {
		spring(44, 0, 34, false);
		burrow(BURROW);
		burrow(BURROW_SOUTH);
		hollowLog(14, -27, 21, -39);
		hollowLog(60, -20, 70, -27);
		mushroom(50, -30, 7, 3.4);
		mushroom(47, -27, 4, 2.3);
		mushroom(20, -57, 9, 4.2);
		mushroom(25, -60, 5, 2.6);
		mushroom(44, -46, 8, 3.8);
		mushroom(48, -49, 4, 2.4);
		mushroom(37, 50, 8, 3.8);
		mushroom(33, 54, 5, 2.6);
		mushroom(66, 14, 6, 3);
		mushroom(69, 11, 4, 2.2);
		mushroom(18, 24, 5, 2.6);
		mushroom(70, -50, 5, 2.8);
		for (int i = 0; i < 26; i++) { // rochers moussus
			int u = 24 + hash(i, 141, 1) % 52;
			int z = hash(i, 142, 1) % 116 - 58;
			double w = wildness(u, z);
			if (w < 0.55 || edge(u, z) > -6) {
				continue;
			}
			double r = 1.2 + 1.2 * speck(i, 143, 1);
			int g = feetAt(u, z);
			for (int x = u - 3; x <= u + 3; x++) {
				for (int y = z - 3; y <= z + 3; y++) {
					for (int h = g - 2; h <= g + 3; h++) {
						if (Math.hypot(Math.hypot(x - u, y - z), h - g) <= r + 0.5 * speck(x, h, y)) {
							put(x, h, y, speck(x, h, y) < 0.4 ? moss : speck(x, h, y) < 0.75 ? cobble : tuff);
						}
					}
				}
			}
		}
		for (double[] v : VEINS) { // la sève coule vers le Cœur-racine
			double n = Math.hypot(v[2] - v[0], v[3] - v[1]) * 2;
			for (int i = 0; i <= n; i++) {
				double k = i / n;
				double bend = Math.sin(k * Math.PI * 2) * 0.9;
				int u = (int) Math.round(v[0] + (v[2] - v[0]) * k + bend);
				int z = (int) Math.round(v[1] + (v[3] - v[1]) * k + bend);
				int g = feetAt(u, z);
				if (solid(u, g - 1, z) && see(u, g, z) == AIR) {
					double r = speck(u, 13, z);
					put(u, g - 1, z, r < 0.3 ? verdant : r < 0.6 ? gem : r < 0.85 ? emerald : moss);
				}
			}
		}
	}

	/** Un terrier : un couloir rond sous les racines, ouvert à l'air aux deux bouts. */
	private void burrow(double[][] p) {
		for (int pass = 0; pass < 2; pass++) {
			for (int u = 18; u <= 78; u++) {
				for (int z = -30; z <= 24; z++) {
					double best = 99;
					double height = 0;
					double half = 0;
					for (int i = 1; i < p.length; i++) {
						double[] r = { p[i - 1][0], p[i - 1][2], p[i][0], p[i][2] };
						double k = Math.clamp(((u - r[0]) * (r[2] - r[0]) + (z - r[1]) * (r[3] - r[1])) / (Math.pow(r[2] - r[0], 2) + Math.pow(r[3] - r[1], 2)), 0, 1);
						double w = p[i - 1][3] + (p[i][3] - p[i - 1][3]) * k + 0.6 * noise(u, z, 3, 151);
						double d = toLine(u, z, r) - w;
						if (d < best) {
							best = d;
							half = w;
							height = p[i - 1][1] + (p[i][1] - p[i - 1][1]) * k;
						}
					}
					if (best > 1.2) {
						continue;
					}
					int h = (int) Math.floor(Math.round(height * 2) / 2.0);
					double low = best + half;
					int high = (int) Math.round(3.4 + half * 0.3 - Math.max(0, best + 1.2) * 1.3);
					if (best <= 0 && pass == 0) {
						for (int k = 0; k < Math.max(3, high); k++) {
							put(u, h + k, z, AIR);
						}
					} else if (pass == 1 && best <= 0) {
						double n = speck(u, h, z);
						tread(u, height, z, n < 0.35 ? rooted : n < 0.6 ? clay : n < 0.8 ? podzol : moss, dress.slab, 1);
						if (h < -4 && low < 0.9 && Math.floorMod(u + z, 7) == 0 && solid(u, h + high, z)) {
							put(u, h + high, z, dress.glow);
						}
					} else if (pass == 1 && h < -3 && solid(u, h + 1, z)) {
						for (int k = 0; k < 4; k++) {
							double n = noise(u, h + k, z, 3, 152);
							if (solid(u, h + k, z)) {
								put(u, h + k, z, n > 0.6 ? dress.mid : n > 0.45 ? mudRoots : n > 0.3 ? rooted : moss);
							}
						}
					}
				}
			}
		}
	}

	/** Un tronc couché et creux : on s'y glisse. */
	private void hollowLog(double u0, double z0, double u1, double z1) {
		double[] r = { u0, z0, u1, z1 };
		double len = Math.hypot(u1 - u0, z1 - z0);
		for (int u = (int) Math.min(u0, u1) - 4; u <= Math.max(u0, u1) + 4; u++) {
			for (int z = (int) Math.min(z0, z1) - 4; z <= Math.max(z0, z1) + 4; z++) {
				double along = ((u - u0) * (u1 - u0) + (z - z0) * (z1 - z0)) / len;
				double across = Math.abs((u - u0) * (z1 - z0) - (z - z0) * (u1 - u0)) / len;
				if (along < -speck(u, 1, z) * 1.5 || along > len + speck(u, 2, z) * 1.5 || toLine(u, z, r) > 5) {
					if (across < 1.6 && along > -3 && along < len + 3) { // de quoi entrer
						for (int h = 0; h < 4; h++) {
							put(u, h, z, AIR);
						}
						for (int h = feetAt(side * u, z); h < 0; h++) {
							put(u, h, z, podzol);
						}
					}
					continue;
				}
				for (int h = -2; h <= 6; h++) {
					double d = Math.hypot(across, h - 1.4);
					if (d <= 2.4 && h >= 0) {
						put(u, h, z, AIR);
					} else if (d <= 3.7) {
						put(u, h, z, d < 2.9 ? dress.cut : h > 3 && noise(u, z, 3, 153) > 0.4 ? moss : bark(u, h, z, 0.5));
					}
				}
			}
		}
	}

	/** Un grand champignon, éclairé par-dessous. */
	private void mushroom(int u0, int z0, int high, double r) {
		int g = feetAt(side * u0, z0);
		boolean fat = r > 3.2;
		for (int h = g - 2; h < g + high; h++) {
			put(u0, h, z0, stem);
			if (fat) {
				put(u0 + 1, h, z0, stem);
				put(u0, h, z0 + 1, stem);
				put(u0 + 1, h, z0 + 1, stem);
			}
		}
		double cu = u0 + (fat ? 0.5 : 0);
		double cz = z0 + (fat ? 0.5 : 0);
		double tall = r * 0.75;
		for (int u = u0 - 6; u <= u0 + 6; u++) {
			for (int z = z0 - 6; z <= z0 + 6; z++) {
				double d = Math.hypot(u - cu, z - cz) / (r + 0.3);
				if (d > 1) {
					continue;
				}
				int top = (int) Math.round(tall * Math.sqrt(1 - d * d));
				for (int k = d > 0.75 ? -1 : 0; k <= top; k++) {
					if (see(u, g + high + k, z) == AIR || see(u, g + high + k, z) == stem) {
						put(u, g + high + k, z, k == 0 && d < 0.8 && Math.floorMod(u * 2 + z, 4) == 0 ? dress.glow : k >= top - 1 && speck(u, 161, z) < 0.13 ? stem : dress.cap);
					}
				}
			}
		}
	}

	/** Le camp : une tente de racines, ses étendards, le cercle de la base. */
	private void camp() {
		for (int i = 0; i < 6; i++) {
			double a = Math.toRadians(i * 60 + 30);
			double c = Math.cos(a);
			double s = Math.sin(a);
			limb(78 + c * 7.6, -2, s * 7.6, 78 + c * 8.4, 10, s * 8.4, 78 + c * 0.8, 12, s * 0.8, 1.1, 0.8);
		}
		for (int k = 0; k < 9; k++) { // le mât et sa flamme
			put(78, 13 + k, 0, dress.mid);
			for (int u = 1; u <= 6 - Math.abs(k - 5) && k > 1; u++) {
				put(78 + (k > 7 ? 0 : -u), 13 + k, 0, u == 6 - Math.abs(k - 5) ? dress.trimCloth : dress.cloth);
			}
		}
		for (int u = 72; u <= 84; u++) {
			for (int z = -6; z <= 6; z++) {
				double d = Math.hypot(u - 78, z);
				if (d <= 5.6) {
					put(u, -1, z, d <= 1.2 ? dress.trimCloth : d <= 2.2 ? dress.cloth : d <= 4.4 ? rings(u, z, d) : dress.trim);
				}
			}
		}
		for (int z : new int[] { -40, 40, -16, 16 }) { // étendards entre les points d'apparition
			int u = Math.abs(z) == 40 ? 73 : 83;
			for (int k = 0; k < 9; k++) {
				put(u, k, z, dress.mid);
			}
			put(u, 9, z, lantern);
			for (int k = 3; k < 9; k++) {
				put(u, k, z + (z < 0 ? 1 : -1), k == 3 ? dress.trimCloth : dress.cloth);
				if (k > 3) {
					put(u, k, z + (z < 0 ? 2 : -2), k == 8 || k == 4 ? dress.trimCloth : dress.cloth);
				}
			}
		}
	}

	// ------------------------------------------------------------------ la clairière

	/** Le sol de la scène : la coupe d'un arbre immense, fendue de sève verte. */
	private void stageFloor() {
		for (int x = -23; x <= 23; x++) {
			for (int z = -23; z <= 23; z++) {
				double d = Math.hypot(x, z);
				if (d > 22.4) {
					continue;
				}
				double turn = Math.toDegrees(Math.atan2(z, x));
				double k = d + 1.7 * (noise(x, z, 9, 171) - 0.5) + (speck(x, 4, z) - 0.5) * 0.3;
				int i = Math.floorMod((int) Math.floor(k), 6);
				byte b = d > 20.6 ? darkOak : i == 0 ? cutDark : i == 1 || i == 5 ? cutSpruce : i == 2 || i == 4 ? cutOak : cutJungle;
				double bend = turn + 9 * Math.sin(d * 0.55) + 14 * (noise(d, 0, 4, 172) - 0.5);
				double gap = Math.abs(around(bend * 5 + 90 * 5) - 180) / 5 * Math.toRadians(1) * d; // cinq fentes
				if (d > 3 && d < 19 && gap < 0.62) {
					b = speck(x, 6, z) < 0.3 ? verdant : speck(x, 6, z) < 0.62 ? gem : emerald;
				} else if (noise(x, z, 5, 173) + (speck(x, 8, z) - 0.5) * 0.2 > 0.72 && d > 5) {
					b = speck(x, 9, z) < 0.75 ? moss : podzol;
				}
				if (d < 3.2) {
					b = d < 1.2 ? d < 0.5 ? verdant : gem : d < 2.3 ? cutDark : mudRoots;
				}
				set(x, -1, z, b);
			}
		}
		for (BlockPos p : ROOTS) {
			disc(p.getX(), p.getZ(), 2.3, -1, -1, (x, h, z) -> Math.hypot(x - p.getX(), z - p.getZ()) > 1.5 ? darkOak : speck(x, 5, z) < 0.5 ? mudRoots : rooted);
		}
		for (BlockPos p : LANTERNS) {
			disc(p.getX(), p.getZ(), 1.5, -1, -1, (x, h, z) -> x == p.getX() && z == p.getZ() ? ochre : cutBirch);
		}
	}

	/** La couronne de racines autour de la clairière : des griffes hautes, et des arches vers la forêt. */
	private void stageRoots() {
		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(22.5 + i * 45);
			double c = Math.cos(a);
			double s = Math.sin(a);
			double tall = i % 3 == 0 ? 19 : i % 3 == 1 ? 15 : 17;
			limb(c * 25, -2, s * 25, c * 30, tall * 0.62, s * 30, c * 21.5, tall, s * 21.5, 1.9, 0.7);
			limb(c * 26, 4, s * 26, c * 30, 11, s * 30, c * 34, -2, s * 34, 1.4, 0.9);
		}
	}

	// ------------------------------------------------------------------ l'arbre-mère et la loge

	private static double motherGirth(double x, double z) {
		double turn = Math.atan2((z - LODGE_Z + 1) / 13.0, x / 21.0);
		return Math.hypot(x / 21.0, (z - LODGE_Z + 1) / 13.0) + 0.05 * (0.5 - 0.5 * Math.cos(turn * 13));
	}

	/** Au nord, le plus grand des arbres vivants ; la loge est creusée dedans, derrière une longue fenêtre. */
	private void motherTree() {
		for (int x = -34; x <= 34; x++) {
			for (int z = -HZ; z <= -66; z++) {
				double g = motherGirth(x, z);
				double turn = Math.atan2((z - LODGE_Z + 1) / 13.0, x / 21.0);
				double k = 0.5 + 0.5 * Math.cos(turn * 13);
				for (int h = -DEPTH; h <= 60; h++) {
					double wide = 1 + 0.4 * Math.exp(-Math.max(h, 0) / 7.0) * k - 0.25 * Math.clamp((h - 50) / 20.0, 0, 1) - Math.max(0, -6 - h) * 0.09;
					if (g > wide || h < 1 && edge(x, z) < 0) {
						continue;
					}
					set(x, h, z, wide - g > 0.16 ? darkOak : bark(x, h, z, k));
				}
			}
		}
		leafage(0, 62, -88, 21, 11, 0.25);
		leafage(-22, 54, -90, 13, 7, 0.25);
		leafage(22, 54, -90, 13, 7, 0.25);
		leafage(-14, 66, -92, 12, 8, 0.25);
		leafage(16, 67, -93, 11, 7, 0.25);
		lodgeRoom();
	}

	private void lodgeRoom() {
		int f = LODGE;
		for (int x = -17; x <= 17; x++) {
			for (int z = -103; z <= -74; z++) {
				double e = Math.hypot(x / 17.0, (z - LODGE_Z + 1) / 9.6);
				boolean window = z > LODGE_Z && Math.abs(x) <= 13;
				if (e <= 1) {
					base(x, z, bedrock);
					set(x, f - 1, z, e > 0.88 ? darkPlank : rings(x, z, e * 14));
					for (int h = f; h <= f + 7 - (int) (Math.max(0, e - 0.6) * 6); h++) {
						set(x, h, z, AIR);
					}
				} else if (window) {
					boolean pane = e < 1.13;
					for (int h = f + 1; h <= f + 5 - (Math.abs(x) > 11 ? 1 : 0); h++) {
						set(x, h, z, pane ? Math.floorMod(x + 2, 5) == 0 || h == f + 5 ? cutSpruce : clear : AIR);
					}
				}
			}
		}
		// un balcon de bois sous la fenêtre, et des racines qui le portent
		for (int x = -16; x <= 16; x++) {
			for (int z = -84; z <= -74; z++) {
				double g = motherGirth(x, z);
				if (g > 0.98 && g < 1.22) {
					set(x, f - 1, z, Math.floorMod(x, 4) == 0 ? darkPlank : oakPlank);
					set(x, f - 2, z, g < 1.12 ? darkOak : AIR);
					if (g > 1.13) {
						set(x, f, z, fence);
					}
				}
			}
		}
		for (int i = -2; i <= 2; i++) {
			double z = LODGE_Z - 1 + 13 * Math.sqrt(1 - Math.pow(i * 6 / 21.0, 2));
			limb(i * 6, f - 12, z - 1, i * 6, f - 7, z + 1, i * 6, f - 3, z + 2, 1.5, 0.9);
		}
		for (int s = -1; s <= 1; s += 2) {
			for (int[] p : new int[][] { { 12, -96 }, { 15, -91 }, { 6, -99 } }) {
				set(s * p[0], f, p[1], cutSpruce);
				set(s * p[0], f + 1, p[1], lantern);
			}
			box(s * 7, f + 6, LODGE_Z, s * 7, f + 7, LODGE_Z, chain);
			set(s * 7, f + 5, LODGE_Z, hung);
			for (int k = 0; k < 5; k++) { // les couleurs des deux camps, au mur du fond
				box(s * 9, f + 1 + k, -98, s * 10, f + 1 + k, -98, k == 0 ? s < 0 ? gold : white : s < 0 ? red : blue);
			}
		}
		for (int x = -4; x <= 4; x++) { // le cœur de l'arbre, au fond de la salle
			for (int h = f; h <= f + 6; h++) {
				double d = Math.hypot(x, h - f - 3);
				if (d <= 3.7) {
					set(x, h, -99, d < 0.5 ? verdant : d < 1.3 ? gem : d > 3 ? darkOak : rings(x, h, d * 1.7));
				}
			}
		}
		disc(0, LODGE_Z, 1.6, f - 1, f - 1, (x, h, z) -> verdant);
	}

	// ------------------------------------------------------------------ ce qui pousse, ce qui pend

	/** Bouche les petits trous d'où l'on ne pourrait pas ressortir en sautant, surtout sur les houppiers. */
	private void fillPits() {
		int[][] sides = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
		for (int h = -DEPTH; h < UP - 2; h++) {
			for (int x = -HX + 1; x < HX; x++) {
				for (int z = -HZ + 1; z < HZ; z++) {
					if (!air(x, h, z) || !hard[get(x, h - 1, z)] || !air(x, h + 1, z)) {
						continue;
					}
					List<int[]> pit = new ArrayList<>(List.of(new int[] { x, z }));
					boolean shut = true;
					for (int i = 0; i < pit.size() && shut; i++) {
						for (int[] s : sides) {
							int px = pit.get(i)[0] + s[0];
							int pz = pit.get(i)[1] + s[1];
							boolean step = hard[get(px, h, pz)] && !hard[get(px, h + 2, pz)] && !hard[get(pit.get(i)[0], h + 2, pit.get(i)[1])];
							if (hard[get(px, h + 1, pz)] || hard[get(px, h, pz)] && !step || pit.stream().anyMatch(p -> p[0] == px && p[1] == pz)) {
								continue;
							}
							if (!air(px, h, pz) || !hard[get(px, h - 1, pz)] || pit.size() > 8) {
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

	private boolean kept(int x, int h, int z) {
		if (Math.hypot(x, z) < 21.5 && h < 16 || Math.hypot(Math.abs(x) - 78, z) < 6) {
			return true;
		}
		for (BlockPos p : spawns) {
			if (Math.abs(x - p.getX()) < 3 && Math.abs(z - p.getZ()) < 3) {
				return true;
			}
		}
		for (BlockPos p : SPRINGS) {
			if (Math.hypot(Math.abs(x) - Math.abs(p.getX()), z - p.getZ()) < 4 && Math.abs(h + FLOOR - p.getY()) < 6) {
				return true;
			}
		}
		return false;
	}

	/** Fougères, herbes, feuilles mortes et buissons sur la mousse et la terre, à tous les étages. */
	private void undergrowth() {
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				if (edge(x, z) > 5) {
					continue;
				}
				for (int h = -9; h < 32; h++) {
					byte under = get(x, h - 1, z);
					if (under != moss && under != podzol && under != rooted && under != coarse || !air(x, h, z) || !air(x, h + 1, z) || kept(x, h, z)) {
						continue;
					}
					double thick = noise(x, z, 7, 181);
					double r = speck(x, h + 40, z);
					boolean trail = h < 3 && toTrail(Math.abs(x), z) < 0;
					if (r > (trail ? 0.08 : 0.2 + 0.4 * thick)) {
						continue;
					}
					double k = speck(x, h + 41, z);
					boolean near = toTrail(Math.abs(x), z) < 1.2 || h != feetAt(x, z);
					set(x, h, z, under == podzol || under == coarse ? k < 0.6 ? litter : k < 0.85 ? fern : grass
						: k < 0.34 ? fern : k < 0.62 ? grass : k < 0.74 ? carpet : k < 0.84 ? wild : k < 0.9 ? firefly : near ? carpet : x < 0 ? flowerBush : bush);
				}
			}
		}
	}

	/** Lianes à baies, racines et fleurs de spores sous tout ce qui est plein ; lichen lumineux sur les parois. */
	private void hangings() {
		turn(1);
		int[][] sides = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				double clump = noise(x, z, 6, 191);
				int free = 0;
				boolean out = edge(x, z) > 2;
				for (int h = -DEPTH; h < 62; h++) {
					byte b = get(x, h, z);
					if (b == AIR) {
						free++;
						if (h > -9 && h < 34 && !out) {
							double n = noise(x, h, z, 5, 192);
							if (n > 0.66 && speck(x, h, z) < 0.24 && !kept(x, h, z)) {
								for (int s = 0; s < 4; s++) {
									byte o = get(x + sides[s][0], h, z + sides[s][1]);
									if (full[o] && o != moss) {
										set(x, h, z, lichen[s]);
										free = 0;
										break;
									}
								}
							}
						}
						continue;
					}
					if (full[b] && free > 4 && !out && h > 3 && !kept(x, h, z)) {
						double r = speck(x, h + 60, z);
						int long0 = 1 + (int) (speck(x, h + 61, z) * Math.min(9, free - 4));
						if (r < 0.03 + 0.42 * Math.max(0, clump - 0.45)) {
							for (int k = 1; k <= long0; k++) {
								boolean lit = speck(x, h - k, z + 7) < 0.3;
								set(x, h - k, z, k == long0 ? lit ? tipLit : tip : lit ? berries : vine);
							}
						} else if (r > 0.992) {
							set(x, h - 1, z, spore);
						} else if (r > 0.96) {
							set(x, h - 1, z, hangRoots);
						}
					}
					free = 0;
				}
			}
		}
	}

	/** La scène, les bases, les sources et les points d'apparition restent libres, sur un sol plein. */
	private void clearPlaces() {
		disc(0, 0, STAGE + 0.5, 0, STAGE_HEIGHT - 1, (x, h, z) -> AIR);
		List<BlockPos> free = new ArrayList<>(spawns);
		for (int s = -1; s <= 1; s += 2) {
			disc(s * 78, 0, 5, 0, 6, (x, h, z) -> AIR);
			for (BlockPos p : SPRINGS) {
				free.add(new BlockPos(s * p.getX(), p.getY(), p.getZ()));
			}
		}
		for (BlockPos p : free) {
			int h = p.getY() - FLOOR;
			carve(p.getX() - 1, h, p.getZ() - 1, p.getX() + 1, h + 4, p.getZ() + 1);
			box(p.getX() - 1, h - 1, p.getZ() - 1, p.getX() + 1, h - 1, p.getZ() + 1, (x, k, z) -> full[get(x, k, z)] ? KEEP : cutOak);
		}
	}
}
