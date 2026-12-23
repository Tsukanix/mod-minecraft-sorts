package com.tsukanix.arcanum.client.fx;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Les musiques du mod (sorts et raids), coupées ou non : le choix de chaque joueur, gardé dans arcanum-client.properties. */
public final class MusicSwitch {
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("arcanum-client.properties");
	private static final String KEY = "music";
	private static Boolean on;

	private MusicSwitch() {
	}

	/** Les musiques du mod sont-elles allumées ? Le fichier n'est lu qu'à la première demande. */
	public static boolean on() {
		if (on == null) {
			on = !"false".equals(read().getProperty(KEY));
		}
		return on;
	}

	/** Vrai si ce son est une musique du mod que le joueur a coupée. */
	public static boolean silences(Identifier sound) {
		return sound.getNamespace().equals(Arcanum.MOD_ID) && sound.getPath().startsWith("music.") && !on();
	}

	/** Allume ou coupe les musiques du mod, et garde le choix dans le fichier du client. */
	public static void set(boolean value) {
		on = value;
		Properties p = read();
		p.setProperty(KEY, String.valueOf(value));
		try (Writer w = Files.newBufferedWriter(CONFIG)) {
			p.store(w, "Arcanum");
		} catch (IOException e) {
			Arcanum.LOGGER.warn("Réglage de la musique non enregistré", e);
		}
		if (!value) {
			var sounds = Minecraft.getInstance().getSoundManager();
			List.copyOf(sounds.getAvailableSounds()).stream().filter(MusicSwitch::silences).forEach(id -> sounds.stop(id, null));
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
