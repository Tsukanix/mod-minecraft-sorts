package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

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

	private final byte grass = add(Blocks.MOSS_BLOCK);
	private final byte stone = add(Blocks.CALCITE);
	private final byte deep = add(Blocks.TUFF);
	private final byte pad = add(Blocks.CHISELED_TUFF_BRICKS);
	private final byte skin = add(Blocks.DYED_TERRACOTTA.cyan());
	private final byte belly = add(Blocks.SMOOTH_QUARTZ);
	private final byte bone = add(Blocks.BONE_BLOCK);
	private final List<BlockPos> spawns;
	private final List<ArenaWinds.Wind> winds;

	SkyIslesPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int i = 1; i < ISLES.size(); i++) {
			Isle isle = ISLES.get(i);
			for (int k = 0; k < 3; k++) {
				double a = Math.atan2(isle.at().getZ(), isle.at().getX()) + (k - 1) * 0.9;
				out.add(isle.at().offset((int) Math.round(Math.cos(a) * 9), 0, (int) Math.round(Math.sin(a) * 9)));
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

	private static ArenaWinds.Wind wind(int from, int to) {
		Isle a = ISLES.get(from);
		Isle b = ISLES.get(to);
		double dx = b.at().getX() - a.at().getX();
		double dz = b.at().getZ() - a.at().getZ();
		double d = Math.hypot(dx, dz);
		return new ArenaWinds.Wind(a.at().offset((int) Math.round(dx / d * (a.radius() - 4)), 0, (int) Math.round(dz / d * (a.radius() - 4))),
			b.at().offset((int) Math.round(-dx / d * (b.radius() - 9)), 0, (int) Math.round(-dz / d * (b.radius() - 9))), from, to);
	}

	@Override
	public boolean draft() {
		return true;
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
		return out;
	}

	/** Terrain provisoire : des cônes de pierre couverts de mousse, une loge, et le dos du Léviathan. */
	@Override
	protected void draw() {
		for (Isle isle : ISLES) {
			int h = isle.at().getY() - FLOOR;
			for (int k = 1; k <= isle.radius(); k++) {
				int layer = k;
				disc(isle.at().getX(), isle.at().getZ(), isle.radius() - k * k / (double) isle.radius(), h - k, h - k, (x, y, z) -> layer == 1 ? grass : layer < 6 ? stone : deep);
			}
		}
		for (ArenaWinds.Wind w : winds) {
			box(w.from().getX() - 1, w.from().getY() - FLOOR - 1, w.from().getZ() - 1, w.from().getX() + 1, w.from().getY() - FLOOR - 1, w.from().getZ() + 1, pad);
		}
		box(-17, LODGE - 3, LODGE_Z - 12, 17, LODGE - 1, LODGE_Z + 12, stone);
		int b = BACK_Y - FLOOR;
		for (int z = -BACK_LENGTH; z <= BACK_LENGTH; z++) {
			double end = Math.max(0, Math.abs(z) - 26) / 10.0;
			int w = (int) Math.round(BACK_WIDTH * Math.sqrt(Math.max(0, 1 - end * end * 0.8)));
			for (int k = 1; k <= 6; k++) {
				int half = w + 2 - k * k / 5;
				if (half >= 0) {
					box(-half, b - k, z, half, b - k, z, k < 3 ? skin : belly);
				}
			}
		}
		for (BlockPos p : SPINES) {
			box(p.getX() - 1, b, p.getZ() - 1, p.getX() + 1, b + 2, p.getZ() + 1, bone);
		}
	}
}
