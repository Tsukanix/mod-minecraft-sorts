package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * Le Temple des sables : une cour ronde à ciel ouvert, six gros piliers, des salles tout autour. Pendant le raid, les piliers s'usent et
 * s'effondrent ({@link ArenaFalls}, morceaux 0 à 5), puis remontent du sable.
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

	private static final int DEPTH = 14;
	private static final int UP = 48;
	private static final int HX = 104;
	private static final int HZ = 100;
	private static final int LODGE = 30;
	private static final int LODGE_Z = -84;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte stone = add(Blocks.SMOOTH_SANDSTONE);
	private final byte sand = add(Blocks.SAND);
	private final byte deep = add(Blocks.SANDSTONE);
	private final byte pillar = add(Blocks.CUT_SANDSTONE);
	private final byte cap = add(Blocks.CHISELED_SANDSTONE);
	private final List<BlockPos> spawns;

	SandTemplePlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -32; z <= 32; z += 8) {
				out.add(feet(side * 70, 0, z));
			}
		}
		spawns = List.copyOf(out);
	}

	@Override
	public boolean draft() {
		return true;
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
		return feet(team == 1 ? -74 : 74, 0, 0);
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - 84, Math.abs(z) - 64);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Terrain provisoire : la cour et ses piliers, du sable, quelques murets, et la loge. */
	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				boolean lodge = z < -72 && Math.abs(x) <= 18;
				if (outside(x, z) > 6 && !lodge) {
					continue;
				}
				base(x, z, bedrock);
				double r = Math.hypot(x, z);
				int top = lodge ? LODGE : 0;
				box(x, -DEPTH, z, x, top - 2, z, deep);
				set(x, top - 1, z, r <= STAGE + 1 || lodge ? stone : sand);
				if (r > STAGE + 6 && !lodge && Math.floorMod(x, 14) == 3 && Math.floorMod(z, 12) < 2) {
					box(x, 0, z, x, 2, z, stone);
				}
			}
		}
		for (BlockPos p : PILLARS) {
			box(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, PILLAR_HEIGHT - 2, p.getZ() + 1, pillar);
			box(p.getX() - 1, PILLAR_HEIGHT - 1, p.getZ() - 1, p.getX() + 1, PILLAR_HEIGHT - 1, p.getZ() + 1, cap);
		}
	}
}
