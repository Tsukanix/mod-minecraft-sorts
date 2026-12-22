package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * Le Temple des sables : l'observatoire où le guetteur attendait la prochaine crue, à moitié avalé par le désert. Une cour ronde sous
 * une coupole crevée, une galerie à colonnes, deux camps derrière leurs pylônes, une oasis, un marché, un chantier de fouilles, et
 * dessous un réservoir, une salle des jarres et le tombeau du guetteur. Partout, des yeux de pierre fermés ; un seul est ouvert : la loge.
 *
 * <p>Le terrain est le même des deux côtés, en miroir : on ne dessine qu'une moitié ({@code u >= 0}), deux fois. Grès rouge, cuivre et
 * feu à l'ouest ; grès clair, prismarine et lanternes d'âme à l'est. Le « sable » est du grès lisse et ses dalles : rien ne coule quand
 * un sort creuse dessous.
 *
 * <p>Pendant le raid, les six piliers s'usent et s'effondrent ({@link ArenaFalls}, morceaux 0 à 5), puis remontent du sable.
 */
public final class SandTemplePlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon de la cour : plate, pleine et libre, piliers et miroirs à part. */
	public static final int STAGE = 22;
	public static final int STAGE_HEIGHT = 20;
	/** Les six piliers (pieds, au milieu) : carrés de 3 sur 3, on s'y cache du regard. */
	public static final List<BlockPos> PILLARS = List.of(new BlockPos(12, FLOOR, 0), new BlockPos(6, FLOOR, 10), new BlockPos(-6, FLOOR, 10), new BlockPos(-12, FLOOR, 0),
		new BlockPos(-6, FLOOR, -10), new BlockPos(6, FLOOR, -10));
	public static final int PILLAR_HEIGHT = 8;
	/** Les quatre miroirs du boss, au bord de la cour (pieds). */
	public static final List<BlockPos> MIRRORS = List.of(new BlockPos(17, FLOOR, 10), new BlockPos(-17, FLOOR, 10), new BlockPos(-17, FLOOR, -10), new BlockPos(17, FLOOR, -10));
	/** Les dalles à tenir sous les pièges, avant le boss (pieds). */
	public static final List<BlockPos> SLABS = List.of(new BlockPos(-56, FLOOR, 0), new BlockPos(-36, FLOOR, -36), new BlockPos(0, FLOOR, -48), new BlockPos(36, FLOOR, -36),
		new BlockPos(56, FLOOR, 0));
	/** Le trajet du rayon à remettre en ordre : la source, trois miroirs, puis le cœur de la cour (pieds). */
	public static final List<BlockPos> LIGHT = List.of(new BlockPos(-16, FLOOR, -16), new BlockPos(16, FLOOR, -16), new BlockPos(16, FLOOR, 16), new BlockPos(-16, FLOOR, 16),
		new BlockPos(0, FLOOR, 0));
	/** La galerie, les terrasses et le rempart ; puis le sol des souterrains (pieds, depuis le sol). */
	static final int UPPER = 8;
	static final int LOWER = -10;
	/** Ce qu'on trouve dessous, dans la moitié est (pieds) : réservoir, jarres, tombeau, puits. */
	static final List<BlockPos> CELLARS = List.of(new BlockPos(12, FLOOR + LOWER, 0), new BlockPos(48, FLOOR + LOWER, -20), new BlockPos(5, FLOOR + LOWER, 30), new BlockPos(28, FLOOR + LOWER, -42));

	private static final int DEPTH = 16;
	private static final int UP = 60;
	private static final int HX = 112;
	private static final int HZ = 104;
	private static final int LODGE = 30;
	private static final int LODGE_Z = -84;

	/** La pierre et les couleurs d'un camp. */
	private record Dress(byte main, byte cut, byte carved, byte rough, byte slab, byte[] stair, byte brick, byte metal, byte dark, byte paint, byte paint2, byte cloth, byte cloth2, byte plank,
		byte beam, byte glow, byte lantern, byte hung) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte smooth = add(Blocks.SMOOTH_SANDSTONE);
	private final byte cut = add(Blocks.CUT_SANDSTONE);
	private final byte carved = add(Blocks.CHISELED_SANDSTONE);
	private final byte rough = add(Blocks.SANDSTONE);
	private final byte slab = add(Blocks.SMOOTH_SANDSTONE_SLAB);
	private final byte[] stair = stairs(Blocks.SMOOTH_SANDSTONE_STAIRS);
	private final byte redSmooth = add(Blocks.SMOOTH_RED_SANDSTONE);
	private final byte redSlab = add(Blocks.SMOOTH_RED_SANDSTONE_SLAB);
	private final byte trickle = add(Blocks.SANDSTONE_WALL);
	private final byte clay = add(Blocks.DYED_TERRACOTTA.white());
	private final byte redClay = add(Blocks.DYED_TERRACOTTA.orange());
	private final byte jar = add(Blocks.TERRACOTTA);
	private final byte pale = add(Blocks.POLISHED_CALCITE);
	private final byte paleBrick = add(Blocks.POLISHED_CALCITE_BRICKS);
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte black = add(Blocks.CONCRETE.black());
	private final byte slate = add(Blocks.POLISHED_DEEPSLATE);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte water = add(Blocks.WATER);
	private final byte lily = add(Blocks.LILY_PAD);
	private final byte grassy = add(Blocks.MOSS_BLOCK);
	private final byte carpet = add(Blocks.MOSS_CARPET);
	private final byte dirt = add(Blocks.COARSE_DIRT);
	private final byte grass = add(Blocks.SHORT_GRASS);
	private final byte fern = add(Blocks.FERN);
	private final byte bush = add(Blocks.FLOWERING_AZALEA);
	private final byte dry = add(Blocks.SHORT_DRY_GRASS);
	private final byte dryTall = add(Blocks.TALL_DRY_GRASS);
	private final byte dead = add(Blocks.DEAD_BUSH);
	private final byte palm = add(Blocks.STRIPPED_JUNGLE_WOOD);
	private final byte palmDark = add(Blocks.JUNGLE_WOOD);
	private final byte frond = add(Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	private final byte wood = add(Blocks.SPRUCE_WOOD);
	private final byte plank = add(Blocks.SPRUCE_PLANKS);
	private final byte plankSlab = add(Blocks.SPRUCE_SLAB);
	private final byte[] plankStair = stairs(Blocks.SPRUCE_STAIRS);
	private final byte fence = fence(Blocks.SPRUCE_FENCE);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte clear = add(Blocks.GLASS);
	/** La vitre de la loge : rien ne gêne la vue. */
	private final byte pane = add(Blocks.BARRIER);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte melon = add(Blocks.MELON);
	private final byte hay = add(Blocks.HAY_BLOCK);
	private final byte pot = add(Blocks.FLOWER_POT);
	private final byte sail = add(Blocks.WOOL.white());
	private final byte ladderS = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));

	private final Dress west = new Dress(redSmooth, add(Blocks.CUT_RED_SANDSTONE), add(Blocks.CHISELED_RED_SANDSTONE), add(Blocks.RED_SANDSTONE), redSlab, stairs(Blocks.SMOOTH_RED_SANDSTONE_STAIRS),
		add(Blocks.CINNABAR_BRICKS), add(Blocks.CUT_COPPER.waxed().unaffected()), add(Blocks.DYED_TERRACOTTA.red()), redClay, add(Blocks.DYED_TERRACOTTA.yellow()), add(Blocks.WOOL.red()),
		add(Blocks.WOOL.orange()), add(Blocks.ACACIA_PLANKS), add(Blocks.STRIPPED_MANGROVE_WOOD), add(Blocks.SHROOMLIGHT), add(Blocks.LANTERN),
		add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)));
	private final Dress east = new Dress(smooth, cut, carved, rough, slab, stair, add(Blocks.PRISMARINE_BRICKS), add(Blocks.CUT_COPPER.waxed().oxidized()), add(Blocks.DARK_PRISMARINE),
		add(Blocks.CONCRETE.cyan()), add(Blocks.DYED_TERRACOTTA.lightBlue()), add(Blocks.WOOL.cyan()), add(Blocks.WOOL.lightBlue()), add(Blocks.WARPED_PLANKS), add(Blocks.STRIPPED_WARPED_HYPHAE),
		add(Blocks.SEA_LANTERN), add(Blocks.SOUL_LANTERN), add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)));

	private final List<BlockPos> spawns;
	/** Hauteur des pieds sur le sable, en demi-blocs. */
	private int[][] ground;
	private boolean[] full;
	private boolean[] hard;
	private int side = 1;
	private Dress dress = east;

	SandTemplePlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -32; z <= 32; z += 8) {
				out.add(feet(side * 75, 0, z));
			}
		}
		spawns = List.copyOf(out);
	}

	@Override
	public int pieces() {
		return PILLARS.size();
	}

	@Override
	public int piece(int x, int y, int z) {
		if (y < FLOOR || y >= FLOOR + PILLAR_HEIGHT || Math.abs(x) > 14 || Math.abs(z) > 12) {
			return -1;
		}
		for (int i = 0; i < PILLARS.size(); i++) {
			BlockPos p = PILLARS.get(i);
			if (Math.abs(x - p.getX()) <= 1 && Math.abs(z - p.getZ()) <= 1) {
				return i;
			}
		}
		return -1;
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
		return feet(team == 1 ? -77 : 77, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - 84, Math.abs(z) - 64);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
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
		terrain();
		facade();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			farRuins();
			ring();
			dome();
			ringStairs();
			block(-1);
			block(1);
			rampart();
			camp();
			northTerrace();
			aqueduct();
			dig();
			market();
			avenue();
		}
		oasis();
		colossus();
		stageFloor();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			cellars();
		}
		reservoir();
		tomb();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			trickles();
			canopies();
		}
		pillars();
		growth();
		lodgeRoom();
		clearPlaces();
		fillPits();
		ground = null;
	}

	private void turn(int s) {
		side = s;
		dress = s < 0 ? west : east;
	}

	private void put(int u, int h, int z, byte b) {
		set(side * u, h, z, b);
	}

	private byte see(int u, int h, int z) {
		return get(side * u, h, z);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, Paint paint) {
		box(side * u0, h0, z0, side * u1, h1, z1, paint);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, byte b) {
		box(side * u0, h0, z0, side * u1, h1, z1, b);
	}

	/** Escalier qui monte vers ce côté de la moitié est, retourné à l'ouest. */
	private byte step(byte[] of, int towards) {
		return of[side < 0 && towards >= WEST ? WEST + EAST - towards : towards];
	}

	private static double ease(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Un sol dont les pieds sont à {@code half} demi-blocs. */
	private void tread(int u, int half, int z, byte block, byte top) {
		int h = Math.floorDiv(half, 2);
		put(u, h - 1, z, block);
		if ((half & 1) == 1) {
			put(u, h, z, top);
		}
	}

	/** Mur du camp en cours : assises de grès, pierres usées, un bandeau de couleur toutes les sept assises. */
	private byte wall(int x, int h, int z) {
		double n = noise(x, h * 1.6, z, 5, 11) + (speck(x, h, z) - 0.5) * 0.3;
		if (Math.floorMod(h, 7) == 6) {
			return n > 0.72 ? dress.rough : Math.floorMod(x + z, 3) == 0 ? dress.carved : dress.brick;
		}
		if (Math.floorMod(h, 7) == 0) { // une assise claire
			return n > 0.75 ? dress.rough : side < 0 ? smooth : paleBrick;
		}
		return n < 0.36 ? dress.main : n < 0.64 ? dress.cut : n < 0.74 ? dress.rough : n < 0.86 ? smooth : dress.paint2 == east.paint2 ? paleBrick : clay;
	}

	/** Mur du temple : grès clair partout, avec les couleurs du camp dans les bandeaux. */
	private byte temple(int x, int h, int z) {
		double n = noise(x, h * 1.6, z, 6, 12) + (speck(x, h, z) - 0.5) * 0.3;
		return n < 0.4 ? smooth : n < 0.66 ? cut : n < 0.78 ? rough : n < 0.86 ? dress.main : paleBrick;
	}

	/**
	 * Une paupière de pierre fermée, vue de face : {@code s} de côté, {@code k} en hauteur, {@code w} demi-largeur.
	 * 0 : rien ; 1 : la fente ; 2 : la paupière ; 3 : les cils ; 4 : l'arcade.
	 */
	private static int lid(double s, double k, double w) {
		double t = s / w;
		if (Math.abs(t) > 1.12) {
			return 0;
		}
		double bend = Math.max(0, 1 - t * t) * w * 0.42;
		double line = Math.max(0.55, w * 0.06);
		if (Math.abs(k + bend) <= line && Math.abs(t) <= 1.02) {
			return 1;
		}
		if (k > -bend && k <= bend + 0.3 && Math.abs(t) < 0.98) {
			return 2;
		}
		if (k < -bend && k > -bend - w * 0.34 && Math.floorMod((int) Math.round(s), Math.max(2, (int) Math.round(w / 3.2))) == 0 && Math.abs(t) < 0.9) {
			return 3;
		}
		return k > bend + w * 0.16 && k <= bend + w * 0.16 + Math.max(1, w * 0.13) ? 4 : 0;
	}

	// ------------------------------------------------------------------ le désert

	/** Dunes, dans la moitié est : { u, z, rayon en u, rayon en z, hauteur }. */
	private static final double[][] DUNES = { { 30, 27, 11, 9, 3.5 }, { 27, -29, 7, 6, 2.5 }, { 32, 60, 15, 10, 6 }, { 60, 60, 16, 11, 7.5 }, { 83, 57, 15, 14, 9 }, { 63, -60, 14, 10, 7 },
		{ 83, -57, 15, 14, 9 }, { 34, -52, 8, 7, 3 }, { 59, 35, 5, 9, 3 }, { 59, -34, 5, 7, 2.5 }, { 49, 58, 9, 8, 4 }, { 30, 13, 6, 5, 1.5 } };
	/** Endroits plats : { u0, z0, u1, z1 }. */
	private static final double[][] FLATS = { { 0, -6, 84, 6 }, { 66, -48, 83, 44 }, { 0, -64, 23, -34 }, { 32, -40, 40, -32 }, { 41, -29, 57, -11 }, { 41, 11, 57, 29 }, { 0, 33, 19, 58 },
		{ 42, -58, 60, -39 }, { 26, 32, 45, 39 }, { 23, -45, 29, -39 }, { 36, 6, 47, 12 }, { 36, -12, 47, -6 }, { 36, 40, 50, 52 } };

	private static double edge(double x, double z) {
		double qx = Math.abs(x) - 54;
		double qz = Math.abs(z) - 34;
		return Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) + Math.min(Math.max(qx, qz), 0) - 30;
	}

	private static double sandAt(double ax, double z) {
		double calm = Math.min(1, (Math.hypot(ax, z) - 25) / 5);
		for (double[] f : FLATS) {
			double d = Math.hypot(Math.max(0, Math.max(f[0] - ax, ax - f[2])), Math.max(0, Math.max(f[1] - z, z - f[3])));
			calm = Math.min(calm, d / 5);
		}
		double high = 1.3 * noise(ax, z, 9, 21);
		for (double[] d : DUNES) {
			high = Math.max(high, d[4] * ease(1.15 - Math.hypot((ax - d[0]) / d[2], (z - d[1]) / d[3])) + 0.6 * noise(ax, z, 7, 22));
		}
		double e = edge(ax, z);
		double far = e < -4 ? 0 : (5 + 9 * noise(ax, z, 21, 23)) * ease((e + 4) / 16) * (1 - 0.8 * ease((e - 14) / 10)) + 3.4 * noise(ax, z, 9, 24) * ease((e + 4) / 6);
		return Math.max(far * (z < -60 && ax < 40 ? 0.4 : 1), high * ease(calm));
	}

	private void terrain() {
		ground = new int[HX * 2 + 1][HZ * 2 + 1];
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double e = edge(x, z) - 21 - 6 * (noise(Math.abs(x), z, 15, 25) - 0.5);
				boolean house = z < -60 && Math.abs(x) <= 40;
				if (e > 0 && !house) {
					continue;
				}
				int half = (int) Math.round(sandAt(Math.abs(x), z) * 2);
				ground[x + HX][z + HZ] = half;
				if (e < -17 || house) { // plus loin, personne n'y va : pas de socle à voir par-dessous
					base(x, z, bedrock);
				}
				boolean red = red(x, z);
				int g = Math.floorDiv(half, 2);
				int low = -DEPTH + (e > -6 && !house ? (int) (Math.pow(1 + e / 6, 2) * 9) : 0); // le bord s'amincit
				for (int h = Math.min(low, g - 3); h < g; h++) {
					double n = noise(x, h * 2.5, z, 7, 26);
					set(x, h, z, n < 0.3 ? cut : n < 0.36 ? clay : red && h > -7 ? n > 0.8 ? redClay : redSmooth : n > 0.8 ? smooth : rough);
				}
				byte top = soil(x, z, half, red);
				set(x, g - 1, z, top);
				if ((half & 1) == 1) {
					set(x, g, z, top == redSmooth || top == redClay ? redSlab : slab);
				}
			}
		}
	}

	private int sand(int x, int z) {
		return Math.abs(x) > HX || Math.abs(z) > HZ ? 0 : ground[x + HX][z + HZ];
	}

	/** Le désert rougit vers l'ouest. */
	private static boolean red(int x, int z) {
		return -x > 20 + 26 * (noise(x, z, 13, 27) - 0.5) + 10 * (speck(x, 27, z) - 0.5);
	}

	private byte soil(int x, int z, int half, boolean red) {
		int ax = Math.abs(x);
		double n = noise(x, z, 8, 28) + (speck(x, 28, z) - 0.5) * 0.25;
		boolean paved = half == 0 && edge(ax, z) < -2 && (Math.abs(z) < 6 && ax > 24 || ax > 65 && Math.abs(z) < 44 || ax < 24 && z < -32 || Math.hypot(ax, z) < 37);
		if (paved && n < 0.62) { // le dallage affleure sous le sable
			Dress d = x < 0 ? west : east;
			boolean line = Math.floorMod(ax, 6) == 0 || Math.floorMod(z, 6) == 0;
			return line ? n < 0.2 ? d.brick : d.carved : n < 0.34 ? d.cut : n < 0.5 ? paleBrick : d.main;
		}
		if (n > 0.86 && noise(x, z, 4, 29) > 0.4) {
			return red ? redClay : clay;
		}
		return red ? redSmooth : n < 0.2 ? rough : smooth;
	}

	/** Derrière la limite : murs engloutis, obélisques penchés, colonnes seules. */
	private void farRuins() {
		for (int z = -62; z <= 62; z++) { // l'enceinte, crevée par les dunes
			wallPiece(85, z, 3 + (int) (9 * noise(85, z, 9, 31)));
			wallPiece(86, z, 4 + (int) (9 * noise(85, z, 9, 31)));
		}
		for (int u = 40; u <= 86; u++) {
			for (int k = 0; k < 2; k++) {
				wallPiece(u, 62 + k, 2 + (int) (11 * noise(u, 62, 8, 32)));
				wallPiece(u, -62 - k, 2 + (int) (11 * noise(u, -62, 8, 33)));
			}
		}
		obelisk(94, -30, 21, true);
		obelisk(96, 22, 14, false);
		obelisk(60, 76, 18, true);
		obelisk(48, -76, 24, true);
		for (int[] c : new int[][] { { 93, 4, 13 }, { 95, -12, 8 }, { 72, 74, 11 }, { 84, 72, 7 }, { 70, -74, 12 }, { 82, -73, 8 }, { 34, 74, 9 } }) {
			int g = sand(side * c[0], c[1]) / 2;
			column(c[0], c[1], g - 2, c[2] - g + 3, 1.6, c[2] > 9);
		}
	}

	private void wallPiece(int u, int z, int high) {
		int g = sand(side * u, z) / 2;
		for (int h = -2; h < high; h++) {
			if (h >= g - 1) {
				put(u, h, z, wall(side * u, h, z));
			}
		}
	}

	private void obelisk(int u, int z, int high, boolean whole) {
		int g = sand(side * u, z) / 2;
		fill(u - 2, -2, z - 2, u + 2, 0, z + 2, dress.cut);
		fill(u - 2, 1, z - 2, u + 2, 1, z + 2, (x, h, y) -> Math.abs(x - side * u) == 2 && Math.abs(y - z) == 2 ? AIR : dress.slab);
		if (g > 1) {
			fill(u - 1, 0, z - 1, u + 1, g, z + 1, dress.cut);
		}
		for (int h = 1; h <= high; h++) {
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					boolean mid = a == 0 || b == 0;
					if (!whole && h > high - 3 && speck(u + a, h, z + b) < 0.45 || h > high - 2 && whole && !mid) {
						continue;
					}
					put(u + a, h, z + b, mid ? h % 5 == 2 ? dress.carved : h % 5 == 4 ? dress.brick : dress.cut : dress.main);
				}
			}
		}
		if (whole) {
			put(u, high + 1, z, gold);
			fill(u, high + 2, z, u, high + 2, z, dress.metal);
			for (int k = 0; k < 4; k++) {
				put(u + (k == 0 ? 1 : k == 1 ? -1 : 0), high + 1, z + (k == 2 ? 1 : k == 3 ? -1 : 0), dress.metal);
			}
		}
	}

	/** Une colonne ronde, avec base et chapiteau évasé ; brisée si {@code whole} est faux. */
	private void column(int u, int z, int h0, int high, double r, boolean whole) {
		int top = h0 + high - 1;
		int q = (int) Math.ceil(r + 1);
		for (int a = -q; a <= q; a++) {
			for (int b = -q; b <= q; b++) {
				double d = Math.hypot(a, b);
				for (int h = h0; h <= top; h++) {
					double wide = r + (h == h0 || whole && h == top ? 1 : whole && h == top - 1 ? 0.5 : 0);
					if (d > wide || !whole && h > top - 3 && speck(u + a, h, z + b) < 0.5) {
						continue;
					}
					int k = h - h0;
					put(u + a, h, z + b, h == h0 ? dress.cut : whole && h == top ? dress.carved : whole && h == top - 1 ? dress.metal : k % 6 == 5 ? dress.brick : k % 6 == 2 ? carved
						: noise(side * u + a, h, z + b, 4, 34) > 0.55 ? cut : smooth);
				}
			}
		}
	}

	// ------------------------------------------------------------------ la cour et sa galerie

	private static double turnOf(int u, int z) {
		return Math.toDegrees(Math.atan2(z, u));
	}

	/** Où l'on passe à travers le mur du haut de la galerie : ponts, escaliers, aqueduc. */
	private static boolean upperGate(double a) {
		double b = Math.abs(a);
		return b > 8 && b < 21 || b > 28 && b < 38 || a < -54 && a > -67;
	}

	private void ring() {
		for (int u = 0; u <= 37; u++) {
			for (int z = -37; z <= 37; z++) {
				double r = Math.hypot(u, z);
				if (r < 25.4 || r > 36) {
					continue;
				}
				double a = turnOf(u, z);
				double s = Math.toRadians(a - Math.round(a / 22.5) * 22.5) * r;
				int bay = (int) Math.round(a / 22.5);
				boolean gate = bay % 2 == 0 && Math.abs(s) <= 4.2;
				int x = side * u;
				if (r > 33.2 && r <= 35 && !gate) { // le mur du bas
					for (int h = -2; h < UPPER - 1; h++) {
						int e = r > 34 ? lid(s, h - 3.4, 4.4) : 0;
						put(u, h, z, e == 1 ? dress.dark : e == 2 ? pale : e == 4 ? dress.metal : e == 3 ? dress.brick : temple(x, h, z));
					}
				}
				if (r > 33.2 && r <= 35 && gate) { // l'arc des portes
					int arch = (int) (6.6 - Math.max(0, Math.abs(s) - 1.6) * 0.7);
					for (int h = arch; h < UPPER - 1; h++) {
						put(u, h, z, Math.abs(s) < 1 ? dress.carved : dress.brick);
					}
				}
				if (r <= 35) { // le plancher de la galerie
					boolean rim = r < 26.5 || r > 34;
					put(u, UPPER - 1, z, rim ? Math.floorMod((int) Math.floor(a / 3), 2) == 0 ? dress.carved : dress.brick : r > 28 && r < 32.6 && Math.floorMod(bay, 2) == 0 && Math.abs(s) < 1.6
						? dress.metal : noise(x, z, 5, 41) > 0.62 ? dress.main : r > 32.6 || r < 28.4 ? cut : smooth);
					if (r < 27.6) {
						put(u, UPPER - 2, z, Math.abs(s) < 3.4 ? r < 26.5 ? dress.cut : AIR : dress.cut);
					}
				}
				if (r > 28 && r < 33.4 && Math.abs(Math.abs(s) - Math.toRadians(11.25) * r) < 0.75) {
					put(u, UPPER - 2, z, dress.brick);
				}
				if (r < 26.3 && Math.floorMod((int) Math.floor(a * 2.2 / 4), 4) != 0) { // le garde-corps
					put(u, UPPER, z, Math.floorMod((int) Math.floor(a * 2.2 / 4), 4) == 2 ? dress.brick : cut);
				}
				if (r > 33.4 && r <= 35 && !upperGate(a)) { // le mur du haut, ébréché
					double ruin = noise(a * 0.6 + 60, 3, 7, 42);
					int high = a < -74 ? 1 : 1 + (int) (10 * ruin);
					for (int h = UPPER; h < UPPER + high; h++) {
						boolean window = Math.abs(s) < 1.7 && h > UPPER && h < UPPER + 4;
						if (!window) {
							put(u, h, z, h == UPPER + 5 ? dress.brick : temple(x, h, z));
						}
					}
				}
			}
		}
		for (int k = 0; k < 8; k++) { // deux étages de colonnes
			double a = Math.toRadians(11.25 + 22.5 * k - 90);
			column((int) Math.round(Math.cos(a) * 27.4), (int) Math.round(Math.sin(a) * 27.4), 0, UPPER - 1, 1.2, true);
			column((int) Math.round(Math.cos(a) * 27.6), (int) Math.round(Math.sin(a) * 27.6), UPPER, 12, 1.2, true);
		}
		for (int k = 0; k < 9; k++) { // une lanterne par travée
			double a = Math.toRadians(22.5 * k - 90);
			for (double r : new double[] { 30.6 }) {
				int u = (int) Math.round(Math.cos(a) * r);
				int z = (int) Math.round(Math.sin(a) * r);
				put(u, UPPER - 2, z, dress.hung);
			}
		}
	}

	/** L'entablement, la frise des yeux fermés, puis la coupole peinte et crevée. */
	private void dome() {
		for (int u = 0; u <= 31; u++) {
			for (int z = -31; z <= 31; z++) {
				double r = Math.hypot(u, z);
				if (r > 30) {
					continue;
				}
				double a = turnOf(u, z);
				double s = Math.toRadians(a - Math.round(a / 22.5) * 22.5) * r;
				int x = side * u;
				boolean open = z < 0 && a < -78; // la travée du nord est tombée
				if (r > 25.6 && !open) {
					for (int h = 20; h <= 24; h++) {
						if (h == 20 && r > 29 || h == 24 && r > 29.4) {
							continue;
						}
						int e = r < 26.7 ? lid(s, h - 21.8, 4.2) : 0;
						put(u, h, z, h == 20 ? dress.cut : e == 1 ? dress.dark : e == 2 ? gold : e == 4 ? dress.metal : e == 3 ? dress.brick : h == 24 ? dress.carved : r < 26.7 ? pale : temple(x, h, z));
					}
				}
				for (int h = 24; h <= 48; h++) {
					double d = Math.hypot(r / 29.0, (h - 24) / 22.0);
					if (d > 1 || d < 0.93 || r < 8.4) {
						continue;
					}
					double rib = Math.abs(Math.toRadians(a - (Math.floor(a / 22.5) * 22.5 + 11.25)) * r);
					double hole = noise(u + 40, h, z, 9, 43) + (a < -30 ? (-30 - a) / 75 : 0) + (h - 24) * 0.004;
					boolean isRib = rib < 1.1 && hole < 0.86;
					if (!isRib && (hole > 0.56 || r < 9.6)) {
						continue;
					}
					double star = speck(x, h, z);
					put(u, h, z, r < 10.4 ? gold : isRib ? h % 4 == 0 ? dress.metal : dress.cut : d < 0.965 ? star < 0.06 ? dress.glow : star < 0.11 ? gold : h < 30 ? dress.paint2 : dress.paint
						: temple(x, h, z));
				}
			}
		}
	}

	/** Deux grands escaliers encadrent la porte de la cour ; un palier mène à la galerie. */
	private void ringStairs() {
		for (int q = -1; q <= 1; q += 2) {
			for (int w = 6; w <= 11; w++) {
				int z = q * w;
				for (int u = 33; u <= 47; u++) {
					if (Math.hypot(u, z) < 34.4) {
						continue;
					}
					int up = Math.min(UPPER, 47 - u);
					boolean rail = w == 6 || w == 11;
					for (int h = -1; h < up; h++) {
						put(u, h, z, rail || h < up - 1 ? wall(side * u, h, z) : h == UPPER - 1 && up == UPPER && u < 39 ? dress.main : step(dress.stair, WEST));
					}
					if (rail) {
						put(u, up, z, u % 4 == 0 ? dress.brick : dress.cut);
						if (u == 47 || u == 39) {
							put(u, up, z, dress.cut);
							put(u, up + 1, z, dress.glow);
							put(u, up + 2, z, dress.slab);
						}
					}
				}
			}
		}
	}

	/** Le sol de la cour : un œil immense, chaud d'un côté, froid de l'autre. */
	private void stageFloor() {
		for (int x = -26; x <= 26; x++) {
			for (int z = -26; z <= 26; z++) {
				double r = Math.hypot(x, z);
				if (r > 25.6) {
					continue;
				}
				Dress d = x < 0 ? west : east;
				double a = Math.toDegrees(Math.atan2(z, x));
				double lidZ = 13.5 * (1 - (x / 21.5) * (x / 21.5));
				double worn = noise(x, z, 5, 51) + (speck(x, 51, z) - 0.5) * 0.3;
				byte b;
				if (r < 3.3) {
					b = r < 1.2 ? ochre : r < 2.4 ? black : gold;
				} else if (r < 9.6) { // l'iris
					double ray = Math.floorMod((int) Math.floor(a / 11.25), 2);
					b = r > 8.6 ? d.dark : r > 7.6 ? gold : ray == 0 ? d.paint : r < 5.6 ? d.metal : d.brick;
				} else if (Math.abs(z) < lidZ - 1.1) {
					b = worn > 0.7 ? smooth : worn > 0.5 ? pale : paleBrick;
				} else if (Math.abs(z) < lidZ + 0.6) {
					b = d.dark;
				} else if (r > 23.6) {
					b = Math.floorMod((int) Math.floor(a / 5.625), 2) == 0 ? d.carved : d.brick;
				} else if (r > 21.6) {
					b = d.cut;
				} else {
					double lash = Math.abs(Math.toRadians(Math.abs(a) - Math.round(Math.abs(a) / 15) * 15) * r);
					b = lash < 0.7 && Math.abs(z) < lidZ + 5 ? d.brick : worn > 0.62 ? smooth : worn > 0.4 ? d.main : cut;
				}
				set(x, -1, z, b);
				box(x, -4, z, x, -2, z, cut);
			}
		}
		for (BlockPos p : MIRRORS) {
			Dress d = p.getX() < 0 ? west : east;
			disc(p.getX(), p.getZ(), 1.6, -1, -1, (x, h, z) -> x == p.getX() && z == p.getZ() ? ochre : d.metal);
		}
		for (int i = 0; i < 4; i++) {
			BlockPos p = LIGHT.get(i);
			disc(p.getX(), p.getZ(), 1.6, -1, -1, (x, h, z) -> x == p.getX() && z == p.getZ() ? ochre : gold);
		}
		for (BlockPos p : SLABS) {
			Dress d = p.getX() < 0 ? west : east;
			disc(p.getX(), p.getZ(), 4.4, -1, -1, (x, h, z) -> {
				double r = Math.hypot(x - p.getX(), z - p.getZ());
				return r > 3.5 ? d.brick : r > 2.4 ? cut : r > 1.4 ? black : r > 0.5 ? gold : ochre;
			});
		}
	}

	private void pillars() {
		for (BlockPos p : PILLARS) {
			Dress d = p.getX() < 0 ? west : east;
			box(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, PILLAR_HEIGHT - 1, p.getZ() + 1, (x, h, z) -> {
				boolean mid = x == p.getX() || z == p.getZ();
				return h == 0 || h == PILLAR_HEIGHT - 1 ? d.carved : h == PILLAR_HEIGHT - 2 ? d.metal : h == 4 ? mid ? gold : d.brick : mid ? h == 3 || h == 5 ? d.brick : d.cut : d.main;
			});
		}
	}

	// ------------------------------------------------------------------ les terrasses

	/** Un tablier de pierre, du bord {@code u0} au bord {@code u1}, avec ses garde-corps et ses arches. */
	private void deck(int u0, int u1, int z0, int z1) {
		for (int u = u0; u <= u1; u++) {
			for (int z = z0; z <= z1; z++) {
				if (Math.hypot(u, z) < 34.2) {
					continue;
				}
				boolean rail = z == z0 || z == z1;
				put(u, UPPER - 1, z, rail ? dress.carved : noise(side * u, z, 4, 61) > 0.6 ? dress.brick : dress.main);
				if (u - u0 < 2 || u1 - u < 2 || (u - u0) % 5 == 0) {
					put(u, UPPER - 2, z, dress.cut);
				}
				if (rail) {
					put(u, UPPER, z, u % 3 == 0 ? dress.brick : dress.cut);
				}
			}
		}
	}

	/** Une maison en gradins : une salle basse, une terrasse, une chambre haute, un toit et son pavillon. {@code q} : au nord ou au sud. */
	private void block(int q) {
		int g = UPPER;
		for (int u = 42; u <= 56; u++) {
			for (int w = 12; w <= 28; w++) {
				int z = q * w;
				int x = side * u;
				boolean rim = u == 42 || u == 56 || w == 12 || w == 28;
				for (int h = -2; h < g; h++) {
					boolean slit = h > 1 && h < 5 && (u == 42 || u == 56 ? w % 5 == 2 : u % 4 == 1);
					put(u, h, z, h == -1 ? Math.floorMod(u + w, 4) == 0 ? dress.brick : paleBrick : h == g - 1 ? rim ? dress.carved : noise(x, z, 5, 62) > 0.6 ? cut : dress.main
						: h == -2 || rim && !slit ? wall(x, h, z) : AIR);
				}
				if (rim) {
					put(u, g, z, (u + w) % 4 == 0 ? dress.brick : dress.cut);
				}
				boolean up = u >= 45 && u <= 53 && w >= 15 && w <= 25;
				if (up) {
					boolean edge = u == 45 || u == 53 || w == 15 || w == 25;
					for (int h = g; h <= g + 6; h++) {
						boolean slit = h > g && h < g + 4 && (w == 17 || w == 23 || u == 48 || u == 50);
						put(u, h, z, h == g + 6 ? edge ? dress.carved : cut : edge && !slit ? wall(x, h, z) : AIR);
					}
					if (edge && !(w == 25 && u < 48)) {
						put(u, g + 7, z, (u + w) % 3 == 0 ? dress.metal : dress.cut);
					}
				}
			}
		}
		// portes : vers la cour, vers le pylône, et celles de la chambre haute
		fill(42, 0, q * 24, 42, 3, q * 26, AIR);
		fill(56, 0, q * 14, 56, 3, q * 16, AIR);
		fill(45, g, q * 19, 45, g + 2, q * 21, AIR);
		fill(53, g, q * 19, 53, g + 2, q * 21, AIR);
		// le bas : piliers, jarres et lampes
		for (int u : new int[] { 46, 52 }) {
			for (int w : new int[] { 16, 24 }) {
				fill(u, 0, q * w, u, g - 2, q * w, dress.brick);
				put(u, g - 3, q * w, dress.glow);
			}
		}
		jar(49, 0, q * 26, 1.3);
		jar(54, 0, q * 26, 1.3);
		jar(44, 0, q * 14, 1.3);
		put(49, g - 2, q * 20, dress.hung);
		put(49, g + 5, q * 17, dress.hung);
		put(49, g + 5, q * 23, dress.hung);
		fill(47, g, q * 17, 47, g, q * 18, books);
		fill(51, g, q * 22, 51, g + 1, q * 23, books);
		// l'escalier du toit
		for (int w = 26; w <= 27; w++) {
			for (int u = 45; u <= 54; u++) {
				int up = Math.min(g + 6, g + 54 - u);
				for (int h = g; h <= up; h++) {
					put(u, h, q * w, h < up || u < 48 ? wall(side * u, h, q * w) : step(dress.stair, WEST));
				}
			}
		}
		// les passages vers la galerie et le rempart
		deck(24, 42, Math.min(q * 17, q * 22), Math.max(q * 17, q * 22));
		deck(56, 61, Math.min(q * 17, q * 22), Math.max(q * 17, q * 22));
		fill(42, g, q * 18, 42, g, q * 21, AIR);
		fill(56, g, q * 18, 56, g, q * 21, AIR);
		// le pavillon de toile
		for (int a = 0; a < 4; a++) {
			fill(a % 2 == 0 ? 46 : 52, g + 7, q * (a < 2 ? 16 : 22), a % 2 == 0 ? 46 : 52, g + 10, q * (a < 2 ? 16 : 22), dress.beam);
		}
		for (int k = 0; k < 4; k++) {
			for (int u = 45 + k; u <= 53 - k; u++) {
				for (int w = 15 + k; w <= 23 - k; w++) {
					if (u == 45 + k || u == 53 - k || w == 15 + k || w == 23 - k) {
						put(u, g + 11 + k, q * w, (u + w) % 4 < 2 ? dress.cloth : dress.cloth2);
					}
				}
			}
		}
		put(49, g + 15, q * 19, gold);
		put(49, g + 13, q * 19, dress.hung);
	}

	/** Une grande jarre ventrue. */
	private void jar(int u, int h, int z, double r) {
		int high = (int) Math.round(r * 2);
		for (int k = 0; k <= high; k++) {
			double wide = r * (k == 0 ? 0.75 : k == high ? 0.62 : 1);
			for (int a = -2; a <= 2; a++) {
				for (int b = -2; b <= 2; b++) {
					if (Math.hypot(a, b) <= wide) {
						put(u + a, h + k, z + b, k == high - 1 ? dress.paint : k == high && a == 0 && b == 0 && r > 1.6 ? black : jar);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ le rempart et le camp

	private void rampart() {
		for (int z = -62; z <= 62; z++) {
			int w = Math.abs(z);
			for (int u = 60; u <= 66; u++) {
				int x = side * u;
				if (w > 46) { // la brèche
					if (u > 60 && u < 66) {
						wallPiece(u, z, (int) Math.round(UPPER * (1 - (w - 46) / 9.0) + 3 * noise(u, z, 3, 71)));
					}
					continue;
				}
				boolean tower = w >= 5 && w <= 14;
				boolean gate = w <= 4;
				boolean postern = w >= 37 && w <= 41;
				if (!tower && (u == 60 || u == 66)) {
					if (!gate && !postern) {
						fill(u, -2, z, u, w % 5 == 0 ? UPPER - 1 : 0, z, w % 5 == 0 ? dress.cut : dress.carved);
						if (w % 5 == 0) {
							put(u, UPPER - 2, z, dress.metal);
							put(u, 3, z, dress.brick);
						}
					}
					continue;
				}
				for (int h = -2; h < UPPER; h++) {
					int arch = gate ? 7 - (w > 2 ? w - 2 : 0) : postern ? 5 - (Math.abs(w - 39) == 2 ? 1 : 0) : 0;
					if (h < 0 || h >= arch) {
						int e = arch == 0 && (u == 61 || u == 65) && w > 15 ? lid(Math.floorMod(w, 5) - 2.5, h - 3.6, 2) : 0;
						put(u, h, z, h == UPPER - 1 ? u == 61 || u == 65 ? dress.carved : dress.main : h == arch && arch > 0 || e == 4 ? dress.brick : e == 1 ? dress.dark : e == 2 ? pale : wall(x, h, z));
					} else {
						put(u, h, z, AIR);
					}
				}
				if (tower) {
					int top = 21;
					for (int h = 0; h <= top + 1; h++) {
						int lean = h > 13 && h < top ? 1 : 0;
						if (u < 60 + lean || u > 66 - lean || lean == 1 && h > 13 && (w == 5 || w == 14) && h > 17) {
							continue;
						}
						boolean way = h >= UPPER && h < UPPER + 4 && u > 61 && u < 65;
						int e = u == 60 || u == 66 || lean == 1 && (u == 61 || u == 65) ? lid(w - 9.5, h - 16, 4) : 0;
						put(u, h, z, way ? AIR : e == 1 ? dress.dark : e == 2 ? gold : e == 3 ? dress.brick : e == 4 ? dress.metal : h >= top ? h == top ? dress.metal : dress.carved : wall(x, h, z));
					}
				} else {
					if (u == 61 && !(w >= 18 && w <= 21) || u == 65 && !(w >= 31 && w <= 33)) {
						put(u, UPPER, z, w % 3 == 0 ? dress.brick : dress.cut);
						if (u == 61 && w % 4 < 2) {
							put(u, UPPER + 1, z, dress.cut);
						}
					}
				}
			}
			if (w >= 23 && w <= 33) { // du camp au rempart
				for (int u = 66; u <= 68; u++) {
					int up = Math.min(UPPER - 1, w - 23);
					for (int h = -1; h <= up; h++) {
						put(u, h, z, h < up || w > 30 ? h == UPPER - 1 ? dress.main : wall(side * u, h, z) : step(dress.stair, z < 0 ? NORTH : SOUTH));
					}
				}
			}
			if (w <= 6) { // le paravent : personne ne voit d'un camp à l'autre
				for (int u = 70; u <= 71; u++) {
					for (int h = -1; h <= 9 - w / 3; h++) {
						int e = lid(z, h - 4.6, 5);
						put(u, h, z, e == 1 ? dress.dark : e == 2 ? pale : e == 3 ? dress.brick : e == 4 ? gold : h == 9 - w / 3 ? dress.carved : wall(side * u, h, z));
					}
				}
			}
		}
		for (int q = -1; q <= 1; q += 2) { // les mâts des pylônes
			fill(63, 23, q * 9, 63, 31, q * 9, dress.beam);
			for (int k = 0; k < 6; k++) {
				for (int h = 25 + (k + 1) / 3; h <= 30 - (k + 1) / 3; h++) {
					put(63, h, q * (10 + k), k == 5 || h == 28 ? dress.cloth2 : dress.cloth);
				}
			}
			put(63, 32, q * 9, gold);
			lamp(67, q * 5);
			lamp(67, q * 15);
			lamp(59, q * 6);
			lamp(67, q * 36);
			lamp(67, q * 42);
			put(63, UPPER + 3, q * 9, AIR);
			fill(62, UPPER + 3, q * 9, 62, UPPER + 3, q * 9, dress.glow);
			put(63, 6, q * 3, dress.hung);
		}
	}

	/** Un pied de lampe, haut d'une tête. */
	private void lamp(int u, int z) {
		int g = Math.ceilDiv(sand(side * u, z), 2);
		put(u, g - 1, z, dress.cut);
		put(u, g, z, dress.carved);
		put(u, g + 1, z, dress.glow);
		put(u, g + 2, z, dress.slab);
	}

	private void camp() {
		for (int u = 73; u <= 81; u++) { // le cercle de la base
			for (int z = -4; z <= 4; z++) {
				double r = Math.hypot(u - 77, z);
				if (r <= 4.4) {
					put(u, -1, z, r < 1.2 ? gold : r < 2.2 ? dress.dark : r < 3.4 ? pale : dress.brick);
				}
			}
		}
		for (int z : new int[] { -28, -12, 12, 28 }) {
			tent(80, z);
		}
		for (int z : new int[] { -36, -20, 20, 36 }) {
			int u = 79;
			fill(u, 0, z, u, 8, z, dress.beam);
			fill(u - 1, 8, z, u - 1, 8, z, dress.beam);
			for (int h = 3; h <= 7; h++) {
				put(u - 1, h, z, h == 3 || h == 5 ? dress.cloth2 : dress.cloth);
			}
			put(u, 9, z, gold);
			lamp(71, z);
		}
		for (int[] c : new int[][] { { 83, 16, 9 }, { 83, 24, 6 }, { 83, 33, 10 }, { 83, -16, 9 }, { 83, -24, 10 }, { 83, -33, 5 } }) { // la colonnade du fond
			column(c[0], c[1], sand(side * c[0], c[1]) / 2 - 1, c[2], 1, c[2] > 8);
		}
		jar(78, 0, 41, 1.9);
		jar(74, 0, 43, 1.4);
		fill(70, 0, 42, 71, 1, 43, hay);
		put(72, 0, 42, hay);
		obelisk(82, 8, 15, true);
		obelisk(82, -8, 15, true);
	}

	/** Une tente ouverte vers la cour : deux pans de toile rayée. */
	private void tent(int u0, int z0) {
		for (int a = -2; a <= 2; a++) {
			for (int b = -3; b <= 3; b++) {
				int h = 4 - Math.abs(b);
				put(u0 + a, h + (b == 0 ? 0 : 0), z0 + b, a % 2 == 0 ? dress.cloth : dress.cloth2);
				if (Math.abs(b) == 3) {
					put(u0 + a, 0, z0 + b, a % 2 == 0 ? dress.cloth : dress.cloth2);
				}
				put(u0 + a, -1, z0 + b, Math.abs(b) == 3 ? dress.cut : Math.floorMod(a + b, 2) == 0 ? dress.paint : dress.paint2);
				for (int k = 0; k < h; k++) {
					put(u0 + a, k, z0 + b, a == 2 ? dress.cloth : AIR);
				}
			}
		}
		put(u0, 3, z0, dress.hung);
	}

	// ------------------------------------------------------------------ le parvis du nord, l'aqueduc, les fouilles

	private void northTerrace() {
		for (int u = 0; u <= 36; u++) {
			for (int z = -65; z <= -55; z++) {
				int x = side * u;
				boolean porch = u <= 14 && z >= -62;
				for (int h = -2; h < UPPER; h++) {
					put(u, h, z, h == UPPER - 1 ? z == -55 ? dress.carved : Math.floorMod(u, 6) == 0 ? dress.brick : noise(x, z, 5, 81) > 0.6 ? dress.main : cut
						: h == -1 && porch ? Math.floorMod(u + z, 4) == 0 ? dress.brick : paleBrick : porch && h >= 0 ? AIR : temple(x, h, z));
				}
				if ((z == -55 || u == 36 && z > -59 == false) && !(u >= 16 && u <= 20)) {
					put(u, UPPER, z, u % 3 == 0 ? dress.brick : cut);
				}
			}
		}
		for (int u = 16; u <= 34; u++) { // une paupière sur le mur du parvis
			for (int h = 0; h < UPPER - 1; h++) {
				int e = lid(u - 28, h - 3.6, 5);
				put(u, h, -55, e == 1 ? dress.dark : e == 2 ? pale : e == 3 ? dress.brick : e == 4 ? dress.metal : KEEP);
			}
		}
		for (int u : new int[] { 4, 10, 14 }) {
			column(u, -56, 0, UPPER - 1, 0.9, true);
		}
		seated(8, 0, -61, 1, 0.75);
		put(3, UPPER - 2, -59, dress.hung);
		put(12, UPPER - 2, -59, dress.hung);
		put(7, UPPER - 2, -57, dress.hung);
		for (int z = -54; z <= -51; z++) { // l'escalier
			for (int u = 8; u <= 20; u++) {
				int up = Math.min(UPPER - 1, u - 8);
				for (int h = -1; h <= up; h++) {
					put(u, h, z, h < up || u > 15 ? h == UPPER - 1 ? dress.main : wall(side * u, h, z) : step(dress.stair, EAST));
				}
			}
		}
		for (int u : new int[] { 6, 21 }) {
			lamp(u, -51);
		}
		for (int u : new int[] { 9, 23, 33 }) { // vasques de la terrasse
			put(u, UPPER, -62, dress.carved);
			put(u, UPPER + 1, -62, dress.glow);
			put(u, UPPER + 2, -62, dress.slab);
		}
		head(24, 1, -36, 2.4, 1);
		obelisk(12, -40, 20, true);
		obelisk(29, -49, 9, false);
		for (int k = 0; k < 9; k++) { // sa pointe, couchée dans le sable
			int g = sand(side * (32 + k), -48) / 2;
			fill(32 + k, g - 1, -48, 32 + k, g, -47, k == 8 ? gold : k % 4 == 1 ? dress.brick : dress.cut);
		}
	}

	private void aqueduct() {
		for (int z = -50; z <= -29; z++) {
			for (int u = 15; u <= 19; u++) {
				if (Math.hypot(u, z) < 34.2) {
					continue;
				}
				boolean rail = u == 15 || u == 19;
				put(u, UPPER - 1, z, rail ? dress.carved : noise(side * u, z, 4, 82) > 0.55 ? paleBrick : dress.main);
				if (rail) {
					put(u, UPPER, z, Math.floorMod(z, 3) == 0 ? dress.brick : dress.cut);
				}
				int d = Math.min(Math.abs(z + 48), Math.abs(z + 39)); // deux piles, trois arches
				int low = d <= 1 ? -2 : d == 2 ? 4 : d == 3 ? 5 : 6;
				for (int h = low; h < UPPER - 1; h++) {
					put(u, h, z, d == 2 || h == low && d > 1 ? dress.brick : wall(side * u, h, z));
				}
			}
		}
	}

	/** Le chantier de fouilles : une fosse en gradins, le visage qu'on y dégage, et la passerelle de bois au-dessus. */
	private void dig() {
		for (int u = 43; u <= 58; u++) {
			for (int z = -56; z <= -41; z++) {
				int d = Math.min(4, Math.min(Math.min(u - 42, 59 - u), Math.min(z + 57, -40 - z)));
				for (int h = -d; h < 5; h++) {
					put(u, h, z, AIR);
				}
				double n = noise(side * u, z, 4, 83);
				put(u, -d - 1, z, n > 0.66 ? dirt : n > 0.5 ? clay : n > 0.3 ? rough : dress.main);
				if (d == 4) {
					int e = lid(u - 50.5, -(z + 49.5), 4.4);
					put(u, -5, z, e == 1 ? dress.dark : e == 2 ? pale : e == 4 ? gold : e == 3 ? dress.brick : speck(u, 83, z) < 0.3 ? dirt : cut);
				}
			}
		}
		// la passerelle : de la terrasse au toit de la maison du nord
		for (int u = 37; u <= 48; u++) {
			for (int z = -59; z <= -28; z++) {
				boolean first = z <= -57;
				if (!first && u < 46) {
					continue;
				}
				put(u, UPPER - 1, z, z == -28 ? KEEP : Math.floorMod(first ? u : z, 4) == 0 ? wood : plank);
				if (z != -28 && (first && u < 46 && (z == -59 || z == -57) || first && z == -59 || u == 48 && !(z >= -41 && z <= -39) || u == 46 && z > -57)) {
					put(u, UPPER, z, fence);
				}
				boolean post = first ? u % 5 == 2 && z != -58 : Math.floorMod(z, 6) == 0 && u != 47;
				for (int h = UPPER - 2; post && h > -8 && see(u, h, z) == AIR; h--) {
					put(u, h, z, wood);
				}
			}
		}
		fill(46, UPPER, -28, 48, UPPER, -28, AIR);
		put(47, UPPER, -29, AIR);
		fill(37, UPPER, -58, 37, UPPER, -58, AIR);
		fill(36, UPPER, -59, 36, UPPER, -57, AIR);
		for (int u = 49; u <= 51; u++) { // l'escalier de planches
			for (int z = -41; z <= -31; z++) {
				int up = Math.min(UPPER - 1, -31 - z);
				put(u, up, z, up == UPPER - 1 && z < -38 ? plank : step(plankStair, NORTH));
				if (up > 0) {
					put(u, up - 1, z, plank);
				}
				if (z % 4 == 0 && u != 50) {
					for (int h = up - 2; h > -6 && see(u, h, z) == AIR; h--) {
						put(u, h, z, wood);
					}
				}
			}
		}
		// la grue et la tête qu'elle soulève
		fill(58, -2, -57, 58, 13, -57, wood);
		line(side * 58, 13, -57, side * 52, 14, -52, 0, wood);
		line(side * 58, 8, -57, side * 55, 13, -55, 0, wood);
		fill(52, 5, -52, 52, 13, -52, chain);
		head(52, 3, -52, 2.3, 1);
		lamp(42, -39);
		lamp(60, -44);
		put(45, UPPER, -59, wood);
		put(45, UPPER + 1, -59, dress.lantern);
		put(46, UPPER, -40, wood);
		put(46, UPPER + 1, -40, dress.lantern);
		// la tente des fouilleurs, ses caisses
		fill(41, 0, -50, 41, 1, -48, plank);
		put(41, 2, -49, dress.lantern);
		put(41, 0, -47, hay);
	}

	// ------------------------------------------------------------------ le marché, l'avenue

	private void market() {
		head(28, 1, 47, 2.2, 1);
		stall(35, 45, 1);
		stall(44, 45, 2);
		stall(35, 53, 3);
		stall(44, 53, 4);
		obelisk(27, 41, 8, false);
		lamp(39, 41);
		lamp(39, 49);
		lamp(49, 41);
		lamp(52, 32);
		jar(50, 0, 37, 1.6);
		jar(47, 0, 40, 1.2);
	}

	/** Un étal : quatre poteaux, une toile rayée qui penche, un comptoir et sa marchandise. */
	private void stall(int u0, int z0, int goods) {
		for (int a = -3; a <= 3; a++) {
			for (int b = -2; b <= 2; b++) {
				int u = u0 + a;
				int z = z0 + b;
				int g = Math.ceilDiv(sand(side * u, z), 2);
				if (Math.abs(a) == 3 && Math.abs(b) == 2) {
					fill(u, g, z, u, 4 - (b > 0 ? 1 : 0), z, dress.beam);
				}
				put(u, b > 0 ? 4 : 5, z, Math.floorMod(a, 2) == 0 ? dress.cloth : goods % 2 == 0 ? sail : dress.cloth2);
				if (b == 2 || b == -2) {
					put(u, b > 0 ? 3 : 4, z, Math.floorMod(a, 2) == 0 && Math.abs(a) != 3 ? dress.cloth : Math.abs(a) == 3 ? KEEP : AIR);
				}
				if (b == -1 && Math.abs(a) < 3 && a != 0) {
					put(u, g, z, dress.plank);
					put(u, g + 1, z, goods == 1 ? melon : goods == 2 ? pot : goods == 3 ? a % 2 == 0 ? dress.cloth : dress.cloth2 : a % 2 == 0 ? hay : pot);
				}
			}
		}
		put(u0, 4, z0, dress.hung);
	}

	private void avenue() {
		for (int q = -1; q <= 1; q += 2) {
			seated(52, 0, q * 8, -q, 1);
			lamp(48, q * 5);
		}
	}

	/** Un veilleur assis, sans tête, tourné vers {@code dir} (nord ou sud) ; {@code s} : sa taille. */
	private void seated(int u0, int h0, int z0, int dir, double s) {
		int q = (int) Math.ceil(s * 4);
		for (int a = -q; a <= q; a++) {
			for (int b = -q; b <= q; b++) {
				for (int k = 0; k <= s * 9.6; k++) {
					double r = Math.abs(a) / s;
					double f = b / s;
					double h = (k + 0.5) / s;
					byte c = AIR;
					if (r <= 2.6 && f >= -3 && f <= 0.4 && h <= 3.3 || r <= 2.6 && f >= -3.7 && f < -2.4 && h <= 7) { // le trône
						c = h > 2.6 && h <= 3.3 || h > 6.3 ? dress.brick : dress.cut;
					}
					if (r > 0.35 && r < 2.1 && f > 0.4 && f <= 2.3 && h <= 4.4 || r < 2.1 && f > -2 && f <= 2.3 && h > 3.1 && h <= 4.5) { // les jambes
						c = r < 1 && f > 0 && h > 3 ? dress.dark : h < 0.8 && f > 1.2 ? pale : smooth;
					}
					if (r > 0.35 && r < 2.1 && f > 2.3 && f <= 3.5 && h <= 1) {
						c = pale;
					}
					if (r <= 1.5 + 0.16 * (h - 4) && f >= -2.4 && f <= -0.4 && h > 4.2 && h <= 8) { // le buste
						c = h > 7.1 ? gold : h > 6.4 ? dress.brick : smooth;
					}
					if (r <= 3.1 && f >= -2.2 && f <= -0.6 && h > 7.2 && h <= 8.5) {
						c = r < 1.6 ? gold : smooth;
					}
					if (r > 2 && r <= 3.1 && f >= -2 && f <= -0.7 && h > 4.6 && h <= 8 || r > 1.3 && r <= 2.9 && f > -1.6 && f <= 1.9 && h > 4.4 && h <= 5.4) { // les bras
						c = h > 5.8 && h < 6.5 ? gold : r > 1.3 && f > 1.1 ? pale : smooth;
					}
					if (Math.hypot(r, f + 1.4) < 0.95 && h > 8 && h < 9.1 + 0.4 * speck(a, k, b)) {
						c = rough;
					}
					if (c != AIR) {
						put(u0 + a, h0 + k, z0 + dir * b, c == smooth && speck(u0 + a, k, z0 + b) < 0.12 ? cut : c);
					}
				}
			}
		}
	}

	/** Une tête de pierre aux yeux fermés, tournée vers {@code dir}. */
	private void head(int u0, int h0, int z0, double r, int dir) {
		int q = (int) Math.ceil(r + 1);
		for (int a = -q; a <= q; a++) {
			for (int b = -q; b <= q; b++) {
				for (int k = -q; k <= q; k++) {
					double wide = k > 0 ? r * 1.08 : r * (1 - 0.05 * k * k / r);
					if (Math.hypot(Math.hypot(a, b), k * 0.92) > wide + 0.15) {
						continue;
					}
					boolean face = b * dir > r * 0.35 && Math.abs(a) < r * 0.86 && k < r * 0.62;
					boolean eye = face && Math.abs(k) < 0.6 && Math.abs(a) > r * 0.2 && Math.abs(a) < r * 0.75;
					byte c = eye ? dress.dark : face ? k == Math.round(-r * 0.55) && Math.abs(a) < r * 0.4 ? dress.brick : pale : Math.floorMod(k, 2) == 0 ? gold : dress.paint;
					put(u0 + a, h0 + k, z0 + b, c);
				}
			}
		}
	}

	/** Un palmier : un tronc qui penche, huit palmes qui retombent. */
	private void palm(int u0, int z0, int high, double lean, double turn) {
		int g = Math.ceilDiv(sand(side * u0, z0), 2);
		double c = Math.cos(turn);
		double s = Math.sin(turn);
		int tu = u0;
		int tz = z0;
		for (int k = -1; k <= high; k++) {
			double b = lean * Math.pow(Math.max(0, k) / (double) high, 1.8);
			tu = (int) Math.round(u0 + c * b);
			tz = (int) Math.round(z0 + s * b);
			put(tu, g + k, tz, k % 3 == 0 ? palmDark : palm);
			put(tu, g + k + 1, tz, palm);
		}
		int top = g + high + 1;
		put(tu, top + 1, tz, frond);
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4 + turn;
			double far = i % 2 == 0 ? 5 : 4;
			for (double t = 0.6; t <= far; t += 0.5) {
				int h = (int) Math.round(top + 1.1 - 0.17 * t * t + (t < 2 ? 0.3 : 0));
				add(side * (int) Math.round(tu + Math.cos(a) * t), h, (int) Math.round(tz + Math.sin(a) * t), frond);
			}
		}
		put(tu + 1, top, tz, jar);
		put(tu, top, tz + 1, jar);
	}

	private void oasis() {
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int u = 0; u <= 21; u++) {
				for (int z = 32; z <= 57; z++) {
					double d = Math.hypot(u / 14.0, (z - 45) / 7.6) + 0.12 * (noise(u, z, 4, 91) - 0.5);
					if (d < 1) {
						put(u, -1, z, water);
						put(u, -2, z, noise(u, z, 3, 92) > 0.6 ? dress.brick : speck(u, 92, z) < 0.05 ? dress.glow : clay);
						put(u, -3, z, cut);
					} else if (d < 1.42 - 0.2 * noise(u, z, 3, 93)) {
						put(u, -1, z, d < 1.1 && speck(u, 93, z) < 0.3 ? dress.carved : speck(u, 94, z) < 0.12 ? dirt : grassy);
					}
				}
			}
			palm(17, 38, 9, 3, 2.6);
			palm(19, 47, 11, 3.4, 3.6);
			palm(15, 53, 8, 2.6, -2.4);
			palm(22, 40, 7, 2, 0.4);
			palm(23, 52, 9, 2.4, 0.9);
			palm(8, 35, 7, 2, 1.2);
			for (int[] p : new int[][] { { 6, 40 }, { 9, 47 }, { 4, 50 }, { 11, 43 } }) {
				put(p[0], 0, p[1], lily);
			}
			lamp(12, 34);
		}
	}

	/** Le grand guetteur du sud : assis face à la cour, sa tête roulée dans l'oasis. */
	private void colossus() {
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			seated(0, 0, 67, -1, 2.9);
			for (int u = 0; u <= 13; u++) {
				for (int z = 56; z <= 79; z++) {
					put(u, -1, z, dress.cut);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			head(0, 1, 46, 4.4, -1);
		}
	}

	// ------------------------------------------------------------------ dessous

	private byte vault(int x, int h, int z) {
		double n = noise(x, h * 1.4, z, 4, 95) + (speck(x, h, z) - 0.5) * 0.3;
		return h == LOWER + 3 ? dress.brick : n < 0.4 ? dress.cut : n < 0.7 ? paleBrick : n < 0.82 ? dress.main : rough;
	}

	/** Une salle creusée : murs habillés, sol dallé. */
	private void room(int u0, int z0, int u1, int z1, int high) {
		fill(u0 - 1, LOWER - 1, z0 - 1, u1 + 1, LOWER + high, z1 + 1, (x, h, z) -> !full[get(x, h, z)] ? KEEP
			: h == LOWER - 1 ? Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0 ? dress.brick : dress.main : vault(x, h, z));
		fill(u0, LOWER, z0, u1, LOWER + high - 1, z1, AIR);
	}

	/** Un couloir en pente ou à plat : { u, h, z }, dans l'ordre. De fausses fentes à fléchettes et des dalles sombres : rien n'y est armé. */
	private void tunnel(double half, double[]... p) {
		double[] start = new double[p.length];
		for (int i = 1; i < p.length; i++) {
			start[i] = start[i - 1] + Math.hypot(p[i][0] - p[i - 1][0], p[i][2] - p[i - 1][2]);
		}
		int u0 = 999;
		int u1 = -999;
		int z0 = 999;
		int z1 = -999;
		for (double[] q : p) {
			u0 = Math.min(u0, (int) q[0] - 4);
			u1 = Math.max(u1, (int) q[0] + 4);
			z0 = Math.min(z0, (int) q[2] - 4);
			z1 = Math.max(z1, (int) q[2] + 4);
		}
		for (int pass = 0; pass < 3; pass++) {
			for (int u = Math.max(0, u0); u <= u1; u++) {
				for (int z = z0; z <= z1; z++) {
					double best = 99;
					double height = 0;
					double t = 0;
					for (int i = 1; i < p.length; i++) {
						double du = p[i][0] - p[i - 1][0];
						double dz = p[i][2] - p[i - 1][2];
						double k = Math.clamp(((u - p[i - 1][0]) * du + (z - p[i - 1][2]) * dz) / (du * du + dz * dz), 0, 1);
						double d = Math.hypot(u - p[i - 1][0] - k * du, z - p[i - 1][2] - k * dz);
						if (d < best - 0.01) {
							best = d;
							height = p[i - 1][1] + (p[i][1] - p[i - 1][1]) * k;
							t = start[i - 1] + k * Math.hypot(du, dz);
						}
					}
					if (best > half + 1.3) {
						continue;
					}
					int h2 = (int) Math.round(height * 2);
					int h = Math.floorDiv(h2, 2);
					boolean wall = best > half;
					int beat = Math.floorMod((int) t, 6);
					if (pass == 0) {
						for (int k = -1; k <= 4; k++) {
							if (full[see(u, h + k, z)]) {
								put(u, h + k, z, !wall && k == -1 ? beat == 4 ? dress.dark : beat % 2 == 0 ? dress.main : dress.cut : wall && beat == 4 && k == 1 ? black : wall && beat == 4 && k == 2 ? dress.carved
									: vault(side * u, h + k, z));
							}
						}
					} else if (pass == 1 && !wall) {
						for (int k = 0; k < 4; k++) {
							put(u, h + k, z, AIR);
						}
						if ((h2 & 1) == 1) {
							put(u, h, z, dress.slab);
						}
						if (!full[see(u, h - 1, z)]) {
							put(u, h - 1, z, dress.main);
						}
					} else if (pass == 2 && !wall && beat == 0 && best < 0.8 && h < -6 && full[see(u, h + 4, z)]) {
						put(u, h + 4, z, dress.glow);
					}
				}
			}
		}
	}

	private void cellars() {
		// la salle des jarres, sous la maison du nord
		room(42, -28, 54, -12, 6);
		for (int[] j : new int[][] { { 44, -26, 20 }, { 48, -26, 15 }, { 52, -26, 20 }, { 44, -13, 20 }, { 52, -13, 20 }, { 48, -13, 14 }, { 53, -18, 12 }, { 44, -22, 12 } }) {
			jar(j[0], LOWER, j[1], j[2] / 10.0);
		}
		for (int u : new int[] { 46, 50 }) {
			for (int z : new int[] { -23, -17 }) {
				fill(u, LOWER, z, u, LOWER + 5, z, dress.brick);
				put(u, LOWER + 2, z, dress.glow);
				put(u, LOWER + 4, z, dress.carved);
			}
		}
		put(48, LOWER + 5, -20, dress.hung);
		put(44, LOWER + 5, -18, dress.hung);
		put(53, LOWER + 5, -22, dress.hung);
		// le puits
		room(22, -47, 31, -37, 5);
		fill(23, LOWER, -46, 27, LOWER + 4, -44, (x, h, z) -> vault(x, h, z));
		fill(24, LOWER + 5, -43, 26, 0, -41, AIR);
		fill(23, LOWER + 5, -44, 27, -1, -40, (x, h, z) -> Math.abs(x - side * 25) == 2 || z == -44 || z == -40 ? vault(x, h, z) : AIR);
		fill(23, -1, -44, 27, 0, -40, (x, h, z) -> Math.abs(x - side * 25) == 2 || z == -44 || z == -40 ? h == 0 ? dress.carved : dress.brick : AIR);
		fill(24, LOWER - 1, -42, 26, LOWER - 1, -41, water);
		fill(24, LOWER - 2, -42, 26, LOWER - 2, -41, dress.glow);
		for (int h = LOWER; h <= 0; h++) {
			put(25, h, -43, ladderS);
		}
		put(22, LOWER + 4, -46, dress.hung);
		put(28, LOWER + 4, -46, dress.hung);
		for (int a = -2; a <= 2; a += 4) {
			fill(25 + a, 1, -40, 25 + a, 3, -40, dress.beam);
			fill(25 + a, 1, -44, 25 + a, 3, -44, dress.beam);
		}
		fill(23, 4, -44, 27, 4, -40, (x, h, z) -> Math.floorMod(x, 2) == 0 ? dress.cloth : dress.cloth2);
		put(27, 3, -42, dress.hung);
		put(30, LOWER + 4, -39, dress.hung);
		jar(30, LOWER, -46, 1.4);
		jar(23, LOWER, -38, 1.2);
		// les couloirs : le camp, les fouilles, le réservoir, le puits, le marché
		tunnel(1.6, new double[] { 80, 0, -47 }, new double[] { 80, LOWER, -35 }, new double[] { 70, LOWER, -25 }, new double[] { 54, LOWER, -21 });
		tunnel(1.6, new double[] { 51, -4, -45 }, new double[] { 51, LOWER, -37 }, new double[] { 50, LOWER, -28 });
		tunnel(1.6, new double[] { 43, LOWER, -20 }, new double[] { 30, LOWER, -17 }, new double[] { 15, LOWER, -6 });
		tunnel(1.6, new double[] { 23, LOWER, -39 }, new double[] { 11, LOWER, -29 }, new double[] { 5, LOWER, -14 });
		tunnel(1.6, new double[] { 45, 0, 35 }, new double[] { 34, LOWER, 35 }, new double[] { 20, LOWER, 35 }, new double[] { 8, LOWER, 32 });
		tunnel(1.6, new double[] { 31, LOWER, -42 }, new double[] { 38, LOWER, -34 }, new double[] { 43, LOWER, -25 });
		tunnel(1.6, new double[] { 14, LOWER, 8 }, new double[] { 27, LOWER, 18 }, new double[] { 27, LOWER, 34 });
		// les entrées, à l'air : un muret et deux lampes
		for (int z = -46; z <= -36; z++) {
			for (int u : new int[] { 78, 82 }) {
				if (z > -45) {
					put(u, 0, z, z % 3 == 0 ? dress.brick : dress.cut);
				}
			}
		}
		fill(78, 0, -37, 82, 0, -37, dress.cut);
		for (int u = 34; u <= 44; u++) {
			for (int z : new int[] { 33, 37 }) {
				if (u < 43) {
					put(u, 0, z, u % 3 == 0 ? dress.brick : dress.cut);
				}
			}
		}
		fill(35, 0, 33, 35, 0, 37, dress.cut);
		lamp(46, 33);
		lamp(46, 37);
		lamp(77, -46);
	}

	/** Le réservoir voûté, sous la cour : on longe l'eau, on la traverse sur deux chaussées. */
	private void reservoir() {
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int u = 0; u <= 19; u++) {
				for (int z = -19; z <= 19; z++) {
					double r = Math.hypot(u, z);
					if (r > 18.6) {
						continue;
					}
					int x = side * u;
					boolean wall = r > 17.3;
					int near = Math.abs(Math.floorMod(u, 8) - 4) + Math.abs(Math.floorMod(z, 8) - 4); // colonnes en (4, 4), (4, 12), (12, 4)
					boolean road = u < 2 || Math.abs(z) < 2 || r > 11.5 || r < 4;
					for (int h = LOWER - 2; h <= -4; h++) {
						if (wall) {
							if (full[see(u, h, z)] && r > 17.3) {
								put(u, h, z, vault(x, h, z));
							}
							continue;
						}
						byte b;
						if (h == LOWER - 2) {
							b = !road && speck(u, 96, z) < 0.09 ? dress.glow : dress.dark;
						} else if (h == LOWER - 1) {
							b = road ? r < 4 ? r < 1.5 ? ochre : gold : Math.floorMod(u + z, 3) == 0 ? dress.brick : dress.main : water;
						} else if (h == -4) {
							b = near == 0 ? dress.brick : dress.cut;
						} else if (r < 15.5 && near <= Math.max(0, h + 7) - 0 && (near == 0 || h >= -6)) {
							b = near == 0 ? h == LOWER + 2 ? dress.glow : dress.brick : dress.cut;
						} else {
							b = AIR;
						}
						if (near == 0 && h == LOWER - 1 && r < 15.5) {
							b = dress.brick;
						}
						put(u, h, z, b);
					}
				}
			}
			for (int[] p : new int[][] { { 0, 0 }, { 8, 0 }, { 0, 8 }, { 0, -8 }, { 8, 8 }, { 8, -8 }, { 15, 0 }, { 0, 15 }, { 0, -15 } }) {
				put(p[0], -5, p[1], dress.hung);
			}
			tunnel(2.2, new double[] { 0, LOWER, 16 }, new double[] { 0, LOWER, 25 });
			tunnel(1.6, new double[] { 16, LOWER, 9.5 }, new double[] { 18, LOWER, 11 });
			tunnel(1.6, new double[] { 18, LOWER, -8.2 }, new double[] { 15, LOWER, -6 });
			tunnel(1.6, new double[] { 6, LOWER, -18 }, new double[] { 5, LOWER, -15 });
		}
	}

	/** Le tombeau du guetteur : il dort sous une dalle à son image, les yeux enfin fermés. */
	private void tomb() {
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			room(0, 25, 9, 40, 6);
			for (int z : new int[] { 28, 33, 38 }) {
				fill(6, LOWER, z, 6, LOWER + 5, z, dress.brick);
				put(6, LOWER + 2, z, dress.glow);
				put(6, LOWER + 5, z, dress.carved);
				if (z != 33) {
					put(9, LOWER, z, dress.carved);
					put(9, LOWER + 1, z, dress.lantern);
				}
			}
			for (int u = 0; u <= 9; u++) { // au mur du fond, la grande paupière
				for (int h = LOWER; h <= LOWER + 5; h++) {
					int e = lid(u, h - LOWER - 2.8, 6.4);
					put(u, h, 41, e == 1 ? dress.dark : e == 2 ? gold : e == 3 ? dress.brick : e == 4 ? dress.metal : pale);
				}
			}
			for (int u = 0; u <= 3; u++) { // le gisant
				for (int z = 30; z <= 38; z++) {
					put(u, LOWER - 1, z, dress.dark);
					if (u < 3 && z > 30 && z < 38) {
						put(u, LOWER, z, dress.brick);
						put(u, LOWER + 1, z, u == 2 ? dress.slab : z == 36 ? gold : z > 34 ? pale : z == 34 ? gold : z % 2 == 0 ? dress.paint : pale);
					}
				}
			}
			put(1, LOWER + 2, 36, dress.dark);
			put(0, LOWER + 2, 36, pale);
			put(0, LOWER + 2, 37, gold);
			put(1, LOWER + 2, 37, gold);
			put(3, LOWER + 5, 31, dress.hung);
			put(3, LOWER + 5, 37, dress.hung);
			jar(9, LOWER, 25, 1.2);
			tunnel(1.6, new double[] { 12, LOWER, 33 }, new double[] { 8, LOWER, 32 });
		}
	}

	// ------------------------------------------------------------------ sable et toiles

	/** Des filets de sable figés, de la coupole jusqu'au bord de la cour, et leur petit tas. */
	private void trickles() {
		for (double a : new double[] { -45, 22.5, 67.5, -22.5 }) {
			int u = (int) Math.round(Math.cos(Math.toRadians(a)) * 24.9);
			int z = (int) Math.round(Math.sin(Math.toRadians(a)) * 24.9);
			for (int h = 0; h <= 21; h++) {
				if (see(u, h, z) == AIR) {
					put(u, h, z, trickle);
				}
			}
			for (int du = -2; du <= 2; du++) {
				for (int dz = -2; dz <= 2; dz++) {
					double d = Math.hypot(du, dz);
					if (d > 0 && d < 2.3 && Math.hypot(u + du, z + dz) > 23.4 && see(u + du, 0, z + dz) == AIR) {
						put(u + du, 0, z + dz, d < 1.2 ? smooth : slab);
					}
				}
			}
		}
	}

	/** Une toile tendue qui creuse au milieu. */
	private void sheet(double u0, double h0, double z0, double u1, double h1, double z1, int half, boolean along, double sag) {
		double n = Math.max(Math.abs(u1 - u0), Math.abs(z1 - z0));
		for (int i = 0; i <= n; i++) {
			double t = i / n;
			int u = (int) Math.round(u0 + (u1 - u0) * t);
			int z = (int) Math.round(z0 + (z1 - z0) * t);
			int h = (int) Math.round(h0 + (h1 - h0) * t - 4 * sag * t * (1 - t));
			for (int k = -half; k <= half; k++) {
				byte b = Math.floorMod(i / 2 + (k == 0 ? 1 : 0), 2) == 0 ? dress.cloth : dress.cloth2;
				if (along) {
					add(side * u, h, z + k, b);
				} else {
					add(side * (u + k), h, z, b);
				}
			}
		}
	}

	private void canopies() {
		for (int q : new int[] { 44, 51 }) {
			sheet(q + 1, UPPER - 1, 29, q + 1, 6, 40, 1, false, 1.2);
			for (int k = -1; k <= 1; k += 2) {
				int g = Math.ceilDiv(sand(side * (q + 1 + k), 40), 2);
				fill(q + 1 + k, g - 1, 40, q + 1 + k, 5, 40, dress.beam);
			}
		}
		sheet(49, UPPER + 5, -14, 49, UPPER + 5, 14, 2, false, 2.6);
	}

	// ------------------------------------------------------------------ l'observatoire du nord et la loge

	/** L'œil de la loge : une amande ouverte dans la façade. */
	private static double eye(double x, double h) {
		double t = x / 14.5;
		return Math.abs(t) >= 1 ? 9 : Math.abs(h - LODGE - 3.4) / (5.6 * Math.pow(1 - t * t, 0.8));
	}

	private void facade() {
		for (int x = -40; x <= 40; x++) {
			turn(x < 0 ? -1 : 1);
			int ax = Math.abs(x);
			for (int z = -100; z <= -64; z++) {
				boolean mid = ax <= 15;
				double ruin = ax > 24 ? 9 * noise(ax, z, 7, 101) * ease((ax - 24) / 8.0) : 0;
				int top = (int) ((mid ? 42 : 47) - ruin);
				for (int h = 0; h <= top; h++) {
					double half = 37 - h * 0.17;
					double front = -65 - h * 0.05 - (mid ? 1 : 0);
					if (ax > half || z > front || z < -99 + h * 0.1) {
						continue;
					}
					boolean skin = z > front - 1;
					int e = skin && !mid ? lid(ax - 24.5, h - 27, 7.2) : 0;
					boolean band = h % 9 == 8;
					byte b = e == 1 ? dress.dark : e == 2 ? gold : e == 3 ? dress.brick : e == 4 ? dress.metal
						: h >= top - 1 && ruin < 2 ? h == top ? dress.carved : dress.metal : skin && band ? (ax + h) % 3 == 0 ? dress.carved : dress.brick
						: skin && mid && h < 24 && ax % 5 == 0 && ax > 5 ? dress.cut : temple(x, h, z);
					set(x, h, z, b);
				}
			}
			for (int h = UPPER; h < 45 && ax <= 35; h++) { // corniche entre les tours
				if (h == 44 && ax <= 16) {
					break;
				}
			}
			// la fausse porte du guetteur, sur la terrasse
			if (ax <= 5) {
				for (int h = UPPER; h <= UPPER + 11 - Math.max(0, ax - 2); h++) {
					int e = lid(x, h - UPPER - 8, 3.4);
					set(x, h, -66, ax == 5 || h >= UPPER + 11 - Math.max(0, ax - 2) ? dress.metal : ax == 4 ? gold : e == 1 ? dress.dark : e == 2 ? pale : e == 4 ? gold : h < UPPER + 6 && ax < 2 ? black : slate);
					set(x, h, -65, AIR);
				}
			}
			// l'œil ouvert : paupières, cils, puis l'ouverture
			for (int h = 24; h <= 42; h++) {
				double e = eye(x, h);
				for (int z = -69; z <= -66; z++) {
					if (e <= 1) {
						set(x, h, z, AIR);
					} else if (z >= -68 && e < 9 && (Math.abs(h - LODGE - 3.4) < 5.6 * Math.pow(1 - Math.pow(x / 14.5, 2), 0.8) + 1.6)) {
						set(x, h, z == -66 ? -65 : z, h > LODGE + 3 ? dress.metal : gold);
						set(x, h, z, h > LODGE + 3 ? dress.metal : gold);
					}
				}
			}
			if (ax % 3 == 0 && ax < 14) { // des rayons sous l'œil
				int from = (int) Math.floor(LODGE + 3.4 - 5.6 * Math.pow(1 - Math.pow(x / 14.5, 2), 0.8)) - 3;
				for (int k = 0; k < 5 - ax / 4; k++) {
					set(x, from - k, -66, gold);
				}
			}
			if (ax > 6 && (ax < 22 || ax > 27) && ax < 36) { // une frise de petites paupières au-dessus de la terrasse
				for (int h = UPPER + 1; h <= UPPER + 6; h++) {
					int e = lid(Math.floorMod(ax, 7) - 3, h - UPPER - 3.4, 2.6);
					int z = h * 0.05 + (ax <= 15 ? 1 : 0) > 0.99 ? -66 : -65;
					set(x, h, z, h == UPPER + 6 || h == UPPER + 1 ? dress.brick : e == 1 ? dress.dark : e == 2 ? gold : e == 4 ? dress.metal : pale);
				}
			}
			// les bannières des tours
			if (ax >= 23 && ax <= 26) {
				for (int h = 11; h <= 20 - (ax == 23 || ax == 26 ? 0 : 0); h++) {
					set(x, h, -65, h == 11 && (ax == 23 || ax == 26) ? AIR : h % 4 == 3 ? dress.cloth2 : dress.cloth);
				}
			}
		}
		// la coupole de cuivre et sa grande lunette, pointée sur la cour
		for (int x = -11; x <= 11; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -97; z <= -73; z++) {
				double r = Math.hypot(x, z + 85);
				if (r <= 11.4) {
					for (int h = 42; h <= 45; h++) {
						set(x, h, z, r > 10.2 ? h == 45 ? dress.carved : temple(x, h, z) : cut);
					}
				}
				for (int h = 45; h <= 57; h++) {
					double d = Math.hypot(r, h - 45);
					boolean slot = Math.abs(x) <= 2 && z > -85 && h > 46;
					if (d <= 11.2 && d > 9.7 && !slot) {
						set(x, h, z, Math.abs(x) == 3 && z > -85 ? gold : (h - 45) % 4 == 0 ? dress.brick : dress.metal);
					}
				}
			}
		}
		line(0, 47, -84, 0, 55, -68, 1.7, east.metal);
		line(0, 51, -76, 0, 52, -74, 2.3, gold);
		ball(0, 55.5, -67, 1.6, (x, h, z) -> z > -67 ? clear : gold);
	}

	private void lodgeRoom() {
		int f = LODGE;
		for (int x = -17; x <= 17; x++) {
			turn(x < 0 ? -1 : 1);
			int ax = Math.abs(x);
			for (int z = -97; z <= -69; z++) {
				boolean rim = ax == 17 || z == -97;
				double r = Math.hypot(x, z - LODGE_Z);
				double star = speck(x, 111, z);
				set(x, f - 1, z, r < 2.6 ? r < 1.2 ? ochre : gold : r < 4.6 ? dress.dark : r < 5.6 ? gold : ax % 4 == 0 || Math.floorMod(z, 4) == 0 ? dress.brick : paleBrick);
				int roof = f + 8 - (ax > 13 ? ax - 13 : 0) / 2;
				for (int h = f; h <= roof; h++) {
					if (rim) {
						set(x, h, z, h == f + 6 ? dress.brick : Math.floorMod(ax + z, 5) == 0 ? dress.cut : pale);
					} else {
						set(x, h, z, h == roof ? star < 0.07 ? dress.glow : star < 0.14 ? gold : dress.paint : AIR);
					}
				}
			}
			for (int h = f - 1; h <= f + 9; h++) { // la baie : claire, tenue par de fins montants
				if (eye(x, h) <= 1 && h >= f) {
					set(x, h, -68, ax > 0 && ax % 7 == 0 ? gold : pane);
					set(x, h, -67, AIR);
				} else if (z68(x, h)) {
					set(x, h, -68, dress.metal);
				}
			}
			if (ax <= 12) { // une marche devant la baie
				set(x, f, -69, dress.slab);
				set(x, f, -70, dress.slab);
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int z : new int[] { -93, -86, -79, -73 }) { // colonnes et lampes des deux murs
				fill(15, f, z, 15, f + 6, z, dress.brick);
				put(15, f + 2, z, dress.glow);
				put(15, f + 5, z, dress.carved);
			}
			for (int z : new int[] { -90, -89, -83, -82, -76 }) { // des bancs
				put(15, f, z, step(dress.stair, EAST));
			}
			for (int h = f + 1; h <= f + 5; h++) { // les couleurs du camp
				fill(9, h, -96, 11, h, -96, h == f + 1 ? dress.cloth2 : h == f + 3 ? gold : dress.cloth);
			}
			fill(12, f, -96, 14, f + 3, -96, books);
			put(8, f, -96, dress.carved);
			put(8, f + 1, -96, dress.lantern);
			for (int u : new int[] { 5, 11 }) {
				for (int z : new int[] { -90, -78 }) {
					put(u, f + 7, z, chain);
					put(u, f + 6, z, dress.hung);
				}
			}
			// la table des cartes, une petite lunette
			fill(8, f, -92, 10, f, -91, dress.plank);
			put(9, f + 1, -92, dress.lantern);
			fill(11, f, -72, 11, f + 1, -72, dress.beam);
			put(11, f + 2, -72, gold);
			put(11, f + 2, -71, dress.metal);
			// l'œil fermé du guetteur, au mur du fond
			for (int u = 0; u <= 7; u++) {
				for (int h = f; h <= f + 7; h++) {
					int e = lid(u, h - f - 3.6, 6);
					put(u, h, -97, e == 1 ? dress.dark : e == 2 ? gold : e == 3 ? dress.brick : e == 4 ? dress.metal : pale);
				}
			}
		}
	}

	private static boolean z68(int x, int h) {
		return Math.abs(x) <= 16 && h <= LODGE + 8;
	}

	// ------------------------------------------------------------------ ce qui pousse, et les finitions

	private boolean kept(int x, int h, int z) {
		int ax = Math.abs(x);
		if (Math.hypot(x, z) < 25.5 && h < 20 || Math.hypot(ax - 77, z) < 5) {
			return true;
		}
		for (BlockPos p : spawns) {
			if (Math.abs(x - p.getX()) < 3 && Math.abs(z - p.getZ()) < 3) {
				return true;
			}
		}
		return SLABS.stream().anyMatch(p -> Math.hypot(x - p.getX(), z - p.getZ()) < 4.6 && h < 6);
	}

	/** Herbes sèches sur la terre cuite des dunes, verdure au bord de l'eau. */
	private void growth() {
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				for (int h = -4; h < 14; h++) {
					byte under = get(x, h - 1, z);
					if (!air(x, h, z) || !air(x, h + 1, z) || under == AIR || kept(x, h, z)) {
						continue;
					}
					double r = speck(x, h + 30, z);
					if (under == clay || under == redClay || under == dirt) {
						if (r < 0.36 && h > -4) {
							set(x, h, z, r < 0.17 ? dry : r < 0.29 ? dryTall : dead);
						}
					} else if (under == grassy && r < 0.62) {
						set(x, h, z, r < 0.26 ? grass : r < 0.4 ? fern : r < 0.5 ? bush : carpet);
					}
				}
			}
		}
	}

	private void clearPlaces() {
		disc(0, 0, STAGE + 0.6, 0, STAGE_HEIGHT - 1, (x, h, z) -> piece(x, FLOOR + h, z) >= 0 ? KEEP : AIR);
		for (int s = -1; s <= 1; s += 2) {
			disc(s * 77, 0, 4.5, 0, 4, (x, h, z) -> AIR);
		}
		for (BlockPos p : SLABS) {
			disc(p.getX(), p.getZ(), 4.2, 0, 4, (x, h, z) -> AIR);
		}
		List<BlockPos> spots = new ArrayList<>(spawns);
		spots.addAll(LIGHT.subList(0, 4));
		for (BlockPos p : spots) {
			carve(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, 4, p.getZ() + 1);
			box(p.getX() - 1, -1, p.getZ() - 1, p.getX() + 1, -1, p.getZ() + 1, (x, h, z) -> full[get(x, h, z)] ? KEEP : cut);
		}
	}

	/** Bouche les petits trous d'où l'on ne pourrait pas ressortir en sautant. */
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
}
