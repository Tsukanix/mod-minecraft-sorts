package com.tsukanix.arcanum.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** La sauvegarde automatique écrit un joueur par tick, sans en oublier ; toute autre sauvegarde reste immédiate. */
public class SoftSaveGameTests {
	@GameTest(maxTicks = 200, environment = "arcanum:soft_save")
	public void everyoneIsSaved(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = IntStream.range(0, 4).mapToObj(i -> helper.makeMockServerPlayerInLevel()).toList();
		Path dir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		List<Path> files = all.stream().map(p -> dir.resolve(p.getUUID() + ".dat")).toList();
		server.getPlayerList().saveAll();
		helper.assertTrue(files.stream().allMatch(Files::exists), "Une sauvegarde normale est immédiate");
		forget(files);
		SoftSave.auto = true;
		server.getPlayerList().saveAll();
		SoftSave.auto = false;
		helper.assertTrue(files.stream().noneMatch(Files::exists), "La sauvegarde automatique doit s'étaler");
		int[] last = { 0 };
		helper.onEachTick(() -> {
			int n = (int) files.stream().filter(Files::exists).count();
			helper.assertTrue(n - last[0] <= 1, "Un seul joueur par tick : " + last[0] + " puis " + n);
			last[0] = n;
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(last[0] == all.size(), "Sauvés : " + last[0]);
			all.forEach(server.getPlayerList()::remove);
		});
	}

	private static void forget(List<Path> files) {
		for (Path f : files) {
			try {
				Files.delete(f); // des joueurs d'essai, dans le monde d'essai
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}
	}
}
