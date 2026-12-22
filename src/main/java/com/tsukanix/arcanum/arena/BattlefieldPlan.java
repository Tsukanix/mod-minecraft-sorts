package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;

/**
 * Le Champ de bataille en ruine : la plaine où la guerre des mages s'est arrêtée net. Le sol garde la forme des sorts : cratères
 * vitrifiés, entaille tranchée dans la terre, vague de pierre figée, pics de glace, arbre foudroyé encore braisé.
 *
 * <p>Du nord au sud, quatre chemins : la crête de la vague et l'armure couchée d'un colosse, que l'on traverse ; la plaine et la place
 * du serment ; la tranchée et ses boyaux ; le ruisseau de cendre et le village. Au nord, le casque du colosse sert de loge ; au sud, son
 * épée est restée plantée dans la colline.
 *
 * <p>Le terrain est le même des deux côtés, en miroir : on ne dessine qu'une moitié ({@code u >= 0}), deux fois. Terre rouge, cuivre et
 * braises à l'ouest ; ardoise, bleu et feux d'âme à l'est.
 */
public final class BattlefieldPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** La place du serment, plate et libre. */
	public static final int STAGE = 24;
	public static final int STAGE_HEIGHT = 24;
	/** Les trois fronts à tenir, puis les deux bannières à prendre (pieds). */
	public static final List<BlockPos> FRONTS = List.of(new BlockPos(-52, FLOOR, 0), new BlockPos(0, FLOOR, 44), new BlockPos(52, FLOOR, 0));
	public static final List<BlockPos> BANNERS = List.of(new BlockPos(-34, FLOOR, -36), new BlockPos(34, FLOOR, -36));
	/** Les bannières plantées autour de la place : s'y accrocher pendant l'Horizon noir. */
	public static final List<BlockPos> HOLDS = List.of(new BlockPos(-14, FLOOR, -8), new BlockPos(14, FLOOR, -8), new BlockPos(-14, FLOOR, 10), new BlockPos(14, FLOOR, 10));
	/** D'où il commande (pieds). */
	public static final BlockPos COMMAND = new BlockPos(0, FLOOR, -18);
	/** Endroits couverts ou en hauteur, dans la moitié est (pieds) : dans l'armure, sous la vague, sur la crête, tranchée, crypte, mur du camp, ruisseau. */
	static final List<BlockPos> CORNERS = List.of(new BlockPos(0, FLOOR, -46), new BlockPos(40, FLOOR, -47), new BlockPos(40, FLOOR + 12, -52), new BlockPos(36, FLOOR - 4, 28), new BlockPos(3, FLOOR - 8, 45),
		new BlockPos(63, FLOOR + 5, 16), new BlockPos(36, FLOOR - 3, 35));

	private static final int DEPTH = 14;
	private static final int UP = 62;
	private static final int HX = 120;
	private static final int HZ = 108;
	private static final int X = 86;
	private static final int Z = 62;
	private static final int LODGE = 26;
	private static final int LODGE_Z = -84;
	/** Le casque du colosse : milieu et demi-tailles. */
	private static final double HELM_Z = -86;
	private static final double HELM_H = 28;

	/** Pierres, toiles, bois et feux d'un camp. */
	private record Dress(byte wall, byte worn, byte trim, byte slab, byte post, byte cloth, byte cloth2, byte plank, byte beam, byte glow, byte flame, byte lamp, byte hung, byte earth, byte earth2, byte vein) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte deep = add(Blocks.DEEPSLATE);
	private final byte stone = add(Blocks.STONE);
	private final byte andesite = add(Blocks.ANDESITE);
	private final byte pale = add(Blocks.POLISHED_ANDESITE);
	private final byte tuff = add(Blocks.TUFF);
	private final byte tuffSmooth = add(Blocks.POLISHED_TUFF);
	private final byte tuffBrick = add(Blocks.TUFF_BRICKS);
	private final byte tuffCarved = add(Blocks.CHISELED_TUFF_BRICKS);
	private final byte tuffSlab = add(Blocks.TUFF_BRICK_SLAB);
	private final byte brick = add(Blocks.STONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_STONE_BRICKS);
	private final byte mossy = add(Blocks.MOSSY_STONE_BRICKS);
	private final byte cobble = add(Blocks.COBBLESTONE);
	private final byte cobbleMoss = add(Blocks.MOSSY_COBBLESTONE);
	private final byte post = add(Blocks.STONE_BRICK_WALL);
	private final byte brickSlab = add(Blocks.STONE_BRICK_SLAB);
	private final byte calcite = add(Blocks.CALCITE);
	private final byte diorite = add(Blocks.DIORITE);
	private final byte coarse = add(Blocks.COARSE_DIRT);
	private final byte rooted = add(Blocks.ROOTED_DIRT);
	private final byte mud = add(Blocks.PACKED_MUD);
	private final byte mudBrick = add(Blocks.MUD_BRICKS);
	private final byte podzol = add(Blocks.PODZOL);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte paleMoss = add(Blocks.PALE_MOSS_BLOCK);
	private final byte carpet = add(Blocks.MOSS_CARPET);
	private final byte basalt = add(Blocks.SMOOTH_BASALT);
	private final byte black = add(Blocks.BLACKSTONE);
	private final byte obsidian = add(Blocks.OBSIDIAN);
	private final byte slate = add(Blocks.POLISHED_DEEPSLATE);
	private final byte blackGlass = add(Blocks.STAINED_GLASS.black());
	private final byte greyGlass = add(Blocks.STAINED_GLASS.gray());
	private final byte ash = add(Blocks.CONCRETE.lightGray());
	private final byte ashSoft = add(Blocks.WOOL.lightGray());
	private final byte ashDark = add(Blocks.CONCRETE.gray());
	private final byte ice = add(Blocks.PACKED_ICE);
	private final byte iceBlue = add(Blocks.BLUE_ICE);
	private final byte snow = add(Blocks.SNOW_BLOCK);
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte iron = add(Blocks.IRON_BLOCK);
	private final byte bar = add(Blocks.IRON_BARS);
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte chainX = add(Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
	private final byte plank = add(Blocks.SPRUCE_PLANKS);
	private final byte plankSlab = add(Blocks.SPRUCE_SLAB);
	private final byte[] plankStair = stairs(Blocks.SPRUCE_STAIRS);
	private final byte beam = add(Blocks.SPRUCE_WOOD);
	private final byte bare = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte charred = add(Blocks.DARK_OAK_WOOD);
	private final byte fence = fence(Blocks.SPRUCE_FENCE);
	private final byte sail = add(Blocks.WOOL.white());
	private final byte hay = add(Blocks.HAY_BLOCK);
	private final byte books = add(Blocks.BOOKSHELF);
	/** Une corbeille d'osier pleine de terre : un gabion. */
	private final byte gabion = add(Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 6));
	private final byte sack = add(Blocks.SMOOTH_SANDSTONE);
	private final byte sackSlab = add(Blocks.SMOOTH_SANDSTONE_SLAB);
	/** La vitre de la loge : rien ne gêne la vue. */
	private final byte pane = add(Blocks.BARRIER);
	private final byte light = add(Blocks.LIGHT);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte grass = add(Blocks.SHORT_GRASS);
	private final byte fern = add(Blocks.FERN);
	private final byte dry = add(Blocks.SHORT_DRY_GRASS);
	private final byte dryTall = add(Blocks.TALL_DRY_GRASS);
	private final byte poppy = add(Blocks.POPPY);
	private final byte tulip = add(Blocks.ORANGE_TULIP);
	private final byte cornflower = add(Blocks.CORNFLOWER);
	private final byte allium = add(Blocks.ALLIUM);
	private final byte daisy = add(Blocks.OXEYE_DAISY);
	private final byte shrub = add(Blocks.BUSH);
	private final byte[] ladder = ladders();

	private final Dress west = new Dress(add(Blocks.BRICKS), mudBrick, add(Blocks.CUT_COPPER.waxed().unaffected()), add(Blocks.BRICK_SLAB), add(Blocks.BRICK_WALL), add(Blocks.WOOL.red()), add(Blocks.WOOL.orange()),
		add(Blocks.MANGROVE_PLANKS), add(Blocks.MANGROVE_WOOD), add(Blocks.SHROOMLIGHT), add(Blocks.STAINED_GLASS.orange()), add(Blocks.LANTERN), add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)),
		add(Blocks.TERRACOTTA), add(Blocks.GRANITE), add(Blocks.CINNABAR));
	private final Dress east = new Dress(add(Blocks.DEEPSLATE_BRICKS), add(Blocks.DEEPSLATE_TILES), add(Blocks.CUT_COPPER.waxed().oxidized()), add(Blocks.DEEPSLATE_BRICK_SLAB), add(Blocks.DEEPSLATE_BRICK_WALL),
		add(Blocks.WOOL.blue()), add(Blocks.WOOL.lightBlue()), plank, beam, add(Blocks.SEA_LANTERN), add(Blocks.STAINED_GLASS.lightBlue()), add(Blocks.SOUL_LANTERN),
		add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)), add(Blocks.DYED_TERRACOTTA.cyan()), tuff, add(Blocks.PRISMARINE_BRICKS));

	private final List<BlockPos> spawns;
	private boolean[] full;
	private int[][] ground;
	/** Côté en cours de dessin : 1 à l'est, -1 à l'ouest. */
	private int side = 1;
	private Dress dress = east;
	private int ladders;

	BattlefieldPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int s = -1; s <= 1; s += 2) {
			for (int u : new int[] { 71, 79 }) {
				for (int z : new int[] { -13, -7, 7, 13 }) {
					out.add(feet(s * u, 0, z));
				}
			}
		}
		spawns = List.copyOf(out);
	}

	/** Échelles accrochées à un mur situé au nord, au sud, à l'ouest, à l'est. */
	private byte[] ladders() {
		Direction[] away = { Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST };
		byte[] out = new byte[4];
		for (int i = 0; i < 4; i++) {
			out[i] = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, away[i]));
		}
		return out;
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
		return Math.max(Math.abs(x) - X, Math.abs(z) - Z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Échelles ajoutées à la fin pour qu'on ne reste coincé nulle part (tests). */
	int ladderCount() {
		drawMillis();
		return ladders;
	}

	// ------------------------------------------------------------------ dessin

	@Override
	protected void draw() {
		full = new boolean[128];
		for (int b = 0; b < 128; b++) {
			try {
				full[b] = state((byte) b).isSolidRender();
			} catch (IndexOutOfBoundsException e) {
				break;
			}
		}
		terrain();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			horizon();
			wave();
			pauldron();
		}
		cuirass();
		sword();
		stageFloor();
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			menhirs();
			siegeTower();
			gauntlet();
			ice();
			tree();
			outpost();
			trebuchet();
			camp();
			gashes();
			trenches();
			brook();
			village();
			spears();
		}
		chapel();
		growth();
		helm();
		clearPlaces();
		ladders = new ArenaRescue(this, X, Z, Z, DEPTH, UP, p -> false, ladder, post, tuff).run();
		ground = null;
	}

	private void turn(int s) {
		side = s;
		dress = s < 0 ? west : east;
	}

	private void put(int u, int h, int z, byte b) {
		set(side * u, h, z, b);
	}

	private byte see(int u, int h, int z) {
		return get(side * u, h, z);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, Paint paint) {
		box(side * u0, h0, z0, side * u1, h1, z1, paint);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, byte b) {
		box(side * u0, h0, z0, side * u1, h1, z1, b);
	}

	/** Trait dans la moitié en cours. */
	private void beam(double u0, double h0, double z0, double u1, double h1, double z1, double r, byte b) {
		line(side * u0, h0, z0, side * u1, h1, z1, r, b);
	}

	/** Escalier qui monte vers ce côté de la moitié est, retourné à l'ouest. */
	private byte step(byte[] of, int towards) {
		return of[side < 0 && towards >= WEST ? WEST + EAST - towards : towards];
	}

	private static double ease(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Mur usé : pierres mêlées, plus de mousse en bas, un peu de la couleur du camp. */
	private byte wall(int x, int h, int z) {
		double n = noise(x, h * 1.5, z, 4, 11) + (speck(x, h, z) - 0.5) * 0.35;
		return n < 0.26 ? dress.worn : n < 0.42 ? dress.wall : n < 0.6 ? brick : n < 0.7 ? cracked : n < 0.82 ? h < 4 ? mossy : brick : h < 3 ? cobbleMoss : cobble;
	}

	/** Le métal de l'armure du colosse : gris clair, veiné, moussu sur le dessus. */
	private byte plate(int x, int h, int z) {
		double n = noise(x, h, z, 5, 12) + (speck(x, h, z) - 0.5) * 0.25;
		if (n > 0.74 && air(x, h + 1, z)) {
			return x < 0 ? moss : paleMoss;
		}
		return n < 0.24 ? tuffSmooth : n < 0.5 ? pale : n < 0.64 ? tuffBrick : n < 0.72 ? dress.trim : andesite;
	}

	// ------------------------------------------------------------------ la plaine

	/** Ronds plats : { u, z, rayon }. */
	private static final double[][] CALM = { { 0, 0, 30 }, { 52, 0, 10 }, { 34, -36, 7 }, { 0, 44, 12 }, { 34, 51, 7 }, { 47, 47, 6 }, { 55, 53, 7 } };
	/** Cratères vitrifiés : { u, z, rayon, creux }. */
	private static final double[][] CRATERS = { { 36, 10, 6.5, 3 }, { 41, -7, 4.6, 2 }, { 58, 12, 3.6, 2 }, { 27, -21, 4, 2 } };
	/** Le ruisseau de cendre. */
	private static final double[][] BROOK = { { 92, 26 }, { 72, 40 }, { 61, 34 }, { 48, 38 }, { 36, 35 }, { 26, 41 }, { 18, 50 }, { 17, 58 }, { 22, 76 } };
	private static final double BED = 2.4;

	/** Distance à une ligne brisée ; [1] : distance parcourue le long, jusqu'au point le plus proche. */
	private static double[] along(double[][] path, double u, double z) {
		double best = 1e9;
		double at = 0;
		double run = 0;
		for (int i = 0; i + 1 < path.length; i++) {
			int last = path[i].length - 1;
			double du = path[i + 1][0] - path[i][0];
			double dz = path[i + 1][last] - path[i][last];
			double length = Math.hypot(du, dz);
			double t = Math.clamp(((u - path[i][0]) * du + (z - path[i][last]) * dz) / (length * length), 0, 1);
			double d = Math.hypot(u - path[i][0] - du * t, z - path[i][last] - dz * t);
			if (d < best) {
				best = d;
				at = run + t * length;
			}
			run += length;
		}
		return new double[] { best, at, run };
	}

	/** Hauteur des pieds sur la terre. */
	private double groundAt(double u, double z) {
		double calm = Math.clamp((u - 64) / -3, 0, 1); // le camp est plat
		if (z < -36 || z > 38) {
			calm = 1;
		}
		for (double[] c : CALM) {
			calm = Math.min(calm, Math.clamp((Math.hypot(u - c[0], z - c[1]) - c[2]) / 5, 0, 1));
		}
		calm = Math.min(calm, Math.clamp((Math.abs(z) - 4) / 5, 0, 1));
		double h = 2.6 * ease((noise(u, z, 12, 21) - 0.3) * 1.6) * calm;
		h += 2.2 * calm * ease(1 - Math.abs(z - 16.5 - 1.5 * Math.sin(u / 5)) / 3.5) * ease((u - 26) / 4) * ease((60 - u) / 4); // un talus entre la plaine et la tranchée
		double e = outside(u, z);
		double brook = along(BROOK, u, z)[0];
		double far = (6 + 11 * noise(u, z, 24, 23)) * ease((e + 3) / 14) + 3 * noise(u, z, 8, 24) * ease((e + 3) / 5);
		far *= 1 - 0.55 * ease((e - 22) / 12);
		if (u < 26 && z < -Z) {
			far = Math.max(far * 0.7, 9.4 * ease((e + 2) / 11)); // la colline du casque
		}
		if (u < 20 && z > Z) {
			far += 6 * ease((e - 4) / 12) * ease((20 - u) / 14); // celle de l'épée
		}
		h = Math.max(h, far);
		if (brook < 6) {
			double bank = Math.max(0, e) * 0.45;
			h = Math.min(h, bank + (brook < BED ? -3 : brook < BED + 1 ? -2 : brook < BED + 2 ? -1 : brook < BED + 3.4 ? h * 0.4 : h));
		}
		for (double[] c : CRATERS) {
			double r = Math.hypot(u - c[0], z - c[1]) / c[2];
			if (r < 1) {
				h = Math.min(h, -c[3] * (1 - r * r) - 0.2);
			} else if (r < 1.4 && brook > 5) {
				h = Math.max(h, 1.1 * (1.4 - r) / 0.4 * noise(u, z, 3, 25) * 1.8);
			}
		}
		return h;
	}

	private int land(int u, int z) {
		return u > HX || Math.abs(z) > HZ ? 0 : ground[Math.abs(u)][z + HZ];
	}

	/** Rebord arrondi du monde : négatif dedans. */
	private static double edge(double u, double z) {
		double qx = u - 78;
		double qz = Math.abs(z) - 66;
		return Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) - 37 - 7 * (noise(u, z, 14, 26) - 0.5);
	}

	private void terrain() {
		ground = new int[HX + 1][HZ * 2 + 1];
		for (int u = 0; u <= HX; u++) {
			for (int z = -HZ; z <= HZ; z++) {
				ground[u][z + HZ] = (int) Math.round(groundAt(u, z));
			}
		}
		for (int x = -HX; x <= HX; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = -HZ; z <= HZ; z++) {
				double e = edge(u, z);
				if (e > 0) {
					continue;
				}
				int g = land(u, z);
				if (outside(x, z) <= 12) {
					base(x, z, bedrock);
				}
				int low = -DEPTH + (e > -14 ? (int) (Math.pow(1 + e / 14, 2) * 14) : 0); // le bord s'amincit
				for (int h = Math.min(low, g - 3); h < g; h++) {
					double n = noise(x, h * 2.4, z, 7, 27);
					set(x, h, z, h < g - 4 ? n < 0.4 ? deep : n < 0.7 ? tuff : stone : n < 0.35 ? dress.earth : n < 0.6 ? rooted : n < 0.8 ? mud : coarse);
				}
				set(x, g - 1, z, soil(x, z, g));
			}
		}
	}

	/** La terre : boue sèche et terre cuite à l'ouest, cendre et ardoise à l'est, verdure qui revient par grandes taches. */
	private byte soil(int x, int z, int g) {
		int u = Math.abs(x);
		double e = outside(x, z);
		for (double[] c : CRATERS) { // du verre noir, encore chaud au fond
			double r = Math.hypot(u - c[0], z - c[1]) / c[2] + (speck(x, 31, z) - 0.5) * 0.24;
			if (r < 1.12) {
				return r < 0.34 ? dress.glow : r < 0.6 ? obsidian : r < 0.84 ? speck(x, 37, z) < 0.25 ? tuffSmooth : basalt : r < 1 ? speck(x, 37, z) < 0.5 ? black : dress.earth2 : ashDark;
			}
		}
		double[] b = along(BROOK, u, z);
		if (b[0] < BED + 0.8) { // la cendre coule encore en longs rubans
			double flow = noise(b[1] * 0.35 + 60, b[0] * (z % 2 == 0 ? 1.6 : 1.7) + 9, 1.2, 32);
			return speck(x, 33, z) < 0.035 ? dress.glow : flow < 0.36 ? ashSoft : flow < 0.72 ? ash : ashDark;
		}
		double frost = Math.hypot((u - 58) / 1.1, z + 30) + 4 * (noise(x, z, 4, 34) - 0.5);
		if (frost < 9.5) {
			return frost < 6 ? speck(x, 35, z) < 0.2 ? ice : snow : speck(x, 35, z) < 0.55 ? snow : tuff;
		}
		boolean road = Math.abs(z + 1.2 * Math.sin(u / 4.0)) < 2.6 && u > 25 && u < 84;
		double n = noise(x, z, 10, 28) + (noise(x, z, 3, 29) - 0.5) * 0.35 + (speck(x, 28, z) - 0.5) * 0.12;
		if (road && n < 0.62) {
			double r = speck(x, 36, z);
			return r < 0.3 ? cobble : r < 0.45 ? brick : r < 0.55 ? cobbleMoss : r < 0.8 ? mud : coarse;
		}
		boolean camp = u > 60 && Math.abs(z) < 36 && e < 0;
		if (n > (camp ? 0.66 : 0.52)) {
			return n > 0.9 && x > 0 ? paleMoss : moss;
		}
		if (n > 0.47) {
			return podzol;
		}
		double tint = noise(x, z, 6, 30) + (speck(x, 30, z) - 0.5) * 0.2;
		return x < 0 ? tint < 0.3 ? dress.earth : tint < 0.55 ? mud : tint < 0.68 ? dress.earth2 : tint < 0.86 ? coarse : rooted
			: tint < 0.24 ? dress.earth : tint < 0.5 ? tuff : tint < 0.62 ? andesite : tint < 0.86 ? coarse : ashDark;
	}

	// ------------------------------------------------------------------ l'horizon

	/** Collines, forts en ruine et armée d'étendards, derrière la limite. */
	private void horizon() {
		fort(101, -44, 6, 24);
		fort(103, 34, 5, 17);
		fort(66, -86, 6, 21);
		fort(58, 84, 5, 23);
		for (int u = 30; u <= 104; u++) { // un rempart crevé court sur les hauteurs
			int z = -82 - (int) Math.round(3 * Math.sin(u / 7.0));
			ruin(u, z, 2 + (int) (9 * noise(u, z, 7, 41)));
			ruin(u, z - 1, 1 + (int) (9 * noise(u, z, 7, 41)));
		}
		for (int z = -34; z <= 24; z++) {
			int u = 104 + (int) Math.round(2 * Math.sin(z / 6.0));
			ruin(u, z, (int) (10 * noise(u, z, 6, 42)) - 1);
			ruin(u + 1, z, (int) (10 * noise(u, z, 6, 42)));
		}
		for (int i = 0; i < 2600; i++) { // l'armée qui n'est jamais repartie
			int u = (int) (speck(i, 43, 1) * 112);
			int z = (int) (speck(i, 43, 2) * 206) - 103;
			double e = outside(u, z);
			if (e < 6 || edge(u, z) > -5 || u < 26 && z < 0 || u < 9 || Math.floorMod(u + 2 * z, 3) != 0 || speck(i, 43, 3) > 0.34) {
				continue;
			}
			int g = land(u, z);
			if (see(u, g, z) != AIR) {
				continue;
			}
			int high = 4 + (int) (speck(i, 43, 4) * 5);
			for (int h = g; h < g + high; h++) {
				put(u, h, z, fence);
			}
			if (speck(i, 43, 5) < 0.5) {
				int d = speck(i, 43, 6) < 0.5 ? 1 : -1;
				put(u, g + high, z, bar);
				for (int k = 0; k < 3; k++) {
					for (int w = 1; w <= 2; w++) {
						if (w == 1 || speck(i, k, 7) < 0.6) {
							put(u, g + high - 1 - k, z + d * w, k == 1 ? dress.cloth2 : dress.cloth);
						}
					}
				}
			}
		}
	}

	private void ruin(int u, int z, int high) {
		int g = land(u, z);
		for (int h = g - 1; h < g + high; h++) {
			put(u, h, z, wall(side * u, h, z));
		}
	}

	private void fort(int cu, int cz, int r, int high) {
		int g = land(cu, cz);
		for (int u = cu - r - 1; u <= cu + r + 1; u++) {
			for (int z = cz - r - 1; z <= cz + r + 1; z++) {
				double d = Math.hypot(u - cu, z - cz);
				int top = g + high - (int) (high * 0.75 * ease(noise(u, z, 5, 44) * 1.5 - 0.35));
				for (int h = g - 4; h <= top; h++) {
					boolean band = (h - g) % 7 == 6;
					if (d > r + (band ? 0.7 : 0.1) || d < r - 1.6) {
						continue;
					}
					boolean slot = (h - g) % 7 > 1 && (h - g) % 7 < 5 && h > g && (u == cu || z == cz);
					put(u, h, z, slot ? AIR : band ? dress.trim : wall(side * u, h, z));
				}
			}
		}
		put(cu, g + 2, cz, dress.glow);
		fill(cu, g, cz, cu, g + high + 5, cz, beam);
		flag(cu, g + high + 5, cz, 5, 1);
	}

	/** Une toile accrochée à un mât, qui flotte vers {@code dz}, en lambeaux au bout. */
	private void flag(int u, int top, int z, int long_, int dz) {
		for (int w = 1; w <= long_; w++) {
			int drop = w * w / 9;
			for (int k = 0; k < 4 - w / 3; k++) {
				if (w < long_ || speck(u, k, z) < 0.6) {
					put(u, top - k - drop, z + dz * w, k == 1 ? dress.cloth2 : dress.cloth);
				}
			}
		}
	}

	/** L'épée du colosse, plantée dans la colline du sud. */
	private void sword() {
		int z = 84;
		for (int x = -13; x <= 13; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			int g = land(0, z);
			for (int h = g - 6; h <= 60; h++) {
				for (int dz = -2; dz <= 2; dz++) {
					int d = Math.abs(dz);
					byte b = AIR;
					if (h < 43) { // la lame
						double half = 4.6 - (h < 20 ? 0.6 : 0);
						boolean chip = u >= 3 && noise(x, h, 5, 45) > 0.8;
						if (u <= half && d <= (u < 2 ? 1 : 0) && !chip) {
							b = u == 0 && d == 1 ? h % 6 == 2 ? dress.glow : slate : u >= 4 ? calcite : u == 3 ? iron : u == 0 ? slate : pale;
						}
					} else if (h < 46) { // la garde, relevée au bout
						int up = u > 9 ? 1 : 0;
						if (u <= 12 && d <= 1 && h - up >= 43 && h - up < 45 + (u < 3 ? 1 : 0)) {
							b = u == 12 || u == 0 ? gold : dress.trim;
						}
					} else if (h < 56) {
						if (u <= 1 && d <= 1 && u + d < 2) {
							b = h % 3 == 0 ? gold : dress.cloth;
						}
					} else if (Math.hypot(Math.hypot(u, dz), h - 57.5) < 2.6) {
						b = Math.hypot(u, h - 57.5) < 1.2 ? ochre : gold;
					}
					if (b != AIR) {
						set(x, h, z + dz, b);
					}
				}
			}
			if (u == 11 || u == 8) { // des étoffes nouées à la garde
				for (int h = 43; h > 43 - 9 - 3 * (int) (speck(x, 1, 46) * 3); h--) {
					set(x, h, z - 1, h % 5 == 0 ? dress.cloth2 : dress.cloth);
				}
			}
		}
	}

	// ------------------------------------------------------------------ la vague de pierre et l'armure

	/** Crête de la vague : 12, puis en pente douce vers le camp. */
	private static double crest(double u) {
		return u < 24 ? 0 : u < 55 ? 12 + 0.8 * Math.sin(u / 3.3) * ease((u - 26) / 6) * ease((55 - u) / 4) : 12 * (68.5 - u) / 13.5;
	}

	private byte rock(int x, int h, int z, double flow) {
		int band = Math.floorMod((int) Math.round(flow + 1.6 * noise(x, h, z, 6, 51)), 7);
		return band == 0 ? calcite : band == 1 ? diorite : band == 3 ? dress.vein : band == 4 ? dress.earth2 : band == 5 ? andesite : stone;
	}

	private void wave() {
		for (int u = 22; u <= 68; u++) {
			double top = Math.max(crest(u), u < 24 ? 11 : 0);
			double shift = 1.4 * Math.sin(u / 6.0);
			for (int z = -70; z <= -41; z++) {
				double back = ease((-57 + shift - z) / 9.0);
				double roof = z < -57 + shift ? top * (1 - 0.45 * back) : top;
				double q = z + 48 - shift; // 0 : le dos devient la volute
				if (q > 0) {
					roof -= 0.34 * q * q;
				}
				boolean hollow = u >= 30 && u <= 54;
				double end = 5.4 * Math.min(1, top / 11);
				if (q > end) {
					continue;
				}
				double arch = -1;
				if (hollow && z >= -53 + shift) {
					double t = (z + 53 - shift) / 7.5;
					arch = Math.min(9.4, 3.2 + 6.4 * Math.sqrt(Math.clamp(t, 0, 1))) - Math.max(0, q - 3.2) * 1.5;
				}
				int g = land(u, z);
				for (int h = Math.min(g, 0) - 1; h < Math.round(roof); h++) {
					if (h >= 0 && h < arch) {
						put(u, h, z, AIR);
						continue;
					}
					put(u, h, z, h >= roof - 1.6 && z < -50 && noise(side * u, z, 5, 52) > 0.52 ? h >= roof - 1 ? moss : rooted : q > 2 && h > roof - 2.2 ? calcite : rock(side * u, h, z, h * 0.8 - z * 0.7));
				}
			}
			if (u >= 28 && u <= 54 && u % 3 == 0) { // l'écume, en gouttes de pierre
				int h = (int) Math.round(top);
				put(u, h, -46, speck(u, 1, 53) < 0.5 ? calcite : diorite);
				put(u, h - 1, -44, calcite);
				if (speck(u, 2, 53) < 0.5) {
					put(u, h + 1, -46, calcite);
				}
			}
		}
		for (int u = 33; u <= 53; u += 5) { // des lampes de soldats sous la voûte
			for (int h = 9; h > 3; h--) {
				if (see(u, h, -48) == AIR && see(u, h + 1, -48) != AIR) {
					put(u, h, -48, dress.hung);
					break;
				}
			}
		}
		fill(33, 0, -51, 34, 0, -51, dress.plank);
		fill(45, 0, -50, 46, 1, -50, dress.plank);
		put(38, 0, -51, hay);
		put(51, 0, -50, gabion);
	}

	/** L'épaule de l'armure : on monte de la vague au plastron par-dessus. */
	private void pauldron() {
		for (int u = 10; u <= 31; u++) {
			for (int z = -61; z <= -42; z++) {
				for (int h = -1; h <= 13; h++) {
					double d = Math.hypot(Math.hypot((u - 20.5) / 10, (z + 51.5) / 9), (h - 1) / 11.4);
					if (d <= 1) {
						int band = (int) ((1 - d) * 40 + h) % 5;
						put(u, h, z, h % 4 == 3 && d > 0.86 ? dress.trim : band == 0 && d > 0.9 ? tuffCarved : plate(side * u, h, z));
					}
				}
			}
		}
		for (int k = 0; k < 5; k++) { // des clous dorés
			put(20 + k * 2 - 4, 7 + (k == 2 ? 1 : 0), -43, gold);
		}
	}

	private static double chestWide(double t) {
		return t < 0.3 ? 8 + 7.5 * ease(t / 0.3) : 15.5 - 3.5 * ease((t - 0.55) / 0.45);
	}

	/** Le plastron couché : creux, ouvert vers la place ; entre les côtes, on passe d'un camp à l'autre. */
	private void cuirass() {
		for (int x = -17; x <= 17; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = -61; z <= -32; z++) {
				double t = (z + 61) / 29.0;
				double w = chestWide(t);
				double high = 9.5 + 5.5 * ease(t / 0.35) - 3.5 * ease((t - 0.6) / 0.4);
				int rib = Math.floorMod(z + 61, 6);
				boolean gap = rib >= 3 && z > -57 && z < -33;
				for (int h = -1; h <= 16; h++) {
					double out = Math.hypot(u / w, h / high);
					double in = Math.hypot(u / (w - 2.2), h / (high - 2.2));
					if (h == -1) {
						if (out <= 1) {
							set(x, h, z, in > 0.96 ? tuffCarved : noise(x, z, 4, 55) > 0.6 ? moss : u < 2 ? slate : (u + z & 1) == 0 ? tuffSmooth : tuffBrick);
						}
						continue;
					}
					if (in <= 1) {
						set(x, h, z, AIR);
					} else if (out <= 1) {
						boolean open = gap && h < 8 && u > 5;
						if (open) {
							set(x, h, z, AIR);
							continue;
						}
						boolean edge = rib == 0 || rib == 2;
						boolean keel = u <= 1 && h > high - 2.6;
						set(x, h, z, keel ? u == 0 ? iron : tuffCarved : edge && h < 9 ? dress.trim : gap && h < 9 ? tuffCarved : plate(x, h, z));
					}
				}
			}
		}
		// la blessure du plastron, encore chaude : un puits de lumière où l'on peut sauter
		for (int x = -4; x <= 4; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -51; z <= -41; z++) {
				double d = Math.hypot(x, (z + 46) * 0.8) + 1.4 * (noise(Math.abs(x), z, 2, 56) - 0.5);
				for (int h = 9; h <= 17; h++) {
					if (d < 2.4) {
						set(x, h, z, AIR);
					} else if (d < 3.6 && !air(x, h, z)) {
						set(x, h, z, speck(x, h, z) < 0.4 ? dress.glow : obsidian);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int z : new int[] { -55, -37 }) {
				for (int h = 13; h > 5; h--) {
					if (see(4, h, z) == AIR && see(4, h + 1, z) != AIR) {
						put(4, h, z, chain);
						put(4, h - 1, z, chain);
						put(4, h - 2, z, dress.hung);
						break;
					}
				}
			}
			// les tassettes, tombées devant la taille
			for (int k = 0; k < 2; k++) {
				int u0 = 5 + k * 6;
				fill(u0, 0, -30, u0 + 3, 1, -29, (x, h, z) -> h == 1 && z == -30 ? dress.trim : plate(x, h, z));
			}
			put(9, 0, -52, gabion);
			put(8, 0, -40, gabion);
			put(3, 0, -58, dress.lamp);
		}
	}

	/** La main du colosse, paume au ciel, au bord de la place. */
	private void gauntlet() {
		fill(17, -1, -33, 24, 1, -28, (x, h, z) -> h == 1 && (Math.abs(x) == 17 || Math.abs(x) == 24) ? dress.trim : plate(x, h, z));
		int[] tall = { 4, 6, 6, 5 };
		for (int f = 0; f < 4; f++) { // quatre doigts repliés vers le ciel
			int u = 17 + f * 2;
			for (int h = 1; h <= tall[f]; h++) {
				int z = -27 + (h > 3 ? -1 : 0) + (h > 5 ? -1 : 0);
				put(u, h, z, h % 2 == 0 ? dress.trim : plate(side * u, h, z));
				put(u, h, z - 1, pale);
				put(u + 1, h, z, h == tall[f] ? AIR : tuffSmooth);
			}
		}
		beam(25, 1, -31, 27, 4, -29, 0.8, pale);
		put(27, 5, -29, dress.trim);
		for (int k = 0; k < 5; k++) { // le poignet déchiré
			int z = -34 - k;
			for (int u = 17; u <= 23; u++) {
				for (int h = 0; h <= 5; h++) {
					double d = Math.hypot(u - 20, h - 1.4);
					if (d <= 3.4 && (d > 2.1 || h == 0) && (k < 3 || speck(u, h, z) < 0.6)) {
						put(u, h, z, k == 0 ? dress.trim : plate(side * u, h, z));
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ la place du serment et la plaine

	private void stageFloor() {
		for (int x = -26; x <= 26; x++) {
			turn(x < 0 ? -1 : 1);
			for (int z = -26; z <= 26; z++) {
				double r = Math.hypot(x, z);
				if (r > STAGE + 1.4) {
					continue;
				}
				double a = Math.toDegrees(Math.atan2(z, x)) + 90;
				double ray = Math.abs(a - Math.round(a / 24) * 24) * Math.PI / 180 * r; // quinze rayons : quatorze gestes, et celui qui manque
				boolean missing = Math.round(a / 24) == 0;
				double n = noise(x, z, 5, 61) + (speck(x, 61, z) - 0.5) * 0.3;
				byte b;
				if (r > 23) {
					b = n > 0.7 ? mossy : Math.floorMod((int) Math.round(a), 12) < 6 ? dress.trim : slate;
				} else if (r > 21.6) {
					b = n > 0.75 ? cracked : calcite;
				} else if (r < 2.6) {
					b = r < 1.2 ? obsidian : missing ? slate : gold;
				} else if (r < 5.4) {
					b = r > 4.4 ? dress.trim : slate;
				} else if (r > 12.4 && r < 14) {
					b = n > 0.72 ? mossy : calcite;
				} else if (ray < 0.7 && r < 21.6) {
					b = missing ? obsidian : r > 14 && r < 15.6 ? gold : n > 0.7 ? tuffBrick : diorite;
				} else if (n > 0.78) {
					b = moss;
				} else if (n > 0.68) {
					b = mossy;
				} else {
					int ring = (int) (r / 2.4);
					b = r > 14 ? (ring & 1) == 0 ? n < 0.3 ? dress.worn : dress.wall : n < 0.35 ? pale : tuffBrick : (ring & 1) == 0 ? tuffSmooth : n < 0.3 ? andesite : pale;
				}
				set(x, -1, z, b);
			}
		}
		for (int s = -1; s <= 1; s += 2) { // de longues brûlures, encore tièdes
			turn(s);
			for (double[] c : new double[][] { { 7, 16, 19, 11 }, { 6, -13, 20, -7 }, { 15, 1, 22, 3 } }) {
				for (int i = 0; i <= 30; i++) {
					double t = i / 30.0;
					int u = (int) Math.round(c[0] + (c[2] - c[0]) * t + Math.sin(i * 0.9));
					int z = (int) Math.round(c[1] + (c[3] - c[1]) * t);
					put(u, -1, z, speck(u, 62, z) < 0.12 ? dress.glow : speck(u, 63, z) < 0.5 ? obsidian : black);
				}
			}
		}
		for (BlockPos p : HOLDS) { // les quatre ronds où l'on tient bon
			turn(p.getX() < 0 ? -1 : 1);
			disc(p.getX(), p.getZ(), 2.7, -1, -1, (x, h, z) -> {
				double r = Math.hypot(x - p.getX(), z - p.getZ());
				return r > 1.8 ? dress.trim : r > 0.9 ? dress.cloth : gold;
			});
		}
	}

	/** Les pierres levées du serment, autour de la place : debout, penchées ou brisées. */
	private void menhirs() {
		int[][] stones = { { -66, 9 }, { -44, 4 }, { -24, 11 }, { 22, 11 }, { 43, 6 }, { 64, 9 } };
		for (int[] s : stones) {
			double a = Math.toRadians(s[0]);
			double cu = Math.cos(a) * 28.2;
			double cz = Math.sin(a) * 28.2;
			for (int u = (int) cu - 4; u <= cu + 4; u++) {
				for (int z = (int) cz - 4; z <= cz + 4; z++) {
					double front = (u - cu) * Math.cos(a) + (z - cz) * Math.sin(a);
					double wide = -(u - cu) * Math.sin(a) + (z - cz) * Math.cos(a);
					for (int h = -1; h < s[1]; h++) {
						double lean = h * 0.09;
						if (Math.abs(front - lean) > 1.05 || Math.abs(wide) > 2.1 - h * 0.07 || h > s[1] - 3 && speck(u, h, z) < 0.35) {
							continue;
						}
						boolean rune = Math.abs(wide) < 0.6 && h > 1 && h < s[1] - 2 && h % 2 == 0;
						double n = noise(u, h, z, 3, 64);
						put(u, h, z, rune ? dress.glow : h == 1 ? dress.trim : n > 0.66 ? h < 3 ? cobbleMoss : tuff : n < 0.35 ? tuffSmooth : andesite);
					}
				}
			}
			for (int k = 0; k < 5; k++) { // éclats au pied
				int u = (int) Math.round(cu + (speck(k, s[0], 65) - 0.2) * 6);
				int z = (int) Math.round(cz + (speck(k, s[0], 66) - 0.5) * 7);
				if (Math.hypot(u, z) > 26 && see(u, land(u, z), z) == AIR) {
					put(u, land(u, z), z, k % 2 == 0 ? tuffSlab : cobbleMoss);
				}
			}
		}
	}

	/** Un des deux fronts : une redoute ronde de sacs et de gabions, ouverte aux quatre vents. */
	private void outpost() {
		for (int u = 40; u <= 64; u++) {
			for (int z = -12; z <= 12; z++) {
				double r = Math.hypot(u - 52, z);
				double a = Math.toDegrees(Math.atan2(z, u - 52));
				double gate = Math.abs(a - Math.round(a / 90) * 90) * Math.PI / 180 * r;
				if (r <= 8) {
					put(u, -1, z, r > 7 ? dress.trim : r < 1.5 ? gold : r < 2.6 ? dress.cloth : r > 4.6 && r < 5.6 ? pale : (int) (r * 0.8) % 2 == 0 ? dress.worn : noise(u, z, 3, 67) > 0.6 ? moss : cobble);
				}
				if (r > 8.1 && r <= 9.4 && gate > 2.8) {
					int g = land(u, z);
					int k = (int) Math.floor(a / 11);
					fill(u, Math.min(g, 0) - 1, z, u, 0, z, sack);
					put(u, 1, z, Math.floorMod(k, 3) == 0 ? AIR : sack);
					put(u, Math.floorMod(k, 3) == 0 ? 1 : 2, z, Math.floorMod(k, 3) == 1 ? AIR : sackSlab);
				}
			}
		}
		for (int[] c : new int[][] { { 45, 7 }, { 59, 7 }, { 45, -7 }, { 59, -7 } }) {
			fill(c[0], 0, c[1], c[0], 1, c[1], gabion);
			fill(c[0], 2, c[1], c[0], 6, c[1], fence);
			put(c[0], 7, c[1], dress.lamp);
			for (int k = 0; k < 3; k++) {
				put(c[0], 6 - k, c[1] + (c[1] > 0 ? 1 : -1), k == 1 ? dress.cloth2 : dress.cloth);
			}
		}
	}

	/** Un trébuchet brisé : ses deux chevalets, le bras rompu dans l'herbe, le contrepoids éventré. */
	private void trebuchet() {
		for (int z : new int[] { -15, -11 }) {
			beam(39, 0, z, 42, 7, z, 0, bare);
			beam(46, 0, z, 42, 7, z, 0, bare);
			beam(38, 0, z, 47, 0, z, 0, dress.beam);
			put(41, 3, z, dress.trim);
			put(43, 3, z, dress.trim);
		}
		fill(42, 7, -16, 42, 7, -10, bare);
		beam(42, 6, -13, 45, 1, -13, 0.6, dress.beam);
		fill(45, 0, -14, 47, 2, -12, (x, h, z) -> h == 2 && speck(x, h, z) < 0.5 ? AIR : Math.abs(x) == 46 ? cobble : plank);
		beam(41, 7, -13, 35, 10, -13, 0, dress.beam); // le moignon du bras, puis l'autre moitié par terre
		beam(33, 0, -10, 28, 1, -14, 0.5, dress.beam);
		put(34, 9, -13, chain);
		put(34, 8, -13, chain);
		for (int k = 0; k < 4; k++) { // ses boulets
			put(37 + k % 2, 0, -9 + k / 2, cobble);
		}
		put(37, 1, -9, cobbleMoss);
	}

	/** Une tour de siège renversée contre la vague : on monte par l'intérieur, comme par une rampe. */
	private void siegeTower() {
		int u0 = 42;
		int u1 = 48;
		for (int z = -25; z >= -47; z--) {
			double lift = Math.min(12, (-25 - z) * 0.62);
			int f = (int) Math.round(lift);
			for (int u = u0; u <= u1; u++) {
				boolean rim = u == u0 || u == u1;
				boolean rib = Math.floorMod(z, 5) == 0;
				put(u, f - 1, z, rim || rib ? bare : speck(u, 71, z) < 0.1 && z > -44 ? plankSlab : dress.plank);
				if (z < -44 && f >= 12) {
					continue;
				}
				for (int h = f; h <= f + 4; h++) {
					byte b = AIR;
					if (h == f + 4) {
						b = rib ? dress.beam : rim ? bare : speck(u / 2, 72, z / 2) < 0.7 - (z + 45) * 0.02 ? Math.floorMod(z, 5) == 2 ? dress.cloth2 : dress.cloth : AIR;
					} else if (rim) {
						b = rib ? dress.beam : h == f ? dress.plank : h == f + 3 || speck(u, h, z) < 0.35 ? dress.cloth : AIR;
					}
					put(u, h, z, b);
				}
				if (rib && f > 3) { // des étais sous la rampe
					for (int h = land(u, z); h < f - 1; h++) {
						if (rim) {
							put(u, h, z, beam);
						}
					}
				}
			}
		}
		for (int z : new int[] { -27, -33 }) { // deux roues qui ne tourneront plus
			for (int h = -1; h <= 5; h++) {
				for (int dz = -3; dz <= 3; dz++) {
					double r = Math.hypot(h - 2, dz);
					if (r < 3.3 && (r > 2.2 || dz == 0 || h == 2)) {
						put(u0 - 1, h, z + dz, r < 0.8 ? dress.trim : charred);
						if (z == -27) {
							put(u1 + 1, h, z + dz, r < 0.8 ? dress.trim : charred);
						}
					}
				}
			}
		}
		for (int k = 0; k < 4; k++) { // les peaux du toit, arrachées
			put(u1 + 1, 9 + k / 2, -41 + k, dress.cloth);
			put(u1 + 1, 8 + k / 2, -41 + k, k % 2 == 0 ? dress.cloth2 : dress.cloth);
		}
	}

	/** Les pics de glace d'un sort d'hiver : ils n'ont jamais fondu. */
	private void ice() {
		double[][] spikes = { { 57, -30, 13, 2.6, 0.28, -0.1 }, { 54, -34, 8, 1.8, -0.3, -0.35 }, { 60, -26, 9, 2, 0.35, 0.3 }, { 55, -26, 6, 1.5, -0.35, 0.3 }, { 60, -35, 7, 1.7, 0.2, -0.4 }, { 52, -30, 5, 1.2, -0.5, 0.1 } };
		for (double[] s : spikes) {
			for (int h = -2; h <= s[2]; h++) {
				double r = s[3] * (1 - h / (s[2] + 1));
				double cu = s[0] + h * s[4];
				double cz = s[1] + h * s[5];
				for (int u = (int) (cu - 4); u <= cu + 4; u++) {
					for (int z = (int) (cz - 4); z <= cz + 4; z++) {
						double d = Math.abs(u - cu) + Math.abs(z - cz) * 0.8;
						if (d <= Math.max(0.6, r * 1.25)) {
							put(u, h, z, d < r * 0.45 ? iceBlue : h > s[2] - 3 || speck(u, h, z) < 0.16 ? snow : ice);
						}
					}
				}
			}
		}
	}

	/** L'arbre foudroyé : fendu en deux, et sa braise ne s'éteint pas. */
	private void tree() {
		int cu = 31;
		int cz = -19;
		for (int k = -1; k <= 1; k += 2) {
			double[][] limb = k < 0 ? new double[][] { { cu - 0.6, -2, cz }, { cu - 1.6, 5, cz - 0.4 }, { cu - 3.4, 10, cz + 0.6 }, { cu - 3.8, 15, cz - 1 } }
				: new double[][] { { cu + 0.9, -2, cz }, { cu + 1.6, 4, cz + 0.4 }, { cu + 3.6, 8, cz - 0.8 }, { cu + 6.4, 11, cz } };
			for (int i = 0; i < 3; i++) {
				beam(limb[i][0], limb[i][1], limb[i][2], limb[i + 1][0], limb[i + 1][1], limb[i + 1][2], 1.5 - i * 0.4, charred);
			}
			double[] tip = limb[3];
			beam(tip[0], tip[1], tip[2], tip[0] - 1, tip[1] + 4, tip[2] + 2, 0, charred);
			beam(tip[0], tip[1], tip[2], tip[0] + k * 3, tip[1] + 2, tip[2] - 2, 0, charred);
			beam(limb[2][0], limb[2][1], limb[2][2], limb[2][0] + k * 2, limb[2][1] + 4, limb[2][2] + 4, 0, charred);
			beam(limb[1][0], limb[1][1] + 1, limb[1][2], limb[1][0] + k, limb[1][1] + 3, limb[1][2] - 4, 0, charred);
		}
		for (int h = 0; h <= 7; h++) { // la fente
			for (int z = cz - 2; z <= cz + 2; z++) {
				for (int u = cu - 1; u <= cu + 1; u++) {
					if (h < 7 && see(u, h, z) != AIR && speck(u, h, z) < (u == cu ? 1 : 0.4)) {
						put(u, h, z, speck(u, h + 50, z) < 0.3 ? dress.flame : dress.glow);
					}
				}
			}
		}
		for (int i = 0; i < 9; i++) { // des braises dans l'écorce, des racines
			int u = cu - 5 + (int) (speck(i, 73, 1) * 12);
			int h = 2 + (int) (speck(i, 73, 2) * 13);
			for (int z = cz - 3; z <= cz + 3; z++) {
				if (see(u, h, z) == charred) {
					put(u, h, z, i % 3 == 0 ? dress.flame : dress.glow);
					break;
				}
			}
			double a = i * Math.PI * 2 / 9;
			beam(cu, 0, cz, cu + Math.cos(a) * 3.6, -1, cz + Math.sin(a) * 3.6, 0, charred);
		}
	}

	/** Forêts de lances et d'étendards en lambeaux : des piquets seuls, on passe entre eux. */
	private void spears() {
		double[][] groves = { { 33, 3, 4 }, { 44, -19, 4 }, { 61, -12, 4 }, { 45, 14, 5 }, { 30, 20, 4 }, { 26, -40, 3 }, { 22, 46, 4 }, { 60, 44, 4 }, { 40, 57, 4 }, { 12, 27.5, 3 } };
		for (double[] g : groves) {
			for (int u = (int) (g[0] - g[2]); u <= g[0] + g[2]; u++) {
				for (int z = (int) (g[1] - g[2]); z <= g[1] + g[2]; z++) {
					if (Math.floorMod(u, 2) != 0 || Math.floorMod(z, 2) != 0 || speck(u, 74, z) > 0.4 || Math.hypot(u, z) < 25.5) {
						continue;
					}
					int h = land(u, z);
					if (h < 0 || see(u, h, z) != AIR || !full[see(u, h - 1, z)] || see(u, h + 5, z) != AIR || see(u, h + 1, z) != AIR) {
						continue;
					}
					double r = speck(u, 75, z);
					int high = r < 0.25 ? 5 : r < 0.6 ? 3 : 2;
					fill(u, h, z, u, h + high - 1, z, fence);
					put(u, h + high, z, bar);
					if (high == 5) {
						int d = speck(u, 76, z) < 0.5 ? 1 : -1;
						for (int k = 0; k < 3; k++) {
							if (see(u, h + 4 - k, z + d) == AIR) {
								put(u, h + 4 - k, z + d, k == 1 ? dress.cloth2 : dress.cloth);
							}
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ les camps

	private void brazier(int u, int h, int z) {
		put(u, h, z, dress.wall);
		put(u, h + 1, z, dress.glow);
		put(u, h + 2, z, dress.flame);
	}

	private void camp() {
		// le rempart de terre, de sacs et de pieux
		for (int z = -33; z <= 34; z++) {
			for (int u = 60; u <= 65; u++) {
				boolean gate = Math.abs(z) <= 3;
				for (int h = -1; h <= 4; h++) {
					if (gate && h >= 0 && h < 4) {
						put(u, h, z, AIR);
						continue;
					}
					if (u == 65 && !gate || u == 60 && h > 1) {
						continue;
					}
					boolean face = u == 61 || u == 64 || u == 60;
					put(u, h, z, u == 60 ? h == 1 && z % 2 == 0 ? AIR : sack : gate ? h == 4 && face ? dress.beam : dress.plank : face ? Math.floorMod(z, 5) == 0 ? dress.beam : h == 4 ? dress.trim
						: wall(side * u, h, z) : h == 4 ? noise(u, z, 3, 81) > 0.55 ? coarse : dress.plank : rooted);
				}
			}
			put(61, 5, z, Math.floorMod(z, 7) == 3 ? sackSlab : sack);
			if (Math.floorMod(z, 7) > 3 || Math.floorMod(z, 7) == 0) {
				put(61, 6, z, sack);
			}
			if (Math.abs(z) > 4 && Math.floorMod(z, 3) == 0) { // des pieux vers l'ennemi
				beam(60, 1, z, 58, 3, z, 0, dress.beam);
			}
		}
		for (int k = -1; k <= 1; k += 2) {
			for (int i = 0; i < 5; i++) { // deux escaliers, adossés au mur
				fill(65, 0, k * (24 - i), 66, i, k * (24 - i), dress.wall);
				put(65, i, k * (24 - i), step(plankStair, k > 0 ? NORTH : SOUTH));
				put(66, i, k * (24 - i), step(plankStair, k > 0 ? NORTH : SOUTH));
			}
			fill(65, 0, k * 19, 66, 4, k * 18, (x, h, z) -> h == 4 ? dress.plank : dress.wall);
			tower(k * 7);
		}
		// un mur de traverse derrière la porte : on ne voit pas dans le camp
		fill(68, 0, -4, 69, 3, 4, (x, h, z) -> h == 3 ? Math.floorMod(z, 3) == 0 ? AIR : sack : Math.abs(z) == 4 ? dress.beam : h == 2 ? sack : gabion);
		for (int z = -6; z <= 6; z += 12) {
			brazier(67, 0, z);
		}
		pavilion(77, -25);
		tent(72, 24, 5);
		tent(80, 25, 5);
		tent(81, 35, 4);
		tent(72, 35, 4);
		cart(68, -14);
		cart(69, 29);
		// râteliers, foin, caisses
		for (int z = -3; z <= 3; z += 2) {
			fill(84, 0, z, 84, 2, z, fence);
			put(84, 3, z, bar);
		}
		fill(84, 0, -19, 85, 1, -17, hay);
		put(84, 2, -18, hay);
		fill(83, 0, 17, 85, 0, 19, dress.plank);
		put(84, 1, 18, dress.plank);
		put(83, 1, 18, dress.lamp);
		brazier(83, 0, -9);
		brazier(83, 0, 9);
		// le grand étendard, visible de toute la plaine
		int g = land(90, 0);
		fill(89, g - 1, -1, 91, g + 1, 1, dress.wall);
		fill(90, g + 1, 0, 90, g + 21, 0, dress.beam);
		put(90, g + 22, 0, gold);
		fill(90, g + 20, -4, 90, g + 20, 4, dress.beam);
		for (int z = -4; z <= 4; z++) {
			for (int k = 0; k < 12 - (Math.floorMod(z, 3) == 0 ? 2 : 0) - (int) (speck(z, 82, 0) * 2); k++) {
				boolean eye = Math.hypot(z, k - 5) < 2.6;
				put(89, g + 19 - k, z, Math.abs(z) == 4 ? dress.cloth2 : eye ? Math.hypot(z, k - 5) < 1.2 ? gold : dress.cloth2 : dress.cloth);
			}
		}
	}

	/** Une tour de guet en bois à cheval sur le rempart. */
	private void tower(int z) {
		for (int u : new int[] { 60, 65 }) {
			for (int d = -2; d <= 2; d += 4) {
				fill(u, 0, z + d, u, 14, z + d, dress.beam);
			}
		}
		fill(60, 10, z - 2, 65, 10, z + 2, dress.plank);
		for (int u = 60; u <= 65; u++) {
			for (int d = -2; d <= 2; d++) {
				boolean rim = u == 60 || u == 65 || Math.abs(d) == 2;
				if (rim && see(u, 11, z + d) == AIR) {
					put(u, 11, z + d, u == 60 ? sack : fence);
				}
				int roof = 14 + Math.min(Math.min(u - 59, 66 - u), 3 - Math.abs(d));
				put(u, roof, z + d, d == 0 ? dress.cloth2 : dress.cloth);
				if (rim) {
					put(u, 14, z + d, d == 0 || u == 62 || u == 63 ? bare : dress.beam);
				}
			}
		}
		fill(62, 17, z, 63, 17, z, dress.trim);
		for (int d = -2; d <= 2; d++) { // une bannière sur la face
			fill(59, 9 - (d == 0 ? 3 : Math.abs(d) == 1 ? 2 : 1), z + d, 59, 10, z + d, Math.abs(d) == 2 ? dress.cloth2 : dress.cloth);
		}
		int s = z > 0 ? 1 : -1; // l'échelle, du chemin de ronde à la plate-forme
		fill(64, 5, z - s, 64, 10, z - s, dress.beam);
		fill(63, 5, z - s, 63, 10, z - s, ladder[side > 0 ? EAST : WEST]);
		put(62, 13, z, dress.hung);
		put(62, 14, z, dress.beam);
		put(63, 14, z, dress.beam);
		put(62, 14, z - 1, dress.beam);
		put(62, 14, z + 1, dress.beam);
	}

	/** La grande tente du commandement : ronde, un mât, la table des cartes. */
	private void pavilion(int cu, int cz) {
		disc(side * cu, cz, 7.4, -1, -1, (x, h, z) -> (Math.abs(x) + z & 1) == 0 ? dress.plank : dress.beam);
		disc(side * cu, cz, 7.4, 0, 14, (x, h, z) -> AIR);
		for (int u = cu - 8; u <= cu + 8; u++) {
			for (int z = cz - 8; z <= cz + 8; z++) {
				double r = Math.hypot(u - cu, z - cz);
				double a = Math.toDegrees(Math.atan2(z - cz, u - cu));
				int strip = Math.floorMod((int) Math.floor((a + 7.5) / 15), 2);
				boolean door = z > cz && Math.abs(u - cu) <= 2 || u < cu && Math.abs(z - cz) <= 1;
				if (r > 6.4 && r <= 7.5 && !door) {
					fill(u, 0, z, u, 3, z, strip == 0 ? dress.cloth : dress.cloth2);
				}
				if (r <= 7.9) {
					int h = 4 + (int) Math.round(8 * Math.pow(1 - r / 8.4, 1.5));
					byte b = r > 7 ? dress.trim : strip == 0 ? dress.cloth : dress.cloth2;
					put(u, h, z, b);
					if (r < 4.5) {
						put(u, h - 1, z, b);
					}
				}
			}
		}
		fill(cu, 0, cz, cu, 14, cz, dress.beam);
		put(cu, 15, cz, gold);
		flag(cu, 14, cz, 4, 1);
		fill(cu + 2, 0, cz - 3, cu + 4, 0, cz - 2, dress.plank);
		put(cu + 3, 1, cz - 3, dress.lamp);
		put(cu + 4, 1, cz - 2, sail);
		put(cu - 4, 0, cz - 4, dress.glow);
		put(cu + 5, 0, cz + 1, dress.trim);
		put(cu + 4, 0, cz + 3, hay);
		put(cu - 1, 6, cz, dress.hung);
		put(cu - 1, 7, cz, dress.beam);
	}

	/** Une petite tente en pente, ouverte au nord ou des deux bouts. */
	private void tent(int cu, int cz, int long_) {
		for (int z = cz - long_ / 2 - 1; z <= cz + long_ / 2; z++) {
			for (int k = 0; k <= 3; k++) {
				byte b = Math.floorMod(z, 3) == 0 ? dress.cloth2 : dress.cloth;
				put(cu - 3 + k, k, z, b);
				put(cu + 3 - k, k, z, b);
				if (k < 3) {
					fill(cu - 2 + k, k, z, cu + 2 - k, k, z, AIR);
				}
			}
			put(cu, 4, z, dress.beam);
		}
		int back = cz + long_ / 2;
		for (int k = 0; k < 3; k++) {
			fill(cu - 2 + k, k, back, cu + 2 - k, k, back, dress.cloth2);
		}
		put(cu - 1, 0, back - 1, hay);
		put(cu + 1, 0, back - 1, dress.lamp);
	}

	private void cart(int u, int z) {
		fill(u, 1, z, u + 2, 1, z + 3, dress.plank);
		fill(u, 2, z, u + 2, 2, z + 3, (x, h, q) -> Math.abs(x) == u + 1 ? q % 2 == 0 ? hay : gabion : q == z ? AIR : fence);
		for (int q : new int[] { z, z + 3 }) {
			for (int k : new int[] { u - 1, u + 3 }) {
				put(k, 0, q, dress.beam);
				put(k, 1, q, dress.trim);
			}
		}
		fill(u, 0, z, u, 0, z, beam);
		fill(u + 2, 0, z + 3, u + 2, 0, z + 3, beam);
		put(u + 1, 1, z + 4, fence);
		put(u + 1, 0, z + 5, fence);
	}

	// ------------------------------------------------------------------ tranchées, boyaux et entaille

	/**
	 * Creuse un fossé le long de {@code path} ({ u, h, z }, h : pieds), aux parois tenues par des planches. {@code from} à {@code to} :
	 * partie couverte d'un plancher, en blocs parcourus.
	 */
	private void ditch(double half, double from, double to, double[]... path) {
		double u0 = 999;
		double u1 = 0;
		double z0 = 999;
		double z1 = -999;
		for (double[] p : path) {
			u0 = Math.min(u0, p[0]);
			u1 = Math.max(u1, p[0]);
			z0 = Math.min(z0, p[2]);
			z1 = Math.max(z1, p[2]);
		}
		int r = (int) Math.ceil(half + 1.3);
		for (int u = Math.max(0, (int) u0 - r); u <= u1 + r; u++) {
			for (int z = (int) z0 - r; z <= z1 + r; z++) {
				double[] a = along(path, u, z);
				if (a[0] > half + 1.2) {
					continue;
				}
				int f = (int) Math.round(level(path, a[1]));
				boolean roof = a[1] >= from && a[1] <= to;
				int g = Math.max(land(u, z), roof ? 0 : f);
				int spot = (int) Math.round(a[1]);
				if (a[0] <= half) {
					for (int h = f; h < (roof ? Math.min(g, f + 3) : Math.max(g, f + 3)); h++) {
						put(u, h, z, AIR);
					}
					put(u, f - 1, z, spot % 3 == 0 && a[0] < half - 0.4 ? dress.plank : speck(u, 91, z) < 0.3 ? coarse : mud);
					if (roof) {
						for (int h = f + 3; h < g; h++) {
							put(u, h, z, h == f + 3 ? spot % 4 == 0 ? dress.beam : dress.plank : rooted);
						}
						if (f + 3 == g - 1 || g <= f + 3) {
							put(u, Math.max(g - 1, f + 3), z, spot % 4 == 0 ? dress.beam : dress.plank);
						}
						if (spot % 8 == 4 && a[0] < 0.6 && see(u, f + 2, z) == AIR) {
							put(u, f + 2, z, dress.hung);
						}
					}
				} else {
					for (int h = f - 1; h < g; h++) {
						if (see(u, h, z) != AIR && h < 0) {
							put(u, h, z, spot % 4 == 0 ? dress.beam : h == f || h == f + 1 && speck(u, 92, z) < 0.6 ? dress.plank : noise(u, h, z, 2, 93) > 0.5 ? rooted : coarse);
						}
					}
				}
			}
		}
	}

	private static double level(double[][] path, double at) {
		for (int i = 0; i + 1 < path.length; i++) {
			double length = Math.hypot(path[i + 1][0] - path[i][0], path[i + 1][2] - path[i][2]);
			if (at <= length || i + 2 == path.length) {
				return path[i][1] + (path[i + 1][1] - path[i][1]) * Math.clamp(at / length, 0, 1);
			}
			at -= length;
		}
		return path[0][1];
	}

	private void trenches() {
		// la grande tranchée en zigzag, du camp au milieu ; elle passe sous le rempart
		ditch(1.6, 5, 12.5, new double[] { 72, 0, 17.5 }, new double[] { 66.5, -4, 18.5 }, new double[] { 58, -4, 20.5 }, new double[] { 52, -4, 26 }, new double[] { 44, -4, 22 }, new double[] { 36, -4, 28 },
			new double[] { 28, -4, 24.5 }, new double[] { 20, -4, 30.5 }, new double[] { 11, -3, 32 }, new double[] { 0, -2, 32 });
		ditch(1.4, 99, 99, new double[] { 49, -4, 25 }, new double[] { 47.5, 0, 18.5 }); // vers le front
		ditch(1.4, 99, 99, new double[] { 55.5, -4, 23.5 }, new double[] { 56.5, 0, 30 }); // vers le ruisseau
		ditch(1.4, 99, 99, new double[] { 24.5, -4, 27.5 }, new double[] { 24.5, 0, 20.5 }); // vers la place
		ditch(1.5, 99, 99, new double[] { 36, -4, 28 }, new double[] { 36, -3, 34 }); // jusqu'au lit de cendre
		ditch(1.5, 99, 99, new double[] { 0, -2, 32 }, new double[] { 0, 0, 29 });
		ditch(1.9, 99, 99, new double[] { 0, -2, 32 }, new double[] { 0, 0, 35 });
		ditch(1.3, 1.5, 8, new double[] { 42, -4, 23.5 }, new double[] { 39.5, -3, 17.5 }, new double[] { 37.8, -2, 13.8 }); // le boyau du cratère
		ditch(1.3, 2.5, 99, new double[] { 14.5, -3.5, 31.5 }, new double[] { 11.5, -6, 36.5 }, new double[] { 7, -8, 41 }); // le boyau de la crypte
		for (int[] n : new int[][] { { 58, 23 }, { 45, 19 }, { 33, 24 }, { 19, 33 } }) { // des niches et leurs caisses
			for (int u = n[0] - 1; u <= n[0] + 1; u++) {
				for (int z = n[1] - 1; z <= n[1] + 1; z++) {
					for (int h = -4; h < -1; h++) {
						put(u, h, z, AIR);
					}
					put(u, -5, z, dress.plank);
					if (see(u, -1, z) != AIR) {
						put(u, -1, z, dress.plank);
					}
				}
			}
			put(n[0], -4, n[1], n[0] % 2 == 0 ? hay : dress.plank);
			put(n[0], -3, n[1], dress.lamp);
		}
		for (int[] b : new int[][] { { 32, 26 }, { 48, 24 }, { 15, 31 } }) { // des planches jetées par-dessus
			for (int z = b[1] - 5; z <= b[1] + 5; z++) {
				for (int u = b[0]; u <= b[0] + 2; u++) {
					if (see(u, -1, z) == AIR && see(u, 0, z) == AIR) {
						put(u, -1, z, u == b[0] + 1 ? dress.plank : bare);
					}
				}
			}
		}
		for (int u = 5; u <= 57; u++) { // sacs et gabions sur le bord
			for (int z = 17; z <= 37; z++) {
				if (noise(u, z, 9, 96) < 0.56 || Math.hypot(u, z) < 27) {
					continue;
				}
				int h = land(u, z);
				if (h < 0 || h > 2 || see(u, h, z) != AIR || !full[see(u, h - 1, z)]) {
					continue;
				}
				boolean lip = false;
				for (int k = 0; k < 4; k++) {
					lip |= see(u + (k == 0 ? 1 : k == 1 ? -1 : 0), -1, z + (k == 2 ? 1 : k == 3 ? -1 : 0)) == AIR;
				}
				if (lip) {
					put(u, h, z, speck(u / 2, 94, z / 2) < 0.3 ? gabion : speck(u, 95, z) < 0.25 ? sackSlab : sack);
				}
			}
		}
	}

	/** La longue entaille : la terre tranchée net, vitrifiée, où luit encore le fil du sort. */
	private void gashes() {
		double[][] cut = { { 29, -11 }, { 59, -23 } };
		for (int u = 25; u <= 62; u++) {
			for (int z = -28; z <= -7; z++) {
				double[] a = along(cut, u, z);
				double end = Math.min(a[1], a[2] - a[1]);
				double half = Math.min(1.9, 0.6 + end * 0.2);
				if (a[0] > half + 1) {
					continue;
				}
				int f = -(int) Math.min(6, Math.round(end * 0.8));
				if (a[0] <= half) {
					for (int h = f; h < 5; h++) {
						put(u, h, z, AIR);
					}
					put(u, f - 1, z, a[0] < 0.6 ? dress.glow : obsidian);
					if (a[0] < 0.6) {
						put(u, f - 1, z, (int) a[1] % 3 == 0 ? obsidian : dress.glow);
					}
				} else {
					for (int h = f - 1; h < land(u, z); h++) {
						put(u, h, z, h < f + 1 ? obsidian : h == -1 ? black : (h + (int) (a[1] / 5)) % 3 == 0 ? slate : basalt);
					}
				}
			}
		}
		for (int k = 0; k < 2; k++) { // un tronc jeté en travers
			int u = 43 + k;
			for (int z = -21; z <= -12; z++) {
				if (see(u, -1, z) == AIR) {
					put(u, -1, z, k == 0 ? beam : bare);
				}
			}
		}
	}

	// ------------------------------------------------------------------ le ruisseau de cendre et le village

	/** Le pont de pierre effondré au milieu : ses morceaux font un gué. */
	private void brook() {
		int cu = 44;
		for (int z = 29; z <= 44; z++) {
			double t = (z - 36.6) / 7.5;
			if (Math.abs(t) > 1) {
				continue;
			}
			int top = (int) Math.round(2.6 * Math.sqrt(1 - t * t));
			boolean gone = Math.abs(z - 36.6) < 2.2;
			for (int u = cu - 2; u <= cu + 2; u++) {
				boolean side_ = Math.abs(u - cu) == 2;
				if (gone) {
					if (speck(u, 101, z) < 0.45) {
						put(u, -3, z, wall(side * u, 0, z));
					}
					continue;
				}
				int low = (int) Math.round(-3 + 2.2 * (1 - Math.abs(z - 36.6) / 4.5));
				for (int h = Math.abs(z - 36.6) > 4 ? -3 : Math.max(-3, low); h < top; h++) {
					put(u, h, z, h == top - 1 && !side_ ? speck(u, 102, z) < 0.3 ? cobbleMoss : cobble : wall(side * u, h, z));
				}
				if (side_ && Math.abs(z - 36.6) > 2.9) {
					put(u, top, z, z % 3 == 0 ? dress.trim : dress.post);
				}
			}
		}
		put(cu + 2, 3, 40, dress.lamp);
		for (int i = 0; i < 26; i++) { // des roches dans le lit
			int u = 16 + (int) (speck(i, 103, 1) * 66);
			int z = 26 + (int) (speck(i, 103, 2) * 34);
			double d = along(BROOK, u, z)[0];
			if (d < BED && outside(u, z) < 0) {
				put(u, -3, z, i % 3 == 0 ? tuffSlab : i % 3 == 1 ? cobbleMoss : black);
			}
		}
	}

	private void village() {
		house(34, 52, 5, 4, false);
		house(47, 48, 4, 4, true);
		house(28, 60, 3, 3, false);
		mill();
		// le puits
		tube(side * 40, 47, 0.8, 1.9, 0, 0, (x, h, z) -> mossy);
		fill(39, 0, 47, 41, 0, 47, mossy);
		put(40, 0, 47, black);
		fill(38, 0, 47, 38, 3, 47, fence);
		fill(42, 0, 47, 42, 3, 47, fence);
		fill(38, 4, 46, 42, 4, 48, (x, h, z) -> z == 47 ? dress.beam : dress.slab);
		put(40, 3, 47, chain);
		// un potager rendu aux fleurs
		for (int u = 36; u <= 44; u++) {
			for (int z = 57; z <= 60; z++) {
				put(u, -1, z, (u & 1) == 0 ? moss : rooted);
				boolean rim = z == 60 || z == 57;
				if (rim && u % 3 != 1 && see(u, 0, z) == AIR) {
					put(u, 0, z, fence);
				}
			}
		}
		cart(49, 55);
		put(27, 0, 52, hay);
		put(27, 0, 53, hay);
		put(27, 1, 53, hay);
	}

	/** Une maison à demi écroulée : porte au nord, brèche au sud, un coin de plancher en haut. */
	private void house(int cu, int cz, int hw, int hd, boolean high) {
		for (int u = cu - hw; u <= cu + hw; u++) {
			for (int z = cz - hd; z <= cz + hd; z++) {
				boolean in = u > cu - hw && u < cu + hw && z > cz - hd && z < cz + hd;
				int g = Math.min(land(u, z), 0);
				fill(u, g - 2, z, u, -1, z, in ? noise(u, z, 3, 111) > 0.62 ? moss : dress.plank : cobble);
				if (in) {
					fill(u, 0, z, u, 9, z, AIR);
					continue;
				}
				boolean corner = Math.abs(u - cu) == hw && Math.abs(z - cz) == hd;
				double worn = noise(u + 40, z, 5, 112) * 9 - 1.5 + (z < cz ? 1.5 : 0) + (high ? 1 : 0);
				int top = corner ? 7 : (int) Math.clamp(worn, 1, 7);
				boolean door = z == cz - hd && Math.abs(u - cu) <= 1 || z == cz + hd && u >= cu && u <= cu + 1 || Math.abs(u - cu) == hw && z == cz && u > cu;
				boolean window = !corner && (Math.abs(u - cu) == hw ? Math.abs(z - cz) == 2 : Math.abs(u - cu) == hw - 1);
				for (int h = 0; h <= top; h++) {
					if (door && h < 3) {
						put(u, h, z, AIR);
						continue;
					}
					put(u, h, z, corner || h == 3 && top > 3 ? dress.beam : window && h == 2 && top > 3 ? fence : h < 2 ? wall(side * u, h, z) : speck(u, h, z) < 0.14 ? dress.worn : side < 0 ? mudBrick : calcite);
				}
			}
		}
		// un reste d'étage, son échelle, et la charpente mise à nu
		for (int u = cu - hw + 1; u < cu; u++) {
			for (int z = cz - hd + 1; z < cz + hd; z++) {
				put(u, 4, z, u == cu - 1 && speck(u, 113, z) < 0.4 ? AIR : dress.plank);
			}
		}
		int lz = cz + hd - 1;
		fill(cu - hw, 0, lz, cu - hw, 4, lz, dress.beam);
		fill(cu - hw + 1, 0, lz, cu - hw + 1, 4, lz, ladder[side > 0 ? WEST : EAST]);
		for (int k = 0; k <= hd; k++) {
			for (int u : new int[] { cu - hw, cu - hw + 3 }) {
				if (u > cu - hw && k == 2) {
					continue;
				}
				put(u, 8 + k * 3 / 4, cz - hd + k, dress.beam);
				put(u, 8 + k * 3 / 4, cz + hd - k, dress.beam);
			}
			for (int u = cu - hw - 1; u <= cu + (k < 2 ? hw - 2 : 0); u++) {
				if (speck(u, k, 114) > 0.22 + (u > cu - hw + 1 ? 0.25 : 0)) {
					put(u, 9 + k * 3 / 4, cz - hd + k, k % 2 == 0 ? dress.cloth : dress.wall);
				}
			}
		}
		fill(cu - hw, 7, cz - hd, cu - hw, 7, cz + hd, dress.beam);
		put(cu - hw + 1, 5, cz - hd + 1, hay);
		put(cu + hw - 1, 0, cz - hd + 1, dress.plank);
		put(cu + hw - 1, 1, cz - hd + 1, dress.lamp);
	}

	/** Le moulin : une tour ronde, ses ailes en croix tournées vers la plaine ; à l'est elles sont brisées. */
	private void mill() {
		int cu = 57;
		int cz = 50;
		int c = side * cu;
		tube(c, cz, 3.4, 5.4, -3, -1, (x, h, z) -> cobble);
		disc(c, cz, 4.4, -1, -1, (x, h, z) -> dress.plank);
		for (int h = 0; h <= 17; h++) {
			double r = 5.3 - h * 0.09;
			int now = h;
			tube(c, cz, -1, r, h, h, (x, y, z) -> {
				double d = Math.hypot(x - c, z - cz);
				int du = side * x - cu;
				boolean door = now < 3 && Math.abs(du) <= 1 && z < cz || now < 3 && Math.abs(z - cz) <= 1 && du < 0;
				boolean slot = (now == 8 || now == 9) && (Math.abs(du) <= 1 || Math.abs(z - cz) <= 1) || now == 14 && Math.abs(du) <= 1 && z > cz;
				if (d <= r - 1.1) {
					return now == 6 ? dress.plank : now == 12 ? dress.beam : AIR;
				}
				return door || slot ? AIR : now == 6 || now == 12 ? dress.trim : now < 5 ? wall(x, now, z) : speck(x, now, z) < 0.2 ? dress.worn : side < 0 ? mudBrick : calcite;
			});
		}
		cone(c, cz, 5.6, 18, 7, (x, h, z) -> side > 0 && noise(x, h, z, 3, 121) > 0.66 ? AIR : (h & 1) == 0 ? dress.cloth : dress.wall);
		int lu = cu + 3; // l'échelle vers le grenier
		fill(lu + 1, 0, cz, lu + 1, 6, cz, dress.beam);
		fill(lu, 0, cz, lu, 6, cz, ladder[side > 0 ? EAST : WEST]);
		disc(c, cz + 1, 1.4, 0, 0, (x, h, z) -> tuffSmooth);
		fill(cu, 1, cz + 1, cu, 5, cz + 1, dress.beam);
		put(cu - 2, 7, cz + 2, hay);
		put(cu + 2, 7, cz + 2, dress.lamp);
		put(cu - 3, 5, cz - 1, dress.hung);
		// les ailes, devant la tour
		int az = cz - 6;
		int ah = 14;
		beam(cu, ah, cz - 4, cu, ah, az, 0, dress.beam);
		put(cu, ah, az, dress.trim);
		int[][] turn = { { 0, 1 }, { 1, 0 }, { 0, -1 }, { -1, 0 } };
		for (int arm = 0; arm < 4; arm++) {
			int du = turn[arm][0];
			int dh = turn[arm][1];
			int length = side > 0 && arm == 1 ? 4 : side > 0 && arm == 0 ? 7 : 10;
			for (int i = 1; i <= length; i++) {
				put(cu + du * i, ah + dh * i, az, dress.beam);
				for (int w = 1; w <= 3 && i > 2; w++) { // la voile, d'un seul côté, trouée à l'est
					if (speck(i, arm, w + 122) < (side > 0 ? 0.55 : 0.9)) {
						put(cu + du * i + dh * w, ah + dh * i - du * w, az, i % 4 == 2 ? bare : w == 3 ? dress.cloth2 : sail);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ la chapelle ouverte au ciel, et sa crypte

	private void chapel() {
		for (int x = -12; x <= 12; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = 36; z <= 61; z++) {
				double apse = z > 52 ? Math.hypot(u, z - 52) : u;
				boolean in = apse < 9.5;
				boolean wall = apse >= 9.5 && apse < 10.6 || z == 36 && u < 11;
				boolean buttress = !in && !wall && u <= 12 && z < 53 && Math.floorMod(z - 38, 6) == 0;
				if (in || wall || buttress) {
					for (int h = -3; h < 0; h++) {
						set(x, h, z, wall(x, h, z));
					}
				}
				if (in) {
					double r = Math.hypot(x, z - 44);
					double n = noise(x, z, 4, 131);
					set(x, -1, z, n > 0.76 && r > 3 ? moss : r < 1.4 ? gold : r < 3 ? dress.cloth : r < 4 ? calcite : r > 6.6 && r < 7.6 ? dress.trim : u < 2 ? slate : (u + z & 1) == 0 ? n < 0.3 ? cracked : brick : tuffSmooth);
					for (int h = 0; h < 12; h++) {
						set(x, h, z, AIR);
					}
				}
				if (buttress) {
					for (int h = 0; h < 6 - (u - 11) * 2; h++) {
						set(x, h, z, wall(x, h, z));
					}
				}
				if (!wall) {
					continue;
				}
				boolean front = z == 36;
				int top = front ? (int) (15 - u * 0.75 - (u > 5 ? 5 * noise(u, 3, 3, 132) : 0)) : (int) (5 + 8 * noise(u, z, 6, 133));
				boolean door = front ? u <= 2 : u > 8 && Math.abs(z - 44) <= 2 && z < 50;
				boolean lancet = !front && !door && Math.floorMod(z - 38, 6) == 3 || !front && z > 57 && u % 4 == 0;
				for (int h = 0; h < top; h++) {
					if (door && h < (front ? 6 - u : 4)) {
						continue;
					}
					if (front) {
						double rose = Math.hypot(x, h - 10);
						if (rose < 2.6) {
							if (rose > 1.4 && noise(x, h, 2, 134) > 0.42) {
								set(x, h, z, dress.flame);
							}
							continue;
						}
						set(x, h, z, rose < 3.6 ? dress.trim : door && h < 7 ? tuffCarved : wall(x, h, z));
					} else if (lancet && h > 1 && h < 8) {
						if (speck(x, h, z) < 0.4) {
							set(x, h, z, h % 2 == 0 ? dress.flame : greyGlass);
						}
					} else {
						set(x, h, z, h == 1 ? dress.trim : wall(x, h, z));
					}
				}
			}
		}
		for (int z : new int[] { 41, 47, 52 }) { // des arcs brisés au-dessus de la nef
			for (int x = -9; x <= 9; x++) {
				turn(x < 0 ? -1 : 1);
				int u = Math.abs(x);
				int h = (int) Math.round(6.5 + 7 * Math.sqrt(1 - u * u / 100.0));
				boolean whole = z == 52 || u > (z == 41 ? 5 : 3);
				if (whole) {
					set(x, h, z, dress.trim);
					set(x, h + 1, z, wall(x, h, z));
				}
				if (u == 9) {
					for (int k = 0; k < h; k++) {
						set(x, k, z, k == 0 || k == 6 ? dress.trim : tuffSmooth);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int z : new int[] { 53 }) { // l'autel
				fill(0, 0, z, 2, 0, z, slate);
				fill(0, 1, z, 2, 1, z, dress.slab);
			}
			put(3, 0, 53, tuffCarved);
			put(3, 1, 53, dress.lamp);
			for (int h = 9; h <= 12; h++) {
				put(0, h, 52, chain);
			}
			put(0, 8, 52, dress.hung);
			for (int h = 10; h < 13; h++) {
				put(4, h, 52, h == 10 ? dress.hung : chain);
			}
			// la crypte : trois tombeaux, et l'escalier derrière l'autel
			for (int u = 0; u <= 8; u++) {
				for (int z = 38; z <= 51; z++) {
					boolean rim = u == 8 || z == 38 || z == 51;
					for (int h = -9; h <= -3; h++) {
						boolean arch = h == -4 && (u > 6 || Math.floorMod(z - 38, 4) == 0);
						put(u, h, z, h == -9 ? (u + z) % 3 == 0 ? dress.trim : slate : rim || h == -3 || arch ? h == -7 && rim && (u + z) % 4 == 0 ? dress.glow : wall(side * u, h, z) : AIR);
					}
				}
			}
			fill(5, -8, 41, 5, -4, 41, tuffSmooth);
			fill(5, -8, 48, 5, -4, 48, tuffSmooth);
			fill(0, -8, 43, 1, -8, 47, (x, h, z) -> z == 43 || z == 47 ? dress.trim : tuffCarved);
			fill(0, -7, 43, 1, -7, 47, dress.slab);
			put(5, -5, 45, dress.hung);
			put(5, -4, 45, dress.beam);
			put(7, -8, 46, gabion);
			ditch(1.3, 2.5, 99, new double[] { 14.5, -3.5, 31.5 }, new double[] { 11.5, -6, 36.5 }, new double[] { 7, -8, 41 });
			for (int k = 0; k <= 8; k++) { // l'escalier vers l'abside
				int z = 50 + k;
				for (int u = 5; u <= 6; u++) {
					put(u, -9 + k, z, brick);
					for (int h = -8 + k; h <= Math.min(-5 + k, 3); h++) {
						put(u, h, z, AIR);
					}
				}
			}
			for (int z = 55; z <= 57; z++) {
				put(4, 0, z, dress.post);
			}
		}
	}

	// ------------------------------------------------------------------ le casque : la loge

	private static double helmAt(double x, double h, double z) {
		double wide = h < HELM_H ? 19 + (HELM_H - h) * 0.05 : 19;
		double chin = h < HELM_H ? 17 + (HELM_H - h) * 0.18 : 17;
		double t = Math.abs(h - HELM_H) / (h < HELM_H ? 25 : 19);
		double flat = Math.pow(Math.abs(x) / wide, 2.3) + Math.pow(Math.abs(z - HELM_Z) / (z > HELM_Z ? chin : 17), 2.3);
		return Math.pow(flat + Math.pow(t, h < HELM_H ? 5 : 2.3), 1 / 2.3);
	}

	private void helm() {
		int f = LODGE;
		for (int x = -23; x <= 23; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = -106; z <= -60; z++) {
				int g = land(u, z);
				for (int h = g - 3; h <= 47; h++) {
					double d = helmAt(x, h, z);
					boolean front = z > HELM_Z + 3;
					if (d > 1.075) {
						continue;
					}
					boolean brow = front && h >= f + 6 && h <= f + 8;
					boolean nose = front && u <= 1 && h >= 12 && h < f - 1 && z > HELM_Z + 12;
					boolean band = Math.abs(h - (f - 3)) <= 0 || h == 13;
					if (d > 1) {
						if (brow || nose || band && d < 1.05) {
							set(x, h, z, nose ? u == 0 ? iron : tuffCarved : brow && h == f + 7 ? iron : dress.trim);
						}
						continue;
					}
					// la fêlure du casque, de la crête à la fente
					double crack = Math.abs(x - 6 - 3 * Math.sin(h * 0.55) - (h - 38) * 0.35);
					boolean split = front && h > f + 8 && crack < 1.2;
					boolean skin = d > 0.9;
					boolean slits = front && skin && h > 14 && h < f - 5 && u > 3 && u % 4 == 0 && u < 14;
					boolean seam = skin && front && (u == 15 || h == f - 6) && h < f - 1;
					set(x, h, z, split && skin ? crack < 0.7 ? dress.glow : obsidian : slits ? charred : seam ? dress.trim : skin && h % 8 == 4 && u % 5 == 0 ? iron : plate(x, h, z));
				}
			}
		}
		// la salle, taillée dans le casque
		for (int x = -17; x <= 17; x++) {
			turn(x < 0 ? -1 : 1);
			int u = Math.abs(x);
			for (int z = -97; z <= -64; z++) {
				for (int h = f - 2; h <= f + 9; h++) {
					double d = helmAt(x, h, z);
					boolean room = u <= 16 && z <= -71 && z >= -96 && d < 0.9;
					boolean slit = z > HELM_Z + 3 && u <= 15 && h >= f && h <= f + 5 - (u > 12 ? 1 : 0);
					if (h == f - 1 && room) {
						double r = Math.hypot(x, z - LODGE_Z);
						double a = Math.toDegrees(Math.atan2(z - LODGE_Z, x)) + 180;
						set(x, h, z, r < 1.6 ? gold : r < 6.6 ? r > 5.6 || r < 2.6 ? dress.trim : ((int) (a / 24) & 1) == 0 ? calcite : dress.cloth : (u / 3 + Math.floorDiv(z, 3) & 1) == 0 ? dress.plank : bare);
					} else if (h >= f && room) {
						set(x, h, z, h > f + 7 ? h == f + 8 && (u % 6 == 0 || Math.floorMod(z, 6) == 0) ? dress.beam : h == f + 9 ? dress.plank : AIR : AIR);
					} else if (slit && d >= 0.9 && d < 1.08) { // la fente du heaume : la baie
						set(x, h, z, d < 0.955 ? pane : AIR);
					} else if (z > HELM_Z + 8 && u <= 15 && h < f && h >= f - 2 && d > 0.97 && d < 1.08) {
						set(x, h, z, h == f - 1 ? AIR : dress.trim); // l'appui descend vers la plaine
					}
				}
			}
		}
		// la crête : un cimier rouge d'un côté, bleu de l'autre
		for (int z = -104; z <= -66; z++) {
			for (int x = -2; x <= 2; x++) {
				turn(x < 0 ? -1 : 1);
				int u = Math.abs(x);
				double back = (z - HELM_Z) / 19.0;
				int root = (int) Math.round(HELM_H + 19 * Math.sqrt(Math.max(0, 1 - back * back * 0.98)));
				int high = (int) (6.5 - 2 * back + 1.3 * Math.sin(z * 1.1));
				for (int h = root - 3; h <= root + (u == 2 ? 0 : high); h++) {
					if (h < HELM_H + 6 && z > HELM_Z) {
						continue;
					}
					if (h > root || air(x, h, z)) {
						set(x, h, z, h <= root ? dress.trim : u == 0 ? slate : u == 1 ? dress.cloth : AIR);
					}
				}
			}
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int u = 3; u <= 10; u++) { // des bancs tournés vers la baie
				put(u, f, -77, u == 6 || u == 7 ? AIR : step(plankStair, NORTH));
			}
			for (int z : new int[] { -93, -78 }) { // piliers, lampes, étendards
				int u = z == -93 ? 11 : 14;
				fill(u, f, z, u, f + 8, z, dress.beam);
				put(u, f + 3, z, dress.trim);
				put(u - 1, f + 7, z, dress.hung);
				put(u - 1, f + 8, z, dress.beam);
			}
			for (int k = 0; k < 6; k++) {
				fill(5, f + 7 - k, -95, 7, f + 7 - k, -95, k == 5 ? dress.cloth2 : k == 2 ? gold : dress.cloth);
			}
			fill(5, f, -95, 9, f + 1, -95, books);
			fill(12, f, -89, 13, f, -86, dress.plank);
			put(13, f + 1, -88, dress.lamp);
			put(12, f + 1, -86, sail);
			put(14, f, -84, step(plankStair, EAST));
			put(14, f, -83, step(plankStair, EAST));
			brazier(12, f, -75);
			for (int u : new int[] { 4, 9 }) {
				for (int z : new int[] { -90, -80 }) {
					put(u, f + 8, z, dress.beam);
					put(u, f + 7, z, chain);
					put(u, f + 6, z, dress.hung);
				}
			}
			// la table où l'on voit toute la plaine en petit
			fill(0, f, -93, 3, f, -91, (x, h, z) -> z == -92 && Math.abs(x) < 3 ? moss : dress.plank);
			put(3, f + 1, -92, dress.lamp);
			put(2, f + 1, -92, brickSlab);
			for (int h = f + 1; h <= f + 7; h++) { // le corps vide, au mur du fond : une armure sans visage
				for (int u = 0; u <= 3; u++) {
					int k = h - f;
					put(u, h, -96, u == 3 || k == 7 || k == 1 ? gold : k == 6 && u < 2 ? u == 0 ? black : slate : k == 5 && u == 0 || k > 2 && k < 5 && u < 3 ? slate : k == 2 && u < 2 ? slate : dress.cloth2);
				}
			}
		}
	}

	// ------------------------------------------------------------------ finitions

	private boolean kept(int x, int z) {
		int u = Math.abs(x);
		return Math.hypot(u, z) < 25.8 || Math.hypot(u - 52, z) < 8 || Math.hypot(u, z - 44) < 8 || Math.hypot(u - 34, z + 36) < 5.8 || Math.hypot(u - 76, z) < 4.8
			|| spawns.stream().anyMatch(p -> Math.abs(x - p.getX()) < 3 && Math.abs(z - p.getZ()) < 3);
	}

	/** Ce qui repousse : herbe et fleurs sur la mousse, herbes sèches sur la terre. */
	private void growth() {
		for (int x = -HX + 1; x < HX; x++) {
			for (int z = -HZ + 1; z < HZ; z++) {
				if (kept(x, z)) {
					continue;
				}
				double patch = noise(x, z, 7, 141);
				for (int h = -4; h < 22; h++) {
					byte under = get(x, h - 1, z);
					if (under == AIR || !air(x, h, z) || !air(x, h + 1, z)) {
						continue;
					}
					double r = speck(x, h + 40, z);
					if (under == moss) {
						set(x, h, z, r < 0.3 ? grass : r < 0.36 ? fern : r < 0.5 ? patch > 0.6 ? poppy : patch > 0.45 ? daisy : patch > 0.3 ? cornflower : x < 0 ? tulip : allium : r < 0.53 ? shrub : r < 0.62 ? carpet : AIR);
					} else if (under == podzol || under == paleMoss) {
						set(x, h, z, r < 0.16 ? grass : r < 0.24 ? fern : r < 0.3 ? shrub : r < 0.33 ? allium : AIR);
					} else if (under == coarse || under == rooted || under == west.earth || under == mud && h > -2) {
						set(x, h, z, r < 0.07 ? dry : r < 0.11 ? dryTall : AIR);
					}
				}
			}
		}
	}


	private void clearPlaces() {
		disc(0, 0, STAGE + 0.6, 0, STAGE_HEIGHT, (x, h, z) -> AIR);
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int[] c : new int[][] { { 52, 0, 8 }, { 34, -36, 6 }, { 76, 0, 5 } }) {
				int cx = s * c[0];
				disc(cx, c[1], c[2] - 0.2, 0, 5, (x, h, z) -> AIR);
				disc(cx, c[1], c[2] - 0.2, -1, -1, (x, h, z) -> {
					double r = Math.hypot(x - cx, z - c[1]);
					if (c[0] == 52) {
						return full[get(x, h, z)] ? KEEP : cobble;
					}
					return r > c[2] - 1.3 ? dress.trim : r < 1.3 ? gold : r < 2.5 ? dress.cloth : r < 3.4 ? calcite : noise(x, z, 3, 142) > 0.62 ? moss : (Math.abs(x) + z & 1) == 0 ? dress.wall : dress.worn;
				});
			}
		}
		turn(1);
		disc(0, 44, 7.7, 0, 5, (x, h, z) -> AIR);
		for (BlockPos p : spawns) {
			turn(p.getX() < 0 ? -1 : 1);
			disc(p.getX(), p.getZ(), 2.5, 0, 4, (x, h, z) -> AIR);
			disc(p.getX(), p.getZ(), 2.5, -1, -1, (x, h, z) -> {
				double r = Math.hypot(x - p.getX(), z - p.getZ());
				return r < 0.5 ? dress.trim : r < 1.5 ? dress.worn : full[get(x, h, z)] ? KEEP : cobble;
			});
		}
		for (int x = -X; x <= X; x++) { // sous toute la zone de jeu, le socle
			for (int z = -Z; z <= Z; z++) {
				base(x, z, bedrock);
			}
		}
	}
}
