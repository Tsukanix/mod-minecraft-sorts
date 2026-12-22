package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le Pont des titans : un pont de pierre au-dessus du vide, un camp à chaque bout, une place ronde au milieu. Au nord, un géant assis le
 * porte. Pendant le raid, son bras se pose contre la place et devient un chemin ({@link ArenaFalls}, morceau 0, caché au départ).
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

	private static final int DEPTH = 30;
	private static final int UP = 52;
	private static final int HX = 100;
	private static final int HZ = 84;
	private static final int LODGE = 26;
	private static final int LODGE_Z = 58;
	private static final double ARM = 3.2;

	private final byte stone = add(Blocks.STONE_BRICKS);
	private final byte pale = add(Blocks.POLISHED_ANDESITE);
	private final byte skin = add(Blocks.TUFF_BRICKS);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte half = add(Blocks.TUFF_BRICK_SLAB);
	private final byte rail = add(Blocks.STONE_BRICK_WALL);
	private final List<BlockPos> spawns;

	BridgePlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int x = 66; x <= 78; x += 6) {
				for (int z = -6; z <= 6; z += 4) {
					out.add(feet(side * x, 0, z));
				}
			}
		}
		spawns = List.copyOf(out);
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
			boolean rest = Math.hypot(x - b.getX(), z - b.getZ()) <= 5.3;
			if (rest) {
				return b.getY() - FLOOR; // un palier rond à chaque sceau
			}
			if (d <= ARM && d < best) {
				best = d;
				top = a.getY() - FLOOR + (b.getY() - a.getY()) * t;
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
		return Math.max(Math.abs(x) - 86, Math.max(-z - 60, z - 34));
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Tout flotte au-dessus du vide : ces morceaux-là restent. */
	@Override
	protected List<BlockPos> roots() {
		return List.of(new BlockPos(0, FLOOR - 1, 0), new BlockPos(0, FLOOR + LODGE - 1, LODGE_Z), new BlockPos(0, FLOOR - 10, -54), CLIMB.get(1).below(), CLIMB.get(2).below());
	}

	/** Terrain provisoire : le pont, sa place, un géant en gros blocs, son bras et la loge. */
	@Override
	protected void draw() {
		for (int x = -HX + 8; x <= HX - 8; x++) {
			for (int z = -HZ + 8; z <= HZ - 8; z++) {
				double r = Math.hypot(x, z);
				boolean bridge = Math.abs(x) <= 86 && Math.abs(z) <= WIDE;
				if (bridge || r <= STAGE + 0.5) {
					int thick = 3 + (Math.floorMod(x, 24) < 5 ? 14 : 0);
					box(x, -thick, z, x, -2, z, stone);
					set(x, -1, z, r <= STAGE + 0.5 && Math.floorMod((int) r, 5) == 0 ? pale : stone);
					if (bridge && Math.abs(z) == WIDE && r > STAGE + 1 && Math.floorMod(x, 9) > 1) {
						set(x, 0, z, rail);
					}
				}
				if (Math.abs(x) <= 18 && Math.abs(z - LODGE_Z) <= 9) {
					box(x, LODGE - 2, z, x, LODGE - 1, z, stone);
				}
				// Le torse du géant : une masse ronde derrière le pont.
				double chest = Math.hypot(x / 25.0, (z + 44) / 12.0);
				if (chest <= 1) {
					int up = (int) (-6 + 20 * Math.sqrt(1 - chest * chest));
					box(x, -26, z, x, up, z, skin);
					if (up > 4 && Math.floorMod(x * 7 + z * 11, 13) < 5) {
						set(x, up, z, moss);
					}
				}
				// Les épaules : deux masses rondes d'où partent les bras.
				double shoulder = Math.hypot((Math.abs(x) - 22) / 8.0, (z + 41) / 8.0);
				if (shoulder <= 1) {
					double h = 9 * Math.sqrt(1 - shoulder * shoulder);
					box(x, (int) (4 - h), z, x, (int) (4 + h), z, skin);
				}
				double top = arm(x, z);
				if (top > 0) {
					int whole = (int) Math.floor(top);
					box(x, whole - 3, z, x, whole - 1, z, skin);
					if (top > whole) {
						set(x, whole, z, half);
					}
				}
			}
		}
	}

	/** Pour les essais : le bloc du bras sous ce point de passage. */
	public BlockState under(int stop) {
		BlockPos p = CLIMB.get(stop);
		return at(p.getX(), p.getY() - 1, p.getZ());
	}
}
