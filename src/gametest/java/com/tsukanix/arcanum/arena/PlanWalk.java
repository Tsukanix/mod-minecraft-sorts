package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Marche sur le plan d'une carte, sans monde : où un joueur sans aucun sort peut-il aller à pied ? Il saute d'un bloc, tombe de
 * n'importe quelle hauteur et grimpe aux échelles. Sert aux tests de toutes les cartes.
 */
final class PlanWalk {
	private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	private final int x0;
	private final int y0;
	private final int z0;
	private final int nx;
	private final int ny;
	private final int nz;
	/** 0 : on passe ; 1 : dalle basse ; 2 : plein ; 3 : trop haut pour y monter (barrière) ; 4 : échelle. */
	private final byte[] kind;
	private final ArenaPlan plan;
	/** Case de départ d'un courant d'air → cases où il porte. */
	private final Map<Integer, List<Integer>> winds = new java.util.HashMap<>();

	PlanWalk(ArenaPlan plan, int halfX, int halfZ) {
		this(plan, halfX, halfZ, p -> false);
	}

	/** {@code drowned} : ces cases vides sont en lave en ce moment ; on n'y marche pas. */
	PlanWalk(ArenaPlan plan, int halfX, int halfZ, java.util.function.Predicate<BlockPos> drowned) {
		this(plan, halfX, halfZ, drowned, p -> false);
	}

	/** {@code gone} : ces blocs du plan sont absents en ce moment ({@link ArenaFalls}). */
	PlanWalk(ArenaPlan plan, int halfX, int halfZ, java.util.function.Predicate<BlockPos> drowned, java.util.function.Predicate<BlockPos> gone) {
		this.plan = plan;
		x0 = -halfX;
		z0 = -halfZ;
		y0 = plan.minY();
		nx = halfX * 2 + 1;
		nz = halfZ * 2 + 1;
		ny = plan.height() + 3;
		kind = new byte[nx * ny * nz];
		Map<BlockState, Byte> known = new IdentityHashMap<>();
		for (int i = 0; i < kind.length; i++) {
			BlockPos p = pos(i);
			kind[i] = known.computeIfAbsent(plan.at(p.getX(), p.getY(), p.getZ()), PlanWalk::kind);
			if (gone.test(p)) {
				kind[i] = 0;
			}
			if (kind[i] == 0 && drowned.test(p)) {
				kind[i] = 3;
			}
		}
	}

