package com.tsukanix.arcanum.world;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.city.Hautaccord;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/**
 * Le lieu d'un raid dans le monde survie : une ruine à découvrir, avec un sceau au milieu ({@link RaidSeal}) qui ouvre le raid.
 * Une structure par raid ({@code arcanum:raid_<raid>}), écrite par tools/raid/lieux.py ; son dessin est dans {@link RaidSites}.
 * Un lieu {@code cave} cherche un sol sous une voûte : la Forge existe aussi dans le Nether ({@code raid_forge_nether}).
 * Seulement dans les tronçons neufs : un monde déjà exploré n'est pas modifié.
 */
public final class RaidSite extends Structure {
	public static final MapCodec<RaidSite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i), Codec.STRING.fieldOf("raid").forGetter(s -> s.raid),
		Codec.BOOL.optionalFieldOf("cave", false).forGetter(s -> s.cave))
		.apply(i, RaidSite::new));
	private static StructureType<RaidSite> type;
	private static StructurePieceType piece;

	/** Sous une voûte, comme dans le Nether : le vide au-dessus du sol, et ce que les bords peuvent monter ou descendre. */
	private static final int ROOM = 14;
	private static final int UNEVEN = 9;

	private final String raid;
	/** Ce lieu cherche son sol sous un plafond, et non à la surface. */
	private final boolean cave;

	RaidSite(StructureSettings settings, String raid, boolean cave) {
		super(settings);
		this.raid = raid;
		this.cave = cave;
	}

	static void init() {
		type = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Arcanum.id("raid_site"), () -> CODEC);
		piece = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Arcanum.id("raid_site"), (context, tag) -> new Piece(tag));
	}

	/** Le lieu de ce raid le plus proche, null s'il est trop loin ou si le raid n'en a pas. */
	public static @Nullable BlockPos nearest(ServerLevel level, String raid, BlockPos from) {
		if (Hautaccord.compact() && level.dimension() == Level.OVERWORLD) {
			return TestMap.raid(raid);
		}
		String name = "raid_" + raid + (level.dimension() == Level.NETHER ? "_nether" : "");
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, Arcanum.id(name)))
			.map(s -> level.findNearestMapStructure(HolderSet.direct(List.of(s)), from, 8, false)).orElse(null);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		RaidSites.Shape shape = RaidSites.of(raid);
		int r = shape == null ? 0 : shape.radius();
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		if (shape == null || Hautaccord.reserved(chunk.x(), chunk.z())) {
			return Optional.empty();
		}
		if (cave) {
			int floor = floor(context, x, z, r - 6);
			return floor < 0 ? Optional.empty() : Optional.of(stub(x, floor, z, shape));
		}
		int mean = getMeanFirstOccupiedHeight(context, x - r, 2 * r, z - r, 2 * r);
		int low = getLowestY(context, x - r, z - r, 2 * r, 2 * r);
		if (low < context.chunkGenerator().getSeaLevel() || mean - low > shape.slope()) {
			return Optional.empty(); // dans l'eau, ou terrain trop raide
		}
		return Optional.of(stub(x, mean, z, shape));
	}

	private GenerationStub stub(int x, int y, int z, RaidSites.Shape shape) {
		return new GenerationStub(new BlockPos(x, y, z), (Consumer<StructurePiecesBuilder>) b -> b.addPiece(new Piece(raid, x, y, z, shape.radius(), shape.height())));
	}

	/** Un sol sous une voûte, au-dessus de la mer de lave et presque plat à {@code r} blocs à la ronde ; -1 s'il n'y en a pas ici. */
	private static int floor(GenerationContext context, int x, int z, int r) {
		int lowest = context.chunkGenerator().getSeaLevel() + 1;
		NoiseColumn middle = column(context, x, z);
		for (int y = context.chunkGenerator().getGenDepth() - ROOM; y >= lowest; y--) {
			if (open(middle, y, ROOM)) {
				int sum = y;
				boolean flat = true;
				for (int i = 0; i < 8 && flat; i++) {
					NoiseColumn side = column(context, x + (int) (Math.cos(i * Math.PI / 4) * r), z + (int) (Math.sin(i * Math.PI / 4) * r));
					int at = Math.min(y + UNEVEN, context.chunkGenerator().getGenDepth() - ROOM);
					while (at >= Math.max(lowest, y - UNEVEN) && !open(side, at, ROOM / 2)) {
						at--;
					}
					flat = at >= Math.max(lowest, y - UNEVEN);
					sum += at;
				}
				if (flat) {
					return Math.round(sum / 9F);
				}
			}
		}
		return -1;
	}

	private static NoiseColumn column(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
	}

	/** Le bloc {@code y} porte-t-il, avec {@code room} blocs d'air au-dessus ? */
	private static boolean open(NoiseColumn column, int y, int room) {
		if (!column.isSolid(y)) {
			return false;
		}
		for (int h = 1; h <= room; h++) {
			if (!column.isEmpty(y + h)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public StructureType<?> type() {
		return type;
	}

	static final class Piece extends StructurePiece {
		private final String raid;

		/** {@code y} : le bloc du sol. */
		Piece(String raid, int x, int y, int z, int r, int height) {
			super(piece, 0, new BoundingBox(x - r, y, z - r, x + r, y + height, z + r));
			this.raid = raid;
		}

		Piece(CompoundTag tag) {
			super(piece, tag);
			raid = tag.getStringOr("Raid", "");
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putString("Raid", raid);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos pos, BlockPos reference) {
			RaidSites.Shape shape = RaidSites.of(raid);
			if (shape != null) {
				draw(level, shape, boundingBox, chunk);
			}
		}
	}

	/** Dessine la partie du lieu qui tombe dans {@code chunk}. Le même dessin quel que soit l'ordre des tronçons. */
	static void draw(LevelAccessor level, RaidSites.Shape shape, BoundingBox box, BoundingBox chunk) {
		int cx = (box.minX() + box.maxX()) / 2;
		int cz = (box.minZ() + box.maxZ()) / 2;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = Math.max(box.minX(), chunk.minX()); x <= Math.min(box.maxX(), chunk.maxX()); x++) {
			for (int z = Math.max(box.minZ(), chunk.minZ()); z <= Math.min(box.maxZ(), chunk.maxZ()); z++) {
				BlockState floor = null;
				for (int h = 0; h <= shape.height(); h++) {
					BlockState s = shape.at(x - cx, h, z - cz);
					if (s != null) {
						level.setBlock(p.set(x, box.minY() + h, z), s, Block.UPDATE_CLIENTS);
						floor = h == 0 ? s : floor;
					}
				}
				if (floor != null && !floor.isAir()) { // fondations jusqu'au terrain
					for (int d = 1; d <= 12 && !level.getBlockState(p.set(x, box.minY() - d, z)).isSolidRender(); d++) {
						level.setBlock(p, shape.under(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
	}

	/** Pour les tests et le laboratoire : pose le lieu, sol à la hauteur de {@code floor}. */
	public static void place(ServerLevel level, String raid, BlockPos floor) {
		RaidSites.Shape shape = RaidSites.of(raid);
		int r = shape.radius();
		BoundingBox box = new BoundingBox(floor.getX() - r, floor.getY(), floor.getZ() - r, floor.getX() + r, floor.getY() + shape.height(), floor.getZ() + r);
		draw(level, shape, box, box);
	}

	static ResourceKey<Structure> key(String raid) {
		return ResourceKey.create(Registries.STRUCTURE, Arcanum.id("raid_" + raid));
	}
}
