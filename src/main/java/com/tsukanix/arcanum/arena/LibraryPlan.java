package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** La Bibliothèque infinie : une grande salle de lecture, des allées de rayonnages tout autour, une galerie et un plafond de lampes. */
public final class LibraryPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** La salle de lecture, plate et libre. */
	public static final int STAGE = 18;
	public static final int STAGE_HEIGHT = 18;
	/** Quatre pupitres au bord de la salle (pieds) : les titres de l'énigme, puis les livres à rendre. */
	public static final List<BlockPos> BOOKS = List.of(new BlockPos(-13, FLOOR, -9), new BlockPos(13, FLOOR, -9), new BlockPos(13, FLOOR, 9), new BlockPos(-13, FLOOR, 9));
	/** Où dorment les quatre livres perdus, au fond des allées (pieds). */
	public static final List<BlockPos> LOST = List.of(new BlockPos(-46, FLOOR, -26), new BlockPos(46, FLOOR, -26), new BlockPos(46, FLOOR, 26), new BlockPos(-46, FLOOR, 26));

	private static final int DEPTH = 8;
	private static final int UP = 34;
	private static final int HX = 84;
	private static final int HZ = 84;
	private static final int WALL_X = 74;
	private static final int WALL_Z = 50;
	private static final int LODGE = 16;
	private static final int LODGE_Z = -66;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte deep = add(Blocks.DEEPSLATE);
	private final byte wood = add(Blocks.DARK_OAK_PLANKS);
	private final byte pale = add(Blocks.SPRUCE_PLANKS);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte wall = add(Blocks.POLISHED_DEEPSLATE);
	private final byte lamp = add(Blocks.GLOWSTONE);
	private final List<BlockPos> spawns;

	LibraryPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int x = 60; x <= 68; x += 4) {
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

	/** Terrain provisoire : parquet, rayonnages en allées, murs de livres, lampes, et la loge derrière. */
	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				boolean lodge = z < -WALL_Z - 4 && z > -76 && Math.abs(x) <= 18;
				double out = outside(x, z);
				if (out > 4 && !lodge) {
					continue;
				}
				base(x, z, bedrock);
				if (lodge) {
					box(x, -DEPTH, z, x, LODGE - 2, z, deep);
					set(x, LODGE - 1, z, wood);
					continue;
				}
				double r = Math.hypot(x, z);
				box(x, -DEPTH, z, x, -2, z, deep);
				set(x, -1, z, r <= STAGE + 0.5 && Math.floorMod((int) r, 6) != 5 ? pale : wood);
				if (out > 0) {
					box(x, 0, z, x, z < 0 && Math.abs(x) <= 18 ? LODGE - 3 : 26, z, out > 1 ? wall : books); // la loge voit par-dessus
					continue;
				}
				boolean path = Math.abs(z) <= 9 || r <= STAGE + 5 || Math.floorMod(x, 30) < 4 || Math.floorMod(x, 30) > 25;
				if (!path && Math.floorMod(Math.abs(z), 8) >= 4 && Math.floorMod(Math.abs(z), 8) <= 5) {
					box(x, 0, z, x, 4, z, books);
					set(x, 5, z, wood);
				}
				if (r > STAGE + 6 && Math.floorMod(x, 12) == 0 && Math.floorMod(z, 16) == 0) {
					set(x, 14, z, lamp);
				}
			}
		}
	}
}
