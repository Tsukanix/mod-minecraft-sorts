package com.tsukanix.arcanum.world;

import com.tsukanix.arcanum.Guests;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** La sauvegarde automatique écrit les joueurs un par un, à côté, sans en oublier ; toute autre sauvegarde reste immédiate et passe après. */
public class SoftSaveGameTests {
	@GameTest(maxTicks = 200, environment = "arcanum:soft_save")
	public void everyoneIsSaved(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ServerPlayer> all = IntStream.range(0, 4).mapToObj(i -> Guests.invite(helper)).toList();
		Path dir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		List<Path> files = all.stream().map(p -> dir.resolve(p.getUUID() + ".dat")).toList();
		server.getPlayerList().saveAll();
		helper.assertTrue(files.stream().allMatch(Files::exists), "Une sauvegarde normale est immédiate");
		forget(files);
		SoftSave.auto = true;
		server.getPlayerList().saveAll();
		SoftSave.auto = false;
		helper.assertTrue(files.stream().noneMatch(Files::exists), "La sauvegarde automatique doit s'étaler");
		helper.succeedWhen(() -> {
			SoftSave.finish(); // le serveur d'essai enchaîne les ticks plus vite que le disque n'écrit
			long n = files.stream().filter(Files::exists).count();
			helper.assertTrue(n == all.size(), "Sauvés : " + n);
			// Une écriture à côté, puis une normale juste après : c'est la normale qui reste.
			ServerPlayer p = all.getFirst();
			p.experienceLevel = 11;
			SoftSave.auto = true;
			server.getPlayerList().saveAll();
			((SoftSave.Turn) server.getPlayerList()).arcanum$saveOne();
			p.experienceLevel = 42;
			server.getPlayerList().saveAll();
			for (Path f : files) {
				try {
					var data = net.minecraft.nbt.NbtIo.readCompressed(f, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
					helper.assertTrue(data.getIntOr("XpLevel", -1) == (f.equals(files.getFirst()) ? 42 : 0), "Fichier d'un joueur : niveau " + data.getIntOr("XpLevel", -1));
				} catch (java.io.IOException e) {
					throw helper.assertionException("Fichier d'un joueur illisible : " + e);
				}
			}
			all.forEach(server.getPlayerList()::remove);
		});
	}

	/** {@code level.dat} s'écrit à côté, en entier ; une sauvegarde normale juste après attend la fin et ne laisse aucun fichier de travail. */
	@GameTest(maxTicks = 400, environment = "arcanum:soft_save")
	public void levelFileIsWrittenAside(GameTestHelper helper) throws java.io.IOException {
		MinecraftServer server = helper.getLevel().getServer();
		Path file = server.getWorldPath(LevelResource.LEVEL_DATA_FILE);
		server.saveAllChunks(true, false, false);
		java.nio.file.attribute.FileTime old = java.nio.file.attribute.FileTime.fromMillis(1_000_000_000L);
		for (int i = 0; i < 3; i++) {
			Files.setLastModifiedTime(file, old);
			auto(server);
			server.saveAllChunks(true, false, false);
			whole(helper, file, old);
		}
		Files.setLastModifiedTime(file, old);
		auto(server);
		helper.succeedWhen(() -> {
			SoftSave.finish(); // le serveur d'essai enchaîne les ticks plus vite que le disque n'écrit
			try {
				helper.assertTrue(Files.exists(file) && Files.getLastModifiedTime(file).compareTo(old) > 0, "level.dat pas encore écrit");
				whole(helper, file, old);
			} catch (java.io.IOException e) {
				throw helper.assertionException("level.dat illisible : " + e);
			}
		});
	}

	private static void auto(MinecraftServer server) {
		SoftSave.auto = true;
		server.saveAllChunks(true, false, false);
		SoftSave.auto = false;
	}

	private static void whole(GameTestHelper helper, Path file, java.nio.file.attribute.FileTime old) throws java.io.IOException {
		helper.assertTrue(Files.getLastModifiedTime(file).compareTo(old) > 0, "level.dat doit être neuf");
		var data = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
		helper.assertTrue(data.getCompoundOrEmpty("Data").size() > 5, "level.dat doit être entier");
		try (var all = Files.list(file.getParent())) {
			helper.assertTrue(all.noneMatch(f -> f.getFileName().toString().matches("level\\d+\\.dat")), "Aucun fichier de travail ne doit rester");
		}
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
