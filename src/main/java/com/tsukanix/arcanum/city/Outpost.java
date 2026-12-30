package com.tsukanix.arcanum.city;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.MapCodec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.world.RaidSites;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Les avant-postes de la secte loin de la ville : une vraie structure du jeu, sans fin, à peu près aussi rare que ceux des pillards. Ils
 * reprennent les trois dessins des camps de l'histoire ({@link Camp}), qui restent où ils sont. Seulement dans les tronçons neufs.
 *
 * <p>La structure choisit la place et la retient ; c'est {@link CityGen} qui pose les blocs, comme pour tous les lieux dessinés.
 */
public final class Outpost extends Structure {
	public static final MapCodec<Outpost> CODEC = simpleCodec(Outpost::new);
	private static StructureType<Outpost> type;
	private static StructurePieceType piece;

	/** Au plus près de la ville : au-delà de l'anneau où se tirent les camps et les ruines ({@link Places}). */
	static final int NEAREST = Places.FARTHEST + 100;
	static final int RADIUS = 36;
	private static final int SLOPE = 30;
	private static final int DRAWINGS = 3;
	/** Écart de hauteur accepté autour : au-delà, il faudrait couper une colline. */
	private static final int STEEP = 22;
	/** Hauteur gardée au-dessus et au-dessous du sol. */
	private static final int UP = 60;
	private static final int DOWN = 14;
	/** Tronçons laissés entre un avant-poste et un lieu de raid. */
	private static final int RAID_GAP = 8;

	/** Les dessins déjà lus, par numéro et par sens. Gardés compressés : une centaine de Ko en tout. */
	private static final Map<Integer, CityBlocks> DRAWN = new ConcurrentHashMap<>();

	Outpost(StructureSettings settings) {
		super(settings);
	}

	static void init() {
		type = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Arcanum.id("sect_outpost"), () -> CODEC);
		piece = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Arcanum.id("sect_outpost"), (context, tag) -> new Piece(tag));
	}

	/** Un avant-poste posé dans ce monde. */
	public record Found(int x, int z, int ground, int drawing, Rotation turn) implements Lair {
		@Override
		public String id() {
			return "outpost_" + x + "_" + z;
		}

		@Override
		public boolean headquarters() {
			return false;
		}

		@Override
		public int radius() {
			return RADIUS;
		}

		private CityBlocks blocks() {
			return DRAWN.computeIfAbsent(drawing * 4 + turn.ordinal(), k -> new CityBlocks("avant_poste_" + drawing, turn));
		}

		CityGen.Site site() {
			return new CityGen.Site(blocks(), x, z, RADIUS, SLOPE, ground, false);
		}

		@Override
		public BlockPos spot(String name) {
			return blocks().spots.get(name).at().offset(x, ground, z);
		}

		@Override
		public int count(String prefix) {
			return (int) blocks().spots.keySet().stream().filter(n -> n.startsWith(prefix)).count();
		}
	}

	/** L'avant-poste qui couvre cette colonne, talus compris, ou null. Lit seulement ce que le tronçon sait déjà. */
	public static @Nullable Found at(ServerLevel level, BlockPos pos) {
		return level.dimension() == Level.OVERWORLD && level.isLoaded(pos) ? at(level.structureManager(), new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4)) : null;
	}

	/** L'avant-poste que ce tronçon touche, ou null. Lu aussi par les fils qui créent le terrain. */
	static @Nullable Found at(StructureManager structures, ChunkPos chunk) {
		for (StructureStart start : structures.startsForStructure(chunk.x(), chunk.z(), s -> s instanceof Outpost)) {
			if (!start.getPieces().isEmpty() && start.getPieces().getFirst() instanceof Piece p) {
				return p.found;
			}
		}
		return null;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMinBlockX();
		int z = chunk.getMinBlockZ();
		if (Mth.length(x, z) < NEAREST || Hautaccord.reserved(chunk.x(), chunk.z())) {
			return Optional.empty();
		}
		int sum = 0;
		int low = Integer.MAX_VALUE;
		int high = Integer.MIN_VALUE;
		for (int i = 0; i < 9; i++) {
			int far = i == 8 ? 0 : RADIUS;
			int y = context.chunkGenerator().getFirstOccupiedHeight(x + (int) (Math.cos(i * Math.PI / 4) * far), z + (int) (Math.sin(i * Math.PI / 4) * far),
				Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			sum += y;
			low = Math.min(low, y);
			high = Math.max(high, y);
			if (low < context.chunkGenerator().getSeaLevel() || high - low > STEEP) {
				return Optional.empty(); // dans l'eau, ou terrain trop raide
			}
		}
		if (raid(context)) {
			return Optional.empty();
		}
		Found found = new Found(x, z, Math.round(sum / 9F), context.random().nextInt(DRAWINGS), Rotation.getRandom(context.random()));
		return Optional.of(new GenerationStub(new BlockPos(x, found.ground, z), b -> b.addPiece(new Piece(found))));
	}

	/** Un lieu de raid pourrait-il se poser tout près ? Il passe avant : il est plus rare. */
	private static boolean raid(GenerationContext context) {
		var sets = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
		ChunkPos here = context.chunkPos();
		for (String raid : RaidSites.names()) {
			var set = sets.get(ResourceKey.create(Registries.STRUCTURE_SET, Arcanum.id("raid_" + raid)));
			if (set.isEmpty() || !(set.get().value().placement() instanceof RandomSpreadStructurePlacement spread)) {
				continue;
			}
			for (int[] side : new int[][] {{-RAID_GAP, -RAID_GAP}, {-RAID_GAP, RAID_GAP}, {RAID_GAP, -RAID_GAP}, {RAID_GAP, RAID_GAP}}) { // il peut tomber dans la case voisine
				ChunkPos there = spread.getPotentialStructureChunk(context.seed(), here.x() + side[0], here.z() + side[1]);
				if (Math.max(Math.abs(there.x() - here.x()), Math.abs(there.z() - here.z())) <= RAID_GAP) {
					var biome = context.noiseBiomeResolver().getNoiseBiome(QuartPos.fromBlock(there.getMiddleBlockX()), QuartPos.fromBlock(80), QuartPos.fromBlock(there.getMiddleBlockZ()));
					if (set.get().value().structures().stream().anyMatch(e -> e.structure().value().biomes().contains(biome))) {
						return true;
					}
				}
			}
		}
		return false;
	}

	@Override
	public StructureType<?> type() {
		return type;
	}

	/** Ce que le monde retient de l'avant-poste. */
	static final class Piece extends StructurePiece {
		final Found found;

		Piece(Found found) {
			super(piece, 0, new BoundingBox(found.x - RADIUS - SLOPE, found.ground - DOWN, found.z - RADIUS - SLOPE, found.x + RADIUS + SLOPE, found.ground + UP, found.z + RADIUS + SLOPE));
			this.found = found;
		}

		Piece(CompoundTag tag) {
			super(piece, tag);
			found = new Found(tag.getIntOr("X", 0), tag.getIntOr("Z", 0), tag.getIntOr("Ground", 0), Math.floorMod(tag.getIntOr("Drawing", 0), DRAWINGS),
				Rotation.values()[Math.floorMod(tag.getIntOr("Turn", 0), 4)]);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putInt("X", found.x);
			tag.putInt("Z", found.z);
			tag.putInt("Ground", found.ground);
			tag.putInt("Drawing", found.drawing);
			tag.putInt("Turn", found.turn.ordinal());
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos pos, BlockPos reference) {
			// rien : CityGen a déjà posé le terrain avant les arbres, et repasse après eux
		}
	}}