	/** Ces courants d'air portent aussi : il suffit de marcher sur leur dalle. */
	PlanWalk with(List<ArenaWinds.Wind> some) {
		winds.clear();
		for (ArenaWinds.Wind w : some) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					winds.computeIfAbsent(index(w.from().offset(dx, 0, dz)), k -> new ArrayList<>()).add(index(w.to()));
				}
			}
		}
		return this;
	}

	private static byte kind(BlockState s) {
		if (s.getBlock() instanceof LadderBlock) {
			return 4;
		}
		if (s.is(net.minecraft.world.level.block.Blocks.LAVA)) {
			return 3;
		}
		VoxelShape shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		double top = shape.isEmpty() ? 0 : shape.max(net.minecraft.core.Direction.Axis.Y);
		return (byte) (top <= 0 ? 0 : top <= 0.51 ? 1 : top <= 1.01 ? 2 : 3);
	}

	BlockPos pos(int i) {
		return new BlockPos(x0 + i / (ny * nz), y0 + i % ny, z0 + i / ny % nz);
	}

	int index(BlockPos p) {
		return index(p.getX(), p.getY(), p.getZ());
	}

	private int index(int x, int y, int z) {
		int a = x - x0;
		int b = y - y0;
		int c = z - z0;
		return a < 0 || a >= nx || b < 0 || b >= ny || c < 0 || c >= nz ? -1 : (a * nz + c) * ny + b;
	}

	private int at(int i, int up) {
		int y = i % ny + up;
		return y < 0 ? 2 : y >= ny ? 0 : kind[i + up];
	}

	private boolean pass(int i, int up) {
		int k = at(i, up);
		return k == 0 || k == 4;
	}

	/** Un joueur peut-il se tenir ici (pieds dans cette case) ? */
	boolean stands(int i) {
		int k = kind[i];
		if (k == 4) {
			return pass(i, 1);
		}
		if (k == 1) {
			return pass(i, 1) && pass(i, 2);
		}
		int under = at(i, -1);
		return k == 0 && pass(i, 1) && i % ny > 0 && (under == 2 || under == 4);
	}

	/** Les cases où mène un pas depuis {@code i}. */
	private void steps(int i, java.util.function.IntConsumer out) {
		if (kind[i] == 4 && at(i, 1) != 2 && i % ny + 1 < ny && stands(i + 1)) {
			out.accept(i + 1);
		}
		if ((kind[i] == 4 || at(i, -1) == 4) && i % ny > 0 && stands(i - 1)) {
			out.accept(i - 1);
		}
		if (!winds.isEmpty()) {
			winds.getOrDefault(i, List.of()).forEach(out::accept);
		}
		BlockPos p = pos(i);
		for (int[] s : SIDES) {
			int j = index(p.getX() + s[0], p.getY(), p.getZ() + s[1]);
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

	/** Distance à pied depuis ces points (-1 : hors d'atteinte) ; {@code back} : distance pour les rejoindre. */
	int[] far(List<BlockPos> from, boolean back) {
		int[][] before = back ? reversed() : null;
		int[] far = new int[kind.length];
		java.util.Arrays.fill(far, -1);
		int[] todo = new int[kind.length];
		int[] n = new int[2];
		for (BlockPos p : from) {
			far[index(p)] = 0;
			todo[n[1]++] = index(p);
		}
		while (n[0] < n[1]) {
			int i = todo[n[0]++];
			java.util.function.IntConsumer visit = j -> {
				if (far[j] < 0) {
					far[j] = far[i] + 1;
					todo[n[1]++] = j;
				}
			};
			if (back) {
				for (int k = before[0][i]; k < before[0][i + 1]; k++) {
					visit.accept(before[1][k]);
				}
			} else {
				steps(i, visit);
			}
		}
		return far;
	}

	/** Tous les pas, à l'envers : { début de chaque case, cases d'où l'on vient }. */
	private int[][] reversed() {
		int[] start = new int[kind.length + 1];
		for (int i = 0; i < kind.length; i++) {
			if (stands(i)) {
				steps(i, j -> start[j + 1]++);
			}
		}
		for (int i = 0; i < kind.length; i++) {
			start[i + 1] += start[i];
		}
		int[] next = start.clone();
		int[] from = new int[start[kind.length]];
		for (int i = 0; i < kind.length; i++) {
			if (stands(i)) {
				int at = i;
				steps(i, j -> from[next[j]++] = at);
			}
		}
		return new int[][] { start, from };
	}

	/** Cases ouvertes sur le ciel, même par un détour : tout ce qu'un joueur peut rejoindre avec ses sorts. */
	private boolean[] open() {
		boolean[] seen = new boolean[kind.length];
		int[] todo = new int[kind.length];
		int n = 1;
		todo[0] = index(plan.center().getX(), y0 + ny - 1, plan.center().getZ());
		seen[todo[0]] = true;
		int[] moves = { 1, -1, ny, -ny, ny * nz, -ny * nz };
		while (n > 0) {
			int i = todo[--n];
			int y = i % ny;
			int z = i / ny % nz;
			for (int m = 0; m < 6; m++) {
				int j = i + moves[m];
				if (m == 0 && y == ny - 1 || m == 1 && y == 0 || m == 2 && z == nz - 1 || m == 3 && z == 0 || j < 0 || j >= kind.length || seen[j] || !pass(j, 0)) {
					continue;
				}
				seen[j] = true;
				todo[n++] = j;
			}
		}
		return seen;
	}

	/** Ce qu'on trouve en cherchant les pièges : combien de cases praticables, et celles d'où l'on ne rejoint pas le milieu. */
	record Traps(int walkable, List<BlockPos> stuck) {
		/** Les pièges rassemblés par endroits de 8 blocs, les plus gros d'abord. */
		String places() {
			Map<BlockPos, Integer> by = new java.util.HashMap<>();
			stuck.forEach(p -> by.merge(new BlockPos(p.getX() >> 3, p.getY() >> 3, p.getZ() >> 3), 1, Integer::sum));
			List<String> out = new ArrayList<>();
			by.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(40).forEach(e -> {
				BlockPos one = stuck.stream().filter(p -> p.getX() >> 3 == e.getKey().getX() && p.getY() >> 3 == e.getKey().getY() && p.getZ() >> 3 == e.getKey().getZ()).findFirst().orElseThrow();
				out.add(e.getValue() + " vers " + one.toShortString());
			});
			return String.join(" ; ", out);
		}
	}

	Traps traps() {
		return traps(plan.center(), p -> true);
	}

	/** Les pièges parmi ces cases : celles d'où l'on ne rejoint pas {@code goal}. */
	Traps traps(BlockPos goal, java.util.function.Predicate<BlockPos> among) {
		int[] back = far(List.of(goal), true);
		boolean[] open = open();
		int walkable = 0;
		List<BlockPos> stuck = new ArrayList<>();
		for (int i = 0; i < kind.length; i++) {
			if (!open[i] || !stands(i)) {
				continue;
			}
			BlockPos p = pos(i);
			if (plan.outside(p.getX() + 0.5, p.getZ() + 0.5) >= 0 || !among.test(p)) {
				continue;
			}
			walkable++;
			if (back[i] < 0) {
				stuck.add(p);
			}
		}
		return new Traps(walkable, stuck);
	}
}
