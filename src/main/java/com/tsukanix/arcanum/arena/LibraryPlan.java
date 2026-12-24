package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * La Bibliothèque infinie, bâtie par des gens qui n'ont jamais voulu perdre un seul livre. Une salle de lecture ronde sous une coupole
 * de pages ; autour, des rayonnages dont les dessus servent de passerelles, quatre tours en colimaçon, un arbre qui monte à travers les
 * étages, une cascade de feuilles, et dessous la réserve interdite. Derrière les arcades, d'autres salles pareilles, à perte de vue.
 *
 * <p>Tout est en miroir d'est en ouest, et presque du nord au sud : on dessine un quart ({@code u} et {@code w} positifs), quatre fois.
 * Acajou, brique et bougies à l'ouest ; bois sombre, prismarine et feux d'âme à l'est.
 *
 * <p>Trois étages, tous les huit blocs : la réserve, le sol, les passerelles, les hauts ponts. Huit rayonnages roulent sur leurs rails
 * pendant une partie ({@link ArenaFalls#slide}) : le morceau 0 est leur première place, le morceau 1 la seconde.
 */
public final class LibraryPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** La salle de lecture, plate et libre. */
	public static final int STAGE = 18;
	public static final int STAGE_HEIGHT = 18;
	/** Quatre pupitres au bord de la salle (pieds) : les titres de l'énigme, puis les livres à rendre. */
	public static final List<BlockPos> BOOKS = List.of(new BlockPos(-13, FLOOR, -9), new BlockPos(13, FLOOR, -9), new BlockPos(13, FLOOR, 9), new BlockPos(-13, FLOOR, 9));
	/** Où dorment les quatre livres perdus, au fond des allées (pieds). */
	public static final List<BlockPos> LOST = List.of(new BlockPos(-46, FLOOR, -26), new BlockPos(46, FLOOR, -26), new BlockPos(46, FLOOR, 26), new BlockPos(-46, FLOOR, 26));

	/** Les étages (pieds, depuis le sol) : la réserve, les passerelles, les hauts ponts. */
	static final int LOWER = -8;
	static final int UPPER = 8;
	static final int HIGH = 16;
	/** Dessous et dessus, dans la moitié est (pieds) : la cage, le pied de la tour ; une passerelle, une tour. */
	static final List<BlockPos> SECRETS = List.of(new BlockPos(38, FLOOR + LOWER, 5), new BlockPos(42, FLOOR + LOWER, -30), new BlockPos(47, FLOOR + UPPER, 9), new BlockPos(45, FLOOR + HIGH, -34));
	/** Les rayonnages mobiles, dans un quart : { u, première place en w, seconde place }, deux de large et six de long. */
	private static final int[][] MOBILE = { { 32, 10, 17 }, { 53, 17, 10 } };
	private static final int MOBILE_HEIGHT = 5;

	private static final int DEPTH = 12;
	private static final int UP = 54;
	private static final int HX = 110;
	private static final int HZ = 86;
	private static final int WALL_X = 74;
	private static final int WALL_Z = 50;
	private static final int LODGE = 24;
	private static final int LODGE_Z = -66;
	/** Les tours, dans un quart, et l'arbre. */
	private static final int TOWER_U = 41;
	private static final int TOWER_W = 42;
	private static final int TREE = 39;

	/** Les bois et les couleurs d'un camp. */
	private record Dress(byte plank, byte trim, byte wood, byte slab, byte[] stair, byte stone, byte metal, byte cloth, byte cloth2, byte cover, byte cover2, byte glow, byte lantern, byte hung,
		byte candle) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte deep = add(Blocks.DEEPSLATE_BRICKS);
	private final byte tile = add(Blocks.DEEPSLATE_TILES);
	private final byte slate = add(Blocks.POLISHED_DEEPSLATE);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte oak = add(Blocks.OAK_PLANKS);
	private final byte spruce = add(Blocks.SPRUCE_PLANKS);
	private final byte birch = add(Blocks.BIRCH_PLANKS);
	private final byte dark = add(Blocks.DARK_OAK_PLANKS);
	private final byte post = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte oakSlab = add(Blocks.OAK_SLAB);
	private final byte table = add(Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
	private final byte[] stair = stairs(Blocks.SPRUCE_STAIRS);
	private final byte fence = fence(Blocks.DARK_OAK_FENCE);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte paper = add(Blocks.SMOOTH_QUARTZ);
	private final byte paper2 = add(Blocks.CONCRETE.white());
	private final byte paper3 = add(Blocks.POLISHED_CALCITE);
	private final byte paperSlab = add(Blocks.SMOOTH_QUARTZ_SLAB);
	private final byte sheet = add(Blocks.CARPET.white());
	private final byte marble = add(Blocks.QUARTZ_BRICKS);
	private final byte ink = add(Blocks.CONCRETE.black());
	private final byte green = add(Blocks.CONCRETE.green());
	private final byte brown = add(Blocks.DYED_TERRACOTTA.brown());
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte mossCarpet = add(Blocks.MOSS_CARPET);
	private final byte grass = add(Blocks.SHORT_GRASS);
	private final byte fern = add(Blocks.FERN);
	private final byte bush = add(Blocks.FLOWERING_AZALEA);
	private final byte bark = add(Blocks.DARK_OAK_WOOD);
	private final byte leaf = add(Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	private final byte bloom = add(Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	/** La vitre de la loge et des arcades : rien ne gêne la vue. */
	private final byte pane = add(Blocks.BARRIER);
	private final byte light = add(Blocks.LIGHT);
	private final byte ladderN = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
	private final byte ladderS = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));

	private final Dress west = new Dress(add(Blocks.MANGROVE_PLANKS), add(Blocks.POLISHED_GRANITE), add(Blocks.STRIPPED_MANGROVE_WOOD), add(Blocks.MANGROVE_SLAB), stairs(Blocks.MANGROVE_STAIRS),
		add(Blocks.BRICKS), add(Blocks.CUT_COPPER.waxed().unaffected()), add(Blocks.WOOL.red()), add(Blocks.WOOL.orange()), add(Blocks.CONCRETE.red()), add(Blocks.DYED_TERRACOTTA.orange()),
		add(Blocks.SHROOMLIGHT), add(Blocks.LANTERN), add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)), candle(Blocks.DYED_CANDLE.orange()));
	private final Dress east = new Dress(add(Blocks.DARK_OAK_PLANKS), add(Blocks.DARK_PRISMARINE), add(Blocks.STRIPPED_DARK_OAK_WOOD), add(Blocks.DARK_PRISMARINE_SLAB), stairs(Blocks.DARK_PRISMARINE_STAIRS),
		add(Blocks.PRISMARINE_BRICKS), add(Blocks.CUT_COPPER.waxed().oxidized()), add(Blocks.WOOL.blue()), add(Blocks.WOOL.lightBlue()), add(Blocks.CONCRETE.blue()), add(Blocks.CONCRETE.cyan()),
		add(Blocks.SEA_LANTERN), add(Blocks.SOUL_LANTERN), add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)), candle(Blocks.DYED_CANDLE.lightBlue()));

	private final List<BlockPos> spawns;
	private final List<BlockPos> slides;
	private boolean[] full;
	private boolean[] hard;
	private int side = 1;
	private int half = 1;
	private Dress dress = east;
	/** Planchers des deux étages : 1, une planche ; 2, un trou voulu (échelle, escalier). */
	private byte[][][] deck;
	/** Lumières et feuilles en l'air : elles ne tiennent à rien, exprès. */
	private final List<BlockPos> loose = new ArrayList<>();

	LibraryPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -28; z <= 28; z += 7) {
				out.add(feet(side * 66, 0, z));
			}
		}
		spawns = List.copyOf(out);
		List<BlockPos> moves = new ArrayList<>();
		for (int[] m : MOBILE) {
			for (int q = 0; q < 4; q++) {
				int s = q % 2 * 2 - 1;
				int d = q / 2 * 2 - 1;
				moves.add(feet(s * m[0], 0, d * (m[1] + 3)));
				moves.add(feet(s * m[0], 0, d * (m[2] + 3)));
			}
		}
		slides = List.copyOf(moves);
	}

	private byte candle(Block block) {
		return add(block.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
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
		return feet(team == 1 ? -66 : 66, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - WALL_X, Math.abs(z) - WALL_Z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	@Override
	public int pieces() {
		return 2;
	}

	@Override
	public int hiddenPiece() {
		return 1;
	}

	@Override
	public List<BlockPos> slides() {
		return slides;
	}

	@Override
	public int piece(int x, int y, int z) {
		boolean mark = y == minY() + height() - 1; // tout en haut, rien : sert à trouver les tronçons des rayonnages
		if (!mark && (y < FLOOR || y >= FLOOR + MOBILE_HEIGHT)) {
			return -1;
		}
		int more = mark ? 1 : 0;
		int u = Math.abs(x);
		int w = Math.abs(z);
		for (int[] m : MOBILE) {
			if (u >= m[0] - more && u <= m[0] + 1 + more) {
				for (int k = 1; k <= 2; k++) {
					if (w >= m[k] && w < m[k] + 6) {
						return k - 1;
					}
				}
			}
		}
		return -1;
	}

	@Override
	protected List<BlockPos> roots() {
		return loose;
	}

	// ------------------------------------------------------------------ dessin

	@Override
	protected void draw() {
		full = new boolean[128];
		hard = new boolean[128];
		for (int b = 0; b < 128; b++) {
			try {
				full[b] = state((byte) b).isSolidRender();
				hard[b] = full[b] || state((byte) b).getBlock() instanceof LeavesBlock || b == pane;
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		deck = new byte[2][HX * 2 + 1][HZ * 2 + 1];
		ground();
		reserve();
		beyond();
		walls();
		facade();
		rotunda();
		quarters(this::stacks);
		quarters(this::screen);
		quarters(this::floors);
		build(0);
		build(1);
		quarters(this::tower);
		tree();
		columns();
		quarters(this::ladders);
		rails(0);
		rails(1);
		dome();
		sphere();
		quarters(this::beams);
		quarters(this::nooks);
		quarters(this::camp);
		cascade();
		garden();
		quarters(this::mobile);
		lodgeRoom();
		clearPlaces();
		fillPits();
		lights();
		deck = null;
	}

	private void turn(int s, int q) {
		side = s;
		half = q;
		dress = s < 0 ? west : east;
	}

	private void quarters(Runnable what) {
		for (int s = -1; s <= 1; s += 2) {
			for (int q = -1; q <= 1; q += 2) {
				turn(s, q);
				what.run();
			}
		}
	}

	private Dress at(int x) {
		return x < 0 ? west : east;
	}

	private void put(int u, int h, int w, byte b) {
		set(side * u, h, half * w, b);
	}

	private byte see(int u, int h, int w) {
		return get(side * u, h, half * w);
	}

	private void fill(int u0, int h0, int w0, int u1, int h1, int w1, Paint paint) {
		box(side * u0, h0, half * w0, side * u1, h1, half * w1, paint);
	}

	private void fill(int u0, int h0, int w0, int u1, int h1, int w1, byte b) {
		box(side * u0, h0, half * w0, side * u1, h1, half * w1, b);
	}

	/** Escalier qui monte vers ce côté du quart sud-est, retourné dans les autres. */
	private byte step(byte[] of, int towards) {
		return of[side < 0 && towards >= WEST ? WEST + EAST - towards : half < 0 && towards <= SOUTH ? NORTH + SOUTH - towards : towards];
	}

	private byte ladder(boolean outwards) {
		return outwards == half > 0 ? ladderS : ladderN;
	}

	// ------------------------------------------------------------------ les livres

	/** Un rayonnage vu de face : {@code t} le long du meuble, {@code h} depuis son pied, {@code top} sa corniche. */
	private byte shelf(int x, int h, int z, int t, int top) {
		Dress d = at(x);
		if (h == top) {
			return d.trim;
		}
		if (Math.floorMod(t, 5) == 0) {
			return h == 4 && Math.floorMod(t, 10) == 0 ? d.glow : d.wood;
		}
		if (h == 0) {
			return d.plank;
		}
		if (Math.floorMod(h, 4) == 0) {
			return d.plank;
		}
		double r = speck(Math.abs(x), h, z);
		return r < 0.02 ? d.cover : r < 0.035 ? d.cover2 : r < 0.045 ? green : r < 0.06 ? brown : books;
	}

	/** Un livre géant, posé à plat : {@code lu} sur {@code lw}, trois de haut. */
	private void tome(int u, int h, int w, int lu, int lw, byte cover) {
		fill(u, h, w, u + lu - 1, h + 2, w + lw - 1, (x, y, z) -> {
			int a = side * x - u;
			int b = half * z - w;
			return a == 0 && y == h + 1 && b == lw / 2 || y == h + 2 && a == lu / 2 && b == lw / 2 ? gold : y != h + 1 || a == 0 ? cover : b == 0 || b == lw - 1 || a == lu - 1 ? paper : paper2;
		});
	}

	// ------------------------------------------------------------------ le sol

	private static boolean lodgeSide(int x, int z) {
		return z < -WALL_Z - 2 && Math.abs(x) <= 19;
	}

	private void ground() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				int u = Math.abs(x);
				int w = Math.abs(z);
				if (u <= WALL_X + 2 && w <= WALL_Z + 2) {
					base(x, z, bedrock);
					for (int h = -DEPTH; h <= -2; h++) {
						set(x, h, z, noise(x, h * 2, z, 5, 3) > 0.6 ? tile : deep);
					}
					set(x, -1, z, floorAt(x, z));
				} else if (lodgeSide(x, z) && z >= LODGE_Z - 14) {
					base(x, z, bedrock);
				} else if (w <= 58 && u > WALL_X + 2 || u <= 70 && w > WALL_Z + 2) { // les salles d'à côté : un simple plancher
					box(x, -3, z, x, -2, z, dark);
					set(x, -1, z, Math.floorMod(x, 12) == 0 || Math.floorMod(z, 12) == 0 ? spruce : Math.floorMod(Math.floorDiv(x, 3) + Math.floorDiv(z, 3), 2) == 0 ? at(x).plank : dark);
				}
			}
		}
	}

	private byte floorAt(int x, int z) {
		double r = Math.hypot(x, z);
		int u = Math.abs(x);
		int w = Math.abs(z);
		Dress d = at(x);
		if (r <= STAGE + 0.6) {
			return dial(x, z, r);
		}
		if (r <= 28.6) { // la galerie du bas : des rayons
			double a = Math.toDegrees(Math.atan2(z, x));
			return r < 19.7 ? d.trim : r > 25.6 ? d.trim : Math.floorMod((int) Math.floor((a + 2.8125) / 5.625), 4) == 0 ? birch : Math.floorMod((int) Math.floor((a + 2.8125) / 5.625), 2) == 0 ? oak : spruce;
		}
		if (u >= 59) { // le camp : un grand tapis
			boolean rug = u >= 62 && u <= 72 && w <= 32;
			if (rug) {
				int in = Math.min(Math.min(u - 62, 72 - u), 32 - w);
				int m = Math.abs(Math.floorMod(z, 14) - 7) + Math.abs(u - 67);
				return in == 0 ? d.cloth2 : in == 1 ? d.cloth : m == 3 || m == 4 ? d.cloth2 : m == 0 ? gold : d.cloth;
			}
			return Math.floorMod(x + Math.abs(Math.floorMod(z, 8) - 4), 6) < 3 ? d.plank : spruce;
		}
		if (w <= 2 && u > 28) { // l'allée centrale
			return w == 2 ? d.cloth2 : u % 6 == 0 && w == 0 ? gold : d.cloth;
		}
		for (int[] m : MOBILE) { // les rails
			if ((u == m[0] || u == m[0] + 1) && w >= 9 && w <= 23) {
				return w == 9 || w == 23 ? d.stone : d.metal;
			}
		}
		double lost = Math.hypot(u - 46, w - 26);
		if (lost < 4.6) { // un tapis rond sous chaque livre perdu
			return lost < 1 ? gold : lost < 2.2 ? d.cloth2 : lost < 3.7 ? d.cloth : d.trim;
		}
		if (z > 28 && u <= 26) { // le jardin
			boolean path = Math.abs(Math.hypot(x, z - TREE) - 8.4) < 1.5 || u <= 2 && z < 34 || u > 15 && w >= 38 && w <= 40;
			return path ? Math.floorMod(x + z, 3) == 0 ? spruce : oak : moss;
		}
		int chevron = Math.floorMod(x + Math.abs(Math.floorMod(z, 8) - 4), 6);
		return chevron < 2 ? spruce : chevron < 4 ? oak : noise(x, z, 9, 4) > 0.55 ? d.plank : spruce;
	}

	/** Un cadran de soixante marques ; au milieu, un livre ouvert dont on devine les lignes. */
	private byte dial(int x, int z, double r) {
		Dress d = at(x);
		int u = Math.abs(x);
		double a = Math.toDegrees(Math.atan2(z, x));
		if (r > 17.4) {
			return dark;
		}
		if (r > 15.6) {
			double hour = Math.abs(a - Math.round(a / 30) * 30);
			double minute = Math.abs(a - Math.round(a / 6) * 6);
			return hour < 1.9 ? ochre : hour < 5 ? gold : minute < 1.7 ? birch : dark;
		}
		if (r > 14.8) {
			return d.trim;
		}
		double bend = 8.6 + 1.3 * Math.sin(Math.min(1, u / 11.0) * Math.PI); // le bord courbe des pages
		double w = Math.abs(z);
		if (u <= 11 && w <= bend) {
			if (u == 0) {
				return Math.abs(z) == 4 ? ochre : brown;
			}
			if (u == 11 || w > bend - 1) {
				return paper;
			}
			if (u >= 7 && u <= 9 && z >= -6 && z <= -4) { // la lettrine de chaque page
				return z == -5 && u == 8 ? ochre : d.cover;
			}
			boolean line = Math.floorMod(z, 2) == 0 && u >= 2 && u <= 9 && w <= 6;
			boolean word = Math.floorMod(u * 5 + Math.floorDiv(z, 2) * 7, 9) > 1 && (z != 6 || u < 6);
			return line && word ? z == 2 && u == 5 ? ochre : spruce : birch;
		}
		if (u <= 12 && w <= bend + 1) {
			return d.cover; // la reliure
		}
		return Math.floorMod((int) Math.floor((a + 7.5) / 15), 2) == 0 ? oak : spruce;
	}

	// ------------------------------------------------------------------ la réserve interdite

	/** Une salle creusée : murs de livres et de pierre, plafond de dalles. */
	private void hollow(int u0, int w0, int u1, int w1) {
		fill(u0 - 1, LOWER - 1, w0 - 1, u1 + 1, -2, w1 + 1, (x, h, z) -> {
			int u = side * x;
			int w = half * z;
			boolean in = u >= u0 && u <= u1 && w >= w0 && w <= w1;
			if (in) {
				return h == LOWER - 1 ? Math.floorMod(x + z, 4) == 0 ? slate : tile : h == -2 ? deep : AIR;
			}
			if (get(x, h, z) == AIR || h < LOWER || h > -3) {
				return KEEP;
			}
			int t = u < u0 || u > u1 ? z : x;
			return Math.floorMod(t, 6) == 0 ? h == LOWER + 3 ? pearl : slate : h == LOWER || h == -3 ? dark : Math.floorMod(t, 6) == 3 && h == LOWER + 3 ? dark : books;
		});
	}

	private void reserve() {
		disc(0, 0, 16.4, LOWER - 1, -3, (x, h, z) -> {
			double r = Math.hypot(x, z);
			double a = Math.toDegrees(Math.atan2(z, x));
			if (r <= 15) {
				return h >= LOWER ? AIR : Math.abs(r - 7) < 0.6 || Math.abs(r - 13) < 0.6 ? slate : r < 4 ? ink : Math.floorMod((int) Math.floor(a / 15), 2) == 0 ? tile : deep;
			}
			double rib = Math.abs(a - Math.round(a / 22.5) * 22.5) * r * 0.01745;
			return h < LOWER ? KEEP : rib < 0.6 ? h == LOWER + 3 ? pearl : slate : h == LOWER || h == -3 ? dark : books;
		});
		for (int k = 0; k < 8; k++) { // huit piliers qui portent la salle ronde
			double a = Math.toRadians(22.5 + 45 * k);
			int x = (int) Math.round(Math.cos(a) * 10);
			int z = (int) Math.round(Math.sin(a) * 10);
			box(x - 1, LOWER, z - 1, x + 1, -3, z + 1, (px, h, pz) -> {
				boolean mid = px == x || pz == z;
				return h == LOWER || h == -3 ? slate : !mid ? AIR : h == LOWER + 3 && px != x ? pearl : deep;
			});
		}
		quarters(() -> {
			hollow(15, 0, 33, 2);
			hollow(34, 0, 47, 8);
			hollow(41, 9, 43, 36);
			hollow(22, 0, 25, 6); // une petite alcôve de chaque côté du couloir
		});
		for (int s = -1; s <= 1; s += 2) {
			turn(s, 1);
			hollow(0, 15, 2, 31);
		}
		disc(0, TREE, 10.4, LOWER - 1, -3, (x, h, z) -> {
			double r = Math.hypot(x, z - TREE);
			if (r <= 9.2) {
				return h < LOWER ? r > 6 ? moss : tile : AIR;
			}
			return h < LOWER || get(x, h, z) == AIR ? KEEP : Math.abs(bay(x, z - TREE, r)) < 0.6 ? h == LOWER + 3 ? pearl : bark : h == LOWER || h == -3 ? dark : books;
		});
		quarters(() -> {
			fill(0, LOWER, 13, 2, -4, 17, AIR); // les passages, à travers les anneaux de livres
			fill(13, LOWER, 0, 17, -4, 2, AIR);
			for (int u : new int[] { 18, 29 }) {
				put(u, -3, 0, dress.hung);
			}
			for (int w : new int[] { 13, 20, 27, 34 }) {
				put(42, -3, w, dress.hung);
			}
			for (int u = 35; u <= 47; u += 4) {
				put(u, -3, 4, dress.hung);
			}
			put(6, -3, 12, dress.hung);
			put(4, -3, 4, dress.hung);
			// la cage : des livres enchaînés
			for (int[] c : new int[][] { { 37, 7 }, { 45, 7 } }) {
				fill(c[0] - 1, LOWER, c[1], c[0] + 1, LOWER + 1, c[1] + 1, (x, h, z) -> h == LOWER ? slate : dress.cover);
				for (int h = LOWER + 2; h <= -3; h++) {
					put(c[0], h, c[1], chain);
				}
			}
			fill(24, LOWER, 5, 25, LOWER, 6, dress.cover2);
			put(24, LOWER + 1, 5, dress.candle);
		});
		fill(0, LOWER, 0, 0, LOWER, 0, slate);
		// le livre qu'on ne doit pas ouvrir, tenu par quatre chaînes
		box(-2, LOWER, -2, 2, LOWER, 2, slate);
		box(-2, LOWER + 1, -1, 2, LOWER + 1, 1, (x, h, z) -> x == 0 ? ink : at(x).cover);
		box(-1, LOWER + 2, 0, 1, LOWER + 2, 0, (x, h, z) -> x == 0 ? pearl : paper);
		for (int x = -2; x <= 2; x += 4) {
			for (int z = -2; z <= 2; z += 4) {
				box(x, LOWER + 1, z, x, -3, z, chain);
			}
		}
	}

	// ------------------------------------------------------------------ les salles d'à côté, à perte de vue

	/** Une case d'une salle lointaine : {@code s} en travers de l'allée (0 : son milieu), {@code far} le long, depuis le mur. */
	private byte hall(int x, int h, int z, int across, int far, int end) {
		int s = Math.floorMod(across + 6, 12) - 6;
		int a = Math.abs(s);
		boolean gate = Math.floorMod(far, 12) == 11;
		double arch = Math.hypot(s, Math.max(0, h - 7));
		if (h >= 15) {
			return h == 15 ? a == 6 ? at(x).metal : dark : a == 6 ? at(x).trim : AIR;
		}
		if (far >= end) {
			return arch < 3 ? ink : arch < 4.2 ? brown : dark; // au bout, le noir
		}
		if (gate && arch > 3.6) {
			return arch < 4.7 ? at(x).stone : h % 4 == 0 ? dark : at(x).plank;
		}
		if (a >= 5) {
			return shelf(x, h, z, far, 14);
		}
		if (arch > 5) {
			return dark;
		}
		if (s == 0 && Math.floorMod(far, 12) == 5 && h >= 9) {
			return h == 9 ? at(x).glow : h == 10 ? at(x).wood : chain;
		}
		return AIR;
	}

	private void beyond() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				int u = Math.abs(x);
				int w = Math.abs(z);
				if (u > WALL_X + 2 && w <= 58) {
					for (int h = 0; h <= 16; h++) {
						set(x, h, z, hall(x, h, z, z, u - WALL_X - 3, HX - WALL_X - 4));
					}
				} else if (w > WALL_Z + 2 && u <= 70 && !lodgeSide(x, z)) {
					for (int h = 0; h <= 16; h++) {
						set(x, h, z, hall(x, h, z, x, w - WALL_Z - 3, HZ - WALL_Z - 4));
					}
				}
			}
		}
		int[][] towers = { { 86, 0, 30 }, { 88, 26, 44 }, { 87, 50, 24 }, { 103, 13, 50 }, { 102, 38, 34 }, { 30, 64, 40 }, { 52, 62, 26 }, { 66, 78, 48 }, { 42, 79, 32 }, { 14, 66, 46 }, { 10, 80, 30 } };
		quarters(() -> {
			for (int[] t : towers) {
				if (half < 0 && t[0] < 24) {
					continue;
				}
				int top = Math.min(UP - 6, t[2] + (half < 0 ? 5 : 0) - (side < 0 ? 3 : 0));
				fill(t[0] - 2, 14, t[1] - 2, t[0] + 2, top, t[1] + 2, (x, h, z) -> {
					int a = Math.abs(side * x - t[0]);
					int b = Math.abs(half * z - t[1]);
					if (a < 2 && b < 2 && h < top) {
						return AIR;
					}
					if (a == 2 && b == 2) {
						return dress.wood;
					}
					return h == top || h % 6 == 0 ? dress.trim : h % 6 == 3 && (a == 0 || b == 0) && speck(x, h, z) < 0.6 ? dress.glow : books;
				});
				for (int k = 1; k <= 4; k++) { // un toit pointu
					int r = 3 - (k + 1) / 2;
					fill(t[0] - r, top + k, t[1] - r, t[0] + r, top + k, t[1] + r, dress.metal);
				}
				put(t[0], top + 5, t[1], gold);
			}
			bridge(88, 26, 103, 13, 27);
			bridge(87, 50, 88, 26, 21);
			bridge(30, 64, 52, 62, 22);
			bridge(52, 62, 66, 78, 24);
		});
	}

	/** Une passerelle lointaine entre deux tours, avec une lampe au milieu. */
	private void bridge(int u0, int w0, int u1, int w1, int h) {
		line(side * u0, h, half * w0, side * u1, h, half * w1, 0, dark);
		line(side * u0, h, half * (w0 + 1), side * u1, h, half * (w1 + 1), 0, dress.plank);
		put((u0 + u1) / 2, h - 1, (w0 + w1) / 2, dress.hung);
	}

	// ------------------------------------------------------------------ les murs du tour

	/** Le mur : une arcade tous les douze blocs, des livres entre deux, un œil-de-bœuf au-dessus. {@code out} : couche du dehors. */
	private byte wall(int x, int h, int z, int along, boolean out) {
		Dress d = at(x);
		int s = Math.floorMod(along + 6, 12) - 6;
		int a = Math.abs(s);
		double arch = Math.hypot(s, Math.max(0, h - 6));
		if (arch <= 4.2) {
			return h <= 1 ? !out ? AIR : h == 0 ? d.stone : d.trim : out && h > 1 ? pane : AIR;
		}
		if (arch <= 5.1 && a < 6) {
			return d.stone;
		}
		double eye = Math.hypot(s, h - 18.5);
		if (eye <= 3.3) {
			return AIR;
		}
		if (eye <= 4.3) {
			return d.metal;
		}
		if (h == 11 || h == 12 || h >= 25) {
			return h == 12 || h == 26 ? d.trim : d.wood;
		}
		return a == 6 ? h == 5 || h == 18 ? d.glow : d.wood : h > 12 ? shelf(x, h - 12, z, s, 99) : shelf(x, h, z, s == 5 ? 1 : 2, 99);
	}

	private void walls() {
		for (int h = 0; h <= 26; h++) {
			for (int z = -WALL_Z - 2; z <= WALL_Z + 2; z++) {
				for (int k = 1; k <= 2; k++) {
					set(WALL_X + k, h, z, wall(1, h, z, z, k == 2));
					set(-WALL_X - k, h, z, wall(-1, h, z, z, k == 2));
				}
			}
			for (int x = -WALL_X; x <= WALL_X; x++) {
				for (int k = 1; k <= 2; k++) {
					set(x, h, WALL_Z + k, wall(x, h, WALL_Z + k, x, k == 2));
					if (Math.abs(x) > 21) {
						set(x, h, -WALL_Z - k, wall(x, h, -WALL_Z - k, x, k == 2));
					}
				}
			}
		}
	}

	/** Le grand mur du nord : trois étages de livres, la baie de la loge, un fronton. */
	private void facade() {
		for (int x = -21; x <= 21; x++) {
			int u = Math.abs(x);
			Dress d = at(x);
			for (int h = 0; h <= 46; h++) {
				double top = 45 - u * 0.62;
				if (h > top) {
					continue;
				}
				boolean pier = u == 5 || u == 13 || u >= 20;
				byte b;
				if (h > top - 1.7) {
					b = gold;
				} else if (h >= LODGE + 9) { // le fronton : un livre ouvert dans un cercle
					double c = Math.hypot(u, h - 37);
					b = c < 4.6 ? u == 0 ? ink : h > 34 + u * 0.35 && h < 38.5 + u * 0.35 ? h % 2 == 0 && u < 4 ? brown : paper : d.cover : c < 5.6 ? gold : Math.floorMod(x + h, 5) == 0 ? d.trim : d.stone;
				} else if (h >= LODGE - 1) {
					b = u <= 14 && h >= LODGE - 1 && h <= LODGE + 6 ? u > 0 && u % 7 == 0 ? gold : pane : h == LODGE - 1 || h == LODGE + 8 ? d.trim : u % 5 == 0 ? d.wood : d.stone;
				} else {
					b = pier ? h % 8 == 4 ? d.glow : d.stone : h % 8 == 7 ? d.trim : h % 8 == 6 ? d.wood : shelf(x, h % 8, -51, u - 13, 99);
				}
				set(x, h, -WALL_Z - 1, b);
				set(x, h, -WALL_Z - 2, b == pane ? AIR : b);
				if (h < LODGE - (u <= 14 ? 1 : 0) && (pier || h == LODGE - 1 || h % 8 == 7 && u > 5)) {
					set(x, h, -WALL_Z, b); // les pilastres avancent
				}
			}
		}
	}

	// ------------------------------------------------------------------ la salle ronde

	/** Écart à la travée la plus proche, en blocs, et son numéro (0 : est, 4 : sud, 12 : nord). */
	private static double bay(double x, double z, double r) {
		double a = Math.toDegrees(Math.atan2(z, x));
		return Math.toRadians(a - Math.round(a / 22.5) * 22.5) * r;
	}

	private static int bayOf(double x, double z) {
		return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x)) / 22.5), 16);
	}

	private static boolean north(double x, double z) {
		return z < 0 && Math.abs(Math.toDegrees(Math.atan2(x, -z))) < 24;
	}

	private void rotunda() {
		tube(0, 0, 26.5, 28.6, 0, 26, (x, h, z) -> {
			double r = Math.hypot(x, z);
			double s = Math.abs(bay(x, z, r));
			int bay = bayOf(x, z);
			Dress d = at(x);
			if (h >= 22) {
				return h == 22 ? d.wood : h == 23 ? d.trim : h == 26 ? d.trim : Math.floorMod(x + z + h, 4) == 0 ? gold : d.stone; // l'entablement
			}
			int k = h % 8;
			boolean open = bay % 2 == 0;
			if (h >= 8 && north(x, z)) {
				return AIR; // la loge regarde par là
			}
			if (s > 4.6) {
				return k == 7 ? d.trim : k == 4 && r < 27.6 ? d.glow : d.wood; // les pilastres
			}
			if (open) {
				double arch = Math.hypot(s, Math.max(0, k - (h < 8 ? 3 : 2)));
				if (h < 8 ? arch <= 3.7 : arch <= 2.9 && k > 0) {
					return AIR;
				}
				return arch < 4.6 && k < 7 ? d.stone : k == 7 ? d.trim : d.plank;
			}
			return shelf(x, k, z, s < 0.6 && k == 4 ? 0 : 1, 7);
		});
	}

	private void columns() {
		for (int k = 0; k < 16; k++) {
			double a = Math.toRadians(11.25 + 22.5 * k);
			double cx = Math.cos(a) * 21.9;
			double cz = Math.sin(a) * 21.9;
			int high = north(cx, cz) ? 6 : 23;
			tube(Math.round(cx), Math.round(cz), -1, 1.2, 0, high, (x, h, z) -> {
				Dress d = at(x);
				int q = h % 8;
				return q == 0 || q == 7 ? d.trim : q == 6 ? gold : q == 3 ? marble : paper3;
			});
			if (high == 23) { // le chapiteau, et l'entablement jusqu'au tambour
				tube(Math.round(cx), Math.round(cz), -1, 2.3, 23, 23, (x, h, z) -> at(x).trim);
				line(cx, 24, cz, Math.cos(a) * 27, 24, Math.sin(a) * 27, 0.8, at((int) Math.round(cx)).wood);
			}
		}
	}

	/** Une coupole faite de pages : des nervures, des lignes d'écriture, des jours, et un grand œil en haut. */
	private void dome() {
		for (int x = -28; x <= 28; x++) {
			for (int z = -28; z <= 28; z++) {
				double r = Math.hypot(x, z);
				if (r > 28.4) {
					continue;
				}
				double turn = Math.toDegrees(Math.atan2(z, x)) - 11.25;
				double rib = Math.abs(Math.toRadians(turn - Math.round(turn / 22.5) * 22.5) * r);
				double wide = Math.toRadians(11.25) * r;
				Dress d = at(x);
				for (int h = 25; h <= 48; h++) {
					double e = Math.hypot(r / 28.4, (h - 25) / 21.5);
					if (e > 1 || e < 0.93) {
						continue;
					}
					if (r < 6.5) {
						continue;
					}
					if (r < 8) {
						set(x, h, z, r < 7.2 ? ochre : gold);
						continue;
					}
					double inner = Math.hypot((r - 0.75 * r / 28.4) / 28.4, (h - 25 - 0.75 * (h - 25) / 21.5) / 21.5);
					boolean outer = inner >= 0.93; // rien que l'on voie d'en dessous
					double from = wide - rib; // depuis le milieu du panneau
					boolean hole = from < wide * 0.46 && (h >= 29 && h <= 32 || h >= 36 && h <= 38);
					if (rib < 1.05) {
						set(x, h, z, outer ? d.metal : h % 6 == 0 ? gold : d.wood);
					} else if (!hole) {
						boolean word = (h == 27 || h == 34 || h == 40) && from < wide * 0.7;
						set(x, h, z, outer ? d.metal : word ? brown : h == 42 && rib < 2.2 ? ochre : paper3);
					}
				}
			}
		}
	}

	/** Au-dessus de la salle : une grande sphère de cercles dorés autour d'un petit soleil. */
	private void sphere() {
		int c = 30;
		ball(0, c, 0, 1.8, (x, h, z) -> ochre);
		for (int i = 0; i < 360; i += 3) {
			double t = Math.toRadians(i);
			double a = Math.cos(t);
			double b = Math.sin(t);
			set((int) Math.round(a * 7), c + (int) Math.round(b * 2.6), (int) Math.round(b * 6.5), gold);
			set((int) Math.round(a * 5.6), c + (int) Math.round(b * 5.6), 0, at(a < 0 ? -1 : 1).metal);
			set(0, c + (int) Math.round(b * 5.6), (int) Math.round(a * 5.6), at(b < 0 ? -1 : 1).metal);
		}
		for (int k = -7; k <= 7; k++) {
			set(k, 45, 0, post);
			set(0, 45, k, post);
		}
		box(0, c + 2, 0, 0, 44, 0, chain);
	}

	// ------------------------------------------------------------------ les rayonnages

	/** Un rang de livres, deux d'épaisseur, percé de passages. */
	private void row(int u0, int u1, int w0, int w1, int top, int... doors) {
		fill(u0, 0, w0, u1, top, w1, (x, h, z) -> {
			int u = side * x;
			for (int d : doors) {
				int a = Math.abs(u - d);
				if (a <= 1 && h <= 3) {
					return AIR;
				}
				if (a <= 2 && h <= 4) {
					return h == 4 && a == 0 ? dress.glow : dress.wood;
				}
			}
			return u == u0 || u == u1 ? h == top ? dress.trim : dress.wood : shelf(x, h, z, u - u0, top);
		});
	}

	private void stacks() {
		row(36, 50, 8, 9, 7, 47);
		row(36, 50, 16, 17, 7, 44);
		row(28, 50, 33, 34, 15, 31, 47);
		// le mur courbe derrière chaque livre perdu
		for (int u = 46; u <= 53; u++) {
			for (int w = 19; w <= 33; w++) {
				double r = Math.hypot(u - 46, w - 26);
				double a = Math.toDegrees(Math.atan2(w - 26, u - 46));
				if (r > 5 && r <= 6.4 && Math.abs(a) > 17 && Math.abs(a) < 72) {
					int t = (int) Math.round(a / 11);
					for (int h = 0; h <= 6; h++) {
						put(u, h, w, h == 6 ? dress.trim : Math.abs(a) < 26 || Math.abs(a) > 63 ? h == 3 ? dress.glow : dress.wood : shelf(side * u, h, half * w, t % 5 == 0 ? 1 : t, 6));
					}
				}
			}
		}
	}

	/** Le grand mur de livres devant chaque camp : une porte au milieu, deux de côté, une au fond. */
	private void screen() {
		fill(57, 0, 0, 58, 14, WALL_Z, (x, h, z) -> {
			int w = half * z;
			int gate = w <= 5 ? 4 : w >= 18 && w <= 26 ? 3 : w >= 43 && w <= 49 ? 2 : 0;
			int s = Math.abs(w - (w <= 5 ? 0 : w <= 26 ? 22 : 46));
			if (gate > 0) {
				double arch = Math.hypot(s, Math.max(0, h - 3));
				if (arch <= gate + 0.3) {
					return AIR;
				}
				if (arch <= gate + 1.3) {
					return dress.stone;
				}
			}
			return h == 14 ? dress.trim : h == 13 ? dress.wood : shelf(x, h, z, w - 12, 99);
		});
		// le paravent de l'allée : un catalogue géant, un tiroir par livre
		if (half > 0) {
			fill(52, 0, -6, 52, 7, 6, (x, h, z) -> {
				boolean edge = Math.abs(z) == 6 || h == 0 || h == 7;
				return edge ? dress.wood : Math.floorMod(z, 2) == 0 && h % 2 == 1 ? gold : h % 2 == 0 ? dress.plank : spruce;
			});
			fill(51, 0, -6, 51, 7, 6, (x, h, z) -> h == 7 ? dress.trim : Math.abs(z) == 6 ? h == 4 ? dress.glow : dress.wood : shelf(x, h, z, z + 1, 99));
			fill(51, 8, -1, 52, 9, 1, (x, h, z) -> h == 9 ? dress.glow : gold);
		}
	}

	private void mobile() {
		for (int[] m : MOBILE) {
			for (int k = 1; k <= 2; k++) {
				int w0 = m[k];
				fill(m[0], 0, w0, m[0] + 1, MOBILE_HEIGHT - 1, w0 + 5, (x, h, z) -> {
					int t = half * z - w0;
					return h == MOBILE_HEIGHT - 1 ? dress.metal : t == 0 || t == 5 ? h == 2 ? gold : dress.wood : h == 0 ? slate : books;
				});
			}
		}
	}

	// ------------------------------------------------------------------ passerelles et hauts ponts

	private void plank(int l, int x, int z) {
		deck[l][x + HX][z + HZ] = 1;
	}

	private void planks(int l, int u0, int w0, int u1, int w1) {
		for (int u = u0; u <= u1; u++) {
			for (int w = w0; w <= w1; w++) {
				plank(l, side * u, half * w);
			}
		}
	}

	private void slant(int l, double u0, double w0, double u1, double w1, double wide) {
		double dx = u1 - u0;
		double dz = w1 - w0;
		for (int u = 0; u <= 60; u++) {
			for (int w = 0; w <= 50; w++) {
				double t = Math.clamp(((u - u0) * dx + (w - w0) * dz) / (dx * dx + dz * dz), 0, 1);
				if (Math.hypot(u - u0 - dx * t, w - w0 - dz * t) <= wide) {
					plank(l, side * u, half * w);
				}
			}
		}
	}

	private void floors() {
		for (int u = 0; u <= 27; u++) {
			for (int w = 0; w <= 27; w++) {
				double r = Math.hypot(u, w);
				if (r > 20.6 && r <= 26.5) {
					plank(0, side * u, half * w);
					if (!north(u, half * w)) {
						plank(1, side * u, half * w);
					}
				}
			}
		}
		planks(0, 25, 7, 58, 10); // par-dessus le premier rang, jusqu'au balcon du camp
		planks(0, 59, 0, 62, 37);
		planks(0, 41, 0, 43, 7); // le pont de l'allée
		planks(0, 38, 10, 40, 18);
		planks(0, 35, 15, 51, 18);
		planks(0, 36, 18, 38, 31);
		planks(0, 28, 30, 51, 32);
		planks(0, 39, 32, 43, 36);
		slant(0, 18, 18, 29, 31, 1.7);
		planks(1, 27, 32, 51, 35);
		planks(1, 39, 35, 43, 36);
		planks(1, half > 0 ? 6 : 13, 33, 28, 35);
		if (half > 0) {
			planks(0, 0, 26, 2, 33);
			planks(1, 0, 26, 1, 33);
			for (int u = 0; u <= 9; u++) {
				for (int w = TREE - 9; w <= TREE + 9; w++) {
					double r = Math.hypot(u, w - TREE);
					if (r > 5.6 && r <= 8.6) {
						plank(0, side * u, w);
						if (w <= TREE + 2) {
							plank(1, side * u, w);
						}
					}
				}
			}
		} else {
			slant(1, 14, 34, 12.5, 23, 1.7);
		}
	}

	private boolean on(int l, int x, int z) {
		return Math.abs(x) < HX && Math.abs(z) < HZ && deck[l][x + HX][z + HZ] == 1;
	}

	private void build(int l) {
		int h = l == 0 ? UPPER : HIGH;
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				if (!on(l, x, z)) {
					continue;
				}
				Dress d = at(x);
				boolean edge = !on(l, x + 1, z) || !on(l, x - 1, z) || !on(l, x, z + 1) || !on(l, x, z - 1);
				set(x, h - 1, z, edge ? d.trim : Math.floorMod(x + Math.abs(Math.floorMod(z, 6) - 3), 4) < 2 ? d.plank : oak);
				box(x, h, z, x, h + 3, z, AIR);
				if (!edge && Math.floorMod(Math.abs(x), 5) == 2 && Math.floorMod(Math.abs(z), 5) == 4 && air(x, h - 2, z) && air(x, h - 3, z)) {
					set(x, h - 2, z, d.hung);
				}
			}
		}
	}

	private void rails(int l) {
		int h = l == 0 ? UPPER : HIGH;
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				if (deck[l][x + HX][z + HZ] != 0 || !air(x, h, z) || Math.hypot(x, z - TREE) < 5.7 || Math.hypot(Math.abs(x) - TOWER_U, Math.abs(z) - TOWER_W) < 5.5) {
					continue;
				}
				boolean near = false;
				for (int k = 0; k < 9 && !near; k++) {
					near = on(l, x + k / 3 - 1, z + k % 3 - 1);
				}
				if (near) {
					add(x, h - 1, z, at(x).trim);
					set(x, h, z, fence);
					if (Math.floorMod(Math.abs(x) * 3 + Math.abs(z) * 4, 23) == 0) {
						add(x, h + 1, z, at(x).lantern);
					}
				}
			}
		}
	}

	/** Une échelle contre chaque rang : le chemin court pour monter. */
	private void ladders() {
		for (int[] s : new int[][] { { 49, 10, 9 }, { 42, 15, 16 } }) {
			boolean out = s[1] > s[2];
			for (int h = 0; h < UPPER; h++) {
				put(s[0], h, s[1], ladder(out));
				if (!full[see(s[0], h, s[2])]) {
					put(s[0], h, s[2], dress.wood);
				}
			}
			deck[0][side * s[0] + HX][half * s[1] + HZ] = 2;
		}
	}

	/** Une marche dont les pieds sont à {@code steps} demi-blocs. */
	private void tread(int x, int steps, int z, byte block, byte top) {
		int h = Math.floorDiv(steps, 2);
		set(x, h - 1, z, block);
		if ((steps & 1) == 1) {
			set(x, h, z, top);
		}
	}

	/** Une tour en colimaçon, de la réserve aux hauts ponts : un tour par étage. */
	private void tower() {
		for (int a = -6; a <= 6; a++) {
			for (int b = -6; b <= 6; b++) {
				double r = Math.hypot(a, b);
				int u = TOWER_U + a;
				int w = TOWER_W + b;
				double turn = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(b, a)) + 90), 360L) / 360.0;
				if (r <= 1.3) {
					int face = r > 0.5 ? a + b : 0; // une lampe tous les quatre blocs, tournée vers les marches
					fill(u, LOWER, w, u, 21, w, (x, h, z) -> face == (Math.floorMod(h, 8) == 3 ? 1 : -1) && Math.floorMod(h, 4) == 3 ? dress.glow : dress.wood);
					fill(u, 22, w, u, 22, w, dress.trim);
				} else if (r <= 4.3) {
					fill(u, LOWER, w, u, 23, w, AIR);
					for (int n = 0; n < 3; n++) {
						int steps = (int) Math.floor((LOWER + 8 * n + 8 * turn) * 2);
						if (n == 0) {
							fill(u, LOWER - 1, w, u, Math.floorDiv(steps, 2) - 1, w, deep);
						}
						tread(side * u, steps, half * w, Math.floorMod(steps, 4) < 2 ? dress.plank : spruce, dress.slab);
					}
					if (turn < 0.25) {
						put(u, HIGH - 1, w, dress.plank);
					}
				} else if (r <= 5.5) {
					double deg = Math.toDegrees(Math.atan2(b, a));
					double rib = Math.abs(deg - Math.round(deg / 45) * 45) * r * 0.01745;
					for (int h = -2; h <= 21; h++) {
						double over = h - (8 * turn + (h >= 8 ? h >= 16 ? 16 : 8 : 0));
						boolean window = rib > 1.1 && h >= 0 && (over >= 1 && over < 3.6 || h >= 18 && h <= 20);
						put(u, h, w, window ? AIR : h % 8 == 7 ? dress.trim : rib < 0.8 ? dress.wood : h < 0 ? deep : books);
					}
					put(u, 22, w, dress.trim);
				}
			}
		}
		for (int h : new int[] { LOWER, 0, UPPER, HIGH }) { // les portes
			fill(h == LOWER ? TOWER_U : TOWER_U - 2, h, TOWER_W - 6, TOWER_U + 2, h + 3, TOWER_W - 5, AIR);
			fill(h == LOWER ? TOWER_U : TOWER_U - 1, h, TOWER_W - 4, TOWER_U + 1, h + 2, TOWER_W - 4, (x, y, z) -> hard[get(x, y, z)] && y > h ? AIR : KEEP);
		}
		cone(side * TOWER_U, half * TOWER_W, 6.4, 23, 9, (x, h, z) -> h % 3 == 0 ? dress.trim : dress.metal);
		put(TOWER_U, 33, TOWER_W, gold);
	}

	// ------------------------------------------------------------------ l'arbre

	/** L'arbre a poussé à travers les étages ; deux rampes jumelles montent autour du tronc, du sud au nord. */
	private void tree() {
		for (int x = -7; x <= 7; x++) {
			for (int b = -7; b <= 7; b++) {
				int z = TREE + b;
				double r = Math.hypot(x, b);
				if (r <= 2.6 || r > 5.6) {
					continue;
				}
				double turn = Math.atan2(Math.abs(x), b) / Math.PI;
				box(x, LOWER, z, x, HIGH + 3, z, AIR);
				for (int n = 0; n < 3; n++) {
					int steps = (int) Math.floor((LOWER + 8 * n + 8 * turn) * 2 + 0.01);
					if (n == 0) {
						box(x, LOWER - 1, z, x, Math.floorDiv(steps, 2) - 1, z, (px, h, pz) -> noise(px, h, pz, 2.4, 65) > 0.62 ? moss : bark);
					}
					tread(x, steps, z, r > 4.7 ? bark : oak, oakSlab);
				}
			}
		}
		for (int h = LOWER; h <= 34; h++) {
			double thick = 2.5 - Math.max(0, h - 20) * 0.1;
			disc(0, TREE, thick, h, h, (x, y, z) -> noise(x * 2, y * 0.6, z * 2, 3, 61) > 0.8 ? post : bark);
		}
		for (int k = 0; k < 9; k++) { // les branches et leur feuillage
			double a = Math.toRadians(k * 40 + 20);
			double far = 7 + 4 * speck(k, 62, 1);
			double x = Math.sin(a) * far;
			double z = TREE + Math.cos(a) * Math.min(far, 9);
			double h = 24 + 7 * speck(k, 62, 2);
			line(0, 19 + k % 3, TREE, x, h, z, 0.8, bark);
			crown(x, h + 1, z, 4.6);
		}
		crown(0, 35, TREE, 6.4);
	}

	private void crown(double cx, double ch, double cz, double r) {
		ball(cx, ch, cz, r, (x, h, z) -> {
			double d = Math.hypot(Math.hypot(x - cx, z - cz), (h - ch) * 1.4) / r + (noise(x, h, z, 3, 63) - 0.5) * 0.5;
			return d > 1 || !air(x, h, z) || h < HIGH + 4 ? KEEP : speck(x, h, z) < 0.03 ? ochre : noise(x, h, z, 4, 64) > 0.56 ? bloom : leaf;
		});
	}

	/** Mousses, buissons, bancs : on lit dehors, à l'intérieur. */
	private void garden() {
		for (int x = -26; x <= 26; x++) {
			for (int z = 29; z <= WALL_Z; z++) {
				int u = Math.abs(x);
				if (get(x, -1, z) != moss || !air(x, 0, z) || !air(x, 1, z)) {
					continue;
				}
				double r = speck(u, 71, z);
				double n = noise(u, z, 6, 72);
				set(x, 0, z, n > 0.62 && r < 0.5 ? bush : r < 0.3 ? grass : r < 0.42 ? fern : r < 0.55 ? mossCarpet : AIR);
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s, 1);
			for (int[] b : new int[][] { { 13, 33 }, { 13, 46 }, { 21, 45 } }) { // un banc, une lampe
				fill(b[0], 0, b[1], b[0] + 2, 0, b[1], step(stair, SOUTH));
				put(b[0] + 3, 0, b[1], fence);
				put(b[0] + 3, 1, b[1], fence);
				put(b[0] + 3, 2, b[1], dress.lantern);
			}
			for (int[] b : new int[][] { { 6, 34 }, { 7, 35 }, { 6, 44 }, { 7, 43 } }) { // les grosses racines
				put(b[0], 0, b[1], bark);
			}
			for (int w = TREE - 4; w <= TREE + 3; w++) { // le bord du trou
				int u = (int) Math.ceil(Math.sqrt(5.6 * 5.6 - (w - TREE) * (w - TREE)));
				add(side * u + (u * u + (w - TREE) * (w - TREE) <= 5.6 * 5.6 ? side : 0), 0, w, fence);
			}
		}
	}

	// ------------------------------------------------------------------ poutres, lampes, meubles

	private void beams() {
		for (int[] p : new int[][] { { 36, 17 }, { 50, 17 }, { 50, 36 }, { 33, 36 }, { 64, 17 }, { 64, 36 } }) {
			fill(p[0], 0, p[1], p[0], 25, p[1], (x, h, z) -> h == 5 || h == 13 ? dress.glow : dress.wood);
			for (int k = 1; k <= 3; k++) { // des bras qui s'écartent sous les poutres
				for (int s = -1; s <= 1; s += 2) {
					if (p[0] < 64) {
						add(side * (p[0] + s * k), 20 + k, half * p[1], dress.wood);
					}
					add(side * p[0], 20 + k, half * (p[1] + s * k), dress.wood);
				}
			}
		}
		for (int w : new int[] { 17, 36 }) {
			fill(w == 17 ? 23 : 21, 24, w, WALL_X, 25, w, (x, h, z) -> Math.hypot(x, z) < 28 || !air(x, h, z) ? KEEP : h == 24 ? dress.wood : dress.trim);
		}
		for (int u : new int[] { 33, 50, 64 }) {
			fill(u, 24, 0, u, 25, WALL_Z, (x, h, z) -> !air(x, h, z) ? KEEP : h == 24 ? dress.wood : dress.trim);
		}
		for (int[] p : new int[][] { { 33, 0 }, { 50, 0 }, { 64, 0 }, { 33, 25 }, { 50, 25 }, { 64, 25 }, { 54, 17 }, { 43, 17 }, { 54, 34 }, { 64, 8 }, { 50, 8 } }) {
			lustre(p[0], p[1], p[1] == 0 || p[0] >= 54 ? 13 : 15);
		}
	}

	/** Un lustre : une couronne de bois, une lampe à chaque bout. */
	private void lustre(int u, int w, int h) {
		for (int y = h + 1; y < 24; y++) {
			put(u, y, w, chain);
		}
		put(u, h, w, dress.glow);
		for (int k = -2; k <= 2; k++) {
			for (int j = -2; j <= 2; j++) {
				if (Math.abs(k) + Math.abs(j) == 2) {
					put(u + k, h, w + j, dress.trim);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			put(u + s, h, w, dress.wood);
			put(u, h, w + s, dress.wood);
			put(u + 2 * s, h - 1, w, dress.hung);
			put(u, h - 1, w + 2 * s, dress.hung);
		}
	}

	/** Un bureau de copiste : une table, sa chaise, une bougie, un livre. */
	private void desk(int u, int w) {
		put(u, 0, w, dress.wood);
		put(u + 1, 0, w, table);
		put(u + 2, 0, w, dress.wood);
		put(u, 1, w, dress.candle);
		put(u + 1, 1, w, sheet);
		put(u + 1, 0, w + 1, step(dress.stair, SOUTH));
	}

	/** Une grosse boule sur son pied, un axe d'or : la terre au nord, le ciel et ses étoiles au sud. */
	private void globe(int u, int w) {
		int x0 = side * u;
		int z0 = half * w;
		box(x0 - 1, 0, z0 - 1, x0 + 1, 0, z0 + 1, dress.trim);
		set(x0, 0, z0, gold);
		ball(x0, 4, z0, 2.9, (x, h, z) -> {
			double r = speck(side * x, h, half * z);
			return half < 0 ? noise(side * x, h, z, 2.8, 81) > 0.55 ? r < 0.3 ? green : moss : dress.cover2 : r < 0.1 ? ochre : dress.cover;
		});
		set(x0, 7, z0, gold);
		set(x0, 1, z0, gold);
	}

	private void nooks() {
		globe(28, 25);
		desk(39, 24);
		desk(39, 28);
		desk(37, 13);
		desk(29, 46);
		desk(29, 42);
		tome(48, 0, 37, 3, 4, dress.cover);
		tome(48, 3, 38, 3, 3, dress.cover2);
		tome(34, 0, 47, 4, 3, green);
		tome(35, 3, 47, 3, 3, dress.cover);
		tome(24, 0, 18, 3, 2, dress.cover2);
		for (int[] b : new int[][] { { 50, 41 }, { 50, 45 }, { 52, 48 } }) { // des bancs de lecture au fond
			fill(b[0], 0, b[1], b[0] + 2, 0, b[1], step(dress.stair, SOUTH));
		}
		for (int[] l : new int[][] { { 35, 29 }, { 54, 34 }, { 54, 27 }, { 30, 36 }, { 47, 47 }, { 35, 6 }, { 48, 6 }, { 25, 40 } }) { // des lampadaires
			put(l[0], 0, l[1], dress.trim);
			put(l[0], 1, l[1], fence);
			put(l[0], 2, l[1], fence);
			put(l[0], 3, l[1], dress.lantern);
		}
		// le pupitre près de chaque titre, juste hors de la salle
		put(17, 0, 11, dress.trim);
		put(17, 1, 11, step(dress.stair, EAST));
		put(17, 0, 10, dress.wood);
		put(17, 1, 10, dress.candle);
		// l'arche du pont, au-dessus de l'allée
		for (int w = 5; w <= 7; w++) {
			fill(41, w == 7 ? 4 : w == 6 ? 5 : 6, w, 43, 6, w, (x, h, z) -> air(x, h, z) ? dress.stone : KEEP);
		}
		// des feuilles tombées partout
		for (int u = 20; u <= 56; u++) {
			for (int w = 3; w <= WALL_Z - 1; w++) {
				if (speck(u, 83, w * half) < 0.02 && air(side * u, 0, half * w) && full[see(u, -1, w)] && see(u, -1, w) != moss) {
					put(u, 0, w, sheet);
				}
			}
		}
	}

	// ------------------------------------------------------------------ les camps

	private void camp() {
		// l'escalier du balcon
		for (int w = 38; w <= 45; w++) {
			int h = 45 - w;
			fill(59, 0, w, 62, h, w, (x, y, z) -> y < h ? dress.stone : step(dress.stair, NORTH));
			fill(63, 0, w, 63, h, w, dress.stone);
			put(63, h, w, dress.trim);
			put(63, h + 1, w, fence);
		}
		for (int u = 59; u <= 62; u++) { // le balcon s'ouvre sur l'escalier
			for (int k = 0; k < 4; k++) {
				put(u, UPPER + k, 38, AIR);
			}
			put(u, 7, 38, step(dress.stair, NORTH));
		}
		for (int w : new int[] { 6, 13, 28, 35 }) { // les piliers du balcon
			fill(62, 0, w, 62, 6, w, (x, h, z) -> h == 3 ? dress.glow : dress.wood);
		}
		// des bannières sur le mur de livres, au-dessus du balcon
		for (int w : new int[] { 14, 28, 40 }) {
			fill(59, 9, w, 59, 13, w + 2, (x, h, z) -> h == 13 ? dress.trim : half * z == w + 1 ? h == 11 ? gold : dress.cloth2 : dress.cloth);
		}
		// l'âtre, au milieu du mur du fond
		fill(73, 0, 0, 76, 26, 6, (x, h, z) -> {
			int u = side * x;
			int w = Math.abs(z);
			int wide = h < 7 ? 6 : h < 12 ? 5 - (h - 7) / 2 : 3;
			if (w > wide || u < (h < 7 ? 73 : 74)) {
				return h < 12 ? KEEP : u >= 75 ? dress.stone : KEEP;
			}
			if (h <= 4 && w <= 3 - Math.max(0, h - 3)) {
				return u == 76 ? dress.stone : h == 0 && u >= 74 ? u == 75 ? dress.glow : dress.wood : h == 1 && u == 75 && w <= 1 ? dress.glow : AIR;
			}
			return h == 6 ? dress.trim : h == 5 && w == 0 ? gold : dress.stone;
		});
		for (int h = 9; h <= 17; h++) { // un livre ouvert au-dessus du feu
			for (int w = 0; w <= 5; w++) {
				double top = 15.4 + Math.sin(Math.min(1, w / 5.0) * Math.PI) * 1.2;
				if (h < top && h > top - 6) {
					put(73, h, w, w == 0 ? gold : w == 5 || h < top - 5 ? dress.cover : (h & 1) == 0 && w < 5 && w > 1 ? brown : paper);
					put(74, h, w, dress.cover);
				}
			}
		}
		// une longue table, des bancs, des piles de livres, des bougies
		for (int w = 11; w <= 19; w++) {
			put(71, 0, w, w == 11 || w == 19 || w == 15 ? dress.wood : table);
			put(72, 0, w, w == 15 ? dress.wood : table);
			if (w % 4 == 1) {
				put(71, 1, w, dress.candle);
			} else if (w % 4 == 3) {
				put(72, 1, w, sheet);
			}
			put(74, 0, w, step(dress.stair, EAST));
		}
		tome(66, 0, 40, 6, 5, dress.cover);
		tome(67, 3, 41, 5, 4, dress.cover2);
		tome(66, 6, 40, 5, 5, green);
		tome(68, 9, 41, 3, 4, dress.cover);
		put(69, 12, 42, dress.lantern);
		tome(71, 0, 25, 3, 4, dress.cover2);
		tome(71, 3, 26, 3, 3, dress.cover);
		for (int[] l : new int[][] { { 65, 37 }, { 73, 36 }, { 72, 47 }, { 73, 22 }, { 72, 8 }, { 64, 48 } }) {
			put(l[0], 0, l[1], dress.trim);
			put(l[0], 1, l[1], dress.wood);
			put(l[0], 2, l[1], dress.glow);
			put(l[0], 3, l[1], dress.trim);
		}
	}

	// ------------------------------------------------------------------ la cascade de feuilles

	private byte page(int x, int h, int z) {
		double r = speck(x, h, z);
		return r < 0.4 ? paper : r < 0.75 ? paper2 : r < 0.95 ? paper3 : birch;
	}

	/** Un livre énorme s'est ouvert sous la loge et ne se vide jamais. */
	private void cascade() {
		for (int x = -9; x <= 9; x++) {
			int u = Math.abs(x);
			for (int z = -50; z <= -45; z++) { // le livre, penché vers la salle
				int h = 15 + (int) Math.round(u * 0.55 - (z + 50) * 0.35);
				set(x, h - 1, z, at(x).cover);
				set(x, h, z, u == 0 ? gold : u == 9 ? at(x).cover : page(x, h, z));
				if (u < 8 && z < -46) {
					set(x, h + 1, z, u == 0 ? AIR : (z & 1) == 0 && u > 1 ? brown : page(x, h + 1, z));
				}
			}
			for (int h = 9; h < 15; h++) { // deux consoles le portent
				if (u >= 6 && u <= 7) {
					box(x, h, -50, x, h, -50 + (h - 9) * 4 / 5, at(x).wood);
				}
			}
		}
		for (int h = 0; h <= 16; h++) { // la chute
			for (int x = -4; x <= 4; x++) {
				double wide = 2.4 + (16 - h) * 0.08 + noise(x, h, 1, 3, 91);
				if (Math.abs(x) <= wide) {
					int z = -46 + (int) Math.round(Math.sqrt(16 - h) * 0.5);
					set(x, h, z, page(x, h, z));
					set(x, h, z - 1, page(x, h, z - 1));
				}
			}
		}
		for (int x = -11; x <= 11; x++) { // le tas, où l'on grimpe
			for (int z = -49; z <= -33; z++) {
				double d = Math.hypot(x / 10.0, (z + 45) / 11.0);
				int steps = (int) Math.round((1 - d) * 11 + (noise(x, z, 4, 92) - 0.5) * 2);
				for (int h = 0; h < Math.floorDiv(steps, 2); h++) {
					add(x, h, z, page(x, h, z));
				}
				if (steps > 0 && (steps & 1) == 1) {
					add(x, steps / 2, z, paperSlab);
				} else if (steps <= 0 && d < 1.6 && speck(x, 93, z) < 0.4 && full[get(x, -1, z)]) {
					add(x, 0, z, sheet);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) { // les copistes tentent de suivre
			turn(s, -1);
			for (int u : new int[] { 14, 19 }) {
				for (int w : new int[] { 31, 36, 41, 46 }) {
					desk(u, w);
				}
			}
			put(9, 0, 30, dress.trim);
			put(9, 1, 30, dress.glow);
			put(9, 2, 30, dress.trim);
			tome(23, 0, 44, 3, 4, dress.cover);
			for (int k = 0; k < 14; k++) { // des feuilles en l'air, retenues par leurs fils
				int u = 3 + (int) (speck(k, 94, s) * 15);
				int w = 31 + (int) (speck(k, 95, s) * 14);
				int h = 11 + (int) (speck(k, 96, s) * 9);
				if (air(s * u, h, -w) && h > 12) {
					put(u, h, w, paperSlab);
					loose.add(feet(s * u, h, -w));
				}
			}
		}
	}

	// ------------------------------------------------------------------ la loge

	private void lodgeRoom() {
		int f = LODGE;
		int back = LODGE_Z - 13;
		for (int x = -18; x <= 18; x++) {
			turn(x < 0 ? -1 : 1, 1);
			int u = Math.abs(x);
			for (int z = back; z <= -WALL_Z - 2; z++) {
				boolean rim = u == 18 || z == back;
				double r = Math.hypot(x, z - LODGE_Z);
				if (rim) {
					box(x, 0, z, x, f - 2, z, (px, h, pz) -> h % 8 == 7 ? dress.trim : dress.stone);
				}
				set(x, f - 2, z, dark);
				if (z == -WALL_Z - 2) {
					set(x, f - 1, z, u <= 14 ? pane : dress.trim);
					continue;
				}
				set(x, f - 1, z, r < 1.2 ? ochre : r < 2.6 ? gold : r < 6.4 ? r < 5.4 ? dress.cloth : dress.cloth2 : u % 6 == 0 || Math.floorMod(z, 6) == 0 ? dress.trim : Math.floorMod(x + z, 2) == 0 ? dress.plank : oak);
				int roof = f + 8 + (u < 6 ? 1 : 0);
				for (int h = f; h <= roof; h++) {
					if (rim) {
						set(x, h, z, h == roof ? dress.trim : shelf(x, h - f, z, u == 18 ? z : x, 99));
					} else {
						set(x, h, z, h == roof ? u % 6 == 0 || Math.floorMod(z, 6) == 0 ? dress.wood : speck(u, 101, z) < 0.09 ? dress.glow : birch : AIR);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s, -1);
			for (int w : new int[] { 57, 63, 69, 75 }) { // des fauteuils entre des lampes
				put(17, f, w, dress.wood);
				put(17, f + 1, w, dress.glow);
				put(17, f + 2, w, dress.trim);
				put(17, f, w + 2, step(dress.stair, EAST));
				put(17, f, w + 3, step(dress.stair, EAST));
			}
			for (int u : new int[] { 5, 12 }) {
				for (int w : new int[] { 59, 73 }) {
					put(u, f + 7, w, chain);
					put(u, f + 6, w, dress.hung);
				}
			}
			for (int u = 6; u <= 9; u++) { // la table des cartes
				put(u, f, 76, u == 6 || u == 9 ? dress.wood : table);
				put(u, f + 1, 76, u == 6 ? dress.candle : u == 8 ? sheet : AIR);
			}
			tome(12, f, 75, 3, 3, dress.cover);
			fill(1, f + 2, 78, 4, f + 6, 78, (x, h, z) -> h == f + 2 || side * x == 4 ? dress.cover : (h & 1) == 0 && side * x > 1 ? brown : paper); // un livre ouvert au mur
			for (int u = 1; u <= 13; u++) { // une marche devant la baie
				if (u % 7 != 0) {
					put(u, f, 53, dress.slab);
				}
			}
		}
		box(0, f + 2, back + 1, 0, f + 6, back + 1, gold);
	}

	// ------------------------------------------------------------------ finitions

	private void clearPlaces() {
		disc(0, 0, STAGE + 0.6, 0, STAGE_HEIGHT, (x, h, z) -> AIR);
		for (int s = -1; s <= 1; s += 2) {
			disc(s * 66, 0, 4.5, 0, 4, (x, h, z) -> AIR);
		}
		for (BlockPos p : LOST) {
			disc(p.getX(), p.getZ(), 4.3, 0, 4, (x, h, z) -> AIR);
		}
		for (BlockPos p : spawns) {
			carve(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, 4, p.getZ() + 1);
		}
	}

	private boolean kept(int x, int h, int z) {
		if (Math.hypot(x, z) < STAGE + 1 && h <= STAGE_HEIGHT || Math.hypot(Math.abs(x) - 66, z) < 5) {
			return true;
		}
		return h < 6 && (LOST.stream().anyMatch(p -> Math.hypot(x - p.getX(), z - p.getZ()) < 4.6) || spawns.stream().anyMatch(p -> Math.abs(x - p.getX()) < 2 && Math.abs(z - p.getZ()) < 2));
	}

	/** Une lumière invisible tous les six blocs, à chaque étage : on voit où l'on se bat. */
	private void lights() {
		int[][] near = { { 0, 0 }, { 1, 0 }, { 0, 1 }, { -1, 0 }, { 0, -1 }, { 2, 0 }, { 0, 2 }, { -2, 0 }, { 0, -2 }, { 2, 2 }, { -2, -2 } };
		for (int k = 0; k < 24; k++) { // sous la coupole, une lumière qui tombe
			double a = Math.toRadians(15 * k);
			double r = k % 2 == 0 ? 21 : 13;
			int x = (int) Math.round(Math.cos(a) * r);
			int z = (int) Math.round(Math.sin(a) * r);
			int h = k % 2 == 0 ? 31 : 39;
			if (air(x, h, z)) {
				set(x, h, z, light);
				loose.add(feet(x, h, z));
			}
		}
		for (int x = -72; x <= 72; x += 6) {
			for (int z = -48; z <= 48; z += 6) {
				for (int h : new int[] { LOWER + 3, 3, UPPER + 3, HIGH + 3 }) {
					for (int[] n : near) {
						if (air(x + n[0], h, z + n[1]) && !kept(x + n[0], h, z + n[1]) && piece(x + n[0], FLOOR + h, z + n[1]) < 0) {
							set(x + n[0], h, z + n[1], light);
							loose.add(feet(x + n[0], h, z + n[1]));
							break;
						}
					}
				}
			}
		}
	}

	/** Bouche les petits trous d'où l'on ne pourrait pas ressortir en sautant. */
	private void fillPits() {
		int[][] sides = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
		for (int h = -DEPTH; h < UP - 2; h++) {
			for (int x = -WALL_X - 1; x <= WALL_X + 1; x++) {
				for (int z = -WALL_Z - 1; z <= WALL_Z + 1; z++) {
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
