package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * La Citadelle assiégée : une forteresse qui barre un col. D'ouest en est : le camp des assiégeants, la tranchée, le fossé, le
 * grand rempart, la cour, le mur de la haute cour, puis le donjon. Des falaises ferment tout le tour.
 *
 * <p>Le premier camp part de l'ouest, le second de l'est ; ils sont à la même distance du milieu, et chacun a un mur à passer :
 * porte, brèche, tour de siège, échelles, sape et égout d'un côté ; grand escalier, éboulis, rampe et cave du donjon de l'autre.
 */
final class CitadelPlan extends ArenaCanvas {
	static final int FLOOR = 64;
	/** Zone de jeu : un rectangle aux coins ronds. */
	static final int X = 100;
	static final int Z = 78;
	private static final int CORNER = 34;
	private static final int DEPTH = 12;
	private static final int UP = 70;
	private static final int HX = 118;
	private static final int HZ = 112;

	/** Fond du fossé, chemin de ronde, haute cour, étage du donjon, toit du donjon (hauteur des pieds). */
	static final int MOAT = -6;
	static final int WALK = 14;
	static final int WARD = 8;
	static final int HALL = 16;
	static final int ROOF = 34;
	/** Rayon libre au milieu de la cour ; les abris sont juste autour. */
	static final int STAGE = 20;
	/** Milieu du donjon. */
	static final int KEEP_X = 66;
	/** Loge des officiers, dans la falaise nord. */
	private static final int LODGE = 27;
	private static final int LODGE_Z = -95;
	private static final int BREACH = 31;
	private static final int SLIDE = 39;

	/** Un engin de siège : son milieu, le sol, et le côté qu'il vise (1 : l'est). Deux par camp ; le raid s'en servira. */
	record Engine(int x, int h, int z, int aim, boolean fired) {
	}

	static final List<Engine> TREBUCHETS = List.of(new Engine(-68, 4, -44, 1, false), new Engine(-68, 4, 44, 1, true),
		new Engine(48, WARD, -48, -1, true), new Engine(52, WARD, 52, -1, false));

	// ------------------------------------------------------------------ palette

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte stone = add(Blocks.STONE);
	private final byte andesite = add(Blocks.ANDESITE);
	private final byte smooth = add(Blocks.POLISHED_ANDESITE);
	private final byte tuff = add(Blocks.TUFF);
	private final byte trim = add(Blocks.POLISHED_TUFF);
	private final byte tuffBrick = add(Blocks.TUFF_BRICKS);
	private final byte carved = add(Blocks.CHISELED_TUFF_BRICKS);
	private final byte brick = add(Blocks.STONE_BRICKS);
	private final byte cracked = add(Blocks.CRACKED_STONE_BRICKS);
	private final byte mossy = add(Blocks.MOSSY_STONE_BRICKS);
	private final byte cobble = add(Blocks.COBBLESTONE);
	private final byte mossyCobble = add(Blocks.MOSSY_COBBLESTONE);
	private final byte deep = add(Blocks.DEEPSLATE);
	private final byte deepCobble = add(Blocks.COBBLED_DEEPSLATE);
	private final byte deepBrick = add(Blocks.DEEPSLATE_BRICKS);
	private final byte slate = add(Blocks.DEEPSLATE_TILES);
	private final byte iron = add(Blocks.POLISHED_BLACKSTONE);
	private final byte warm = add(Blocks.DRIPSTONE_BLOCK);
	private final byte coarse = add(Blocks.COARSE_DIRT);
	private final byte packed = add(Blocks.PACKED_MUD);
	private final byte mud = add(Blocks.MUD);
	private final byte roots = add(Blocks.ROOTED_DIRT);
	private final byte moss = add(Blocks.MOSS_BLOCK);
	private final byte podzol = add(Blocks.PODZOL);
	private final byte snow = add(Blocks.SNOW_BLOCK);
	private final byte plaster = add(Blocks.CALCITE);
	private final byte[] brickStair = stairs(Blocks.STONE_BRICK_STAIRS);
	private final byte[] brickOver = stairsTop(Blocks.STONE_BRICK_STAIRS);
	private final byte[] slateStair = stairs(Blocks.DEEPSLATE_TILE_STAIRS);
	private final byte[] cobbleStair = stairs(Blocks.COBBLESTONE_STAIRS);
	private final byte[] woodStair = stairs(Blocks.SPRUCE_STAIRS);
	private final byte brickSlab = add(Blocks.STONE_BRICK_SLAB);
	private final byte slateSlab = add(Blocks.DEEPSLATE_TILE_SLAB);
	private final byte woodSlab = add(Blocks.SPRUCE_SLAB);
	private final byte woodOver = add(Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
	private final byte logY = add(Blocks.SPRUCE_LOG);
	private final byte logX = axis(Blocks.SPRUCE_LOG, Direction.Axis.X);
	private final byte logZ = axis(Blocks.SPRUCE_LOG, Direction.Axis.Z);
	private final byte bark = add(Blocks.SPRUCE_WOOD);
	private final byte beamY = add(Blocks.STRIPPED_DARK_OAK_LOG);
	private final byte beamX = axis(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X);
	private final byte beamZ = axis(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z);
	private final byte pale = add(Blocks.STRIPPED_SPRUCE_WOOD);
	private final byte plank = add(Blocks.SPRUCE_PLANKS);
	private final byte dark = add(Blocks.DARK_OAK_PLANKS);
	private final byte red = add(Blocks.WOOL.red());
	private final byte cream = add(Blocks.WOOL.white());
	private final byte blue = add(Blocks.WOOL.blue());
	private final byte yellow = add(Blocks.WOOL.yellow());
	private final byte hide = add(Blocks.WOOL.brown());
	private final byte[] redStair = stairs(Blocks.WOOL_STAIRS.red());
	private final byte[] creamStair = stairs(Blocks.WOOL_STAIRS.white());
	private final byte glow = add(Blocks.OCHRE_FROGLIGHT);
	private final byte ember = add(Blocks.SHROOMLIGHT);
	private final byte lantern = add(Blocks.LANTERN);
	private final byte hung = add(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	private final byte chain = add(Blocks.IRON_CHAIN);
	private final byte glass = add(Blocks.GLASS);
	private final byte blueGlass = add(Blocks.STAINED_GLASS.blue());
	private final byte redGlass = add(Blocks.STAINED_GLASS.red());
	private final byte gold = add(Blocks.GOLD_BLOCK);
	private final byte metal = add(Blocks.IRON_BLOCK);
	private final byte hay = add(Blocks.HAY_BLOCK);
	private final byte books = add(Blocks.BOOKSHELF);
	private final byte web = add(Blocks.COBWEB);
	private final byte ladderWest = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
	private final byte ladderSouth = add(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
	/** Gardées par la carte : elles ne tombent pas et ne se fanent pas. */
	private final byte leaves = add(Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	private final byte rail = fence(Blocks.SPRUCE_FENCE);

	private final List<BlockPos> spawns;

	CitadelPlan() {
		super(FLOOR, DEPTH, UP, HX, HZ);
		List<BlockPos> out = new ArrayList<>();
		// ouest : le camp ; est : la haute cour. Les deux listes se répondent.
		for (int[] p : new int[][] { { -88, 6 }, { -88, -6 }, { -80, -34 }, { -80, 34 }, { -73, -11 }, { -73, 13 }, { -92, -10 }, { -92, 10 }, { -64, -24 }, { -64, 24 } }) {
			out.add(feet(p[0], ground(p[0], p[1]), p[1]));
		}
		for (int[] p : new int[][] { { 88, 7 }, { 88, -7 }, { 82, -34 }, { 80, 38 }, { 44, -22 }, { 44, 22 }, { 86, -22 }, { 87, 19 }, { 58, -28 }, { 58, 26 } }) {
			out.add(feet(p[0], WARD, p[1]));
		}
		spawns = List.copyOf(out);
	}

	private byte axis(Block block, Direction.Axis axis) {
		return add(block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
	}

	// ------------------------------------------------------------------ jouer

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

	/** Où le raid pose son boss : le milieu de la cour, plat et dégagé sur {@link #STAGE} blocs de rayon. */
	@Override
	public BlockPos stage() {
		return center();
	}

	@Override
	public BlockPos base(int team) {
		return team == 1 ? feet(-88, 0, 0) : feet(88, WARD, 0);
	}

	@Override
	public double outside(double x, double z) {
		return edge(x, z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Distance au bord de la zone de jeu, négative dedans. */
	private static double edge(double x, double z) {
		double qx = Math.abs(x) - (X - CORNER);
		double qz = Math.abs(z) - (Z - CORNER);
		return Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) + Math.min(Math.max(qx, qz), 0) - CORNER;
	}

	// ------------------------------------------------------------------ dessin

	@Override
	protected void draw() {
		terrain();
		cliffs();
		roads();
		curtain();
		towers();
		gatehouse();
		breach();
		courtyard();
		chapel();
		yard();
		wardWall();
		keep();
		ward();
		tunnels();
		trenches();
		siegeTower();
		camp();
		TREBUCHETS.forEach(this::trebuchet);
		lodgeHall();
		trees();
		clutter();
		clear();
	}

	/** Hauteur des pieds sur le sol naturel (avant les tranchées). */
	private static int ground(int x, int z) {
		if (x >= 32) {
			return WARD;
		}
		if (x >= -37) {
			return 0;
		}
		if (x > -51) {
			return Math.max(MOAT, -(x + 50));
		}
		double g = 2.6 * noise(x, z, 17, 5) - 0.3;
		double road = Math.clamp((Math.abs(z) - 9) / 7.0, 0, 1);
		double lip = Math.clamp((-54 - x) / 6.0, 0, 1);
		g = Math.max(0, g) * road * lip;
		for (Engine e : TREBUCHETS.subList(0, 2)) {
			g = Math.max(g, Math.min(4, 4 - (Math.hypot(x - e.x, z - e.z) - 9) / 2.0));
		}
		for (int side = -1; side <= 1; side += 2) { // deux buttes au fond du camp
			g = Math.max(g, 8 - Math.max(0, Math.hypot(x + 80, z - side * 58) - 5) / 1.8);
		}
		return (int) Math.floor(g);
	}

	private void terrain() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = edge(x, z);
				if (s > 10) {
					continue;
				}
				base(x, z, bedrock);
				int g = ground(x, z);
				for (int h = -DEPTH; h < g; h++) {
					set(x, h, z, h == g - 1 ? soil(x, z) : h > g - 4 ? noise(x, h, z, 5, 3) < 0.5 ? coarse : packed : rock(x, h, z));
				}
			}
		}
	}

	private byte soil(int x, int z) {
		double n = noise(x, z, 9, 11) + (speck(x, 1, z) - 0.5) * 0.35;
		if (x > -51 && x < -37) {
			return n < 0.55 ? mud : n < 0.75 ? packed : roots;
		}
		if (x <= -51) {
			double m = noise(x, z, 24, 12);
			return n < 0.3 ? packed : n < 0.52 ? coarse : m > 0.45 && n > 0.66 ? speck(x, 9, z) < 0.7 ? moss : roots : n < 0.75 ? roots : coarse;
		}
		return n < 0.42 ? cobble : n < 0.52 ? mossyCobble : n < 0.7 ? andesite : n < 0.86 ? tuff : coarse;
	}

	/** Couches de roche, un peu penchées. */
	private byte rock(int x, int h, int z) {
		double band = h + 0.12 * x + 5 * noise(x, z, 16, 21) + (speck(x, h, z) - 0.5) * 1.6;
		int k = Math.floorMod((int) Math.floor(band), 17);
		if (h < -6) {
			return k < 9 ? deep : deepCobble;
		}
		return k < 5 ? stone : k < 8 ? andesite : k < 10 ? tuff : k < 13 ? stone : k < 15 ? warm : andesite;
	}

	private static double peak(int x, int z) {
		double p = 23 + 25 * noise(x, z, 22, 31) + 6 * noise(x, z, 7, 32);
		p += Math.clamp(x / 12.0, -7, 6);
		return p;
	}

	private void cliffs() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				double s = edge(x, z);
				if (s < -11) {
					continue;
				}
				double rough = 6 * noise(x, z, 13, 41);
				boolean loggia = Math.abs(x) <= 34 && z < 0;
				double bump = loggia ? Math.clamp((34 - Math.abs(x) + 6 * noise(x, z, 8, 45) - 3) / 12.0, 0, 1) : 0;
				double end = 15 + 4 * noise(x, z, 9, 42);
				end += (32 - end) * bump;
				if (loggia) {
					base(x, z, bedrock);
				}
				int g = s > -1 ? x >= 32 ? WARD : 0 : ground(x, z);
				double p = peak(x, z);
				if (loggia) {
					p += (Math.max(p, 33 + 7 * noise(x, z, 8, 46)) - p) * bump;
					if (z > LODGE_Z + 10) { // la vue reste dégagée
						double low = 20 - (z + 84) * 0.5 + 2 * noise(x, z, 5, 47);
						p = Math.min(p, low + Math.max(0, Math.abs(x) - 21) * 2.5);
					}
				}
				int topH = -99;
				for (int h = -DEPTH; h < UP; h++) {
					double wobble = (noise(x, h, z, 6, 43) - 0.5) * 5;
					double t = s + 9 - rough + wobble;
					double rise = g + 7 + 4.5 * Math.floor(Math.max(0, t) / 1.6);
					boolean in = t > 0 && h < Math.min(rise, p) && s + wobble * 0.6 < end - Math.max(0, h - 12) * 0.12 && (loggia || h > -DEPTH - 1 + Math.max(0, s - 8 + wobble) * 1.5);
					if (in) {
						set(x, h, z, rock(x, h, z));
						topH = h;
					}
				}
				if (topH > 3 && s > -9) { // neige sur les sommets, mousse sur les replats
					double n = noise(x, z, 6, 44);
					if (topH > 35 + n * 9) {
						set(x, topH, z, snow);
						if (topH > 41) {
							set(x, topH - 1, z, snow);
						}
					} else if (n > 0.52) {
						set(x, topH, z, n > 0.7 ? moss : roots);
					}
				}
			}
		}
	}

