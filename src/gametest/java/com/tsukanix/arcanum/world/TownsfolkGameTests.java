package com.tsukanix.arcanum.world;

import com.tsukanix.arcanum.Guests;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.mojang.serialization.JsonOps;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.progress.Townsfolk;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Les gens de Hautaccord : posés une seule fois, avec un dialogue que le jeu sait envoyer, et un cadeau par joueur. */
public class TownsfolkGameTests {
	/** Dans de vrais quartiers de la métropole, un par sorte de place centrale : chacun au sol, hors des murs, à ciel ouvert, et l'on va de l'un à l'autre à pied. */
	@GameTest(maxTicks = 400, environment = "arcanum:townsfolk_city")
	public void townsfolkInTheRealCity(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var access = level.registryAccess();
		var structures = access.lookupOrThrow(Registries.STRUCTURE);
		var holder = structures.getOrThrow(ResourceKey.create(Registries.STRUCTURE, MedievalRealm.CITY));
		var source = level.getChunkSource();
		var gen = source.getGenerator();
		var random = source.randomState();
		Map<String, String> seen = new TreeMap<>();
		List<String> wrong = new ArrayList<>();
		for (int i = 0; i < 90 && seen.size() < 6; i++) {
			ChunkPos at = new ChunkPos(5000 + i * 14, -5000);
			StructureStart start = holder.value().generate(holder, level.dimension(), access, gen, gen.getBiomeSource(), random.createClimateSampler(SamplerContext.EMPTY_UNCACHED), random,
				level.getServer().getStructureTemplateManager(), level.getSeed(), at, level, b -> true);
			if (start.getPieces().isEmpty() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece first)) {
				continue;
			}
			String square = first.getElement().toString().replaceAll(".*medieval/\\w+/(\\w+).*", "$1");
			if (seen.containsKey(square)) {
				continue;
			}
			BlockPos home = MedievalRealm.center(level, start); // avant que les tronçons n'existent, comme au premier démarrage d'un vrai monde
			BoundingBox all = start.getBoundingBox();
			for (int x = (all.minX() >> 4) - 1; x <= (all.maxX() >> 4) + 1; x++) {
				for (int z = (all.minZ() >> 4) - 1; z <= (all.maxZ() >> 4) + 1; z++) {
					level.getChunk(x, z);
				}
			}
			for (int x = all.minX() >> 4; x <= all.maxX() >> 4; x++) {
				for (int z = all.minZ() >> 4; z <= all.maxZ() >> 4; z++) {
					ChunkPos c = new ChunkPos(x, z);
					start.placeInChunk(level, level.structureManager(), gen, level.getRandom(), new BoundingBox(c.getMinBlockX(), level.getMinY(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxY(), c.getMaxBlockZ()), c);
				}
			}
			// Le jeu pose le joueur sur le bloc le plus haut : ce doit être la rue, pas un toit.
			BlockPos arrival = MedievalRealm.arrival(level, home);
			int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, arrival.getX(), arrival.getZ());
			int street0 = walk(level, arrival, home).size();
			if (top != arrival.getY() || street0 < 300) {
				wrong.add(square + " : arrivée " + arrival.toShortString() + ", dessus " + top + ", " + street0 + " cases à pied");
			}
			int count = Townsfolk.settle(level, home);
			List<Mannequin> people = Townsfolk.all(level, home);
			StringBuilder log = new StringBuilder(count + " sur 4, apparition " + home.toShortString() + ", dessus libre à " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, home.getX(), home.getZ())
				+ ", place " + first.getBoundingBox() + ", arrivée " + arrival.subtract(home).toShortString() + " (" + street0 + " cases à pied)");
			Set<BlockPos> street = people.isEmpty() ? Set.of() : walk(level, people.getFirst().blockPosition(), home);
			for (Mannequin m : people) {
				BlockPos p = m.blockPosition();
				String who = m.entityTags().stream().filter(t -> t.startsWith("arcanum.townsfolk.")).findFirst().orElse("?").substring(18);
				boolean floor = level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
				boolean free = level.noCollision(m) && level.getFluidState(p).isEmpty();
				boolean sky = level.canSeeSky(p);
				boolean near = street.contains(p) && street.size() > 300;
				log.append("\n  ").append(who).append(" ").append(p.subtract(home).toShortString()).append(floor ? "" : ", PAS DE SOL").append(free ? "" : ", DANS UN MUR").append(sky ? "" : ", sous un toit")
					.append(near ? "" : ", COUPÉ DES AUTRES (" + street.size() + " cases à pied)");
				if (!floor || !free || !sky || !near) {
					wrong.add(square + " " + who);
				}
			}
			if (count != 4) {
				wrong.add(square + " : " + count + " sur 4");
			}
			Arcanum.LOGGER.info("[gens] {} : {}", square, log);
			seen.put(square, log.toString());
			people.forEach(Entity::discard);
		}
		helper.assertTrue(seen.size() == 6, "Sortes de places vues : " + seen.keySet());
		helper.assertTrue(wrong.isEmpty(), "Mal posés : " + wrong);
		helper.succeed();
	}

	/** Les cases où l'on va à pied depuis {@code from}, une marche à la fois, sans s'éloigner de plus de 34 blocs ; les portes s'ouvrent. */
	private static Set<BlockPos> walk(ServerLevel level, BlockPos from, BlockPos home) {
		Set<BlockPos> seen = new HashSet<>(Set.of(from));
		ArrayDeque<BlockPos> next = new ArrayDeque<>(seen);
		while (!next.isEmpty()) {
			BlockPos p = next.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -1; dy--) {
					BlockPos q = p.relative(d).above(dy);
					boolean head = dy <= 0 || open(level, p.above(2));
					if (head && Math.abs(q.getX() - home.getX()) < 34 && Math.abs(q.getZ() - home.getZ()) < 34 && open(level, q) && open(level, q.above()) && (dy >= 0 || open(level, q.above(2)))
						&& !level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty() && !open(level, q.below()) && seen.add(q)) {
						next.add(q);
					}
				}
			}
		}
		return seen;
	}

	/** On y passe : vide, tapis, porte ou portillon. Une dalle compte comme un sol. */
	private static boolean open(ServerLevel level, BlockPos p) {
		var s = level.getBlockState(p);
		return s.getFluidState().isEmpty() && (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getCollisionShape(level, p).max(Direction.Axis.Y) < 0.2);
	}

	@GameTest(maxTicks = 400)
	public void townsfolkSettleAndTalk(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos home = helper.absolutePos(BlockPos.ZERO).above(60);
		// Un tronçon à peine chargé accepte un personnage mais ne le montre pas encore : on les garde tous chargés, et on attend.
		List<ChunkPos> around = ChunkPos.rangeClosed(ChunkPos.containing(home), 2)
			.filter(c -> !level.getForceLoadedChunks().contains(c.pack())).toList(); // ceux des essais voisins sont déjà gardés : les relâcher les figerait
		around.forEach(c -> level.setChunkForced(c.x(), c.z(), true));
		for (BlockPos q : BlockPos.betweenClosed(home.offset(-8, -1, -19), home.offset(8, -1, 8))) {
			level.setBlockAndUpdate(q, Blocks.STONE.defaultBlockState());
		}
		ServerPlayer p = Guests.invite(helper);
		helper.startSequence().thenIdle(2).thenWaitUntil(() -> around.forEach(c -> helper.assertTrue(level.areEntitiesLoaded(c.pack()), "Tronçon pas prêt : " + c))).thenExecute(() -> {
			helper.assertTrue(Townsfolk.settle(level, home) == 4, "Il manque quelqu'un");
			helper.assertTrue(Townsfolk.settle(level, home) == 4 && Townsfolk.all(level, home).size() == 4, "Des doubles : " + Townsfolk.all(level, home).size());
			Townsfolk.all(level, home).forEach(m -> helper.assertTrue(m.isInvulnerable() && m.getProfile().skinPatch().body().isPresent(), "Texture ou protection absente"));
			var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
			int before = p.getInventory().getNonEquipmentItems().stream().mapToInt(i -> i.getCount()).sum();
			for (int turn = 0; turn < 2; turn++) {
				for (Townsfolk.Who w : Townsfolk.Who.values()) {
					Dialog.DIRECT_CODEC.encodeStart(ops, Townsfolk.dialog(p, w)).getOrThrow();
				}
			}
			int gifts = p.getInventory().getNonEquipmentItems().stream().mapToInt(i -> i.getCount()).sum() - before;
			helper.assertTrue(gifts == 4, "Cadeaux : " + gifts);
			Townsfolk.all(level, home).forEach(Entity::discard);
			for (BlockPos q : BlockPos.betweenClosed(home.offset(-8, -1, -19), home.offset(8, -1, 8))) {
				level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			}
			level.getServer().getPlayerList().remove(p);
			around.forEach(c -> level.setChunkForced(c.x(), c.z(), false));
		}).thenSucceed();
	}
}
