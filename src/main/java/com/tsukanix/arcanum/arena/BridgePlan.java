package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Le Pont des titans : un pont démesuré au-dessus d'une mer de nuages, bâti par des géants, réparé par des gens minuscules. Une géante
 * de pierre, assise dans le vide au nord, porte la place du milieu sur ses genoux et dans ses mains.
 *
 * <p>D'un camp à l'autre, six chemins : le tablier ; la corniche du sud, à +9, qui contourne la place ; la galerie du nord, à -6 ; les
 * salles de service, à -11, sous le tablier et sous la place ; l'échafaudage sur la poitrine de la géante ; et tout en haut, à +17,
 * les chaînes tendues entre les tours, les pylônes et ses épaules. Terrain en miroir : on ne dessine qu'une moitié ({@code u >= 0}),
 * deux fois ; seules les matières changent (brique, cuivre et braises à l'ouest, ardoise, cuivre vert et feux d'âme à l'est).
 *
 * <p>Pendant le raid, le bras de la géante se pose contre la place et devient un chemin ({@link ArenaFalls}, morceau 0, caché au
 * départ). Le boss apporte sa propre tête : le plan du raid ({@link #forRaid}) n'a pas celle du décor.
 */
public final class BridgePlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon de la place, plate et libre ; le pont lui-même a {@link #WIDE} de demi-largeur. */
	public static final int STAGE = 20;
	public static final int STAGE_HEIGHT = 20;
	public static final int WIDE = 9;
	/** Le chemin sur le bras : le bord de la place, le coude, l'épaule, la nuque (pieds). Un sceau à chaque étape, sauf la première. */
	public static final List<BlockPos> CLIMB = List.of(new BlockPos(-6, FLOOR, -18), new BlockPos(-26, FLOOR + 8, -28), new BlockPos(-12, FLOOR + 15, -43),
		new BlockPos(11, FLOOR + 17, -46));
	/** La tête, levée puis penchée sur la place (pieds du modèle). */
	public static final BlockPos HEAD = new BlockPos(0, FLOOR + 12, -34);
	public static final BlockPos LEAN = new BlockPos(0, FLOOR, -17);
	/** Les deux dernières chaînes, une de chaque côté (pieds). */
	public static final List<BlockPos> CHAINS = List.of(new BlockPos(-16, FLOOR, 6), new BlockPos(16, FLOOR, 6));
	/** Où avancer sous les éboulis, puis les deux treuils à défendre (pieds). */
	public static final List<BlockPos> CROSSING = List.of(new BlockPos(-58, FLOOR, 0), new BlockPos(-40, FLOOR, 4), new BlockPos(-24, FLOOR, -4), new BlockPos(24, FLOOR, 4),
		new BlockPos(40, FLOOR, -4));
	public static final List<BlockPos> WINCHES = List.of(new BlockPos(-12, FLOOR, 10), new BlockPos(12, FLOOR, 10));

	/** Hauteur des pieds : salles de service, galerie du nord, corniche du sud, chaînes et hourds. */
	static final int SERVICE = -11;
	static final int GALLERY = -6;
	static final int CORNICE = 9;
	static final int HIGH = 17;
	/** Hauteur des pieds sur les genoux de la géante. */
	static final int LAP = -15;

	private static final int DEPTH = 56;
	private static final int UP = 54;
	private static final int HX = 118;
	private static final int HZ = 106;
	static final int X = 86;
	static final int NORTH_END = 55;
	static final int SOUTH_END = 34;
	private static final int LODGE = 26;
	private static final int LODGE_Z = 58;
	private static final double ARM = 3.2;
	private static final double REST = 5.3;
	/** La courbe de la corniche : un cercle autour de la place, puis tout droit. */
	private static final double BOW = 25.9;
	private static final double BOW_LONG = Math.toRadians(90 - 27.6) * BOW;

	/** Pierres, bois, toiles et feux d'un camp. */
	private record Dress(byte wall, byte worn, byte trim, byte trimWorn, byte roof, byte roofWorn, byte[] roofStair, byte[] stair, byte slab, byte post, byte tile, byte glow, byte flame, byte flame2,
		byte lamp, byte hung, byte cloth, byte cloth2, byte carpet, byte beam, byte plank, byte candle) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte brick = add(Blocks.STONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_STONE_BRICKS);
	private final byte mossy = add(Blocks.MOSSY_STONE_BRICKS);
	private final byte chiseled = add(Blocks.CHISELED_STONE_BRICKS);
	private final byte pale = add(Blocks.POLISHED_ANDESITE);
	private final byte andesite = add(Blocks.ANDESITE);
	private final byte rock = add(Blocks.STONE);
	private final byte tuff = add(Blocks.TUFF);
	private final byte tuffSmooth = add(Blocks.POLISHED_TUFF);
	private final byte skin = add(Blocks.TUFF_BRICKS);
	private final byte carved = add(Blocks.CHISELED_TUFF_BRICKS);
	private final byte half = add(Blocks.TUFF_BRICK_SLAB);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte slate = add(Blocks.DEEPSLATE_BRICKS);
	private final byte tiles = add(Blocks.DEEPSLATE_TILES);
	private final byte steel = add(Blocks.POLISHED_DEEPSLATE);
	private final byte dark = add(Blocks.DEEPSLATE);
	private final byte iron = add(Blocks.IRON_BLOCK);
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte calcite = add(Blocks.CALCITE);
	private final byte[] stoneStair = stairs(Blocks.STONE_BRICK_STAIRS);
	private final byte stoneSlab = add(Blocks.STONE_BRICK_SLAB);
	private final byte stonePost = add(Blocks.STONE_BRICK_WALL);
	private final byte rail = fence(Blocks.SPRUCE_FENCE);
	private final byte spruce = add(Blocks.SPRUCE_PLANKS);
	private final byte oak = add(Blocks.OAK_PLANKS);
	private final byte beam = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte wood = add(Blocks.SPRUCE_WOOD);
	private final byte[] woodStair = stairs(Blocks.SPRUCE_STAIRS);
	private final byte woodSlab = add(Blocks.SPRUCE_SLAB);
	private final byte hay = add(Blocks.HAY_BLOCK);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte chainX = add(Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
	private final byte clear = add(Blocks.GLASS);
	private final byte tear = add(Blocks.STAINED_GLASS.lightBlue());
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte glow = add(Blocks.LIGHT);
	private final byte cloud = add(Blocks.SNOW_BLOCK);
	private final byte cloud2 = add(Blocks.WOOL.white());
	/** Le nuage de la zone de jeu : on le traverse en tombant. */
	private final byte mist = add(Blocks.POWDER_SNOW);
	private final byte leaf = leaves(Blocks.AZALEA_LEAVES);
	private final byte bloom = leaves(Blocks.FLOWERING_AZALEA_LEAVES);
	private final byte roots = add(Blocks.HANGING_ROOTS);
	/** Les yeux fermés et la bouche de la géante. */
	private final byte ink = add(Blocks.DYED_TERRACOTTA.black());
	private final byte[] ladder = ladders();

	private final Dress west = new Dress(add(Blocks.BRICKS), add(Blocks.MUD_BRICKS), add(Blocks.CUT_COPPER.waxed().unaffected()), add(Blocks.CUT_COPPER.waxed().exposed()),
		add(Blocks.DYED_TERRACOTTA.red()), add(Blocks.DYED_TERRACOTTA.orange()), stairs(Blocks.CUT_COPPER_STAIRS.waxed().unaffected()), stairs(Blocks.BRICK_STAIRS), add(Blocks.BRICK_SLAB),
		add(Blocks.BRICK_WALL), add(Blocks.POLISHED_GRANITE), add(Blocks.SHROOMLIGHT), add(Blocks.STAINED_GLASS.orange()), add(Blocks.STAINED_GLASS.yellow()), lantern, hung, add(Blocks.WOOL.red()),
		add(Blocks.WOOL.orange()), add(Blocks.CARPET.red()), add(Blocks.MANGROVE_WOOD), add(Blocks.MANGROVE_PLANKS), candle(Blocks.CANDLE));
	private final Dress east = new Dress(slate, tiles, add(Blocks.CUT_COPPER.waxed().oxidized()), add(Blocks.CUT_COPPER.waxed().weathered()), add(Blocks.DARK_PRISMARINE),
		add(Blocks.CUT_COPPER.waxed().oxidized()), stairs(Blocks.CUT_COPPER_STAIRS.waxed().oxidized()), stairs(Blocks.DEEPSLATE_BRICK_STAIRS), add(Blocks.DEEPSLATE_BRICK_SLAB),
		add(Blocks.DEEPSLATE_BRICK_WALL), steel, add(Blocks.SEA_LANTERN), tear, add(Blocks.STAINED_GLASS.cyan()), add(Blocks.SOUL_LANTERN),
		add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)), add(Blocks.WOOL.blue()), add(Blocks.WOOL.lightBlue()), add(Blocks.CARPET.blue()), wood, spruce,
		candle(Blocks.DYED_CANDLE.lightBlue()));

	private final boolean raid;
	private final List<BlockPos> spawns;
	private BridgePlan other;
	/** Côté en cours de dessin : 1 à l'est, -1 à l'ouest. */
	private int side = 1;
	private Dress dress = west;
	private boolean[] full;
	private int ladders;

	BridgePlan() {
		this(false);
	}

	private BridgePlan(boolean raid) {
		super(FLOOR, DEPTH, UP, HX, HZ);
		this.raid = raid;
		List<BlockPos> out = new ArrayList<>();
		for (int s = -1; s <= 1; s += 2) {
			for (int u = 64; u <= 80; u += 8) {
				for (int z : new int[] { -10, -7, 7, 10 }) {
					out.add(feet(s * u, 0, z));
				}
			}
		}
		spawns = List.copyOf(out);
	}

	private byte leaves(Block block) {
		return add(block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	private byte candle(Block block) {
		return add(block.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
	}

	/** Échelles accrochées à un mur situé au nord, au sud, à l'ouest, à l'est. */
	private byte[] ladders() {
		Direction[] away = { Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST };
		byte[] out = new byte[4];
		for (int i = 0; i < 4; i++) {
			out[i] = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, away[i]));
		}
		return out;
	}

	/** Le même pont, sans la tête de pierre : le boss apporte la sienne. */
	@Override
	public synchronized ArenaPlan forRaid() {
		if (raid) {
			return this;
		}
		if (other == null) {
			other = new BridgePlan(true);
		}
		return other;
	}

	@Override
	public boolean abyss() {
		return true;
	}

	@Override
	public int pieces() {
		return 1;
	}

	@Override
	public int hiddenPiece() {
		return 0;
	}

	@Override
	public int piece(int x, int y, int z) {
		double top = arm(x, z);
		return top >= 0 && y - FLOOR <= top && y - FLOOR >= top - 4 ? 0 : -1;
	}

	/** Hauteur du dessus du bras dans cette colonne (en demi-blocs près), ou -1 hors du chemin. */
	private static double arm(int x, int z) {
		double best = 99;
		double top = -1;
		for (int i = 0; i + 1 < CLIMB.size(); i++) {
			BlockPos a = CLIMB.get(i);
			BlockPos b = CLIMB.get(i + 1);
			double dx = b.getX() - a.getX();
			double dz = b.getZ() - a.getZ();
			double t = Math.clamp(((x - a.getX()) * dx + (z - a.getZ()) * dz) / (dx * dx + dz * dz), 0, 1);
			double d = Math.hypot(x - a.getX() - dx * t, z - a.getZ() - dz * t);
			boolean rest = Math.hypot(x - b.getX(), z - b.getZ()) <= REST;
			if (rest) {
				return b.getY() - FLOOR; // un palier rond à chaque sceau
			}
			if (d <= ARM && d < best) {
				best = d;
				double length = Math.hypot(dx, dz);
				double from = i == 0 ? 0 : REST; // la pente va d'un palier à l'autre : partout, une marche d'un bloc au plus
				top = a.getY() - FLOOR + (b.getY() - a.getY()) * Math.clamp((t * length - from) / (length - from - REST), 0, 1);
			}
		}
		return top < 0 || Math.hypot(x, z) <= STAGE + 0.5 ? -1 : Math.round(top * 2) / 2.0;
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
		return feet(team == 1 ? -76 : 76, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - X, Math.max(-z - NORTH_END, z - SOUTH_END));
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Tout flotte au-dessus du vide : ces morceaux-là restent. */
	@Override
	protected List<BlockPos> roots() {
		return List.of(new BlockPos(0, FLOOR - 1, 0), new BlockPos(0, FLOOR + LODGE - 1, LODGE_Z), new BlockPos(0, FLOOR - 10, -50), CLIMB.get(1).below(), CLIMB.get(2).below());
	}

	/** Pour les essais : le bloc du bras sous ce point de passage. */
	public BlockState under(int stop) {
		BlockPos p = CLIMB.get(stop);
		return at(p.getX(), p.getY() - 1, p.getZ());
	}

	/** Échelles ajoutées à la fin pour qu'on ne reste coincé nulle part (tests). */
	int ladderCount() {
		drawMillis();
		return ladders;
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
		clouds();
		farBridges();
		giant();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			masonry();
		}
		platform();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			deck();
			court();
			gate();
			cornice();
			northSide();
			pylon();
			serviceRooms();
			hall();
			chest();
			hauling();
		}
		lodgeHouse();
		if (!raid) {
			head();
		} else {
			neck();
		}
		clearPlaces();
		raisedArm();
		escape();
		full = null;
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

	/** Échelle dont le mur est de ce côté. */
	private void climb(int u, int h0, int h1, int z, int wall) {
		for (int h = h0; h <= h1; h++) {
			put(u, h, z, step(ladder, wall));
		}
	}

	/** Une volée de {@code n} marches vers {@code towards}, depuis les pieds (u, h, z) ; {@code half} : demi-largeur. */
	private void flight(int u, int h, int z, int towards, int n, int half, byte[] stair, byte under) {
		int du = towards == EAST ? 1 : towards == WEST ? -1 : 0;
		int dz = towards == SOUTH ? 1 : towards == NORTH ? -1 : 0;
		for (int k = 0; k < n; k++) {
			for (int w = -half; w <= half; w++) {
				int a = u + du * k + dz * w;
				int b = z + dz * k + du * w;
				put(a, h + k - 1, b, under);
				put(a, h + k, b, step(stair, towards));
				fill(a, h + k + 1, b, a, h + k + 4, b, AIR);
			}
		}
	}

	/** Les pierres colossales du pont : des blocs de géant, leurs joints, et les reprises des petites gens. */
	private byte stone(int x, int h, int z) {
		int u = Math.abs(x);
		int row = Math.floorDiv(h, 5);
		boolean joint = Math.floorMod(h, 5) == 0 || Math.floorMod(u + z + (row & 1) * 5, 10) == 0;
		double r = speck(x, h, z);
		double n = noise(x, h, z, 6, 3) + (r - 0.5) * 0.25;
		if (joint) {
			return n > 0.62 ? mossy : n < 0.3 ? tiles : skin;
		}
		if (u > 34 && noise(x, h, z, 5, 9) > 0.7) {
			return r < 0.3 ? dress.worn : dress.wall;
		}
		double block = speck(Math.floorDiv(u + z + (row & 1) * 5, 10), row, side);
		if (n > 0.8) {
			return mossy;
		}
		return n < 0.22 ? cracked : block < 0.35 ? tuffSmooth : block < 0.6 ? pale : r < 0.12 ? andesite : brick;
	}

	private byte wall(int x, int h, int z) {
		double r = speck(x, h, z);
		double n = noise(x, h, z, 4, 13) + (r - 0.5) * 0.3;
		return n > 0.82 ? mossy : n > 0.66 ? pale : r < 0.17 ? dress.worn : dress.wall;
	}

	private byte roof(int x, int h, int z) {
		return noise(x, h, z, 3, 8) + (speck(x, h, z) - 0.5) * 0.3 < 0.4 ? dress.roofWorn : dress.roof;
	}

	private static double smooth(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	// ------------------------------------------------------------------ les nuages, les montagnes, les autres ponts

	private double peak(int x, int z) {
		double far = outside(x, z);
		double edge = Math.max(Math.abs(x) - HX, Math.abs(z) - HZ) + 26; // de 0 à 26 au bord
		if (far < 12 || edge < 0) {
			return -99;
		}
		double along = noise(x, z, 24, 201) * 0.7 + noise(x, z, 9, 202) * 0.3;
		double high = -50 + 105 * smooth(edge / 30) * Math.pow(along, 1.5);
		return Math.min(high, 32) + 3 * noise(x, z, 3.5, 203);
	}

	private void clouds() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double far = outside(x, z);
				double puff = noise(x, z, 17, 211) * 0.65 + noise(x, z, 6, 212) * 0.35;
				int top = -DEPTH + (int) Math.round(1 + 4 * puff + (puff > 0.55 ? (puff - 0.55) * 14 : 0) + Math.clamp(far * 0.35, 0, 7) * puff * 2);
				if (far < 5) {
					top = Math.min(top, -DEPTH + 6);
					set(x, top, z, mist);
					set(x, top - 1, z, puff > 0.4 ? mist : AIR);
				} else {
					base(x, z, bedrock);
					for (int h = Math.max(-DEPTH, top - 5); h <= top; h++) {
						set(x, h, z, speck(x, h, z) < 0.25 ? cloud2 : cloud);
					}
					set(x, -DEPTH, z, cloud);
				}
				double t = peak(x, z);
				if (t > top) {
					double low = Math.min(Math.min(peak(x - 1, z), peak(x + 1, z)), Math.min(peak(x, z - 1), peak(x, z + 1)));
					for (int h = Math.max(-DEPTH, (int) Math.min(low, t - 3) - 1); h <= t; h++) {
						double n = noise(x, h * 2.2, z, 7, 204) + (speck(x, h, z) - 0.5) * 0.2;
						set(x, h, z, h > t - 2 && h > -6 + 9 * n ? cloud : n < 0.3 ? dark : n < 0.5 ? tuff : n < 0.8 ? rock : calcite);
					}
				}
			}
		}
	}

	/** Une pile perdue dans la brume ; {@code left}, {@code right} : longueur des restes d'arche de chaque côté, en x. */
	private void lonePile(int cx, int cz, int rx, int rz, int top, int left, int right) {
		for (int x = cx - rx - 2; x <= cx + rx + 2; x++) {
			for (int z = cz - rz - 2; z <= cz + rz + 2; z++) {
				for (int h = -DEPTH; h <= top; h++) {
					int flare = h > top - 3 || h < top - 24 && Math.floorMod(h, 24) < 2 ? 1 : 0;
					double end = Math.abs(x - cx) * 0.4;
					if (Math.abs(x - cx) <= rx + flare && Math.abs(z - cz) + end <= rz + 1.5 + flare && h <= top - 2.5 * noise(x, z, 3, 221)) {
						set(x, h, z, h == top - 3 ? tiles : stone(x, h, z));
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			int long1 = s < 0 ? left : right;
			for (int k = 1; k <= long1; k++) {
				for (int z = cz - rz + 1; z <= cz + rz - 1; z++) {
					double under = top - 4 - 17 * (1 - Math.sqrt(1 - Math.pow(1 - Math.min(1, k / 20.0), 2)));
					double cut = long1 - 4 * noise(z, k, 3, 222);
					for (int h = (int) under; h < top; h++) {
						if (k + (top - h) * 0.35 < cut) {
							set(cx + s * (rx + k), h, z, stone(cx + s * (rx + k), h, z));
						}
					}
				}
			}
		}
	}

	private void farBridges() {
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			boolean w = s < 0;
			// le pont de la loge : l'ancien tracé, dont il ne reste que des piles
			lonePile(s * 44, LODGE_Z + 1, 5, 7, 14, w ? 7 : 13, w ? 13 : 7);
			lonePile(s * 88, LODGE_Z + 1, 5, 7, 6, w ? 0 : 15, w ? 15 : 0);
			// deux ponts plus loin au nord
			lonePile(s * 34, -84, 4, 6, 20, 14, 14);
			lonePile(s * 74, -84, 4, 6, 11, w ? 4 : 12, w ? 12 : 4);
			// la suite de celui-ci, coupée net
			lonePile(s * 110, 0, 5, 9, -9, w ? 0 : 11, w ? 11 : 0);
		}
	}

	// ------------------------------------------------------------------ la géante

	private static double ball(double u, double h, double z, double cu, double ch, double cz, double ru, double rh, double rz) {
		double a = (u - cu) / ru;
		double b = (h - ch) / rh;
		double c = (z - cz) / rz;
		return (Math.pow(Math.abs(a), 2.3) + Math.pow(Math.abs(b), 2.3) + Math.pow(Math.abs(c), 2.3) - 1) * Math.min(ru, Math.min(rh, rz)) * 0.4;
	}

	private static double limb(double u, double h, double z, double[] p) {
		double du = p[3] - p[0];
		double dh = p[4] - p[1];
		double dz = p[5] - p[2];
		double k = Math.clamp(((u - p[0]) * du + (h - p[1]) * dh + (z - p[2]) * dz) / (du * du + dh * dh + dz * dz), 0, 1);
		double a = u - p[0] - k * du;
		double b = h - p[1] - k * dh;
		double c = z - p[2] - k * dz;
		return Math.sqrt(a * a + b * b + c * c) - (p[6] + (p[7] - p[6]) * k);
	}

	/** Bras, avant-bras, doigts, cuisses et jambes : deux bouts, deux rayons. */
	private static final double[] UPPER_ARM = { 28, 7, -50, 37, -9, -43, 6.2, 5.2 };
	private static final double[] FOREARM = { 37, -10, -43, 23, -9.5, -23, 5.6, 4 };
	private static final double[] THIGH = { 11, -23, -49, 14, -22.5, 8, 8, 7.4 };
	private static final double[] SHIN = { 14, -25, 12, 13, -58, 14, 6.4, 4.6 };
	private static final double[][] FINGERS = { { 17, -9, -18, 6, -7, -13, 1.6, 1.2 }, { 18, -9, -16, 9, -7, -8, 1.6, 1.2 }, { 20, -9, -15, 13, -7, -5, 1.6, 1.2 }, { 22, -9, -17, 17.5, -7, -6, 1.5, 1.1 } };

	private static double body(double u, double h, double z) {
		double d = ball(u, h, z, 0, -4, -50.5, 23, 16, 10.5); // la poitrine
		d = Math.min(d, ball(u, h, z, 0, -19, -50, 17, 12, 9)); // le ventre
		d = Math.min(d, ball(u, h, z, 27, 8.5, -51, 9.5, 9, 9)); // l'épaule
		d = Math.min(d, ball(u, h, z, 0, 10, -55, 13, 8, 5.5)); // le haut du dos
		d = Math.min(d, limb(u, h, z, UPPER_ARM));
		d = Math.min(d, limb(u, h, z, FOREARM));
		d = Math.min(d, ball(u, h, z, 19, -9, -19, 5.5, 2.6, 5.5)); // la paume
		for (double[] f : FINGERS) {
			d = Math.min(d, limb(u, h, z, f));
		}
		d = Math.min(d, limb(u, h, z, THIGH));
		d = Math.min(d, ball(u, h, z, 14, -22.5, 9, 7.8, 7.8, 7.8)); // le genou
		return Math.min(d, limb(u, h, z, SHIN));
	}

	private byte flesh(int x, int h, int z, double deep) {
		double r = speck(x, h, z);
		double n = noise(x, h, z, 7, 21) * 0.7 + noise(x, h, z, 3, 22) * 0.3 + (r - 0.5) * 0.16;
		if (deep > -1.2 && Math.abs(noise(x, h, z, 9, 23) - 0.5) < 0.018) { // de longues fissures
			return dark;
		}
		return n < 0.34 ? andesite : n < 0.44 ? pale : n < 0.62 ? tuff : n < 0.74 ? tuffSmooth : rock;
	}

	/** Le pagne : une dalle de pierre sculptée sur les genoux, qui retombe entre les jambes. */
	private static boolean cloth(double u, double h, double z) {
		return u < 14 && z >= -46 && z <= 13 && h <= -19 && h >= -21 || u < 25 && z >= -58 && z <= -38 && h <= -19 && h >= -25
			|| u <= 6.4 && z >= 12 && z <= 14 && h < -19 && h > -47 + u * 0.8;
	}

	private void giant() {
		for (int x = -46; x <= 46; x++) {
			int u = Math.abs(x);
			turn(x < 0 ? -1 : 1);
			for (int z = -62; z <= 22; z++) {
				double way = Math.max(arm(x, z), arm(-x, z));
				for (int h = -DEPTH; h <= 20; h++) {
					if (way >= 0 && h > way - 5) {
						break; // la place du bras levé
					}
					double d = body(u, h, z);
					if (d <= 0) {
						double wrist = ((u - 37) * -14 + (h + 10) * 0.5 + (z + 43) * 20) / Math.hypot(14, 20);
						boolean cuff = limb(u, h, z, FOREARM) <= 0.3 && wrist > 16.5 && wrist < 20.5 && d > -1.4;
						double band = ((u - 28) * 9 + (h - 7) * -16 + (z + 50) * 7) / Math.sqrt(9 * 9 + 16 * 16 + 7 * 7);
						boolean ring = limb(u, h, z, UPPER_ARM) <= 0.2 && band > 9 && band < 12 && d > -1.2;
						boolean ankle = h > -44 && h < -40 && d > -1.4;
						set(x, h, z, cuff || ankle ? Math.floorMod(h + u, 5) == 0 ? iron : steel : ring ? dress.trim : flesh(x, h, z, d));
					} else if (cloth(u, h, z)) {
						boolean hem = Math.abs(u - 6) < 0.6 || h < -44 + u * 0.8 || z > -38 && Math.abs(u - 13) < 0.6;
						set(x, h, z, hem ? carved : z >= 12 && Math.floorMod(h, 6) < 3 && Math.abs(u - (Math.floorMod(h, 6) == 1 ? 1 : 3)) < 0.6 ? Math.floorMod(h, 6) == 1 && u == 1 ? dress.glow : dress.trim : Math.floorMod(z, 7) == 0 ? tuffSmooth : skin);
					}
				}
			}
		}
		// la clavicule, le sternum, les plis du ventre : des creux sombres sur la face sud
		for (int x = -22; x <= 22; x++) {
			int u = Math.abs(x);
			for (int h = -24; h <= 10; h++) {
				boolean line = u == 0 && h > -18 && h < 6 || Math.abs(h - (6.5 - u * 0.16)) < 0.6 && u > 2 && u < 17 || Math.abs(h - (-7 + 3.4 * Math.pow((u - 9) / 9.0, 2))) < 0.6 && u > 0 && u < 18
					|| (h == -14 || h == -18) && u > 1 && u < 10;
				if (line) {
					for (int z = -30; z > -50; z--) {
						if (!air(x, h, z)) {
							set(x, h, z, AIR);
							if (!air(x, h, z - 1)) {
								set(x, h, z - 1, dark);
							}
							break;
						}
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) { // une spirale gravée sur chaque épaule
			turn(s);
			for (int u = 19; u <= 35; u++) {
				for (int h = 0; h <= 17; h++) {
					double r = Math.hypot(u - 27, h - 8.5);
					double turns = r / 3.4 - Math.atan2(h - 8.5, u - 27) / (2 * Math.PI);
					if (r > 7.6 || Math.abs(turns - Math.round(turns)) > 0.17) {
						continue;
					}
					for (int z = -34; z > -50; z--) {
						if (solid(u, h, z)) {
							put(u, h, z, r < 1.5 ? dress.glow : tiles);
							break;
						}
					}
				}
			}
		}
		// le cœur : un médaillon gravé, éclairé
		for (int x = -4; x <= 4; x++) {
			for (int h = -4; h <= 4; h++) {
				double r = Math.hypot(x, h);
				if (r > 4.4) {
					continue;
				}
				for (int z = -30; z > -50; z--) {
					if (!air(x, h, z)) {
						set(x, h, z, r < 1.2 ? pearl : r > 3.6 ? carved : Math.abs(x) == Math.abs(h) || x == 0 || h == 0 ? gold : tiles);
						break;
					}
				}
			}
		}
		// la mousse sur tout ce qui regarde le ciel, des racines dessous
		for (int x = -46; x <= 46; x++) {
			for (int z = -62; z <= 22; z++) {
				for (int h = -30; h <= 20; h++) {
					if (air(x, h, z) || !full[get(x, h, z)]) {
						continue;
					}
					byte b = get(x, h, z);
					boolean bare = b == steel || b == iron || b == pearl || b == gold;
					if (air(x, h + 1, z) && !bare && noise(x, h, z, 5, 24) + (speck(x, h, z) - 0.5) * 0.3 > (h > -12 ? 0.46 : 0.62)) {
						set(x, h, z, moss);
					}
					if (air(x, h - 1, z) && speck(x, h, z + 5) < 0.05) {
						set(x, h - 1, z, roots);
					}
				}
			}
		}
	}

	/** La tête du décor : un visage calme, les yeux fermés, une chevelure de mousse et un petit arbre. */
	private void head() {
		int ch = 28;
		int cz = -48;
		for (int x = -13; x <= 13; x++) {
			int u = Math.abs(x);
			turn(x < 0 ? -1 : 1);
			for (int h = -14; h <= 14; h++) {
				for (int z = -12; z <= 13; z++) {
					double jaw = h < 0 ? 1 + h * 0.022 : 1;
					double skull = Math.pow(u / (9.4 * jaw), 3) + Math.pow(Math.abs(h) / 11.0, 3) + Math.pow(Math.abs(z) / 8.8, 3);
					byte b = KEEP;
					if (h < -8 && Math.hypot(u, z + 2) < 6) { // le cou
						b = flesh(x, ch + h, cz + z, -3);
					}
					if (skull <= 1) {
						double grain = noise(x, h, z, 4, 33) + (speck(x, h, z) - 0.5) * 0.25;
						b = z < 2 ? flesh(x, ch + h, cz + z, -3) : grain < 0.3 ? tuffSmooth : grain < 0.62 ? andesite : grain < 0.85 ? rock : tuff;
					}
					// front, sourcils, nez, lèvres, menton : en relief sur la face
					boolean brow = z <= 9 && z > 6 && u >= 2 && u <= 8 && Math.abs(h - (3.4 - Math.pow((u - 4.5) / 4.0, 2) * 0.9)) < 0.9;
					boolean nose = u <= 1 && h >= -4 && h <= 3 && z > 6 && z <= 9 + (3 - h) * 0.22 && (u == 0 || h < 0 || z <= 9);
					boolean lips = u <= 3 && (h == -6 || h == -8) && z > 6 && z <= (u == 3 ? 8 : 9);
					boolean chin = Math.hypot(u / 1.4, h + 10) < 2 && z > 4 && z <= 8;
					if (brow || nose || lips || chin) {
						b = lips ? tuffSmooth : pale;
					}
					double lid = -0.6 - 1.4 * (1 - Math.pow((u - 5) / 2.6, 2)); // la paupière baissée
					if (z >= 7 && z <= 8 && u >= 3 && u <= 7 && skull <= 1.25) {
						b = Math.abs(h - lid) < 0.62 ? ink : h > lid && h < 1.6 ? pale : b;
					}
					if (z >= 6 && u <= 4 && h == (u == 4 ? -6 : -7)) {
						b = z >= 9 ? AIR : ink;
					}
					if (z >= 7 && u == 5 && h < -2.2 && h > -9 && skull <= 1.2 && b != KEEP && (h & 1) == 0) {
						b = tear;
					}
					// la chevelure : une calotte de mousse, puis deux nattes
					double hair = Math.pow(u / 10.8, 3) + Math.pow(Math.abs(h - 1) / 12.0, 3) + Math.pow(Math.abs(z + 1) / 10.0, 3);
					if (hair <= 1 && skull > 1 && (h > 6.5 - u * 0.2 || z < 2 && h > -6 + noise(x, z, 3, 31) * 5)) {
						double n = noise(x, h * 0.4, z, 2.6, 32);
						b = n < 0.3 ? tuff : n > 0.66 ? leaf : moss;
					}
					set(x, ch + h, cz + z, b);
				}
			}
			for (int h = 3; h <= 31; h++) { // les nattes
				for (int z = -46; z <= -33; z++) {
					double cu = 10.5 + 0.4 * Math.sin(h * 0.9);
					double z0 = h > 20 ? -41.5 + (31 - h) * 0.28 : -38.4;
					double fat = Math.floorMod(h, 4) == 0 ? 1.1 : 1.75;
					if (Math.hypot(u - cu, z - z0) <= fat) {
						set(x, h, z, h == 5 || h == 6 ? dress.trim : h < 5 ? leaf : Math.floorMod(h, 4) == 0 ? carved : moss);
					}
				}
			}
		}
		// l'arbre qui a poussé pendant qu'elle attendait, et la lanterne d'un promeneur
		box(3, ch + 9, cz - 2, 3, ch + 18, cz - 2, wood);
		box(3, ch + 15, cz - 2, 6, ch + 15, cz - 2, wood);
		box(6, ch + 15, cz - 2, 6, ch + 18, cz - 2, wood);
		ball(2.5, ch + 20, cz - 2, 3.9, (x, h, z) -> speck(x, h, z) < 0.24 ? bloom : speck(x, h, z) < 0.93 ? leaf : KEEP);
		ball(7, ch + 18, cz - 2, 2.6, (x, h, z) -> speck(x, h, z) < 0.3 ? bloom : leaf);
		box(0, ch + 16, cz - 2, 3, ch + 16, cz - 2, wood);
		ball(0, ch + 18, cz - 3, 2.3, (x, h, z) -> speck(x, h, z) < 0.3 ? bloom : leaf);
		set(5, ch + 14, cz - 2, hung);
	}

	/** Le bras qui se pose contre la place pendant le raid : le morceau caché. */
	private void raisedArm() {
		for (int x = -34; x <= 18; x++) {
			for (int z = -54; z <= -14; z++) {
				double top = arm(x, z);
				if (top < 0) {
					continue;
				}
				int whole = (int) Math.floor(top);
				for (int h = (int) Math.ceil(top - 4); h <= top + 4; h++) {
					set(x, h, z, AIR);
				}
				boolean edge = arm(x - 1, z) < 0 || arm(x + 1, z) < 0 || arm(x, z - 1) < 0 || arm(x, z + 1) < 0;
				double seal = CLIMB.stream().skip(1).mapToDouble(p -> Math.hypot(p.getX(), p.getZ())).min().orElse(0);
				for (int i = 1; i < CLIMB.size(); i++) {
					seal = Math.min(i == 1 ? 99 : seal, Math.hypot(x - CLIMB.get(i).getX(), z - CLIMB.get(i).getZ()));
				}
				for (int h = (int) Math.ceil(top - 4); h < whole; h++) {
					boolean skinTop = h == whole - 1;
					set(x, h, z, skinTop && seal < 1.5 ? pearl : skinTop && seal < 3.8 && seal > 2.8 ? carved : skinTop && edge ? tuffSmooth
						: skinTop && noise(x, z, 4, 41) + speck(x, h, z) * 0.2 > 0.62 ? moss : skinTop ? skin : flesh(x, h, z, 0));
				}
				if (top > whole) {
					set(x, whole, z, half);
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) { // entre la nuque et l'épaule, un creux où l'on tomberait
			box(s * 7, 10, -50, s * 7, 15, -50, (x, h, z) -> air(x, h, z) && arm(x, z) < 0 ? tuff : KEEP);
		}
	}

	// ------------------------------------------------------------------ les piles, les arches, le tablier

	/** Le dessous du pont dans cette colonne. */
	private static double underside(int u) {
		if (u <= 43) {
			return -5 - 22 * (1 - Math.sqrt(1 - Math.pow(Math.clamp((u - 20) / 23.0, 0, 1), 2)));
		}
		if (u >= 57 && u <= 73) {
			return -14 - 20 * (1 - Math.sqrt(1 - Math.pow((u - 65) / 8.6, 2)));
		}
		return u > 88 ? -9 + (u - 88) * 0.5 : -DEPTH;
	}

	private void masonry() {
		for (int u = 18; u <= 102; u++) {
			boolean camp = u > 43 && u <= 88;
			for (int z = -22; z <= 22; z++) {
				double low = underside(u);
				boolean pier = low == -DEPTH;
				for (int h = -DEPTH; h < 0; h++) {
					double wide = !camp ? WIDE + (h == -1 || h == -2 ? 1 : 0) : u > 56 && !pier && h < -6 ? 15 : 17 + (h > -4 ? 1 : 0);
					if (pier) {
						double mid = u < 60 ? 49.5 : 81;
						wide = 14 + Math.max(0, (h + 9) * 0.6) - h * 0.05 + (6 - Math.abs(u - mid)) * 0.7 * (h < -9 ? 1 : 0);
						wide = Math.min(wide, h > -4 ? 18 : 20);
					}
					if (u > 88) {
						wide = 10 - 3 * noise(u, z, 4, 51);
						if (u + h * 0.5 > 99 - 5 * noise(z, h, 4, 52)) {
							continue;
						}
					}
					if (h < low || Math.abs(z) > wide) {
						continue;
					}
					boolean edge = Math.abs(z) > wide - 1;
					boolean arch = !pier && u <= 88 && h < low + 1.4;
					byte b = h == -2 && edge ? dress.trim : arch && edge ? (u & 1) == 0 ? pale : tiles : pier && (h == -20 || h == -40) ? tiles : stone(side * u, h, z);
					if (pier && edge && h > -46 && h < -8 && Math.floorMod(h, 12) <= 1 && u < 88 && Math.abs(Math.floorMod(u - 1, 8) - 4) == 0) { // des logis creusés dans les piles
						b = Math.floorMod(h, 12) == 1 ? dress.flame : dress.glow;
					}
					put(u, h, z, b);
				}
				// des corbeaux sous la corniche
				if (u > 20 && u <= 43 && Math.abs(z) == WIDE + 1 && u % 3 == 0) {
					put(u, -3, z, pale);
				}
			}
		}
	}

	/** La place : un disque de dalles, son dessous en encorbellement, et la terrasse du sud qui porte la corniche. */
	private void platform() {
		for (int x = -31; x <= 31; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = -23; z <= 31; z++) {
				double r = Math.hypot(x, z);
				double south = z > 6 ? 28.6 : z > 0 ? 21 + 7.6 * smooth(z / 6.0) : 21;
				if (r > south) {
					continue;
				}
				for (int h = -10; h < 0; h++) {
					double limit = south - Math.max(0, -2 - h) * (z > 4 ? 1.7 : 0.9);
					if (r <= limit && (h >= -4 || r > 16.6)) {
						set(x, h, z, r > limit - 1 && h > -3 ? h == -1 ? pale : dress.trim : stone(x, h, z));
					}
				}
				set(x, -1, z, floorOf(x, z, r));
			}
		}
		// la clé : le pilier du milieu, posé sur les genoux
		disc(0, 0, 4.4, -20, -5, (x, h, z) -> {
			double r = Math.hypot(x, z);
			return r > 3.6 + (h == -20 || h == -5 || h == -12 ? 1 : 0) ? KEEP : h == -12 || h == -5 ? carved : (h & 3) == 0 ? tuffSmooth : skin;
		});
		for (int i = 0; i < 12; i++) { // des nervures sous la place
			double a = Math.toRadians(15 + i * 30);
			line(Math.cos(a) * 4, -5, Math.sin(a) * 4, Math.cos(a) * 16, -5, Math.sin(a) * 16, 0, i % 2 == 0 ? tiles : wood);
		}
	}

	/** Le dallage : des anneaux, une rosace, deux couleurs, et l'usure des pas de géants. */
	private byte floorOf(int x, int z, double r) {
		double a = Math.toDegrees(Math.atan2(z, Math.abs(x)));
		double n = noise(x, z, 5, 61) + (speck(x, 1, z) - 0.5) * 0.4;
		if (r < 1.6) {
			return gold;
		}
		if (r < 5.4) {
			return r > 4.4 ? tiles : Math.abs(Math.sin(Math.toRadians(a * 4))) < 0.35 ? dress.trim : calcite;
		}
		double petal = Math.abs(((a + 360) % 30) - 15) * Math.PI / 180 * r;
		if (Math.abs(r - 12) < 0.55 || Math.abs(r - 19.5) < 0.6) {
			return dress.trim;
		}
		if (r < 12 && petal < (12 - r) * 0.32) {
			return n < 0.3 ? dress.worn : dress.wall;
		}
		if (r > 12 && r < 19 && (petal < 0.6 || Math.abs(r - 15.5) < 0.5)) {
			return tiles;
		}
		return n > 0.86 ? moss : n > 0.74 ? mossy : n < 0.16 ? cracked : r > 20 ? skin : r > 12 ? ((int) ((a + 360) / 15) & 1) == 0 ? pale : brick : tuffSmooth;
	}

	/** La brèche du tablier. */
	private static double breach(int u, int z) {
		return Math.hypot((u - 32) / 3.3, (z - 2) / 5.2) + 0.5 * (noise(u, z, 2.6, 71) - 0.5);
	}

	private void deck() {
		for (int u = 21; u <= 88; u++) {
			int wide = u <= 43 ? WIDE : 17;
			for (int z = -wide; z <= wide; z++) {
				if (Math.hypot(u, z) <= 21 || z > 6 && Math.hypot(u, z) <= 28.6) {
					continue;
				}
				put(u, -1, z, slabOf(u, z));
				if (u <= 43 && breach(u, z) < 1) { // le trou, et ses bords rongés
					fill(u, -9, z, u, -1, z, AIR);
				}
			}
		}
		for (int u = 27; u <= 37; u++) { // une passerelle de planches, un peu de travers
			for (int z = 1; z <= 3; z++) {
				if (breach(u, z) < 1.05) {
					put(u, -1, z, speck(u, 72, z) < 0.3 ? oak : spruce);
				}
			}
			put(u, -2, 2, breach(u, 2) < 1.05 && empty(u, -2, 2) ? beam : KEEP);
		}
		for (int z = -WIDE; z <= WIDE; z++) { // le bord ouest et est de la brèche, étayé
			if (z % 4 == 0 && breach(36, z) >= 1 && breach(34, z) < 1) {
				put(35, -3, z, beam);
			}
		}
		// les parapets : de gros merlons, des vides entre eux
		for (int u = 22; u <= 44; u++) {
			for (int s = -1; s <= 1; s += 2) {
				if (s > 0 || Math.hypot(u, WIDE) < 23) {
					continue; // au sud, c'est la corniche qui borde le tablier
				}
				int z = s * (WIDE + 1);
				boolean gap = u >= 22 && u <= 34 || u >= 38 && u <= 40;
				if (!gap) {
					put(u, 0, z, stone(side * u, 0, z));
					put(u, 1, z, u % 4 < 2 ? pale : stoneSlab);
				}
			}
		}
		// de l'usure, des dalles soulevées, des réparations de bois
		for (int u = 22; u <= 43; u++) {
			for (int z = -8; z <= 8; z++) {
				if (speck(u, 74, z) < 0.03 && breach(u, z) > 1.4) {
					put(u, -1, z, dress.plank);
				}
			}
		}
	}

	/** Les grandes dalles : des carrés de sept sur six, un joint sombre, et le fil de couleur du camp. */
	private byte slabOf(int u, int z) {
		int a = Math.floorDiv(u, 7);
		int b = Math.floorDiv(z + 3, 6);
		boolean joint = Math.floorMod(u, 7) == 0 || Math.floorMod(z + 3, 6) == 0;
		double r = speck(u * side, 2, z);
		double n = noise(side * u, z, 5, 73) + (r - 0.5) * 0.35;
		if (joint) {
			return n > 0.7 ? moss : u > 43 && Math.abs(z) == 3 ? dress.trim : tiles;
		}
		if (n > 0.85) {
			return mossy;
		}
		double kind = speck(a, 3, b);
		if (u > 43 && kind < 0.45) {
			return r < 0.15 ? dress.worn : dress.tile;
		}
		return n < 0.2 ? cracked : kind < 0.35 ? pale : kind < 0.62 ? tuffSmooth : kind < 0.8 && u > 30 ? dress.wall : brick;
	}

	// ------------------------------------------------------------------ les camps

	/** Un grand brasier : braises à l'ouest, feu froid à l'est (du verre et de la lumière : il ne brûle personne). */
	private void brazier(int u, int h, int z, int leg) {
		fill(u, h, z, u, h + leg - 1, z, dress.post);
		put(u, h, z, dress.trim);
		put(u, h + leg, z, dress.glow);
		put(u, h + leg + 1, z, dress.flame);
		put(u, h + leg + 2, z, dress.flame2);
		for (int k = 0; k < 4; k++) {
			put(u + (k == 0 ? 1 : k == 1 ? -1 : 0), h + leg, z + (k == 2 ? 1 : k == 3 ? -1 : 0), step(dress.roofStair, k == 0 ? WEST : k == 1 ? EAST : k == 2 ? NORTH : SOUTH));
		}
	}

	/** Une bannière à plat contre un mur : {@code along} vrai si elle s'étale en z. */
	private void banner(int u, int top, int z, int long1, boolean along) {
		for (int w = -1; w <= 1; w++) {
			int end = top - long1 + Math.abs(w);
			for (int h = end; h <= top; h++) {
				put(along ? u : u + w, h, along ? z + w : z, h == top ? dress.beam : w == 0 && (top - h) % 4 == 2 ? gold : w == 0 ? dress.cloth2 : dress.cloth);
			}
		}
	}

	private void court() {
		for (int s = -1; s <= 1; s += 2) {
			int out = s * 17;
			for (int u = 57; u <= 85; u++) {
				boolean pillar = (u - 58) % 5 == 0;
				// le mur du fond, ses fenêtres et ses créneaux
				for (int h = 0; h <= 6; h++) {
					boolean slit = (u - 58) % 5 == 2 || (u - 58) % 5 == 3;
					put(u, h, out, h == 4 ? dress.trim : h == 6 && u % 3 == 0 ? AIR : slit && (h == 1 || h == 2) ? h == 2 && speck(u, 81, s) < 0.5 ? dress.flame : AIR : wall(side * u, h, out));
				}
				put(u, 0, out, stone(side * u, 0, out));
				// les arcades et le chemin de ronde au-dessus
				fill(u, 4, s * 14, u, 4, s * 16, (x, h, z) -> Math.abs(z) == 14 ? dress.trim : dress.plank);
				if (pillar) {
					fill(u, 0, s * 14, u, 3, s * 14, (x, h, z) -> h == 0 ? pale : h == 3 ? dress.trim : dress.beam);
					put(u, 3, s * 15, dress.hung);
				} else if ((u - 58) % 5 == 1 || (u - 58) % 5 == 4) {
					put(u, 3, s * 14, dress.beam);
				}
				put(u, 5, s * 14, rail);
				if (pillar && u < 84) {
					put(u, 5, s * 14, dress.post);
					put(u, 6, s * 14, dress.lamp);
				}
			}
			// sous les arcades : lits de paille, caisses, rayons
			for (int u = 60; u <= 82; u += 3) {
				double r = speck(u, 82, s);
				int z = s * 16;
				if (r < 0.3) {
					put(u, 0, z, hay);
					put(u + 1, 0, z, r < 0.15 ? hay : dress.carpet);
				} else if (r < 0.55) {
					put(u, 0, z, dress.plank);
					put(u, 1, z, dress.candle);
				} else if (r < 0.75) {
					fill(u, 0, z, u, 1, z, books);
				} else {
					put(u, 0, z, oak);
					put(u + 1, 0, z, dress.plank);
				}
			}
			// l'escalier de la cour, le chemin de ronde, puis la tour
			flight(66, 0, s * 13, EAST, 5, 0, dress.stair, dress.wall);
			for (int k = 1; k < 5; k++) {
				fill(66 + k, 0, s * 13, 66 + k, k - 1, s * 13, this::wall);
			}
			fill(71, 4, s * 13, 72, 4, s * 13, dress.plank);
			fill(71, 5, s * 14, 72, 6, s * 14, AIR);
			fill(57, 4, s * 14, 60, 8, s * 16, AIR);
			for (int z = 15; z <= 16; z++) {
				flight(60, 5, s * z, WEST, 4, 0, dress.stair, dress.wall);
				for (int k = 0; k < 4; k++) {
					fill(60 - k, 4, s * z, 60 - k, 4 + k, s * z, this::wall);
				}
			}
			for (int k = 0; k < 4; k++) {
				fill(60 - k, 4, s * 14, 60 - k, 5 + k, s * 14, this::wall);
				put(60 - k, 6 + k, s * 14, dress.slab);
				fill(60 - k, 5, s * 17, 60 - k, 6 + k, s * 17, this::wall);
			}
			fill(54, 5, s * 14, 56, 8, s * 17, this::wall);
			fill(54, 9, s * 14, 56, 9, s * 14, rail);
			fill(54, 9, s * 17, 56, 10, s * 17, this::wall);
			fill(54, 0, s * 14, 56, 4, s * 17, this::wall);
			brazier(82, 0, s * 6, 2);
		}
		// le fond : une porte murée, haute, et sa bannière
		for (int z = -17; z <= 17; z++) {
			int az = Math.abs(z);
			int top = az <= 8 ? 13 - Math.max(0, az - 6) : 8;
			for (int u = 85; u <= 88; u++) {
				for (int h = 0; h <= top; h++) {
					boolean door = az <= 4 && h <= 8 - (az == 4 ? 1 : 0);
					byte b = u > 85 || !door ? h == top ? pale : h == 9 && az < 8 || az == 8 || az == 5 ? dress.trim : wall(side * u, h, z) : h % 4 == 1 ? steel : (z & 1) == 0 ? dress.beam : dress.plank;
					put(u, h, z, b);
				}
				if (az % 3 != 0) {
					put(u, top + 1, z, u == 85 || u == 88 ? wall(side * u, top + 1, z) : AIR);
				}
			}
		}
		banner(85, 11, 0, 8, true);
		banner(85, 7, -12, 5, true);
		banner(85, 7, 12, 5, true);
		// des étais sous les encorbellements de la cour
		for (int u = 58; u <= 72; u += 7) {
			for (int s = -1; s <= 1; s += 2) {
				line(side * u, -13, s * 15, side * u, -5, s * 19, 0, dress.beam);
			}
		}
		crane(61, -15, 5, 13, -1);
		crane(80, 15, 5, 11, 1);
	}

	/** Une grue de bois : un mât, une flèche vers le vide, un contrepoids, une charge au bout de sa chaîne. */
	private void crane(int u, int z, int h, int high, int out) {
		fill(u, h, z, u, h + high, z, beam);
		put(u, h, z, dress.trim);
		put(u, h + high + 1, z, dress.trim);
		for (int k = -5; k <= 14; k++) {
			int up = h + high - 2 + Math.max(0, k) / 5;
			put(u, up, z + out * k, beam);
			if (k > 0 && k < 14 && k % 3 == 0) {
				put(u, up + 1, z + out * k, dress.plank);
			}
		}
		line(side * u, h + high, z, side * u, h + high + 1, z + out * 12, 0, chain);
		fill(u - 1, h + high - 5, z - out * 5, u + 1, h + high - 3, z - out * 4, steel);
		int end = z + out * 13;
		int from = h + high - 1;
		for (int k = 0; k < 9; k++) {
			put(u, from - k, end, chain);
		}
		fill(u - 1, from - 11, end - 1, u + 1, from - 9, end + 1, (x, y, v) -> stone(x, y, v));
		put(u, from - 9, end, iron);
	}

	private void gate() {
		// le corps de la porte
		for (int u = 45; u <= 53; u++) {
			for (int z = -9; z <= 9; z++) {
				int az = Math.abs(z);
				for (int h = 0; h <= 8; h++) {
					boolean hole = az <= 3 && h <= (az == 3 ? 5 : az == 2 ? 6 : 7) - (u == 45 || u == 53 ? 1 : 0);
					if (hole) {
						put(u, h, z, AIR);
						continue;
					}
					boolean face = u == 45 || u == 53;
					byte b = h == 8 ? face ? dress.trim : spruce : face && az == 4 && h < 6 ? (h & 1) == 0 ? pale : dress.trim : face && h == 0 ? pale : wall(side * u, h, z);
					put(u, h, z, b);
				}
				if (u == 45 || u == 53) { // les créneaux du chemin de ronde
					put(u, 9, z, wall(side * u, 9, z));
					put(u, 10, z, az % 3 == 1 ? AIR : pale);
				}
			}
		}
		for (int z = -3; z <= 3; z++) { // les herses, levées
			for (int u : new int[] { 47, 51 }) {
				put(u, 7, z, steel);
				if (Math.abs(z) < 3) {
					put(u, 6, z, (z & 1) == 0 ? iron : chain);
					put(u, 5, z, (z & 1) == 0 ? dress.post : AIR);
				}
			}
		}
		put(49, 7, 0, AIR);
		put(49, 6, 0, dress.hung);
		put(49, 7, 0, chain);
		for (int s = -1; s <= 1; s += 2) {
			// la salle de garde, entre le passage et la tour
			fill(47, 0, s * 5, 51, 3, s * 8, AIR);
			fill(49, 0, s * 4, 49, 2, s * 4, AIR);
			put(51, 0, s * 7, books);
			put(47, 0, s * 7, dress.plank);
			put(47, 1, s * 7, dress.candle);
			put(49, 3, s * 6, dress.hung);
			tower(49, s * 13, s);
			banner(45, 7, s * 7, 6, true);
			banner(53, 7, s * 7, 6, true);
			// les treuils des herses : un tambour, une chaîne, un contrepoids
			fill(48, 9, s * 5, 48, 11, s * 5, dress.beam);
			fill(50, 9, s * 5, 50, 11, s * 5, dress.beam);
			put(49, 10, s * 5, iron);
			put(49, 11, s * 5, dress.trim);
			put(49, 9, s * 5, steel);
		}
		for (int z = -4; z <= 4; z++) { // le portique au-dessus de la porte
			put(49, 14, z, dress.beam);
			put(48, 14, z, step(dress.roofStair, EAST));
			put(50, 14, z, step(dress.roofStair, WEST));
			put(49, 15, z, dress.slab);
		}
		for (int s = -1; s <= 1; s += 2) {
			fill(49, 12, s * 5, 49, 15, s * 5, dress.beam);
			put(49, 13, s * 3, dress.hung);
		}
		banner(49, 13, 0, 3, true);
		fill(49, 9, -1, 49, 9, 1, AIR);
	}

	private void tower(int cu, int cz, int s) {
		for (int u = -10; u <= 10; u++) {
			for (int v = -10; v <= 10; v++) {
				double r = Math.hypot(u, v);
				int x = side * (cu + u);
				if (r <= 6.3) {
					for (int h = -8; h <= 16; h++) {
						boolean shell = r > 4.7;
						byte b;
						if (h < -1) {
							b = shell || r <= 6.3 ? KEEP : AIR;
						} else if (h == -1 || h == 8 || h == 16) {
							b = shell ? dress.trim : dress.plank;
						} else if (shell) {
							double a = Math.toDegrees(Math.atan2(v, u));
							boolean slit = Math.abs(((a + 360) % 45) - 22.5) < 6 && (h % 9 == 3 || h % 9 == 4);
							b = slit && r > 5.4 ? dress.flame : slit ? AIR : h == 5 || h == 13 ? pale : wall(x, h, cz + v);
						} else {
							b = AIR;
						}
						put(cu + u, h, cz + v, b);
					}
				}
				// le hourd : une galerie de bois tout autour, sous le toit
				if (r <= 8.4) {
					if (r > 6.3) {
						put(cu + u, 16, cz + v, dress.plank);
						put(cu + u, 15, cz + v, r < 7.4 || Math.abs(u) == Math.abs(v) || u == 0 || v == 0 ? dress.beam : KEEP);
						put(cu + u, 14, cz + v, r < 7.2 && (u == 0 || v == 0 || Math.abs(u) == Math.abs(v)) ? dress.beam : KEEP);
					}
					boolean edge = r > 7.4;
					double a = Math.toDegrees(Math.atan2(v, u)) + 360;
					boolean post = edge && Math.abs(a % 45 - 22.5) > 19.5;
					for (int h = 17; h <= 20; h++) {
						put(cu + u, h, cz + v, !edge ? AIR : post ? dress.beam : h == 17 ? dress.plank : h == 20 ? dress.beam : h == 18 && Math.abs(a % 45 - 22.5) < 8 ? dress.cloth : AIR);
					}
				}
			}
		}
		for (int k = 0; k <= 13; k++) { // le toit : une flèche un peu bombée
			double now = 9.6 * Math.pow(1 - k / 14.0, 1.18);
			for (int u = -10; u <= 10; u++) {
				for (int v = -10; v <= 10; v++) {
					double r = Math.hypot(u, v);
					if (r <= now && (r > now - 2.4 || k > 9)) {
						put(cu + u, 21 + k, cz + v, k == 0 || k == 6 ? dress.trim : roof(side * (cu + u), 21 + k, cz + v));
					}
				}
			}
		}
		fill(cu, 34, cz, cu, 37, cz, dress.post);
		put(cu, 38, cz, dress.lamp);
		for (int k = 0; k < 4; k++) { // le fanion
			put(cu + 1 + k, 36, cz, k < 3 ? dress.cloth : AIR);
			put(cu + 1 + k, 37, cz, k < 2 ? dress.cloth2 : k == 2 ? dress.cloth : AIR);
		}
		put(cu, 20, cz, dress.hung);
		fill(cu, 21, cz, cu, 30, cz, dress.beam);
		put(cu, 7, cz, dress.hung);
		put(cu, 15, cz, dress.hung);
		// les portes : la salle de garde, le chemin de ronde, la cour, la corniche au sud
		fill(48, 0, cz - s * 7, 50, 2, cz - s * 4, AIR);
		fill(47, 9, cz - s * 8, 51, 11, cz - s * 4, AIR);
		fill(cu + 4, 9, s * 15, cu + 7, 11, s * 16, AIR);
		if (s > 0) {
			fill(42, 9, 11, cu - 4, 11, 13, AIR);
			fill(42, 8, 11, cu - 4, 8, 13, dress.plank);
		}
		fill(cu + 4, 8, s * 15, cu + 7, 8, s * 16, dress.plank);
		climb(cu + 4, 0, 16, cz, EAST);
		put(cu + 5, 8, cz, dress.wall);
		put(cu + 5, 16, cz, dress.trim);
		fill(cu + 5, 3, cz, cu + 5, 4, cz, dress.wall);
		fill(cu + 5, 12, cz, cu + 5, 13, cz, dress.wall);
		put(cu, 3, cz, glow);
		put(cu, 11, cz, glow);
		for (int u = -3; u <= 3; u++) { // une croisée de poutres sous chaque plancher, un tapis rond en bas
			for (int v = -3; v <= 3; v++) {
				if ((u == 0) != (v == 0)) {
					put(cu + u, 7, cz + v, dress.beam);
					put(cu + u, 15, cz + v, dress.beam);
				}
				if (Math.hypot(u, v) < 2.3 && empty(cu + u, 0, cz + v)) {
					put(cu + u, 0, cz + v, dress.carpet);
				}
			}
		}
		put(cu - 3, 0, cz + s * 2, dress.plank);
		put(cu - 3, 1, cz + s * 2, dress.lamp);
		put(cu - 2, 0, cz + s * 3, hay);
		put(cu - 3, 9, cz - 2, dress.plank);
		put(cu - 3, 10, cz - 2, dress.candle);
	}

	// ------------------------------------------------------------------ la corniche du sud

	/** Distance à l'axe de la corniche ; négative vers la place. */
	private static double bow(double u, double z) {
		return u >= 23 ? z - 12 : z < 6 ? 99 : Math.hypot(u, z) - BOW;
	}

	/** Chemin parcouru le long de la corniche depuis le milieu. */
	private static double bowAt(double u, double z) {
		return u >= 23 ? BOW_LONG + u - 23 : (Math.PI / 2 - Math.atan2(z, u)) * BOW;
	}

	private void cornice() {
		for (int u = 0; u <= 43; u++) {
			for (int z = 6; z <= 31; z++) {
				double d = bow(u, z);
				if (Math.abs(d) > 3.4) {
					continue;
				}
				int x = side * u;
				double at = bowAt(u, z);
				double bay = Math.abs(at / 7.1 - Math.round(at / 7.1)) * 7.1; // 0 : au milieu d'une pile
				int no = (int) Math.floor(at / 7.1);
				if (u >= 23) { // le socle, en encorbellement au-dessus du vide
					for (int h = -8; h < 0; h++) {
						if (d < 3.1 + h * 0.75 + 1.5) {
							put(u, h, z, h == -2 && d > 1.2 ? dress.trim : stone(x, h, z));
						}
					}
					put(u, -1, z, slabOf(u, z));
				}
				boolean pile = bay < 1.1;
				double spring = 3.2 + 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow((3.55 - bay) / 2.7, 2)));
				if (Math.abs(d) <= 2.5) {
					boolean face = Math.abs(d) > 1.5;
					for (int h = 0; h <= 8; h++) {
						byte b = h == 8 ? face ? dress.trim : dress.plank : h == 7 ? stone(x, h, z) : face && pile ? h == 0 || h == 4 ? pale : wall(x, h, z) : face && h > spring ? bay > 3 ? dress.trim : wall(x, h, z) : KEEP;
						put(u, h, z, b);
					}
					if (d > 1.5 && !pile) { // côté vide : un muret, et des échoppes une travée sur deux
						put(u, 0, z, no % 2 == 0 ? dress.plank : stone(x, 0, z));
						put(u, 1, z, no % 2 == 0 ? speck(u, 91, z) < 0.35 ? dress.candle : speck(u, 92, z) < 0.3 ? hay : AIR : stoneSlab);
					}
				}
				// le garde-corps du haut
				if (d > 1.6 && d <= 2.5) {
					put(u, 9, z, wall(x, 9, z));
					put(u, 10, z, bay < 2 ? pale : AIR);
				} else if (d < -1.6 && d >= -2.5) {
					put(u, 9, z, pile ? dress.post : rail);
					put(u, 10, z, pile ? dress.lamp : AIR);
				}
				// deux abris de bois au-dessus du chemin
				if (no == 1 || no == 4) {
					if (Math.abs(d) > 1.6 && Math.abs(d) <= 2.5 && bay < 0.8) {
						fill(u, 9, z, u, 12, z, dress.beam);
					}
					if (Math.abs(d) <= 3.4) {
						double off = Math.abs(d);
						put(u, off < 1 ? 14 : off < 2.2 ? 13 : 12, z, roof(x, 13, z));
						put(u, 12, z, Math.abs(d) <= 1 && bay < 0.6 ? dress.beam : off < 2.2 ? AIR : KEEP);
					}
				}
				// les toiles des échoppes, tendues vers le tablier
				if (d < -2.5 && d >= -3.4 && no % 2 == 0 && !pile) {
					put(u, 4, z, (int) at % 3 == 0 ? dress.cloth2 : dress.cloth);
				}
				if (Math.abs(d) < 0.6 && bay > 3.2) {
					put(u, 6, z, dress.hung);
				}
			}
		}
		// deux échelles : du tablier à la corniche
		climb(35, 0, 8, 11, SOUTH);
		fill(34, 0, 12, 36, 8, 12, (x, h, z) -> Math.abs(x) == 35 || h == 8 ? dress.beam : KEEP);
		fill(34, 9, 11, 36, 11, 11, AIR);
		put(35, 9, 10, AIR);
		climb(8, 0, 8, 24, SOUTH);
		fill(8, 0, 25, 8, 8, 25, dress.beam);
		// des porteurs de pierre, sous la corniche et sous la galerie
		bearer(38, -24, 13, 1.7, false);
		bearer(38, -24, -14, 1.7, side < 0);
	}

	/** Un porteur : un géant de pierre debout contre la pile, les bras levés, qui soutient ce qu'il y a au-dessus. */
	private void bearer(int cu, int h, int cz, double size, boolean broken) {
		int r = (int) (size * 3);
		fill(cu - 3, h - 3, cz - 3, 43, h - 1, cz + 3, (x, y, z) -> Math.abs(x) - cu + (h - 1 - y) * 2 > -3 ? y == h - 1 ? pale : stone(x, y, z) : KEEP);
		for (int u = cu - r; u <= cu + r; u++) {
			for (int z = cz - r; z <= cz + r; z++) {
				for (int k = 0; k <= size * 9.6; k++) {
					double y = k / size;
					double a = (u - cu) / size;
					double b = Math.abs(z - cz) / size;
					boolean leg = y < 3.4 && Math.hypot(a, b - 0.75) < 0.75;
					boolean skirt = y > 2.2 && y < 4 && Math.hypot(a, b * 0.8) < 1.35;
					boolean chest = y >= 4 && y < 6.6 && Math.hypot(a * 1.3, b * 0.75) < 1.1 + (y - 4) * 0.12;
					boolean head = Math.hypot(Math.hypot(a + 0.4, b), y - 7.5) < 0.95;
					boolean arm = y >= 5.6 && y < 9.6 && Math.hypot(a, b - 1.9 - (y < 7 ? (7 - y) * 0.2 - 0.2 : 0)) < 0.6;
					if (broken && (head || arm && z > cz && y > 6.8)) {
						continue;
					}
					if (leg || skirt || chest || head || arm) {
						byte old = see(u, h + k, z);
						if (old == AIR) {
							put(u, h + k, z, skirt ? tuffSmooth : head ? pale : speck(u, k, z) < 0.2 ? andesite : noise(u, k, z, 3, 95) > 0.7 ? moss : pale);
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ le côté nord : galerie, maison, passerelle, pylône

	private void northSide() {
		// la galerie suspendue : tout droit, puis autour de la place, devant la géante
		for (int u = 0; u <= 43; u++) {
			for (int z = -27; z <= -8; z++) {
				double d = u >= 19 ? -z - 13 : Math.hypot(u, z) - 23;
				if (Math.abs(d) > 1.6 || u < 19 && z > -9) {
					continue;
				}
				double at = u >= 19 ? 40 + u : (Math.PI / 2 - Math.atan2(-z, u)) * 23;
				boolean lost = speck(u, 101, z) < 0.06;
				put(u, GALLERY - 1, z, lost ? woodSlab : Math.abs(d) > 0.8 ? beam : spruce);
				fill(u, GALLERY, z, u, GALLERY + 2, z, AIR);
				if (d > 0.8 && Math.floorMod((int) at, 9) != 4) {
					put(u, GALLERY, z, rail);
				}
				if (Math.floorMod((int) at, 6) == 0) { // les jambes de force
					put(u, GALLERY - 2, z, beam);
					if (d < -0.6 && u >= 19) {
						put(u, GALLERY - 3, z + 1, beam);
						put(u, GALLERY - 4, z + 2, beam);
					}
				}
			}
		}
		for (int k = 0; k < 4; k++) { // les chaînes qui la tiennent, au bord de la place
			double a = Math.toRadians(-52 - k * 12);
			int u = (int) Math.round(Math.cos(a) * 21.4);
			int z = (int) Math.round(Math.sin(a) * 21.4);
			put(u, GALLERY - 1, z, beam);
			for (int h = GALLERY; h < -1; h++) {
				if (empty(u, h, z)) {
					put(u, h, z, chain);
				}
			}
			put(u, -1, z, pale);
		}
		// l'escalier de la galerie au tablier
		for (int z = -11; z <= -10; z++) {
			fill(20, GALLERY - 1, z, 21, GALLERY - 1, z, spruce);
			fill(20, GALLERY, z, 21, GALLERY + 3, z, AIR);
			flight(22, GALLERY, z, EAST, 6, 0, woodStair, beam);
			fill(28, -1, z, 30, -1, z, spruce);
			fill(28, 0, z, 30, 2, z, AIR);
		}
		// la maison du pontier, accrochée au parapet
		house(39, -15, 3, 4, SOUTH);
		// la passerelle vers la géante
		for (int z = -10; z >= -38; z--) {
			for (int u = 30; u <= 34; u++) {
				boolean edge = u == 30 || u == 34;
				put(u, -1, z, edge ? z % 5 == 0 ? beam : AIR : speck(u, 103, z) < 0.12 ? oak : spruce);
				fill(u, 0, z, u, 3, z, AIR);
				if (edge && z < -11 && !(u == 30 && z <= -17 && z >= -19) && !(u == 30 && z <= -33)) {
					put(u, -1, z, beam);
					put(u, 0, z, rail);
				}
			}
			if (z % 9 == 0) { // des portiques qui portent les lanternes
				fill(30, 0, z, 30, 3, z, beam);
				fill(34, 0, z, 34, 3, z, beam);
				fill(30, 4, z, 34, 4, z, beam);
				put(32, 3, z, hung);
			}
		}
		fill(31, -2, -9, 33, -2, -38, (x, h, z) -> Math.abs(x) == 32 ? beam : KEEP);
	}

	/** Une petite maison à pignon : murs du camp, colombages, toit à deux pans ; la porte s'ouvre vers {@code door} (nord ou sud). */
	private void house(int cu, int cz, int hw, int hd, int door) {
		int face = door == SOUTH ? 1 : -1;
		for (int u = cu - hw; u <= cu + hw; u++) {
			for (int z = cz - hd; z <= cz + hd; z++) {
				int a = Math.abs(u - cu);
				int b = (z - cz) * face;
				boolean rim = a == hw || Math.abs(b) == hd;
				boolean corner = a == hw && Math.abs(b) == hd;
				put(u, -1, z, rim ? dress.beam : dress.plank);
				put(u, -2, z, rim && (a == hw || a == 0) ? dress.beam : KEEP);
				for (int h = 0; h <= 4; h++) {
					boolean open = b == hd && a == 0 && h < 3;
					boolean window = rim && !corner && h == 2 && (Math.abs(b) == hd ? a == 2 && b < 0 || a == 0 && b < 0 : Math.abs(b) == 1);
					put(u, h, z, open || !rim ? AIR : window ? dress.flame2 : corner || h == 4 ? dress.beam : h == 0 ? pale : calciteOr(u, h, z));
				}
			}
		}
		for (int k = 0; k <= hw + 1; k++) { // les deux pans
			for (int z = cz - hd - 1; z <= cz + hd + 1; z++) {
				for (int s = -1; s <= 1; s += 2) {
					int u = cu + s * (hw + 1 - k);
					put(u, 4 + k, z, k == hw + 1 ? dress.trim : step(dress.roofStair, s > 0 ? WEST : EAST));
					if (k > 0 && k <= hw && Math.abs(z - cz) == hd) {
						put(u, 4 + k - 1, z, dress.wall);
					}
				}
			}
		}
		put(cu, 4 + hw, cz - face * hd, dress.flame);
		put(cu, 3, cz, dress.hung);
		put(cu, 4, cz, dress.beam);
		put(cu - 1, 4, cz, dress.beam);
		put(cu + 1, 4, cz, dress.beam);
		put(cu - 2, 4, cz, dress.beam);
		put(cu + 2, 4, cz, dress.beam);
		put(cu - 2, 0, cz - face * 3, dress.carpet);
		put(cu - 1, 0, cz - face * 3, dress.carpet);
		put(cu + 2, 0, cz - face * 3, books);
		put(cu + 2, 1, cz - face * 3, books);
		put(cu + 2, 0, cz, dress.plank);
		put(cu + 2, 1, cz, dress.candle);
		// la cheminée, les étais au-dessus du vide
		fill(cu + hw, 5, cz - face * 2, cu + hw, 10, cz - face * 2, dress.wall);
		put(cu + hw, 11, cz - face * 2, dress.post);
		for (int s = -1; s <= 1; s += 2) {
			line(side * (cu + s * hw), -3, cz - face * hd, side * (cu + s * hw), -12, cz + face * (hd + 2), 0, dress.beam);
		}
		put(cu - 1, 3, cz + face * (hd + 1), dress.beam);
		put(cu - 1, 2, cz + face * (hd + 1), dress.hung);
	}

	private byte calciteOr(int u, int h, int z) {
		return speck(u, h, z) < 0.3 ? dress.worn : dress.wall;
	}

	/** Le pylône : une pile fine qui sort des nuages, une hune à +17, une poulie au sommet. */
	private void pylon() {
		int cu = 26;
		int cz = -18;
		for (int h = -DEPTH; h <= 36; h++) {
			double r = h < -8 ? 3 - (h + 8) * 0.03 : h < 15 ? 2 : h < 30 ? 1.4 : 1;
			int n = (int) Math.round(r + (Math.floorMod(h, 12) == 0 && h < 30 ? 1 : 0));
			for (int u = cu - n; u <= cu + n; u++) {
				for (int z = cz - n; z <= cz + n; z++) {
					boolean corner = Math.abs(u - cu) == n && Math.abs(z - cz) == n;
					put(u, h, z, corner && h > -8 ? n > 1 ? AIR : pale : Math.floorMod(h, 12) == 0 ? dress.trim : h > -8 ? wall(side * u, h, z) : stone(side * u, h, z));
				}
			}
		}
		// la hune
		for (int u = cu - 4; u <= cu + 4; u++) {
			for (int z = cz - 4; z <= cz + 4; z++) {
				int d = Math.max(Math.abs(u - cu), Math.abs(z - cz));
				if (d <= 1) {
					continue;
				}
				put(u, 16, z, d == 4 ? dress.beam : dress.plank);
				if (d == 3 && (u == cu || z == cz)) {
					put(u, 15, z, dress.beam);
				}
				fill(u, 17, z, u, 20, z, AIR);
				if (d == 4) {
					put(u, 17, z, Math.abs(u - cu) == 4 && Math.abs(z - cz) == 4 ? dress.post : rail);
					if (Math.abs(u - cu) == 4 && Math.abs(z - cz) == 4) {
						put(u, 18, z, dress.lamp);
					}
				}
			}
		}
		// l'échelle, depuis la passerelle de la géante
		fill(29, -1, cz - 1, 30, -1, cz + 1, spruce);
		fill(28, 0, cz, 28, 15, cz, dress.beam);
		fill(28, -1, cz, 28, -1, cz, dress.beam);
		fill(29, 0, cz - 1, 30, 2, cz + 1, AIR);
		climb(29, 0, 16, cz, WEST);
		put(28, 16, cz, dress.beam);
		// la poulie : deux joues et une grande roue
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				double r = Math.hypot(a, b);
				if (r <= 4.3 && (r > 3 || a == 0 || b == 0)) {
					put(cu + a, 33 + b, cz, r > 3 ? steel : dress.trim);
				}
			}
		}
		put(cu, 33, cz - 1, gold);
		put(cu, 33, cz + 1, gold);
		banner(cu, 14, cz - 3, 7, false);
		banner(cu, 14, cz + 3, 7, false);
	}

	// ------------------------------------------------------------------ dessous : salles de service, cale, genoux

	private void serviceRooms() {
		int f = SERVICE;
		// la passerelle suspendue sous l'arche, puis le couloir dans la maçonnerie
		for (int u = 16; u <= 60; u++) {
			boolean open = u < 34;
			for (int z = -2; z <= 2; z++) {
				boolean edge = Math.abs(z) == 2;
				if (open) {
					put(u, f - 1, z, edge ? beam : speck(u, 111, z) < 0.1 ? oak : spruce);
					fill(u, f, z, u, f + 3, z, AIR);
					if (edge) {
						put(u, f, z, rail);
					}
					if (edge && u % 5 == 0) {
						for (int h = f + 1; h < -3 && !solid(u, h, z); h++) {
							put(u, h, z, chain);
						}
					}
				} else if (!edge || u % 6 == 0) {
					int high = edge ? 2 : 3;
					put(u, f - 1, z, tiles);
					fill(u, f, z, u, f + high, z, AIR);
				}
			}
			if (!open && u % 6 == 0) {
				put(u, f, 2, dress.lamp);
				put(u, f, -2, dress.lamp);
				put(u, f + 2, 0, glow);
			} else if (open && u % 6 == 0) {
				put(u, f + 2, 0, glow);
			}
		}
		// la salle des contrepoids, dans la première pile
		fill(45, f - 1, -8, 54, f - 1, 8, (x, h, z) -> Math.floorMod(x, 3) == 0 || Math.floorMod(z, 4) == 0 ? tiles : dress.tile);
		fill(45, f, -8, 54, f + 5, 8, AIR);
		for (int s = -1; s <= 1; s += 2) {
			for (int u : new int[] { 46, 53 }) {
				fill(u, f, s * 4, u, f + 5, s * 4, (x, h, z) -> h == f + 3 ? dress.trim : dress.wall);
				put(u, f + 2, s * 4, dress.glow);
			}
			fill(49, f + 1, s * 5, 50, f + 2, s * 6, steel); // les contrepoids des herses
			fill(49, f + 3, s * 5, 49, f + 5, s * 5, chain);
			put(45, f, s * 7, hay);
			put(54, f, s * 8, oak);
			put(54, f + 1, s * 8, dress.lamp);
			fill(46, f + 5, s * 4, 53, f + 5, s * 4, dress.beam);
		}
		put(49, f + 4, 0, glow);
		put(47, f + 2, 0, glow);
		put(52, f + 2, 7, glow);
		put(52, f + 2, -7, glow);
		// de la salle à la galerie du nord : cinq marches, puis une porte dans la pile
		fill(48, f, -9, 50, f + 4, -9, AIR);
		flight(49, f, -8, NORTH, 5, 1, dress.stair, dress.wall);
		fill(48, GALLERY - 1, -15, 50, GALLERY - 1, -13, tiles);
		fill(48, GALLERY, -14, 50, GALLERY + 2, -13, AIR);
		fill(42, GALLERY - 1, -14, 50, GALLERY - 1, -12, tiles);
		fill(42, GALLERY, -14, 50, GALLERY + 2, -12, AIR);
		put(46, GALLERY + 2, -13, dress.hung);
		// vers le sud : une plate-forme au-dessus du vide, un poste de guet
		fill(48, f, 9, 50, f + 4, 9, AIR);
		flight(49, f, 8, SOUTH, 5, 1, dress.stair, dress.wall);
		fill(42, GALLERY - 1, 12, 50, GALLERY - 1, 14, tiles);
		fill(42, GALLERY, 12, 50, GALLERY + 2, 14, AIR);
		put(46, GALLERY + 2, 13, dress.hung);
		for (int u = 23; u <= 42; u++) { // la galerie du sud, plus courte, sous la corniche
			for (int z = 15; z <= 17; z++) {
				put(u, GALLERY - 1, z, z == 17 ? beam : speck(u, 112, z) < 0.1 ? oak : spruce);
				put(u, GALLERY, z, z == 17 ? rail : AIR);
				fill(u, GALLERY + 1, z, u, GALLERY + 2, z, AIR);
			}
			if (u % 6 == 0) {
				fill(u, GALLERY + 1, 17, u, -2, 17, chain);
				put(u, -1, 17, beam);
				put(u, -1, 16, beam);
				put(u, -1, 15, beam);
				put(u, GALLERY + 2, 15, dress.hung);
				put(u, GALLERY + 3, 15, chain);
				fill(u, GALLERY + 4, 15, u, -2, 15, chain);
			}
		}
		fill(41, GALLERY - 1, 12, 43, GALLERY - 1, 17, spruce);
		fill(41, GALLERY, 12, 43, GALLERY + 2, 16, AIR);
		// du sud de la galerie jusque sous la place : une descente vers la cale
		fill(20, GALLERY - 1, 15, 23, GALLERY - 1, 17, spruce);
		fill(20, GALLERY, 15, 23, GALLERY + 2, 16, AIR);
		fill(20, GALLERY, 17, 23, GALLERY, 17, rail);
		// le grand escalier du camp
		fill(55, f, -1, 58, f + 3, 1, AIR);
		flight(59, f, 0, EAST, 11, 1, dress.stair, dress.wall);
		for (int u = 63; u <= 70; u++) {
			put(u, 0, 2, u % 3 == 0 ? dress.post : rail);
			put(u, 0, -2, u % 3 == 0 ? dress.post : rail);
		}
		for (int z = -2; z <= 2; z++) {
			put(63, 0, z, Math.abs(z) == 2 ? dress.post : rail);
		}
		put(63, 1, 2, dress.lamp);
		put(63, 1, -2, dress.lamp);
		put(61, f + 4, 0, glow);
		// deux réserves de chaque côté de l'escalier
		for (int s = -1; s <= 1; s += 2) {
			fill(57, f - 1, s * 3, 69, f - 1, s * 10, (x, h, z) -> (Math.abs(x) + z & 1) == 0 ? tiles : dress.wall);
			fill(57, f, s * 4, 69, f + 4, s * 10, AIR);
			fill(57, f, s * 2, 57, f + 2, s * 3, AIR);
			for (int u = 59; u <= 68; u += 3) {
				double r = speck(u, 113, s);
				put(u, f, s * 10, r < 0.4 ? oak : r < 0.7 ? hay : books);
				put(u, f + 1, s * 10, r < 0.3 ? oak : r < 0.7 ? AIR : books);
				put(u + 1, f, s * 10, r < 0.5 ? dress.plank : AIR);
				if (u == 62) {
					fill(u, f, s * 7, u, f + 4, s * 7, dress.beam);
					put(u, f + 2, s * 7, dress.glow);
				}
			}
			put(60, f + 4, s * 6, dress.hung);
			put(66, f + 4, s * 6, dress.hung);
			put(66, f + 2, s * 7, glow);
			put(58, f + 2, s * 7, glow);
			put(69, f + 3, s * 4, glow);
			for (int u = 57; u <= 69; u++) { // des poutres au plafond, une frise, un tapis, une table
				if (u % 4 == 1) {
					fill(u, f + 4, s * 4, u, f + 4, s * 10, dress.beam);
				}
				put(u, f + 3, s * 11, u % 4 == 1 ? dress.cloth : dress.trim);
				put(u, f + 2, s * 11, u % 4 == 1 ? dress.cloth2 : KEEP);
			}
			fill(64, f, s * 5, 67, f, s * 6, dress.carpet);
			put(69, f, s * 7, dress.plank);
			put(69, f + 1, s * 7, dress.candle);
			put(69, f, s * 8, dress.plank);
			put(69, f + 1, s * 8, dress.lamp);
		}
	}

	/** La cale : sous la place, entre les mains de la géante ; en bas, ses genoux. */
	private void hall() {
		int f = SERVICE;
		for (int u = 0; u <= 17; u++) {
			for (int z = -17; z <= 17; z++) {
				double r = Math.hypot(u, z);
				if (r > 16.6 || r <= 3.7) {
					continue;
				}
				for (int h = f; h <= -6; h++) {
					if (body(u, h, z) > 0 || h < f + 4 && r < 14 && z > -9) {
						put(u, h, z, AIR);
					}
				}
				boolean beamed = Math.abs(r - 8) < 0.6 || Math.abs(r - 15.8) < 0.7 || u == 0 || Math.floorMod(z, 6) == 0;
				boolean hole = u >= 9 && u <= 13 && z >= -5 && z <= 0 || u >= 4 && u <= 7 && z >= 5 && z <= 9;
				if (!hole) {
					put(u, f - 1, z, beamed ? beam : speck(u, 121, z) < 0.12 ? oak : spruce);
				}
				if (r > 15.6 && Math.abs(z) > 2) {
					put(u, f, z, empty(u, f, z) ? rail : KEEP);
				}
			}
		}
		for (int i = 0; i < 5; i++) { // des étais entre les genoux et la place, avec leurs lanternes
			double a = Math.toRadians(-70 + i * 35);
			int u = (int) Math.round(Math.cos(a) * 12.6);
			int z = (int) Math.round(Math.sin(a) * 12.6);
			if (i == 2) {
				u = 15;
				z = 4;
			}
			fill(u, -17, z, u, -6, z, (x, h, v) -> h == f ? dress.trim : h == -6 ? dress.beam : wood);
			put(u, f + 3, z, dress.glow);
		}
		put(6, f + 3, 0, glow);
		put(2, f + 3, 10, glow);
		// de la cale aux genoux
		flight(11, LAP, 0, NORTH, 4, 1, woodStair, beam);
		fill(10, f - 1, -5, 12, f - 1, -4, spruce);
		for (int h = LAP; h < f; h++) {
			put(9, h, -6, beam);
			put(13, h, -6, beam);
		}
		for (int z = -5; z <= 0; z++) {
			put(9, f - 1, z, beam);
			put(13, f - 1, z, beam);
			put(9, f, z, z > -4 ? rail : AIR);
			put(13, f, z, z > -4 ? rail : AIR);
		}
		fill(10, f, 1, 12, f, 1, rail);
		fill(9, f, 1, 13, f - 1, 1, (x, h, z) -> h == f - 1 ? beam : rail);
		// de la cale à la galerie du sud
		fill(14, f - 1, 9, 17, f - 1, 13, (x, h, z) -> Math.hypot(x, z) < 19.5 ? spruce : KEEP);
		for (int z = -30; z <= 6; z += 12) { // de la lumière entre les cuisses
			put(8, LAP + 1, z, empty(8, LAP + 1, z) ? glow : KEEP);
		}
		// des campements d'ouvriers sur les genoux
		for (int[] c : new int[][] { { 12, -12 }, { 12, -24 }, { 11, 8 } }) {
			int h = topOf(c[0], c[1], -30, -12);
			if (h > -20) {
				put(c[0], h, c[1], c[1] == -24 ? hay : oak);
				put(c[0] + 1, topOf(c[0] + 1, c[1], -30, -12), c[1], dress.lamp);
			}
		}
	}

	/** Première case vide au-dessus du dernier bloc de cette colonne, entre ces hauteurs. */
	private int topOf(int u, int z, int low, int high) {
		for (int h = high; h > low; h--) {
			if (solid(u, h - 1, z) && empty(u, h, z)) {
				return h;
			}
		}
		return low;
	}

	// ------------------------------------------------------------------ l'échafaudage et les chaînes

	/** En raid, la nuque qui porte la tête du boss : elle part des épaules et s'avance jusque sous lui. */
	private void neck() {
		for (int h = 4; h < HEAD.getY() - FLOOR; h++) {
			double cz = -43 + (h - 4) * 9.0 / 7;
			for (int x = -7; x <= 7; x++) {
				for (int z = -52; z <= -28; z++) {
					double d = Math.hypot(x / 6.4, (z - cz) / 5.4) - 1;
					if (d <= 0) {
						set(x, h, z, flesh(x, h, z, d * 5));
					}
				}
			}
		}
	}

	private void chest() {
		// une coursive de planches devant sa poitrine, tenue par des chaînes
		for (int u = 0; u <= 33; u++) {
			for (int z = -38; z <= -35; z++) {
				boolean edge = z == -35;
				put(u, -1, z, edge || u % 6 == 0 ? beam : speck(u, 131, z) < 0.12 ? oak : spruce);
				fill(u, 0, z, u, 3, z, AIR);
				if (edge && u < 24) {
					put(u, 0, z, u % 6 == 0 ? beam : rail);
					put(u, 1, z, u % 6 == 0 ? dress.lamp : AIR);
				}
			}
			if (u % 6 == 3 && u < 30) { // les équerres plantées dans la pierre
				line(side * u, -2, -36, side * u, -6, -41, 0, beam);
			}
		}
		// l'escalier vers ses genoux
		for (int z = -34; z <= -33; z++) {
			flight(10, LAP, z, EAST, 15, 0, woodStair, beam);
			fill(25, -1, z, 30, -1, z, spruce);
			fill(25, 0, z, 30, 2, z, AIR);
		}
		fill(25, 0, -35, 30, 0, -35, AIR);
		fill(25, -1, -32, 29, -1, -32, beam);
		fill(25, 0, -32, 29, 0, -32, rail);
		for (int u = 12; u <= 24; u += 4) {
			for (int h = LAP - 2; h < LAP + u - 11; h++) {
				put(u, h, -32, h > LAP - 1 || empty(u, h, -32) ? beam : KEEP);
			}
			put(u, LAP + u - 10, -32, rail);
			put(u, LAP + u - 11, -32, beam);
		}
		for (int u = 7; u <= 9; u++) {
			for (int z = -35; z <= -32; z++) {
				if (!solid(u, LAP - 1, z)) {
					put(u, LAP - 1, z, spruce);
				}
				fill(u, LAP, z, u, LAP + 2, z, AIR);
			}
		}
	}

	/** Les énormes chaînes : des maillons couchés et debout, l'un dans l'autre. */
	private void links(double u0, double h0, double z0, double u1, double h1, double z1, double sag) {
		double du = u1 - u0;
		double dz = z1 - z0;
		double flat = Math.hypot(du, dz);
		double len = Math.sqrt(flat * flat + (h1 - h0) * (h1 - h0));
		double nu = -dz / flat;
		double nz = du / flat;
		for (double s = 0; s <= len; s += 0.5) {
			double t = s / len;
			double u = u0 + du * t;
			double h = h0 + (h1 - h0) * t - sag * 4 * t * (1 - t);
			double z = z0 + dz * t;
			double k = s % 8;
			boolean lying = k < 4;
			double in = k % 4;
			boolean end = in < 0.8 || in > 3.2;
			for (int e = -1; e <= 1; e++) {
				if (end && e != 0 || !end && e == 0) {
					continue;
				}
				int a = (int) Math.round(u + (lying ? nu * e * 1.2 : 0));
				int b = (int) Math.round(h + (lying ? 0 : e));
				int c = (int) Math.round(z + (lying ? nz * e * 1.2 : 0));
				if (empty(a, b, c)) {
					put(a, b, c, speck(a, b, c) < 0.14 ? dress.trimWorn : steel);
				}
			}
		}
	}

	/** Un chemin de planches posé entre deux chaînes tendues. */
	private void catwalk(int u0, int h0, int z0, int u1, int h1, int z1, double sag) {
		double du = u1 - u0;
		double dz = z1 - z0;
		double flat = Math.hypot(du, dz);
		for (int pass = 0; pass < 2; pass++) {
			for (int u = Math.min(u0, u1) - 3; u <= Math.max(u0, u1) + 3; u++) {
				for (int z = Math.min(z0, z1) - 3; z <= Math.max(z0, z1) + 3; z++) {
					double t = ((u - u0) * du + (z - z0) * dz) / (flat * flat);
					double off = Math.abs((u - u0) * dz - (z - z0) * du) / flat;
					if (t < 0 || t > 1 || off > 2.3) {
						continue;
					}
					int h = (int) Math.round(h0 + (h1 - h0) * t - sag * 4 * t * (1 - t));
					boolean edge = off > 1.35;
					if (pass == 0) {
						if (!edge) {
							put(u, h - 1, z, speck(u, 141, z) < 0.15 ? oak : spruce);
							fill(u, h, z, u, h + 2, z, AIR);
						}
					} else if (edge && empty(u, h, z) && !solid(u, h - 1, z)) {
						boolean link = Math.floorMod((int) (t * flat), 4) < 3;
						put(u, h - 1, z, steel);
						put(u, h, z, link ? rail : dress.post);
					}
				}
			}
		}
	}

	private void hauling() {
		// des tours aux pylônes, puis aux épaules de la géante
		fill(39, 17, -17, 42, 20, -13, AIR);
		catwalk(42, 17, -15, 30, 17, -17, 2);
		fill(30, 17, -18, 30, 19, -16, AIR);
		fill(40, 16, -16, 42, 16, -14, dress.plank);
		int shoulder = topOf(26, -46, 5, 20);
		catwalk(26, 17, -22, 26, shoulder, -46, 2.5);
		fill(25, 17, -22, 27, 19, -22, AIR);
		// les grandes chaînes : collier, poignets, chevilles
		links(26, 30, -20, 19, 11, -43, 3);
		links(26, 32, -16, 25, 14, 15, 5);
		links(28, -9, -29, 43, -22, -13, 3);
		links(15, -41, 17, 44, -34, 12, 4);
		links(30, 31, -18, 46, 34, -13, 5);
		// l'ancre de la chaîne sud : un bloc cerclé sur la corniche
		fill(23, 12, 14, 27, 15, 16, (x, h, z) -> h == 12 || h == 15 ? dress.trim : stone(x, h, z));
		fill(23, 9, 15, 27, 11, 16, (x, h, z) -> stone(x, h, z));
		// les treuils de la place : un tambour couché, sa manivelle, sa chaîne vers la corniche
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				double r = Math.hypot(a, b);
				if (r < 2.4) {
					for (int k = 0; k <= 3; k++) {
						put(17 + k, 2 + a, 16 + b, k == 0 || k == 3 ? r > 1.6 ? dress.trim : beam : r > 1.2 ? steel : iron);
					}
				}
			}
		}
		fill(16, 0, 16, 16, 2, 16, beam);
		fill(21, 0, 16, 21, 2, 16, beam);
		put(16, 2, 15, chainX);
		fill(18, 5, 17, 18, 7, 17, chain);
		// la statue brisée, couchée au bord du camp
		ball(side * 43, 1, -12, 1.7, (x, h, z) -> pale);
	}

	// ------------------------------------------------------------------ la loge

	/** La maison des spectateurs, sur une pile de l'ancien pont : une grande baie, une maquette, deux âtres. */
	private void lodgeHouse() {
		int f = LODGE;
		int z0 = LODGE_Z - 13;
		int z1 = LODGE_Z + 13;
		int w = 17;
		for (int x = -w - 3; x <= w + 3; x++) { // la pile, qui s'évase
			turn(x < 0 ? -1 : 1);
			for (int z = z0 - 2; z <= z1 + 2; z++) {
				for (int h = -DEPTH; h < f - 1; h++) {
					double grow = Math.max(0, h - 8) * 0.62;
					double bx = 8 + Math.min(grow, 11);
					double bz = 8 + Math.min(grow * 0.6, 7);
					if (Math.abs(x) <= bx && Math.abs(z - LODGE_Z) + Math.abs(x) * (h < 8 ? 0.35 : 0) <= bz + 1) {
						set(x, h, z, h == 8 || h == 22 ? dress.trim : stone(x, h, z));
					}
				}
			}
		}
		for (int x = -w - 2; x <= w + 2; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = z0 - 2; z <= z1 + 2; z++) {
				boolean in = u < w && z > z0 && z < z1;
				boolean shell = u <= w && z >= z0 && z <= z1 && !in;
				boolean frame = shell && (u % 6 == 5 || u == w && Math.floorMod(z - LODGE_Z, 6) == 0 || u == w && (z == z0 || z == z1));
				double fr = Math.hypot(x, z - LODGE_Z);
				set(x, f - 1, z, u == w + 2 || z == z0 - 2 || z == z1 + 2 ? dress.trim : in && fr < 6.4 ? fr > 5.4 ? dress.trim : fr < 1.5 ? gold : (Math.floorDiv((int) Math.toDegrees(Math.atan2(z - LODGE_Z, u)) + 360, 30) & 1) == 0
					? calcite : dress.tile : (u / 2 + z / 2 & 1) == 0 ? spruce : oak);
				int eave = f + 8;
				int top = eave + (w + 2 - u) * 5 / 9;
				if (shell) {
					for (int h = f; h < top; h++) {
						boolean bay = z == z0 && u <= 14 && h <= f + 7;
						boolean pane = u == w && Math.abs(Math.floorMod(z - LODGE_Z, 6) - 3) <= 1 && h >= f + 2 && h <= f + 5 && Math.abs(z - LODGE_Z) > 3;
						set(x, h, z, frame && !bay || bay && u % 7 == 0 && u > 0 ? dress.beam : bay ? h == f + 7 || h == f && u > 0 ? u % 7 < 2 ? dress.beam : clear : clear : pane ? h == f + 5 ? dress.flame : clear : h == f || h == f + 7 ? pale : wall(x, h, z));
					}
				}
				// le toit, et les fermes de la charpente
				set(x, top, z, u == 0 ? dress.trim : roof(x, top, z));
				set(x, top + 1, z, u == 0 && Math.floorMod(z, 4) == 0 ? dress.post : AIR);
				if (in) {
					set(x, top - 1, z, dress.plank);
					if (Math.floorMod(z - LODGE_Z, 6) == 0) {
						set(x, eave, z, beam);
						set(x, top - 2, z, beam);
						set(x, eave + 1 <= top - 3 && u % 6 == 0 ? eave + 1 : eave, z, beam);
						if (u == 5 || u == 11) {
							set(x, eave - 1, z, chain);
							set(x, eave - 2, z, dress.hung);
						}
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int u = 2; u <= 12; u += 5) { // de grandes consoles de bois sous le plancher
				line(side * u, f - 2, z0 - 2, side * u, f - 11, z0 + 3, 0, dress.beam);
				line(side * u, f - 2, z1 + 2, side * u, f - 11, z1 - 3, 0, dress.beam);
				put(u, f - 3, z0 - 2, dress.hung);
			}
			// un âtre de chaque côté
			fill(w - 2, f, LODGE_Z - 2, w - 1, f + 5, LODGE_Z + 2, (x, h, z) -> Math.abs(z - LODGE_Z) == 2 || h > f + 2 ? h == f + 3 ? dress.trim : dress.wall : AIR);
			fill(w - 1, f, LODGE_Z - 1, w - 1, f + 2, LODGE_Z + 1, dress.worn);
			for (int k = -1; k <= 1; k++) {
				put(w - 2, f, LODGE_Z + k, dress.glow);
				put(w - 2, f + 1, LODGE_Z + k, k == 0 ? dress.flame : AIR);
			}
			put(w - 2, f + 2, LODGE_Z, dress.flame2);
			fill(w - 1, f + 6, LODGE_Z - 1, w - 1, f + 9, LODGE_Z + 1, dress.wall);
			// bancs et tables le long de la baie, tapis, livres, bannières
			for (int u = 3; u <= 13; u += 5) {
				put(u, f, z0 + 2, step(woodStair, SOUTH));
				put(u + 1, f, z0 + 2, step(woodStair, SOUTH));
				put(u + 2, f, z0 + 2, dress.plank);
				put(u + 2, f + 1, z0 + 2, dress.candle);
			}
			fill(7, f, z1 - 1, 15, f + 3, z1 - 1, (x, h, z) -> Math.abs(x) % 4 == 3 ? dress.beam : h == f + 3 ? dress.plank : books);
			fill(12, f, z1 - 4, 14, f, z1 - 3, dress.plank);
			put(13, f + 1, z1 - 3, dress.lamp);
			fill(8, f, LODGE_Z - 7, 13, f, LODGE_Z - 4, (x, h, z) -> (Math.abs(x) == 8 || Math.abs(x) == 13 || z == LODGE_Z - 7 || z == LODGE_Z - 4) ? dress.carpet : KEEP);
			banner(w - 1, f + 7, LODGE_Z - 6, 5, true);
			banner(w - 1, f + 7, LODGE_Z + 6, 5, true);
			brazier(5, f, z0 + 4, 1);
		}
		// la maquette du pont, sur une longue table
		box(-6, f, z1 - 5, 6, f, z1 - 3, (x, h, z) -> Math.abs(x) == 6 || z != z1 - 4 ? spruce : cloud2);
		for (int x = -5; x <= 5; x++) {
			turn(x < 0 ? -1 : 1);
			set(x, f + 1, z1 - 4, Math.abs(x) == 5 || Math.abs(x) == 3 ? dress.post : x == 0 ? carved : dress.slab);
			set(x, f + 2, z1 - 4, Math.abs(x) == 5 ? dress.candle : AIR);
		}
		set(0, f + 1, z1 - 5, carved);
		// la fresque de la géante, sur le mur du fond
		for (int x = -5; x <= 5; x++) {
			for (int h = 0; h <= 6; h++) {
				int u = Math.abs(x);
				byte b = h == 0 || h == 6 || u == 5 ? gold : h == 5 && u < 1 || h == 4 && u < 2 ? pale : h == 3 && u < 4 || h == 2 && (u < 2 || u == 3) ? tuff : h == 1 ? brick : x < 0 ? west.cloth2 : east.cloth2;
				set(x, f + 1 + h, z1, h == 5 && u == 0 ? pearl : b);
			}
		}
	}

	// ------------------------------------------------------------------ finitions

	private void clearPlaces() {
		disc(0, 0, STAGE + 0.5, 0, STAGE_HEIGHT, (x, h, z) -> AIR);
		List<BlockPos> free = new ArrayList<>(CROSSING);
		for (BlockPos p : CROSSING) { // des deux côtés, pour que le terrain reste en miroir
			free.add(new BlockPos(-p.getX(), p.getY(), p.getZ()));
		}
		for (BlockPos p : free) {
			disc(p.getX(), p.getZ(), 3.5, 0, 4, (x, h, z) -> AIR);
			disc(p.getX(), p.getZ(), 3.5, -1, -1, (x, h, z) -> full[get(x, h, z)] ? KEEP : tuffSmooth);
		}
		for (BlockPos p : spawns) {
			carve(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, 3, p.getZ() + 1);
			box(p.getX(), -1, p.getZ(), p.getX(), -1, p.getZ(), chiseled);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			disc(s * 76, 0, 4.4, 0, 5, (x, h, z) -> AIR);
			disc(s * 76, 0, 4.4, -1, -1, (x, h, z) -> {
				double r = Math.hypot(Math.abs(x) - 76, z);
				return r > 3.5 ? dress.trim : r < 1.3 ? gold : r < 2.4 ? dress.cloth : pale;
			});
		}
	}

	// ------------------------------------------------------------------ personne ne reste coincé

	/**
	 * Cherche, comme un marcheur sans aucun sort, les cases d'où l'on ne rejoint pas le milieu, et y pose l'échelle d'un ouvrier
	 * (ou bouche un petit creux). Le bras du raid est absent pendant cette recherche.
	 */
	private void escape() {
		new Rescue().run();
	}

	private final class Rescue {
		private static final int H0 = -DEPTH - 1;
		private static final int LONGEST = 11;
		private final int nx = X * 2 + 7;
		private final int nz = NORTH_END + SOUTH_END + 7;
		private final int ny = DEPTH + UP + 4;
		private final int x0 = -X - 3;
		private final int z0 = -NORTH_END - 3;
		private final byte[] kind = new byte[nx * nz * ny];
		private final byte[] kinds = new byte[128];
		private boolean[] open;

		private int at(int x, int h, int z) {
			int a = x - x0;
			int c = z - z0;
			int b = h - H0;
			return a < 0 || a >= nx || c < 0 || c >= nz || b < 0 || b >= ny ? -1 : (a * nz + c) * ny + b;
		}

		private int x(int i) {
			return i / (ny * nz) + x0;
		}

		private int h(int i) {
			return i % ny + H0;
		}

		private int z(int i) {
			return i / ny % nz + z0;
		}

		private int up(int i, int k) {
			int b = i % ny + k;
			return b < 0 ? 2 : b >= ny ? 0 : kind[i + k];
		}

		private boolean pass(int i, int k) {
			int v = up(i, k);
			return v == 0 || v == 4;
		}

		private boolean stands(int i) {
			int k = kind[i];
			if (k == 4) {
				return pass(i, 1);
			}
			if (k == 1) {
				return pass(i, 1) && pass(i, 2);
			}
			int under = up(i, -1);
			return k == 0 && pass(i, 1) && i % ny > 0 && (under == 2 || under == 4);
		}

		private void steps(int i, java.util.function.IntConsumer out) {
			if (kind[i] == 4 && up(i, 1) != 2 && i % ny + 1 < ny && stands(i + 1)) {
				out.accept(i + 1);
			}
			if ((kind[i] == 4 || up(i, -1) == 4) && i % ny > 0 && stands(i - 1)) {
				out.accept(i - 1);
			}
			for (int s = 0; s < 4; s++) {
				int j = at(x(i) + (s == WEST ? -1 : s == EAST ? 1 : 0), h(i), z(i) + (s == NORTH ? -1 : s == SOUTH ? 1 : 0));
				if (j < 0) {
					continue;
				}
				if (stands(j)) {
					out.accept(j);
				}
				if (pass(i, 2) && j % ny + 1 < ny && kind[j] != 3 && stands(j + 1)) {
					out.accept(j + 1);
				}
				if (pass(j, 0) && pass(j, 1)) {
					int k = j;
					while (k % ny > 0 && pass(k, 0) && !stands(k)) {
						k--;
					}
					if (stands(k)) {
						out.accept(k);
					}
				}
			}
		}

		void run() {
			for (int b = 0; b < 128; b++) {
				try {
					BlockState s = state((byte) b);
					VoxelShape shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
					double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
					kinds[b] = (byte) (s.getBlock() instanceof LadderBlock ? 4 : top <= 0 ? 0 : top <= 0.51 ? 1 : top <= 1.01 ? 2 : 3);
				} catch (IndexOutOfBoundsException e) {
					break;
				}
			}
			for (int i = 0; i < kind.length; i++) {
				int x = x(i);
				int h = h(i);
				int z = z(i);
				kind[i] = piece(x, FLOOR + h, z) == 0 ? 0 : kinds[get(x, h, z)];
			}
			flood();
			for (int pass = 0; pass < 60 && round(); pass++) {
				// jusqu'à ce que tout rejoigne le milieu
			}
		}

		/** Les cases que l'on peut rejoindre par les airs. */
		private void flood() {
			open = new boolean[kind.length];
			int[] todo = new int[kind.length];
			int n = 1;
			todo[0] = at(0, UP + 1, 0);
			open[todo[0]] = true;
			int[] moves = { 1, -1, ny, -ny, ny * nz, -ny * nz };
			while (n > 0) {
				int i = todo[--n];
				int y = i % ny;
				int z = i / ny % nz;
				for (int m = 0; m < 6; m++) {
					int j = i + moves[m];
					if (m == 0 && y == ny - 1 || m == 1 && y == 0 || m == 2 && z == nz - 1 || m == 3 && z == 0 || j < 0 || j >= kind.length || open[j] || !pass(j, 0)) {
						continue;
					}
					open[j] = true;
					todo[n++] = j;
				}
			}
		}

		/** Une passe : vrai si quelque chose a été ajouté. */
		private boolean round() {
			int[] id = new int[kind.length];
			int n = 0;
			int[] cell = new int[1 << 16];
			for (int i = 0; i < kind.length; i++) {
				if (stands(i)) {
					if (n == cell.length) {
						cell = java.util.Arrays.copyOf(cell, n * 2);
					}
					cell[n++] = i;
					id[i] = n;
				}
			}
			int[] from = new int[n * 4];
			int[] next = new int[n * 4];
			int[] first = new int[n + 1];
			int[] edges = { 1 };
			int[][] list = { from, next };
			for (int k = 1; k <= n; k++) {
				int me = k;
				steps(cell[k - 1], j -> {
					if (edges[0] == list[0].length) {
						list[0] = java.util.Arrays.copyOf(list[0], edges[0] * 2);
						list[1] = java.util.Arrays.copyOf(list[1], edges[0] * 2);
					}
					list[0][edges[0]] = me;
					list[1][edges[0]] = first[id[j]];
					first[id[j]] = edges[0]++;
				});
			}
			boolean[] good = new boolean[n + 1];
			int[] todo = new int[n + 1];
			int m = 0;
			int goal = id[at(0, 0, 0)];
			good[goal] = true;
			todo[m++] = goal;
			while (m > 0) {
				int k = todo[--m];
				for (int e = first[k]; e != 0; e = list[1][e]) {
					if (!good[list[0][e]]) {
						good[list[0][e]] = true;
						todo[m++] = list[0][e];
					}
				}
			}
			// les cases perdues, groupées : une réparation par groupe et par passe
			int[] group = new int[n + 1];
			for (int k = 1; k <= n; k++) {
				group[k] = k;
			}
			boolean any = false;
			for (int k = 1; k <= n; k++) {
				if (!good[k] && lost(cell[k - 1])) {
					any = true;
					int me = k;
					steps(cell[k - 1], j -> {
						if (!good[id[j]]) {
							group[root(group, me)] = root(group, id[j]);
						}
					});
				}
			}
			if (!any) {
				return false;
			}
			java.util.Map<Integer, int[]> best = new java.util.TreeMap<>();
			java.util.Map<Integer, List<Integer>> all = new java.util.TreeMap<>();
			for (int k = 1; k <= n; k++) {
				int i = cell[k - 1];
				if (good[k] || !lost(i)) {
					continue;
				}
				int g = root(group, k);
				all.computeIfAbsent(g, v -> new ArrayList<>()).add(i);
				for (int s = 0; s < 4; s++) {
					int j = at(x(i) + (s == WEST ? -1 : s == EAST ? 1 : 0), h(i), z(i) + (s == NORTH ? -1 : s == SOUTH ? 1 : 0));
					if (j < 0 || kind[i] != 0) {
						continue;
					}
					int tall = 0;
					while (tall <= LONGEST && pass(i, tall) && up(j, tall) == 2 && full[get(x(j), h(j) + tall, z(j))]) {
						tall++;
					}
					if (tall < 2 || tall > LONGEST || !pass(i, tall) || !stands(j + tall) || !good[id[j + tall]]) {
						continue;
					}
					int[] old = best.get(g);
					int score = tall * 1000 - Math.abs(z(i)) - Math.abs(x(i));
					if (old == null || score > old[0]) {
						best.put(g, new int[] { score, i, s, tall });
					}
				}
			}
			for (var e : all.entrySet()) {
				int[] b = best.get(e.getKey());
				if (b != null) {
					for (int k = 0; k < b[3]; k++) {
						set(x(b[1]), h(b[1]) + k, z(b[1]), ladder[b[2]]);
						kind[b[1] + k] = 4;
					}
					ladders += b[3];
					continue;
				}
				for (int i : e.getValue()) { // un creux : on le comble ; une saillie au-dessus du vide : une borne, on n'y tient plus
					boolean pit = false;
					for (int side = 0; side < 4 && !pit; side++) {
						int j = at(x(i) + (side == WEST ? -1 : side == EAST ? 1 : 0), h(i), z(i) + (side == NORTH ? -1 : side == SOUTH ? 1 : 0));
						pit = j >= 0 && (stands(j + 1) && good[id[j + 1]] || stands(j + 2) && good[id[j + 2]]);
					}
					byte under = get(x(i), h(i) - 1, z(i));
					byte b1 = kind[i] == 1 ? AIR : !pit ? stonePost : full[under] ? under : tuff;
					set(x(i), h(i), z(i), b1);
					kind[i] = kinds[b1];
				}
			}
			return true;
		}

		private boolean lost(int i) {
			return open[i] && outside(x(i) + 0.5, z(i) + 0.5) < 0.5;
		}

		private static int root(int[] group, int k) {
			while (group[k] != k) {
				group[k] = group[group[k]];
				k = group[k];
			}
			return k;
		}
	}
}
