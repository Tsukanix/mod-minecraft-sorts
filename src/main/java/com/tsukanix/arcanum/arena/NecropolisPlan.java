package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * La Nécropole gelée : des allées de tombeaux sous la neige, un brouillard bas, et au milieu une place ronde. Sous la place, une fosse
 * fermée par une dalle : pendant le raid, elle s'ouvre ({@link ArenaFalls}, morceau 0).
 */
public final class NecropolisPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Rayon de la place : plate, pleine et libre, à part les six braseros. */
	public static final int STAGE = 21;
	public static final int STAGE_HEIGHT = 16;
	/** Les six braseros de la place (pieds) : l'étape du boss s'en sert. */
	public static final List<BlockPos> BRAZIERS = List.of(new BlockPos(15, FLOOR, 0), new BlockPos(7, FLOOR, 13), new BlockPos(-7, FLOOR, 13), new BlockPos(-15, FLOOR, 0),
		new BlockPos(-7, FLOOR, -13), new BlockPos(7, FLOOR, -13));
	/** Les six feux à rallumer dans les allées, avant le boss (pieds). */
	public static final List<BlockPos> FIRES = List.of(new BlockPos(-58, FLOOR, 0), new BlockPos(-40, FLOOR, -40), new BlockPos(0, FLOOR, -52), new BlockPos(40, FLOOR, -40),
		new BlockPos(58, FLOOR, 0), new BlockPos(0, FLOOR, 52));
	/** Les trois tombeaux, un seul s'ouvre (pieds, devant la porte). */
	public static final List<BlockPos> TOMBS = List.of(new BlockPos(-11, FLOOR, -9), new BlockPos(0, FLOOR, -9), new BlockPos(11, FLOOR, -9));
	/** La fosse : rayon en haut, et profondeur ; ses bords sont des marches. */
	public static final int PIT = 5;
	public static final int PIT_DEPTH = 4;

	private static final int DEPTH = 12;
	private static final int UP = 48;
	private static final int HX = 104;
	private static final int HZ = 100;
	private static final int LODGE = 30;
	private static final int LODGE_Z = -84;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte stone = add(Blocks.STONE_BRICKS);
	private final byte snow = add(Blocks.SNOW_BLOCK);
	private final byte slab = add(Blocks.POLISHED_DEEPSLATE);
	private final byte deep = add(Blocks.DEEPSLATE_BRICKS);
	private final byte ice = add(Blocks.BLUE_ICE);
	private final List<BlockPos> spawns;

	NecropolisPlan() {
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
		return 1;
	}

	@Override
	public int piece(int x, int y, int z) {
		// La fosse a des marches : un bloc de moins de rayon par étage.
		int down = FLOOR - 1 - y;
		return down >= 0 && down < PIT_DEPTH && Math.hypot(x, z) <= PIT - down + 0.3 ? 0 : -1;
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

	/** Terrain provisoire : la place et sa fosse bouchée, de la neige autour, quelques murets, et la loge. */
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
				set(x, top - 1, z, r <= PIT + 0.3 ? slab : r <= STAGE + 1 ? stone : snow);
				if (r > STAGE + 6 && !lodge && Math.floorMod(x, 14) == 3 && Math.floorMod(z, 12) < 2) {
					box(x, 0, z, x, 2, z, stone);
				}
			}
		}
		disc(0, 0, 1.5, -PIT_DEPTH - 1, -PIT_DEPTH - 1, (x, h, z) -> ice);
	}
}
