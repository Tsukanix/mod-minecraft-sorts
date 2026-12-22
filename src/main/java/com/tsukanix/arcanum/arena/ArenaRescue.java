package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Personne ne reste coincé : cherche, comme un marcheur sans aucun sort, les cases d'où l'on ne rejoint pas le milieu d'une carte en
 * cours de dessin, et y pose l'échelle d'un ouvrier (ou bouche un petit creux). À lancer à la fin de {@link ArenaCanvas#draw}.
 */
final class ArenaRescue {
	private static final int NORTH = ArenaCanvas.NORTH;
	private static final int SOUTH = ArenaCanvas.SOUTH;
	private static final int WEST = ArenaCanvas.WEST;
	private static final int EAST = ArenaCanvas.EAST;
	private static final byte AIR = ArenaPlan.AIR;
	private static final int LONGEST = 11;

	private final ArenaCanvas plan;
	private final int h0;
	private final int top;
	private final int nx;
	private final int nz;
	private final int ny;
	private final int x0;
	private final int z0;
	private final Predicate<BlockPos> absent;
	private final byte[] ladder;
	private final byte post;
	private final byte filler;
	private final byte[] kind;
	private final byte[] kinds = new byte[128];
	private final boolean[] full = new boolean[128];
	private boolean[] open;
	private int ladders;

	/**
	 * @param halfX demi-largeur de la zone de jeu ; {@code north}, {@code south} : ses bords en z ; {@code depth}, {@code up} : ceux du dessin
	 * @param absent cases vides pendant la recherche ; {@code ladder} : échelles contre un mur au nord, au sud, à l'ouest, à l'est
	 * @param post borne posée sur une saillie sans issue ; {@code filler} : bouche un creux dont le fond n'est pas plein
	 */
	ArenaRescue(ArenaCanvas plan, int halfX, int north, int south, int depth, int up, Predicate<BlockPos> absent, byte[] ladder, byte post, byte filler) {
		this.plan = plan;
		this.h0 = -depth - 1;
		this.top = up;
		this.nx = halfX * 2 + 7;
		this.nz = north + south + 7;
		this.ny = depth + up + 4;
		this.x0 = -halfX - 3;
		this.z0 = -north - 3;
		this.absent = absent;
		this.ladder = ladder;
		this.post = post;
		this.filler = filler;
		this.kind = new byte[nx * nz * ny];
	}

	private int at(int x, int h, int z) {
		int a = x - x0;
		int c = z - z0;
		int b = h - h0;
		return a < 0 || a >= nx || c < 0 || c >= nz || b < 0 || b >= ny ? -1 : (a * nz + c) * ny + b;
	}

	private int x(int i) {
		return i / (ny * nz) + x0;
	}

	private int h(int i) {
		return i % ny + h0;
	}

	private int z(int i) {
		return i / ny % nz + z0;
	}

	private int up(int i, int k) {
		int b = i % ny + k;
		return b < 0 ? 2 : b >= ny ? 0 : kind[i + k];
	}

	private boolean pass(int i, int k) {
		int v = up(i, k);
		return v == 0 || v == 4;
	}

	private boolean stands(int i) {
		int k = kind[i];
		if (k == 4) {
			return pass(i, 1);
		}
		if (k == 1) {
			return pass(i, 1) && pass(i, 2);
		}
		int under = up(i, -1);
		return k == 0 && pass(i, 1) && i % ny > 0 && (under == 2 || under == 4);
	}

	private void steps(int i, java.util.function.IntConsumer out) {
		if (kind[i] == 4 && up(i, 1) != 2 && i % ny + 1 < ny && stands(i + 1)) {
			out.accept(i + 1);
		}
		if ((kind[i] == 4 || up(i, -1) == 4) && i % ny > 0 && stands(i - 1)) {
			out.accept(i - 1);
		}
		for (int s = 0; s < 4; s++) {
			int j = at(x(i) + (s == WEST ? -1 : s == EAST ? 1 : 0), h(i), z(i) + (s == NORTH ? -1 : s == SOUTH ? 1 : 0));
			if (j < 0) {
				continue;
			}
			if (stands(j)) {
				out.accept(j);
			}
			if (pass(i, 2) && j % ny + 1 < ny && kind[j] != 3 && stands(j + 1)) {
				out.accept(j + 1);
			}
			if (pass(j, 0) && pass(j, 1)) {
				int k = j;
				while (k % ny > 0 && pass(k, 0) && !stands(k)) {
					k--;
				}
				if (stands(k)) {
					out.accept(k);
				}
			}
		}
	}

	/** Répare tout ; retourne le nombre d'échelles posées. */
	int run() {
		for (int b = 0; b < 128; b++) {
			try {
				BlockState s = plan.state((byte) b);
				full[b] = s.isSolidRender();
				VoxelShape shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
				double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
				kinds[b] = (byte) (s.getBlock() instanceof LadderBlock ? 4 : top <= 0 ? 0 : top <= 0.51 ? 1 : top <= 1.01 ? 2 : 3);
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		for (int i = 0; i < kind.length; i++) {
			int x = x(i);
			int h = h(i);
			int z = z(i);
			kind[i] = absent.test(new BlockPos(x, plan.floor + h, z)) ? 0 : kinds[plan.get(x, h, z)];
		}
		flood();
		for (int pass = 0; pass < 60 && round(); pass++) {
			// jusqu'à ce que tout rejoigne le milieu
		}
		return ladders;
	}

	/** Les cases que l'on peut rejoindre par les airs. */
	private void flood() {
		open = new boolean[kind.length];
		int[] todo = new int[kind.length];
		int n = 1;
		todo[0] = at(0, top + 1, 0);
		open[todo[0]] = true;
		int[] moves = { 1, -1, ny, -ny, ny * nz, -ny * nz };
		while (n > 0) {
			int i = todo[--n];
			int y = i % ny;
			int z = i / ny % nz;
			for (int m = 0; m < 6; m++) {
				int j = i + moves[m];
				if (m == 0 && y == ny - 1 || m == 1 && y == 0 || m == 2 && z == nz - 1 || m == 3 && z == 0 || j < 0 || j >= kind.length || open[j] || !pass(j, 0)) {
					continue;
				}
				open[j] = true;
				todo[n++] = j;
			}
		}
	}

	/** Une passe : vrai si quelque chose a été ajouté. */
	private boolean round() {
		int[] id = new int[kind.length];
		int n = 0;
		int[] cell = new int[1 << 16];
		for (int i = 0; i < kind.length; i++) {
			if (stands(i)) {
				if (n == cell.length) {
					cell = java.util.Arrays.copyOf(cell, n * 2);
				}
				cell[n++] = i;
				id[i] = n;
			}
		}
		int[] from = new int[n * 4];
		int[] next = new int[n * 4];
		int[] first = new int[n + 1];
		int[] edges = { 1 };
		int[][] list = { from, next };
		for (int k = 1; k <= n; k++) {
			int me = k;
			steps(cell[k - 1], j -> {
				if (edges[0] == list[0].length) {
					list[0] = java.util.Arrays.copyOf(list[0], edges[0] * 2);
					list[1] = java.util.Arrays.copyOf(list[1], edges[0] * 2);
				}
				list[0][edges[0]] = me;
				list[1][edges[0]] = first[id[j]];
				first[id[j]] = edges[0]++;
			});
		}
		boolean[] good = new boolean[n + 1];
		int[] todo = new int[n + 1];
		int m = 0;
		int goal = id[at(0, 0, 0)];
		good[goal] = true;
		todo[m++] = goal;
		while (m > 0) {
			int k = todo[--m];
			for (int e = first[k]; e != 0; e = list[1][e]) {
				if (!good[list[0][e]]) {
					good[list[0][e]] = true;
					todo[m++] = list[0][e];
				}
			}
		}
		// les cases perdues, groupées : une réparation par groupe et par passe
		int[] group = new int[n + 1];
		for (int k = 1; k <= n; k++) {
			group[k] = k;
		}
		boolean any = false;
		for (int k = 1; k <= n; k++) {
			if (!good[k] && lost(cell[k - 1])) {
				any = true;
				int me = k;
				steps(cell[k - 1], j -> {
					if (!good[id[j]]) {
						group[root(group, me)] = root(group, id[j]);
					}
				});
			}
		}
		if (!any) {
			return false;
		}
		java.util.Map<Integer, int[]> best = new java.util.TreeMap<>();
		java.util.Map<Integer, List<Integer>> all = new java.util.TreeMap<>();
		for (int k = 1; k <= n; k++) {
			int i = cell[k - 1];
			if (good[k] || !lost(i)) {
				continue;
			}
			int g = root(group, k);
			all.computeIfAbsent(g, v -> new ArrayList<>()).add(i);
			for (int s = 0; s < 4; s++) {
				int j = at(x(i) + (s == WEST ? -1 : s == EAST ? 1 : 0), h(i), z(i) + (s == NORTH ? -1 : s == SOUTH ? 1 : 0));
				if (j < 0 || kind[i] != 0) {
					continue;
				}
				int tall = 0;
				while (tall <= LONGEST && pass(i, tall) && up(j, tall) == 2 && full[plan.get(x(j), h(j) + tall, z(j))]) {
					tall++;
				}
				if (tall < 2 || tall > LONGEST || !pass(i, tall) || !stands(j + tall) || !good[id[j + tall]]) {
					continue;
				}
				int[] old = best.get(g);
				int score = tall * 1000 - Math.abs(z(i)) - Math.abs(x(i));
				if (old == null || score > old[0]) {
					best.put(g, new int[] { score, i, s, tall });
				}
			}
		}
		for (var e : all.entrySet()) {
			int[] b = best.get(e.getKey());
			if (b != null) {
				for (int k = 0; k < b[3]; k++) {
					plan.set(x(b[1]), h(b[1]) + k, z(b[1]), ladder[b[2]]);
					kind[b[1] + k] = 4;
				}
				ladders += b[3];
				continue;
			}
			for (int i : e.getValue()) { // un creux : on le comble ; une saillie au-dessus du vide : une borne, on n'y tient plus
				boolean pit = false;
				for (int side = 0; side < 4 && !pit; side++) {
					int j = at(x(i) + (side == WEST ? -1 : side == EAST ? 1 : 0), h(i), z(i) + (side == NORTH ? -1 : side == SOUTH ? 1 : 0));
					pit = j >= 0 && (stands(j + 1) && good[id[j + 1]] || stands(j + 2) && good[id[j + 2]]);
				}
				byte under = plan.get(x(i), h(i) - 1, z(i));
				byte b1 = kind[i] == 1 ? AIR : !pit ? post : full[under] ? under : filler;
				plan.set(x(i), h(i), z(i), b1);
				kind[i] = kinds[b1];
			}
		}
		return true;
	}

	private boolean lost(int i) {
		return open[i] && plan.outside(x(i) + 0.5, z(i) + 0.5) < 0.5;
	}

	private static int root(int[] group, int k) {
		while (group[k] != k) {
			group[k] = group[group[k]];
			k = group[k];
		}
		return k;
	}
}
