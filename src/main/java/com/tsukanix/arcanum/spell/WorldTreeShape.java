package com.tsukanix.arcanum.spell;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Le dessin de l'arbre du monde : tronc cannelé et veiné de sève, racines, vingt-quatre branches en spirale et leurs nuages de
 * feuilles. Que du calcul, sans rien du jeu : il se fait hors du fil du serveur. La même graine donne toujours le même arbre.
 *
 * <p>Les blocs sont rangés dans l'ordre où ils poussent, en {@link #STEPS} étapes : racines, tronc, branches, puis feuilles.
 */
public final class WorldTreeShape {
	public static final int STEPS = 200;
	/** Hauteur pour laquelle les mesures ci-dessous sont écrites ; un arbre plus petit est réduit d'autant. */
	private static final double FULL = 200;
	/** Ce que devient chaque place. */
	public static final byte WOOD = 0;
	public static final byte SAP = 1;
	public static final byte LEAF = 2;
	public static final byte BLOOM = 3;
	private static final int BRANCHES = 24;
	private static final int ROOTS = 9;
	private static final int HALF = 512;

	private final int[] cells;
	private final byte[] kinds;
	/** Premier bloc de chaque étape ; une case de plus pour la fin. */
	private final int[] starts;

	private final Map<Integer, Integer> plan = new HashMap<>();
	private final Random random;
	private final long seed;
	private final int height;
	private final double scale;
	private final double top;
	private final double lean;

	private WorldTreeShape(long seed, int height) {
		this.seed = seed;
		this.height = height;
		this.scale = height / FULL;
		this.top = height * 0.92;
		this.random = new Random(seed);
		this.lean = random.nextDouble() * Math.PI * 2;
		trunk();
		roots();
		for (int i = 0; i < BRANCHES; i++) {
			branch(i);
		}
		crown();
		int[] count = new int[STEPS + 1];
		for (int v : plan.values()) {
			count[v >> 2]++;
		}
		starts = new int[STEPS + 1];
		for (int i = 0; i < STEPS; i++) {
			starts[i + 1] = starts[i] + count[i];
		}
		int[] next = starts.clone();
		cells = new int[plan.size()];
		kinds = new byte[plan.size()];
		plan.forEach((cell, v) -> {
			int at = next[v >> 2]++;
			cells[at] = cell;
			kinds[at] = (byte) (v & 3);
		});
		plan.clear();
	}

	public static WorldTreeShape grow(long seed, int height) {
		return new WorldTreeShape(seed, height);
	}

	public int size() {
		return cells.length;
	}

	/** Nombre de blocs poussés à la fin de cette étape. */
	public int upTo(int step) {
		return starts[Math.clamp(step, 0, STEPS)];
	}

	/** Place du i-ème bloc, par rapport au pied de l'arbre. */
	public int x(int i) {
		return (cells[i] >> 20) - HALF;
	}

	public int y(int i) {
		return (cells[i] >> 10 & 1023) - HALF;
	}

	public int z(int i) {
		return (cells[i] & 1023) - HALF;
	}

	public byte kind(int i) {
		return kinds[i];
	}

	/** Rayon du tronc à cette hauteur : évasé au pied. */
	public static double trunkRadius(double h, int height) {
		double s = height / FULL;
		double up = Math.max(0, h);
		return Math.max(1.1, s * (6.2 - 3 * up / (height * 0.92) + 6 * Math.exp(-up / (11 * s))));
	}

	// ---------- morceaux ----------

	/** L'axe du tronc : il ondule un peu, et passe par le pied. */
	private double axisX(double h) {
		return 5 * scale * (Math.sin(Math.max(0, h) / top * 3.1 + lean) - Math.sin(lean));
	}

	private double axisZ(double h) {
		return 5 * scale * (Math.cos(Math.max(0, h) / top * 2.6 + lean) - Math.cos(lean));
	}

	private static double born(double h, double top) {
		return 0.05 + 0.6 * Math.max(0, h) / top;
	}

	private void trunk() {
		for (int h = -(int) Math.max(4, 12 * scale); h <= top; h++) {
			double cx = axisX(h);
			double cz = axisZ(h);
			double wide = trunkRadius(h, height);
			int reach = (int) Math.ceil(wide * 1.2);
			for (int dx = -reach; dx <= reach; dx++) {
				for (int dz = -reach; dz <= reach; dz++) {
					double d = Math.hypot(dx, dz);
					double turn = Math.atan2(dz, dx);
					double edge = wide * (1 + 0.12 * Math.sin(5 * turn + h * 0.06));
					if (d <= edge) {
						boolean vein = d > edge - 1.4 && Math.sin(3 * turn + h * 0.09) > 0.93;
						put((int) Math.round(cx) + dx, h, (int) Math.round(cz) + dz, vein ? SAP : WOOD, born(h, top));
					}
				}
			}
		}
	}

