package com.tsukanix.arcanum.arena;

import java.util.Arrays;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Un plan que l'on dessine en volume, au lieu de l'écrire colonne par colonne : boîtes, tours, cônes, boules, lignes. La carte
 * n'écrit que {@link #draw} ; le dessin se fait une seule fois, au premier tronçon demandé.
 *
 * <p>Les hauteurs {@code h} se comptent depuis le sol principal : h = 0 est la case des pieds. Les formes comprennent leurs deux
 * bouts. Une {@link Paint} choisit le bloc case par case ; {@link #KEEP} laisse la case comme elle est.
 */
abstract class ArenaCanvas extends ArenaPlan {
	/** Rendu par une peinture : ne change pas cette case. */
	static final byte KEEP = -1;
	/** Sens des escaliers rendus par {@link #stairs} : ils montent vers ce côté. */
	static final int NORTH = 0;
	static final int SOUTH = 1;
	static final int WEST = 2;
	static final int EAST = 3;

	/** Quel bloc mettre ici ? */
	interface Paint {
		byte at(int x, int h, int z);
	}

	protected final int floor;
	protected final int depth;
	private final int hx;
	private final int hz;
	private final int tall;
	private final int wide;
	private final int deep;
	/** Le dessin fini ; null tant que personne ne l'a demandé. */
	private volatile byte[] done;
	private byte[] cells;
	private byte[] fence = {};
	private int removed;
	private long nanos;

	/** De {@code depth} blocs sous le sol (plus le socle) à {@code up} blocs au-dessus. */
	protected ArenaCanvas(int floor, int depth, int up, int halfX, int halfZ) {
		super(floor - depth - 1, depth + 1 + up, halfX, halfZ);
		this.floor = floor;
		this.depth = depth;
		this.hx = halfX;
		this.hz = halfZ;
		this.tall = depth + 1 + up;
		this.wide = halfX * 2 + 1;
		this.deep = halfZ * 2 + 1;
	}

	/** Un bloc de chaque morceau qui flotte exprès (vraies coordonnées) : ce qui y tient n'est pas retiré. */
	protected java.util.List<BlockPos> roots() {
		return java.util.List.of();
	}

	/** Dessine toute la carte. Appelé une seule fois ; aucun hasard sans graine fixe. */
	protected abstract void draw();

	@Override
	protected final boolean column(int x, int z, byte[] out) {
		byte[] all = done;
		if (all == null) {
			all = drawn();
		}
		int from = index(x, z);
		System.arraycopy(all, from, out, 0, tall);
		for (byte b : out) {
			if (b != AIR) {
				return true;
			}
		}
		return false;
	}

	private synchronized byte[] drawn() {
		if (done == null) {
			long start = System.nanoTime();
			cells = new byte[wide * deep * tall];
			draw();
			removed = settle();
			connect();
			nanos = System.nanoTime() - start;
			done = cells;
			cells = null;
		}
		return done;
	}

	/** Durée du dessin, en millisecondes (tests). */
	final long drawMillis() {
		drawn();
		return nanos / 1_000_000;
	}

	/** Blocs qui ne touchaient rien, retirés à la fin du dessin (tests). */
	final int floating() {
		drawn();
		return removed;
	}

	private int index(int x, int z) {
		return ((x + hx) * deep + z + hz) * tall;
	}

	protected final BlockPos feet(int x, int h, int z) {
		return new BlockPos(x, floor + h, z);
	}

	// ------------------------------------------------------------------ palette

	/** Escaliers posés à l'envers, rangés comme {@link #stairs}. */
	protected final byte[] stairsTop(Block block) {
		net.minecraft.core.Direction[] dirs = { net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST,
			net.minecraft.core.Direction.EAST };
		byte[] out = new byte[4];
		for (int i = 0; i < 4; i++) {
			out[i] = add(block.defaultBlockState().setValue(StairBlock.FACING, dirs[i]).setValue(StairBlock.HALF, Half.TOP));
		}
		return out;
	}

	/** Une barrière et ses 16 formes : on pose toujours la première, le dessin fini choisit les bonnes liaisons. Une seule par carte. */
	protected final byte fence(Block block) {
		fence = new byte[16];
		for (int m = 0; m < 16; m++) {
			BlockState s = block.defaultBlockState();
			fence[m] = add(s.setValue(CrossCollisionBlock.NORTH, (m & 1) != 0).setValue(CrossCollisionBlock.EAST, (m & 2) != 0)
				.setValue(CrossCollisionBlock.SOUTH, (m & 4) != 0).setValue(CrossCollisionBlock.WEST, (m & 8) != 0));
		}
		return fence[0];
	}

	// ------------------------------------------------------------------ dessin

	protected final boolean inside(int x, int h, int z) {
		return Math.abs(x) <= hx && Math.abs(z) <= hz && h > -depth - 1 && h < tall - depth - 1;
	}

	protected final byte get(int x, int h, int z) {
		return inside(x, h, z) ? cells[index(x, z) + h + depth + 1] : AIR;
	}

	protected final boolean air(int x, int h, int z) {
		return get(x, h, z) == AIR;
	}

	/** Pose un bloc ; sans effet hors de la carte et sur le socle. */
	protected final void set(int x, int h, int z, byte b) {
		if (b != KEEP && inside(x, h, z)) {
			cells[index(x, z) + h + depth + 1] = b;
		}
	}

	/** Pose seulement si la case est vide. */
	protected final void add(int x, int h, int z, byte b) {
		if (air(x, h, z)) {
			set(x, h, z, b);
		}
	}

	/** Le socle incassable sous cette colonne. */
	protected final void base(int x, int z, byte b) {
		cells[index(x, z)] = b;
	}

	/** Première case vide au-dessus du dernier bloc de la colonne. */
	protected final int top(int x, int z) {
		for (int h = tall - depth - 2; h > -depth - 1; h--) {
			if (!air(x, h, z)) {
				return h + 1;
			}
		}
		return -depth;
	}

	protected final void box(int x0, int h0, int z0, int x1, int h1, int z1, Paint paint) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
				for (int h = Math.min(h0, h1); h <= Math.max(h0, h1); h++) {
					set(x, h, z, paint.at(x, h, z));
				}
			}
		}
	}

	protected final void box(int x0, int h0, int z0, int x1, int h1, int z1, byte b) {
		box(x0, h0, z0, x1, h1, z1, (x, h, z) -> b);
	}

	protected final void carve(int x0, int h0, int z0, int x1, int h1, int z1) {
		box(x0, h0, z0, x1, h1, z1, AIR);
	}

	/** Anneau debout, de {@code in} (non compris ; négatif : plein) à {@code out}. */
	protected final void tube(double cx, double cz, double in, double out, int h0, int h1, Paint paint) {
		int r = (int) Math.ceil(out);
		for (int x = (int) cx - r; x <= cx + r; x++) {
			for (int z = (int) cz - r; z <= cz + r; z++) {
				double d = Math.hypot(x - cx, z - cz);
				if (d <= out && d > in) {
					for (int h = h0; h <= h1; h++) {
						set(x, h, z, paint.at(x, h, z));
					}
				}
			}
		}
	}

	protected final void disc(double cx, double cz, double r, int h0, int h1, Paint paint) {
		tube(cx, cz, -1, r, h0, h1, paint);
	}

	/** Toit pointu creux : rayon {@code r} en bas, une pointe à {@code h0 + high}. */
	protected final void cone(double cx, double cz, double r, int h0, int high, Paint paint) {
		for (int k = 0; k <= high; k++) {
			double now = r * Math.pow(1 - k / (high + 0.5), 1.15);
			double next = r * Math.pow(Math.max(0, 1 - (k + 1) / (high + 0.5)), 1.15);
			tube(cx, cz, k > high - 4 ? -1 : Math.min(now - 1.3, next - 0.6), Math.max(now, 0.4), h0 + k, h0 + k, paint);
		}
	}

	protected final void ball(double cx, double ch, double cz, double r, Paint paint) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				for (int h = (int) Math.floor(ch - r); h <= ch + r; h++) {
					if ((x - cx) * (x - cx) + (z - cz) * (z - cz) + (h - ch) * (h - ch) <= r * r) {
						set(x, h, z, paint.at(x, h, z));
					}
				}
			}
		}
	}

	/** Trait d'épaisseur {@code 2 r} (0 : un bloc), sans trou. */
	protected final void line(double x0, double h0, double z0, double x1, double h1, double z1, double r, byte b) {
		double n = Math.max(1, Math.ceil(Math.max(Math.abs(x1 - x0), Math.max(Math.abs(h1 - h0), Math.abs(z1 - z0))) * 2));
		for (int i = 0; i <= n; i++) {
			double k = i / n;
			double x = x0 + (x1 - x0) * k;
			double h = h0 + (h1 - h0) * k;
			double z = z0 + (z1 - z0) * k;
			if (r <= 0) {
				set((int) Math.round(x), (int) Math.round(h), (int) Math.round(z), b);
			} else {
				ball(x, h, z, r, (a, c, d) -> b);
			}
		}
	}

	// ------------------------------------------------------------------ finitions

	/** Retire tout ce qui ne tient à rien (voisinage par les faces et les arêtes) ; retourne le nombre de blocs. */
	private int settle() {
		boolean[] held = new boolean[cells.length];
		int[] todo = new int[1 << 16];
		int n = 0;
		for (int i = 0; i < cells.length; i += tall) {
			if (cells[i] != AIR) {
				held[i] = true;
				if (n == todo.length) {
					todo = Arrays.copyOf(todo, n * 2);
				}
				todo[n++] = i;
			}
		}
		for (BlockPos p : roots()) {
			int i = index(p.getX(), p.getZ()) + p.getY() - minY();
			if (cells[i] != AIR && !held[i]) {
				held[i] = true;
				todo[n++] = i;
			}
		}
		int across = deep * tall;
		while (n > 0) {
			int i = todo[--n];
			int y = i % tall;
			int z = i / tall % deep;
			int x = i / across;
			for (int k = 0; k < 27; k++) {
				int dx = k / 9 - 1;
				int dy = k / 3 % 3 - 1;
				int dz = k % 3 - 1;
				int far = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
				if (far == 0 || far == 3 || x + dx < 0 || x + dx >= wide || z + dz < 0 || z + dz >= deep || y + dy < 0 || y + dy >= tall) {
					continue;
				}
				int j = i + dx * across + dz * tall + dy;
				if (cells[j] != AIR && !held[j]) {
					held[j] = true;
					if (n == todo.length) {
						todo = Arrays.copyOf(todo, n * 2);
					}
					todo[n++] = j;
				}
			}
		}
		int count = 0;
		for (int i = 0; i < cells.length; i++) {
			if (cells[i] != AIR && !held[i]) {
				cells[i] = AIR;
				count++;
			}
		}
		return count;
	}

	/** Écrit la forme exacte de chaque barrière, comme le jeu la calculerait. */
	private void connect() {
		if (fence.length == 0) {
			return;
		}
		boolean[] full = new boolean[128];
		for (int b = 0; b < 128; b++) {
			try {
				full[b] = state((byte) b).isSolidRender();
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		int[][] sides = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
		for (int x = -hx; x <= hx; x++) {
			for (int z = -hz; z <= hz; z++) {
				int at = index(x, z);
				for (int i = 1; i < tall; i++) {
					if (!isFence(cells[at + i])) {
						continue;
					}
					int mask = 0;
					for (int s = 0; s < 4; s++) {
						byte o = get(x + sides[s][0], i - depth - 1, z + sides[s][1]);
						mask |= full[o] || isFence(o) ? 1 << s : 0;
					}
					cells[at + i] = fence[mask];
				}
			}
		}
	}

	private boolean isFence(byte b) {
		return b >= fence[0] && b <= fence[15];
	}

	// ------------------------------------------------------------------ hasard fixe

	static int hash(int x, int y, int z) {
		int h = x * 73428767 ^ y * 912931 ^ z * 42317861;
		h = (h ^ h >>> 13) * 1274126177;
		h = (h ^ h >>> 15) * 668265263;
		return (h ^ h >>> 16) & 0x7fffffff;
	}

	/** De 0 à 1, sans lien entre voisins. */
	static double speck(int x, int y, int z) {
		return hash(x, y, z) / (double) 0x7fffffff;
	}

	private static double soft(double t) {
		return t * t * (3 - 2 * t);
	}

	/** Bruit doux de 0 à 1 ; {@code scale} : taille des taches, en blocs. */
	static double noise(double x, double z, double scale, int seed) {
		x /= scale;
		z /= scale;
		int ix = (int) Math.floor(x);
		int iz = (int) Math.floor(z);
		double fx = soft(x - ix);
		double fz = soft(z - iz);
		double a = speck(ix, seed, iz) * (1 - fx) + speck(ix + 1, seed, iz) * fx;
		double b = speck(ix, seed, iz + 1) * (1 - fx) + speck(ix + 1, seed, iz + 1) * fx;
		return a * (1 - fz) + b * fz;
	}

	static double noise(double x, double y, double z, double scale, int seed) {
		y /= scale;
		int iy = (int) Math.floor(y);
		double f = soft(y - iy);
		return noise(x, z, scale, seed + iy * 131) * (1 - f) + noise(x, z, scale, seed + (iy + 1) * 131) * f;
	}
}
