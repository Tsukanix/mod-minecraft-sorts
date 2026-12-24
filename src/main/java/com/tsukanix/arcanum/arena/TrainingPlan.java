package com.tsukanix.arcanum.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;

/**
 * La salle d'entraînement : une esplanade ronde à ciel ouvert, une ligne claire tous les 10 blocs devant le joueur pour juger
 * les portées, une colonnade autour, et un panneau sombre pour le journal.
 */
final class TrainingPlan extends ArenaPlan {
	/** Y des pieds sur le sol. */
	static final int FLOOR = 64;
	/** Z du joueur ; les lignes sont à 10, 20, 30… blocs devant lui, vers le nord. */
	static final int START = 36;
	static final int RADIUS = 48;
	private static final int BASE = FLOOR - 7;
	private static final int PILLARS = 24;
	private static final int PILLAR_TOP = 13;
	/** Panneau du journal. */
	static final int BOARD_X = -13;
	static final int BOARD_Z = 27;
	private static final int BOARD_HALF = 6;
	private static final int BOARD_TOP = 8;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte fill = add(Blocks.DEEPSLATE_BRICKS);
	private final byte tile = add(Blocks.DEEPSLATE_TILES);
	private final byte slab = add(Blocks.POLISHED_DEEPSLATE);
	private final byte line = add(Blocks.SMOOTH_QUARTZ);
	private final byte rune = add(Blocks.AMETHYST_BLOCK);
	private final byte pillar = add(Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
	private final byte marble = add(Blocks.CALCITE);
	private final byte lamp = add(Blocks.PEARLESCENT_FROGLIGHT);
	private final byte panel = add(Blocks.POLISHED_BLACKSTONE);
	private final byte frame = add(Blocks.GOLD_BLOCK);

	TrainingPlan() {
		super(BASE, 40, RADIUS + 3, RADIUS + 3);
	}

	@Override
	public BlockPos home() {
		return new BlockPos(0, FLOOR, START);
	}

	@Override
	protected boolean column(int x, int z, byte[] out) {
		double r = Math.hypot(x, z);
		if (r > RADIUS + 2.6) {
			return false;
		}
		int ground = FLOOR - BASE - 1; // indice du bloc sous les pieds
		out[0] = bedrock;
		for (int i = 1; i < ground; i++) {
			out[i] = fill;
		}
		out[ground] = surface(x, z, r);
		if (r >= RADIUS - 0.5) {
			rim(x, z, r, out, ground);
		}
		if (z == BOARD_Z && Math.abs(x - BOARD_X) <= BOARD_HALF) {
			for (int h = 1; h <= BOARD_TOP; h++) {
				boolean edge = h == BOARD_TOP || Math.abs(x - BOARD_X) == BOARD_HALF;
				out[ground + h] = edge ? frame : panel;
			}
		}
		return true;
	}

	private byte surface(int x, int z, double r) {
		int ahead = START - z;
		if (r < RADIUS - 4 && Math.abs(x) <= 20 && ahead > 0 && ahead % 10 == 0) {
			return line;
		}
		if (Math.abs(Math.hypot(x, z - START) - 2.5) < 0.6 || Math.abs(r - (RADIUS - 3)) < 0.6) {
			return rune;
		}
		return (Math.floorDiv(x, 4) + Math.floorDiv(z, 4) & 1) == 0 ? tile : slab;
	}

	/** Muret, colonnes et anneau de pierre. */
	private void rim(int x, int z, double r, byte[] out, int ground) {
		double step = Math.PI * 2 / PILLARS;
		double angle = Math.round(Math.atan2(z, x) / step) * step;
		double away = Math.hypot(x - Math.cos(angle) * (RADIUS + 1), z - Math.sin(angle) * (RADIUS + 1));
		out[ground + 1] = marble;
		if (away < 1.6) {
			for (int h = 2; h < PILLAR_TOP; h++) {
				out[ground + h] = pillar;
			}
			out[ground + PILLAR_TOP] = marble;
			out[ground + PILLAR_TOP + 1] = marble;
			out[ground + PILLAR_TOP + 2] = away < 0.8 ? lamp : AIR;
		} else if (r >= RADIUS + 0.2 && r <= RADIUS + 1.8) {
			out[ground + PILLAR_TOP] = marble;
			// l'arc descend un peu près des colonnes
			if (away < 3) {
				out[ground + PILLAR_TOP - 1] = marble;
			}
		}
	}
}
