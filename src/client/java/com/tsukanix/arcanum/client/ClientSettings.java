package com.tsukanix.arcanum.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.loader.api.FabricLoader;

/** Les réglages de ce joueur, gardés dans arcanum-client.properties. */
public final class ClientSettings {
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("arcanum-client.properties");
	private static Properties read;

	private ClientSettings() {
	}

	/** Ce réglage est-il allumé ? Il l'est tant qu'on ne l'a pas éteint. */
	public static boolean on(String key) {
		if (read == null) {
			read = read();
		}
		return !"false".equals(read.getProperty(key));
	}

	/** Change ce réglage, et le garde. */
	public static void set(String key, boolean value) {
		read = read(); // le fichier peut avoir changé depuis : on n'écrase que sa ligne
		read.setProperty(key, String.valueOf(value));
		try (Writer w = Files.newBufferedWriter(CONFIG)) {
			read.store(w, "Arcanum");
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Réglage {} non enregistré", key, e);
		}
	}

	private static Properties read() {
		Properties p = new Properties();
		if (Files.exists(CONFIG)) {
			try (Reader r = Files.newBufferedReader(CONFIG)) {
				p.load(r);
			} catch (IOException e) {
				Arcanum.LOGGER.warn("arcanum-client.properties illisible", e);
			}
		}
		return p;
	}
}
