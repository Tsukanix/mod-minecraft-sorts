package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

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
	static final int CAMP = 4;
	private static final int LODGE = 25;
	private static final int LODGE_Z = -92;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte lava = add(Blocks.LAVA);
	private final byte water = add(Blocks.WATER);
	private final byte brick = add(Blocks.POLISHED_BLACKSTONE_BRICKS);

	private final List<BlockPos> spawns;

	ForgePlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int[] p : new int[][] { { 87, 7 }, { 87, -7 }, { 72, 9 }, { 72, -9 }, { 66, 24 }, { 66, -24 }, { 72, 33 }, { 72, -33 }, { 82, 11 }, { 82, -11 } }) {
				out.add(feet(side * p[0], CAMP, p[1]));
			}
		}
		spawns = List.copyOf(out);
	}

	private static List<BlockPos> rail() {
		List<BlockPos> out = new ArrayList<>();
		for (int x = 56; x > 0; x -= 6) {
			out.add(new BlockPos(x, FLOOR + 4, -47));
		}
		out.add(new BlockPos(0, FLOOR + 4, -47));
		out.add(new BlockPos(0, FLOOR + 4, -42));
		out.add(new BlockPos(0, FLOOR + 4, -36));
		out.add(new BlockPos(0, FLOOR + 2, -32));
		out.add(new BlockPos(0, FLOOR, -28));
		out.add(new BlockPos(0, FLOOR, -21));
		return List.copyOf(out);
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

	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				if (edge(x, z) > 10 && (z > -76 || Math.abs(x) > 18)) {
					continue;
				}
				base(x, z, bedrock);
				boolean rail = z <= -45 && z >= -49 && x >= 0 && x <= 60 || Math.abs(x) <= 2 && z < -20 && z > -56;
				double d = Math.hypot(x, z);
				int g = z < -78 ? LODGE : d <= 24 ? 0 : rail ? Math.clamp((-28 - z) / 2 + (z < -28 ? 0 : 0), 0, 4) : Math.abs(x) >= 64 || edge(x, z) > -12 ? CAMP
					: Math.hypot(Math.abs(x) - 42, z - 40) < 10 ? CAMP : Math.abs(z) <= 4 ? Math.clamp(Math.abs(x) - 40, 0, 4) : -16;
				box(x, -DEPTH, z, x, g - 1, z, brick);
				if (g < -14) {
					box(x, g, z, x, -14, z, lava);
				}
			}
		}
		for (BlockPos b : BASINS) {
			box(b.getX() - BASIN_RADIUS, -1, b.getZ() - BASIN_RADIUS, b.getX() + BASIN_RADIUS, -1, b.getZ() + BASIN_RADIUS, water);
		}
	}
}
