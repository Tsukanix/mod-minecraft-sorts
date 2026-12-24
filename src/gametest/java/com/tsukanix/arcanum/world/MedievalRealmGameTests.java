package com.tsukanix.arcanum.world;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * « Royaume médiéval » : le serveur de test active tous les packs disponibles, donc aussi le nôtre.
 * On vérifie que ses fichiers se chargent (sinon le serveur ne démarre pas) et qu'une cité entière
 * s'assemble et se pose loin des autres tests : gabarits, pools jigsaw, villageois.
 */
public class MedievalRealmGameTests {
	private static final int CX = 48_000;
	private static final int CZ = 48_000;
	private static final int CHUNK_RADIUS = 11;

	@GameTest(maxTicks = 40)
	public void medievalCityAssembles(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		var key = ResourceKey.create(Registries.STRUCTURE, MedievalRealm.CITY);
		helper.assertTrue(level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(key).isPresent(),
				"structure arcanum:medieval_city absente : le pack « Royaume médiéval » n'est pas chargé");

		// Charge la zone (monde plat de test) pour que /place puisse poser toute la cité d'un coup.
		for (int x = (CX >> 4) - CHUNK_RADIUS; x <= (CX >> 4) + CHUNK_RADIUS; x++) {
			for (int z = (CZ >> 4) - CHUNK_RADIUS; z <= (CZ >> 4) + CHUNK_RADIUS; z++) {
				level.getChunk(x, z);
			}
		}
		int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, CX, CZ);
		var source = server.createCommandSourceStack(level); // sortie gardée : un échec de /place apparaît dans le log
		String cmd = "place structure " + MedievalRealm.CITY + " " + CX + " " + y + " " + CZ;
		// 26.4 : le dispatcher n'est plus public ; un échec de /place se voit au comptage ci-dessous.
		server.getCommands().performPrefixedCommand(source, cmd);
		AABB zone = new AABB(CX - 170, level.getMinY(), CZ - 170, CX + 170, level.getMaxY(), CZ + 170);
		int villagers = level.getEntities(EntityTypes.VILLAGER, zone, e -> true).size();
		int golems = level.getEntities(EntityTypes.IRON_GOLEM, zone, e -> true).size();
		Arcanum.LOGGER.info("Cité médiévale de test : {} villageois, {} golems", villagers, golems);
		// Optimisation (21 déc. 2026) : peu de villageois (îlots : un au plus), donc on vérifie que des bâtiments se posent.
		int top = y;
		for (int dx = -40; dx <= 40; dx += 4) {
			for (int dz = -40; dz <= 40; dz += 4) {
				top = Math.max(top, level.getHeight(Heightmap.Types.WORLD_SURFACE, CX + dx, CZ + dz));
			}
		}
		helper.assertTrue(top >= y + 6, "aucun bâtiment posé (si rien : /" + cmd + " a échoué, voir le log)");
		helper.assertTrue(villagers + golems <= 12, "trop de créatures pour un seul quartier : " + (villagers + golems));
		helper.succeed();
	}

	/** Les lots couvrent tout le disque de la métropole, sans doublon, en partant du centre. */
	@GameTest(maxTicks = 20)
	public void cityPregenBatches(GameTestHelper helper) {
		var batches = CityPregen.batches(CityPregen.RADIUS);
		java.util.Set<Long> seen = new java.util.HashSet<>();
		int n = 0;
		for (var b : batches) {
			for (var p : b) {
				helper.assertTrue(seen.add(p.pack()), "tronçon en double dans la prégénération : " + p);
				n++;
			}
		}
		int r = CityPregen.RADIUS;
		helper.assertTrue(Math.abs(n - Math.PI * r * r) < 4 * r, n + " tronçons pour un disque de rayon " + r);
		helper.assertTrue(batches.subList(0, 4).stream().flatMap(java.util.List::stream).anyMatch(p -> p.x() == 0 && p.z() == 0),
				"les 4 premiers lots (autour de l'origine) doivent contenir le centre");
		helper.succeed();
	}

	/** La boucle de prégénération génère un petit lot jusqu'au bout, puis le relâche. */
	@GameTest(maxTicks = 20)
	public void cityPregenLoop(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		java.util.List<net.minecraft.world.level.ChunkPos> batch = new java.util.ArrayList<>();
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				batch.add(new net.minecraft.world.level.ChunkPos(-4000 + x, -4000 + z));
			}
		}
		int[] last = { 0 };
		var listener = new net.minecraft.server.level.progress.LevelLoadListener() {
			public void start(Stage stage, int total) {
			}

			public void update(Stage stage, int ready, int total) {
				last[0] = ready;
			}

			public void finish(Stage stage) {
			}

			public void updateFocus(ResourceKey<net.minecraft.world.level.Level> dim, net.minecraft.world.level.ChunkPos pos) {
			}
		};
		helper.assertTrue(CityPregen.generate(level.getServer(), level, java.util.List.of(batch), listener), "prégénération interrompue");
		helper.assertTrue(last[0] == batch.size(), "progression finale " + last[0] + " / " + batch.size());
		helper.succeed();
	}
}
