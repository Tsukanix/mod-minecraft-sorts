package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * La Cathédrale engloutie : trois nefs sous des voûtes hautes, des cryptes noyées dessous, des tribunes au-dessus. L'eau des cryptes
 * monte dans les nefs par moments ({@link ArenaTide}) : jusqu'aux genoux, puis à la taille des piliers, puis presque aux tribunes.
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
	/** Où sortent les colonnes de bulles qui rendent l'air (pieds). */
	public static final List<BlockPos> AIR_SPOTS = List.of(new BlockPos(-6, FLOOR, -12), new BlockPos(6, FLOOR, 12), new BlockPos(-6, FLOOR, 12), new BlockPos(6, FLOOR, -12));

	private static final int DEPTH = 14;
	private static final int UP = 60;
	private static final int HX = 108;
	private static final int HZ = 104;
	static final int X = 84;
	static final int Z = 66;
	private static final int LODGE = 36;
	private static final int LODGE_Z = -86;

	private final byte bedrock = add(Blocks.BEDROCK);
	private final byte stone = add(Blocks.PRISMARINE_BRICKS);
	private final byte water = add(Blocks.WATER);
	private final byte pillar = add(Blocks.DARK_PRISMARINE);
	private final List<BlockPos> spawns;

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
		return feet(team == 1 ? -76 : 76, GALLERY, 0);
	}

	@Override
	public List<Integer> tide() {
		return WATER;
	}

	@Override
	public Block tideFluid() {
		return Blocks.WATER;
	}

	@Override
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - X, Math.abs(z) - Z);
	}

	@Override
	public int ceiling() {
		return FLOOR + UP + 12;
	}

	/** Terrain provisoire : le sol, un canal autour du cœur, les tribunes, les piliers et la loge. */
	@Override
	protected void draw() {
		for (int x = -HX; x <= HX; x++) {
			for (int z = -HZ; z <= HZ; z++) {
				boolean lodge = z < -74 && Math.abs(x) <= 18;
				if (outside(x, z) > 6 && !lodge) {
					continue;
				}
				base(x, z, bedrock);
				int d = Math.max(Math.abs(x), Math.abs(z));
				boolean canal = d > STAGE + 2 && d < STAGE + 6;
				int g = lodge ? LODGE : canal ? -5 : d > STAGE + 9 ? GALLERY : 0;
				box(x, -DEPTH, z, x, g - 1, z, stone);
				if (canal) {
					box(x, -5, z, x, -3, z, water);
				}
			}
		}
		for (BlockPos p : PILLARS) {
			box(p.getX() - 1, 0, p.getZ() - 1, p.getX() + 1, STAGE_HEIGHT, p.getZ() + 1, pillar);
		}
	}
}
