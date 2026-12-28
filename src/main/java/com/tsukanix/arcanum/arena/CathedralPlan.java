package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * La Cathédrale engloutie : trois nefs sous des voûtes hautes, des cryptes noyées dessous, des tribunes au-dessus. L'eau des cryptes
 * monte dans les nefs par moments ({@link ArenaTide}) : jusqu'aux genoux, puis à la taille des piliers, puis presque aux tribunes.
 *
 * <p>La nef va du nord (l'orgue, la loge) au sud (la rosace) ; le transept va d'un camp à l'autre. Dans les quatre angles, deux étages
 * de voûtes sous des terrasses : un cloître au nord, une tour au sud. Dehors, un lac dont l'eau arrive à mi-hauteur des vitraux du bas.
 * Le terrain est le même des deux côtés, en miroir : on dessine la moitié est ({@code u >= 0}) deux fois, en pierres chaudes à l'ouest
 * et froides à l'est.
 */
public final class CathedralPlan extends ArenaCanvas {
	public static final int FLOOR = 64;
	/** Demi-largeur du cœur de la nef, plat, entre les quatre bras de la croix ; libre sur {@link #STAGE_HEIGHT} blocs, piliers à part. */
	public static final int STAGE = 21;
	public static final int STAGE_HEIGHT = 18;
	/** Y du plus haut bloc d'eau : au repos (cryptes), puis aux étapes 1, 2 et 3. */
	public static final List<Integer> WATER = List.of(FLOOR - 3, FLOOR, FLOOR + 3, FLOOR + 9);
	/** Hauteur des tribunes au-dessus du sol : toujours au sec. */
	public static final int GALLERY = 12;
	/** Les six piliers du cœur (pieds, au milieu) : carrés de 3 sur 3, on s'y cache de la vague. */
	public static final List<BlockPos> PILLARS = List.of(new BlockPos(-10, FLOOR, -12), new BlockPos(-10, FLOOR, 0), new BlockPos(-10, FLOOR, 12), new BlockPos(10, FLOOR, -12),
		new BlockPos(10, FLOOR, 0), new BlockPos(10, FLOOR, 12));
	/** Où se tenir pour ouvrir chaque vanne (pieds), dans les tribunes : on ne se noie pas en les ouvrant. */
	public static final List<BlockPos> VALVES = List.of(new BlockPos(-40, FLOOR + GALLERY, -34), new BlockPos(40, FLOOR + GALLERY, -34), new BlockPos(0, FLOOR + GALLERY, 46));
	/** Les cinq cloches de l'énigme, dans le cœur (pieds de celui qui passe dessous). */
	public static final List<BlockPos> BELLS = List.of(new BlockPos(-17, FLOOR, 6), new BlockPos(-16, FLOOR, -8), new BlockPos(0, FLOOR, -17), new BlockPos(16, FLOOR, -8),
		new BlockPos(17, FLOOR, 6));
	/** Les quatre vitraux à briser quand tout est noyé (pieds du vitrail), devant les murs du cœur. */
	public static final List<BlockPos> WINDOWS = List.of(new BlockPos(-16, FLOOR + 5, -16), new BlockPos(16, FLOOR + 5, -16), new BlockPos(16, FLOOR + 5, 16),
		new BlockPos(-16, FLOOR + 5, 16));
	/** Où sortent les colonnes de bulles qui rendent l'air (pieds) : quatre dans le cœur, une dans la sacristie noyée sous chaque camp, une au bout de chaque bas-côté du nord. */
	public static final List<BlockPos> AIR_SPOTS = List.of(new BlockPos(-6, FLOOR, -12), new BlockPos(6, FLOOR, 12), new BlockPos(-6, FLOOR, 12), new BlockPos(6, FLOOR, -12),
		new BlockPos(-76, FLOOR, 0), new BlockPos(76, FLOOR, 0), new BlockPos(-78, FLOOR, -49), new BlockPos(78, FLOOR, -49));

	private static final int DEPTH = 14;
	private static final int UP = 60;
	private static final int HX = 108;
	private static final int HZ = 104;
	static final int X = 84;
	static final int Z = 66;
	private static final int LODGE = 36;
	private static final int LODGE_Z = -86;
	/** Sol des cryptes, dessus de l'eau au repos, dessus du lac, et terrasses des toits bas (hauteur des pieds). */
	private static final int CRYPT = -12;
	private static final int REST = -3;
	private static final int LAKE = 9;
	private static final int TERRACE = 24;
	/** Les lignes de piles, tous les douze blocs ; les bas-côtés commencent à 24. */
	private static final int[] LINES_U = { 24, 36, 48, 60, 72 };
	private static final int[] LINES_W = { 24, 36, 48 };
	private static final int PITCH = 12;
	/** L'escalier tournant de la tour (au sud) et de la tourelle (au nord), dans la moitié est. */
	private static final int[] TOWER = { 54, 54 };
	private static final int[] TURRET = { 66, -54 };

	/** Les pierres et les couleurs d'un côté de la cathédrale. */
	private record Dress(byte wall, byte worn, byte pier, byte rib, byte web, byte tileA, byte tileB, byte[] stair, byte slab, byte lamp, byte cloth, byte trim, byte[] glass) {
	}

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte water = add(Blocks.WATER);
	/** De l'eau qui tombe : immobile elle aussi, rien ne coule tout seul sur cette carte. */
	private final byte fall = add(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
	private final byte brick = add(Blocks.STONE_BRICKS);
	private final byte mossy = add(Blocks.MOSSY_STONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_STONE_BRICKS);
	private final byte andesite = add(Blocks.POLISHED_ANDESITE);
	private final byte paleBrick = add(Blocks.POLISHED_CALCITE_BRICKS);
	private final byte pale = add(Blocks.POLISHED_CALCITE);
	private final byte calcite = add(Blocks.CALCITE);
	private final byte slate = add(Blocks.DEEPSLATE_TILES);
	private final byte sand = add(Blocks.CUT_SANDSTONE);
	private final byte smoothSand = add(Blocks.SMOOTH_SANDSTONE);
	private final byte redSand = add(Blocks.CUT_RED_SANDSTONE);
	private final byte mudBrick = add(Blocks.MUD_BRICKS);
	private final byte slateBlue = add(Blocks.DYED_TERRACOTTA.lightBlue());
	private final byte tuffBrick = add(Blocks.TUFF_BRICKS);
	private final byte tuff = add(Blocks.POLISHED_TUFF);
	private final byte prism = add(Blocks.PRISMARINE);
	private final byte prismBrick = add(Blocks.PRISMARINE_BRICKS);
	private final byte darkPrism = add(Blocks.DARK_PRISMARINE);
	private final byte roof = add(Blocks.CUT_COPPER.waxed().oxidized());
	private final byte roofWorn = add(Blocks.CUT_COPPER.waxed().weathered());
	private final byte copper = add(Blocks.CUT_COPPER.waxed().unaffected());
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte iron = add(Blocks.IRON_BLOCK);
	private final byte ochre = add(Blocks.OCHRE_FROGLIGHT);
	private final byte sea = add(Blocks.SEA_LANTERN);
	private final byte pearl = add(Blocks.PEARLESCENT_FROGLIGHT);
	/** Lumière invisible : en hauteur sous les voûtes, et dans l'eau. */
	private final byte glow = add(Blocks.LIGHT);
	private final byte glowWater = add(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte soulHung = add(Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte candles = add(Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte red = add(Blocks.WOOL.red());
	private final byte yellow = add(Blocks.WOOL.yellow());
	private final byte blue = add(Blocks.WOOL.blue());
	private final byte sky = add(Blocks.WOOL.lightBlue());
	private final byte purple = add(Blocks.WOOL.purple());
	private final byte black = add(Blocks.CONCRETE.black());
	private final byte gRed = add(Blocks.STAINED_GLASS.red());
	private final byte gOrange = add(Blocks.STAINED_GLASS.orange());
	private final byte gYellow = add(Blocks.STAINED_GLASS.yellow());
	private final byte gMagenta = add(Blocks.STAINED_GLASS.magenta());
	private final byte gBlue = add(Blocks.STAINED_GLASS.blue());
	private final byte gSky = add(Blocks.STAINED_GLASS.lightBlue());
	private final byte gCyan = add(Blocks.STAINED_GLASS.cyan());
	private final byte gPurple = add(Blocks.STAINED_GLASS.purple());
	private final byte gLime = add(Blocks.STAINED_GLASS.lime());
	private final byte gWhite = add(Blocks.STAINED_GLASS.white());
	private final byte clear = add(Blocks.GLASS);
	private final byte[] brickStair = stairs(Blocks.STONE_BRICK_STAIRS);
	private final byte[] sandStair = stairs(Blocks.SMOOTH_SANDSTONE_STAIRS);
	private final byte[] prismStair = stairs(Blocks.PRISMARINE_BRICK_STAIRS);
	private final byte[] oakStair = stairs(Blocks.DARK_OAK_STAIRS);
	private final byte brickSlab = add(Blocks.STONE_BRICK_SLAB);
	private final byte sandSlab = add(Blocks.SMOOTH_SANDSTONE_SLAB);
	private final byte prismSlab = add(Blocks.PRISMARINE_BRICK_SLAB);
	private final byte oakSlab = add(Blocks.DARK_OAK_SLAB);
	private final byte bars = fence(Blocks.IRON_BARS);
	private final byte oak = add(Blocks.DARK_OAK_PLANKS);
	private final byte beam = add(Blocks.DARK_OAK_WOOD);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte carpet = add(Blocks.MOSS_CARPET);
	private final byte kelp = add(Blocks.KELP_PLANT);
	/** Le bout d'une algue, trop vieux pour pousser encore. */
	private final byte kelpTip = add(Blocks.KELP.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE));
	private final byte seagrass = add(Blocks.SEAGRASS);
	private final byte pickles = add(Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 4));
	private final byte[] coral = { add(Blocks.TUBE_CORAL_BLOCK), add(Blocks.BRAIN_CORAL_BLOCK), add(Blocks.BUBBLE_CORAL_BLOCK), add(Blocks.FIRE_CORAL_BLOCK), add(Blocks.HORN_CORAL_BLOCK) };
	private final byte[] fans = { add(Blocks.TUBE_CORAL_FAN), add(Blocks.BRAIN_CORAL), add(Blocks.BUBBLE_CORAL_FAN), add(Blocks.FIRE_CORAL), add(Blocks.HORN_CORAL_FAN) };
	/** Ce que la mer a laissé dans les nefs : les deux mêmes coraux que les ruines d'Ondelune, blanchis hors de l'eau. */
	private final byte[] bleached = { add(Blocks.DEAD_TUBE_CORAL_BLOCK), add(Blocks.DEAD_BRAIN_CORAL_BLOCK) };
	private final byte[] bleachedFans = { add(Blocks.DEAD_TUBE_CORAL_FAN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false)),
		add(Blocks.DEAD_BRAIN_CORAL_FAN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false)) };
	/** Déjà gorgée d'eau : une éponge sèche boirait la marée. */
	private final byte sponge = add(Blocks.WET_SPONGE);
	private final byte soul = add(Blocks.SOUL_SAND);
	private final byte bubbles = add(Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false));
	private final byte clay = add(Blocks.CLAY);
	private final byte mud = add(Blocks.PACKED_MUD);
	private final byte rock = add(Blocks.TUFF);

	private final Dress west = new Dress(mudBrick, mud, sand, redSand, smoothSand, redSand, mudBrick, sandStair, sandSlab, ochre, red, yellow,
		new byte[] { gRed, gOrange, gYellow, gMagenta });
	private final Dress east = new Dress(tuffBrick, tuff, prismBrick, slateBlue, pale, darkPrism, tuff, prismStair, prismSlab, sea, blue, sky, new byte[] { gBlue, gSky, gCyan, gWhite });
	private final Dress middle = new Dress(brick, cracked, paleBrick, brick, calcite, andesite, slate, brickStair, brickSlab, pearl, purple, gold,
		new byte[] { gPurple, gYellow, gCyan, gLime });

	private final List<BlockPos> spawns;
	private final List<BlockPos> lights = new ArrayList<>();
	private boolean[] full;
	/** Le côté en cours de dessin : 1 à l'est, -1 à l'ouest. */
	private int side = 1;
	private Dress dress = middle;

	CathedralPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -36; z <= 36; z += 8) {
				out.add(feet(side * 74, GALLERY, z));
			}
		}
		spawns = List.copyOf(out);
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
		return feet(team == 1 ? -76 : 76, GALLERY, 0);
	}

	@Override
	public List<Integer> tide() {
		return WATER;
	}

	@Override
	public List<BlockPos> airSpots() {
		return AIR_SPOTS;
	}

	@Override
	public Block tideFluid() {
		return Blocks.WATER;
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - X + 1, Math.abs(z) - Z + 2); // la face intérieure des murs du dehors
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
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
		turn(0);
		lake();
		foundations();
		// 1. les vaisseaux : la nef du nord au sud, le transept d'est en ouest
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			aisles();
			outerWalls();
			transept();
			camp();
		}
		turn(0);
		nave();
		roofs();
		collapse();
		// 2. ce qui relie les étages
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			stairways();
			bridge();
			towers();
			buttresses();
		}
		turn(0);
		lofts();
		crypts();
		// 3. le mobilier
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			furnish();
			cloister();
			campHall();
			valve(40, -34, true);
		}
		turn(0);
		valve(0, 46, false);
		organ();
		bells();
		chandeliers();
		coreFloor();
		lodgeHall();
		clearPlaces();
		reef();
		fillPits();
		clearPlaces();
		seabed();
		settleReef();
	}

	private void turn(int s) {
		side = s == 0 ? 1 : s;
		dress = s == 0 ? middle : s < 0 ? west : east;
	}

	private void put(int u, int h, int z, byte b) {
		set(side * u, h, z, b);
	}

	private byte see(int u, int h, int z) {
		return get(side * u, h, z);
	}

	private boolean empty(int u, int h, int z) {
		return see(u, h, z) == AIR;
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, Paint paint) {
		box(side * u0, h0, z0, side * u1, h1, z1, paint);
	}

	private void fill(int u0, int h0, int z0, int u1, int h1, int z1, byte b) {
		box(side * u0, h0, z0, side * u1, h1, z1, b);
	}

	/** Escalier qui monte vers ce côté de la moitié est, retourné à l'ouest. */
	private byte step(byte[] stair, int towards) {
		return stair[side < 0 && towards >= WEST ? WEST + EAST - towards : towards];
	}

	/** Un mur de ce côté : de plus en plus vert et mousseux en descendant sous la marque des eaux. */
	private byte wall(int x, int h, int z) {
		double r = speck(x, h, z);
		if (h < LAKE + 2) {
			double wet = Math.clamp((LAKE + 2 - h) / 14.0, 0, 0.75);
			if (0.65 * noise(x, h, z, 4, 3) + 0.35 * r < wet) {
				return r < 0.3 ? mossy : r < 0.75 ? prism : darkPrism;
			}
		}
		return r < 0.1 ? dress.worn : r > 0.93 && dress == middle ? mossy : dress.wall;
	}

	private byte pier(int x, int h, int z) {
		return h < LAKE && noise(x, h, z, 3, 7) < (LAKE - h) * 0.055 ? speck(x, h, z) < 0.5 ? mossy : prism : dress.pier;
	}

	/** Hauteur d'un arc brisé, de 0 (au bord) à 1 (à la clé). */
	private static double arch(double t, double half) {
		t = Math.abs(t);
		if (t >= half) {
			return 0;
		}
		double r = half * 1.6;
		return Math.sqrt(r * r - (t + r - half) * (t + r - half)) / Math.sqrt(r * r - (r - half) * (r - half));
	}

	/**
	 * Une travée de voûte d'arêtes : deux arcs brisés croisés, des nervures en croix et une clé. Les cases vont de u0 à u1 et de z0 à
	 * z1 ; les arcs ont leur milieu en (cu, cz) et leurs demi-largeurs en au et az. Plein de la voûte jusqu'à {@code top} compris.
	 */
	private void vault(int u0, int u1, double cu, double au, int z0, int z1, double cz, double az, int spring, double rise, int top) {
		for (int u = u0; u <= u1; u++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
				double a = arch(u - cu, au);
				double b = arch(z - cz, az);
				int h = spring + (int) Math.floor(Math.max(a, b) * rise + 0.5);
				boolean edge = Math.abs(u - cu) >= au - 0.6 || Math.abs(z - cz) >= az - 0.6;
				boolean cross = Math.abs(Math.abs(u - cu) / au - Math.abs(z - cz) / az) < 0.55 / Math.min(au, az);
				for (int k = h; k <= top; k++) {
					put(u, k, z, k < h + 2 ? edge || cross ? dress.rib : dress.web : wall(side * u, k, z));
				}
				if (cross && !edge && Math.max(a, b) > 0.2) {
					put(u, h - 1, z, dress.rib);
				}
			}
		}
	}

	// ------------------------------------------------------------------ le lac

	/** Distance au bord du monde dessiné, coins arrondis : négative dedans. */
	private static double shore(double x, double z) {
		return Math.hypot(Math.max(Math.abs(x) - 70, 0), Math.max(Math.abs(z) - 66, 0)) - 38;
	}

	private static boolean built(int x, int z) {
		return Math.abs(x) <= X && Math.abs(z) <= Z - 1;
	}

	private void lake() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double e = shore(x, z);
				if (built(x, z) || e > 0) {
					continue;
				}
				double ax = Math.abs(x);
				double bed = -9 + 7 * noise(ax, z, 11, 21) + 2 * noise(ax, z, 4, 22);
				double rim = Math.clamp((e + 13) / 11, 0, 1);
				double height = bed + (LAKE + 3 + 9 * noise(ax, z, 9, 23) + 3 * noise(ax, z, 3, 24) - bed) * rim * rim;
				int g = (int) Math.round(height);
				base(x, z, bedrock);
				for (int h = -DEPTH; h < g; h++) {
					double r = speck(x, h, z);
					set(x, h, z, h == g - 1 ? g > LAKE ? r < 0.75 ? moss : rock : r < 0.4 ? clay : r < 0.7 ? mud : prism : h > g - 4 && g > LAKE ? r < 0.3 ? prism : rock : rock);
				}
				if (g <= LAKE) {
					box(x, g, z, x, LAKE, z, water);
					double r = noise(ax, z, 5, 25);
					if (r > 0.6 && speck(x, 5, z) < 0.4) {
						int top = Math.min(LAKE - 1, g + 3 + (int) (speck(x, 6, z) * 9));
						box(x, g, z, x, top - 1, z, kelp);
						set(x, top, z, kelpTip);
					} else if (speck(x, 7, z) < 0.25) {
						set(x, g, z, seagrass);
					}
				}
			}
		}
		// un village noyé : il n'en reste que les toits et un clocheton
		int[][] houses = { { 95, 30, 5, 3 }, { 94, -22, 4, 4 }, { 60, 80, 5, 4 }, { 32, 88, 4, 3 }, { 84, 78, 4, 4 }, { 50, -84, 5, 4 }, { 80, -82, 4, 3 }, { 12, 82, 4, 4 } };
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int[] p : houses) {
				int top = 6 + (int) (4 * speck(p[0], 1, p[1]));
				fill(p[0] - p[2], -12, p[1] - p[3], p[0] + p[2], top, p[1] + p[3], this::wall);
				for (int k = 0; k <= p[3] + 1; k++) {
					int d = p[3] + 1 - k;
					fill(p[0] - p[2] - 1, top + 1 + k, p[1] - d, p[0] + p[2] + 1, top + 1 + k, p[1] + d, (x, h, z) -> speck(x, h, z) < 0.12 ? AIR : h % 3 == 2 ? roofWorn : roof);
				}
				put(p[0], top + 1, p[1] - p[3] - 1, dress.lamp);
			}
			fill(92, -12, 56, 96, 20, 60, this::wall);
			fill(93, 15, 56, 95, 18, 60, AIR);
			fill(92, 15, 57, 96, 18, 59, AIR);
			cone(side * 94, 58, 3.6, 21, 11, (x, h, z) -> speck(x, h, z) < 0.15 ? roofWorn : roof);
		}
		turn(0);
	}

	// ------------------------------------------------------------------ le gros œuvre

	private void foundations() {
		for (int x = -X; x <= X; x++) {
			for (int z = 1 - Z; z < Z; z++) {
				base(x, z, bedrock);
				turn(Math.abs(x) < 24 ? 0 : Integer.signum(x));
				for (int h = -DEPTH; h < -1; h++) {
					set(x, h, z, wall(x, h, z));
				}
				set(x, -1, z, paving(x, z));
			}
		}
	}

	/** Le dallage : un damier de grandes dalles usées. */
	private byte paving(int x, int z) {
		double r = speck(x, 0, z);
		if (noise(x, z, 6, 31) + 0.25 * r > 0.86) {
			return r < 0.5 ? mossy : moss;
		}
		boolean joint = Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0;
		return joint ? dress.wall : (Math.floorDiv(x, 6) + Math.floorDiv(z, 6) & 1) == 0 ? dress.tileA : dress.tileB;
	}

	/** Une pile carrée, son socle, son chapiteau et ses lampes sur les quatre faces. */
	private void pillar(int u, int z, int from, int to, int capital) {
		fill(u - 1, from, z - 1, u + 1, to, z + 1, this::pier);
		for (int h = from + 3; h < to; h += 12) {
			for (int k = -1; k <= 1; k += 2) {
				put(u + k, h, z, dress.lamp);
				put(u, h, z + k, dress.lamp);
			}
		}
		if (capital > 0) {
			for (int a = -2; a <= 2; a++) {
				for (int b = -2; b <= 2; b++) {
					if (Math.abs(a) + Math.abs(b) < 4 && empty(u + a, capital, z + b)) {
						put(u + a, capital, z + b, dress.rib);
					}
				}
			}
		}
	}

	private static boolean court(int u, int w, int v) {
		return v < 0 && (u == 36 || u == 48) && w >= 36;
	}

	/** Les bas-côtés et les tribunes des quatre angles : deux étages de voûtes sur des piles, et une terrasse dessus. */
	private void aisles() {
		for (int v = -1; v <= 1; v += 2) {
			for (int u : LINES_U) {
				for (int w : LINES_W) {
					if (court(u, w, v)) {
						continue;
					}
					int u0 = u == 24 ? 23 : u;
					int u1 = Math.min(u + PITCH, 81);
					int z0 = v * (w == 24 ? 23 : w);
					int z1 = v * (w == 48 ? 62 : w + PITCH);
					double cz = v * (w + 6);
					vault(u0, u1, u + 6, 6, z0, z1, cz, 6, 4, 5, GALLERY - 1);
					vault(u0, u1, u + 6, 6, z0, z1, cz, 6, GALLERY + 4, 5, TERRACE - 1);
					for (int a = u0; a <= u1; a++) {
						for (int b = Math.min(z0, z1); b <= Math.max(z0, z1); b++) {
							put(a, GALLERY - 1, b, paving(side * a + 3, b));
							put(a, TERRACE - 1, b, Math.floorMod(a, 6) == 0 || Math.floorMod(b, 6) == 0 ? roof : speck(a, 9, b) < 0.15 ? tuff : slate);
						}
					}
					put(u + 6, 7, (int) cz, chain);
					put(u + 6, 8, (int) cz, chain);
					put(u + 6, 6, (int) cz, side < 0 ? hung : soulHung);
					fill(u + 6, GALLERY + 7, (int) cz, u + 6, GALLERY + 8, (int) cz, chain);
					put(u + 6, GALLERY + 6, (int) cz, hung);
					put(u + 3, GALLERY + 5, (int) cz + 3, glow);
					put(u + 9, GALLERY + 5, (int) cz - 3, glow);
				}
			}
			for (int u : LINES_U) {
				for (int w = 24; w <= 60; w += PITCH) {
					if (!(v < 0 && u == 48 && w == 48)) {
						pillar(u, v * w, 0, TERRACE - 1, 4);
						if (u == 72 && w == 36) { // au camp, rien devant ceux qui apparaissent
							fill(u - 1, GALLERY, v * w - 1, u + 1, GALLERY + 3, v * w + 1, AIR);
							put(u, GALLERY + 3, v * w, hung);
						}
						for (int h : new int[] { GALLERY + 4 }) {
							for (int k = -1; k <= 1; k++) {
								for (int d = -2; d <= 2; d += 4) {
									add(side * (u + d), h, v * w + k, dress.rib);
									add(side * (u + k), h, v * w + d, dress.rib);
								}
							}
						}
					}
				}
			}
			// garde-corps du côté de la nef, du transept et du cloître
			for (int w = 26; w <= 61; w++) {
				rail(23, v * w);
			}
			for (int u = 26; u <= 65; u++) {
				rail(u, v * 23);
			}
			if (v < 0) {
				for (int k = 37; k <= 59; k++) {
					rail(36, -k);
					rail(60, -k);
					rail(k, -36);
					rail(k, -60);
				}
			}
		}
	}

	private void rail(int u, int z) {
		if (empty(u, GALLERY, z) && full[see(u, GALLERY - 1, z)]) {
			put(u, GALLERY, z, bars);
		}
	}

	/** Une fenêtre en ogive dans un mur épais de trois : axis vrai si le mur suit u. {@code out} : ce qu'il y a derrière. */
	private void lancet(boolean along, int at, int mid, int inner, int glass, int outer, int h0, int h1, int half, byte out, int seed) {
		for (int t = -half; t <= half; t++) {
			int top = h1 + (int) Math.round(arch(t, half + 0.8) * (half + 1));
			for (int h = h0; h <= top; h++) {
				boolean stone = t == 0 && half > 2 && h < h1 || h == h1 && half > 2;
				byte g = stone ? dress.rib : tint(t, h, seed);
				if (along) {
					put(mid + t, h, at * inner, stone ? dress.rib : AIR);
					put(mid + t, h, at * glass, g);
					put(mid + t, h, at * outer, out);
				} else {
					put(inner, h, mid + t, stone ? dress.rib : AIR);
					put(glass, h, mid + t, g);
					put(outer, h, mid + t, out);
				}
			}
		}
	}

	/** Un petit motif de losanges, de la couleur de ce côté. */
	private byte tint(int t, int h, int seed) {
		int k = Math.floorMod(Math.abs(t) + h + seed, 5);
		return k == 0 ? dress.glass[2] : k == 3 && speck(t, h, seed) < 0.6 ? dress.glass[3] : dress.glass[(Math.abs(t) + Math.floorDiv(h, 3) + seed & 1)];
	}

	/** Les murs du dehors : les vitraux du bas donnent sur le fond du lac, ceux du haut sur le ciel. */
	private void outerWalls() {
		for (int v = -1; v <= 1; v += 2) {
			fill(22, 0, v * 63, X, TERRACE + 1, v * 65, this::wall);
			for (int k = 24; k <= X; k++) {
				put(k, TERRACE + 1, v * 63, AIR);
				put(k, TERRACE + 1, v * 64, AIR);
				if (Math.floorMod(k, 4) < 2) {
					put(k, TERRACE + 2, v * 65, dress.wall);
				}
			}
			for (int u = 30; u <= 78; u += PITCH) {
				int m = u == 78 ? 77 : u;
				boolean breach = u == 30 || u == 66 && v > 0;
				lancet(true, v, m, 63, 64, 65, 2, 6, 2, glowWater, u);
				lancet(true, v, m, 63, 64, 65, GALLERY + 2, GALLERY + 5, 2, AIR, u + 1);
				if (breach) { // le vitrail a cédé : le lac entre en voile
					for (int t = -2; t <= 2; t++) {
						int low = 4 + Math.abs(t) + (int) (2 * speck(u + t, 3, v));
						for (int h = low; h <= LAKE; h++) {
							put(m + t, h, v * 63, water);
							put(m + t, h, v * 64, water);
							put(m + t, h, v * 65, water);
						}
						if (Math.abs(t) < 2) {
							for (int h = 0; h < LAKE; h++) {
								put(m + t, h, v * 62, fall);
							}
							put(m + t, LAKE, v * 62, AIR);
						}
					}
					for (int a = -3; a <= 3; a++) {
						for (int b = 59; b <= 62; b++) {
							put(m + a, -1, v * b, Math.abs(a) < 3 ? water : dress.rib);
						}
					}
				}
			}
			for (int w = 30; w <= 54; w += PITCH) {
				if (w == 30) {
					fill(82, 0, v * 23, X, TERRACE + 1, v * 62, this::wall);
				}
				if (w != 30) { // l'escalier du camp est devant
					lancetSide(v * w, 2, 6, glowWater, w);
				}
				lancetSide(v * w, GALLERY + 2, GALLERY + 5, AIR, w + 1);
			}
		}
	}

	private void lancetSide(int z, int h0, int h1, byte out, int seed) {
		lancet(false, 1, z, 82, 83, X, h0, h1, 2, out, seed);
	}

	/** Un mur de grandes arcades, avec sa galerie aveugle éclairée et ses fenêtres hautes. u et w : le long du mur. */
	private void arcade(boolean alongZ, int v, int line, int from, int to, int spring) {
		int inner = line - 1;
		for (int k = from; k <= to; k++) {
			int m = Math.floorMod(k, PITCH) - 6;
			int open = 18 + (int) Math.floor(arch(m, 5.2) * 4.6 + 0.5);
			boolean post = Math.abs(m) >= 5;
			int glassTop = spring - 1 + (int) Math.floor(arch(m, 5) * (42 - spring) * 0.8);
			for (int h = post ? 0 : open; h <= 43; h++) {
				for (int d = -1; d <= 1; d++) {
					byte b = post ? pier(k, h, line + d) : h < open + 2 && h < 24 || h == 24 || h == 30 ? dress.rib : h > 24 && h < 30 ? dress.pier : dress.web;
					if (!post && Math.abs(m) <= 3 && h >= 32 && h <= Math.max(glassTop, 34)) {
						b = d == 0 ? m == 0 ? dress.rib : tint(m, h, k - m) : AIR;
					} else if (!post && Math.abs(m) <= 3 && h > 24 && h < 29 && d == -1 && (m & 1) == 0) {
						b = AIR;
					} else if (!post && h == 27 && d == 0 && (m == 0 || Math.abs(m) == 2)) {
						b = dress.lamp;
					}
					if (alongZ) {
						put(line + d, h, v * k, b);
					} else {
						put(k, h, v * (line + d), b);
					}
				}
			}
			if (!post) { // un bandeau en saillie
				if (alongZ) {
					put(inner - 1, 24, v * k, dress.rib);
				} else {
					put(k, 24, v * (inner - 1), dress.rib);
				}
			}
		}
	}

	/** Un bras du transept : un grand vaisseau et deux nefs basses, du chœur jusqu'au camp. */
	private void transept() {
		for (int v = -1; v <= 1; v += 2) {
			arcade(false, v, 12, 12, 81, 27);
			for (int u = 12; u <= 72; u += PITCH) {
				int u0 = u == 12 ? 12 : u;
				int u1 = Math.min(u + PITCH, 81);
				vault(u0, u1, u + 6, 6, v * 14, v * 22, v * 18, 5.4, 18, 5, 23);
				vault(u0, u1, u + 6, 6, 0, v * 10, 0, 11, 27, 15, 43);
				put(u + 6, 21, v * 18, chain);
				put(u + 6, 22, v * 18, chain);
				put(u + 6, 20, v * 18, hung);
				if (u >= 24) {
					put(u + 6, 34, 0, glow);
					put(u + 2, 29, v * 7, glow);
					put(u + 10, 37, v * 3, glow);
				}
			}
			for (int u = 13; u <= 81; u++) {
				for (int w = 14; w <= 22; w++) {
					int top = TERRACE - 1 + (23 - w) / 2;
					fill(u, 24, v * w, u, top, v * w, (x, h, z) -> h == top ? speck(x, h, z) < 0.15 ? roofWorn : roof : wall(x, h, z));
				}
			}
			for (int u = 24; u <= 72; u += PITCH) {
				pillar(u, v * 12, 0, 26, 18);
			}
		}
	}

	/** La nef, du mur de l'orgue à la grande rosace. */
	private void nave() {
		for (int v = -1; v <= 1; v += 2) {
			for (int s = -1; s <= 1; s += 2) {
				side = s;
				arcade(true, v, 10, 12, 62, 30);
				for (int w = 12; w <= 48; w += PITCH) {
					int z1 = v * (w == 48 ? 62 : w + PITCH);
					vault(12, 22, 17, 5.6, v * w, z1, v * (w + 6), 6, 18, 5, 23);
					vault(0, 9, 0, 9.5, v * w, z1, v * (w + 6), 6, 30, 12, 43);
					fill(17, 21, v * (w + 6), 17, 22, v * (w + 6), chain);
					put(17, 20, v * (w + 6), hung);
					if (w >= 24) {
						put(0, 34, v * (w + 6), glow);
						put(6, 29, v * (w + 3), glow);
						put(3, 38, v * (w + 9), glow);
					}
				}
				for (int w = 13; w <= 62; w++) {
					for (int u = 12; u <= 22; u++) {
						int top = Math.max(TERRACE - 1 + (23 - u) / 2, w <= 22 ? TERRACE - 1 + (23 - w) / 2 : 0);
						fill(u, 24, v * w, u, top, v * w, (x, h, z) -> h == top ? speck(x, h, z) < 0.15 ? roofWorn : roof : wall(x, h, z));
					}
				}
				for (int w = 12; w <= 60; w += PITCH) {
					pillar(10, v * w, 0, 29, 18);
				}
			}
			turn(0);
			// le mur du fond
			box(-22, 0, v * 63, 22, TERRACE + 6, v * 65, this::wall);
			box(-13, 0, v * 63, 13, 43, v * 65, this::wall);
			for (int s = -1; s <= 1; s += 2) {
				side = s;
				lancet(true, v, 17, 63, 64, 65, 2, 6, 3, glowWater, 40);
				lancet(true, v, 17, 63, 64, 65, GALLERY + 2, GALLERY + 6, 3, AIR, 41);
			}
			turn(0);
		}
		rose(0, 31, 8.4, (a, h, b) -> {
			set(a, h, 63, b);
			set(a, h, 64, full[b] ? b : pearl);
			set(a, h, 65, b);
		}, new byte[] { gYellow, gMagenta, gYellow, gCyan, gRed, gBlue });
		lancet(true, 1, 0, 63, 64, 65, 2, 5, 4, glowWater, 3);
		lancet(true, 1, 0, 63, 64, 65, GALLERY + 2, GALLERY + 5, 5, AIR, 4);
		lancet(true, -1, 0, 63, 64, 65, 2, 5, 4, glowWater, 3);
		// les piliers libres du chœur
		for (int s = -1; s <= 1; s += 2) {
			side = s;
			pillar(10, 0, 0, 25, 18);
			fill(9, 26, -1, 11, 30, 1, (x, h, z) -> speck(x, 0, z) * 5 > h - 26 ? dress.pier : AIR);
		}
		turn(0);
	}

	private interface Spot {
		void set(int a, int h, byte b);
	}

	/** Une rosace : un œil, huit pétales, seize lobes, et la pierre entre eux. */
	private void rose(int ca, int ch, double r, Spot out, byte[] colors) {
		int n = (int) Math.ceil(r + 1);
		for (int a = -n; a <= n; a++) {
			for (int h = -n; h <= n; h++) {
				double d = Math.hypot(a, h) / r;
				if (d > 1.12) {
					continue;
				}
				double turn = Math.toDegrees(Math.atan2(h, a)) + 360;
				double in = Math.abs(turn % 45 - 22.5);
				double on = Math.abs((turn + 11.25) % 22.5 - 11.25);
				byte b;
				if (d > 0.96) {
					b = dress.rib;
				} else if (d < 0.17) {
					b = colors[0];
				} else if (d < 0.27 || d > 0.6 && d < 0.68) {
					b = dress.pier;
				} else if (d <= 0.6) {
					b = (22.5 - in) * d * r * 0.0175 < 0.45 ? dress.pier : in < 9 ? colors[1] : (int) (turn / 45) % 2 == 0 ? colors[2] : colors[3];
				} else {
					b = (11.25 - on) * d * r * 0.0175 < 0.4 ? dress.pier : (int) ((turn + 11.25) / 22.5) % 2 == 0 ? colors[4] : colors[5];
				}
				out.set(ca + a, ch + h, b);
			}
		}
	}

	/** Les grands toits de cuivre vert, en croix, creux. */
	private void roofs() {
		for (int x = -X; x <= X; x++) {
			for (int z = 1 - Z; z < Z; z++) {
				int ax = Math.abs(x);
				int az = Math.abs(z);
				int h = Math.max(ax <= 13 ? 56 - ax : 0, az <= 14 ? 57 - az : 0);
				if (h == 0) {
					continue;
				}
				turn(ax < 24 ? 0 : Integer.signum(x));
				boolean gable = ax > X - 3 && az <= 14 || az > Z - 4 && ax <= 13;
				for (int k = gable ? 43 : Math.max(43, h - 1); k <= h; k++) {
					set(x, k, z, k >= h - 1 && !gable || k == h ? speck(x, k, z) < 0.15 ? roofWorn : roof : wall(x, k, z));
				}
				if (h >= 56 && (ax + az) % 3 == 0) {
					set(x, h + 1, z, dress.rib);
				}
			}
		}
		turn(0);
	}

	/** Ce que le temps a fait tomber : la croisée, ouverte sur le ciel, et un puits de lumière dans chaque bras. */
	private void collapse() {
		for (int x = -60; x <= 60; x++) {
			for (int z = -56; z <= 56; z++) {
				int ax = Math.abs(x);
				int az = Math.abs(z);
				for (int h = 25; h < UP; h++) {
					double n = 6 * (noise(ax, h, z, 5, 51) - 0.5) + 1.6 * (speck(ax, h, z) - 0.5) - Math.max(0, h - 42) * 0.25;
					double cross = Math.max(ax - 19, az - 10) + n;
					double arms = Math.min(Math.hypot(ax, (z + 41) * 0.8), Math.min(Math.hypot(ax, (z - 34) * 0.8), Math.hypot((ax - 41) * 0.8, z))) - 5 + n * 0.7;
					if (cross < 0 && !(ax >= 9 && ax <= 11 && az <= 1) || arms < 0 && h > 28) {
						set(x, h, z, AIR);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ les camps

	/** Le camp : une salle haute au bout du transept, un grand escalier devant, la sacristie dessous. */
	private void camp() {
		// le dessous, puis le plancher
		for (int z = -24; z < 24; z += PITCH) {
			vault(66, 81, 78, 6, z == -24 ? -22 : z, z == 12 ? 22 : z + PITCH, z + 6, 6, 4, 5, GALLERY - 1);
			put(75, 8, z + 6, chain);
			put(75, 7, z + 6, side < 0 ? hung : soulHung);
			if (z > -24) {
				pillar(72, z, 0, GALLERY - 2, 4);
			}
		}
		for (int u = 66; u <= 81; u++) {
			for (int z = -23; z <= 23; z++) {
				put(u, GALLERY - 1, z, paving(side * u + 3, z));
			}
		}
		// le mur du fond et sa rosace
		fill(82, 0, -22, X, 43, 22, this::wall);
		rose(0, 29, 9.6, (z, h, b) -> {
			put(82, h, z, b);
			put(83, h, z, full[b] ? b : dress.lamp);
			put(X, h, z, b);
		}, new byte[] { dress.glass[2], dress.glass[3], dress.glass[0], dress.glass[1], dress.glass[1], dress.glass[0] });
		for (int z = -18; z <= 18; z += 6) {
			if (z != 0) {
				lancetSide(z, 2, 6, glowWater, z);
				if (Math.abs(z) > 10) {
					lancetSide(z, GALLERY + 2, GALLERY + 5, AIR, z);
				}
			}
		}
		// la clôture entre le camp et l'église, en bas puis en haut
		for (int z = -49; z <= 49; z++) {
			int w = Math.abs(z);
			boolean low = Math.abs(w - 17) <= 1 || Math.abs(w - 30) <= 1 || Math.abs(w - 42) <= 1;
			boolean high = w <= 3 || w >= 40 && w <= 43;
			int door = w <= 3 ? 17 + (w == 3 ? 0 : 1) : 16;
			for (int u = 66; u <= 67; u++) {
				for (int h = 0; h <= (w < 24 ? 21 : TERRACE - 2); h++) {
					boolean open = h < GALLERY - 1 ? low && h < 4 : h >= GALLERY && high && h < door;
					boolean lace = h > GALLERY + 5 && w < 22 && w > 5 && Math.floorMod(z, 4) != 0 && h < 20;
					if (h != GALLERY - 1) {
						put(u, h, z, open ? AIR : lace ? u == 66 ? tint(z, h, 5) : AIR : h == 21 || h == GALLERY + 5 ? dress.rib : wall(side * u, h, z));
					}
				}
			}
			if (w < 24 && Math.floorMod(z, 4) == 0) {
				put(66, 22, z, dress.rib);
				put(66, 23, z, candles);
			}
		}
		for (int v = -1; v <= 1; v += 2) {
			for (int u = 68; u <= 81; u++) {
				boolean door = u >= 75 && u <= 77;
				fill(u, door ? GALLERY + 4 : GALLERY, v * 48, u, TERRACE - 2, v * 49, this::wall);
			}
			screen(36, 46, v);
		}
		// devant chaque porte, un retable qui coupe la vue
		screen(-7, 7, 1);
		// le grand escalier
		for (int i = 0; i < 12; i++) {
			int u = 53 + i;
			for (int z = -8; z <= 8; z++) {
				boolean edge = Math.abs(z) >= 7;
				fill(u, 0, z, u, edge ? i + 1 : i - 1, z, this::wall);
				if (!edge) {
					put(u, i, z, Math.abs(z) <= 1 ? i == 0 ? dress.slab : dress.cloth : step(dress.stair, EAST));
				}
			}
			if (i % 4 == 0) {
				for (int v = -1; v <= 1; v += 2) {
					put(u, i + 2, v * 7, dress.pier);
					put(u, i + 3, v * 7, dress.lamp);
				}
			}
		}
		fill(65, 0, -22, 65, GALLERY - 1, 22, (x, h, z) -> Math.abs(Math.abs(z) - 17) <= 1 && h < 4 ? AIR : wall(x, h, z));
		for (int z = -22; z <= 22; z++) {
			if (Math.abs(z) > 6) {
				rail(65, z);
			}
		}
	}

	/** Une cloison peinte dans le camp, de z0 à z1. */
	private void screen(int w0, int w1, int v) {
		for (int w = w0; w <= w1; w++) {
			int m = Math.min(w - w0, w1 - w);
			int top = GALLERY + 4 + Math.min(3, m);
			for (int h = GALLERY; h <= top; h++) {
				put(70, h, v * w, m == 0 || h == GALLERY || h == top ? dress.pier : h == GALLERY + 3 && m % 3 == 2 ? dress.lamp : m == 1 || h == top - 1 ? dress.trim : dress.cloth);
			}
		}
	}

	// ------------------------------------------------------------------ monter et descendre

	/** Un sol dont les pieds sont à {@code height}, au demi-bloc près : dalle ou bloc plein. */
	private void tread(int u, double height, int z, byte block, byte slab) {
		int half = (int) Math.round(height * 2);
		int h = Math.floorDiv(half, 2);
		put(u, h - 1, z, block);
		if ((half & 1) == 1) {
			put(u, h, z, slab);
		}
	}

	/** Un colimaçon : un tour tous les douze blocs, de h0 à h1. On entre et on sort du côté {@code door} (degrés). */
	private void spiral(int cu, int cz, int h0, int h1, double door) {
		for (int a = -5; a <= 5; a++) {
			for (int b = -5; b <= 5; b++) {
				double d = Math.hypot(a, b);
				if (d > 4.6) {
					continue;
				}
				for (int h = h0; h < h1 + 4; h++) {
					put(cu + a, h, cz + b, d < 1.3 ? h % 4 == 1 ? dress.lamp : dress.pier : h > REST ? AIR : water);
				}
				if (d < 1.3) {
					continue;
				}
				double turn = (Math.toDegrees(Math.atan2(b, a)) - door + 720) % 360 / 360;
				for (double h = h0 + turn * 12; h < h1 + 0.2; h += 12) {
					tread(cu + a, h, cz + b, d > 4 ? dress.rib : dress.pier, dress.slab);
				}
			}
		}
	}

	private void stairways() {
		for (int v = -1; v <= 1; v += 2) {
			// au coin de la croisée, un colimaçon ouvert
			int z = v * 30;
			int before = GALLERY - 1;
			spiral(30, z, 0, GALLERY, v * 90);
			for (int a = -5; a <= 5; a++) {
				for (int b = -5; b <= 5; b++) {
					double d = Math.hypot(a, b);
					if (d > 4.6 && d < 5.6 && b * v < 4) {
						rail(30 + a, z + b);
					}
				}
			}
			fill(29, before, z + v * 5, 31, before, z + v * 5, dress.rib);
			// un escalier droit entre la sacristie et le camp
			for (int i = 0; i < 12; i++) {
				int w = 37 - i;
				fill(79, 0, v * w, 81, GALLERY + 3, v * w, AIR);
				fill(79, 0, v * w, 81, i - 1, v * w, this::wall);
				fill(79, i, v * w, 81, i, v * w, step(dress.stair, v > 0 ? NORTH : SOUTH));
				rail(78, v * w);
			}
			fill(78, GALLERY, v * 38, 81, GALLERY, v * 38, bars);
		}
	}

	/** Un pont par-dessus le transept, d'une tribune à l'autre. */
	private void bridge() {
		for (int z = -23; z <= 23; z++) {
			double t = Math.abs(z) < 11 ? arch(z, 11) : arch(Math.abs(z) - 18, 5);
			int low = Math.abs(z) < 11 ? 6 + (int) Math.round(t * 4) : 8 + (int) Math.round(t * 2);
			for (int u = 40; u <= 44; u++) {
				boolean edge = u == 40 || u == 44;
				for (int h = Math.min(low, GALLERY - 2); h < GALLERY; h++) {
					put(u, h, z, h == GALLERY - 1 ? edge ? dress.rib : paving(side * u, z) : edge ? dress.rib : dress.web);
				}
				put(u, GALLERY, z, edge ? Math.floorMod(z, 6) == 0 ? dress.pier : bars : AIR);
				if (edge && Math.floorMod(z, 12) == 0) {
					put(u, GALLERY + 1, z, lantern);
				}
			}
		}
	}

	/** La tour du sud-est (et du sud-ouest), au sommet arraché, et la tourelle du nord : toutes deux de la crypte aux terrasses. */
	private void towers() {
		int cu = TOWER[0];
		int cz = TOWER[1];
		for (int u = cu - 7; u <= cu + 7; u++) {
			for (int z = cz - 7; z <= cz + 7; z++) {
				int a = Math.abs(u - cu);
				int b = Math.abs(z - cz);
				if (Math.hypot(a, b) <= 4.6) {
					continue;
				}
				int m = Math.max(a, b);
				double torn = 50 + 7 * noise(u, z, 4, 61) - (u - cu) * 0.9 + (z - cz) * 0.4;
				for (int h = CRYPT; h <= torn; h++) {
					boolean corner = a > 4 && b > 4;
					boolean light = h > 27 && h < 41 && Math.min(a, b) <= 2 && (h < 38 || Math.min(a, b) < 41 - h);
					if (h > TERRACE && m < 6 || h > TERRACE + 1 && m > 6 && !corner) {
						continue;
					}
					put(u, h, z, light ? AIR : corner && m == 7 || h == 42 || h == 26 ? dress.rib : wall(side * u, h, z));
				}
			}
		}
		spiral(cu, cz, CRYPT, TERRACE, -90);
		fill(cu - 6, 43, cz, cu + 6, 43, cz, beam);
		fill(cu, 43, cz - 6, cu, 43, cz + 6, beam);
		bell(cu, cz, 41, 3.4);
		int tu = TURRET[0];
		int tz = TURRET[1];
		for (int u = tu - 7; u <= tu + 7; u++) {
			for (int z = tz - 7; z <= tz + 7; z++) {
				double d = Math.hypot(u - tu, z - tz);
				if (d > 4.6 && d <= 6.2) {
					fill(u, CRYPT, z, u, TERRACE + 6, z, (x, h, k) -> h % 12 == 10 ? dress.rib : wall(x, h, k));
				}
			}
		}
		spiral(tu, tz, CRYPT, TERRACE, 180);
		cone(side * tu, tz, 6.8, TERRACE + 7, 14, (x, h, z) -> speck(x, h, z) < 0.15 ? roofWorn : roof);
		for (int h0 : new int[] { CRYPT, 0, GALLERY, TERRACE }) {
			byte in = h0 == CRYPT ? water : AIR;
			fill(cu - 1, h0, cz - 9, cu + 1, h0 + 3, cz - 4, in);
			fill(cu - 1, h0 - 1, cz - 9, cu + 1, h0 - 1, cz - 5, dress.rib);
			fill(tu - 7, h0, tz - 1, tu - 4, h0 + 3, tz + 1, in);
			fill(tu - 7, h0 - 1, tz - 1, tu - 5, h0 - 1, tz + 1, dress.rib);
		}
	}

	/** Contreforts dans le lac, arcs-boutants et pinacles au-dessus des toits bas. */
	private void buttresses() {
		for (int v = -1; v <= 1; v += 2) {
			for (int u : LINES_U) {
				for (int k = 1; k <= 5; k++) {
					fill(u - 1, -9, v * (65 + k), u + 1, 22 - k * 3, v * (65 + k), this::wall);
				}
				pinnacle(u, v * 65, TERRACE);
			}
			for (int w = 0; w <= 60; w += PITCH) {
				for (int k = 1; k <= 5; k++) {
					fill(X + k, -9, v * w - 1, X + k, (w <= 12 ? 34 : 22) - k * 3, v * w + 1, this::wall);
				}
				if (w > 12) {
					pinnacle(X, v * w, TERRACE);
				}
			}
			for (int w = 36; w <= 60; w += PITCH) {
				flyer(true, v * w, 11);
			}
			for (int u = 36; u <= 72; u += PITCH) {
				flyer(false, u, v * 12);
			}
			flyer(true, v * 24, 11);
			pinnacle(24, v * 24, TERRACE);
		}
	}

	private void pinnacle(int u, int z, int h) {
		fill(u - 1, h, z - 1, u + 1, h + 5, z + 1, this::wall);
		fill(u - 1, h + 6, z - 1, u + 1, h + 6, z + 1, dress.rib);
		fill(u, h + 7, z, u, h + 10, z, dress.pier);
		put(u, h + 11, z, dress.rib);
	}

	/** Un arc-boutant : de la ligne 24 jusqu'au haut mur. */
	private void flyer(boolean toNave, int at, int wall) {
		int v = Integer.signum(wall);
		int end = Math.abs(wall) + 2;
		for (int k = end; k <= 24; k++) {
			int top = 38 - (k - end) / 2;
			int low = top - 2 - (int) Math.round(Math.pow((k - end) / (24.0 - end), 2) * 5);
			for (int h = low; h <= top; h++) {
				byte b = h == top || h == low ? dress.rib : dress.pier;
				if (toNave) {
					put(k, h, at, b);
				} else {
					put(at, h, v * k, b);
				}
			}
		}
		if (toNave) {
			pinnacle(24, at, TERRACE);
		} else {
			pinnacle(at, v * 24, TERRACE);
		}
	}

	/** Les deux tribunes au bout de la nef : l'orgue au nord, la rosace au sud. */
	private void lofts() {
		for (int v = -1; v <= 1; v += 2) {
			int from = v < 0 ? 50 : 42;
			for (int s = -1; s <= 1; s += 2) {
				side = s;
				for (int w = v < 0 ? 48 : 36; w <= 48; w += PITCH) {
					int z0 = v * Math.max(w, from);
					int z1 = v * (w == 48 ? 62 : 48);
					vault(0, 10, 0, 10, z0, z1, v * (w + 6), 6, 4, 5, GALLERY - 1);
					vault(10, 23, 17, 6.4, z0, z1, v * (w + 6), 6, 4, 5, GALLERY - 1);
					put(0, 7, v * (w + 6), hung);
					put(0, 8, v * (w + 6), chain);
					put(17, 7, v * (w + 6), hung);
					put(17, 8, v * (w + 6), chain);
				}
				for (int u = 0; u <= 23; u++) {
					for (int w = from; w <= 62; w++) {
						if (empty(u, GALLERY, v * w) || see(u, GALLERY, v * w) == bars) {
							put(u, GALLERY - 1, v * w, paving(side * u + 3, v * w));
							if (u == 23) {
								put(u, GALLERY, v * w, AIR);
							}
						}
					}
					put(u, GALLERY - 1, v * from, dress.rib);
					rail(u, v * from);
				}
				for (int w = 48; w <= 60; w += PITCH) {
					pillar(10, v * w, 0, 29, 18);
				}
			}
			side = 1;
		}
	}

	// ------------------------------------------------------------------ les cryptes

	/** Une salle noyée, creusée et voûtée. Le milieu de chaque voûte est donné par les lignes de colonnes. */
	private void sunk(int[] us, int[] zs, boolean columns) {
		fill(us[0], CRYPT, zs[0], us[us.length - 1], REST, zs[zs.length - 1], water);
		for (int i = 1; i < us.length; i++) {
			for (int j = 1; j < zs.length; j++) {
				vault(us[i - 1], us[i], (us[i - 1] + us[i]) / 2.0, (us[i] - us[i - 1]) / 2.0 + 0.3, zs[j - 1], zs[j], (zs[j - 1] + zs[j]) / 2.0, Math.abs(zs[j] - zs[j - 1]) / 2.0 + 0.3, -7, 4,
					-2);
				if (columns) {
					put((us[i - 1] + us[i]) / 2, -4, (zs[j - 1] + zs[j]) / 2, glowWater);
				}
			}
		}
		if (columns) {
			for (int u : us) {
				for (int z : zs) {
					fill(u - 1, CRYPT, z - 1, u + 1, -4, z + 1, this::pier);
					for (int k = -1; k <= 1; k += 2) {
						put(u + k, -9, z, dress.lamp);
						put(u, -9, z + k, dress.lamp);
					}
				}
			}
		}
	}

	private void crypts() {
		sunk(new int[] { -20, -10, 0, 10, 20 }, new int[] { -20, -12, 0, 12, 20 }, true);
		fill(-1, CRYPT, -13, 1, REST, 13, water); // l'allée du milieu reste ouverte
		for (int v = -1; v <= 1; v += 2) {
			sunk(new int[] { -9, 9 }, new int[] { v * 20, v * 30, v * 40, v * 50 }, true);
			fill(-7, CRYPT, v * 19, 7, -5, v * 22, water);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			sunk(new int[] { 20, 30, 40, 50 }, new int[] { -9, 9 }, true);
			fill(19, CRYPT, -7, 22, -5, 7, water);
			// les passages et les deux grandes salles
			for (int v = -1; v <= 1; v += 2) {
				tunnel(9, v * 44, 37, v * 44);
				tunnel(46, v * 8, 46, v * (v < 0 ? 38 : 32));
			}
			sunk(new int[] { 36, 48, 60 }, new int[] { -60, -48, -36 }, true);
			sunk(new int[] { 36, 48, 60 }, new int[] { 30, 38, 48 }, true);
			tunnel(38, -44, 32, -44);
			tunnel(38, 44, 32, 44);
			fill(TOWER[0] - 1, CRYPT, 44, TOWER[0] + 1, CRYPT + 3, 50, water);
			fill(58, CRYPT, TURRET[1] - 1, 62, CRYPT + 3, TURRET[1] + 1, water);
		}
		turn(0);
		// quatre grands escaliers descendent de l'église dans l'eau
		for (int v = -1; v <= 1; v += 2) {
			descent(v, true);
			descent(v, false);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			tombs();
		}
		turn(0);
	}

	private void tunnel(int u0, int z0, int u1, int z1) {
		boolean along = z0 == z1;
		int n = along ? Math.abs(u1 - u0) : Math.abs(z1 - z0);
		for (int i = 0; i <= n; i++) {
			int u = along ? u0 + i * Integer.signum(u1 - u0) : u0;
			int z = along ? z0 : z0 + i * Integer.signum(z1 - z0);
			for (int t = -2; t <= 2; t++) {
				for (int h = CRYPT; h <= -7 + Math.round(arch(t, 3) * 3); h++) {
					put(along ? u : u + t, h, along ? z + t : z, water);
				}
			}
			if (i % 6 == 3) {
				for (int t = -3; t <= 3; t += 6) {
					put(along ? u : u + t, -9, along ? z + t : z, dress.lamp);
				}
				put(u, -5, z, glowWater);
			}
		}
	}

	/** L'escalier et le puits ouvert autour : dans la nef (le long de z) ou dans le transept. */
	private void descent(int v, boolean alongZ) {
		turn(alongZ ? 0 : v);
		for (int i = -1; i <= 13; i++) {
			int k = 27 + i;
			for (int t = -5; t <= 5; t++) {
				int x = alongZ ? t : v * k;
				int z = alongZ ? v * k : t;
				boolean stair = Math.abs(t) <= 2 && i >= 0 && i < 12;
				if (Math.abs(t) == 5 || i == -1 || i == 13) {
					set(x, -1, z, dress.rib);
					if (Math.abs(t) == 5 || i == 13 || Math.abs(t) > 2) {
						set(x, 0, z, Math.floorMod(i + t, 2) == 0 ? dress.pier : dress.rib);
						if (Math.abs(t) == 5 && Math.floorMod(i, 7) == 6) {
							set(x, 1, z, dress.lamp);
						}
					}
					continue;
				}
				box(x, CRYPT, z, x, REST, z, water);
				box(x, REST + 1, z, x, 0, z, AIR);
				if (stair) {
					box(x, CRYPT, z, x, -2 - i, z, this::wall);
					set(x, -1 - i, z, dress.stair[alongZ ? v > 0 ? NORTH : SOUTH : v > 0 ? WEST : EAST]);
				} else if (Math.abs(t) == 4 && i % 5 == 2) {
					box(x, CRYPT, z, x, CRYPT + 5, z, this::pier);
					set(x, CRYPT + 6, z, dress.lamp);
				}
			}
		}
	}

	/** Tombeaux, colonnes de bulles et statues noyées. */
	private void tombs() {
		int[][] at = { { 5, 46 }, { 5, -46 }, { 42, 34 }, { 42, 42 }, { 54, 34 }, { 36, 0 }, { 14, 6 }, { 14, -6 }, { 42, -42 }, { 54, -42 }, { 42, -54 } };
		for (int[] p : at) {
			for (int b = -2; b <= 2; b++) {
				for (int a = -1; a <= 1; a++) {
					put(p[0] + a, CRYPT, p[1] + b, darkPrism);
					put(p[0] + a, CRYPT + 1, p[1] + b, Math.abs(b) == 2 ? dress.lamp : dress.pier);
				}
				put(p[0], CRYPT + 2, p[1] + b, b == -2 ? gold : pale);
			}
		}
		for (int[] p : new int[][] { { 6, 38 }, { 6, -38 }, { 5, 18 }, { 5, -18 }, { 46, 6 }, { 24, 6 }, { 56, 42 }, { 38, -38 } }) {
			put(p[0], CRYPT - 1, p[1], soul);
			for (int h = CRYPT; h < REST; h++) {
				put(p[0], h, p[1], bubbles);
			}
			put(p[0], REST, p[1], dress.rib);
			put(p[0], REST + 1, p[1], dress.rib);
		}
	}

	// ------------------------------------------------------------------ le mobilier

	/** Une statue voilée qui porte une lampe. */
	private void statue(int u, int h, int z, byte stone) {
		fill(u - 1, h, z - 1, u + 1, h, z + 1, dress.rib);
		fill(u - 1, h + 1, z - 1, u + 1, h + 1, z + 1, stone);
		fill(u - 1, h + 2, z, u + 1, h + 3, z, stone);
		fill(u, h + 2, z - 1, u, h + 2, z + 1, stone);
		fill(u, h + 4, z, u, h + 5, z, stone);
		put(u - 1, h + 4, z, stone);
		put(u + 1, h + 4, z, stone);
		put(u - 1, h + 5, z, dress.lamp);
		put(u, h + 6, z, calcite);
		put(u, h + 7, z, gold);
	}

	/** Des bancs, tous tournés vers le chœur ; quelques-uns manquent. */
	private void pews(int u0, int u1, int z0, int z1, int h, int towards) {
		boolean rows = towards < WEST;
		for (int u = u0; u <= u1; u++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
				int k = rows ? z : u;
				int row = Math.floorDiv(k, 3);
				if (Math.floorMod(k, 3) == 1 && speck(row, 71, (rows ? u : z) / 3 + u0) > 0.22 && empty(u, h, z) && full[see(u, h - 1, z)]) {
					put(u, h, z, step(oakStair, towards ^ 1));
				}
			}
		}
	}

	private void shelves(int cu, int cz, int h) {
		for (int k = -3; k <= 3; k += 3) {
			fill(cu - 3, h, cz + k, cu + 3, h + 3, cz + k, (x, y, z) -> y == h + 3 || Math.floorMod(x, 3) == side * cu % 3 ? oak : speck(x, y, z) < 0.12 ? AIR : books);
			fill(cu - 3, h + 3, cz + k, cu + 3, h + 3, cz + k, oak);
		}
	}

	private void altar(int cu, int cz, int h, int back) {
		fill(cu - 3, h, cz - 1, cu + 3, h, cz + 1, dress.slab);
		fill(cu - 1, h, cz, cu + 1, h, cz, dress.pier);
		put(cu - 1, h + 1, cz, candles);
		put(cu + 1, h + 1, cz, candles);
		fill(cu - 2, h, cz + back, cu + 2, h + 4, cz + back, (x, y, z) -> y == h + 4 || Math.abs(Math.abs(x) - cu) == 2 ? dress.rib : y == h + 2 && Math.abs(x) == cu ? dress.lamp : dress.cloth);
	}

	/** Un éboulis où l'on grimpe. */
	private void rubble(int cu, int cz, int h, int r) {
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) {
				int top = (int) Math.round((r - Math.hypot(a, b)) * 0.8 + 0.9 * (speck(cu + a, 81, cz + b) - 0.5));
				for (int k = 0; k < top; k++) {
					if (empty(cu + a, h + k, cz + b)) {
						put(cu + a, h + k, cz + b, k == top - 1 && speck(a, k, b) < 0.3 ? moss : wall(cu + a, h + k, cz + b));
					}
				}
			}
		}
	}

	/** Un bassin à fleur de dalle, plein de coraux. */
	private void pool(int cu, int cz, double r) {
		int n = (int) Math.ceil(r) + 1;
		for (int a = -n; a <= n; a++) {
			for (int b = -n; b <= n; b++) {
				double d = Math.hypot(a, b);
				if (d > r + 1 || !empty(cu + a, 0, cz + b)) {
					continue;
				}
				double k = speck(cu + a, 83, cz + b);
				put(cu + a, -2, cz + b, d > r ? dress.wall : k < 0.12 ? sea : prism);
				put(cu + a, -1, cz + b, d > r ? dress.rib : k < 0.3 ? fans[(int) (k * 16)] : k < 0.4 ? pickles : k < 0.5 ? seagrass : water);
			}
		}
	}

	/** Un coquillage géant et sa perle. */
	private void shell(int cu, int cz, int h) {
		for (int a = -2; a <= 2; a++) {
			put(cu + a, h, cz, calcite);
			put(cu + a, h, cz + 1, Math.abs(a) < 2 ? pale : calcite);
			fill(cu + a, h + 1, cz + 2, cu + a, h + 3 - Math.abs(a) / 2, cz + 2, Math.floorMod(a, 2) == 0 ? calcite : pale);
			put(cu + a, h, cz + 2, calcite);
		}
		put(cu, h + 1, cz + 1, pearl);
	}

	/** Un isoloir de bois : une cachette, ouverte des deux côtés. */
	private void booth(int cu, int cz, int h) {
		fill(cu - 2, h, cz - 1, cu + 2, h + 4, cz + 1, oak);
		fill(cu - 1, h, cz - 1, cu + 1, h + 2, cz + 1, AIR);
		fill(cu - 1, h, cz, cu + 1, h, cz, oakSlab);
		put(cu, h + 3, cz, dress.lamp);
		fill(cu - 2, h + 5, cz, cu + 2, h + 5, cz, oakSlab);
	}

	/** De l'étoffe aux couleurs du camp, tendue sur une pile. */
	private void drape(int u, int z, int du, int dz, int top, int length) {
		for (int k = 0; k < length; k++) {
			for (int t = -1; t <= 1; t++) {
				int a = u + (du != 0 ? du * 2 : t);
				int b = z + (dz != 0 ? dz * 2 : t);
				if (empty(a, top - k, b) && !(k == length - 1 && t != 0)) {
					put(a, top - k, b, k == 0 || t == 0 && k % 4 == 2 ? dress.trim : dress.cloth);
				}
			}
		}
	}

	private void furnish() {
		// en bas : bancs, bassins, tombeaux, statues, isoloirs, éboulis
		for (int v = -1; v <= 1; v += 2) {
			pews(13, 20, v * 27, v * 40, 0, v > 0 ? NORTH : SOUTH);
			pews(27, 38, v * 15, v * 21, 0, WEST);
			pews(46, 51, v * 15, v * 21, 0, WEST);
			pews(3, 8, v * 44, v * 49, 0, v > 0 ? NORTH : SOUTH);
			booth(54, v * 30, 0);
			statue(42, 0, v * 28, dress.pier);
			pool(66, v * 30, 3);
			shell(30, v * 40, 0);
			pool(30, v * 52, 3.4);
			statue(77, 0, v * 56, dress.pier);
			shelves(75, v * 7, 0);
			drape(48, v * 12, 0, -v, 16, 9);
			drape(36, v * 12, 0, -v, 16, 9);
			drape(60, v * 12, 0, -v, 21, 7);
			drape(72, v * 12, 0, -v, 25, 9);
			for (int u : new int[] { 36, 48, 60 }) {
				drape(u, v * 24, 0, v, GALLERY + 3, 3);
			}
			// en haut : livres, autels, statues
			shelves(54, v * 30, GALLERY);
			statue(30, GALLERY, v * 44, dress.pier);
			altar(77, v * 57, GALLERY, v * 2);
			pews(26, 34, v * 50, v * 58, GALLERY, WEST);
			rubble(66, v * 41, 0, 4);
			booth(66, v * 28, GALLERY);
		}
		altar(42, 54, 0, 2);
		pews(38, 46, 39, 47, 0, SOUTH);
		pool(66, 54, 3.4);
		shelves(66, 54, GALLERY);
		statue(42, GALLERY, 56, dress.pier);
		rubble(30, -41, GALLERY, 0);
		// le puits du sud : l'eau de pluie des terrasses tombe jusqu'au dallage
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				double d = Math.hypot(a, b);
				if (d <= 3.6) {
					fill(42 + a, 6, 42 + b, 42 + a, GALLERY + 1, 42 + b, AIR);
				}
			}
		}
		for (int a = -5; a <= 5; a++) {
			for (int b = -5; b <= 5; b++) {
				double d = Math.hypot(a, b);
				if (d > 3.6 && d < 4.7) {
					rail(42 + a, 42 + b);
				}
			}
		}
		for (int a = -3; a <= 3; a++) {
			for (int b = -3; b <= 3; b++) {
				boolean in = Math.abs(a) <= 1 && Math.abs(b) <= 1;
				put(42 + a, TERRACE - 1, 42 + b, Math.max(Math.abs(a), Math.abs(b)) == 3 ? dress.rib : water);
				if (in) {
					fill(42 + a, 0, 42 + b, 42 + a, TERRACE - 2, 42 + b, fall);
				}
				put(42 + a, 0, 42 + b, in ? fall : AIR);
				put(42 + a, -1, 42 + b, Math.max(Math.abs(a), Math.abs(b)) == 3 ? dress.rib : water);
			}
		}
	}

	/** Le cloître du nord : un jardin noyé sous le ciel, son bassin ouvert sur les cryptes. */
	private void cloister() {
		for (int u = 38; u <= 58; u++) {
			for (int w = 38; w <= 58; w++) {
				int m = Math.max(Math.abs(u - 48), Math.abs(w - 48));
				double r = speck(u, 91, w);
				if (m <= 6) {
					fill(u, m >= 6 ? -1 : m == 5 ? -2 : REST + 1, -w, u, 0, -w, AIR);
					if (m >= 5) {
						fill(u, REST - (m == 5 ? 1 : 0), -w, u, m == 6 ? -2 : -3, -w, dress.rib);
					} else {
						fill(u, REST - 3, -w, u, REST, -w, water);
					}
				} else {
					put(u, -1, -w, m == 7 ? dress.rib : u == 48 || w == 48 ? dress.tileB : moss);
					if (m > 7 && u != 48 && w != 48 && r < 0.3) {
						put(u, 0, -w, r > 0.27 ? moss : carpet);
					}
				}
			}
		}
		// au milieu, la dame du lac
		fill(47, CRYPT, -49, 49, 0, -47, this::pier);
		statue(48, 1, -48, pale);
		for (int a : new int[] { 40, 56 }) {
			for (int b : new int[] { -40, -56 }) {
				fill(a, 0, b, a, 2, b, dress.pier);
				put(a, 3, b, dress.lamp);
			}
		}
		for (int[] p : new int[][] { { 40, -40 }, { 56, -40 }, { 40, -56 }, { 56, -56 } }) {
			put(p[0] + 1, 0, p[1], moss);
			put(p[0], 0, p[1] + 1, moss);
		}
		// sous les galeries du cloître, des arcs entre les piles
		for (int k = 37; k <= 59; k++) {
			int m = Math.floorMod(k, PITCH) - 6;
			for (int level : new int[] { 0, GALLERY }) {
				int open = level + 4 + (int) Math.round(arch(m, 5) * 5);
				for (int h = open; h < level + GALLERY; h++) {
					for (int[] p : new int[][] { { k, -36 }, { k, -60 }, { 36, -k }, { 60, -k } }) {
						put(p[0], h, p[1], h == open || h == level + GALLERY - 1 ? dress.rib : wall(side * p[0], h, p[1]));
					}
				}
			}
		}
	}

	/** Bannières, bancs et brasiers du camp. */
	private void campHall() {
		for (int v = -1; v <= 1; v += 2) {
			altar(77, v * 20, GALLERY, v * 2);
			for (int w = 26; w <= 46; w += 4) {
				fill(81, GALLERY + 1, v * w, 81, GALLERY + 7, v * w, (x, h, z) -> h == GALLERY + 7 || h == GALLERY + 3 ? dress.trim : dress.cloth);
			}
			fill(68, GALLERY, v * 22, 68, GALLERY + 1, v * 22, dress.pier);
			put(68, GALLERY + 2, v * 22, dress.lamp);
			fill(81, GALLERY, v * 9, 81, GALLERY + 5, v * 9, dress.pier);
			put(81, GALLERY + 6, v * 9, dress.lamp);
		}
		fill(81, GALLERY + 1, -5, 81, GALLERY + 5, 5, (x, h, z) -> Math.abs(z) == 5 || h == GALLERY + 5 ? dress.trim : Math.abs(z) + Math.abs(h - GALLERY - 3) == 2 ? dress.trim : dress.cloth);
	}

	/** Une grande vanne de cuivre : sa roue rouge et ses tuyaux, derrière l'endroit où se tenir. */
	private void valve(int u, int z, boolean north) {
		int back = north ? -3 : 5;
		int zz = z + back;
		for (int a = -3; a <= 3; a++) {
			for (int h = -3; h <= 3; h++) {
				double d = Math.hypot(a, h);
				if (d > 2.4 && d < 3.5 || d < 0.6 || (a == 0 || h == 0) && d < 3.4) {
					put(u + a, GALLERY + 3 + h, zz, d < 0.6 ? gold : d > 2.4 ? red : copper);
				}
			}
		}
		if (north) {
			fill(u, GALLERY + 3, zz - 1, u, GALLERY + 3, zz - 1, copper);
			fill(u, GALLERY - 1, zz - 1, u, GALLERY + 3, zz - 1, copper);
		} else {
			fill(u - 1, GALLERY, zz + 1, u + 1, GALLERY + 5, zz + 1, roof);
			fill(u - 4, GALLERY + 5, zz + 1, u + 4, GALLERY + 5, zz + 1, copper);
			fill(u - 4, GALLERY, zz + 1, u - 4, GALLERY + 5, zz + 1, copper);
			fill(u + 4, GALLERY, zz + 1, u + 4, GALLERY + 5, zz + 1, copper);
		}
	}

	/** L'orgue géant : des tuyaux en creux au milieu, pour que la loge voie la nef. */
	private void organ() {
		for (int s = -1; s <= 1; s += 2) {
			side = s;
			for (int u = 0; u <= 8; u++) {
				int g = (u + 1) / 2;
				int top = 21 + (int) Math.round(Math.pow(u / 8.0, 1.4) * 14) + (g % 2 == 0 ? 0 : 2);
				byte metal = g % 3 == 0 ? gold : g % 3 == 1 ? iron : copper;
				fill(u, GALLERY, -62, u, 17, -58, (x, h, z) -> h == 17 ? gold : z == -58 && h == 14 ? books : oak);
				fill(u, 18, -62, u, 26, -62, this::wall);
				for (int z = -61; z <= -59; z++) {
					int t = top - (z + 59) * 2 - (z == -59 ? 3 : 0);
					fill(u, 18, z, u, Math.min(t, 40), z, z == -59 || (u + z & 1) == 0 ? metal : roofWorn);
					if (z == -59) {
						put(u, 19, z, black);
						put(u, 20, z, gold);
					}
				}
			}
			for (int u = 13; u <= 21; u++) {
				int k = Math.abs(u - 17);
				fill(u, GALLERY, -62, u, GALLERY + 2, -61, oak);
				fill(u, GALLERY + 3, -62, u, 17 + k / 2 + (u & 1), -61, (u & 1) == 0 ? iron : copper);
				put(u, GALLERY + 4, -61, black);
			}
		}
		side = 1;
		// la console
		box(-2, GALLERY, -56, 2, GALLERY, -56, oak);
		box(-2, GALLERY + 1, -57, 2, GALLERY + 1, -57, oak);
		box(-2, GALLERY + 1, -56, 2, GALLERY + 1, -56, oakSlab);
		box(-1, GALLERY, -54, 1, GALLERY, -54, oakSlab);
		for (int s = -1; s <= 1; s += 2) {
			set(s * 2, GALLERY + 2, -57, candles);
			statue(s * 6, 0, -58, pale);
		}
		// sous l'orgue, le maître-autel
		box(-4, 0, -60, 4, 0, -56, brickSlab);
		box(-2, 0, -59, 2, 0, -58, paleBrick);
		box(-2, 1, -59, 2, 1, -59, gold);
		box(-1, 1, -58, 1, 1, -58, candles);
	}

	/** Une cloche pendue sous {@code top}. */
	private void bell(int u, int z, int top, double r) {
		int high = (int) Math.round(r * 2) - 1;
		for (int k = 0; k <= high; k++) {
			double now = k == high ? r : r * (0.55 + 0.3 * k / high);
			for (int a = -4; a <= 4; a++) {
				for (int b = -4; b <= 4; b++) {
					double d = Math.hypot(a, b);
					if (d <= now && (k < 1 || d > now - 1.1)) {
						put(u + a, top - k, z + b, k == high || k == 1 ? gold : side < 0 ? copper : roofWorn);
					}
				}
			}
		}
		fill(u, top + 1, z, u, top + 1, z, chain);
		fill(u, top - high, z, u, top - 1, z, chain);
	}

	/** Les cinq cloches de l'énigme pendent au-dessus de leur place, à des poutres qui ont tenu. */
	private void bells() {
		for (BlockPos p : BELLS) {
			int s = Integer.signum(p.getX());
			turn(s);
			int u = Math.abs(p.getX());
			if (s != 0) {
				fill(u, 25, -12, u, 25, 12, beam);
			} else {
				for (int h = 24; h < 44 && empty(0, h, p.getZ()); h++) {
					set(0, h, p.getZ(), chain);
				}
			}
			bell(u, p.getZ(), 23, 2.5);
			put(u, 24, p.getZ(), chain);
		}
		turn(0);
	}

	/** De grandes roues de lumière, pendues aux voûtes. */
	private void chandeliers() {
		for (int v = -1; v <= 1; v += 2) {
			wheel(0, v * 30, 21);
			for (int u : new int[] { 30, 54, 78 }) {
				turn(v);
				wheel(u, 0, u == 78 ? 24 : 21);
			}
			turn(0);
		}
	}

	private void wheel(int u, int z, int h) {
		int top = h + 1;
		while (top < 48 && empty(u, top, z) || see(u, top, z) == glow) {
			top++;
		}
		if (top >= 48) {
			return;
		}
		fill(u, h, z, u, top - 1, z, chain);
		for (int a = -4; a <= 4; a++) {
			for (int b = -4; b <= 4; b++) {
				double d = Math.hypot(a, b);
				if (d > 3.4 && d < 4.5) {
					put(u + a, h, z + b, beam);
					if ((a + b & 1) == 0) {
						put(u + a, h + 1, z + b, candles);
					}
					if (a == 0 || b == 0 || Math.abs(a) == 3 && Math.abs(b) == 3) {
						put(u + a, h - 1, z + b, hung);
					}
				} else if (a == 0 || b == 0) {
					put(u + a, h, z + b, d < 1 ? gold : beam);
				}
			}
		}
	}

	/** Le dallage du chœur : une rosace de pierre et de lumière, à la mesure des trois nefs. */
	private void coreFloor() {
		for (int x = -STAGE - 1; x <= STAGE + 1; x++) {
			for (int z = -STAGE - 1; z <= STAGE + 1; z++) {
				double d = Math.hypot(x, z);
				double turn = Math.toDegrees(Math.atan2(z, x)) + 360;
				double in = Math.abs(turn % 45 - 22.5);
				double r = speck(x, 95, z);
				byte b;
				if (d > 20.6) {
					continue;
				} else if (d > 19.4) {
					b = darkPrism;
				} else if (d > 16.5) {
					b = Math.abs(turn % 15 - 7.5) < 1.6 ? sea : r < 0.2 ? andesite : paleBrick;
				} else if (d > 15.3) {
					b = darkPrism;
				} else if (d < 1.5) {
					b = pearl;
				} else if (d < 3.4) {
					b = d < 2.5 ? darkPrism : gold;
				} else {
					double leaf = 22.5 * Math.sin(Math.PI * Math.clamp((d - 3) / 12.3, 0, 1));
					b = Math.abs(in - leaf) * d * 0.0175 < 0.5 ? darkPrism : in < leaf ? x < -2 ? redSand : x > 2 ? prismBrick : purpleStone(r) : r < 0.12 ? andesite : pale;
				}
				set(x, -1, z, b);
			}
		}
	}

	private byte purpleStone(double r) {
		return r < 0.5 ? andesite : slate;
	}

	// ------------------------------------------------------------------ la loge

	/** La loge des spectateurs : une chapelle haute derrière l'orgue, ouverte sur toute la longueur de la nef. */
	private void lodgeHall() {
		int f = LODGE;
		int z0 = LODGE_Z - 13;
		int z1 = LODGE_Z + 13;
		int w = 17;
		for (int x = -w - 1; x <= w + 1; x++) {
			for (int z = z0 - 1; z <= z1 + 1; z++) {
				base(x, z, bedrock);
				boolean shell = Math.abs(x) > w - 1 || z < z0 + 1 || z > z1;
				for (int h = -DEPTH; h <= f + 12; h++) {
					boolean room = h >= f && Math.abs(x) <= w && z >= z0 && z <= z1 + 1;
					set(x, h, z, room && !shell ? AIR : room ? paleBrick : wall(x, h, z));
				}
				int k = w + 1 - Math.abs(x);
				if (k >= 0) { // toit à deux pans
					set(x, f + 12 + k / 2, z, z == z0 - 1 || z == z1 + 1 ? wall(x, 40, z) : roof);
					box(x, f + 12, z, x, f + 11 + k / 2, z, wall(x, 40, z));
				}
			}
		}
		for (int z = z0; z <= z1; z++) {
			for (int x = 1 - w; x < w; x++) {
				set(x, f - 1, z, Math.abs(x) <= 1 ? purple : Math.abs(x) == 2 ? gold : (Math.floorDiv(x, 4) + Math.floorDiv(z, 4) & 1) == 0 ? pale : andesite);
				if (Math.floorMod(x, 8) == 4 && Math.floorMod(z, 6) == 0) {
					set(x, f + 5, z, glow);
				}
				double t = arch(x, w);
				int h = f + 5 + (int) Math.round(t * 6);
				box(x, h, z, x, f + 12, z, Math.floorMod(z - LODGE_Z, 6) == 0 || x == 0 ? brick : calcite);
				if (Math.floorMod(z - LODGE_Z, 6) == 0) {
					set(x, h - 1, z, brick);
				}
			}
		}
		// la grande baie, puis le conduit jusqu'à la nef
		for (int x = -7; x <= 7; x++) {
			int top = f + 4 + (int) Math.round(arch(x, 8.5) * 4);
			for (int z = z1; z <= 1 - Z + 3; z++) {
				int low = f - (int) Math.round(Math.max(0, z - z1 - 1) * 0.8);
				box(x, low - 4, z, x, top + 4, z, (a, h, b) -> air(a, h, b) || b < -Z ? paleBrick : KEEP);
				box(x, low, z, x, top, z, z == z1 + 1 ? clear : AIR);
				if (z == z1 + 1 && Math.floorMod(x, 5) == 0 && x != 0) {
					box(x, f, z, x, top, z, brick);
				}
			}
		}
		for (int z = z1 + 2; z < -Z + 1; z++) { // les joues du conduit
			for (int s = -1; s <= 1; s += 2) {
				box(s * 8, f - 9, z, s * 8, f + 11, z, paleBrick);
				if (z % 3 == 0) {
					set(s * 8, f + 2, z, pearl);
				}
			}
			box(-8, f + 10, z, 8, f + 11, z, roof);
		}
		for (int s = -1; s <= 1; s += 2) {
			turn(s);
			for (int u : new int[] { 12 }) {
				lancet(true, -1, u, -z1, -z1 - 1, -z1 - 1, f + 1, f + 4, 3, clear, 5);
				for (int a = -3; a <= 3; a++) {
					for (int h = f + 1; h < f + 9; h++) {
						if (see(u + a, h, z1 + 1) == clear) {
							put(u + a, h, z1 + 1, tint(a, h, 9));
						}
					}
				}
			}
			for (int z = LODGE_Z - 9; z <= LODGE_Z + 9; z += 6) {
				for (int h = f + 1; h <= f + 5; h++) {
					for (int t = -1; t <= 1; t++) {
						put(w, h, z + t, h == f + 5 && t != 0 ? dress.rib : tint(t, h, z));
						put(w + 1, h, z + t, h == f + 3 && t == 0 ? dress.lamp : AIR);
					}
				}
				if (z < LODGE_Z + 9) {
					fill(w - 1, f, z + 3, w - 1, f + 6, z + 3, dress.pier);
					put(w - 1, f + 3, z + 3, dress.lamp);
				}
			}
			for (int z = LODGE_Z - 6; z <= LODGE_Z - 2; z += 2) {
				fill(9, f, z, 14, f, z, step(oakStair, NORTH));
			}
			fill(10, f, LODGE_Z + 6, 13, f, LODGE_Z + 6, step(oakStair, NORTH));
			fill(7, f + 1, z0 + 1, 9, f + 7, z0 + 1, (x, h, z) -> h == f + 7 || h == f + 2 ? dress.trim : dress.cloth);
			fill(11, f, z0 + 1, 15, f + 3, z0 + 1, books);
			fill(11, f + 4, z0 + 1, 15, f + 4, z0 + 1, oakSlab);
			put(3, f, z0 + 2, dress.pier);
			put(3, f + 1, z0 + 2, candles);
			wheelSmall(9, LODGE_Z + 1, f + 6);
			// dehors, la tour de la loge : des baies aveugles éclairées et des contreforts
			for (int h = 13; h <= 25; h += 12) {
				for (int z = LODGE_Z - 9; z <= LODGE_Z + 9; z += 6) {
					for (int k = 0; k < 6; k++) {
						put(w + 1, h + k, z, dress.glass[k & 1]);
						put(w, h + k, z, dress.lamp);
					}
				}
			}
			for (int z = z0 - 1; z <= z1 + 1; z += 7) {
				for (int k = 1; k <= 3; k++) {
					fill(w + 1 + k, -9, z, w + 1 + k, 34 - k * 7, z, this::wall);
				}
			}
		}
		turn(0);
		rose(0, f + 6, 5.4, (a, h, b) -> set(a, h, z0, b), new byte[] { gYellow, gMagenta, gBlue, gCyan, gRed, gPurple });
		rose(0, f + 6, 5.4, (a, h, b) -> set(a, h, z0 - 1, full[b] ? b : pearl), new byte[] { gYellow, gMagenta, gBlue, gCyan, gRed, gPurple });
		shell(0, z0 + 2, f);
		box(0, f + 7, LODGE_Z, 0, f + 9, LODGE_Z, chain);
		set(0, f + 6, LODGE_Z, hung);
	}

	private void wheelSmall(int u, int z, int h) {
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				double d = Math.hypot(a, b);
				if (d > 1.6 && d < 2.5) {
					put(u + a, h, z + b, beam);
					put(u + a, h + 1, z + b, (a + b & 1) == 0 ? candles : AIR);
				} else if (a == 0 || b == 0) {
					put(u + a, h, z + b, beam);
				}
			}
		}
		for (int k = h + 1; k < h + 8 && empty(u, k, z); k++) {
			put(u, k, z, chain);
		}
	}

	// ------------------------------------------------------------------ finitions

	/** Coraux, algues et concombres de mer sur le fond des cryptes ; mousse et coraux blanchis sur le dallage. */
	private void reef() {
		for (int x = -X; x <= X; x++) {
			for (int z = 1 - Z; z < Z; z++) {
				double r = speck(x, 101, z);
				double clump = noise(x, z, 5, 102);
				if (get(x, CRYPT, z) == water && full[get(x, CRYPT - 1, z)] && get(x, CRYPT - 1, z) != soul) {
					int kind = (int) (noise(x, z, 11, 103) * 4.99);
					int free = 0;
					while (get(x, CRYPT + free, z) == water) {
						free++;
					}
					if (clump > 0.62 && r < 0.5 && free > 3) {
						int high = r < 0.12 ? 2 : r < 0.3 ? 1 : 0;
						box(x, CRYPT, z, x, CRYPT + high - 1, z, high == 0 ? KEEP : coral[kind]);
						set(x, CRYPT + high, z, fans[(kind + (r < 0.2 ? 1 : 0)) % 5]);
					} else if (clump < 0.3 && r < 0.3 && free > 5) {
						int top = 2 + (int) (speck(x, 104, z) * (free - 4));
						box(x, CRYPT, z, x, CRYPT + top - 1, z, kelp);
						set(x, CRYPT + top, z, kelpTip);
					} else if (r < 0.14) {
						set(x, CRYPT, z, seagrass);
					} else if (r > 0.965) {
						set(x, CRYPT, z, pickles);
					} else if (r > 0.93) {
						set(x, CRYPT - 1, z, sea);
					}
				}
				for (int h : new int[] { 0, GALLERY, TERRACE }) {
					if (air(x, h, z) && full[get(x, h - 1, z)] && !kept(x, h, z) && noise(x, z, 5, 105 + h) > 0.68 && speck(x, h, z) < 0.45) {
						set(x, h, z, h == 0 && speck(x, 107, z) < 0.6 ? bleachedFans[coralKind(x, z)] : carpet);
					}
				}
				if (nook(x, z) && noise(Math.abs(x), z, 5, 108) > 0.4) {
					set(x, 0, z, speck(Math.abs(x), 109, z) < 0.4 ? sponge : bleached[coralKind(x, z)]);
				}
			}
		}
	}

	/** Lequel des deux coraux pousse ici : le bleu en tubes ou le rose en cerveau, par grandes plaques. */
	private static int coralKind(int x, int z) {
		return noise(Math.abs(x), z, 9, 106) < 0.5 ? 0 : 1;
	}

	/** Un recoin des nefs, contre deux murs : la mer y a poussé ce qu'elle portait, et personne n'y passe. */
	private boolean nook(int x, int z) {
		if (get(x, 0, z) != AIR && get(x, 0, z) != carpet || !full[get(x, -1, z)] || !air(x, 1, z) || !air(x, 2, z) || kept(x, 0, z)) {
			return false;
		}
		int alongX = (stands(x - 1, z) ? 1 : 0) + (stands(x + 1, z) ? 1 : 0);
		int alongZ = (stands(x, z - 1) ? 1 : 0) + (stands(x, z + 1) ? 1 : 0);
		return alongX == 1 && alongZ == 1;
	}

	private boolean stands(int x, int z) {
		return full[get(x, 0, z)] && full[get(x, 1, z)] && full[get(x, 2, z)];
	}

	/**
	 * La mer est passée par là : des plaques de corail et d'éponge dans la pierre, du dallage à la marque des eaux, de moins en moins
	 * nombreuses en montant ; dans les cryptes, où le corail pousse déjà, seulement des éponges. On échange un bloc plein contre un
	 * bloc plein : ni les murs, ni les passages, ni les cachettes ne changent. Le sol du cœur reste net, pour lire les attaques.
	 */
	private void seabed() {
		boolean[] stone = new boolean[128];
		for (byte b : new byte[] { brick, mossy, cracked, andesite, paleBrick, slate, sand, redSand, mudBrick, mud, prismBrick, tuffBrick, tuff, prism, darkPrism, moss }) {
			stone[b] = true;
		}
		for (int x = 1 - X; x < X; x++) {
			int ax = Math.abs(x);
			for (int z = 2 - Z; z < Z - 1; z++) {
				boolean heart = Math.max(ax, Math.abs(z)) <= STAGE + 1;
				for (int h = CRYPT - 1; h < LAKE + 2; h++) {
					boolean crypt = h < -1;
					if (!stone[get(x, h, z)] || heart && h == -1 || !bare(x, h, z)) {
						continue;
					}
					double patch = noise(ax, h, z, 5, 110) - Math.max(h, 0) * 0.015;
					if (patch < 0.6 || speck(x, h, z) > (patch - 0.6) * 5 + 0.35) {
						continue;
					}
					if (noise(ax, h, z, 3, 111) > 0.6 && speck(ax, h + 40, z) < 0.65) { // l'accent : par touches, jamais une pile entière
						set(x, h, z, sponge);
					} else if (!crypt) {
						set(x, h, z, (soaked(x, h, z) ? coral : bleached)[coralKind(x, z)]);
					}
				}
			}
		}
	}

	/** Une face au moins de ce bloc se voit. */
	private boolean bare(int x, int h, int z) {
		return !full[get(x, h + 1, z)] || !full[get(x - 1, h, z)] || !full[get(x + 1, h, z)] || !full[get(x, h, z - 1)] || !full[get(x, h, z + 1)] || !full[get(x, h - 1, z)];
	}

	/** Touche l'eau même quand la marée est basse : le corail y reste vivant. */
	private boolean soaked(int x, int h, int z) {
		return wet(x - 1, h, z) || wet(x + 1, h, z) || wet(x, h, z - 1) || wet(x, h, z + 1) || wet(x, h + 1, z);
	}

	/** Un corail enfermé mourrait au premier choc : de la pierre à la place. Et les lumières invisibles tiennent toutes seules. */
	private void settleReef() {
		for (int x = -X; x <= X; x++) {
			for (int z = 1 - Z; z < Z; z++) {
				for (int h = CRYPT; h < UP; h++) {
					byte c = get(x, h, z);
					if (c >= coral[0] && c <= coral[4] && !soaked(x, h, z)) {
						set(x, h, z, prism);
					} else if (c == glow) {
						lights.add(feet(x, h, z));
					}
				}
			}
		}
	}

	@Override
	protected List<BlockPos> roots() {
		return lights;
	}

	private boolean wet(int x, int h, int z) {
		return !state(get(x, h, z)).getFluidState().isEmpty();
	}

	private boolean kept(int x, int h, int z) {
		if (Math.max(Math.abs(x), Math.abs(z)) <= STAGE + 1 && h < STAGE_HEIGHT || Math.hypot(Math.abs(x) - 76, z) < 6) {
			return true;
		}
		for (BlockPos p : spawns) {
			if (Math.abs(x - p.getX()) < 3 && Math.abs(z - p.getZ()) < 3) {
				return true;
			}
		}
		for (BlockPos p : VALVES) {
			if (Math.hypot(x - p.getX(), z - p.getZ()) < 4) {
				return true;
			}
		}
		return false;
	}

	/** Le cœur, les bases, les vannes et les points d'apparition restent libres, sur un sol plein. */
	private void clearPlaces() {
		box(-STAGE, 0, -STAGE, STAGE, STAGE_HEIGHT - 1, STAGE, (x, h, z) -> Math.abs(Math.abs(x) - 10) <= 1 && Math.abs(Math.abs(z) % PITCH) <= 1 ? KEEP
			: Math.abs(Math.abs(x) - 10) <= 1 && Math.abs(z) == 11 ? KEEP : AIR);
		List<BlockPos> free = new ArrayList<>(spawns);
		free.addAll(VALVES);
		for (BlockPos p : free) {
			int h = p.getY() - FLOOR;
			carve(p.getX() - 1, h, p.getZ() - 1, p.getX() + 1, h + 3, p.getZ() + 1);
			box(p.getX() - 1, h - 1, p.getZ() - 1, p.getX() + 1, h - 1, p.getZ() + 1, (x, k, z) -> full[get(x, k, z)] ? KEEP : andesite);
		}
		for (BlockPos p : VALVES) {
			disc(p.getX(), p.getZ(), 2.5, GALLERY, GALLERY + 3, (x, h, z) -> AIR);
		}
		for (int s = -1; s <= 1; s += 2) {
			disc(s * 76, 0, 4.4, GALLERY, GALLERY + 5, (x, h, z) -> AIR);
		}
	}

	/** Bouche les petits trous d'où l'on ne pourrait pas ressortir en sautant. */
	private void fillPits() {
		int[][] sides = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
		for (int h = 1; h < UP - 2; h++) {
			for (int x = 1 - X; x < X; x++) {
				for (int z = 2 - Z; z < Z - 1; z++) {
					if (!air(x, h, z) || !full[get(x, h - 1, z)] || !air(x, h + 1, z)) {
						continue;
					}
					List<int[]> pit = new ArrayList<>(List.of(new int[] { x, z }));
					boolean shut = true;
					for (int i = 0; i < pit.size() && shut; i++) {
						for (int[] s : sides) {
							int px = pit.get(i)[0] + s[0];
							int pz = pit.get(i)[1] + s[1];
							if (pit.stream().anyMatch(p -> p[0] == px && p[1] == pz)) {
								continue;
							}
							boolean low = full[get(px, h, pz)];
							boolean high = full[get(px, h + 1, pz)];
							if (high || low && (full[get(px, h + 2, pz)] || full[get(pit.get(i)[0], h + 2, pit.get(i)[1])])) {
								continue;
							}
							if (low || !air(px, h, pz) || !full[get(px, h - 1, pz)] || pit.size() > 8) {
								shut = false;
								break;
							}
							pit.add(new int[] { px, pz });
						}
					}
					if (shut) {
						for (int[] p : pit) {
							set(p[0], h, p[1], get(p[0], h - 1, p[1]));
						}
					}
				}
			}
		}
	}
}
