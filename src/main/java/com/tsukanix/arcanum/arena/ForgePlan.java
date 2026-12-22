package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * La Forge du volcan : une forge de géants au milieu d'un cratère. Au centre, un plateau rond sur un lac de lave ; à l'ouest le quai
 * des minerais, à l'est la halle des lames ; tout autour, des ponts hauts et des chemins bas que la lave noie quand elle monte.
 *
 * <p>Le terrain est le même des deux côtés, en miroir : seul l'habillage change. Tout ce qui est à {@code h >= 0} reste au sec.
 */
public final class ForgePlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon plat et libre du plateau, sur {@link #STAGE_HEIGHT} blocs de haut. */
	public static final int STAGE = 20;
	public static final int STAGE_HEIGHT = 12;
	/** Y du plus haut bloc de lave : au repos, puis aux étapes 1, 2 et 3 ({@link ArenaTide#raise}). */
	public static final List<Integer> LAVA = List.of(FLOOR - 14, FLOOR - 10, FLOOR - 6, FLOOR - 2);
	/** Les quatre bassins de trempe, au ras du plateau : pieds d'une créature debout au fond, au milieu du bassin. */
	public static final List<BlockPos> BASINS = List.of(new BlockPos(-11, FLOOR - 1, -11), new BlockPos(11, FLOOR - 1, -11), new BlockPos(11, FLOOR - 1, 11),
		new BlockPos(-11, FLOOR - 1, 11));
	/** Un bassin va de {@code -BASIN_RADIUS} à {@code +BASIN_RADIUS} autour de son milieu (carré). */
	public static final int BASIN_RADIUS = 2;
	/** Où se tenir pour rallumer chacun des trois grands soufflets (pieds) : nord, sud-ouest, sud-est. */
	public static final List<BlockPos> BELLOWS = List.of(new BlockPos(0, FLOOR + 4, -53), new BlockPos(-42, FLOOR + 4, 38), new BlockPos(42, FLOOR + 4, 38));
	/** Le vieux rail du wagonnet, de la réserve de glace au bord du plateau (pieds, dans l'ordre). Droit entre deux points. */
	public static final List<BlockPos> RAIL = rail();