	private void roads() {
		for (int x = -96; x <= 23; x++) {
			for (int z = -5; z <= 5; z++) {
				int a = Math.abs(z);
				if (x > -51 && x < -37 || a == 5 && speck(x, 2, z) < 0.5) {
					continue;
				}
				double n = noise(x, z, 4, 51) + (speck(x, 3, z) - 0.5) * 0.4;
				byte b = x < -51 ? n < 0.45 ? packed : n < 0.8 ? coarse : cobble : a == 4 ? smooth : a > 4 ? cobble : n < 0.5 ? brick : n < 0.75 ? andesite : cracked;
				if (!air(x, -1, z)) {
					set(x, -1, z, b);
				}
			}
		}
	}

	// ------------------------------------------------------------------ maçonnerie

	/** Grand appareil : assises, reprises en taches, bas humide. */
	private byte masonry(int x, int h, int z) {
		double n = noise(x, h * 1.5, z, 7, 61);
		double r = speck(x, h, z);
		if (h < 1 + 3 * noise(x, z, 6, 62)) {
			return r < 0.35 ? mossy : r < 0.6 ? mossyCobble : r < 0.85 ? deepBrick : brick;
		}
		if (n > 0.68) {
			return r < 0.6 ? tuffBrick : r < 0.85 ? tuff : brick;
		}
		if (n < 0.3) {
			return r < 0.5 ? andesite : r < 0.8 ? cracked : brick;
		}
		return r < 0.08 ? cracked : r < 0.14 ? andesite : brick;
	}

	private byte darkMasonry(int x, int h, int z) {
		double r = speck(x, h, z);
		return r < 0.45 ? deepBrick : r < 0.75 ? deepCobble : r < 0.9 ? tuffBrick : tuff;
	}

	private byte rubble(int x, int h, int z) {
		double r = speck(x, h, z);
		double n = noise(x, h, z, 4, 63);
		return n < 0.4 ? r < 0.6 ? cobble : cracked : n < 0.6 ? r < 0.5 ? brick : tuffBrick : r < 0.4 ? andesite : r < 0.8 ? cobble : mossyCobble;
	}

	private byte paving(int x, int h, int z) {
		double r = speck(x, h, z);
		double n = noise(x, z, 8, 64);
		return n < 0.33 ? r < 0.7 ? andesite : cobble : n < 0.62 ? r < 0.75 ? brick : cracked : n < 0.8 ? r < 0.6 ? tuffBrick : brick : r < 0.6 ? mossy : cobble;
	}

	private byte roofing(int x, int h, int z) {
		double n = noise(x, h, z, 4, 65);
		return n < 0.72 ? slate : n < 0.84 ? deepBrick : deepCobble;
	}

	/** Fente de tir : renfoncement sombre dans une face tournée vers x. */
	private void slit(int x, int h, int z) {
		box(x, h, z, x, h + 2, z, iron);
	}

	/** Bannière large de 3 (sur z), pointue en bas, accrochée devant une face tournée vers x. */
	private void bannerX(int x, int top, int z, int length, byte cloth, byte crest) {
		for (int dz = -1; dz <= 1; dz++) {
			int end = top - length + (dz == 0 ? 0 : 1);
			for (int h = end; h <= top; h++) {
				boolean mark = blazon(h - top + length / 2, dz, crest);
				set(x, h, z + dz, h == top ? dark : mark ? crest : cloth);
			}
		}
	}

	/** Dessin des étendards : deux chevrons pour la citadelle, un damier pour les assiégeants. */
	private boolean blazon(int up, int across, byte crest) {
		int a = Math.abs(across);
		return crest == yellow ? up == 1 - a || up == 4 - a || up == -2 - a : up >= -2 && up <= 2 && (up + across & 1) == 0;
	}

	private void bannerZ(int x, int top, int z, int length, byte cloth, byte crest) {
		for (int dx = -1; dx <= 1; dx++) {
			int end = top - length + (dx == 0 ? 0 : 1);
			for (int h = end; h <= top; h++) {
				boolean mark = blazon(h - top + length / 2, dx, crest);
				set(x + dx, h, z, h == top ? dark : mark ? crest : cloth);
			}
		}
	}

	/** Mât et drapeau qui flotte vers l'est (le vent du soir). */
	private void flag(int x, int h, int z, int high, int length, byte cloth, byte crest) {
		box(x, h, z, x, h + high, z, rail);
		set(x, h + high + 1, z, gold);
		for (int i = 1; i <= length; i++) {
			int wave = i % 4 == 2 || i % 4 == 3 ? 1 : 0;
			int cut = i == length ? 1 : 0;
			for (int k = cut; k < 3; k++) {
				set(x + i, h + high - k, z + wave, crest == yellow ? k == 1 && i % 3 != 0 || i == 1 ? crest : cloth : (i / 2 + k & 1) == 0 ? crest : cloth);
			}
		}
	}

	private void brazier(int x, int h, int z) {
		set(x, h, z, iron);
		set(x, h + 1, z, ember);
	}

	/** Colonne de pierre qui porte une lanterne. */
	private void lampPost(int x, int h, int z) {
		set(x, h, z, carved);
		set(x, h + 1, z, rail);
		set(x, h + 2, z, rail);
		set(x, h + 3, z, lantern);
	}

	// ------------------------------------------------------------------ le grand rempart

	private void curtain() {
		for (int z = -77; z <= 77; z++) {
			int bay = Math.floorMod(z + 6, 12);
			box(-37, -DEPTH, z, -29, WALK - 1, z, this::masonry);
			box(-38, -DEPTH, z, -38, -1, z, this::darkMasonry);
			box(-39, -DEPTH, z, -39, MOAT + 1, z, this::darkMasonry);
			set(-39, MOAT + 2, z, cobbleStair[EAST]);
			set(-38, 0, z, brickStair[EAST]);
			box(-37, 6, z, -37, 6, z, trim);
			if (bay <= 1) { // contreforts
				box(-38, 0, z, -38, 8, z, this::darkMasonry);
				set(-38, 9, z, brickStair[EAST]);
			} else if (bay == 7) {
				slit(-37, 8, z);
				slit(-37, 2, z);
			}
			// mâchicoulis et créneaux
			set(-38, 11, z, (z & 1) == 0 ? brickOver[EAST] : AIR);
			set(-38, 12, z, (z & 1) == 0 ? trim : brickOver[EAST]);
			box(-38, 13, z, -38, 14, z, this::masonry);
			if (Math.floorMod(z, 4) < 2) {
				set(-38, 15, z, brick);
				set(-38, 16, z, brickSlab);
			}
			// chemin de ronde : dalles et madriers
			for (int x = -37; x <= -30; x++) {
				set(x, WALK - 1, z, x == -37 || x == -30 ? trim : noise(x, z, 5, 71) > 0.6 ? plank : paving(x, 0, z));
			}
			set(-29, WALK - 1, z, trim);
			set(-29, WALK, z, Math.floorMod(z, 6) == 0 ? brick : rail);
			if (Math.floorMod(z, 6) == 0) {
				set(-29, WALK + 1, z, Math.floorMod(z, 18) == 0 ? lantern : brickSlab);
			}
			// face de la cour : arcades aveugles
			int l = Math.abs(bay - 7);
			int arch = l <= 3 ? l == 3 ? 6 : l == 2 ? 7 : 8 : 0;
			for (int h = 0; h < arch; h++) {
				set(-29, h, z, AIR);
				set(-30, h, z, h == arch - 1 && l == 0 ? glow : darkMasonry(-30, h, z));
			}
			if (l == 4) {
				box(-28, 0, z, -28, 9, z, this::masonry);
				set(-28, 10, z, brickStair[WEST]);
			}
			set(-28, 12, z, brickOver[WEST]);
		}
		// hourds : galeries de bois en saillie
		for (int[] r : new int[][] { { -68, -56 }, { 56, 68 } }) {
			box(-40, 13, r[0], -39, 13, r[1], beamX);
			box(-40, 14, r[0], -39, 16, r[1], (x, h, z) -> x == -39 ? plank : h == 15 && Math.floorMod(z, 3) == 1 ? iron : Math.floorMod(z, 4) == 0 ? beamY : dark);
			box(-41, 17, r[0] - 1, -41, 17, r[1] + 1, slateStair[EAST]);
			box(-40, 18, r[0] - 1, -40, 18, r[1] + 1, slateStair[EAST]);
			box(-40, 17, r[0] - 1, -39, 17, r[1] + 1, slate);
			box(-39, 18, r[0] - 1, -39, 19, r[1] + 1, slate);
			for (int z = r[0]; z <= r[1]; z += 4) {
				line(-39, 12, z, -38, 10, z, 0, beamY);
			}
			// le toit tient sur des poteaux et couvre le chemin de ronde
			for (int z = r[0]; z <= r[1]; z += 4) {
				box(-37, WALK, z, -37, 18, z, beamY);
				box(-30, WALK, z, -30, 18, z, beamY);
			}
			for (int k = 0; k < 5; k++) {
				box(-38 + k, 19 + k, r[0] - 1, -38 + k, 19 + k, r[1] + 1, slateStair[EAST]);
				box(-29 - k, 19 + k, r[0] - 1, -29 - k, 19 + k, r[1] + 1, slateStair[WEST]);
				box(-37 + k, 19 + k, r[0], -30 - k, 19 + k, r[0], plank);
				box(-37 + k, 19 + k, r[1], -30 - k, 19 + k, r[1], plank);
			}
			for (int z = r[0]; z <= r[1]; z += 4) {
				box(-37, 18, z, -30, 18, z, beamX);
				set(-33, 17, z, z % 8 == 0 ? hung : AIR);
			}
		}
		// escaliers de la cour au chemin de ronde
		flight(-28, -26, -20, -1);
		flight(-28, -26, 44, 1);
		// échelles d'assaut, du fond du fossé aux créneaux
		for (int z : new int[] { -53, 64, -23 }) {
			for (int dz = 0; dz <= 1; dz++) {
				box(-39, MOAT, z + dz, -39, WALK, z + dz, AIR);
				box(-38, MOAT, z + dz, -38, WALK - 1, z + dz, this::masonry);
				box(-39, MOAT, z + dz, -39, WALK, z + dz, ladderWest);
				set(-38, WALK, z + dz, brick);
				carve(-38, WALK + 1, z + dz, -38, WALK + 3, z + dz);
			}
			carve(-40, WALK + 1, z, -39, WALK + 3, z + 1);
		}
	}

	/** Escalier le long du rempart : part de {@code z} au sol et monte vers {@code way} jusqu'au chemin de ronde. */
	private void flight(int x0, int x1, int z, int way) {
		for (int k = 0; k < WALK; k++) {
			int at = z + k * way;
			box(x0, 0, at, x1, k, at, this::masonry);
			box(x0, k, at, x1 - 1, k, at, brickStair[way > 0 ? SOUTH : NORTH]);
			carve(x0, k + 1, at, x1, WALK + 4, at);
			set(x1, k + 1, at, rail);
			if (k % 5 == 2) {
				set(x1, k + 1, at, brick);
				set(x1, k + 2, at, lantern);
			}
		}
		int a = z + WALK * way;
		int b = a + 3 * way;
		box(x0, 0, a, x1, WALK - 1, b, this::masonry);
		box(x0 + 1, 0, a + way, x1, 5, b - way, AIR);
		carve(x0 - 1, WALK, a, x1, WALK + 4, b);
		box(x1, WALK, a, x1, WALK, b, rail);
		box(x0, WALK, b, x1, WALK, b, rail);
	}

