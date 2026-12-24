package com.tsukanix.arcanum.world;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkLoadCounter;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Demande de Tsukanix (21 décembre 2026) : la métropole entière est générée pendant l'écran de chargement d'un monde
 * neuf. La création prend plus de temps, mais en jeu les tronçons de la ville sont seulement relus du disque.
 *
 * <p>Appelé à la fin de {@code MinecraftServer.prepareLevels} (avant que le joueur n'entre et avant le chien de garde du
 * serveur dédié). Les tronçons sont générés par lots de 16 × 16, du centre vers l'extérieur ; chaque lot est ensuite
 * relâché, déchargé et sauvegardé pour garder la mémoire basse. La progression s'affiche dans la barre de chargement.
 * Un fichier {@code arcanum_city_pregen.done} dans le dossier du monde évite de recommencer ; un monde interrompu
 * reprend au lancement suivant (les tronçons déjà faits se relisent vite).
 */
public final class CityPregen {
	/** Rayon de la métropole (tronçons, {@code structure_set/medieval_cities.json}) + quartier (40 blocs) + bordure. */
	static final int RADIUS = 52 + 4;
	static final int BATCH = 16;
	private static final String DONE = "arcanum_city_pregen.done";
	private static final String STARTED = "arcanum_city_pregen.started";
	public static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, Arcanum.id("city_pregen"),
			new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING));

	private CityPregen() {
	}

	/** Enregistre le type de ticket (la classe se charge ici, avant le gel des registres). */
	public static void init() {
		// Charge la classe (et enregistre le type de ticket) au démarrage du mod, avant le gel des registres.
	}

	/** Génère toute la métropole pendant l'écran de chargement d'un monde neuf, une seule fois par monde. */
	public static void run(MinecraftServer server) {
		if (!ArcanumConfig.cityPregenerate()) {
			return;
		}
		ServerLevel level = server.overworld();
		Structure city = server.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(MedievalRealm.CITY);
		if (city == null) {
			return; // pack « Royaume médiéval » non activé
		}
		// Seulement si ce monde génère vraiment la métropole (pas un monde plat, pas le serveur de test).
		boolean cityWorld = level.getChunkSource().getGeneratorState().possibleStructureSets().stream()
				.anyMatch(s -> s.is(MedievalRealm.CITY_SET));
		if (!cityWorld) {
			return;
		}
		Path root = server.getWorldPath(LevelResource.ROOT);
		if (Files.exists(root.resolve(DONE))) {
			return;
		}
		if (level.getGameTime() > 20 && !Files.exists(root.resolve(STARTED))) {
			return; // monde déjà joué avant cette fonction : on ne bloque pas son chargement
		}
		touch(root.resolve(STARTED));

		List<List<ChunkPos>> batches = batches(RADIUS);
		int total = batches.stream().mapToInt(List::size).sum();
		Arcanum.LOGGER.info("Royaume médiéval : génération de la métropole entière ({} tronçons), une seule fois", total);
		long start = Util.getMillis();
		if (!generate(server, level, batches, server.getLevelLoadListener())) {
			return; // fermeture demandée : on reprendra au prochain lancement
		}
		touch(root.resolve(DONE));
		Arcanum.LOGGER.info("Royaume médiéval : métropole générée en {} s", (Util.getMillis() - start) / 1000);
	}

	/** Génère les lots jusqu'au statut FULL, un lot à la fois ; chaque lot est relâché puis déchargé et sauvegardé. */
	static boolean generate(MinecraftServer server, ServerLevel level, List<List<ChunkPos>> batches, LevelLoadListener listener) {
		int total = batches.stream().mapToInt(List::size).sum();
		LevelLoadListener.Stage stage = LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS;
		ServerChunkCache chunks = level.getChunkSource();
		long start = Util.getMillis();
		listener.start(stage, total);
		int done = 0;
		for (int i = 0; i < batches.size(); i++) {
			List<ChunkPos> batch = batches.get(i);
			if (!server.isRunning()) {
				return false;
			}
			ChunkLoadCounter counter = new ChunkLoadCounter();
			counter.track(level, () -> batch.forEach(p -> chunks.addTicketWithRadius(TICKET, p, 0)));
			int before = done;
			while (counter.pendingChunks() > 0 && server.isRunning()) {
				listener.update(stage, before + counter.readyChunks(), total);
				long until = Util.getNanos() + 50_000_000L;
				server.managedBlock(() -> Util.getNanos() >= until);
			}
			batch.forEach(p -> chunks.removeTicketWithRadius(TICKET, p, 0));
			chunks.tick(() -> true, false); // décharge et sauvegarde le lot
			done += batch.size();
			listener.update(stage, done, total);
			if (i % 8 == 7) {
				long ms = Util.getMillis() - start;
				Arcanum.LOGGER.info("Royaume médiéval : {} / {} tronçons ({} s, reste ~{} s)", done, total, ms / 1000,
						ms * (total - done) / done / 1000);
			}
		}
		chunks.save(false);
		listener.finish(stage);
		return true;
	}

	/** Lots carrés de 16 × 16 tronçons couvrant le disque de la métropole, du centre vers l'extérieur. */
	static List<List<ChunkPos>> batches(int radius) {
		List<int[]> cells = new ArrayList<>();
		int n = Math.floorDiv(radius, BATCH) + 1;
		for (int bx = -n; bx < n; bx++) {
			for (int bz = -n; bz < n; bz++) {
				cells.add(new int[] { bx, bz });
			}
		}
		cells.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] + 0.5, c[1] + 0.5)));
		List<List<ChunkPos>> out = new ArrayList<>();
		for (int[] c : cells) {
			List<ChunkPos> batch = new ArrayList<>();
			for (int x = c[0] * BATCH; x < (c[0] + 1) * BATCH; x++) {
				for (int z = c[1] * BATCH; z < (c[1] + 1) * BATCH; z++) {
					if ((long) x * x + (long) z * z <= (long) radius * radius) {
						batch.add(new ChunkPos(x, z));
					}
				}
			}
			if (!batch.isEmpty()) {
				out.add(batch);
			}
		}
		return out;
	}

	private static void touch(Path file) {
		try {
			Files.writeString(file, "Arcanum : métropole du Royaume médiéval\n");
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Royaume médiéval : impossible d'écrire {}", file, e);
		}
	}
}
