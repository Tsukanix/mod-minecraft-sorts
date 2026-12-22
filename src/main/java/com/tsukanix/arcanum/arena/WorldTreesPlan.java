package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * La Forêt des arbres-mondes : des troncs grands comme des tours, et trois étages reliés par des rampes et des branches (le sol, les
 * passerelles, la canopée). Au milieu, une clairière ronde où dort le Cœur-racine.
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
	private static final int UP = 70;
	private static final int HX = 112;
	private static final int HZ = 104;
	static final int X = 88;
	static final int Z = 72;
	private static final int LODGE = 40;
	private static final int LODGE_Z = -90;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte wood = add(Blocks.STRIPPED_OAK_WOOD);
	private final List<BlockPos> spawns;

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

	private static List<BlockPos> ring(int n, double radius, double turn) {
		List<BlockPos> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			double a = turn + i * Math.PI * 2 / n;
			out.add(new BlockPos((int) Math.round(Math.cos(a) * radius), FLOOR, (int) Math.round(Math.sin(a) * radius)));
		}
		return List.copyOf(out);
	}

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
		return Math.max(Math.abs(x) - X, Math.abs(z) - Z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Terrain provisoire : le sol, la loge et le dessous des sources hautes. */
	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				boolean lodge = z < -78 && Math.abs(x) <= 18;
				if (outside(x, z) > 6 && !lodge) {
					continue;
				}
				base(x, z, bedrock);
				box(x, -DEPTH, z, x, (lodge ? LODGE : 0) - 1, z, moss);
			}
		}
		for (BlockPos s : SPRINGS) {
			int g = s.getY() - FLOOR;
			if (g > 0) {
				box(s.getX() - 4, 0, s.getZ() - 4, s.getX() + 4, g - 1, s.getZ() + 4, wood);
			}
		}
	}
}