	/** Les deux grosses tours rondes : au nord avec son toit, au sud à ciel ouvert. */
	private void towers() {
		for (int cz : new int[] { -46, 46 }) {
			int cx = -35;
			disc(cx, cz, 10.2, -DEPTH, -3, this::darkMasonry);
			disc(cx, cz, 9.3, -2, 0, this::darkMasonry);
			disc(cx, cz, 8.4, -DEPTH, 20, this::masonry);
			tube(cx, cz, 7.9, 8.9, 6, 6, (x, h, z) -> trim);
			disc(cx, cz, 9.3, 18, 20, (x, h, z) -> h == 18 && (x + z & 1) == 0 ? air(x, h, z) ? AIR : masonry(x, h, z) : h == 20 ? trim : masonry(x, h, z));
			disc(cx, cz, 6, WALK, 19, (x, h, z) -> AIR);
			disc(cx, cz, 6, WALK - 1, WALK - 1, (x, h, z) -> (x + z) % 5 == 0 ? smooth : paving(x, h, z));
			carve(-36, WALK, cz - 10, -32, WALK + 3, cz + 10);
			carve(-35, WALK + 4, cz - 10, -33, WALK + 4, cz + 10);
			for (int i = 0; i < 10; i++) { // fentes éclairées
				double a = Math.PI * 2 * i / 10 + 0.3;
				int x = (int) Math.round(cx + Math.cos(a) * 8.3);
				int z = (int) Math.round(cz + Math.sin(a) * 8.3);
				if (x < -37 || x > -31) {
					box(x, 9, z, x, 11, z, iron);
					if (Math.abs(z - cz) > 2 || x > -30) {
						box(x, 15, z, x, 16, z, iron);
					}
				}
			}
			disc(cx, cz, 9.3, 21, 21, (x, h, z) -> Math.hypot(x + 35, z - cz) > 8.2 ? brick : KEEP);
			disc(cx, cz, 9.3, 22, 23, (x, h, z) -> Math.hypot(x + 35, z - cz) > 8.2 && Math.floorMod((int) Math.round(Math.atan2(z - cz, x + 35) * 9.3), 4) < 2
				? h == 22 ? brick : brickSlab : KEEP);
			// échelle intérieure jusqu'à la plate-forme
			box(-29, WALK, cz, -29, 20, cz, this::masonry);
			box(-30, WALK, cz, -30, 20, cz, ladderWest);
			carve(-31, 21, cz - 1, -29, 22, cz + 1);
			box(-37, 19, cz, -33, 19, cz, beamX);
			set(-35, 18, cz, hung);
			bannerX(-45, 17, cz, 9, blue, yellow);
			box(-44, 17, cz - 1, -44, 17, cz + 1, dark);
		}
		int cz = -46;
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 4 * i + 0.39;
			int x = (int) Math.round(-35 + Math.cos(a) * 8);
			int z = (int) Math.round(cz + Math.sin(a) * 8);
			box(x, 21, z, x, 25, z, beamY);
		}
		tube(-35, cz, 7.2, 8.8, 25, 25, (x, h, z) -> beamX);
		cone(-35, cz, 10.4, 26, 17, this::roofing);
		box(-35, 40, cz, -35, 44, cz, beamY);
		flag(-35, 44, cz, 7, 6, blue, yellow);
		// au sud : baliste sur la plate-forme, mât
		ballista(-36, 21, 49);
		flag(-31, 21, 51, 12, 6, blue, yellow);
	}

	private void ballista(int x, int h, int z) {
		box(x - 1, h, z, x + 2, h, z, beamX);
		box(x, h, z - 1, x, h, z + 1, beamZ);
		set(x, h + 1, z, bark);
		box(x - 3, h + 2, z, x + 3, h + 2, z, beamX);
		line(x - 2, h + 2, z, x, h + 2, z - 4, 0, dark);
		line(x - 2, h + 2, z, x, h + 2, z + 4, 0, dark);
		set(x - 4, h + 2, z, metal);
	}

	// ------------------------------------------------------------------ la porte

	private void gatehouse() {
		box(-41, -DEPTH, -17, -27, 21, 17, this::masonry);
		box(-42, MOAT - 1, -17, -42, -1, 17, this::darkMasonry);
		for (int z = -17; z <= 17; z++) { // cordons et corniche
			set(-26, 13, z, (z & 1) == 0 ? brickOver[WEST] : AIR);
			set(-26, 21, z, trim);
			set(-26, 20, z, brickOver[WEST]);
			set(-27, 6, z, trim);
		}
		for (int cz : new int[] { -12, 12 }) {
			boolean whole = cz < 0;
			disc(-42, cz, 8.6, -DEPTH, -2, this::darkMasonry);
			disc(-42, cz, 7.4, -DEPTH, whole ? 25 : 22, this::masonry);
			for (int h : new int[] { 6, 13 }) {
				disc(-42, cz, 7.9, h, h, (x, y, z) -> trim);
			}
			for (int i = 0; i < 9; i++) {
				double a = Math.PI * 0.6 + Math.PI * 0.8 * i / 8;
				int x = (int) Math.round(-42 + Math.cos(a) * 7.2);
				int z = (int) Math.round(cz + Math.sin(a) * 7.2);
				if (i % 2 == 0) {
					box(x, 9, z, x, 11, z, iron);
					box(x, 17, z, x, 19, z, i % 4 == 0 ? glow : iron);
					box(x, 2, z, x, 4, z, iron);
				}
			}
			bannerX(-51, 19, cz, 11, blue, yellow);
			box(-50, 19, cz, -49, 19, cz, beamX);
		}
		// tour nord : galerie de bois et grand toit ; tour sud : décapitée par un boulet
		disc(-42, -12, 8.6, 23, 25, (x, h, z) -> h == 24 && Math.floorMod(x * 3 + z, 4) == 0 ? iron : h == 25 ? beamX : dark);
		cone(-42, -12, 9.6, 26, 19, this::roofing);
		flag(-42, 45, -12, 7, 7, blue, yellow);
		for (int x = -51; x <= -34; x++) {
			for (int z = 3; z <= 21; z++) {
				if (Math.hypot(x + 42, z - 12) > 9) {
					continue;
				}
				double cut = 25 - Math.max(0, z - 10 - (x + 42) * 0.5) * 0.9 - 4 * noise(x, z, 3, 81);
				for (int h = (int) cut; h <= 26; h++) {
					if (h > 14 && (x < -41 || h > 21)) {
						set(x, h, z, AIR);
					}
				}
			}
		}
		// salle haute, traversée par le chemin de ronde
		carve(-39, WALK, -15, -29, 19, 15);
		box(-39, WALK - 1, -15, -29, WALK - 1, 15, (x, h, z) -> Math.floorMod(z, 4) == 0 ? beamX : plank);
		for (int side = -1; side <= 1; side += 2) {
			carve(-36, WALK, side * 16, -32, WALK + 3, side * 17);
			carve(-35, WALK + 4, side * 16, -33, WALK + 4, side * 17);
		}
		for (int z = -12; z <= 12; z += 6) { // baies sur la cour et poutres
			carve(-28, WALK + 1, z - 1, -27, WALK + 3, z + 1);
			set(-28, WALK + 4, z, AIR);
			set(-27, WALK + 4, z, AIR);
			box(-27, WALK, z - 1, -27, WALK, z + 1, smooth);
			box(-39, 19, z + 3, -29, 19, z + 3, beamX);
			set(-34, 18, z + 3, hung);
		}
		for (int z = -4; z <= 4; z += 4) {
			slitOpen(-41, WALK + 1, z);
		}
		box(-38, WALK, -3, -38, WALK + 2, 3, (x, h, z) -> h == WALK + 1 ? beamZ : Math.abs(z) == 3 ? iron : AIR); // treuil de la herse
		// toit : créneaux et accès
		carve(-41, 22, -17, -27, 26, -5);
		disc(-42, -12, 7.4, 22, 25, (x, h, z) -> x > -41 && h > 21 ? AIR : KEEP);
		box(-40, 21, -17, -28, 21, 17, (x, h, z) -> paving(x, h, z));
		for (int z = -17; z <= 17; z++) {
			crenel(-27, 22, z);
			if (Math.abs(z) <= 4) {
				crenel(-41, 22, z);
			}
		}
		for (int x = -34; x <= -28; x++) {
			crenel(x, 22, -17);
			crenel(x, 22, 17);
		}
		for (int k = 0; k < 8; k++) {
			box(-30, WALK, 2 - k, -29, WALK + k, 2 - k, k == 7 ? brick : plank);
			box(-30, WALK + k, 2 - k, -29, WALK + k, 2 - k, woodStair[NORTH]);
			carve(-30, WALK + k + 1, 2 - k, -29, WALK + k + 4, 2 - k);
		}
		box(-31, 22, -5, -31, 22, 2, rail);
		// le passage
		for (int z = -5; z <= 5; z++) {
			int a = Math.abs(z);
			int arch = a == 5 ? 0 : a == 4 ? 8 : a == 3 ? 9 : 10;
			for (int x = -42; x <= -26; x++) {
				for (int h = 0; h < arch; h++) {
					set(x, h, z, AIR);
				}
				set(x, -1, z, a >= 4 ? smooth : paving(x, 0, z));
				if (arch > 0 && Math.floorMod(x, 5) == 1) { // arcs doubleaux
					set(x, arch, z, carved);
					if (a == 4) {
						box(x, 0, z, x, 8, z, trim);
					}
				}
			}
			for (int x : new int[] { -43, -26 }) { // encadrement
				if (a <= 6) {
					box(x, arch, z, x, 11, z, a == 5 ? tuffBrick : carved);
				}
			}
			if (a <= 4 && a != 4) { // herse relevée, tordue
				for (int h = arch - 1; h >= 7 + (z > 0 ? 1 : 0) - (a % 2 == 1 ? 1 : 0); h--) {
					set(-40, h, z, a % 2 == 1 || h % 2 == 0 ? iron : AIR);
				}
			}
		}
		box(-43, 0, -5, -43, 11, -5, tuffBrick);
		box(-43, 0, 5, -43, 11, 5, tuffBrick);
		for (int z : new int[] { -4, 4 }) { // vantaux arrachés
			box(-38, 0, z, -36, z < 0 ? 6 : 3, z, (x, h, y) -> h == 2 || h == 5 ? iron : dark);
			set(-33, 6, z, glow);
			set(-29, 6, z, glow);
		}
		box(-44, 12, -1, -44, 15, 1, (x, h, z) -> (h + z & 1) == 1 ? yellow : blue); // écu au-dessus de la porte
		box(-43, 12, -4, -42, 16, 4, this::masonry);
		// pont-levis à flèches
		box(-50, -1, -4, -43, -1, 4, (x, h, z) -> Math.abs(z) == 4 ? beamX : (x & 1) == 0 ? plank : dark);
		box(-50, -2, -3, -43, -2, -3, beamX);
		box(-50, -2, 3, -43, -2, 3, beamX);
		for (int z : new int[] { -3, 3 }) {
			box(-45, MOAT, z - 1, -44, -3, z + 1, this::darkMasonry); // assez loin pour passer sous le pont
			box(-49, 12, z, -43, 12, z, beamX);
			box(-49, 1, z + Integer.signum(z), -49, 12, z + Integer.signum(z), chain);
			set(-49, 12, z + Integer.signum(z), beamX);
			set(-49, 0, z + Integer.signum(z), iron);
		}
	}

	private void slitOpen(int x, int h, int z) {
		carve(x - 1, h, z, x + 1, h + 2, z);
		set(x - 1, h + 1, z, rail);
	}

	private void crenel(int x, int h, int z) {
		set(x, h, z, masonry(x, h, z));
		if (Math.floorMod(x + z, 4) < 2) {
			set(x, h + 1, z, brick);
			set(x, h + 2, z, brickSlab);
		}
	}

	/** Le rempart éventré : un mur en dents, et une pente d'éboulis qui comble le fossé. */
	private void breach() {
		for (int z = 19; z <= 44; z++) {
			int d = Math.abs(z - BREACH);
			for (int x = -45; x <= -25; x++) {
				double top = Math.max(0, d - 5) * 2.1 + Math.max(0, d - 10) * 2 + 3.5 * noise(x, z, 3, 91) + (x + 33) * 0.15;
				if (d > (z > BREACH ? 13 : 11)) {
					continue;
				}
				for (int h = (int) top; h <= 27; h++) {
					if (h >= 0) {
						set(x, h, z, AIR);
					}
				}
			}
			for (int x = -54; x <= -16; x++) {
				double m = 6.4 - Math.abs(x + 33) * (x < -33 ? 0.42 : 0.5) - Math.max(0, d - 4) * 0.75 + 1.4 * noise(x, z, 4, 92) - 0.7;
				int g = ground(x, z);
				for (int h = g; h < m; h++) {
					if (air(x, h, z)) {
						set(x, h, z, rubble(x, h, z));
					}
				}
			}
		}
		// poutres du chemin de ronde qui dépassent dans le vide
		for (int z : new int[] { 20, 21, 42, 41 }) {
			box(-36 + (z & 1) * 3, WALK - 1, z, -36 + (z & 1) * 3, WALK - 1, z + (z < 30 ? 2 : -2), beamZ);
		}
		// gros quartiers de mur tombés
		boulder(-46, 0, 25, 2.2);
		boulder(-21, 1, 37, 2.4);
		boulder(-22, 1, 23, 1.7);
		boulder(-50, 0, 37, 1.6);
	}

	private void boulder(int x, int h, int z, double r) {
		ball(x, h + r * 0.35, z, r, (a, b, c) -> rubble(a, b, c));
	}

	// ------------------------------------------------------------------ la cour

	private void courtyard() {
		for (int x = -28; x <= 31; x++) {
			for (int z = -70; z <= 70; z++) {
				double r = Math.hypot(x, z);
				if (edge(x, z) > -10 && !air(x, 2, z) || Math.abs(z) <= 4 && r > 24.5) {
					continue;
				}
				double worn = noise(x, z, 10, 101) * 16;
				if (r < 24.5) {
					double a = Math.atan2(z, x) / Math.PI * 8;
					boolean spoke = Math.abs(a - Math.rint(a)) * Math.PI / 8 * r < 0.6 && r > 5;
					byte b = r < 1.5 ? gold : r < 3 ? smooth : r < 4.2 ? slate : Math.abs(r - 9.5) < 0.6 || r > 23.3 ? trim : Math.abs(r - 8.4) < 0.5 ? slate : spoke ? smooth
						: r < 8 ? speck(x, 5, z) < 0.8 ? andesite : brick : paving(x, 0, z);
					set(x, -1, z, b);
				} else if (r < 34 + worn) {
					set(x, -1, z, paving(x, 1, z));
				} else {
					set(x, -1, z, earth(x, z, 102));
				}
			}
		}
		// abris : boulets fichés dans le pavage, barricades, statues brisées
		for (int[] p : new int[][] { { -17, -17 }, { 17, 17 } }) {
			box(p[0] - 2, 0, p[1] - 2, p[0] + 2, 0, p[1] + 2, this::paving);
			box(p[0] - 1, 1, p[1] - 1, p[0] + 1, 3, p[1] + 1, (x, h, z) -> h == 1 || h == 3 ? trim : carved);
			for (int k = 0; k < 4; k++) { // un gardien en robe ; l'autre a perdu la tête
				set(p[0] + (k - 1) % 2, 4, p[1] + (k - 2) % 2, plaster);
			}
			box(p[0], 4, p[1], p[0], p[0] < 0 ? 8 : 7, p[1], plaster);
			box(p[0], 6, p[1] - 1, p[0], 7, p[1] + 1, plaster);
			box(p[0] + (p[0] < 0 ? 1 : -1), 4, p[1] + 1, p[0] + (p[0] < 0 ? 1 : -1), 7, p[1] + 1, iron);
			if (p[0] < 0) {
				set(p[0], 9, p[1], gold);
			}
			for (int k = 0; k < 4; k++) {
				set(p[0] + (k < 2 ? -2 : 2), 1, p[1] + (k % 2 == 0 ? -2 : 2), lantern);
			}
		}
		for (int[] p : new int[][] { { 17, -17 }, { -17, 17 }, { -7, 25 }, { 7, -25 } }) {
			boulder(p[0], 0, p[1], 2.3);
			for (int x = p[0] - 5; x <= p[0] + 5; x++) {
				for (int z = p[1] - 5; z <= p[1] + 5; z++) {
					if (Math.hypot(x - p[0], z - p[1]) < 3.4 + 1.6 * speck(x, 7, z) && Math.hypot(x, z) > 10) {
						set(x, -1, z, speck(x, 8, z) < 0.5 ? coarse : cobble);
					}
				}
			}
		}
		barricade(-21, -9, 3, false);
		barricade(-21, 9, 3, false);
		barricade(21, -12, 3, false);
		barricade(21, 12, 3, false);
		cart(-9, -27, true);
		cart(8, 27, true);
		for (int side = -1; side <= 1; side += 2) {
			lampPost(-23, 0, side * 7);
			lampPost(20, 0, side * 7);
			lampPost(0, 0, side * 24);
		}
		house(-23, -51, -12, -40, 0, true, blue, false);
		house(13, 49, 26, 60, 0, false, blue, true);
		well(-8, 33);
	}

	/** Terre battue, pierres enfouies et herbes, fondues les unes dans les autres. */
	private byte earth(int x, int z, int seed) {
		double n = noise(x, z, 8, seed) + (speck(x, seed, z) - 0.5) * 0.36;
		double stones = noise(x, z, 5, seed + 1) + (speck(z, seed, x) - 0.5) * 0.3;
		if (stones > 0.78) {
			return speck(x, 10, z) < 0.6 ? cobble : mossyCobble;
		}
		return n < 0.3 ? packed : n < 0.6 ? coarse : n < 0.74 ? roots : n < 0.84 ? podzol : speck(x, 12, z) < 0.7 ? moss : podzol;
	}

	private void barricade(int x, int z, int half, boolean along) {
		for (int i = -half; i <= half; i++) {
			int px = along ? x + i : x;
			int pz = along ? z : z + i;
			byte b = speck(px, 3, pz) < 0.4 ? pale : speck(px, 4, pz) < 0.5 ? hay : plank;
			set(px, 0, pz, b);
			if (Math.abs(i) < half) {
				set(px, 1, pz, i % 2 == 0 ? rail : woodSlab);
			}
		}
	}

	private void cart(int x, int z, boolean along) {
		for (int i = -2; i <= 2; i++) {
			for (int j = -1; j <= 1; j++) {
				int px = along ? x + i : x + j;
				int pz = along ? z + j : z + i;
				set(px, 1, pz, Math.abs(j) == 1 && (i == -2 || i == 2) ? dark : speck(px, 1, pz) < 0.5 ? hay : plank);
				if (Math.abs(j) == 1 && Math.abs(i) == 1) {
					set(px, 0, pz, bark);
				}
			}
			set(along ? x + i : x - 1, 2, along ? z - 1 : z + i, rail);
		}
		set(along ? x + 3 : x, 0, along ? z : z + 3, along ? logX : logZ);
		set(x, 0, z, beamY);
	}

	private void well(int x, int z) {
		tube(x, z, 1.2, 2.3, 0, 0, this::masonry);
		disc(x, z, 1.2, -1, -1, (a, h, b) -> blueGlass);
		box(x - 2, 1, z, x - 2, 3, z, rail);
		box(x + 2, 1, z, x + 2, 3, z, rail);
		box(x - 2, 4, z - 1, x + 2, 4, z - 1, slateStair[SOUTH]);
		box(x - 2, 4, z + 1, x + 2, 4, z + 1, slateStair[NORTH]);
		box(x - 2, 4, z, x + 2, 4, z, slate);
		box(x - 2, 5, z, x + 2, 5, z, slateSlab);
		set(x, 3, z, chain);
		set(x, 2, z, hung);
	}

	/** Maison à colombages, ouverte des deux côtés longs ; {@code along} : faîte le long de x. */
	private void house(int x0, int z0, int x1, int z1, int g, boolean along, byte cloth, boolean ruined) {
		int wall = 5;
		box(x0, g - 1, z0, x1, g - 1, z1, (x, h, z) -> x == x0 || x == x1 || z == z0 || z == z1 ? deepBrick : (along ? z : x) % 3 == 0 ? dark : plank);
		box(x0, g, z0, x1, g + wall, z1, (x, h, z) -> {
			boolean ex = x == x0 || x == x1;
			boolean ez = z == z0 || z == z1;
			if (!ex && !ez) {
				return AIR;
			}
			int along1 = ex ? z - z0 : x - x0;
			int len = ex ? z1 - z0 : x1 - x0;
			int k = h - g;
			if (ex && ez) {
				return k == 0 ? deepBrick : beamY;
			}
			if (k < 2) {
				return speck(x, h, z) < 0.5 ? cobble : speck(x, h, z) < 0.8 ? brick : mossyCobble;
			}
			if (k == wall || k == 2) {
				return ex ? beamZ : beamX;
			}
			boolean post = Math.min(along1, len - along1) % 4 == 0;
			return post ? beamY : Math.min(along1, len - along1) % 4 == 2 && k > 2 ? glass : plaster;
		});
		int cx = (x0 + x1) / 2;
		int cz = (z0 + z1) / 2;
		if (along) { // portes sur les longs côtés
			carve(cx, g, z0, cx + 1, g + 2, z0);
			carve(cx, g, z1, cx + 1, g + 2, z1);
			set(cx - 1, g + 3, z1 + 1, lantern);
			set(cx - 1, g + 2, z1 + 1, beamZ);
		} else {
			carve(x0, g, cz, x0, g + 2, cz + 1);
			carve(x1, g, cz, x1, g + 2, cz + 1);
			set(x0 - 1, g + 3, cz - 1, lantern);
			set(x0 - 1, g + 2, cz - 1, beamX);
		}
		int span = along ? z1 - z0 : x1 - x0;
		int a0 = along ? x0 : z0;
		int a1 = along ? x1 : z1;
		int b0 = along ? z0 : x0;
		int b1 = along ? z1 : x1;
		for (int k = -1; k <= span / 2; k++) {
			int h = g + wall + 1 + k;
			for (int a = a0 - 1; a <= a1 + 1; a++) {
				boolean gable = a == a0 || a == a1;
				for (int b = b0 + k + 1; gable && b < b1 - k; b++) {
					if (k >= 0) {
						put(along, a, h, b, b == (b0 + b1) / 2 || k == 0 ? beamY : k == 2 && Math.abs(b - (b0 + b1) / 2) < 2 ? glass : plaster);
					}
				}
				put(along, a, h, b0 + k, slateStair[along ? SOUTH : EAST]);
				put(along, a, h, b1 - k, slateStair[along ? NORTH : WEST]);
				if (k == span / 2) {
					put(along, a, h + 1, b0 + k, slateSlab);
					put(along, a, h + 1, b1 - k, slateSlab);
				}
			}
		}
		for (int a = a0 + 3; a < a1; a += 4) { // entraits et lanternes
			for (int b = b0 + 1; b < b1; b++) {
				put(along, a, g + wall, b, along ? beamZ : beamX);
			}
			put(along, a, g + wall - 1, (b0 + b1) / 2, hung);
		}
		// meubles contre les murs, jamais devant une porte
		set(x0 + 1, g, z0 + 1, books);
		set(x0 + 1, g + 1, z0 + 1, books);
		set(x1 - 1, g, z1 - 1, pale);
		set(x1 - 1, g + 1, z1 - 1, lantern);
		set(x1 - 1, g, z0 + 1, hay);
		set(x0 + 1, g, z1 - 1, cloth);
		set(x0 + 2, g, z1 - 1, cream);
		// cheminée
		int hx = along ? x0 - 1 : x1 - 2;
		int hz = along ? z0 + 3 : z0 - 1;
		box(hx, g, hz, hx + (along ? 0 : 1), g + wall + 8, hz + (along ? 1 : 0), this::rubble);
		if (ruined) {
			for (int x = cx - 1; x <= x1 + 2; x++) {
				for (int z = z0 - 2; z <= z1 + 2; z++) {
					for (int h = g + 2; h <= g + 16; h++) {
						if (Math.hypot(Math.hypot(x - x1, z - z0 - 1), h - g - 8) < 6.5 + 1.6 * noise(x, h, z, 2.5, 111)) {
							set(x, h, z, AIR);
						}
					}
				}
			}
			for (int x = x1 - 4; x < x1; x++) {
				for (int z = z0 + 1; z < z0 + 4; z++) {
					if (speck(x, 6, z) < 0.45) {
						set(x, g, z, speck(x, 7, z) < 0.5 ? cobble : dark);
					}
				}
			}
		}
	}

	private void put(boolean along, int a, int h, int b, byte block) {
		set(along ? a : b, h, along ? b : a, block);
	}

	/** Chapelle sans toit, au nord de la cour. */
	private void chapel() {
		int x0 = 0;
		int x1 = 24;
		int z0 = -62;
		int z1 = -44;
		box(x0, -1, z0, x1, -1, z1, (x, h, z) -> (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0 ? smooth : slate);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean ex = x == x0 || x == x1;
				boolean ez = z == z0 || z == z1;
				if (!ex && !ez) {
					continue;
				}
				double top = 13 - 9 * noise(x, z, 6, 121) + (ex ? 4 - Math.abs(z + 53) * 0.45 : 0) + (x < 6 ? 4 : 0);
				int along = ex ? z + 53 : Math.floorMod(x, 6) - 3;
				for (int h = 0; h < top; h++) {
					int l = Math.abs(along);
					boolean bay = ez && l <= 1 && h >= 3 && h < (l == 0 ? 9 : 8);
					set(x, h, z, bay ? h == 3 || h == 5 && speck(x, 4, z) < 0.7 || speck(x, h, z) < 0.35 ? (z == z0 ? blueGlass : redGlass) : AIR : h == 10 ? trim : masonry(x, h, z));
				}
				if (ez && Math.floorMod(x, 6) == 0) { // contreforts
					int out = z == z0 ? z - 1 : z + 1;
					box(x, 0, out, x, (int) Math.min(7, top), out, this::masonry);
					set(x, (int) Math.min(7, top) + 1, out, brickStair[z == z0 ? SOUTH : NORTH]);
				}
			}
		}
		for (int h = 8; h <= 14; h++) { // rosace
			for (int z = -57; z <= -49; z++) {
				double d = Math.hypot(h - 11, z + 53);
				if (d < 3.6 && !air(x0, h, z)) {
					set(x0, h, z, d > 2.7 ? carved : d < 0.8 ? yellow : (z + h & 1) == 0 ? blueGlass : redGlass);
				}
			}
		}
		carve(x0, 0, -55, x0, 4, -51);
		carve(x0, 5, -54, x0, 5, -52);
		carve(13, 0, z1 - 1, 15, 4, z1 + 1); // porte sud
		carve(x1, 0, -55, x1, 3, -51); // chevet ouvert
		for (int x = 5; x <= 20; x += 5) { // colonnes : debout ou cassées
			for (int z : new int[] { -58, -48 }) {
				int high = 3 + hash(x, 9, z) % 8;
				box(x, 0, z, x, high, z, trim);
				set(x, 0, z, carved);
				if (high > 8) {
					set(x, high, z, carved);
				}
			}
		}
		box(21, 0, -54, 21, 0, -52, smooth);
		set(21, 1, -54, lantern);
		set(21, 1, -52, lantern);
		for (int x = 8; x <= 16; x += 4) {
			box(x, 0, -56, x, 0, -55, woodStair[WEST]);
			box(x, 0, -51, x, 0, -50, woodStair[WEST]);
		}
	}

	/** Le chantier du bâtisseur, au sud : grue, tour en travaux, pierres taillées. */
	private void yard() {
		int tx = -14;
		int tz = 62;
		tube(tx, tz, 3.6, 6.2, 0, 14, (x, h, z) -> h < 9 + 5 * noise(x, z, 4, 131) ? masonry(x, h, z) : KEEP);
		disc(tx, tz, 3.6, -1, -1, this::paving);
		carve(tx - 1, 0, tz - 7, tx + 1, 3, tz - 3);
		carve(tx + 3, 0, tz - 1, tx + 7, 3, tz + 1);
		for (int i = 0; i < 8; i++) { // échafaudage
			double a = Math.PI / 4 * i;
			int x = (int) Math.round(tx + Math.cos(a) * 7.6);
			int z = (int) Math.round(tz + Math.sin(a) * 7.6);
			if (z < 70 && !(z < 56 && Math.abs(x - tx) < 3) && !(x > tx + 6)) {
				box(x, 0, z, x, 14, z, rail);
			}
		}
		for (int h : new int[] { 5, 10 }) {
			tube(tx, tz, 6.2, 8.1, h, h, (x, y, z) -> x > tx + 4 && z < tz ? KEEP : air(x, y, z) ? woodOver : KEEP);
		}
		// grue à roue
		int cx = 3;
		int cz = 44;
		for (int[] p : new int[][] { { -2, -2 }, { 2, -2 }, { -2, 2 }, { 2, 2 } }) {
			line(cx + p[0], 0, cz + p[1], cx, 14, cz, 0, beamY);
		}
		box(cx - 2, 0, cz - 2, cx + 2, 0, cz - 2, beamX);
		box(cx - 2, 0, cz + 2, cx + 2, 0, cz + 2, beamX);
		box(cx, 4, cz, cx, 18, cz, beamY);
		line(cx, 17, cz, cx - 12, 22, cz + 4, 0, beamX);
		line(cx, 18, cz, cx - 12, 23, cz + 4, 0, dark);
		line(cx, 17, cz, cx + 5, 15, cz - 2, 0, beamX);
		box(cx + 4, 12, cz - 3, cx + 6, 14, cz - 1, this::rubble);
		box(cx - 12, 10, cz + 4, cx - 12, 21, cz + 4, chain);
		box(cx - 13, 7, cz + 3, cx - 11, 9, cz + 5, (x, h, z) -> h == 8 ? carved : trim);
		tubeX(cx + 3, 3, cz, 3.2, dark);
		// pierres prêtes à poser
		stack(-3, 38, 4, 2, 2, trim);
		stack(8, 37, 3, 2, 3, smooth);
		stack(-20, 48, 2, 4, 2, tuffBrick);
		stack(7, 52, 3, 2, 2, logX);
		stack(-4, 54, 3, 3, 1, brick);
	}

	/** Roue debout, face à x. */
	private void tubeX(int x, int h, int z, double r, byte b) {
		for (int dh = -4; dh <= 4; dh++) {
			for (int dz = -4; dz <= 4; dz++) {
				double d = Math.hypot(dh, dz);
				if (d <= r && (d > r - 1.1 || dh == 0 || dz == 0)) {
					set(x, h + dh, z + dz, d < 0.5 ? metal : b);
				}
			}
		}
	}

	private void stack(int x, int z, int dx, int dz, int high, byte b) {
		box(x, 0, z, x + dx - 1, high - 1, z + dz - 1, (a, h, c) -> h == high - 1 && speck(a, h, c) < 0.35 ? AIR : b);
	}

	// ------------------------------------------------------------------ la haute cour

	private void wardWall() {
		for (int z = -74; z <= 74; z++) {
			int bay = Math.floorMod(z + 5, 10);
			box(32, -DEPTH, z, 33, WARD - 1, z, this::masonry);
			set(32, 5, z, trim);
			set(31, WARD - 1, z, (z & 1) == 0 ? brickOver[EAST] : AIR);
			set(32, WARD - 1, z, trim);
			set(32, WARD, z, masonry(32, WARD, z));
			if (Math.floorMod(z, 4) < 2) {
				set(32, WARD + 1, z, brick);
				set(32, WARD + 2, z, brickSlab);
			}
			if (bay == 0) {
				box(31, 0, z, 31, 5, z, this::darkMasonry);
				set(31, 6, z, brickStair[EAST]);
			} else if (bay >= 3 && bay <= 7) {
				int l = Math.abs(bay - 5);
				box(32, 0, z, 32, l == 2 ? 2 : 3, z, l == 0 ? iron : deepBrick);
				if (l == 0) {
					set(32, 3, z, glow);
				}
			}
		}
		// grand escalier
		for (int k = 0; k < WARD; k++) {
			box(24 + k, 0, -6, 24 + k, k, 6, this::masonry);
			box(24 + k, k, -6, 24 + k, k, 6, brickStair[EAST]);
			carve(24 + k, k + 1, -6, 24 + k, WARD + 8, 6);
			box(24 + k, 0, -7, 24 + k, k + 1, -7, this::masonry);
			box(24 + k, 0, 7, 24 + k, k + 1, 7, this::masonry);
			set(24 + k, k + 2, -7, brickSlab);
			set(24 + k, k + 2, 7, brickSlab);
		}
		carve(32, WARD, -6, 34, WARD + 9, 6);
		box(32, WARD - 1, -6, 34, WARD - 1, 6, smooth);
		for (int side = -1; side <= 1; side += 2) {
			box(22, 0, side * 7, 23, 1, side * 8, trim);
			brazier(22, 2, side * 7);
			// tours carrées qui serrent l'escalier
			int z0 = side * 8;
			int z1 = side * 16;
			box(30, 0, z0, 38, 21, z1, this::masonry);
			for (int h : new int[] { 7, 15 }) {
				box(29, h, z0, 39, h, z1 + side, (x, y, z) -> air(x, y, z) || y == 7 && x > 38 ? KEEP : trim);
			}
			int in0 = z0 - side;
			int in1 = z1 + side;
			box(29, 19, in0, 39, 21, in1, (x, h, z) -> {
				boolean out = x == 29 || x == 39 || z == in0 || z == in1;
				return !out ? KEEP : h == 19 ? (x + z & 1) == 0 ? trim : AIR : masonry(x, h, z);
			});
			for (int x = 29; x <= 39; x++) {
				crenel(x, 22, z0 - side);
				crenel(x, 22, z1 + side);
			}
			for (int z = Math.min(z0, z1) - 1; z <= Math.max(z0, z1) + 1; z++) {
				crenel(29, 22, z);
				crenel(39, 22, z);
			}
			for (int k = 0; k <= 9; k++) { // toit en pavillon
				int in = k / 2;
				boolean step = k % 2 == 0;
				for (int x = 31 + in; x <= 37 - in; x++) {
					for (int z = Math.min(z0, z1) + 1 + in; z <= Math.max(z0, z1) - 1 - in; z++) {
						set(x, 22 + k, z, step || in > 2 ? slate : roofing(x, 22 + k, z));
					}
				}
			}
			flag(34, 31, side * 12, 5, 5, blue, yellow);
			for (int h : new int[] { 10, 16 }) {
				box(30, h, side * 12, 30, h + 2, side * 12, h == 10 ? iron : glow);
				box(34, h, z1, 34, h + 2, z1, iron);
				box(38, h, side * 12, 38, h + 2, side * 12, glow);
			}
			bannerX(29, 17, side * 12, 11, blue, yellow);
			set(30, 17, side * 12, dark);
		}
		// arc au-dessus de l'escalier
		for (int z = -8; z <= 8; z++) {
			int a = Math.abs(z);
			int low = a <= 2 ? 18 : a <= 4 ? 17 : a <= 6 ? 15 : 12;
			box(33, low, z, 36, 19, z, (x, h, y) -> h == 19 ? trim : h == low || h == low + 1 && (x == 33 || x == 36) ? carved : masonry(x, h, y));
			for (int x : new int[] { 33, 36 }) {
				crenel(x, 20, z);
			}
		}
		for (int h = 14; h <= 17; h++) { // herse de la haute cour, relevée
			for (int z = -3; z <= 3; z++) {
				if (air(34, h, z) && (z % 2 == 0 || h == 16) && h > 14 + (z == 0 ? -1 : 0)) {
					set(34, h, z, iron);
				}
			}
		}
		// rampe nord, contre le mur
		for (int k = 0; k < WARD; k++) {
			int z = -33 - k;
			box(28, 0, z, 31, k, z, this::masonry);
			box(29, k, z, 31, k, z, brickStair[NORTH]);
			carve(28, k + 1, z, 31, WARD + 4, z);
			set(28, k + 1, z, k % 4 == 1 ? brick : rail);
			if (k % 4 == 1) {
				set(28, k + 2, z, lantern);
			}
		}
		box(28, 0, -46, 31, WARD - 1, -41, this::masonry);
		carve(28, WARD, -46, 32, WARD + 4, -41);
		box(28, WARD, -46, 28, WARD, -41, rail);
		box(28, WARD, -46, 31, WARD, -46, rail);
		// éboulis sud : le mur s'est ouvert sous les boulets
		for (int z = SLIDE - 13; z <= SLIDE + 13; z++) {
			int d = Math.abs(z - SLIDE);
			for (int x = 17; x <= 40; x++) {
				double m = (x - 19) * 0.52 - Math.max(0, d - 4) * 0.8 + 1.3 * noise(x, z, 4, 141) - 0.6;
				if (x >= 29 && d < 7 + 2 * noise(x, z, 3, 142)) {
					carve(x, Math.max(0, (int) Math.ceil(Math.max(m, Math.min(d - 6, 1) * 4))), z, x, WARD + 3, z);
				}
				for (int h = 0; h < Math.min(m, WARD); h++) {
					if (air(x, h, z)) {
						set(x, h, z, rubble(x, h, z));
					}
				}
			}
		}
		boulder(21, 0, 31, 1.9);
		boulder(25, 1, 47, 2.1);
	}

	private void keep() {
		int x0 = KEEP_X - 13;
		int x1 = KEEP_X + 13;
		box(x0 - 1, WARD, -14, x1 + 1, WARD, 14, this::darkMasonry);
		for (int x = x0 - 1; x <= x1 + 1; x++) {
			set(x, WARD + 1, -14, brickStair[SOUTH]);
			set(x, WARD + 1, 14, brickStair[NORTH]);
		}
		for (int z = -13; z <= 13; z++) {
			set(x0 - 1, WARD + 1, z, brickStair[EAST]);
			set(x1 + 1, WARD + 1, z, brickStair[WEST]);
		}
		box(x0, -1, -13, x1, ROOF - 1, 13, this::masonry);
		for (int h : new int[] { HALL - 1, 25 }) {
			box(x0 - 1, h, -14, x1 + 1, h, 14, (x, y, z) -> trim);
		}
		// contreforts et hautes baies sur les quatre faces
		for (int i = -8; i <= 8; i += 4) {
			boolean pier = Math.floorMod(i, 8) == 4;
			for (int side = -1; side <= 1; side += 2) {
				int fx = side < 0 ? x0 : x1;
				int fz = side * 13;
				if (pier) {
					box(fx + side, WARD, i, fx + side, 30, i, this::masonry);
					box(KEEP_X + i, WARD, fz + side, KEEP_X + i, 30, fz + side, this::masonry);
				} else {
					for (int k = -1; k <= 1; k++) {
						int high = k == 0 ? 24 : 23;
						box(fx, 18, i + k, fx, high, i + k, k == 0 ? glass : trim);
						box(KEEP_X + i + k, 18, fz, KEEP_X + i + k, high, fz, k == 0 ? glass : trim);
						box(fx - side, 18, i + k, fx - side, high - 1, i + k, AIR);
						box(KEEP_X + i + k, 18, fz - side, KEEP_X + i + k, high - 1, fz - side, AIR);
					}
					box(fx, 28, i, fx, 30, i, glow);
					box(KEEP_X + i, 28, fz, KEEP_X + i, 30, fz, glow);
				}
			}
		}
		// mâchicoulis et créneaux
		box(x0 - 1, 31, -14, x1 + 1, ROOF, 14, (x, h, z) -> {
			boolean out = x < x0 || x > x1 || Math.abs(z) > 13;
			return !out ? KEEP : h == 31 ? (x + z & 1) == 0 ? trim : AIR : h == ROOF - 1 ? trim : masonry(x, h, z);
		});
		for (int i = -14; i <= 14; i++) {
			crenel(x0 - 1, ROOF, i);
			crenel(x1 + 1, ROOF, i);
			crenel(KEEP_X + i, ROOF, -14);
			crenel(KEEP_X + i, ROOF, 14);
		}
		// tours d'angle : la plus haute porte la flèche, celle du sud-ouest est brisée
		for (int[] t : new int[][] { { x0, -13, 41, 13 }, { x1, 13, 41, 13 }, { x0, 13, 36, 0 }, { x1, -13, 49, 17 } }) {
			double r = t[2] == 49 ? 5.6 : 4.5;
			disc(t[0], t[1], r + 0.9, WARD - 1, WARD + 1, this::darkMasonry);
			disc(t[0], t[1], r, WARD - 1, t[2], this::masonry);
			for (int h : new int[] { HALL - 1, 25, ROOF - 1 }) {
				disc(t[0], t[1], r + 0.5, h, h, (x, y, z) -> trim);
			}
			if (t[3] > 0) {
				disc(t[0], t[1], r + 0.8, t[2] - 1, t[2], (x, h, z) -> h == t[2] ? trim : brick);
				cone(t[0], t[1], r + 1.8, t[2] + 1, t[3], this::roofing);
				flag(t[0], t[2] + t[3], t[1], 4, t[2] == 49 ? 7 : 5, blue, yellow);
				for (int k = 0; k < 4; k++) {
					double a = Math.PI / 2 * k + Math.PI / 4;
					int x = (int) Math.round(t[0] + Math.cos(a) * r);
					int z = (int) Math.round(t[1] + Math.sin(a) * r);
					box(x, t[2] - 5, z, x, t[2] - 3, z, glow);
				}
			}
		}
		// intérieur : salle basse, puis grande salle
		int a0 = x0 + 3;
		int a1 = x1 - 3;
		carve(a0, WARD, -10, a1, HALL - 2, 10);
		carve(a0, HALL, -10, a1, ROOF - 2, 10);
		box(a0, WARD - 1, -10, a1, WARD - 1, 10, (x, h, z) -> Math.abs(z) <= 1 ? red : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0 ? smooth : slate);
		box(a0, HALL - 1, -10, a1, HALL - 1, 10, (x, h, z) -> Math.abs(z) <= 1 ? blue : (x % 4 == 0) ? beamZ : plank);
		box(a0, ROOF - 1, -10, a1, ROOF - 1, 10, this::paving);
		for (int z = -8; z <= 8; z += 4) {
			box(a0, ROOF - 2, z, a1, ROOF - 2, z, beamX);
		}
		for (int x = a0 + 4; x <= a1 - 4; x += 12) { // piliers
			for (int z : new int[] { -5, 5 }) {
				box(x, WARD, z, x, HALL - 2, z, trim);
				set(x, WARD, z, carved);
				set(x, HALL - 2, z, carved);
				box(x, HALL, z, x, ROOF - 3, z, trim);
				set(x, HALL + 1, z, carved);
				set(x, ROOF - 3, z, carved);
				set(x + 1, WARD + 4, z, glow);
				set(x - 1, HALL + 8, z, glow);
			}
		}
		for (int x : new int[] { 62, 70 }) { // lustres
			box(x, 27, 0, x, ROOF - 3, 0, chain);
			box(x - 2, 26, 0, x + 2, 26, 0, beamX);
			box(x, 26, -2, x, 26, 2, beamZ);
			for (int k = -2; k <= 2; k += 4) {
				set(x + k, 25, 0, hung);
				set(x, 25, k, hung);
			}
		}
		// quatre portes
		for (int side = -1; side <= 1; side += 2) {
			int fx = side < 0 ? x0 : x1;
			carve(fx + 2, WARD, -2, fx - 2, WARD + 4, 2);
			carve(fx + 2, WARD + 5, -1, fx - 2, WARD + 5, 1);
			box(fx + side, WARD, -4, fx + side, WARD + 6, 4, (x, h, z) -> Math.abs(z) <= 2 && h < WARD + 5 || Math.abs(z) <= 1 && h == WARD + 5 ? AIR : Math.abs(z) == 3 ? carved : trim);
			carve(KEEP_X - 1, WARD, side * 15, KEEP_X + 1, WARD + 3, side * 11);
			box(fx - 2, WARD - 1, -2, fx + 2, WARD - 1, 2, smooth);
			bannerX(fx + side * 2, 30, side < 0 ? -4 : 4, 12, blue, yellow);
			bannerX(fx + side * 2, 30, side < 0 ? 4 : -4, 12, blue, yellow);
			brazier(fx + side * 2, WARD, -5);
			brazier(fx + side * 2, WARD, 5);
		}
		// montées : salle basse → grande salle, deux fois
		for (int k = 0; k < 8; k++) {
			step(59 + k, WARD + k, -10, -8, EAST, HALL + 3);
			step(73 - k, WARD + k, 8, 10, WEST, HALL + 3);
		}
		box(59, HALL, -7, 65, HALL, -7, rail);
		box(67, HALL, 7, 73, HALL, 7, rail);
		// grande salle → toit, le long des murs ouest et est
		for (int k = 0; k < ROOF - HALL; k++) {
			stepZ(56, 57, HALL + k, 7 - k, NORTH);
			stepZ(75, 76, HALL + k, -7 + k, SOUTH);
		}
		box(58, ROOF, -7, 58, ROOF, 3, rail);
		box(74, ROOF, -3, 74, ROOF, 7, rail);
		for (int side = -1; side <= 1; side += 2) { // tentures
			for (int x : new int[] { 60, 66, 72 }) {
				bannerZ(x, ROOF - 4, side * 10, 9, x == 66 ? red : blue, x == 66 ? cream : yellow);
			}
		}
		// trône, tables
		box(65, HALL, -9, 67, HALL, -8, smooth);
		set(66, HALL + 1, -9, gold);
		box(66, HALL + 2, -10, 66, HALL + 3, -10, blue);
		box(63, HALL, 3, 69, HALL, 3, (x, h, z) -> x % 3 == 0 ? beamY : woodOver);
		set(64, HALL + 1, 3, lantern);
		set(68, HALL + 1, 3, lantern);
		// cave, et son escalier au milieu de la salle basse
		carve(57, 0, -9, 75, 5, 9);
		box(57, -1, -9, 75, -1, 9, this::paving);
		for (int x = 60; x <= 72; x += 6) {
			for (int z : new int[] { -4, 4 }) {
				box(x, 0, z, x, 5, z, this::darkMasonry);
				set(x, 4, z, glow);
			}
		}
		for (int k = 0; k < 8; k++) {
			step(62 + k, k, -1, 1, EAST, WARD + 3);
		}
		box(62, WARD, -2, 68, WARD, -2, rail);
		box(62, WARD, 2, 68, WARD, 2, rail);
		box(61, WARD, -2, 61, WARD, 2, rail);
		for (int[] p : new int[][] { { 58, -8 }, { 59, -8 }, { 58, -7 }, { 74, 8 }, { 74, 7 }, { 73, 8 } }) {
			box(p[0], 0, p[1], p[0], hash(p[0], 1, p[1]) % 2 + 1, p[1], logX);
		}
		set(57, 5, -9, web);
		set(75, 5, 9, web);
		// le trou d'un boulet dans l'angle sud-ouest
		for (int x = x0 - 7; x <= x0 + 9; x++) {
			for (int z = 6; z <= 21; z++) {
				for (int h = 22; h <= 52; h++) {
					double d = Math.hypot(Math.hypot(x - x0 + 2, z - 15), (h - 34) * 0.8);
					if (d < 7.5 + 3 * noise(x, h, z, 3, 151)) {
						set(x, h, z, AIR);
					}
				}
			}
		}
		for (int x = 44; x <= 53; x++) { // ses pierres, au pied
			for (int z = 12; z <= 25; z++) {
				double m = 4 - Math.hypot(x - 49, z - 18) * 0.75 + 1.5 * noise(x, z, 3, 152);
				for (int h = WARD; h < WARD + m; h++) {
					if (air(x, h, z)) {
						set(x, h, z, rubble(x, h, z));
					}
				}
			}
		}
		flag(66, ROOF, 0, 14, 9, blue, yellow);
		box(65, ROOF, -1, 67, ROOF, 1, smooth);
		box(66, ROOF, 0, 66, ROOF + 6, 0, beamY);
	}

	/** Une marche qui monte vers x, massive dessous, avec la place de passer dessus. */
	private void step(int x, int h, int z0, int z1, int way, int clear) {
		box(x, h, z0, x, h, z1, brickStair[way]);
		if (h % 8 > 0) {
			box(x, h - 1, z0, x, h - 1, z1, brick);
		}
		carve(x, h + 1, z0, x, clear, z1);
	}

	private void stepZ(int x0, int x1, int h, int z, int way) {
		if (Math.abs(z) > 10) {
			return;
		}
		box(x0, h, z, x1, h, z, brickStair[way]);
		if (h > HALL) {
			box(x0, h - 1, z, x1, h - 1, z, brick);
		}
		carve(x0, h + 1, z, x1, Math.min(h + 4, ROOF + 3), z);
	}

	private void ward() {
		for (int x = 34; x <= 97; x++) {
			for (int z = -74; z <= 74; z++) {
				if (Math.abs(x - KEEP_X) <= 14 && Math.abs(z) <= 14 || !air(x, WARD, z) || air(x, WARD - 1, z)) {
					continue;
				}
				double n = noise(x, z, 9, 161);
				double way = Math.min(Math.abs(z), Math.abs(Math.hypot((x - KEEP_X) * 0.9, z) - 19));
				byte b = way < 2.6 + n * 1.5 + speck(x, 4, z) ? paving(x, WARD, z) : earth(x, z, 162);
				if (Math.hypot(x - 88, z) < 6) {
					double r = Math.hypot(x - 88, z);
					b = r < 1.2 ? blue : r < 4.6 && r > 3.4 ? smooth : r > 5.2 ? trim : slate;
				}
				set(x, WARD - 1, z, b);
			}
		}
		// milieu de la base est : mâts bleus tout autour
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 2 * i + Math.PI / 4;
			lampPost((int) Math.round(88 + Math.cos(a) * 7), WARD, (int) Math.round(Math.sin(a) * 7));
		}
		house(64, -53, 77, -42, WARD, true, blue, false);
		house(64, 27, 74, 40, WARD, false, blue, false);
		house(80, -52, 89, -42, WARD, true, blue, true);
		tent(84, WARD, 30, 3, 3, false, false);
		tent(84, WARD, 48, 3, 3, true, false);
		tent(58, WARD, -62, 3, 3, true, false);
		barricade(40, -30, 4, false);
		barricade(41, 31, 3, false);
		barricade(46, 0, 3, false);
		barricade(80, 22, 3, true);
		cart(47, -34, false);
		cart(76, 48, true);
		for (int side = -1; side <= 1; side += 2) {
			lampPost(43, WARD, side * 9);
			lampPost(62, WARD, side * 22);
			lampPost(76, WARD, side * 22);
			brazier(37, WARD, side * 28);
		}
		// jardin du donjon : carrés de légumes
		for (int k = 0; k < 3; k++) {
			box(45 + k * 5, WARD - 1, -66, 47 + k * 5, WARD - 1, -58, (x, h, z) -> z % 2 == 0 ? moss : roots);
		}
	}

	// ------------------------------------------------------------------ sous terre

	private void tunnels() {
		// égout : du fossé à la cave du donjon
		gallery(-39, 66, 58);
		for (int z = 58; z >= 10; z--) {
			int f = MOAT + Math.clamp(38 - z, 0, 6);
			vault(KEEP_X, f, z);
			if (z >= 32 && z < 38) {
				box(KEEP_X - 2, f, z, KEEP_X + 2, f, z, AIR);
				box(KEEP_X - 2, f - 1, z, KEEP_X + 2, f - 1, z, brickStair[NORTH]);
			}
			if (z % 9 == 0) {
				set(KEEP_X, f + 4, z, glow);
			}
		}
		carve(64, 0, 9, 68, 3, 12);
		// bouche de l'égout : grille tordue
		for (int z = 56; z <= 60; z++) {
			set(-39, MOAT + 4, z, trim);
			if (z % 2 == 0 && z != 58) {
				box(-39, MOAT + 2, z, -39, MOAT + 3, z, iron);
			}
		}
		// sortie de la cour : un escalier à ciel ouvert
		carve(0, MOAT, 60, 3, MOAT + 3, 63);
		for (int k = 0; k <= 6; k++) {
			int x = 4 + k;
			box(x, MOAT - 1, 61, x, MOAT + k - 1, 63, this::darkMasonry);
			box(x, MOAT + k - 1, 61, x, MOAT + k - 1, 63, k == 0 ? this::paving : (a, b, c) -> cobbleStair[EAST]);
			carve(x, MOAT + k, 61, x, 3, 63);
		}
		box(0, MOAT - 1, 61, 3, MOAT - 1, 63, this::darkMasonry);
		carve(1, MOAT + 4, 61, 3, 3, 63);
		for (int x = 0; x <= 9; x++) {
			set(x, 0, 60, x % 3 == 0 ? brick : rail);
			set(x, 0, 64, x % 3 == 0 ? brick : rail);
			for (int h = MOAT; h < 0; h++) {
				set(x, h, 64, masonry(x, h, 64));
				if (h > MOAT + 3 || x > 3) {
					set(x, h, 60, masonry(x, h, 60));
				}
			}
		}
		box(0, 0, 61, 0, 0, 63, rail);
		box(0, MOAT + 4, 61, 0, -1, 63, this::masonry);
		set(3, 1, 60, lantern);
		// puits à échelle dans la haute cour
		int wz = 52;
		carve(KEEP_X - 1, MOAT, wz - 1, KEEP_X + 1, WARD + 3, wz + 1);
		for (int x = KEEP_X - 2; x <= KEEP_X + 2; x++) {
			for (int z = wz - 2; z <= wz + 2; z++) {
				if (Math.abs(x - KEEP_X) == 2 || Math.abs(z - wz) == 2) {
					box(x, MOAT + 4, z, x, WARD - 1, z, this::masonry);
					set(x, WARD, z, z == wz + 2 || x == KEEP_X - 2 ? AIR : brick);
				}
			}
		}
		box(KEEP_X, MOAT, wz - 2, KEEP_X, WARD, wz - 2, this::masonry);
		box(KEEP_X, MOAT, wz - 1, KEEP_X, WARD, wz - 1, ladderSouth);
		// sape : de la tranchée à la cour, sous le rempart
		int sz = -58;
		for (int x = -40; x <= -15; x++) {
			int f = MOAT + Math.max(0, x + 21);
			for (int z = sz - 1; z <= sz + 1; z++) {
				boolean open = x > -20;
				carve(x, f, z, x, open ? 4 : f + 2, z);
				set(x, f - 1, z, noise(x, z, 3, 171) < 0.5 ? packed : coarse);
			}
			if (Math.floorMod(x, 4) == 0 && x < -20) { // étais
				box(x, f, sz - 1, x, f + 2, sz - 1, logY);
				box(x, f, sz + 1, x, f + 2, sz + 1, logY);
				box(x, f + 3, sz - 1, x, f + 3, sz + 1, logZ);
				if (Math.floorMod(x, 8) == 0) {
					set(x, f + 2, sz, hung);
				}
			}
		}
		for (int x = -26; x <= -11; x++) { // le sol effondré autour de la sortie
			for (int z = sz - 5; z <= sz + 5; z++) {
				double d = Math.hypot(x + 17, z - sz);
				if (d < 5.4 && Math.abs(z - sz) > 1 && x > -26 && speck(x, 3, z) < 0.4 && air(x, 0, z)) {
					set(x, 0, z, rubble(x, 0, z));
				}
			}
		}
	}

	/** Galerie voûtée le long de x. */
	private void gallery(int x0, int x1, int z) {
		for (int x = x0; x <= x1; x++) {
			vaultX(x, z);
			if (Math.floorMod(x, 9) == 0) {
				set(x, MOAT + 4, z, glow);
			}
			int side = hash(x, 5, z) % 2 == 0 ? -2 : 2;
			if (Math.floorMod(x, 9) != 4 && speck(x, 6, z) < 0.22) { // ce que les siècles ont laissé
				int kind = hash(x, 7, z) % 5;
				set(x, MOAT, z + side, kind == 0 ? pale : kind == 1 ? cobble : kind == 2 ? moss : kind == 3 ? brickSlab : mossyCobble);
			} else if (Math.floorMod(x, 9) == 5) {
				set(x, MOAT + 2, z + side, web);
			}
		}
	}

	private void vaultX(int x, int z) {
		boolean rib = Math.floorMod(x, 9) == 4;
		for (int d = -3; d <= 3; d++) {
			for (int h = MOAT - 1; h <= MOAT + 5; h++) {
				set(x, h, z + d, vaultBlock(x, h, z + d, d, h - MOAT, rib));
			}
		}
	}

	private void vault(int x, int f, int z) {
		boolean rib = Math.floorMod(z, 9) == 4;
		for (int d = -3; d <= 3; d++) {
			for (int h = f - 1; h <= f + 5; h++) {
				if (h - f >= 4 && !air(x + d, h, z) && h >= WARD - 1) {
					continue;
				}
				set(x + d, h, z, vaultBlock(x + d, h, z, d, h - f, rib));
			}
		}
	}

	private byte vaultBlock(int x, int h, int z, int d, int k, boolean rib) {
		int a = Math.abs(d);
		if (k < 0) {
			return a == 0 ? mud : a == 1 ? mossyCobble : a == 2 ? cobble : darkMasonry(x, h, z);
		}
		int top = a == 2 ? 3 : a < 2 ? 4 : 0;
		if (k >= top) {
			return rib ? trim : darkMasonry(x, h, z);
		}
		return rib && a == 2 ? trim : AIR;
	}

	// ------------------------------------------------------------------ les assiégeants

	private static int trenchX(int z) {
		int m = Math.floorMod(z, 24);
		return -58 + (m < 12 ? Math.min(m, 6) : 6 - Math.min(m - 12, 6)) - 3;
	}

	private void trenches() {
		for (int z = -60; z <= 60; z++) {
			int c = trenchX(z);
			int a = Math.abs(z);
			int down = Math.min(3, a - 5);
			if (down <= 0) {
				continue;
			}
			for (int x = c - 1; x <= c + 1; x++) {
				carve(x, -down, z, x, 3, z);
				set(x, -down - 1, z, (z & 1) == 0 && x == c ? plank : packed);
			}
			if (Math.floorMod(z, 4) == 0 && down == 3) { // parois étayées
				box(c - 2, -down, z, c - 2, -1, z, logY);
				box(c + 2, -down, z, c + 2, -1, z, logY);
			} else if (down == 3) {
				box(c + 2, -down, z, c + 2, -1, z, (x, h, y) -> h == -2 ? plank : packed);
			}
			// gabions et sacs de terre du côté de la citadelle
			for (int x = c + 2; x <= c + 3; x++) {
				int g = ground(x, z);
				if (Math.floorMod(z, 6) < 4 && a > 8) {
					box(x, 0, z, x, Math.max(0, g) + (x == c + 2 ? 1 : 0), z, x == c + 2 ? pale : coarse);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int at : new int[] { 14, 36, 50 }) { // montées vers le camp
				int z = side * at;
				for (int dz = -1; dz <= 1; dz++) {
					int c = trenchX(z + dz);
					for (int k = 0; k < 7; k++) {
						int x = c - 2 - k;
						int f = -2 + k;
						carve(x, f, z + dz, x, f + 3, z + dz);
						if (f < ground(x, z + dz)) {
							set(x, f - 1, z + dz, packed);
						} else {
							break;
						}
					}
				}
			}
			// boyau vers le fossé : la sape au nord, l'égout au sud
			int bz = side * 58;
			for (int z = bz - 1; z <= bz + 1; z++) {
				for (int x = trenchX(z); x <= -43; x++) {
					int f = Math.min(-3, Math.max(MOAT, -(x + 50)));
					carve(x, f, z, x, 3, z);
					set(x, f - 1, z, packed);
				}
			}
			box(-54, 0, bz - 2, -53, 0, bz + 2, plank);
			box(-54, 1, bz - 2, -53, 1, bz - 2, pale);
			box(-54, 1, bz + 2, -53, 1, bz + 2, pale);
		}
		for (int z : new int[] { -30, 30 }) { // passerelles vers la tour de siège et la brèche
			box(trenchX(z) - 5, -1, z - 2, trenchX(z) + 5, -1, z + 2, (x, h, y) -> Math.abs(y - z) == 2 ? logX : (x & 1) == 0 ? plank : dark);
			carve(trenchX(z) - 3, 0, z - 2, trenchX(z) + 6, 4, z + 2);
		}
		for (int z = -54; z <= 54; z += 3) { // pieux au bord du fossé
			if (Math.abs(z) > 7 && Math.abs(z + 30) > 6 && Math.abs(z - 31) > 9 && Math.abs(Math.abs(z) - 58) > 3) {
				set(-52, 0, z, bark);
				set(-51, 1, z, rail);
				set(-52, 1, z, rail);
			}
		}
		for (int z = -52; z <= 54; z += 5) { // pieux au fond du fossé
			if (Math.abs(z) > 8 && Math.abs(z + 30) > 8 && Math.abs(z - 31) > 15) {
				set(-42, MOAT, z, rail);
				set(-42, MOAT + 1, z, rail);
			}
		}
	}

	/** La tour roulante, collée au rempart ; on y monte par une échelle, trappe après trappe. */
	private void siegeTower() {
		int cz = -30;
		box(-50, MOAT, cz - 5, -40, -2, cz + 5, (x, h, z) -> h % 2 == 0 ? logX : speck(x, h, z) < 0.5 ? hay : packed);
		box(-52, -1, cz - 5, -39, -1, cz + 5, (x, h, z) -> speck(x, 1, z) < 0.6 ? plank : logX);
		box(-47, 0, cz - 4, -40, 24, cz + 4, AIR);
		int x0 = -46;
		int x1 = -40;
		int z0 = cz - 3;
		int z1 = cz + 3;
		box(x0, 0, z0, x1, 21, z1, (x, h, z) -> {
			boolean ex = x == x0 || x == x1;
			boolean ez = z == z0 || z == z1;
			boolean stage = h == 4 || h == 9 || h == 13 || h == 19;
			if (ex && ez) {
				return beamY;
			}
			if (stage) {
				return ex ? beamZ : ez ? beamX : plank;
			}
			if (h > 19 && (ex || ez)) {
				return h == 20 || (x + z & 1) == 0 ? dark : AIR;
			}
			if (ex && x == x1 || ez) { // peaux mouillées contre le feu
				double n = noise(x + z, h, 3.2, 181);
				return h >= 14 && ex && Math.abs(z - cz) <= 1 && h < 17 ? AIR : (ez ? x : z) % 3 == 0 && h % 5 == 2 ? iron : n < 0.35 ? hide : n < 0.55 ? red : plank;
			}
			return AIR;
		});
		for (int h : new int[] { 0, 5, 10, 14 }) { // dos ouvert, avec garde-corps
			if (h > 0) {
				box(x0, h, z0 + 1, x0, h, z1 - 1, rail);
			}
		}
		for (int z : new int[] { z0 - 1, z1 + 1 }) { // roues
			for (int x : new int[] { x0 + 1, x1 - 1 }) {
				for (int dx = -2; dx <= 2; dx++) {
					for (int dh = -1; dh <= 2; dh++) {
						if (Math.hypot(dx, dh - 0.5) < 2) {
							set(x + dx, dh < 0 ? 0 : dh, z, dx == 0 && (dh == 0 || dh == 1) ? metal : dark);
						}
					}
				}
			}
		}
		box(-43, 0, z0 + 1, -43, 19, z0 + 1, ladderSouth);
		// passerelle abattue sur les créneaux
		box(-39, 13, cz - 1, -39, 13, cz + 1, plank);
		carve(-39, WALK, cz - 2, -38, WALK + 4, cz + 2);
		box(-38, WALK - 1, cz - 2, -38, WALK - 1, cz + 2, plank);
		set(-39, WALK, cz - 2, rail);
		set(-39, WALK, cz + 2, rail);
		set(-39, 13, cz - 2, beamX);
		set(-39, 13, cz + 2, beamX);
		flag(x0, 21, z0, 7, 6, red, cream);
		flag(x0, 21, z1, 6, 5, red, cream);
	}

	private void camp() {
		// la base ouest : dalle de rondins, étendards rouges
		for (int x = -95; x <= -81; x++) {
			for (int z = -7; z <= 7; z++) {
				double r = Math.hypot(x + 88, z);
				if (r < 6 && !air(x, -1, z)) {
					set(x, -1, z, r < 1.2 ? red : r > 5 ? logX : r < 4.6 && r > 3.4 ? cobble : packed);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			flag(-83, 0, side * 7, 9, 5, red, cream);
			brazier(-81, 0, side * 4);
			pavilion(-83, side * 19, 6.4);
			pavilion(-72, side * 28 - 2, 4.4);
		}
		tent(-77, ground(-77, -47), -47, 3, 4, false, true);
		int[][] tents = { { -93, -14 }, { -93, 14 }, { -74, -19 }, { -74, 20 }, { -66, -14 }, { -67, 15 }, { -88, -40 }, { -88, 40 }, { -66, -31 }, { -80, 47 }, { -92, 30 }, { -92, -30 } };
		for (int[] p : tents) {
			tent(p[0], ground(p[0], p[1]), p[1], 2, 3, hash(p[0], 1, p[1]) % 2 == 0, true);
		}
		ram(-74, 9);
		// palissade au fond, et râteliers
		for (int[] p : new int[][] { { -70, -7 }, { -70, 7 }, { -78, -9 }, { -91, 22 }, { -62, 10 } }) {
			int g = ground(p[0], p[1]);
			for (int x = p[0] - 1; x <= p[0] + 1; x++) {
				for (int z = p[1] - 1; z <= p[1] + 1; z++) {
					if ((x != p[0] || z != p[1]) && air(x, g, z)) {
						set(x, g, z, x == p[0] || z == p[1] ? cobble : AIR);
					}
				}
			}
			set(p[0], g, p[1], ember);
		}
		for (int side = -1; side <= 1; side += 2) { // palissades de part et d'autre de la route
			for (int z = 20; z <= 40; z++) {
				int pz = side * z;
				int g = ground(-61 - 5, pz);
				if (z % 9 > 5 || !air(-66, g, pz) || !air(-66, g + 4, pz) || !air(-66, g + 2, pz + 1)) {
					continue;
				}
				box(-66, g, pz, -66, g + 2 + (z & 1), pz, logY);
			}
		}
	}

	/** Bélier sous son toit de peaux, tourné vers la porte. */
	private void ram(int x, int z) {
		for (int i = 0; i <= 11; i++) {
			boolean post = i % 4 == 1;
			for (int side = -2; side <= 2; side += 4) {
				if (post) {
					box(x + i, 0, z + side, x + i, 4, z + side, beamY);
					set(x + i, 0, z + side / 2 * 3, dark);
					set(x + i, 1, z + side / 2 * 3, metal);
				}
			}
			byte skin = noise(x + i, 0, 3, 191) < 0.5 ? hide : red;
			for (int k = 0; k <= 2; k++) {
				set(x + i, 5 + k, z - 3 + k, k == 1 ? skin : woodStair[SOUTH]);
				set(x + i, 5 + k, z + 3 - k, k == 1 ? skin : woodStair[NORTH]);
			}
			set(x + i, 8, z, woodSlab);
			set(x + i, 7, z, beamX);
			if (post) {
				box(x + i, 4, z, x + i, 6, z, chain);
			}
		}
		box(x - 1, 3, z, x + 12, 3, z, logX);
		box(x + 13, 2, z, x + 13, 4, z, iron);
		box(x + 13, 3, z - 1, x + 13, 3, z + 1, iron);
		set(x + 14, 3, z, metal);
	}

	/** Grande tente ronde à bandes, ouverte de deux côtés. */
	private void pavilion(int cx, int cz, double r) {
		int g = ground(cx, cz);
		int ri = (int) Math.ceil(r) + 1;
		for (int x = cx - ri; x <= cx + ri; x++) {
			for (int z = cz - ri; z <= cz + ri; z++) {
				double d = Math.hypot(x - cx, z - cz);
				if (d > r + 1) {
					continue;
				}
				carve(x, g, z, x, g + 12, z);
				for (int h = ground(x, z); h < g; h++) {
					set(x, h, z, coarse);
				}
				if (d <= r) {
					set(x, g - 1, z, d < r - 1 ? (x + z & 3) == 0 ? red : hide : packed);
				}
				int stripe = Math.floorMod((int) Math.floor(Math.atan2(z - cz, x - cx) / Math.PI * 8 + 0.5), 2);
				byte cloth = stripe == 0 ? red : cream;
				if (d <= r && d > r - 1.1) {
					box(x, g, z, x, g + 3, z, cloth);
				}
				double cone = (r + 1 - d) * 1.15;
				if (d <= r + 1) {
					for (int k = (int) Math.max(0, cone - 1.6); k <= cone; k++) {
						set(x, g + 4 + k, z, k == 0 && d > r - 0.2 ? cream : cloth);
					}
				}
			}
		}
		int peak = g + 5 + (int) ((r + 1) * 1.15);
		box(cx, g, cz, cx, peak + 1, cz, beamY);
		set(cx, peak + 2, cz, gold);
		for (int i = 1; i <= 4; i++) {
			set(cx + i, peak + 1, cz, i % 2 == 0 ? cream : red);
			if (i < 3) {
				set(cx + i, peak, cz, red);
			}
		}
		carve(cx + (int) r - 2, g, cz - 1, cx + ri, g + 2, cz + 1);
		carve(cx - ri, g, cz - 1, cx - (int) r + 2, g + 2, cz + 1);
		set(cx, g + 4, cz + 1, hung);
		set(cx, g + 5, cz + 1, beamZ);
		if (r > 5) {
			set(cx - 1, g, cz + 4, plank);
			set(cx, g, cz + 4, plank);
			set(cx, g + 1, cz + 4, lantern);
			set(cx + 1, g, cz - 4, red);
			set(cx, g, cz - 4, cream);
		}
	}

	/** Petite tente en A, ouverte aux deux bouts ; {@code along} : longue dans le sens de x. */
	private void tent(int cx, int g, int cz, int half, int length, boolean along, boolean attackers) {
		int dx = along ? length : half + 1;
		int dz = along ? half + 1 : length;
		if (Math.abs(g - ground(cx - dx, cz - dz)) > 1 || Math.abs(g - ground(cx + dx, cz + dz)) > 1) {
			return;
		}
		if (along ? ground(cx - dx - 1, cz) > g || ground(cx + dx + 1, cz) > g : ground(cx, cz - dz - 1) > g || ground(cx, cz + dz + 1) > g) {
			return; // une butte boucherait l'entrée
		}
		for (int x = cx - dx - 1; x <= cx + dx + 1; x++) {
			for (int z = cz - dz - 1; z <= cz + dz + 1; z++) {
				if (!air(x, g + 2, z) || attackers && spawns.stream().anyMatch(new BlockPos(x, 0, z)::equals)) {
					return;
				}
			}
		}
		for (BlockPos p : spawns) {
			if (Math.hypot(p.getX() - cx, p.getZ() - cz) < length + 3) {
				return;
			}
		}
		for (int a = -length; a <= length; a++) {
			for (int b = -half - 1; b <= half + 1; b++) {
				int x = cx + (along ? a : b);
				int z = cz + (along ? b : a);
				carve(x, g, z, x, g + half + 2, z);
				for (int h = ground(x, z); h < g; h++) {
					set(x, h, z, coarse);
				}
				boolean stripe = Math.floorMod(a, 3) != 0;
				byte cloth = attackers ? stripe ? red : cream : stripe ? cream : blue;
				byte[] stair = attackers && stripe ? redStair : creamStair;
				int k = half + 1 - Math.abs(b);
				if (b == 0) {
					set(x, g + k, z, cloth);
				} else {
					int way = along ? b < 0 ? SOUTH : NORTH : b < 0 ? EAST : WEST;
					set(x, g + k, z, stair[way]);
					if (k > 0) {
						set(x, g + k - 1, z, cloth);
					}
				}
			}
			if (Math.abs(a) == length) {
				int x = cx + (along ? a : 0);
				int z = cz + (along ? 0 : a);
				set(x, g + half, z, beamY);
				set(x, g + half + 2, z, rail);
			}
		}
		set(cx, g + half, cz, hung);
	}

	/** Trébuchet : deux chevalets, un axe, une verge ; chargé (verge basse à l'arrière) ou déjà tiré (verge dressée). */
	private void trebuchet(Engine e) {
		int x = e.x;
		int g = e.h;
		int z = e.z;
		int d = e.aim;
		for (int px = x - 9; px <= x + 9; px++) {
			for (int pz = z - 5; pz <= z + 5; pz++) {
				carve(px, g, pz, px, g + 24, pz);
				set(px, g - 1, pz, Math.abs(px - x) <= 7 && Math.abs(pz - z) <= 4 ? (px & 3) == 0 ? beamZ : plank : KEEP);
			}
		}
		for (int side = -3; side <= 3; side += 6) {
			box(x - 6, g, z + side, x + 6, g, z + side, beamX);
			line(x - 5, g, z + side, x, g + 11, z + side, 0, beamY);
			line(x + 5, g, z + side, x, g + 11, z + side, 0, beamY);
			box(x - 2, g + 5, z + side, x + 2, g + 5, z + side, beamX);
			line(x, g + 6, z + side, x, g + 11, z + side, 0, beamY);
		}
		box(x - 6, g, z - 3, x - 6, g, z + 3, beamZ);
		box(x + 6, g, z - 3, x + 6, g, z + 3, beamZ);
		box(x, g + 11, z - 4, x, g + 11, z + 4, logZ);
		double[] tail = e.fired ? new double[] { x + d * 5, g + 23 } : new double[] { x - d * 9, g + 3 };
		double[] head = e.fired ? new double[] { x - d * 2, g + 7 } : new double[] { x + d * 4, g + 14 };
		line(head[0], head[1], z, tail[0], tail[1], z, 0, dark);
		line(head[0], head[1] + 1, z, x + (tail[0] - x) * 0.5, g + 12 + (tail[1] - g - 11) * 0.5, z, 0, beamX);
		int wx = (int) head[0];
		int wh = (int) head[1];
		box(wx, wh - 2, z - 1, wx, wh - 1, z - 1, e.fired ? iron : chain);
		box(wx, wh - 2, z + 1, wx, wh - 1, z + 1, e.fired ? iron : chain);
		set(wx, wh, z - 1, beamZ);
		set(wx, wh, z + 1, beamZ);
		box(wx - 1, wh - 5, z - 1, wx + 1, wh - 2, z + 1, (a, h, c) -> h == wh - 2 ? dark : a == wx && c == z ? metal : h == wh - 5 ? iron : deepCobble);
		set((int) tail[0], (int) tail[1] - 1, z, chain);
		set((int) tail[0], (int) tail[1] - 2, z, e.fired ? hide : hay);
		// boulets et treuil
		for (int[] p : new int[][] { { -8, -4, 0 }, { -7, -4, 0 }, { -8, -3, 0 }, { -8, -4, 1 }, { -7, 4, 0 }, { -8, 4, 0 } }) {
			set(x + d * p[0], g + p[2], z + p[1], p[1] < 0 ? deepCobble : andesite);
		}
		box(x - d * 5, g + 1, z - 2, x - d * 5, g + 1, z + 2, logZ);
	}

	// ------------------------------------------------------------------ la loge

	/** Le belvédère des officiers, taillé dans la falaise : verrière au sud, table des plans, cheminée, étendards. */
	private void lodgeHall() {
		int f = LODGE;
		int z0 = LODGE_Z - 10;
		int z1 = LODGE_Z + 10;
		int w = 16;
		carve(-w - 1, f + 9, z0 - 1, w + 1, UP, z1 + 2);
		carve(-w - 5, f + 1, z1 - 4, w + 5, UP, z1 + 3);
		box(-w, f - 6, z0, w, f + 9, z1, this::masonry);
		box(-w, f - 12, z1 - 4, w, f - 6, z1, (x, h, z) -> h >= f - 12 + (z1 - z) * 2 ? masonry(x, h, z) : KEEP); // corbeaux
		carve(-w + 1, f, z0 + 1, w - 1, f + 7, z1 - 1);
		for (int x = -w; x <= w; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean edge = Math.abs(x) > 12 || z < z0 + 3 || z > z1 - 2;
				set(x, f - 1, z, edge ? slate : Math.abs(x) == 12 ? gold : Math.abs(x) <= 1 ? blue : (x + z) % 4 == 0 ? beamZ : dark);
			}
		}
		// façade : cinq baies, meneaux, écus
		for (int x = -w; x <= w; x++) {
			int l = Math.abs(Math.floorMod(x + 3, 6) - 3);
			boolean end = Math.abs(x) >= 15;
			for (int h = f; h <= f + 9; h++) {
				boolean opening = !end && l < 3 && h - f < (l == 2 ? 6 : 7) && h > f;
				set(x, h, z1, opening ? glass : l == 3 || end ? trim : h == f ? carved : masonry(x, h, z1));
			}
			set(x, f - 1, z1 + 1, trim);
			set(x, f - 2, z1 + 1, (x & 1) == 0 ? brickOver[NORTH] : AIR);
			set(x, f + 9, z1 + 1, trim);
			if (l == 3) {
				box(x, f, z1 + 1, x, f + 8, z1 + 1, carved);
				box(x, f, z1 - 1, x, f + 7, z1 - 1, trim);
				set(x, f + 4, z1 - 1, glow);
			}
		}
		bannerZ(-15, f - 1, z1 + 2, 9, red, cream);
		bannerZ(15, f - 1, z1 + 2, 9, blue, yellow);
		// plafond à caissons et lustres
		for (int x = -w + 1; x < w; x++) {
			for (int z = z0 + 1; z < z1; z++) {
				boolean beam = Math.floorMod(x, 5) == 0 || Math.floorMod(z, 5) == 0;
				set(x, f + 8, z, Math.floorMod(x, 5) == 0 ? beamZ : beam ? beamX : dark);
				if (Math.floorMod(x, 5) == 0 && Math.floorMod(z, 5) == 0) {
					set(x, f + 7, z, Math.floorMod(x, 10) == 5 ? glow : beamY);
				}
			}
		}
		for (int x : new int[] { -8, 8 }) {
			set(x, f + 7, LODGE_Z + 2, chain);
			set(x, f + 6, LODGE_Z + 2, gold);
			for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
				set(x + d[0], f + 6, LODGE_Z + 2 + d[1], rail);
				set(x + d[0], f + 5, LODGE_Z + 2 + d[1], hung);
			}
		}
		// murs : boiseries, bibliothèques, étendards des deux camps
		for (int side = -1; side <= 1; side += 2) {
			int x = side * (w - 1);
			for (int z = z0 + 1; z < z1; z++) {
				int m = Math.floorMod(z - z0, 5);
				box(x, f, z, x, f + 7, z, m == 0 ? trim : dark);
				if (m != 0) {
					box(x, f, z, x, f + 2, z, m == 2 || m == 3 ? books : plank);
				}
			}
			bannerX(x - side, f + 7, LODGE_Z, 6, side < 0 ? red : blue, side < 0 ? cream : yellow);
			bannerX(x - side, f + 7, LODGE_Z - 6, 6, side < 0 ? red : blue, side < 0 ? cream : yellow);
			bannerX(x - side, f + 7, LODGE_Z + 6, 6, side < 0 ? red : blue, side < 0 ? cream : yellow);
			lampStand(side * 12, f, z0 + 3);
			lampStand(side * 12, f, z1 - 3);
		}
		// cheminée au fond : braises sans flamme
		box(-w + 2, f, z0 + 1, w - 2, f + 7, z0 + 1, (x, h, z) -> Math.floorMod(x, 5) == 0 ? trim : h - f < 4 ? books : plank);
		box(-3, f, z0 + 1, 3, f + 7, z0 + 2, (x, h, z) -> h == f + 4 ? trim : tuffBrick);
		carve(-1, f, z0 + 2, 1, f + 2, z0 + 2);
		box(-1, f, z0 + 1, 1, f + 2, z0 + 1, (x, h, z) -> h == f ? ember : iron);
		box(-1, f + 5, z0 + 3, 1, f + 7, z0 + 3, (x, h, z) -> x == 0 && h == f + 6 ? gold : iron);
		// table des plans : la citadelle en petit
		int tz = LODGE_Z - 5;
		box(-4, f, tz - 1, 4, f, tz + 1, (x, h, z) -> Math.abs(x) == 4 ? beamY : woodOver);
		for (int z = -1; z <= 1; z++) {
			set(-1, f + 1, tz + z, z == 0 ? AIR : brickSlab);
			set(1, f + 1, tz + z, z == 0 ? brickStair[EAST] : brickSlab);
		}
		set(3, f + 1, tz, brick);
		set(3, f + 2, tz, slateSlab);
		set(-3, f + 1, tz - 1, lantern);
		// toit de la loge
		for (int k = 0; k <= 10; k++) {
			for (int x = -w - 1 + k / 2; x <= w + 1 - k / 2; x++) {
				set(x, f + 10 + k, z1 + 1 - k, slateStair[NORTH]);
				set(x, f + 10 + k, z0 - 1 + k, slateStair[SOUTH]);
				box(x, f + 10, z1 - k, x, f + 9 + k, z1 - k, this::roofing);
				box(x, f + 10, z0 + k, x, f + 9 + k, z0 + k, this::roofing);
			}
		}
		box(-w + 4, f + 20, LODGE_Z, w - 4, f + 21, LODGE_Z, (x, h, z) -> h == f + 20 ? slate : slateSlab);
		for (int x : new int[] { -18, 18 }) { // deux tourelles pendues dans le vide
			disc(x, z1 - 1, 3.4, f - 6, f + 11, this::masonry);
			for (int k = 0; k < 4; k++) {
				disc(x, z1 - 1, 3.4 - k * 0.9, f - 7 - k, f - 7 - k, this::darkMasonry);
			}
			disc(x, z1 - 1, 3.8, f + 11, f + 11, (a, h, b) -> trim);
			disc(x, z1 - 1, 3.8, f - 1, f - 1, (a, h, b) -> trim);
			cone(x, z1 - 1, 4.8, f + 12, 10, this::roofing);
			box(x, f + 2, z1 + 2, x, f + 5, z1 + 2, glow);
			flag(x, f + 22, z1 - 1, 3, 4, x < 0 ? red : blue, x < 0 ? cream : yellow);
		}
	}

	private void lampStand(int x, int h, int z) {
		set(x, h, z, iron);
		set(x, h + 1, z, rail);
		set(x, h + 2, z, rail);
		set(x, h + 3, z, lantern);
	}

	// ------------------------------------------------------------------ nature et désordre

	/** Sapins accrochés aux falaises et arbres morts dans le camp. */
	private void trees() {
		Random r = new Random(4221);
		int n = 0;
		for (int tries = 0; n < 90 && tries < 9000; tries++) {
			int x = r.nextInt(-HX + 3, HX - 2);
			int z = r.nextInt(-HZ + 3, HZ - 2);
			double s = edge(x, z);
			int h = top(x, z);
			if (s < -5 || s > 13 || Math.abs(x) < 27 && z < 0 || h > 36 || h < 6 || top(x + 1, z) > h + 3 || top(x - 1, z) > h + 3 || top(x, z + 1) > h + 3 || top(x, z - 1) > h + 3) {
				continue;
			}
			byte under = get(x, h - 1, z);
			if (under == leaves || under == logY) {
				continue;
			}
			fir(x, h, z, 7 + r.nextInt(6));
			n++;
		}
		for (int[] p : new int[][] { { -90, -22 }, { -61, -52 }, { -84, 38 }, { -64, 56 }, { -90, 45 }, { -78, -40 } }) {
			int g = ground(p[0], p[1]);
			if (!air(p[0], g, p[1])) {
				continue;
			}
			int high = 5 + hash(p[0], 2, p[1]) % 4;
			box(p[0], g, p[1], p[0], g + high, p[1], bark);
			for (int k = 0; k < 4; k++) {
				double a = k * 1.7 + p[0];
				int from = g + high - 1 - k;
				line(p[0], from, p[1], p[0] + Math.cos(a) * 3, from + 2, p[1] + Math.sin(a) * 3, 0, bark);
			}
		}
	}

	private void fir(int x, int h, int z, int high) {
		for (int k = 2; k <= high + 1; k++) {
			double r = k % 2 == 0 ? (high + 1.5 - k) * 0.42 + 0.6 : (high + 1.5 - k) * 0.3;
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (Math.hypot(dx, dz) <= r) {
						add(x + dx, h + k, z + dz, leaves);
					}
				}
			}
		}
		box(x, h, z, x, h + high, z, logY);
	}

	/** Caisses, ballots, pierres et débris, loin des passages réservés. */
	private void clutter() {
		Random r = new Random(77);
		for (int i = 0; i < 900; i++) {
			int x = r.nextInt(-96, 96);
			int z = r.nextInt(-72, 72);
			int kind = r.nextInt(10);
			int g = ground(x, z);
			if (edge(x, z) > -8 || x > -56 && x < -30 || reserved(x, z)) {
				continue;
			}
			boolean flat = true;
			for (int k = 0; k < 9 && flat; k++) {
				int px = x + k / 3 - 1;
				int pz = z + k % 3 - 1;
				flat = air(px, g, pz) && air(px, g + 1, pz) && air(px, g + 3, pz) && !air(px, g - 1, pz);
			}
			if (!flat) {
				continue;
			}
			boolean camp = x < -50;
			if (air(x + 4, g + 1, z) && air(x - 4, g + 1, z) && air(x, g + 1, z + 4) && air(x, g + 1, z - 4) && r.nextInt(8) > 0) {
				continue; // le désordre s'entasse contre les murs et les tentes
			}
			if (kind < 3) {
				set(x, g, z, camp ? hay : cobble);
				if (kind == 0) {
					set(x + 1, g, z, camp ? pale : rubble(x + 1, g, z));
					set(x, g + 1, z, camp ? pale : brickSlab);
				}
			} else if (kind < 6) {
				set(x, g, z, camp ? pale : plank);
				set(x, g + 1, z, kind == 3 ? lantern : woodSlab);
			} else if (kind == 6) {
				set(x, g, z, camp ? logX : cracked);
				set(x + 1, g, z, camp ? logX : brick);
			} else {
				set(x, g, z, kind == 7 || camp ? woodSlab : brickSlab);
			}
		}
	}

	private boolean reserved(int x, int z) {
		if (Math.abs(x - KEEP_X) < 15 && Math.abs(z) < 15) {
			return true;
		}
		if (Math.hypot(x, z) < STAGE + 3 || Math.abs(z) < 7 && x < 40 || Math.hypot(Math.abs(x) - 88, z) < 8 || Math.abs(z) < 5 && x > 78) {
			return true;
		}
		for (BlockPos p : spawns) {
			if (Math.hypot(p.getX() - x, p.getZ() - z) < 4) {
				return true;
			}
		}
		return false;
	}

	/** Dernier passage : le milieu, les bases et les points d'apparition restent libres. */
	private void clear() {
		disc(0, 0, STAGE + 0.5, 0, 12, (x, h, z) -> AIR);
		disc(-88, 0, 4.5, 0, 8, (x, h, z) -> AIR);
		disc(88, 0, 4.5, WARD, WARD + 8, (x, h, z) -> AIR);
		for (BlockPos p : spawns) {
			int h = p.getY() - FLOOR;
			disc(p.getX(), p.getZ(), 1.5, h, h + 3, (x, y, z) -> AIR);
			for (int x = p.getX() - 1; x <= p.getX() + 1; x++) {
				for (int z = p.getZ() - 1; z <= p.getZ() + 1; z++) {
					add(x, h - 1, z, coarse);
				}
			}
		}
	}
}