	private static final int DEPTH = 22;
	private static final int UP = 62;
	private static final int HX = 118;
	private static final int HZ = 112;
	static final int X = 92;
	static final int Z = 72;
	private static final int CORNER = 50;
	/** Hauteur (depuis le sol) du plus haut bloc de lave au repos. */
	private static final int REST = -14;
	static final int CAMP = 4;
	private static final int LODGE = 25;
	private static final int LODGE_Z = -92;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte lava = add(Blocks.LAVA);
	/** Lave qui tombe : la même matière, avec la texture qui descend. Elle ne bouge pas. */
	private final byte fall = add(Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
	private final byte water = add(Blocks.WATER);
	private final byte basalt = add(Blocks.BASALT);
	private final byte basaltX = axis(Blocks.BASALT, Direction.Axis.X);
	private final byte smooth = add(Blocks.SMOOTH_BASALT);
	private final byte column = add(Blocks.POLISHED_BASALT);
	private final byte black = add(Blocks.BLACKSTONE);
	private final byte polished = add(Blocks.POLISHED_BLACKSTONE);
	private final byte brick = add(Blocks.POLISHED_BLACKSTONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
	private final byte carved = add(Blocks.CHISELED_POLISHED_BLACKSTONE);
	private final byte gilded = add(Blocks.GILDED_BLACKSTONE);
	private final byte deep = add(Blocks.DEEPSLATE);
	private final byte deepBrick = add(Blocks.DEEPSLATE_BRICKS);
	private final byte tile = add(Blocks.DEEPSLATE_TILES);
	private final byte tuff = add(Blocks.TUFF);
	private final byte tuffBrick = add(Blocks.TUFF_BRICKS);
	private final byte magma = add(Blocks.MAGMA_BLOCK);
	private final byte redBrick = add(Blocks.RED_NETHER_BRICKS);
	private final byte darkBrick = add(Blocks.NETHER_BRICKS);
	private final byte white = add(Blocks.QUARTZ_BRICKS);
	private final byte copper = add(Blocks.CUT_COPPER.waxed().unaffected());
	private final byte green = add(Blocks.CUT_COPPER.waxed().oxidized());
	private final byte metal = add(Blocks.IRON_BLOCK);
	private final byte steel = add(Blocks.CONCRETE.gray());
	private final byte pale = add(Blocks.CONCRETE.lightGray());
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte dark = add(Blocks.NETHERITE_BLOCK);
	private final byte coal = add(Blocks.CONCRETE.black());
	private final byte rawIron = add(Blocks.RAW_IRON_BLOCK);
	private final byte rawCopper = add(Blocks.RAW_COPPER_BLOCK);
	private final byte rawGold = add(Blocks.RAW_GOLD_BLOCK);
	private final byte plank = add(Blocks.CRIMSON_PLANKS);
	private final byte leather = add(Blocks.DYED_TERRACOTTA.brown());
	private final byte red = add(Blocks.CONCRETE.red());
	private final byte blue = add(Blocks.CONCRETE.blue());
	private final byte ice = add(Blocks.PACKED_ICE);
	private final byte blueIce = add(Blocks.BLUE_ICE);
	private final byte ember = add(Blocks.SHROOMLIGHT);
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte glass = add(Blocks.STAINED_GLASS.orange());
	private final byte clear = add(Blocks.GLASS);
	private final byte beamY = add(Blocks.STRIPPED_CRIMSON_STEM);
	private final byte beamX = axis(Blocks.STRIPPED_CRIMSON_STEM, Direction.Axis.X);
	private final byte beamZ = axis(Blocks.STRIPPED_CRIMSON_STEM, Direction.Axis.Z);
	private final byte[] stair = stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS);
	private final byte[] over = stairsTop(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS);
	private final byte[] tileStair = stairs(Blocks.DEEPSLATE_TILE_STAIRS);
	private final byte slab = add(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
	private final byte tileSlab = add(Blocks.DEEPSLATE_TILE_SLAB);
	private final byte rail = fence(Blocks.NETHER_BRICK_FENCE);
	private final byte railX = add(Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
	private final byte railZ = add(Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
	private final byte railTurn = add(Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.SOUTH_EAST));
	private final byte railUp = add(Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.ASCENDING_NORTH));

	/** Chemins bas, pour x positif : { x, h, z, x, h, z, demi-largeur }. La lave les noie l'un après l'autre. */
	private static final double[][] ROADS = {
		// de chaque camp au pied du plateau, au nord et au sud de la grande chaussée
		{ 66, 4, -20, 54, -4, -20, 2.6 }, { 54, -4, -20, 48, -4, -18, 2.8 }, { 48, -4, -18, 42, -8, -16, 2.8 }, { 42, -8, -16, 34, -12, -13, 2.8 }, { 34, -12, -13, 26, -12, -9, 3 },
		{ 66, 4, 20, 54, -4, 20, 2.6 }, { 54, -4, 20, 48, -4, 18, 2.8 }, { 48, -4, 18, 42, -8, 16, 2.8 }, { 42, -8, 16, 34, -12, 13, 2.8 }, { 34, -12, 13, 26, -12, 9, 3 },
		// la cour des moules, sous le viaduc
		{ 48, -4, -18, 42, -4, -26, 2.8 }, { 40, -4, -31, 40, -4, -33, 9.5 }, { 40, -4, -40, 40, -4, -50, 2.8 }, { 40, -4, -50, 40, 4, -62, 2.8 }, { 33, -4, -27, 23, -9, -20, 2.6 },
		// le crassier, au sud
		{ 48, -4, 18, 46, -8, 27, 2.6 }, { 46, -8, 27, 34, -8, 31, 3.2 }, { 34, -8, 31, 23, -8, 21, 2.6 }, { 34, -8, 31, 24, -4, 43, 2.6 }, { 24, -4, 43, 11, 4, 52, 2.6 } };

	private final List<BlockPos> spawns;
	/** Hauteur des pieds sur le terrain, avant les constructions. */
	private int[][] ground;

	ForgePlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int[] p : new int[][] { { 87, 7 }, { 87, -7 }, { 72, 9 }, { 72, -9 }, { 66, 26 }, { 66, -26 }, { 72, 33 }, { 72, -33 }, { 82, 11 }, { 82, -11 } }) {
				out.add(feet(side * p[0], CAMP, p[1]));
			}
		}
		spawns = List.copyOf(out);
	}

	private byte axis(Block block, Direction.Axis axis) {
		return add(block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
	}

	private static List<BlockPos> rail() {
		List<BlockPos> out = new ArrayList<>();
		for (int x = 56; x > 0; x -= 6) {
			out.add(new BlockPos(x, FLOOR + CAMP, -47));
		}
		for (int[] p : new int[][] { { 4, -47 }, { 4, -42 }, { 4, -36 }, { 2, -32 }, { 0, -28 }, { 0, -24 }, { 0, -21 } }) {
			out.add(new BlockPos(0, FLOOR + p[0], p[1]));
		}
		return List.copyOf(out);
	}

	// ------------------------------------------------------------------ jouer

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

	/** Le plateau rond : plat et dégagé sur {@link #STAGE} blocs de rayon (les bassins sont au ras du sol). */
	@Override
	public BlockPos stage() {
		return center();
	}

	@Override
	public BlockPos base(int team) {
		return feet(team == 1 ? -80 : 80, CAMP, 0);
	}

	@Override
	public List<Integer> tide() {
		return LAVA;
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
		terrain();
		crater();
		spires();
		pedestal();
		chamber();
		causeway();
		viaduct();
		bridge(-1);
		bridge(1);
		catwalks();
		lavaFalls();
		stageFloor();
		claws();
		furnace();
		sideForge(-1);
		sideForge(1);
		hammer();
		moulds();
		for (int side = -1; side <= 1; side += 2) {
			camp(side);
			store(side);
		}
		tracks();
		lodgeHall();
		clutter();
		clear();
		ground = null;
	}

	/** Marche du pont nord ou sud : 4 au loin, 0 près du plateau. */
	private static int slope(int z) {
		return Math.clamp((Math.abs(z) - 27) / 2, 0, CAMP);
	}

	/** Le chemin en anneau autour du plateau : en bas sous la chaussée, à niveau près des ponts nord et sud. */
	private static double ring(double ax, double z) {
		double turn = Math.toDegrees(Math.atan2(Math.abs(z), ax));
		return Math.clamp(-12 + 12 * (turn - 28) / 46, -12, 0);
	}

	private static int natural(int x, int z) {
		int ax = Math.abs(x);
		double d = Math.hypot(ax, z);
		if (d <= 24.3) {
			return 0;
		}
		double s = edge(x, z);
		double shore = 5 * noise(ax, z, 9, 5) + 2 * noise(ax, z, 4, 6);
		if (ax >= 64 || s > -13.5 + shore || Math.hypot(ax, z + 53) < 12.5 || Math.hypot(ax, z - 53) < 13.5 || Math.hypot(ax - 42, z - 42) < 10.5
			|| Math.hypot(ax - 62, z + 47) < 9 || ax > 50 && z > 32 && z < 40) {
			return CAMP;
		}
		double best = -18 + 2.5 * noise(ax, z, 7, 7);
		if (d <= 29.6) {
			return (int) Math.round(ring(ax, z));
		}
		double path = -99;
		double near = 99;
		for (double[] r : ROADS) {
			double dx = r[3] - r[0];
			double dz = r[5] - r[2];
			double k = Math.clamp(((ax - r[0]) * dx + (z - r[2]) * dz) / (dx * dx + dz * dz), 0, 1);
			double far = Math.hypot(ax - r[0] - k * dx, z - r[2] - k * dz) - r[6];
			double h = r[1] + (r[4] - r[1]) * k;
			if (far <= 0) {
				if (near > 0 || h > path) {
					path = h;
				}
				near = Math.min(near, far);
			} else if (near > 0 && far < 12 && noise(r[0] + k * dx, r[2] + k * dz, 6, 8) > 0.56) { // un talus où l'on peut remonter ; ailleurs, à pic
				best = Math.max(best, h - Math.ceil(far));
			}
		}
		return (int) Math.round(near <= 0 ? path : best);
	}

	private int feetAt(int x, int z) {
		return Math.abs(x) > HX || Math.abs(z) > HZ ? CAMP : ground[x + HX][z + HZ];
	}

	private void terrain() {
		ground = new int[HX * 2 + 1][HZ * 2 + 1];
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				ground[x + HX][z + HZ] = natural(x, z);
			}
		}
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				if (edge(x, z) > 10) {
					continue;
				}
				base(x, z, bedrock);
				int g = feetAt(x, z);
				for (int h = -DEPTH; h < g; h++) {
					set(x, h, z, h == g - 1 ? soil(x, h, z) : rock(x, h, z));
				}
				for (int h = Math.max(-DEPTH, g); h <= REST; h++) {
					set(x, h, z, lava);
				}
			}
		}
	}

	private byte soil(int x, int h, int z) {
		double n = noise(x, z, 8, 11) + (speck(x, 1, z) - 0.5) * 0.4;
		if (h <= REST) {
			return magma;
		}
		if (h < CAMP - 1) { // chemins bas : dalles usées et scories
			return n < 0.36 ? smooth : n < 0.56 ? black : n < 0.7 ? cracked : n < 0.8 ? tuff : deep;
		}
		return n < 0.3 ? smooth : n < 0.5 ? tuff : n < 0.62 ? deep : n < 0.76 ? black : n < 0.88 ? tuffBrick : smooth;
	}

	/** Couches de roche penchées, avec des veines rouges. */
	private byte rock(int x, int h, int z) {
		double vein = noise(x, h * 0.6, z, 9, 22);
		if (vein > 0.485 && vein < 0.5 && h > -13) {
			return magma;
		}
		double band = h + 0.1 * z + 7 * noise(x, z, 18, 21) + (speck(x, h, z) - 0.5) * 1.8;
		int k = Math.floorMod((int) Math.floor(band), 19);
		return k < 5 ? basalt : k < 8 ? smooth : k < 12 ? black : k < 14 ? deep : k < 16 ? tuff : k < 17 ? darkBrick : basalt;
	}

	/** Le mur du cratère : gradins abrupts dedans, long versant dehors. */
	private void crater() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = edge(x, z);
				if (s < -7) {
					continue;
				}
				boolean loggia = Math.abs(x) <= 34 && z < 0;
				double bump = loggia ? Math.clamp((31 - Math.abs(x) + 6 * noise(x, z, 8, 45)) / 12.0, 0, 1) : 0;
				double peak = 24 + 26 * noise(x, z, 24, 31) + 6 * noise(x, z, 6, 32);
				double out = Math.max(0, s - 7 - 4 * noise(x, z, 11, 33) - 24 * bump);
				peak -= out * (2.6 + 1.6 * noise(x, z, 14, 34)) + out * out * 0.05;
				if (loggia) {
					peak += (Math.max(peak, LODGE + 6 + 7 * noise(x, z, 8, 46)) - peak) * bump;
					if (z > LODGE_Z + 10) { // la vue reste dégagée
						peak = Math.min(peak, 17 - (z + 82) * 0.6 + 2 * noise(x, z, 5, 47) + Math.max(0, Math.abs(x) - 21) * 2.5);
					}
				}
				double rough = 5 * noise(x, z, 12, 41);
				boolean any = false;
				for (int h = -DEPTH; h < UP && h < peak; h++) {
					double wobble = (noise(x, h, z, 6, 43) - 0.5) * 5;
					double t = s + 6 - rough + wobble;
					if (t > 0 && h < CAMP + 6 + 4.5 * Math.floor(t / 1.5)) {
						set(x, h, z, rock(x, h, z));
						any = true;
					}
				}
				if (any && peak > -DEPTH) {
					base(x, z, bedrock);
				}
			}
		}
		// colonnes de basalte dressées contre le mur
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = edge(x, z);
				if (s < -3.5 || s > 4 || Math.abs(x) < 22 && z < 0) {
					continue;
				}
				int cx = Math.floorDiv(x, 3);
				int cz = Math.floorDiv(z + (cx & 1), 3);
				if (noise(cx, cz, 5, 51) > 0.56) {
					int top = CAMP + 5 + (int) (16 * noise(cx, cz, 4, 52) * (s + 5) / 7) + hash(cx, 3, cz) % 5;
					box(x, 0, z, x, top, z, (a, h, b) -> h == top ? smooth : basalt);
				}
			}
		}
	}

	/** Aiguilles de basalte dans le lac : on ne s'y arrête pas, on s'y cache. */
	private void spires() {
		int[][] at = { { 37, 1 }, { 52, -9 }, { 52, 9 }, { 30, -40 }, { 22, -33 }, { 55, -32 }, { 32, 21 }, { 54, 28 }, { 16, 37 }, { 28, 52 }, { 14, -36 }, { 50, -40 } };
		for (int[] p : at) {
			for (int side = -1; side <= 1; side += 2) {
				for (int k = 0; k < 6; k++) {
					int x = side * (p[0] + hash(p[0], k, p[1]) % 5 - 2);
					int z = p[1] + hash(p[1], k + 9, p[0]) % 5 - 2;
					int top = k == 0 ? 3 : -4 - hash(p[0], k + 20, p[1]) % 8;
					if (p[1] == 1) {
						top = Math.min(top, -7);
					}
					for (int dx = 0; dx < 2; dx++) {
						for (int dz = 0; dz < 2; dz++) {
							if (feetAt(x + dx, z + dz) <= REST + 1) {
								box(x + dx, -DEPTH, z + dz, x + dx, top - (dx + dz) * 2, z + dz, basalt);
							}
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ maçonnerie

	/** Grand mur noir, avec une bande de couleur à chaque hauteur que la lave peut atteindre. */
	private byte wall(int x, int h, int z) {
		if (h == REST + 4) {
			return gilded;
		}
		if (h == REST + 8 || h == REST + 12) {
			return redBrick;
		}
		double r = speck(x, h, z);
		double n = noise(x, h * 1.4, z, 6, 61);
		return h < REST + 2 ? r < 0.3 ? magma : black : n > 0.66 ? r < 0.6 ? cracked : black : n < 0.28 ? r < 0.7 ? deepBrick : tuffBrick : r < 0.1 ? cracked : brick;
	}

	private byte paving(int x, int h, int z) {
		double r = speck(x, h, z);
		double n = noise(x, z, 6, 62);
		return n < 0.35 ? r < 0.7 ? polished : brick : n < 0.7 ? r < 0.8 ? brick : cracked : r < 0.6 ? deepBrick : tile;
	}

	private void lamp(int x, int h, int z) {
		set(x, h, z, carved);
		set(x, h + 1, z, rail);
		set(x, h + 2, z, rail);
		set(x, h + 3, z, lantern);
	}

	private void brazier(int x, int h, int z) {
		set(x, h, z, polished);
		set(x, h + 1, z, ember);
	}

	/** Étendard droit devant un mur tourné vers z ({@code dz}) ; rouge et or à l'ouest, bleu et blanc à l'est. */
	private void banner(int x, int top, int z, int length, boolean west) {
		for (int dx = -1; dx <= 1; dx++) {
			int end = top - length + Math.abs(dx);
			for (int h = end; h <= top; h++) {
				int k = top - h;
				boolean mark = k == 2 || k > 3 && k < length - 1 && dx == 0;
				set(x + dx, h, z, h == top ? dark : mark ? west ? gold : white : west ? red : blue);
			}
		}
	}

	private void bannerX(int x, int top, int z, int length, boolean west) {
		for (int dz = -1; dz <= 1; dz++) {
			int end = top - length + Math.abs(dz);
			for (int h = end; h <= top; h++) {
				int k = top - h;
				boolean mark = k == 2 || k > 3 && k < length - 1 && dz == 0;
				set(x, h, z + dz, h == top ? dark : mark ? west ? gold : white : west ? red : blue);
			}
		}
	}

	// ------------------------------------------------------------------ le plateau

	private void pedestal() {
		tube(0, 0, 21, 24.4, -DEPTH, -1, this::wall);
		for (int k = 0; k < 16; k++) { // contreforts
			double a = Math.toRadians(11.25 + 22.5 * k);
			double c = Math.cos(a);
			double s = Math.sin(a);
			for (int h = -DEPTH; h < 0; h++) {
				double r = 24.8 + Math.max(0, -h - 8) * 0.06;
				int x = (int) Math.round(c * r);
				int z = (int) Math.round(s * r);
				if (h > feetAt(x, z)) {
					set(x, h, z, h % 4 == 0 ? carved : column);
				}
			}
		}
		// l'anneau : dalles, et un bord bas du côté du lac
		for (int x = -31; x <= 31; x++) {
			for (int z = -31; z <= 31; z++) {
				double d = Math.hypot(x, z);
				if (d <= 24.4 || d > 29.6) {
					continue;
				}
				int g = feetAt(x, z);
				set(x, g - 1, z, d > 28.7 ? polished : paving(x, 0, z));
				box(x, -DEPTH, z, x, g - 2, z, this::wall);
				boolean road = Math.abs(z) > 5 && Math.abs(z) < 25;
				if (d > 28.7 && !road && g < 0 && Math.abs(z) > 1) {
					set(x, g, z, slab);
				}
			}
		}
	}

	/** Sous le plateau : la chambre de coulée, un raccourci entre les deux camps que la première montée noie. */
	private void chamber() {
		int low = -12;
		disc(0, 0, 14, low, -6, (x, h, z) -> AIR);
		disc(0, 0, 14, low - 1, low - 1, (x, h, z) -> Math.hypot(x, z) > 11 ? redBrick : paving(x, 9, z));
		disc(0, 0, 13, -6, -6, (x, h, z) -> Math.abs(x) % 5 == 0 || Math.abs(z) % 5 == 0 ? brick : AIR);
		for (int side = -1; side <= 1; side += 2) {
			carve(side * 12, low, -2, side * 30, low + 4, 2);
			carve(side * 12, low + 5, -1, side * 25, low + 5, 1);
			box(side * 12, low - 1, -2, side * 30, low - 1, 2, this::paving);
			box(side * 25, low, -4, side * 25, low + 6, -3, column);
			box(side * 25, low, 3, side * 25, low + 6, 4, column);
			box(side * 25, low + 7, -4, side * 25, low + 7, 4, carved);
			for (int x = 15; x <= 23; x += 4) {
				set(side * x, low + 2, -3, ember);
				set(side * x, low + 2, 3, ember);
			}
		}
		for (int k = 0; k < 8; k++) {
			double a = Math.toRadians(22.5 + 45 * k);
			int x = (int) Math.round(Math.cos(a) * 9);
			int z = (int) Math.round(Math.sin(a) * 9);
			box(x, low, z, x + 1, -6, z + 1, (p, h, q) -> h == low || h == -6 ? carved : column);
		}
		// le creuset : un cœur de braise derrière du verre
		disc(0, 0, 3.4, low, low, (x, h, z) -> polished);
		disc(0, 0, 2.5, low + 1, -6, (x, h, z) -> Math.hypot(x, z) < 1.5 ? ember : h % 3 == 0 ? copper : glass);
	}

	private void stageFloor() {
		disc(0, 0, 24.4, -1, -1, (x, h, z) -> {
			double d = Math.hypot(x, z);
			double turn = Math.toDegrees(Math.atan2(z, x)) + 360;
			double spoke = Math.abs(turn % 45 - 22.5);
			if (d > 23.4) {
				return white;
			}
			if (d > 20.5) {
				return d < 21.5 ? carved : polished;
			}
			if (Math.abs(d - 9) < 0.6 || Math.abs(d - 19.6) < 0.5) {
				return copper;
			}
			if (Math.abs(d - 9.9) < 0.5 || Math.abs(d - 3.6) < 0.5) {
				return gold;
			}
			if (d < 3.2) {
				return dark;
			}
			if (d < 8.4) {
				return spoke > 22.5 - 60 / d / 2.5 && d > 4.5 ? redBrick : tile;
			}
			return spoke > 22.5 - 36 / d ? smooth : paving(x, h, z);
		});
		disc(0, 0, 24.4, -5, -2, this::wall);
		for (BlockPos b : BASINS) {
			int x = b.getX();
			int z = b.getZ();
			int r = BASIN_RADIUS;
			box(x - r - 1, -3, z - r - 1, x + r + 1, -1, z + r + 1, (p, h, q) -> h == -1 ? Math.abs(p - x) > r && Math.abs(q - z) > r ? carved : green : h == -2 ? green : brick);
			box(x - r, -2, z - r, x + r, -2, z + r, white);
			box(x - r, -1, z - r, x + r, -1, z + r, water);
		}
		// bord : murets, lingots et caisses, tous hors des 20 blocs libres
		for (int x = -25; x <= 25; x++) {
			for (int z = -25; z <= 25; z++) {
				double d = Math.hypot(x, z);
				double turn = Math.toDegrees(Math.atan2(Math.abs(z), Math.abs(x)));
				if (d > 23.2 && d <= 24.4 && (turn > 14 && turn < 38 || turn > 52 && turn < 68 || z < 0 && turn >= 38 && turn <= 52)) {
					set(x, 0, z, brick);
					if (turn > 17 && turn < 33) {
						set(x, 1, z, slab);
					}
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				ingots(side * 21, 0, end * 7, side < 0 ? rawCopper : metal);
				box(side * 13, 0, end * 19, side * 14, 0, end * 19, plank);
				set(side * 14, 1, end * 19, plank);
			}
		}
	}

	/** Pile de lingots, haute de deux. */
	private void ingots(int x, int h, int z, byte b) {
		box(x, h, z - 1, x + (x > 0 ? 1 : -1), h, z + 1, b);
		box(x, h + 1, z, x + (x > 0 ? 1 : -1), h + 1, z, b);
	}

	/** Huit griffes de fer courbées au-dessus du plateau, avec une braise au bout d'une chaîne. */
	private void claws() {
		for (int k = 0; k < 8; k++) {
			double a = Math.toRadians(22.5 + 45 * k);
			double c = Math.cos(a);
			double s = Math.sin(a);
			double[][] bend = { { 25, -6 }, { 26.4, 2 }, { 26.6, 9 }, { 24.6, 15 }, { 20.6, 19 }, { 17, 20.5 } };
			for (int i = 1; i < bend.length; i++) {
				line(c * bend[i - 1][0], bend[i - 1][1], s * bend[i - 1][0], c * bend[i][0], bend[i][1], s * bend[i][0], i < 3 ? 1.5 : i < 5 ? 1.2 : 0.9, i % 2 == 0 ? steel : coal);
			}
			for (int h : new int[] { 3, 10 }) { // colliers de cuivre
				ball(c * 26.5, h, s * 26.5, 1.9, (x, y, z) -> y == h ? copper : KEEP);
			}
			int x = (int) Math.round(c * 17);
			int z = (int) Math.round(s * 17);
			box(x, 16, z, x, 19, z, chain);
			set(x, 15, z, dark);
			box(x, 13, z, x, 14, z, ember);
			set(x, 12, z, dark);
		}
	}

	// ------------------------------------------------------------------ chemins hauts

	/** Tablier sur piles et voûtes, le long de x. */
	private void span(int x, int h, int z0, int z1, int[] piers) {
		int ax = Math.abs(x);
		int near = 99;
		for (int p : piers) {
			near = Math.min(near, Math.abs(ax - p));
		}
		for (int z = z0; z <= z1; z++) {
			set(x, h - 1, z, z == z0 || z == z1 ? white : paving(x, 0, z));
			set(x, h - 2, z, brick);
			int low = near <= 1 ? -DEPTH : h - 2 - (near < 6 ? (int) Math.round(5 - Math.sqrt(25 - (6 - near) * (6 - near))) : 0);
			for (int k = low; k < h - 2; k++) {
				if (near <= 1 || k > feetAt(x, z) + 3 || air(x, k, z)) {
					set(x, k, z, wall(x, k, z));
				}
			}
			for (int k = h; k < h + 5; k++) {
				set(x, k, z, AIR);
			}
		}
	}

	/** La grande chaussée, d'un camp au plateau. */
	private void causeway() {
		int[] piers = { 35, 46, 57 };
		for (int side = -1; side <= 1; side += 2) {
			for (int ax = 24; ax <= 64; ax++) {
				int x = side * ax;
				int h = Math.clamp(ax - 40, 0, CAMP);
				span(x, h, -5, 5, piers);
				if (ax > 40 && ax <= 44) {
					box(x, h - 1, -4, x, h - 1, 4, stair[side < 0 ? WEST : EAST]);
				}
				if (ax < 26) {
					continue;
				}
				for (int end = -1; end <= 1; end += 2) {
					int m = ax % 8;
					set(x, h, end * 5, m == 3 ? carved : m == 7 ? AIR : brick);
					if (m == 3) {
						set(x, h + 1, end * 5, rail);
						set(x, h + 2, end * 5, lantern);
					} else if (m == 2 || m == 4) {
						set(x, h + 1, end * 5, slab);
					}
				}
			}
			// abris en quinconce
			int x = side * 34;
			box(x, 0, -3, x, 1, -1, (p, h, q) -> h == 1 && q == -1 ? slab : brick);
			box(side * 38, 0, 1, side * 38, 1, 3, (p, h, q) -> h == 1 && q == 1 ? slab : brick);
			box(side * 52, CAMP, -3, side * 52, CAMP + 1, -1, (p, h, q) -> h == CAMP + 1 && q == -1 ? slab : brick);
			box(side * 48, CAMP, 1, side * 48, CAMP + 1, 3, (p, h, q) -> h == CAMP + 1 && q == 1 ? slab : brick);
		}
	}

	/** Le viaduc du vieux rail, au nord ; le même à l'ouest, sans rail. */
	private void viaduct() {
		int[] piers = { 17, 28, 52 };
		for (int side = -1; side <= 1; side += 2) {
			for (int ax = 10; ax <= 58; ax++) {
				int x = side * ax;
				span(x, CAMP, -50, -44, piers);
				if (ax < 13 || ax > 54) {
					continue;
				}
				int m = ax % 7;
				for (int z : new int[] { -50, -44 }) {
					set(x, CAMP, z, m == 0 ? carved : m == 3 || m == 4 ? AIR : rail);
					if (m == 0) {
						set(x, CAMP + 1, z, ax % 14 == 0 ? lantern : slab);
					}
				}
			}
		}
	}

	/** Pont nord ({@code side} = -1) ou sud, en pente douce. */
	private void bridge(int side) {
		for (int az = 24; az <= 42; az++) {
			int z = side * az;
			int h = slope(z);
			for (int x = -4; x <= 4; x++) {
				set(x, h - 1, z, Math.abs(x) == 4 ? white : paving(x, 0, z));
				int low = az >= 31 && az <= 33 ? -DEPTH : h - 3;
				box(x, Math.max(low, -DEPTH), z, x, h - 2, z, this::wall);
				carve(x, h, z, x, h + 5, z);
			}
			for (int x = -4; x <= 4; x += 8) {
				int m = az % 6;
				set(x, h, z, m == 0 ? carved : m == 3 ? AIR : brick);
				if (m == 0) {
					set(x, h + 1, z, rail);
					set(x, h + 2, z, lantern);
				}
			}
		}
	}

	/** Passerelles de fer du sud : soufflets, marteau, plateau et camps. */
	private void catwalks() {
		for (int side = -1; side <= 1; side += 2) {
			for (int ax = 12; ax <= 33; ax++) {
				grate(side * ax, CAMP, 47, false, ax % 5 == 0);
			}
			for (int k = 0; k <= 40; k++) { // en biais, vers le plateau
				double t = k / 40.0;
				int x = side * (int) Math.round(17 + 18 * t);
				int z = (int) Math.round(17 + 18 * t);
				int h = (int) Math.round(Math.clamp((t - 0.2) * 5.6, 0, CAMP));
				for (int w = -2; w <= 2; w++) {
					for (int v = 0; v <= 1; v++) {
						int px = x + side * w;
						int pz = z - w + v;
						if (Math.hypot(px, pz) > 24.3 && feetAt(px, pz) < h) {
							set(px, h - 1, pz, Math.abs(w) == 2 ? white : green);
							carve(px, h, pz, px, h + 4, pz);
						}
					}
				}
			}
			for (int k = 0; k <= 5; k += 5) { // chaînes qui portent la passerelle en biais
				int x = side * (22 + k * 2);
				box(x + side * 2, k == 0 ? 0 : 3, 20 + k * 2, x + side * 2, 3 + k, 20 + k * 2, rail);
			}
		}
	}

	private void grate(int x, int h, int z, boolean alongZ, boolean post) {
		for (int w = -2; w <= 2; w++) {
			int px = alongZ ? x + w : x;
			int pz = alongZ ? z : z + w;
			if (feetAt(px, pz) >= h) {
				continue;
			}
			set(px, h - 1, pz, Math.abs(w) == 2 ? white : post ? steel : green);
			carve(px, h, pz, px, h + 4, pz);
			if (Math.abs(w) == 2) {
				if (post) {
					box(px, -DEPTH, pz, px, h - 2, pz, (a, k, b) -> k == REST + 4 || k == REST + 8 || k == REST + 12 ? redBrick : coal);
					set(px, h, pz, rail);
					set(px, h + 1, pz, lantern);
				} else {
					set(px, h, pz, rail);
				}
			}
		}
	}

	/** Quatre chutes : un trou dans le mur, une rigole enjambée par une dalle, puis le vide. */
	private void lavaFalls() {
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				int x0 = side * 26;
				int start = 73;
				int stop = 50;
				while (feetAt(x0, end * stop) < CAMP || feetAt(x0 - 1, end * stop) < CAMP || feetAt(x0 + 1, end * stop) < CAMP) {
					stop++;
				}
				for (int az = stop; az <= start; az++) {
					int z = end * az;
					boolean slabHere = az >= 63 && az <= 67;
					for (int dx = -2; dx <= 2; dx++) {
						int x = x0 + dx;
						boolean mid = Math.abs(dx) < 2;
						box(x, 0, z, x, 1, z, redBrick);
						set(x, 2, z, mid ? lava : redBrick);
						set(x, 3, z, slabHere ? Math.abs(dx) == 2 || az == 63 || az == 67 ? white : brick : mid ? AIR : polished);
						if (az < 71) {
							carve(x, CAMP, z, x, CAMP + 6, z);
						}
					}
				}
				int top = 21 + (side > 0 ? 3 : 0);
				for (int dx = -3; dx <= 3; dx++) {
					box(x0 + dx, 3, end * 72, x0 + dx, top + 2, end * 74, (x, h, z) -> Math.abs(x - x0) == 3 || h > top ? carved : redBrick);
					carve(x0 + dx, 3, end * 71, x0 + dx, top + 3, end * 71);
				}
				box(x0 - 1, 3, end * 72, x0 + 1, top - 1, end * 72, fall);
				box(x0 - 1, 3, end * 71, x0 + 1, 3, end * 71, fall);
				set(x0, top, end * 72, ember);
				for (int dx = -1; dx <= 1; dx++) {
					for (int az = stop - 1; az > stop - 6; az--) { // jusqu'au lac, par-dessus le talus
						int z = end * az;
						if (az == stop - 1) {
							int h = 2;
							while (h > REST && (air(x0 + dx, h, z) || h == 2)) {
								set(x0 + dx, h, z, fall);
								h--;
							}
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ forges

	/** Soufflet en accordéon, couché vers {@code dir} (sur x) : étroit au bec, large au bout. */
	private void bellows(int x, int h, int z, int dir, int length) {
		for (int i = 0; i < length; i++) {
			double k = i / (double) (length - 1);
			int fold = i % 2;
			int up = (int) Math.round(1 + 5 * k) + fold;
			int wide = (int) Math.round(1 + 2 * k) + fold;
			box(x + dir * i, h, z - wide, x + dir * i, h + up, z + wide, fold == 1 ? plank : leather);
		}
		box(x - dir * 3, h + 1, z, x - dir, h + 1, z, copper);
		int end = x + dir * length;
		box(end, h, z - 4, end, h + 8, z + 4, (a, b, c) -> b == h + 8 || Math.abs(c - z) == 4 ? beamY : Math.abs(c - z) <= 1 && b == h + 4 ? gold : plank);
		line(end, h + 8, z, end - dir * 5, h + 11, z, 0, beamX);
		set(end - dir * 5, h + 10, z, chain);
	}

	/** Le grand fourneau du nord, avec sa gueule et ses deux soufflets. */
	private void furnace() {
		int f = CAMP;
		box(-8, f, -68, 8, f + 11, -59, (x, h, z) -> Math.abs(x) == 8 && (z == -59 || z == -68) ? carved : h == f + 6 ? copper : h % 4 == 0 && speck(x, h, z) < 0.3 ? redBrick : darkOf(x, h, z));
		box(-9, f, -60, -7, f + 13, -58, (x, h, z) -> h % 5 == 4 ? carved : column);
		box(7, f, -60, 9, f + 13, -58, (x, h, z) -> h % 5 == 4 ? carved : column);
		box(-6, f + 12, -67, 6, f + 13, -60, tile);
		box(-9, f + 12, -58, 9, f + 12, -58, dark);
		// la gueule : un arc de fer, des dents, un feu
		for (int x = -5; x <= 5; x++) {
			int arch = (int) Math.round(Math.sqrt(Math.max(0, 30 - x * x)) * 1.35);
			for (int h = 0; h <= arch + 1; h++) {
				boolean rim = h > arch - 1 || Math.abs(x) == 5;
				set(x, f + h, -58, rim ? dark : AIR);
				if (!rim) {
					set(x, f + h, -59, AIR);
					set(x, f + h, -60, h < 3 + (x & 1) ? ember : h == 0 ? magma : AIR);
					set(x, f + h, -61, h < 5 + (x * x & 3) ? h % 2 == 0 ? ember : magma : coal);
					if (h == arch - 1 && (x & 1) == 0) {
						set(x, f + h, -58, metal);
						set(x, f + h - 1, -58, metal);
					}
				}
			}
			set(x, f - 1, -58, white);
			set(x, f, -59, Math.abs(x) < 5 ? polished : dark);
		}
		for (int side = -1; side <= 1; side += 2) { // cheminées, hors de la vue de la loge
			tube(side * 12, -66, 1.3, 2.6, f, 20, (x, h, z) -> h % 6 == 0 ? copper : h > 17 ? redBrick : darkBrick);
			disc(side * 12, -66, 1.3, 18, 18, (x, h, z) -> ember);
			tube(side * 12, -66, 1.3, 3.2, 20, 20, (x, h, z) -> dark);
			bellows(side * 12, f, -58, side, 5);
		}
	}

	private byte darkOf(int x, int h, int z) {
		double r = speck(x, h, z);
		return r < 0.5 ? darkBrick : r < 0.75 ? brick : r < 0.88 ? cracked : redBrick;
	}

	/** Un des deux petits fourneaux du sud et son soufflet. */
	private void sideForge(int side) {
		int f = CAMP;
		int x0 = side * 42;
		for (int x = -11; x <= 11; x++) {
			for (int z = -11; z <= 11; z++) {
				double d = Math.hypot(x, z);
				if (d < 10.5) {
					set(x0 + x, f - 1, 42 + z, d > 9.4 ? white : Math.abs(d - 7) < 0.6 ? copper : paving(x0 + x, 0, 42 + z));
					box(x0 + x, -DEPTH, 42 + z, x0 + x, f - 2, 42 + z, d > 8.6 ? this::wall : (a, b, c) -> KEEP);
				}
			}
		}
		disc(x0, 48, 4.2, f, f + 7, (x, h, z) -> h == f + 3 ? copper : darkOf(x, h, z));
		disc(x0, 48, 3.3, f + 8, f + 10, this::darkOf);
		tube(x0, 48, 1.2, 2.4, f + 11, f + 17, (x, h, z) -> h % 3 == 0 ? redBrick : darkBrick);
		disc(x0, 48, 1.2, f + 14, f + 14, (x, h, z) -> ember);
		tube(x0, 48, 1.2, 3, f + 17, f + 17, (x, h, z) -> dark);
		box(x0 - 2, f, 43, x0 + 2, f + 4, 45, (x, h, z) -> h == f + 4 || Math.abs(x - x0) == 2 ? dark : z == 45 ? h < f + 3 ? ember : magma : AIR);
		bellows(x0 + side * 7, f, 46, side, 4);
		brazier(x0 - side * 7, f, 36);
		brazier(x0 + side * 7, f, 36);
		ingots(x0 - side * 8, f, 41, side < 0 ? rawIron : metal);
	}

	/** Le marteau-pilon du sud : quatre jambes, une tête de fer pendue au-dessus d'une enclume de géant. */
	private void hammer() {
		int f = CAMP;
		int cz = 54;
		disc(0, 53, 13.4, f - 1, f - 1, (x, h, z) -> Math.hypot(x, z - 53) > 12.3 ? white : paving(x, 0, z));
		tube(0, 53, 11.5, 13.4, -DEPTH, f - 2, (x, h, z) -> feetAt(x, z) >= CAMP && edge(x, z) > -14 ? KEEP : wall(x, h, z));
		// enclume : pied, taille, table, corne
		box(-5, f, cz - 3, 5, f, cz + 3, coal);
		box(-4, f + 1, cz - 2, 4, f + 1, cz + 2, steel);
		box(-2, f + 2, cz - 2, 2, f + 3, cz + 2, coal);
		box(-5, f + 4, cz - 2, 5, f + 6, cz + 2, (x, h, z) -> h == f + 6 ? metal : steel);
		box(-8, f + 5, cz - 1, -6, f + 6, cz + 1, (x, h, z) -> h == f + 6 ? metal : steel);
		box(-10, f + 6, cz, -9, f + 6, cz, metal);
		box(6, f + 5, cz - 2, 7, f + 6, cz + 2, (x, h, z) -> h == f + 6 ? metal : steel);
		box(-3, f + 7, cz, 3, f + 7, cz, ember); // la pièce rougie, jamais finie
		// charpente
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				line(side * 11, f, cz + end * 5, side * 7, f + 25, cz + end * 3, 1, coal);
				ball(side * 11, f, cz + end * 5, 1.8, (x, h, z) -> h >= f ? carved : KEEP);
				box(side * 11 - 1, -DEPTH, cz + end * 5 - 1, side * 11 + 1, f - 1, cz + end * 5 + 1, (x, h, z) -> air(x, h, z) || get(x, h, z) == lava ? wall(x, h, z) : KEEP);
			}
			line(side * 9, f + 11, cz - 4, side * 9, f + 11, cz + 4, 0.8, copper);
			line(side * 8, f + 19, cz - 4, side * 8, f + 19, cz + 4, 0.8, copper);
		}
		box(-9, f + 25, cz - 4, 9, f + 27, cz + 4, (x, h, z) -> h == f + 26 ? copper : Math.abs(z - cz) == 4 || h == f + 27 ? dark : coal);
		for (int side = -1; side <= 1; side += 2) { // deux roues
			for (int x = -4; x <= 4; x++) {
				for (int h = -4; h <= 4; h++) {
					double d = Math.hypot(x, h);
					if (d < 4.4 && (d > 3 || x == 0 || h == 0)) {
						set(x, f + 30 + h, cz + side * 2, d > 3 ? dark : copper);
					}
				}
			}
		}
		box(-1, f + 17, cz - 1, 1, f + 33, cz + 1, (x, h, z) -> h % 4 == 0 ? copper : steel);
		box(-4, f + 11, cz - 3, 4, f + 17, cz + 3, (x, h, z) -> h == f + 11 ? metal : h == f + 14 ? gold : Math.abs(x) == 4 && Math.abs(z - cz) == 3 ? dark : steel);
		for (int side = -1; side <= 1; side += 2) {
			box(side * 4, f + 18, cz, side * 4, f + 24, cz, chain);
			brazier(side * 6, f, 43);
		}
	}

	/** La cour des moules, en bas : des formes de lames à l'est, de lingots à l'ouest, encore rouges. */
	private void moulds() {
		for (int side = -1; side <= 1; side += 2) {
			int f = -4;
			for (int k = -1; k <= 1; k++) {
				int x = side * 40 + k * 5;
				box(x - 1, f - 1, -37, x + 1, f - 1, -28, polished);
				if (side > 0) {
					box(x, f - 1, -36, x, f - 1, -30, k == 0 ? ember : steel);
					box(x - 1, f - 1, -31, x + 1, f - 1, -31, k == 0 ? ember : steel);
				} else {
					for (int z = -36; z <= -29; z += 3) {
						box(x, f - 1, z, x, f - 1, z + 1, k == 0 ? ember : copper);
					}
				}
			}
			for (int z : new int[] { -38, -27 }) { // murets et potences
				box(side * 32, f, z, side * 34, f + 1, z, (x, h, y) -> h == f + 1 && Math.abs(x) == 32 ? slab : wall(x, 0, y));
				box(side * 46, f, z, side * 48, f + 1, z, (x, h, y) -> h == f + 1 && Math.abs(x) == 48 ? slab : wall(x, 0, y));
			}
			box(side * 48, f, -33, side * 48, f + 7, -33, beamY);
			box(side * 41, f + 7, -33, side * 48, f + 7, -33, beamX);
			set(side * 41, f + 6, -33, chain);
			set(side * 41, f + 5, -33, hung);
			// crassier du sud : tas de scories
			for (int[] p : new int[][] { { 41, 27, 3 }, { 30, 35, 2 }, { 37, 33, 2 } }) {
				ball(side * p[0], -9, p[1], p[2] + 0.6, (x, h, z) -> h >= -8 && air(x, h, z) ? speck(x, h, z) < 0.12 ? magma : speck(x, h, z) < 0.5 ? coal : smooth : KEEP);
			}
		}
	}

	// ------------------------------------------------------------------ les camps

	private void camp(int side) {
		boolean west = side < 0;
		int f = CAMP;
		// sol : une allée de dalles, puis le bord au-dessus du lac
		for (int ax = 62; ax <= 90; ax++) {
			for (int z = -36; z <= 36; z++) {
				int x = side * ax;
				if (feetAt(x, z) != f || edge(x, z) > -3) {
					continue;
				}
				boolean way = Math.abs(z) <= 4 || Math.abs(ax - 69) <= 2 && Math.abs(z) < 32;
				if (way || Math.hypot(ax - 80, z) < 8) {
					set(x, f - 1, z, Math.abs(Math.hypot(ax - 80, z) - 6) < 0.6 ? west ? red : blue : Math.hypot(ax - 80, z) < 1.5 ? gold : paving(x, 0, z));
				}
				if (ax <= 66 && Math.abs(z) > 5) {
					box(x, -DEPTH, z, x, f - 2, z, this::wall);
					boolean open = Math.abs(Math.abs(z) - 20) <= 3;
					if (feetAt(side * (ax - 1), z) < f && !open) {
						set(x, f - 1, z, white);
						set(x, f, z, Math.floorMod(z, 5) == 0 ? carved : rail);
						if (Math.floorMod(z, 10) == 0) {
							set(x, f + 1, z, lantern);
						}
					}
				}
			}
		}
		for (int end = -1; end <= 1; end += 2) {
			hall(side, end);
			if (west) {
				pick(side * 61, end * 9);
			} else {
				sword(side * 61, end * 9);
			}
			lamp(side * 74, f, end * 5);
			brazier(side * 88, f, end * 4);
			int[] heap = { 76, 33 };
			byte b = west ? end < 0 ? rawCopper : rawIron : end < 0 ? metal : copper;
			if (west) {
				ball(side * heap[0], f - 1, end * heap[1], 3.3, (x, h, z) -> h >= f && air(x, h, z) ? speck(x, h, z) < 0.6 ? b : speck(x, h, z) < 0.8 ? tuff : rawGold : KEEP);
			} else {
				box(side * heap[0] - 2, f, end * heap[1] - 1, side * heap[0] + 2, f + 1, end * heap[1] + 1, (x, h, z) -> h == f + 1 && (x & 1) == 0 ? AIR : b);
			}
			box(side * 68, f, end * 13, side * 69, f + 1, end * 14, (x, h, z) -> h == f + 1 && (x + z & 1) == 0 ? AIR : west ? plank : tile);
		}
		// un mur bas derrière le drapeau
		box(side * 86, f, -3, side * 86, f + 5, 3, (x, h, z) -> h == f + 5 ? Math.abs(z) % 2 == 1 ? brick : AIR : wall(x, 0, z));
		bannerX(side * 85, f + 4, 0, 4, west);
	}

	/** Atelier ouvert de deux côtés : même plan pour les deux camps ; le toit et l'intérieur changent. */
	private void hall(int side, int end) {
		boolean west = side < 0;
		int f = CAMP;
		int z0 = 15;
		int z1 = 27;
		for (int ax = 74; ax <= 86; ax++) {
			for (int az = z0; az <= z1; az++) {
				int x = side * ax;
				int z = end * az;
				boolean wx = ax == 74 || ax == 86;
				boolean wz = az == z0 || az == z1;
				carve(x, f, z, x, f + 12, z);
				set(x, f - 1, z, wx || wz ? polished : (ax + az) % 4 == 0 ? copper : paving(x, 3, z));
				if (wx || wz) {
					boolean post = (ax - 74) % 4 == 0 && wz || (az - z0) % 4 == 0 && wx;
					boolean door = az == z0 && ax > 78 && ax < 82 || ax == 74 && az > 19 && az < 23;
					for (int h = f; h < f + 6; h++) {
						boolean window = !post && !door && h > f + 1 && h < f + 5;
						set(x, h, z, door && h < f + 4 ? AIR : post ? column : window ? glass : h == f + 5 ? carved : darkOf(x, h, z));
					}
				}
				if (west) { // toit à deux pans
					int k = Math.min(az - z0, z1 - az);
					set(x, f + 6 + k, z, k == 6 ? tileSlab : tileStair[az - z0 < z1 - az == end > 0 ? SOUTH : NORTH]);
					if (k > 0) {
						set(x, f + 5 + k, z, k == 6 || wx ? tile : AIR);
						if (wx) {
							box(x, f + 6, z, x, f + 5 + k, z, this::darkOf);
						}
					}
				} else { // toit en dents de scie, vitré
					int k = (az - z0) % 4;
					set(x, f + 6 + k, z, k == 3 ? dark : tile);
					if (k == 3) {
						box(x, f + 6, z, x, f + 8, z, wx ? dark : glass);
					} else if (wx) {
						box(x, f + 6, z, x, f + 6 + k, z, tile);
					}
				}
			}
		}
		int x = side * 80;
		int z = end * 21;
		for (int k = -1; k <= 1; k += 2) {
			if (west) {
				ball(x + k * 4, f - 1, z + end * 3, 2.6, (a, h, c) -> h >= f ? speck(a, h, c) < 0.5 ? rawIron : speck(a, h, c) < 0.8 ? rawCopper : rawGold : KEEP);
			} else {
				ingots(x + k * 4, f, z + end * 4, k < 0 ? gold : metal);
			}
			box(x + k * 3, f, z - end * 2, x + k * 3, f, z - end * 2, polished);
			set(x + k * 3, f + 5, z, hung);
			box(x + k * 3, f + 6, z, x + k * 3, f + 7, z, west ? chain : tile);
		}
		if (west) {
			box(x - 6, f + 6, z, x + 6, f + 6, z, beamX);
		}
		// foyer du fond et sa cheminée
		int back = end * 26;
		box(x - 1, f, back, x + 1, f + 2, back, (a, h, c) -> a == x && h < f + 2 ? ember : dark);
		tube(x, end * 29, 0.8, 1.9, f, f + 15, (a, h, c) -> h % 5 == 0 ? copper : darkBrick);
		set(x, f + 13, end * 29, ember);
	}

	/** Une épée de géant plantée dans la roche : la porte du camp de l'est. */
	private void sword(int x, int z) {
		disc(x, z, 4.4, -DEPTH, CAMP - 1, this::wall);
		disc(x, z, 4.4, CAMP - 1, CAMP - 1, (a, h, c) -> white);
		disc(x, z, 2.6, CAMP, CAMP, (a, h, c) -> black);
		for (int h = CAMP; h <= CAMP + 17; h++) {
			box(x, h, z - 2, x, h, z + 2, (a, k, c) -> c == z ? steel : Math.abs(c - z) == 2 ? metal : pale);
			set(x - 1, h, z, k(h));
			set(x + 1, h, z, k(h));
		}
		int g = CAMP + 18;
		box(x - 1, g, z - 5, x + 1, g + 1, z + 5, (a, h, c) -> Math.abs(c - z) == 5 ? h == g ? gold : AIR : copper);
		box(x, g + 2, z, x, g + 7, z, leather);
		box(x - 1, g + 2, z, x + 1, g + 7, z, (a, h, c) -> a == x || h % 2 == 0 ? leather : AIR);
		ball(x, g + 8, z, 1.5, (a, h, c) -> h == g + 8 && a == x ? ember : gold);
	}

	private byte k(int h) {
		return h % 6 == 0 ? blue : steel;
	}

	/** Une pioche de géant : la porte du camp de l'ouest. */
	private void pick(int x, int z) {
		disc(x, z, 4.4, -DEPTH, CAMP - 1, this::wall);
		disc(x, z, 4.4, CAMP - 1, CAMP - 1, (a, h, c) -> white);
		disc(x, z, 2.6, CAMP, CAMP, (a, h, c) -> black);
		box(x - 1, CAMP, z, x + 1, CAMP + 22, z + 1, (a, h, c) -> h % 6 == 0 ? red : beamY);
		int g = CAMP + 20;
		for (int k = -9; k <= 9; k++) {
			int down = k * k / 14;
			int thick = Math.abs(k) > 7 ? 0 : Math.abs(k) > 4 ? 1 : 2;
			box(x, g - down, z + k, x, g - down + thick, z + k, Math.abs(k) > 5 ? metal : steel);
			if (Math.abs(k) < 6) {
				box(x - 1, g - down, z + k, x + 1, g - down + 1, z + k, Math.abs(k) < 2 ? copper : steel);
			}
		}
	}

	/** La réserve au bout du viaduc : de la glace à l'est, du charbon à l'ouest. */
	private void store(int side) {
		boolean cold = side > 0;
		int f = CAMP;
		int cz = -47;
		disc(side * 62, cz, 9, -DEPTH, f - 1, (x, h, z) -> h == f - 1 ? paving(x, 0, z) : edge(x, z) > -9 ? KEEP : wall(x, h, z));
		for (int ax = 60; ax <= 71; ax++) {
			for (int z = cz - 6; z <= cz + 6; z++) {
				int x = side * ax;
				int a = Math.abs(z - cz);
				int roof = f + 4 + (int) Math.round(Math.sqrt(Math.max(0, 42 - a * a)) * 0.75);
				set(x, f - 1, z, cold ? tuffBrick : paving(x, 0, z));
				for (int h = f; h <= roof + 1; h++) {
					boolean shell = a == 6 || h >= roof || ax == 71 || ax == 60;
					boolean door = ax == 60 && a <= 2 && h < f + 5;
					set(x, h, z, door || !shell ? AIR : ax == 60 && (a == 3 && h < f + 5 || a <= 3 && h == f + 5) ? carved : h > f + 4 && ax != 60 && ax != 71 ? tile : tuffBrick);
				}
			}
		}
		for (int ax = 62; ax <= 70; ax++) { // blocs empilés le long des murs et au fond
			for (int end = -1; end <= 1; end += 2) {
				for (int a = 3; a <= 5; a++) {
					int up = ax > 67 ? 3 : a - 2 - (hash(ax, a, end) & 1);
					box(side * ax, f, cz + end * a, side * ax, f + up - 1, cz + end * a, cold ? speck(ax, a, end) < 0.4 ? blueIce : ice : coal);
				}
			}
		}
		box(side * 69, f, cz - 2, side * 70, f + 2, cz + 2, (x, h, z) -> cold ? speck(x, h, z) < 0.5 ? blueIce : ice : speck(x, h, z) < 0.15 ? rawIron : coal);
		set(side * 65, f + 8, cz, hung);
		set(side * 59, f + 5, cz - 3, lantern);
		set(side * 59, f + 4, cz - 3, slab);
		set(side * 59, f + 5, cz + 3, lantern);
		set(side * 59, f + 4, cz + 3, slab);
	}

	/** Le vieux rail, ses traverses, et sa fin au bord du plateau. */
	private void tracks() {
		for (int x = 1; x <= 67; x++) {
			set(x, CAMP, -47, railX);
			if (x % 3 == 0) {
				box(x, CAMP - 1, -48, x, CAMP - 1, -46, beamZ);
			}
		}
		set(0, CAMP, -47, railTurn);
		for (int z = -46; z <= -21; z++) {
			int h = slope(z);
			set(0, h, z, z < -21 && slope(z - 1) > h ? railUp : railZ);
			if (Math.floorMod(z, 3) == 0) {
				box(-1, h - 1, z, 1, h - 1, z, beamX);
			}
		}
	}

	// ------------------------------------------------------------------ la loge

	private void lodgeHall() {
		int f = LODGE;
		int z0 = LODGE_Z - 9;
		int z1 = LODGE_Z + 9;
		int w = 16;
		carve(-w - 1, f + 9, z0 - 1, w + 1, UP, z1 + 2);
		carve(-w - 5, f + 1, z1 - 3, w + 5, UP, z1 + 4);
		box(-w, f - 5, z0, w, f + 9, z1, this::darkOf);
		box(-w, f - 12, z1 - 4, w, f - 5, z1, (x, h, z) -> h >= f - 12 + (z1 - z) * 2 ? darkOf(x, h, z) : KEEP);
		carve(-w + 1, f, z0 + 1, w - 1, f + 7, z1 - 1);
		for (int x = -w; x <= w; x++) {
			base(x, LODGE_Z, bedrock);
			for (int z = z0; z <= z1; z++) {
				base(x, z, bedrock);
				boolean edge = Math.abs(x) > 12 || z < z0 + 3 || z > z1 - 2;
				set(x, f - 1, z, edge ? polished : Math.abs(x) == 12 ? gold : Math.abs(x) == 6 ? copper : tile);
			}
			int l = Math.abs(Math.floorMod(x + 4, 8) - 4);
			boolean end = Math.abs(x) >= 15;
			for (int h = f; h <= f + 9; h++) {
				boolean open = !end && l < 4 && h > f && h - f < (l == 3 ? 6 : 7);
				set(x, h, z1, open ? clear : l == 4 || end ? column : h == f ? carved : brick);
			}
			set(x, f - 1, z1 + 1, copper);
			set(x, f + 9, z1 + 1, copper);
			if (l == 4) {
				box(x, f, z1 + 1, x, f + 8, z1 + 1, column);
				box(x, f, z1 - 1, x, f + 7, z1 - 1, column);
				set(x, f + 4, z1 - 1, ember);
			}
			for (int z = z0 + 1; z < z1; z++) {
				if (Math.abs(x) < w) {
					set(x, f + 8, z, Math.floorMod(x, 4) == 0 ? dark : Math.floorMod(z, 6) == 0 ? copper : darkBrick);
				}
			}
			for (int z = z0 - 1; z <= z1 + 1; z++) { // toit de tuiles
				int k = Math.min(z - z0 + 1, z1 + 1 - z);
				set(x, f + 10 + k / 2, z, k % 2 == 0 ? tileSlab : tile);
				box(x, f + 9, z, x, f + 9 + k / 2, z, tile);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			int x = side * (w - 1);
			for (int z = z0 + 1; z < z1; z++) {
				int m = Math.floorMod(z - z0, 6);
				box(x, f, z, x, f + 7, z, m == 0 ? column : m == 3 ? redBrick : darkBrick);
			}
			for (int z : new int[] { LODGE_Z - 6, LODGE_Z, LODGE_Z + 6 }) {
				bannerX(x - side, f + 6, z, 5, side < 0);
			}
			for (int z : new int[] { z0 + 2, z1 - 3 }) {
				brazier(side * 12, f, z);
			}
			box(side * 8, f + 6, LODGE_Z, side * 8, f + 7, LODGE_Z, chain);
			set(side * 8, f + 5, LODGE_Z, hung);
			banner(side * 14, f - 2, z1 + 1, 8, side < 0);
		}
		// au fond : le foyer du maître, et les outils au mur
		box(-4, f, z0 + 1, 4, f + 7, z0 + 2, (x, h, z) -> h == f + 5 ? copper : darkOf(x, h, z));
		box(-2, f, z0 + 1, 2, f + 3, z0 + 2, (x, h, z) -> z == z0 + 2 ? AIR : h < f + 2 ? ember : magma);
		for (int side = -1; side <= 1; side += 2) {
			box(side * 8, f + 2, z0 + 1, side * 8, f + 6, z0 + 1, metal);
			box(side * 8 - 1, f + 3, z0 + 1, side * 8 + 1, f + 3, z0 + 1, gold);
			box(side * 11, f + 2, z0 + 1, side * 11, f + 6, z0 + 1, beamY);
			box(side * 11 - 1, f + 5, z0 + 1, side * 11 + 1, f + 6, z0 + 1, dark);
		}
		box(-1, f, LODGE_Z - 4, 1, f, LODGE_Z - 3, coal); // une petite enclume
		box(-2, f + 1, LODGE_Z - 4, 2, f + 1, LODGE_Z - 3, steel);
	}

	// ------------------------------------------------------------------ finitions

	/** Éclats, caisses et lingots perdus, loin des lieux qui doivent rester libres. */
	private void clutter() {
		for (int x = -90; x <= 90; x++) {
			for (int z = -70; z <= 70; z++) {
				int ax = Math.abs(x);
				if (edge(x, z) > -4 || reserved(x, z)) {
					continue;
				}
				int g = feetAt(x, z);
				double r = speck(ax, 77, z);
				if (g < -12 || r > 0.022 || !air(x, g, z) || air(x, g - 1, z) || !air(x, g + 1, z)) {
					continue;
				}
				byte b = r < 0.006 ? slab : r < 0.011 ? black : r < 0.015 ? smooth : r < 0.018 ? x < 0 ? rawIron : tile : lantern;
				set(x, g, z, b);
				if (b == black && speck(ax, 78, z) < 0.5) {
					set(x, g + 1, z, slab);
				}
			}
		}
	}

	private boolean reserved(int x, int z) {
		int ax = Math.abs(x);
		if (Math.hypot(x, z) < 31 || ax < 6 || Math.abs(z) < 7 || Math.hypot(ax - 80, z) < 8 || Math.abs(z + 47) < 5 || Math.hypot(ax - 42, z - 38) < 5 || ax < 16 && z < -44
			|| Math.abs(ax - 26) < 4) {
			return true;
		}
		for (BlockPos p : spawns) {
			if (Math.abs(x - p.getX()) < 4 && Math.abs(z - p.getZ()) < 4) {
				return true;
			}
		}
		return false;
	}

	/** Dernier passage : la scène, les bases, les soufflets et les points d'apparition restent libres. */
	private void clear() {
		disc(0, 0, STAGE + 0.5, 0, STAGE_HEIGHT - 1, (x, h, z) -> AIR);
		for (int side = -1; side <= 1; side += 2) {
			disc(side * 80, 0, 4.5, CAMP, CAMP + 8, (x, h, z) -> AIR);
		}
		List<BlockPos> free = new ArrayList<>(spawns);
		free.addAll(BELLOWS);
		for (BlockPos p : free) {
			int h = p.getY() - FLOOR;
			carve(p.getX() - 1, h, p.getZ() - 1, p.getX() + 1, h + 4, p.getZ() + 1);
			box(p.getX() - 1, h - 1, p.getZ() - 1, p.getX() + 1, h - 1, p.getZ() + 1, (x, k, z) -> state(get(x, k, z)).isSolidRender() ? KEEP : brick);
		}
	}
}
