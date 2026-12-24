package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le plan du Colisée du mode PvP : quel bloc va où. Une fonction pure, sans monde : le générateur de la dimension
 * ({@link ColosseumGenerator}) construit avec, et la réparation ({@link ArenaRepair}) compare le monde avec.
 *
 * <p>Centre en (0, 0). Tout est mesuré avec deux nombres : {@code s}, la distance au bord de la piste (négative dans la
 * piste, 0 à {@link #RING} dans les gradins), et la travée ({@link #BAYS} autour de l'ellipse), qui place arches et colonnes.
 * Les hauteurs {@code h} se comptent depuis le sol de la piste : h = 0 est le premier bloc d'air.
 */
public final class ColosseumPlan {
	/** Demi-axes de la piste (240 x 200) et épaisseur des gradins (extérieur 340 x 300). */
	public static final int A = 120;
	public static final int B = 100;
	public static final int RING = 50;
	/** Esplanade autour du mur extérieur. */
	static final int PLAZA = 12;
	/** Y des pieds d'un joueur debout sur la piste. */
	public static final int FLOOR = 64;
	/** Épaisseur de la piste au-dessus du socle incassable. */
	static final int DEPTH = 10;
	public static final int MIN_Y = FLOOR - DEPTH - 1;
	static final int WALL = 80;
	static final int HEIGHT = DEPTH + 1 + WALL + 16;
	private static final int H0 = DEPTH + 1;
	static final int BAYS = 80;
	/** Loge d'attente, au-dessus de la porte nord. */
	static final int LODGE = 27;
	static final int LODGE_HALF = 17;

	private static final List<BlockState> PALETTE = new ArrayList<>();
	private static final byte AIR = add(Blocks.AIR);
	private static final byte BASE = add(Blocks.BEDROCK);
	private static final byte SAND = add(Blocks.SANDSTONE);
	private static final byte SMOOTH = add(Blocks.SMOOTH_SANDSTONE);
	private static final byte CUT = add(Blocks.CUT_SANDSTONE);
	private static final byte CARVED = add(Blocks.CHISELED_SANDSTONE);
	private static final byte RED_LINE = add(Blocks.SMOOTH_RED_SANDSTONE);
	private static final byte RED_CUT = add(Blocks.CUT_RED_SANDSTONE);
	private static final byte QUARTZ = add(Blocks.SMOOTH_QUARTZ);
	private static final byte PILLAR = add(Blocks.QUARTZ_PILLAR);
	private static final byte MARBLE = add(Blocks.CALCITE);
	private static final byte SHADE = add(Blocks.DYED_TERRACOTTA.brown());
	private static final byte DARK = add(Blocks.CONCRETE.black());
	private static final byte GRATE = add(Blocks.POLISHED_BLACKSTONE);
	private static final byte CLOTH = add(Blocks.WOOL.red());
	private static final byte CREST = add(Blocks.WOOL.yellow());
	private static final byte GOLD = add(Blocks.GOLD_BLOCK);
	private static final byte LAMP = add(Blocks.OCHRE_FROGLIGHT);
	private static final byte MAST = add(Blocks.STRIPPED_DARK_OAK_LOG);
	/** Marches des gradins, montant vers l'extérieur : nord, sud, ouest, est ; pierre, puis allées en quartz. */
	private static final byte[] SEAT = stairs(Blocks.SMOOTH_SANDSTONE_STAIRS);
	private static final byte[] SEAT_RED = stairs(Blocks.SMOOTH_RED_SANDSTONE_STAIRS);
	private static final byte[] AISLE = stairs(Blocks.SMOOTH_QUARTZ_STAIRS);
	private static final BlockState[] STATES = PALETTE.toArray(BlockState[]::new);

	private static final double[] ARC = arc();
	private static final List<Ruin> RUINS = ruins();
	private static final ConcurrentHashMap<Long, Optional<byte[]>> CHUNKS = new ConcurrentHashMap<>();
	private static final List<BlockPos> SPAWNS = spawns();

	/** Le même plan, pour ce qui sert à toutes les cartes. */
	public static final ArenaPlan PLAN = new ArenaPlan(MIN_Y, HEIGHT, 0, 0) {
		@Override
		protected boolean column(int x, int z, byte[] out) {
			throw new UnsupportedOperationException();
		}

		@Override
		public BlockPos home() {
			return ColosseumPlan.lodge();
		}

		@Override
		public double outside(double x, double z) {
			return depth(x, z) - 43; // les gradins font partie du terrain
		}

		@Override
		public int ceiling() {
			return FLOOR + 110;
		}

		@Override
		public List<BlockPos> spawns() {
			return SPAWNS;
		}

		@Override
		public BlockPos center() {
			return new BlockPos(0, FLOOR + 3, 0); // l'estrade, autour de l'obélisque
		}

		@Override
		public BlockPos stage() {
			return new BlockPos(0, FLOOR, 36); // devant l'obélisque
		}

		@Override
		public BlockState state(byte b) {
			return ColosseumPlan.state(b);
		}

		@Override
		public byte[] chunk(int cx, int cz) {
			return ColosseumPlan.chunk(cx, cz);
		}

		@Override
		public BlockState at(int x, int y, int z) {
			return ColosseumPlan.at(x, y, z);
		}

		@Override
		public List<ChunkPos> chunks() {
			return ColosseumPlan.chunks();
		}

		@Override
		public boolean ready() {
			return ColosseumPlan.ready();
		}
	};

	private ColosseumPlan() {
	}

	private static byte add(Block block) {
		return add(block.defaultBlockState());
	}

	private static byte add(BlockState state) {
		PALETTE.add(state);
		return (byte) (PALETTE.size() - 1);
	}

	private static byte[] stairs(Block block) {
		byte[] out = new byte[4];
		Direction[] dirs = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };
		for (int i = 0; i < 4; i++) {
			out[i] = add(block.defaultBlockState().setValue(StairBlock.FACING, dirs[i]));
		}
		return out;
	}

	// ------------------------------------------------------------------ lecture

	static BlockState state(byte b) {
		return STATES[b];
	}

	/** Blocs d'un tronçon, rangés par y, z, x depuis {@link #MIN_Y} ; null si le tronçon est vide. */
	static byte[] chunk(int cx, int cz) {
		return CHUNKS.computeIfAbsent(ChunkPos.pack(cx, cz), k -> Optional.ofNullable(compute(cx, cz))).orElse(null);
	}

	private static byte[] compute(int cx, int cz) {
		byte[] out = new byte[HEIGHT * 256];
		byte[] column = new byte[HEIGHT];
		boolean any = false;
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				if (!column((cx << 4) + lx, (cz << 4) + lz, column)) {
					continue;
				}
				any = true;
				for (int y = 0; y < HEIGHT; y++) {
					out[y << 8 | lz << 4 | lx] = column[y];
				}
			}
		}
		return any ? out : null;
	}

	/** Le bloc prévu ici (air hors du plan). */
	public static BlockState at(int x, int y, int z) {
		int i = y - MIN_Y;
		if (i < 0 || i >= HEIGHT) {
			return STATES[AIR];
		}
		byte[] c = chunk(x >> 4, z >> 4);
		return c == null ? STATES[AIR] : STATES[c[i << 8 | (z & 15) << 4 | x & 15]];
	}

	private static volatile List<ChunkPos> all = List.of();

	/** Calcule tout le plan d'avance (à appeler hors du fil du serveur). */
	static void warm() {
		if (all.isEmpty()) {
			all = List.copyOf(chunkList());
		}
	}

	static boolean ready() {
		return !all.isEmpty();
	}

	/** Tronçons du Colisée, du centre vers l'extérieur. */
	public static List<ChunkPos> chunks() {
		warm();
		return all;
	}

	private static List<ChunkPos> chunkList() {
		List<ChunkPos> out = new ArrayList<>();
		int rx = (A + RING + PLAZA >> 4) + 1;
		int rz = (B + RING + PLAZA >> 4) + 1;
		for (int cx = -rx - 1; cx <= rx; cx++) {
			for (int cz = -rz - 1; cz <= rz; cz++) {
				if (chunk(cx, cz) != null) {
					out.add(new ChunkPos(cx, cz));
				}
			}
		}
		out.sort((p, q) -> Double.compare(Math.hypot(p.x() + 0.5, p.z() + 0.5), Math.hypot(q.x() + 0.5, q.z() + 0.5)));
		return out;
	}

	/** Distance au bord de la piste, le long des ellipses emboîtées : négative dans la piste. */
	public static double depth(double x, double z) {
		double lo = -B + 0.5;
		double hi = 400;
		if (Math.hypot(x / (A + lo), z / (B + lo)) <= 1) {
			return lo;
		}
		for (int i = 0; i < 26; i++) {
			double mid = (lo + hi) / 2;
			if (Math.hypot(x / (A + mid), z / (B + mid)) > 1) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return (lo + hi) / 2;
	}

	/** Y des pieds sur la plus basse surface libre de cette colonne, à partir de {@code from}. */
	public static int standY(int x, int z, int from) {
		for (int y = Math.max(from, MIN_Y + 1); y < MIN_Y + HEIGHT + 2; y++) {
			if (at(x, y, z).isAir() && at(x, y + 1, z).isAir() && !at(x, y - 1, z).isAir()) {
				return y;
			}
		}
		return FLOOR;
	}

	/** Points d'apparition sûrs, sur la piste (pieds). */
	public static List<BlockPos> spawnPoints() {
		return SPAWNS;
	}

	/** Milieu de la loge d'attente (pieds). */
	public static BlockPos lodge() {
		return new BlockPos(0, FLOOR + LODGE, -(B + 12));
	}

	// ------------------------------------------------------------------ géométrie

	private static double[] arc() {
		int n = 4096;
		double a = A + RING / 2.0;
		double b = B + RING / 2.0;
		double[] sum = new double[n + 1];
		for (int i = 1; i <= n; i++) {
			double t0 = Math.PI * 2 * (i - 1) / n;
			double t1 = Math.PI * 2 * i / n;
			sum[i] = sum[i - 1] + Math.hypot(a * (Math.cos(t1) - Math.cos(t0)), b * (Math.sin(t1) - Math.sin(t0)));
		}
		for (int i = 0; i <= n; i++) {
			sum[i] *= BAYS / sum[n];
		}
		return sum;
	}

	/** Position autour de l'ellipse, en travées (0 à {@link #BAYS}) ; les 4 portes tombent au milieu d'une travée. */
	private static double bay(double x, double z, double s) {
		double t = Math.atan2(z / (B + s), x / (A + s)) / (Math.PI * 2);
		t = (t < 0 ? t + 1 : t) * 4096;
		int i = Math.min(4095, (int) t);
		return ARC[i] + (ARC[i + 1] - ARC[i]) * (t - i);
	}

	private static int hash(int x, int y, int z) {
		int h = x * 73428767 ^ y * 912931 ^ z * 42317861;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7fffffff;
	}

	private static byte masonry(int x, int h, int z) {
		int r = hash(x, h, z) % 10;
		return r < 5 ? SMOOTH : r < 8 ? CUT : SAND;
	}

	private static void put(byte[] c, int h, byte b) {
		int i = h + H0;
		if (i > 0 && i < HEIGHT) {
			c[i] = b;
		}
	}

	private static void fill(byte[] c, int from, int to, byte b) {
		for (int h = from; h < to; h++) {
			put(c, h, b);
		}
	}

	/** Hauteur des gradins (premier bloc d'air). */
	private static int profile(double s) {
		if (s < 1) {
			return 9;
		}
		if (s < 5) {
			return 8;
		}
		if (s < 18) {
			return 9 + (int) (s - 5);
		}
		if (s < 21) {
			return 21;
		}
		if (s < 35) {
			return 26 + (int) (s - 21);
		}
		return s < 38 ? 40 : 44;
	}

	/** Remplit une colonne ; retourne faux si elle est vide. */
	private static boolean column(int x, int z, byte[] c) {
		Arrays.fill(c, AIR);
		if (Math.abs(x) > A + RING + PLAZA || Math.abs(z) > B + RING + PLAZA) {
			return false;
		}
		double s = depth(x, z);
		if (s >= RING + PLAZA) {
			return false;
		}
		c[0] = BASE;
		for (int h = -DEPTH; h < 0; h++) {
			put(c, h, h > -3 ? SMOOTH : masonry(x, h, z));
		}
		double u = bay(x, z, s);
		if (s < 0) {
			floor(c, x, z, s, u);
			return true;
		}
		int k = Math.floorMod((int) Math.floor(u + 0.5), BAYS);
		double width = Math.PI * 2 * ((A + B) / 2.0 + s) / BAYS;
		double l = Math.abs(u + 0.5 - Math.floor(u + 0.5) - 0.5) * width;
		double edge = width / 2 - l;
		if (s >= RING) {
			put(c, -1, (x + z & 7) == 0 ? RED_LINE : CUT);
			if (s < RING + 1.2) { // corniches et pilastres en saillie
				for (int h = 0; h < WALL; h++) {
					if (h % 20 >= 18 || edge < 1.1) {
						put(c, h, h % 20 >= 18 ? QUARTZ : PILLAR);
					}
				}
			}
			return true;
		}
		if (s < 46) {
			stands(c, x, z, s, k, l, edge);
		} else {
			wall(c, x, z, s, u, k, l, edge);
		}
		gate(c, x, z, s);
		lodge(c, x, z, s);
		return true;
	}

	private static void stands(byte[] c, int x, int z, double s, int k, double l, double edge) {
		int top = profile(s);
		for (int h = 0; h < top; h++) {
			put(c, h, masonry(x, h, z));
		}
		int side = Math.abs(z) * A > Math.abs(x) * B ? z < 0 ? 0 : 1 : x < 0 ? 2 : 3;
		boolean seats = s >= 5 && s < 18 || s >= 21 && s < 35;
		if (seats) {
			boolean aisle = k % 4 == 2 && l < 1.6;
			put(c, top - 1, (aisle ? AISLE : (int) s % 6 == 0 ? SEAT_RED : SEAT)[side]);
		} else {
			put(c, top - 1, QUARTZ);
		}
		if (s < 1) { // mur de la piste : bandeau sculpté, lampes, garde-corps
			fill(c, 0, 2, RED_CUT);
			put(c, 6, CARVED);
			if (k % 2 == 0 && l < 0.7) {
				put(c, 4, LAMP);
			}
			if (edge < 0.8) {
				fill(c, 0, 9, PILLAR);
			}
		}
		if (s >= 21 && s < 22) { // petit mur entre les deux étages de gradins : portes sombres et bandeau
			put(c, 25, CARVED);
			if (k % 2 == 1 && l < 1.6) {
				fill(c, 21, 24, DARK);
			}
		}
		if (s >= 38) { // galerie à colonnes
			if (s < 39.6 && edge < 1.0) {
				fill(c, 44, 54, PILLAR);
			}
			if (s < 40) {
				fill(c, 54, 57, edge < 1.0 ? CARVED : MARBLE);
				if (s < 39 && k % 2 == 0 && l < 1.6) {
					fill(c, 49, 57, CLOTH);
					put(c, 52, CREST);
				}
			}
			fill(c, 57, 59, h(s) ? RED_CUT : QUARTZ);
			if (s >= 45 && l < 0.7) {
				put(c, 49, LAMP);
			}
			if (s >= 45 && k % 2 == 0 && l < 2.2) { // grandes bannières devant le mur du haut
				fill(c, 61, 77, l > 1.6 ? CREST : CLOTH);
				if (l < 1.1) {
					fill(c, 67, 71, CREST);
				}
			}
		}
	}

	private static boolean h(double s) {
		return (int) s % 3 == 0;
	}

	private static void wall(byte[] c, int x, int z, double s, double u, int k, double l, double edge) {
		for (int h = 0; h < WALL; h++) {
			int floor = h / 20;
			int hh = h % 20;
			byte b = masonry(x, h, z);
			if (hh >= 18) {
				b = QUARTZ;
			} else if (edge < 1.1) {
				b = PILLAR;
			} else if (l < 3.2 && hh >= (floor == 0 ? 0 : 3) && hh < 12 + Math.sqrt(Math.max(0, 10.3 - l * l))) {
				if (floor == 3 && k % 2 == 1) {
					b = AIR; // baies ouvertes tout en haut : on voit le ciel au travers
				} else if (s >= 47.6) {
					b = AIR;
					boolean statue = floor > 0 && k % 2 == 0 && s < 49.4;
					if (statue && (hh < 10 && l < 1.3 || hh < 12 && l < 0.7)) {
						b = hh < 5 ? CARVED : MARBLE;
					}
				} else {
					b = SHADE;
				}
			}
			put(c, h, b);
		}
		if (s < 47 && k % 2 == 0 && l < 3.2) {
			fill(c, 60, 78, SMOOTH); // derrière les bannières
		}
		if (s >= 48 && ((int) Math.floor(u * 6) & 1) == 0) {
			fill(c, WALL, WALL + 2, CUT); // créneaux
		}
		if (k % 5 == 0 && s >= 47.5) { // mâts et drapeaux
			if (s < 49 && l < 0.7) {
				fill(c, WALL, WALL + 14, MAST);
			} else if (s < 49 && l < 5.2 && u + 0.5 - Math.floor(u + 0.5) > 0.5) {
				fill(c, WALL + 9, WALL + 13, l > 2 && l < 3.5 ? CREST : CLOTH);
			}
		}
	}

	/** Les 4 portes : un tunnel voûté sous les gradins, fermé par une herse. */
	private static void gate(byte[] c, int x, int z, double s) {
		int side = Math.abs(z) <= 9 ? Math.abs(z) : Math.abs(x) <= 9 ? Math.abs(x) : 99;
		if (side > 9) {
			return;
		}
		int arch = side > 7 ? 0 : 11 + (int) Math.round(Math.sqrt(49 - side * side));
		if (side > 7) {
			if (s < 2 || s >= 48) {
				fill(c, 0, 20, QUARTZ);
			}
			if (side == 8 && (int) s % 9 == 4) {
				put(c, 6, LAMP);
			}
			return;
		}
		for (int h = 0; h < arch; h++) {
			byte b = AIR;
			if (s >= 45 && s < 47) {
				b = DARK;
			} else if (s >= 43 && s < 45) {
				b = h % 3 == 2 || side % 3 == 0 ? GRATE : AIR;
			}
			put(c, h, b);
		}
		if (s < 2) {
			fill(c, arch, 20, QUARTZ);
			if (side <= 1) {
				fill(c, 18, 20, GOLD);
			}
		}
	}

	/** Loge au-dessus de la porte nord : on y attend le début du combat. */
	private static void lodge(byte[] c, int x, int z, double s) {
		int ax = Math.abs(x);
		if (z > 0 || ax > LODGE_HALF || s < 2 || s >= 24) {
			return;
		}
		for (int h = 20; h < LODGE; h++) {
			if (c[h + H0] == AIR || h >= profile(s) - 1) {
				put(c, h, h == LODGE - 1 ? ax <= 2 ? CLOTH : QUARTZ : masonry(x, h, z));
			}
		}
		if (ax > 9) {
			for (int h = Math.max(0, profile(s) - 1); h < 20; h++) {
				put(c, h, masonry(x, h, z));
			}
		} else if (s >= 2) {
			for (int h = Math.max(19, profile(s) - 1); h < 20; h++) {
				put(c, h, QUARTZ);
			}
		}
		fill(c, LODGE, WALL / 2, AIR);
		boolean rail = s < 3 || ax == LODGE_HALF;
		if (rail) {
			put(c, LODGE, QUARTZ);
		}
		if ((s < 3 || s >= 23) && (ax == LODGE_HALF || ax == 9)) {
			fill(c, LODGE, LODGE + 10, PILLAR);
		}
		fill(c, LODGE + 10, LODGE + 12, s < 3 || s >= 23 || ax == LODGE_HALF ? GOLD : ax % 6 < 3 ? CLOTH : QUARTZ);
		if (ax == 9 && s >= 12 && s < 13) {
			put(c, LODGE + 10, LAMP);
		}
	}

	// ------------------------------------------------------------------ la piste et ses abris

	/** Un reste de monument sur la piste : pilier debout, colonne couchée ou muret. */
	private record Ruin(int kind, int x, int z, int dx, int dz, int height, int seed) {
		int top(int px, int pz) {
			int rx = Math.abs(px - x);
			int rz = Math.abs(pz - z);
			if (rx > dx || rz > dz) {
				return 0;
			}
			if (kind == 0) { // pilier : coins rognés, sommet cassé
				return dx > 1 && rx == dx && rz == dz ? 0 : height - hash(px, seed, pz) % 3;
			}
			return kind == 1 ? height : Math.max(1, height - hash(px >> 1, seed, pz >> 1) % 3);
		}
	}

	private static List<Ruin> ruins() {
		List<Ruin> out = new ArrayList<>();
		Random r = new Random(20261222L);
		int tries = 0;
		while (out.size() < 60 && tries++ < 20000) {
			int kind = out.size() < 26 ? 0 : out.size() < 36 ? 1 : 2;
			int x = r.nextInt(-A, A);
			int z = r.nextInt(-B, B);
			boolean along = r.nextBoolean();
			int half = kind == 0 ? 1 + r.nextInt(2) : kind == 1 ? 3 + r.nextInt(2) : 3 + r.nextInt(5);
			int thin = kind == 0 ? half : 1;
			Ruin ruin = new Ruin(kind, x, z, kind == 0 || along ? half : thin, kind == 0 || !along ? half : thin,
				kind == 0 ? 5 + r.nextInt(8) : kind == 1 ? 2 : 3 + r.nextInt(2), out.size());
			boolean free = depth(x, z) < -16 && Math.hypot(x, z) > 24 && Math.abs(x) > 6 && Math.abs(z) > 6
				&& Math.hypot(Math.abs(x) - 62, Math.abs(z) - 40) > 21;
			for (Ruin o : out) {
				free &= Math.hypot(o.x - x, o.z - z) > 15;
			}
			if (free) {
				out.add(ruin);
			}
		}
		return List.copyOf(out);
	}

	private static void floor(byte[] c, int x, int z, double s, double u) {
		int ring = (int) -s;
		boolean spoke = Math.abs(u / 10 - Math.rint(u / 10)) * 10 * Math.PI * 2 * (110 + s) / BAYS < 0.8 && ring < 78;
		int r = hash(x, 0, z) % 12;
		put(c, -1, ring % 20 == 3 || spoke ? RED_LINE : r < 8 ? SMOOTH : r < 10 ? SAND : CUT);

		double d = Math.hypot(x, z);
		if (d < 13) { // estrade centrale : 3 marches, colonnes brisées, obélisque
			fill(c, 0, d < 9 ? 3 : d < 11 ? 2 : 1, QUARTZ);
			if (Math.max(Math.abs(x), Math.abs(z)) <= 1) {
				fill(c, 3, 15, MARBLE);
				put(c, 15, GOLD);
			}
			for (int i = 0; i < 8; i++) {
				double a = Math.PI / 4 * i + Math.PI / 8;
				if (Math.hypot(x - Math.cos(a) * 7.5, z - Math.sin(a) * 7.5) < 1.1) {
					fill(c, 3, 7 + hash(i, 5, 9) % 6, PILLAR);
				}
			}
			return;
		}
		int px = Math.abs(x) - 62; // 4 estrades hautes, avec un escalier vers le centre
		int pz = Math.abs(z) - 40;
		if (Math.abs(px) <= 7 && Math.abs(pz) <= 7) {
			for (int h = 0; h < 5; h++) {
				put(c, h, h == 4 ? QUARTZ : masonry(x, h, z));
			}
			if (Math.abs(px) == 7 && Math.abs(pz) == 7) {
				fill(c, 5, 9, PILLAR);
			} else if (px == 7 && Math.abs(pz) > 2) {
				put(c, 5, CUT);
			}
			return;
		}
		if (px < -7 && px >= -12 && Math.abs(pz) <= 2) {
			int h = px + 12;
			fill(c, 0, h, SMOOTH);
			put(c, h, AISLE[x < 0 ? 2 : 3]);
			return;
		}
		int lat = Math.abs(x) > Math.abs(z) ? Math.abs(z) - 13 : Math.abs(x) - 13;
		int deep = Math.abs(x) > Math.abs(z) ? A - 6 - Math.abs(x) : B - 6 - Math.abs(z);
		if (Math.abs(lat) <= 3 && Math.abs(deep) <= 2) { // deux statues devant chaque porte
			statue(c, lat, deep);
			return;
		}
		for (Ruin ruin : RUINS) {
			int top = ruin.top(x, z);
			for (int h = 0; h < top; h++) {
				put(c, h, ruin.kind < 2 ? h == 0 ? CARVED : PILLAR : masonry(x, h, z));
			}
		}
	}

	private static void statue(byte[] c, int a, int b) {
		int w = Math.abs(a);
		if (w <= 2) {
			fill(c, 0, 3, CARVED);
		}
		if (b == 0 && w == 1) {
			fill(c, 3, 7, MARBLE); // jambes
		}
		if (Math.abs(b) <= (w == 0 ? 1 : 0) && w <= 1) {
			fill(c, 7, 12, MARBLE); // corps
		}
		if (b == 0 && w == 2) {
			fill(c, 8, 12, MARBLE); // bras
		}
		if (b == 0 && a == 0) {
			fill(c, 12, 14, MARBLE);
			put(c, 14, GOLD); // casque
		}
		if (b == 0 && a == 3) {
			fill(c, 3, 15, PILLAR); // lance
			put(c, 15, GOLD);
		}
	}

	private static List<BlockPos> spawns() {
		List<BlockPos> out = new ArrayList<>();
		for (int i = 0; i < 24; i++) {
			double a = Math.PI * 2 * (i + 0.5) / 24;
			for (double in = i % 2 == 0 ? 0.82 : 0.55; in > 0.2; in -= 0.03) {
				int x = (int) Math.round(Math.cos(a) * A * in);
				int z = (int) Math.round(Math.sin(a) * B * in);
				boolean flat = true;
				for (int dx = -2; dx <= 2 && flat; dx++) {
					for (int dz = -2; dz <= 2 && flat; dz++) {
						flat = at(x + dx, FLOOR, z + dz).isAir() && !at(x + dx, FLOOR - 1, z + dz).isAir();
					}
				}
				if (flat) {
					out.add(new BlockPos(x, FLOOR, z));
					break;
				}
			}
		}
		return List.copyOf(out);
	}
}
