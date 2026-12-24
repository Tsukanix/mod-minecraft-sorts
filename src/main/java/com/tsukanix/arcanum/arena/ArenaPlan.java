package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Le plan d'une carte : une fonction pure de la position, calculée une fois par tronçon et gardée. Le générateur
 * ({@link ColosseumGenerator}) construit la carte avec, et {@link ArenaRepair} la remet comme sur le plan.
 *
 * <p>Une carte n'écrit que {@link #column} : les blocs d'une colonne, de {@link #minY} vers le haut, en numéros de sa palette
 * ({@link #add}). Tout doit donner le même résultat à chaque appel, sur n'importe quel fil : pas de hasard sans graine fixe.
 */
public abstract class ArenaPlan {
	/** Le numéro de l'air, dans toutes les palettes. */
	protected static final byte AIR = 0;

	private final int minY;
	private final int height;
	/** Demi-taille, en blocs : rien n'existe au-delà. */
	private final int halfX;
	private final int halfZ;
	private final List<BlockState> palette = new ArrayList<>();
	private final ConcurrentHashMap<Long, Optional<byte[]>> chunks = new ConcurrentHashMap<>();
	private volatile List<ChunkPos> all = List.of();

	protected ArenaPlan(int minY, int height, int halfX, int halfZ) {
		this.minY = minY;
		this.height = height;
		this.halfX = halfX;
		this.halfZ = halfZ;
		add(Blocks.AIR);
	}

	/** Ajoute un bloc à la palette (127 au plus). Seulement dans le constructeur. */
	protected final byte add(BlockState state) {
		if (palette.size() > Byte.MAX_VALUE) {
			throw new IllegalStateException("Palette pleine");
		}
		palette.add(state);
		return (byte) (palette.size() - 1);
	}

	protected final byte add(Block block) {
		return add(block.defaultBlockState());
	}

	/** Escaliers qui montent vers le nord, le sud, l'ouest, l'est. */
	protected final byte[] stairs(Block block) {
		Direction[] dirs = { Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };
		byte[] out = new byte[4];
		for (int i = 0; i < 4; i++) {
			out[i] = add(block.defaultBlockState().setValue(StairBlock.FACING, dirs[i]));
		}
		return out;
	}

	/** Remplit {@code out} (déjà vidé), un bloc par case depuis {@link #minY} ; faux si la colonne est vide. */
	protected abstract boolean column(int x, int z, byte[] out);

	/** Premier endroit sûr où poser un joueur (pieds). */
	public abstract BlockPos home();

	// ------------------------------------------------------------------ jouer sur la carte (PVP et Raid)

	/** Distance au bord de la zone de jeu : négative dedans. Au-delà de 0, la barrière repousse ; de 4, elle ramène. */
	public double outside(double x, double z) {
		return Math.max(Math.abs(x) - halfX, Math.abs(z) - halfZ);
	}

	/** Plus haut que ça, la barrière fait redescendre. */
	public int ceiling() {
		return minY + height + 20;
	}

	/** Milieu de la loge, où l'on choisit ses sorts (pieds). */
	public BlockPos lodge() {
		return home();
	}

	/** Encore dans la loge ? */
	public boolean inLodge(double x, double y, double z) {
		BlockPos l = lodge();
		return y >= l.getY() - 2 && y <= l.getY() + 9 && Math.abs(x - l.getX()) <= 17 && Math.abs(z - l.getZ()) <= 13;
	}

	/** Points d'apparition sûrs (pieds). Vide : la carte n'est pas proposée en PVP. */
	public List<BlockPos> spawns() {
		return List.of();
	}

	/** Le milieu de la zone de jeu : la colline à tenir. */
	public BlockPos center() {
		return home();
	}

	/** Un grand espace plat, au sol : là où un boss se bat et où l'on défend un cristal. */
	public BlockPos stage() {
		return center();
	}

	/** Y du plus haut bloc de lave, du repos à l'étape la plus haute ({@link ArenaTide}). Vide : rien ne monte sur cette carte. */
	public List<Integer> tide() {
		return List.of();
	}

	/** Décor pas encore dessiné : la carte n'est pas proposée en PVP. */
	public boolean draft() {
		return false;
	}

	/** Le décor de ses copies pour le raid : le même, sauf ce que le boss apporte lui-même. */
	public ArenaPlan forRaid() {
		return this;
	}

	/** Le vide sous la carte tue-t-il en JcJ ? Sinon la barrière ramène. */
	public boolean abyss() {
		return false;
	}

	/** Courants d'air qui portent d'un endroit à l'autre. */
	public List<ArenaWinds.Wind> winds() {
		return List.of();
	}

	/** Nombre de morceaux qui peuvent tomber ({@link ArenaFalls}) ; 0 : aucun. */
	public int pieces() {
		return 0;
	}

	/** Morceau auquel appartient cette case, ou -1. */
	public int piece(int x, int y, int z) {
		return -1;
	}

	/** Morceau absent au repos, ou -1. */
	public int hiddenPiece() {
		return -1;
	}

	/** Meubles qui roulent pendant une partie (pieds, au milieu) : la place du morceau 0, puis celle du morceau 1, deux par deux. */
	public List<BlockPos> slides() {
		return List.of();
	}

	/** Colonnes de bulles (pieds) qui rendent le souffle sous l'eau haute ({@link ArenaTide}). */
	public List<BlockPos> airSpots() {
		return List.of();
	}

	/** Ce qui monte sur cette carte : lave ou eau. */
	public Block tideFluid() {
		return Blocks.LAVA;
	}

	/** Le drapeau du camp 1 ou 2. */
	public BlockPos base(int team) {
		return spawns().stream().max(java.util.Comparator.comparingInt(p -> team == 1 ? -p.getX() : p.getX())).orElse(home());
	}

	public final int minY() {
		return minY;
	}

	public final int height() {
		return height;
	}

	public BlockState state(byte b) {
		return palette.get(b);
	}

	/** Blocs d'un tronçon, rangés par y, z, x depuis {@link #minY} ; null si le tronçon est vide. */
	public byte @Nullable [] chunk(int cx, int cz) {
		return chunks.computeIfAbsent(ChunkPos.pack(cx, cz), k -> Optional.ofNullable(compute(cx, cz))).orElse(null);
	}

	private byte @Nullable [] compute(int cx, int cz) {
		if ((cx << 4) > halfX || (cx << 4) + 15 < -halfX || (cz << 4) > halfZ || (cz << 4) + 15 < -halfZ) {
			return null;
		}
		byte[] out = new byte[height * 256];
		byte[] column = new byte[height];
		boolean any = false;
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = (cx << 4) + lx;
				int z = (cz << 4) + lz;
				java.util.Arrays.fill(column, AIR);
				if (Math.abs(x) > halfX || Math.abs(z) > halfZ || !column(x, z, column)) {
					continue;
				}
				any = true;
				for (int y = 0; y < height; y++) {
					out[y << 8 | lz << 4 | lx] = column[y];
				}
			}
		}
		return any ? out : null;
	}

	/** Le bloc prévu ici (air hors du plan). */
	public BlockState at(int x, int y, int z) {
		int i = y - minY;
		if (i < 0 || i >= height) {
			return palette.getFirst();
		}
		byte[] c = chunk(x >> 4, z >> 4);
		return c == null ? palette.getFirst() : palette.get(c[i << 8 | (z & 15) << 4 | x & 15]);
	}

	/** Tronçons de la carte, du centre vers l'extérieur. Le premier appel calcule tout : à faire hors du fil du serveur. */
	public List<ChunkPos> chunks() {
		if (all.isEmpty()) {
			List<ChunkPos> out = new ArrayList<>();
			for (int cx = -halfX >> 4; cx <= halfX >> 4; cx++) {
				for (int cz = -halfZ >> 4; cz <= halfZ >> 4; cz++) {
					if (chunk(cx, cz) != null) {
						out.add(new ChunkPos(cx, cz));
					}
				}
			}
			out.sort((p, q) -> Double.compare(Math.hypot(p.x() + 0.5, p.z() + 0.5), Math.hypot(q.x() + 0.5, q.z() + 0.5)));
			all = List.copyOf(out);
		}
		return all;
	}

	/** Le plan est-il déjà calculé ? */
	public boolean ready() {
		return !all.isEmpty();
	}

	/** Y des pieds sur la plus basse surface libre de cette colonne, à partir de {@code from} ; {@code from} s'il n'y en a pas. */
	public final int standY(int x, int z, int from) {
		for (int y = Math.max(from, minY + 1); y < minY + height + 2; y++) {
			if (at(x, y, z).isAir() && at(x, y + 1, z).isAir() && !at(x, y - 1, z).isAir()) {
				return y;
			}
		}
		return from;
	}

	/** Un corps tient-il dans cette boîte du plan ? L'eau, les algues et les lumières ne gênent pas ; la lave, si. */
	public final boolean free(AABB box) {
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY + 0.01, box.minZ),
			BlockPos.containing(box.maxX - 1.0E-4, box.maxY - 0.01, box.maxZ - 1.0E-4))) {
			BlockState s = at(p.getX(), p.getY(), p.getZ());
			if (!s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, p).isEmpty() || s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
				return false;
			}
		}
		return true;
	}
}
