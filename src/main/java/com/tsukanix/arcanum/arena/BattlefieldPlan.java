package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** Le Champ de bataille en ruine : une plaine de cendre, une cuvette plate au milieu, des tranchées, des murs brisés, trois fronts et deux bannières. */
public final class BattlefieldPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** La cuvette, plate et libre. */
	public static final int STAGE = 24;
	public static final int STAGE_HEIGHT = 24;
	/** Les trois fronts à tenir, puis les deux bannières à prendre (pieds). */
	public static final List<BlockPos> FRONTS = List.of(new BlockPos(-52, FLOOR, 0), new BlockPos(0, FLOOR, 44), new BlockPos(52, FLOOR, 0));
	public static final List<BlockPos> BANNERS = List.of(new BlockPos(-34, FLOOR, -36), new BlockPos(34, FLOOR, -36));
	/** Les bannières plantées autour de la cuvette : s'y accrocher pendant l'Horizon noir. */
	public static final List<BlockPos> HOLDS = List.of(new BlockPos(-14, FLOOR, -8), new BlockPos(14, FLOOR, -8), new BlockPos(-14, FLOOR, 10), new BlockPos(14, FLOOR, 10));
	/** D'où il commande (pieds). */
	public static final BlockPos COMMAND = new BlockPos(0, FLOOR, -18);

	private static final int DEPTH = 8;
	private static final int UP = 34;
	private static final int HX = 96;
	private static final int HZ = 84;
	private static final int LODGE = 16;
	private static final int LODGE_Z = -74;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte deep = add(Blocks.DEEPSLATE);
	private final byte ash = add(Blocks.GRAY_CONCRETE);
	private final byte pale = add(Blocks.LIGHT_GRAY_TERRACOTTA);
	private final byte burnt = add(Blocks.BLACKSTONE);
	private final byte ruin = add(Blocks.STONE_BRICKS);
	private final byte ember = add(Blocks.MAGMA_BLOCK);
	private final List<BlockPos> spawns;

	BattlefieldPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int x = 70; x <= 80; x += 5) {
				for (int z = -9; z <= 9; z += 6) {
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
		return Math.max(Math.abs(x) - 86, Math.abs(z) - 62);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Terrain provisoire : la plaine de cendre, sa cuvette, des murs en ruine et la loge. */
	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				boolean lodge = z < -66 && z > -83 && Math.abs(x) <= 18;
				double out = outside(x, z);
				if (out > 8 && !lodge) {
					continue;
				}
				base(x, z, bedrock);
				if (lodge) {
					box(x, -DEPTH, z, x, LODGE - 2, z, deep);
					set(x, LODGE - 1, z, burnt);
					continue;
				}
				double r = Math.hypot(x, z);
				int hash = Math.floorMod(x * 31 + z * 17 + x * z, 37);
				box(x, -DEPTH, z, x, -2, z, deep);
				set(x, -1, z, r <= STAGE + 0.5 ? r > STAGE - 1 || Math.floorMod((int) r, 8) == 7 ? pale : ash : hash == 0 ? ember : hash < 9 ? burnt : ash);
				if (out > 0) {
					box(x, 0, z, x, (int) Math.min(9, out * 1.6 + hash % 3), z, burnt); // le bord remonte : on ne sort pas
					continue;
				}
				// Des pans de murs, jamais dans la cuvette ni sur les chemins.
				if (r > STAGE + 5 && Math.abs(z) > 10 && Math.abs(x) > 6 && clear(x, z) && (Math.floorMod(x, 18) == 5 && Math.floorMod(z, 15) < 7 || Math.floorMod(z, 21) == 4 && Math.floorMod(x, 24) < 6)) {
					box(x, 0, z, x, 1 + hash % 4, z, ruin);
				}
			}
		}
	}

	private static boolean clear(int x, int z) {
		return BANNERS.stream().noneMatch(b -> Math.hypot(b.getX() - x, b.getZ() - z) < 7) && FRONTS.stream().noneMatch(b -> Math.hypot(b.getX() - x, b.getZ() - z) < 9);
	}
}
