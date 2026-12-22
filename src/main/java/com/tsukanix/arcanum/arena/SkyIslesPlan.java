package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * Les Îles célestes brisées : une grande île ronde et six autres autour, au-dessus du vide. Des courants d'air ({@link ArenaWinds})
 * portent de l'une à l'autre. Pendant le raid les îles tombent une à une ({@link ArenaFalls}) ; la dernière « île » est le dos du
 * Léviathan, très haut, absent tant qu'on n'y monte pas.
 */
public final class SkyIslesPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon du plateau de l'île du milieu : plat, plein et libre. */
	public static final int STAGE = 18;
	/** Les îles : centre (pieds) et rayon. 0 : le milieu ; 1 et 2 : les camps ; puis nord-ouest, nord-est, sud-ouest, sud-est. */
	public static final List<Isle> ISLES = List.of(new Isle(new BlockPos(0, FLOOR, 0), 26), new Isle(new BlockPos(-66, FLOOR, 0), 19), new Isle(new BlockPos(66, FLOOR, 0), 19),
		new Isle(new BlockPos(-38, FLOOR + 6, -54), 17), new Isle(new BlockPos(38, FLOOR + 6, -54), 17), new Isle(new BlockPos(-38, FLOOR - 4, 54), 17),
		new Isle(new BlockPos(38, FLOOR - 4, 54), 17));
	/** Numéro du dos du Léviathan, après les vraies îles. */
	public static final int BACK = 7;
	/** L'ordre dans lequel elles tombent : il en reste toujours trois. */
	public static final List<Integer> FALLING = List.of(3, 6, 4, 5);
	/** Quatre girouettes à redresser, une par île du nord et du sud (pieds). */
	public static final List<BlockPos> VANES = List.of(ISLES.get(3).at(), ISLES.get(4).at(), ISLES.get(6).at(), ISLES.get(5).at());
	/** Deux ancres à réparer, sur les îles des camps (pieds). */
	public static final List<BlockPos> ANCHORS = List.of(ISLES.get(1).at().west(6), ISLES.get(2).at().east(6));

	/** Le dos : une bande droite de la queue (sud) à la tête (nord). */
	public static final int BACK_Y = FLOOR + 40;
	public static final int BACK_WIDTH = 8;
	public static final int BACK_LENGTH = 36;
	/** Où l'équipe arrive (pieds). */
	public static final BlockPos TAIL = new BlockPos(0, BACK_Y, 30);
	/** Où dort Corvin (pieds). */
	public static final BlockPos HEAD = new BlockPos(0, BACK_Y, -28);
	/** Les trois chaînes de sommeil, de la queue à la tête (pieds). */
	public static final List<BlockPos> CHAINS = List.of(new BlockPos(-4, BACK_Y, 14), new BlockPos(4, BACK_Y, 0), new BlockPos(-4, BACK_Y, -14));
	/** Les épines du dos (pieds, 3 sur 3, hautes de 3) : on s'y cache de la bourrasque. */
	public static final List<BlockPos> SPINES = List.of(new BlockPos(0, BACK_Y, 22), new BlockPos(0, BACK_Y, 7), new BlockPos(0, BACK_Y, -7), new BlockPos(0, BACK_Y, -20));

	/** Une île : son centre (pieds) et son rayon. */
	public record Isle(BlockPos at, int radius) {
	}

	private static final int DEPTH = 34;
	private static final int UP = 74;
	private static final int HX = 96;
	private static final int HZ = 116;
	private static final int LODGE = 26;
	private static final int LODGE_Z = -100;

	/** Le bord d'une île : la forme, ce qui doit rester plat, les buttes qui portent un bâtiment. */
	private record Land(double radius, double[][] lobes, double[][] flats, double[][] mounts, double hill, int deep, int seed) {
	}

	/** Pierres, bois, toiles et plantes d'un camp. */
	private record Dress(byte wall, byte worn, byte trim, byte roofWorn, byte[] stair, byte slab, byte wood, byte plank, byte leafA, byte leafB, byte cloth, byte cloth2, byte lamp, byte glass,
		byte glass2, byte rockA, byte rockB, byte dry, byte flower, byte flower2) {
	}

	private static final int U = 0;
	private static final int V = 1;

	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte rooted = add(Blocks.ROOTED_DIRT);
	private final byte coarse = add(Blocks.COARSE_DIRT);
	private final byte calcite = add(Blocks.CALCITE);
	private final byte rock = add(Blocks.STONE);
	private final byte tuff = add(Blocks.TUFF);
	private final byte slate = add(Blocks.DEEPSLATE);
	private final byte brick = add(Blocks.POLISHED_CALCITE_BRICKS);
	private final byte pale = add(Blocks.POLISHED_CALCITE);
	private final byte pillar = add(Blocks.CALCITE_PILLAR);
	private final byte tuffBrick = add(Blocks.TUFF_BRICKS);
	private final byte pad = add(Blocks.CHISELED_TUFF_BRICKS);
	private final byte[] stair = stairs(Blocks.POLISHED_CALCITE_BRICK_STAIRS);
	private final byte slab = add(Blocks.POLISHED_CALCITE_BRICK_SLAB);
	private final byte amethyst = add(Blocks.AMETHYST_BLOCK);
	private final byte cluster = add(Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
	private final byte violet = add(Blocks.STAINED_GLASS.purple());
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte ice = add(Blocks.PACKED_ICE);
	private final byte blueIce = add(Blocks.BLUE_ICE);
	private final byte frost = add(Blocks.STAINED_GLASS.lightBlue());
	private final byte snow = add(Blocks.SNOW_BLOCK);
	private final byte rail = fence(Blocks.BIRCH_FENCE);
	private final byte beam = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte iron = add(Blocks.IRON_BLOCK);
	private final byte steel = add(Blocks.POLISHED_DEEPSLATE);
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte sail = add(Blocks.WOOL.white());
	private final byte clear = add(Blocks.GLASS);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte grass = add(Blocks.SHORT_GRASS);
	private final byte fern = add(Blocks.FERN);
	private final byte wild = add(Blocks.WILDFLOWERS);
	private final byte daisy = add(Blocks.OXEYE_DAISY);
	private final byte bush = add(Blocks.AZALEA);
	private final byte carpet = add(Blocks.MOSS_CARPET);
	private final byte sea = add(Blocks.SEA_LANTERN);

	private final Dress west = new Dress(add(Blocks.SMOOTH_SANDSTONE), add(Blocks.CUT_SANDSTONE), add(Blocks.CUT_COPPER.waxed().unaffected()), add(Blocks.CUT_COPPER.waxed().exposed()),
		stairs(Blocks.CUT_COPPER_STAIRS.waxed().unaffected()), add(Blocks.SMOOTH_SANDSTONE_SLAB), add(Blocks.MANGROVE_WOOD), add(Blocks.MANGROVE_PLANKS), leaves(Blocks.CHERRY_LEAVES),
		leaves(Blocks.FLOWERING_AZALEA_LEAVES), add(Blocks.WOOL.red()), add(Blocks.WOOL.orange()), add(Blocks.OCHRE_FROGLIGHT), add(Blocks.STAINED_GLASS.orange()),
		add(Blocks.STAINED_GLASS.yellow()), add(Blocks.DYED_TERRACOTTA.white()), add(Blocks.DRIPSTONE_BLOCK), add(Blocks.PODZOL), add(Blocks.ORANGE_TULIP), add(Blocks.POPPY));
	private final Dress east = new Dress(add(Blocks.PRISMARINE_BRICKS), add(Blocks.POLISHED_TUFF), add(Blocks.CUT_COPPER.waxed().oxidized()), add(Blocks.CUT_COPPER.waxed().weathered()),
		stairs(Blocks.CUT_COPPER_STAIRS.waxed().oxidized()), add(Blocks.PRISMARINE_BRICK_SLAB), add(Blocks.SPRUCE_WOOD), add(Blocks.WARPED_PLANKS), leaves(Blocks.PALE_OAK_LEAVES),
		leaves(Blocks.SPRUCE_LEAVES), add(Blocks.WOOL.blue()), add(Blocks.WOOL.lightBlue()), sea, add(Blocks.STAINED_GLASS.cyan()), add(Blocks.STAINED_GLASS.blue()),
		add(Blocks.DYED_TERRACOTTA.lightBlue()), add(Blocks.ANDESITE), add(Blocks.PALE_MOSS_BLOCK), add(Blocks.CORNFLOWER), add(Blocks.ALLIUM));

	// le Léviathan
	private final byte scale = east.rockA;
	private final byte scaleLow = add(Blocks.DYED_TERRACOTTA.cyan());
	private final byte scaleHigh = add(Blocks.WOOL.cyan());
	private final byte scaleBlue = add(Blocks.CONCRETE.cyan());
	private final byte belly = add(Blocks.SMOOTH_QUARTZ);
	private final byte bone = add(Blocks.BONE_BLOCK);
	private final byte black = add(Blocks.CONCRETE.black());

	private final List<BlockPos> spawns;
	private final List<ArenaWinds.Wind> winds;
	/** Un bloc de chaque chose qui flotte (rempli par le dessin). */
	private final List<BlockPos> loose = new ArrayList<>();

	// le repère du morceau en cours : u vers le dehors de la carte, v vers son bord nord ou sud
	private int cx;
	private int cz;
	private int ch;
	private int su = 1;
	private int sv = 1;
	private int part;
	private Dress dress = west;
	/** Cases qui doivent rester vides : lieux, points d'apparition, trajets du vent. */
	private BitSet kept;
	/** Hauteur des pieds sur la terre de chaque colonne. */
	private int[][] ground;

	SkyIslesPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int i = 1; i < ISLES.size(); i++) {
			Isle isle = ISLES.get(i);
			for (int k = 0; k < 3; k++) {
				double a = Math.atan2(isle.at().getZ(), Math.abs(isle.at().getX())) + (k - 1) * 0.9;
				int out1 = (int) Math.round(Math.cos(a) * 9);
				out.add(isle.at().offset(isle.at().getX() < 0 ? -out1 : out1, 0, (int) Math.round(Math.sin(a) * 9)));
			}
		}
		spawns = List.copyOf(out);
		List<ArenaWinds.Wind> w = new ArrayList<>();
		int[][] links = { { 0, 1 }, { 0, 2 }, { 0, 3 }, { 0, 4 }, { 0, 5 }, { 0, 6 }, { 1, 3 }, { 3, 4 }, { 4, 2 }, { 2, 6 }, { 6, 5 }, { 5, 1 } };
		for (int[] l : links) {
			w.add(wind(l[0], l[1]));
			w.add(wind(l[1], l[0]));
		}
		winds = List.copyOf(w);
	}

	private byte leaves(Block block) {
		return add(block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	private static ArenaWinds.Wind wind(int from, int to) {
		Isle a = ISLES.get(from);
		Isle b = ISLES.get(to);
		double dx = b.at().getX() - a.at().getX();
		double dz = b.at().getZ() - a.at().getZ();
		double d = Math.hypot(dx, dz);
		return new ArenaWinds.Wind(a.at().offset(even(dx / d * (a.radius() - 4)), 0, even(dz / d * (a.radius() - 4))),
			b.at().offset(even(-dx / d * (b.radius() - 9)), 0, even(-dz / d * (b.radius() - 9))), from, to);
	}

	/** Arrondi pareil des deux côtés du zéro. */
	private static int even(double v) {
		return (int) (Math.signum(v) * Math.round(Math.abs(v)));
	}

	@Override
	public boolean abyss() {
		return true;
	}

	@Override
	public List<ArenaWinds.Wind> winds() {
		return winds;
	}

	@Override
	public int pieces() {
		return ISLES.size() + 1;
	}

	@Override
	public int hiddenPiece() {
		return BACK;
	}

	@Override
	public int piece(int x, int y, int z) {
		if (z < -78) {
			return -1; // la loge ne tombe jamais
		}
		if (y >= BACK_Y - 12) {
			return BACK;
		}
		int best = -1;
		double near = 1.7;
		for (int i = 0; i < ISLES.size(); i++) {
			Isle isle = ISLES.get(i);
			double d = Math.hypot(x - isle.at().getX(), z - isle.at().getZ()) / isle.radius();
			if (d < near) {
				near = d;
				best = i;
			}
		}
		return best;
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
		return ISLES.getFirst().at();
	}

	@Override
	public BlockPos base(int team) {
		return ISLES.get(team == 1 ? 1 : 2).at();
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - (HX - 4), Math.abs(z) - 80);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	@Override
	protected List<BlockPos> roots() {
		List<BlockPos> out = new ArrayList<>(ISLES.stream().map(i -> i.at().below()).toList());
		out.add(lodge().below());
		out.add(HEAD.below());
		out.addAll(loose);
		return out;
	}

	// ------------------------------------------------------------------ dessin

	/** Les camps : la place, un quai droit, deux jardins au nord et au sud. */
	private static final Land CAMP = new Land(19, new double[][] { { -2, 15, 6.5 }, { -2, -15, 6.5 } }, new double[][] { { 0, 0, 5.5 }, { 6, 0, 4 }, { 12, 0, 6 }, { 14, 10, 4 }, { 14, -10, 4 }, { -17, 0, 3 } },
		new double[][] { { -11, 7, 4, 1 }, { -11, -7, 4, 1 } }, 3.2, 26, 11);
	private static final Land NORTHERN = new Land(17, new double[][] { { 12, 11, 8.5 }, { -10, 11, 6 } }, new double[][] { { 0, 0, 4.5 }, { -16, 0, 3 } }, new double[][] { { 12, 11, 7, 1 }, { -9, 12, 2, 2 } }, 3.6, 27, 31);
	private static final Land SOUTHERN = new Land(17, new double[][] { { 12, 11, 8.5 }, { -8, 13, 6 } }, new double[][] { { 0, 0, 4.5 }, { -16, 0, 3 } }, new double[][] { { 12, 11, 7, 1 } }, 3.2, 27, 53);
	private static final Land MIDDLE = new Land(26.5, new double[][] { { 0, 22, 9 }, { 0, -22, 9 } }, new double[][] { { 0, 0, 19 }, { 0, 23, 9 }, { 0, -23, 9 }, { 26, 0, 3.5 }, { 20, 11, 6 }, { 20, -11, 6 } }, new double[][] {}, 2.2, 33, 71);
	/** Petites îles lointaines, hors de la zone de jeu : { x, h, z, rayon, décor }. */
	private static final int[][] FAR = { { 84, -6, 98, 8, 0 }, { 47, 10, 104, 7, 1 }, { 0, -12, 103, 9, 2 }, { 84, 12, -99, 8, 1 }, { 50, -8, -104, 8, 0 } };

	@Override
	protected void draw() {
		loose.clear();
		kept = new BitSet();
		ground = new int[HX * 2 + 1][HZ * 2 + 1];
		for (int[] row : ground) {
			java.util.Arrays.fill(row, -99);
		}
		keepPlaces();
		for (int i = 0; i < ISLES.size(); i++) {
			frame(i);
			terrain(land(i));
		}
		for (ArenaWinds.Wind w : winds) {
			windPath(w);
		}
		middle();
		for (int i = 1; i <= 2; i++) {
			frame(i);
			camp();
		}
		for (int i = 3; i <= 4; i++) {
			frame(i);
			northIsle();
		}
		for (int i = 5; i <= 6; i++) {
			frame(i);
			southIsle();
		}
		for (int i = 0; i < ISLES.size(); i++) {
			frame(i);
			rim(land(i));
			hangings(land(i));
			meadow(land(i));
		}
		farIsles();
		lodgeShip();
		leviathan();
		kept = null;
		ground = null;
	}

	private static Land land(int i) {
		return i == 0 ? MIDDLE : i < 3 ? CAMP : i < 5 ? NORTHERN : SOUTHERN;
	}

	private void frame(int i) {
		BlockPos at = ISLES.get(i).at();
		frame(at.getX(), at.getY() - FLOOR, at.getZ(), at.getX() < 0 ? -1 : 1, i == 3 || i == 4 ? -1 : 1, i);
	}

	private void frame(int x, int h, int z, int s, int t, int piece) {
		cx = x;
		ch = h;
		cz = z;
		su = s;
		sv = t;
		part = piece;
		dress = s < 0 ? west : east;
	}

	private static int cell(int x, int h, int z) {
		return ((x + HX) * (HZ * 2 + 1) + z + HZ) * (DEPTH + UP + 2) + h + DEPTH + 1;
	}

	/** Garde vide un rond de {@code high} cases de haut (vraies coordonnées, h depuis le sol principal). */
	private void keep(double x, double h, double z, double r, double high) {
		for (int a = (int) Math.ceil(x - r); a <= x + r; a++) {
			for (int b = (int) Math.ceil(z - r); b <= z + r; b++) {
				for (int k = (int) Math.floor(h + 0.01); k < h + high; k++) {
					if (Math.hypot(a - x, b - z) <= r && inside(a, k, b)) {
						kept.set(cell(a, k, b));
					}
				}
			}
		}
	}

	private void keep(BlockPos p, double r, int high) {
		keep(p.getX(), p.getY() - FLOOR, p.getZ(), r, high);
	}

	private void keepPlaces() {
		keep(center(), STAGE + 0.5, 15);
		for (int i = 1; i < ISLES.size(); i++) {
			keep(ISLES.get(i).at(), i < 3 ? 4.6 : 3.2, 5);
		}
		ANCHORS.forEach(p -> keep(p, 2.6, 5));
		spawns.forEach(p -> keep(p, 1.6, 4));
		for (ArenaWinds.Wind w : winds) {
			BlockPos a = w.from();
			BlockPos b = w.to();
			keep(a, 2, 4);
			keep(b, 2, 4);
			double far = Math.sqrt(a.distSqr(b));
			for (double t = 0; t <= 1; t += 0.4 / far) { // la même courbe que ArenaWinds
				keep(a.getX() + (b.getX() - a.getX()) * t, a.getY() - FLOOR + (b.getY() - a.getY()) * t + 4 * t * (1 - t) * (3 + far * 0.12), a.getZ() + (b.getZ() - a.getZ()) * t, 1.9, 3.2);
			}
		}
		for (int z = -33; z <= 33; z++) {
			for (int x = -BACK_WIDTH; x <= BACK_WIDTH; x++) {
				keep(x, BACK_Y - FLOOR, z, 0.3, 6);
			}
		}
	}

	/** Pose un bloc du morceau en cours ; refusé hors de son morceau et dans les cases gardées. */
	private void put(int u, int h, int v, byte b) {
		int x = cx + su * u;
		int y = ch + h;
		int z = cz + sv * v;
		if (inside(x, y, z) && piece(x, FLOOR + y, z) == part && !kept.get(cell(x, y, z))) {
			set(x, y, z, b);
		}
	}

	private byte see(int u, int h, int v) {
		return get(cx + su * u, ch + h, cz + sv * v);
	}

	private void soft(int u, int h, int v, byte b) {
		if (see(u, h, v) == AIR) {
			put(u, h, v, b);
		}
	}

	private void fill(int u0, int h0, int v0, int u1, int h1, int v1, byte b) {
		for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) {
			for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) {
				for (int h = h0; h <= h1; h++) {
					put(u, h, v, b);
				}
			}
		}
	}

	private void stroke(double u0, double h0, double v0, double u1, double h1, double v1, double r, byte b) {
		double n = Math.ceil(Math.max(Math.abs(u1 - u0), Math.max(Math.abs(h1 - h0), Math.abs(v1 - v0))) * 2) + 1;
		for (int i = 0; i <= n; i++) {
			double u = u0 + (u1 - u0) * i / n;
			double h = h0 + (h1 - h0) * i / n;
			double v = v0 + (v1 - v0) * i / n;
			if (r <= 0) {
				put((int) Math.round(u), (int) Math.round(h), (int) Math.round(v), b);
				continue;
			}
			for (int a = (int) Math.ceil(u - r); a <= u + r; a++) {
				for (int c = (int) Math.ceil(v - r); c <= v + r; c++) {
					for (int k = (int) Math.ceil(h - r); k <= h + r; k++) {
						if ((a - u) * (a - u) + (c - v) * (c - v) + (k - h) * (k - h) <= r * r) {
							put(a, k, c, b);
						}
					}
				}
			}
		}
	}

	/** Escalier qui monte vers +u, -u, +v ou -v. */
	private byte step(byte[] of, int axis, int way) {
		return axis == U ? of[su * way > 0 ? EAST : WEST] : of[sv * way > 0 ? SOUTH : NORTH];
	}

	/** Pieds à {@code height}, au demi-bloc près. */
	private void tread(int u, double height, int v, byte block, byte half) {
		int two = (int) Math.round(height * 2);
		int h = Math.floorDiv(two, 2);
		put(u, h - 1, v, block);
		if ((two & 1) == 1) {
			put(u, h, v, half);
		}
	}

	private static double smooth(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Écart entre deux directions, en degrés. */
	private static double apart(double a, double b) {
		double d = Math.abs(a - b) % 360;
		return Math.min(d, 360 - d);
	}

	private int groundAt(int u, int v) {
		int x = cx + su * u;
		int z = cz + sv * v;
		return Math.abs(x) > HX || Math.abs(z) > HZ || ground[x + HX][z + HZ] == -99 ? -99 : ground[x + HX][z + HZ] - ch;
	}

	private byte masonry(int u, int h, int v) {
		double n = noise(u, h, v, 4, 201) + (speck(u, h, v) - 0.5) * 0.4;
		return n < 0.36 ? dress.wall : n < 0.46 ? dress.worn : n < 0.8 ? brick : n < 0.9 ? pale : tuffBrick;
	}

	// ------------------------------------------------------------------ la terre des îles

	/** Distance au bord vers le dedans ; négative dehors. */
	private double edge(Land l, int u, int v) {
		double a = Math.toDegrees(Math.atan2(v, u)) + 180;
		double e = l.radius + 3.4 * noise(a, 0, 21, l.seed) + 1.6 * noise(a, 0, 7, l.seed + 1) - 1.5 - Math.hypot(u, v);
		for (double[] b : l.lobes) {
			e = Math.max(e, b[2] + 1.6 * noise(u, v, 3, l.seed + 2) - 0.8 - Math.hypot(u - b[0], v - b[1]));
		}
		return l == CAMP ? Math.min(e, 16.5 - u) : e;
	}

	private void terrain(Land l) {
		int n = (int) l.radius + 12;
		double[][] tips = new double[8][];
		for (int i = 0; i < tips.length; i++) {
			double a = i * 51 + 30 * speck(l.seed, i, 1);
			double far = i == 0 ? 0 : l.radius * (0.3 + 0.36 * speck(l.seed, i, 2));
			tips[i] = new double[] { Math.cos(Math.toRadians(a)) * far, Math.sin(Math.toRadians(a)) * far, l.radius * (i == 0 ? 0.62 : 0.22 + 0.14 * speck(l.seed, i, 3)),
				l.deep * (i == 0 ? 0.62 : 0.3 + 0.3 * speck(l.seed, i, 4)) };
		}
		for (int u = -n; u <= n; u++) {
			for (int v = -n; v <= n; v++) {
				int m = part == 0 && su * u < 0 ? -u : u; // l'île du milieu est son propre miroir
				double e = edge(l, m, v);
				if (e <= 0) {
					continue;
				}
				double rise = Math.clamp(l.hill * (1.25 * noise(m, v, 8, l.seed + 3) - 0.2) + 0.8 * noise(m, v, 3, l.seed + 4), 0, 4);
				for (double[] b : l.mounts) {
					double k = smooth(1 - (Math.hypot(m - b[0], v - b[1]) - b[2]) / 4);
					rise = rise * (1 - k) + b[3] * k;
				}
				rise *= calm(l, m, v);
				int g = (int) Math.round(rise);
				double deep = 1.6 + Math.min(e, 9) * 0.55 + (e > 1.5 ? 3 * noise(m, v, 2.6, l.seed + 5) : 0);
				double tip = 0;
				for (double[] b : tips) {
					double d = Math.hypot(m - b[0], v - b[1]) / b[2];
					tip = Math.max(tip, d < 1 ? b[3] * Math.pow(1 - d, 1.15) : 0);
				}
				int bottom = -(int) Math.min(deep + tip, l.deep);
				for (int h = bottom; h < g; h++) {
					put(u, h, v, soil(l, m, h, v, g - h, (double) (g - h) / (g - bottom), h == bottom));
				}
				ground[cx + su * u + HX][cz + sv * v + HZ] = g + ch;
			}
		}
	}

	/** 0 là où la terre doit être plate, 1 ailleurs. */
	private double calm(Land l, int u, int v) {
		double w = 1;
		for (double[] b : l.flats) {
			w = Math.min(w, (Math.hypot(u - b[0], v - b[1]) - b[2]) / 3.5);
		}
		if (part >= 0 && part < BACK) {
			int x = cx + su * u;
			int z = cz + sv * v;
			for (BlockPos p : spawns) {
				w = Math.min(w, (Math.hypot(x - p.getX(), z - p.getZ()) - 2) / 3.5);
			}
			for (ArenaWinds.Wind k : winds) {
				if (k.a() == part) {
					w = Math.min(w, (Math.hypot(x - k.from().getX(), z - k.from().getZ()) - 2.4) / 3.5);
				}
				if (k.b() == part) {
					w = Math.min(w, (Math.hypot(x - k.to().getX(), z - k.to().getZ()) - 2.4) / 3.5);
				}
			}
		}
		return smooth(w);
	}

	private byte soil(Land l, int u, int h, int v, int k, double f, boolean last) {
		double n = noise(u, v, 6, l.seed + 6) + (speck(u, h, v) - 0.5) * 0.3;
		if (k == 1) {
			return n > 0.7 ? dress.dry : n < 0.2 ? coarse : moss;
		}
		if (k < 4) {
			return n < 0.35 ? coarse : rooted;
		}
		if (last && speck(u, 7, v) < 0.02) {
			return dress.lamp;
		}
		double band = noise(u, v, 9, l.seed + 7) * 5 + h * 0.9 + speck(u, h, v) * 0.8;
		double at = f + (noise(u, h, v, 5, l.seed + 8) - 0.5) * 0.45;
		int stripe = Math.floorMod((int) Math.floor(band), 7);
		if (at < 0.5) {
			return stripe < 3 ? calcite : stripe < 5 ? dress.rockA : dress.rockB;
		}
		if (at < 0.74) {
			return stripe < 2 ? dress.rockA : stripe < 5 ? dress.rockB : rock;
		}
		return noise(u, h, v, 3, l.seed + 9) > 0.74 ? amethyst : stripe < 3 ? tuff : slate;
	}

	/** Murets et pierres dressées le long du bord, par endroits ; ailleurs rien ne retient. */
	private void rim(Land l) {
		for (int[] c : cells(l)) {
			int u = c[0];
			int v = c[1];
			double e = edge(l, part == 0 && su * u < 0 ? -u : u, v);
			int g = groundAt(u, v);
			if (e > 1.5 || see(u, g - 1, v) == AIR || see(u, g, v) != AIR) {
				continue;
			}
			int m = part == 0 ? Math.abs(u) : u;
			double a = Math.toDegrees(Math.atan2(v, m)) + 180;
			if (noise(a, 0, 15, l.seed + 10) > 0.6 && speck(m, 3, v) > 0.12) {
				put(u, g, v, speck(m, 4, v) < 0.2 ? slab : speck(m, 5, v) < 0.4 ? pale : brick);
			}
		}
	}

	/** Colonnes de terre de l'île en cours. */
	private List<int[]> cells(Land l) {
		List<int[]> out = new ArrayList<>();
		int n = (int) l.radius + 12;
		for (int u = -n; u <= n; u++) {
			for (int v = -n; v <= n; v++) {
				int m = part == 0 && su * u < 0 ? -u : u;
				if (groundAt(u, v) != -99 && edge(l, m, v) > 0) {
					out.add(new int[] { u, v });
				}
			}
		}
		return out;
	}

	/** Dessous : grands cristaux pendus, grappes, et cascades gelées sur le bord. */
	private void hangings(Land l) {
		for (int side = part == 0 ? -1 : 1; side <= 1; side += 2) {
			if (part == 0) {
				frame(0, 0, 0, side, 1, 0);
			}
			for (int i = 0; i < 9; i++) {
				double a = Math.toRadians(part == 0 ? -80 + i * 20 : i * 40 + 20 * speck(l.seed, i, 11));
				double far = l.radius * (0.25 + 0.55 * speck(l.seed, i, 12));
				crystal((int) Math.round(Math.cos(a) * far), (int) Math.round(Math.sin(a) * far), 1.1 + 1.3 * speck(l.seed, i, 13), 5 + hash(l.seed, i, 14) % 8, i % 3 == 0);
			}
			int[] at = part == 0 ? new int[] { 49, -49, 14 } : part < 3 ? new int[] { 128, -128 } : new int[] { 70, 150 };
			for (int a : at) {
				frozenFall(l, a);
			}
		}
		frame(Math.max(part, 0));
	}

	private void crystal(int u, int v, double r, int length, boolean purple) {
		int g = groundAt(u, v);
		if (g == -99) {
			return;
		}
		int h = g - 1;
		while (see(u, h, v) != AIR && h > -40) {
			h--;
		}
		for (int k = -5; k <= length; k++) {
			double now = k < 0 ? r : r * Math.min(1, (length - k + 0.6) / (length * 0.55));
			for (int a = -3; a <= 3; a++) {
				for (int b = -3; b <= 3; b++) {
					double d = Math.max(Math.abs(b), Math.abs(a) * 0.87 + Math.abs(b) * 0.5);
					if (d > now || k < 0 && see(u + a, h - k, v + b) != AIR) {
						continue;
					}
					boolean core = d < now - 0.9 && k < length - 2;
					put(u + a, h - k, v + b, core ? purple ? pearl : dress.lamp : purple ? speck(a, k, b) < 0.4 ? amethyst : violet : speck(a, k, b) < 0.25 ? dress.glass2 : dress.glass);
				}
			}
		}
		if (see(u, h - length, v) == amethyst || see(u, h - length, v) == violet) {
			put(u, h - length - 1, v, cluster);
		}
	}

	private void frozenFall(Land l, int degrees) {
		double c = Math.cos(Math.toRadians(degrees));
		double s = Math.sin(Math.toRadians(degrees));
		double far = 10;
		while (edge(l, (int) Math.round(c * far), (int) Math.round(s * far)) > 0) {
			far += 0.25;
		}
		int top = groundAt((int) Math.round(c * (far - 1)), (int) Math.round(s * (far - 1)));
		for (int u = (int) (c * far) - 9; u <= c * far + 9; u++) {
			for (int v = (int) (s * far) - 9; v <= s * far + 9; v++) {
				double along = u * c + v * s - far;
				double aside = Math.abs(u * s - v * c);
				double wide = along < -4 ? 2.6 - Math.abs(along + 5.5) * 0.7 : 1.7;
				int g = groundAt(u, v);
				if (g != -99 && edge(l, u, v) > 0) {
					if (along > -8 && aside < wide && see(u, g - 1, v) != AIR && see(u, g, v) == AIR) { // le bassin et son ruisseau
						put(u, g - 1, v, speck(u, 21, v) < 0.3 ? blueIce : ice);
					}
				} else if (along > -2 && along < 1.3 && aside < 2.7 - speck(u, 22, v) * 0.8) { // le rideau
					int len = (int) (5 + 11 * noise(u, v, 1.6, l.seed + 12) + 6 * speck(u, 24, v) - along * 2 - aside * 2.5);
					for (int h = top - 1; h >= top - len; h--) {
						double n = noise(u, h * 0.4, v, 1.7, l.seed + 14) + (speck(u, h, v) - 0.5) * 0.3;
						soft(u, h, v, h > top - 3 && n < 0.6 || n < 0.22 ? snow : h < top - len + 3 || n < 0.5 ? frost : n < 0.75 ? ice : blueIce);
					}
				}
			}
		}
	}

	/** Herbes hautes, fleurs et buissons là où la mousse est restée nue. */
	private void meadow(Land l) {
		for (int[] c : cells(l)) {
			int u = c[0];
			int v = c[1];
			int m = part == 0 ? Math.abs(u) : u;
			int g = groundAt(u, v);
			dress = cx + su * u < 0 ? west : east;
			if (see(u, g - 1, v) != moss || see(u, g, v) != AIR || part == 0 && Math.hypot(u, v) < 19.5) {
				continue;
			}
			double n = noise(m, v, 5, l.seed + 13);
			double s = speck(m, 31, v);
			byte b = s < 0.03 ? bush : n > 0.62 && s < 0.5 ? s < 0.2 ? dress.flower : s < 0.36 ? dress.flower2 : daisy : n < 0.34 && s < 0.4 ? wild : s < 0.45 ? s < 0.12 ? fern : grass : s > 0.93 ? carpet : AIR;
			put(u, g, v, b);
		}
		if (part > 0) {
			frame(part);
		}
	}

	/** Un pas usé entre le départ du vent et le milieu de l'île, et la dalle d'où il souffle. */
	private void windPath(ArenaWinds.Wind w) {
		frame(w.a());
		int u1 = su * (w.from().getX() - cx);
		int v1 = sv * (w.from().getZ() - cz);
		if (part != 0) {
			for (double k = 0.25; k < 1; k += 0.03) {
				for (int a = -1; a <= 1; a++) {
					for (int b = -1; b <= 1; b++) {
						int u = (int) Math.round(u1 * k) + a;
						int v = (int) Math.round(v1 * k) + b;
						int g = groundAt(u, v);
						double n = speck(u, 41, v);
						if (g != -99 && n < (a == 0 && b == 0 ? 0.85 : 0.3)) {
							put(u, g - 1, v, n < 0.2 ? tuffBrick : n < 0.3 ? coarse : dress.wall);
						}
					}
				}
			}
		}
		dress = w.from().getX() < 0 ? west : east;
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				int far = Math.abs(a) + Math.abs(b);
				if (far < 4) {
					put(u1 + a, -1, v1 + b, far == 0 ? dress.lamp : far == 3 ? pale : Math.abs(a) == Math.abs(b) ? pad : dress.trim);
				}
			}
		}
	}

	/** Une place ronde : anneaux de pierre mangés par la mousse. */
	private void plaza(int u0, int v0, double r) {
		int n = (int) r + 1;
		for (int a = -n; a <= n; a++) {
			for (int b = -n; b <= n; b++) {
				double d = Math.hypot(a, b);
				int g = groundAt(u0 + a, v0 + b);
				if (d > r || g != 0 || see(u0 + a, -1, v0 + b) == dress.lamp) {
					continue;
				}
				boolean ray = a == 0 || b == 0 || Math.abs(a) == Math.abs(b);
				if (d > 2 && noise(u0 + a, v0 + b, 3, 61) > 0.75) {
					continue;
				}
				put(u0 + a, -1, v0 + b, d < 0.8 ? gold : d > r - 1 ? tuffBrick : ray ? dress.trim : (int) d % 3 == 1 ? dress.wall : brick);
			}
		}
	}

	// ------------------------------------------------------------------ petites choses

	private void post(int u, int v, int high) {
		int g = groundAt(u, v);
		if (g == -99) {
			return;
		}
		put(u, g, v, brick);
		for (int h = 1; h < high; h++) {
			put(u, g + h, v, rail);
		}
		put(u, g + high, v, dress.lamp);
		put(u, g + high + 1, v, slab);
	}

	/** Colonne cassée à {@code high}, avec son socle ; entière si {@code whole}. */
	private void column(int u, int h0, int v, int high, boolean whole) {
		for (int a = -1; a <= 1; a++) {
			for (int b = -1; b <= 1; b++) {
				int far = Math.abs(a) + Math.abs(b);
				int up = high - (whole ? 0 : hash(u + a, 51, v + b) % 3);
				for (int h = 0; h < up; h++) {
					if (far == 0 || h == 0 || whole && h == up - 1 || far == 1 && h < up - 1) {
						put(u + a, h0 + h, v + b, h == 0 || h == up - 1 && whole ? pale : far == 0 && h % 5 == 3 ? dress.trim : pillar);
					}
				}
			}
		}
	}

	/** Un arbre couché par le vent du nord. */
	private void tree(int u, int v, int high, double r) {
		int g = groundAt(u, v);
		if (g == -99) {
			return;
		}
		double way = sv * 0.55;
		for (int h = -2; h <= high; h++) {
			double k = Math.max(0, h) / (double) high;
			double b = v + way * high * k * k;
			for (int a = 0; a <= (h < 2 ? 1 : 0); a++) {
				put(u + a, g + h, (int) Math.round(b), dress.wood);
				put(u, g + h, (int) Math.round(b) + (h < high - 2 ? 1 : 0), dress.wood);
			}
		}
		double[][] masses = { { 0, 0, 1, 1 }, { 0.5, -1.6, 0.72, 1.7 }, { -0.7, -0.6, 0.66, 0.8 }, { 0.2, 1, 0.7, 0.5 } };
		int[][] tops = new int[41][41]; // le plus haut feuillage, autour du tronc
		for (double[] m : masses) {
			double cu = u + m[0] * r;
			double c = g + high + m[1];
			double cv = v + way * high + sv * m[3] * r * 0.6;
			double q = r * m[2];
			for (int a = (int) (cu - q) - 1; a <= cu + q + 1; a++) {
				for (int b = (int) (cv - q * 1.3) - 1; b <= cv + q * 1.3 + 1; b++) {
					for (int h = (int) (c - q * 0.5); h <= c + q * 0.95; h++) {
						double d = Math.hypot(Math.hypot((a - cu) / q, (b - cv) / (q * 1.3)), (h - c) / (h < c ? q * 0.45 : q * 0.9)) + (noise(a, h, b, 2.6, 71) - 0.5) * 0.35;
						if (d < 1) {
							soft(a, h, b, noise(a, h, b, 3, 72) < 0.6 ? dress.leafA : dress.leafB);
							if (see(a, h, b) == dress.leafA || see(a, h, b) == dress.leafB) {
								tops[a - u + 20][b - v + 20] = Math.max(tops[a - u + 20][b - v + 20], h - g + 1);
							}
						}
					}
				}
			}
		}
		for (int round = 0; round < 8; round++) { // en pente douce : personne ne reste coincé sur une branche au-dessus du vide
			for (int a = 1; a < 40; a++) {
				for (int b = 1; b < 40; b++) {
					int up = Math.max(Math.max(tops[a - 1][b], tops[a + 1][b]), Math.max(tops[a][b - 1], tops[a][b + 1])) - 1;
					while (tops[a][b] > 0 && tops[a][b] < up) {
						soft(a + u - 20, g + tops[a][b]++, b + v - 20, dress.leafA);
					}
				}
			}
		}
	}

	/** Arche de ruine, dans le sens de u : deux piles, un cintre dont il manque un morceau. */
	private void arch(int u0, int v0, int half, int high, boolean cut) {
		int g = Math.max(0, Math.max(groundAt(u0 - half, v0), groundAt(u0 + half, v0)));
		for (int a = -half - 1; a <= half + 1; a++) {
			for (int b = 0; b <= 1; b++) {
				int low = groundAt(u0 + a, v0 + b);
				if (low == -99) {
					continue;
				}
				double turn = Math.min(1, Math.abs(a) / (half - 0.4));
				int under = high - 3 + (int) Math.round(3 * Math.sqrt(1 - turn * turn));
				for (int h = low; h < g + high + 2; h++) {
					boolean pier = Math.abs(a) >= half;
					if (!pier && h < g + under || cut && a > 0 && a < half + 1 && h > g + high - 1 - a + b || h == g + high + 1 && speck(a, h, b) < 0.4) {
						continue;
					}
					put(u0 + a, h, v0 + b, !pier && h == g + under ? dress.trim : masonry(u0 + a, h, v0 + b));
				}
			}
		}
	}

	/** Bout de pont cassé vers -u ou +u : tablier, voûte dessous, parapets ébréchés. */
	private void stub(int from, int to, int v0, int half) {
		int way = to > from ? 1 : -1;
		int n = Math.abs(to - from);
		boolean[] cut = new boolean[half * 2 + 1];
		for (int i = -3; i <= n; i++) {
			int u = from + way * i;
			for (int b = -half; b <= half; b++) {
				if (Math.abs(b) < half) { // rien ne barre le passage
					for (int h = 0; h < 3; h++) {
						put(u, h, v0 + b, AIR);
						kept.set(cell(cx + su * u, ch + h, cz + sv * (v0 + b)));
					}
				}
				cut[b + half] |= i > n - 3 && speck(i, 81, b) < (i - n + 3) * 0.33;
				if (i < 0 || cut[b + half]) {
					continue;
				}
				int thick = 1 + (int) Math.max(0, 5 - i * 0.8 + (Math.abs(b) == half ? 1 : 0));
				for (int k = 1; k <= thick; k++) {
					soft(u, -k, v0 + b, masonry(u, -k, v0 + b));
				}
				put(u, -1, v0 + b, Math.abs(b) == half ? pale : b == 0 && i % 3 == 0 ? dress.trim : speck(u, 82, b) < 0.3 ? tuffBrick : brick);
				if (Math.abs(b) == half && speck(i, 83, b) > 0.3) {
					put(u, 0, v0 + b, i % 4 == 0 ? pale : slab);
				}
			}
		}
	}

	/** Girouette géante : un mât, une flèche de cuivre et une flamme de toile. */
	private void vane(int u, int v) {
		int g = groundAt(u, v);
		for (int a = -1; a <= 1; a++) {
			for (int b = -1; b <= 1; b++) {
				put(u + a, g, v + b, Math.abs(a) + Math.abs(b) == 2 ? slab : pale);
			}
		}
		for (int h = 1; h <= 9; h++) {
			put(u, g + h, v, h % 4 == 0 ? dress.trim : rail);
		}
		put(u, g + 10, v, gold);
		for (int k = -4; k <= 5; k++) {
			put(u, g + 9, v + k, k > 3 || k == 0 ? gold : dress.trim);
			if (k < -1) {
				put(u, g + 10, v + k, k == -4 ? dress.trim : dress.cloth);
				put(u, g + 8, v + k, k == -4 ? dress.trim : dress.cloth2);
			}
		}
		put(u - 1, g + 9, v + 3, dress.trim);
		put(u + 1, g + 9, v + 3, dress.trim);
	}

	private void banner(int u, int h, int v, int length, int wide) {
		for (int k = 0; k < length; k++) {
			for (int b = 0; b < wide; b++) {
				if (k < length - 1 || b != wide / 2) {
					soft(u, h - k, v + b, k % 5 == 2 ? gold : (b == 0 || b == wide - 1) ? dress.cloth2 : dress.cloth);
				}
			}
		}
	}

	// ------------------------------------------------------------------ l'île du milieu

	private void middle() {
		stageFloor();
		for (int s = -1; s <= 1; s += 2) {
			for (int t = -1; t <= 1; t += 2) {
				frame(0, 0, 0, s, t, 0);
				gallery();
			}
			frame(0, 0, 0, s, 1, 0);
			stub(26, 34, 0, 2);
			post(26, 4, 3);
			post(26, -4, 3);
		}
		for (int s = -1; s <= 1; s += 2) {
			frame(0, 0, 0, s, -1, 0);
			greatRing();
			frame(0, 0, 0, s, 1, 0);
			brokenStair();
		}
	}

	/** Une rose des vents : huit pointes, la moitié de chacune à l'ombre. */
	private void stageFloor() {
		for (int x = -20; x <= 20; x++) {
			for (int z = -20; z <= 20; z++) {
				double d = Math.hypot(x, z);
				if (d > STAGE + 1.4) {
					continue;
				}
				frame(0, 0, 0, x < 0 ? -1 : 1, z < 0 ? -1 : 1, 0);
				int u = Math.abs(x);
				int v = Math.abs(z);
				double n = noise(u, z, 5, 91) + (speck(u, 92, z) - 0.5) * 0.3;
				int hi = Math.max(u, v);
				int lo = Math.min(u, v);
				double along = (u + v) / 1.4142;
				double aside = Math.abs(u - v) / 1.4142;
				byte b;
				if (d < 2.3) {
					b = d < 0.5 ? pearl : d < 1.5 ? gold : dress.trim;
				} else if (lo <= (1 - hi / 17.5) * 4.4) {
					b = lo == 0 ? pale : u > v == lo % 2 > 0 ? dress.trim : dress.roofWorn;
				} else if (aside <= (1 - along / 13.5) * 3.2) {
					b = u > v ? dress.wall : steel;
				} else if (d > STAGE - 0.6) {
					b = Math.round(Math.toDegrees(Math.atan2(v, u))) % 15 < 4 ? dress.lamp : dress.trim;
				} else if (d > STAGE - 2.6) {
					b = n > 0.7 ? moss : tuffBrick;
				} else if (d > 13 && d < 14.2) {
					b = steel;
				} else {
					b = n > 0.72 ? moss : n > 0.6 ? tuffBrick : n < 0.3 ? calcite : (u + v) % 3 == 0 ? pale : brick;
				}
				put(u, -1, v, b);
			}
		}
	}

	/** Quatre galeries au bord de la scène : une rampe, une terrasse sur arcades, des colonnes brisées. */
	private void gallery() {
		for (int u = 10; u <= 28; u++) {
			for (int v = 2; v <= 24; v++) {
				double d = Math.hypot(u, v);
				double a = Math.toDegrees(Math.atan2(v, u));
				if (d < 19.6 || d > 25.2 || a < 10.5 || a > 45) {
					continue;
				}
				double up = Math.clamp((a - 11) / 15 * 4, 0.5, 4);
				boolean outer = d > 24.2;
				boolean inner = d < 20.6;
				for (int h = groundAt(u, v); h < (int) up; h++) { // plein sous la rampe, ouvert sous la terrasse
					boolean pile = a < 26 || (outer || inner) && apart(a, 28) < 1.6 || (outer || inner) && apart(a, 36) < 1.6 || a > 43.6 && (outer || inner);
					put(u, h, v, h == 3 || pile ? h == 3 ? speck(u, 95, v) < 0.3 ? tuffBrick : brick : masonry(u, h, v) : AIR);
				}
				tread(u, up, v, a < 26 ? brick : see(u, (int) up - 1, v) == AIR ? brick : see(u, (int) up - 1, v), slab);
				if (outer && speck(u, 96, v) > 0.2) {
					put(u, (int) Math.ceil(up), v, speck(u, 97, v) < 0.3 ? slab : pale);
				}
			}
		}
		double[][] at = { { 29, 23.4, 5 }, { 35, 23.4, 7 }, { 41.5, 23.4, 4 } };
		for (double[] c : at) {
			column((int) Math.round(Math.cos(Math.toRadians(c[0])) * c[1]), 4, (int) Math.round(Math.sin(Math.toRadians(c[0])) * c[1]), (int) c[2], false);
		}
		put(18, 3, 13, dress.lamp);
		put(21, 0, 11, AIR);
		banner(17, 2, 12, 3, 1);
	}

	/** Au nord, le grand anneau où la cité attrapait le vent : il a éclaté, et ses morceaux n'ont jamais fini de tomber. */
	private void greatRing() {
		int v0 = 23;
		for (int u = 0; u <= 14; u++) {
			for (int h = -2; h <= 27; h++) {
				double d = Math.hypot(u, h - 10);
				if (d < 9.3 || d > 13.2) {
					continue;
				}
				double a = Math.toDegrees(Math.atan2(h - 10, u)); // 90 : le haut
				boolean gap = a > 66 + 7 * noise(d, 0, 1.3, 101);
				for (int b = -1; b <= 1; b++) {
					boolean face = d < 10.2 || d > 12.3;
					if (Math.abs(b) == 1 && d > 12.8) {
						continue;
					}
					byte what = face ? dress.trim : Math.floorMod((int) Math.round(a), 30) < 5 ? Math.abs(b) == 1 ? dress.lamp : gold : masonry(u, h, b);
					if (!gap) {
						put(u, h, v0 + b, what);
					} else if (a > 76 && a < 87) { // un éclat, resté en l'air
						put(u + 1, h + 3, v0 + b + 1, what);
						if (b == 0) {
							loose.add(new BlockPos(su * (u + 1), FLOOR + h + 3, sv * (v0 + 1)));
						}
					}
				}
			}
		}
		// son cœur : un éclat de vent sur son socle
		for (int h = 0; h <= 8; h++) {
			double r = h < 2 ? 2.6 - h : h == 2 ? 0 : 1.7 - Math.abs(h - 5.5) * 0.45;
			for (int u = 0; u <= 3; u++) {
				for (int b = -3; b <= 3; b++) {
					if (Math.hypot(u, b) <= r) {
						put(u, h, v0 + b, h < 2 ? h == 0 ? tuffBrick : pale : u == 0 && b == 0 ? pearl : speck(u, h, b) < 0.4 ? dress.glass : clear);
					}
				}
			}
		}
		put(0, 2, v0, dress.trim);
		for (int h = 0; h < 5; h++) { // contreforts
			fill(9, h, v0 - 3 + h / 2, 11, h, v0 + 3 - h / 2, masonry(9, h, v0));
		}
		for (int k = 0; k < 2; k++) {
			int u = 4 + k * 3;
			int top = 10 + (int) Math.round(Math.sqrt(9.3 * 9.3 - u * u));
			for (int h = top; h > top - 4 - k; h--) {
				put(u, h, v0, chain);
			}
			put(u, top - 4 - k, v0, dress.trim);
			put(u, top - 5 - k, v0, dress.trim);
			put(u, top - 6 - k, v0, dress.lamp);
		}
	}

	/** Au sud, un grand escalier qui montait vers la cité et finit dans le vide. */
	private void brokenStair() {
		for (int k = 0; k <= 11; k++) {
			int v = 20 + k;
			int up = Math.min(k, 7);
			for (int u = 0; u <= 5; u++) {
				if (k > 8 && speck(u, 111, k) < (k - 8) * 0.28) {
					continue;
				}
				boolean side = u == 5;
				for (int h = Math.max(-4, up - (k > 7 ? 2 + (11 - k) : 99)); h < up; h++) {
					boolean vault = !side && u < 4 && h < up - 2 && k >= 4 && k < 9 && h >= 0; // on s'abrite dessous
					put(u, h, v, vault ? AIR : h < 0 && see(u, h, v) != AIR ? KEEP : masonry(u, h, v));
				}
				if (!side) {
					put(u, up, v, k < 7 ? step(stair, V, 1) : AIR);
					if (k >= 7) {
						put(u, up - 1, v, u == 0 ? dress.trim : (u + k) % 2 == 0 ? pale : brick);
					}
				} else {
					put(u, up, v, masonry(u, up, v));
					put(u, up + 1, v, k % 3 == 0 ? dress.lamp : slab);
				}
			}
		}
		fill(4, 0, 25, 5, 2, 27, AIR); // l'abri sous l'escalier s'ouvre sur les côtés
		column(9, groundAt(9, 22), 22, 12, false);
		column(10, groundAt(10, 26), 26, 8, false);
		banner(8, 10, 22, 7, 1);
		for (int i = 0; i < 6; i++) { // des tambours de colonne tombés
			put(7 + i % 2, groundAt(7 + i % 2, 20) + i / 4, 19 + i % 3, pillar);
		}
	}

	// ------------------------------------------------------------------ les camps

	private void camp() {
		plaza(0, 0, 5.6);
		plaza(6, 0, 3.2);
		quay();
		anchorGate();
		house(-11, 8, -1);
		house(-11, -8, 1);
		garden(-2, 16);
		garden(-2, -16);
		stub(-17, -25, 0, 2);
		post(-8, 3, 3);
		post(-8, -3, 3);
		post(4, 11, 3);
		post(4, -11, 3);
		tree(9, 13, 7, 3.6);
		tree(9, -13, 8, 3.6);
		// des caisses et des ballots : de quoi se cacher en arrivant
		for (int t = -1; t <= 1; t += 2) {
			fill(12, 0, t * 5, 13, 1, t * 6, dress.plank);
			fill(12, 2, t * 5, 12, 2, t * 5, dress.cloth2);
			put(11, 0, t * 6, dress.cloth);
			put(2, 0, t * 9, dress.plank);
			fill(1, 0, t * 9, 1, 1, t * 10, dress.plank);
		}
		ship();
	}

	private void quay() {
		for (int v = -20; v <= 20; v++) {
			for (int u = 13; u <= 16; u++) {
				if (groundAt(u, v) == -99) {
					continue;
				}
				for (int h = groundAt(u, v); h > 0; h--) {
					put(u, h - 1, v, AIR);
				}
				ground[cx + su * u + HX][cz + sv * v + HZ] = ch;
				put(u, -1, v, u == 16 ? pale : u == 13 ? tuffBrick : (u + v) % 4 == 0 ? dress.trim : brick);
				put(u, -2, v, masonry(u, -2, v));
				if (u == 16) {
					for (int k = 3; k < 7 - Math.floorMod(v, 3); k++) {
						put(u, -k, v, masonry(u, -k, v));
					}
					if (Math.floorMod(v, 5) == 0 && v != 0) {
						put(u, 0, v, pale);
						put(u, 1, v, dress.lamp);
					} else if (Math.abs(v) > 6 && speck(u, 121, v) > 0.35) {
						put(u, 0, v, slab);
					}
				}
			}
		}
	}

	/** La grande ancre, pendue sous un portique entre la place et le navire. */
	private void anchorGate() {
		int u = 11;
		for (int t = -1; t <= 1; t += 2) {
			for (int h = 0; h <= 10; h++) {
				fill(u, h, t * 4, u + 1, h, t * 4, h % 5 == 4 ? dress.trim : masonry(u, h, t * 4));
			}
			fill(u - 1, 0, t * 4, u - 1, 1, t * 4, tuffBrick);
			put(u, 11, t * 4, dress.lamp);
			put(u + 1, 11, t * 4, slab);
		}
		for (int v = -5; v <= 5; v++) {
			put(u, 9, v, dress.trim);
			put(u + 1, 9, v, beam);
		}
		put(u, 8, 0, chain);
		put(u, 7, 0, iron);
		fill(u, 3, 0, u, 6, 0, steel);
		for (int t = -1; t <= 1; t += 2) {
			put(u, 6, t, steel);
			put(u, 6, t * 2, dress.trim);
			put(u, 2, t, steel);
			put(u, 3, t * 2, steel);
			put(u, 4, t * 2, steel);
			put(u, 5, t * 2, dress.trim);
		}
		put(u, 2, 0, steel);
	}

	/** Une maison de cuivre à demi effondrée ; deux portes. */
	private void house(int u0, int v0, int door) {
		int g = 1;
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				boolean in = Math.abs(a) <= 3 && Math.abs(b) <= 3;
				if (in) {
					for (int h = groundAt(u0 + a, v0 + b); h < g; h++) {
						put(u0 + a, h, v0 + b, masonry(a, h, b));
					}
					put(u0 + a, g - 1, v0 + b, (a + b) % 2 == 0 ? dress.plank : beam);
					fill(u0 + a, g, v0 + b, u0 + a, g + 7, v0 + b, AIR);
				}
				boolean wall = in && (Math.abs(a) == 3 || Math.abs(b) == 3);
				boolean corner = Math.abs(a) == 3 && Math.abs(b) == 3;
				double ruin = (a * -1 + b * -door) * 0.7 + 3 * noise(a, b, 2, 131);
				int up = ruin > 4.2 ? 2 : 4;
				if (wall) {
					for (int h = 0; h < up; h++) {
						boolean way = h < 3 && (a == 0 && b * door == 3 || b == 0 && a == 3);
						boolean window = h > 0 && h < 3 && !corner && (Math.abs(a) == 1 && Math.abs(b) == 3 || Math.abs(b) == 2 && a == -3);
						put(u0 + a, g + h, v0 + b, way ? AIR : window ? dress.glass : corner ? pillar : masonry(a, h, b));
					}
				}
				int slope = 4 - Math.abs(b);
				if (ruin < 3.6 && Math.abs(a) <= 4) {
					put(u0 + a, g + 3 + slope, v0 + b, b == 0 ? dress.roofWorn : step(dress.stair, V, b > 0 ? -1 : 1));
					if (Math.abs(a) == 3 && slope > 1) {
						fill(u0 + a, g + 4, v0 + b, u0 + a, g + 2 + slope, v0 + b, dress.plank);
					}
				}
			}
		}
		put(u0 - 2, g, v0 + 2 * door, dress.lamp);
		put(u0 - 2, g, v0 - 2 * door, books);
		put(u0 - 2, g + 1, v0 - 2 * door, books);
	}

	/** Un jardin suspendu : carrés de fleurs, treille, banc. */
	private void garden(int u0, int v0) {
		int t = v0 > 0 ? 1 : -1;
		arch(u0, v0 - 3 * t, 3, 6, true);
		for (int a = -4; a <= 4; a++) {
			for (int b = -2; b <= 3; b++) {
				int g = groundAt(u0 + a, v0 + b * t);
				if (g == -99 || Math.abs(a) < 2 || b == 0) {
					continue;
				}
				boolean border = Math.abs(a) == 2 || Math.abs(a) == 4 || b == -1 || b == 3 || b == 1;
				put(u0 + a, g, v0 + b * t, border ? slab : AIR);
				if (!border) {
					put(u0 + a, g - 1, v0 + b * t, moss);
					put(u0 + a, g, v0 + b * t, a % 2 == 0 ? dress.flower2 : dress.flower);
				}
			}
		}
		post(u0, v0 + 2 * t, 3);
	}

	/** Le navire volant du camp, amarré au quai : pont, château arrière, deux mâts, un cristal sous la quille. */
	private void ship() {
		int c = 21;
		for (int v = -18; v <= 16; v++) {
			double half = v < -3 ? 4.4 * (1 - Math.pow((-3 - v) / 16.0, 2.3)) : 4.4;
			int deck = 1 + (v < -10 ? 1 : 0) + (v < -14 ? 1 : 0);
			for (int a = -4; a <= 4; a++) {
				if (Math.abs(a) > half) {
					continue;
				}
				for (int k = 0; k <= 8; k++) {
					double w = half * (1 - Math.pow(k / 8.4, 2.2)) + 0.3;
					if (Math.abs(a) <= w && (v < 14 || k < 5)) {
						boolean out = Math.abs(a) > w - 1;
						put(c + a, deck - k, v, k == 0 ? a % 2 == 0 ? beam : dress.plank : k == 2 && out ? dress.trim : k == 4 && out && Math.floorMod(v, 5) == 0 ? dress.lamp : dress.plank);
					}
				}
				boolean gate = a < 0 && Math.abs(v) <= 1 || a > 0 && v >= -2 && v <= 3;
				if (Math.abs(a) > half - 1 && !gate && v < 8) {
					put(c + a, deck + 1, v, rail);
				}
			}
			put(c, deck - 9, v, v > -12 && v < 13 ? dress.wood : KEEP);
		}
		// la passerelle
		for (int v = -1; v <= 1; v++) {
			put(14, 0, v, slab);
			put(15, 0, v, dress.plank);
			put(16, 0, v, dress.plank);
			put(16, 1, v, slab);
		}
		// le château arrière
		for (int v = 8; v <= 16; v++) {
			for (int a = -4; a <= 4; a++) {
				boolean wall = Math.abs(a) == 4 || v == 8 || v == 16;
				for (int h = 2; h <= 4; h++) {
					boolean way = v == 8 && Math.abs(a) <= 1 && h < 5;
					boolean window = h == 3 && (Math.abs(a) == 4 && v % 3 == 0 || v == 16 && a % 2 == 0);
					put(c + a, h, v, way || !wall ? AIR : window ? dress.glass : h == 4 ? dress.trim : dress.plank);
				}
				put(c + a, 5, v, a % 2 == 0 ? beam : dress.plank);
				if (wall && !(v == 8 && a < -1) && !(v == 15 && Math.abs(a) == 4)) {
					put(c + a, 6, v, rail);
				}
			}
		}
		put(c - 3, 2, 15, books);
		put(c + 3, 2, 15, dress.lamp);
		put(c - 4, 6, 16, dress.lamp);
		put(c + 4, 6, 16, dress.lamp);
		for (int k = 0; k < 4; k++) {
			for (int a = -3; a <= -2; a++) {
				put(c + a, 2 + k, 4 + k, step(stair, V, 1));
				fill(c + a, 2, 5 + k, c + a, 1 + k, 5 + k, k < 3 ? dress.plank : KEEP);
			}
		}
		mast(c, 1, 2, 25, 6, 8, 15, 17, 23);
		mast(c, -9, 2, 20, 4, 8, 13, 15, 19);
		stroke(c, 3, -17, c, 6, -23, 0, dress.wood);
		// une voile latérale, comme une nageoire
		for (int k = 0; k <= 4; k++) {
			for (int v = -2 + k / 2; v <= 3 + k; v++) {
				put(c + 5 + k, 1 - k / 2, v, v == -2 + k / 2 ? dress.wood : v % 2 == 0 ? dress.cloth2 : sail);
			}
		}
		for (int k = -5; k < 5; k++) { // le cristal qui le porte, pris dans la quille
			double r = 2.3 - Math.max(0, k + 1) * 0.42;
			for (int a = -2; a <= 2; a++) {
				for (int b = -2; b <= 2; b++) {
					if (Math.hypot(a, b) <= r) {
						put(c + a, -9 - k, b, a == 0 && b == 0 ? dress.lamp : dress.glass);
					}
				}
			}
		}
	}

	/** Un mât, son nid de vigie et deux voiles gonflées vers le sud. */
	private void mast(int u, int v, int from, int top, int half, int b0, int t0, int b1, int t1) {
		for (int h = from; h <= top; h++) {
			put(u, h, v, h % 6 == 1 ? dress.trim : dress.wood);
		}
		int[][] sails = { { b0, t0, half }, { b1, t1, half - 2 } };
		for (int[] s : sails) {
			for (int a = -s[2] - 1; a <= s[2] + 1; a++) {
				put(u + a, s[1] + 1, v, dress.wood);
			}
			for (int h = s[0]; h <= s[1]; h++) {
				for (int a = -s[2]; a <= s[2]; a++) {
					double swell = 2.4 * Math.sin(Math.PI * (s[1] + 1 - h) / (s[1] - s[0] + 2.0)) * (1 - 0.5 * Math.pow(a / (s[2] + 1.0), 2));
					int z = v + sv * (int) Math.round(swell);
					boolean tear = noise(a, h, 3, 141 + b0) > 0.8;
					if (!tear) {
						soft(u + a, h, z, Math.hypot(a, h - (s[0] + s[1]) / 2.0) < 1.6 ? gold : Math.abs(a) % 4 == 2 ? dress.cloth : Math.abs(a) == s[2] ? dress.cloth2 : sail);
					}
				}
			}
		}
		for (int k = 1; k <= 3; k++) {
			put(u, top - 1 + k % 2, v + k, dress.cloth);
		}
	}

	// ------------------------------------------------------------------ les îles du nord et du sud

	/** Au nord : la tour d'où l'on regardait les étoiles, une arche et un mât d'amarrage. */
	private void northIsle() {
		plaza(0, 0, 4.4);
		vane(-1, 5);
		watchtower(12, 11);
		arch(-1, -14, 3, 7, true);
		mooring(-10, 12);
		stub(-16, -23, 0, 2);
		tree(-12, -6, 7, 3.4);
		tree(14, -5, 8, 3.8);
		tree(2, 14, 6, 3);
		post(-6, 5, 3);
		post(8, -4, 3);
		post(4, 11, 3);
		column(-5, groundAt(-5, 10), 10, 5, false);
		column(15, groundAt(15, 1), 1, 4, false);
		rubble(6, -10);
	}

	/** Au sud : le moulin, son enclos et une rangée de colonnes. */
	private void southIsle() {
		plaza(0, 0, 4.4);
		vane(-1, 5);
		windmill(12, 11);
		arch(-1, -14, 3, 6, false);
		stub(-16, -23, 0, 2);
		tree(-12, -6, 8, 3.6);
		tree(14, -5, 7, 3.6);
		tree(-10, 14, 7, 3.6);
		post(-6, 5, 3);
		post(8, -4, 3);
		post(-3, 12, 3);
		for (int k = 0; k < 3; k++) { // le jardin du meunier
			for (int a = -7; a <= -3; a++) {
				int g = groundAt(a, 9 + k * 2);
				if (g != -99) {
					put(a, g - 1, 9 + k * 2, moss);
					put(a, g, 9 + k * 2, a % 2 == 0 ? dress.flower : k == 1 ? daisy : dress.flower2);
				}
			}
		}
		column(16, groundAt(16, 2), 2, 5, false);
		rubble(6, -10);
	}

	private void rubble(int u0, int v0) {
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				int g = groundAt(u0 + a, v0 + b);
				int up = (int) (2.6 - Math.hypot(a, b) + speck(a, 151, b));
				for (int h = 0; h < up && g != -99; h++) {
					put(u0 + a, g + h, v0 + b, masonry(a, h, b));
				}
			}
		}
	}

	/** Pylône d'amarrage : une petite nacelle y est restée accrochée. */
	private void mooring(int u, int v) {
		int g = groundAt(u, v);
		fill(u - 1, g, v - 1, u + 1, g, v + 1, tuffBrick);
		for (int h = 1; h <= 13; h++) {
			put(u, g + h, v, h % 5 == 0 ? dress.trim : dress.wood);
		}
		put(u, g + 14, v, dress.lamp);
		stroke(u, g + 11, v, u + 5, g + 11, v, 0, dress.wood);
		put(u + 5, g + 10, v, chain);
		put(u + 5, g + 9, v, chain);
		for (int a = -1; a <= 1; a++) { // la nacelle et son ballon crevé
			for (int b = -2; b <= 2; b++) {
				put(u + 5 + a, g + 5, v + b, Math.abs(b) < 2 || a == 0 ? dress.plank : KEEP);
				if (Math.abs(b) == 2 && a == 0) {
					put(u + 5 + a, g + 6, v + b, rail);
				}
			}
		}
		for (int h = 6; h < 9; h++) {
			put(u + 5, g + h, v, chain);
		}
		banner(u - 1, g + 12, v - 1, 7, 3);
	}

	/** Escalier tournant d'un étage de 7 par tour, autour d'un pilier. */
	private void spiral(int u0, int g, int v0, double r, int turns, double door) {
		for (int a = -5; a <= 5; a++) {
			for (int b = -5; b <= 5; b++) {
				double d = Math.hypot(a, b);
				if (d > r) {
					continue;
				}
				if (d < 1.2) {
					for (int h = 0; h < turns * 7; h++) {
						put(u0 + a, g + h, v0 + b, h % 4 == 2 ? dress.lamp : pillar);
					}
					continue;
				}
				double turn = (Math.toDegrees(Math.atan2(b, a)) - door + 720) % 360 / 360;
				for (int k = 0; k < turns; k++) {
					tread(u0 + a, g + (turn + k) * 7, v0 + b, k + turn < 0.06 ? tuffBrick : brick, slab);
				}
				if (turn < 0.5) {
					put(u0 + a, g + turns * 7 - 1, v0 + b, (a + b) % 2 == 0 ? pale : dress.trim);
				}
			}
		}
	}

	private void base(int u0, int v0, double r, int g) {
		for (int a = -9; a <= 9; a++) {
			for (int b = -9; b <= 9; b++) {
				if (Math.hypot(a, b) <= r) {
					for (int h = g - 3; h < g; h++) {
						put(u0 + a, h, v0 + b, h == g - 1 ? tuffBrick : masonry(a, h, b));
					}
					fill(u0 + a, g, v0 + b, u0 + a, g + 20, v0 + b, AIR);
				}
			}
		}
	}

	private void watchtower(int u0, int v0) {
		int g = 1;
		base(u0, v0, 5.6, g);
		for (int a = -8; a <= 8; a++) {
			for (int b = -8; b <= 8; b++) {
				double d = Math.hypot(a, b);
				double turn = Math.toDegrees(Math.atan2(b, a));
				double door = apart(turn, 225);
				if (d > 4.35 && d <= 5.6) {
					int top = 15 + (int) (4.5 * noise(turn + 180, 0, 34, 161) * (door > 60 ? 1.2 : 0.3) + speck(a, 162, b));
					for (int h = 0; h < top; h++) {
						boolean way = door < 17 && (h < 3 || h >= 7 && h < 10);
						boolean window = !way && (h % 7 == 3 || h % 7 == 4) && h < 13 && (apart(turn, 0) < 9 || apart(turn, 90) < 9 || apart(turn, 135) < 8 || apart(turn, 315) < 8);
						put(u0 + a, g + h, v0 + b, way ? AIR : window ? dress.glass : h % 7 == 6 ? dress.trim : h < 2 ? tuffBrick : masonry(u0 + a, h, v0 + b));
					}
				} else if (d > 5.6 && d <= 7.6 && door < 105) { // le balcon
					put(u0 + a, g + 6, v0 + b, d > 6.7 ? pale : brick);
					if (d < 6.7) {
						put(u0 + a, g + 5, v0 + b, dress.trim);
					} else {
						put(u0 + a, g + 7, v0 + b, speck(a, 163, b) < 0.25 ? slab : pale);
					}
				}
			}
		}
		spiral(u0, g, v0, 4.35, 2, 225);
		// la grande lunette, encore pointée vers le ciel
		stroke(u0, g + 14, v0, u0, g + 15, v0, 0, dress.trim);
		stroke(u0 + 1, g + 16, v0 + 1, u0 - 2, g + 18, v0 - 2, 1, dress.trim);
		put(u0 - 3, g + 19, v0 - 3, dress.glass);
		put(u0 - 2, g + 19, v0 - 2, gold);
		// la moitié d'une coupole
		for (int k = 0; k < 5; k++) {
			double t = Math.toRadians(-10 + k * 27);
			for (double q = 0; q < 0.62; q += 0.08) {
				put(u0 + (int) Math.round(Math.cos(t) * 5 * Math.cos(q)), g + 18 + (int) Math.round(4 * Math.sin(q)), v0 + (int) Math.round(Math.sin(t) * 5 * Math.cos(q)), k % 2 == 0 ? dress.roofWorn : dress.glass2);
			}
		}
	}

	private void windmill(int u0, int v0) {
		int g = 1;
		base(u0, v0, 5.4, g);
		for (int h = 0; h <= 23; h++) {
			double r = h < 16 ? 5.4 - h * 0.1 : 5.1 * Math.pow(1 - (h - 16) / 8.0, 0.8);
			for (int a = -8; a <= 8; a++) {
				for (int b = -8; b <= 8; b++) {
					double d = Math.hypot(a, b);
					double turn = Math.toDegrees(Math.atan2(b, a));
					double door = apart(turn, 225);
					if (d <= r && (d > r - 1.2 || h > 21)) {
						boolean way = door < 18 && (h < 3 || h >= 7 && h < 10);
						boolean window = h < 14 && h % 7 > 2 && h % 7 < 5 && (apart(turn, 0) < 9 || apart(turn, 90) < 9);
						put(u0 + a, g + h, v0 + b, way ? AIR : window ? dress.glass : h >= 16 ? h % 3 == 0 ? dress.roofWorn : dress.trim : h == 15 || h == 6 ? dress.wood : h < 2 ? tuffBrick : h > 7 ? speck(a, h, b) < 0.8 ? pale : brick : masonry(a, h, b));
					} else if (h == 6 && d > r && d <= 7.4) {
						put(u0 + a, g + 6, v0 + b, d > 6.5 ? dress.wood : dress.plank);
						if (d > 6.5) {
							put(u0 + a, g + 7, v0 + b, rail);
						}
					}
				}
			}
		}
		spiral(u0, g, v0, 4, 1, 225);
		// l'arbre, le rouet et la lampe du haut
		fill(u0, g + 7, v0, u0, g + 15, v0, dress.wood);
		fill(u0 - 1, g + 12, v0 - 1, u0 + 1, g + 12, v0 + 1, dress.trim);
		put(u0 + 2, g + 7, v0 - 1, dress.lamp);
		// les ailes, tournées vers le milieu de la carte
		int hub = g + 14;
		for (int k = 3; k <= 9; k++) {
			put(u0 - k, hub, v0, k == 9 ? gold : dress.wood);
		}
		for (int k = 0; k < 4; k++) {
			double t = Math.toRadians(28 + k * 90);
			int length = k == 1 ? 5 : 9;
			for (double q = 1; q <= length; q += 0.5) {
				put(u0 - 8, hub + (int) Math.round(Math.cos(t) * q), v0 + (int) Math.round(Math.sin(t) * q), dress.wood);
				for (double w = 1; w <= 2.6 && q > 2; w += 0.5) {
					int h = hub + (int) Math.round(Math.cos(t) * q - Math.sin(t) * w);
					int v = v0 + (int) Math.round(Math.sin(t) * q + Math.cos(t) * w);
					if (noise(h, v, 2, 171 + k) < 0.78) {
						soft(u0 - 8, h, v, (int) (q / 2) % 2 == 0 ? sail : w > 2 ? dress.cloth2 : dress.cloth);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ au loin

	private void farIsles() {
		for (int i = 0; i < FAR.length; i++) {
			int[] f = FAR[i];
			for (int s = f[0] == 0 ? 1 : -1; s <= 1; s += 2) {
				frame(s * f[0], f[1], f[2], s, f[2] < 0 ? -1 : 1, -1);
				Land l = new Land(f[3], new double[][] {}, new double[][] { { 0, 0, 2 } }, new double[][] {}, 2.4, Math.min(20, f[1] + DEPTH - 1), 300 + i * 20);
				terrain(l);
				loose.add(new BlockPos(cx, FLOOR + ch - 1, cz));
				if (f[4] == 0) {
					tree(1, 0, 7, 3.8);
					column(-4, groundAt(-4, 2), 2, 6, false);
				} else if (f[4] == 1) {
					arch(0, 0, 4, 8, true);
					tree(4, -3, 5, 2.6);
				} else {
					column(0, 0, 0, 11, false);
					column(-5, groundAt(-5, 1), 1, 7, false);
					column(5, groundAt(5, 1), 1, 4, false);
					tree(3, -4, 6, 3);
				}
				crystal(0, 0, 1.6, 6, i % 2 == 0);
				crystal(3, 2, 1.2, 5, false);
				meadow(l);
			}
		}
	}

	/** La loge : la nacelle d'un grand ballon aux couleurs des deux camps. */
	private void lodgeShip() {
		for (int s = -1; s <= 1; s += 2) {
			frame(0, LODGE, LODGE_Z, s, 1, -1);
			for (int u = 0; u <= 16; u++) {
				for (int v = -11; v <= 11; v++) {
					double e = Math.pow(u / 16.5, 4) + Math.pow(v / 11.0, 4);
					if (e > 1) {
						continue;
					}
					boolean wall = Math.pow((u + 1) / 16.5, 4) + Math.pow((Math.abs(v) + 1) / 11.0, 4) > 1;
					double d = Math.hypot(u, v);
					put(u, -1, v, wall ? dress.wood : d < 1.2 ? pearl : d < 6 && (u == 0 || v == 0 || u == Math.abs(v)) ? dress.trim : d > 6 && d < 7.2 ? dress.trim : (u + 32) % 2 == 0 ? beam : dress.plank);
					for (int k = 2; k <= 6; k++) { // la coque
						if (e < Math.pow(1 - (k - 1) / 6.5, 1.3)) {
							put(u, -k, v, k == 3 ? dress.trim : dress.plank);
						}
					}
					for (int h = 0; h <= 7; h++) {
						byte b = AIR;
						if (wall) {
							boolean rib = u % 4 == 2 && Math.abs(v) > 7 || Math.abs(v) % 4 == 0 && Math.abs(v) <= 7;
							boolean back = v < -7;
							b = h == 0 || h == 6 ? dress.trim : h == 7 ? dress.wood : rib ? dress.wood : back ? h == 1 ? dress.plank : h < 5 && u % 4 == 0 && u > 0 ? books : dress.plank : clear;
						} else if (h == 7) {
							b = u % 4 == 0 || Math.abs(v) % 5 == 0 ? dress.wood : speck(u, 181, v) < 0.1 ? dress.lamp : dress.plank;
						}
						put(u, h, v, b);
					}
				}
			}
			// bancs, cartes, lanternes
			for (int u = 4; u <= 12; u += 4) {
				put(u, 6, 6, chain);
				put(u, 5, 6, hung);
				put(u, 6, -5, chain);
				put(u, 5, -5, hung);
			}
			for (int u = 9; u <= 13; u++) {
				put(u, 0, -7, step(dress.stair, V, -1));
				put(u, 0, 5, u % 4 == 1 ? KEEP : slab);
			}
			put(14, 0, 0, dress.lamp);
			fill(3, 0, -9, 4, 0, -9, dress.plank);
			put(0, 0, -9, pale);
			put(0, 1, -9, gold);
			for (int k = 0; k < 4; k++) {
				put(6, 5 - k, -9, k == 1 ? gold : dress.cloth);
				put(7, 5 - k, -9, dress.cloth2);
			}
			// le ballon
			for (int u = 0; u <= 21; u++) {
				for (int v = -13; v <= 13; v++) {
					for (int h = 10; h <= 26; h++) {
						double q = Math.sqrt(Math.pow(u / 21.0, 2) + Math.pow(v / 13.0, 2) + Math.pow((h - 18) / 8.0, 2));
						if (q > 1 || q < 0.84) {
							continue;
						}
						double around = Math.toDegrees(Math.atan2(h - 18, v)) + 360;
						put(u, h, v, u % 7 == 0 ? dress.trim : (int) (around / 22.5) % 2 == 0 ? sail : (int) (around / 45) % 2 == 0 ? dress.cloth : dress.cloth2);
					}
				}
			}
			for (int u = 4; u <= 12; u += 4) {
				for (int v = -8; v <= 8; v += 16) {
					fill(u, 8, v, u, 14, v, KEEP);
					for (int h = 8; h < 18 && see(u, h, v) == AIR; h++) {
						put(u, h, v, chain);
					}
				}
			}
			for (int h = 8; h < 14 && see(0, h, 0) == AIR; h++) {
				put(0, h, 0, dress.wood);
			}
			// une hélice de chaque côté
			fill(17, 2, 0, 19, 2, 0, dress.wood);
			put(20, 2, 0, gold);
			for (int k = 1; k <= 4; k++) {
				put(20, 2 + k, k / 2, k > 1 ? dress.cloth : dress.wood);
				put(20, 2 - k, -k / 2, k > 1 ? dress.cloth : dress.wood);
				put(20, 2 + k / 2, -k, k > 1 ? sail : dress.wood);
				put(20, 2 - k / 2, k, k > 1 ? sail : dress.wood);
			}
		}
	}

	// ------------------------------------------------------------------ le Léviathan

	private static double girth(int z) {
		return z < -36 ? 13.5 * Math.sqrt(Math.max(0, 1 - Math.pow((-36 - z) / 31.0, 2.4))) : z <= 26 ? 13.5 : 3.2 + 10.3 * smooth((62 - z) / 36.0);
	}

	/** Le plus haut bloc du dos, au milieu. */
	private static double ridge(int z) {
		int top = BACK_Y - FLOOR - 1;
		return z < -40 ? top - 6 * Math.pow((-40 - z) / 27.0, 2) : z <= BACK_LENGTH ? top : top - 3 * smooth((z - BACK_LENGTH) / 22.0);
	}

	private void leviathan() {
		for (int s = -1; s <= 1; s += 2) {
			frame(0, 0, 0, s, 1, BACK);
			for (int z = -67; z <= 62; z++) {
				double half = girth(z);
				double flat = Math.abs(z) <= BACK_LENGTH ? Math.min(BACK_WIDTH, half - 3) : Math.min(BACK_WIDTH, half * 0.55);
				double thick = z > 30 ? 12 - 7 * smooth((z - 30) / 26.0) : 12;
				for (int u = 0; u <= half; u++) {
					double drop = u <= flat ? 0 : Math.min((u - flat) * 0.95, 5 * Math.pow((u - flat) / (half - flat), 1.15));
					int top = (int) Math.round(ridge(z) - drop);
					double low = ridge(z) + 1 - thick * Math.sqrt(Math.max(0, 1 - Math.pow(u / (half + 0.6), 2.6)));
					for (int h = (int) Math.max(BACK_Y - FLOOR - 12, Math.round(low)); h <= top; h++) {
						put(u, h, z, hide(u, h, z, top, half));
					}
				}
				int at = z;
				boolean plate = Math.floorMod(z, 6) == 3 && z > -38 && z < 40 && CHAINS.stream().noneMatch(p -> Math.abs(p.getZ() - at) < 4);
				if (plate) { // des plaques d'os le long des flancs : elles retiennent parfois
					int u = (int) flat + 2;
					int h = top(s * u, z);
					put(u, h, z, bone);
					put(u, h + 1, z, bone);
					put(u, h, z + 1, bone);
				}
			}
			fins();
			head();
		}
		for (BlockPos p : SPINES) {
			box(p.getX() - 1, BACK_Y - FLOOR, p.getZ() - 1, p.getX() + 1, BACK_Y - FLOOR + 2, p.getZ() + 1, bone);
			for (int k = 0; k < 6; k++) { // la pointe, couchée vers la queue
				box(p.getX(), BACK_Y - FLOOR + 3 + k, p.getZ() - 1 + (k + 1) / 2 + k / 4, p.getX(), BACK_Y - FLOOR + 3 + k, p.getZ() + 1 + k / 2, k > 3 ? pale : bone);
			}
		}
		straps();
	}

	/** Écailles en tuiles sur le dos, sillons clairs sous le ventre, mousse des vieux voyages. */
	private byte hide(int u, int h, int z, int top, double half) {
		if (h < ridge(z) - 7) {
			return Math.floorMod(u, 3) == 0 ? pale : belly;
		}
		if (h < top - 1 && u < half - 2) {
			return scaleLow;
		}
		boolean side = h < top;
		int across = side ? (int) half + top - h : u;
		int row = Math.floorDiv(z, 4);
		int c = across + (row & 1) * 3;
		int in = Math.floorMod(c, 6);
		int along = Math.floorMod(z, 4);
		boolean edge = along == 0 ? in > 1 && in < 5 : along == 1 ? in == 1 || in == 5 : in == 0 && along > 1;
		if (!side && u > 5 && noise(u, z, 6, 191) > 0.68) {
			return moss;
		}
		if (across == BACK_WIDTH + 1 && along == 2 && z > -60 && z < 50) {
			return sea;
		}
		double n = noise(u, h, z, 5, 192) + (speck(u, h, z) - 0.5) * 0.3;
		return edge ? scaleBlue : n < 0.52 ? scaleLow : n < 0.88 ? scale : scaleHigh;
	}

	private void fins() {
		for (int w = 0; w <= 22; w++) { // les grandes nageoires de devant
			double c = -12 + w * 0.7;
			double r = 7.5 * (1 - Math.pow(w / 23.0, 1.6)) + 0.6;
			int h = (int) Math.round(34.3 - w * 0.23);
			for (int z = (int) Math.ceil(c - r); z <= c + r; z++) {
				boolean ray = Math.floorMod(z - (int) (w * 0.7), 4) == 0;
				put(12 + w, h, z, z < c - r + 1 ? bone : ray ? w % 3 == 0 ? sea : scaleBlue : w % 5 == 4 ? scaleHigh : scale);
				if (h - 1 >= BACK_Y - FLOOR - 12) {
					soft(12 + w, h - 1, z, belly);
				}
			}
		}
		for (int w = 0; w <= 10; w++) { // les petites, à l'arrière
			double c = 32 + w * 0.8;
			double r = 4 * (1 - w / 12.0) + 0.5;
			for (int z = (int) Math.ceil(c - r); z <= c + r; z++) {
				put((int) girth(z) - 1 + w, 34 - w / 4, z, Math.floorMod(z, 3) == 0 ? scaleBlue : scale);
			}
		}
		for (int w = 0; w <= 19; w++) { // la queue, couchée comme celle des baleines
			double c = 61 + 9 * Math.pow(w / 19.0, 1.4);
			double r = 5.5 * (1 - Math.pow(w / 20.0, 1.3)) + 0.7;
			int h = 36 + w / 6;
			for (int z = (int) Math.ceil(c - r); z <= c + r - (w < 2 ? 3 : 0); z++) {
				put(w, h, z, z < c - r + 1 ? bone : Math.floorMod(z - w, 4) == 0 ? scaleBlue : w % 6 == 5 ? sea : scale);
				soft(w, h - 1, z, scaleLow);
			}
		}
	}

	/** La peau de ce côté, à cette hauteur. */
	private int skin(int side, int h, int z) {
		int u = 15;
		while (u > 1 && get(side * u, h, z) == AIR) {
			u--;
		}
		return u;
	}

	/** Deux yeux ouverts, la gueule fermée, des cornes, et la tente de celui qui n'est plus descendu. */
	private void head() {
		for (int z = -64; z <= -40; z++) { // la bouche
			for (int h = 31; h <= 32; h++) {
				int u = skin(su, h, z);
				put(u, h, z, h == 31 ? black : Math.floorMod(z, 2) == 0 ? bone : scaleLow);
				put(u - 1, h, z, black);
			}
		}
		for (int z = -51; z <= -45; z++) {
			for (int h = 32; h <= 38; h++) {
				double d = Math.hypot(z + 48, h - 35);
				int u = skin(su, h, z);
				if (d < 3.2) {
					put(u, h, z, d < 1.1 ? black : d < 2.3 ? dress.lamp : bone);
				}
			}
		}
		for (double k = 0; k <= 1; k += 0.04) {
			double u = 8 + 4 * Math.sin(k * 2.2);
			stroke(u, 37 + 10 * k, -46 + 14 * k * k, u, 37 + 10 * k, -46 + 14 * k * k, 1.3 * (1 - k) + 0.3, k > 0.8 ? pale : bone);
		}
		int f = BACK_Y - FLOOR;
		for (int z = -40; z <= -36; z++) { // la tente
			for (int k = 0; k < 4; k++) {
				put(3 - k, f + k, z, (z & 1) == 0 ? dress.cloth : sail);
			}
		}
		put(0, f + 3, -35, beam);
		put(1, f, -40, dress.cloth2);
		put(5, f, -36, dress.plank);
		put(5, f + 1, -36, dress.lamp);
		for (int z = -31; z <= -25; z++) { // la couche de Corvin, à même les écailles
			for (int u = 0; u <= 3; u++) {
				double d = Math.hypot(u, z - HEAD.getZ());
				if (d <= 3.3) {
					put(u, f - 1, z, d < 0.5 ? pearl : d < 1.6 ? dress.cloth2 : d < 2.5 ? sail : gold);
				}
			}
		}
	}

	/** Les trois chaînes de sommeil : elles serrent tout le corps, maillons au ras du dos. */
	private void straps() {
		frame(0, 0, 0, 1, 1, BACK);
		for (BlockPos p : CHAINS) {
			for (int x = -15; x <= 15; x++) {
				for (int b = -1; b <= 1; b++) {
					int z = p.getZ() + b;
					int h = top(x, z) - 1;
					if (Math.abs(x) > girth(z)) {
						continue;
					}
					int link = Math.floorMod(x, 6);
					byte m = b == 0 ? link == 0 || link == 5 ? iron : link < 3 ? steel : black : link > 0 && link < 5 ? iron : steel;
					put(x, h, z, m);
					if (Math.abs(x) >= 12) {
						for (int k = h - 1; k > h - 8; k--) {
							if (get(x, k, z) != AIR) {
								put(x, k, z, Math.floorMod(k, 4) == b + 1 ? steel : iron);
							}
						}
					}
				}
			}
			keepSeal(p);
		}
	}

	/** Un sceau autour de chaque attache. */
	private void keepSeal(BlockPos p) {
		int h = BACK_Y - FLOOR - 1;
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				double d = Math.hypot(a, b);
				if (d < 2.5) {
					put(p.getX() + a, h, p.getZ() + b, d < 0.5 ? pearl : d < 1.5 ? steel : amethyst);
				}
			}
		}
	}
}
