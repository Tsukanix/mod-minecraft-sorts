package com.tsukanix.arcanum.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
		var source = server.createCommandSourceStack(level).withSuppressedOutput();
		String cmd = "place structure " + MedievalRealm.CITY + " " + CX + " " + y + " " + CZ;
		try {
			server.getCommands().getDispatcher().execute(cmd, source);
		} catch (CommandSyntaxException e) {
			helper.fail("/" + cmd + " a échoué : " + e.getMessage());
			return;
		}
		AABB zone = new AABB(CX - 170, level.getMinY(), CZ - 170, CX + 170, level.getMaxY(), CZ + 170);
		int villagers = level.getEntities(EntityTypes.VILLAGER, zone, e -> true).size();
		int golems = level.getEntities(EntityTypes.IRON_GOLEM, zone, e -> true).size();
		Arcanum.LOGGER.info("Cité médiévale de test : {} villageois, {} golems", villagers, golems);
		helper.assertTrue(villagers >= 8, "trop peu de villageois dans la cité : " + villagers);
		helper.assertTrue(golems >= 1, "aucun golem de garde dans la cité");
		helper.succeed();
	}
}