	private void roots() {
		double foot = trunkRadius(0, height);
		for (int i = 0; i < ROOTS; i++) {
			double turn = Math.PI * 2 * i / ROOTS + random.nextDouble() * 0.4;
			double bend = (random.nextDouble() - 0.5) * 0.9;
			double length = (20 + 8 * random.nextDouble()) * scale;
			for (double d = 0; d <= length; d += 0.5) {
				double t = d / length;
				double a = turn + bend * t;
				double r = foot * 0.7 + d;
				ball(Math.cos(a) * r, (7 * (1 - t) * (1 - t) - 3 * t - 1) * scale, Math.sin(a) * r, Math.max(0.7, 2.2 * scale * (1 - 0.65 * t)), 0.05 * t);
			}
		}
	}

	private void branch(int i) {
		double f = i / (double) (BRANCHES - 1);
		double from = top * (0.48 + 0.48 * f);
		double turn = i * 2.39996 + lean; // l'angle d'or : aucune branche au-dessus d'une autre
		double length = scale * (46 - 26 * Math.pow(f, 1.5)) * (0.85 + 0.3 * random.nextDouble());
		double rise = 0.35 + 0.5 * f;
		double born = born(from, top);
		double bend = (random.nextDouble() - 0.5) * 0.7;
		double[][] tips = new double[3][];
		for (double d = 0; d <= length; d += 0.5) {
			double t = d / length;
			double a = turn + bend * t;
			double x = axisX(from) + Math.cos(a) * d;
			double y = from + length * (rise * t - 0.25 * t * t);
			double z = axisZ(from) + Math.sin(a) * d;
			ball(x, y, z, Math.max(0.7, 2.1 * scale * (1 - 0.65 * t)), born + 0.13 * t);
			for (int k = 0; k < 3; k++) {
				if (t <= 0.55 + 0.225 * k) {
					tips[k] = new double[] { x, y, z };
				}
			}
		}
		for (int k = 0; k < 3; k++) {
			cloud(tips[k][0], tips[k][1] + scale, tips[k][2], Math.max(2.2, scale * (7 + 1.2 * k + 3 * random.nextDouble())), born + 0.13);
		}
	}

	private void crown() {
		double wide = Math.max(2.6, 12 * scale);
		cloud(axisX(top), height - 1 - wide * 0.55, axisZ(top), wide, 0.72);
		for (int i = 0; i < 5; i++) {
			double a = Math.PI * 2 * i / 5 + lean;
			cloud(axisX(top) + Math.cos(a) * 11 * scale, height - 1 - wide * 0.55 - 5 * scale, axisZ(top) + Math.sin(a) * 11 * scale, wide * 0.85, 0.72);
		}
	}

	private void ball(double x, double y, double z, double r, double born) {
		int reach = (int) Math.ceil(r);
		int cx = (int) Math.round(x);
		int cy = (int) Math.round(y);
		int cz = (int) Math.round(z);
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dy = -reach; dy <= reach; dy++) {
				for (int dz = -reach; dz <= reach; dz++) {
					if (dx * dx + dy * dy + dz * dz <= r * r) {
						put(cx + dx, cy + dy, cz + dz, WOOD, born);
					}
				}
			}
		}
	}

	/** Un nuage de feuilles aplati et creux, au bord irrégulier, piqué de fleurs de lumière. */
	private void cloud(double x, double y, double z, double wide, double born) {
		double tall = wide * 0.55;
		int cx = (int) Math.round(x);
		int cy = (int) Math.round(y);
		int cz = (int) Math.round(z);
		int reach = (int) Math.ceil(wide * 1.15);
		int up = (int) Math.ceil(tall * 1.15);
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dy = -up; dy <= up; dy++) {
				for (int dz = -reach; dz <= reach; dz++) {
					double d = Math.sqrt((dx * dx + dz * dz) / (wide * wide) + dy * dy / (tall * tall)) + 0.3 * (noise(cx + dx, cy + dy, cz + dz) - 0.5);
					if (d <= 1 && (d > 0.6 || wide < 4)) {
						put(cx + dx, cy + dy, cz + dz, d > 0.82 && noise(cz + dz, cx + dx, cy + dy) < 0.02 ? BLOOM : LEAF, born + 0.1 * d);
					}
				}
			}
		}
	}

	private double noise(int x, int y, int z) {
		long n = seed ^ x * 73856093L ^ y * 19349663L ^ z * 83492791L;
		n = (n ^ n >>> 29) * 0xBF58476D1CE4E5B9L;
		return (n >>> 40 & 0xFFFF) / 65536.0;
	}

	/** Le bois l'emporte sur les feuilles ; sinon, le premier venu reste. */
	private void put(int x, int y, int z, byte kind, double born) {
		if (y >= height || y <= -HALF || Math.abs(x) >= HALF || Math.abs(z) >= HALF) {
			return;
		}
		int value = Math.clamp((int) (born / 0.9 * STEPS), 0, STEPS - 1) << 2 | kind;
		plan.merge(x + HALF << 20 | y + HALF << 10 | z + HALF, value, (old, now) -> (old & 3) >= LEAF && kind < LEAF ? now : old);
	}
}
