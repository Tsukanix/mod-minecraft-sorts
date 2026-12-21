package com.tsukanix.arcanum.client;

import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.fx.blast.BlastRenderer;
import com.tsukanix.arcanum.fx.BlastCloud;
import com.tsukanix.arcanum.network.BlastPayload;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Laboratoire du champignon du Soleil volé : fait apparaître le nuage seul, sans lancer le sort, à l'âge voulu, puis prend
 * des captures et mesure les images par seconde. Vrai client, dans build/run/clientGameTest : jamais les mondes du joueur.
 *
 * <p>Usage : {@code gradlew runClientGameTest}. Variables : ARCANUM_LAB_OUT (dossier des captures), ARCANUM_LAB_SHOTS
 * (liste « distance:secondes:heure » séparée par des virgules), ARCANUM_LAB_FPS=1 (mesures).
 */
public class BlastLab implements FabricClientGameTest {
	private static final String DEFAULT_SHOTS = "150:3:8300,150:10:8300,150:30:8300,300:3:8300,300:10:8300,300:30:8300,"
		+ "1000:3:8300,1000:10:8300,1000:30:8300,300:30:18000";
	private static final AtomicInteger FRAMES = new AtomicInteger();
	private static int id = 1_000_000;

	@Override
	public void runTest(ClientGameTestContext context) {
		LevelRenderEvents.END_MAIN.register(c -> FRAMES.incrementAndGet());
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(12);
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
		});
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
			.adjustSettings(s -> s.setSeed("424242")).create()) {
			world.getServer().runCommand("gamemode spectator @a");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("gamerule advance_weather false");
			int ground = world.getServer().computeOnServer(server -> {
				server.overworld().getChunk(0, 0);
				return server.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
			});
			Arcanum.LOGGER.info("[labo] sol à l'impact : y = {}", ground);
			String shots = System.getenv().getOrDefault("ARCANUM_LAB_SHOTS", DEFAULT_SHOTS);
			int last = -1;
			for (String shot : shots.split(",")) {
				String[] p = shot.trim().split(":");
				int distance = Integer.parseInt(p[0]);
				if (distance != last) {
					stand(context, world, distance, ground);
					last = distance;
				}
				double seconds = Double.parseDouble(p[1]);
				world.getServer().runCommand("time set " + p[2]);
				cloud(context, world, ground, seconds);
				context.waitTicks(3);
				String name = String.format(Locale.ROOT, "nuage_%04d_blocs_%02ds_%s", distance, (int) seconds,
					Integer.parseInt(p[2]) > 13000 ? "nuit" : "jour");
				var options = TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1600, 900);
				String out = System.getenv("ARCANUM_LAB_OUT");
				if (out != null) {
					options.withDestinationDir(Path.of(out));
				}
				Arcanum.LOGGER.info("[labo] {} ({} sprites)", context.takeScreenshot(options), BlastRenderer.sprites());
			}
			if ("1".equals(System.getenv("ARCANUM_LAB_FPS"))) {
				world.getServer().runCommand("time set 8300");
				for (int distance : new int[] {150, 300, 1000}) {
					stand(context, world, distance, ground);
					BlastRenderer.clear();
					fps(context, distance + " blocs, sans nuage");
					for (BlastRenderer.Quality q : BlastRenderer.Quality.values()) {
						BlastRenderer.setQuality(q);
						cloud(context, world, ground, 20);
						context.waitTicks(5);
						fps(context, distance + " blocs, " + q);
					}
					BlastRenderer.clear();
					fps(context, distance + " blocs, sans nuage (contrôle)");
				}
			}
		}
	}

	/** Place le joueur à l'est de l'impact, tourné vers lui, un peu au-dessus du relief. */
	private static void stand(ClientGameTestContext context, TestSingleplayerContext world, int distance, int ground) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			server.overworld().getChunk(distance >> 4, 0);
			int y = Math.max(ground, server.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, distance, 0)) + 12;
			double pitch = -Math.toDegrees(Math.atan2(ground + BlastCloud.HEIGHT * 0.45 - y, distance));
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
				String.format(Locale.ROOT, "tp %s %d %d 0 90 %.1f", player.getScoreboardName(), distance, y, pitch));
		});
		context.waitTicks(10);
		world.getConnection().waitForChunksDownload();
		world.getConnection().waitForChunksRender(false, 2400);
	}

	/** Remplace le nuage par un nouveau, déjà âgé de tant de secondes (même graine : captures comparables). */
	private static void cloud(ClientGameTestContext context, TestSingleplayerContext world, int ground, double seconds) {
		context.runOnClient(mc -> BlastRenderer.clear());
		world.getServer().runOnServer(server -> {
			var level = server.overworld();
			var payload = new BlastPayload(++id, 0.5, ground, 0.5, 20261221L, level.getGameTime() - (long) (seconds * 20), BlastCloud.HEIGHT);
			for (ServerPlayer player : level.players()) {
				ServerPlayNetworking.send(player, payload);
			}
		});
		world.getConnection().waitForClientboundPackets();
	}

	private static void fps(ClientGameTestContext context, String label) {
		context.waitTicks(10);
		FRAMES.set(0);
		long t0 = System.nanoTime();
		context.waitTicks(100);
		double seconds = (System.nanoTime() - t0) / 1e9;
		Arcanum.LOGGER.info(String.format(Locale.ROOT, "[labo] FPS %s : %.0f images/s (%d images, %.1f s, %d sprites)", label,
			FRAMES.get() / seconds, FRAMES.get(), seconds, BlastRenderer.sprites()));
	}
}
