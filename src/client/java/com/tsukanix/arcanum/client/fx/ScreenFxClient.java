package com.tsukanix.arcanum.client.fx;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.network.ScreenFxPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * Effets à l'écran reçus du serveur : secousse (appliquée à la caméra par CameraMixin), flash et bords assombris (HUD).
 * Réglage d'accessibilité : {@code config/arcanum-client.properties}, {@code screenEffects=1.0} (0 = coupés).
 */
public final class ScreenFxClient {
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("arcanum-client.properties");
	private static float intensity = 1F;

	private static float shakeDegrees;
	private static int shakeLeft;
	private static int shakeTotal;
	private static float flashAlpha;
	private static int flashColor = 0xFFFFFF;
	private static float vignetteStrength;
	private static int vignetteLeft;
	private static int vignetteColor;
	private static int clock;

	private ScreenFxClient() {
	}

	public static void init() {
		loadConfig();
		ClientPlayNetworking.registerGlobalReceiver(ScreenFxPayload.TYPE, (payload, context) -> receive(payload));
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
		HudElementRegistry.addFirst(Arcanum.id("screen_fx"), ScreenFxClient::extract);
	}

	private static void receive(ScreenFxPayload p) {
		float s = p.strength() * intensity;
		if (s <= 0.001F) {
			return;
		}
		switch (p.kind()) {
			case ScreenFxPayload.SHAKE -> {
				if (s >= shakeDegrees * shakeLeft / (float) Math.max(1, shakeTotal)) {
					shakeDegrees = Math.min(3F, s);
					shakeLeft = shakeTotal = Math.max(1, p.ticks());
				}
			}
			case ScreenFxPayload.FLASH -> {
				flashAlpha = Math.min(0.85F, Math.max(flashAlpha, s));
				flashColor = p.color();
			}
			case ScreenFxPayload.VIGNETTE -> {
				vignetteStrength = Math.min(0.9F, Math.max(vignetteStrength, s));
				vignetteColor = p.color();
				vignetteLeft = Math.max(vignetteLeft, p.ticks());
			}
			default -> {
			}
		}
	}

	private static void tick() {
		clock++;
		if (shakeLeft > 0) {
			shakeLeft--;
		}
		flashAlpha = Math.max(0F, flashAlpha - 0.11F);
		if (vignetteLeft > 0) {
			vignetteLeft--;
		} else {
			vignetteStrength = Math.max(0F, vignetteStrength - 0.05F);
		}
	}

	/** Décalage {lacet, tangage} en degrés pour cette image, ou null sans secousse. */
	public static float[] shake(float partialTicks) {
		if (shakeLeft <= 0 || shakeDegrees <= 0) {
			return null;
		}
		float t = clock + partialTicks;
		float fade = (shakeLeft - partialTicks) / (float) shakeTotal;
		float a = shakeDegrees * Math.max(0F, fade);
		// Somme de sinus à fréquences sans rapport simple : tremblement irrégulier, sans aléatoire par image.
		float yaw = a * (Mth.sin(t * 2.3F) * 0.6F + Mth.sin(t * 5.1F + 1.3F) * 0.4F);
		float pitch = a * (Mth.sin(t * 2.9F + 0.7F) * 0.6F + Mth.sin(t * 4.3F + 2.1F) * 0.4F);
		return new float[] {yaw, pitch};
	}

	private static void extract(GuiGraphicsExtractor g) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		if (vignetteStrength > 0.01F) {
			int rgb = vignetteColor & 0xFFFFFF;
			int bands = 10;
			int depthX = w / 5;
			int depthY = h / 5;
			for (int i = 0; i < bands; i++) {
				float k = 1F - i / (float) bands;
				int alpha = (int) (vignetteStrength * 255 * k * k * 0.35F);
				if (alpha <= 0) {
					continue;
				}
				int col = (alpha << 24) | rgb;
				int dx = depthX * i / bands;
				int dy = depthY * i / bands;
				int sx = Math.max(1, depthX / bands);
				int sy = Math.max(1, depthY / bands);
				g.fill(dx, dy, w - dx, dy + sy, col); // haut
				g.fill(dx, h - dy - sy, w - dx, h - dy, col); // bas
				g.fill(dx, dy + sy, dx + sx, h - dy - sy, col); // gauche
				g.fill(w - dx - sx, dy + sy, w - dx, h - dy - sy, col); // droite
			}
		}
		if (flashAlpha > 0.01F) {
			g.fill(0, 0, w, h, ((int) (flashAlpha * 255) << 24) | (flashColor & 0xFFFFFF));
		}
	}

	private static void loadConfig() {
		Properties props = new Properties();
		try {
			if (Files.exists(CONFIG)) {
				try (Reader r = Files.newBufferedReader(CONFIG)) {
					props.load(r);
				}
			}
			intensity = Math.clamp(Float.parseFloat(props.getProperty("screenEffects", "1.0")), 0F, 1F);
			if (!Files.exists(CONFIG)) {
				props.setProperty("screenEffects", "1.0");
				try (Writer wr = Files.newBufferedWriter(CONFIG)) {
					props.store(wr, "Arcanum (client) : screenEffects = intensité des secousses, flashs et bords assombris, de 0 (coupés) à 1");
				}
			}
		} catch (IOException | NumberFormatException e) {
			Arcanum.LOGGER.warn("Réglages client d'Arcanum illisibles ({}), valeurs par défaut", CONFIG, e);
			intensity = 1F;
		}
	}
}
