package com.tsukanix.arcanum.client.fx;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.client.ClientSettings;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Les musiques du mod (sorts et raids), coupées ou non : le choix de chaque joueur, gardé dans arcanum-client.properties. */
public final class MusicSwitch {
	private static final String KEY = "music";

	private MusicSwitch() {
	}

	/** Les musiques du mod sont-elles allumées ? */
	public static boolean on() {
		return ClientSettings.on(KEY);
	}

	/** Vrai si ce son est une musique du mod que le joueur a coupée. */
	public static boolean silences(Identifier sound) {
		return sound.getNamespace().equals(Arcanum.MOD_ID) && sound.getPath().startsWith("music.") && !on();
	}

	/** Allume ou coupe les musiques du mod, et garde le choix dans le fichier du client. */
	public static void set(boolean value) {
		ClientSettings.set(KEY, value);
		if (!value) {
			var sounds = Minecraft.getInstance().getSoundManager();
			List.copyOf(sounds.getAvailableSounds()).stream().filter(MusicSwitch::silences).forEach(id -> sounds.stop(id, null));
		}
	}
}
